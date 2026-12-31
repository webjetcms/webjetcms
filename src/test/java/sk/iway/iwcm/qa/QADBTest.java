package sk.iway.iwcm.qa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.components.gdpr.model.QuestionsAnswersBean;
import sk.iway.iwcm.components.qa.jpa.QuestionsAnswersEntity;
import sk.iway.iwcm.components.qa.rest.QuestionsAnswersService;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.adminlog.AuditEntityListener;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.test.SerializingMockHttpSession;

class QADBTest {
    @Test
    void creatingAQuestionInAdminMasksTheModerationCodeInTheAudit() {
        var question = new QuestionsAnswersEntity();
        question.setId(15L);
        question.setHash("moderation-code");
        try (var init = mockStatic(InitServlet.class); var audit = mockStatic(Adminlog.class)) {
            init.when(InitServlet::isSpringInitialized).thenReturn(true);
            new AuditEntityListener().postPersist(question);
            audit.verify(() -> Adminlog.add(eq(Adminlog.TYPE_QA_UPDATE), argThat(description ->
                    description.contains("hash: *****") && !description.contains("moderation-code")), eq(15), eq(-1)));
        }
    }

    @ParameterizedTest
    @CsvSource({
        "GET,  true,  record-token, false, 405",
        "POST, true,  '',           false, 403",
        "POST, true,  other-token,  true,  403",
        "POST, true,  other-token,  false, 403",
        "POST, false, record-token, false, 403",
        "POST, true,  record-token, true,  200",
        "POST, true,  record-token, false, 200"
    })
    void onlyTheStoredTokenCanChangeAnExistingRecord(String method, boolean exists, String token,
                                                      boolean delete, int status) throws Exception {
        checkAnswer(method, exists, token, delete, 1, status, "moderator@example.invalid");
    }

    @Test
    void zeroUpdatedRowsProduceNeitherAuditNorMail() throws Exception {
        checkAnswer("POST", true, "record-token", false, 0, 403, "moderator@example.invalid");
    }

    @Test
    void emailLinkReplyUsesDefaultSenderWhenTheQuestionHasNoModerator() throws Exception {
        checkAnswer("POST", true, "record-token", false, 1, 200, null);
    }

    @Test
    void emailLinkReplyUsesTheFirstStoredModeratorAsSender() throws Exception {
        checkAnswer("POST", true, "record-token", false, 1, 200, "moderator@example.invalid , backup@example.invalid");
    }

