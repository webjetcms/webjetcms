package sk.iway.iwcm.logon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.jsp.JspException;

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
import sk.iway.iwcm.tags.CombineTag;

class TwoFactorLogonFormTest {

    private static final Path JSP = Path.of("src/main/webapp/admin/skins/webjet8/logon-spring-2fa.jsp");

    @ParameterizedTest
    @CsvSource({
        "'',   /admin/logon/",
        "'',   /admin/logon/changePassword",
        "/cms, /admin/logon/",
        "/cms, /admin/logon/changePassword"
    })
    void loadsQrScriptsAndPostsToLogonInTheCurrentContext(String contextPath, String path) throws Exception {
        var request = new MockHttpServletRequest("POST", contextPath + path);
        request.setContextPath(contextPath);
        request.setServletPath(path);
        if (path.endsWith("/changePassword")) request.setParameter("newPassword", "before/cms/after");
        var response = new MockHttpServletResponse();
        var jsp = Jsoup.parse(Files.readString(JSP));

        try (var app = new StaticWebApplicationContext()) {
            app.setServletContext(request.getServletContext());
            app.refresh();
            request.setAttribute(RequestContext.WEB_APPLICATION_CONTEXT_ATTRIBUTE, app);
            new ContextFilter().doFilter(request, response, (req, res) -> {
                assertEquals(request.getParameter("newPassword"), req.getParameter("newPassword"));
                res.setContentType("text/html;charset=UTF-8");
                res.getWriter().write(jsp.expectFirst("script[src$=qrcode.js]").outerHtml());
                var page = new MockPageContext(req.getServletContext(), (HttpServletRequest) req, (HttpServletResponse) res);
                try {
                    renderLogonForm(jsp, page);
                } catch (JspException e) {
                    throw new ServletException(e);
                }
            });
        }

        var html = Jsoup.parse(response.getContentAsString());
        assertEquals(contextPath + "/admin/scripts/qrcode.js", html.expectFirst("script[src$=qrcode.js]").attr("src"));
        String jquerySrc = html.expectFirst("script[src*=adminJqueryJs]").attr("src");
        assertEquals(contextPath + "/admin/scripts/combine.jsp", URI.create(jquerySrc).getPath());
        Element form = html.expectFirst("form[name=logonForm]");
        assertEquals("post", form.attr("method"));
        assertEquals(contextPath + "/admin/logon/", form.attr("action"));
    }

    // Execute the JSP tags needed for QR setup and login without starting a servlet container.
    private static void renderLogonForm(Element jsp, MockPageContext page) throws JspException {
        Element jquery = jsp.expectFirst("iwcm|combine[set=adminJqueryJs]");
        var combine = new CombineTag();
        combine.setPageContext(page);
        combine.setType(jquery.attr("type"));
        combine.setSet(jquery.attr("set"));
        combine.doEndTag();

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
