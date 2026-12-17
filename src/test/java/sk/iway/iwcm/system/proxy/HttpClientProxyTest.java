package sk.iway.iwcm.system.proxy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.Authenticator;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.webjetcms.ai.AiClient;
import com.webjetcms.ai.AiProviderConfig;
import com.webjetcms.ai.provider.openai.OpenAiProvider;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.providers.WebjetAiConfigurationService;
import sk.iway.iwcm.components.ai.providers.openai.OpenAiService;
import sk.iway.iwcm.components.offline.OfflineService;
import sk.iway.iwcm.components.proxy.ProxyByHttpClient4;
import sk.iway.iwcm.components.proxy.jpa.ProxyBean;
import sk.iway.iwcm.system.datatable.json.LabelValue;

@Timeout(15)
class HttpClientProxyTest {

    enum Client { TOOLS_GET, TOOLS_POST, AI_MODELS, PROXY_MODULE, OFFLINE }

    private static final String HOST = "127.0.0.1";
    private static final String DIRECT_BODY = "direct";
    private static final String PROXY_BODY = "proxy";

    private final Map<String, String> originalProperties = new HashMap<>();
    private final Map<String, String> originalConstants = new HashMap<>();
    private final AtomicInteger proxyRequests = new AtomicInteger();
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastProxyAuthorization = new AtomicReference<>();
    private final AtomicReference<String> lastTargetAuthorization = new AtomicReference<>();
    private ProxySelector originalSelector;
    private Authenticator originalAuthenticator;
    private SSLSocketFactory originalSslSocketFactory;
    private HttpServer target;
    private HttpServer proxy;
    private volatile boolean requireProxyAuth;
    private volatile boolean requireTargetAuth;

    @BeforeEach
    void setUp() throws IOException {
        originalSelector = ProxySelector.getDefault();
        originalAuthenticator = Authenticator.getDefault();
        originalSslSocketFactory = HttpsURLConnection.getDefaultSSLSocketFactory();
        for (String key : List.of("http.proxyHost", "http.proxyPort", "https.proxyHost", "https.proxyPort", "http.nonProxyHosts", "http.proxySet")) {
            originalProperties.put(key, System.getProperty(key));
        }
        for (String key : List.of("proxyUser", "proxyPassword", "natUrlTranslate")) {
            originalConstants.put(key, Constants.getString(key));
            Constants.setString(key, "");
        }
        ProxySelector.setDefault(null);
        Authenticator.setDefault(null);
        target = HttpServer.create(new InetSocketAddress(HOST, 0), 0);
        target.createContext("/", exchange -> respond(exchange, false));
        target.start();
        proxy = HttpServer.create(new InetSocketAddress(HOST, 0), 0);
        proxy.createContext("/", exchange -> respond(exchange, true));
        proxy.start();
    }

    @AfterEach
    void tearDown() {
        if (target != null) target.stop(0);
        if (proxy != null) proxy.stop(0);
        ProxySelector.setDefault(originalSelector);
        Authenticator.setDefault(originalAuthenticator);
        HttpsURLConnection.setDefaultSSLSocketFactory(originalSslSocketFactory);
        originalProperties.forEach((key, value) -> {
            if (value == null) System.clearProperty(key);
            else System.setProperty(key, value);
        });
        originalConstants.forEach(Constants::setString);
    }

    @ParameterizedTest
    @EnumSource(Client.class)
    void usesConfiguredProxy(Client client) throws Exception {
        configureProxy("");
        assertEquals(PROXY_BODY, download(client));
        assertEquals(1, proxyRequests.get());
    }

    @ParameterizedTest
    @EnumSource(Client.class)
    void bypassesProxyForExcludedHost(Client client) throws Exception {
        configureProxy(HOST);
        assertEquals(DIRECT_BODY, download(client));
        assertEquals(0, proxyRequests.get());
    }

    @ParameterizedTest
    @EnumSource(Client.class)
    void bypassesProxyForWildcardHost(Client client) throws Exception {
        configureProxy(" localhost, *.firma.sk | 127.* ");
        assertEquals(DIRECT_BODY, download(client));
        assertEquals(0, proxyRequests.get());
    }

