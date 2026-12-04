package sk.iway.iwcm.headless.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Service;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.headless.dto.NavigationItem;
import sk.iway.iwcm.users.UsersDB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Service for building navigation trees from the WebJET CMS group structure.
 */
@Service
public class HeadlessNavigationService {

    /**
     * Checks whether a group belongs to the current domain.
     *
     * @param groupId the group ID to validate
     * @return true when the group belongs to the current domain
     */
    public static boolean isGroupOnCurrentDomain(int groupId) {
        return groupId > 0 && CloudToolsForCore.isGroupFromMyDomain(groupId);
    }

    /**
     * Builds a navigation tree from a given root group or path.
     * Uses GroupsDB.getGroups() recursively (similar to MenuULLI.doTree).
     *
     * @param rootPath   virtual path of the root group (e.g., "/" for root)
     * @param startGroupId group ID to start from (alternative to rootPath)
     * @param depth      maximum depth to traverse (0 = unlimited)
     * @param lng        optional language override
     * @param session    HTTP session for user context
     * @return list of top-level navigation items with children
     */
    public List<NavigationItem> buildNavigation(String rootPath, int startGroupId, int depth, String lng, HttpSession session) {
        int rootGroup = startGroupId;
        if (rootGroup <= 0 && Tools.isNotEmpty(rootPath)) {
            rootGroup = visiblePageGroup(rootPath, CloudToolsForCore.getDomainName(), session);
        }
        Identity user = UsersDB.getCurrentUser(session);
        if (rootGroup <= 0 || !isVisibleRoot(rootGroup, session, user)) {
            return new ArrayList<>();
        }
        return getVisibleChildren(rootGroup, lng, 0, depth, session, user);
    }

    /** Applies the same branch rules when a caller starts partway down the tree. */
    private boolean isVisibleRoot(int rootGroup, HttpSession session, Identity user) {
        Set<Integer> visited = new HashSet<>();
        int groupId = rootGroup;
        while (groupId > 0) {
            GroupDetails group = GroupsDB.getInstance().getGroup(groupId);
            if (!visited.add(groupId) || !canListGroup(group, session, user)) {
                return false;
            }
            if (!hasVisibleDefaultPage(group, getDefaultPage(group), user)) {
                return false;
            }
            groupId = group.getParentGroupId();
        }
        return true;
    }

    /**
     * Resolves the site's navigation root from a visitor-visible path. Unknown and inaccessible
     * paths both use the current domain's default root.
     */
    public int resolveRootGroupId(String rootPath, HttpServletRequest request) {
        int groupId = visiblePageGroup(rootPath, DocDB.getDomain(request), request.getSession());
        if (groupId > 0) {
            List<GroupDetails> parents = GroupsDB.getInstance().getParentGroups(groupId);
            if (!parents.isEmpty()) return parents.get(parents.size() - 1).getGroupId();
        }
        return CloudToolsForCore.getDomainId();
    }

    private int visiblePageGroup(String path, String domain, HttpSession session) {
        DocDB docs = DocDB.getInstance();
        int docId = docs.getVirtualPathDocId(path, domain);
        if (docId <= 0) return 0;
        DocDetails doc = docs.getDoc(docId);
        Identity user = UsersDB.getCurrentUser(session);
        if (HeadlessPageService.isVisibleToVisitor(doc, user) && isVisibleRoot(doc.getGroupId(), session, user)) {
            return doc.getGroupId();
        }
        return 0;
    }

    private boolean canListGroup(GroupDetails group, HttpSession session, Identity user) {
        if (group == null || !isGroupOnCurrentDomain(group.getGroupId()) || group.isInternal()) {
            return false;
        }
        int menuType = group.getMenuType(session);
        if (menuType == GroupDetails.MENU_TYPE_HIDDEN || menuType == GroupDetails.MENU_TYPE_NOSUB) return false;

        String permissions = group.getPasswordProtected();
        if (group.getDefaultDocId() <= 0 && Tools.isEmpty(permissions)) {
            // A folder without a landing page can still disclose its title on a protected site.
            permissions = Constants.getString("passwordProtectedAutoId");
        }
        return DocDB.canAccess(permissions, user);
    }

    private DocDetails getDefaultPage(GroupDetails group) {
        return group.getDefaultDocId() > 0 ? DocDB.getInstance().getDoc(group.getDefaultDocId()) : null;
    }

    private boolean hasVisibleDefaultPage(GroupDetails group, DocDetails doc, Identity user) {
        return group.getDefaultDocId() <= 0 || HeadlessPageService.isVisibleToVisitor(doc, user);
    }

    private List<NavigationItem> getVisibleChildren(int parentId, String lng, int level, int depth, HttpSession session, Identity user) {
        List<NavigationItem> items = new ArrayList<>();
        for (GroupDetails group : GroupsDB.getInstance().getGroups(parentId)) {
            if (!canListGroup(group, session, user)) continue;

            DocDetails doc = getDefaultPage(group);
            if (!hasVisibleDefaultPage(group, doc, user)) continue;

            NavigationItem item = new NavigationItem();
            item.setTitle(group.getNavbarName());
            item.setLevel(level);
            if (doc != null) {
                item.setDocId(doc.getDocId());
                item.setVirtualPath(doc.getVirtualPath());
                item.setLanguage(Tools.isNotEmpty(lng) ? lng : Constants.getString("defaultLanguage"));
            }

            if (depth <= 0 || level < depth) {
                List<NavigationItem> children = getVisibleChildren(group.getGroupId(), lng, level + 1, depth, session, user);
                if (!children.isEmpty()) {
                    item.setHasChildren(true);
                    item.setChildren(children);
                }
            }
            items.add(item);
        }
        return items;
    }
}
