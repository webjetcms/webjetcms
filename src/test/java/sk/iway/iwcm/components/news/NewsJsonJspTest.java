package sk.iway.iwcm.components.news;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.jsp.JspFactory;
import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.test.BaseWebjetTest;

class NewsJsonJspTest extends BaseWebjetTest {
    private static final String NEWS = "/components/news/news-json.jsp";
    private final MockServletContext web = new MockServletContext(
            Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
        @Override public JspConfigDescriptor getJspConfigDescriptor() { return null; }
    };

    /** A legacy JSONP parameter must leave the JSON feed unchanged. */
    @Test
    void ignoresCallback(@TempDir Path scratch) throws Exception {
        JspFactory previousFactory = JspFactory.getDefaultFactory();
        JspServlet jsp = new JspServlet();
        try (var docs = mockStatic(DocDB.class)) {
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            JspFactory.setDefaultFactory(new JspFactoryImpl());
            web.setAttribute(ServletContext.TEMPDIR, scratch.toFile());
            web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
            StandardJarScanner scanner = new StandardJarScanner();
            scanner.setScanClassPath(false);
            web.setAttribute("org.apache.tomcat.JarScanner", scanner);
            new JasperInitializer().onStartup(Set.of(), web);
            jsp.init(new MockServletConfig(web, "jsp"));

            String json = render(jsp, null);
            assertEquals("News item", new JSONArray(json).getJSONObject(0).getString("title"));
            assertEquals(json, render(jsp, "showNews"));
        } finally {
            jsp.destroy();
            JspFactory.setDefaultFactory(previousFactory);
        }
    }

    private String render(JspServlet jsp, String callback) throws Exception {
        var request = new MockHttpServletRequest(web, "GET", NEWS);
        request.setServletPath(NEWS);
        if (callback != null) request.setParameter("callback", callback);
        DocDetails item = new DocDetails();
        item.setTitle("News item");
        item.setData("Article text");
        request.setAttribute("novinky", List.of(item));
        var response = new MockHttpServletResponse();
        jsp.service(request, response);
        assertEquals(200, response.getStatus());
        assertEquals("application/json", response.getContentType().split(";")[0]);
        return response.getContentAsString();
    }
}
