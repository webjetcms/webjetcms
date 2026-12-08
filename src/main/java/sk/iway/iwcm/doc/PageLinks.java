package sk.iway.iwcm.doc;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import gnu.trove.TObjectIntHashMap;
import sk.iway.iwcm.Tools;

/** The URL index and outgoing links of one page view. Retains only IDs and strings. */
public final class PageLinks {
    private final TObjectIntHashMap<String> idsByPath = new TObjectIntHashMap<>();
    private final Map<Integer, String> linksById = new HashMap<>();

    public PageLinks(Collection<DocDetails> pages) {
        for (DocDetails page : pages) {
            String path = page.getVirtualPath();
            idsByPath.putIfAbsent(DocDB.normalizeVirtualPath(path), page.getDocId());
            linksById.put(page.getDocId(), Tools.isNotEmpty(page.getExternalLink()) ? page.getExternalLink() : DocDB.pageLinkFromVirtualPath(path));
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

    public String docLink(int id) {
        return id < 1 ? "javascript:void(0)" : linksById.getOrDefault(id, "#nopage");
    }
}
