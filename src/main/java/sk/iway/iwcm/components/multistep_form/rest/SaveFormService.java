package sk.iway.iwcm.components.multistep_form.rest;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.Getter;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.CryptoFactory;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.SearchTools;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.forms.FormsEntity;
import sk.iway.iwcm.components.forms.FormsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.components.multistep_form.mvc.MultistepFormApp;
import sk.iway.iwcm.components.multistep_form.support.SaveFormException;
import sk.iway.iwcm.components.upload.XhrFileUploadServlet;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.form.FormMailAction;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter;
import sk.iway.iwcm.tags.WriteTag;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.utils.Pair;

@Service
public class SaveFormService {
    /**
     * Service responsible for saving multi-step form answers and sending notification emails.
     * <p>
     * Workflow overview:
     * - Validates spam protection and resolves email recipients
     * - Persists a new {@link FormsEntity} record and prepares HTML content
     * - Handles uploaded files (attachments) and optional PDF generation
     * - Sends the final email with rendered HTML and attachments when allowed
     */
    private FormsRepository formsRepository;
    private FormMailService formMailService;

    @Autowired
    public SaveFormService(FormsRepository formsRepository, FormMailService formMailService) {
        this.formMailService = formMailService;
        this.formsRepository = formsRepository;
    }

    @Getter
    public static class FormFiles {
        private final Map<String, String> fileNames = new HashMap<>();
        private final StringBuilder fileNamesSendLater = new StringBuilder("");
        private final List<IwcmFile> attachs = new ArrayList<>();
    }

    /**
     * Saves answers of a multi-step form and sends the notification email.
     * <p>
     * This method performs spam protection, resolves recipients, prepares the {@link FormsEntity},
     * stores uploaded files, optionally generates a PDF summary, and finally sends the email.
     * If an error occurs and {@code forwardFail} is configured in {@code formSettings},
     * the thrown {@link SaveFormException} will contain a forward target.
     *
     * @param formName      technical name of the form (used for session and persistence)
     * @param formSettings  form configuration containing recipients, subject and options
     * @param iLastDocId    optional doc ID used to derive subject and context; may be {@code null}
     * @param request       current HTTP request (used for session and user context)
     * @throws SaveFormException when validation fails or sending logic requires forwarding on failure
     * @throws IOException       when an I/O error occurs during file operations
     */
    public final void saveFormAnswers(String formName, FormSettingsEntity formSettings, Integer iLastDocId, HttpServletRequest request) throws SaveFormException, IOException {
        reserveSubmission(formSettings, request);
        saveFormAnswersAfterRateCheck(formName, formSettings, iLastDocId, request);
    }

    /** Checks and counts one submission before the form attempt is consumed. */
    static SpamProtection.PostReservation reserveSubmission(FormSettingsEntity formSettings, HttpServletRequest request) throws SaveFormException {
        SpamProtection.PostReservation reservation = SpamProtection.reservePost("form", request);
        if (reservation == null) {
            Prop prop = Prop.getInstance(PageLng.getUserLng(request));
            String forwardFail = formSettings.getForwardFail();
            if (Tools.isEmpty(forwardFail)) forwardFail = null;
            throw new SaveFormException(prop.getText("checkform.fail_probablySpamBot"), "probablySpamBot", false, forwardFail);
        }
        return reservation;
    }

    /** Saves a submission after the caller has acquired its rate-limit allowance. */
    void saveFormAnswersAfterRateCheck(String formName, FormSettingsEntity formSettings, Integer iLastDocId, HttpServletRequest request) throws SaveFormException, IOException {
        Prop prop = Prop.getInstance(PageLng.getUserLng(request));
        String forwardFail = formSettings.getForwardFail();
        String subject = null;
        //form settings has highest priority
		if (Tools.isNotEmpty(formSettings.getSubject())) subject = formSettings.getSubject();

		int docId = -1;
        DocDB docDB = DocDB.getInstance();
        if (iLastDocId != null) {
            DocDetails doc = docDB.getBasicDocDetails(iLastDocId, false);
            if(doc != null) {
                docId = iLastDocId.intValue();
                //use webpage title as subject if not set in form settings
                if(Tools.isEmpty(subject)) subject = doc.getTitle();
            }
        }

        //if not found in settings or webpage title, use default
        if (Tools.isEmpty(subject)) subject = prop.getText(Constants.getString("multistepform_subjectDefaultValue"), formName);

        try {
            saveFormAnswers(formName, formSettings, docId, subject, request);
        } catch (SaveFormException sfe) {
            if(Tools.isNotEmpty(forwardFail)) throw new SaveFormException(sfe.getMessage(), false, forwardFail);
            else throw sfe;
        } catch (Exception ex) {
            if(Tools.isNotEmpty(forwardFail)) throw new SaveFormException(Prop.getInstance( PageLng.getUserLng(request) ).getText("datatable.error.unknown"), ex.getCause(), false, forwardFail);
            else throw ex;
        }
    }

