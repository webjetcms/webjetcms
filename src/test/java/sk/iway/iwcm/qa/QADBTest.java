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
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.i18n.Prop;

class QADBTest {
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
        checkAnswer(method, exists, token, delete, 1, status);
    }

    @Test
    void zeroUpdatedRowsProduceNeitherAuditNorMail() throws Exception {
        checkAnswer("POST", true, "record-token", false, 0, 403);
    }

    private void checkAnswer(String method, boolean exists, String token, boolean delete, int rows, int status) throws Exception {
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
        when(record.getString("to_name")).thenReturn("Moderator");
        when(record.getString("from_email")).thenReturn("visitor@example.invalid");
        when(record.getString("to_email")).thenReturn("moderator@example.invalid");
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
                mail.verify(() -> SendMail.send(eq("Moderator"), eq("moderator@example.invalid"),
                        eq("visitor@example.invalid"), anyString(),
                        argThat(body -> body.contains("<strong>Mail</strong>") && !body.contains("<input"))));
            }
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
