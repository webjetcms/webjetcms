package sk.iway.iwcm.editor.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.domain.Specification;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.system.jpa.JpaTools;

/**
 * Builds the mandatory read filter for non-audit page searches, exports and lists.
 * Callers combine this filter with the requested selection before querying the repository,
 * so both the returned page and its total reflect the user's read permissions.
 * The calling endpoint handles module permissions.
 */
public final class WebpageReadScope {
    private WebpageReadScope() { }

    /** Intersects the user's read permissions with the current domain when requested. */
    public static Specification<DocDetails> forUser(Identity user, DocDetailsRepository repository, boolean currentDomainOnly) {
        Specification<DocDetails> scope = forUser(user, repository);
        if (!currentDomainOnly) return scope;
        List<Integer> folders = GroupsDB.getInstance().getGroupsAll().stream()
            .filter(WebpagesService::isInCurrentDomain)
            .map(GroupDetails::getGroupId)
            .toList();
        return scope.and((root, query, builder) -> JpaTools.in(root.get("groupId"), folders, builder));
    }

    /**
     * Resolves the user's page scope from their effective folder and page permissions.
     * A restricted user can read pages in editable folders and their descendants,
     * explicitly assigned pages, and masters of existing mirrors in editable folders.
     * Users without an effective folder restriction have global tree access. When
     * {@code adminCheckUserGroups} is enabled, access-group restrictions apply in either case.
     *
     * @param user current administrator, or null to deny all rows
     * @param repository source of stored page access-group values when access-group checks are enabled
     * @return specification to combine with the requested page selection
     */
    public static Specification<DocDetails> forUser(Identity user, DocDetailsRepository repository) {
        if (user == null) return (root, query, builder) -> builder.disjunction();

        Specification<DocDetails> scope = Specification.unrestricted();
        if (Tools.isNotEmpty(user.getEditableGroups(true))) {
            List<Integer> folders = GroupsDB.getInstance().getGroupsAll().stream()
                .map(GroupDetails::getGroupId)
                .filter(id -> id > 0 && GroupsDB.isGroupEditable(user, id))
                .toList();
            Set<Long> pages = new HashSet<>();
            Arrays.stream(Tools.getTokensInt(user.getEditablePages(), ","))
                .filter(id -> id > 0)
                .forEach(id -> pages.add((long) id));
            // As in the editor, an editable mirror folder grants access to the master.
            pages.addAll(MultigroupMappingDB.getMasterIdsBySlaveGroups(folders));
            scope = (root, query, builder) -> builder.or(
                JpaTools.in(root.get("groupId"), folders, builder),
                JpaTools.in(root.get("id"), pages, builder)
            );
        }

        if (Constants.getBoolean("adminCheckUserGroups")) scope = scope.and(accessGroups(user, repository));
        return scope;
    }

    /**
     * Builds a query filter using the existing access-group policy.
     * A page with a nonblank access-group value uses its own restrictions.
     * A page with a blank or null value inherits the restrictions of its folder.
     * Reading distinct stored values lets the policy be evaluated once per value before pagination.
     *
     * @param user administrator whose access-group membership is checked
     * @param repository source of distinct stored page access-group values
     * @return specification matching pages allowed by their own or inherited access groups
     */
    private static Specification<DocDetails> accessGroups(Identity user, DocDetailsRepository repository) {
        List<Integer> deniedFolders = GroupsDB.getInstance().getGroupsAll().stream()
            .filter(group -> !canAccess(group.getPasswordProtected(), user))
            .map(GroupDetails::getGroupId)
            .toList();

        List<String> blank = new ArrayList<>();
        blank.add("#");
        List<String> allowed = new ArrayList<>();
        // Evaluate each distinct stored value with the public access-group policy. Keep the
        // suffix in SQL so trailing spaces in a token are not ignored in string comparisons.
        for (String stored : repository.findDistinctPageAccessGroupValues()) {
            if (stored == null || "#".equals(stored)) continue;
            String value = stored.substring(0, stored.length() - 1);
            if (Tools.isEmpty(value)) blank.add(stored);
            else if (canAccess(value, user)) allowed.add(stored);
        }

        return (root, query, builder) -> {
            var access = root.<String>get("passwordProtected");
            var stored = builder.concat(access, "#");
            return builder.or(
                JpaTools.in(stored, allowed, builder),
                builder.and(
                    builder.or(builder.isNull(access), JpaTools.in(stored, blank, builder)),
                    JpaTools.notIn(root.get("groupId"), deniedFolders, builder)
                )
            );
        };
    }

    /**
     * Evaluates a single access-group value with the same policy used for page access.
     * The temporary page carries the value so the existing check can evaluate it without a folder lookup.
     *
     * @param value access-group value from a page or folder
     * @param user administrator to check
     * @return whether the access-group value permits the user
     */
    private static boolean canAccess(String value, Identity user) {
        DocDetails permissions = new DocDetails();
        permissions.setPasswordProtected(value);
        return DocDB.canAccess(permissions, user);
    }
}
