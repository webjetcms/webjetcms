package sk.iway.iwcm.doc;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.admin.jstree.JsTreeItem;
import sk.iway.iwcm.admin.jstree.JsTreeItemState;
import sk.iway.iwcm.admin.settings.AdminSettingsService;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.structuremirroring.GroupMirroringServiceV9;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.doc.mirroring.dto.MirroringDTO;
import sk.iway.iwcm.doc.mirroring.rest.MirroringService;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.rest.WebPagesListener;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

@SuppressWarnings("java:S6204")
@Service
public class GroupsTreeService {

    /**
     *
     * @param user
     * @param id - id priecinka
     * @param showPages - ak je true, vratia sa v zozname aj web stranky
     * @param click - typ zobrazenia/filtrovania
     * @param requestedDomain - pozadovana domena pre filtrovanie alebo NULL pre filter podla aktualne nastavenej domeny
     * @param request
     * @return
     */
    public List<JsTreeItem> getItems(Identity user, int id, boolean showPages, String click, String requestedDomain, HttpServletRequest request) {
        return getItems(user, id, showPages, click, requestedDomain, request, GroupsTreeScope.ordinary());
    }

    public List<JsTreeItem> getItems(Identity user, int id, boolean showPages, String click, String requestedDomain, HttpServletRequest request, GroupsTreeScope scope) {
        GroupsDB groupsDB = GroupsDB.getInstance();
        DocDB docDB = DocDB.getInstance();
        int idOriginal = id;

        String treeSearchValue = Tools.getStringValue(request.getParameter("treeSearchValue"), null);
        if (id < 1 && !(isSystemRequested(click) && Constants.getBoolean("templatesUseRecursiveSystemFolder"))) {
            GroupDetails tabRoot = getTabRoot(click);
            if (tabRoot != null) id = tabRoot.getGroupId();
        }

        List<JsTreeItem> items = new ArrayList<>();
        GroupDetails group = groupsDB.getGroup(id);
        if (group == null && id != 0) return items;
        if (!scope.isVisible(group, user)) return items;
        final int groupDefaultDocId = (group != null) ? group.getDefaultDocId() : -1;

        boolean parentEditable = GroupsDB.isGroupEditable(user, id);

        List<GroupDetails> groups = getGroups(id, treeSearchValue, request);

        boolean writableOnly = Tools.getBooleanValue(request.getParameter("writableOnly"), false);
        final boolean checkGroupsPerms = writableOnly || !scope.canSeeAllGroups();
        if (checkGroupsPerms) groups = filterByPerms(groups, user);
        groups = groups.stream().filter(g -> scope.isVisible(g, user)).collect(Collectors.toList());

        if (click.contains("alldomains")==false || requestedDomain!=null) groups = filterByDomain(groups, requestedDomain);

        GroupDetails domainRootGroup = null;
        String domainFilesPrefix = "";
        if (Constants.getBoolean("enableStaticFilesExternalDir"))
        {
            int domainId = CloudToolsForCore.getDomainId();
            domainRootGroup = GroupsDB.getInstance().getGroup(domainId);
            domainFilesPrefix =  "/" + domainRootGroup.getGroupName();
        }

        if (click.contains("filter-system-trash")) {
            groups = filterSystem(groups);
            //filter Full text Index folder /files
            groups = filterFullPath(groups, "/files");

            if (Constants.getBoolean("enableStaticFilesExternalDir") && domainRootGroup!=null)
            {
                // /files adresar vytvarame v domenovom foldri
                groups = filterFullPath(groups, domainFilesPrefix + "/files");
            }
        }

        List<JsTreeItem> filteredFilesGroupsTree = new ArrayList<>();
        if (isSystemRequested(click)) {
            if (group!=null && (group.getFullPath().startsWith("/files") || group.getFullPath().startsWith(domainFilesPrefix+"/files"))) {
                //if it's /files/something OR /Jet Portal 4/files/something then do not filter and show all groups by requested parent folder
            } else {
                if (Constants.getBoolean("templatesUseRecursiveSystemFolder")) {
                    groups = filterOnlyWithSystemChilds(groups, groupsDB);
                }
                groups = filterTrash(groups);

                //add /files folder to root (it's shown in /System folder)
                if (idOriginal==0) {
                    List<GroupDetails> filesGroups = filterFullPath(groupsDB.getGroups(0), "!/files");
                    if (domainRootGroup != null && Tools.isNotEmpty(domainFilesPrefix)) {
                        filesGroups.addAll( filterFullPath(groupsDB.getGroups(domainRootGroup.getGroupId()), "!"+domainFilesPrefix+"/files") );
                    }
                    filesGroups = filterByDomain(filesGroups, requestedDomain);
                    if (checkGroupsPerms) filesGroups = filterByPerms(filesGroups, user);

                    if(Tools.isNotEmpty(treeSearchValue) == true) {
                        filteredFilesGroupsTree = getFilteredGroupsTree(filesGroups, treeSearchValue, user, showPages, request, checkGroupsPerms);
                        // This file groups is fully prepared tree with parents -> add at end
                    } else {
                        groups.addAll(filesGroups);
                    }
                }
            }
        }

        items.addAll( sortTreeBasedOnUserSettings(user, groups, showPages, checkGroupsPerms) );

        if(Tools.isEmpty(treeSearchValue)) {
            //standardne zobrazenie v stromovej strukture, rovno zobraz aj pod adresare
            int groupId = WebPagesListener.getLastGroupId(request, 0);
            if ((click.equals("dt-tree-group-filter-system-trash") || click.equals("dt-tree-filter-system-trash")) && id==0 && groupId<1 && request.getParameter("docid")==null) {
                List<JsTreeItem> rootItems = new ArrayList<>();
                rootItems.addAll(items);
                //oznac prvy adresar ako selectnuty
                if (rootItems.isEmpty()==false) {
                    rootItems.get(0).getState().setSelected(true);
                }
                //pridaj child elementy
                if (rootItems.size() <= Constants.getInt("webpagesTreeAutoOpenLimit", 2)) {
                    //ak je tam menej ako 3 grupy, tak nacitaj rovno aj subgrupy
                    for (JsTreeItem item : rootItems) {
                        if (item.getState()==null) item.setState(new JsTreeItemState());
                        item.getState().setOpened(true);
                        //toto je totalna haluz, pri rozbalenie a refreshi toto nemoze byt nastavene, inak to padne
                        if (request.getParameter("click")!=null) item.setChildren(null);

                        item.setParent("#");
                        List<JsTreeItem> subGroups = this.getItems(user, Tools.getIntValue(item.getId(), -1), showPages, click, requestedDomain, request, scope);
                        for (JsTreeItem sub : subGroups) {
                            sub.setParent(item.getId());
                        }
                        items.addAll(subGroups);
                    }
                }
            }
        } else {
            //
            List<JsTreeItem> filteredListWithParents = addParents( items, user, showPages, checkGroupsPerms, id );
            // Add prepared file groups
            filteredListWithParents.addAll(filteredFilesGroupsTree);

            items.clear();
            items.addAll(filteredListWithParents);
        }

        if (parentEditable && showPages && id>0)
        {
            List<DocDetails> childDocs = docDB.getBasicDocDetailsByGroup(id, DocDB.ORDER_PRIORITY);
            if (childDocs != null && childDocs.size() > 0) {
                items.addAll(childDocs.stream().map(doc -> {
                    DocumentsJsTreeItem jstree = new DocumentsJsTreeItem(doc, groupDefaultDocId);
                    if (click.contains("alldomains")) {
                        jstree.setVirtualPath(addDomainPrefixToFullPath(doc, groupsDB));
                    }
                    return jstree;
                }).collect(Collectors.toList()));
            }
        }

        if (id == Constants.getInt("systemPagesNotApprovedDocs")) {
            List<DocDetails> notApproved = docDB.getNotApprovedDocs(user.getUserId());
            if (notApproved != null && notApproved.size() > 0) {
                items.addAll(notApproved.stream().map(doc -> new DocumentsJsTreeItem(doc, groupDefaultDocId)).collect(Collectors.toList()));
            }
        }

        if (id == Constants.getInt("systemPagesDocsToApprove")) {
            List<DocDetails> approve = docDB.getDocsForApprove(user.getUserId());
            if (approve != null && approve.size() > 0) {
                items.addAll(approve.stream().map(doc -> new DocumentsJsTreeItem(doc, groupDefaultDocId)).collect(Collectors.toList()));
            }
        }

        // Search parents and System/files additions must not reintroduce hidden selector metadata.
        if (scope.isSelector()) {
            items.removeIf(item -> item instanceof GroupsJsTreeItem folder && !scope.isVisible(folder.getGroup(), user));
            if (Tools.isNotEmpty(treeSearchValue)) {
                Set<String> visibleIds = items.stream().map(JsTreeItem::getId).collect(Collectors.toSet());
                for (JsTreeItem item : items) {
                    if (!visibleIds.contains(item.getParent())) item.setParent("#");
                }
            }
        }

        if (writableOnly) {
            for (JsTreeItem item : items) {
                if (!(item instanceof GroupsJsTreeItem folder) || !GroupsDB.isGroupEditable(user, folder.getGroup().getGroupId())) {
                    item.getState().setDisabled(true);
                }
            }
        }

        setMirroringLinks(items, user, click, request);
        setMirroringIcons(items, user, click, request);
        return items;
    }

