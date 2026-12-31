package sk.iway.iwcm.users;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.http.HttpServletRequest;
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
import org.junit.jupiter.api.Test;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.util.UriComponentsBuilder;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsEntity;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.helpers.MailHelper;
import sk.iway.iwcm.logon.AdminLogonController;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies password recovery through the public and administration login forms. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LogonPasswordResetJspTest extends BaseWebjetTest {
    private static final String LOGON = "/components/user/logon.jsp";
    private static final String CUSTOM = "/components/aceintegration/user/logon-custom.jsp";
    private static final String PAGE = "/member-login/";
    private static final String ADMIN_LOGIN = "/admin/logon/";
    private static final String ADMIN_VIEW = "/admin/skins/webjet8/logon-spring";
    private final MockServletContext web = new MockServletContext(
            Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
        @Override public JspConfigDescriptor getJspConfigDescriptor() { return null; }
    };
    private final JspServlet jsp = new JspServlet();
    private MockMvc adminMvc;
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
        filter.setTldScan("jakarta.servlet.jsp.jstl-*.jar,spring-webmvc-*.jar");
        scanner.setJarScanFilter(filter);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        new JasperInitializer().onStartup(Set.of(), web);
        jsp.init(new MockServletConfig(web, "jsp"));
        adminMvc = MockMvcBuilders.standaloneSetup(new AdminLogonController(mock(UserDetailsRepository.class)))
                .addFilters((request, response, chain) -> {
                    try (var context = SetCharacterEncodingFilter.openIsolatedDataContext((HttpServletRequest) request)) {
                        chain.doFilter(request, response);
                    }
                })
                .build();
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
            config.when(() -> Constants.getString("httpServerName")).thenReturn("portal.example.test");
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

    @Test
    void adminGetBlankRecoveryAndPasswordLoginNeverRequestEmail() throws Exception {
        try (var reset = mockStatic(UserChangePasswordService.class); var init = mockStatic(InitServlet.class, CALLS_REAL_METHODS)) {
            var getForm = adminMvc.perform(get(ADMIN_LOGIN).param("loginName", "visitor")).andReturn();
            var html = Jsoup.parse(renderAdmin(getForm));
            assertEquals("post", html.expectFirst("#sendPasswd").attr("method"));
            assertEquals(ADMIN_LOGIN, html.expectFirst("#sendPasswd").attr("action"));
            assertTrue(html.select(".alert-success").isEmpty());
            adminMvc.perform(post(ADMIN_LOGIN).param("loginName", "  "))
                    .andExpect(model().attributeDoesNotExist("passwordResetRequested"));
            init.when(() -> InitServlet.verify(any())).thenReturn(true);
            adminMvc.perform(post(ADMIN_LOGIN).param("username", "visitor").param("password", ""))
                    .andExpect(handler().methodName("submit")).andExpect(model().attributeExists("errors"));
            reset.verifyNoInteractions();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void adminConfirmationIsIndependentOfAccountLookup(boolean formLoginProtect) throws Exception {
        String login = "editor";
        String email = "private@example.org";
        var account = new UserDetailsEntity();
        account.setId(17L);
        account.setAdmin(true);
        account.setLogin(login);
        account.setEmail(email);
        var users = mock(UserDetailsRepository.class);
        when(users.findByLoginAndAdminTrueOrderByIdDesc(login)).thenReturn(List.of(account)).thenReturn(List.of());
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
             var spam = mockStatic(SpamProtection.class);
             var audit = mockStatic(Adminlog.class);
             var mail = mockConstruction(MailHelper.class, withSettings().defaultAnswer(RETURNS_SELF))) {
            config.when(() -> Constants.getBoolean("formLoginProtect")).thenReturn(formLoginProtect);
            config.when(() -> Constants.getBoolean("passwordUseHash")).thenReturn(true);
            config.when(() -> Constants.getString("httpServerName")).thenReturn("admin.example.test");
            tools.when(() -> Tools.getSpringBean("userDetailsRepository", UserDetailsRepository.class)).thenReturn(users);
            spam.when(() -> SpamProtection.canPost(eq("passwordSend"), isNull(), any())).thenReturn(true);

            var known = adminMvc.perform(post(ADMIN_LOGIN).param("loginName", login)).andReturn();
            var unknown = adminMvc.perform(post(ADMIN_LOGIN).param("loginName", login)).andReturn();
            String knownHtml = renderAdmin(known);
            String unknownHtml = renderAdmin(unknown);
            var knownForm = Jsoup.parse(knownHtml).expectFirst("#logon-form-wrapper");
            assertFalse(knownForm.expectFirst(".alert-success").text().isBlank());
            assertEquals(knownForm.html(), Jsoup.parse(unknownHtml).expectFirst("#logon-form-wrapper").html());
            assertFalse(knownHtml.contains(email));
            assertFalse(unknownHtml.contains(email));
            verify(users, times(2)).findByLoginAndAdminTrueOrderByIdDesc(login);
            assertEquals(1, mail.constructed().size());
            verify(mail.constructed().get(0)).addRecipient(email);
            verify(mail.constructed().get(0)).send();
        }
    }

    @Test
    void adminRecoveryChecksTheAllowedHostBeforeSending() throws Exception {
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS); var reset = mockStatic(UserChangePasswordService.class)) {
            config.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("admin.example.test");
            config.when(() -> Constants.getBoolean("adminLogonShowSimpleErrorMessage")).thenReturn(true);
            adminMvc.perform(post("https://public.example.test" + ADMIN_LOGIN).param("loginName", "editor"))
                    .andExpect(view().name("/404.jsp"));
            reset.verifyNoInteractions();
        }
    }

    @Test
    void adminRateLimitShowsOnlyTheBlockingMessage() throws Exception {
        try (var spam = mockStatic(SpamProtection.class)) {
            var blocked = adminMvc.perform(post(ADMIN_LOGIN).param("loginName", "visitor")).andReturn();
            var html = Jsoup.parse(renderAdmin(blocked));
            assertEquals(blocked.getRequest().getAttribute("errors"), html.expectFirst(".infotext li").text());
            assertTrue(html.select(".alert-success").isEmpty());
        }
    }

    private String renderAdmin(MvcResult result) throws Exception {
        assertEquals(ADMIN_VIEW, result.getModelAndView().getViewName());
        var request = result.getRequest();
        request.setServletPath(ADMIN_VIEW + ".jsp");
        request.setPathInfo(null);
        return render(request).getContentAsString();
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
        try (var context = SetCharacterEncodingFilter.openIsolatedDataContext(request)) {
            jsp.service(request, response);
        }
        assertEquals(200, response.getStatus());
        return response;
    }
}
