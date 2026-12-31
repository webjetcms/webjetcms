package sk.iway.iwcm.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.mvc.support.DefaultHandlerExceptionResolver;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.components.multistep_form.rest.MultistepFormsRestController;
import sk.iway.iwcm.components.multistep_form.rest.MultistepFormsService;
import sk.iway.iwcm.components.multistep_form.support.SaveFormException;
import sk.iway.iwcm.components.reservation.rest.ReservationAppRestController;
import sk.iway.iwcm.headless.rest.HeadlessExceptionHandler;
import sk.iway.iwcm.headless.rest.HeadlessPageRestController;
import sk.iway.iwcm.headless.service.HeadlessNavigationService;
import sk.iway.iwcm.headless.service.HeadlessPageService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.BaseSpringConfig;
import sk.iway.iwcm.test.BaseWebjetTest;

class PublicRestErrorFilterTest extends BaseWebjetTest {
    private final PublicRestErrorFilter filter = new PublicRestErrorFilter();

    /** The public identifier locates the original exception, including for errors handled inside MVC. */
    @ParameterizedTest
    @ValueSource(strings = {"/rest/v1/headless", HeadlessPageRestController.COMPATIBILITY_PATH})
    void validationExceptionIsLoggedButNeverReturned(String base) throws Exception {
        var pages = mock(HeadlessPageService.class);
        var controller = spy(new HeadlessPageRestController(pages, mock(HeadlessNavigationService.class)));
        doReturn(true).when(controller).isIpAddressAllowed(any());
        String diagnostic = "private validation diagnostic";
        when(pages.resolvePage(anyString(), anyString(), anyBoolean(), any(), any()))
                .thenThrow(new IllegalArgumentException(diagnostic));
        var mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new HeadlessExceptionHandler())
                .addFilters(filter).build();
        var logger = (Logger) LoggerFactory.getLogger(PublicRestError.class);
        var logs = new ListAppender<ILoggingEvent>();
        logs.start();
        logger.addAppender(logs);
        try {
            var response = mvc.perform(get(base + "/pages/by-path").param("path", "/example")
                    .header("Accept", "text/html")).andReturn().getResponse();
            JSONObject error = assertError(response, 400, "VALIDATION_FAILED");
            assertEquals("request", error.getJSONArray("fieldErrors").getJSONObject(0).getString("field"));
            assertFalse(response.getContentAsString().contains(diagnostic));
            assertTrue(logs.list.stream().anyMatch(event ->
                    event.getFormattedMessage().contains(error.getString("correlationId"))
                    && event.getThrowableProxy() != null && diagnostic.equals(event.getThrowableProxy().getMessage())));
        } finally {
            logger.detachAppender(logs);
            logs.stop();
        }
    }

    /** Early filter errors and empty responses also get the JSON contract and keep protocol headers. */
    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404, 405, 415, 429, 500, 503})
    void standardizesErrorStatus(int status) throws Exception {
        var request = new MockHttpServletRequest("GET", "/rest/v1/events-calendar/types");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> {
            var http = (HttpServletResponse) res;
            http.setHeader("Retry-After", "60");
            http.sendError(status, "internal detail");
            http.getWriter().write("internal detail");
            http.flushBuffer();
        });
        String code = org.springframework.http.HttpStatus.valueOf(status).name();
        assertError(response, status, code);
        assertEquals("60", response.getHeader("Retry-After"));
        assertFalse(response.getContentAsString().contains("internal detail"));
    }

    @Test
    void keepsFormValidationStatusAndFieldMessages() throws Exception {
        var service = mock(MultistepFormsService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new MultistepFormsRestController(service)).addFilters(filter).build();
        when(service.validateField(eq("contact"), eq(1L), eq("email"), any(), any()))
                .thenAnswer(call -> {
                    JSONObject body = call.getArgument(4);
                    var errors = Map.of("email", "Enter an email address.");
                    body.put("fieldErrors", errors).put("fieldErrorDetails", Map.of("email", Map.of("type", "required")));
                    return errors;
                }).thenAnswer(call -> {
                    JSONObject body = call.getArgument(4);
                    body.put("fieldErrors", Map.of());
                    return Map.of();
                });
        boolean enabled = Constants.getBoolean("multistepform_validateOnBlur");
        Constants.setBoolean("multistepform_validateOnBlur", true);
        try {
            var validate = post("/rest/v1/multistep-form/validate-field").param("form-name", "contact")
                    .param("step-id", "1").param("language", "en").param("field-id", "email")
                    .contentType(MediaType.APPLICATION_JSON).content("{}");
            var response = mvc.perform(validate).andReturn().getResponse();
            JSONObject failure = assertError(response, 200, "VALIDATION_FAILED");
            assertEquals("Enter an email address.", failure.getJSONObject("fieldErrors").getString("email"));
            assertEquals("required", failure.getJSONObject("fieldErrorDetails").getJSONObject("email").getString("type"));
            var success = mvc.perform(validate).andReturn().getResponse();
            assertEquals(200, success.getStatus());
            assertEquals("{\"fieldErrors\":{}}", success.getContentAsString());
        } finally {
            Constants.setBoolean("multistepform_validateOnBlur", enabled);
        }
    }

    /** A rate rejection can be retried, while exhausted verification attempts end the form. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void returnsLocalizedFormLimits(boolean endAttempt) throws Exception {
        var prop = Prop.getInstance("en");
        var limit = endAttempt ? SaveFormException.verificationAttemptsExceeded(prop)
                : SaveFormException.submissionRateExceeded(prop, null);
        String key = endAttempt ? "form_email_verification_processor.verify_code_max_attempts" : "checkform.fail_probablySpamBot";
        assertLocalizedFormFailure(limit, key, endAttempt);
    }

    @Test
    void returnsLocalizedEmailDeliveryFailure() throws Exception {
        assertLocalizedFormFailure(SaveFormException.emailDeliveryFailed(Prop.getInstance("en")), "checkform.emailNotSend", true);
    }

    // The public message must use the request language, even if the exception was logged in another one.
    private void assertLocalizedFormFailure(SaveFormException failure, String key, boolean endAttempt) throws Exception {
        var service = mock(MultistepFormsService.class);
        doThrow(failure).when(service).saveFormStep(eq("contact"), eq(1L), any(), any());
        var mvc = MockMvcBuilders.standaloneSetup(new MultistepFormsRestController(service)).addFilters(filter).build();
        try (var audit = mockStatic(Adminlog.class)) {
            var response = mvc.perform(post("/rest/v1/multistep-form/save-form").param("form-name", "contact")
                    .param("step-id", "1").param("language", "sk").contentType(MediaType.APPLICATION_JSON)
                    .content("{}")).andReturn().getResponse();
            var error = assertError(response, 400, "FORM_SAVE_FAILED");
            assertEquals(Prop.getInstance("sk").getText(key), error.getString("message"));
            assertNotEquals(failure.getMessage(), error.getString("message"));
            assertEquals(error.getString("message"), error.getString("err_msg"));
            assertEquals(endAttempt, error.getBoolean("end_try"));
            verify(service, times(endAttempt ? 1 : 0)).endFormAttempt(eq("contact"), any());
        }
    }

    @Test
    void hidesFormExceptionFromLegacyMessage() throws Exception {
        var service = mock(MultistepFormsService.class);
        doThrow(new SaveFormException("private processor diagnostic", false, null))
                .when(service).saveStepDraft(eq("contact"), eq(1L), any());
        var mvc = MockMvcBuilders.standaloneSetup(new MultistepFormsRestController(service)).addFilters(filter).build();
        var response = mvc.perform(post("/rest/v1/multistep-form/save-draft").param("form-name", "contact")
                .param("step-id", "1").param("language", "en").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andReturn().getResponse();
        var error = assertError(response, 400, "FORM_REQUEST_FAILED");
        assertEquals(error.getString("message"), error.getString("err_msg"));
        assertFalse(response.getContentAsString().contains("private processor diagnostic"));
    }

    @Test
    void preservesReservationFailureAndMethodNotAllowedStatus() throws Exception {
        var resolvers = new ArrayList<HandlerExceptionResolver>();
        resolvers.add(new DefaultHandlerExceptionResolver());
        new BaseSpringConfig().extendHandlerExceptionResolvers(resolvers);
        var mvc = MockMvcBuilders.standaloneSetup(new ReservationAppRestController(null, null, null))
                .setHandlerExceptionResolvers(resolvers).addFilters(filter).build();
        String price = "/rest/v1/reservation-app/compute-reservation-price";
        var unavailable = mvc.perform(get(price).param("reservation-date", "invalid").param("time-range", "10-11")
                .param("object-id", "1").param("email", "")).andReturn().getResponse();
        assertEquals(-1, assertError(unavailable, 200, "PRICE_UNAVAILABLE").getInt("price"));
        var wrongMethod = mvc.perform(post(price)).andReturn().getResponse();
        assertError(wrongMethod, 405, "METHOD_NOT_ALLOWED");
        assertTrue(wrongMethod.getHeader("Allow").contains("GET"));
    }

    @Test
    void resetBufferDiscardsPendingWriterText() throws Exception {
        var request = new MockHttpServletRequest("GET", "/rest/v1/example");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> {
            var writer = res.getWriter();
            writer.print("discard");
            res.resetBuffer();
            writer.print("keep");
        });
        assertEquals("keep", response.getContentAsString());
    }

    @Test
    void preservesCommittedAuthenticationChallenge() throws Exception {
        var request = new MockHttpServletRequest("GET", "/rest/v1/example");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> {
            var http = (HttpServletResponse) res;
            http.setStatus(401);
            http.setHeader("WWW-Authenticate", "Basic");
            http.getWriter().write("authentication diagnostic");
            http.flushBuffer();
            http.setStatus(403);
        });
        assertError(response, 401, "UNAUTHORIZED");
        assertEquals("Basic", response.getHeader("WWW-Authenticate"));
        assertFalse(response.getContentAsString().contains("authentication diagnostic"));
    }

    @Test
    void rendersForwardedErrorsBeforeContainerClosesResponse() throws Exception {
        var request = new MockHttpServletRequest("GET", "/rest/v1/example");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> {
            request.setDispatcherType(DispatcherType.FORWARD);
            request.setServletPath("/403.jsp");
            filter.doFilter(req, res, (forwarded, page) -> {
                ((HttpServletResponse) page).setStatus(403);
                page.getWriter().print("internal error page");
            });
            response.setCommitted(true);
        });
        assertError(response, 403, "FORBIDDEN");
        assertFalse(response.getContentAsString().contains("internal error page"));
    }

    @Test
    void preservesSuccessfulBinaryAndPrivateResponses() throws Exception {
        byte[] image = {0, 1, (byte) 255};
        var request = new MockHttpServletRequest("GET", "/rest/v1/multistep-form/temp-file-preview");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> {
            res.setContentType("image/png");
            res.getOutputStream().write(image);
        });
        assertEquals("image/png", response.getContentType());
        assertArrayEquals(image, response.getContentAsByteArray());

        for (String url : new String[]{"/admin/rest/settings", "/rest/private/todo/", "/private/rest/test"}) {
            var privateResponse = new MockHttpServletResponse();
            filter.doFilter(new MockHttpServletRequest("GET", url), privateResponse, (req, res) -> {
                ((HttpServletResponse) res).setStatus(403);
                res.getWriter().write("private response");
            });
            assertNull(privateResponse.getHeader(PublicRestError.ID_HEADER));
            assertEquals("private response", privateResponse.getContentAsString(StandardCharsets.UTF_8));
        }
    }

    private JSONObject assertError(MockHttpServletResponse response, int status, String code) throws Exception {
        assertEquals(status, response.getStatus());
        assertTrue(response.getContentType().startsWith("application/json"));
        var body = new JSONObject(response.getContentAsString());
        assertEquals(status, body.getInt("status"));
        assertEquals(code, body.getString("code"));
        assertFalse(body.getString("message").isBlank());
        String id = body.getString("correlationId");
        assertEquals(UUID.fromString(id).toString(), id);
        assertEquals(id, response.getHeader(PublicRestError.ID_HEADER));
        return body;
    }
}
