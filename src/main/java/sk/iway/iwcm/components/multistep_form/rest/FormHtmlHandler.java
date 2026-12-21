package sk.iway.iwcm.components.multistep_form.rest;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.text.StringEscapeUtils;
import org.json.JSONObject;
import org.jsoup.Jsoup;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.CryptoFactory;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.EditorToolsForCore;
import sk.iway.iwcm.common.SearchTools;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.components.forms.FormsEntity;
import sk.iway.iwcm.components.forms.FormsService;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepsRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.form.FormMailAction;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.utils.Pair;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Renders a multistep form for page, email, and PDF contexts.
 *
 * <p>The handler builds localized step and item markup, converts interactive controls
 * to read-only email representations, collects CSS, and optionally encrypts rendered
 * email HTML with the configured public key.</p>
 */
public class FormHtmlHandler {

    private static final String FORM_START_KEY = "components.multistep.form.start";
    private static final String FORM_END_KEY = "components.multistep.form.end";
    private static final String FORM_BACK_BUTTON_KEY = "components.multistep.form.back_button";
    private static final String FORM_LOADER_KEY = "components.multistep.form.loader";

    private final FormStepsRepository formStepsRepository;
    private final FormItemsRepository formItemsRepository;
    private final FormSettingsRepository formSettingsRepository;

    //
    private String formName;
    private FormSettingsEntity formSettings;
    private Map<String, String> settingsFields;
    private Prop prop;
    private String requiredLabelAdd;
    private boolean rowView;
    private String recipients;
    private Set<String> firstTimeHeadingSet;

    //
    private boolean isEmailRender;
    private boolean addTechInfo;
    private boolean formForceTextPlain;
    private String publicKey;
    private String formAddClasses;
    private String formCss;
    private Map<String, String> formData;
    private JSONObject conditionValues;

    private String emailTextBefore;
    private String emailTextAfter;

    private Pair<String, String> cssDataPair;
    private String formHtmlBeforeCss;

    private int formCounter;

    /**
     * Creates a renderer for a specific form instance.
     *
     * @param formName  name of the form to render
     * @param formCounter  one-based form instance number used to create unique DOM identifiers
     * @param request  current HTTP request used to resolve language and form settings
     * @throws IllegalStateException if a required repository is unavailable or {@code formCounter} is invalid
     */
    public FormHtmlHandler(String formName, int formCounter, HttpServletRequest request) {
        this.formStepsRepository = Tools.getSpringBean("formStepsRepository", FormStepsRepository.class);
        if(this.formStepsRepository == null) throw new IllegalStateException("FormHtmlHandler was not able to obtain FormStepsRepository");

        this.formItemsRepository = Tools.getSpringBean("formItemsRepository", FormItemsRepository.class);
        if(this.formItemsRepository == null) throw new IllegalStateException("FormHtmlHandler was not able to obtain FormItemsRepository");

        this.formSettingsRepository = Tools.getSpringBean("formSettingsRepository", FormSettingsRepository.class);
        if(this.formSettingsRepository == null) throw new IllegalStateException("FormHtmlHandler was not able to obtain FormSettingsRepository");

        this.formCounter = formCounter;
        if(this.formCounter < 1) throw new IllegalStateException("Invalid formCounter for form rendering");

        this.formName = formName;

        this.prop = Prop.getInstance( PageLng.getUserLng(request) );
        this.requiredLabelAdd = prop.getText("components.formsimple.requiredLabelAdd");
        this.firstTimeHeadingSet = new HashSet<>();

        this.formSettings = formSettingsRepository.findByFormNameAndDomainId(formName, CloudToolsForCore.getDomainId());
        this.settingsFields = FormsService.getSettingsReplacementMap(formSettings);
        if (formSettings != null) {
            this.rowView = Tools.isTrue(formSettings.getRowView());
            this.recipients = formSettings.getRecipients();
            this.addTechInfo = Tools.isTrue(formSettings.getAddTechInfo());
            this.formForceTextPlain = Tools.isTrue(formSettings.getForceTextPlain());
            this.publicKey = formSettings.getEncryptKey();
            this.formCss = formSettings.getFormCss();
            this.emailTextBefore = settingsFields.get("settings.emailTextBefore");
            this.emailTextAfter = settingsFields.get("settings.emailTextAfter");

            this.formAddClasses = formSettings.getFormAddClasses();
            if(Tools.isEmpty(this.formAddClasses)) this.formAddClasses = "";
        }
    }

