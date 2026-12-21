# Form easily

The form application is easy to use for creating forms. The advantage is the simplicity of creating a form by simply inserting prepared input fields with the option of entering a different field name, marking the obligation to fill in and setting the explanatory text (```tooltip```). The form author does not have to deal with the output HTML format, it is prepared according to the website design for individual types of input fields.

## Basic

The following values ​​need to be set for the form.

- **Unique form name** - the entered form name should be unique for the entire website, the form will be saved in the Forms application under this name.
- **Recipient email address** - a list of email addresses separated by commas to which the completed form should be sent.
- **Line view** - form fields will be displayed in a row next to each other (otherwise each field is on a new line). To create a new line, insert the New Line field into the form.
- **Text at the beginning of the email** - text that will be added to the email before the form fields.
- **Text at the end of the email** - text that will be added to the email after the form fields.
- **Send email as plain text** - if checked, the email is sent as an unformatted text version (in the field name:value format), otherwise it is sent as formatted HTML text as displayed on the web page.
- **Add technical information** - if you check this box, technical information (page name, page address, date and time of sending, browser information) will be added to the email.

![](editor-dialog-basic.png)

By default, form fields are displayed one below the other:

![](formsimple.png)

When you select the Row view option, fields can be displayed in a row next to each other. To create a new row, insert the **New Row** field into the form:

![](formsimple-rowview.png)

## Advanced

The Advanced tab contains advanced settings that are not mandatory.

