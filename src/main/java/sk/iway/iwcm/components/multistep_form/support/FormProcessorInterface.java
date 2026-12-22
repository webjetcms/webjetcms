package sk.iway.iwcm.components.multistep_form.support;

import java.io.IOException;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.json.JSONObject;

import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepEntity;

/**
 * Defines the contract for custom processing hooks used by multistep forms.
 * Implementations can validate data for individual steps, run post-step
 * interceptors (e.g., send verification codes), and customize the final save
 * process of the form.
 */
public interface FormProcessorInterface {
    /**
     * Validates the current step. If changing a value in {@code stepData} would affect which fields
     * are visible or required, ask the visitor to correct it. Put the message in {@code errors}
     * under the visible field's logical ID. WebJET then skips {@link #runStepInterceptor} for this submission.
     * Changing a previously confirmed answer in the HTTP session can cause WebJET to reject submission with HTTP 400.
     *
     * @param formName logical identifier of the form
     * @param formSettings settings already loaded for the current form and domain
     * @param stepEntity step being validated
     * @param stepData JSON payload containing the step fields and values
     * @param request current HTTP request for context and additional data
     * @param errors mutable map to collect field or general error messages (key → message)
     * @throws SaveFormException when validation fails in a way that should stop processing
     */
    public void validateStep(String formName, FormSettingsEntity formSettings, FormStepEntity stepEntity, JSONObject stepData, HttpServletRequest request, Map<String, String> errors) throws SaveFormException;

    /**
     * Runs after validation and before WebJET confirms the current step.
     * WebJET rechecks conditions after this hook. On validation failure, the browser keeps the
     * original field values, so a newly required field and its error can remain hidden.
     * Request corrections to controlling fields in {@link #validateStep}.
     * Keep processor state in separate request or session attributes and defer final external writes to {@link #handleFormSave}.
     *
     * @param formName logical identifier of the form
     * @param formSettings settings already loaded for the current form and domain
     * @param stepEntity step that was submitted
     * @param stepData JSON payload containing the step fields and values
     * @param request current HTTP request for context and additional data
     * @param errors mutable map to collect error messages produced by the interceptor
     * @throws SaveFormException to abort the flow when the interceptor detects blocking issues
     */
    public void runStepInterceptor(String formName, FormSettingsEntity formSettings, FormStepEntity stepEntity, JSONObject stepData, HttpServletRequest request, Map<String, String> errors) throws SaveFormException;

    /**
     * Runs after WebJET confirms all steps and before the default save.
     * Format values for output and write the completed submission to external systems here.
     *
     * @param formName logical identifier of the form
     * @param formSettings configuration of the form used during saving
     * @param iLastDocId last document ID (if any) associated with the submission
     * @param request current HTTP request for context and additional data
     * @return {@code true} to continue with the default WebJET save; {@code false} to skip it
     * @throws SaveFormException for functional errors during save
     * @throws IOException for I/O related problems that occur during save
     */
    public boolean handleFormSave(String formName, FormSettingsEntity formSettings, Integer iLastDocId, HttpServletRequest request) throws SaveFormException, IOException;
}