    /**
     * Adds permitted language counterparts to folders and pages returned by the main webpage tree.
     *
     * <p>Folder branches without mirrored folders skip the folder lookup. Otherwise, the complete cached
     * {@link GroupsDB} folder list is indexed once per request. Only requested sync IDs
     * undergo domain, trash and permission filtering and language resolution.
     *
     * <p>The index and resolved links, including empty results, are reused only within the
     * current request. Later requests rebuild them and reevaluate permissions for both
     * source and destination items. Pages use a database batch because their basic cache
     * does not include sync IDs.
     *
     * @param items tree rows whose folder and page items receive counterpart links in place
     * @param user current user whose webpage, mirroring and folder permissions are checked
     * @param click tree mode used to exclude selectors, system trees and trash trees
     * @param request request providing the main-tree opt-in and storing both lookup caches
     */
    void setMirroringLinks(List<JsTreeItem> items, Identity user, String click, HttpServletRequest request) {
        if (items.isEmpty() || user.isDisabledItem("menuWebpages") || user.isDisabledItem("cmp_mirroring")) return;
        if (isMirroringShown(user, request) == false) return;
        if (Arrays.asList("dt-tree-group-filter-system-trash", "dt-tree-filter-system-trash", "dt-tree-group", "dt-tree").contains(click) == false) return;
        String uri = request.getRequestURI();
        if ("true".equals(request.getParameter("showMirrorLinks")) == false
                && (uri == null || uri.contains("/admin/v9/webpages/web-pages-list") == false)) return;

        setPageMirroringLinks(items, user, request);

        Set<Integer> syncIds = items.stream().filter(GroupsJsTreeItem.class::isInstance)
            .map(GroupsJsTreeItem.class::cast).map(item -> item.getGroup().getSyncId())
            .filter(syncId -> syncId > 0).collect(Collectors.toSet());
        if (syncIds.isEmpty()) return;

        String cacheKey = GroupsTreeService.class.getName() + ".mirrorLinks";
        @SuppressWarnings("unchecked")
        Map<Integer, List<GroupsJsTreeItem.MirrorLink>> links = (Map<Integer, List<GroupsJsTreeItem.MirrorLink>>) request.getAttribute(cacheKey);
        if (links == null) {
            links = new HashMap<>();
            request.setAttribute(cacheKey, links);
        }
        syncIds.removeAll(links.keySet());
        if (syncIds.isEmpty() == false) {
            String groupsCacheKey = GroupsTreeService.class.getName() + ".mirrorGroups";
            @SuppressWarnings("unchecked")
            Map<Integer, List<GroupDetails>> groupsBySyncId = (Map<Integer, List<GroupDetails>>) request.getAttribute(groupsCacheKey);
            if (groupsBySyncId == null) {
                // Index cached folders once per request; permission checks only run for the requested mirror groups.
                groupsBySyncId = new HashMap<>();
                for (GroupDetails group : GroupsDB.getInstance().getGroupsAll()) {
                    if (group.getSyncId() > 0) groupsBySyncId.computeIfAbsent(group.getSyncId(), key -> new ArrayList<>()).add(group);
                }
                request.setAttribute(groupsCacheKey, groupsBySyncId);
            }
            List<GroupDetails> candidates = new ArrayList<>();
            for (Integer syncId : syncIds) {
                candidates.addAll(groupsBySyncId.getOrDefault(syncId, Collections.emptyList()));
                links.put(syncId, new ArrayList<>());
            }
            List<GroupDetails> groups = filterByPerms(filterTrash(filterByDomain(candidates, null)), user);
            for (GroupDetails group : groups) {
                String language = GroupMirroringServiceV9.getLanguage(group);
                if (Tools.isEmpty(language)) continue;
                language = language.toLowerCase(Locale.ROOT).replace('_', '-');
                if ("cz".equals(language)) language = "cs";
                links.get(group.getSyncId())
                    .add(new GroupsJsTreeItem.MirrorLink(group.getGroupId(), language, group.getFullPath()));
            }
            for (Integer syncId : syncIds) {
                List<GroupsJsTreeItem.MirrorLink> mirrors = links.get(syncId);
                mirrors.sort(Comparator.comparing(GroupsJsTreeItem.MirrorLink::language)
                    .thenComparingInt(GroupsJsTreeItem.MirrorLink::groupId));
            }
        }
        for (JsTreeItem item : items) {
            if (item instanceof GroupsJsTreeItem groupItem) {
                GroupDetails group = groupItem.getGroup();
                List<GroupsJsTreeItem.MirrorLink> mirrors = links.get(group.getSyncId());
                // A filtered source must not regain metadata through a shared sync ID.
                if (mirrors == null || mirrors.stream().noneMatch(link -> link.groupId() == group.getGroupId())) continue;
                List<GroupsJsTreeItem.MirrorLink> destinations = mirrors.stream()
                    .filter(link -> link.groupId() != group.getGroupId()).toList();
                if (destinations.isEmpty() == false) groupItem.setMirrors(destinations);
            }
        }
    }