    /**
     * Creates a renderer and resolves the form instance number from the current request state.
     *
     * @param formName  name of the form to render
     * @param request  current HTTP request used to resolve the form instance, language, and settings
     * @throws IllegalStateException if a required service or repository is unavailable or the resolved counter is invalid
     */
    public FormHtmlHandler(String formName, HttpServletRequest request) {
        this(formName, getFormCounter(formName, request), request);
    }

    /** Renders one source template without reinterpreting values inserted by other templates. */
    private String renderTemplate(String key, Map<String, String> values, HttpServletRequest request) {
        Map<String, String> fields = new HashMap<>(settingsFields);
        fields.put("formname", Tools.getStringValue(formName, ""));
        fields.put("savedb", Tools.getStringValue(formName, ""));
        fields.put("recipients", Tools.getStringValue(recipients, ""));
        fields.putAll(values);
        String html = FormsService.replaceFields(prop.getText(key), fields);
        return DocTools.updateUserCodes(UsersDB.getCurrentUser(request), new StringBuilder(html)).toString();
    }

    private static int getFormCounter(String formName, HttpServletRequest request) {
        final MultistepFormsService multistepFormsService = Tools.getSpringBean("multistepFormsService", MultistepFormsService.class);
        if(multistepFormsService == null) throw new IllegalStateException("FormHtmlHandler was not able to obtain MultistepFormsService");
        return multistepFormsService.getFormCounter(formName, request);
    }

    /**
     * Returns the last rendered form content before CSS or encryption is applied.
     *
     * @return rendered HTML or plain text, depending on form settings, or an empty string if unavailable
     */
    public final String getFormHtmlBeforeCss() {
        if(formHtmlBeforeCss == null) return "";
        return formHtmlBeforeCss;
    }

    /**
     * Returns CSS collected during the last render.
     *
     * @return pair whose first value contains inline {@code <style>} CSS and whose second
     *         value contains {@code <link>} elements; both values are empty if unavailable
     */
    public final Pair<String, String> getCssDataPair() {
        if(cssDataPair == null) return new Pair<>("", "");
        return new Pair<>(cssDataPair.first, cssDataPair.second);
    }

    /**
     * Returns the prefix used to map logical form item identifiers to DOM identifiers.
     *
     * @return form-instance-specific DOM ID prefix
     */
    public final String getDomIdPrefix() {
        return getDomIdPrefix(formCounter);
    }

    static String getDomIdPrefix(int formCounter) {
        return "f" + formCounter + "-";
    }

    /**
     * Builds HTML for a single form step including its items and wrappers.
     * Intended for on‑page rendering (not email).
     *
     * @param stepId ID of the step to render
     * @param request current HTTP request
     * @return HTML markup of the requested step
     */
    public final String getFormStepHtml(Long stepId, HttpServletRequest request) {
        this.isEmailRender = false;

        StringBuilder stepHtml = new StringBuilder();
        FormStepEntity formStep = formStepsRepository.getReferenceById(stepId);

        // Form start
        stepHtml.append( getFormStart(stepId, request) );

        // Form fields for selected step (aka step items)
        stepHtml.append( getStepHtml(request, formStep) );

        // From end
        stepHtml.append( getFormEnd(stepId, request, formStep) );

        return stepHtml.toString();
    }

    /**
     * Creates the opening HTML of the form, including optional CSS links and action URL.
     *
     * @param stepId current step ID (used for action URL), -1 for email render
     * @param request HTTP request
     * @return HTML builder with form start content
     */
    private StringBuilder getFormStart(Long stepId, HttpServletRequest request) {
        StringBuilder formStartHtml = new StringBuilder("");

        //<link rel="stylesheet" type="text/css" href="/templates/aceintegration/jet/assets/multistep-form/css/base.css" />
        for(String css : Tools.getTokens(this.formCss, "\n", true))
            formStartHtml.append("<link rel='stylesheet' type='text/css' href='").append(css).append("' />");

        String newPath = "/rest/v1/multistep-form/save-form?form-name=" + this.formName + "&step-id=" + stepId;
        formStartHtml.append(renderTemplate(FORM_START_KEY, Map.of(
            "formActionSrc", newPath,
            "formAddClasses", Tools.getStringValue(this.formAddClasses, "")
        ), request));
        return formStartHtml;
    }

