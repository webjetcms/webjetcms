package sk.iway.iwcm.branch;

import java.sql.*;
import java.util.*;
import sk.iway.iwcm.*;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.i18n.Prop;

/** One verified request's effective content and whole-object selection decisions. */
public final class BranchView implements WorkingPageView {
    private static final String ATTRIBUTE = BranchView.class.getName();
    private final BranchContext context;
    private long previewAt = System.currentTimeMillis();
    private boolean scheduledPreview;
    private String name;
    private String color=BranchEntity.DEFAULT_COLOR;
    private boolean conflicts;
    private final Map<Integer, Map<String, Object>> liveGroups = new LinkedHashMap<>();
    private final Map<Integer, Map<String, Object>> groupRows = new LinkedHashMap<>();
    private final Map<BranchType, List<Map<String, Object>>> work = new EnumMap<>(BranchType.class);
    private final Map<String,Boolean> sourceDecisions = new HashMap<>();
    private final Map<BranchType, Set<String>> selected = new EnumMap<>(BranchType.class);
    private final List<Map<String, Object>> documentRows = new ArrayList<>();
    private final Map<Integer,Map<String,Object>> derivedDocuments = new LinkedHashMap<>();
    private final Map<Integer, GroupDetails> groups = new LinkedHashMap<>();
    private final Map<Integer,Map<String,Object>> appliedGroupBases = new HashMap<>();
    private GroupsDB groupsDb;
    private final Map<Integer,DocDetails> metadata = new LinkedHashMap<>();
    private PageLinks links;
    private BranchMedia media;

    /** Only the completed tree is available to customer row mappers during construction. */
    private record Loading(BranchView view) { }

    static final WorkingPageView.Provider PROVIDER = new WorkingPageView.Provider() {
        @Override public WorkingPageView get() { return current(); }
        @Override public GroupsDB groupsDb() {
            if (RequestBean.getAttribute(ATTRIBUTE) instanceof Loading loading && loading.view.groupsDb != null)
                return loading.view.groupsDb;
            return get().groupsDb();
        }
    };

    private BranchView(BranchContext context) { this.context = context; }

    /** Media reads share only this request's view and are discarded on reload or context change. */
    BranchMedia media() {
        if(media==null) media=new BranchMedia(this);
        return media;
    }

    /** Page overlays are available in the editor and in HTML previews. */
    public static BranchView current() {
        BranchContext context = BranchContexts.current();
        // File requests use the production domain, file permissions and gallery settings.
        if (!context.isBranch() || context.mode() == BranchContext.Mode.FILE_PREVIEW) return null;
        if (RequestBean.getAttribute(ATTRIBUTE) instanceof Loading)
            throw new IllegalStateException("Page view is still being loaded");
        BranchView cached = loaded(context);
        if (cached != null) return cached;
        try (Connection connection = DBPool.getConnection()) {
            return reload(connection);
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot load branch content", ex);
        }
    }

    /** Preserves decisions already used to render the containing page without initializing a view for a file. */
    static BranchView loaded(BranchContext context) {
        return RequestBean.getAttribute(ATTRIBUTE) instanceof BranchView view && view.context.equals(context) ? view : null;
    }

    static void invalidate() { RequestBean.setAttribute(ATTRIBUTE, null); }

    static BranchView reload(Connection connection) throws SQLException {
        BranchView view = new BranchView(BranchContexts.current());
        RequestBean.setAttribute(ATTRIBUTE, new Loading(view));
        try {
            view.load(connection);
            RequestBean.setAttribute(ATTRIBUTE, view);
            return view;
        } finally {
            if (RequestBean.getAttribute(ATTRIBUTE) instanceof Loading) invalidate();
        }
    }

