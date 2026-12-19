# Multi-step forms

## Custom form processing

A custom processor allows you to verify data at each step, send a verification code to the visitor, or write data to a CRM after the form is completed.

WebJET CMS calls the handler when a step is submitted. It does not call it when [validating after leaving a field](../../../redactor/apps/multistep-form/README.md#validating-after-leaving-a-field) or when [returning to the previous step](../../../redactor/apps/multistep-form/README.md#returning-to-the-previous-step). It stores the processed data in the HTTP session separately from the confirmed responses.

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

### Processing before confirming step – `runStepInterceptor`

If the map `errors` is empty after validation, WebJET CMS calls `runStepInterceptor`. Here you can, for example, [send a verification code](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java), which the visitor will enter in the next step.

If both methods finish without errors, WebJET CMS re-evaluates the conditions according to the current values in `stepData`, clears hidden field responses, and checks required fields, allowed options, and value format. It does not repeat the CAPTCHA check or handler calls. It saves the modified values when confirming the step.

### Save form – `handleFormSave`

Do not change the confirmed responses in the HTTP session. WebJET CMS will check them again before completing the form and may reject the submission if changed. You can read the field value via `request.getSession().getAttribute(MultistepFormsService.getSessionKey(formName, request) + "_" + itemFormId)`.

Format and send the data for the external system only in `handleFormSave`. WebJET CMS will call this method after confirming all steps. Return `true` if WebJET CMS should also save the data afterwards, or `false` if saving it yourself is enough.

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