    /**
     * Creates the HTML wrapper for a step and injects the step items.
     *
     * @param request  current HTTP request
     * @param formStep  step whose wrapper and items are rendered
     * @return HTML builder with step content
     */
    private StringBuilder getStepHtml(HttpServletRequest request, FormStepEntity formStep) {
        StringBuilder formStepHtml = new StringBuilder();

        // Form step wrapper start

        StringBuilder stepWrapperStart = new StringBuilder();
        stepWrapperStart.append(renderTemplate("components.multistep.step.start", Map.of(), request));

        if (Tools.isNotEmpty(formStep.getHeader())) {
            // Swap header title
            stepWrapperStart.append(renderTemplate("components.multistep.step.header", Map.of("step-header", StringEscapeUtils.unescapeHtml4(formStep.getHeader())), request));

            // Swap user info
            stepWrapperStart = DocTools.updateUserCodes(UsersDB.getCurrentUser(request), stepWrapperStart);

            // Swap form items values
            if (isEmailRender && this.formData != null) {
                stepWrapperStart = MultistepFormsService.updateFormValues(this.formData, stepWrapperStart);
            } else {
                stepWrapperStart = MultistepFormsService.updateFormValues(formName, request, stepWrapperStart);
            }
        }

        formStepHtml.append(stepWrapperStart);

        if (rowView) formStepHtml.append(renderTemplate("components.multistep.rowView.start", Map.of(), request));

        // Into formStep we must insert step items
        formStepHtml.append( getStepItems(formStep.getId(), request) );

        if (rowView) formStepHtml.append( renderTemplate("components.multistep.rowView.end", Map.of(), request));

        // Form step wrapper end
        formStepHtml.append( renderTemplate("components.multistep.step.end", Map.of(), request) );

        return formStepHtml;
    }

    /** Use the same DOM identifier and localized label for rendering and choice validation. */
    static JSONObject getTemplateItem(FormItemEntity field, String domIdPrefix, Prop prop) {
        JSONObject item = new JSONObject(field);
        if (!domIdPrefix.isEmpty()) item.put("itemFormId", domIdPrefix + field.getItemFormId());
        item.put("labelOriginal", field.getLabel());
        if (Tools.isEmpty(field.getLabel())) {
            item.put("label", prop.getText("components.formsimple.label." + field.getFieldType()));
        }
        return item;
    }

    /**
     * Renders all items belonging to a step. For email context, inputs are converted
     * to read‑only text equivalents.
     *
     * @param stepId step ID
     * @param request HTTP request
     * @return HTML builder with step items
     */
    private StringBuilder getStepItems(Long stepId, HttpServletRequest request) {
        StringBuilder stepItemsHtml = new StringBuilder();

        List<FormItemEntity> stepItems = formItemsRepository.getAllStepItems(stepId, CloudToolsForCore.getDomainId());
        Set<String> requiredIds = new HashSet<>();
        if (isEmailRender) {
            FormConditionsHandler conditions = new FormConditionsHandler(formName, request);
            List<FormItemEntity> visibleItems = new ArrayList<>();
            // Resolve requirements before rendering the first radio, since a later option can require the group.
            for (FormItemEntity item : stepItems) {
                if (Tools.isTrue(conditions.isFieldHiddenByCondition(item, conditionValues))) continue;
                visibleItems.add(item);
                if (MultistepFormsService.isFieldRequired(item, conditionValues, conditions)) requiredIds.add(item.getItemFormId());
            }
            stepItems = visibleItems;
        }

        for (FormItemEntity stepItem : stepItems) {
            JSONObject item = getTemplateItem(stepItem, isEmailRender ? "" : getDomIdPrefix(), prop);
            if (isEmailRender) item.put("required", requiredIds.contains(stepItem.getItemFormId()));
            String fieldType = stepItem.getFieldType();
            String itemHtml = FormsService.replaceFields(prop.getText("components.formsimple.input." + fieldType), this.formName, formSettings, recipients, item, requiredLabelAdd, isEmailRender, rowView, firstTimeHeadingSet, prop, request);

            if (isEmailRender == false) {
                if(itemHtml.contains("!INCLUDE"))
                    itemHtml = EditorToolsForCore.renderIncludes(itemHtml, false, request);

                stepItemsHtml.append(itemHtml);
            } else {
                if(MultistepFormsService.getRowViewItemTypes().contains(fieldType)) {
                    // Do not change HTML, this html can be unbalanced like "</div><div class="row">" and its not valid ... so editFieldHtmlToEmailRender would return "<div class="row"></div>" because of Jsoup.parseBodyFragment
                } else {
                    // !! its for show or for email... remaster item html
                    itemHtml = editFieldHtmlToEmailRender(itemHtml, stepItem, request);
                }

                stepItemsHtml.append(itemHtml);
            }
        }

        return stepItemsHtml;
    }