    /**
     * Internal save operation that persists form data, processes uploaded files,
     * generates optional PDF, and sends the notification email.
     *
     * @param formName     technical name of the form
     * @param formSettings form configuration
     * @param docId        resolved document ID for context/subject; {@code -1} if unknown
     * @param subject      email subject to be used
     * @param request      current HTTP request
     * @return unused value (returns {@code null}); present for legacy compatibility
     * @throws SaveFormException when validation or email sending fails
     * @throws IOException       when file operations fail
     */
    private final String saveFormAnswers(String formName, FormSettingsEntity formSettings, int docId, String subject, HttpServletRequest request) throws SaveFormException, IOException {
        FormHtmlHandler formHtmlHandler = new FormHtmlHandler(formName, request);

        String recipients = null;
		if (Tools.isNotEmpty(formSettings.getRecipients()))
			recipients = WriteTag.decodeEmailAddress(formSettings.getRecipients());

		if (recipients != null && recipients.indexOf('@') == -1)
			recipients = null;

		if ("cloud".equals(Constants.getInstallName()) && Tools.isEmpty(recipients)) {
            UserDetails admin = CloudToolsForCore.getAdmin();
			if (admin != null && Tools.isEmail(admin.getEmail())) recipients = admin.getEmail();
		}

        int userId = -1;
        Identity currentUser = UsersDB.getCurrentUser(request);
        if(currentUser != null) {
            userId = currentUser.getUserId();
        }

        if(userId > 0 && Tools.isTrue(formSettings.getOverwriteOldForms())) {
            formsRepository.deleteAllUserSubmitted(formName, CloudToolsForCore.getDomainId(), Long.valueOf(userId));
        }

        Long formEnd = Tools.getNow();
        Long formStart = (Long) request.getSession().getAttribute(MultistepFormsService.getSessionKey(formName, request) + MultistepFormApp.START_TIME);
        Long duration = formStart != null ? formEnd - formStart : null;
        if(duration != null && duration < 1000) duration = 0L;

        FormsEntity form = new FormsEntity();
        form.setFormName(formName);
        form.setDomainId(CloudToolsForCore.getDomainId());
        form.setCreateDate(new Date());
        form.setDocId(docId);
        form.setUserId(Long.valueOf(userId));
        form.setDuration(duration);

        String referer = request.getHeader("referer");
        if (DocTools.testXss(referer) == true) {
            Logger.warn(this.getClass(), "Referer URL contains XSS code, will not be saved. formName=" + formName + " docId=" + docId + " referer=" + referer);
            referer = null;
        }

        if(Tools.isNotEmpty(referer)) form.setReferer(DB.prepareString(referer, 255));
        else Logger.info(this.getClass(), "Cannot determine referer URL for saved form, destinationUrl is empty. formName=" + formName + " docId=" + docId);

        String lng = null;
        DocDetails doc = DocDB.getInstance().getBasicDocDetails(docId, false);
        if(doc != null) {
            GroupDetails group = doc.getGroup();
            if(group != null) lng = group.getLng();

            if(Tools.isEmpty(lng)) {
                TemplateDetails temp = TemplatesDB.getInstance().getTemplate(doc.getTempId());
                if(temp != null) lng = temp.getLng();
            }
        }
        if (Tools.isEmpty(lng)) lng = PageLng.getUserLng(request);

        if(Tools.isNotEmpty(lng)) form.setLanguage(lng);
        else Logger.info(this.getClass(), "Cannot determine language used on the page where the form is embedded. formName=" + formName + " docId=" + docId);

        // For file save we need formId ... sooo save it as it is and then use id
        form.setData("-");
        form = formsRepository.save(form);

        if(form == null) throw new IllegalStateException("saveFormAnswers - Error during saving FormsEntity.");

        //data MUST be set sooner than HTML
        FormFiles formFiles = new FormFiles(); // in form files we store all needed files, files names etc.
        Map<String, String> formData = setFormDataBeforeSave(form, formName, request, formFiles, formSettings);

        boolean forceTextPlain = Tools.isTrue(formSettings.getForceTextPlain());
        String emailHtml;
        String emailCss;
        String pdfVersionHtml;

        if (formSettings.getUseFormMailDocId() != null && formSettings.getUseFormMailDocId() > 0) {
            // Use HTML from the specified page as mail template and populate form values into it
            int mailDocId = formSettings.getUseFormMailDocId();
            DocDetails mailDoc = DocDB.getInstance().getDoc(mailDocId, -1, false);
            if (mailDoc != null) {
                String pageHtml = FormMailAction.getCroppedHTML(mailDoc.getData());
                pageHtml = ShowDoc.updateCodes(null, pageHtml, mailDocId, request, Constants.getServletContext());
                StringBuilder formHtml = MultistepFormsService.updateFormValues(formData, new StringBuilder(pageHtml));

                Pair<String, String> cssPair = FormHtmlHandler.getCssDataLink(mailDocId, forceTextPlain);
                emailCss = cssPair != null ? cssPair.first : "";
                String cssLink = cssPair != null ? cssPair.second : "";

                if (forceTextPlain || Constants.getBoolean("formMailSendPlainText")) {
                    emailHtml = SearchTools.htmlToPlain(formHtml.toString());
                } else {
                    emailHtml = SearchTools.removeCommands(formHtml.toString());
                }

                pdfVersionHtml = FormHtmlHandler.appendStyle(emailHtml, emailCss, null, forceTextPlain);

                // set form.html for DB storage
                CryptoFactory cryptoFactory = new CryptoFactory();
                String publicKey = formSettings.getEncryptKey();
                String htmlWithStyle = FormHtmlHandler.appendStyle(emailHtml, cssLink, null, forceTextPlain);
                if (Tools.isNotEmpty(publicKey))
                    form.setHtml(cryptoFactory.encrypt(htmlWithStyle, publicKey));
                else
                    form.setHtml(htmlWithStyle);
            } else {
                // fallback to normal rendering if doc not found
                formHtmlHandler.setFormHtml(form, formData, request, docId);
                emailHtml = formHtmlHandler.getFormHtmlBeforeCss();
                Pair<String, String> cssFallback = formHtmlHandler.getCssDataPair();
                emailCss = cssFallback != null ? cssFallback.first : "";
                pdfVersionHtml = formHtmlHandler.getFormPdfVersion();
            }
        } else {
            // set html using standard multistep form rendering
            formHtmlHandler.setFormHtml(form, formData, request, docId);
            emailHtml = formHtmlHandler.getFormHtmlBeforeCss();
            Pair<String, String> cssStandard = formHtmlHandler.getCssDataPair();
            emailCss = cssStandard != null ? cssStandard.first : "";
            pdfVersionHtml = formHtmlHandler.getFormPdfVersion();
        }

        form = formsRepository.save(form);

        if(form == null) throw new IllegalStateException("saveFormAnswers - Error during saving FormsEntity.");

        // NEW PART
        String pdfUrl = "";
        if(Tools.isTrue(formSettings.getIsPdf())) {
			pdfUrl = FormMailAction.saveFormAsPdf(pdfVersionHtml, form.getId().intValue(), request);
			IwcmFile pdfFile =  new IwcmFile(pdfUrl);
			formFiles.getFileNames().put(pdfFile.getName(), pdfFile.getName());
			formFiles.getFileNamesSendLater().append(FormMailAction.FORM_FILE_DIR).append(pdfFile.getName()).append(";").append(pdfFile.getName());
            formFiles.getAttachs().add(new IwcmFile(pdfUrl));
		}

        boolean attachFiles = true;
        if(formFiles.getAttachs().size() > 0) {
            //ak je velkost prilohy vacsia ako stanovena hranica, prilohy k mailu nepripojim
            long size = 0;
			for(IwcmFile file : formFiles.getAttachs()) {
				size += file.length();
				if(size > Constants.getLong("maxSizeOfAttachments")) attachFiles = false;
			}

            // Set files into form
            form.setFiles( String.join(",", formFiles.getFileNames().keySet()) );
            formsRepository.save(form);

            if(attachFiles == false) {
                formFiles.getFileNamesSendLater().setLength(0);
                Logger.println(FormMailAction.class, "Nepripajam prilohy do e-mailu: prekorocena max. velkost priloh="+size);
            }
        }

        // SEND MAIL
        formMailService.sendMail(form, formData, formSettings, recipients, subject, formFiles, attachFiles, emailCss, new StringBuilder(emailHtml), request);

        return null;
    }

