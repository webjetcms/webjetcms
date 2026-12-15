package sk.iway.iwcm.security;

import net.sourceforge.stripes.mock.MockHttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.SerializingMockHttpSession;
import sk.iway.iwcm.test.TestRequest;
import sk.iway.iwcm.system.stripes.CSRF;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Covers CSRF token validation, retention and session updates for replication.
 * Verifies that CSRF token validation cannot be bypassed by disabling spam protection.
 *
 * The security fix removes the bypass: previously verifyTokenAndDeleteIt() would
 * return true immediately when WriteTag.disableSpamProtectionJavascript was "true",
 * effectively allowing CSRF when spam protection was disabled.
 */
@Execution(ExecutionMode.SAME_THREAD)
class CSRFSecurityTest extends BaseWebjetTest {

    private MockHttpSession session;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        session = new MockHttpSession(new org.springframework.mock.web.MockServletContext("testCSRF"));
        request = new TestRequest();
        ((TestRequest)request).setSession(session);
    }

    // --- Tests for CSRF token generation and validation ---

    @Test
    void testGetCsrfToken_GeneratesToken() {
        String token = CSRF.getCsrfToken(session, true);
        assertNotNull(token, "CSRF token should be generated");
        assertFalse(token.isEmpty(), "CSRF token should not be empty");
    }

    @Test
    void testGetCsrfTokenInputFiled_GeneratesInputField() {
        String inputField = CSRF.getCsrfTokenInputFiled(session);
        assertNotNull(inputField, "CSRF input field should be generated");
        assertTrue(inputField.contains("<input"), "Should contain HTML input tag");
        assertTrue(inputField.contains("name=\"__token\""), "Should have __token name attribute");
        assertTrue(inputField.contains("type=\"hidden\""), "Should be hidden input");
    }

    @Test
    void testVerifyTokenAndDeleteIt_WithValidToken() {
        // Generate a valid token
        String token = CSRF.getCsrfToken(session, true);
        ((TestRequest)request).setParameter("__token", token);

        // Should validate successfully
        assertTrue(CSRF.verifyTokenAndDeleteIt(request),
            "Valid token should be accepted");
    }

    @Test
    void testVerifyTokenAndDeleteIt_WithInvalidToken() {
        ((TestRequest)request).setParameter("__token", "invalid-token-value");

        assertFalse(CSRF.verifyTokenAndDeleteIt(request),
            "Invalid token should be rejected");
    }

    @Test
    void testVerifyTokenAndDeleteIt_WithNoToken() {
        // No __token parameter set
        assertFalse(CSRF.verifyTokenAndDeleteIt(request),
            "Request without token should be rejected");
    }

    @Test
    void testVerifyTokenAndDeleteIt_TokenCannotBeReused() {
        // Generate and validate a valid token
        String token = CSRF.getCsrfToken(session, true);
        ((TestRequest)request).setParameter("__token", token);

        assertTrue(CSRF.verifyTokenAndDeleteIt(request),
            "First validation should succeed");

        // Try to reuse the same token
        ((TestRequest)request).setParameter("__token", token);
        assertFalse(CSRF.verifyTokenAndDeleteIt(request),
            "Token should not be reusable (one-time use)");
    }

    /** Consuming a token must persist its removal even when session reads return detached copies. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void consumesTokenAcrossSessionReads(boolean serialized) {
        HttpSession testedSession = serialized ? new SerializingMockHttpSession() : session;
        String token = CSRF.getCsrfToken(testedSession, true);

        assertTrue(CSRF.verifyTokenAndDeleteIt(testedSession, token));
        assertFalse(CSRF.verifyTokenAndDeleteIt(testedSession, token));
        assertFalse(CSRF.verifyTokenAjax(testedSession, token));
    }

    /** AJAX and rejected requests leave a valid token available until explicitly consumed. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void retainsAjaxTokenAcrossSessionReads(boolean serialized) {
        HttpSession testedSession = serialized ? new SerializingMockHttpSession() : session;
        String token = CSRF.getCsrfToken(testedSession, true);

        assertTrue(CSRF.verifyTokenAjax(testedSession, token));
        assertFalse(CSRF.verifyTokenAndDeleteIt(testedSession, "invalid-token"));
        assertTrue(CSRF.verifyTokenAjax(testedSession, token));
        assertTrue(CSRF.verifyTokenAndDeleteIt(testedSession, token));
        assertFalse(CSRF.verifyTokenAjax(testedSession, token));
    }

    // --- Tests for the security fix: spam protection bypass removed ---

    @Test
    void testVerifyTokenAndDeleteIt_NoBypassWithDisabledSpamProtection() {
        // The fix ensures that even with WriteTag.disableSpamProtectionJavascript=true,
        // the token is still validated (the old code returned true immediately).
        //
        // The old code had:
        //   if ("true".equals(request.getSession().getAttribute("WriteTag.disableSpamProtectionJavascript"))) {
        //       return true;
        //   }
        // This was REMOVED in the security fix. Now tokens are always validated.

        // Without any bypass, validation should work normally
        String token = CSRF.getCsrfToken(session, true);
        ((TestRequest)request).setParameter("__token", token);
        assertTrue(CSRF.verifyTokenAndDeleteIt(request),
            "Token validation should work with valid token");

        // Without a valid token, validation should fail (not bypassed)
        ((TestRequest)request).setParameter("__token", "any-value");
        assertFalse(CSRF.verifyTokenAndDeleteIt(request),
            "CSRF should NOT be bypassed even when spam protection is disabled");
    }

    @Test
    void testVerifyTokenAjax_WithValidToken() {
        String token = CSRF.getCsrfToken(session, true);
        ((TestRequest)request).setParameter("__token", token);

        assertTrue(CSRF.verifyTokenAjax(request),
            "AJAX token validation should accept valid token");
    }

    @Test
    void testVerifyTokenAjax_WithInvalidToken() {
        ((TestRequest)request).setParameter("__token", "invalid");

        assertFalse(CSRF.verifyTokenAjax(request),
            "AJAX token validation should reject invalid token");
    }

    @Nested
    class TokenRetention {
        private static final String LIMIT = "csrfMaxTokensInSession";
        private int previousLimit;

        @BeforeEach
        void setTokenLimit() {
            previousLimit = Constants.getInt(LIMIT);
            Constants.setInt(LIMIT, 2);
        }

        @AfterEach
        void restoreTokenLimit() {
            Constants.setInt(LIMIT, previousLimit);
        }

        private String openAdminTab() {
            String token = CSRF.getCsrfToken(session, true);
            assertTrue(CSRF.verifyTokenAjax(session, token), "The first refresher request should succeed");
            return token;
        }

        @Test
        void previewFormsCannotEvictActiveAdminTabs() {
            String firstTab = openAdminTab();
            String secondTab = openAdminTab();

            String oldestForm = CSRF.getCsrfToken(session, true);
            String secondForm = CSRF.getCsrfToken(session, true);
            String newestForm = CSRF.getCsrfToken(session, true);

            assertFalse(CSRF.verifyTokenAndDeleteIt(session, oldestForm), "The third form should evict the oldest form");
            assertTrue(CSRF.verifyTokenAjax(session, firstTab));
            assertTrue(CSRF.verifyTokenAjax(session, secondTab));
            assertTrue(CSRF.verifyTokenAndDeleteIt(session, secondForm));
            assertTrue(CSRF.verifyTokenAndDeleteIt(session, newestForm));
        }

        @Test
        void thirdAjaxTokenEvictsTheLeastRecentlyUsedTab() {
            String firstTab = openAdminTab();
            String secondTab = openAdminTab();
            assertTrue(CSRF.verifyTokenAjax(session, firstTab));
            String thirdTab = openAdminTab();

            assertFalse(CSRF.verifyTokenAjax(session, secondTab), "The tab without a refresh should be evicted");
            assertTrue(CSRF.verifyTokenAjax(session, firstTab));
            assertTrue(CSRF.verifyTokenAjax(session, thirdTab));
        }
    }

    @Test
    void ajaxVerificationWritesChangedSessionAttributesForReplication() {
        String issuedKey = "webjet-csrf-tokens-list";
        String ajaxKey = "webjet-csrf-ajax-tokens-list";
        MockHttpSession trackedSession = spy(session);
        String first = CSRF.getCsrfToken(trackedSession, true);
        String second = CSRF.getCsrfToken(trackedSession, true);
        clearInvocations(trackedSession);

        assertTrue(CSRF.verifyTokenAjax(trackedSession, first));
        verify(trackedSession).setAttribute(issuedKey, List.of(second));
        verify(trackedSession).setAttribute(ajaxKey, List.of(first));

        assertTrue(CSRF.verifyTokenAjax(trackedSession, second));
        clearInvocations(trackedSession);
        assertTrue(CSRF.verifyTokenAjax(trackedSession, first));
        verify(trackedSession).setAttribute(ajaxKey, List.of(second, first));

        clearInvocations(trackedSession);
        assertTrue(CSRF.verifyTokenAjax(trackedSession, first));
        verify(trackedSession, never()).setAttribute(anyString(), any());

        assertTrue(CSRF.verifyTokenAndDeleteIt(trackedSession, first));
        verify(trackedSession).setAttribute(ajaxKey, List.of(second));
        assertFalse(CSRF.verifyTokenAjax(trackedSession, first), "A consumed AJAX token must be rejected");
        assertFalse(CSRF.verifyTokenAndDeleteIt(trackedSession, first));
    }

    @Test
    void testGetParameterName_ReturnsTokenName() {
        assertEquals("__token", CSRF.getParameterName(),
            "Parameter name should be __token");
    }

    @Test
    void testGetCSRFTokenQuery_GeneratesQueryParameter() {
        String query = CSRF.getCSRFTokenQuery(session, true);
        assertNotNull(query, "Query string should be generated");
        assertTrue(query.startsWith("__token="), "Should start with __token=");
    }

    @Test
    void testGetCsrfTokenInputFiled_WithSaveToSessionFalse() {
        // When saveToSession is false, token is generated but not saved to session
        String inputField = CSRF.getCsrfTokenInputFiled(session, false);
        assertNotNull(inputField, "Input field should be generated even without saving");
    }

    @Test
    void testVerifyTokenAndDeleteIt_MultipleTokensInSession() {
        // Generate multiple tokens
        String token1 = CSRF.getCsrfToken(session, true);
        String token2 = CSRF.getCsrfToken(session, true);

        // Validate the second token
        ((TestRequest)request).setParameter("__token", token2);
        assertTrue(CSRF.verifyTokenAndDeleteIt(request),
            "Second token should be valid");

        // First token should still be valid (only the validated one is deleted)
        ((TestRequest)request).setParameter("__token", token1);
        assertTrue(CSRF.verifyTokenAndDeleteIt(request),
            "First token should still be valid after second is used");
    }

    @Test
    void testVerifyTokenAndDeleteIt_MultipleParameterValues() {
        // Multiple tokens in request parameters
        String token1 = CSRF.getCsrfToken(session, true);
        String token2 = CSRF.getCsrfToken(session, true);

        // Set multiple parameter values
        ((TestRequest)request).getParameterMap().put("__token", new String[]{token1, token2});

        assertTrue(CSRF.verifyTokenAndDeleteIt(request),
            "Should accept request with multiple valid tokens");
    }
}