    /**
     * Creates the closing HTML of the form and decides the submit button text
     * based on whether the step is the last one.
     *
     * @param stepId  current step ID
     * @param request  current HTTP request
     * @param formStep  current step used to resolve navigation and optional trailing HTML
     * @return HTML builder with form end content
     */
    private StringBuilder getFormEnd(Long stepId, HttpServletRequest request, FormStepEntity formStep) {
        Pair<String, String> buttonsLabels = getButtonsLabels(stepId);

        StringBuilder formEndHtml = new StringBuilder();
        FormStepEntity previousStep = MultistepFormsService.getPreviousStep(formName, formStep, formStepsRepository);
        if(isEmailRender == false && previousStep != null) {
            formEndHtml.append(renderTemplate(FORM_BACK_BUTTON_KEY, Map.of(
                "previousStepId", previousStep.getId().toString(),
                "backButtonText", StringEscapeUtils.escapeHtml4(buttonsLabels.getFirst())
            ), request));
        }
        formEndHtml.append(getFormEnd(buttonsLabels.getSecond(), request));

        if(isEmailRender == false) {
            if(formStep.getStepBonusHtml() == null) formEndHtml.append("");
            else formEndHtml.append(formStep.getStepBonusHtml());
        }

        return formEndHtml;
    }

    /**
     * Adds the localized loader before the closing form tag for page rendering only.
     *
     * @param formEndHtml rendered form end
     * @param isEmailRender {@code true} when rendering form content for an email
     * @param prop localized text provider
     */
    static void appendFormLoader(StringBuilder formEndHtml, boolean isEmailRender, Prop prop) {
        appendFormLoader(formEndHtml, isEmailRender, prop, Map.of());
    }

    /** Adds the loader after expanding settings in its source template only. */
    static void appendFormLoader(StringBuilder formEndHtml, boolean isEmailRender, Prop prop, Map<String, String> settingsFields) {
        if(isEmailRender == false) {
            String loaderHtml = FormsService.replaceFields(prop.getText(FORM_LOADER_KEY), settingsFields);
            if(Tools.isNotEmpty(loaderHtml)) {
                int closingFormTagIndex = formEndHtml.lastIndexOf("</form>");
                if(closingFormTagIndex >= 0) formEndHtml.insert(closingFormTagIndex, loaderHtml);
                else formEndHtml.append(loaderHtml);
            }
        }
    }

    /**
     * Creates the closing HTML of the form with a specific submit button text.
     *
     * @param submitButtonString text for the submit button
     * @param request HTTP request
     * @return HTML builder with form end content
     */
    private StringBuilder getFormEnd(String submitButtonString, HttpServletRequest request) {
        StringBuilder formEndHtml = new StringBuilder();

        formEndHtml.append(renderTemplate(FORM_END_KEY, Map.of("submitButtonText", submitButtonString), request));

        if(isEmailRender == false) Tools.replace(formEndHtml, "{tech-info}", "");
        appendFormLoader(formEndHtml, isEmailRender, prop, settingsFields);

        return formEndHtml;
    }