    private void checkAnswer(String method, boolean exists, String token, boolean delete, int rows, int status,
                             String moderatorEmail) throws Exception {
        var request = new MockHttpServletRequest(method, "/qa.add.struts");
        var response = new MockHttpServletResponse();
        QABean qa = new QABean();
        qa.setQaId(15);
        qa.setHash(token);
        qa.setQuestion(delete ? "" : "Question");
        qa.setAnswer("<strong>Mail</strong><input>");
        qa.setAnswerWeb("<b>Web</b><input>");
        qa.setFromEmail("submitted@example.invalid");
        qa.setToEmail("other@example.invalid");
        qa.setAllowPublishOnWeb(true);
        qa.setPublishOnWeb(true);

        Connection connection = mock(Connection.class);
        PreparedStatement select = mock(PreparedStatement.class);
        PreparedStatement write = mock(PreparedStatement.class);
        ResultSet record = mock(ResultSet.class);
        when(connection.prepareStatement(startsWith("SELECT"))).thenReturn(select);
        when(connection.prepareStatement(startsWith(delete ? "DELETE" : "UPDATE"))).thenReturn(write);
        when(select.executeQuery()).thenReturn(record);
        when(record.next()).thenReturn(exists);
        when(record.getInt("qa_id")).thenReturn(15);
        when(record.getString("hash")).thenReturn("record-token");
        if (moderatorEmail != null) when(record.getString("to_name")).thenReturn("Moderator");
        when(record.getString("from_email")).thenReturn("visitor@example.invalid");
        when(record.getString("to_email")).thenReturn(moderatorEmail);
        when(write.executeUpdate()).thenReturn(rows);

        try (var db = mockStatic(DBPool.class); var showDoc = mockStatic(ShowDoc.class);
             var domain = mockStatic(CloudToolsForCore.class); var mail = mockStatic(SendMail.class);
             var audit = mockStatic(Adminlog.class); var props = mockStatic(Prop.class)) {
            db.when(() -> DBPool.getConnection(request)).thenReturn(connection);
            domain.when(() -> CloudToolsForCore.getDomainIdSqlWhere(true)).thenReturn(" AND domain_id=7");
            var prop = mock(Prop.class);
            props.when(() -> Prop.getInstance(any(), any(), eq(false))).thenReturn(prop);
            props.when(Prop::getInstance).thenReturn(prop);
            when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
            mail.when(() -> SendMail.getDefaultSenderEmail("qa", null)).thenReturn("site@example.invalid");
            mail.when(() -> SendMail.getDefaultSenderName("qa", "site@example.invalid")).thenReturn("Site support");
            mail.when(() -> SendMail.getFirstEmailAddress(anyString())).thenCallRealMethod();

            QADB.addQuestion(qa, request, response);
            assertEquals(status, response.getStatus());
            if (status != 200) {
                if (rows != 0) verify(write, never()).executeUpdate();
                audit.verifyNoInteractions();
                mail.verifyNoInteractions();
                return;
            }
            verify(connection).prepareStatement(endsWith("WHERE qa_id=? AND hash=? AND domain_id=7"));
            verify(write).executeUpdate();
            if (delete) {
                verify(write).setInt(1, 15);
                verify(write).setString(2, "record-token");
                mail.verifyNoInteractions();
            } else {
                verify(write).setBoolean(3, false);
                verify(write).setString(4, "<b>Web</b>");
                verify(write).setInt(5, 15);
                verify(write).setString(6, "record-token");
                String senderName = moderatorEmail == null ? "Site support" : "Moderator";
                String senderEmail = moderatorEmail == null ? "site@example.invalid" : "moderator@example.invalid";
                mail.verify(() -> SendMail.send(eq(senderName), eq(senderEmail),
                        eq("visitor@example.invalid"), anyString(),
                        argThat(body -> body.contains("<strong>Mail</strong>") && !body.contains("<input"))));
            }
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "'' | ''",
        "support@example.invalid | support@example.invalid",
        "support@example.invalid , backup@example.invalid | support@example.invalid,backup@example.invalid",
        "support@example.invalid, invalid |",
        "support@example.invalid, |"
    })
    void submittingAQuestionValidatesAndNotifiesTheConfiguredRecipients(String configured, String expectedRecipients) throws Exception {
        var session = new SerializingMockHttpSession();
        var render = new MockHttpServletRequest();
        var request = new MockHttpServletRequest("POST", "/qa.add.do");
        render.setSession(session);
        request.setSession(session);
        request.setParameter("forward", "/questions/");
        QABean qa = new QABean();
        qa.setQuestion("Opening hours?");
        qa.setFromName("Visitor");
        qa.setFromEmail("visitor@example.invalid");
        qa.setToEmail("submitted@example.invalid");
        qa.setSortPriority(10);

        Connection connection = mock(Connection.class);
        PreparedStatement insert = mock(PreparedStatement.class);
        PreparedStatement select = mock(PreparedStatement.class);
        ResultSet record = mock(ResultSet.class);
        when(connection.prepareStatement(startsWith("INSERT"))).thenReturn(insert);
        when(connection.prepareStatement(startsWith("SELECT"))).thenReturn(select);
        when(select.executeQuery()).thenReturn(record);
        when(record.next()).thenReturn(true);
        when(record.getInt("qa_id")).thenReturn(15);

        try (var db = mockStatic(DBPool.class); var showDoc = mockStatic(ShowDoc.class);
             var domain = mockStatic(CloudToolsForCore.class); var spam = mockStatic(SpamProtection.class);
             var captcha = mockStatic(Captcha.class); var audit = mockStatic(Adminlog.class);
             var mail = mockStatic(SendMail.class); var language = mockStatic(PageLng.class);
             var props = mockStatic(Prop.class); var links = mockStatic(UserTools.class)) {
            links.when(() -> UserTools.getTrustedBaseHref(request, true)).thenReturn("https://cms.example.invalid");
            db.when(() -> DBPool.getConnection(request)).thenReturn(connection);
            spam.when(() -> SpamProtection.canPost("qa", qa.getQuestion(), request)).thenReturn(true);
            captcha.when(() -> Captcha.validateResponse(request, null, "qa")).thenReturn(true);
            language.when(() -> PageLng.getUserLng(request)).thenReturn("sk");
            var prop = mock(Prop.class);
            props.when(() -> Prop.getInstance(any(), eq("sk"), eq(false))).thenReturn(prop);
            when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
            request.setParameter("qaForm", QADB.registerQuestionForm(render, "Support", configured));

            String redirect = QADB.addQuestion(qa, request, new MockHttpServletResponse());
            if (expectedRecipients == null) {
                assertEquals("redirect:/questions/?qasend=fail", redirect);
                verifyNoInteractions(insert);
                mail.verifyNoInteractions();
                return;
            }
            assertEquals("redirect:/questions/?qasend=ok", redirect);
            verify(insert).setString(8, expectedRecipients);
            verify(insert).execute();
            assertEquals(15, qa.getQaId());
            if (expectedRecipients.isEmpty()) mail.verifyNoInteractions();
            else mail.verify(() -> SendMail.send(eq("Visitor"), eq("visitor@example.invalid"), eq(expectedRecipients),
                    anyString(), contains("href='https://cms.example.invalid/apps/qa/admin/?id=15'")));
        }
    }

