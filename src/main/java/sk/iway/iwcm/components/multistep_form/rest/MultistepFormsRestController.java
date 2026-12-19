package sk.iway.iwcm.components.multistep_form.rest;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.components.multistep_form.support.SaveFormException;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.system.datatable.json.LabelValue;
import sk.iway.iwcm.utils.Pair;
import sk.iway.iwcm.rest.PublicRestError;

/**
 * Exposes public HTTP endpoints used while completing a multistep form.
 *
 * <p>The controller delegates validation and session handling to
 * {@link MultistepFormsService} and converts processing failures into localized JSON
 * responses.</p>
 */
@RestController
@RequestMapping({"/rest/v1/multistep-form", "/rest/multistep-form"})
public class MultistepFormsRestController {

    private final MultistepFormsService multistepFormsService;

    @Autowired
    public MultistepFormsRestController(MultistepFormsService multistepFormsService) {
       this.multistepFormsService = multistepFormsService;
    }

    /**
     * Validates and stores the submitted step, completing the form on its final step.
     *
     * @param formName logical form name
     * @param stepId submitted step identifier
     * @param language language used to localize validation messages
     * @param request request containing the JSON payload and form session
     * @return JSON result with the next step or localized error details
     */
    @PostMapping(value = "/save-form", params={"form-name", "step-id", "language"}, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> saveForm(@RequestParam("form-name") String formName, @RequestParam("step-id") Long stepId, @RequestParam("language") String language, HttpServletRequest request) { //NOSONAR language is consumed implicitly by PageLng.getUserLng(request)
        JSONObject response = new JSONObject();

        try {
            // Save step form, is its last step, will save whole form answers too
            multistepFormsService.saveFormStep(formName, stepId, request, response);
            describeFieldErrors(request, response);
            return ResponseEntity.ok(response.toString());
        }

        catch (MultistepFormsService.UnconfirmedStepException e) {
            describeError(request, response, "FORM_STEP_UNCONFIRMED", "checkform.fail_requiredFields", e);
            response.put("errorStepId", e.getErrorStepId());
            response.put("end_try", false);
            return ResponseEntity.badRequest().body(response.toString());
        }

        catch (SaveFormException sfe) {
            if(sfe.isEndUserTry()) multistepFormsService.endFormAttempt(formName, request);
            Logger.error(MultistepFormsRestController.class, "saveForm() failed. " + sfe.getLocalizedMessage(), sfe);
            describeError(request, response, "FORM_SAVE_FAILED", sfe.getPublicMessageKey(), sfe);
            response.put("end_try", sfe.isEndUserTry());

            multistepFormsService.addErrorForward(formName, sfe.getErrorRedirect(), request, response);

            Adminlog.add(Adminlog.TYPE_MULTISTEP_FORM_USERS, "Error while saving form (or form step):" + formName + ". Error: " + sfe.getLocalizedMessage(), multistepFormsService.getFormId(formName), FormStatService.AUDIT_SUBID_ERROR_STEP_SAVE);

            return ResponseEntity.badRequest().body(response.toString());
        }

        catch (Exception e) {
            Logger.error(MultistepFormsRestController.class, "saveForm() failed. " + e.getLocalizedMessage(), e);
            describeError(request, response, "FORM_REQUEST_FAILED", "datatable.error.unknown", e);

            Adminlog.add(Adminlog.TYPE_MULTISTEP_FORM_USERS, "Error while saving form (or form step):" + formName + ". Error: " + e.getLocalizedMessage(), multistepFormsService.getFormId(formName), FormStatService.AUDIT_SUBID_ERROR_STEP_SAVE);

            return ResponseEntity.badRequest().body(response.toString());
        }
    }

    /**
     * Saves unconfirmed step values without validating or submitting the form.
     *
     * @param formName logical form name
     * @param stepId current step identifier
     * @param language language used for error messages
     * @param request request containing JSON field values and the form session
     * @return success or localized error details; failures leave the current step available
     */
    @PostMapping(value = "/save-draft", params = {"form-name", "step-id", "language"}, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> saveDraft(@RequestParam("form-name") String formName, @RequestParam("step-id") Long stepId, @RequestParam("language") String language, HttpServletRequest request) { //NOSONAR language is consumed implicitly by PageLng.getUserLng(request)
        JSONObject response = new JSONObject();
        try {
            multistepFormsService.saveStepDraft(formName, stepId, request);
            return ResponseEntity.ok(response.put("success", true).toString());
        } catch (SaveFormException e) {
            describeError(request, response, "FORM_REQUEST_FAILED", "datatable.error.unknown", e);
        } catch (Exception e) {
            Logger.error(MultistepFormsRestController.class, "saveDraft() failed.", e);
            describeError(request, response, "FORM_REQUEST_FAILED", "datatable.error.unknown", e);
        }
        return ResponseEntity.badRequest().body(response.toString());
    }

    /**
     * Validates one field value without evaluating conditional rules or saving the step.
     *
     * @param formName logical form name
     * @param stepId current step identifier
     * @param fieldId logical field identifier without the form-instance prefix
     * @param language language used to localize validation messages
     * @param request request containing the single-field JSON payload and form session
     * @return field errors, a bad-request response, or not found when blur validation is disabled
     */
    @PostMapping(value = "/validate-field", params = {"form-name", "step-id", "field-id", "language"}, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> validateField(@RequestParam("form-name") String formName, @RequestParam("step-id") Long stepId, @RequestParam("field-id") String fieldId, @RequestParam("language") String language, HttpServletRequest request) { //NOSONAR language is consumed implicitly by PageLng.getUserLng(request)
        if (Constants.getBoolean("multistepform_validateOnBlur") == false) return ResponseEntity.notFound().build();

        JSONObject response = new JSONObject();
        try {
            response.put("fieldErrors", multistepFormsService.validateField(formName, stepId, fieldId, request));
            describeFieldErrors(request, response);
            return ResponseEntity.ok(response.toString());
        } catch (SaveFormException e) {
            describeError(request, response, "FORM_REQUEST_FAILED", "datatable.error.unknown", e);
        } catch (Exception e) {
            Logger.error(MultistepFormsRestController.class, "validateField() failed.", e);
            describeError(request, response, "FORM_REQUEST_FAILED", "datatable.error.unknown", e);
        }
        return ResponseEntity.badRequest().body(response.toString());
    }

    /**
     * Returns rendered content and saved state for a permitted form step.
     *
     * @param formName logical form name
     * @param stepId requested step identifier
     * @param language language used to render localized form content
     * @param request request containing the form session
     * @return JSON containing step HTML, the DOM identifier prefix, blur-validation setting,
     *         conditions, confirmed and draft values, and upload metadata, or an error response
     */
    @GetMapping(value="/get-step", params={"form-name", "step-id", "language"})
    public ResponseEntity<String> getFormStepHtml(@RequestParam("form-name") String formName, @RequestParam("step-id") Long stepId, @RequestParam("language") String language, HttpServletRequest request) { //NOSONAR language is consumed implicitly by PageLng.getUserLng(request)
        String encoding = SetCharacterEncodingFilter.getEncoding();
        if (Tools.isEmpty(encoding)) encoding = "UTF-8"; // Fallback
        String contentTypeWithCharset = MediaType.APPLICATION_JSON_VALUE + "; charset=" + encoding;

        try {
            // This is call from outside (no admin section) - check that csrf is valid for this form
            var step = multistepFormsService.getValidStepEntity(formName, stepId, request);
            if(step == null)
                throw new IllegalStateException("Provided params to get stepHtml are invalid.");

            FormHtmlHandler formHtmlHandler = new FormHtmlHandler(formName, request);
            FormConditionsHandler formConditionsHandler = new FormConditionsHandler(formName, request);
            Pair<JSONObject, JSONObject> savedStepData = multistepFormsService.getSavedStepData(formName, stepId, request);
            Pair<JSONObject, JSONObject> draftStepData = multistepFormsService.getDraftStepData(formName, stepId, request);
            request.setAttribute("multistepFormPrefix", formHtmlHandler.getDomIdPrefix());

            JSONObject result = new JSONObject();
            result.put("html", formHtmlHandler.getFormStepHtml(stepId, request));
            result.put("domIdPrefix", formHtmlHandler.getDomIdPrefix());
            result.put("lastStep", step.isLastStep());
            result.put("validateOnBlur", Constants.getBoolean("multistepform_validateOnBlur"));
            result.put("trimFieldIds", multistepFormsService.getTrimFieldIds(formName, stepId, request));
            result.put("visibilityConditions", formConditionsHandler.getVisibilityConditions(stepId));
            result.put("requirementConditions", formConditionsHandler.getRequirementConditions(stepId));
            result.put("savedValues", savedStepData.getFirst());
            result.put("savedFiles", savedStepData.getSecond());
            result.put("draftValues", draftStepData.getFirst());
            result.put("draftFiles", draftStepData.getSecond());

            return ResponseEntity.ok()
                .header("Content-Type", contentTypeWithCharset)
                .body( result.toString() );
        } catch (Exception e) {
            Logger.error(MultistepFormsRestController.class, "getFormStepHtml() failed. " + e.getLocalizedMessage(), e);
            JSONObject response = new JSONObject();
            describeError(request, response, "FORM_REQUEST_FAILED", "datatable.error.unknown", e);

            Adminlog.add(Adminlog.TYPE_MULTISTEP_FORM_USERS, "Error while getting next form step. formName:" + formName + ", stepId:" + stepId + ". Error: " + e.getLocalizedMessage() , multistepFormsService.getFormId(formName), FormStatService.AUDIT_SUBID_ERROR_STEP_GET);

            return ResponseEntity.badRequest()
                .header("Content-Type", contentTypeWithCharset)
                .body(response.toString());
        }
    }

    private static void describeFieldErrors(HttpServletRequest request, JSONObject response) {
        JSONObject fields = response.optJSONObject("fieldErrors");
        if (fields != null && !fields.isEmpty()) {
            PublicRestError.describe(request, response, 200, "VALIDATION_FAILED", "One or more form fields are invalid.");
        }
    }

    private static void describeError(HttpServletRequest request, JSONObject response, String code, String messageKey, Exception cause) {
        PublicRestError.recordException(request, cause);
        String message = Prop.getInstance(PageLng.getUserLng(request)).getText(messageKey);
        if (Tools.isEmpty(message) || messageKey.equals(message)) message = "The form request could not be completed.";
        PublicRestError.describe(request, response, 400, code, message);
        response.put("err_msg", message);
    }

    @GetMapping(value = "/autocomplete", params = {"step-id", "item-id", "term"})
    public List<LabelValue> getAutocompleteOptions(
        @RequestParam(value = "form-name", required = false) String formName,
        @RequestParam("step-id") Long stepId,
        @RequestParam("item-id") Long itemId,
        @RequestParam String term,
        HttpServletRequest request
    ) {
        return multistepFormsService.getAutocompleteOptions(formName, stepId, itemId, term, request);
    }

    /**
     * Streams a temporary image that belongs to an upload field in the current form session.
     *
     * @param formName logical form name
     * @param fileKey temporary upload key
     * @param request request containing the form session
     * @param response response receiving the image or a not-found status
     * @throws java.io.IOException when the response cannot be written
     */
    @GetMapping(value = "/temp-file-preview", params = {"form-name", "file-key"})
    public void getTempFilePreview(@RequestParam("form-name") String formName, @RequestParam("file-key") String fileKey, HttpServletRequest request, HttpServletResponse response) throws java.io.IOException {
        IwcmFile file = multistepFormsService.getSavedTempFilePreview(formName, fileKey, request);
        if(file == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        response.setHeader("Cache-Control", "private, no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        if(FilePathTools.writeFileOut(file, request, response) == false) response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }
}
