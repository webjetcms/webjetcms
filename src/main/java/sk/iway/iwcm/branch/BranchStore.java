package sk.iway.iwcm.branch;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.PkeyGenerator;
import sk.iway.iwcm.i18n.Prop;

/**
 * Internal P02 storage operations for trusted services/fixtures, not an editor API.
 * Callers must authorize content and normalize URLs/references before supplying a row.
 * All row writes use one JDBC connection and increment the package revision.
 */
public final class BranchStore {
    /** Distinguishes a genuine concurrent edit from other storage or validation failures. */
    static final class StaleContentException extends IllegalStateException {
        StaleContentException(String source) { super(source+" changed; reload the object"); }
    }

    @FunctionalInterface interface Connections { Connection open() throws SQLException; }
    private final Connections connections;
    public BranchStore() { this(DBPool::getConnection); }
    BranchStore(Connections connections) { this.connections = connections; }

    /** Reserves the native LIVE identity and persists WORK before returning it. */
    Map<String, Object> create(BranchContext context, BranchType type, Map<String, ?> values) throws SQLException {
        if (type == BranchType.FILE) throw new IllegalArgumentException("Use putFile for file identities");
        return write(context, connection -> create(connection, context, type, values));
    }

    Map<String,Object> create(Connection connection, BranchContext context, BranchType type, Map<String,?> values) throws SQLException {
        int id = type == BranchType.MEDIA ? Math.toIntExact(PkeyGenerator.getNextValueAsLongStrict("media")) : reserveNative(connection, type);
        Map<String, Object> row = new LinkedHashMap<>(values);
        row.put(type.idColumn(), id);
        if (type == BranchType.MEDIA && !"documents".equals(row.get("media_fk_table_name")))
            throw new IllegalArgumentException("Only document-owned media are supported");
        BranchSnapshot snapshot = snapshot(type, row);
        insertWork(connection, context, type, row, BranchSnapshot.absent(), snapshot, "UPSERT");
        return readWork(connection, context.branchId(), type, id).orElseThrow();
    }

    /** Captures BASE once, rejects a stale first edit, and preserves BASE on subsequent edits. */
    Map<String, Object> put(BranchContext context, BranchType type, int id, Map<String, ?> values,
            String expectedHash, boolean delete) throws SQLException {
        if (type == BranchType.FILE || id <= 0) throw new IllegalArgumentException("Invalid content identity");
        return write(context, connection -> put(connection, context, type, id, values, expectedHash, delete));
    }

    Map<String,Object> put(Connection connection, BranchContext context, BranchType type, int id, Map<String,?> values, String expectedHash, boolean delete) throws SQLException {
        Optional<Map<String, Object>> existing = readEditableWork(connection, context.branchId(), type, id);
        BranchSnapshot base;
        if (existing.isPresent()) {
            Map<String, Object> old = existing.get();
            BranchSnapshot oldWork = "DELETE".equals(old.get("operation")) ? deletedSnapshot(type, old) : snapshot(type, old);
            if (!oldWork.hash().equals(expectedHash)) throw new StaleContentException("WORK");
            base = BranchSnapshot.fromJson((String)old.get("base_snapshot"));
        } else {
            Map<String, Object> live = readLive(connection, type, id).orElseThrow(() -> new IllegalStateException("LIVE object is absent"));
            base = snapshot(type, live);
            if (!base.hash().equals(expectedHash)) throw new StaleContentException("LIVE");
        }
        Map<String, Object> row = new LinkedHashMap<>(values);
        row.put(type.idColumn(), id);
        if (delete && base.state() == BranchSnapshot.State.ABSENT)
            throw new IllegalArgumentException("Remove a new working item instead of storing a DELETE over ABSENT");
        BranchSnapshot work = delete ? deletedSnapshot(type,row) : snapshot(type,row);
        insertWork(connection, context, type, row, base, work, delete ? "DELETE" : "UPSERT");
        return readWork(connection,context.branchId(),type,id).orElseThrow();
    }

