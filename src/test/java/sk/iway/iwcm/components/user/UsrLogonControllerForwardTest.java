package sk.iway.iwcm.components.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.ShowDoc;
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