    @ParameterizedTest
    @EnumSource(Client.class)
    void connectsDirectlyWithoutProxy(Client client) throws Exception {
        assertEquals(DIRECT_BODY, download(client));
        assertEquals(0, proxyRequests.get());
    }

    @ParameterizedTest
    @EnumSource(Client.class)
    void authenticatesUsingWebjetProxyCredentials(Client client) throws Exception {
        requireProxyAuth = true;
        configureProxy("");
        assertEquals(PROXY_BODY, download(client));
        assertEquals(basic("proxy-user:proxy-password"), lastProxyAuthorization.get());
    }

    @Test
    void keepsTargetAndProxyCredentialsSeparate() throws Exception {
        requireProxyAuth = true;
        requireTargetAuth = true;
        configureProxy("");
        assertEquals(PROXY_BODY, download(Client.PROXY_MODULE));
        assertEquals(basic("proxy-user:proxy-password"), lastProxyAuthorization.get());
        assertEquals(basic("target-user:target-password"), lastTargetAuthorization.get());
    }

    /** The upstream receives its own cookie across relative redirects within a single visitor request. */
    @ParameterizedTest
    @CsvSource({"302,GET,GET", "303,POST,GET", "307,POST,POST", "308,POST,POST"})
    void preservesUpstreamCookieAcrossRedirects(int status, String initialMethod, String finalMethod) throws Exception {
        target.createContext("/remote/start", exchange -> {
            exchange.getResponseHeaders().set("Set-Cookie", "wizard=step; Path=/remote");
            redirect(exchange, status, "forms/step");
        });
        target.createContext("/remote/forms/step", exchange -> redirect(exchange, 307, "done"));
        target.createContext("/remote/forms/done", exchange -> {
            String result = exchange.getRequestMethod() + " " + exchange.getRequestHeaders().getFirst("Cookie");
            byte[] body = result.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        MockHttpServletResponse response = visitProxy(initialMethod, "/local/start");
        assertEquals(200, response.getStatus());
        assertEquals(finalMethod + " wizard=step", response.getContentAsString());
        assertNull(response.getHeader("Set-Cookie"));
        assertEquals("GET null", visitProxy("GET", "/local/forms/done").getContentAsString());
    }

    @ParameterizedTest
    @CsvSource({"204, ''", "404, missing"})
    void preservesFinalStatusAfterCookieRedirectWithoutContentType(int status, String body) throws Exception {
        target.createContext("/remote/start", exchange -> {
            exchange.getResponseHeaders().set("Set-Cookie", "wizard=step; Path=/remote");
            redirect(exchange, 307, "done");
        });
        target.createContext("/remote/done", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.isEmpty() ? -1 : bytes.length);
            if (!body.isEmpty()) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        MockHttpServletResponse response = visitProxy("POST", "/local/start");
        assertEquals(status, response.getStatus());
        assertEquals(body, response.getContentAsString());
    }

    @ParameterizedTest
    @CsvSource({"206, bytes=0-2, bytes 0-2/9, abc", "416, bytes=10-, bytes */9, ''"})
    void preservesContentRange(int status, String range, String contentRange, String body) throws Exception {
        AtomicReference<String> encoding = new AtomicReference<>();
        target.createContext("/remote/file", exchange -> {
            encoding.set(exchange.getRequestHeaders().getFirst("Accept-Encoding"));
            if (range.equals(exchange.getRequestHeaders().getFirst("Range"))) {
                exchange.getResponseHeaders().set("Content-Range", contentRange);
            }
            exchange.sendResponseHeaders(status, body.isEmpty() ? -1 : body.length());
            if (!body.isEmpty()) exchange.getResponseBody().write(body.getBytes(StandardCharsets.UTF_8));
            exchange.close();
        });
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/local/file");
        request.addHeader("Range", range);
        request.addHeader("Accept-Encoding", "gzip");
        MockHttpServletResponse response = visitProxy(request);
        assertEquals("identity", encoding.get());
        assertEquals(status, response.getStatus());
        assertEquals(contentRange, response.getHeader("Content-Range"));
        assertEquals(body, response.getContentAsString());
    }

    @ParameterizedTest
    @CsvSource({"200, 'br, gzip', 200", "206, gzip, 206", "206, identity, 502", "206, 'gzip;q=0, *', 502"})
    void handlesEncodedResponseToRangeRequest(int upstreamStatus, String acceptEncoding, int expectedStatus) throws Exception {
        byte[] gzip = Base64.getDecoder().decode("H4sIAAAAAAAC/0tMSgYAwkEkNQMAAAA="); // gzip of "abc"
        byte[] body = upstreamStatus == 206 ? Arrays.copyOf(gzip, 8) : gzip;
        String contentRange = "bytes 0-7/" + gzip.length;
        target.createContext("/remote/file", exchange -> {
            exchange.getResponseHeaders().set("Content-Encoding", "gzip");
            if (upstreamStatus == 206) exchange.getResponseHeaders().set("Content-Range", contentRange);
            exchange.sendResponseHeaders(upstreamStatus, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/local/file");
        request.addHeader("Range", "bytes=0-7");
        request.addHeader("Accept-Encoding", acceptEncoding);
        MockHttpServletResponse response = visitProxy(request);
        assertEquals(expectedStatus, response.getStatus());
        assertEquals(expectedStatus == 206 ? contentRange : null, response.getHeader("Content-Range"));
        assertEquals(expectedStatus == 502 ? null : "gzip", response.getHeader("Content-Encoding"));
        assertArrayEquals(expectedStatus == 502 ? new byte[0] : body, response.getContentAsByteArray());
    }

    @ParameterizedTest
    @CsvSource({"42, /local/orders/42", "/outside,"})
    void mapsCreatedLocationOnlyWithinProxy(String location, String expected) throws Exception {
        target.createContext("/remote/orders/new", exchange -> redirect(exchange, 201, location));
        MockHttpServletResponse response = visitProxy("POST", "/local/orders/new");
        assertEquals(201, response.getStatus());
        assertEquals(expected, response.getHeader("Location"));
    }

    /** Stateless redirects keep the browser URL, while every hop in a cookie flow stays within its mapping. */
    @Test
    void rewritesStatelessRedirectsAndBoundsCookieRedirects() throws Exception {
        target.createContext("/remote/start", exchange -> redirect(exchange, 302, "next?step=2#details"));
        MockHttpServletResponse response = visitProxy("GET", "/local/start");
        assertEquals(302, response.getStatus());
        assertEquals("/local/next?step=2#details", response.getHeader("Location"));

        target.createContext("/remote/cookies", exchange -> {
            exchange.getResponseHeaders().set("Set-Cookie", "wizard=step; Path=/remote");
            redirect(exchange, 302, "step");
        });
        target.createContext("/remote/step", exchange -> redirect(exchange, 302, "/outside"));
        assertEquals(502, visitProxy("GET", "/local/cookies").getStatus());
        target.removeContext("/remote/step");
        target.createContext("/remote/step", exchange -> redirect(exchange, 302, "step"));
        assertEquals(502, visitProxy("GET", "/local/cookies").getStatus());
    }

    private MockHttpServletResponse visitProxy(String method, String path) throws Exception {
        return visitProxy(new MockHttpServletRequest(method, path));
    }

    private MockHttpServletResponse visitProxy(MockHttpServletRequest request) throws Exception {
        ProxyBean mapping = new ProxyBean();
        mapping.setProxyMethod("ProxyByHttpClient4");
        mapping.setLocalUrl("/local/");
        mapping.setRemoteUrl("/remote/");
        mapping.setRemoteServer(HOST);
        mapping.setRemotePort(target.getAddress().getPort());
        mapping.setIncludeExt("");
        mapping.setEncoding("utf-8");
        request.setUserPrincipal(() -> "test-user");
        request.addHeader("Cookie", "cms=local");
        MockHttpServletResponse response = new MockHttpServletResponse();
        ProxyByHttpClient4.service(mapping, request, response);
        return response;
    }

    private static void redirect(HttpExchange exchange, int status, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(status, -1);
        exchange.close();
    }

    private void configureProxy(String exceptions) {
        Constants.setString("proxyUser", "proxy-user");
        Constants.setString("proxyPassword", "proxy-password");
        int port = proxy.getAddress().getPort();
        WebJETProxySelector.initProxy(HOST, port, "proxy-user", "proxy-password", exceptions, HOST, port);
        WebJETProxySelector.setAuthenticator();
    }

    private String download(Client client) throws Exception {
        String url = "http://" + HOST + ":" + target.getAddress().getPort() + "/file.json";
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/local/file.json");
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        request.setContentType("application/x-www-form-urlencoded");
        request.setUserPrincipal(() -> "test-user");
        switch (client) {
            case TOOLS_GET:
                return Tools.downloadUrl(url, request);
            case TOOLS_POST:
                request.setMethod("POST");
                request.addParameter("text", "test value");
                String response = Tools.downloadUrl(url, request);
                assertEquals("POST", lastMethod.get());
                assertEquals("text=test+value", lastBody.get());
                return response;
            case AI_MODELS:
                WebjetAiConfigurationService configuration = mock(WebjetAiConfigurationService.class);
                AiProviderConfig providerConfig = AiProviderConfig.builder("test-api-key")
                    .baseUri(URI.create("http://" + HOST + ":" + target.getAddress().getPort() + "/"))
                    .allowInsecureHttpForLocalTesting()
                    .build();
                try (AiClient aiClient = AiClient.of(new OpenAiProvider())) {
                    OpenAiService service = new OpenAiService(aiClient, configuration);
                    when(configuration.resolve(service, request)).thenReturn(providerConfig);
                    List<LabelValue> models = service.getSupportedModels(null, request);
                    assertEquals(1, models.size());
                    return models.get(0).getLabel();
                }
            case PROXY_MODULE:
                ProxyBean mapping = new ProxyBean();
                mapping.setProxyMethod("ProxyByHttpClient4");
                mapping.setLocalUrl("/local/");
                mapping.setRemoteUrl("/");
                mapping.setRemoteServer("http://" + HOST);
                mapping.setRemotePort(target.getAddress().getPort());
                mapping.setIncludeExt("");
                if (requireTargetAuth) {
                    mapping.setAuthMethod("basic");
                    mapping.setAuthUsername("target-user");
                    mapping.setAuthPassword("target-password");
                }
                MockHttpServletResponse servletResponse = new MockHttpServletResponse();
                ProxyByHttpClient4.service(mapping, request, servletResponse);
                assertEquals(200, servletResponse.getStatus());
                return servletResponse.getContentAsString();
            case OFFLINE:
                return OfflineService.downloadUrl(url, "test-context-key", request);
            default:
                throw new IllegalArgumentException("Unexpected client: " + client);
        }
    }

    private void respond(HttpExchange exchange, boolean viaProxy) throws IOException {
        try {
            lastMethod.set(exchange.getRequestMethod());
            lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (viaProxy) {
                proxyRequests.incrementAndGet();
                String proxyAuthorization = exchange.getRequestHeaders().getFirst("Proxy-Authorization");
                String targetAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
                lastProxyAuthorization.set(proxyAuthorization);
                lastTargetAuthorization.set(targetAuthorization);
                if (requireProxyAuth && basic("proxy-user:proxy-password").equals(proxyAuthorization) == false) {
                    exchange.getResponseHeaders().add("Proxy-Authenticate", "Basic realm=\"proxy\"");
                    exchange.sendResponseHeaders(407, -1);
                    return;
                }
                if (requireTargetAuth && basic("target-user:target-password").equals(targetAuthorization) == false) {
                    exchange.getResponseHeaders().add("WWW-Authenticate", "Basic realm=\"target\"");
                    exchange.sendResponseHeaders(401, -1);
                    return;
                }
            }
            String responseBody = viaProxy ? PROXY_BODY : DIRECT_BODY;
            String contentType = "text/plain; charset=UTF-8";
            if ("/models".equals(exchange.getRequestURI().getPath())) {
                responseBody = "{\"data\":[{\"id\":\"" + responseBody + "\"}]}";
                contentType = "application/json; charset=UTF-8";
            }
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", contentType);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        } finally {
            exchange.close();
        }
    }

    private static String basic(String credentials) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