    /** Resolves page counterparts in one batch per branch; basic cached pages do not contain sync IDs. */
    private void setPageMirroringLinks(List<JsTreeItem> items, Identity user, HttpServletRequest request) {
        List<DocumentsJsTreeItem> pages = items.stream().filter(DocumentsJsTreeItem.class::isInstance)
            .map(DocumentsJsTreeItem.class::cast).toList();
        if (pages.isEmpty()) return;

        String cacheKey = GroupsTreeService.class.getName() + ".pageMirrorLinks";
        @SuppressWarnings("unchecked")
        Map<Integer, List<DocumentsJsTreeItem.MirrorLink>> links = (Map<Integer, List<DocumentsJsTreeItem.MirrorLink>>) request.getAttribute(cacheKey);
        if (links == null) {
            links = new HashMap<>();
            request.setAttribute(cacheKey, links);
        }
        Map<Integer, List<DocumentsJsTreeItem.MirrorLink>> resolved = links;
        List<Integer> sourceIds = new ArrayList<>();
        for (DocumentsJsTreeItem page : pages) {
            int docId = page.getDocDetails().getDocId();
            if (links.containsKey(docId)) continue;
            links.put(docId, new ArrayList<>());
            if (canShowPageMirror(page.getDocDetails(), user)) sourceIds.add(docId);
        }
        if (sourceIds.isEmpty() == false) {
            String placeholders = String.join(",", Collections.nCopies(sourceIds.size(), "?"));
            String sql = "SELECT source.doc_id AS source_id, mirror.doc_id FROM documents source"
                + " JOIN documents mirror ON mirror.sync_id=source.sync_id AND mirror.doc_id<>source.doc_id"
                + " WHERE source.sync_id>0 AND source.doc_id IN (" + placeholders + ")";
            DocDB docDB = DocDB.getInstance();
            GroupsDB groupsDB = GroupsDB.getInstance();
            new ComplexQuery().setSql(sql).setParams(sourceIds.toArray()).list(rs -> {
                DocDetails mirror = docDB.getBasicDocDetails(rs.getInt("doc_id"), false);
                if (canShowPageMirror(mirror, user)) {
                    String language = GroupMirroringServiceV9.getLanguage(groupsDB.getGroup(mirror.getGroupId()));
                    if (Tools.isNotEmpty(language)) {
                        language = language.toLowerCase(Locale.ROOT).replace('_', '-');
                        if ("cz".equals(language)) language = "cs";
                        resolved.get(rs.getInt("source_id")).add(new DocumentsJsTreeItem.MirrorLink(mirror.getDocId(), language, mirror.getFullPath()));
                    }
                }
                return null;
            });
            for (Integer docId : sourceIds) {
                links.get(docId).sort(Comparator.comparing(DocumentsJsTreeItem.MirrorLink::language)
                    .thenComparingInt(DocumentsJsTreeItem.MirrorLink::docId));
            }
        }
        for (DocumentsJsTreeItem page : pages) {
            List<DocumentsJsTreeItem.MirrorLink> destinations = links.get(page.getDocDetails().getDocId());
            if (destinations.isEmpty() == false) page.setMirrors(destinations);
        }
    }