    /**
     * Builds the stored data payload and prepares values for email and PDF notifications.
     * <p>
     * Iterates over validated form items, reads values from the session using the
     * multistep prefix, filters text or sanitizes WYSIWYG HTML, and encrypts stored
     * values when a public key is provided. Notification values stay unencrypted
     * and retain field order. They are trimmed as in the stored-payload parser.
     * Upload values contain saved filenames keyed by logical
     * field IDs, without the persistence-only {@code -fileNames} suffix.
     *
     * @param form        persisted {@link FormsEntity} that will receive its data string
     * @param formName    technical name of the form (used for session key prefix)
     * @param request     current HTTP request to access the session
     * @param formFiles   container for associated file names and attachments
     * @param formSettings form configuration containing encryption key and options
     * @return ordered notification values containing HTML-escaped text, sanitized WYSIWYG HTML,
     *         saved filenames and empty answers
     */
    private final Map<String, String> setFormDataBeforeSave(FormsEntity form, String formName, HttpServletRequest request, FormFiles formFiles, FormSettingsEntity formSettings) {
        String prefix = MultistepFormsService.getSessionKey(formName, request) + "_";
        StringBuilder data = new StringBuilder();
        Map<String, String> formData = new LinkedHashMap<>();

        CryptoFactory cryptoFactory = new CryptoFactory();
		String publicKey = formSettings.getEncryptKey();
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );

