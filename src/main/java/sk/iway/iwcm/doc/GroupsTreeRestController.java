package sk.iway.iwcm.doc;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.admin.jstree.JsTreeItem;
import sk.iway.iwcm.admin.jstree.JsTreeItemType;
import sk.iway.iwcm.admin.jstree.JsTreeMoveItem;
import sk.iway.iwcm.admin.jstree.JsTreeRestController;
import sk.iway.iwcm.admin.layout.LayoutService;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.users.UsersDB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping(value = "/admin/rest/groups/tree")
//allow admin to access jstree from other apps like perex groups
@PreAuthorize(value = "@WebjetSecurityService.isAdmin()")
public class GroupsTreeRestController extends JsTreeRestController<DocGroupInterface> {

    private final GroupsTreeService groupsTreeService;
    private final EditorFacade editorFacade;

    public GroupsTreeRestController(GroupsTreeService groupsTreeService, EditorFacade editorFacade) {
        this.groupsTreeService = groupsTreeService;
        this.editorFacade = editorFacade;
    }

    @Override
    protected void tree(Map<String, Object> result, JsTreeMoveItem item) {
        tree(result, item, GroupsTreeScope.ordinary());
    }

    @PostMapping("/stat/tree")
    public ResponseEntity<Map<String, Object>> reportingTree(@RequestBody JsTreeMoveItem item) {
        Map<String, Object> result = new HashMap<>();
        tree(result, item, GroupsTreeScope.reporting(getUser()));
        return ResponseEntity.ok(result);
    }

    @PostMapping("/users/tree")
    public ResponseEntity<Map<String, Object>> userRightsTree(@RequestBody JsTreeMoveItem item) {
        Map<String, Object> result = new HashMap<>();
        tree(result, item, GroupsTreeScope.userRights(getUser()));
        return ResponseEntity.ok(result);
    }

    private void tree(Map<String, Object> result, JsTreeMoveItem item, GroupsTreeScope scope) {
        int id = item.getIdInt();
        if (id < 1 && item.getId() != null && item.getId().startsWith("/")) {
            //try to get ID from path
            GroupDetails group = GroupsDB.getInstance().getGroupByPath(item.getId());
            if (group != null) id = group.getGroupId();
        }
        final Identity user = UsersDB.getCurrentUser(getRequest());

        if ((!GroupsDB.isGroupViewable(user, id) && !GroupsDB.isGroupEditable(user, id) && !scope.canSeeAllGroups())
                || (id > 0 && !scope.isVisible(GroupsDB.getInstance().getGroup(id), user))) {
            setResult(result, false, getProp().getText("components.jstree.access_denied__group"));
            return;
        }

        String click = getRequest().getParameter("click");
        if (!item.isWritableOnly()) {
            // The tree and page table load concurrently. Both must remember the same tab root.
            GroupDetails tabRoot = id < 1 ? GroupsTreeService.getTabRoot(click) : null;
            int rememberedGroupId = tabRoot == null ? id : tabRoot.getGroupId();
            getRequest().getSession().setAttribute(Constants.SESSION_GROUP_ID, String.valueOf(rememberedGroupId));
        }

        boolean showPages = true;
        if (click!=null && click.contains("dt-tree-group")) showPages = false;

        //do not show pages for tree search because they dont have proper parent set
        String treeSearchValue = getRequest().getParameter("treeSearchValue");
        if (Tools.isNotEmpty(treeSearchValue)) showPages = false;

        List<JsTreeItem> items = new ArrayList<>();
        // MultiWeb statistics start at real folders in the current domain.
        boolean showVirtualRoots = id < 0 && !scope.isDomainRestricted();

        if (showVirtualRoots && click != null && (click.contains("dt-tree-group-root") || click.contains("dt-tree-groupid-root"))) {
            //id<0=zobraz root group
            GroupsJsTreeItem rootItem = new GroupsJsTreeItem(WebpagesService.getRootGroup(), user, false);
            rootItem.setIcon("ti ti-home");
            rootItem.getState().setLoaded(true);
            rootItem.getState().setOpened(true);
            items.add(rootItem);
        }

        if (showVirtualRoots && click != null && click.contains("dt-tree-groupid-alldomains-all")) {
            // show virtual root group for all domains
            GroupsJsTreeItem rootItem = new GroupsJsTreeItem(WebpagesService.getRootGroupAllDomains(), user, false);
            rootItem.setIcon("ti ti-world");
            rootItem.getState().setLoaded(true);
            rootItem.getState().setOpened(false);
            rootItem.setChildren(false);
            items.add(rootItem);
        }

        if (showVirtualRoots && click != null && click.contains("alldomains") && Constants.getBoolean("multiDomainEnabled")) {
            List<String> domains = new ArrayList<>();

            if (scope.canSeeAllGroups()) {
                Set<String> allDomains = new LinkedHashSet<>();
                // Collect all unique domain names from root groups
                for (GroupDetails rootGroup : GroupsDB.getRootGroups()) {
                    if (!scope.isVisible(rootGroup, user)) continue;
                    String domainName = rootGroup.getDomainName();
                    if (Tools.isNotEmpty(domainName)) allDomains.add(domainName);
                }
                domains.addAll(allDomains);
            } else {
                // Get domains from layout configuration for current request
                LayoutService layoutService = new LayoutService(getRequest());
                domains = layoutService.getLayoutBean().getHeader().getDomains();
            }

            //vygeneruj zoznam vsetkych domen
            for (String domain : domains) {
                GroupDetails domainGroup = WebpagesService.getRootGroup();
                domainGroup.setGroupName(domain);

                GroupsJsTreeItem rootItem = new GroupsJsTreeItem(domainGroup, user, false);
                rootItem.setIcon("ti ti-home");
                rootItem.setId("domain:"+domain);
                items.add(rootItem);
            }
        } else {
            if (id<0) id = 0;
            String requestedDomain = null;
            if (click!=null && click.contains("alldomains")) {
                String domain = item.getId();
                //pre virtualny koren domeny posielame id ako domain:www.domena.sk, ziskaj ju a pouzi ju na filtrovanie
                if (domain != null && domain.startsWith("domain:")) requestedDomain = domain.substring(7);
            }
            items.addAll(groupsTreeService.getItems(user, id, showPages, click, requestedDomain, getRequest(), scope));
        }

        if (RequestBean.getAttribute("forceReloadTree")!=null) result.put("forceReloadTree", true);

        //If user can edited only selected groups, he can't use root group (because root is everythig)
        if( Tools.isNotEmpty(user.getEditableGroups()) ) { //Cant show all groups

            if (!scope.canSeeAllGroups()) {
                //If root group is in list, remove it
                if(items.size()>0 && Tools.getIntValue( items.get(0).getId(), -1 ) == 0)
                    items.remove(0);
            }
        }

        result.put("result", true);
        result.put("items", items);
    }