    /**
     * Builds and stores the complete multistep form representation for email delivery.
     * Uses the prepared unencrypted notification values, converts the content to plain
     * text when configured, and encrypts only the stored HTML. Collects stylesheet
     * data for readable email and PDF variants.
     *
     * @param form  entity whose HTML field receives the rendered email content
     * @param formData ordered form data values keyed by logical field IDs, containing HTML-escaped
     *                           text, sanitized WYSIWYG HTML, saved filenames and empty answers
     * @param request  current HTTP request
     * @param docId  ID of the document used to resolve template and group CSS
     * @throws IllegalStateException if the entity belongs to a different form than this handler
     */
    public final void setFormHtml(FormsEntity form, Map<String, String> formData, HttpServletRequest request, Integer docId) {
        // Check that provided form has same name as formName provided in constructor
        if(form.getFormName().equals(this.formName) == false) throw new IllegalStateException("Provided form has different name taht provided in constructor.");

        StringBuilder formHtml = new StringBuilder("");

        if (Tools.isNotEmpty(emailTextBefore)) formHtml.append(emailTextBefore.replaceAll("\\n", "<br/>")).append("<br/>");

        // This is email render format
        this.isEmailRender = true;

        // Form start
        formHtml.append( getFormStart(-1L, request) );

        this.formData = formData;
        // Compare confirmed answers before HTML escaping and trimming. Only formData is rendered.
        String prefix = MultistepFormsService.getSessionKey(formName, request) + "_";
        this.conditionValues = new JSONObject();
        formData.forEach((id, value) -> {
            Object confirmed = request.getSession().getAttribute(prefix + id);
            conditionValues.put(id, confirmed == null ? value : confirmed.toString());
        });

        for(FormStepEntity formSteps : formStepsRepository.findAllByFormNameAndDomainIdOrderBySortPriorityAsc(this.formName, CloudToolsForCore.getDomainId()))
            formHtml.append( getStepHtml(request, formSteps) ).append("<hr>");

        // Remove last <hr> tag
        formHtml.delete(formHtml.length() - 4, formHtml.length());

        // End form
        formHtml.append( getFormEnd("", request) );

        if (Tools.isNotEmpty(emailTextAfter)) formHtml.append("<br/>").append(emailTextAfter.replaceAll("\\n", "<br/>")).append("<br/>");

        String techInfo = "";
        if(this.addTechInfo) {
            techInfo = renderTemplate("components.formsimple.techinfo", Map.of(), request);
            techInfo = ShowDoc.updateCodes(null, techInfo, docId, request, Constants.getServletContext());
        }
        formHtml = Tools.replace(formHtml, "{tech-info}", techInfo);

        //Remove submit buttons
        formHtml = Tools.replaceRegex(formHtml, "<button.*type=\"submit\".*?><\\/button>", "", false);

        String formHtmlAsText;
        if (this.formForceTextPlain || Constants.getBoolean("formMailSendPlainText")) {
            // First remove all SCRIPT's from HTML
            if(formHtml != null) formHtml = Tools.replaceRegex(formHtml, "<\\s*script\\b[^>]*>.*?<\\s*/\\s*script\\s*>", "", true);

            if(formHtml == null) formHtmlAsText = "";
            else formHtmlAsText = SearchTools.htmlToPlain(formHtml.toString());
        }
        else
            formHtmlAsText = SearchTools.removeCommands(formHtml.toString()); // odstranim z HTML riadiace bloky napr.: !INCLUDE(...)!, !PARAMETER(...)! - MULTISTEP form should not have this problem but just in case I leave it here

        //Get CSS data
        Pair<String, String> cssPair = getCssDataLink(docId);
        this.cssDataPair = cssPair;

        // Set final value without CSS and without crypto to separe variable .... we need tthis value other logic like PDF version etc
        this.formHtmlBeforeCss = formHtmlAsText;

        //
        CryptoFactory cryptoFactory = new CryptoFactory();
        if(Tools.isNotEmpty(this.publicKey))
            form.setHtml( cryptoFactory.encrypt(appendStyle(formHtmlAsText, cssPair.second, null), publicKey) );
        else
            form.setHtml( appendStyle(formHtmlAsText, cssPair.second, null) );
    }

    /**
     * Returns the PDF-oriented form representation,
     * based on the last {@link #setFormHtml(FormsEntity, Map, HttpServletRequest, Integer)} call.
     *
     * @return HTML with inline CSS, plain text when configured, or an empty string if unavailable
     */
    public final String getFormPdfVersion() {
        //Check if form html and css styles were allready set
        if(Tools.isNotEmpty(formHtmlBeforeCss) && cssDataPair != null) {
            return appendStyle(formHtmlBeforeCss, cssDataPair.first, null);
        }
        return "";
    }

    /**
     * Wraps provided HTML with minimal email document structure and appends stylesheet markup.
     * Uses instance flag forcing plain text when configured.
     *
     * @param htmlData  HTML body content
     * @param styleHtml  stylesheet markup such as {@code <style>} or {@code <link>} elements
     * @param emailEncoding  optional character set for the metadata header
     * @return full HTML document, or the original content when plain-text mode is enabled
     */
    private String appendStyle(String htmlData, String styleHtml, String emailEncoding) {
        boolean forceTextPlain = this.formForceTextPlain || Constants.getBoolean("formMailSendPlainText");
        return appendStyle(htmlData, styleHtml, emailEncoding, forceTextPlain);
    }

    /**
     * Wraps HTML with minimal email document structure and appends stylesheet markup.
     *
     * @param htmlData  HTML body content
     * @param styleHtml  stylesheet markup such as {@code <style>} or {@code <link>} elements
     * @param emailEncoding  optional character set for the metadata header
     * @param forceTextPlain  whether to return {@code htmlData} without wrapping
     * @return full HTML document, or {@code htmlData} when {@code forceTextPlain} is true
     */
    public static String appendStyle(String htmlData, String styleHtml, String emailEncoding, boolean forceTextPlain) {
		if (forceTextPlain == true) return htmlData;

		if (styleHtml == null) styleHtml = "";

		StringBuilder metaEncoding = new StringBuilder("");
		if (Tools.isNotEmpty(emailEncoding)) metaEncoding.append("<meta http-equiv=\"Content-Type\" content=\"text/html; charset=").append(emailEncoding).append("\">");

		StringBuilder htmlDataWithStyle = new StringBuilder("");
        htmlDataWithStyle.append("<html><head>").append(metaEncoding).append(styleHtml);
        htmlDataWithStyle.append("</head><body id='WebJETEditorBody' class=\"WebJETMailBody\"><div class=\"WebJETMailWrapper\">\n\n");
        htmlDataWithStyle.append(htmlData).append("\n\n</div></body></html>");
        return htmlDataWithStyle.toString();
	}


