package sk.iway.iwcm.rag.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.rag.search.MarkdownSearchService;
import sk.iway.iwcm.rag.search.RagService;
import sk.iway.iwcm.rag.search.SemanticSearchService;
import sk.iway.iwcm.rag.service.MarkdownSourceService;
import sk.iway.iwcm.rag.service.RagEntityType;
import sk.iway.iwcm.rag.vectorjpa.EmbeddingChunkRepository;
import sk.iway.iwcm.rest.DocRestController;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.stat.StatWriteBuffer;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies IP restrictions, authentication and request throttling on the public Markdown search endpoint. */
class MarkdownSearchRestControllerTest extends BaseWebjetTest {

    private final SemanticSearchService semanticSearch = mock(SemanticSearchService.class);
    private final EmbeddingChunkRepository repository = mock(EmbeddingChunkRepository.class);
    private final RagService ragService = mock(RagService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MarkdownSearchRestController(
        new MarkdownSearchService(new MarkdownSourceService(), semanticSearch, repository, ragService))).build();
    private final String originalFolders = Constants.getString("ragMarkdownFolders");
    private final String originalAllowedIps = Constants.getString("restAllowedIpAddresses-MarkdownSearchRestController");
    private final String originalGlobalAllowedIps = Constants.getString("restAllowedIpAddresses");
    private final boolean originalRequireLogin = Constants.getBoolean("ragMarkdownSearchRequireLogin");
    private final String originalDisabledIps = Constants.getString("spamProtectionDisabledIPs");
    private final Map<String, Integer> originalSpamLimits = Map.of(
        "spamProtectionTimeout-search", Constants.getInt("spamProtectionTimeout-search"),
        "spamProtectionHourlyLimit-search", Constants.getInt("spamProtectionHourlyLimit-search"),
        "spamProtectionIgnoreFirstRequests-search", Constants.getInt("spamProtectionIgnoreFirstRequests-search", -1)
    );
    private MockedStatic<StatWriteBuffer> statWrites;

    @BeforeEach
    void configureSearchLimits() {
        statWrites = mockStatic(StatWriteBuffer.class);
        when(semanticSearch.isAvailable()).thenReturn(true);
        SpamProtection.clearAll();
        Constants.setString("restAllowedIpAddresses-MarkdownSearchRestController", "*");
        Constants.setInt("spamProtectionTimeout-search", 10);
        Constants.setInt("spamProtectionHourlyLimit-search", 200);
        Constants.setInt("spamProtectionIgnoreFirstRequests-search", 0);
        Constants.setString("spamProtectionDisabledIPs", "");
    }

    @AfterEach
    void restoreConfiguration() {
        statWrites.close();
        SpamProtection.clearAll();
        Constants.setString("ragMarkdownFolders", originalFolders);
        Constants.setString("restAllowedIpAddresses-MarkdownSearchRestController", originalAllowedIps);
        Constants.setString("restAllowedIpAddresses", originalGlobalAllowedIps);
        Constants.setBoolean("ragMarkdownSearchRequireLogin", originalRequireLogin);
        Constants.setString("spamProtectionDisabledIPs", originalDisabledIps);
        originalSpamLimits.forEach(Constants::setInt);
    }