    /** Persists fixture/service file metadata; P05 adds staging bytes and editor authorization. */
    Map<String, Object> putFile(BranchContext context, String logicalPath, String kind, BranchSnapshot base,
            String workContentHash, Long sizeBytes, String mimeType, boolean delete) throws SQLException {
        String path = BranchFilePaths.normalize(logicalPath);
        if (!"FILE".equals(kind) && !"DIRECTORY".equals(kind)) throw new IllegalArgumentException("Invalid entry kind");
        if ("DIRECTORY".equals(kind) && (delete || workContentHash != null || sizeBytes != null || mimeType != null))
            throw new IllegalArgumentException("Directories support only a marker UPSERT without binary metadata");
        if ("FILE".equals(kind) && !delete && (sizeBytes == null || sizeBytes < 0))
            throw new IllegalArgumentException("Missing file byte size");
        if (delete && base.state() == BranchSnapshot.State.ABSENT)
            throw new IllegalArgumentException("Remove a new working file instead of storing DELETE over ABSENT");
        if (base.state() != BranchSnapshot.State.ABSENT && !path.equals(base.fields().get("logical_path")))
            throw new IllegalArgumentException("File BASE must belong to the same normalized path");
        if (delete && "DIRECTORY".equals(base.fields().get("entry_kind")))
            throw new IllegalArgumentException("Directory deletion is not supported");
        return write(context, connection -> putFile(connection,context,path,kind,base,workContentHash,sizeBytes,mimeType,delete));
    }

    /** Updates one logical file while retaining the original BASE and internal identity. */
    Map<String,Object> putFile(Connection connection, BranchContext context, String path, String kind,
            BranchSnapshot base, String workContentHash, Long sizeBytes, String mimeType, boolean delete) throws SQLException {
        String galleryPath = "DIRECTORY".equals(kind) ? path : path.substring(0,path.lastIndexOf('/'));
        if (sk.iway.iwcm.gallery.GalleryDB.isGalleryFolder(galleryPath))
            throw new IllegalArgumentException("Gallery paths are read-only");
        Optional<Map<String,Object>> old=readWork(connection,context.branchId(),BranchType.FILE,path);
        if(old.isPresent() && followsLive(old.get())) {
            // Old saved MAIN choices still have a private BASE file. Give the new edit its own staging directory.
            deleteWork(connection,context.branchId(),BranchType.FILE,((Number)old.get().get("row_id")).longValue());
            old=Optional.empty();
        }
        if(old.isPresent()) base=BranchSnapshot.fromJson((String)old.get().get("base_snapshot"));
        if("DIRECTORY".equals(kind) && ("FILE".equals(base.fields().get("entry_kind"))
                ||old.isPresent()&&"FILE".equals(old.get().get("entry_kind"))))
            throw new IllegalArgumentException("A file identity cannot be replaced with a directory marker");
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("branch_id",context.branchId()); row.put("operation",delete ? "DELETE" : "UPSERT");
        row.put("base_exists",base.state()!=BranchSnapshot.State.ABSENT); row.put("base_snapshot",base.json()); row.put("base_hash",base.hash());
        row.put("updated_by",context.userId());row.put("updated_at",Timestamp.from(Instant.now()));row.put("apply_state","PENDING");
        row.put("logical_path",path);row.put("entry_kind",kind);row.put("path_key",BranchFilePaths.key(path));
        row.put("base_content_hash",base.fields().get("content_hash"));row.put("work_content_hash",delete ? null : workContentHash);
        row.put("size_bytes",sizeBytes);row.put("mime_type",mimeType);
        if(old.isEmpty()) insert(connection,"branch_files",row);
        else {
            for(String decision:List.of("resolved_snapshot","resolved_choice","resolved_live_hash","resolved_work_hash","apply_phase","applied_hash","apply_error")) row.put(decision,null);
            String assignments=String.join(",",row.keySet().stream().map(name->name+"="+parameter(name)).toList());
            try(PreparedStatement statement=connection.prepareStatement("UPDATE branch_files SET "+assignments+" WHERE row_id=?")) {
                int index = bind(statement, row);
                statement.setLong(index,((Number)old.get().get("row_id")).longValue());statement.executeUpdate();
            }
        }
        return readWork(connection,context.branchId(),BranchType.FILE,path).orElseThrow();
    }

