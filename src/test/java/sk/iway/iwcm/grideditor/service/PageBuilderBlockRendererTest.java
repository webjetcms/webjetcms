package sk.iway.iwcm.grideditor.service;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.grideditor.service.PageBuilderBlockRenderer.Block;
import sk.iway.iwcm.grideditor.service.PageBuilderBlockRenderer.TextSlot;
import sk.iway.iwcm.test.BaseWebjetTest;

class PageBuilderBlockRendererTest extends BaseWebjetTest {
    private static final String BLOCK = "section/test.html";
    private static final Map<String, String> PATHS = Map.of("basePathImg", "/templates/site/images/");

    private static List<TextSlot> describe(String html) {
        return PageBuilderBlockRenderer.describe(BLOCK, html, PATHS);
    }

    private static String render(String html, Map<String, String> edits) {
        return PageBuilderBlockRenderer.render(BLOCK, html, PATHS, edits);
    }

    private static String fixture(String name) throws Exception {
        return Files.readString(Path.of("src/main/webapp/templates/aceintegration/jet/pagebuilder/section", name + ".html"));
    }

    @Test
    void editsInlineTextAndPreservesProtectedMarkup() {
        String html = """
            <section><div class="container"><h2 class="pb-editable">Protected</h2><div class="row"><div class="col-12">
            Visit <a href="/news">the news</a> today.
            <p><em>Before</em><span data-iwcm-write="!IN" data-iwcm-remove="tag"></span>CLUDE(/components/example/example.jsp)!<em>After</em></p>
            <p>!INCLUDE(/components/example/example.jsp, caption=<b>Fixed</b>)!</p><p>!DOC_TITLE!</p><p>__ID__</p>
            <div data-iwcm-write="&lt;b&gt;Generated&lt;/b&gt;">Fallback</div><svg><title>Icon</title></svg><code>Code</code>
            </div><div class="col-6"><div class="column-content" contenteditable="false">Locked text</div></div>
            <div class="not-a-col-12">Decoration</div><div class="col-4 pb-not-column">Fixed</div>
            <div class="pb-not-editable layout-col-width"><div class="col-3 pb-editable">Locked widget</div></div>
            <div class="col-12 pb-not-editable pb-always-mark"><div class="col-3">Decoration</div></div></div></div></section>""";
        var slots = describe(html);
        assertEquals(List.of("Visit", "the news", "today.", "Before", "After"), slots.stream().map(TextSlot::text).toList());
        var doc = Jsoup.parseBodyFragment(render(html, Map.of(slots.get(0).id(), "Read", slots.get(1).id(), "<latest> & news",
                slots.get(3).id(), "First", slots.get(4).id(), "Last")));
        var content = doc.selectFirst(".col-12 > .column-content");
        var link = content.selectFirst("a[href=/news]");
        assertEquals("Read ", link.previousSibling().outerHtml().stripLeading());
        assertEquals("<latest> & news", link.text());
        assertEquals(" today.", link.nextSibling().outerHtml().stripTrailing());
        assertEquals("<em>First</em>!INCLUDE(/components/example/example.jsp)!<em>Last</em>", content.selectFirst("p").html());
        assertEquals(List.of("Fixed", "Generated"), doc.select("b").eachText());
        assertEquals("Locked text", doc.selectFirst("[contenteditable=false]").html());
        assertEquals(BLOCK, doc.selectFirst("section").attr("data-pb-id"));
    }

    @Test
    void resolvesPickerExpressionsAndIdsPerInsertion() {
        String html = """
            <section><div class="container"><div class="row"><div class="col-12">
            <button data-pb-toggle="collapse" data-bs-target="#accordion__ID__">Open</button>
            <div id="accordion__id__"><a data-th-href="${ninja.temp.basePathImg}cover.jpg">
            <img data-th-src="${ninja.temp.basePathImg}cover.jpg"></a></div>
            <div data-iwcm-write="!INCLUDE(/components/example/example.jsp)!" data-iwcm-remove="tag"></div></div></div></div></section>""";
        var doc = Jsoup.parseBodyFragment(render(html, Map.of()) + render(html, Map.of()));
        var sections = doc.select("section");
        assertNotEquals(sections.first().selectFirst("[id]").id(), sections.last().selectFirst("[id]").id());
        for (var section : sections) {
            assertEquals("#" + section.selectFirst("[id]").id(), section.selectFirst("button[data-bs-toggle=collapse]").attr("data-bs-target"));
            assertEquals("/templates/site/images/cover.jpg", section.selectFirst("img").attr("src"));
            assertEquals(section.selectFirst("img").attr("src"), section.selectFirst("a").attr("href"));
        }
        assertTrue(doc.select("[data-iwcm-write], [data-iwcm-remove], [data-th-src], [data-th-href], [data-pb-toggle]").isEmpty());
        assertTrue(doc.text().contains("!INCLUDE(/components/example/example.jsp)!"));
        assertEquals(List.of("Open"), describe(html).stream().map(TextSlot::text).toList());
    }

    @Test
    void exposesEmptyLeafColumnsInNestedLayouts() {
        String html = """
            <section><div class="container"><div class="row"><div class="col-12 pb-not-editable pb-always-mark"><p>Layout title</p>
            <div class="pb-custom-container"><div class="row"><div class="col-12"></div>
            <div class="col-12"><div class="column-content"><p>&nbsp;</p><p><br></p></div></div></div></div></div></div></div></section>""";
        var slots = describe(html);
        assertEquals(List.of(1, 2, 2), slots.stream().map(TextSlot::column).toList());
        var doc = Jsoup.parseBodyFragment(render(html, Map.of(slots.get(0).id(), "First", slots.get(1).id(), "Second", slots.get(2).id(), "Third")));
        assertEquals(List.of("First", "Second", "Third"), doc.select(".column-content p").eachText());
        assertTrue(doc.select("br, .pb-not-editable > .column-content, .column-content .column-content").isEmpty());
    }

