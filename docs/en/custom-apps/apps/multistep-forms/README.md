# Forms

## Validation when leaving the field

Text field validation on loss of focus is enabled by default. The configuration variable `multistepform_validateOnBlur` has a default value of `true` ; setting it to `false` disables the validation. The setting applies to all multi-step forms.

The check uses the **Required Field** setting and trims leading and trailing spaces according to the **Trim Spaces** setting before validation. **Allowed Value** refers to the [regular expressions](../../../redactor/apps/form/regexps.md) selected in the editor for a specific item. The entered value must satisfy all selected rules. If no rule is selected, the value format is not validated by this check.

An error is displayed next to the field. The check does not save data or call the handler. Full validation, including conditions, occurs when the step is submitted.

For fields with the **Allowed options** setting, send the option value. Send multiple checked options as a string array. If the value is not an option, the `save-form` service returns an HTTP 200 with a code of `VALIDATION_FAILED` and a message in `fieldErrors` under the field identifier. If the option expired in an already confirmed step, the response also contains `errorStepId`. The client can load the corresponding step and display the returned message for the field.

The display and obligation conditions evaluate the responses `"SK"` and `["SK"]` equally. For multiple selections, they omit empty values and values consisting only of spaces. The rest are joined by a comma in the order they are sent. For example, for `["", "SK", "CZ"]`, they match the text `SK,CZ`. The empty selection `[]` satisfies the condition **is empty**.

For checkboxes, radio buttons, and picklists, the server validates values after replacing [template tags](../../../redactor/apps/formsimple/README.md). This applies to individual fields, groups, and options generated via `${iterable}`. If the item with ID `103` in the template has `value="${itemId}"`, send the string `"103"`. For autocomplete, use the value from the service response `autocomplete`.

For a group of radio buttons with the same `name="${id}"`, send only one value from the visible and enabled options. For example, if a single radio button has the value `home` and in the template `value="r-${value}"`, send `"r-home"`. If the `value` attribute is missing, the browser sends `"on"`.