    void remove(Connection connection, BranchContext context, BranchType type, int id, String expectedHash) throws SQLException {
        Map<String,Object> row = readWork(connection,context.branchId(),type,id).orElseThrow(() -> new IllegalStateException("No working change"));
        BranchChange change = change(type,row);
        if (!change.work().hash().equals(expectedHash)) throw new StaleContentException("WORK");
        if (type == BranchType.DOCUMENT && change.base().state() == BranchSnapshot.State.ABSENT
                && hasPageMedia(connection, context.branchId(), id)) {
            throw new IllegalStateException(Prop.getInstance().getText("branches.editor.removePageMediaFirst", Integer.toString(id)));
        }
        deleteWork(connection,context.branchId(),type,change.rowId());
    }

    static void deleteWork(Connection connection,long branchId,BranchType type,long rowId) throws SQLException {
        try (var statement=connection.prepareStatement("DELETE FROM "+type.workTable()+" WHERE branch_id=? AND row_id=?")) {
            statement.setLong(1,branchId);
            statement.setLong(2,rowId);
            if (statement.executeUpdate()!=1) throw new StaleContentException("WORK");
        }
    }

    private static boolean hasPageMedia(Connection connection, long branchId, int docId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM branch_media WHERE branch_id=? AND media_fk_id=?")) {
            statement.setLong(1, branchId);
            statement.setInt(2, docId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        }
    }