    /**
     * Resolves CSS for the current render using instance settings.
     *
     * @param docId  document ID used to resolve template and group CSS
     * @return pair containing inline {@code <style>} CSS and {@code <link>} elements,
     *         or {@code null} if the document cannot be resolved
     */
    private Pair<String, String> getCssDataLink(Integer docId) {
        return getCssDataLink(docId, this.formForceTextPlain, this.formCss);
    }

    /**
     * Resolves CSS for email/PDF rendering given a document context.
     *
     * @param docId  document ID
     * @param forceTextPlain  whether to return empty CSS
     * @return pair containing inline {@code <style>} CSS and {@code <link>} elements,
     *         an empty pair for plain text, or {@code null} if the document cannot be resolved
     */
    public static Pair<String, String> getCssDataLink(Integer docId, boolean forceTextPlain) {
        return getCssDataLink(docId, forceTextPlain, null);
    }

    /**
     * Resolves CSS for email/PDF rendering including template, editor and form‑specific CSS.
     *
     * @param docId  document ID
     * @param forceTextPlain  whether to return empty CSS
     * @param formSpecificCssStr  newline-separated list of additional CSS paths from form settings
     * @return pair containing inline {@code <style>} CSS and {@code <link>} elements,
     *         an empty pair for plain text, or {@code null} if the document cannot be resolved
     */
    public static Pair<String, String> getCssDataLink(Integer docId, boolean forceTextPlain, String formSpecificCssStr) {
        if(Constants.getBoolean("formMailSendPlainText") == true || forceTextPlain) return new Pair<>("", "");

        String cssData = null;
		String cssLink = null;

        DocDetails doc = DocDB.getInstance().getDoc(docId, -1, false);
        if(doc == null) return null;

        GroupsDB groupsDB = GroupsDB.getInstance();
		TemplatesDB tempDB = TemplatesDB.getInstance();

        TemplateDetails temp = tempDB.getTemplate(doc.getTempId());
        GroupDetails group = groupsDB.getGroup(doc.getGroupId());

		try
		{
			cssData = "<style type='text/css' media=\"all\">";
			cssLink = "";

			if (temp != null)
			{
				String domainAlias = MultiDomainFilter.getDomainAlias(group.getDomainName());

                //nacitaj css styl ako v editore stranok
				StringBuilder cssStyle = new StringBuilder("");

                // base
				String[] baseCssPaths = Tools.getTokens(temp.getBaseCssPath(), "\n");
				if (group != null && Constants.getBoolean("multiDomainEnabled") == true && Tools.isNotEmpty(group.getDomainName())) {
                    for(String baseCssPath : baseCssPaths) {
                        //ak je cssko v /templates adresari uz domain alias nepridavame
                        if (baseCssPath.contains(domainAlias)==false && baseCssPath.contains("/templates/")==false && baseCssPath.contains("/files/")==false)
                            baseCssPath = Tools.replace(baseCssPath, "/css/", "/css/" + MultiDomainFilter.getDomainAlias(group.getDomainName()) + "/"); //NOSONAR
                    }
				}
                for(String baseCssPath : baseCssPaths) {
                    baseCssPath = FormMailAction.checkEmailCssVersion(baseCssPath);
                    cssStyle.append(FileTools.readFileContent(baseCssPath, SetCharacterEncodingFilter.getEncoding())).append('\n');
                    cssLink += "<link rel='stylesheet' href='" + baseCssPath + "' type='text/css'/>\n";
                }

                // temp
				String[] tempCssLinks =  Tools.getTokens(temp.getCss(), "\n");
				if (group != null && Constants.getBoolean("multiDomainEnabled") == true && Tools.isNotEmpty(group.getDomainName())) {
                    for(String tempCssLink : tempCssLinks) {
                        //ak je cssko v /templates adresari uz domain alias nepridavame
                        if (tempCssLink.contains(domainAlias)==false && tempCssLink.contains("/templates/")==false && tempCssLink.contains("/files/")==false)
                            tempCssLink = Tools.replace(tempCssLink, "/css/", "/css/" + domainAlias + "/");
                    }
				}
                for(String tempCssLink : tempCssLinks) {
                    tempCssLink = FormMailAction.checkEmailCssVersion(tempCssLink);
                    cssStyle.append(FileTools.readFileContent(tempCssLink, SetCharacterEncodingFilter.getEncoding())).append('\n');
                    cssLink += "<link rel='stylesheet' href='" + tempCssLink + "' type='text/css'/>\n";
                }

                // editor
				String[] editorEditorCsses = Tools.getTokens(Constants.getString("editorEditorCss"), "\n");
                for(String editorEditorCss : editorEditorCsses) {
                    editorEditorCss = FormMailAction.checkEmailCssVersion(editorEditorCss);
                    cssStyle.append(FileTools.readFileContent(editorEditorCss, SetCharacterEncodingFilter.getEncoding())).append('\n');
                    cssLink += "<link rel='stylesheet' href='" + editorEditorCss + "' type='text/css'/>\n";
                }

                // Form specific csss (from form settings)
                String[] formSpecificCsses = Tools.getTokens(formSpecificCssStr, "\n");
                for(String formSpecificCss : formSpecificCsses) {
                    formSpecificCss = FormMailAction.checkEmailCssVersion(formSpecificCss);
                    cssStyle.append(FileTools.readFileContent(formSpecificCss, SetCharacterEncodingFilter.getEncoding())).append('\n');
                    cssLink += "<link rel='stylesheet' href='" + formSpecificCss + "' type='text/css'/>\n";
                }

				cssData += cssStyle.toString();
			} else {
				//nacitaj css styl
				InputStream is = Constants.getServletContext().getResourceAsStream("/css/email.css");
				if (is == null) {
					is = Constants.getServletContext().getResourceAsStream(Constants.getString("editorPageCss"));
					cssLink += "<link rel='stylesheet' href='" + Constants.getString("editorPageCss") + "' type='text/css'/>\n";
				} else
					cssLink += "<link rel='stylesheet' href='/css/email.css' type='text/css'/>\n";

				if (is != null) {
					BufferedReader br = new BufferedReader(new InputStreamReader(is, SetCharacterEncodingFilter.getEncoding()));
					String line;
					StringBuilder startBuf = new StringBuilder(cssData);
					while ((line = br.readLine()) != null)
						startBuf.append(line).append('\n');

					cssData = startBuf.toString();
				}
			}
		} catch (Exception ex) {
			Logger.error(FormMailAction.class, ex);
		}

		cssData += "</style>";
        // A BOM belongs at the start of a file, not inside concatenated inline CSS.
        cssData = cssData.replace("\uFEFF", "");

        if(Tools.isEmpty(cssLink)) cssLink = "";

        return new Pair<>(cssData, cssLink);
    }

