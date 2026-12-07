package sk.iway.iwcm.doc;

import java.util.Collection;
import java.util.List;

import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.Tools;

/** The pages and folder tree selected for one authorized request. */
public interface WorkingPageView {
    /** Installed by the request scope so checking its presence never loads the tree. */
    @FunctionalInterface
    interface Provider {
        WorkingPageView get();
    }

    static boolean isActive() {
        return RequestBean.getAttribute(Provider.class.getName()) instanceof Provider;
    }

    static WorkingPageView current() {
        Object provider = RequestBean.getAttribute(Provider.class.getName());
        return provider instanceof Provider pages ? pages.get() : null;
    }

    GroupsDB groupsDb();
    DocDetails document(int id, boolean noData);
    List<DocDetails> documents(boolean noData);
    DocDetails metadataDocument(int id);
    Collection<DocDetails> metadataDocuments();
    long previewAt();
    String domainName();
    DocumentSource documentSource();

    default void normalizeUrl(DocDetails doc) {
        GroupsDB tree = groupsDb();
        GroupDetails group = tree.getGroup(doc.getGroupId());
        if (group != null) {
            String folderPath = DocDB.getGroupDiskPath(tree.getGroupsAll(), doc.getGroupId());
            doc.setVirtualPath(DocDB.getURL(doc, group, folderPath));
        }
    }

    default int docIdFromUrl(String path) {
        String normalized = DocDB.normalizeVirtualPath(path);
        for (DocDetails doc : metadataDocuments()) {
            if (normalized.equals(DocDB.normalizeVirtualPath(doc.getVirtualPath()))) return doc.getDocId();
        }
        return -1;
    }

    default String docLink(int id) {
        if (id < 1) return "javascript:void(0)";
        DocDetails doc = metadataDocument(id);
        if (doc == null) return "#nopage";
        return Tools.isNotEmpty(doc.getExternalLink()) ? doc.getExternalLink() : doc.getVirtualPath();
    }
}