    /** GDPR search opens the question in the standard editor. */
    @Test
    void gdprLinkUsesOnlyTheQuestionId() {
        var question = new QuestionsAnswersBean();
        question.setId(15);
        question.setHash("moderation-code");
        assertEquals("/apps/qa/admin/?id=15", question.getLink());
    }

    /** Only custom answer pages need the moderation code in the notification link. */
    @ParameterizedTest
    @CsvSource({
        "'', https://cms.example.invalid/site, https://cms.example.invalid/site/apps/qa/admin/?id=15&amp;lng=sk",
        "/apps/qa/admin/, https://cms.example.invalid/, https://cms.example.invalid/site/apps/qa/admin/?id=15&amp;lng=sk",
        "/site/apps/qa/admin, https://cms.example.invalid/site/, https://cms.example.invalid/site/apps/qa/admin?id=15&amp;lng=sk",
        "/apps/qa/admin/?group=5#answer, https://cms.example.invalid/site, https://cms.example.invalid/site/apps/qa/admin/?group=5&amp;id=15&amp;lng=sk#answer",
        "/apps/qa/admin/, ,",
        "https://cms.example.invalid/apps/qa/admin/, , https://cms.example.invalid/apps/qa/admin/?id=15&amp;lng=sk",
        "/custom/answer.jsp?group=5#answer, , /custom/answer.jsp?group=5&amp;id=15&amp;hash=moderation-code&amp;lng=sk#answer"
    })
    void notificationLinkRespectsConfiguredAnswerPage(String configured, String baseHref, String expected) {
        var request = new MockHttpServletRequest();
        request.setContextPath("/site");
        request.setParameter("lng", "sk");
        var question = new QABean();
        question.setQaId(15);
        question.setHash("moderation-code");
        String key = "sk.iway.iwcm.qa.AddAction.sendAdminMail.url";
        try (var config = mockStatic(Constants.class); var mail = mockStatic(SendMail.class);
             var language = mockStatic(PageLng.class); var props = mockStatic(Prop.class)) {
            config.when(() -> Constants.getString("httpServerName")).thenReturn(baseHref);
            config.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("cms.example.invalid");
            config.when(() -> Constants.getString(key)).thenReturn(configured);
            config.when(() -> Constants.getString(key, "/apps/qa/admin/")).thenCallRealMethod();
            language.when(() -> PageLng.getUserLng(request)).thenReturn("sk");
            var prop = mock(Prop.class);
            props.when(() -> Prop.getInstance(any(), eq("sk"), eq(false))).thenReturn(prop);
            when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));