    /**
     * Implementaacia abstraknej metody z parent controllera presunu polozky v stromovej strukture
     * @param result - mapa s vysledkom, ocakava sa kluc result (boolean) a moze obsahovat error (String), ktory sa na FE zobrazi v toastr.error
     * @param item   - {@link JsTreeMoveItem} presunuta polozka
     */
    @Override
    @PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
    protected void move(Map<String, Object> result, JsTreeMoveItem item) {
        JsTreeItem original = item.getNode().getOriginal();
        if (original == null) {
            setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.json_original_missing"));
            return;
        }

        final Identity user = UsersDB.getCurrentUser(getRequest());
        String virtualPath = original.getVirtualPath();
        if (original.getType() == JsTreeItemType.GROUP) {
            GroupsDB groupsDB = GroupsDB.getInstance();

            GroupDetails groupById = groupsDB.getGroup(Tools.getIntValue(original.getId(), 0));
            if (groupById == null) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.group_not_found", original.getId()));
                return;
            }

            GroupDetails parent = groupsDB.getGroup(Tools.getIntValue(item.getParent(), 0));
            if (parent == null) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.parent_not_found", item.getParent()));
                return;
            }

            if (user.isDisabledItem("editDir")) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.editDir_disabled", item.getParent()));
                return;
            }

            if (!GroupsDB.isGroupEditable(user, groupById.getGroupId())) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.group_not_editable", item.getParent()));
                return;
            }
            if (!GroupsDB.isGroupEditable(user, parent.getGroupId())) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.parent_group_not_editable", item.getParent()));
                return;
            }

            groupById.setParentGroupId(parent.getGroupId());
            boolean saved = groupsDB.save(groupById);
            if (!saved) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.save_failed"));
                return;
            }

            List<GroupDetails> groups = GroupsTreeService.sortGroupsBasedOnUserSettings(user, groupsDB.getGroups(parent.getGroupId()));
            List<GroupDetails> collect = groups.stream().filter(g -> g.getGroupId() != groupById.getGroupId()).collect(Collectors.toList());
            boolean sortAsc = WebpagesService.isTreeSortOrderAsc(user);

            int sortPriority = parent.getSortPriority() * 10;
            if (collect.isEmpty()==false) {
                if (sortAsc) sortPriority = collect.get(0).getSortPriority();
                else sortPriority = collect.get(collect.size() - 1).getSortPriority();
            }
            collect.add(item.getPosition(), groupById);

            for (int i=0; i<collect.size(); i++) {
                GroupDetails groupDetails;
                if (sortAsc) groupDetails = collect.get(i);
                else groupDetails = collect.get(collect.size() - 1 - i);
                groupDetails.setSortPriority(sortPriority);
                groupsDB.save(groupDetails);
                sortPriority += Constants.getInt("sortPriorityIncrementGroup");
            }

            // refresh
            GroupsDB.getInstance(true);
        } else if (original.getType() == JsTreeItemType.PAGE) {
            GroupsDB groupsDB = GroupsDB.getInstance();
            DocDB docDB = DocDB.getInstance();

            int docId = docDB.getVirtualPathDocId(virtualPath, DocDB.getDomain(getRequest()));
            editorFacade.setIgnoreMultigroupMapping(true);
            DocDetails editorForm = editorFacade.getDocForEditor(docId, -1, -1);

            if (editorForm == null) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.doc_not_found", "" + docId));
                return;
            }

            GroupDetails parent = groupsDB.getGroup(Tools.getIntValue(item.getParent(), 0));
            if (parent == null) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.parent_not_found"));
                return;
            }

            if (user.isDisabledItem("addPage")) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.addPage_disabled"));
                return;
            }

            if (!editorFacade.isPageEditable(user, editorForm, false)) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.doc_not_editable"));
                return;
            }

            if (!GroupsDB.isGroupEditable(user, parent.getGroupId())) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.parent_group_not_editable"));
                return;
            }

            editorForm.setAuthorId(user.getUserId());
            editorForm.setGroupId(parent.getGroupId());
            editorForm.getEditorFields().setGroupDetails(parent);
            editorForm.getEditorFields().setRequestPublish(true);

            editorFacade.save(editorForm);
            int historyId = editorForm.getHistoryId();
            if (historyId == 0) {
                setResult(result, false, getProp().getText("java.GroupsTreeRestController.move.save_failed"));
                return;
            }

            groupsTreeService.fixSortPriority(getRequest(), editorForm.getDocId(), parent, item.getPosition());
        }

        if (RequestBean.getAttribute("forceReloadTree")!=null) result.put("forceReloadTree", true);

        result.put("result", true);
    }

    @Override
    @PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
    protected void save(Map<String, Object> result, DocGroupInterface item) {
        // DocDetails
        /*if (item.getClass().isAssignableFrom(DocDetails.class)) {
            DocDetails doc = (DocDetails) item;
        }

        // GroupDetails
        else {
            //GroupDetails group = (GroupDetails) item;
        }*/
    }

    @Override
    @PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
    protected void delete(Map<String, Object> result, DocGroupInterface item) {
        // DocDetails
        /*if (item.getClass().isAssignableFrom(DocDetails.class)) {
            //DocDetails doc = (DocDetails) item;
        }

        // GroupDetails
        else {
            //GroupDetails group = (GroupDetails) item;
        }*/
    }

    private void setResult(Map<String, Object> result, boolean success, String errorText) {
        result.put("result", success);
        if (errorText != null) result.put("error", errorText);
    }

    @Override
    public boolean checkAccessAllowed(HttpServletRequest request) {
        //kontrola prav
        return true;
    }

    @GetMapping("/trash")
    public GroupDetails getTrashGroupDetails() {
        return GroupsService.getTrashGroupDetails();
    }

    @GetMapping("/system")
    public GroupDetails getSystemGroupDetails() {
        return GroupsService.getSystemGroupDetails();
    }

    /**
     * Retun default group option for groupTree (for current user).
     * If given groupId is out of user perms, return first permitted group.
     * @param groupId - group that is default selected
     * @return
     */
    @GetMapping("/defaultValue")
    public GroupDetails getDefaultGroupTreeOptionForUser(@RequestParam("groupId") int groupId) {
        return GroupsTreeService.getDefaultGroupTreeOptionForUser(groupId, getUser());
    }

    @GetMapping("/stat/defaultValue")
    public ResponseEntity<GroupDetails> getReportingDefault(@RequestParam("groupId") int groupId) {
        Identity user = getUser();
        GroupDetails group = GroupsTreeService.getDefaultGroupTreeOptionForUser(groupId, user, GroupsTreeScope.reporting(user));
        return group == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(group);
    }
}
