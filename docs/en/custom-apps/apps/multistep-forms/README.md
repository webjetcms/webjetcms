# Multi-step forms

## Custom form processing

A custom processor allows you to verify data at each step, send a verification code to the visitor, or write data to a CRM after the form is completed.

WebJET CMS calls the handler when a step is submitted. It does not call it when [validating after leaving a field](../../../redactor/apps/multistep-form/README.md#validating-after-leaving-a-field) or when [returning to the previous step](../../../redactor/apps/multistep-form/README.md#returning-to-the-previous-step). It stores the processed data in the HTTP session separately from the confirmed responses.

## Restoring work-in-progress data

When returning with the **Back** button or when automatically returning to correct an earlier step, `save-draft` saves the entire step in progress without validation. Saving the draft does not confirm the step.

The response `get-step` contains the flag `lastStep`. Only if it has the value `false`, the browser will append the processed values of the conditionally hidden fields to the responses in `POST /rest/v1/multistep-form/save-form` when passing forward. The object `draftValues` will be omitted when the form is finally submitted or when communicating with an older server.

The keys in `draftValues` are item identifiers without an instance prefix. The value is a string or array of strings. For example, after deleting a contact, deselecting services, and changing transport, the request may have the following body.

```json
{
  "doprava-true": "Osobný odber",
  "draftValues": { "kontakt-1": "", "sluzby-1": [] }
}
```

The server strips `draftValues` before evaluating the conditions, validating, and calling the handler. After successfully confirming the step, it keeps in the draft only those of the attached values that belong to hidden fields according to the form rules. As with the rollback, it skips the CAPTCHA and removes disallowed HTML from the formatted text.

For separate radios with a common name, the confirmed visible option takes precedence. Both an empty string and an empty option field will overwrite the old data. If the client omits the value of the hidden field, the original concept will be preserved.

When loading a step via `get-step`, the value from `draftValues` takes precedence over `savedValues` and the value in HTML. When a visible field is confirmed, its draft, if any, is also updated according to the processing result, including trimming of spaces. Item tags and conditions in subsequent steps use only confirmed responses. After the attempt is completed or definitively terminated, the server deletes the drafts.

## Adding a new processor

1. Create a public class that implements [`FormProcessorInterface`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java) and has a public parameterless constructor.
2. Annotate it with `@Component` or `@Service` and place it in a package that [Spring searches](../../spring-config/README.md#spring-configuration). This will make the class appear in the handlers menu.
3. In [form settings](../../../redactor/apps/form/README.md#tab---advanced) on the **Advanced** tab, select a class in the **Form Handler** field.

Each time a step is submitted, [`MultistepFormsService`](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/rest/MultistepFormsService.java) creates a new instance directly via the parameterless constructor. Spring does not inject dependencies into it via `@Autowired`. Store data needed between steps in the HTTP session under your own keys.

## Interface `FormProcessorInterface`

All three methods receive the form settings for the current domain in the `formSettings` parameter. If your implementation still uses the older method signatures `validateStep` and `runStepInterceptor`, add the `FormSettingsEntity formSettings` parameter after `formName` and recompile the class.

### Step validation – `validateStep`

Validate only the fields of the current step. Use the **Form Item Identifier** from the editor as the key in the `JSONObject stepData` object. For select fields, count both the string and the array of strings (`JSONArray`). Even the single selected option can be of the form `"SK"` or `["SK"]`.

The map `errors` may already contain errors from the standard validation. Insert your own message under the identifier of the visible field that the visitor should correct. If the editor has set a **Custom error message** for the field, WebJET CMS will display it instead of the message from `errors`. The exception text `SaveFormException` will remain in the record on the server.

The `save-form` and `validate-field` responses retain localized messages in the `fieldErrors` map. In the case of a standard error, `fieldErrorDetails` may contain `type` with the value `required`, `invalidOption` or `format` under the same identifier. If an empty required field did not pass the regular expression, `remaining` contains a message in case the format of the filled value remains to be verified after the obligation has expired. For the editor's own message, the same text is used in `remaining`.

If the handler adds or changes a message in `errors`, the browser has no information about the reason for the error. Therefore, when changing a selection or obligation, it will leave it until the next validation. When hiding the entire field, it will also remove its message.

### Processing before confirming step – `runStepInterceptor`

If the map `errors` is empty after validation, WebJET CMS calls `runStepInterceptor`. Here you can, for example, [send a verification code](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java), which the visitor will enter in the next step.

If both methods finish without errors, WebJET CMS re-evaluates the conditions according to the current values in `stepData`, clears hidden field responses, and checks required fields, allowed options, and value format. It does not repeat the CAPTCHA check or handler calls. It saves the modified values when confirming the step.

### Save form – `handleFormSave`

Do not change the confirmed responses in the HTTP session. WebJET CMS will check them again before completing the form and may reject the submission if changed. You can read the field value via `request.getSession().getAttribute(MultistepFormsService.getSessionKey(formName, request) + "_" + itemFormId)`.

Format and send the data for the external system only in `handleFormSave`. WebJET CMS will call this method after confirming all steps. Return `true` if WebJET CMS should also save the data afterwards, or `false` if saving it yourself is enough.

## Saved values of a group of checkboxes

When reading `forms.data` directly, separate the items by `|` and the identifier from the value by the first `~`. For `checkboxgroup`, split the value by commas before decoding the entities. If the value is encrypted, first decrypt the entire contents of the field.

| Selection | Writing to `forms.data` without encryption |
| --- | --- |
| One option `A,B` | `baliky~A&#44;B` |
| Two options `A` and `B` | `baliky~A,B` |
| Two options `A,B` and `C` | `baliky~A&#44;B,C` |
| Literal text `&#44;` | `baliky~&amp;#44;` |

`SaveFormService` uses the exact values confirmed in the session. After HTML filtering, it writes the comma in the option as `&#44;`. The `|` character is stored as `&#124;` and in the unencrypted value, `~` is stored as `&#126;`. Decode the delimiters in each option only once, before processing `&amp;`. The concatenated text is preserved for [conditions](../../../redactor/apps/multistep-form/README.md#evaluating-rules), the handler, and text outputs.

If the exact values in the session are missing or if their combination does not produce a current answer, the original text is saved. Older records are not overwritten. It is not possible to determine from the original `baliky~A,B` entry whether the visitor selected one or two options. Statistics will process it as two options even in a period that contains answers from both versions. The saved HTML may contain the selected fields, but may not contain their submitted values.

## Implementation example

If changing the value in `stepData` would affect the display or obligation of another field, ask the visitor to correct it via `errors`.

In the example, an application can only be submitted for Slovakia. In the first step, the mandatory field **District** is displayed only after Slovakia is selected in the **Country** field (`krajina-1`). If the processor himself changed the country to `SK`, the **District** field would remain hidden in the browser, even with an error message.

```java
package sk.example.forms;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.stereotype.Component;

import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepEntity;
import sk.iway.iwcm.components.multistep_form.support.FormProcessorInterface;

@Component
public class CountryProcessor implements FormProcessorInterface {
    private static final String COUNTRY = "krajina-1";

    @Override
    public void validateStep(String formName, FormSettingsEntity formSettings,
            FormStepEntity stepEntity, JSONObject stepData,
            HttpServletRequest request, Map<String, String> errors) {
        if (stepEntity.getCurrentPosition() != 1 || errors.containsKey(COUNTRY)) return;

        Object country = stepData.opt(COUNTRY);
        if (country instanceof JSONArray values && values.length() == 1) {
            country = values.get(0);
        }
        if (!"SK".equals(country)) {
            errors.put(COUNTRY, "Pre tento typ žiadosti vyberte Slovensko a vyplňte okres.");
        }
    }

    @Override
    public void runStepInterceptor(String formName, FormSettingsEntity formSettings,
            FormStepEntity stepEntity, JSONObject stepData,
            HttpServletRequest request, Map<String, String> errors) {
        // No action is needed between steps.
    }

    @Override
    public boolean handleFormSave(String formName, FormSettingsEntity formSettings,
            Integer iLastDocId, HttpServletRequest request) {
        return true;
    }
}
```