            assertTrue(QADB.sendAdminMail(question, request));
            if (expected == null) {
                mail.verify(() -> SendMail.send(any(), any(), any(), anyString(), argThat(body ->
                        body.contains("/site/apps/qa/admin/?id=15") && !body.contains("href=") && !body.contains("hash="))));
            } else {
                mail.verify(() -> SendMail.send(any(), any(), any(), anyString(), contains("href='" + expected + "'")));
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
        "true,  , Q&A,          qa@example.invalid,   Q&amp;A",
        "false, , Site support, site@example.invalid, Site support",
        "true, 'moderator@example.invalid , backup@example.invalid', Q&A, moderator@example.invalid, Q&amp;A"
    })
    void adminReplyUsesTheFirstModeratorOrConfiguredDefault(boolean moduleConfigured, String moderators,
                                                           String senderName, String senderEmail, String displayedName) {
        var request = new MockHttpServletRequest();
        var qa = new QuestionsAnswersEntity();
        qa.setQuestion("Opening hours?");
        qa.setAnswerToEmail("We open at nine.");
        qa.setFromEmail("visitor@example.invalid");
        qa.setFromName("Visitor");
        qa.setToEmail(moderators);

        try (var mail = mockStatic(SendMail.class); var props = mockStatic(Prop.class); var config = mockStatic(Constants.class)) {
            var prop = mock(Prop.class);
            props.when(() -> Prop.getInstance(any(), any(), eq(false))).thenReturn(prop);
            when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
            config.when(() -> Constants.getStringExecuteMacro("defaultSenderName")).thenReturn("Site support");
            config.when(() -> Constants.getStringExecuteMacro("defaultSenderEmail")).thenReturn("site@example.invalid");
            if (moduleConfigured) {
                config.when(() -> Constants.getStringExecuteMacro("qaDefaultSenderName")).thenReturn("Q&A");
                config.when(() -> Constants.getStringExecuteMacro("qaDefaultSenderEmail")).thenReturn("qa@example.invalid");
            }
            mail.when(() -> SendMail.getDefaultSenderEmail("qa", null)).thenCallRealMethod();
            mail.when(() -> SendMail.getDefaultSenderName("qa", senderEmail)).thenCallRealMethod();
            mail.when(() -> SendMail.getFirstEmailAddress(anyString())).thenCallRealMethod();

            assertTrue(new QuestionsAnswersService().sendAnswerEmail(qa, request));
            mail.verify(() -> SendMail.send(eq(senderName), eq(senderEmail), eq("visitor@example.invalid"),
                    anyString(), contains("We open at nine.")));
            assertTrue(request.getAttribute("answer").toString().contains(displayedName + " &lt;" + senderEmail + "&gt;"));
        }
    }

    @Test
    void publicListSanitizesHtmlAlreadyStoredInTheDatabase() throws Exception {
        var request = new MockHttpServletRequest();
        Connection connection = mock(Connection.class);
        PreparedStatement select = mock(PreparedStatement.class);
        ResultSet record = mock(ResultSet.class);
        when(connection.prepareStatement(anyString())).thenReturn(select);
        when(select.executeQuery()).thenReturn(record);
        when(record.next()).thenReturn(true, false);
        when(record.getString("question")).thenReturn("<b>Question</b><input>");
        when(record.getString("answer")).thenReturn("<i>Answer</i><input>");

        try (var db = mockStatic(DBPool.class); var domain = mockStatic(CloudToolsForCore.class)) {
            db.when(() -> DBPool.getConnection(request)).thenReturn(connection);
            var row = QADB.getQAList("Support", true, QADB.ORDER_DATE, true, request).get(0);
            assertEquals("<b>Question</b>", row.getQuestion());
            assertEquals("<i>Answer</i>", row.getAnswer());
            assertEquals(row.getAnswer(), row.getAnswerWeb());
        }
    }

    @Test
    void publicFormUsesTheGroupAndRecipientRegisteredForThisSession() throws Exception {
        var request = new MockHttpServletRequest("POST", "/qa.add.do");
        var qa = new QABean();
        qa.setGroupName("Submitted group");
        qa.setFromEmail("visitor@example.invalid");
        qa.setToEmail("submitted@example.invalid");
        qa.setAllowPublishOnWeb(true);
        qa.setPublishOnWeb(true);
        try (var showDoc = mockStatic(ShowDoc.class); var domain = mockStatic(CloudToolsForCore.class);
             var spam = mockStatic(SpamProtection.class)) {
            String key = QADB.registerQuestionForm(request, "Support", "support@example.invalid");
            request.setParameter("qaForm", key);
            QADB.addQuestion(qa, request, new MockHttpServletResponse());
            spam.verify(() -> SpamProtection.canPost("qa", qa.getQuestion(), request));
            assertEquals("Support", qa.getGroupName());
            assertEquals("support@example.invalid", qa.getToEmail());
            assertFalse(qa.isPublishOnWeb());

            var otherSession = new MockHttpServletRequest("POST", "/qa.add.do");
            otherSession.setParameter("qaForm", key);
            QADB.addQuestion(qa, otherSession, new MockHttpServletResponse());
            spam.verify(() -> SpamProtection.canPost("qa", qa.getQuestion(), otherSession), never());
        }
    }
}
