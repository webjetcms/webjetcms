package sk.iway.iwcm.components.multistep_form.rest;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.ui.ExtendedModelMap;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.components.enumerations.EnumerationDataDB;
import sk.iway.iwcm.components.enumerations.model.EnumerationDataBean;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.components.forms.FormsEntity;
import sk.iway.iwcm.components.forms.FormsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.*;
import sk.iway.iwcm.components.multistep_form.mvc.MultistepFormApp;
import sk.iway.iwcm.components.multistep_form.support.FormEmailVerificationProcessor;
import sk.iway.iwcm.components.multistep_form.support.FormProcessorInterface;
import sk.iway.iwcm.components.multistep_form.support.SaveFormException;
import sk.iway.iwcm.components.upload.XhrFileUploadService;
import sk.iway.iwcm.components.upload.XhrFileUploadServlet;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.form.FormDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.rest.PublicRestErrorFilter;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.system.cluster.ClusterDB;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.test.SerializingMockHttpSession;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.utils.Pair;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises real step/condition/session logic with strict bootstrap and final-effect boundaries. */
class MultistepFormProgressSecurityTest {
    private static final String FORM = "f046_dummy";
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<FormItemEntity> fields = new ArrayList<>();
    private final Map<Long, FormStepEntity> sequence = new HashMap<>();
    private final Map<String, List<FormItemsConditionEntity>> conditions = new HashMap<>();
    private final List<String> finalEffects = new ArrayList<>();
    private final List<String> stepHooks = new ArrayList<>();
    private final List<Map<String, String>> saved = new ArrayList<>();
    private final Set<String> consumedTokens = new HashSet<>();
    private final List<String> captchaCalls = new ArrayList<>();
    private MultistepFormsService service;
    private MultistepFormsRestController controller;
    private FormStepsRepository steps;
    private FormSettingsRepository settingsRepository;
    private FormSettingsEntity settings;
    private MockHttpServletRequest request;
    private MockedStatic<SpamProtection> spamProtection;
    private int domain = 1;
    private boolean allowFinal;
    private boolean csrfValid = true;
    private boolean interceptorError;
    private boolean validationError;
    private XhrFileUploadService uploads;
    private String processedCountry;
    private String countryCheckboxTemplate = """
        <label><input type="checkbox" name="${id}" value="SK">Slovensko</label>
        <label><input type="checkbox" name="${id}" value="CZ">Česko</label>
        """;
    private String countryRadioTemplate = """
        <label><input type="radio" name="${id}" value="SK">Slovensko</label>
        <label><input type="radio" name="${id}" value="CZ">Česko</label>
        <label><input type="radio" name="${id}" value="AT" disabled>Austria</label>
        <input type="radio" name="other" value="DE">
        """;
    private String countrySelectTemplate = """
        <select name="${id}">
            <option value=" SK~A&amp;B|C ">Slovensko</option>
            <option> Česká   republika </option>
            <option disabled value="AT">Austria</option>
            <optgroup disabled><option value="DE">Germany</option></optgroup>
        </select>
        """;
    private boolean customOnly;
    private boolean failFinal;
    private String captchaType = "internal";
    private boolean recaptchaEnabled = true;
    private static MultistepFormProgressSecurityTest active;

    private <T extends AutoCloseable> T keep(T closeable) { isolation.add(closeable); return closeable; }
    private static AssertionError forbidden(Object call) { return new AssertionError("Forbidden bootstrap/effect: " + call); }