    /**
     * Converts interactive controls in a form item to read-only email markup.
     *
     * @param itemHtml  source markup for the form item
     * @param stepItem  item whose submitted value is rendered
     * @param request  current HTTP request used to resolve saved selections
     * @return serialized body markup containing read-only control values, or an empty string for CAPTCHA
     */
    private String editFieldHtmlToEmailRender(String itemHtml, FormItemEntity stepItem, HttpServletRequest request) {
        if("captcha".equals(stepItem.getFieldType())) return "";

        if (itemHtml.contains("!INCLUDE"))
            itemHtml = Tools.replaceRegex(itemHtml, "!INCLUDE\\(.*?\\)!", "<span class=\"form-control emailInput-text\">" + getFieldValue(stepItem.getItemFormId()) + "</span>", true);

        boolean radioCheckboxAsText = Constants.getBoolean("formMailRenderRadioCheckboxText");
        String fieldValue = getFieldValue(stepItem.getItemFormId());

        Document doc = Jsoup.parseBodyFragment(itemHtml);

        // Loop input and handle text, radio and checkbox types
        for (Element input : doc.select("input")) {
            String inputType = input.attr("type");
            if(Tools.isEmpty(inputType)) inputType = "";

            if("radio".equals(inputType) || "checkbox".equals(inputType)) {
                boolean isSelected = isCheckboxOrRadioSelected(input.val(), stepItem.getItemFormId(), request);

                if ("radio".equals(inputType))
                    input.before( getHtmlForRadioInput(isSelected, radioCheckboxAsText) );
                else
                    input.before( getHtmlForCheckboxInput(isSelected, radioCheckboxAsText) );

                input.remove();
            } else {
                input.before("<span class=\"form-control emailInput-text\">" + fieldValue + "</span>");
                input.remove();
            }
        }

        // Loop all textareas
        for (Element textarea : doc.select("textarea")) {
            String textareaValue = fieldValue;
            if (SaveFormService.isFilterHtml(textarea.outerHtml())) {
                if (textareaValue != null) textareaValue = textareaValue.replaceAll("\\n", "<br/>");
            }
            textarea.before("<span class=\"form-control emailInput-textarea\" style=\"height: auto;\">" + textareaValue + "</span>");
            textarea.remove();
        }

        // Loop selects
        for (Element select : doc.select("select")) {
            Element readonlyValue = new Element("span");
            readonlyValue.addClass("form-control").addClass("emailInput-select");

            Element selectedOption = null;
            for (Element option : select.select("option")) {
                if (fieldValue != null && fieldValue.equals(option.val())) {
                    selectedOption = option;
                    break;
                }
            }

            if (selectedOption != null) readonlyValue.text(selectedOption.text());
            else readonlyValue.html(fieldValue == null ? "" : fieldValue);

            select.before(readonlyValue);
            select.remove();
        }

        // Remove help blocks
        doc.select("div.help-block").remove();

        return doc.body().html();
    }

