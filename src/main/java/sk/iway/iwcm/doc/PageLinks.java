package sk.iway.iwcm.doc;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import gnu.trove.TObjectIntHashMap;
import sk.iway.iwcm.Tools;

/** The URL index and outgoing links of one page view. Retains only IDs and strings. */
public final class PageLinks {
    private record PageLink(String virtualPath, String href) {}

    private final TObjectIntHashMap<String> idsByPath = new TObjectIntHashMap<>();
    private final Map<Integer, PageLink> linksById = new HashMap<>();

    public PageLinks(Collection<DocDetails> pages) {
        for (DocDetails page : pages) {
            String path = page.getVirtualPath();
            idsByPath.putIfAbsent(DocDB.normalizeVirtualPath(path), page.getDocId());
            String href = Tools.isNotEmpty(page.getExternalLink()) ? page.getExternalLink() : DocDB.pageLinkFromVirtualPath(path);
            linksById.put(page.getDocId(), new PageLink(path, href));
        }
    }

    /** Finds the page with this exact normalized URL, including a stored wildcard URL. */
    public int docIdFromUrl(String path) {
        int id = idsByPath.get(DocDB.normalizeVirtualPath(path));
        return id == 0 ? -1 : id;
    }

    int resolveVirtualPath(String path) {
        return DocDB.resolveVirtualPath(path, idsByPath);
    }

    String virtualPath(int id) {
        PageLink link = linksById.get(id);
        return link == null ? null : link.virtualPath();
    }

    public String docLink(int id) {
        if (id < 1) return "javascript:void(0)";
        PageLink link = linksById.get(id);
        return link == null ? "#nopage" : link.href();
    }
}