    @BeforeEach
    void setup() {
        // The first WebJET operation blocks every default pool entry, before any factory or service.
        keep(Mockito.mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getString" -> switch ((String) call.getArgument(0)) {
                case "captchaType" -> captchaType;
                case "spamProtectionJavascript" -> "formmailCsrf";
                case "reCaptchaSiteKey", "reCaptchaSecret" -> "f046-dummy";
                default -> "";
            };
            case "getBoolean" -> "reCaptchaEnabled".equals(call.getArgument(0)) ? recaptchaEnabled : "spamProtection".equals(call.getArgument(0));
            case "getInstallName" -> "f046-dummy";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        DocDB docs = Mockito.mock(DocDB.class, call -> {
            if (call.getMethod().getName().equals("getDoc")) return null;
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(DocDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return docs;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(TemplatesDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Adminlog.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(IwcmFsDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(XhrFileUploadServlet.class, call -> {
            if (uploads != null && call.getMethod().getName().equals("getService")) return uploads;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(Logger.class));
        keep(Mockito.mockStatic(ClusterDB.class, call -> {
            if (call.getMethod().getName().equals("isPublicNode")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(PageLng.class, call -> {
            if (call.getMethod().getName().equals("getUserLng")) return "en";
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(RequestBean.class, call -> {
            if (call.getMethod().getName().equals("addAuditValue")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(CloudToolsForCore.class, call -> {
            if (call.getMethod().getName().equals("getDomainId")) return domain;
            throw forbidden(call.getMethod());
        }));
        Prop prop = Mockito.mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) {
                String key = call.getArgument(0);
                if (key.equals("components.formsimple.input.verify_code")) return "<input class='verify-code-single'>";
                if (key.equals("components.formsimple.input.checkbox")) return "<input type='checkbox' value='${value}'>";
                if (key.equals("components.formsimple.input.radio")) return "<input type='radio' name='${id}' value='${value}'>";
                if (key.equals("components.formsimple.input.suhlasPodmienky")) return "<input type='checkbox' value='true'>";
                if (key.equals("components.formsimple.input.customConsent")) return "<input type='checkbox' value='A&amp;B'>";
                if (key.equals("components.formsimple.input.settingsConsent")) return "<input type='checkbox' value='${settings.fieldA}-${value}'>";
                if (key.equals("components.formsimple.input.defaultConsent")) return "<input type='checkbox'>";
                if (key.equals("components.formsimple.input.countryCheckboxes")) return countryCheckboxTemplate;
                if (key.equals("components.formsimple.input.countryRadios")) return countryRadioTemplate;
                if (key.equals("components.formsimple.input.countrySelect")) return countrySelectTemplate;
                if (key.equals("components.formsimple.input.multiSelect")) return "<select multiple name='${id}'>${iterable}</select>";
                if (key.equals("components.formsimple.input.select")) return "<select name='${id}'>${iterable}</select>";
                if (Set.of("components.formsimple.input.checkboxgroup", "components.formsimple.input.radiogroup").contains(key)) return "${iterable}";
                if (key.equals("components.formsimple.iterable.checkboxgroup")) return "<input type='checkbox' name='${id}' value='${value}'>${value-label}";
                if (key.equals("components.formsimple.iterable.radiogroup")) return "<input type='radio' name='${id}' value='${value}'>${value-label}";
                if (key.equals("components.formsimple.iterable.select") || key.equals("components.formsimple.iterable.multiSelect")) return "<option value='${value}'>${value-label}</option>";
                return key;
            }
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        Cache cache = Mockito.mock(Cache.class, call -> switch (call.getMethod().getName()) {
            case "getObject", "setObject", "setObjectSeconds" -> null;
            default -> throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Cache.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return cache;
            throw forbidden(call.getMethod());
        }));
        FormDB formDB = Mockito.mock(FormDB.class, call -> {
            if (call.getMethod().getName().equals("getAllRegularExpressionAsEntity")) return List.of();
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(FormDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return formDB;
            throw forbidden(call.getMethod());
        }));
        // Only the provider boundary is doubled. Its tokens are single-use and bound to a dummy session.
        keep(Mockito.mockStatic(Captcha.class, call -> {
            if (call.getMethod().getName().equals("isRequired")) return !"none".equals(captchaType);
            if (!call.getMethod().getName().equals("validateResponse")) throw forbidden(call.getMethod());
            MockHttpServletRequest current = call.getArgument(0);
            String token = call.getArgument(1);
            captchaCalls.add(token);
            return token.startsWith("ok-" + current.getSession().getId() + "-") && consumedTokens.add(token);
        }));
        keep(Mockito.mockStatic(CSRF.class, call -> switch (call.getMethod().getName()) {
            case "verifyTokenAjax" -> csrfValid && Set.of("f046-token", "other-token").contains(call.getArgument(1));
            case "getCsrfToken" -> "f046-token";
            default -> throw forbidden(call.getMethod());
        }));
        spamProtection = keep(Mockito.mockStatic(SpamProtection.class));
        spamProtection.when(() -> SpamProtection.canPost(Mockito.eq("form"), Mockito.any(), Mockito.eq(true))).thenReturn(true);
        keep(Mockito.mockStatic(DocTools.class, call -> {
            if (call.getMethod().getName().equals("testXss")) return false; // All payloads below are inert dummy strings.
            if (Set.of("removeChars", "removeCharsDir", "removeCharsDirImpl", "updateUserCodes").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));

        settings = new FormSettingsEntity();
        settings.setFormName(FORM);
        settings.setAfterSendInterceptor(DummyProcessor.class.getName());
        settingsRepository = Mockito.mock(FormSettingsRepository.class, call -> switch (call.getMethod().getName()) {
            case "findByFormNameAndDomainId" -> settings;
            case "incrementResponseAttempts" -> { effect("counter"); yield 1; }
            case "incrementFormViewCount" -> 1;
            default -> throw forbidden(call.getMethod());
        });
        FormItemsRepository items = Mockito.mock(FormItemsRepository.class, call -> switch (call.getMethod().getName()) {
            case "findById" -> fields.stream().filter(field -> field.getId().equals(call.getArgument(0))).findFirst();
            case "findAllForValidation" -> new ArrayList<>(fields);
            case "getAllStepItems" -> fields.stream().filter(field -> field.getStepId().equals(call.getArgument(0))).toList();
            case "incrementErrorCountByItemFormIds" -> 1;
            default -> throw forbidden(call.getMethod());
        });
        FormItemsConditionsRepository conditionRepository = Mockito.mock(FormItemsConditionsRepository.class, call -> {
            if (call.getMethod().getName().equals("findAllByFormItemIdInAndDomainIdOrderByFormItemIdAscSortPriorityAsc"))
                return conditions.values().stream().flatMap(List::stream)
                    .filter(condition -> call.<List<Long>>getArgument(0).contains(condition.getFormItemId())).toList();
            if (call.getMethod().getName().equals("findAllByFormItemIdAndConditionTypeAndDomainIdOrderBySortPriorityAsc"))
                return conditions.getOrDefault(call.getArgument(0) + ":" + call.getArgument(1), List.of());
            throw forbidden(call.getMethod());
        });
        steps = Mockito.mock(FormStepsRepository.class, call -> switch (call.getMethod().getName()) {
            case "getValidStep" -> Optional.ofNullable(sequence.get((Long) call.getArgument(1)));
            case "getReferenceById" -> sequence.get((Long) call.getArgument(0));
            case "findById" -> Optional.ofNullable(sequence.get((Long) call.getArgument(0)));
            case "getStepByPosition" -> sequence.values().stream().filter(s -> s.getCurrentPosition().equals(call.getArgument(1))).findFirst();
            case "getFirstStepId" -> Optional.of(1L);
            default -> throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Tools.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("getSpringBean")) return switch ((String) call.getArgument(0)) {
                case "multistepFormsService" -> service;
                case "formItemsRepository" -> items;
                case "formItemsConditionsRepository" -> conditionRepository;
                case "formStepsRepository" -> steps;
                case "formSettingsRepository" -> settingsRepository;
                default -> throw forbidden(call.getArgument(0));
            };
            if (Set.of("isEmpty", "isNotEmpty", "isTrue", "join", "getTokens", "getTokensInt", "getIntValue", "getStringValue", "getNow", "replace", "replaceRegex", "removeNbsp").contains(method)) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        SaveFormService save = Mockito.mock(SaveFormService.class, call -> {
            if (call.getMethod().getName().equals("saveFormAnswers")) return call.callRealMethod();
            if (!call.getMethod().getName().equals("saveFormAnswersAfterRateCheck")) throw forbidden(call.getMethod());
            effect("save");
            MockHttpServletRequest current = call.getArgument(3);
            Map<String, String> values = new TreeMap<>();
            for (FormItemEntity field : fields) {
                if (!field.getFieldType().equals("captcha")) values.put(field.getItemFormId(), (String) current.getSession().getAttribute(key(FORM, current) + "_" + field.getItemFormId()));
            }
            saved.add(values);
            return null;
        });
        service = new MultistepFormsService(save, null, items, steps, settingsRepository);
        controller = new MultistepFormsRestController(service);
        active = this;
        defineSteps(2);
        field(1, "name", "text", true).setTrimValue(true);
        field(1, "captcha", "captcha", false);
        field(2, "note", "text", false);
        request = newRequest(new MockHttpSession(), FORM);
    }

    @AfterEach
    void cleanup() throws Exception {
        active = null;
        Collections.reverse(isolation);
        for (AutoCloseable closeable : isolation) closeable.close();
    }

    private void effect(String name) {
        finalEffects.add(name);
        if (!allowFinal) throw forbidden(name); // Baseline also stops here, before even a mock final save.
    }

    /** Uses the public processor contract, without loading a customer implementation or Spring factory. */
    public static class DummyProcessor implements FormProcessorInterface {
        public void validateStep(String form, FormSettingsEntity settings, FormStepEntity step, JSONObject values,
                jakarta.servlet.http.HttpServletRequest request, Map<String, String> errors) {
            active.stepHooks.add("validate:" + step.getId());
            assertFalse(values.has("draftValues"));
            if (active.validationError) errors.put("name", "dummy validation rejection");
        }
        public void runStepInterceptor(String form, FormSettingsEntity settings, FormStepEntity step, JSONObject values,
                jakarta.servlet.http.HttpServletRequest request, Map<String, String> errors) {
            active.stepHooks.add("interceptor:" + step.getId());
            assertFalse(values.has("draftValues"));
            if (active.interceptorError) errors.put("name", "dummy interceptor rejection");
            if (active.processedCountry != null) values.put("country", active.processedCountry);
        }
        public boolean handleFormSave(String form, FormSettingsEntity settings, Integer docId, jakarta.servlet.http.HttpServletRequest request) {
            active.effect("custom");
            if (active.failFinal) throw new IllegalStateException("dummy final failure");
            return !active.customOnly;
        }
    }

    @Test
    void rejectsDirectLastStepWithoutAnyStateOrHookChange() throws Exception {
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "direct"));
        assertTrue(captchaCalls.isEmpty());
        assertTrue(stepHooks.isEmpty());
    }

    @Test
    void draftDoesNotConfirmEarlierStep() throws Exception {
        draft(1, new JSONObject().put("name", "Dummy").put("captcha", "not retained"));
        assertFalse(snapshot(request.getSession()).toString().contains("not retained"));
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "draft only"));
    }

    @Test
    void unchangedDraftKeepsConfirmationButNeverCreatesOne() throws Exception {
        submit(1, first("Dummy", token(1)));
        Map<String, Object> before = snapshot(request.getSession());
        draft(1, new JSONObject().put("name", "Dummy"));
        Map<String, Object> expected = new TreeMap<>(before);
        expected.put(key(FORM, request) + "-draft-1", "{\"name\":\"Dummy\"}");
        assertEquals(expected, snapshot(request.getSession()));
        allowFinal = true;
        submit(2, new JSONObject().put("note", "unchanged draft"));
        assertEquals(1, saved.size());
        assertEquals(1, captchaCalls.size());
    }

    @Test
    void conditionallyHiddenCaptchaDoesNotConsumeAToken() throws Exception {
        condition(fields.get(1), ConditionType.VISIBILITY, "invoice", "yes");
        field(1, "invoice", "checkbox", false).setValue("yes");
        submit(1, first("Dummy", "bad"));
        assertTrue(captchaCalls.isEmpty());
        allowFinal = true;
        submit(2, new JSONObject().put("note", "hidden captcha"));
        assertEquals(Map.of("name", "Dummy", "invoice", "", "note", "hidden captcha"), saved.get(0));
    }

    @Test
    void newlyEnabledCaptchaRequiresNewEarlierValidation() throws Exception {
        captchaType = "reCaptchaV3";
        recaptchaEnabled = false;
        submit(1, first("Dummy", "disabled"));
        assertTrue(captchaCalls.isEmpty());
        recaptchaEnabled = true;
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "enabled now"));
        submit(1, first("Dummy", token(1)));
        allowFinal = true;
        submit(2, new JSONObject().put("note", "new validation"));
        assertEquals(1, captchaCalls.size());
        assertEquals(1, saved.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"cookie", "csrf"})
    void requestChecksStillRunBeforeConfirmation(String check) throws Exception {
        setBody(request, first("Dummy", token(1)));
        if (check.equals("cookie")) request.setCookies((Cookie[]) null);
        else csrfValid = false;
        Map<String, Object> before = snapshot(request.getSession());
        assertThrows(SaveFormException.class, () -> service.saveFormStep(FORM, 1L, request, new JSONObject()));
        assertEquals(before, snapshot(request.getSession()));
        assertTrue(finalEffects.isEmpty());
        assertTrue(stepHooks.isEmpty());
        assertTrue(captchaCalls.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"required", "captcha"})
    void failedEarlierValidationDoesNotConfirm(String failure) throws Exception {
        JSONObject response = submit(1, first(failure.equals("required") ? "" : "Dummy", failure.equals("captcha") ? "bad" : token(1)));
        assertTrue(response.getJSONObject("fieldErrors").has(failure.equals("required") ? "name" : "captcha"));
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "invalid earlier"));
        assertTrue(finalEffects.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"internal", "reCaptchaV3"})
    void wholeRouteUsesExactConfirmedValuesAndOneCaptcha(String type) throws Exception {
        captchaType = type;
        draft(1, new JSONObject().put("name", "unconfirmed draft"));
        assertEquals(2, submit(1, first("  Dummy A  ", token(1))).getLong("step-id"));
        allowFinal = true;
        Map<String, Object> before = snapshot(request.getSession());
        assertEquals(-1, submit(2, new JSONObject().put("note", "Exact note")).getLong("step-id"));
        assertEquals(List.of("counter", "custom", "save"), finalEffects);
        assertEquals(List.of(Map.of("name", "Dummy A", "note", "Exact note")), saved);
        spamProtection.verify(() -> SpamProtection.canPost("form", request, true));
        spamProtection.verify(() -> SpamProtection.cancelPost("form", request), Mockito.never());
        assertEquals(1, captchaCalls.size());
        Map<String, Object> expected = new TreeMap<>(before);
        expected.keySet().removeIf(k -> k.startsWith(key(FORM, request) + "-draft-") || k.startsWith(key(FORM, request) + "-confirmedStep-") || k.equals(key(FORM, request) + "-attempt"));
        expected.put(key(FORM, request) + MultistepFormApp.PERMITTED, false);
        expected.put(key(FORM, request) + "_note", "Exact note");
        assertEquals(expected, snapshot(request.getSession()));
        finalEffects.clear();
        allowFinal = false;
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "replay"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"draft", "failed-resubmit", "session-answer", "choices"})
    void changedEarlierValuesCannotReuseOldConfirmation(String change) throws Exception {
        if (change.equals("choices")) field(1, "options", "checkboxgroup", false).setValue("a,b|c");
        JSONObject valid = first("Dummy", token(1)).put("options", new JSONArray().put("a,b").put("c"));
        assertEquals(2, submit(1, valid).getLong("step-id"));
        switch (change) {
            case "draft" -> draft(1, new JSONObject().put("name", "Changed"));
            case "failed-resubmit" -> assertTrue(submit(1, first("", token(2))).has("fieldErrors"));
            case "session-answer" -> request.getSession().setAttribute(key(FORM, request) + "_name", "Changed by processor");
            case "choices" -> request.getSession().setAttribute(key(FORM, request) + "-selectedValues-options", new String[] {"a", "b,c"});
        }
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "stale"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"session", "form", "domain", "token", "attempt"})
    void confirmationCannotBeBorrowed(String scope) throws Exception {
        submit(1, first("Dummy", token(1)));
        Map<String, Object> source = snapshot(request.getSession());
        String sourceKey = key(FORM, request);
        String targetForm = scope.equals("form") ? "f046_other" : FORM;
        if (scope.equals("domain")) domain = 2;
        MockHttpServletRequest other = newRequest(scope.equals("session") ? new MockHttpSession() : (MockHttpSession) request.getSession(), targetForm);
        if (scope.equals("token")) {
            other.removeHeader("X-CSRF-Token");
            other.addHeader("X-CSRF-Token", "other-token");
        }
        String targetKey = key(targetForm, other);
        // Simulate even a server-side accidental copy of the receipt and answers, never a client proof.
        for (var entry : source.entrySet()) if (entry.getKey().startsWith(sourceKey)) other.getSession().setAttribute(targetKey + entry.getKey().substring(sourceKey.length()), entry.getValue());
        if (scope.equals("attempt")) {
            MultistepFormsService.resetStepConfirmations(targetKey, other.getSession());
            source.forEach((k, v) -> { if (k.startsWith(sourceKey + "-confirmedStep-")) other.getSession().setAttribute(k, v); });
        }
        assertRejectedUnchanged(targetForm, 2, other, new JSONObject().put("note", "borrowed"));
    }

    @Test
    void returnAndReconfirmRequiresAllLaterStepsAgain() throws Exception {
        defineSteps(3);
        field(3, "last", "text", false);
        submit(1, first("Dummy A", token(1)));
        submit(2, new JSONObject().put("note", "old note"));
        submit(1, first("Dummy B", token(2)));
        assertRejectedUnchanged(FORM, 3, request, new JSONObject().put("last", "skip second"));
        submit(2, new JSONObject().put("note", "new note"));
        allowFinal = true;
        submit(3, new JSONObject().put("last", "done"));
        assertEquals(List.of(Map.of("name", "Dummy B", "note", "new note", "last", "done")), saved);
        assertEquals(2, captchaCalls.size());
    }

    @Test
    void returningPreservesHiddenDraftButClearsConfirmedAnswer() throws Exception {
        defineSteps(3);
        field(1, "invoice", "checkbox", false).setValue("yes");
        FormItemEntity company = field(2, "company", "text", true);
        condition(company, ConditionType.VISIBILITY, "invoice", "yes");
        field(3, "last", "text", false);
        submit(1, first("Dummy A", token(1)).put("invoice", "yes"));
        draft(2, new JSONObject().put("company", "Draft company").put("note", "Draft note"));
        submit(2, new JSONObject().put("company", "Old company").put("note", "Old note"));
        Object oldProof = request.getSession().getAttribute(key(FORM, request) + "-confirmedStep-2");
        submit(1, first("Dummy B", token(2))); // Omitted checkbox clears the deciding earlier answer.
        draft(2, new JSONObject().put("company", "Hidden draft").put("note", "Draft note"));
        Map<String, Object> before = snapshot(request.getSession());
        submit(2, new JSONObject().put("company", "must be cleared").put("note", "Updated"));
        Object newProof = request.getSession().getAttribute(key(FORM, request) + "-confirmedStep-2");
        assertNotNull(newProof);
        assertNotEquals(oldProof, newProof);
        Map<String, Object> expected = new TreeMap<>(before);
        expected.put(key(FORM, request) + "-confirmedStep-2", newProof);
        expected.put(key(FORM, request) + "_company", "");
        expected.put(key(FORM, request) + "_note", "Updated");
        JSONObject updatedDraft = new JSONObject().put("company", "Hidden draft").put("note", "Updated");
        assertTrue(updatedDraft.similar(new JSONObject((String) request.getSession().getAttribute(key(FORM, request) + "-draft-2"))));
        expected.put(key(FORM, request) + "-draft-2", request.getSession().getAttribute(key(FORM, request) + "-draft-2"));
        assertEquals(expected, snapshot(request.getSession()));

        allowFinal = true;
        submit(3, new JSONObject().put("last", "done"));
        expected.keySet().removeIf(k -> k.startsWith(key(FORM, request) + "-draft-") || k.startsWith(key(FORM, request) + "-confirmedStep-") || k.equals(key(FORM, request) + "-attempt"));
        expected.put(key(FORM, request) + "_last", "done");
        expected.put(key(FORM, request) + MultistepFormApp.PERMITTED, false);
        assertEquals(expected, snapshot(request.getSession()));
        assertEquals(List.of(Map.of("name", "Dummy B", "invoice", "", "company", "", "note", "Updated", "last", "done")), saved);
        assertEquals(List.of("counter", "custom", "save"), finalEffects);
    }

    /** A hidden edit replaces the old draft, but neither a condition nor the final save can read it. */
    @ParameterizedTest
    @ValueSource(strings = {"Draft-opraveny", "", "   ", "0", "  Žilina, 1 | ~  "})
    void hiddenEditReplacesOnlyTheDraft(String edit) throws Exception {
        defineSteps(3);
        FormItemEntity contact = field(2, "contact", "text", true);
        contact.setTrimValue(true);
        condition(contact, ConditionType.VISIBILITY, "note", "courier");
        condition(field(3, "phone", "text", false), ConditionType.REQUIREMENT, "contact", "").setOperator(OperatorType.NOT_EMPTY);
        submit(1, first("Dummy", token(1)));
        draft(2, new JSONObject().put("contact", "Draft-povodny"));
        JSONObject edits = new JSONObject().put("contact", edit).put("note", "courier").put("phone", "other step");
        setBody(request, new JSONObject().put("note", "pickup").put("draftValues", edits));
        var result = controller.saveForm(FORM, 2L, "en", request);
        assertEquals(3, new JSONObject(result.getBody()).getLong("step-id"));
        continueWithNewRequest();
        JSONObject updated = new JSONObject((String) request.getSession().getAttribute(key(FORM, request) + "-draft-2"));
        assertEquals(Map.of("contact", edit, "note", "pickup"), updated.toMap());
        assertEquals("", request.getSession().getAttribute(key(FORM, request) + "_contact"));
        assertEquals("Contact: ", MultistepFormsService.updateFormValues(FORM, request, new StringBuilder("Contact: !contact!")).toString());
        allowFinal = true;
        assertEquals(-1, submit(3, new JSONObject()).getLong("step-id"));
        assertEquals("", saved.get(0).get("contact"));
        assertNull(request.getSession().getAttribute(key(FORM, request) + "-draft-2"));
        FormsEntity form = new FormsEntity();
        Map<String, String> notification = ReflectionTestUtils.invokeMethod(new SaveFormService(null, null),
            "setFormDataBeforeSave", form, FORM, request, new SaveFormService.FormFiles(), settings);
        assertEquals("", notification.get("contact"));
        assertTrue(form.getData().contains("contact~|"));
    }

    /** First-step selections are drafts until resubmitted against the current list of choices. */
    @Test
    void hiddenChoiceWithoutPreviousDraftMustBeValidatedWhenShown() throws Exception {
        request = newRequest(new SerializingMockHttpSession(), FORM);
        FormItemEntity department = field(1, "department", "select", true);
        department.setValue("Purchase:N|Sales:P");
        condition(department, ConditionType.VISIBILITY, "name", "Company");
        JSONObject edits = new JSONObject().put("department", "N").put("captcha", "unused").put("name", "Company");
        submit(1, first("Person", token(1)).put("draftValues", edits));
        continueWithNewRequest();
        String prefix = key(FORM, request);
        assertEquals(Map.of("department", "N"), new JSONObject((String) request.getSession().getAttribute(prefix + "-draft-1")).toMap());
        assertEquals("", request.getSession().getAttribute(prefix + "_department"));
        department.setValue("Sales:P");
        assertTrue(submit(1, first("Company", token(2)).put("department", "N")).getJSONObject("fieldErrors").has("department"));
        assertRejectedUnchanged(FORM, 2, request, new JSONObject());
        submit(1, first("Company", token(3)).put("department", "P").put("draftValues", edits));
        assertEquals("P", new JSONObject((String) request.getSession().getAttribute(prefix + "-draft-1")).getString("department"));
        allowFinal = true;
        submit(2, new JSONObject());
        assertEquals("P", saved.get(0).get("department"));
    }

    @Test
    void getStepReturnsHiddenEditsSeparatelyAndIdentifiesFinalStep() throws Exception {
        uploads = Mockito.mock(XhrFileUploadService.class);
        condition(field(1, "contact", "text", true), ConditionType.VISIBILITY, "name", "Company");
        submit(1, first("Person", token(1)).put("draftValues", new JSONObject().put("contact", "Private")));
        continueWithNewRequest();
        JSONObject first = new JSONObject(controller.getFormStepHtml(FORM, 1L, "en", request).getBody());
        assertFalse(first.getBoolean("lastStep"));
        assertEquals("Private", first.getJSONObject("draftValues").getString("contact"));
        assertEquals("", first.getJSONObject("savedValues").getString("contact"));
        JSONObject last = new JSONObject(controller.getFormStepHtml(FORM, 2L, "en", request).getBody());
        assertTrue(last.getBoolean("lastStep"));
        assertTrue(last.getJSONObject("draftValues").isEmpty());
    }

    /** A draft never supplies a required answer, even if the request contains a matching field. */
    @Test
    void saveFormAcceptsHiddenEditsOnlyAfterValidation() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(controller).addFilters(new PublicRestErrorFilter()).build();
        condition(field(1, "comment", "wysiwyg", true), ConditionType.VISIBILITY, "name", "Company");
        JSONObject edits = new JSONObject().put("comment", "<p>Pending</p><script>alert(1)</script>");
        var save = MockMvcRequestBuilders.post("/rest/v1/multistep-form/save-form")
            .session((MockHttpSession) request.getSession()).cookie(request.getCookies())
            .header("X-CSRF-Token", "f046-token").param("form-name", FORM).param("step-id", "1")
            .param("language", "en").contentType("application/json");
        String draftKey = key(FORM, request) + "-draft-1";
        var invalid = mvc.perform(save.content(first("Company", token(1)).put("draftValues", edits).toString())).andReturn().getResponse();
        JSONObject error = new JSONObject(invalid.getContentAsString());
        assertEquals(200, invalid.getStatus());
        assertEquals("VALIDATION_FAILED", error.getString("code"));
        assertEquals(invalid.getHeader("X-Correlation-ID"), error.getString("correlationId"));
        assertTrue(error.getJSONObject("fieldErrors").has("comment"));
        assertNull(request.getSession().getAttribute(draftKey));
        assertRejectedUnchanged(FORM, 2, request, new JSONObject());
        var valid = mvc.perform(save.content(first("Person", token(2)).put("draftValues", edits).toString())).andReturn().getResponse();
        assertEquals(200, valid.getStatus());
        assertEquals(2, new JSONObject(valid.getContentAsString()).getLong("step-id"));
        assertEquals("<p>Pending</p>", new JSONObject((String) request.getSession().getAttribute(draftKey)).getString("comment"));
    }

    @Test
    void hiddenSelectionsAreReplacedAsExactArrays() throws Exception {
        field(1, "delivery", "radio", false).setValue("pickup");
        FormItemEntity courier = field(1, "delivery", "radio", false);
        courier.setValue("courier");
        condition(courier, ConditionType.VISIBILITY, "name", "Company");
        FormItemEntity packages = field(1, "packages", "checkboxgroup", false);
        packages.setValue("Combined:A,B|Zero:0");
        condition(packages, ConditionType.VISIBILITY, "name", "Company");
        JSONObject edits = new JSONObject().put("delivery", new JSONArray(List.of("courier")))
            .put("packages", new JSONArray(List.of("A,B", "0")));
        String prefix = key(FORM, request);
        submit(1, first("Person", token(1)).put("draftValues", edits));
        assertEquals(edits.toMap(), new JSONObject((String) request.getSession().getAttribute(prefix + "-draft-1")).toMap());
        assertEquals("", request.getSession().getAttribute(prefix + "_delivery"));
        assertEquals("", request.getSession().getAttribute(prefix + "_packages"));
        edits.put("packages", new JSONArray());
        submit(1, first("Person", token(2)).put("delivery", "pickup").put("draftValues", edits));
        assertEquals(Map.of("delivery", List.of("pickup"), "packages", List.of()),
            new JSONObject((String) request.getSession().getAttribute(prefix + "-draft-1")).toMap());
    }

    @Test
    void hiddenUploadRestoresOnlyAvailableFilesAndClearsMetadataOnRemoval() throws Exception {
        uploads = Mockito.mock(XhrFileUploadService.class);
        Mockito.when(uploads.getTempFilePath("file1")).thenReturn("/tmp/autotest-upload.txt");
        Mockito.when(uploads.getOriginalFileName("file1")).thenReturn("autotest.txt");
        condition(field(1, "upload", "multiupload", false), ConditionType.VISIBILITY, "name", "Company");
        JSONObject edits = new JSONObject().put("upload", "file1;expired");
        submit(1, first("Person", token(1)).put("draftValues", edits));
        assertEquals("", request.getSession().getAttribute(key(FORM, request) + "_upload"));
        try (var files = Mockito.mockConstruction(IwcmFile.class, (file, context) -> Mockito.when(file.exists()).thenReturn(true))) {
            var restored = service.getDraftStepData(FORM, 1L, request);
            assertEquals("file1", restored.first.getString("upload"));
            assertEquals("autotest.txt", restored.second.getJSONObject("upload").getJSONObject("file1").getString("name"));
        }
        submit(1, first("Person", token(2)).put("draftValues", edits.put("upload", "")));
        assertTrue(service.getDraftStepData(FORM, 1L, request).second.getJSONObject("upload").isEmpty());
    }

    @Test
    void singleStepStillValidatesAndSavesOnce() throws Exception {
        defineSteps(1);
        fields.removeIf(f -> f.getStepId() == 2);
        allowFinal = true;
        assertEquals(-1, submit(1, first("Only step", token(1))).getLong("step-id"));
        assertEquals(List.of(Map.of("name", "Only step")), saved);
        assertEquals(List.of("counter", "custom", "save"), finalEffects);
    }

    @Test
    void distinguishesMissingAndRejectedChoicesBehindTheSameCustomMessage() throws Exception {
        FormItemEntity field = field(1, "country", "autocomplete", true);
        field.setValue("Slovensko:SK|Česko:CZ");
        field.setCustomError("Choose a country.");
        for (String value : List.of("", "Slovensko")) {
            setBody(request, new JSONObject().put("country", value));
            JSONObject blur = new JSONObject();
            service.validateField(FORM, 1L, "country", request, blur);
            JSONObject response = submit(1, first("Visitor", token(value.length() + 1)).put("country", value));
            assertEquals(Map.of("country", "Choose a country."), response.getJSONObject("fieldErrors").toMap());
            assertEquals(response.getJSONObject("fieldErrorDetails").toMap(), blur.getJSONObject("fieldErrorDetails").toMap());
            assertEquals(value.isEmpty() ? "required" : "invalidOption",
                response.getJSONObject("fieldErrorDetails").getJSONObject("country").getString("type"));
        }
    }

    @Test
    void processorReplacementIsNotARequiredErrorEvenWithACustomMessage() throws Exception {
        fields.get(0).setCustomError("Check your name.");
        JSONObject missing = submit(1, first("", token(1)));
        assertEquals("required", missing.getJSONObject("fieldErrorDetails").getJSONObject("name").getString("type"));
        validationError = true;
        JSONObject replaced = submit(1, first("", token(2)));
        assertEquals("Check your name.", replaced.getJSONObject("fieldErrors").getString("name"));
        assertFalse(replaced.has("fieldErrorDetails"));
    }

    /** An old blank option cannot satisfy a requirement or authorize an arbitrary replacement. */
    @ParameterizedTest
    @ValueSource(strings = {"checkbox", "radio"})
    void legacyBlankChoiceStillRequiresAConfiguredValue(String type) throws Exception {
        field(2, "choice", type, true).setValue("");
        submit(1, first("Dummy", token(1)));
        JSONObject answers = new JSONObject().put("choice", "");
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").getString("choice").contains("checkform.title.required"));
        assertEquals("components.multistep_form.invalid_option",
            submit(2, answers.put("choice", "other")).getJSONObject("fieldErrors").getString("choice"));
        assertTrue(finalEffects.isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"suhlasPodmienky, true", "checkbox, yes", "customConsent, A&B", "defaultConsent, on", "settingsConsent, A&B-${value}-yes"})
    void singleCheckboxRequiresItsExactRenderedValue(String type, String expected) throws Exception {
        settings.setFieldA("A&amp;B-${value}");
        field(2, "consent", type, true).setValue("yes");
        submit(1, first("Dummy", token(1)));
        JSONObject answers = new JSONObject();
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").getString("consent").contains("checkform.title.required"));
        assertTrue(submit(2, answers.put("consent", "")).getJSONObject("fieldErrors").getString("consent").contains("checkform.title.required"));
        for (Object invalid : List.of("false", "unknown", expected + "~", "|" + expected, true, JSONObject.NULL,
                new JSONArray(List.of(expected, expected)))) {
            assertEquals("components.multistep_form.invalid_option",
                submit(2, answers.put("consent", invalid)).getJSONObject("fieldErrors").getString("consent"));
        }
        assertNull(request.getSession().getAttribute(key(FORM, request) + "_consent"));
        assertTrue(finalEffects.isEmpty());

        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("consent", expected)).getLong("step-id"));
        assertEquals(expected, saved.get(0).get("consent"));
    }

    @Test
    void optionalConsentRejectsUnknownValuesButAllowsNoSelection() throws Exception {
        field(2, "consent", "suhlasPodmienky", false);
        submit(1, first("Dummy", token(1)));
        setBody(request, new JSONObject().put("consent", "false"));
        var result = controller.saveForm(FORM, 2L, "en", request);
        JSONObject response = new JSONObject(result.getBody());
        assertEquals("VALIDATION_FAILED", response.getString("code"));
        assertEquals("components.multistep_form.invalid_option", response.getJSONObject("fieldErrors").getString("consent"));
        assertTrue(finalEffects.isEmpty());
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("", saved.get(0).get("consent"));
    }

    @Test
    void confirmedCheckboxPreservesItsExactValueAndIsRecheckedBeforeSave() throws Exception {
        FormItemEntity consent = field(1, "consent", "checkbox", true);
        consent.setTrimValue(true);
        consent.setValue(" A&amp;B~C|D ");
        String value = " A&B~C|D ";
        assertEquals(2, submit(1, first("Dummy", token(1)).put("consent", value)).getLong("step-id"));
        assertArrayEquals(new String[] {value}, MultistepFormsService.getSavedSelectedValues(FORM, "consent", request));
        consent.setValue("updated");
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("consent"));
        assertTrue(finalEffects.isEmpty());
        assertEquals(2, submit(1, first("Dummy", token(2)).put("consent", "updated")).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("updated", saved.get(0).get("consent"));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void checkboxValuesMatchTheRenderedFormInstance(int counter) throws Exception {
        request.getSession().setAttribute(key(FORM, request) + MultistepFormApp.COUNTER, counter);
        countryCheckboxTemplate = """
            <input type="checkbox" name="${id}" value="${itemId}">
            <input type="checkbox" name="${id}" value="${id}-${stepId}-${valueSanitized}-${settings.fieldA}">
            <input type="checkbox" name="other" value="foreign">
            """;
        FormItemEntity field = field(2, "code", "countryCheckboxes", true);
        field.setValue("Some value");
        settings.setFieldA("A&amp;B-${itemId}");
        JSONObject firstStep = new JSONObject().put("name", "Visitor").put("wjcaptcha", token(1));
        assertEquals(2, submit(1, firstStep).getLong("step-id"));

        String html = new FormHtmlHandler(FORM, counter, request).getFormStepHtml(2L, request);
        String domId = "f" + counter + "-code";
        List<String> rendered = Jsoup.parseBodyFragment(html).select("input[name=" + domId + "]").eachAttr("value");
        assertEquals(List.of(field.getId().toString(), domId + "-2-some-value-A&B-${itemId}"), rendered);
        for (String invalid : List.of("${itemId}", "foreign", "f9-code-2-some-value-A&B-${itemId}")) {
            JSONObject errors = submit(2, new JSONObject().put("code", invalid)).getJSONObject("fieldErrors");
            assertEquals("components.multistep_form.invalid_option", errors.getString("code"));
        }
        assertTrue(finalEffects.isEmpty());
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject().put("code", new JSONArray(rendered))).getLong("step-id"));
        assertEquals(String.join(",", rendered), saved.get(0).get("code"));
    }

    @Test
    void staticSelectUsesFieldPlaceholdersOnBlurAndAtFinalSave() throws Exception {
        countrySelectTemplate = "<select name='${id}'><option value='${stepId}-${labelSanitized}-${placeholder}'>Choice</option></select>";
        FormItemEntity country = field(1, "country", "countrySelect", true);
        country.setLabel("<b>Region</b>");
        country.setPlaceholder("North");
        String html = new FormHtmlHandler(FORM, 1, request).getFormStepHtml(1L, request);
        String rendered = Jsoup.parseBodyFragment(html).selectFirst("select option").val();
        assertEquals("1-Region-North", rendered);
        setBody(request, new JSONObject().put("country", rendered));
        assertTrue(service.validateField(FORM, 1L, "country", request).isEmpty());
        assertEquals(2, submit(1, first("Visitor", token(1)).put("country", rendered)).getLong("step-id"));

        country.setPlaceholder("South");
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("country"));
        assertTrue(finalEffects.isEmpty());
    }

