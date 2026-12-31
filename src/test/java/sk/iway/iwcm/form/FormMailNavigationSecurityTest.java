package sk.iway.iwcm.form;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import jakarta.persistence.Persistence;
import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.Message;
import net.sourceforge.stripes.action.SimpleMessage;
import net.sourceforge.stripes.validation.ValidationErrors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.stripes.FormMailAjax;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.stripes.ActionContextJavaScriptResolution;
import sk.iway.iwcm.users.UsersDB;

import static org.junit.jupiter.api.Assertions.*;

/** Real classic save/servlet and AJAX action decisions; empty dummy submissions have no persistence. */
class FormMailNavigationSecurityTest {
    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private FormSettingsEntity settings;
    private boolean missingSettings;
    private Map<String, String> rows;
    private final List<Message> messages = new ArrayList<>();
    private ValidationErrors errors;

    private static AssertionError forbidden(Object call) { return new AssertionError("Forbidden fixture entry: " + call); }
    private <T extends AutoCloseable> T keep(T mock) { isolation.add(mock); return mock; }

    @BeforeEach
    void setup() throws Exception {
        // First WebJET operation, before repository/factory/container initialization on this thread.
        keep(Mockito.mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(JpaTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Persistence.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getBoolean" -> false; // No live CAPTCHA/spam provider or CSRF bootstrap.
            case "getString" -> "useSMTPServer".equals(call.getArgument(0)) ? "true" : "";
            case "getInt" -> 0;
            case "getLong" -> 0L;
            case "getArray" -> switch ((String) call.getArgument(0)) {
                case "allowedExternalHosts" -> new String[]{"forms.example.invalid"};
                case "formMailAllowedForwardPaths" -> new String[]{"/internal-handler.do"};
                default -> new String[0];
            };
            case "getInstallName" -> "f051-dummy";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        DocDB docs = Mockito.mock(DocDB.class, call -> {
            if (call.getMethod().getName().equals("getVirtualPathDocId")) return "/thanks".equals(call.getArgument(0)) ? 51 : -1;
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> docs;
            case "getDomain" -> "dummy.invalid";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(TemplatesDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return Mockito.mock(TemplatesDB.class);
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Cache.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        Prop prop = Mockito.mock(Prop.class, call -> {
            if (Set.of("getText", "getTextWithSuffix").contains(call.getMethod().getName())) return call.getArgument(0);
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(PageLng.class, call -> {
            if (Set.of("getUserLng", "getUserLngIso").contains(call.getMethod().getName())) return "en";
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(SetCharacterEncodingFilter.class, call -> switch (call.getMethod().getName()) {
            case "getEncoding" -> "UTF-8";
            case "getCurrentRequestBean" -> null;
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(RequestBean.class, call -> {
            if (Set.of("addAllowedParameter", "addParameter", "addError").contains(call.getMethod().getName())) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(Logger.class));
        // Only the existing form-result audit seam is allowed; it never writes a real audit row.
        keep(Mockito.mockStatic(Adminlog.class, call -> {
            if (call.getMethod().getName().equals("add")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(IwcmFsDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        settings = new FormSettingsEntity();
        settings.setFormName("f051_dummy");
        settings.setDomainId(1);
        rows = new TreeMap<>(Map.of("unrelated-form", "dummy-private-row", "other-user", "dummy-token-row"));
        FormSettingsRepository repository = Mockito.mock(FormSettingsRepository.class, call -> {
            if (call.getMethod().getName().equals("findByFormNameAndDomainId")) {
                assertEquals("f051_dummy", call.getArgument(0));
                assertEquals(1, (Integer) call.getArgument(1));
                return missingSettings ? null : settings;
            }
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(CloudToolsForCore.class, call -> {
            if (call.getMethod().getName().equals("getDomainId")) return 1;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(Tools.class, call -> {
            String name = call.getMethod().getName();
            if (name.equals("getSpringBean")) {
                assertEquals("formSettingsRepository", call.getArgument(0));
                return repository;
            }
            if (name.equals("getServerName")) return "dummy.invalid";
            if (Set.of("isEmpty", "isNotEmpty", "getTokens", "replace", "getIntValue", "getStringValue",
                    "addParameterToUrlNoAmp", "addParametersToUrlNoAmp", "URLEncode", "containsOneItem").contains(name)) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DB.class, call -> {
            if (call.getMethod().getName().equals("internationalToEnglish")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        // The AJAX action emits real messages. Serialization/token-refresh is a separate layer.
        keep(Mockito.mockConstruction(ActionContextJavaScriptResolution.class));
        Files.writeString(scratch.resolve("unrelated.bin"), "DUMMY-FS-PRIVATE-SENTINEL");
    }

    @AfterEach
    void close() throws Exception {
        try {
            assertEquals(Map.of("unrelated-form", "dummy-private-row", "other-user", "dummy-token-row"), rows);
            try (Stream<Path> files = Files.list(scratch)) {
                assertEquals(List.of(scratch.resolve("unrelated.bin")), files.toList());
            }
            assertEquals("DUMMY-FS-PRIVATE-SENTINEL", Files.readString(scratch.resolve("unrelated.bin")));
        } finally {
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        }
    }

    private MockHttpServletRequest request(boolean fail) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContextPath("/ctx");
        request.setRequestURI("/ctx/formmail.do");
        request.setParameter("savedb", "f051_dummy");
        request.setParameter("fields", ""); // Real saveForm, no fields/attachments/recipients to persist or send.
        request.setParameter("useFormDocId", "none");
        // Legacy navigation inputs deliberately disagree with saved settings in every scenario.
        request.setParameter("forward", "/client");
        request.setParameter("forwardFail", "/client-failure");
        request.setParameter("forwardType", "addParams");
        if (fail) request.setAttribute("invalidFiles", true); // Actual existing bad_file result branch.
        return request;
    }

    private MockHttpServletResponse servlet(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new FormMailActionServlet().doPost(request, response);
        return response;
    }

    private void ajax(MockHttpServletRequest request) {
        messages.clear();
        errors = new ValidationErrors();
        ActionBeanContext context = Mockito.mock(ActionBeanContext.class, call -> switch (call.getMethod().getName()) {
            case "getRequest" -> request;
            case "getMessages" -> messages;
            case "getValidationErrors" -> errors;
            default -> throw forbidden(call.getMethod());
        });
        FormMailAjax action = new FormMailAjax();
        action.setContext(context);
        assertNotNull(action.defaultResolution());
    }

    private String messageText() {
        return messages.stream().map(message -> ((SimpleMessage) message).getMessage()).reduce("", (a, b) -> a + b);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void savedLocalReturnAndOutcome(boolean fail) throws Exception {
        settings.setForward("/thanks?x=1&y=2#done");
        settings.setForwardFail("/thanks?x=1&y=2#done");
        MockHttpServletResponse response = servlet(request(fail));
        assertEquals("/ctx/thanks?x=1&y=2&" + (fail ? "formfail=bad_file" : "formsend=true") + "#done", response.getRedirectedUrl());
        ajax(request(fail));
        if (fail) { assertTrue(messages.isEmpty()); assertFalse(errors.isEmpty()); }
        else { assertTrue(messageText().contains("/ctx/thanks?x=1&y=2#done")); assertTrue(errors.isEmpty()); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:dummy()", "data:text/plain,dummy", "//untrusted.invalid/collect",
        "http:untrusted.invalid", "/\\untrusted.invalid", "/%2f%2funtrusted.invalid", "/%252funtrusted.invalid",
        "/%2e%2e/collect", "https://outside.invalid/thanks?x=1", "http://outside.invalid/fail",
        "https://allowed.invalid@untrusted.invalid/", " /thanks", "/thanks\r\nX-Dummy:yes", "/%"})
    void invalidSavedTargetsHaveNoNavigationOrParameterCopy(String target) throws Exception {
        settings.setForward(target);
        settings.setForwardFail(target);
        settings.setForwardType("addParams");
        for (boolean fail : List.of(false, true)) {
            MockHttpServletRequest request = request(fail);
            request.setParameter("__token", "DUMMY-SECRET-TOKEN");
            request.setParameter("password", "DUMMY-SECRET-PASSWORD");
            MockHttpServletResponse response = servlet(request);
            assertEquals("/ctx/?" + (fail ? "formfail=bad_file" : "formsend=true"), response.getRedirectedUrl());
            assertNull(response.getForwardedUrl());
            ajax(request);
            assertFalse(messageText().contains("window.location"));
            assertFalse(messageText().contains("DUMMY-SECRET"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/client", "https://untrusted.invalid/collect", "//untrusted.invalid/collect", "javascript:dummy()"})
    void legacyNavigationIsIgnoredWithAndWithoutSavedSettings(String clientTarget) throws Exception {
        // The fixture disables the existing-form submission check. Even in that configuration,
        // a missing settings row must never reactivate legacy navigation parameters.
        for (boolean missing : List.of(false, true)) {
            missingSettings = missing;
            for (boolean fail : List.of(false, true)) {
                MockHttpServletRequest request = request(fail);
                request.setParameter("forward", clientTarget);
                request.setParameter("forwardFail", clientTarget);
                request.setParameter("forwardType", "forward");
                MockHttpServletResponse response = servlet(request);
                assertEquals("/ctx/?" + (fail ? "formfail=bad_file" : "formsend=true"), response.getRedirectedUrl());
                assertNull(response.getForwardedUrl());
                ajax(request);
                assertFalse(messageText().contains("window.location"));
            }
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void blankSavedTargetsNeverRestoreClientNavigation(String target) throws Exception {
        settings.setForward(target);
        settings.setForwardFail(target);
        settings.setForwardType("addParams");
        for (boolean fail : List.of(false, true)) {
            MockHttpServletRequest request = request(fail);
            request.setParameter("password", "DUMMY-SENSITIVE");
            assertEquals("/ctx/?" + (fail ? "formfail=bad_file" : "formsend=true"), servlet(request).getRedirectedUrl());
            ajax(request);
            assertFalse(messageText().contains("window.location"));
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void blankSavedModeNeverUsesSubmittedForwardType(String mode) throws Exception {
        settings.setForward("/thanks");
        settings.setForwardType(mode);
        for (String clientMode : List.of("forward", "addParams")) {
            MockHttpServletRequest request = request(false);
            request.setParameter("forwardType", clientMode);
            request.setParameter("password", "DUMMY-SENSITIVE");
            MockHttpServletResponse response = servlet(request);
            assertEquals("/ctx/thanks?formsend=true", response.getRedirectedUrl());
            assertNull(response.getForwardedUrl());
        }
    }

    @Test
    void savedDispatchPreservesPageRendererAndConfiguredHandler() throws Exception {
        settings.setForwardType("forward");
        for (String target : List.of("/thanks?x=1#done", "/showdoc.do?docid=51&x=1", "/internal-handler.do?x=1")) {
            settings.setForward(target);
            MockHttpServletResponse response = servlet(request(false));
            assertEquals(target.startsWith("/internal") ? "/internal-handler.do?formsend=true&x=1"
                : "/showdoc.do?docid=51&formsend=true&x=1", response.getForwardedUrl());
            assertNull(response.getRedirectedUrl());
        }
        settings.setForward("/other-handler.do?x=1");
        MockHttpServletResponse rejected = servlet(request(false));
        assertNull(rejected.getForwardedUrl());
        assertEquals("/ctx/?formsend=true", rejected.getRedirectedUrl());
        settings.setForwardFail("/thanks");
        MockHttpServletResponse response = servlet(request(true));
        assertNull(response.getForwardedUrl());
        assertEquals("/ctx/thanks?formfail=bad_file", response.getRedirectedUrl());
    }

    @Test
    void savedSnapshotAndOriginalPageFallbackDoNotDependOnClientNavigation() {
        MockHttpServletRequest request = request(false);
        FormMailNavigation.setSavedNavigationSettings(request, Map.of("forward", "/stored?x=1#done"));
        request.setParameter("forward", "https://untrusted.invalid/path");
        assertEquals("/ctx/stored?x=1&formsend=true&dummyHook=1#done",
            FormMailNavigation.buildReturnUrl(request, "/original-page", null, false, "dummyHook=1"));
        assertEquals("/ctx/stored?x=1#done", FormMailNavigation.getResult(request).target());
        FormMailNavigation.setSavedNavigationSettings(request, Map.of());
        assertEquals("/ctx/original-page?formsend=true",
            FormMailNavigation.buildReturnUrl(request, "/original-page", null, false, null));
        assertNull(FormMailNavigation.getResult(request).target());
        // Unit-level boundary check; no page lookup or interceptor execution is implied here.
    }

    @ParameterizedTest
    @ValueSource(strings = {"/thanks", "thanks", "/ctx/thanks"})
    void savedLocalPathsPreserveContext(String target) throws Exception {
        settings.setForward(target);
        assertEquals("/ctx/thanks?formsend=true", servlet(request(false)).getRedirectedUrl());
    }

    @ParameterizedTest
    @ValueSource(strings = {"addParams", "forward"})
    void allowedExternalPagesReceiveOnlyTheFormStatus(String mode) throws Exception {
        String target = "https://help.forms.example.invalid/done?lang=sk";
        settings.setForward(target);
        settings.setForwardFail(target);
        settings.setForwardType(mode);
        for (boolean fail : List.of(false, true)) {
            MockHttpServletRequest request = request(fail);
            request.setParameter("password", "DUMMY-SENSITIVE");
            MockHttpServletResponse response = servlet(request);
            assertNull(response.getForwardedUrl());
            assertEquals(target + (fail ? "&formfail=bad_file" : "&formsend=true"), response.getRedirectedUrl());
            ajax(request);
            if (!fail) assertTrue(messageText().contains(target));
            assertFalse(messageText().contains("DUMMY-SENSITIVE"));
        }
        MockHttpServletRequest request = request(false);
        FormMailNavigation.setSavedNavigationSettings(request, Map.of("forward", target));
        assertEquals(target + "&formsend=true",
                FormMailNavigation.buildReturnUrl(request, "/", null, false, "privateHook=1"));
        FormMailNavigation.setSavedNavigationSettings(request, Map.of());
        assertEquals("/ctx/?formsend=true", FormMailNavigation.buildReturnUrl(request, target, null, false, null));
    }

    @Test
    void savedExternalReturnEncodesNonAsciiCharacters() throws Exception {
        settings.setForward("https://help.forms.example.invalid/ďakujeme?next=%2Fdetail#summary");
        MockHttpServletResponse response = servlet(request(false));
        assertEquals("https://help.forms.example.invalid/%C4%8Fakujeme?next=%2Fdetail&formsend=true#summary",
                response.getHeader("Location"));
    }

    @Test
    void savedLocalAddParamsPreservesExistingFlowAndFailureDoesNotCopy() throws Exception {
        settings.setForward("/thanks?x=1#done");
        settings.setForwardFail("/thanks");
        settings.setForwardType("addParams");
        MockHttpServletRequest request = request(false);
        request.setParameter("forwardType", "forward");
        request.setParameter("password", "DUMMY-SENSITIVE");
        request.setParameter("__token", "DUMMY-TOKEN");
        request.setParameter("docid", "999");
        String result = servlet(request).getRedirectedUrl();
        assertTrue(result.contains("password=DUMMY-SENSITIVE"));
        assertTrue(result.contains("__token=DUMMY-TOKEN"));
        assertFalse(result.contains("docid=999"));
        assertTrue(result.endsWith("#done"));
        request = request(true);
        request.setParameter("password", "DUMMY-SENSITIVE");
        assertEquals("/ctx/thanks?formfail=bad_file", servlet(request).getRedirectedUrl());
    }

    @Test
    void configuredUrlStatusCannotChangeActualOutcome() throws Exception {
        settings.setForwardFail("/thanks?formsend=true&formfail=captcha&x=1");
        settings.setForward("/thanks?formfail=captcha&%66ormsend=false&x=1");
        settings.setForwardType("addParams");
        MockHttpServletRequest request = request(true);
        request.setParameter("password", "DUMMY-SENSITIVE");
        assertEquals("/ctx/thanks?x=1&formfail=bad_file", servlet(request).getRedirectedUrl());
        ajax(request);
        assertTrue(messages.isEmpty());
        assertTrue(errors.containsKey("recipients"));
        settings.setForwardType(null);
        request = request(false);
        request.setParameter("doubleOptIn", "true");
        assertEquals("/ctx/thanks?x=1&formsend=trueDoubleOptIn", servlet(request).getRedirectedUrl());
        ajax(request);
        assertTrue(messageText().contains("checkform.sentDoubleOptIn"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"probablySpamBotCsrf", "probablySpamBotEmail"})
    void ajaxFailureMessageFromAdaptedStatusPreservesSpamPrefix(String failure) {
        // Supplies only the finished status; this does not execute or validate CSRF/email checks.
        keep(Mockito.mockStatic(FormMailAction.class, call -> {
            if (call.getMethod().getName().equals("fillRequestWithDatabaseOptions")) return call.callRealMethod();
            if (call.getMethod().getName().equals("saveForm")) {
                return FormMailNavigation.buildReturnUrl(call.getArgument(0), "/", failure, false, null);
            }
            throw forbidden(call.getMethod());
        }));
        ajax(request(false));
        assertTrue(messages.isEmpty());
        assertEquals("checkform.fail_probablySpamBot",
            ((net.sourceforge.stripes.validation.SimpleError) errors.get("notSendMessage").get(0)).getMessage());
    }
}