    <T> T write(BranchContext context, Work<T> work) throws SQLException {
        if (context.mode() != BranchContext.Mode.ADMIN || context.branchId() <= 0 || context.userId() <= 0)
            throw new IllegalArgumentException("An explicit ADMIN branch context is required");
        BranchReadiness.requireInstalled();
        try (Connection connection = connections.open()) {
            BranchReadiness.verifyWriter(connection);
            connection.setAutoCommit(false);
            boolean completed = false;
            try {
                try (PreparedStatement statement = connection.prepareStatement(
                        BranchSql.lockedSelect("state","branches","id=? AND domain_id=?"))) {
                    statement.setLong(1, context.branchId()); statement.setInt(2, context.domainId());
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next() || !"DRAFT".equals(result.getString(1))) throw new IllegalStateException("Package is absent or not editable");
                    }
                }
                T result = work.apply(connection);
                try (PreparedStatement statement = connection.prepareStatement("UPDATE branches SET revision=revision+1,updated_by=?,updated_at=? WHERE id=?")) {
                    statement.setInt(1,context.userId()); statement.setTimestamp(2,Timestamp.from(Instant.now())); statement.setLong(3,context.branchId()); statement.executeUpdate();
                }
                connection.commit();
                completed = true;
                return result;
            } catch (SQLException | RuntimeException ex) {
                try { connection.rollback(); completed = true; }
                catch (SQLException rollback) {
                    ex.addSuppressed(rollback);
                    try { connection.abort(Runnable::run); } catch (SQLException abort) { ex.addSuppressed(abort); }
                }
                throw ex;
            } finally { if (completed && !connection.isClosed()) connection.setAutoCommit(true); }
        }
    }

    @FunctionalInterface interface Work<T> { T apply(Connection connection) throws SQLException; }

    static int reserveNative(Connection connection, BranchType type) throws SQLException {
        if (connection.getAutoCommit()) throw new SQLException("Reservation requires a transaction");
        if (type != BranchType.DOCUMENT && type != BranchType.GROUP)
            throw new IllegalArgumentException("No native allocator for " + type);
        if ("PostgreSQL".equals(connection.getMetaData().getDatabaseProductName())) {
            try (PreparedStatement statement = connection.prepareStatement("SELECT nextval(pg_get_serial_sequence(?, ?)::regclass)")) {
                statement.setString(1, type.liveTable());
                statement.setString(2, type.idColumn());
                try (ResultSet result = statement.executeQuery()) { return reservedId(result); }
            }
        }
        if ("Oracle".equals(connection.getMetaData().getDatabaseProductName())) {
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT S_" + type.liveTable() + ".NEXTVAL FROM dual")) {
                return reservedId(result);
            }
        }
        // SQL Server releases the placeholder lock at the savepoint but consumes the IDENTITY.
        java.sql.Savepoint reservation = Constants.DB_TYPE == Constants.DB_MSSQL ? connection.setSavepoint() : null;
        int id = insertTechnicalRow(connection, type, null);
        if (reservation != null) {
            connection.rollback(reservation);
            return id;
        }
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM "+type.liveTable()+" WHERE "+type.idColumn()+"=?")) {
            statement.setInt(1,id);
            if (statement.executeUpdate()!=1) throw new SQLException("Technical reservation row disappeared");
        }
        return id;
    }

    /** Minimal LIVE values for allocation and privilege probes. Never copy editor input into these rows. */
    private static Map<String,Object> technicalRow(BranchType type) {
        Map<String,Object> row = new LinkedHashMap<>();
        // Oracle treats an empty string as NULL in the mandatory name columns.
        String name = Constants.DB_TYPE == Constants.DB_ORACLE ? "probe" : "";
        switch (type) {
            case DOCUMENT -> {
                row.put("title", name);
                row.put("navbar", name);
                row.put("data", "");
                row.put("data_asc", "");
                row.put("available", false);
                row.put("searchable", false);
                row.put("show_in_menu", false);
                row.put("cacheable", false);
                if (Constants.DB_TYPE == Constants.DB_ORACLE || Constants.DB_TYPE == Constants.DB_MSSQL)
                    row.put("date_created", Timestamp.from(Instant.now()));
                if (Constants.DB_TYPE == Constants.DB_MSSQL) {
                    row.put("author_id", 0);
                    row.put("temp_id", 0);
                    row.put("sort_priority", 0);
                }
            }
            case GROUP -> {
                row.put("group_name", name);
                row.put("internal", true);
                if (Constants.DB_TYPE == Constants.DB_MSSQL) {
                    row.put("parent_group_id", 0);
                    row.put("sort_priority", 0);
                }
            }
            default -> throw new IllegalArgumentException("No technical row for " + type);
        }
        return row;
    }

    /** Allocates a generated key, or probes an explicit key using the publication session settings. */
    static int insertTechnicalRow(Connection connection, BranchType type, Integer id) throws SQLException {
        Map<String,Object> row = technicalRow(type);
        if (id != null) {
            row.put(type.idColumn(), id);
            if (Constants.DB_TYPE != Constants.DB_ORACLE) {
                BranchRowWriter.insertReserved(connection, type, row);
                return id;
            }
        }
        String sql = insertSql(type.liveTable(), row);
        try (PreparedStatement statement = Constants.DB_TYPE == Constants.DB_ORACLE
                ? connection.prepareStatement(sql, new String[]{type.idColumn().toUpperCase(java.util.Locale.ROOT)})
                : connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, row);
            statement.executeUpdate();
            try (ResultSet result = statement.getGeneratedKeys()) { return reservedId(result); }
        }
    }

    private static int reservedId(ResultSet result) throws SQLException {
        if (!result.next()) throw new SQLException("Native identity was not returned");
        long id = result.getLong(1);
        if (result.wasNull()) throw new SQLException("Missing sequence for the LIVE identity");
        if (id <= 0 || id > Integer.MAX_VALUE) throw new SQLException("Content ID range exhausted");
        return (int)id;
    }

    private static void insertWork(Connection connection, BranchContext context, BranchType type, Map<String, ?> row,
            BranchSnapshot base, BranchSnapshot work, String operation) throws SQLException {
        Map<String, Object> columns = new LinkedHashMap<>();
        columns.put("branch_id",context.branchId()); columns.put("operation",operation);
        columns.put("base_exists",base.state()!=BranchSnapshot.State.ABSENT);
        columns.put("base_snapshot",base.json()); columns.put("base_hash",base.hash());
        columns.put("updated_by",context.userId()); columns.put("updated_at",Timestamp.from(Instant.now()));
        columns.put("apply_state","PENDING");
        for (String column:BranchFields.forType(type).columns()) {
            if (!row.containsKey(column)) throw new IllegalArgumentException("Missing typed field " + column);
            Object value = row.get(column);
            if (value instanceof java.util.Date date && !(value instanceof Timestamp)) value = new Timestamp(date.getTime());
            columns.put(column,"perex_group".equals(column) ? BranchFields.idTokens(value) : value);
        }
        if (type == BranchType.DOCUMENT && row.containsKey("multigroup_hash")) columns.put("multigroup_hash", row.get("multigroup_hash"));
        if (type==BranchType.MEDIA) columns.put("group_ids_snapshot",BranchFields.normalizedIds(row.get("group_ids_snapshot")).toString());
        Object key = row.get(type.idColumn());
        Optional<Map<String, Object>> old = readWork(connection,context.branchId(),type,key);
        if (old.isEmpty()) insert(connection,type.workTable(),columns);
        else {
            for (String decision : List.of("resolved_snapshot","resolved_choice","resolved_live_hash","resolved_work_hash","apply_phase","applied_hash","apply_error")) columns.put(decision,null);
            String assignments = String.join(",",columns.keySet().stream().map(name -> name+"="+parameter(name)).toList());
            try (PreparedStatement statement = connection.prepareStatement("UPDATE "+type.workTable()+" SET "+assignments+" WHERE row_id=?")) {
                int index = bind(statement, columns);
                statement.setLong(index,((Number)old.get().get("row_id")).longValue());statement.executeUpdate();
            }
        }
    }

    static void insert(Connection connection,String table,Map<String, ?> columns) throws SQLException {
        try (PreparedStatement statement=connection.prepareStatement(insertSql(table, columns))) {
            bind(statement, columns);
            statement.executeUpdate();
        }
    }

    private static String insertSql(String table, Map<String,?> columns) {
        String names = String.join(",", columns.keySet());
        String placeholders = String.join(",", columns.keySet().stream().map(BranchStore::parameter).toList());
        return "INSERT INTO " + table + " (" + names + ") VALUES (" + placeholders + ")";
    }

    // LIVE and history require a LOB locator even for a page with no searchable text.
    static String parameter(String column) {
        return Constants.DB_TYPE == Constants.DB_ORACLE && ("data".equals(column) || "data_asc".equals(column))
            ? "NVL(?,EMPTY_CLOB())" : "?";
    }

    static int bind(PreparedStatement statement, Map<String, ?> columns) throws SQLException {
        int index = 1;
        for (var entry : columns.entrySet()) {
            bind(statement, index++, entry.getKey(), entry.getValue());
        }
        return index;
    }

    static void bind(PreparedStatement statement, int index, String column, Object value) throws SQLException {
        if (Constants.DB_TYPE == Constants.DB_ORACLE && ORACLE_CLOBS.contains(column)) {
            if (value == null || "".equals(value)) statement.setNull(index, java.sql.Types.CLOB);
            else statement.setClob(index, new java.io.StringReader((String)value));
        } else statement.setObject(index, value);
    }

    private static final java.util.Set<String> ORACLE_CLOBS = java.util.Set.of("data", "data_asc", "html_head", "html_data",
        "base_snapshot", "resolved_snapshot", "group_ids_snapshot", "apply_error", "description", "last_error",
        "media_info_sk", "media_info_cz", "media_info_de", "media_info_en", "acknowledged_page_plans");

    static Optional<Map<String, Object>> readLive(Connection connection,BranchType type,int id) throws SQLException {
        Optional<Map<String, Object>> row=read(connection,type.liveTable(),type.idColumn(),id,null);
        if (type==BranchType.MEDIA && row.isPresent()) {
            List<Integer> groups=new ArrayList<>();
            try (PreparedStatement statement=connection.prepareStatement("SELECT media_group_id FROM media_group_to_media WHERE media_id=? ORDER BY media_group_id")) {
                statement.setInt(1,id); try (ResultSet result=statement.executeQuery()) {while (result.next())groups.add(result.getInt(1));}
            }
            row.get().put("group_ids_snapshot",groups.toString());
        }
        return row;
    }

    static boolean followsLive(Map<String,?> row) {
        return "LIVE".equals(row.get("resolved_choice"));
    }

    static boolean hasChangedAncestor(Connection c,long id,BranchType type,BranchSnapshot live) throws SQLException {
        return hasChangedAncestor(c,id,type,live,false);
    }

    private static boolean hasChangedAncestor(Connection c,long id,BranchType type,BranchSnapshot live,boolean urlOnly) throws SQLException {
        if (live.state()!=BranchSnapshot.State.ACTIVE || (type!=BranchType.DOCUMENT && type!=BranchType.GROUP)) return false;
        int parent=BranchMergeService.number(live.fields(),type==BranchType.DOCUMENT ? "group_id" : "parent_group_id");
        for (int ancestor:new BranchPermissionRows(c,id).liveAncestors(parent).keySet()) {
            var group=read(c,BranchType.GROUP.workTable(),"group_id",ancestor,id);
            if (group.isEmpty() || followsLive(group.get())) continue;
            var move=BranchStore.change(BranchType.GROUP,group.get());
            if (move.operation()!=BranchChange.Operation.UPSERT) continue;
            var base=move.base().fields();
            var work=move.work().fields();
            if (BranchGroupMapper.pathChanged(base,work)) return true;
            if (!urlOnly && (!Objects.equals(base.get("group_name"),work.get("group_name"))
                    || (type==BranchType.DOCUMENT && !Objects.equals(base.get("default_doc_id"),work.get("default_doc_id"))))) return true;
        }
        return false;
    }

    /** Older editors copied untouched descendants when saving a structural folder change.
     * A page saved in its own editor also changes its author/date or other supported content.
     * Keep explicit choices, custom URL edits and already claimed publication targets intact.
     */
    static void recognizeLegacyLocation(Connection c,long branchId,BranchType type,Map<String,Object> row) throws SQLException {
        if ((type!=BranchType.DOCUMENT && type!=BranchType.GROUP) || !"UPSERT".equals(row.get("operation"))
                || row.get("resolved_choice")!=null || row.get("resolved_snapshot")!=null) return;
        var change=change(type,row);
        if (change.base().state()!=BranchSnapshot.State.ACTIVE) return;
        var fields=new LinkedHashMap<>(change.work().fields());
        if (type==BranchType.DOCUMENT && (Boolean.TRUE.equals(fields.get("url_inherit_group"))
                || Boolean.TRUE.equals(fields.get("generate_url_from_title"))))
            fields.put("virtual_path",change.base().fields().get("virtual_path"));
        boolean urlChanged=!Objects.equals(change.work().fields().get("virtual_path"),change.base().fields().get("virtual_path"));
        if (!fields.equals(change.base().fields()) || !hasChangedAncestor(c,branchId,type,change.base(),urlChanged)) return;
        row.put("resolved_choice","LIVE");
        row.put("resolved_live_hash",change.base().hash());
        row.put("resolved_work_hash",change.work().hash());
    }

    /** A fresh edit after choosing MAIN captures today's production content as its BASE. */
    static Optional<Map<String,Object>> readEditableWork(Connection connection,long branchId,BranchType type,Object key) throws SQLException {
        return readWork(connection,branchId,type,key).filter(row -> !followsLive(row));
    }

    static Optional<Map<String, Object>> readWork(Connection connection,long branchId,BranchType type,Object key) throws SQLException {
        if (type == BranchType.FILE) {
            String path = (String) key;
            var file = read(connection,type.workTable(),"path_key",BranchFilePaths.key(path),branchId);
            if (file.isPresent() && !path.equals(file.get().get("logical_path")))
                throw new IllegalStateException("Working file path does not match its key");
            return file;
        }
        Object identity = key instanceof String text ? Integer.valueOf(text) : key;
        var row=read(connection,type.workTable(),type.idColumn(),identity,branchId);
        if (row.isPresent()) recognizeLegacyLocation(connection,branchId,type,row.get());
        return row;
    }

    private static Optional<Map<String, Object>> read(Connection connection,String table,String key,Object value,Long branchId) throws SQLException {
        try (PreparedStatement statement=connection.prepareStatement("SELECT * FROM "+table+" WHERE "+key+"=?"+(branchId==null?"":" AND branch_id=?"))) {
            statement.setObject(1,value); if (branchId!=null) statement.setLong(2,branchId);
            try (ResultSet result=statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                return Optional.of(BranchPublishRows.row(result));
            }
        }
    }

    /** MariaDB TINYINT(1) enum values such as -1 must not become Boolean true. */
    static Object readColumn(ResultSet result,int index,String name)throws SQLException {
        if (Constants.DB_TYPE == Constants.DB_MYSQL && java.util.Set.of("menu_type","logged_menu_type","follow_links","show_in_navbar","show_in_sitemap","logged_show_in_navbar","logged_show_in_sitemap").contains(name)) {
            int value=result.getInt(index);return result.wasNull()?null:value;
        }
        if (Constants.DB_TYPE == Constants.DB_ORACLE || Constants.DB_TYPE == Constants.DB_MSSQL) {
            int type = result.getMetaData().getColumnType(index);
            if (Constants.DB_TYPE == Constants.DB_ORACLE) {
                if ("base_exists".equals(name)) return result.getBoolean(index);
                if (type == java.sql.Types.DATE || type == java.sql.Types.TIMESTAMP) return result.getTimestamp(index);
            }
            if (type == java.sql.Types.CLOB || type == java.sql.Types.NCLOB || type == java.sql.Types.LONGVARCHAR || type == java.sql.Types.LONGNVARCHAR)
                return result.getString(index);
        }
        return result.getObject(index);
    }

    /** Converts a typed row to the common comparison envelope without a handler registry. */
    static BranchChange change(BranchType type, Map<String, ?> row) {
        BranchSnapshot base = BranchSnapshot.fromJson((String)row.get("base_snapshot"));
        if (!base.hash().equals(row.get("base_hash"))) throw new IllegalStateException("Corrupt BASE snapshot");
        BranchChange.Operation operation = BranchChange.Operation.valueOf((String)row.get("operation"));
        BranchSnapshot work;
        if (operation == BranchChange.Operation.DELETE) work = deletedSnapshot(type,row);
        else if (type == BranchType.FILE) work = BranchSnapshot.file(BranchSnapshot.State.ACTIVE,
            (String)row.get("logical_path"),(String)row.get("entry_kind"),(String)row.get("work_content_hash"));
        else work = snapshot(type,row);
        BranchDecision.StoredChoice choice = row.get("resolved_choice") == null ? null : new BranchDecision.StoredChoice(
            BranchDecision.Source.valueOf((String)row.get("resolved_choice")),
            (String)row.get("resolved_live_hash"),(String)row.get("resolved_work_hash"));
        String key = type == BranchType.FILE ? (String)row.get("logical_path") : String.valueOf(((Number)row.get(type.idColumn())).intValue());
        return new BranchChange(((Number)row.get("branch_id")).longValue(),((Number)row.get("row_id")).longValue(),type,key,operation,base,work,choice);
    }

    static BranchSnapshot deletedSnapshot(BranchType type, Map<String, ?> row) {
        return switch (type) {
            case DOCUMENT -> BranchDocumentMapper.snapshot(row,BranchSnapshot.State.TRASH);
            case GROUP -> BranchGroupMapper.snapshot(row,BranchSnapshot.State.TRASH);
            case MEDIA, FILE -> BranchSnapshot.absent();
        };
    }

    static BranchSnapshot snapshot(BranchType type, Map<String, ?> row) {
        return switch (type) {
            case DOCUMENT -> BranchDocumentMapper.snapshot(row);
            case GROUP -> BranchGroupMapper.snapshot(row);
            case MEDIA -> BranchMediaMapper.snapshot(row,row.get("group_ids_snapshot"));
            case FILE -> throw new IllegalArgumentException("File snapshot uses its logical path and byte hash");
        };
    }
}
