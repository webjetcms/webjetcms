package sk.iway.iwcm.logon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.jsp.JspException;

import org.apache.taglibs.standard.lang.support.ExpressionEvaluatorManager;
import org.apache.taglibs.standard.tag.rt.core.UrlTag;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPageContext;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.support.RequestContext;
import org.springframework.web.servlet.tags.form.FormTag;

import sk.iway.iwcm.system.context.ContextFilter;

class TwoFactorLogonFormTest {

    private static final Path JSP = Path.of("src/main/webapp/admin/skins/webjet8/logon-spring-2fa.jsp");

    @ParameterizedTest
    @CsvSource({
        "'',   /admin/logon/",
        "'',   /admin/logon/changePassword",
        "/cms, /admin/logon/",
        "/cms, /admin/logon/changePassword"
    })
    void postsToLogonInTheCurrentContext(String contextPath, String path) throws Exception {
        var request = new MockHttpServletRequest("POST", contextPath + path);
        request.setContextPath(contextPath);
        request.setServletPath(path);
        var response = new MockHttpServletResponse();
        var jsp = Jsoup.parse(Files.readString(JSP));

        try (var app = new StaticWebApplicationContext()) {
            app.setServletContext(request.getServletContext());
            app.refresh();
            request.setAttribute(RequestContext.WEB_APPLICATION_CONTEXT_ATTRIBUTE, app);
            new ContextFilter().doFilter(request, response, (req, res) -> {
                res.setContentType("text/html;charset=UTF-8");
                var page = new MockPageContext(req.getServletContext(), (HttpServletRequest) req, (HttpServletResponse) res);
                try {
                    renderLogonForm(jsp, page);
                } catch (JspException e) {
                    throw new ServletException(e);
                }
            });
        }

        Element form = Jsoup.parse(response.getContentAsString()).expectFirst("form[name=logonForm]");
        assertEquals("post", form.attr("method"));
        assertEquals(contextPath + "/admin/logon/", form.attr("action"));
    }

    // Execute the JSP's URL and form tags in source order without starting a servlet container.
    private static void renderLogonForm(Element jsp, MockPageContext page) throws JspException {
        for (Element tag : jsp.select("c|url, form|form[name=logonForm]")) {
            if ("c:url".equals(tag.tagName())) {
                var url = new UrlTag();
                url.setPageContext(page);
                url.setVar(tag.attr("var"));
                url.setValue(tag.attr("value"));
                url.doStartTag();
                url.doEndTag();
            } else {
                var form = new FormTag();
                form.setPageContext(page);
                form.setName(tag.attr("name"));
                form.setMethod(tag.attr("method"));
                form.setModelAttribute(tag.attr("modelAttribute"));
                form.setAction((String) ExpressionEvaluatorManager.evaluate("action", tag.attr("action"), String.class, page));
                form.doStartTag();
                form.doEndTag();
                form.doFinally();
            }
        }
    }
}
