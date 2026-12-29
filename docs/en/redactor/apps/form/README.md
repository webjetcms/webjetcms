# List of forms

The Forms application is used for advanced form management. Every website can contain a form that a visitor fills out. These can be job applications, requests for more detailed information, and the like.

Forms can be sent to an email address, and the form looks the same in the email message as on the website, and can be printed and processed further.

In addition, all forms are saved in the database and can be accessed at any time in the Web JET administration area. Form items can be sorted by any column and exported to MS Excel.

If you have permission to edit only selected pages or folders, access to a multi-step form is determined by the page of the last submission. Before the first submission or if the page ID is missing from the last response, you will see the form if you can edit at least one page on which it is embedded.

As an author, you can edit a new form or a copy of it immediately after it is created, before it is inserted on the page. This right applies as long as the form has no responses.

![](detail.png)

The form list also shows a Completion Duration column for [multistep forms](../multistep-form/README.md), which shows how long it took a user to complete the form (the time from when it was viewed to when it was submitted).

By clicking the eye icon, you can view the form as it appears on the website and print it.

In the form editor, you can change the note field (in which you can record the processing/status of the form). Individual completed fields are read-only, they cannot be changed after submission. The Form Items tab contains the individual items of the completed form, while the Personal Data, Contact Data and Optional Fields tabs contain the data of the user who submitted the form (if they were logged in when submitting it).

![](detail-editnote.png)

Deleting all submitted records in a form detail does not delete its definition, settings, or items.

The **Delete** button in the form list will delete submitted records. If the form is used by a web page with display enabled or contains data in the archive, its settings, steps, items, and conditions will be preserved.

If the form is not used by any displayed page and has no data in the archive, it will be deleted in its entirety, including settings, steps, items, and conditions. A notification will confirm the complete deletion.

Deleting a form from the archive list only removes its archive records. Settings and items are preserved if the form remains in the active list or is used by a displayed page.

## Create a form

The easiest way to create a form is to click the Add icon and set its basic parameters in the Basic tab. This will create a new form of type [Multistep form](../multistep-form/README.md). You can then add individual form items (text fields, checkboxes, selection fields, etc.) to the form by clicking on the name of the created form in the table and going to the [Form items](../multistep-form/README.md) tab.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/XRnwipQ-mH4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

### Duplicating a form

You can duplicate a selected multi-step form in the forms list. When duplicating, enter a new, unique name for the form. Its settings, all steps, and form items are copied to the new form; the original submitted records are not copied.

### Basic tab

![](edit-tab-basic.png)

- **Form name** - unique name of the form.
- **Recipient email address** - list of email recipients. Can contain multiple recipients separated by commas.
  - **Warning:** To prevent emails from being sent through the system to foreign addresses (`mail relay server`), the system checks whether the entered target email address is in the body of the original page or in the form settings. Therefore, if you are changing the email address dynamically, it must be in the body of the page where the form is inserted.
- **Form Type** - specifies the detected form type, according to which the available setting options will be displayed. For new forms, the type is always set to Multi-step form.

It is possible to set additional optional parameters for the form that will affect its processing.

### Tab - Settings

![](edit-tab-settings-basic.png)

