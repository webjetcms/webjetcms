package sk.iway.iwcm.components.seo.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Page;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.json.JsonMapper;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.seo.SeoKeyword;
import sk.iway.iwcm.components.seo.SeoManager;
import sk.iway.iwcm.components.seo.SeoTools;
import sk.iway.iwcm.components.seo.jpa.GooglePositionEntity;
import sk.iway.iwcm.components.seo.jpa.GooglePositionRepository;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.stat.rest.StatService;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;

class PageKeywordsTest {
    @Test
    void validatesEachNormalizedPhraseWithoutFoldingAccents() {
        var prop = mock(Prop.class);
        String hundred = "x".repeat(100);
        assertEquals(List.of("Žltý kôň", "zlty kon", hundred), PageKeywordsService.normalize(
            List.of("  Žltý\u00a0  kôň ", "ŽLTÝ KO\u0302Ň", "", "zlty kon", hundred), prop));
        assertEquals(List.of("á".repeat(100), "2026", "C++"), PageKeywordsService.normalize(
            List.of("a\u0301".repeat(100), "2026", "C++"), prop));
        assertEquals(List.of(), PageKeywordsService.normalize(List.of("", " ", "\u00a0"), prop));
    }

    @Test
    void reportsTheFirstInvalidPositionAndNormalizedLength() throws IOException {
        var messages = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("src/main/webapp/WEB-INF/classes/text-webjet9.properties"))) {
            messages.load(reader);
        }
        // Use the real Prop parameter substitution without bootstrapping the CMS.
        var prop = mock(Prop.class, CALLS_REAL_METHODS);
        doAnswer(call -> messages.getProperty(call.getArgument(0))).when(prop).getText(anyString());
        assertPhraseError(prop, List.of("prvá", "!!!", "ďalšia", "???"),
            "Fráza č. 2 musí obsahovať aspoň jedno písmeno alebo číslicu.");
        assertPhraseError(prop, List.of("prvá", "", "PRVÁ", "???"),
            "Fráza č. 4 musí obsahovať aspoň jedno písmeno alebo číslicu.");
        assertPhraseError(prop, List.of("prvá", "one,two"), "Fráza č. 2 nesmie obsahovať čiarku.");
        assertPhraseError(prop, List.of("prvá", "!".repeat(101)),
            "Fráza č. 2 má 101 znakov. Skráťte ju najviac na 100 znakov.");
        assertPhraseError(prop, List.of("prvá", "2026", "ďalšia", "  " + "a\u0301".repeat(99) + " \u00a0  😀 "),
            "Fráza č. 4 má 102 znakov. Skráťte ju najviac na 100 znakov.");
    }

    private static void assertPhraseError(Prop prop, List<String> phrases, String expected) {
        var error = assertThrows(IllegalArgumentException.class, () -> PageKeywordsService.normalize(phrases, prop));
        assertEquals(expected, error.getMessage());
    }

    @Test
    void aPageAssignmentRequiresOneNonEmptyPhrase() {
        String normalized = PageKeywordsService.normalizePhrase("  Žlty\u0301\u00a0  kôň ");
        assertEquals("Žltý kôň", normalized);
        assertTrue(PageKeywordsService.isValidPhrase(normalized));
        assertTrue(PageKeywordsService.isValidPhrase("2026"));
        for (String invalid : List.of("  ", "!!!", "one,two", "x".repeat(101))) {
            assertFalse(PageKeywordsService.isValidPhrase(PageKeywordsService.normalizePhrase(invalid)));
        }
    }

    @Test
    void punctuationIsLiteralInLocalStatistics() {
        for (String value : List.of("C++", "a.b", "%", "_", "a[b")) {
            assertEquals(1, SeoService.wholePhrase(value).matcher(" " + value + " axb").results().count());
        }
    }

    @Test
    void legacyAnalysisCountsLiteralPhrasesAndIgnoresEmptyEntries() {
        String html = "<h1>C, C# a C++</h1><p><strong>Daň (DPH)</strong> a.b axb C++</p>";
        var rows = SeoTools.getKeywordDensityTable(html, new String[] {" C++ ", "", "  ", null, "Daň (DPH)", "a.b"});
        assertEquals(3, rows.size());
        assertEquals(1, rows.get(0).getH1Count());
        assertEquals(2, rows.get(0).getAllTogether());
        assertEquals(1, rows.get(1).getStrong());
        assertEquals(1, rows.get(1).getAllTogether());
        assertEquals(1, rows.get(2).getAllTogether());
        assertTrue(SeoTools.getKeywordDensityTable(html, null).isEmpty());
        assertTrue(SeoTools.getKeywordDensityTable(html, new String[] {""}).isEmpty());
    }

    @Test
    void pageAnalysisCountsOnlyVisibleTextWithinEachBlock() {
        String html = "<h1>Mobilný <strong>internet</strong></h1><a href='/internet/'>Internet</a>"
            + "<p hidden>Internet</p><p style='display: none'>Internet</p><script>internet</script>"
            + "<p>Samostatné</p><p>odseky</p><p>R&amp;D</p>";
        var rows = SeoTools.getKeywordDensityTable(html, new String[] {"internet", "mobilný internet", "samostatné odseky", "R&D"});
        assertEquals(2, rows.get(0).getAllTogether());
        assertEquals(1, rows.get(0).getLink());
        assertEquals(1, rows.get(1).getH1Count());
        assertEquals(1, rows.get(1).getAllTogether());
        assertEquals(0, rows.get(2).getAllTogether());
        assertEquals(1, rows.get(3).getAllTogether());
    }

    @Test
    void pageAnalysisIgnoresApplicationParametersButCountsVisibleHeadings() {
        String include = "!INCLUDE(/components/formsimple/form.jsp, formName=\"Kontakt\")!";
        String[] keywords = {"Kontakt"};
        assertEquals(0, SeoTools.getKeywordDensityTable(include, keywords).get(0).getAllTogether());

        var row = SeoTools.getKeywordDensityTable("<h1>Kontakt</h1>" + include, keywords).get(0);
        assertEquals(1, row.getAllTogether());
        assertEquals(1, row.getH1Count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"autotest.invalid", "www.autotest.invalid", "www.autotest.invalid/",
        "https://www.autotest.invalid/", " HTTP://WWW.autotest.invalid:8080/path?q=1 ", "//www.autotest.invalid"})
    void onlyEnabledRowsIssueARequestAndRecordTheMockedDomainPosition(String domain) {
        var phrase = new SeoKeyword();
        phrase.setSeoKeywordId(42);
        phrase.setName("C++ & 50% á");
        phrase.setSearchBot(" Google.SK ");
        phrase.setDomain(domain);
        try (var constants = mockStatic(Constants.class); var manager = mockStatic(SeoManager.class);
             var rest = mockConstruction(RestTemplate.class, (client, context) ->
                when(client.getForObject(any(URI.class), eq(String.class))).thenReturn(
                    "{\"organic_results\":[{\"link\":\"https://otherautotest.invalid/\",\"position\":1},"
                    + "{\"link\":\"https://www.autotest.invalid/page\",\"position\":7}]}"));
             var sql = mockConstruction(SimpleQuery.class)) {
            constants.when(() -> Constants.getString("seo.serpApiKey")).thenReturn("autotest");
            manager.when(SeoManager::getTrackedKeywords).thenReturn(List.of());
            SeoService.saveKeywordsPositions();
            assertTrue(rest.constructed().isEmpty());
            assertTrue(sql.constructed().isEmpty());
            manager.when(SeoManager::getTrackedKeywords).thenReturn(List.of(phrase));
            SeoService.saveKeywordsPositions();
            assertEquals(1, rest.constructed().size());
            verify(rest.constructed().get(0)).getForObject(argThat((URI uri) ->
                uri.getRawQuery().startsWith("q=C%2B%2B+%26+50%25+%C3%A1&engine=google&google_domain=google.sk&")), eq(String.class));
            var writes = sql.constructed().get(0);
            String enabled = "=? AND domain=? AND search_bot=?";
            verify(writes).execute(endsWith(enabled), eq(7), any(Date.class), eq(42), eq(true),
                eq(phrase.getName()), eq(domain), eq(phrase.getSearchBot()));
            verify(writes).execute(endsWith(enabled), eq(7), eq(42), eq(true),
                eq(phrase.getName()), eq(domain), eq(phrase.getSearchBot()));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"unsupported", "invalidDomain", "offline", "error", "malformed", "invalidLinks", "absent", "empty"})
    void onlySuccessfulSearchesCanRecordNoMatch(String response) {
        var keyword = new SeoKeyword();
        keyword.setSeoKeywordId(42);
        keyword.setName("WebJET");
        keyword.setDomain(response.equals("invalidDomain") ? "https://bad host/" : "autotest.invalid");
        keyword.setSearchBot(response.equals("unsupported") ? "seznam.cz" : "google.sk");
        try (var constants = mockStatic(Constants.class); var manager = mockStatic(SeoManager.class);
             var rest = mockConstruction(RestTemplate.class, (client, ignored) ->
                 when(client.getForObject(any(URI.class), eq(String.class))).thenAnswer(request -> switch (response) {
                     case "offline" -> throw new org.springframework.web.client.ResourceAccessException("offline");
                     case "error" -> "{\"error\":\"quota\",\"organic_results\":[]}";
                     case "malformed" -> "{}";
                     case "invalidLinks" -> "{\"organic_results\":[{\"link\":\"invalid\",\"position\":1}]}";
                     case "empty" -> "{\"organic_results\":[]}";
                     default -> "{\"organic_results\":[{\"link\":\"https://other.invalid\",\"position\":1}]}";
                 }));
             var sql = mockConstruction(SimpleQuery.class)) {
            constants.when(() -> Constants.getString("seo.serpApiKey")).thenReturn("autotest");
            manager.when(SeoManager::getTrackedKeywords).thenReturn(List.of(keyword));
            SeoService.saveKeywordsPositions();
            assertEquals(response.equals("unsupported") || response.equals("invalidDomain") ? 0 : 1, rest.constructed().size());
            if (response.equals("empty") || response.equals("absent")) {
                var writes = sql.constructed().get(0);
                verify(writes).execute(startsWith("INSERT"), eq(-1), any(Date.class), eq(42), eq(true),
                    eq("WebJET"), eq("autotest.invalid"), eq("google.sk"));
                verify(writes).execute(startsWith("UPDATE"), eq(-1), eq(42), eq(true),
                    eq("WebJET"), eq("autotest.invalid"), eq("google.sk"));
            } else assertTrue(sql.constructed().isEmpty());
        }
    }

    @Test
    void excelResolvesOnlyUniquePathsInTheSelectedDomain() {
        var mapper = JsonMapper.builder().build();
        var tree = mapper.readValue("{\"webPage\":{\"docId\":17}}", ManagementKeywordsEntity.class);
        var excel = mapper.readValue("{\"webPage\":\"/SK/Kontakt\"}", ManagementKeywordsEntity.class);
        var missing = mapper.readValue("{\"webPage\":\"/SK/Missing\"}", ManagementKeywordsEntity.class);
        var ambiguous = mapper.readValue("{\"webPage\":\"/SK/Duplicate\"}", ManagementKeywordsEntity.class);
        var batch = Map.of(0L, tree, 1L, excel, 2L, missing, 3L, ambiguous);
        var repository = mock(ManagementKeywordsRepository.class);
        var controller = spy(new ManagementKeywordsRestController(repository, null, null));
        var prop = mock(Prop.class);
        doReturn(prop).when(controller).getProp();
        when(prop.getText("components.seo.keywords.pageNotFound")).thenReturn("Invalid path");
        doReturn(true).when(controller).isImporting();
        var docs = mock(DocDB.class);
        when(docs.getBasicDocDetailsAll()).thenReturn(List.of(
            page(17, 1, "/SK/Kontakt"), page(18, 2, "/SK/Kontakt"),
            page(19, 1, "/SK/Duplicate"), page(20, 1, "/SK/Duplicate")));
        try (var domains = mockStatic(CloudToolsForCore.class); var cache = mockStatic(DocDB.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(1);
            domains.when(() -> CloudToolsForCore.findDomainIdForGroup(anyInt())).thenAnswer(call -> call.getArgument(0));
            cache.when(DocDB::getInstance).thenReturn(docs);
            controller.preImportDataEdit(null, batch, "append");
            assertEquals(17, tree.getWebPage().getDocId());
            assertEquals(17, excel.getWebPage().getDocId());
            for (var invalid : List.of(missing, ambiguous)) {
                assertEquals("Invalid path", assertThrows(RuntimeException.class, () -> controller.insertItem(invalid)).getMessage());
            }
            controller.beforeDuplicate(excel, 1L);
            verifyNoInteractions(repository);
            doReturn(false).when(controller).isImporting();
            when(repository.findFirstByIdAndDomainId(42L, 1)).thenReturn(Optional.of(tree));
            controller.beforeDuplicate(excel, 42L);
            verify(repository).findFirstByIdAndDomainId(42L, 1);
        }
    }

    private DocDetails page(int id, int group, String path) {
        var page = new DocDetails();
        page.setDocId(id);
        page.setGroupId(group);
        page.setFullPath(path);
        return page;
    }

    @ParameterizedTest
    @CsvSource({"kontakt,true,true,true", "^kontakt,true,true,false", "kontakt$,true,false,true", "^kontakt$,true,false,false"})
    void pageFilterHonorsTheSelectedMode(String filter, boolean exact, boolean prefix, boolean suffix) {
        var matches = ManagementKeywordsRestController.pageFilter(filter);
        assertEquals(exact, matches.test("Kontakt"));
        assertEquals(prefix, matches.test("Kontaktné údaje"));
        assertEquals(suffix, matches.test("Rýchly kontakt"));
        assertFalse(matches.test(null));
        assertFalse(matches.test("Adresa"));
    }

    @ParameterizedTest
    @CsvSource({"false,false,1", "false,true,2", "true,false,2"})
    void positionsAndChartsUseTheEffectiveDomain(boolean cloud, boolean externalDir, int domainId) {
        var repository = mock(ManagementKeywordsRepository.class);
        var positions = mock(GooglePositionRepository.class);
        var linked = new ManagementKeywordsEntity();
        linked.setDocId(17);
        linked.setDomainId(domainId);
        linked.setName("WebJET");
        linked.setDomain("autotest.invalid");
        when(repository.existsById(42L)).thenReturn(true);
        when(repository.findById(42L)).thenReturn(Optional.of(linked));
        when(repository.findFirstByIdAndDomainId(42L, domainId)).thenReturn(Optional.of(linked));
        var position = new GooglePositionEntity();
        position.setKeywordId(42);
        var request = new RequestBean();
        request.setDomain("autotest.invalid");
        try (var requests = mockStatic(SetCharacterEncodingFilter.class); var groups = mockStatic(GroupsDB.class);
             var stats = mockStatic(StatService.class);
             var init = mockStatic(InitServlet.class); var constants = mockStatic(Constants.class)) {
            init.when(InitServlet::isTypeCloud).thenReturn(cloud);
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(externalDir);
            requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(request);
            groups.when(() -> GroupsDB.getDomainId("autotest.invalid")).thenReturn(2);
            assertEquals(domainId, CloudToolsForCore.getDomainId());
            stats.when(() -> StatService.processDateRangeString("")).thenReturn(new Date[] { new Date(0), new Date() });
            when(positions.findAllByKeywordIdAndDayDateBetween(eq(42), any(), any(), any())).thenReturn(Page.empty());
            var charts = new GooglePositionRestController(positions, repository);
            var table = new PositionsRestController(repository);
            assertSame(linked, table.getOneItem(42));
            assertTrue(charts.checkItemPerms(position, 1L));
            assertEquals("WebJET", charts.getKeywordTitle(42));
            assertTrue(charts.getLineChartData(42, "").containsKey("WebJET ( autotest.invalid )"));

            verify(repository, atLeastOnce()).findFirstByIdAndDomainId(42L, domainId);
            if (cloud || externalDir) {
                groups.when(() -> GroupsDB.getDomainId("other.invalid")).thenReturn(3);
                request.setDomain("other.invalid");
                assertNull(table.getOneItem(42));
                assertFalse(charts.checkItemPerms(position, 1L));
                assertEquals("", charts.getKeywordTitle(42));
                assertFalse(charts.getLineChartData(42, "").containsKey("WebJET ( autotest.invalid )"));
            }
            verify(positions).findAllByKeywordIdAndDayDateBetween(eq(42), any(), any(), any());
        }
    }

    @Test
    void deletingAnArchivedKeywordExplainsWhyItRemainsListed() {
        var repository = mock(ManagementKeywordsRepository.class);
        var service = mock(PageKeywordsService.class);
        var table = spy(new ManagementKeywordsRestController(repository, null, service));
        var prop = mock(Prop.class);
        doReturn(prop).when(table).getProp();
        try (var domains = mockStatic(CloudToolsForCore.class);
             var events = mockStatic(WebjetEventPublisher.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(1);
            when(prop.getText("components.seo.keywords.measurementsKept")).thenReturn("Measurements kept");
            var row = new ManagementKeywordsEntity();
            row.setId(42L);
            row.setDomainId(1);
            row.setTrackPosition(false);
            row.setActualPosition(5);
            when(repository.findFirstByIdAndDomainId(42L, 1)).thenReturn(Optional.of(row));
            when(service.retire(row)).thenReturn(false, true);
            var result = table.delete(42L, row).getBody();
            assertTrue((Boolean)result.get("result"));
            var notifications = (List<?>)result.get("notify");
            assertEquals(1, notifications.size());
            assertEquals("Measurements kept", ((sk.iway.iwcm.system.datatable.NotifyBean)notifications.get(0)).getText());
            assertFalse(table.delete(42L, row).getBody().containsKey("notify"));
        }
    }

    @Test
    void cannotEditOrDeleteAKeywordFromAnotherDomain() {
        var repository = mock(ManagementKeywordsRepository.class);
        var phrases = mock(PageKeywordsService.class);
        var controller = spy(new ManagementKeywordsRestController(repository, null, phrases));
        var prop = mock(Prop.class);
        doReturn(prop).when(controller).getProp();
        when(prop.getText("datatables.error.recordIsNotEditable")).thenReturn("Not editable");
        var foreign = new ManagementKeywordsEntity();
        foreign.setId(42L);
        foreign.setDomainId(2);
        when(repository.findFirstByIdAndDomainId(42L, 2)).thenReturn(Optional.of(foreign));
        try (var domains = mockStatic(CloudToolsForCore.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(1);
            var edit = assertThrows(RuntimeException.class, () -> controller.editItem(foreign, 42L));
            var delete = assertThrows(RuntimeException.class, () -> controller.deleteItem(foreign, 42L));
            assertEquals("Not editable", edit.getMessage());
            assertEquals("Not editable", delete.getMessage());
            verify(repository, times(2)).findFirstByIdAndDomainId(42L, 1);
            verifyNoInteractions(phrases);
        }
    }

    @Test
    void savingWithAnExplicitOrRetainedPageRequiresEditPermission() {
        var repository = mock(ManagementKeywordsRepository.class);
        var editor = mock(EditorFacade.class);
        var phrases = mock(PageKeywordsService.class);
        var controller = spy(new ManagementKeywordsRestController(repository, editor, phrases));
        var user = mock(Identity.class);
        var prop = mock(Prop.class);
        doReturn(user).when(controller).getUser();
        doReturn(prop).when(controller).getProp();
        when(prop.getText("admin.editPage.error")).thenReturn("Page is not editable");
        var linked = new ManagementKeywordsEntity();
        linked.setDocId(17);
        var page = new DocDetails();
        page.setDocId(17);
        var docs = mock(DocDB.class);
        when(docs.getBasicDocDetails(17, false)).thenReturn(page);
        when(repository.findFirstByIdAndDomainId(42L, 2)).thenReturn(Optional.of(linked));
        try (var domains = mockStatic(CloudToolsForCore.class); var cache = mockStatic(DocDB.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(2);
            cache.when(DocDB::getInstance).thenReturn(docs);
            var denied = assertThrows(RuntimeException.class, () -> controller.insertItem(linked));
            assertEquals("Page is not editable", denied.getMessage());
            var partial = new ManagementKeywordsEntity();
            partial.setName("renamed");
            denied = assertThrows(RuntimeException.class, () -> controller.editItem(partial, 42L));
            assertEquals("Page is not editable", denied.getMessage());
            verify(editor, times(2)).isPageEditable(user, page, false);
            verifyNoInteractions(phrases);
        }
    }
}
