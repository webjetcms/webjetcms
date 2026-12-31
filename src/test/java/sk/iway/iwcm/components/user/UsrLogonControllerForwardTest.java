package sk.iway.iwcm.components.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.system.spring.oauth2.OAuth2LoginHelper;
import sk.iway.iwcm.users.UsersDB;

class UsrLogonControllerForwardTest {

    @Test
    void failedLoginForwardsOnlyToDocumentId() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/usrlogon.do");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addParameter("forward", "/admin/unrelated.jsp");
        request.addParameter("forumiframe", "yes");
        request.addParameter("doShowdocAction", "/usrlogon.do");

        try (MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class);
                MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class)) {
            logonTools.when(() -> LogonTools.logonUserWithAllChecks(request, "user", "wrong"))
                .thenReturn(Collections.singletonList("Invalid credentials"));
            usersDB.when(() -> UsersDB.getCurrentUser(request)).thenReturn(null);

            new UsrLogonController().usrlogon("user", "wrong", 42, request, response);
        }

        assertEquals("/showdoc.do?docid=42", response.getForwardedUrl());
        assertEquals(Boolean.TRUE, request.getAttribute(ShowDoc.DISABLE_REQUEST_FORWARD_OVERRIDES));
    }

    @Test
    void protectedZipUsesDownloadPageWithoutForcedSuffixes() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/usrlogon.do");
        MockHttpServletResponse response = new MockHttpServletResponse();
        String target = "/files/protected/bankari/report.zip?view=receipt";
        request.getSession().setAttribute("afterLogonRedirect", target);
        String original = Constants.getString("forceDownloadSuffixes");
        try (var logon = mockStatic(LogonTools.class); var users = mockStatic(UsersDB.class); var docs = mockStatic(DocDB.class)) {
            Constants.setString("forceDownloadSuffixes", "");
            logon.when(() -> LogonTools.logonUserWithAllChecks(request, "user", "correct")).thenReturn(Collections.emptyList());
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(new Identity());
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));

            new UsrLogonController().usrlogon("user", "correct", null, request, response);

            assertEquals("/components/user/fileforward.jsp", response.getRedirectedUrl());
            assertEquals(target, request.getSession().getAttribute("logonDownloadUrl"));
            assertNull(response.getForwardedUrl());
        } finally {
            Constants.setString("forceDownloadSuffixes", original);
        }
    }

    /** Rendering OAuth2 buttons must not select the return page for a subsequent password login. */
    @ParameterizedTest
    @CsvSource({
        "4, /members/, /members/",
        "5, /members/, /home/",
        "4, relative, /home/"
    })
    void passwordLoginUsesGroupOrSuccessUrlAfterRenderingOAuth2(String group, String target, String expected) {
        var page = new MockHttpServletRequest("GET", "/customer-zone/");
        page.setAttribute("path_filter_orig_path", page.getRequestURI());
        var request = new MockHttpServletRequest("POST", "/usrlogon.do");
        var response = new MockHttpServletResponse();
        request.addParameter("successUrl", "/home/");
        request.addParameter("afterLogonRedirectGroup_" + group, target);
        Identity user = new Identity();
        user.setUserGroupsIds("2,4");

        String clients = Constants.getString("oauth2_clients");
        try (var logon = mockStatic(LogonTools.class); var users = mockStatic(UsersDB.class)) {
            Constants.setString("oauth2_clients", "google");
            OAuth2LoginHelper.getLogonUrls(false, page);
            request.setSession(page.getSession());
            logon.when(() -> LogonTools.logonUserWithAllChecks(request, "user", "correct")).thenReturn(Collections.emptyList());
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);

            new UsrLogonController().usrlogon("user", "correct", 42, request, response);

            assertEquals(expected, response.getRedirectedUrl());
        } finally {
            Constants.setString("oauth2_clients", clients);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "/WEB-INF/test.txt, /home/",
        "/WeB-InF/test.txt, /home/",
        "/META-INF/test.txt, /home/",
        "/mEtA-iNf/test.txt, /home/",
        "/members/, /members/",
        "/web-informacie/, /web-informacie/"
    })
    void groupRedirectWithoutSuccessUrlRejectsProtectedDirectories(String target, String expectedUrl) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/usrlogon.struts");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addParameter("afterLogonRedirectGroup_4", target);
        Identity user = new Identity();
        user.setUserGroupsIds("4");

        try (var logon = mockStatic(LogonTools.class); var users = mockStatic(UsersDB.class); var docs = mockStatic(DocDB.class)) {
            logon.when(() -> LogonTools.logonUserWithAllChecks(request, "user", "correct")).thenReturn(Collections.emptyList());
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            DocDB db = mock(DocDB.class);
            docs.when(DocDB::getInstance).thenReturn(db);
            when(db.getDocLink(42, request)).thenReturn("/home/");

            new UsrLogonController().usrlogon("user", "correct", 42, request, response);
        }

        assertNull(response.getForwardedUrl());
        assertEquals(302, response.getStatus());
        assertEquals(expectedUrl, response.getRedirectedUrl());
    }

    /** Distinguish a missing group parameter from an unmatched or rejected rule without exposing request data. */
    @ParameterizedTest
    @CsvSource({
        "4, /files/protected/bankari/test-forward.txt, group, acceptedFile",
        "5, /members/, successUrl, noMatch",
        "4, relative, successUrl, rejected",
        ", , successUrl, noMatch"
    })
    void logsOnlyRedirectDecision(String group, String target, String source, String result) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/usrlogon.struts");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addParameter("successUrl", "/home/");
        if (group != null) request.addParameter("afterLogonRedirectGroup_" + group, target);
        Identity user = new Identity();
        user.setUserGroupsIds("2,4");

        var logger = (Logger) LoggerFactory.getLogger(UsrLogonController.class);
        var level = logger.getLevel();
        var logs = new ListAppender<ILoggingEvent>() {
            @Override
            protected void append(ILoggingEvent event) {
                event.prepareForDeferredProcessing();
                super.append(event);
            }
        };
        logs.start();
        logger.addAppender(logs);
        logger.setLevel(Level.INFO);
        try (var logon = mockStatic(LogonTools.class); var users = mockStatic(UsersDB.class);
                var context = MDC.putCloseable("testLoginContext", "private")) {
            logon.when(() -> LogonTools.logonUserWithAllChecks(request, "user", "correct")).thenReturn(Collections.emptyList());
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);

            new UsrLogonController().usrlogon("user", "correct", 42, request, response);

            assertEquals("group".equals(source) ? target : "/home/", response.getRedirectedUrl());
            assertEquals(1, logs.list.size());
            ILoggingEvent event = logs.list.get(0);
            assertEquals("Login redirect source=" + source + " groupParameter=" + (group != null) + " groupResult=" + result,
                event.getFormattedMessage());
            assertTrue(event.getMDCPropertyMap().isEmpty());
            assertEquals("private", MDC.get("testLoginContext"));
        } finally {
            logger.setLevel(level);
            logger.detachAppender(logs);
            logs.stop();
        }
    }

    @Test
    void groupRedirectKeepsFiltersAndShowsDownloadPageOnlyForAttachments() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/usrlogon.do");
        request.addParameter("successUrl", "/home/");
        request.addParameter("afterLogonRedirectGroup_4", "/files/report.txt");
        request.addParameter("filter", "one", "two");
        request.addParameter("forward", "/WEB-INF/classes/text.properties");
        request.addParameter("forwarddoccompare", "true");
        Identity user = new Identity();
        user.setUserGroupsIds("4");
        String original = Constants.getString("forceDownloadSuffixes");
        try (var logon = mockStatic(LogonTools.class); var users = mockStatic(UsersDB.class)) {
            logon.when(() -> LogonTools.logonUserWithAllChecks(request, "user", "correct")).thenReturn(Collections.emptyList());
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            UsrLogonController controller = new UsrLogonController();
            Constants.setString("forceDownloadSuffixes", "");
            MockHttpServletResponse inline = new MockHttpServletResponse();
            controller.usrlogon("user", "correct", 42, request, inline);
            String target = "/files/report.txt?filter=one&filter=two";
            assertEquals(target, inline.getRedirectedUrl());
            assertNull(inline.getForwardedUrl());

            Constants.setString("forceDownloadSuffixes", ".txt");
            MockHttpServletResponse download = new MockHttpServletResponse();
            controller.usrlogon("user", "correct", 42, request, download);
            assertEquals("/components/user/fileforward.jsp", download.getRedirectedUrl());
            assertEquals(target, request.getSession().getAttribute("logonDownloadUrl"));
            assertNull(download.getForwardedUrl());
        } finally {
            Constants.setString("forceDownloadSuffixes", original);
        }
    }
}
