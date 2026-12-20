package sk.iway.iwcm.components.multistep_form.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.json.JSONObject;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.mockito.MockedConstruction;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import jakarta.servlet.http.Cookie;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.system.cluster.ClusterDB;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.components.forms.RegExpEntity;
import sk.iway.iwcm.components.multistep_form.jpa.ConditionType;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsConditionEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsConditionsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.OperatorType;
import sk.iway.iwcm.components.multistep_form.mvc.MultistepFormApp;
import sk.iway.iwcm.components.multistep_form.support.FormEmailVerificationProcessor;
import sk.iway.iwcm.components.upload.XhrFileUploadServlet;
import sk.iway.iwcm.form.FormDB;
import sk.iway.iwcm.i18n.Prop;

/**
 * Verifies condition evaluation and session updates when a previously saved step is resubmitted.
 */
class MultistepFormStepValidationTest {

    /**
     * Uses cleared current-step values for visibility and requirement conditions while retaining
     * submitted values and session-backed conditions from previous steps. Drafts retain hidden
     * or invalid answers, while confirmed visible values are normalized. All processor hooks
     * receive the same settings instance, including the final save hook.
     */
    @ParameterizedTest
    @CsvSource({
        "VISIBILITY, true, false, true, false",
        "REQUIREMENT, true, false, true, false",
        "VISIBILITY, true, true, false, false",
        "REQUIREMENT, true, true, false, false",
        "VISIBILITY, false, false, false, false",
        "REQUIREMENT, false, false, false, false",
        "VISIBILITY, true, false, true, true",
        "REQUIREMENT, true, false, true, true"
    })
    void validatesResubmittedStep(ConditionType conditionType, boolean checkboxInCurrentStep,
            boolean checkboxSubmitted, boolean shouldProceed, boolean lastStep) throws Exception {
        // Install the default-pool blocker before Mockito/service/factory bootstrap in this fixture.
        try (
            MockedStatic<DBPool> pools = mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<Constants> constants = mockStatic(Constants.class, call ->
                "getInstallName".equals(call.getMethod().getName()) ? "f046-dummy" : org.mockito.Answers.RETURNS_DEFAULTS.answer(call));
            MockedStatic<UsersDB> users = mockStatic(UsersDB.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<GroupsDB> groups = mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<DocDB> docs = mockStatic(DocDB.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<TemplatesDB> templates = mockStatic(TemplatesDB.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<PropDB> translations = mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<ConfDB> configuration = mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<Adminlog> audit = mockStatic(Adminlog.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<SendMail> mail = mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<FileIndexerTools> index = mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<WebjetEventPublisher> events = mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<IwcmFsDB> storage = mockStatic(IwcmFsDB.class, call -> { throw forbidden(call.getMethod()); });
            MockedStatic<PageLng> languages = mockStatic(PageLng.class);
            MockedStatic<Captcha> captcha = mockStatic(Captcha.class);
            MockedStatic<ClusterDB> cluster = mockStatic(ClusterDB.class)
        ) {
            languages.when(() -> PageLng.getUserLng(org.mockito.ArgumentMatchers.any())).thenReturn("en");
            FormItemsRepository items = mock(FormItemsRepository.class);
            FormStepsRepository steps = mock(FormStepsRepository.class);
            FormSettingsRepository settings = mock(FormSettingsRepository.class);
            FormItemsConditionsRepository conditions = mock(FormItemsConditionsRepository.class);
            MultistepFormsService service = new MultistepFormsService(null, null, items, steps, settings);
            FormStepEntity currentStep = new FormStepEntity();
            currentStep.setId(2L);
            currentStep.setCurrentPosition(2);
            currentStep.setMaxPosition(lastStep ? 2 : 3);
            FormStepEntity firstStep = new FormStepEntity();
            firstStep.setId(1L);
            firstStep.setCurrentPosition(1);
            firstStep.setMaxPosition(lastStep ? 2 : 3);
            when(steps.getValidStep("contact-form", 1L, 1)).thenReturn(Optional.of(firstStep));
            when(steps.getStepByPosition("contact-form", 1, 1)).thenReturn(Optional.of(firstStep));
            when(steps.getStepByPosition("contact-form", 2, 1)).thenReturn(Optional.of(currentStep));
            FormStepEntity nextStep = new FormStepEntity();
            nextStep.setId(3L);
            when(steps.getValidStep("contact-form", 2L, 1)).thenReturn(Optional.of(currentStep));
            when(steps.getStepByPosition("contact-form", 3, 1)).thenReturn(Optional.of(nextStep));
            FormSettingsEntity formSettings = new FormSettingsEntity();
            formSettings.setFieldA("processor-configuration");
            formSettings.setAfterSendInterceptor(FormEmailVerificationProcessor.class.getName());
            when(settings.findByFormNameAndDomainId("contact-form", 1)).thenReturn(formSettings);
            if (lastStep) {
                when(settings.incrementResponseAttempts("contact-form", 1))
                    .thenThrow(new DataAccessResourceFailureException("form_settings is read-only"));
            }

            FormItemsConditionEntity condition = new FormItemsConditionEntity();
            condition.setItemFormId("invoice");
            condition.setOperator(OperatorType.EQUALS);
            condition.setValue("yes");
            when(conditions.findAllByFormItemIdAndConditionTypeAndDomainIdOrderBySortPriorityAsc(10L, conditionType, 1))
                .thenReturn(List.of(condition));

            // Evaluate the dependent field first to catch order-dependent normalization.
            List<FormItemEntity> fields = new ArrayList<>();
            FormItemEntity company = field(10L, "company", "text", true);
            company.setRegexValidation("1");
            fields.add(company);
            if (checkboxInCurrentStep) fields.add(field(11L, "invoice", "checkbox", false));
            FormItemEntity note = field(12L, "note", "text", false);
            note.setTrimValue(true);
            fields.add(note);
            if (conditionType == ConditionType.VISIBILITY && shouldProceed) {
                // A hidden company counts as empty, so its dependent field is visible and required.
                fields.add(field(13L, "companyReason", "text", true));
                FormItemsConditionEntity dependent = new FormItemsConditionEntity();
                dependent.setItemFormId("company");
                dependent.setOperator(OperatorType.EMPTY);
                when(conditions.findAllByFormItemIdAndConditionTypeAndDomainIdOrderBySortPriorityAsc(13L, ConditionType.VISIBILITY, 1))
                    .thenReturn(List.of(dependent));
            }
            when(items.findAllForValidation("contact-form", 1)).thenReturn(fields);
            if (shouldProceed == false) {
                when(items.incrementErrorCountByItemFormIds(eq("contact-form"), eq(1), any()))
                    .thenThrow(new DataAccessResourceFailureException("form_items is read-only"));
            }
            Prop prop = mock(Prop.class);
            when(prop.getText("checkform.title.required")).thenReturn("Required field");
            when(prop.getText("validation.expression.valueFailedExpression")).thenReturn("Invalid format");
            when(prop.getText("components.formsimple.input.checkbox")).thenReturn("<input type=\"checkbox\" value=\"yes\">");
            RegExpEntity regex = new RegExpEntity();
            regex.setId(1L);
            regex.setType("alphanumeric");
            regex.setRegExp("[a-zA-Z0-9]+");
            FormDB formDB = mock(FormDB.class);
            when(formDB.getAllRegularExpressionAsEntity()).thenReturn(List.of(regex));
            Cache cache = mock(Cache.class);

            MockHttpServletRequest request = new MockHttpServletRequest();
            MockHttpSession session = spy(new MockHttpSession());
            request.setSession(session);
            request.addHeader("X-CSRF-Token", "test-token");
            request.setParameter("language", "en");
            request.setCookies(new Cookie("JSESSIONID", "test-session"));
            JSONObject payload = new JSONObject().put("f1-note", "  Updated note  ");
            if (checkboxSubmitted) payload.put("f1-invoice", "yes");
            if (shouldProceed && conditionType == ConditionType.VISIBILITY) {
                payload.put("f1-company", "Hidden answer");
                payload.put("f1-companyReason", "Private purchase");
            }

            try (
                MockedConstruction<FormEmailVerificationProcessor> processors = mockConstruction(FormEmailVerificationProcessor.class);
                MockedStatic<CloudToolsForCore> cloudTools = mockStatic(CloudToolsForCore.class);
                MockedStatic<Prop> props = mockStatic(Prop.class);
                MockedStatic<FormDB> formDatabases = mockStatic(FormDB.class);
                MockedStatic<Cache> caches = mockStatic(Cache.class);
                MockedStatic<XhrFileUploadServlet> uploads = mockStatic(XhrFileUploadServlet.class);
                MockedStatic<Logger> logs = mockStatic(Logger.class);
                MockedStatic<Tools> tools = mockStatic(Tools.class, invocation -> {
                    if ("getSpringBean".equals(invocation.getMethod().getName())) {
                        return "formItemsConditionsRepository".equals(invocation.getArgument(0)) ? conditions : items;
                    }
                    return invocation.callRealMethod();
                })
            ) {
                constants.when(() -> Constants.getString(anyString())).thenReturn("");
                cloudTools.when(CloudToolsForCore::getDomainId).thenReturn(1);
                props.when(() -> Prop.getInstance("en")).thenReturn(prop);
                props.when(() -> Prop.getInstance(request)).thenReturn(prop);
                formDatabases.when(FormDB::getInstance).thenReturn(formDB);
                caches.when(Cache::getInstance).thenReturn(cache);

                String sessionKey = MultistepFormsService.getSessionKey("contact-form", request);
                request.getSession().setAttribute(sessionKey + MultistepFormApp.PERMITTED, true);
                request.getSession().setAttribute(sessionKey + MultistepFormApp.COUNTER, 1);
                request.getSession().setAttribute(sessionKey + "_invoice", "yes");
                request.getSession().setAttribute(sessionKey + "_company", "Previous company");
                request.getSession().setAttribute(sessionKey + "_note", "Previous note");

                // Rendering and prefilled session answers are not progress. Confirm the empty first step.
                request.setContent("{}".getBytes(StandardCharsets.UTF_8));
                service.saveFormStep("contact-form", 1L, request, new JSONObject());

                JSONObject draft = new JSONObject().put("company", "Draft company").put("invoice", "yes").put("note", "  Draft note  ");
                request.setContent(draft.toString().getBytes(StandardCharsets.UTF_8));
                service.saveStepDraft("contact-form", 2L, request);
                request.setContent(payload.toString().getBytes(StandardCharsets.UTF_8));
                JSONObject response = new JSONObject();
                service.saveFormStep("contact-form", 2L, request, response);
                FormEmailVerificationProcessor processor = processors.constructed().get(1);
                verify(processor).validateStep(eq("contact-form"), same(formSettings), same(currentStep), any(JSONObject.class), same(request), any());
                verify(processor, shouldProceed ? org.mockito.Mockito.times(1) : never())
                    .runStepInterceptor(eq("contact-form"), same(formSettings), same(currentStep), any(JSONObject.class), same(request), any());
                verify(processor, lastStep ? org.mockito.Mockito.times(1) : never())
                    .handleFormSave(eq("contact-form"), same(formSettings), any(), same(request));
                verify(settings, org.mockito.Mockito.times(2)).findByFormNameAndDomainId("contact-form", 1);
                verify(settings, lastStep ? org.mockito.Mockito.times(1) : never())
                    .incrementResponseAttempts("contact-form", 1);
                verify(items, shouldProceed ? never() : org.mockito.Mockito.times(1))
                    .incrementErrorCountByItemFormIds(eq("contact-form"), eq(1), any());
                draft = service.getDraftStepData("contact-form", 2L, request).first;
                if (checkboxInCurrentStep == false) verify(session, atLeastOnce()).getAttribute(sessionKey + "_invoice");

                if (shouldProceed) {
                    assertFalse(response.has("fieldErrors"));
                    assertFalse(response.has("fieldErrorDetails"));
                    assertEquals(lastStep ? -1L : 3L, response.getLong("step-id"));
                    assertEquals("", request.getSession().getAttribute(sessionKey + "_invoice"));
                    assertEquals("", request.getSession().getAttribute(sessionKey + "_company"));
                    if (conditionType == ConditionType.VISIBILITY) {
                        assertEquals("Private purchase", request.getSession().getAttribute(sessionKey + "_companyReason"));
                    }
                    assertEquals("Updated note", request.getSession().getAttribute(sessionKey + "_note"));
                    if (lastStep) {
                        assertTrue(draft.isEmpty());
                    } else {
                        assertEquals("Updated note", draft.getString("note"));
                        assertEquals(conditionType == ConditionType.VISIBILITY ? "Draft company" : "", draft.getString("company"));
                        assertTrue(draft.getJSONArray("invoice").isEmpty());
                    }
                } else {
                    assertTrue(response.getJSONObject("fieldErrors").has("company"));
                    assertEquals("company - Required field\nInvalid format", response.getJSONObject("fieldErrors").getString("company"));
                    JSONObject detail = response.getJSONObject("fieldErrorDetails").getJSONObject("company");
                    assertEquals("required", detail.getString("type"));
                    assertEquals("Invalid format", detail.getString("remaining"));
                    assertFalse(response.has("step-id"));
                    assertEquals("yes", request.getSession().getAttribute(sessionKey + "_invoice"));
                    assertEquals("Previous company", request.getSession().getAttribute(sessionKey + "_company"));
                    assertEquals("Draft company", draft.getString("company"));
                    assertEquals("  Draft note  ", draft.getString("note"));

                    JSONObject blur = new JSONObject();
                    request.setContent(new JSONObject().put("company", "Invalid!").toString().getBytes(StandardCharsets.UTF_8));
                    service.validateField("contact-form", 2L, "company", request, blur);
                    assertEquals("Invalid format", blur.getJSONObject("fieldErrors").getString("company"));
                    assertEquals("format", blur.getJSONObject("fieldErrorDetails").getJSONObject("company").getString("type"));
                }
            }
        }
    }

    private static AssertionError forbidden(Object call) {
        return new AssertionError("Forbidden bootstrap/effect: " + call);
    }

    private FormItemEntity field(long id, String fieldId, String fieldType, boolean required) {
        FormItemEntity field = new FormItemEntity();
        field.setId(id);
        field.setStepId(2L);
        field.setItemFormId(fieldId);
        field.setLabel(fieldId);
        field.setFieldType(fieldType);
        field.setRequired(required);
        return field;
    }
}
