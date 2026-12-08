package sk.iway.iwcm.branch;

import java.util.*;
import sk.iway.iwcm.doc.*;

/** Small read integration surface for adapted core and customer components. */
public final class BranchReadService {
    private BranchReadService() { }
    public static DocDetails getDoc(int id) { return DocDB.getInstance().getDoc(id); }
    public static GroupDetails getGroup(int id) { return GroupsDB.getInstance().getGroup(id); }
    public static List<GroupDetails> groups() {
        BranchView view = BranchView.current();
        return view == null ? GroupsDB.getInstance().getGroupsAll() : view.groups();
    }
    public static List<DocDetails> documents() {
        BranchView view = BranchView.current();
        return view == null ? DocDB.getInstance().getBasicDocDetailsAll() : view.documents();
    }
    public static int docIdFromUrl(String path) {
        return DocDB.getDocIdFromURL(path, BranchContexts.current().domainName());
    }
    public static String docLink(int id) {
        if (id < 1) return "javascript:void(0)";
        WorkingPageView view = WorkingPageView.current();
        if (view != null) return view.links().docLink(id);
        DocDetails doc = getDoc(id);
        if (doc == null) return "#nopage";
        return sk.iway.iwcm.Tools.isNotEmpty(doc.getExternalLink()) ? doc.getExternalLink() : doc.getVirtualPath();
    }
}