- **Redirect after filling** - url address to which the redirect should be performed after saving the form. If not specified, it will redirect to the original page.
- **Error Redirect** - the page the visitor will see if the form fails to submit.
  In the classic form, you can specify a local path for both redirects, for example `/dakujeme/`, or an address on an [allowed external domain](../../../install/config/README.md#allowed-domains-for-redirects). When redirecting to an external page, WebJET will only add the submission status to the specified address. If the path is empty or invalid, the visitor will be returned to the original page or the homepage of the website after a normal submission.
- **Show content without redirection** - for a multi-step form, after successful submission, it displays the content of the website from the **Redirect after completion** or **Redirect after error** field instead of the default message. The visitor remains on the same URL address. If they do not have permission to view this website, the form is submitted and the default message about successful submission is displayed. It is disabled by default. When enabled, the **Redirect after completion** field is mandatory.
- **Save copy as PDF** - if set to `true`, then after saving the form, the system will also generate its PDF version in the ```/WEB-INF/formfiles/ID_FORMULARU_pdf.pdf``` directory, where the value of ```ID_FORMULARU``` is the ```id``` form in the database.
- **Allow only one submission** - if a user is logged in and this field is set to the value ```true```, then if the user has already submitted the form, the system will not allow them to submit it again. This way, the form will only be found in the database from one user once.
- **Overwrite older submission** - if a user is logged in and this field is set to ```true```, then if the user has already submitted the form, its value will be overwritten by the new version. This way, the form will only be present in the database once for one user.
- **Require email confirmation** - activates [email address confirmation] mode(#email-address-confirmation-settings).
- **Send form as an attachment to an email** - when enabled, the form will be attached to the email as an HTML attachment.
  - **Form attachment name** - the name of the attachment in HTML format.
- **Encryption key** - public key for encrypting the values ​​and HTML form of the submitted form in the database. Creating a key pair, setting up and decrypting data is described in [Form encryption](encryption.md). The sent email and generated PDF copy contain readable filled values.
- **Doc id of the page where the form is located** - doc ID of the page where the form is located. By default, the system tries to determine this page based on ```refereru```, or the last viewed page in `session`. For precise determination, this value can be entered. If it is not entered, WebJET will automatically fill it in when the form is displayed.
- **Doc id notification for user** - if set to the value of a web page, then after successfully saving the form, an email with the text of the given web page is sent to the visitor's email (from the email / e-mail field). This can be, for example, a thank you for filling out the form, or further instructions on the procedure.
- **Doc id of the page with the email version** - doc ID of the page whose content will be used to create the email version of the form. If the value `none` is specified, the page for email will not be used. If the value is not specified at all, the value of the parameter ```useFormDocId``` will be used. For a multi-step form, you can use a tag in the form `!identifikator-polozky!` in the content of the selected page; when submitted, it will be replaced with the value of the corresponding [form item](../multistep-form/README.md#tags-of-item-values). The content and CSS styles of the page will also be used for the saved HTML form and PDF version of the form. If the selected page does not exist, the standard form view will be used.

### Card - Email

![](edit-tab-settings-email.png)

- **Email copy recipient** - a list of email addresses separated by commas to which a copy of the email should be sent.
- **Blank recipients** - a comma-separated list of email addresses to which a blind copy of the email should be sent.
- **Reply to emails** - email address to which the reply to the email should be sent (sets the email header `Reply-To`).
- **Email Subject** - the subject of the email sent to the administrator. If it is not filled in automatically, it will be used according to the name of the website where the form is located.
- **Send email as plain text** - if checked, the email is sent as an unformatted text version (in the field name:value format), otherwise it is sent as formatted HTML text as displayed on the web page.
- **Remove diacritics** - by default, the same character encoding as the website will be used. By enabling this, diacritics will be removed and the email text will be without diacritics.
- **Add technical information** - if you check this box, technical information (page name, page address, date and time of sending, browser information) will be added to the email.
- **Text at the beginning of the email** - text that will be added to the email before the form fields.
- **Text at the end of the email** - text that will be added to the email after the form fields.
- **Email header** - if the generated email is to contain a special header, it is possible to enter a comma-separated list of field names in this field, the values ​​of which will be set in the header.

!>**Warning:** the form expects the following renamed fields to correctly set the sender's email and name:

- ```email / e-mail``` - ​​field specifying the email address of the email sender. If it is a contact form, it is ideal if the field where the site visitor enters the email is called this.
- ```name / firstname / lastname / meno / priezvisko / jmeno / prijmeni``` - ​​field specifying the name of the email sender. If it is a contact form, it is ideal if the field where the site visitor enters their name is called this.

### Tab - Advanced

![](edit-tab-settings-advanced.png)

- **Line view** - allows you to insert fields into the form in line view. You create a new row by inserting the New Row field.
- **Add CSS classes** - a list of CSS classes that will be added to the form's wrapper element when it is displayed.
- **Add CSS styles** - a comma-separated list of CSS style files that will be added to the displayed form.
- **Redirect method** - type of redirection after form processing.
  - If no value is specified, the form will be processed and then redirected to the specified page with the set submission status parameter (e.g. `formSend=true`).
  - With a value of `forward`, the form is internally submitted to the target page. The address `/formmail.do` remains in the browser. The target can be a virtual address of the WebJET page, an address of type `/showdoc.do?docid=42`, or a path allowed in `formMailAllowedForwardPaths`. The target receives the original form fields, common address parameters, and values from the interceptor. The redirect target and the status `formsend` are determined by the server.
  - The value ```addParams``` will redirect to the target page with the addition of individual parameters to the URL. In this case, the browser will perform the redirect and the address of the target page will remain in the address bar. However, since the parameters are added to the URL, their number is limited by the length of the URL, which is 2048 characters by default.
- **Interceptor before sending email** - the value is the name of the class that **must implement the interface `AfterSendInterceptor`**. After sending the email, the code from this class will be executed. It is used for older versions of forms sent to the URL address `/formMailAction.do`.
- **Form Processor** - the value is the name of the class that must implement the interface [FormProcessorInterface](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormProcessorInterface.java). The class will ensure the processing of the form steps according to its own logic. An example is the class [FormEmailVerificationProcessor](../../../../../src/main/java/sk/iway/iwcm/components/multistep_form/support/FormEmailVerificationProcessor.java), which ensures sending the verification code to the email and its verification in the second step of the form. It is used for multi-step forms.
- **Maximum file size** - maximum size of a single uploaded file in bytes.
- **Maximum combined file size** - the maximum size of all uploaded files in bytes.
- **Allowed extensions** - comma-separated list of allowed extensions for uploaded files, e.g. `jpg,png,pdf,docx`.
- **Maximum height (for images)** - maximum height of the uploaded image in pixels.
- **Maximum width (for images)** - maximum width of the uploaded image in pixels.

## reCAPTCHA

In the page editor, open the **CAPTCHA** settings. Enter the public key for your website in the **ReCaptcha Site Key** field and the corresponding secret key in the **ReCaptcha Secret** field. Confirming the dialog will save the values ​​to the WebJET CMS configuration as `reCaptchaSiteKey` and `reCaptchaSecret`. The change will also affect other forms that use the same configuration.

## CSS styles for email and PDF

When preparing an HTML email from a classic or multi-step form, WebJET loads the CSS styles of the page used for the email. Large CSS files on the website also make the sent message larger. The designer can prepare smaller files containing only the styles needed to display the completed form.

For each CSS file, WebJET first looks for a file with the extension `-email.css` in the same folder. For example:

| CSS template file | Preferred version for email |
| --- | --- |
| `/templates/orange/dist/css/main.css` | `/templates/orange/dist/css/main-email.css` |
| `/templates/orange/dist/css/theme.css` | `/templates/orange/dist/css/theme-email.css` |

If version `*-email.css` exists, it replaces the original file. If it does not, the original CSS is loaded. This rule is evaluated separately for main and secondary CSS templates, files from the `editorEditorCss` configuration variable, and additional CSS passed from form settings. Replacing one file does not disable other styles, so prepare smaller versions for any large CSS files that the form uses.

The content of the selected files will be inserted into the email and PDF document via the `<style>` tag. The saved HTML form of the form references the same files via the `<link>` tags, so keep them available even after the form is submitted. Verify the email CSS edits when viewing the saved form and its PDF version. The form display on the website continues to use the original CSS.

If the page does not have a template available, `/css/email.css` will be used; if this file does not exist either, the file from the configuration variable `editorPageCss` will be used. When sending as plain text, no CSS is added.

## Setting up email address confirmation

The form can be set to **email address confirmation** ( ```double opt-in``` ). This will confirm the form submission by clicking on the link in the email and thus **verify** that the visitor who filled out the form entered a **actually valid email address**.

To enable email address confirmation, you need to set:

1. In the form properties, specifically in the advanced settings ![](advanced-settings.png), you need to select the option **Require confirmation of consent by e-mail**. ![](checkbox-confirmation.png)
2. Create a page for confirming consent, it must contain the application `!INCLUDE(sk.iway.iwcm.components.form.DoubleOptInComponent)!`, which confirms consent based on parameters in the database. The page can be used for several different forms, it can have a URL address of, for example, `/potvrdenie-double-optin/`.
3. Create a page with the text of the email, e.g. "To confirm the validity of the email address, click on the following link" and insert a link to the page where the confirmation of consent will be. The link must contain the parameters `!FORM_ID!,!OPTIN_HASH!`, e.g. `/potvrdenie-double-optin/?formId=!FORM_ID!&hash=!OPTIN_HASH!`. Set the ID of this page in the field ```Doc ID``` of the notification for the user.

After clicking the link in the email, the Consent Confirmation Date field will be set in the form, so you can identify forms that have consent confirmed. At the same time, forms that do not have consent confirmed are displayed in red.

![](forms-list.png)

## Setting up confirmation with a sent code

To protect forms, you can also set up confirmation with a sent code. After completing the first step of the form, a code is sent to the specified email address, which must be entered in the second step of the form to successfully submit it.

In the form settings, in the Advanced tab, you need to enter the value `sk.iway.iwcm.components.multistep_form.support.FormEmailVerificationProcessor` in the Form Processor field. This will ensure that the code is sent to the email and verified in the second step.

![](form-step-email-verification-advanced.png)

In the form items in the first step, enter the fields you need to fill out the form, including the email address field.

![](form-step-email-verification-1.png)

Then, in the second step, you add an item of the Verification Code type, which will ensure the display of an input field for entering the code and its verification when submitting the form.

![](form-step-email-verification-2.png)

If you need to implement similar functionality, but with different logic, the Programming Custom Applications section provides more technical information about the possibility of implementing a [custom form handler](../../../custom-apps/apps/multistep-forms/README.md) that will provide the required functionality.

## Form submission event

After submitting the form via AJAX, an event `WJ.formSubmit` is published, which can be listened to, e.g. as:

```javascript
    window.addEventListener("WJ.formSubmit", function(e) { console.log("DataLayer, submitEvent: ", e); dataLayer.push({"formSubmit": e.detail.formDiv, "formSuccess": e.detail.success}); });
```

## Data export

Form records can be exported to ```xlsx``` and ```csv``` formats. The following export options can be set in the Advanced tab:

- Currently filtered data - if you have data in the table filtered by a certain column, only this data is exported.
- All data - all data is exported regardless of the filter set in the displayed table.
- Data not yet exported - only data that has not yet been exported (has an empty value in the Last Export Date column) is exported. This way, you can easily export only newly added data one by one.
- Only selected rows - only selected rows in the table are exported.

After exporting, the Last Export Date column is automatically set to the current date and time.

![](export-advanced.png)

## Possible configuration variables

- ```sendMailSaveEmail``` - ​​if set to ```true```, emails from both classic and multi-step forms will be saved as `.eml` files instead of being sent via SMTP. If the write fails, the form will report a sending error.
- ```sendMailSaveEmailPath``` - ​​directory for saving files `.eml`, default ```/WEB-INF/tmp/emails```. For a development environment, you can set, for example, ```/files/protected/emails```; the directory must be writable. With ```useSMTPServer=false```, the preferred delayed sending of email is retained.
- `formMailAllowedForwardPaths` - exact local paths for internal redirection outside WebJET pages. By default, the list is empty. For example, if your own application processes POST at `/spring/thanks?view=receipt`, enter `/spring/thanks`. Separate multiple paths with a comma. If the destination is not allowed, the last visited page or the home page will be displayed after successful submission if the page ID is missing in the session.
- ```formmailAllowedRecipients``` - ​​List of email address tails to which forms can be sent, for example: ```@interway.sk,podpora@demo.webjet.sk```. Empty by default, which means that the form can be sent to any address
- ```formMailEncoding``` - ​​character set for sending emails from forms. By default set to empty, which means that the same character encoding as set for the web page will be used.
- ```spamProtection``` - ​​if set to ```true```, spam protection in forms will be enabled. Default is set to ```true```.
- ```spamProtectionJavascript``` - ​​if set to ```all``` (all forms will be protected) or ```formmail``` (only forms sent to email will be protected), forms will be protected ```javascriptom```, to deactivate the function it is necessary to enter ```none```. Default set to ```all```.
- ```spamProtectionSendInterval``` - ​​time in seconds during which it is not possible to resend the form to email. Default is set to 30.
- ```spamProtectionDisabledIPs``` - ​​list of IP address beginnings separated by a comma (or `*` character for all) for which spam protection is disabled.
- ```formMailSendPlainText``` - ​​if set to ```true```, the email from the form is sent as plain text (not HTML format).
- ```formMailRenderRadioCheckboxText``` - ​​if set to ```true``` it will display select and check boxes as ```[X]``` or ```[ ]``` text.
- ```formMailCropForm``` - ​​if set to ```true``` only the part wrapped in ```tagov``` form will be sent.
- ```formmailHttpsDomains``` - ​​A comma-separated list of domains for which forms will always be submitted over a secure httpS connection.
- ```checkFormValidateOnInit``` - ​​Setting the form validation when it is initialized, when set to ```false``` the entire form is not validated when displayed, when set to ```true``` it is validated.
- ```formMailFixedSenderEmail``` - ​​If set to an email address, it will be used as a fixed value for the sender's email. Unlike ```emailProtectionSenderEmail```, it will not set the original email in the ```reply-to``` field, so the sender is not notified in case of an error in delivery (which may sometimes be necessary for security reasons).
- ```formmailShowClassicErrorMessage``` - ​​If set to ```true``` it will display the classic form validation message at the top of the form instead of the message for individual fields.
- ```formmailScrollTopAfterSend``` - ​​If set to ```true```, the page will scroll to the top of the form after submission (so that the submission notification can be seen).
- ```formmailResetFormAfterSend``` - ​​If set to ```true```, the form will be cleared after successful submission.
- ```formmailSendUserInfoSenderName``` - ​​Sent as the sender name in the email when sending a page according to the specified ```formMailSendUserInfoDocId```. If empty, the name of the author of the page whose content is being sent to the email is sent.
- ```formmailSendUserInfoSenderEmail``` - ​​Sent as the sender's email in the email when sending a page according to the specified ```formMailSendUserInfoDocId```. If empty, the email of the author of the page whose content is being sent to the email is sent.
