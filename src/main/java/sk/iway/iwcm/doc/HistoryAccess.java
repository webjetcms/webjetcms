package sk.iway.iwcm.doc;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.editor.approve.WebApproveRestController;
import sk.iway.iwcm.editor.service.EditorService;

/** Read authorization for legacy administrator history comparisons and previews. */
public final class HistoryAccess {
    private HistoryAccess() { }

    /**
     * Loads a revision without replacing its stored page identity, then checks the requested
     * live page/master relationship and the actor's current editor or assignment read scope.
     * This does not authorize approval writes or change the public history policy.
     *
     * @param docId requested live page
     * @param historyId stored revision ID
     * @param user current administrator
     * @return the authorized revision, or null without exposing its metadata
     */
    public static DocDetails getHistory(int docId, int historyId, Identity user) {
        if (user == null || !user.isAdmin() || !user.isValid() || docId < 1 || historyId < 1) return null;

        DocDB docs = DocDB.getInstance();
        DocDetails history = docs.getDoc(-1, historyId, false);
        if (history == null || history.getDocId() < 1) return null;
        DocDetails requested = docs.getDoc(docId, -1, false);
        if (requested == null) return null;
        DocDetails source = requested;
        if (history.getDocId() != docId) {
            if (MultigroupMappingDB.getMasterDocId(docId) != history.getDocId()) return null;
            source = docs.getDoc(history.getDocId(), -1, false);
        }
        if (source == null || GroupsDB.getInstance().getGroup(source.getGroupId()) == null ||
                GroupsDB.getInstance().getGroup(requested.getGroupId()) == null) return null;

        // A permitted slave also grants its shared master content, as in the editor.
        // Keep source access groups even when the editor scope comes from another copy.
        if (!DocDB.canAccess(history, user, true) ||
                (Constants.getBoolean("adminCheckUserGroups") && !DocDB.canAccess(source, user, true))) return null;
        if (EditorService.hasPagePermission(user, requested)) return history;

        // Reuse the assignment READ contract (including historical domain/trash rules).
        // Approvers do not need pageSave/folder edit rights; approve/reject is a separate decision.
        if (docId != history.getDocId() || !user.isEnabledItem("menuWebpages")) return null;
        DocHistoryRepository repository = Tools.getSpringBean("docHistoryRepository", DocHistoryRepository.class);
        DocHistory assigned = repository.findOne(WebApproveRestController.getToApproveConditions(user.getUserId())
            .and((root, query, builder) -> builder.equal(root.get("id"), (long) historyId))).orElse(null);
        return assigned != null && assigned.getDocId() == docId ? history : null;
    }
}
