package sk.iway.iwcm.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.answerVoid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.file.Files;
import java.nio.file.Path;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GetProtectedFileServlet;
import sk.iway.iwcm.doc.ProtectedFileAccess;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;

/** Checks deployment mappings and routes protected downloads through the filter and servlet using mock requests. */
class ProtectedFileRoutingTest {

    /**
     * Verifies that the path after the alias retains its case and separators.
     * @param path decoded request path
     * @param expected path used for permission checks
     */
    @ParameterizedTest
    @CsvSource({
        "/FILES/Shop/Protected/users/Anna/Invoice.PDF, /files/protected/users/Anna/Invoice.PDF",
        "/files/shop/protected/, /files/protected/",
        "/files/shop/protected, /files/shop/protected",
        "/files/protected/protected/note.txt, /files/protected/protected/note.txt",
        "/files/shop/public/catalog.pdf, /files/shop/public/catalog.pdf"
    })
    void mapsAliasForPermissionChecks(String path, String expected) {
        try (var config = mockStatic(Constants.class)) {
            config.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            assertEquals(expected, ProtectedFileAccess.removeDomainAlias(path));
        }
    }

    /** Checks the filter and named servlet registration used by direct downloads. */
    @Test
    void registersProtectedDownloadRoutes() throws Exception {
        var descriptor = DocumentBuilderFactory.newDefaultInstance().newDocumentBuilder()
                .parse(Path.of("src/main/webapp/WEB-INF/web.xml").toFile());
        var xpath = XPathFactory.newInstance().newXPath();
        assertEquals(PathFilter.class.getName(), xpath.evaluate("//filter[filter-name='Virtual Path Filter']/filter-class", descriptor));
        assertEquals("/*", xpath.evaluate("//filter-mapping[filter-name='Virtual Path Filter']/url-pattern", descriptor));
        assertEquals(GetProtectedFileServlet.class.getName(), xpath.evaluate("//servlet[servlet-name='GetProtectedFile']/servlet-class", descriptor));
        assertEquals("/files/protected/*", xpath.evaluate("//servlet-mapping[servlet-name='GetProtectedFile']/url-pattern", descriptor));
    }

    /** Exercises the named forward with a real file, including the anonymous login and denial responses. */
    @ParameterizedTest
    @CsvSource({"site, anna, 200", "site, , 200", "site, bea, 403", "other, anna, 404"})
    void routesDirectAliasDownloads(String alias, String login, int status, @TempDir Path root) throws Exception {
        String path = "/files/" + alias + "/protected/users/anna/sample file.js";
        Path file = root.resolve(path.substring(1));
        Files.createDirectories(file.getParent());
        Files.writeString(file, "sample file");
        var context = new MockServletContext(root.toUri().toString());
        var dispatcher = mock(RequestDispatcher.class);
        var servlet = new GetProtectedFileServlet();
        doAnswer(answerVoid((ServletRequest req, ServletResponse res) -> servlet.service(req, res)))
                .when(dispatcher).forward(any(), any());
        context.registerNamedDispatcher("GetProtectedFile", dispatcher);

        var request = new MockHttpServletRequest(context, "GET", "/cms" + path.replace(" ", "%20"));
        request.setContextPath("/cms");
        request.setServletPath(path);
        if (login != null) {
            var user = new Identity();
            user.setLoginName(login);
            request.getSession().setAttribute(Constants.USER_KEY, user);
        }
        var response = new MockHttpServletResponse();
        var chain = mock(FilterChain.class);
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var docs = mockStatic(DocDB.class);
             var aliases = mockStatic(MultiDomainFilter.class);
             var redirects = mockStatic(DomainRedirectDB.class)) {
            config.when(Constants::getServletContext).thenReturn(context);
            config.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            docs.when(() -> DocDB.getDomain(request)).thenReturn("site.example");
            aliases.when(() -> MultiDomainFilter.getDomainAlias("site.example")).thenReturn("site");
            new PathFilter().doFilter(request, response, chain);
        }
        verifyNoInteractions(chain);
        assertEquals(status, response.getStatus());
        if (login == null) {
            assertEquals("/components/user/logon.jsp?permsDenied=true", response.getForwardedUrl());
            assertEquals(path.replace(" ", "%20"), request.getSession().getAttribute("afterLogonRedirect"));
        }
        boolean served = login != null && status == 200;
        assertEquals(served ? "sample file" : "", response.getContentAsString());
        if (served) assertTrue(response.getHeader("Cache-Control").contains("no-store"));
    }

    /** Ordinary paths and alias-shaped paths on single-domain installations continue along the filter chain. */
    @ParameterizedTest
    @CsvSource({"true, /files/site/public/sample.txt", "false, /files/site/protected/sample.txt"})
    void delegatesOrdinaryPaths(boolean multiDomain, String path) throws Exception {
        var request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        var chain = new MockFilterChain();
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var docs = mockStatic(DocDB.class);
             var redirects = mockStatic(DomainRedirectDB.class)) {
            config.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(multiDomain);
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            new PathFilter().doFilter(request, new MockHttpServletResponse(), chain);
        }
        assertSame(request, chain.getRequest());
    }
}