    /** Applies the tree domain, trash and hidden-folder filters together with page editing scope. */
    private boolean canShowPageMirror(DocDetails doc, Identity user) {
        if (doc == null) return false;
        GroupDetails group = GroupsDB.getInstance().getGroup(doc.getGroupId());
        if (group == null || filterByPerms(filterTrash(filterByDomain(List.of(group), null)), user).isEmpty()) return false;
        return EditorService.hasPagePermission(user, doc);
    }

    /** Applies mirroring diagnostics only to permitted folders and pages in the main webpage tree. */
    void setMirroringIcons(List<JsTreeItem> items, Identity user, String click, HttpServletRequest request) {
        if (user.isEnabledItem("cmp_mirroring") == false || user.isEnabledItem("menuWebpages") == false) return;
        if (Arrays.asList("dt-tree-group-filter-system-trash", "dt-tree-filter-system-trash",
                "dt-tree-group-system", "dt-tree-system", "dt-tree-group-trash", "dt-tree-trash",
                "dt-tree-group", "dt-tree").contains(click) == false) return;

        if (isMirroringShown(user, request) == false || items.isEmpty()) return;

        String cacheKey = GroupsTreeService.class.getName() + ".mirroringProblems";
        @SuppressWarnings("unchecked")
        Map<Integer, MirroringDTO> problems = (Map<Integer, MirroringDTO>) request.getAttribute(cacheKey);
        if (problems == null) {
            problems = MirroringService.getGroupProblems(request);
            request.setAttribute(cacheKey, problems);
        }

        Prop prop = Prop.getInstance(request);
        for (JsTreeItem item : items) {
            if (item instanceof GroupsJsTreeItem groupItem) {
                // The frontend uses this icon to disable editing of restricted folders.
                if ("ti ti-folder-x".equals(item.getIcon())) continue;
                GroupDetails group = groupItem.getGroup();
                if (group.getGroupId() < 1 || group.getSyncId() < 1) continue;
                if (Constants.getBoolean("multiDomainEnabled") && CloudToolsForCore.getDomainName().equals(group.getDomainName()) == false) continue;
                MirroringDTO problem = problems.get(group.getSyncId());
                if (problem == null) continue;

                groupItem.setMirroringProblem(toMirroringProblem(problem, prop));
            }
        }
        setPageMirroringIcons(items, user, request, prop);
    }

