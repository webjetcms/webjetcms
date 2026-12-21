package sk.iway.iwcm.grideditor.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.ai.tools.registry.AiToolRegistry;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.doc.TemplatesGroupBean;
import sk.iway.iwcm.doc.TemplatesGroupDB;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.grideditor.controller.PageBuilderLibraryRestController.Card;
import sk.iway.iwcm.grideditor.controller.PageBuilderLibraryRestController.Composition;
import sk.iway.iwcm.grideditor.controller.PageBuilderLibraryRestController.Selection;
import sk.iway.iwcm.grideditor.dto.BlockDto;
import sk.iway.iwcm.grideditor.dto.GroupDto;
import sk.iway.iwcm.test.BaseWebjetTest;

class PageBuilderLibraryRestControllerTest extends BaseWebjetTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final GridEditorController picker = mock(GridEditorController.class);
    private final PageBuilderLibraryRestController controller = new PageBuilderLibraryRestController(picker);
    private final Identity admin = mock(Identity.class);
    private final GroupDetails folder = new GroupDetails();
    @AutoClose private final MockedStatic<GroupsDB> folders = mockStatic(GroupsDB.class, RETURNS_DEEP_STUBS);
    @AutoClose private final MockedStatic<TemplatesDB> templateDb = mockStatic(TemplatesDB.class);
    @AutoClose private final MockedStatic<TemplatesGroupDB> groupDb = mockStatic(TemplatesGroupDB.class);

    @BeforeEach
    void configureFolderTemplates() {
        when(admin.isAdmin()).thenReturn(true);
        when(admin.getUserId()).thenReturn(1);
        when(admin.isEnabledItem("menuWebpages")).thenReturn(true);
        request.getSession().setAttribute(Constants.USER_KEY, admin);
        folder.setGroupId(25);
        folder.setTempId(8);
        when(GroupsDB.getInstance().getGroup(25)).thenReturn(folder);
        folders.when(() -> GroupsDB.isGroupEditable(admin, 25)).thenReturn(true);

        var templates = mock(TemplatesDB.class);
        templateDb.when(TemplatesDB::getInstance).thenReturn(templates);
        templateDb.when(() -> TemplatesDB.filterDeviceTemplates(anyList())).thenCallRealMethod();
        var original = template(8, 0);
        var selected = template(15, 2);
        when(templates.getTemplate(8)).thenReturn(original);
        when(templates.getTemplate(15)).thenReturn(selected);
        when(templates.getTemplates(25)).thenReturn(List.of(original, selected));

        var jet = new TemplatesGroupBean();
        jet.setDirectory("aceintegration/jet");
        var groups = mock(TemplatesGroupDB.class);
        groupDb.when(TemplatesGroupDB::getInstance).thenReturn(groups);
        when(groups.getByIdCached(2L)).thenReturn(jet);
    }

    private static TemplateDetails template(int id, int groupId) {
        var template = new TemplateDetails();
        template.setTempId(id);
        template.setTempName("Template " + id);
        template.setTemplatesGroupId(groupId);
        return template;
    }

    @Test
    void registersThreeReadOnlyToolsOnTheirRestRoutes() {
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        var mapping = mvc.getDispatcherServlet().getWebApplicationContext().getBean(RequestMappingHandlerMapping.class);
        var registry = new AiToolRegistry(mapping);
        for (String operation : List.of("list", "describe", "prepare")) {
            var definition = registry.lookup("page_builder_library_" + operation).definition();
            assertEquals("/admin/rest/page-builder-library/" + operation, definition.path());
            assertFalse(definition.writes());
        }
        var bound = registry.lookup("page_builder_library_describe").inputs().bind(Map.of("groupId", 25, "ids", List.of("-_8", "YQ")));
        assertEquals(List.of("-_8", "YQ"), bound.query().get("ids"));
    }

    @Test
    void sharesPickerMetadataAndLoadsHtmlOnlyForTheSelectedBlock() {
        var realPicker = new GridEditorController();
        var sections = realPicker.getTempaltesLibraryJSON(2, request).getBody().stream()
                .filter(category -> "section".equals(category.getTextKey())).findFirst().orElseThrow();
        var block = blocks(sections.getGroups()).stream()
                .filter(entry -> entry.getFilePath().endsWith("/Features/features_10")).findFirst().orElseThrow();
        var cards = blocks(realPicker.getLibrarySections(2, request, Set.of()));
        assertTrue(cards.stream().allMatch(card -> card.getContent() == null));
        var card = cards.stream().filter(entry -> block.getId().equals(entry.getId())).findFirst().orElseThrow();
        assertEquals(block.getTextKey(), card.getTextKey());
        assertArrayEquals(block.getTags(), card.getTags());
        assertEquals(block.getImagePath(), card.getImagePath());
        var selected = blocks(realPicker.getLibrarySections(2, request, Set.of(card.getId())));
        assertEquals(List.of(block.getContent()), selected.stream().map(BlockDto::getContent).filter(Objects::nonNull).toList());
    }

    private static List<BlockDto> blocks(List<GroupDto> groups) {
        return groups.stream().filter(group -> group.getBlocks() != null).flatMap(group -> group.getBlocks().stream()).toList();
    }

    private BlockDto loadOffersLibrary() {
        var group = new GroupDto();
        group.setTextKey("Offers");
        var blocks = new ArrayList<BlockDto>();
        for (int i = 0; i <= 30; i++) {
            var block = new BlockDto();
            block.setAction("block");
            block.setId(i == 30 ? "+/8=" : Base64.getEncoder().encodeToString(new byte[]{(byte) i}));
            block.setTags(new String[]{"Features"});
            blocks.add(block);
        }
        var selected = blocks.get(30);
        selected.setTextKey("Lead");
        selected.setContent("<section><div class='container'><div class='row'><div class='col-12'>Example</div></div></div>"
                + "<img data-th-src='${ninja.temp.basePathImg}cover.jpg'></section>");
        group.setBlocks(blocks);
        var script = new GroupDto();
        script.setAction("script");
        script.setTextKey("Offers");
        when(picker.getLibrarySections(eq(2), any(), eq(Set.of()))).thenReturn(List.of(group, script));
        when(picker.getLibrarySections(eq(2), any(), eq(Set.of("+/8=")))).thenReturn(List.of(group));
        return selected;
    }

    @Test
    void searchesAndPagesTheSelectedTemplatesCards() {
        loadOffersLibrary();
        assertTrue(controller.list(25, null, null, 0, "", request).blocks().isEmpty());
        var first = controller.list(25, null, 15, 0, "features", request);
        assertEquals(2, first.templateGroupId());
        assertTrue(first.hasMore());
        assertEquals(30, first.blocks().size());
        var last = controller.list(25, null, 15, 1, "OFFERS", request);
        assertFalse(last.hasMore());
        assertEquals(List.of(new Card("-_8", "section", "Offers", "Lead", List.of("Features"), null)), last.blocks());
        assertTrue(controller.list(25, null, 15, 0, "missing", request).blocks().isEmpty());
    }

    @Test
    void preparesTwoCopiesUsingTheSelectedTemplatesAssets() {
        loadOffersLibrary();
        String id = controller.list(25, null, 15, 0, "Lead", request).blocks().get(0).id();
        String slot = controller.describe(25, null, 15, List.of(id), request).get(0).slots().get(0).id();
        var copies = List.of(new Selection(id, Map.of(slot, "First")), new Selection(id, Map.of(slot, "Second")));
        var html = controller.prepare(25, null, 15, new Composition(copies), request).html();
        var sections = Jsoup.parseBodyFragment(html).select("section");
        assertEquals(List.of("+/8=", "+/8="), sections.eachAttr("data-pb-id"));
        assertEquals(List.of("First", "Second"), sections.eachText());
        assertEquals("/templates/aceintegration/jet/assets/images/cover.jpg", sections.select("img").first().attr("src"));
        assertNotFound(() -> controller.describe(25, null, 15, List.of("/invalid"), request));
    }

    @Test
    void rejectsUnavailableTemplatesAndFoldersBeforeReadingTheLibrary() {
        assertNotFound(() -> controller.list(25, null, 99, 0, "", request));
        assertNotFound(() -> controller.list(26, null, null, 0, "", request));
        verifyNoInteractions(picker);
    }

    @Test
    void repeatedNamedWidgetsKeepTheirOwnAnchorsAndAccessibleNames() {
        loadOffersLibrary().setContent("""
            <section><div class="pb-autoaccordion" id="faq"><div class="accordion-item">
            <div class="accordion-header" id="question"><button class="accordion-button" id="opener">More</button></div>
            <div class="collapse" id="answer" aria-labelledby="section-title question opener" data-bs-parent="#faq"></div>
            </div></div><div><ul class="pb-autotabs" id="faq-tabs" data-pb-selector-id="faq-tabs"><li><a id="returns-tab"></a></li></ul>
            <div class="tab-pane active" title="Returns" data-title="returns" aria-labelledby="returns-tab"></div></div>
            <a class="shortcut" href="#returns" aria-controls="faq-tabs">Show returns</a></section>""");
        var selection = new Selection("-_8", Map.of());
        var html = controller.prepare(25, null, 15, new Composition(List.of(selection, selection)), request).html();
        var doc = Jsoup.parseBodyFragment(html);
        var sections = doc.select("section");
        assertEquals(2, sections.size());
        assertEquals(List.of("faq", "question", "opener", "answer", "faq-tabs", "returns-tab", "returns"),
            sections.first().select("[id]").eachAttr("id"));
        var ids = doc.select("[id]").eachAttr("id");
        assertEquals(14, ids.size());
        assertEquals(ids.size(), ids.stream().distinct().count());
        for (var section : sections) {
            var accordion = section.selectFirst(".pb-autoaccordion");
            var header = section.selectFirst(".accordion-header");
            var panel = section.selectFirst(".collapse");
            var button = section.selectFirst("button");
            assertEquals("#" + accordion.id(), panel.attr("data-bs-parent"));
            assertEquals(panel.attr("data-bs-parent"), panel.attr("data-parent"));
            assertEquals("section-title " + header.id() + " " + button.id(), panel.attr("aria-labelledby"));
            assertEquals(panel.id(), button.attr("aria-controls"));
            assertEquals("#" + panel.id(), button.attr("data-bs-target"));
            assertEquals(button.attr("data-bs-target"), button.attr("data-target"));
            var link = section.selectFirst(".pb-autotabs a");
            var pane = section.selectFirst(".tab-pane");
            assertEquals(pane.id(), pane.attr("data-title"));
            assertEquals(link.id(), pane.attr("aria-labelledby"));
            assertEquals("#" + pane.id(), link.attr("href"));
            assertEquals(link.attr("href"), section.selectFirst(".shortcut").attr("href"));
            var tabList = section.selectFirst(".pb-autotabs");
            assertEquals(tabList.id(), section.selectFirst(".shortcut").attr("aria-controls"));
            assertEquals(tabList.id(), tabList.attr("data-pb-selector-id"));
        }
    }

    private static void assertNotFound(Executable call) {
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, call).getStatusCode());
    }

    @Test
    void pendingMoveUsesTheAuthorizedDestinationAndItsTemplates() {
        var destination = new GroupDetails();
        destination.setGroupId(26);
        destination.setTempId(15);
        when(GroupsDB.getInstance().getGroup(26)).thenReturn(destination);
        folder.setForceTheUseOfGroupTemplate(true);
        var page = new DocDetails();
        page.setDocId(42);
        page.setGroupId(25);
        page.setTempId(8);

        try (var documents = mockStatic(DocDB.class, RETURNS_DEEP_STUBS)) {
            when(DocDB.getInstance().getBasicDocDetails(42, false)).thenReturn(page);
            assertNotFound(() -> controller.list(26, 42, null, 0, "", request));
            verifyNoInteractions(picker);

            folders.when(() -> GroupsDB.isGroupEditable(admin, 26)).thenReturn(true);
            when(admin.isDisabledItem("addPage")).thenReturn(true);
            var target = PageBuilderLibraryTarget.resolve(26, 42, null, request);
            var context = (DocDetails) target.request().getAttribute("docDetails");
            assertEquals(42, context.getDocId());
            assertEquals(26, context.getGroupId());
            assertEquals(15, context.getTempId());
            assertEquals(2, target.templateGroupId());

            // A template available only in the source folder cannot be carried into the destination.
            assertNotFound(() -> controller.list(26, 42, 8, 0, "", request));
            when(TemplatesDB.getInstance().getTemplates(26)).thenReturn(List.of(template(8, 0)));
            assertEquals(0, controller.list(26, 42, 8, 0, "", request).templateGroupId());
            destination.setForceTheUseOfGroupTemplate(true);
            assertEquals(2, controller.list(26, 42, 8, 0, "", request).templateGroupId());

            // Access to the destination alone cannot authorize a different page.
            try (var editor = mockStatic(EditorService.class)) {
                editor.when(() -> EditorService.hasPagePermission(admin, page)).thenReturn(false);
                assertNotFound(() -> controller.list(26, 42, null, 0, "", request));
            }
        }
    }

    @Test
    void forcedFolderTemplateOverridesExistingAndPendingSelections() {
        folder.setTempId(15);
        folder.setForceTheUseOfGroupTemplate(true);
        var page = new DocDetails();
        page.setGroupId(25);
        page.setTempId(8);
        try (var documents = mockStatic(DocDB.class, RETURNS_DEEP_STUBS)) {
            when(DocDB.getInstance().getBasicDocDetails(42, false)).thenReturn(page);
            for (var target : List.of(PageBuilderLibraryTarget.resolve(null, 42, null, request),
                    PageBuilderLibraryTarget.resolve(null, 42, 8, request), PageBuilderLibraryTarget.resolve(25, null, 8, request))) {
                assertEquals(2, target.templateGroupId());
                assertEquals(15, ((DocDetails) target.request().getAttribute("docDetails")).getTempId());
                assertEquals("/templates/aceintegration/jet/assets/images/", target.templatePaths().get("basePathImg"));
            }
        }
    }
}