    @Test
    void staticCheckboxesValidateEachChoiceAndRecheckConfirmedSelections() throws Exception {
        field(1, "country", "countryCheckboxes", true);
        for (Object invalid : List.of("unknown", new JSONArray(List.of("SK", "unknown")),
                new JSONArray(List.of("SK", "SK")), new JSONArray(List.of("CZ", true)))) {
            JSONObject answers = first("Visitor", token(captchaCalls.size() + 1)).put("country", invalid);
            assertEquals("components.multistep_form.invalid_option", submit(1, answers).getJSONObject("fieldErrors").getString("country"));
        }
        assertNull(request.getSession().getAttribute(key(FORM, request) + "_country"));

        JSONObject valid = first("Visitor", token(5)).put("country", new JSONArray(List.of("SK", "CZ")));
        assertEquals(2, submit(1, valid).getLong("step-id"));
        assertArrayEquals(new String[] { "SK", "CZ" }, MultistepFormsService.getSavedSelectedValues(FORM, "country", request));
        countryCheckboxTemplate = countryCheckboxTemplate.replace("CZ", "AT");
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("country"));
        assertTrue(finalEffects.isEmpty());

        assertEquals(2, submit(1, first("Visitor", token(6)).put("country", "SK")).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("SK", saved.get(0).get("country"));
    }