    /** Checks only newly encountered pages and remembers clean mappings for the rest of this request. */
    private void setPageMirroringIcons(List<JsTreeItem> items, Identity user, HttpServletRequest request, Prop prop) {
        List<DocumentsJsTreeItem> pages = items.stream().filter(DocumentsJsTreeItem.class::isInstance)
            .map(DocumentsJsTreeItem.class::cast).filter(page -> canShowPageMirror(page.getDocDetails(), user)).toList();
        if (pages.isEmpty()) return;

        String cacheKey = GroupsTreeService.class.getName() + ".pageMirroringProblems";
        @SuppressWarnings("unchecked")
        Map<Integer, MirroringDTO> problems = (Map<Integer, MirroringDTO>) request.getAttribute(cacheKey);
        if (problems == null) {
            problems = new HashMap<>();
            request.setAttribute(cacheKey, problems);
        }
        List<Integer> sourceIds = new ArrayList<>();
        for (DocumentsJsTreeItem page : pages) {
            int docId = page.getDocDetails().getDocId();
            if (problems.containsKey(docId) == false) {
                sourceIds.add(docId);
                // Null distinguishes a checked page without a problem from an unchecked page.
                problems.put(docId, null);
            }
        }
        if (sourceIds.isEmpty() == false) problems.putAll(MirroringService.getPageProblems(request, sourceIds));
        for (DocumentsJsTreeItem page : pages) {
            MirroringDTO problem = problems.get(page.getDocDetails().getDocId());
            if (problem != null) page.setMirroringProblem(toMirroringProblem(problem, prop));
        }
    }

    /** Keeps the error priority and mapping identifier consistent for folder and page links. */
    private GroupsJsTreeItem.MirroringProblem toMirroringProblem(MirroringDTO problem, Prop prop) {
        String icon = "ti ti-alert-triangle text-warning";
        String title = prop.getText("components.mirroring.uneven_nesting_err");
        if (Tools.isTrue(problem.getMultipleErr())) {
            icon = "ti ti-exclamation-circle text-danger";
            title = prop.getText("components.mirroring.multiple_mapping_err");
        }
        return new GroupsJsTreeItem.MirroringProblem(icon, title, problem.getId().intValue());
    }

    /** Resolves the shared mirroring toggle for both initial rendering and tree reloads. */
    private boolean isMirroringShown(Identity user, HttpServletRequest request) {
        String show = request.getParameter("showMirrorings");
        if (show != null) return "true".equals(show);
        String requestUri = request.getRequestURI();
        if (requestUri == null || requestUri.contains("/admin/v9/webpages/web-pages-list") == false) return false;
        return new AdminSettingsService(user).getJsonBooleanValue("jstreeSettings_web-pages-list", "showMirrorings");
    }

    public static List<GroupDetails> sortGroupsBasedOnUserSettings(Identity user, List<GroupDetails> groups) {
        String sortType = WebpagesService.getTreeSortType(user);
        boolean orderAsc = WebpagesService.isTreeSortOrderAsc(user);

        Comparator<GroupDetails> comparator;
        if("title".equals(sortType)) {
            // ignore case, sort that way is better
            comparator = Comparator.comparing(GroupDetails::getGroupName, String.CASE_INSENSITIVE_ORDER);
        } else if("createDate".equals(sortType)) {
            comparator = Comparator.comparing(GroupDetails::getGroupId);
        } else {
            //DEFAULT OPTION -> sort by "priority"
            comparator = Comparator.comparing(GroupDetails::getSortPriority);
        }

        if(!orderAsc) {
            comparator = comparator.reversed();
        }

        return groups.stream()
            .sorted(comparator)
            .collect(Collectors.toList());
    }

    private List<JsTreeItem> sortTreeBasedOnUserSettings(Identity user, List<GroupDetails> groups, boolean showPages, boolean checkGroupsPerms) {
        List<GroupDetails> groupsSorted = sortGroupsBasedOnUserSettings(user, groups);

        return groupsSorted.stream()
            .map(g -> new GroupsJsTreeItem(g, user, showPages, checkGroupsPerms))
            .collect(Collectors.toList());
    }

    public void fixSortPriority(HttpServletRequest request, int docId, GroupDetails parent, int position) {
        DocDB docDB = DocDB.getInstance();

        //we need to subtrack groups from position, because we have groups in the list
        List<GroupDetails> groups = GroupsDB.getInstance().getGroups(parent.getGroupId());
        position -= groups.size();

        DocDetails doc = docDB.getDoc(docId);
        List<DocDetails> docsByGroup = docDB.getDocByGroup(parent.getGroupId(), DocDB.ORDER_PRIORITY, true, -1, -1, false, false);
        List<DocDetails> collect = docsByGroup.stream().filter(d -> d.getDocId() != doc.getDocId()).sorted(Comparator.comparing(DocDetails::getSortPriority)).collect(Collectors.toList());

        int sortPriority = collect.size() > 0 ? collect.get(0).getSortPriority() : parent.getSortPriority() * 10;
        collect.add(position, doc);

        int sortPriorityIncrementDoc = Constants.getInt("sortPriorityIncrementDoc");
        for (DocDetails document : collect) {
            document.setSortPriority(sortPriority);
            DocDB.saveDoc(document);
            sortPriority += sortPriorityIncrementDoc;
        }

        EditorDB.cleanSessionData(request);
    }

    /**
     * Filters folder metadata using the same read scope as the administration tree.
     *
     * @param groups folders already selected for the requested context
     * @param user current non-null identity
     * @return editable or viewable folders, respecting the hidden-folder permission
     */
    public static List<GroupDetails> filterByPerms(List<GroupDetails> groups, Identity user) {
        List<GroupDetails> filtered = groups.stream().filter(g->{
            boolean editable = GroupsDB.isGroupEditable(user, g.getGroupId());
            boolean viewable = GroupsDB.isGroupViewable(user, g.getGroupId());

            if (g.isHiddenInAdmin() && user.isDisabledItem("editor_show_hidden_folders")) {
                return false;
            }

            return viewable || editable;
        }).collect(Collectors.toList());

        return filtered;
    }