- **Encryption key** - if you want to encrypt the form values, you can enter [encryption key](../../admin/README.md#header).
- **Email copy recipient** - a list of email addresses separated by commas to which a copy of the email should be sent.
- **Blank recipients** - a comma-separated list of email addresses to which a blind copy of the email should be sent.
- **Email subject** - email subject. If not filled in automatically, it will be used according to the website.
- **Redirect after filling** - url address to which the redirect should be performed after saving the form. If not specified, it will redirect to the original page.
- **Redirect after error** - url address to which to redirect if the form fails to submit. If not specified, the same value as **Redirect after completion** will be used.
- **Redirect method** - type of redirection after form processing.
  - If no value is specified, the form will be processed and then redirected to the specified page with the set submission status parameter (e.g. `formSend=true`).
  - The value ```forward``` means that an internal redirect will be performed to the target page. The target page thus has access to identical parameters as the form and can perform an additional action. Since this is an internal redirect, the value ```/formmail.do``` will remain in the browser address bar.
  - The value ```addParams``` will redirect to the target page with the addition of individual parameters to the URL. In this case, the browser will perform the redirect and the address of the target page will remain in the address bar. However, since the parameters are added to the URL, their number is limited by the length of the URL, which is 2048 characters by default.
- **Doc id notification for user** - if set to the docId value of a web page, then after successfully saving the form, an email with the text of the given web page is sent to the visitor's email (from the field named `email / e-mail`). This can be, for example, a thank you for filling out the form, or further instructions on how to proceed. You insert the value from the form into the page as the expression `!field-name!`, which is the value in the `name` attribute of the form field.
- **Doc id of the page with the email version** - doc ID of the page with the email version. The system needs the page to be able to generate the email form. If the value `none` is entered, the web page designation for the email will not be used. If the value is not entered at all, the value entered by the ```useFormDocId``` parameter will be used. The value is useful if you have one contact form on all pages, inserted e.g. in the footer. When generating the email, the code of the page itself is used as the code, but the form is not located there. This way, it is possible to tell it to use a different page for the email.
- **Doc id of the page where the form is located** - the page where the form is located. It is necessary to fill in if the form is inserted, for example, in the footer of the page and the system needs to know from which page to load the form data when submitting it.
- **Interceptor before sending email** - the value is the name of a class that **must implement the interface ```AfterSendInterceptor```**. After sending the email, the code from this class will be executed.

![](editor-dialog-advanced.png)

## Items

In the items tab, you can add/edit/duplicate form fields, move the order of fields (using drag & drop), or delete form fields.

![](editor-dialog-items.png)

When creating or editing form items, you can select one of the predefined field types from the Field Type drop-down box. Based on the type you select, additional options will appear to allow you to edit its properties:

- **Name** - represents the name of the form field (display name), if left blank the name from the Field type drop-down menu will be used. For information fields (labels), enter the text you want to display.
- **Value** - pre-filled value that will be displayed in the field when it is loaded.
- **Placeholder text** - for standard text fields, represents the placeholder text value (```placeholder```) that will be displayed when the field is empty.
- **Required field** - checking the field will mark it as required for submitting the form.
- **Tooltip** - if you enter a value, a tooltip will appear next to the field name with the text entered in this field. The display method depends on the website design (typically requires [FontAwesome](https://fontawesome.com) support to display the icon).

![](editor-dialog-items_edit_1.png)

The title and tooltip support single-line formatted text. Using the **Edit HTML Code** button, you can use the `a`, `span`, `strong`, `em`, `u`, `s`, `sub` and `sup` elements with the `data-*` and `aria-*` attributes, for example `<span role="button" tabindex="0" data-a11y-dialog-show="podmienky">Podmienky súhlasu</span>`. Attributes, including empty values, are preserved even after saving and reopening the item. Links also retain the specified CSS class. Opening and controlling the modal window must be provided by the website script. The editor converts headings, lists and line breaks to a single line.

**Note:** if the **Value** field is empty and text is entered in the **Placeholder text** field, the field name will not be displayed separately when the form is displayed on the web page, but only as placeholder text. This allows you to create a smaller form in terms of its space on the web page.

For **field groups (e.g., a group of selection or checkbox fields)**, a list of options is defined in the Value field. The character ```|``` is searched for as an option separator, if not found, the character ```,``` is searched for, if not found, a space is used. So you can enter e.g. ```Slobodný,Ženatý,Rozvedený```, or if you need to enter a comma in the option, use the separator ```|``` as ```Predjedlo|Polievku|Hlavné jedlo|Koláč, kávu``` (the option ```Koláč, káva``` will be one item).

For **Select list - select** it is also possible to enter different text for the displayed information and the selected value. The displayed text and the value are separated by the ```:``` character. Example: ```Pomaranč:orange,Jablko:apple``` displays a selection field (select) with the text values ​​Orange or Apple, but when selected, the value ```orange``` or ```apple``` is stored in the form.

![](formsimple-radiogroup.png)

## Information for web designers

The HTML code for displaying fields and forms is defined in Settings-Text Editing. Text keys have the prefix ```components.formsimple.```.

![](formsimple-wysiwyg.png)

The basic form code is in the keys:

- ```components.formsimple.form.start``` - ​​HTML code for the beginning of the form (opening form tag)
- ```components.formsimple.form.end``` - ​​HTML code for the end of the form (closing form tag)
- ```components.formsimple.requiredLabelAdd``` - ​​text that will be added to the label element text for a required field (typically the * character)
- ```components.formsimple.tooltipCode``` - ​​HTML code for generating ```${tooltip}``` replacement
- ```components.formsimple.techinfo``` - ​​HTML code for generating technical information in an email

You define individual items using keys:

- ```components.formsimple.label.NAZOV``` - ​​item name (typically the value of the label element)
- ```components.formsimple.input.NAZOV``` - ​​HTML code of the item
- ```components.formsimple.hide.NAZOV``` - ​​list of fields that will not be displayed for this item in the administration (possible values: label, required, tooltip, placeholder)
- ```components.formsimple.firstTimeHeading.NAZOV``` - ​​title above the field, displayed only the first time a field with this name is displayed (used for selection and checkbox fields)

Example:

```properties
//najjednoduchsi typ pola
components.formsimple.label.meno=Meno
components.formsimple.input.meno=<div class="form-group"><label for="${id}">${label}${tooltip}</label> <input class="${classes}form-control" data-name="${labelSanitized}" id="${id}" name="${id}" placeholder="${placeholder}" type="text" maxlength="20" />${cs-error}</div>

//pole, ktoremu sa nezobrazi moznost zadat ze sa jedna o povinne pole (moznost .hide)
components.formsimple.label.popiska=Popiska (info text)
components.formsimple.input.popiska=<div class="form-group"><label for="${id}">${label}${tooltip}</label></div>
components.formsimple.hide.popiska=required

//ukazka pouzitia nadpisu nad vyberovym polom, hodnota .firstTimeHeading sa zobrazi len pred prvym polom
components.formsimple.label.radio=Výberové pole
components.formsimple.input.radio=<div class="form-check"><input class="${classes}form-check-input" data-name="${labelSanitized}" id="${id}" name="${id}" type="radio" value="${value}"/> <label for="${id}" class="form-check-label">${value}${tooltip}</label> ${cs-error}</div>
components.formsimple.firstTimeHeading.radio=<div class="form-group mt-3 mb-0"><label class="first-time">${label}</label></div>
components.formsimple.hide.radio=placeholder

//ukazka pouzitia ${iterable} pre vypis zoznamu vyberovych poli. Z pola Hodnota sa vytvori zoznam, ako oddelovac sa hlada znak | ak sa nenajde pouzije sa , a ak sa ani ta nenajde pouzije sa ako oddelovac medzera
//v kluci components.formsimple.iterable.radiogroup sa definuje HTML kod opakovaneho zaznamu, ten sa vlozi na miesto ${iterable}
components.formsimple.label.radiogroup=Skupina výberových polí
components.formsimple.input.radiogroup=<div class="form-group"><label for="${id}">${label}${tooltip}</label>${iterable} ${cs-error}</div>
components.formsimple.iterable.radiogroup=<div class="form-check"><input class="${classes}form-check-input" data-name="${labelSanitized}" id="${id}-${counter}" name="${id}" placeholder="${placeholder}" type="radio" value="${value}"/> <label for="${id}-${counter}" class="form-check-label">${value}</label></div>
components.formsimple.hide.radiogroup=placeholder

//ukazka pouzitie ${iterable} pre vypis SELECT pola
components.formsimple.label.select=Výberový zoznam - select
components.formsimple.input.select=<div class="form-group"><label for="${id}">${label}${tooltip}</label><select name="${id}" id="${id}" class="form-control form-select">${iterable} </select>${cs-error}</div>
components.formsimple.iterable.select=<option value="${value}">${value-label}</option>

//example of wysiwyg/cleditor - it must contains class ending formsimple-wysiwyg to render cleditor on page
components.formsimple.label.wysiwyg=Formátované textové pole
components.formsimple.input.wysiwyg=<div class="form-group"><label for="${id}">${label}${tooltip}</label> <textarea class="${classes}form-control formsimple-wysiwyg" data-name="${labelSanitized}" id="${id}" name="${id}" placeholder="${placeholder}">${value}</textarea>${cs-error}</div>
components.formsimple.hide.wysiwyg=placeholder
```

If the template for a single checkbox or radio uses `value="${value}"` or `value="${valueSanitized}"`, the [multistep form](../multistep-form/README.md) editor requires a **Prefilled value**. Therefore, leave the `value` field available in the `components.formsimple.hide.NAZOV` key. If the value should be hidden from the editor, set it directly in the template, for example `value="true"` as in the terms and conditions agreement.

!>**Warning for multi-step forms:** a custom definition `components.formsimple.input.NAZOV` that contains a native element `<input type="file">` will not work. File uploads are only supported using the `Dropzone` component.
The following tags can be used in the code, which will be replaced when the form is displayed:

- ```${formname}``` - ​​form name without spaces, diacritics, in lowercase, used for form element in name attribute (it should still start with formMail for use in standard validation mechanism)
- ```${savedb}``` - ​​same value as ```formname```, used for clarity in the form submission URL
- ```${id}``` - ​​Element ID generated from its name (Value field in administration), without spaces, diacritics, in lowercase letters
- ```${itemId}``` - ​​item identifier within the rendered form
- ```${stepId}``` - ​​multi-step form step identifier; for easy forms the value is empty
- ```${label}``` - ​​text for label element, value from name field in administration
- ```${labelSanitized}``` - ​​text for label element, value from name field in administration, special characters modified so it can be used in HTML attribute
- ```${hint}``` - ​​HTML content of the **Help** field of a multi-step form item. It is inserted after the field name in `<div class="form-hint">${hint}</div>`. If help is not specified, the tag is replaced with empty text.
- ```${value}``` - ​​text from the value field in the administration
- ```${valueSanitized}``` - ​​field value edited without spaces, diacritics and special characters for use in HTML attribute
- ```${placeholder}``` - ​​placeholder text, displayed when the field has an empty value
- ```${classes}``` - ​​additional CSS styles, currently ```required``` if checked Required field in administration
- ```${tooltip}``` - ​​HTML code for tooltip, value from Tooltip field in administration
- ```${tooltipId}``` - ​​unique and HTML attribute-safe tooltip ID, designed to link the control to the tooltip content
- ```${cs-error}``` - ​​generated HTML code for error message
- ```${iterable}``` - ​​a repeating list of fields (e.g. a group of selection fields) is inserted at the specified location, with the code that is repeated being defined by the key ```components.formsimple.iterable.MENO_POLA```
- ```${counter}``` - ​​sequence number for a repeating record, needed to set the unique ```id``` and ```for``` attributes
- ```${value-label}``` - ​​text value (label) for a repeating record, if it contains a different value for ```value``` and for ```label``` (e.g. in the ```option``` tag). The user enters possible values ​​as ```label:value```, i.e. as ```Pomaranč:orange,Jablko:apple``` to display the listed options.
- ```{enumeration-options|ID_CISELNIKA|MENO_VALUE|MENO_LABEL}``` - ​​connection to get a list of ```option``` values ​​from the codebook application. The codebook ID, column name for the value, and column name for the text are specified.

!> If a selection in a multistep form affects the display or requirement of another field, leave `value="${value}"` in the template. For example, when selecting *Slovakia*, the [condition editor](../multistep-form/README.md#how-to-create-condition) stores its value as `SK`. However, with the `value="r-${value}"` template, the browser sends `r-SK` and the **equals** condition will not be met. If you need to send `r-SK`, set this value directly in the **Allowed options** section. In existing conditions, reselect *Slovakia* and save the changes.

### Fields from form settings

You can also use saved form settings in the HTML translation keys via `${settings.NAZOV_POLA}` tags. They are easily accessible in the Form, including multi-step forms, in the item preview in the administration, and in the form's email form.

| Brand | Value |
| --- | --- |
| `${settings.fieldA}` to `${settings.fieldF}` | Optional fields A–F from the form settings. |
| `${settings.formName}` | The stored form name; unlike `${formname}`, it is not converted to an HTML identifier when replaced. |
| `${settings.recipients}` | Recipients' email addresses. |
| `${settings.ccEmails}` | Email addresses of copy recipients. |
| `${settings.bccEmails}` | Email addresses of hidden recipients. |
| `${settings.replyTo}` | Email addresses for response. |
| `${settings.subject}` | Email subject set. |
| `${settings.forward}` | Redirect URL after successful submission. |
| `${settings.forwardFail}` | Redirect URL after an error. |
| `${settings.maxSizeInKilobytes}` | Maximum size of a single file in KB. |
| `${settings.maxCombinedSizeInKilobytes}` | Maximum total file size in KB. |
| `${settings.allowedExtensions}` | Set list of allowed extensions. |
| `${settings.pictureHeight}` | Maximum image height in pixels. |
| `${settings.pictureWidth}` | Maximum image width in pixels. |
| `${settings.formAddClasses}` | Additional CSS classes for the form. |
| `${settings.rowView}` | Saved display setting in line as `true` or `false`. |
| `${settings.emailTextBefore}` | The text before the email content may contain HTML. |
| `${settings.emailTextAfter}` | The text behind the email body may contain HTML. |

The fields **A–F**, **Text before email**, and **Text after email** are inserted as HTML without escaping. Both email texts support HTML even when inserted normally before and after the email content. The other settings are escaped for HTML text and quoted attributes. The tags are not intended for direct insertion into JavaScript or CSS. Use HTML-enabled fields in places intended for HTML content, not as attribute values.

Example of a custom information field if optional field A contains `<strong>Pokyny k vyplneniu</strong>`:

```properties
components.formsimple.label.pokyny=Pokyny
components.formsimple.input.pokyny=<div class="form-instructions">${settings.fieldA}</div><p>Povolené prípony: ${settings.allowedExtensions}; maximálna veľkosť súboru: ${settings.maxSizeInKilobytes} kB.</p>
```

You can also add tags to the existing form start code, for example as the `data-form-name="${settings.formName}"` attribute, or insert `<div class="form-intro">${settings.fieldB}</div>` after the opening `<form>`. Keep the original template attributes and scripts. For an Easy Form, this is the key `components.formsimple.form.start`, for a multi-step form, it is `components.multistep.form.start`.

The same tags work in the form footer, tooltip templates, first field titles, repeated items `${iterable}`, and technical information `components.formsimple.techinfo`. In a multi-step form, they are also available in the HTML wrappers of steps and rows, the step title, the Back button, and the loading indicator.

Stored values ​​are used. Empty or missing settings are replaced with an empty string; for example, the default email subject or fallback redirect on error are not calculated. Unknown tags are left unchanged. The replacement is not recursive: if the value of field A contains `${settings.fieldB}` or `${id}`, this expression is left literal.

By using the tag, you insert a value into the resulting HTML available to the visitor. This also applies to email addresses, including `${settings.bccEmails}` ; this allows the hidden email recipient to be published on the page. Only the specified settings are available, not the encryption key or internal entity data.

### Custom HTML tooltip code

You can edit the HTML code of the tooltip in the project with the translation key `components.formsimple.tooltipCode`. Its value includes the tags `${tooltipId}`, `${id}`, `${itemId}`, `${stepId}`, `${label}`, `${labelSanitized}`, `${value}`, `${valueSanitized}`, `${placeholder}` and `${classes}`. The tag `${label}` in this key contains the text from the **Tooltip** field, not the name of the form field.

To accessibly and unambiguously link the control to the tooltip content, use the same `${tooltipId}` value in the `aria-describedby` attribute of the control and in the `id` attribute of the element with `role="tooltip"`. Do not manually create an ID from only `${id}`, `${itemId}`, or `${stepId}`, as they may not be unique on their own when the form is submitted repeatedly.

Example:

```properties
components.formsimple.tooltipCode=<button type="button" class="info-tooltip" data-tooltip-trigger="true" aria-describedby="${tooltipId}" aria-owns="${tooltipId}"><svg class="icon info-tooltip__icon" aria-hidden="true"><use xlink:href="/sprite.svg#assistance"></use></svg><span class="sr-only">Info</span></button><span id="${tooltipId}" class="tooltip" role="tooltip" hidden="" data-tooltip="true"><span class="tooltip__arrow"> </span><span class="tooltip__dialog">${label}</span></span>
```

The `aria-describedby` attribute is crucial for the descriptive binding of the tooltip, the value of which must correspond to the `id` element with the tooltip content.

The tooltip value is only substituted once. If the tooltip text itself contains an expression like `${id}`, it will remain displayed verbatim and no further substitution will be performed on it.

In the email view, the value of the tooltip field is replaced with a blank character (so that there is no unnecessary non-functional tooltip in the email).

### HTML code for buttons

You can edit the HTML code of the buttons in [multistep forms](../multistep-form/README.md) in the **Settings → Text Editing** section. You can customize the appearance of the buttons to your website design by changing the CSS classes or adding an icon.

#### Continue or submit button

The key `components.multistep.form.end` contains the HTML code for the button to go to the next step and, in the last step, to submit the form. The default part of the value that determines the appearance of the button is:

```html
<button type="submit" class="btn btn-primary mt-3" name="saveForm">${submitButtonText}</button>
```

The `${submitButtonText}` tag will be replaced with the text set in the current step. If no text is specified, the `components.multistep.form.next_step` translation will be used (**Go to next step**) or in the last step `components.multistep.form.save_form` (**Submit form**).

When changing the appearance, keep the `type="submit"`, `name="saveForm"`, and `${submitButtonText}` tags. The key also contains the `{tech-info}` tag for technical information, the `</form>` closing tag, and the script to initialize the tooltips. Leave these parts; when editing the button, change only its HTML code.

#### Previous step button

The HTML code for the **Back** button is set via the `components.multistep.form.back_button` key. The button appears from the second step; it is not inserted into the email form.

The following tags are available in the key value:

- `${previousStepId}` - ​​ID of the previous step.
- `${backButtonText}` - ​​button text set in the current step, or default translation `components.multistep.form.back_step`. The text is escaped before being inserted into HTML.

Default code:

```properties
components.multistep.form.back_button=<button type="button" class="btn btn-outline-secondary mt-3 me-2" data-multistep-back-step="${previousStepId}">${backButtonText}</button>
```

When changing the appearance, keep `type="button"` and the `data-multistep-back-step="${previousStepId}"` attribute, which is used to return to the previous step.

### Dial connection

You can easily connect a selection field (`select`) to a dial pad:

```html
<div class="govuk-form-group">
  <label for="${id}" class="govuk-label govuk-heading-m">${label}</label>
  ${tooltip} ${cs-error}
  <select name="${id}" id="${id}" class="form-control form-select govuk-select">{enumeration-options|${value}|value|label_sk}</select>
</div>
```

using the expression `{enumeration-options|ID_CISELNIKA|MENO_VALUE|MENO_LABEL}`, `<option>` elements are created, and when inserting the field, the user enters the codebook type ID (e.g. 4) in the value in the form field dialog box. This is replaced by `${value}` in the expression and the system reads the values ​​for `<option value="value">label_sk</option>` from the given codebook. The codebook must have defined fields `value` with the value and `label_sk` with the text. If you use the form in multiple languages, you can also have fields `label_en,label_cs` and use the correct values ​​in the translation key in each language instead of `label_sk`.

Of course, you can also create fields directly linked to a specific code type (in example 4), in which case you will not use the value `${value}` but the directly entered ID in the translation key. Then the user does not have to enter anything when adding the field:

```html
<div class="govuk-form-group">
  <label for="${id}" class="govuk-label govuk-heading-m">${label}</label>
  ${tooltip} ${cs-error}
  <select name="${id}" id="${id}" class="form-control form-select govuk-select">{enumeration-options|4|value|label_sk}</select>
</div>
```
