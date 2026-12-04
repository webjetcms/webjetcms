package sk.iway.iwcm.editor.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import sk.iway.iwcm.doc.DocDetails;

/** Detached write adapters expose partial execution without initializing the application's database. */
class MultigroupNewTargetTest extends MultigroupNewTargetContract {
    private final Map<Integer, DocDetails> rows = new LinkedHashMap<>();
    private final Map<Integer, Integer> links = new LinkedHashMap<>();
    private final Map<Integer, Boolean> redirects = new LinkedHashMap<>();
    private final Map<Integer, Integer> defaults = new LinkedHashMap<>();
    private final Map<Integer, String> attrs = new LinkedHashMap<>();

    @Override protected void openStore() {
        rows.clear(); links.clear(); redirects.clear(); defaults.clear(); attrs.clear();
        for (int[] item : new int[][] {{101,11}, {201,33}, {202,44}, {303,22}, {404,44}, {405,44}}) {
            rows.put(item[0], page(item[0], item[1])); attrs.put(item[0], "dummy-attrs");
        }
        addMapping(201, 101, false); addMapping(202, 101, false); addMapping(405, 404, false);
        defaults.putAll(Map.of(11,101, 22,303, 23,0, 33,201, 44,202));
    }
    @Override protected void closeStore() { }
    @Override protected List<DocDetails> pages() { return rows.values().stream().map(MultigroupNewTargetTest::copy).toList(); }
    @Override protected void savePage(DocDetails page) {
        if (page.getDocId() < 1) page.setDocId(rows.keySet().stream().max(Integer::compareTo).orElse(0) + 1);
        rows.put(page.getDocId(), copy(page));
    }
    @Override protected void deletePage(int id) { rows.remove(id); links.remove(id); redirects.remove(id); }
    @Override protected List<Integer> slaveIds(int master) { return links.entrySet().stream().filter(e -> e.getValue() == master).map(Map.Entry::getKey).sorted().toList(); }
    @Override protected int masterId(int id) { return links.getOrDefault(id, -1); }
    @Override protected void clearMappings(int master) { for (int id : slaveIds(master)) { links.remove(id); redirects.remove(id); } }
    @Override protected void addMapping(int id, int master, boolean redirect) { links.put(id, master); redirects.put(id, redirect); }
    @Override protected boolean redirect(int id) { return redirects.getOrDefault(id, false); }
    @Override protected int defaultPage(int group) { return defaults.getOrDefault(group, 0); }
    @Override protected void setDefaultPage(int group, int doc) { defaults.put(group, doc); }
    @Override protected void saveAttributes(int id) { attrs.put(id, "updated-attrs"); }
    @Override protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        rows.forEach((id, page) -> result.put("page:" + id, List.of(page.getGroupId(), page.getTitle(), page.getData(), page.getVirtualPath(), page.getExternalLink()).toString()));
        links.forEach((id, master) -> result.put("mapping:" + id, master + ":" + redirects.get(id)));
        defaults.forEach((id, doc) -> result.put("group:" + id, doc.toString()));
        attrs.forEach((id, value) -> result.put("attrs:" + id, value));
        return result;
    }
}