    private static List<GroupDetails> filterByDomain(List<GroupDetails> groups, String requestedDomain) {
        if (Constants.getBoolean("multiDomainEnabled")==false) return groups;

        String currentDomain = requestedDomain!=null ? requestedDomain : CloudToolsForCore.getDomainName();
        List<GroupDetails> filtered = groups.stream().filter(g->{

            if ("System".equals(g.getGroupName()) && Tools.isEmpty(g.getDomainName()) && Constants.getBoolean("templatesUseDomainLocalSystemFolder")) {
                //odignorujme globalny system adresar, ak ma existovat lokalny
                return false;
            }

            if (Tools.isEmpty(g.getDomainName()) || g.getDomainName().equals(currentDomain)) return true;

            return false;
        }).collect(Collectors.toList());

        return filtered;
    }

    /**
     * Z adresarov odfiltruje tie obsahujuce /System v ceste
     * @param groups
     * @return
     */
    private static List<GroupDetails> filterSystem(List<GroupDetails> groups) {
        List<GroupDetails> filteredByPath = filterFullPath(groups, "/System");

        RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
		if (rb == null)
		{
			return filteredByPath;
		}

        //v starych WJ mame Syste priecinok ako podpriecinok hlavneho priecinku, musime odfiltrovat takto
		String domain = rb.getDomain();
		if (Tools.isEmpty(domain)) return filteredByPath;
		int domainId = GroupsDB.getDomainId(domain);

        List<GroupDetails> filtered = filteredByPath.stream().filter(g->{
            if ("System".equalsIgnoreCase(g.getGroupName()) && (g.getParentGroupId()==domainId ||
                    (Constants.getBoolean("templatesUseDomainLocalSystemFolder") && g.getGroupId()==GroupsDB.getInstance().getLocalSystemGroupId()))) return false;
            return true;
        }).collect(Collectors.toList());

        return filtered;
    }

    /**
     * odfiltruje priecinok /System/Kos so zoznamu
     * @param groups
     * @return
     */
    public static List<GroupDetails> filterTrash(List<GroupDetails> groups) {
        String trashDirPath = getTrashDirPath();

        return filterFullPath(groups, "*"+trashDirPath);
    }

    public static String getTrashDirPath() {
        Prop propSystem = Prop.getInstance(Constants.getString("defaultLanguage"));
        String trashDirPath = propSystem.getText("config.trash_dir");
        return trashDirPath;
    }

    /**
     * Odfiltruje adresare zacinajuce na zadanu cestu
     * @param groups
     * @param filterFullPath
     * @return
     */
    private static List<GroupDetails> filterFullPath(List<GroupDetails> groups, String filterFullPath) {
        List<GroupDetails> filtered = groups.stream().filter(g->{
            if (filterFullPath.startsWith("!") && g.getFullPath().startsWith(filterFullPath.substring(1))==false) return false;
            if ( g.getFullPath().startsWith(filterFullPath) ) return false;
            if (filterFullPath.startsWith("*") && filterFullPath.length()>2 && g.getFullPath().contains(filterFullPath.substring(1)) ) return false;
            return true;
        }).collect(Collectors.toList());

        return filtered;
    }

    /**
     * Z adresarov PONECHA len tie, ktore ako child maju System adresar
     * @param groups
     * @return
     */
    private static List<GroupDetails> filterOnlyWithSystemChilds(List<GroupDetails> groups, GroupsDB groupsDB) {
        List<GroupDetails> allSystemFolders = groupsDB.getAllSystemFolders(false);

        List<GroupDetails> filtered = groups.stream().filter(g->{
            String fullPath = g.getFullPath();
            for (GroupDetails system : allSystemFolders) {
                //Logger.debug(GroupsTreeService.class, "Comparing system "+system.getFullPath()+" vs group "+fullPath);
                //smerom dole
                if (system.getFullPath().startsWith(fullPath)) return true;
                //smerom na childov
                if (fullPath.startsWith(system.getFullPath())) return true;
            }
            return false;
        }).collect(Collectors.toList());

        return filtered;
    }

    /** Returns the domain's folder represented by the virtual root of the System or Trash tab. */
    static GroupDetails getTabRoot(String click) {
        if (isSystemRequested(click)) return GroupsService.getSystemGroupDetails();
        if (isTrashRequested(click)) return GroupsService.getTrashGroupDetails();
        return null;
    }

    /**
     * Vrati true, ak je pozadovane zobrazenie system priecinka
     * @param click
     * @return
     */
    private static boolean isSystemRequested(String click) {
        return ("dt-tree-group-system".equals(click) || "dt-tree-system".equals(click));
    }

    /**
     * Vrati true, ak je pozadovane zobrazenie kosa
     * @param click
     * @return
     */
    private static boolean isTrashRequested(String click) {
        return ("dt-tree-group-trash".equals(click) || "dt-tree-trash".equals(click));
    }

