package sk.iway.iwcm.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.ShowDoc;

class FormMailActionForwardTest {

    @Test
    void forwardsOnlyToResolvedDocumentAndServerGeneratedStatus() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String target = FormMailAction.getSafeFormForwardUrl(
            "/showdoc.do?docid=42&doShowdocAction=/admin/save.do&formsend=false", request);

        assertEquals("/showdoc.do?docid=42&formsend=true", target);

        request.addParameter("doubleOptIn", "true");
        assertEquals("/showdoc.do?docid=42&formsend=trueDoubleOptIn",
            FormMailAction.getSafeFormForwardUrl("/showdoc.do?docid=42", request));
    }

    @Test
    void keepsApplicationAndInterceptorValuesOnDocumentsAndConfiguredLocalTargets() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/formmail.do");
        String query = "view=receipt&formsend=true&confirmation=123&tag=a%26b&tag=c&forward=other.jsp&forumiframe=yes";
        String expected = "formsend=true&view=receipt&confirmation=123&tag=a%26b&tag=c";
        String original = Constants.getString("formMailAllowedForwardPaths");
        try (var docs = mockStatic(DocDB.class)) {
            DocDB db = mock(DocDB.class);
            docs.when(DocDB::getInstance).thenReturn(db);
            docs.when(() -> DocDB.getDomain(request)).thenReturn("test.local");
            when(db.getVirtualPathDocId("/thanks/", "test.local")).thenReturn(42);

            assertEquals("/showdoc.do?docid=42&" + expected,
                FormMailAction.getSafeFormForwardUrl("/thanks/?" + query, request));
            assertEquals("/showdoc.do?docid=42&" + expected,
                FormMailAction.getSafeFormForwardUrl("/showdoc.do?docid=42&amp;" + query, request));
            assertNull(FormMailAction.getSafeFormForwardUrl("/spring/thanks?" + query, request));
            Constants.setString("formMailAllowedForwardPaths", "/spring/thanks, /WEB-INF/classes/text.properties");
            FormMailNavigation.setSavedNavigationSettings(request, Map.of("forwardType", "forward", "forward", "/spring/thanks?" + query));
            String forward = FormMailNavigation.buildReturnUrl(request, "/", null, false, null);
            MockHttpServletResponse result = new MockHttpServletResponse();
            FormMailAction.sendFormResult(forward, request, result);
            assertEquals("/spring/thanks?" + expected, result.getForwardedUrl());
            assertNull(result.getRedirectedUrl());
            assertEquals(Boolean.TRUE, request.getAttribute(ShowDoc.DISABLE_REQUEST_FORWARD_OVERRIDES));
            assertNull(FormMailAction.getSafeFormForwardUrl("/spring/thanks-other?" + query, request));
            assertNull(FormMailAction.getSafeFormForwardUrl("/WEB-INF/classes/text.properties", request));
        } finally {
            Constants.setString("formMailAllowedForwardPaths", original);
        }
    }

    @Test
    void rejectedTargetReturnsToPreviousDocumentOrHomeAndRealFailuresStillRedirect() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/formmail.do");
        FormMailNavigation.setSavedNavigationSettings(request, Map.of("forwardType", "forward",
            "forward", "/WEB-INF/classes/text.properties?formfail=ignored&formsend=true", "forwardFail", "/contact/"));
        String rejected = FormMailNavigation.buildReturnUrl(request, "/", null, false, null);
        MockHttpServletResponse home = new MockHttpServletResponse();
        FormMailAction.sendFormResult(rejected, request, home);
        assertNull(home.getForwardedUrl());
        assertEquals("/?formsend=true", home.getRedirectedUrl());

        request.getSession().setAttribute("last_doc_id", 42);
        MockHttpServletResponse previous = new MockHttpServletResponse();
        FormMailAction.sendFormResult(rejected, request, previous);
        assertEquals("/showdoc.do?docid=42&formsend=true", previous.getForwardedUrl());
        assertEquals(Boolean.TRUE, request.getAttribute(ShowDoc.DISABLE_REQUEST_FORWARD_OVERRIDES));

        String failed = FormMailNavigation.buildReturnUrl(request, "/", "captcha", false, null);
        MockHttpServletResponse failure = new MockHttpServletResponse();
        FormMailAction.sendFormResult(failed, request, failure);
        assertNull(failure.getForwardedUrl());
        assertEquals("/contact/?formfail=captcha", failure.getRedirectedUrl());
    }

    @Test
    void doesNotForwardAmbiguousOrExternalTargets() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertNull(FormMailAction.getSafeFormForwardUrl("/showdoc.do?docid=42&docid=43", request));
        assertNull(FormMailAction.getSafeFormForwardUrl("/showdoc.do?docid=42&%64ocid=43", request));
        assertNull(FormMailAction.getSafeFormForwardUrl("/showdoc.do?docid=2147483648", request));
        assertNull(FormMailAction.getSafeFormForwardUrl("/WEB-INF/classes/text.properties?formsend=true", request));
        assertNull(FormMailAction.getSafeFormForwardUrl("/showdoc.do?docid=wrong", request));
        assertNull(FormMailAction.getSafeFormForwardUrl("//example.test/showdoc.do?docid=42", request));
        assertNull(FormMailAction.getSafeFormForwardUrl("https://example.test/showdoc.do?docid=42", request));
    }
}
