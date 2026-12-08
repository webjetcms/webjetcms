package sk.iway.iwcm.doc;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import sk.iway.iwcm.Tools;

/** The URL index and outgoing links of one page view. Retains only IDs and strings. */
public final class PageLinks {
    private final Map<String, Integer> idsByPath = new HashMap<>();
    private final Map<Integer, String> linksById = new HashMap<>();

    public PageLinks(Collection<DocDetails> pages) {
        for (DocDetails page : pages) {
            String path = page.getVirtualPath();
            idsByPath.putIfAbsent(DocDB.normalizeVirtualPath(path), page.getDocId());
            linksById.put(page.getDocId(), Tools.isNotEmpty(page.getExternalLink()) ? page.getExternalLink() : path);
        }
    }

    public int docIdFromUrl(String path) {
        return idsByPath.getOrDefault(DocDB.normalizeVirtualPath(path), -1);
    }

    public String docLink(int id) {
        return id < 1 ? "javascript:void(0)" : linksById.getOrDefault(id, "#nopage");
    }
}