    /**
     * Determines whether a radio button or checkbox value was selected.
     *
     * <p>Values saved in the current request flow take precedence over persisted form data.</p>
     *
     * @param inputValue  value represented by the rendered control
     * @param itemFormId  logical identifier of the form item
     * @param request  current HTTP request used to resolve saved selections
     * @return {@code true} when the value is selected
     */
    private boolean isCheckboxOrRadioSelected(String inputValue, String itemFormId, HttpServletRequest request) {
        String[] selectedValues = MultistepFormsService.getSavedSelectedValues(this.formName, itemFormId, request);
        if(selectedValues != null) return Arrays.asList(selectedValues).contains(inputValue);

        String values = this.formData.get(itemFormId);
        if(Tools.isEmpty(values)) return false;

        //for radiogroup you can have long text with commas, so we need to check if the whole value is equal to the input value first
        if (values.equals(inputValue)) return true;

        for(String value : Tools.getTokens(values, ",")) {
            if(value.equals(inputValue)) return true;
        }
        return false;
    }

    private String getFieldValue(String itemFormId) {
        String value = this.formData.get(itemFormId);
        if(Tools.isEmpty(value)) value = "&nbsp;";
        return value;
    }

    /**
     * Resolves the back and next button labels for a form step.
     *
     * <p>The final step uses its configured next label or the localized submit label.</p>
     *
     * @param currentStepId  identifier of the current form step
     * @return pair containing the back label followed by the next or submit label
     * @throws IllegalStateException if the requested step does not exist
     */
    private Pair<String, String> getButtonsLabels(Long currentStepId) {
        FormStepEntity actualStep = formStepsRepository.findById(currentStepId).orElse(null);

        if(actualStep == null) throw new IllegalStateException("getButtonsLabels() - form step was not found by provided params");

        String backBtnLabel;
        if(Tools.isNotEmpty(actualStep.getBackStepBtnLabel())) backBtnLabel = actualStep.getBackStepBtnLabel();
        else backBtnLabel = prop.getText("components.multistep.form.back_step");

        String nextBtnLabel;
        if(Tools.isNotEmpty(actualStep.getNextStepBtnLabel())) nextBtnLabel = actualStep.getNextStepBtnLabel();
        else {
            if(actualStep.isLastStep()) // last step
                nextBtnLabel = prop.getText("components.multistep.form.save_form");
            else // not last step
                nextBtnLabel = prop.getText("components.multistep.form.next_step");
        }

        return new Pair<>(backBtnLabel, nextBtnLabel);
    }

    private String getHtmlForRadioInput(boolean isSelected, boolean radioCheckboxAsText) {
        if (radioCheckboxAsText) {
            return isSelected
                ? "<span class='inputradio emailinput-radio input-checked'>[X]</span>"
                : "<span class='inputradio emailinput-radio input-unchecked'>[&nbsp;]</span>";
        } else {
            return isSelected
                ? "<input class='inputradio emailinput-radio input-checked' type='radio' checked disabled>"
                : "<input class='inputradio emailinput-radio input-unchecked' type='radio' disabled>";
        }
    }

    private String getHtmlForCheckboxInput(boolean isSelected, boolean radioCheckboxAsText) {
        if (radioCheckboxAsText) {
            return isSelected
                ? "<span class='inputcheckbox emailinput-cb input-checked'>[X]</span>"
                : "<span class='inputcheckbox emailinput-cb input-unchecked'>[&nbsp;]</span>";
        } else {
            return isSelected
                ? "<input class='inputcheckbox emailinput-cb input-checked' type='checkbox' checked disabled>"
                : "<input class='inputcheckbox emailinput-cb input-unchecked' type='checkbox' disabled>";
        }
    }
}