    @Test
    void staticRadiosAcceptOneEnabledChoiceAndRecheckItBeforeSave() throws Exception {
        field(1, "country", "countryRadios", true);
        for (Object invalid : List.of("unknown", "AT", "DE", new JSONArray(List.of("SK", "CZ")))) {
            JSONObject answers = first("Visitor", token(captchaCalls.size() + 1)).put("country", invalid);
            assertEquals("components.multistep_form.invalid_option", submit(1, answers).getJSONObject("fieldErrors").getString("country"));
        }
        assertNull(request.getSession().getAttribute(key(FORM, request) + "_country"));

        JSONObject valid = first("Visitor", token(captchaCalls.size() + 1)).put("country", new JSONArray(List.of("CZ")));
        assertEquals(2, submit(1, valid).getLong("step-id"));
        assertArrayEquals(new String[] { "CZ" }, MultistepFormsService.getSavedSelectedValues(FORM, "country", request));
        countryRadioTemplate = countryRadioTemplate.replace("CZ", "PL");
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("country"));
        assertTrue(finalEffects.isEmpty());

        JSONObject corrected = first("Visitor", token(captchaCalls.size() + 1)).put("country", "SK");
        assertEquals(2, submit(1, corrected).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("SK", saved.get(0).get("country"));
    }

    @Test
    void staticCheckboxesUseOnlyEnabledControlsOfThisFieldAndPreserveExactValues() throws Exception {
        countryCheckboxTemplate = """
            <input type="radio" name="other" value="foreignRadio">
            <input type="checkbox" name="other" value="foreign">
            <input type="checkbox" name="${id}" disabled value="disabled">
            <input type="checkbox" name="${id}" value=" A&amp;B~C|D ">
            <input type="checkbox" name="${id}">
            <input type="checkbox" name="${id}">
            """;
        field(2, "country", "countryCheckboxes", true).setTrimValue(true);
        submit(1, first("Visitor", token(1)));
        assertFalse(service.getTrimFieldIds(FORM, 2L, request).contains("country"));
        for (Object invalid : List.of("foreignRadio", "foreign", "disabled", " A&B~C|D", new JSONArray(List.of("on", "on", "on")))) {
            JSONObject response = submit(2, new JSONObject().put("country", invalid));
            assertEquals("components.multistep_form.invalid_option", response.getJSONObject("fieldErrors").getString("country"));
        }
        assertTrue(finalEffects.isEmpty());
        allowFinal = true;
        JSONArray selected = new JSONArray(List.of("on", " A&B~C|D ", "on"));
        assertEquals(-1, submit(2, new JSONObject().put("country", selected)).getLong("step-id"));
        assertEquals("on, A&B~C|D ,on", saved.get(0).get("country"));
    }

    @Test
    void checkboxGroupRejectsTheWholeSelectionAndAllowsCorrection() throws Exception {
        field(2, "regions", "checkboxgroup", false).setValue("West:EU, West|East:EU, East");
        submit(1, first("Dummy", token(1)));
        JSONObject answers = new JSONObject().put("regions", new JSONArray(List.of("EU, West", "unknown")));
        setBody(request, answers);
        var result = controller.saveForm(FORM, 2L, "en", request);
        JSONObject response = new JSONObject(result.getBody());
        assertEquals(200, result.getStatusCode().value());
        assertEquals("VALIDATION_FAILED", response.getString("code"));
        assertEquals("components.multistep_form.invalid_option", response.getJSONObject("fieldErrors").getString("regions"));
        assertNull(request.getSession().getAttribute(key(FORM, request) + "_regions"));
        assertTrue(finalEffects.isEmpty());

        allowFinal = true;
        answers.put("regions", new JSONArray(List.of("EU, West", "EU, East")));
        assertEquals(-1, submit(2, answers).getLong("step-id"));
        assertEquals("EU, West,EU, East", saved.get(0).get("regions"));
    }