    private void load(Connection connection) throws SQLException {
        GroupsDB publishedTree;
        try (PreparedStatement statement = connection.prepareStatement("SELECT state,publish_at,name,color FROM branches WHERE id=? AND domain_id=?")) {
            statement.setLong(1, context.branchId());
            // Domain IDs belong to the production registry, before the working tree exists.
            try (var ignored = BranchContexts.live(null, context.domainName(), context.userId())) {
                publishedTree = GroupsDB.getInstance();
                statement.setInt(2, context.domainId());
            }
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new IllegalStateException("Branch is absent in the verified domain");
                String state = result.getString(1);
                BranchService.requireNotDeleting(state);
                Timestamp date = result.getTimestamp(2);
                name = result.getString(3);
                color = Objects.toString(result.getString(4),BranchEntity.DEFAULT_COLOR);
                scheduledPreview = "SCHEDULED".equals(state) && date != null && date.getTime() > previewAt;
                if (scheduledPreview) previewAt = date.getTime();
            }
        }
        // A changed item's LIVE ancestors are also needed to recognize Trash after a move.
        String folderSql = """
            WITH RECURSIVE visible(group_id) AS (
                SELECT group_id FROM groups WHERE parent_group_id=0 AND (domain_name IS NULL OR domain_name IN ('','default',?))
                UNION SELECT group_id FROM branch_groups WHERE branch_id=?
                UNION SELECT g.group_id FROM groups g JOIN visible ON g.parent_group_id=visible.group_id
                    WHERE g.domain_name IS NULL OR g.domain_name IN ('','default',?)
            ), scope(group_id) AS (
                SELECT group_id FROM visible
                UNION SELECT d.group_id FROM documents d JOIN branch_documents w ON w.doc_id=d.doc_id WHERE w.branch_id=?
                UNION SELECT g.parent_group_id FROM groups g JOIN scope ON scope.group_id=g.group_id WHERE g.parent_group_id>0
            )
            SELECT g.* FROM groups g JOIN scope ON scope.group_id=g.group_id
            """;
        if (Constants.DB_TYPE == Constants.DB_MSSQL) folderSql = """
            WITH visible(group_id,visited) AS (
                SELECT seed.group_id, CAST('/'+CAST(seed.group_id AS varchar(11))+'/' AS varchar(max))
                FROM (SELECT group_id FROM groups WHERE parent_group_id=0 AND (domain_name IS NULL OR domain_name IN ('','default',?))
                      UNION SELECT group_id FROM branch_groups WHERE branch_id=?) seed
                UNION ALL SELECT g.group_id, v.visited+CAST(g.group_id AS varchar(11))+'/' FROM groups g JOIN visible v ON g.parent_group_id=v.group_id
                WHERE (g.domain_name IS NULL OR g.domain_name IN ('','default',?)) AND v.visited NOT LIKE '%/'+CAST(g.group_id AS varchar(11))+'/%'
            ), ancestors(group_id,visited) AS (
                SELECT seed.group_id, CAST('/'+CAST(seed.group_id AS varchar(11))+'/' AS varchar(max))
                FROM (SELECT group_id FROM branch_groups WHERE branch_id=?
                      UNION SELECT d.group_id FROM documents d JOIN branch_documents w ON w.doc_id=d.doc_id WHERE w.branch_id=?) seed
                UNION ALL SELECT g.parent_group_id, a.visited+CAST(g.parent_group_id AS varchar(11))+'/'
                FROM groups g JOIN ancestors a ON a.group_id=g.group_id WHERE g.parent_group_id>0
                    AND a.visited NOT LIKE '%/'+CAST(g.parent_group_id AS varchar(11))+'/%'
            )
            SELECT g.* FROM groups g WHERE g.group_id IN (SELECT group_id FROM visible UNION SELECT group_id FROM ancestors)
            OPTION (MAXRECURSION 0)
            """;
        if (Constants.DB_TYPE == Constants.DB_ORACLE) folderSql = """
            WITH visible AS (
                SELECT group_id FROM groups
                START WITH (parent_group_id=0 AND (domain_name IS NULL OR domain_name IN ('default',?)))
                    OR group_id IN (SELECT group_id FROM branch_groups WHERE branch_id=?)
                CONNECT BY NOCYCLE PRIOR group_id=parent_group_id AND (domain_name IS NULL OR domain_name IN ('default',?))
            ), ancestors AS (
                SELECT group_id FROM groups
                START WITH group_id IN (SELECT group_id FROM visible UNION
                    SELECT d.group_id FROM documents d JOIN branch_documents w ON w.doc_id=d.doc_id WHERE w.branch_id=?
                    UNION SELECT parent_group_id FROM branch_groups WHERE branch_id=?)
                CONNECT BY NOCYCLE PRIOR parent_group_id=group_id
            )
            SELECT g.* FROM groups g WHERE g.group_id IN (SELECT group_id FROM ancestors)
            """;
        try (var statement = connection.prepareStatement(folderSql)) {
            statement.setString(1,context.domainName());
            statement.setLong(2,context.branchId());
            statement.setString(3,context.domainName());
            statement.setLong(4,context.branchId());
            if (Constants.DB_TYPE == Constants.DB_MSSQL || Constants.DB_TYPE == Constants.DB_ORACLE) statement.setLong(5,context.branchId());
            try (var rows = statement.executeQuery()) {
                while (rows.next()) liveGroups.put(rows.getInt("group_id"),BranchPublishRows.row(rows));
            }
        }
        groupRows.putAll(liveGroups);
        for (BranchType type : BranchType.values()) {
            work.put(type, read(connection, "SELECT * FROM " + type.workTable() + " WHERE branch_id=? ORDER BY row_id", true));
            selected.put(type, new LinkedHashSet<>());
        }
        Map<Integer,Integer> inheritedDefaultPages = new HashMap<>();
        for (Map<String, Object> row : workRows(BranchType.GROUP)) {
            BranchStore.recognizeLegacyLocation(connection,context.branchId(),BranchType.GROUP,row);
            int id = id(row,"group_id");
            Map<String, Object> live = liveGroups.get(id);
            BranchSnapshot snapshot = live == null ? BranchSnapshot.absent() : BranchGroupMapper.snapshot(live,
                inTrash(id, liveGroups) ? BranchSnapshot.State.TRASH : BranchSnapshot.State.ACTIVE);
            if (row.get("applied_hash") != null && !BranchStore.followsLive(row) && !"NOOP".equals(row.get("apply_phase")))
                appliedGroupBases.put(id, BranchStore.change(BranchType.GROUP,row).base().fields());
            var change=BranchStore.change(BranchType.GROUP,row);
            var effective=change.withFirstMainPage(snapshot);
            if (!select(BranchType.GROUP,row,snapshot,effective)) continue;
            if (effective!=change) inheritedDefaultPages.put(id,id(live,"default_doc_id"));
            if ("DELETE".equals(row.get("operation"))) groupRows.remove(id);
            else groupRows.put(id, BranchGroupMapper.project(row,live,BranchGroupMapper.initialValues(id,context.domainName())));
        }
        for (var entry : new ArrayList<>(groupRows.entrySet())) {
            if (!visibleGroup(entry.getKey(),new HashSet<>())) groupRows.remove(entry.getKey());
        }
        List<Map<String, Object>> ordered = new ArrayList<>(groupRows.values());
        ordered.sort(Comparator.comparingInt((Map<String,Object> row) -> id(row,"sort_priority"))
            .thenComparing(row -> Objects.toString(row.get("group_name"),"")));
        for (Map<String, Object> row : ordered) try (var result = BranchRows.result(row)) {
            GroupDetails group = GroupsDB.fillFieldsByResultSet(result,false);
            if (context.mode()==BranchContext.Mode.ADMIN) {
                GroupEditorField fields=new GroupEditorField();
                fields.setBranchHash(BranchGroupMapper.snapshot(row).hash());
                group.setEditorFields(fields);
            }
            if (inheritedDefaultPages.containsKey(group.getGroupId())) group.setDefaultDocIdNoNavbar(inheritedDefaultPages.get(group.getGroupId()));
            groups.put(group.getGroupId(),group);
        }
        groupsDb = publishedTree.withGroups(groups());
        for (Map<String, Object> row : workRows(BranchType.DOCUMENT)) {
            BranchStore.recognizeLegacyLocation(connection,context.branchId(),BranchType.DOCUMENT,row);
            int id = id(row,"doc_id");
            Map<String, Object> live = BranchStore.readLive(connection,BranchType.DOCUMENT,id).orElse(null);
            BranchSnapshot snapshot = live == null ? BranchSnapshot.absent() : BranchDocumentMapper.snapshot(live,
                inTrash(id(live,"group_id"), liveGroups) ? BranchSnapshot.State.TRASH : BranchSnapshot.State.ACTIVE);
            BranchChange change = BranchStore.change(BranchType.DOCUMENT, row);
            if (!select(BranchType.DOCUMENT, row, snapshot, change) || "DELETE".equals(row.get("operation"))) continue;
            if (!groups.containsKey(id(row,"group_id"))) continue;
            Map<String,Object> initial = row;
            boolean moved = live != null && id(live,"group_id") != id(row,"group_id");
            Map<String,Object> derived = derived(row, moved, change.base().state() == BranchSnapshot.State.ABSENT);
            Map<String,Object> projection = new LinkedHashMap<>(BranchDocumentMapper.project(row,live,initial,derived));
            projection.put("virtual_path",derived.get("virtual_path"));
            documentRows.add(projection);
        }
        // Recompute only metadata of pages below changed ancestors; HTML remains in LIVE SQL.
        List<Integer> affected = groups.values().stream().map(GroupDetails::getGroupId).filter(id -> changedAncestor(id, true)).toList();
        if (!affected.isEmpty()) {
            String condition = DB.getInCondition("group_id", affected);
            for (Map<String,Object> live : read(connection,"SELECT "+documentColumns("",true)+" FROM documents WHERE "+condition,false)) {
                int id = id(live,"doc_id");
                if (usesWork(BranchType.DOCUMENT,Integer.toString(id))) continue;
                Map<String,Object> calculated = derived(live);
                calculated.remove("data_asc");
                derivedDocuments.put(id,calculated);
            }
        }
        deriveRedirects(connection);
        // Resolve generated navigation links only after the complete page/tree relation exists.
        for (DocDetails page : documents(true)) metadata.put(page.getDocId(), page);
        links = new PageLinks(metadata.values());
        for (GroupDetails group:groups.values()) {
            if (metadata.containsKey(group.getDefaultDocId())) group.setDefaultDocId(group.getDefaultDocId(), this::docLink);
        }
    }


    /** Redirecting multigroup copies follow the effective master, including copies outside its subtree. */
    private void deriveRedirects(Connection connection) throws SQLException {
        Map<Integer,Map<String,Object>> pages = new HashMap<>(derivedDocuments);
        for (var row : documentRows) pages.put(id(row,"doc_id"),row);
        if (pages.isEmpty()) return;
        String sql = "SELECT doc_id,master_id FROM multigroup_mapping WHERE redirect=" + DB.getBooleanSql(true)
            + " AND " + DB.getInCondition("master_id",pages.keySet());
        for (var link : read(connection,sql,false)) {
            int copyId = id(link,"doc_id");
            if (usesWork(BranchType.DOCUMENT,Integer.toString(copyId)) && !pages.containsKey(copyId)) continue;
            var live = BranchStore.readLive(connection,BranchType.DOCUMENT,copyId).orElse(null);
            if (live == null || !groups.containsKey(id(live,"group_id"))) continue;
            var master = pages.get(id(link,"master_id"));
            Object url = master.get("virtual_path");
            var copy = pages.get(copyId);
            if (Objects.equals(url,(copy == null ? live : copy).get("external_link"))) continue;
            if (copy == null) {
                copy = derived(live);
                copy.remove("data_asc");
                derivedDocuments.put(copyId,copy);
            }
            copy.put("external_link",url);
        }
    }

    boolean changedAncestor(int groupId, boolean includeFolderMetadata) {
        Set<Integer> visited = new HashSet<>();
        while (groupId > 0 && visited.add(groupId)) {
            GroupDetails group = groups.get(groupId);
            if (group == null) return false;
            Map<String,Object> live = appliedGroupBases.getOrDefault(groupId,liveGroups.get(groupId));
            if ((usesWork(BranchType.GROUP,Integer.toString(groupId)) || appliedGroupBases.containsKey(groupId)) && (live == null
                    || (includeFolderMetadata && (group.getDefaultDocId() != id(live,"default_doc_id")
                        || !Objects.equals(groupRows.get(groupId).get("group_name"), live.get("group_name"))))
                    || group.getParentGroupId() != id(live,"parent_group_id")
                    || !group.getUrlDirName().equals(BranchGroupMapper.urlDirectory(live)))) return true;
            groupId = group.getParentGroupId();
        }
        return false;
    }

    private boolean select(BranchType type, Map<String,Object> row, BranchSnapshot live) {
        return select(type,row,live,BranchStore.change(type,row));
    }

    private boolean select(BranchType type, Map<String,Object> row, BranchSnapshot live, BranchChange change) {
        Boolean remembered = sourceDecisions.get(change.identity());
        if (remembered != null) return remembered;
        boolean useWork;
        if (context.mode() == BranchContext.Mode.ADMIN) useWork = !BranchStore.followsLive(row);
        else {
            BranchDecision.Result decision = change.decide(live);
            useWork = decision.source() == BranchDecision.Source.WORK;
            conflicts |= decision.conflict();
        }
        sourceDecisions.put(change.identity(),useWork);
        if (useWork) selected.get(type).add(change.objectKey());
        return useWork;
    }

    /** Shared with media/files: apply the same P02 decision and remember the selected source. */
    public boolean selectWork(BranchType type, Map<String,Object> row, BranchSnapshot live) { return select(type,row,live); }
    public boolean usesWork(BranchType type, String key) { return selected.getOrDefault(type,Set.of()).contains(key); }
    public BranchContext context() { return context; }
    @Override public long previewAt() { return previewAt; }
    public boolean scheduledPreview() { return scheduledPreview; }
    public String name() { return name; }
    public String color() { return color; }
    public boolean hasConflicts() { return conflicts; }
    public List<Map<String,Object>> workRows(BranchType type) { return Collections.unmodifiableList(work.get(type)); }
    public List<Map<String,Object>> documentRows() { return Collections.unmodifiableList(documentRows); }
    public Map<Integer,Map<String,Object>> derivedDocumentRows() { return Collections.unmodifiableMap(derivedDocuments); }
    public Set<String> selectedDocumentIds() { Set<String> replaced = new LinkedHashSet<>(selected.get(BranchType.DOCUMENT)); for (int id:derivedDocuments.keySet()) replaced.add(Integer.toString(id)); return Collections.unmodifiableSet(replaced); }
    public List<GroupDetails> groups() { return new ArrayList<>(groups.values()); }
    public GroupDetails group(int id) { return groups.get(id); }
    @Override public GroupsDB groupsDb() { return groupsDb; }

    private boolean visibleGroup(int id, Set<Integer> path) {
        if (id == 0) return true;
        Map<String,Object> row = groupRows.get(id);
        if (row == null) return false;
        if (!path.add(id)) throw new IllegalStateException("Cycle in branch folder tree");
        String domain = Objects.toString(row.get("domain_name"),"");
        if (!domain.isEmpty() && !"default".equals(domain) && !domain.equals(context.domainName())) return false;
        if (inTrash(id,groupRows)) return false;
        return visibleGroup(id(row,"parent_group_id"),path);
    }

    private static boolean inTrash(int id, Map<Integer,Map<String,Object>> rows) {
        String trash = Prop.getInstance(Constants.getString("defaultLanguage")).getText("config.trash_dir");
        StringBuilder path = new StringBuilder(); Set<Integer> seen = new HashSet<>();
        while (id > 0 && seen.add(id)) {
            Map<String,Object> row = rows.get(id); if (row == null) break;
            path.insert(0,"/"+Objects.toString(row.get("group_name"),"")); id = id(row,"parent_group_id");
        }
        return DB.internationalToEnglish(path.toString()).toLowerCase(Locale.ROOT)
            .contains(DB.internationalToEnglish(trash).toLowerCase(Locale.ROOT));
    }

    private Map<String,Object> derived(Map<String,Object> row) throws SQLException { return derived(row,false,false); }

    /** The folder move may already be public when an inherited page resumes. */
    Map<String,Object> inheritedLocation(Map<String,Object> live) throws SQLException {
        var location=derived(live,true,false);
        location.remove("data_asc");
        return location;
    }

    private Map<String,Object> derived(Map<String,Object> row, boolean movedDocument, boolean newPage) throws SQLException {
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("external_link",row.get("external_link"));
        result.put("data_asc", DB.internationalToEnglish(org.jsoup.Jsoup.parse(Objects.toString(row.get("data"),"")).text()).toLowerCase(Locale.ROOT));
        int[] roots = groupsDb.getRootGroupIds(id(row,"group_id"));
        for (int level=1;level<=3;level++) result.put("root_group_l"+level,roots[level-1] > 0 ? roots[level-1] : null);
        try (var rs = BranchRows.result(row)) {
            DocDetails doc = DocDB.getDocDetails(rs,false,true);
            if (movedDocument || changedAncestor(doc.getGroupId(), false)) prepareInheritedUrl(doc);
            doc.setVirtualPath(DocDB.resolvePageUrl(doc, groupsDb, newPage));
            result.put("virtual_path", doc.getVirtualPath());
            result.put("file_name", groupsDb.getDocumentFileName(doc.getGroupId()));
        }
        return result;
    }

    @Override public DocDetails document(int id, boolean noData) {
        if (id <= 0) return null;
        BranchSql.Fragment source = noData ? BranchSql.documentSource(this, "d", METADATA_COLUMNS) : documentSource();
        boolean editor=context.mode()==BranchContext.Mode.ADMIN;
        String rawColumns=editor ? BranchFields.DOCUMENT.supported().stream().map(column -> ",live_doc."+column+" AS src_"+column).collect(java.util.stream.Collectors.joining()) : "";
        try (Connection connection = DBPool.getConnection(); PreparedStatement statement = connection.prepareStatement(
            "SELECT "+documentColumns("d",noData)+rawColumns+",u.title AS u_title,u.first_name,u.last_name,u.email,u.photo FROM "+source.sql()+" LEFT JOIN users u ON u.user_id=d.author_id"+(editor?" LEFT JOIN documents live_doc ON live_doc.doc_id=d.doc_id":"")+" WHERE d.doc_id=?")) {
            int index = source.bind(statement,1); statement.setInt(index,id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                DocDetails doc = DocDB.getDocDetails(result, noData);
                editorHash(doc, result);
                doc.setVirtualPath(DocDB.resolvePageUrl(doc, groupsDb, false));
                return doc;
            }
        } catch (SQLException ex) { throw new IllegalStateException("Cannot load branch document",ex); }
    }

    /** Hash the actual row behind the displayed fields, never a later, independently fetched version. */
    private void editorHash(DocDetails doc,ResultSet result) throws SQLException {
        if(context.mode()!=BranchContext.Mode.ADMIN) return;
        Map<String,Object> row=workRows(BranchType.DOCUMENT).stream()
            .filter(workRow -> !BranchStore.followsLive(workRow) && id(workRow,"doc_id")==doc.getDocId()).findFirst().orElse(null);
        if(row==null) {
            row=new LinkedHashMap<>();
            // Direct LIVE columns keep their physical JDBC types; UNION parameters can coerce them.
            for(String column:BranchFields.DOCUMENT.supported()) row.put(column,BranchStore.readColumn(result,result.findColumn("src_"+column),column));
        }
        DocEditorFields fields=new DocEditorFields();
        fields.setBranchHash(BranchDocumentMapper.snapshot(row).hash());
        doc.setEditorFields(fields);
    }

    String groupHash(int id) {
        Map<String,Object> row=groupRows.get(id);
        if(row==null) throw new IllegalStateException("Folder is absent from the displayed tree");
        return BranchGroupMapper.snapshot(row).hash();
    }

    public List<DocDetails> documents() { return documents(false); }
    @Override public List<DocDetails> documents(boolean noData) {
        BranchSql.Fragment source = noData ? BranchSql.documentSource(this, "d", METADATA_COLUMNS) : documentSource();
        try (Connection connection = DBPool.getConnection(); PreparedStatement statement = connection.prepareStatement(
            "SELECT "+documentColumns("d",noData)+",u.title AS u_title,u.first_name,u.last_name,u.email,u.photo FROM "+source.sql()+" LEFT JOIN users u ON u.user_id=d.author_id ORDER BY d.doc_id")) {
            source.bind(statement,1); List<DocDetails> result = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    DocDetails doc = DocDB.getDocDetails(rows, noData);
                    doc.setVirtualPath(DocDB.resolvePageUrl(doc, groupsDb, false));
                    result.add(doc);
                }
            }
            return result;
        } catch (SQLException ex) { throw new IllegalStateException("Cannot list branch documents",ex); }
    }

    DocDetails metadataDocument(int id) { return metadata.get(id); }
    Collection<DocDetails> metadataDocuments() { return Collections.unmodifiableCollection(metadata.values()); }
    @Override public PageLinks links() { return links; }
    /** Resolves editor input against this view's tree. */
    public void normalizeUrl(DocDetails doc) { doc.setVirtualPath(DocDB.resolvePageUrl(doc, groupsDb, true)); }
    public int docIdFromUrl(String path) { return links.docIdFromUrl(path); }
    public String docLink(int id) { return links.docLink(id); }

    @Override public String domainName() { return context.domainName(); }

    @Override public BranchSql.Fragment documentSource() {
        return BranchSql.documentSource(this, "d", BranchSql.DOCUMENT_COLUMNS);
    }

    private static void prepareInheritedUrl(DocDetails doc) {
        String input = sk.iway.iwcm.editor.service.WebpagesService.getRegeneratedVirtualPathInput(doc,true);
        if (input != null) doc.setVirtualPath(input);
    }

    private static final List<String> METADATA_COLUMNS = BranchFields.DOCUMENT.columns().stream()
        .filter(column -> !column.equals("data") && !column.equals("data_asc")).toList();

    private static String documentColumns(String alias,boolean noData) {
        String prefix = alias.isEmpty() ? "" : alias+".";
        return BranchFields.DOCUMENT.columns().stream().map(column -> noData && ("data".equals(column) || "data_asc".equals(column))
            ? "NULL AS "+column : prefix+column).collect(java.util.stream.Collectors.joining(","));
    }

    private List<Map<String,Object>> read(Connection connection,String sql,boolean branch) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (branch) statement.setLong(1,context.branchId());
            try (ResultSet result = statement.executeQuery()) {
                List<Map<String,Object>> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(BranchPublishRows.row(result));
                }
                return rows;
            }
        }
    }
    private static int id(Map<String,?> row,String name) { Object value=row.get(name); return value instanceof Number number?number.intValue():0; }
}