    /** Reports unavailable search before validating the query or calling AI providers. */
    @Test
    void returnsServiceUnavailable() throws Exception {
        when(semanticSearch.isAvailable()).thenReturn(false);
        try (var domains = mockStatic(CloudToolsForCore.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(7);
            mvc.perform(get("/rest/v1/rag/markdown/search").param("query", "").param("language", "sk"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Cache-Control", "no-store"));
            verify(semanticSearch).isAvailable();
            verifyNoMoreInteractions(semanticSearch);
            verifyNoInteractions(repository, ragService);
        }
    }

    /** Uses global IP access for an empty controller setting and gives explicit controller rules precedence. */
    @ParameterizedTest
    @CsvSource({
        "'',127.0.0.1,127.0.0.1,false,200",
        "'',127.0.0.1,203.0.113.7,false,401",
        "'',127.0.0.1,203.0.113.7,true,401",
        "'',*,203.0.113.7,false,200",
        "'   ',*,203.0.113.7,false,200",
        "'',203.0.113.,203.0.113.7,false,200",
        "'','',127.0.0.1,true,401",
        "'',127.0.0.1,127.0.0.10,false,401",
        "192.168.1.5,*,192.168.1.50,false,401",
        "192.168.1.,'',192.168.1.50,false,200",
        "192.168.1,'',192.168.10.8,false,200",
        "0.1.2.3,'',0.1.2.30,false,401",
        "2001:db8:,'',2001:db8::5,false,200",
        "2001:db8::5,'',2001:db8::5,false,200",
        "2001:db8::5,'',2001:db8::50,false,401",
        "::1:2:3:4:5:6:7,'',::1:2:3:4:5:6:70,false,401",
        "::ffff:192.0.2.5,'',::ffff:192.0.2.50,false,401",
        "fe80::1%vlan-1,'',fe80::1%vlan-10,false,401",
        "', ,192.168.1.5',*,203.0.113.7,false,401",
        "' ,192.168.1.5, ',*,192.168.1.5,false,200",
        "192.168.,*,203.0.113.7,true,401",
        "203.0.113.7,127.0.0.1,203.0.113.7,false,200",
        "'192.168.,203.0.113.',127.0.0.1,203.0.113.7,false,200",
        "*,127.0.0.1,203.0.113.7,false,200"
    })
    void appliesControllerOrGlobalAllowedIps(String allowedIps, String globalAllowedIps, String remoteIp,
            boolean loggedIn, int expectedStatus) throws Exception {
        Constants.setString("restAllowedIpAddresses-MarkdownSearchRestController", allowedIps);
        Constants.setString("restAllowedIpAddresses", globalAllowedIps);
        Constants.setBoolean("ragMarkdownSearchRequireLogin", false);
        Constants.setString("ragMarkdownFolders", "/docs/public");
        var request = get("/rest/v1/rag/markdown/search").param("query", "users").param("language", "sk")
            .with(httpRequest -> {
                httpRequest.setRemoteAddr(remoteIp);
                return httpRequest;
            });
        if (loggedIn) request.sessionAttr(Constants.USER_KEY, new Identity());

        try (var domains = mockStatic(CloudToolsForCore.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(7);
            var response = mvc.perform(request).andExpect(status().is(expectedStatus));
            if (expectedStatus == 200) {
                response.andExpect(header().string("Cache-Control", "no-store"));
                verify(semanticSearch).searchChunks(eq("users"), eq(7), eq("sk"), eq(10),
                    eq(RagEntityType.MARKDOWN), eq(Map.of("sourceRoot", "/docs/public")), any());
            } else {
                verifyNoInteractions(semanticSearch);
                domains.verifyNoInteractions();
            }
            verifyNoInteractions(repository, ragService);
        }
    }

    /** Enabling Markdown search alone keeps the documents service closed on loopback by default. */
    @Test
    void enablingMarkdownSearchDoesNotEnableDocuments() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        var denied = assertThrows(ResponseStatusException.class, () -> new DocRestController().isIpAddressAllowed(request));
        assertEquals(HttpStatus.UNAUTHORIZED, denied.getStatusCode());
    }

    /** Allows ordinary users and optionally anonymous visitors to search all configured root types. */
    @ParameterizedTest
    @CsvSource({"true,false,401", "true,true,200", "false,false,200", "false,true,200"})
    void publicEndpointAppliesLoginSetting(boolean requireLogin, boolean loggedIn, int expectedStatus) throws Exception {
        Constants.setBoolean("ragMarkdownSearchRequireLogin", requireLogin);
        Constants.setString("ragMarkdownFolders", "/docs/public,/admin/docs/webjetcms,file:/docs");
        Map<String, Object> filters = Map.of("sourceRoots", List.of(
            "/docs/public/sk/admin", "/admin/docs/webjetcms/sk/admin", "file:/docs/sk/admin"));
        MockHttpServletRequestBuilder request = get("/rest/v1/rag/markdown/search")
            .param("query", "users").param("language", "sk").param("directory", "/sk/admin/");
        if (loggedIn) {
            Identity user = new Identity();
            assertFalse(user.isAdmin());
            request.sessionAttr(Constants.USER_KEY, user);
        }
        try (var domains = mockStatic(CloudToolsForCore.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(7);
            var response = mvc.perform(request)
                .andExpect(status().is(expectedStatus))
                .andExpect(header().string("Cache-Control", "no-store"));
            if (expectedStatus == 200) {
                response.andExpect(content().contentTypeCompatibleWith("application/json"))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("\"results\":[]")));
                verify(semanticSearch).searchChunks(eq("users"), eq(7), eq("sk"), eq(10),
                    eq(RagEntityType.MARKDOWN), eq(filters), any());
            } else {
                verify(semanticSearch).isAvailable();
                verifyNoMoreInteractions(semanticSearch);
            }
            verifyNoInteractions(repository, ragService);
        }
    }

    /** Records accepted searches as WebJET even without results. Rejected requests do not create statistics. */
    @ParameterizedTest
    @CsvSource({"false,60,200,false", "true,60,200,true", "false,-2,1,true", "true,-2,1,false"})
    void throttlesPaidCalls(boolean loggedIn, int timeout, int hourlyLimit, boolean cloud) throws Exception {
        Constants.setBoolean("ragMarkdownSearchRequireLogin", false);
        Constants.setString("ragMarkdownFolders", "/docs/public");
        Constants.setInt("spamProtectionTimeout-search", timeout);
        Constants.setInt("spamProtectionHourlyLimit-search", hourlyLimit);
        var request = get("/rest/v1/rag/markdown/search").param("query", " mariadb ").param("language", "cs");

        try (var domains = mockStatic(CloudToolsForCore.class);
                var installation = mockStatic(InitServlet.class, CALLS_REAL_METHODS);
                var statTables = mockStatic(StatNewDB.class)) {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(7);
            installation.when(InitServlet::isTypeCloud).thenReturn(cloud);
            statTables.when(() -> StatNewDB.getTableSuffix("stat_searchengine")).thenReturn("_2026_12");
            mvc.perform(get("/rest/v1/rag/markdown/search").param("query", "mariadb")
                .param("language", "cs").param("directory", "/en/admin/"))
                .andExpect(status().isBadRequest());
            Constants.setBoolean("ragMarkdownSearchRequireLogin", true);
            mvc.perform(request).andExpect(status().isUnauthorized());
            verify(semanticSearch, times(2)).isAvailable();
            verifyNoMoreInteractions(semanticSearch);
            verifyNoInteractions(repository, ragService);

            Constants.setBoolean("ragMarkdownSearchRequireLogin", loggedIn);
            if (loggedIn) request.sessionAttr(Constants.USER_KEY, new Identity());
            mvc.perform(request).andExpect(status().isOk());
            verify(semanticSearch).searchChunks(eq("mariadb"), eq(7), eq("cs"), eq(10),
                eq(RagEntityType.MARKDOWN), eq(Map.of("sourceRoot", "/docs/public")), any());
            clearInvocations(semanticSearch, repository, ragService);

            mvc.perform(request)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Cache-Control", "no-store"));

            verify(semanticSearch).isAvailable();
            verifyNoMoreInteractions(semanticSearch);
            verifyNoInteractions(repository, ragService);
            statWrites.verify(() -> StatWriteBuffer.add(startsWith("INSERT INTO stat_searchengine_2026_12 "),
                eq("stat_searchengine"), any(Timestamp.class), eq("WebJET"), eq("mariadb"), eq(0), anyString(), eq(cloud ? 7 : 0)));
            statWrites.verifyNoMoreInteractions();
        }
    }

}