    @Test
    void repeatedCheckboxCannotBypassTheRequiredPhoneNumber() throws Exception {
        field(2, "channels", "checkboxgroup", true).setValue("Telefón:tel|E-mail:email");
        condition(field(2, "phone", "text", false), ConditionType.REQUIREMENT, "channels", "tel");
        submit(1, first("Visitor", token(1)));

        JSONObject answers = new JSONObject().put("channels", new JSONArray(List.of("tel", "tel")));
        assertEquals("components.multistep_form.invalid_option", submit(2, answers).getJSONObject("fieldErrors").getString("channels"));
        assertNull(request.getSession().getAttribute(key(FORM, request) + "_channels"));
        answers.put("channels", "tel");
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").has("phone"));
        assertTrue(finalEffects.isEmpty());

        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("phone", "123456789")).getLong("step-id"));
        assertEquals("tel", saved.get(0).get("channels"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"checkboxgroup", "multiSelect", "countrySelect"})
    void repeatedValuesAreLimitedToTheNumberOfMatchingOptions(String type) throws Exception {
        countrySelectTemplate = """
            <select multiple name="${id}">
                <option value="tel">Kontaktovať ráno</option>
                <option value="tel">Kontaktovať večer</option>
                <option value="email">E-mail</option>
            </select>
            """;
        FormItemEntity channels = field(1, "channels", type, true);
        if (!"countrySelect".equals(type)) channels.setValue("Kontaktovať ráno:tel|Kontaktovať večer:tel|E-mail:email");
        JSONObject invalid = first("Visitor", token(1)).put("channels", new JSONArray(List.of("tel", "tel", "tel")));
        assertEquals("components.multistep_form.invalid_option", submit(1, invalid).getJSONObject("fieldErrors").getString("channels"));

        JSONObject valid = first("Visitor", token(2)).put("channels", new JSONArray(List.of("tel", "tel")));
        assertEquals(2, submit(1, valid).getLong("step-id"));
        assertArrayEquals(new String[] { "tel", "tel" }, MultistepFormsService.getSavedSelectedValues(FORM, "channels", request));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("tel,tel", saved.get(0).get("channels"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"select", "radiogroup", "checkboxgroup", "autocomplete"})
    void manualColonsOnlyAllowCompleteValues(String type) throws Exception {
        field(1, "time", type, false).setValue(":|Ráno 09&#58;30:AM|Popoludnie:14&#58;00");
        condition(field(2, "details", "text", true), ConditionType.VISIBILITY, "time", "14:00");
        int attempt = 0;
        for (String invalid : List.of("30:AM", "30", "14", "14&#58;00", "Ráno 09:30")) {
            JSONObject answers = first("Visitor", token(++attempt)).put("time", invalid);
            assertEquals("components.multistep_form.invalid_option", submit(1, answers).getJSONObject("fieldErrors").getString("time"));
        }
        for (String valid : List.of("AM", "14:00")) {
            assertEquals(2, submit(1, first("Visitor", token(++attempt)).put("time", valid)).getLong("step-id"));
            continueWithNewRequest();
            assertEquals(valid, request.getSession().getAttribute(key(FORM, request) + "_time"));
        }
        assertTrue(submit(2, new JSONObject()).getJSONObject("fieldErrors").has("details"));
        assertTrue(saved.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"select", "radiogroup", "checkboxgroup", "autocomplete"})
    void manualPipesOnlyAllowCompleteValues(String type) throws Exception {
        field(1, "city", type, false).setValue("BA &#124; Centrum:BA1|Košice:KE&#124;2");
        int attempt = 0;
        for (String invalid : List.of("BA", "Centrum", "KE", "2", "KE&#124;2")) {
            JSONObject answers = first("Visitor", token(++attempt)).put("city", invalid);
            assertEquals("components.multistep_form.invalid_option", submit(1, answers).getJSONObject("fieldErrors").getString("city"));
        }
        for (String valid : List.of("BA1", "KE|2")) {
            assertEquals(2, submit(1, first("Visitor", token(++attempt)).put("city", valid)).getLong("step-id"));
            continueWithNewRequest();
            assertEquals(valid, request.getSession().getAttribute(key(FORM, request) + "_city"));
        }
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("KE|2", saved.get(0).get("city"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"VISIBILITY", "REQUIREMENT"})
    void autocompleteAndConditionsUseTheSameDecodedOption(ConditionType type) throws Exception {
        FormItemEntity city = field(1, "city", "autocomplete", false);
        city.setFormName(FORM);
        city.setDomainId(domain);
        city.setValue("BA &#124; Centrum:BA1|Košice &#124; mesto:KE&#124;2");
        var matches = service.getAutocompleteOptions(FORM, 1L, city.getId(), "KE|2", request);
        assertEquals(1, matches.size());
        assertEquals("Košice | mesto", matches.get(0).getLabel());
        assertEquals("KE|2", matches.get(0).getValue());
        var choices = MultistepFormsService.prepareConditionValueOptions(List.of(city), Prop.getInstance(request)).get("city");
        assertEquals(2, choices.size());
        assertEquals(matches.get(0).getLabel(), choices.get(1).getLabel());
        assertEquals(matches.get(0).getValue(), choices.get(1).getValue());

        condition(field(2, "district", "text", type == ConditionType.VISIBILITY), type, "city", choices.get(1).getValue());
        assertEquals(2, submit(1, first("Visitor", token(1)).put("city", "KE|2")).getLong("step-id"));
        assertTrue(submit(2, new JSONObject()).getJSONObject("fieldErrors").has("district"));
        assertTrue(saved.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"radiogroup", "select", "autocomplete"})
    void singleChoiceRequiresOneExactConfiguredValue(String type) throws Exception {
        field(2, "country", type, true).setValue("Slovensko:SK|Česko:CZ");
        submit(1, first("Dummy", token(1)));
        JSONObject answers = new JSONObject();
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").getString("country").contains("checkform.title.required"));
        for (Object invalid : List.of("Slovensko", "sk", "S~K", new JSONArray(List.of("SK", "CZ")), new JSONArray(List.of(1)))) {
            assertEquals("components.multistep_form.invalid_option",
                submit(2, answers.put("country", invalid)).getJSONObject("fieldErrors").getString("country"));
        }
        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("country", "SK")).getLong("step-id"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"select", "multiSelect", "checkboxgroup", "radiogroup", "checkbox", "radio"})
    void choiceFieldsRequireTheRenderedValue(String type) throws Exception {
        Prop prop = Prop.getInstance(request);
        boolean single = "checkbox".equals(type) || "radio".equals(type);
        String key = (single ? "components.formsimple.input." : "components.formsimple.iterable.") + type;
        String template = prop.getText(key).replace("${value}", "r-${value}");
        Mockito.when(prop.getText(key)).thenReturn(template);
        field(1, "country", type, true).setValue(single ? "SK" : "Slovensko:SK|Česko:CZ");
        String html = new FormHtmlHandler(FORM, 1, request).getFormStepHtml(1L, request);
        String rendered = Jsoup.parseBodyFragment(html).selectFirst("input[type=checkbox], input[type=radio], option").val();
        assertEquals("r-SK", rendered);

        JSONObject invalid = submit(1, first("Visitor", token(1)).put("country", "SK"));
        assertEquals("components.multistep_form.invalid_option", invalid.getJSONObject("fieldErrors").getString("country"));
        assertEquals(2, submit(1, first("Visitor", token(2)).put("country", rendered)).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals(rendered, saved.get(0).get("country"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"checkbox", "radio", "select", "multiSelect", "checkboxgroup", "radiogroup"})
    void disabledFieldsetAllowsOnlyControlsInItsFirstLegend(String type) throws Exception {
        Prop prop = Prop.getInstance(request);
        String key = "components.formsimple.input." + type;
        String template = prop.getText(key);
        field(1, "country", type, true).setValue("SK");
        Mockito.when(prop.getText(key)).thenReturn("<fieldset disabled><legend>First</legend><legend>" + template + "</legend></fieldset>");
        JSONObject invalid = submit(1, first("Visitor", token(1)).put("country", "SK"));
        assertEquals("components.multistep_form.invalid_option", invalid.getJSONObject("fieldErrors").getString("country"));

        Mockito.when(prop.getText(key)).thenReturn("<fieldset disabled><legend>" + template + "</legend></fieldset>");
        assertEquals(2, submit(1, first("Visitor", token(2)).put("country", "SK")).getLong("step-id"));
    }

    @ParameterizedTest
    @CsvSource({"SK, false", "Other, true"})
    void iterableSelectRespectsDisabledGroupsAndStaticOptions(String value, boolean valid) throws Exception {
        Mockito.when(Prop.getInstance(request).getText("components.formsimple.input.select")).thenReturn(
            "<select name='${id}'><optgroup disabled>${iterable}</optgroup><option value='Other'>Other</option></select>");
        field(1, "country", "select", true).setValue("Slovensko:SK|Česko:CZ");

        JSONObject result = submit(1, first("Visitor", token(1)).put("country", value));
        if (valid) assertEquals(2, result.getLong("step-id"));
        else assertEquals("components.multistep_form.invalid_option", result.getJSONObject("fieldErrors").getString("country"));
    }

    @Test
    void staticSelectUsesEnabledTemplateOptionsAndRechecksThemOnFinalSave() throws Exception {
        field(1, "country", "countrySelect", true).setTrimValue(true);
        assertTrue(submit(1, first("Visitor", token(1))).getJSONObject("fieldErrors").has("country"));
        for (Object invalid : List.of("unknown", "Slovensko", "AT", "DE", new JSONArray(List.of("Česká republika", " SK~A&B|C ")))) {
            JSONObject answers = first("Visitor", token(captchaCalls.size() + 1)).put("country", invalid);
            assertEquals("components.multistep_form.invalid_option", submit(1, answers).getJSONObject("fieldErrors").getString("country"));
        }

        String value = " SK~A&B|C ";
        assertEquals(2, submit(1, first("Visitor", token(captchaCalls.size() + 1)).put("country", value)).getLong("step-id"));
        assertEquals(value, request.getSession().getAttribute(key(FORM, request) + "_country"));
        countrySelectTemplate = "<select name='${id}'><option> Česká   republika </option></select>";
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("country"));
        assertTrue(finalEffects.isEmpty());

        assertEquals(2, submit(1, first("Visitor", token(captchaCalls.size() + 1)).put("country", "Česká republika")).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("Česká republika", saved.get(0).get("country"));
    }

    @Test
    void removingTheLastStaticOptionRequiresClearingTheEarlierSelection() throws Exception {
        countrySelectTemplate = "<select name='${id}'><option value='SK'>Slovensko</option></select>";
        field(1, "country", "countrySelect", false);
        assertEquals(2, submit(1, first("Visitor", token(1)).put("country", "SK")).getLong("step-id"));

        countrySelectTemplate = "<select name='${id}'></select>";
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("country"));
        assertTrue(finalEffects.isEmpty());

        assertEquals(2, submit(1, first("Visitor", token(2)).put("country", "")).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("", saved.get(0).get("country"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<option value='${settings.fieldA}'>Default region</option>", "<option>${settings.fieldA}</option>"})
    void customSelectValidatesRenderedSettingsOnBlurAndAtEachSave(String option) throws Exception {
        countrySelectTemplate = "<select name='${id}'>" + option + "</select>";
        field(1, "country", "countrySelect", true);
        settings.setFieldA("SK");

        setBody(request, new JSONObject().put("country", "SK"));
        assertTrue(service.validateField(FORM, 1L, "country", request).isEmpty());
        for (String invalid : List.of("CZ", "${settings.fieldA}")) {
            JSONObject answers = first("Visitor", token(captchaCalls.size() + 1)).put("country", invalid);
            assertEquals("components.multistep_form.invalid_option", submit(1, answers).getJSONObject("fieldErrors").getString("country"));
        }

        assertEquals(2, submit(1, first("Visitor", token(3)).put("country", "SK")).getLong("step-id"));
        settings.setFieldA("CZ");
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("country"));
        assertTrue(finalEffects.isEmpty());

        assertEquals(2, submit(1, first("Visitor", token(4)).put("country", "CZ")).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("CZ", saved.get(0).get("country"));
    }

    @ParameterizedTest
    @CsvSource({"countrySelect, false", "countrySelect, true", "multiSelect, false", "multiSelect, true"})
    void multipleSelectKeepsIndividualValuesForFinalValidation(String type, boolean serialized) throws Exception {
        if (serialized) request = newRequest(new SerializingMockHttpSession(), FORM);
        countrySelectTemplate = "<select multiple name='${id}'><option value='a,b'>First</option><option>Second</option></select>";
        FormItemEntity choices = field(1, "choices", type, true);
        if ("multiSelect".equals(type)) choices.setValue("First:a,b|Second:Second");
        JSONObject invalid = first("Visitor", token(1)).put("choices", new JSONArray(List.of("a,b", "unknown")));
        assertEquals("components.multistep_form.invalid_option", submit(1, invalid).getJSONObject("fieldErrors").getString("choices"));
        JSONArray selected = new JSONArray(List.of("a,b", "Second"));
        assertEquals(2, submit(1, first("Visitor", token(2)).put("choices", selected)).getLong("step-id"));

        continueWithNewRequest();
        assertArrayEquals(new String[] { "a,b", "Second" }, MultistepFormsService.getSavedSelectedValues(FORM, "choices", request));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("a,b,Second", saved.get(0).get("choices"));
    }

    @Test
    void autocompleteUsesItsCustomErrorOnBlurAndAcceptsAnEmptyOptionalAnswer() throws Exception {
        FormItemEntity field = field(2, "country", "autocomplete", false);
        field.setValue("Slovensko:SK|Česko:CZ");
        field.setCustomError("Choose a country.");
        submit(1, first("Dummy", token(1)));
        JSONObject answers = new JSONObject().put("country", "Slovensko");
        setBody(request, answers);
        assertEquals(Map.of("country", "Choose a country."), service.validateField(FORM, 2L, "country", request));
        assertEquals("Choose a country.", submit(2, answers).getJSONObject("fieldErrors").getString("country"));
        setBody(request, answers.put("country", "CZ"));
        assertTrue(service.validateField(FORM, 2L, "country", request).isEmpty());
        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("country", "")).getLong("step-id"));
    }

    @Test
    void hiddenChoiceIsClearedWithoutRejectingTheStep() throws Exception {
        FormItemEntity field = field(2, "country", "select", true);
        field.setValue("Slovensko:SK|Česko:CZ");
        condition(field, ConditionType.VISIBILITY, "name", "Other");
        submit(1, first("Dummy", token(1)));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject().put("country", "unknown")).getLong("step-id"));
        assertEquals("", saved.get(0).get("country"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void hiddenCheckboxCannotEnableAnIndividualRadio(boolean checkboxFirst) throws Exception {
        field(2, "customer", "select", true).setValue("Firma:company|Osoba:person");
        FormItemEntity contract = field(2, "contract", "checkbox", false);
        contract.setValue("yes");
        condition(contract, ConditionType.VISIBILITY, "customer", "company");
        field(2, "payment", "radio", true).setValue("card");
        FormItemEntity invoice = field(2, "payment", "radio", true);
        invoice.setValue("invoice");
        condition(invoice, ConditionType.VISIBILITY, "contract", "yes");
        if (!checkboxFirst) Collections.swap(fields, fields.indexOf(contract), fields.indexOf(invoice));

        submit(1, first("Visitor", token(1)));
        JSONObject answers = new JSONObject().put("customer", "person").put("contract", "yes").put("payment", "invoice");
        assertEquals("components.multistep_form.invalid_option", submit(2, answers).getJSONObject("fieldErrors").getString("payment"));
        assertTrue(finalEffects.isEmpty());

        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("customer", "company")).getLong("step-id"));
        assertEquals("yes", saved.get(0).get("contract"));
        assertEquals("invoice", saved.get(0).get("payment"));
    }

    @Test
    void chainedHiddenAnswersAreEmptyForVisibilityAndRequirements() throws Exception {
        FormItemEntity contract = field(2, "contract", "checkbox", false);
        contract.setValue("yes");
        condition(contract, ConditionType.VISIBILITY, "name", "Company");
        condition(field(2, "reference", "text", false), ConditionType.VISIBILITY, "contract", "yes");
        condition(field(2, "address", "text", false), ConditionType.REQUIREMENT, "reference", "").setOperator(OperatorType.EMPTY);
        submit(1, first("Visitor", token(1)));

        JSONObject answers = new JSONObject().put("contract", "yes").put("reference", "123");
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").has("address"));
        assertTrue(finalEffects.isEmpty());
        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("address", "Bratislava")).getLong("step-id"));
        assertEquals("", saved.get(0).get("contract"));
        assertEquals("", saved.get(0).get("reference"));
        assertEquals("Bratislava", saved.get(0).get("address"));
    }

    @Test
    void mutuallyExclusiveFieldsCannotKeepRestoringEachOther() throws Exception {
        condition(field(2, "phone", "text", true), ConditionType.VISIBILITY, "email", "").setOperator(OperatorType.EMPTY);
        condition(field(2, "email", "text", true), ConditionType.VISIBILITY, "phone", "").setOperator(OperatorType.EMPTY);
        submit(1, first("Visitor", token(1)));

        JSONObject answers = new JSONObject().put("phone", "123456789").put("email", "visitor@example.com");
        assertEquals(Set.of("phone", "email"), submit(2, answers).getJSONObject("fieldErrors").keySet());
        assertTrue(finalEffects.isEmpty());

        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("email", "")).getLong("step-id"));
        assertEquals("123456789", saved.get(0).get("phone"));
        assertEquals("", saved.get(0).get("email"));
    }

    @Test
    void processorAdjustedSelectionMustStillBeAllowed() throws Exception {
        field(2, "country", "select", true).setValue("Slovensko:SK|Česko:CZ");
        submit(1, first("Dummy", token(1)));
        JSONObject answers = new JSONObject().put("country", "SK");
        processedCountry = "Slovensko";
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").has("country"));
        assertTrue(finalEffects.isEmpty());
        processedCountry = "CZ";
        allowFinal = true;
        assertEquals(-1, submit(2, answers).getLong("step-id"));
        assertEquals("CZ", saved.get(0).get("country"));
    }

    @Test
    void processorChangeCanMakeAnotherFieldRequired() throws Exception {
        field(2, "country", "select", true).setValue("Slovensko:SK|Česko:CZ");
        condition(field(2, "district", "text", false), ConditionType.REQUIREMENT, "country", "SK");
        submit(1, first("Dummy", token(1)));
        processedCountry = "SK";

        JSONObject answers = new JSONObject().put("country", "CZ");
        JSONObject errors = submit(2, answers).getJSONObject("fieldErrors");
        assertTrue(errors.getString("district").contains("checkform.title.required"));
        assertTrue(finalEffects.isEmpty());

        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("district", "Trnava")).getLong("step-id"));
        assertEquals("SK", saved.get(0).get("country"));
        assertEquals("Trnava", saved.get(0).get("district"));
    }

    @Test
    void processorChangeCanHideTheSelectedRadioOption() throws Exception {
        field(2, "country", "select", true).setValue("Slovensko:SK|Česko:CZ");
        field(2, "delivery", "radio", true).setValue("home");
        FormItemEntity pickup = field(2, "delivery", "radio", true);
        pickup.setValue("prague");
        condition(pickup, ConditionType.VISIBILITY, "country", "CZ");
        submit(1, first("Dummy", token(1)));
        processedCountry = "SK";

        JSONObject answers = new JSONObject().put("country", "CZ").put("delivery", "prague");
        JSONObject errors = submit(2, answers).getJSONObject("fieldErrors");
        assertEquals("components.multistep_form.invalid_option", errors.getString("delivery"));
        assertTrue(finalEffects.isEmpty());

        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("delivery", "home")).getLong("step-id"));
        assertEquals("home", saved.get(0).get("delivery"));
    }

    @Test
    void processorCannotClearRequiredSelection() throws Exception {
        field(1, "country", "select", true).setValue("Slovensko:SK|Česko:CZ");
        processedCountry = "";

        JSONObject errors = submit(1, first("Dummy", token(1)).put("country", "CZ")).getJSONObject("fieldErrors");
        assertTrue(errors.getString("country").contains("checkform.title.required"));
        assertNull(request.getSession().getAttribute(key(FORM, request) + "_country"));
        assertEquals(List.of(token(1)), captchaCalls);
        assertEquals(List.of("validate:1", "interceptor:1"), stepHooks);
    }

    @Test
    void individualRadiosUseTheVisibleGroupAndCurrentTemplateSettings() throws Exception {
        Mockito.when(Prop.getInstance(request).getText("components.formsimple.input.radio")).thenReturn("""
            <input type="radio" name="other" value="foreign">
            <input type="radio" name="${id}" value="${settings.fieldA}-${value}">
            <input type="radio" name="${id}" value="disabled" disabled>
            """);
        settings.setFieldA("r");
        field(1, "delivery", "radio", true).setValue("office");
        FormItemEntity hidden = field(1, "delivery", "radio", true);
        hidden.setValue("warehouse");
        condition(hidden, ConditionType.VISIBILITY, "name", "Staff");
        field(1, "delivery", "radio", true).setValue("home");

        setBody(request, new JSONObject().put("delivery", "r-home"));
        assertTrue(service.validateField(FORM, 1L, "delivery", request).isEmpty());
        for (Object invalid : List.of("home", "foreign", "disabled", "r-warehouse", new JSONArray(List.of("r-office", "r-home")))) {
            JSONObject answers = first("Visitor", token(captchaCalls.size() + 1)).put("delivery", invalid);
            assertEquals("components.multistep_form.invalid_option", submit(1, answers).getJSONObject("fieldErrors").getString("delivery"));
        }
        JSONObject valid = first("Visitor", token(captchaCalls.size() + 1)).put("delivery", "r-home");
        assertEquals(2, submit(1, valid).getLong("step-id"));
        settings.setFieldA("new");
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("delivery"));
        assertTrue(finalEffects.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<input type='radio' name='${id}' value='r-${value}'>",
        "<input type='radio' name='${id}' value='${value}' disabled>",
        "<input type='radio' name='other' value='${value}'>",
        "<input type='radio' name='${id}'>"
    })
    void changedRadioTemplateInvalidatesAnEarlierSelection(String template) throws Exception {
        field(1, "delivery", "radio", true).setValue("home");
        assertEquals(2, submit(1, first("Visitor", token(1)).put("delivery", "home")).getLong("step-id"));
        Mockito.when(Prop.getInstance(request).getText("components.formsimple.input.radio")).thenReturn(template);

        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("delivery"));
        assertTrue(finalEffects.isEmpty());
    }

    @Test
    void individualRadioWithoutValueUsesTheBrowserDefault() throws Exception {
        Mockito.when(Prop.getInstance(request).getText("components.formsimple.input.radio"))
            .thenReturn("<input type='radio' name='${id}'>");
        field(1, "delivery", "radio", true).setValue("home");
        assertEquals(2, submit(1, first("Visitor", token(1)).put("delivery", "on")).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("on", saved.get(0).get("delivery"));
    }

    @Test
    void radioRequirementsKeepTheirOptionIndexIncludingRowsWithoutConditions() {
        field(1, "delivery", "radio", true).setValue("office");
        FormItemEntity home = field(1, "delivery", "radio", true);
        home.setValue("home");
        condition(home, ConditionType.REQUIREMENT, "name", "Visitor");
        FormItemEntity pickup = field(1, "delivery", "radio", true);
        pickup.setValue("pickup");
        condition(pickup, ConditionType.REQUIREMENT, "name", "Staff");

        JSONObject requirements = new FormConditionsHandler(FORM, request).getRequirementConditions(1L);
        assertEquals(Set.of("delivery:1", "delivery:2"), requirements.keySet());
        assertEquals("Visitor", requirements.getJSONObject("delivery:1").getJSONArray("conditions").getJSONObject(0).getString("value"));
        assertEquals("Staff", requirements.getJSONObject("delivery:2").getJSONArray("conditions").getJSONObject(0).getString("value"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void individualRadiosAcceptOnlyOneVisibleValueFromTheSameGroup(boolean serialized) throws Exception {
        if (serialized) request = newRequest(new SerializingMockHttpSession(), FORM);
        field(1, "delivery", "radio", true).setValue("office");
        field(1, "other", "radio", false).setValue("elsewhere");
        FormItemEntity hidden = field(1, "delivery", "radio", true);
        hidden.setValue("warehouse");
        condition(hidden, ConditionType.VISIBILITY, "name", "Staff");
        FormItemEntity home = field(1, "delivery", "radio", true);
        home.setValue("home");
        condition(home, ConditionType.VISIBILITY, "name", "Visitor");
        JSONObject visibility = new FormConditionsHandler(FORM, request).getVisibilityConditions(1L);
        assertEquals(Set.of("delivery:1", "delivery:2"), visibility.keySet());
        assertEquals("Staff", visibility.getJSONObject("delivery:1").getJSONArray("conditions").getJSONObject(0).getString("value"));
        for (Object invalid : List.of("warehouse", "elsewhere", "h~ome", new JSONArray(List.of("office", "home")))) {
            JSONObject errors = submit(1, first("Visitor", token(captchaCalls.size() + 1)).put("delivery", invalid)).getJSONObject("fieldErrors");
            assertEquals("components.multistep_form.invalid_option", errors.getString("delivery"));
        }
        assertEquals(2, submit(1, first("Visitor", token(5)).put("delivery", "home")).getLong("step-id"));

        continueWithNewRequest();
        home.setValue("pickup");
        hidden.setValue("home");
        JSONObject stale = submit(2, new JSONObject());
        assertEquals(1, stale.getLong("errorStepId"));
        assertEquals("components.multistep_form.invalid_option", stale.getJSONObject("fieldErrors").getString("delivery"));

        continueWithNewRequest();
        assertEquals(2, submit(1, first("Visitor", token(6)).put("delivery", "office")).getLong("step-id"));
        continueWithNewRequest();
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        assertEquals("office", saved.get(0).get("delivery"));
    }

    @Test
    void countsOneCommaContainingChoiceAndTwoSeparateChoicesIndependently() throws Exception {
        FormItemEntity packages = field(1, "packages", "checkboxgroup", false);
        packages.setValue("Combined:A,B|First:A|Second:B");
        String combined = savePackages(List.of("A,B"));
        String separate = savePackages(List.of("A", "B"));

        var stats = new FormStatService(null, null, null, null, service);
        Map<String, List<String>> answers = ReflectionTestUtils.invokeMethod(stats, "convertFromListToMap",
            List.of(combined, separate), Map.of("packages", packages), "");
        JSONArray chart = ReflectionTestUtils.invokeMethod(stats, "prepareDataForChart",
            answers.get("packages"), 10, false, false, Prop.getInstance(request));
        assertEquals(Set.of(Map.of("name", "A,B", "count", 1), Map.of("name", "A", "count", 1), Map.of("name", "B", "count", 1)),
            Set.copyOf(chart.toList()));
        assertTrue(combined.contains("packages~A&#44;B"));
        assertTrue(separate.contains("packages~A,B"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "B", "A|B", "A,B", "A,B|C", "A|B|A,B", "", "A,B,C", "Bratislava, Slovensko",
        "09:30", "R&D", "A~B", "\"Áno\" a 'nie'", "Žilina", "0", "&#44;", "Č, R&D:~&#44;|0", ",", "A,,B|C"})
    void preservesCheckboxChoicesThroughStorage(String selection) throws Exception {
        List<String> choices = selection.isEmpty() ? List.of() : List.of(selection.split("\\|"));
        FormItemEntity packages = field(1, "packages", "checkboxgroup", false);
        packages.setValue("Other:other|" + String.join("|", choices.stream()
            .map(value -> "Choice:" + SaveFormService.filterHtml("", value)).toList()));

        String data = savePackages(choices);
        var stats = new FormStatService(null, null, null, null, service);
        List<String> expected = choices.stream().map(value -> SaveFormService.filterHtml("", value)).toList();
        assertEquals(Map.of("packages", expected), ReflectionTestUtils.invokeMethod(stats, "convertFromListToMap",
            List.of(data), Map.of("packages", packages), ""));
    }

    @Test
    void encryptsTheEncodedCheckboxGroupWithoutExposingTheSelections() throws Exception {
        field(1, "packages", "checkboxgroup", true).setValue("Combined:A,B|Third:C");
        settings.setEncryptKey("test-key");
        try (var encryption = Mockito.mockConstruction(CryptoFactory.class, (crypto, context) ->
            Mockito.when(crypto.encrypt(Mockito.anyString(), Mockito.eq("test-key"))).thenReturn("encrypted-test"))) {
            String data = savePackages(List.of("A,B", "C"));
            assertTrue(data.contains("packages~encrypted-test"));
            assertFalse(data.contains("A&#44;B"));
            Mockito.verify(encryption.constructed().get(0)).encrypt("A&#44;B,C", "test-key");
        }
    }

    @Test
    void readsEnumerationChoicesWithoutLookingThemUpAgain() throws Exception {
        FormItemEntity packages = field(1, "packages", "checkboxgroup", true);
        packages.setValue("enumeration-options|7|string1|string2");
        EnumerationDataBean row = new EnumerationDataBean();
        row.setString1("Package");
        row.setString2("A,B|C~D");
        String data;
        try (var enumerations = Mockito.mockStatic(EnumerationDataDB.class)) {
            enumerations.when(() -> EnumerationDataDB.getEnumerationDataByType(7)).thenReturn(List.of(row));
            data = savePackages(List.of("A,B|C~D"));
        }
        assertTrue(data.contains("packages~A&#44;B&#124;C&#126;D"));
        var stats = new FormStatService(null, null, null, null, service);
        assertEquals(Map.of("packages", List.of("A,B|C~D")), ReflectionTestUtils.invokeMethod(stats, "convertFromListToMap",
            List.of(data), Map.of("packages", packages), ""));
    }

    private String savePackages(List<String> selected) throws Exception {
        request = newRequest(new MockHttpSession(), FORM);
        JSONObject answers = first("Dummy", token(1)).put("packages", new JSONArray(selected));
        assertEquals(2, submit(1, answers).getLong("step-id"));
        FormsEntity form = new FormsEntity();
        Map<String, String> notification = ReflectionTestUtils.invokeMethod(new SaveFormService(null, null),
            "setFormDataBeforeSave", form, FORM, request, new SaveFormService.FormFiles(), settings);
        assertEquals(SaveFormService.filterHtml("", String.join(",", selected)).replace("|", "&#124;"), notification.get("packages"));
        return form.getData();
    }

    /** Select values keep their storage format and resolve to the original chart label. */
    @ParameterizedTest
    @CsvSource({
        "West:EU~West|East:EU~East,EU~West,EU&#126;West,West",
        ":|Ráno 09&#58;30:AM|Popoludnie:14&#58;00,AM,AM,Ráno 09:30",
        ":|Ráno 09&#58;30:AM|Popoludnie:14&#58;00,14:00,14:00,Popoludnie",
        "Štart 09&#58;30 &#124; A:slot&#58;AM&#124;1|,slot:AM|1,slot:AM&#124;1,Štart 09:30 | A"
    })
    void selectAnswersRoundTripThroughStorageAndStatistics(String options, String answer, String stored, String label) throws Exception {
        FormItemEntity choice = field(1, "choice", "select", true);
        choice.setValue(options);
        assertEquals(2, submit(1, first("Dummy", token(1)).put("choice", answer)).getLong("step-id"));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
        FormsEntity form = new FormsEntity();
        ReflectionTestUtils.invokeMethod(new SaveFormService(null, null), "setFormDataBeforeSave",
            form, FORM, request, new SaveFormService.FormFiles(), settings);
        assertTrue(List.of(form.getData().split("\\|")).contains("choice~" + stored));
        var stats = new FormStatService(null, null, null, null, service);
        assertEquals(Map.of("choice", List.of(label)), ReflectionTestUtils.invokeMethod(stats, "convertFromListToMap",
            List.of(form.getData()), Map.of("choice", choice), ""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"select", "multiSelect", "checkboxgroup", "radiogroup", "autocomplete"})
    void colonInEnumerationLabelDoesNotChangeTheSavedValue(String type) throws Exception {
        FormItemEntity slot = field(1, "slot", type, true);
        slot.setValue("enumeration-options|7|string1|string2");
        EnumerationDataBean row = new EnumerationDataBean();
        row.setString1("09:00");
        row.setString2("AM");
        try (var enumerations = Mockito.mockStatic(EnumerationDataDB.class)) {
            enumerations.when(() -> EnumerationDataDB.getEnumerationDataByType(7)).thenReturn(List.of(row));
            var choice = MultistepFormsService.prepareConditionValueOptions(List.of(slot), Prop.getInstance(request)).get("slot").get(0);
            assertEquals("09:00", choice.getLabel());
            assertEquals("AM", choice.getValue());
            if ("select".equals(type)) {
                String html = new FormHtmlHandler(FORM, 1, request).getFormStepHtml(1L, request);
                var option = Jsoup.parseBodyFragment(html).selectFirst("option");
                assertEquals("09:00", option.text());
                assertEquals("AM", option.val());
            }

            JSONObject invalid = submit(1, first("Visitor", token(1)).put("slot", "00:AM"));
            assertEquals("components.multistep_form.invalid_option", invalid.getJSONObject("fieldErrors").getString("slot"));
            assertEquals(2, submit(1, first("Visitor", token(2)).put("slot", "AM")).getLong("step-id"));
            allowFinal = true;
            assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
            assertEquals("AM", saved.get(0).get("slot"));
        }
    }

    @Test
    void removedEnumerationChoiceCanBeCorrectedInItsOriginalStep() throws Exception {
        field(1, "country", "select", true).setValue("enumeration-options|7|string1|string2");
        EnumerationDataBean country = new EnumerationDataBean();
        country.setString1("Slovensko");
        country.setString2("SK");
        try (var enumerations = Mockito.mockStatic(EnumerationDataDB.class)) {
            enumerations.when(() -> EnumerationDataDB.getEnumerationDataByType(7)).thenReturn(List.of(country));
            assertEquals(2, submit(1, first("Dummy", token(1)).put("country", "SK")).getLong("step-id"));
            country.setString1("Česko");
            country.setString2("CZ");
            JSONObject rejected = submit(2, new JSONObject());
            assertEquals(1, rejected.getLong("errorStepId"));
            assertEquals("components.multistep_form.invalid_option", rejected.getJSONObject("fieldErrors").getString("country"));
            assertTrue(finalEffects.isEmpty());
            assertEquals(2, submit(1, first("Dummy", token(2)).put("country", "CZ")).getLong("step-id"));
            allowFinal = true;
            assertEquals(-1, submit(2, new JSONObject()).getLong("step-id"));
            assertEquals("CZ", saved.get(0).get("country"));
        }
    }

    @ParameterizedTest
    @CsvSource({"VISIBILITY, true", "VISIBILITY, false", "REQUIREMENT, true", "REQUIREMENT, false"})
    void conditionsUseTheSameCountryForScalarAndArrayAnswers(ConditionType type, boolean arrayAnswer) throws Exception {
        field(2, "country", "select", true).setValue("Slovensko:SK|Česko:CZ");
        condition(field(2, "district", "text", type == ConditionType.VISIBILITY), type, "country", "SK");
        submit(1, first("Visitor", token(1)));
        JSONObject answers = new JSONObject().put("country", arrayAnswer ? new JSONArray(List.of("SK")) : "SK");
        allowFinal = true;
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").has("district"));
        assertTrue(saved.isEmpty());

        assertEquals(-1, submit(2, answers.put("district", "Bratislava")).getLong("step-id"));
        assertEquals("SK", saved.get(0).get("country"));
        assertEquals("Bratislava", saved.get(0).get("district"));
    }

    /** The stored copy and standard email must describe the last confirmed selection, including after Back. */
    @ParameterizedTest
    @CsvSource({"true, BA", "false, BA", "false, ''"})
    void rendersConfirmedCityRequirement(boolean includesTesting, String cityValue) throws Exception {
        prepareCopyTemplates();
        field(1, "services", "checkboxgroup", true).setValue("Vývoj:DEV|Testovanie:QA|Dizajn:UX");
        FormItemEntity city = field(2, "city", "autocomplete", false);
        city.setLabel("Mesto QA");
        city.setValue("Bratislava:BA");
        condition(city, ConditionType.REQUIREMENT, "services", "QA").setOperator(OperatorType.CONTAINS);
        field(2, "consent", "suhlasPodmienky", true).setLabel("Súhlas QA");
        FormItemEntity code = field(2, "code", "select", true);
        code.setLabel("Číselník QA");
        code.setValue("Label:A|Other:B");
        condition(field(2, "hidden", "text", true), ConditionType.VISIBILITY, "services", "other");

        assertEquals(2, submit(1, first("Visitor", token(1)).put("services", List.of("DEV", "QA"))).getLong("step-id"));
        JSONObject answers = new JSONObject().put("consent", "true").put("code", "A");
        assertEquals(Set.of("city"), submit(2, answers).getJSONObject("fieldErrors").keySet());
        if (!includesTesting) {
            draft(2, answers);
            assertEquals(2, submit(1, first("Visitor", token(2)).put("services", List.of("UX"))).getLong("step-id"));
        }
        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("city", cityValue)).getLong("step-id"));

        for (String html : renderCopies()) {
            var copy = Jsoup.parse(html);
            assertEquals(includesTesting ? "Mesto QA *" : "Mesto QA", copy.select("label[for=city]").text());
            assertEquals(includesTesting ? 1 : 0, copy.select("label[for=city] > span.requirement-mark").size());
            assertEquals(cityValue, copy.selectFirst("label[for=city] + span").text());
            assertEquals("Súhlas QA *", copy.select("label[for=consent]").text());
            assertEquals("Číselník QA *", copy.select("label[for=code]").text());
            assertEquals("note", copy.select("label[for=note]").text());
            assertTrue(copy.select("label[for=hidden]").isEmpty());
        }
        assertFalse(city.getRequired());
    }

    /** A blank city condition leaves that option statically required. The submitted city is KE. */
    @ParameterizedTest
    @CsvSource({
        "BA,   , false, Delivery *",
        "  , BA, false, Delivery *",
        "KE, KE, false, Delivery *",
        "BA, BA, false, Delivery",
        "BA,   , true,  Delivery"
    })
    void rendersOneRadioHeadingForVisibleOptions(String homeRequiredIn, String officeRequiredIn,
            boolean hideOffice, String expectedHeading) throws Exception {
        prepareCopyTemplates();
        Prop prop = Prop.getInstance(request);
        Mockito.when(prop.getText("components.formsimple.firstTimeHeading.radio", false))
            .thenReturn("<label class='first-time'>${label}</label>");
        field(2, "city", "select", true).setValue("Bratislava:BA|Košice:KE");
        FormItemEntity home = field(2, "delivery-true", "radio", true);
        home.setLabel("Delivery");
        home.setValue("Home");
        FormItemEntity office = field(2, "delivery-true", "radio", true);
        office.setLabel("Delivery");
        office.setValue("Office");
        if (homeRequiredIn != null) condition(home, ConditionType.REQUIREMENT, "city", homeRequiredIn);
        if (officeRequiredIn != null) condition(office, ConditionType.REQUIREMENT, "city", officeRequiredIn);
        if (hideOffice) condition(office, ConditionType.VISIBILITY, "city", "BA");

        assertEquals(2, submit(1, first("Visitor", token(1))).getLong("step-id"));
        allowFinal = true;
        JSONObject answers = new JSONObject().put("city", "KE").put("delivery-true", "Home");
        assertEquals(-1, submit(2, answers).getLong("step-id"));

        for (String html : renderCopies()) {
            var copy = Jsoup.parse(html);
            assertEquals(List.of(expectedHeading), copy.select("label.first-time").eachText());
            assertEquals(hideOffice ? 1 : 2, copy.select(".emailinput-radio").size());
            assertEquals(1, copy.select(".emailinput-radio.input-checked").size());
        }
        assertTrue(home.getRequired());
        assertTrue(office.getRequired());
    }

    /** Same-step rules compare the exact choice, before escaping separators and trimming for display. */
    @ParameterizedTest
    @ValueSource(strings = {"Česká republika", " SK~A&B|C "})
    void rendersConfirmedRequirementsBeforeHtmlEscaping(String selection) throws Exception {
        prepareCopyTemplates();
        field(2, "country", "countrySelect", true);
        FormItemEntity district = field(2, "district", "text", false);
        condition(district, ConditionType.REQUIREMENT, "country", selection);
        FormItemEntity other = field(2, "other", "text", true);
        condition(other, ConditionType.REQUIREMENT, "country", selection).setOperator(OperatorType.NOT_EQUALS);
        condition(field(2, "address", "text", true), ConditionType.VISIBILITY, "country", selection)
            .setOperator(OperatorType.NOT_EQUALS);

        assertEquals(2, submit(1, first("Visitor", token(1))).getLong("step-id"));
        JSONObject answers = new JSONObject().put("country", selection);
        assertEquals(Set.of("district"), submit(2, answers).getJSONObject("fieldErrors").keySet());
        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("district", "R&D <b>QA</b>")).getLong("step-id"));

        for (String html : renderCopies()) {
            var copy = Jsoup.parse(html);
            assertEquals("other", copy.select("label[for=other]").text());
            assertEquals("district *", copy.select("label[for=district]").text());
            assertEquals("R&D <b>QA</b>", copy.select("label[for=district] + span").text());
            assertTrue(copy.select("label[for=address]").isEmpty());
        }
        assertTrue(other.getRequired());
    }

    private void prepareCopyTemplates() {
        Mockito.doReturn(List.of(sequence.get(1L), sequence.get(2L))).when(steps)
            .findAllByFormNameAndDomainIdOrderBySortPriorityAsc(FORM, domain);
        Prop prop = Prop.getInstance(request);
        Mockito.when(prop.getText("components.formsimple.requiredLabelAdd")).thenReturn("<span class='requirement-mark'>&nbsp;*</span>");
        String label = "<label for='${id}'>${label}</label>";
        for (String type : List.of("text", "autocomplete", "suhlasPodmienky", "select")) {
            String key = "components.formsimple.input." + type;
            String input = Set.of("text", "autocomplete").contains(type) ? "<input name='${id}'>" : prop.getText(key);
            Mockito.when(prop.getText(key)).thenReturn(label + input);
        }
        keep(Mockito.mockStatic(FormHtmlHandler.class, Mockito.CALLS_REAL_METHODS))
            .when(() -> FormHtmlHandler.getCssDataLink(10, false, null)).thenReturn(new Pair<>("", ""));
    }

    private List<String> renderCopies() {
        FormsEntity form = new FormsEntity();
        form.setFormName(FORM);
        Map<String, String> notification = ReflectionTestUtils.invokeMethod(new SaveFormService(null, null),
            "setFormDataBeforeSave", form, FORM, request, new SaveFormService.FormFiles(), settings);
        FormHtmlHandler handler = new FormHtmlHandler(FORM, 1, request);
        handler.setFormHtml(form, notification, request, 10);
        return List.of(form.getHtml(), handler.getFormHtmlBeforeCss());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void checkboxConditionsUseTheStoredTextForEmptyAndMultipleSelections(boolean empty) throws Exception {
        field(2, "regions", "checkboxgroup", false).setValue("West:EU, West|East:EU, East");
        String expected = empty ? "" : "EU, West,EU, East";
        FormItemEntity details = field(2, "details", "text", false);
        FormItemsConditionEntity rule = condition(details, ConditionType.REQUIREMENT, "regions", empty ? "" : "EU, West,EU");
        rule.setOperator(empty ? OperatorType.EMPTY : OperatorType.STARTS_WITH);
        List<String> choices = empty ? List.of() : List.of("EU, West", "EU, East");
        JSONObject answers = new JSONObject().put("regions", new JSONArray(choices));
        submit(1, first("Visitor", token(1)));
        allowFinal = true;
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").has("details"));

        assertEquals(-1, submit(2, answers.put("details", "Confirmed")).getLong("step-id"));
        assertEquals(expected, saved.get(0).get("regions"));
        assertArrayEquals(choices.toArray(String[]::new), MultistepFormsService.getSavedSelectedValues(FORM, "regions", request));
    }

    @ParameterizedTest
    @CsvSource({"VISIBILITY, true", "VISIBILITY, false", "REQUIREMENT, true", "REQUIREMENT, false"})
    void conditionsUseTrimmedValuesRegardlessOfFieldOrder(ConditionType type, boolean countryFirst) throws Exception {
        FormItemEntity country = field(2, "country", "text", true);
        country.setTrimValue(true);
        FormItemEntity region = field(2, "region", "select", true);
        region.setValue("Bratislava:BA|Trnava:TT");
        region.setTrimValue(true);
        condition(region, type, "country", "SK");
        if (!countryFirst) Collections.swap(fields, fields.indexOf(country), fields.indexOf(region));

        submit(1, first("Dummy", token(1)));
        assertEquals(List.of("country"), service.getTrimFieldIds(FORM, 2L, request));
        JSONObject answers = new JSONObject().put("country", "SK ");
        assertTrue(submit(2, answers).getJSONObject("fieldErrors").has("region"));
        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("region", "BA")).getLong("step-id"));
        assertEquals("SK", saved.get(0).get("country"));
        assertEquals("BA", saved.get(0).get("region"));
    }

    @Test
    void conditionsPreserveSpacesWhenTrimmingIsDisabled() throws Exception {
        condition(field(2, "region", "text", true), ConditionType.VISIBILITY, "note", "SK");
        submit(1, first("Dummy", token(1)));
        allowFinal = true;
        assertEquals(-1, submit(2, new JSONObject().put("note", "SK ")).getLong("step-id"));
        assertEquals("SK ", saved.get(0).get("note"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"visibility", "requirement"})
    void hiddenAndOptionalConditionalFieldsRemainPermitted(String kind) throws Exception {
        FormItemEntity dependent = field(1, "company", "text", true);
        field(1, "invoice", "checkbox", false).setValue("yes");
        condition(dependent, kind.equals("visibility") ? ConditionType.VISIBILITY : ConditionType.REQUIREMENT, "invoice", "yes");
        submit(1, first("Dummy", token(1)));
        allowFinal = true;
        submit(2, new JSONObject().put("note", "conditional"));
        assertEquals(Map.of("name", "Dummy", "company", "", "invoice", "", "note", "conditional"), saved.get(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"visibility", "requirement"})
    void activeConditionalRequiredFieldMustPass(String kind) throws Exception {
        FormItemEntity dependent = field(2, "company", "text", true);
        field(1, "invoice", "checkbox", false).setValue("yes");
        condition(dependent, kind.equals("visibility") ? ConditionType.VISIBILITY : ConditionType.REQUIREMENT, "invoice", "yes");
        submit(1, first("Dummy", token(1)).put("invoice", "yes"));
        // A client cannot hide a second-step required field by spoofing a first-step condition value.
        assertTrue(submit(2, new JSONObject().put("invoice", "no")).getJSONObject("fieldErrors").has("company"));
        assertTrue(finalEffects.isEmpty());
        allowFinal = true;
        submit(2, new JSONObject().put("company", "Dummy company"));
        assertEquals("yes", saved.get(0).get("invoice"));
        assertEquals("Dummy company", saved.get(0).get("company"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"condition-value", "condition-rule", "field-rule"})
    void changedDecisiveConditionsInvalidateEarlierProof(String change) throws Exception {
        FormItemEntity dependent = field(1, "company", "text", true);
        FormItemsConditionEntity rule = condition(dependent, ConditionType.REQUIREMENT, "externalFlag", "yes");
        request.getSession().setAttribute(key(FORM, request) + "_externalFlag", "no");
        submit(1, first("Dummy", token(1)));
        if (change.equals("condition-value")) request.getSession().setAttribute(key(FORM, request) + "_externalFlag", "yes");
        if (change.equals("condition-rule")) rule.setValue("no");
        if (change.equals("field-rule")) fields.get(0).setRegexValidation("123");
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "old condition"));
    }

    @Test
    void changedLaterDependencyIsRejectedBeforeProcessorOrSave() throws Exception {
        FormItemEntity dependent = field(1, "company", "text", true);
        condition(dependent, ConditionType.REQUIREMENT, "note", "yes");
        // The fake future answer cannot replace the session dependency during validation.
        submit(1, first("Dummy", token(1)).put("note", "fake"));
        stepHooks.clear();
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "yes"));
        assertTrue(stepHooks.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"validation", "interceptor"})
    void processorErrorCannotCreateConfirmation(String hook) throws Exception {
        interceptorError = hook.equals("interceptor");
        validationError = hook.equals("validation");
        assertTrue(submit(1, first("Dummy", token(1))).has("fieldErrors"));
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "interceptor failed"));
    }

    /** A user can correct a final field or processor validation error without consuming a submission. */
    @ParameterizedTest
    @ValueSource(strings = {"field", "validation", "interceptor"})
    void canImmediatelyCorrectFinalValidationError(String error) throws Exception {
        field(2, "requiredNote", "text", true);
        submit(1, first("Dummy", token(1)));
        JSONObject answers = new JSONObject().put("requiredNote", error.equals("field") ? "" : "Valid");
        validationError = error.equals("validation");
        interceptorError = error.equals("interceptor");
        assertTrue(submit(2, answers).has("fieldErrors"));
        spamProtection.verify(() -> SpamProtection.cancelPost("form", request));
        assertTrue(finalEffects.isEmpty());

        validationError = false;
        interceptorError = false;
        allowFinal = true;
        assertEquals(-1, submit(2, answers.put("requiredNote", "Valid")).getLong("step-id"));
        spamProtection.verify(() -> SpamProtection.cancelPost("form", request));
    }

    /** Two incorrect codes give a field error. The third invalidates the code and ends this attempt. */
    @Test
    void verificationLimitClearsTheCodeAndExplainsWhyTheAttemptEnded() throws Exception {
        field(2, "code", "verify_code", true);
        String prefix = key(FORM, request) + "_";
        String codeKey = prefix + FormEmailVerificationProcessor.SESSION_VERIFY_CODE_KEY;
        String attemptsKey = prefix + FormEmailVerificationProcessor.SESSION_VERIFY_CODE_ATTEMPTS_KEY;
        request.getSession().setAttribute(codeKey, "12345");
        request.getSession().setAttribute(attemptsKey, 0);
        var processor = new FormEmailVerificationProcessor();
        JSONObject wrongCode = new JSONObject().put("code", "00000");
        for (int attempt = 1; attempt <= 2; attempt++) {
            Map<String, String> errors = new HashMap<>();
            processor.validateStep(FORM, settings, sequence.get(2L), wrongCode, request, errors);
            assertEquals("form_email_verification_processor.verify_code_invalid", errors.get("code"));
            assertEquals(attempt, request.getSession().getAttribute(attemptsKey));
        }
        SaveFormException limit = assertThrows(SaveFormException.class, () ->
                processor.validateStep(FORM, settings, sequence.get(2L), wrongCode, request, new HashMap<>()));
        assertEquals("form_email_verification_processor.verify_code_max_attempts", limit.getPublicMessageKey());
        assertTrue(limit.isEndUserTry());
        assertNull(request.getSession().getAttribute(codeKey));
        assertNull(request.getSession().getAttribute(attemptsKey));
    }

    /** A temporary rate limit preserves earlier answers and permits exactly one successful final submission. */
    @ParameterizedTest
    @ValueSource(strings = {"standard", "processor-and-standard", "processor-only"})
    void canRetryFinalStepAfterRateLimit(String path) throws Exception {
        boolean hasProcessor = !path.equals("standard");
        if (!hasProcessor) settings.setAfterSendInterceptor(null);
        customOnly = path.equals("processor-only");
        field(2, "finalCaptcha", "captcha", false);
        submit(1, first("Dummy", token(1)));
        stepHooks.clear();
        JSONObject lastStep = new JSONObject().put("note", "Final answer").put("wjcaptcha", token(2));
        spamProtection.when(() -> SpamProtection.canPost("form", request, true)).thenReturn(false, true);

        SaveFormException limit = assertThrows(SaveFormException.class, () -> submit(2, lastStep));
        assertEquals("checkform.fail_probablySpamBot", limit.getMessage());
        assertEquals("checkform.fail_probablySpamBot", limit.getPublicMessageKey());
        assertFalse(limit.isEndUserTry());
        assertTrue(finalEffects.isEmpty());
        assertTrue(stepHooks.isEmpty());
        assertEquals(List.of(token(1)), captchaCalls);

        allowFinal = true;
        assertEquals(-1, submit(2, lastStep).getLong("step-id"));
        assertRejectedUnchanged(FORM, 2, request, lastStep);
        assertEquals(hasProcessor ? List.of("validate:2", "interceptor:2") : List.of(), stepHooks);
        var expectedEffects = new ArrayList<>(List.of("counter"));
        if (hasProcessor) expectedEffects.add("custom");
        if (!customOnly) expectedEffects.add("save");
        assertEquals(expectedEffects, finalEffects);
        assertEquals(customOnly ? List.of() : List.of(Map.of("name", "Dummy", "note", "Final answer")), saved);
        assertEquals(List.of(token(1), token(2)), captchaCalls);
        spamProtection.verify(() -> SpamProtection.canPost("form", request, true), Mockito.times(2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"custom-only", "final-failure"})
    void attemptIsConsumedForEveryFinalProcessorPath(String path) throws Exception {
        submit(1, first("Dummy", token(1)));
        customOnly = path.equals("custom-only");
        failFinal = path.equals("final-failure");
        allowFinal = true;
        if (failFinal) assertThrows(SaveFormException.class, () -> submit(2, new JSONObject().put("note", "end")));
        else submit(2, new JSONObject().put("note", "end"));
        assertEquals(List.of("counter", "custom"), finalEffects);
        finalEffects.clear(); allowFinal = false;
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "repeat"));
    }

    @Test
    void renderingStartsFreshAttemptAndOldCompletedReceiptCannotReturn() throws Exception {
        submit(1, first("Dummy", token(1)));
        Object oldProof = request.getSession().getAttribute(key(FORM, request) + "-confirmedStep-1");
        allowFinal = true;
        submit(2, new JSONObject().put("note", "completed"));
        finalEffects.clear(); allowFinal = false;
        MultistepFormApp app = new MultistepFormApp(steps, settingsRepository, Mockito.mock(FormsRepository.class));
        app.setFormName(FORM);
        app.setCssTemplate("");
        assertEquals("/apps/form/mvc/multistep-form", app.view(new ExtendedModelMap(), request));
        request.getSession().setAttribute(key(FORM, request) + "-confirmedStep-1", oldProof);
        assertRejectedUnchanged(FORM, 2, request, new JSONObject().put("note", "old completed proof"));
        submit(1, first("New attempt", token(2)));
        allowFinal = true;
        submit(2, new JSONObject().put("note", "new"));
        assertEquals(Map.of("name", "New attempt", "note", "new"), saved.get(1));
    }

    private void assertRejectedUnchanged(String form, long step, MockHttpServletRequest current, JSONObject values) throws Exception {
        setBody(current, values);
        Map<String, Object> before = snapshot(current.getSession());
        int hooks = stepHooks.size();
        int effects = finalEffects.size();
        var result = controller.saveForm(form, step, "en", current);
        assertEquals(400, result.getStatusCode().value());
        JSONObject response = new JSONObject(result.getBody());
        assertEquals("FORM_STEP_UNCONFIRMED", response.getString("code"));
        assertEquals(response.getString("message"), response.getString("err_msg"));
        assertFalse(response.getBoolean("end_try"));
        assertEquals(before, snapshot(current.getSession()));
        assertEquals(hooks, stepHooks.size());
        assertEquals(effects, finalEffects.size());
    }

    private JSONObject submit(long step, JSONObject values) throws Exception {
        setBody(request, values);
        JSONObject response = new JSONObject();
        service.saveFormStep(FORM, step, request, response);
        return response;
    }
    private void draft(long step, JSONObject values) throws Exception {
        setBody(request, values);
        service.saveStepDraft(FORM, step, request);
    }
    private void setBody(MockHttpServletRequest current, JSONObject values) {
        current.setContent(values.toString().getBytes(StandardCharsets.UTF_8));
    }
    private JSONObject first(String name, String token) {
        return new JSONObject().put("f1-name", name).put(captchaType.equals("internal") ? "wjcaptcha" : "g-recaptcha-response", token);
    }
    private String token(int number) { return "ok-" + request.getSession().getId() + "-" + number; }
    private String key(String form, MockHttpServletRequest current) { return MultistepFormsService.getSessionKey(form, current); }
    private void continueWithNewRequest() {
        HttpSession session = request.getSession();
        if (session instanceof SerializingMockHttpSession serialized) session = serialized.transferToAnotherNode();
        request = requestForSession(session);
    }
    private MockHttpServletRequest requestForSession(HttpSession session) {
        MockHttpServletRequest current = new MockHttpServletRequest();
        current.setSession(session);
        current.addHeader("X-CSRF-Token", "f046-token");
        current.setParameter("language", "en");
        current.setCookies(new Cookie("JSESSIONID", "f046-dummy"));
        return current;
    }
    private MockHttpServletRequest newRequest(MockHttpSession session, String form) {
        MockHttpServletRequest current = requestForSession(session);
        session.setAttribute(key(form, current) + MultistepFormApp.PERMITTED, true);
        session.setAttribute(key(form, current) + MultistepFormApp.COUNTER, 1);
        session.setAttribute("unrelated", List.of("sentinel", "bytes"));
        session.setAttribute("MultistepForm_unrelated_1_token-draft-1", "{\"untouched\":true}");
        return current;
    }
    private Map<String, Object> snapshot(HttpSession session) {
        Map<String, Object> state = new TreeMap<>();
        for (String key : Collections.list(session.getAttributeNames())) {
            Object value = session.getAttribute(key);
            state.put(key, value instanceof String[] array ? List.of(array.clone()) : value);
        }
        return state;
    }
    private void defineSteps(int total) {
        sequence.clear();
        for (int i = 1; i <= total; i++) {
            FormStepEntity step = new FormStepEntity();
            step.setId((long) i); step.setCurrentPosition(i); step.setMaxPosition(total);
            sequence.put((long) i, step);
        }
    }
    private FormItemEntity field(long step, String id, String type, boolean required) {
        FormItemEntity field = new FormItemEntity();
        field.setId(100L + fields.size()); field.setStepId(step); field.setItemFormId(id);
        field.setLabel(id); field.setFieldType(type); field.setRequired(required);
        fields.add(field); return field;
    }
    private FormItemsConditionEntity condition(FormItemEntity field, ConditionType type, String source, String expected) {
        FormItemsConditionEntity condition = new FormItemsConditionEntity();
        condition.setFormItemId(field.getId());
        condition.setConditionType(type);
        condition.setItemFormId(source); condition.setOperator(OperatorType.EQUALS); condition.setValue(expected);
        conditions.put(field.getId() + ":" + type, List.of(condition));
        return condition;
    }
}