    /**
     * Returns group.fullPath for DocDetails with domain prefix in multi domain enviroment
     * @param tmp - DocDetails object
     * @param groupsDB
     * @return
     */
    public static String addDomainPrefixToFullPath(DocDetails tmp, GroupsDB groupsDB) {
        GroupDetails grp = groupsDB.getGroup(tmp.getGroupId());
        StringBuilder path = new StringBuilder();
        if (grp != null) {
            if (Tools.isNotEmpty(grp.getDomainName()) && Constants.getBoolean("multiDomainEnabled")) path.append(grp.getDomainName()).append(":");
            path.append(grp.getFullPath());
        }
        path.append("/");
        path.append(tmp.getTitle());
        return path.toString();
    }

    /**
     * Returns GrooupDetails object for groupId, BUT verify permissions for user.
     * It it's not accessible, return first accessible group for user.
     * @param groupId
     * @param user
     * @return
     */
    public static GroupDetails getDefaultGroupTreeOptionForUser(int groupId, Identity user) {
        return getDefaultGroupTreeOptionForUser(groupId, user, GroupsTreeScope.ordinary());
    }

    /** Returns selector metadata, hiding an unavailable hidden default without choosing All. */
    public static GroupDetails getDefaultGroupTreeOptionForUser(int groupId, Identity user, GroupsTreeScope scope) {
        // Tree callers use non-positive IDs for their virtual root.
        GroupDetails group = resolveDefaultGroup(groupId > 0 ? groupId : -1, user, scope, scope.isReporting());
        return scope.isVisible(group, user) ? group : null;
    }

    /** Resolves the statistics root or denies the read when no permitted folder exists. */
    public static int getDefaultGroupIdForUser(int groupId, Identity user, GroupsTreeScope scope) {
        GroupDetails group = resolveDefaultGroup(groupId, user, scope, true);
        if (group == null) throw new AccessDeniedException("No permitted statistics folder");
        return group.getGroupId();
    }

    private static GroupDetails resolveDefaultGroup(int groupId, Identity user, GroupsTreeScope scope, boolean statisticsFilter) {
        String editableGroups = user.getEditableGroups(true);
        boolean unrestricted = scope.canSeeAllGroups() || Tools.isEmpty(editableGroups);
        if (unrestricted && statisticsFilter && InitServlet.isTypeCloud()) {
            groupId = CloudToolsForCore.fixRootGroupId(groupId);
            if (groupId < 1) return null;
        }
        if (unrestricted && groupId == -1) {
            GroupDetails all = new GroupDetails();
            all.setGroupId(-1);
            return all;
        }

        GroupDetails requested = groupId > 0 ? GroupsDB.getInstance().getGroup(groupId) : null;
        if (unrestricted) return requested;
        // A navigation ancestor may contain siblings outside the user's statistics scope.
        if (requested != null && scope.includesDomain(requested)
                && (GroupsDB.isGroupEditable(user, groupId) || (!statisticsFilter && GroupsDB.isGroupViewable(user, groupId)))) {
            return requested;
        }

        String domain = InitServlet.isTypeCloud() ? CloudToolsForCore.getDomainName() : null;
        for (GroupDetails assigned : GroupsDB.getGroupsList(editableGroups)) {
            if (assigned.getGroupId() > 0 && (domain == null || domain.equals(assigned.getDomainName()))) {
                return assigned;
            }
        }
        return null;
    }

    /**
     * Filter list of groups by searchText value
     * @param groups
     * @param searchText
     * @param request
     * @return
     */
    private List<GroupDetails> filterGroups(List<GroupDetails> groups, String searchText, HttpServletRequest request) {
        String treeSearchType = Tools.getStringValue(request.getParameter("treeSearchType"), "");
        final String wantedValueLC = DB.internationalToEnglish(searchText).toLowerCase();

        //Filter by serach value and search type
        if("contains".equals(treeSearchType)) {
            return groups.stream()
                .filter(group -> DB.internationalToEnglish(group.getGroupName()).toLowerCase().contains(wantedValueLC))
                .collect(Collectors.toList());
        } else if("startwith".equals(treeSearchType)) {
            return groups.stream()
                .filter(group -> DB.internationalToEnglish(group.getGroupName()).toLowerCase().startsWith(wantedValueLC))
                .collect(Collectors.toList());
        } else if("endwith".equals(treeSearchType)) {
            return groups.stream()
                .filter(group -> DB.internationalToEnglish(group.getGroupName()).toLowerCase().endsWith(wantedValueLC))
                .collect(Collectors.toList());
        } else if("equals".equals(treeSearchType)) {
            return groups.stream()
                .filter(group -> DB.internationalToEnglish(group.getGroupName()).equalsIgnoreCase(wantedValueLC))
                .collect(Collectors.toList());
        } else return new ArrayList<>();
    }

    /**
     * Get groups list by root ID and filter by searchText
     * @param rootGroupId
     * @param searchText
     * @param request
     * @return
     */
    private List<GroupDetails> getGroups(int rootGroupId, String searchText, HttpServletRequest request) {
        GroupsDB groupsDB = GroupsDB.getInstance();

        if (Tools.isEmpty(searchText)) return groupsDB.getGroups(rootGroupId);

        //Get all suitable
        List<GroupDetails> result;
        if(rootGroupId < 1) {
            result = groupsDB.getGroupsAll();
        } else {
            result = new ArrayList<>();
            groupsDB.getGroupsTree(rootGroupId, result);
        }

        return filterGroups(result, searchText, request);
    }