!> If the selection affects the display or requirement of another field, **leave `value="${value}"`** in the template. When selecting the *Slovakia* option, the [condition editor](../../../redactor/apps/multistep-form/README.md#how-to-create-condition) saves its set value `SK`. However, with the `value="r-${value}"` template, the browser sends `r-SK` and the **equals** condition will not be met. If you need to send `r-SK`, enter this value directly in the **Allowed options** section. Then select the *Slovakia* option again in the existing conditions and save the changes.

The server will reject values for disabled select fields. The `disabled` attribute on `<fieldset>` also applies to fields inside it, except for the fields in the first `<legend>` element.

For `<option value="SK">Slovensko</option>`, send `SK`. If the `value` attribute is missing, send the option text. An option marked as `disabled` or an option in a disabled group `<optgroup disabled>` is invalid.

For the `<select multiple>` field, send the selected values as a string array, for example `["SK", "CZ"]`. After canceling the entire selection, send `[]`. The form will restore all selected options, including comma-separated values, when returning to the step. This applies to options written directly in the HTML as well as options generated via `${iterable}`.

For a single checkbox, send the exact value of the `value` attribute as a string. The standard type `suhlasPodmienky` expects `"true"`, the type `checkbox` uses the value set by the editor via `${value}`. If the `value` attribute is missing from the template, send `"on"`. Omit the unchecked field. For a required field, such a response will not pass validation.

If the definition of a confirmed step has changed, for example, the editor deleted a separate radio button, the service returns an HTTP 400 with code `FORM_STEP_UNCONFIRMED` and identifier `errorStepId`. The client saves the in-progress step and returns the visitor to the step, which they must confirm again.

## Data processed upon return

The **Back** button temporarily saves the values ​​of the current step to the HTTP session, separate from the confirmed responses. Incomplete values, hidden fields, canceled selections, and completed uploads are also preserved. This saving does not require successful validation and works even if field exit checking is disabled.

When returning to a step, the processed values ​​take precedence over older confirmed responses. Moving forward will check and confirm the values ​​of visible fields. If the temporary save fails, the current step remains open. Processed data is deleted when the form is completed, the attempt is finally terminated, or the session expires; it is not restored when the page is refreshed.

## Custom form processing

The multi-step form processor implements the [`FormProcessorInterface`](#formprocessorinterface) interface. WebJET CMS calls its methods when processing individual steps and when completing the form.

- When submitting a step, you can validate the entered values ​​in the `validateStep` method and assign an error message to a specific field.
- After successful validation and before saving the step, you can, for example, send a verification code in the `runStepInterceptor` method that the visitor will enter in the next step.
- When completing the form, you can use the `handleFormSave` method to ensure your own saving or send the data to CRM and specify whether WebJET CMS should also save it.

In the settings for a specific form, select the Java class implementing this interface in the **Form Handler** field.

The exception text `SaveFormException` remains in the server record. Submit instructions for correcting a specific field in the `errors` map. When the submission limit is exceeded or the attempts to enter the verification code are exhausted, the `POST /rest/v1/multistep-form/save-form` service returns a translated explanation in the `message` and `err_msg` fields. In the case of a temporary limit, the visitor can resubmit (`end_try=false`). After the verification attempts are exhausted, the filling is terminated (`end_try=true`).

## Adding a new form handler

To add a new form handler, we need to create a new class that meets the following conditions:

- implements the interface [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java), which defines mandatory methods for implementation.
- is notated using the annotation ```@Component``` or ```@Service```

An example of such an implementation is the class [FormEmailVerificationProcessor](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java).

```java
@Component
public class FormEmailVerificationProcessor implements FormProcessorInterface {
    //  ....
}
```

Each form handler created in this way is obtained in [FormSettingsService](../../../../../src/main/java/sk/iway/iwcm/components/form_settings/rest/FormSettingsService.java) and then offered in the editor for selecting the form handler.

## Interface `FormProcessorInterface`

The interface [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java) defines three methods.

- In `validateStep`, verify the data of the current step. You can edit the value format in `stepData`, as long as it does not change the result of the display conditions or field requirements. WebJET saves the edited value when you confirm the step.
- In `runStepInterceptor`, perform the operations necessary to continue with the form. WebJET calls this method after the current step has been successfully validated, before it is confirmed.
- In `handleFormSave`, perform operations that should only take place after all steps have been confirmed, including writing the result to the external system. The return value `true` enables subsequent standard saving in WebJET CMS, the value `false` skips it.

After successful execution of `validateStep` and `runStepInterceptor`, WebJET reevaluates field visibility, clears hidden responses, and verifies required fields, allowed options, and value format based on the current values in `stepData`. It does not repeat the CAPTCHA check or handler calls.

**If the selection affects the display or requirement of another field, prompt the visitor to correct the selection.** Changes to `stepData` will not be propagated to the fields in the browser on error. For example, if the handler overrides the country from `CZ` to `SK`, the server may request a region that remains hidden in the browser even with an error message.

In this example, the **Country** field offers Czech Republic and Slovakia, but the given request type requires Slovakia. In the `validateStep` method, assign an error to the visible **Country** field. Use the item identifier from the form editor (`krajina-1`) as the key in the `errors` map.

```java
if ("CZ".equals(stepData.optString("krajina-1"))) {
    errors.put("krajina-1", "Pre tento typ žiadosti vyberte Slovensko a vyplňte okres.");
    return;
}
```

WebJET will display a prompt for the country and `runStepInterceptor` will not be triggered for this submission. When the visitor selects Slovakia, the browser evaluates the display condition and makes the **District** field available.

When processing the next step, keep the confirmed responses in the HTTP session. Before finally saving them, WebJET will compare them again with the values ​​confirmed in each step. Also, changing the format of an earlier response can cause WebJET to reject the submission with HTTP 400. If the processor has already written the result to an external system during validation, this entry will remain there even after the form is rejected.

Store handler auxiliary data under its own keys. If you only need it between the last step validation and `handleFormSave`, the attributes of the current HTTP request are sufficient. You can format the values ​​to be output in `handleFormSave`.

All three methods receive a parameter `formName` followed by `FormSettingsEntity formSettings`. These are settings already loaded for the form being processed and the current domain; you don't need to search for them by name again in the validator.

```java
@Override
public void validateStep(String formName, FormSettingsEntity formSettings,
        FormStepEntity stepEntity, JSONObject stepData,
        HttpServletRequest request, Map<String, String> errors) throws SaveFormException {
    String expectedValue = formSettings.getFieldA();
    if (Tools.isNotEmpty(expectedValue) && !expectedValue.equals(stepData.optString("reference"))) {
        errors.put("reference", "Zadaná referencia nezodpovedá nastaveniu formulára.");
    }
}

@Override
public void runStepInterceptor(String formName, FormSettingsEntity formSettings,
        FormStepEntity stepEntity, JSONObject stepData,
        HttpServletRequest request, Map<String, String> errors) throws SaveFormException {
    // Use the provided settings when processing the submitted step.
}
```

**Breaking change:** custom implementations of `validateStep` and `runStepInterceptor` must add the second parameter `FormSettingsEntity formSettings` and recompile. Old signatures are not supported. Signature `handleFormSave` is unchanged.

More detailed information about the functioning of individual methods and their parameters is described directly in the file.

!>**Warning:** The [MultistepFormsService](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/rest/MultistepFormsService.java) class takes care of loading and calling individual methods of the form handler (if defined).