    @Test
    void preservesSectionOrderAndRejectsStaleSlotsAndDirectives() throws Exception {
        String html = fixture("OSK-case1/multisection");
        String title = describe(html).stream().filter(slot -> "Citát".equals(slot.text())).findFirst().orElseThrow().id();
        var doc = Jsoup.parseBodyFragment(render(html, Map.of(title, "Quotation")));
        assertEquals(2, doc.select("body > section[data-pb-id]").size());
        assertEquals("Quotation", doc.selectFirst("h2").text());
        assertEquals("Text", doc.selectFirst("li").text());
        assertThrows(IllegalArgumentException.class, () -> render(html, Map.of("unknown", "Value")));
        assertThrows(IllegalArgumentException.class, () -> render(html + " ", Map.of(title, "Value")));
        for (String directive : List.of("!DOC_TITLE!", "!INCLUDE(", "${ninja.temp.basePath}", "#{"))
            assertThrows(IllegalArgumentException.class, () -> render(html, Map.of(title, directive)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"accordion/accordion", "OSK-case3/faq"})
    void repeatedAccordionsControlTheirOwnPanels(String file) throws Exception {
        String html = fixture(file);
        assertTrue(describe(html).stream().noneMatch(slot -> "Nadpis accordionu".equals(slot.text())));
        var doc = Jsoup.parseBodyFragment(render(html, Map.of()) + render(html, Map.of()));
        assertEquals(2, doc.select(".pb-autoaccordion").size());
        var ids = doc.select("[id]").eachAttr("id");
        assertEquals(ids.size(), ids.stream().distinct().count());
        for (var accordion : doc.select(".pb-autoaccordion")) {
            assertFalse(accordion.id().contains("autoaccordion-"));
            assertEquals(2, accordion.select(".accordion-button").size());
            for (var button : accordion.select(".accordion-button")) {
                var panel = accordion.selectFirst(button.attr("data-bs-target"));
                assertTrue(panel.hasClass("collapse"));
                assertEquals("#" + accordion.id(), panel.attr("data-parent"));
                assertEquals(button.attr("data-bs-target"), button.attr("data-target"));
                assertEquals(panel.id(), button.attr("aria-controls"));
            }
        }
    }

    @Test
    void tabLinksUseEditedTitlesAndAutomaticMenusRequirePageContext() throws Exception {
        String html = fixture("tabs/tabs").replace("pb-tab-title pb-not-column pb-editable", "pb-tab-title");
        String title = describe(html).stream().filter(slot -> "Tab 1".equals(slot.text())).findFirst().orElseThrow().id();
        String caption = "News & <events>";
        var doc = Jsoup.parseBodyFragment(render(html, Map.of(title, caption)) + render(html, Map.of()));
        var links = doc.select("ul.pb-autotabs a");
        assertEquals(4, links.size());
        for (var link : links) {
            var panes = doc.select(link.attr("href"));
            assertEquals(1, panes.size());
            assertEquals(panes.first().id(), panes.first().attr("data-title"));
            assertEquals(panes.first().selectFirst(".pb-tab-title h3").text(), link.text());
        }
        assertEquals(caption, links.select(".active").first().text());
        assertTrue(doc.select("events").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> render(fixture("menu/menu"), Map.of()));
    }

    @Test
    void generatedWidgetIdsLeaveAuthoredAnchorsAvailableAcrossTheComposition() {
        var faq = new Block("faq", """
            <section><div class="pb-autoaccordion" id="faq"><div class="card">
            <div class="card-header"></div><div class="collapse"></div></div></div></section>""", Map.of());
        var anchors = new Block("links", "<section><h2 id='faq-1'>FAQ links</h2><p id='faq-0'>Details</p></section>", Map.of());
        var doc = Jsoup.parseBodyFragment(PageBuilderBlockRenderer.render(List.of(faq, faq, anchors), PATHS));
        assertEquals(List.of("faq", "faq-2"), doc.select(".pb-autoaccordion").eachAttr("id"));
        assertEquals("FAQ links", doc.getElementById("faq-1").text());
        assertEquals("Details", doc.getElementById("faq-0").text());
        var ids = doc.select("[id]").eachAttr("id");
        assertEquals(ids.size(), ids.stream().distinct().count());
    }

    @Test
    void respectsConfiguredCustomGridSelectorsAndWrapper() {
        String previousGrid = Constants.getString("pageBuilderGrid");
        try {
            Constants.setString("pageBuilderGrid", "section:'article', container:'.layout', row:'.line', column:'li.pb-col', column_content:'div.copy.text'");
            String html = "<article><div class='layout'><ul class='line'><li class='pb-col'>One</li></ul></div></article>";
            var slots = describe(html);
            assertEquals(1, slots.size());
            var doc = Jsoup.parseBodyFragment(render(html, Map.of(slots.get(0).id(), "Two")));
            assertEquals("Two", doc.selectFirst("li.pb-col > div.copy.text > p").text());
        } finally {
            Constants.setString("pageBuilderGrid", previousGrid);
        }
    }
}