    /**
     * Filter file groups by searchValue
     * @param fileGroups
     * @param searchValue
     * @param user
     * @param showPages
     * @param request
     * @return
     */
    private List<JsTreeItem> getFilteredGroupsTree(List<GroupDetails> fileGroups, String searchValue, Identity user, boolean showPages, HttpServletRequest request, boolean checkGroupsPerms) {
        GroupsDB groupsDB = GroupsDB.getInstance();

        // From fileGroups get all groups expanded -> direction down (children)
        Map<Integer, GroupDetails> allGroupsExpanded = new HashMap<>();
        fileGroups.forEach(g -> allGroupsExpanded.put(g.getGroupId(), g));
        for(GroupDetails fileGroup : fileGroups) {
            List<GroupDetails> childs = new ArrayList<>();
            groupsDB.getGroupsTree(fileGroup.getGroupId(), childs);
            for(GroupDetails child : childs) {
                allGroupsExpanded.putIfAbsent(child.getGroupId(), child);
            }
        }

        // Filter all groups by wanted value
        List<GroupDetails> filtered = filterGroups(new ArrayList<>(allGroupsExpanded.values()), searchValue, request);

        //Transform to JsTreeItem
        List<JsTreeItem> items = new ArrayList<>();
        items.addAll(
            filtered.stream()
            .map(g -> new GroupsJsTreeItem(g, user, showPages, checkGroupsPerms))
            .collect(Collectors.toList())
        );

        // Add to filtered groups their parents -> but only to height of original groups
        Map<Integer, JsTreeItem> filteredWithParents = new HashMap<>();
        for(JsTreeItem item : items) {
            int idToAdd = Integer.parseInt(item.getId());
            while(true) {
                GroupDetails g = allGroupsExpanded.get(idToAdd);
                if(g != null && filteredWithParents.containsKey(g.getGroupId()) == false) {
                    filteredWithParents.putIfAbsent(g.getGroupId(), new GroupsJsTreeItem(g, user, showPages, checkGroupsPerms));
                    idToAdd = g.getParentGroupId();
                } else {
                    break;
                }
            }
        }

        // Set statuses
        for (Map.Entry<Integer, JsTreeItem> entry : filteredWithParents.entrySet()) {
            entry.getValue().setState(getLoadedState());
            Integer parentId = allGroupsExpanded.get( entry.getKey() ).getParentGroupId();
            entry.getValue().setParent( filteredWithParents.containsKey(parentId) ? parentId.toString() : "#" );
        }

        // Return filtered groups with their parents
        return new ArrayList<>(filteredWithParents.values());
    }

    /**
     * Add parent groups for foundGroups to correctly build tree structure
     * @param filteredGroups
     * @param user
     * @param showPages
     * @param checkGroupsPerms
     * @param id
     * @return
     */
    private List<JsTreeItem> addParents(List<JsTreeItem> filteredGroups, Identity user, boolean showPages, boolean checkGroupsPerms, int id) {
        GroupsDB groupsDB = GroupsDB.getInstance();
        Map<Integer, GroupDetails> kk = new HashMap<>();

        //Get whole trees
        for(JsTreeItem group : filteredGroups) {
            List<GroupDetails> parents = groupsDB.getParentGroups(Integer.parseInt(group.getId()), false);
            for(GroupDetails parent : parents) {
                kk.putIfAbsent(parent.getGroupId(), parent);
            }
        }

        // Remove groups that are higher level that we want (including parent group because its System or trash and we dont want to show them)
        if(id > 0) {
            List<GroupDetails> groupsToRemove = groupsDB.getParentGroups(id);
            for(GroupDetails group : groupsToRemove) {
                kk.remove(group.getGroupId());
            }
        }

        //Transform to JsTreeItem
        List<JsTreeItem> items = new ArrayList<>();
        items.addAll(
            kk.values().stream()
            .map(g -> new GroupsJsTreeItem(g, user, showPages, checkGroupsPerms))
            .collect(Collectors.toList())
        );

        //Set them states
        for(JsTreeItem item : items) {
            item.setState(getLoadedState());

            int parentId = kk.get( Integer.parseInt(item.getId()) ).getParentGroupId();
            item.setParent( (parentId == 0 || parentId == id)  ? "#" : String.valueOf(parentId) );
        }

        return items;
    }

    /**
     * Returns JsTreeItemState with loaded state
     * @return
     */
    private JsTreeItemState getLoadedState() {
        JsTreeItemState state =  new JsTreeItemState();
        state.setOpened(false);
        state.setLoaded(true);
        return state;
    }

    /** @deprecated Shared reads are ordinary; handlers must select an explicit {@link GroupsTreeScope}. */
    @Deprecated
    public static boolean canSeeAllGroups(HttpServletRequest request, Identity user) {
        return false;
    }

    /** @deprecated A referrer never authorizes global folder reads. */
    @Deprecated
    public static boolean canSeeAllGroups(String referer, Identity user) {
        return false;
    }

}
