package sk.iway.iwcm.users;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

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
import org.apache.tomcat.util.scan.StandardJarScanFilter;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.util.UriComponentsBuilder;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsEntity;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.helpers.MailHelper;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Renders both public login templates and isolates account lookup and email delivery. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LogonPasswordResetJspTest extends BaseWebjetTest {
    private static final String LOGON = "/components/user/logon.jsp";
    private static final String CUSTOM = "/components/aceintegration/user/logon-custom.jsp";
    private static final String PAGE = "/member-login/";
    private final MockServletContext web = new MockServletContext(
            Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
        @Override public JspConfigDescriptor getJspConfigDescriptor() { return null; }
    };
    private final JspServlet jsp = new JspServlet();
    private JspFactory previousFactory;

    @BeforeAll
    void startJasper(@TempDir Path scratch) throws Exception {
        previousFactory = JspFactory.getDefaultFactory();
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        web.setAttribute(ServletContext.TEMPDIR, scratch.toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        var scanner = new StandardJarScanner();
        var filter = new StandardJarScanFilter();
        filter.setDefaultTldScan(false);
        filter.setTldScan("jakarta.servlet.jsp.jstl-*.jar");
        scanner.setJarScanFilter(filter);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        new JasperInitializer().onStartup(Set.of(), web);
        jsp.init(new MockServletConfig(web, "jsp"));
    }

    @AfterAll
    void stopJasper() {
        jsp.destroy();
        JspFactory.setDefaultFactory(previousFactory);
    }

    /** Viewing the login page or submitting a blank identifier must never initiate recovery. */
    @ParameterizedTest
    @ValueSource(strings = {LOGON, CUSTOM})
    void onlyNonblankPostsCanRequestRecovery(String template) throws Exception {
        try (var service = mockStatic(UserChangePasswordService.class)) {
            var get = request(template, "GET", "visitor");
            get.setAttribute("error.logon.wrong.pass", "true");
            var form = Jsoup.parse(render(get).getContentAsString());
            assertEquals("post", form.expectFirst("form[name=passwdSendForm]").attr("method"));
            assertTrue(form.select(".alert-success").isEmpty());
            var blank = render(request(template, "POST", "  "));
            assertTrue(Jsoup.parse(blank.getContentAsString()).select(".alert-success").isEmpty());
            service.verifyNoInteractions();
        }
    }

    /** Lookup success and both legacy missing-account outcomes must produce the same public response. */
    @ParameterizedTest
    @CsvSource({LOGON + ",true", LOGON + ",false", CUSTOM + ",true", CUSTOM + ",false"})
    void sameConfirmationForKnownAndUnknownAccounts(String template, boolean formLoginProtect) throws Exception {
        String login = "somebody";
        String email = "private@example.org";
        var account = new UserDetailsEntity();
        account.setId(17L);
        account.setLogin(login);
        account.setEmail(email);
        var users = mock(UserDetailsRepository.class);
        when(users.findByLoginOrderByIdDesc(login)).thenReturn(List.of(account)).thenReturn(List.of());
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
             var spam = mockStatic(SpamProtection.class);
             var audit = mockStatic(Adminlog.class);
             var mail = mockConstruction(MailHelper.class, withSettings().defaultAnswer(RETURNS_SELF))) {
            config.when(() -> Constants.getBoolean("formLoginProtect")).thenReturn(formLoginProtect);
            config.when(() -> Constants.getBoolean("passwordUseHash")).thenReturn(true);
            tools.when(() -> Tools.getSpringBean("userDetailsRepository", UserDetailsRepository.class)).thenReturn(users);
            spam.when(() -> SpamProtection.canPost(eq("passwordSend"), isNull(), any())).thenReturn(true);

            var known = request(template, "POST", login);
            String html = render(known).getContentAsString();
            assertEquals(PAGE, known.getAttribute("sendPasswordUrl"));
            assertEquals(email, known.getAttribute("passResultEmail"));
            assertFalse(Jsoup.parse(html).expectFirst(".alert-success").text().isBlank());
            assertFalse(html.contains(email));
            var unknown = request(template, "POST", login);
            assertEquals(html, render(unknown).getContentAsString());
            assertEquals(formLoginProtect ? "@" : null, unknown.getAttribute("passResultEmail"));
            verify(users, times(2)).findByLoginOrderByIdDesc(login);
            assertEquals(1, mail.constructed().size());
            MailHelper message = mail.constructed().get(0);
            verify(message).addRecipient(email);
            verify(message).send();
            assertEmailOpensPasswordChange(template, message);
        }
    }

    /** A rate-limited submission displays the blocking message and suppresses the confirmation. */
    @ParameterizedTest
    @ValueSource(strings = {LOGON, CUSTOM})
    void blockedSubmissionShowsOnlyError(String template) throws Exception {
        try (var spam = mockStatic(SpamProtection.class)) {
            var post = request(template, "POST", "visitor");
            var html = Jsoup.parse(render(post).getContentAsString());
            spam.verify(() -> SpamProtection.canPost("passwordSend", null, post));
            assertFalse(html.expectFirst(".alert-danger").text().isBlank());
            assertTrue(html.select(".alert-success").isEmpty());
        }
    }

    private void assertEmailOpensPasswordChange(String template, MailHelper message) throws Exception {
        var body = ArgumentCaptor.forClass(String.class);
        verify(message).setMessage(body.capture());
        var link = UriComponentsBuilder.fromUriString(Jsoup.parse(body.getValue()).expectFirst("a[href]").attr("href")).build();
        assertEquals(PAGE, link.getPath());
        var get = request(template, "GET", null);
        link.getQueryParams().forEach((name, values) -> get.setParameter(name, values.get(0)));
        try (var service = mockStatic(UserChangePasswordService.class)) {
            assertEquals("/components/user/change_password.jsp", render(get).getIncludedUrl());
            service.verifyNoInteractions();
        }
    }

    private MockHttpServletRequest request(String template, String method, String login) {
        var request = new MockHttpServletRequest(web, method, template);
        request.setServletPath(template);
        request.setAttribute("path_filter_orig_path", PAGE);
        if (login != null) request.setParameter("loginName", login);
        return request;
    }

    private MockHttpServletResponse render(MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        jsp.service(request, response);
        assertEquals(200, response.getStatus());
        return response;
    }
}
