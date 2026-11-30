package sk.iway.iwcm.branch;

import java.util.Set;

import sk.iway.iwcm.admin.layout.MenuService;

/** Identifies administration screens that require switching the session from WORK to MAIN. */
public final class BranchProductionSection {
    // Screens usable with a working version selected, including its metadata management.
    private static final Set<String> BRANCH_PAGES = Set.of(
        "/admin/v9/", "/admin/v9/webpages/web-pages-list/", "/admin/v9/webpages/branches/",
        "/admin/v9/webpages/component/", "/apps/news/admin/", "/admin/v9/files/index/",
        "/admin/v9/files/dialog/", "/admin/v9/files/wj_link/", "/admin/v9/files/wj_image/"
    );

    // Folder properties edit shared metadata and have no menu entry of their own.
    private static final Set<String> PRODUCTION_PAGES = Set.of("/admin/v9/files/folder_prop/");

    private BranchProductionSection() { }

    public static boolean needsConfirmation(String href) {
        if (href == null) return false;
        String path = href.split("[?#]", 2)[0];
        return adminDocumentPath(path) && !supportsBranch(path);
    }

    private static boolean supportsBranch(String path) {
        return path.startsWith("/admin/skins/webjet8/ckeditor/") || isBranchPage(path);
    }

    static boolean isBranchPage(String path) {
        return BRANCH_PAGES.contains(path) || BRANCH_PAGES.contains(path + "/");
    }

    static boolean adminDocumentPath(String path) {
        if (!path.startsWith("/") || path.startsWith("//") || path.startsWith("/admin/rest/")) return false;
        return supportsBranch(path) || PRODUCTION_PAGES.contains(path) || PRODUCTION_PAGES.contains(path + "/")
            || MenuService.getPerms(path) != null;
    }

    /** Public application resources, including dynamic CSS/JS, do not select an administration content version. */
    static boolean publicApplicationPath(String path) {
        return (path.startsWith("/templates/")
                || (path.startsWith("/components/") || path.startsWith("/apps/")) && !path.contains("admin"))
            && !adminDocumentPath(path);
    }
}