        //Fields in order
        for(FormItemEntity stepItem : MultistepFormsService.getFormItemsForValidation(formName)) {
            if("captcha".equals(stepItem.getFieldType())) continue;

            Object storedValue = request.getSession().getAttribute(prefix + stepItem.getItemFormId());
            String sessionValue = storedValue == null ? "" : storedValue.toString();

            //escape HTML code if needed
            String code = prop.getText("components.formsimple.input." + stepItem.getFieldType());
            sessionValue = filterHtml(code, sessionValue);
            //disable pipe as it is used as separator
            sessionValue = Tools.replace(sessionValue, "|", "&#124;");

            if(MultistepFormsService.isFileUploadField(stepItem.getFieldType())) {
                //Save files
                List<String> savedFileNames = saveFiles(sessionValue, form.getId(), formFiles);

                String value = savedFileNames.size() > 0 ? String.join(",", savedFileNames) : "";
                data.append(stepItem.getItemFormId()).append("-fileNames");
                data.append("~").append(value).append("|");

                formData.put(stepItem.getItemFormId(), value.trim());

                continue;
            }

            // Other fields
            String value = Tools.isNotEmpty(sessionValue) && Tools.isNotEmpty(publicKey) ? cryptoFactory.encrypt(sessionValue, publicKey) : sessionValue;
            data.append(stepItem.getItemFormId()).append("~");
            data.append(value).append("|");

            // Keep filtered values available for email and PDF rendering before encryption.
            formData.put(stepItem.getItemFormId(), sessionValue.trim());
        }

        //Remove last "|"
        data.deleteCharAt(data.length() - 1);

        form.setData( data.toString() );
        return formData;
    }

    public static boolean isFilterHtml(String code) {
        if(code != null && code.contains("-wysiwyg")) return false;
        return true;
    }

    public static String filterHtml(String code, String fieldValue) {
        if (isFilterHtml(code)) {
            return ResponseUtils.filter(fieldValue);
        }
        //for wysiwyg fields (quill) filter at least unsafe HTML code
        return AllowSafeHtmlAttributeConverter.sanitize(fieldValue);
    }

    /**
     * Moves uploaded temporary files into the form directory and renames them using the form ID.
     * <p>
     * The {@code keysString} contains semicolon-separated temporary keys. For each key, the
     * file is moved, renamed to "{formId}_{originalName}", and recorded in {@code formFiles}.
     * When SMTP server usage is disabled, a send-later record (virtual path and file name) is appended.
     *
     * @param keysString semicolon-separated list of temporary upload keys; may be empty
     * @param formId     current form ID used for renaming persisted files
     * @param formFiles  container updated with file names, virtual paths and attachments
     * @return list of original file names that were successfully saved for keysString provided
     */
    private final List<String> saveFiles(String keysString, Long formId, FormFiles formFiles) {
        List<String> savedFileNames = new ArrayList<>();

        if(Tools.isEmpty(keysString)) return savedFileNames;

        String baseDirName = PathFilter.getRealPath(FormMailAction.FORM_FILE_DIR + "/");
		IwcmFile dir = new IwcmFile(baseDirName);
        if (!dir.exists()) dir.mkdirs();

        // value containes files keys joined via ";"
        for(String param : Tools.getTokens(keysString, ";")) {
            try {
                String fileName = XhrFileUploadServlet.getService().moveFile(param, baseDirName + File.separator);
                IwcmFile file = new IwcmFile(dir, fileName);
                if (file.exists()) {
                    IwcmFile dest = new IwcmFile(dir, formId + "_" + fileName);
                    file.renameTo(dest);
                    if (dest.exists()) {

                        formFiles.getFileNames().put(dest.getName(), fileName);
                        savedFileNames.add(fileName);

                        if ("false".equals(Constants.getString("useSMTPServer"))) {
							formFiles.getFileNamesSendLater().append(";").append(dest.getVirtualPath()).append(";").append(dest.getName());
						}

						formFiles.getAttachs().add(dest);

                    }
                }
            } catch (IOException io) {
                //
            }
        }

        return savedFileNames;
    }
}
