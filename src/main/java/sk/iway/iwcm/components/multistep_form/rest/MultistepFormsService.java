package sk.iway.iwcm.components.multistep_form.rest;

import java.io.IOException;
import java.io.Serializable;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.apache.commons.text.StringEscapeUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import sk.iway.Html2Text;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.EditorToolsForCore;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.components.form_settings.rest.FormSettingsService;
import sk.iway.iwcm.components.forms.FormsEntity;
import sk.iway.iwcm.components.forms.FormsRepository;
import sk.iway.iwcm.components.forms.FormsService;
import sk.iway.iwcm.components.forms.RegExpEntity;
import sk.iway.iwcm.components.forms.RegExpRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepsRepository;
import sk.iway.iwcm.components.multistep_form.mvc.MultistepFormApp;
import sk.iway.iwcm.components.multistep_form.support.FormItemUsage;
import sk.iway.iwcm.components.multistep_form.support.FormProcessorInterface;
import sk.iway.iwcm.components.multistep_form.support.SaveFormException;
import sk.iway.iwcm.components.upload.XhrFileUploadService;
import sk.iway.iwcm.components.upload.XhrFileUploadServlet;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.form.FormDB;
import sk.iway.iwcm.form.FormFileRestriction;
import sk.iway.iwcm.form.FormMailAction;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.stat.ChartType;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.system.cluster.ClusterDB;
import sk.iway.iwcm.system.datatable.RowReorderDto;
import sk.iway.iwcm.system.datatable.RowReorderDto.RowReorderValue;
import sk.iway.iwcm.system.datatable.json.LabelValue;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.utils.Pair;

/**
 * Validates, stores, and submits multistep forms.
 *
 * <p>The service maintains intermediate values in the HTTP session, applies field,
 * anti-spam, and file validation, invokes optional form processors, and persists the
 * completed form through {@link SaveFormService}.</p>
 */
@Service
public class MultistepFormsService {

    public static final String SESSION_PREFIX = "MultistepForm_";
    public static final String MULTIUPLOAD_PREFIX = "multiupload";
    public static final String FILE_INPUT_FIELD_TYPE = "file_input";

    private static final String ALL_FILES_SIZE_SESSION_KEY_SUFFIX = "_allFilesSizeInKB";
    private static final String SELECTED_VALUES_SESSION_KEY_SUFFIX = "-selectedValues-";
    private static final String DRAFT_SESSION_KEY_SUFFIX = "-draft-";
    private static final String CONFIRMED_STEP_SUFFIX = "-confirmedStep-";
    private static final String ATTEMPT_SUFFIX = "-attempt";
    private static final String VALIDATION_FIELDS_CACHE_PREFIX = "multistep_form.validationFields.";
    private static final int VALIDATION_FIELDS_CACHE_MINUTES = 60;

    private static final String ITEM_KEY_LABEL_PREFIX = "components.formsimple.label.";
    private static final String ITEM_KEY_HIDE_FIELDS_PREFIX = "components.formsimple.hide.";
    private static final String ITEM_KEY_INPUT_PREFIX = "components.formsimple.input.";
    private static final String MULTIPLE_CHOICE_SELECTOR = "input[type=checkbox], select[multiple]:not([disabled]):has(option)";
    private static final String AUTOCOMPLETE_FIELD_TYPE = "autocomplete";
    private static final String INVALID_OPTION_KEY = "components.multistep_form.invalid_option";
    private static final int AUTOCOMPLETE_MIN_TERM_LENGTH = 2;
    private static final int AUTOCOMPLETE_MAX_OPTIONS = 30;

    public static final String VISIBILITY_TAB = "visibilityConditions";
    public static final String REQUIREMENT_TAB = "requirementConditions";
    public static final String STATISTICS_TAB = "stat";

    private final SaveFormService saveFormService;
    private final FormsRepository formsRepository;
    private final FormItemsRepository formItemsRepository;
    private final FormStepsRepository formStepsRepository;
    private final FormSettingsRepository formSettingsRepository;

    @Autowired
    public MultistepFormsService(SaveFormService saveFormService, FormsRepository formsRepository, FormItemsRepository formItemsRepository, FormStepsRepository formStepsRepository, FormSettingsRepository formSettingsRepository) {
        this.saveFormService = saveFormService;
        this.formsRepository = formsRepository;
        this.formItemsRepository = formItemsRepository;
        this.formStepsRepository = formStepsRepository;
        this.formSettingsRepository = formSettingsRepository;
    }

    /* ********** PUBLIC STATIC - small support methods ********** */

    /**
     * Build the session key used to store per-form, per-request step data.
     *
     * @param formName logical form name
     * @param request  HTTP request providing the CSRF token header
     * @return stable session key in format {@code MultistepForm_<formName>_<domainId>_<csrf>}
     */
    public static final String getSessionKey(String formName, HttpServletRequest request) {
        return getNewSessionKey(formName, request.getHeader("X-CSRF-Token"));
    }

    /**
     * Build a new session key for the given form and CSRF token.
     *
     * @param formName logical form name
     * @param csrf     CSRF token value
     * @return session key string
     */
    public static final String getNewSessionKey(String formName, String csrf) {
        StringBuilder sessionKey = new StringBuilder(SESSION_PREFIX);
        sessionKey.append(formName).append("_");
        sessionKey.append(CloudToolsForCore.getDomainId());
        sessionKey.append("_").append(csrf);
        return sessionKey.toString();
    }

    /**
     * Reads the {@code formName} value from a parameter map.
     *
     * @param params map potentially containing key {@code formName}
     * @return form name, or an empty string when the value is missing
     */
    public static final String getFormName(Map<String, String> params) {
        String formName = Tools.getStringValue(params.get("formName"), "");
        return formName;
    }

    /**
     * Reads the {@code formName} parameter from the request.
     *
     * @param request HTTP request containing parameter {@code formName}
     * @return form name, or an empty string when the parameter is missing
     */
    public static final String getFormName(HttpServletRequest request) {
        String formName = Tools.getStringValue(request.getParameter("formName"), "");
        return formName;
    }

    /**
     * Provide available regular expression validations sorted by code as label/value pairs for UI.
     *
     * @param regExpRepository repository of regex definitions
     * @param request          request used to resolve localized titles
     * @return list of label/value options
     */
    public static final List<LabelValue> getRegExOptions(RegExpRepository regExpRepository, HttpServletRequest request) {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );
        List<LabelValue> options = new ArrayList<>();
        List<RegExpEntity> regularExpressions = regExpRepository.findAll(Sort.by(Sort.Order.asc("type").ignoreCase()));

        for(RegExpEntity regEx : regularExpressions)
            options.add( new LabelValue(regEx.getType() + " - " + prop.getText(regEx.getTitle()), regEx.getId() + ""));

        return options;
    }

    /**
     * Provide supported form field types as label/value pairs.
     *
     * @param request request used to resolve localized labels
     * @return pair containing localized visible options and technical iterable/text classifications
     */
    public static final Pair<List<LabelValue>, List<LabelValue>> getFieldTypes(HttpServletRequest request) {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );

        List<LabelValue> visibleOptions = new ArrayList<>();
        List<LabelValue> technicalOptions = new ArrayList<>();
        Map<String, String> formsimpleFields = prop.getTextStartingWith(ITEM_KEY_LABEL_PREFIX);

        for(Entry<String, String> entry : formsimpleFields.entrySet()) {
            // Get html code of this field type
            String htmlCode = prop.getText(ITEM_KEY_INPUT_PREFIX + entry.getKey().substring(ITEM_KEY_LABEL_PREFIX.length()));
            // Skip prohibited submit buttons
            if(htmlCode != null && (htmlCode.toLowerCase().contains("type=\"submit\"") || htmlCode.toLowerCase().contains("type=\'submit\'")) )
                continue;

            String value = entry.getKey().substring(ITEM_KEY_LABEL_PREFIX.length());
            visibleOptions.add(new LabelValue(entry.getValue(), value));

            String inputType = isFieldtypeIterable(value, prop) ? "iterable" : "text";

            technicalOptions.add(new LabelValue(inputType, value));
        }

        //sort by label
        visibleOptions.sort((o1, o2) -> o1.getLabel().compareToIgnoreCase(o2.getLabel()));

        return new Pair<>(visibleOptions, technicalOptions);
    }

    public static final boolean isFieldtypeIterable(String fieldType, HttpServletRequest request) {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );
        return isFieldtypeIterable(fieldType, prop);
    }

    /**
     * Determine whether a form field stores an asynchronously uploaded attachment.
     *
     * @param fieldType configured form field type
     * @return {@code true} for multi-upload variants and the single-file input
     */
    public static final boolean isFileUploadField(String fieldType) {
        return fieldType != null && (fieldType.startsWith(MULTIUPLOAD_PREFIX) || FILE_INPUT_FIELD_TYPE.equals(fieldType));
    }

    private static boolean isFieldtypeIterable(String fieldType, Prop prop) {
        String htmlCode = prop.getText(ITEM_KEY_INPUT_PREFIX + fieldType);
        return AUTOCOMPLETE_FIELD_TYPE.equals(fieldType) || (htmlCode != null && htmlCode.contains("${iterable}"));
    }

    /**
     * Provide visibility configuration per field type (which technical fields are hidden).
     * Adds a special option {@code allwaysHidden}.
     *
     * @param request request used to resolve localized labels
     * @return list of visibility label/value pairs
     */
    public static final List<LabelValue> getFiledTypeVisibility(HttpServletRequest request) {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );

        List<LabelValue> options = new ArrayList<>();
        Map<String, String> formsimpleFields = prop.getTextStartingWith(ITEM_KEY_HIDE_FIELDS_PREFIX);

        for(Entry<String, String> entry : formsimpleFields.entrySet()) {
            options.add(new LabelValue(entry.getValue(), entry.getKey().substring(ITEM_KEY_HIDE_FIELDS_PREFIX.length())));
        }

        options.add(new LabelValue("id,formName", "allwaysHidden"));
        options.add(new LabelValue("itemFormId", "hiddenOnCreate"));
        return options;
    }

    /**
     * Clears values that are not available for the selected form item type.
     *
     * @param entity form item being saved
     * @param request request used to resolve the field visibility configuration
     */
    public static final void clearUnsupportedItemValues(FormItemEntity entity, HttpServletRequest request) {
        if(entity == null || Tools.isEmpty(entity.getFieldType())) return;

        String visibilityType = entity.getFieldType();
        if("new-row".equals(visibilityType)) visibilityType = "novy-riadok";
        else if("empty-column".equals(visibilityType)) visibilityType = "prazdny-stlpec";

        BeanWrapperImpl entityWrapper = new BeanWrapperImpl(entity);
        for(LabelValue visibility : getFiledTypeVisibility(request)) {
            if(visibilityType.equals(visibility.getValue()) == false) continue;

            for(String fieldName : Tools.getTokens(visibility.getLabel(), ",")) {
                if(entityWrapper.isWritableProperty(fieldName) == false) continue;

                if("regexValidationArr".equals(fieldName)) {
                    entity.setRegexValidationArr(new Integer[0]);
                    entity.setRegexValidation("");
                } else {
                    Class<?> propertyType = entityWrapper.getPropertyType(fieldName);
                    if(String.class.equals(propertyType)) entityWrapper.setPropertyValue(fieldName, "");
                    else if(Boolean.class.equals(propertyType) || boolean.class.equals(propertyType)) entityWrapper.setPropertyValue(fieldName, false);
                    else entityWrapper.setPropertyValue(fieldName, null);
                }
            }
            break;
        }

        if(getRowViewItemTypes().contains(entity.getFieldType())) {
            entity.setShowStat(false);
            entity.setChartType(ChartType.NOT_CHART.getKey());
            entity.setTopCount(0);
            entity.setShowOtherCount(false);
            entity.setShowUnanswered(false);
            entity.setCompareInsensitive(false);
            entity.setUseColorScheme(false);
            entity.setColorScheme(null);
        }
    }

    /**
     * Provide tab visibility configuration per field type.
     * <p>
     * Depending on the field type, returns the visibility, requirement, and statistics
     * tabs that should be shown in administration.
     *
     * @param request request used to resolve localized labels and field metadata
     * @return list mapping field type to a comma-separated list of visible tabs
     */
    public static final List<LabelValue> getFieldTabVisibility(HttpServletRequest request) {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );

        List<LabelValue> options = new ArrayList<>();
        Map<String, String> formsimpleFields = prop.getTextStartingWith(ITEM_KEY_LABEL_PREFIX);

        List<LabelValue> fieldVisibility = getFiledTypeVisibility(request);
        Map<String, List<String>> fieldVisibilityMap = fieldVisibility.stream().collect(Collectors.toMap(fv -> fv.getValue(), fv -> List.of( Tools.getTokens(fv.getLabel(), ",") )));

        for(Entry<String, String> entry : formsimpleFields.entrySet()) {
            String type = entry.getKey().substring(ITEM_KEY_LABEL_PREFIX.length());

            if(getRowViewItemTypes().contains(type)) {
                options.add(new LabelValue(VISIBILITY_TAB + "," + REQUIREMENT_TAB + "," + STATISTICS_TAB, type));
            } else if("captcha".equals(type) || "verify_code".equals(type)) {
                options.add(new LabelValue(VISIBILITY_TAB + "," + REQUIREMENT_TAB, type));
            } else if(fieldVisibilityMap.getOrDefault(type, List.of()).contains("required")) {
                options.add(new LabelValue(REQUIREMENT_TAB, type));
            } else {
                options.add(new LabelValue("", type));
            }
        }

        return options;
    }

    /**
     * Get the next step following the provided step within a form sequence.
     *
     * @param formName      logical form name
     * @param currentStep current step entity
     * @param repo          repository used to fetch ordered steps
     * @return next step entity or {@code null} if current step is the last
     * @throws IllegalStateException when the expected next step does not exist in the current domain
     */
    public static final FormStepEntity getNextStep(String formName, FormStepEntity currentStep, FormStepsRepository repo) {
        // Return null indicating its last step and there are no more steps
        if(currentStep.isLastStep()) return null;

        return repo.getStepByPosition(formName, currentStep.getCurrentPosition() + 1, CloudToolsForCore.getDomainId())
            .orElseThrow(() -> new IllegalStateException("Given currentStepId: " + currentStep.getId() + " for form " + formName + " does NOT exist") );
    }

    /**
     * Get the step preceding the provided step within a form sequence.
     *
     * @param formName logical form name
     * @param currentStep current step entity
     * @param repo repository used to fetch ordered steps
     * @return previous step entity or {@code null} if current step is the first
     * @throws IllegalStateException when the expected previous step does not exist in the current domain
     */
    public static final FormStepEntity getPreviousStep(String formName, FormStepEntity currentStep, FormStepsRepository repo) {
        if(currentStep.getCurrentPosition() == null || currentStep.getCurrentPosition() <= 1) return null;

        return repo.getStepByPosition(formName, currentStep.getCurrentPosition() - 1, CloudToolsForCore.getDomainId())
            .orElseThrow(() -> new IllegalStateException("Previous step for currentStepId: " + currentStep.getId() + " and form " + formName + " does NOT exist") );
    }

    /**
     * Return technical field types used only for row/column layout in the form editor.
     *
     * @return list of non-input layout item field types
     */
    public static final List<String> getRowViewItemTypes() {
        return List.of("novy-riadok", "prazdny-stlpec", "new-row", "empty-column");
    }

    /**
     * Resolve human-readable field name for validation and UI messages.
     *
     * @param stepItem form item definition
     * @param prop     localization provider
     * @return localized field label or plain text extracted from custom HTML label
     */
    public static final String getFieldName (FormItemEntity stepItem, Prop prop) {
        String fieldName = "";
        if(Tools.isEmpty(stepItem.getLabel())) fieldName = prop.getText(ITEM_KEY_LABEL_PREFIX + stepItem.getFieldType());
        else fieldName = new Html2Text( StringEscapeUtils.unescapeHtml4(stepItem.getLabel()) ).getText();
        return fieldName;
    }

    /**
     * Extract chart statistics parameters from request.
     *
     * @param request HTTP request containing optional {@code formName} and {@code itemFormId}
     * @return pair of {@code (formName, itemFormId)} when both are present, otherwise {@code null}
     */
    public static final Pair<String, String> getChartStatInfo(HttpServletRequest request) {
        String formName = Tools.getStringValue(request.getParameter("formName"), "");
        String itemFormId = Tools.getStringValue(request.getParameter("itemFormId"), "");

        if(Tools.isNotEmpty(formName) && Tools.isNotEmpty(itemFormId)) return new Pair<>(formName, itemFormId);
        else return null;
    }

    /* ********** PUBLIC - support methods ********** */

    /**
     * Resolves the settings identifier of a form in the current domain.
     *
     * @param formName logical form name
     * @return form settings identifier, or {@code -1} when the form is not found
     */
    public final int getFormId(String formName) {
        if(Tools.isEmpty(formName)) return -1;
        Long formId = formSettingsRepository.findId(formName, CloudToolsForCore.getDomainId());
        return formId != null ? formId.intValue() : -1;
    }

    /**
     * Resolves a form settings identifier through the registered service bean.
     *
     * @param formName logical form name
     * @return form settings identifier, or {@code -1} when the form is not found
     */
    public static int getFormIdStatic(String formName) {
        //get SpringBean
        MultistepFormsService multistepFormsService = Tools.getSpringBean("multistepFormsService", MultistepFormsService.class);
        return multistepFormsService.getFormId(formName);
    }

    /**
     * Validate whether provided form and step represent an allowed step for current session.
     *
     * @param formName      logical form name
     * @param currentStepId step id to validate
     * @param request       request with session context
     * @return {@code true} when the step exists and is permitted in current session
     */
    public final boolean validateFormInfo(String formName, Long currentStepId, HttpServletRequest request) {
        return getValidStepEntity(formName, currentStepId, request) != null;
    }

    /**
     * Load values previously saved for a step and prepare metadata for temporary uploads.
     *
     * @param formName logical form name
     * @param stepId step identifier
     * @param request request containing the form session
     * @return pair containing saved values and Dropzone-compatible upload metadata
     */
    public final Pair<JSONObject, JSONObject> getSavedStepData(String formName, Long stepId, HttpServletRequest request) {
        return getStepData(formName, stepId, request, false);
    }

    /**
     * Returns unconfirmed step values and metadata for completed temporary uploads.
     *
     * @param formName logical form name
     * @param stepId step identifier
     * @param request request identifying the form instance
     * @return draft values and upload metadata, without changing confirmed answers
     */
    public final Pair<JSONObject, JSONObject> getDraftStepData(String formName, Long stepId, HttpServletRequest request) {
        // Upload cleanup can write the draft back. Do not overwrite a newer save or a completed attempt.
        synchronized (request.getSession()) {
            return getStepData(formName, stepId, request, true);
        }
    }

    private JSONObject getStepDraft(String formName, Long stepId, HttpServletRequest request) {
        Object value = request.getSession().getAttribute(getSessionKey(formName, request) + DRAFT_SESSION_KEY_SUFFIX + stepId);
        return value instanceof String json ? new JSONObject(json) : new JSONObject();
    }

    /**
     * Prepares confirmed or draft values and removes unavailable uploads from the stored values.
     *
     * @param formName logical form name
     * @param stepId step identifier
     * @param request request identifying the form instance and its session
     * @param draft whether to read draft values instead of confirmed answers
     * @return field values and metadata for available temporary uploads
     */
    private Pair<JSONObject, JSONObject> getStepData(String formName, Long stepId, HttpServletRequest request, boolean draft) {
        JSONObject savedValues = new JSONObject();
        JSONObject savedFiles = new JSONObject();
        String sessionKey = getSessionKey(formName, request);
        String sessionPrefix = sessionKey + "_";
        HttpSession session = request.getSession();
        JSONObject draftValues = draft ? getStepDraft(formName, stepId, request) : new JSONObject();
        XhrFileUploadService uploadService = XhrFileUploadServlet.getService();

        for(FormItemEntity stepItem : getStepItemsForValidation(formName, stepId)) {
            if("captcha".equals(stepItem.getFieldType())) continue;

            String itemFormId = stepItem.getItemFormId();
            Object sessionValueObject = draft ? draftValues.opt(itemFormId) : session.getAttribute(sessionPrefix + itemFormId);
            if(sessionValueObject == null || JSONObject.NULL.equals(sessionValueObject)) continue;

            String sessionValue = sessionValueObject.toString();
            if(isFileUploadField(stepItem.getFieldType())) {
                JSONObject fileMetadata = new JSONObject();
                List<String> validFileKeys = new ArrayList<>();

                for(String fileKey : Tools.getTokens(sessionValue, ";")) {
                    String filePath = uploadService.getTempFilePath(fileKey);
                    if(Tools.isEmpty(filePath)) continue;

                    IwcmFile file = new IwcmFile(filePath);
                    if(file.exists() == false) continue;

                    String originalFileName = uploadService.getOriginalFileName(fileKey);
                    if(Tools.isEmpty(originalFileName)) continue;

                    JSONObject fileInfo = new JSONObject();
                    fileInfo.put("key", fileKey);
                    fileInfo.put("name", originalFileName);
                    fileInfo.put("size", file.length());
                    fileInfo.put("success", true);
                    if(FileTools.isImage(originalFileName) && originalFileName.toLowerCase(Locale.ROOT).endsWith(".svg") == false) {
                        String thumbnailUrl = UriComponentsBuilder.fromPath("/rest/v1/multistep-form/temp-file-preview")
                            .queryParam("form-name", formName)
                            .queryParam("file-key", fileKey)
                            .build()
                            .encode()
                            .toUriString();
                        fileInfo.put("thumbnailUrl", thumbnailUrl);
                    }

                    validFileKeys.add(fileKey);
                    fileMetadata.put(fileKey, fileInfo);
                }

                String validSessionValue = String.join(";", validFileKeys);
                savedValues.put(itemFormId, validSessionValue);
                if(draft) draftValues.put(itemFormId, validSessionValue);
                else session.setAttribute(sessionPrefix + itemFormId, validSessionValue);
                // Empty draft metadata must override an older confirmed upload.
                if(draft || fileMetadata.length() > 0) savedFiles.put(itemFormId, fileMetadata);
            } else {
                String[] selectedValues = draft ? null : getSavedSelectedValues(sessionKey, itemFormId, sessionValueObject, session);
                if(draft) {
                    savedValues.put(itemFormId, sessionValueObject);
                } else if(selectedValues != null) {
                    savedValues.put(itemFormId, new JSONArray(selectedValues));
                } else {
                    savedValues.put(itemFormId, sessionValue);
                }
            }
        }

        if(draft && !savedFiles.isEmpty()) {
            session.setAttribute(sessionKey + DRAFT_SESSION_KEY_SUFFIX + stepId, draftValues.toString());
        }
        return new Pair<>(savedValues, savedFiles);
    }

    /**
     * Stores a complete draft of the current step without field validation or submission side effects.
     * Only configured fields are accepted; CAPTCHA responses and widget metadata are not retained.
     * Plain strings are restored through control values; rich text is sanitized before editor restoration.
     *
     * @param formName logical form name
     * @param stepId current step identifier
     * @param request request containing field values and the form session
     * @throws SaveFormException when cookie or CSRF checks fail
     * @throws IOException when reading the JSON body fails
     * @throws IllegalStateException when the form or step is not permitted, the form counter is invalid,
     *         or the request body is empty
     * @throws IllegalArgumentException when a configured field contains unsupported JSON values
     */
    public final void saveStepDraft(String formName, Long stepId, HttpServletRequest request) throws SaveFormException, IOException {
        synchronized (request.getSession()) {
            saveStepDraftLocked(formName, stepId, request);
        }
    }

    private void saveStepDraftLocked(String formName, Long stepId, HttpServletRequest request) throws SaveFormException, IOException {
        FormStepEntity step = getValidStepEntity(formName, stepId, request);
        if(step == null) throw new IllegalStateException("Invalid form or step for draft saving.");
        beforeStepSaveCheck(false, request);
        JSONObject received = readLogicalFormValues(formName, request);
        JSONObject draft = filterDraftValues(getStepItemsForValidation(formName, stepId), received, true);
        // A changed draft is still unconfirmed. It cannot leave a previously confirmed route usable.
        JSONObject confirmed = getConfirmedValues(formName, stepId, request);
        if (!draft.similar(confirmed)) invalidateStepConfirmations(getSessionKey(formName, request), step.getCurrentPosition(), request.getSession());
        request.getSession().setAttribute(getSessionKey(formName, request) + DRAFT_SESSION_KEY_SUFFIX + stepId, draft.toString());
    }

    /** Back replaces the whole draft. Next only supplies edits to conditionally hidden fields. */
    private static JSONObject filterDraftValues(List<FormItemEntity> items, JSONObject received, boolean complete) {
        JSONObject draft = new JSONObject();
        for(FormItemEntity item : items) {
            if("captcha".equals(item.getFieldType())) continue;
            Object value = received.opt(item.getItemFormId());
            if(value == null && !complete) continue;
            if(value == null) value = "";
            if(value instanceof JSONArray values) {
                for(Object selected : values) {
                    if(!(selected instanceof String)) throw new IllegalArgumentException("Draft selections must be strings.");
                }
            } else if(!(value instanceof String)) {
                throw new IllegalArgumentException("Draft field values must be strings or string arrays.");
            }
            if("wysiwyg".equalsIgnoreCase(item.getFieldType())) {
                if(!(value instanceof String html)) throw new IllegalArgumentException("Rich text drafts must be strings.");
                value = AllowSafeHtmlAttributeConverter.sanitize(html);
            }
            draft.put(item.getItemFormId(), value);
        }
        return draft;
    }

    /**
     * Removes all drafts for the completed or definitively terminated form instance.
     *
     * @param formName logical form name
     * @param request request identifying the form instance and its session
     */
    public final void clearStepDrafts(String formName, HttpServletRequest request) {
        String prefix = getSessionKey(formName, request) + DRAFT_SESSION_KEY_SUFFIX;
        List<String> keys = java.util.Collections.list(request.getSession().getAttributeNames());
        keys.stream().filter(key -> key.startsWith(prefix)).forEach(request.getSession()::removeAttribute);
    }

    /** Keep hidden edits separate from confirmed answers. Older clients omit edits and retain their previous draft. */
    private void updateDraftAfterSave(String formName, Long stepId, List<FormItemEntity> items, StepVisibility visibility,
            JSONObject edits, JSONObject confirmed, HttpServletRequest request) {
        JSONObject draft = getStepDraft(formName, stepId, request);
        if (draft.isEmpty() && edits.isEmpty()) return;
        // Refresh existing visible entries after normalization and processor changes.
        for (String id : confirmed.keySet()) {
            if (draft.has(id) && !visibility.hiddenFields().contains(id)) draft.put(id, confirmed.get(id));
        }
        for (FormItemEntity item : items) {
            String id = item.getItemFormId();
            if (!edits.has(id)) continue;
            // Individual radios share one answer. A selected visible option always wins.
            boolean hiddenRadio = visibility.hiddenRadioIds().contains(item.getId()) && asArray(id, confirmed).length == 0;
            if (visibility.hiddenFields().contains(id) || hiddenRadio) draft.put(id, edits.get(id));
        }
        if (!draft.isEmpty()) {
            request.getSession().setAttribute(getSessionKey(formName, request) + DRAFT_SESSION_KEY_SUFFIX + stepId, draft.toString());
        }
    }

    /**
     * Returns exact saved choices while their legacy string value remains unchanged.
     *
     * @param formName logical form name
     * @param itemFormId logical field identifier
     * @param request request containing the current form session
     * @return exact choices, or {@code null} for legacy or processor-modified values
     */
    static String[] getSavedSelectedValues(String formName, String itemFormId, HttpServletRequest request) {
        String sessionKey = getSessionKey(formName, request);
        HttpSession session = request.getSession();
        Object sessionValue = session.getAttribute(sessionKey + "_" + itemFormId);
        return getSavedSelectedValues(sessionKey, itemFormId, sessionValue, session);
    }

    /**
     * Checks exact choices against an already loaded answer, including changes made by custom processors.
     *
     * @param sessionKey key identifying the form instance
     * @param itemFormId logical field identifier
     * @param sessionValue current confirmed answer, which may be {@code null}
     * @param session session containing the saved choice array
     * @return stored choices when their joined value matches the answer, otherwise {@code null}
     */
    private static String[] getSavedSelectedValues(String sessionKey, String itemFormId, Object sessionValue, HttpSession session) {
        Object selectedValues = session.getAttribute(sessionKey + SELECTED_VALUES_SESSION_KEY_SUFFIX + itemFormId);
        if(selectedValues instanceof String[] values && sessionValue != null && sessionValue.toString().equals(Tools.join(values, ","))) {
            return values;
        }
        return null;
    }

    /**
     * Resolves a previewable temporary image owned by the current form session.
     *
     * <p>The file key must belong to an upload field stored in the session. Missing
     * files, unsupported image formats, and SVG files are rejected.</p>
     *
     * @param formName logical form name
     * @param fileKey temporary upload key
     * @param request request containing the form session
     * @return validated image file, or {@code null} when it cannot be previewed
     */
    public IwcmFile getSavedTempFilePreview(String formName, String fileKey, HttpServletRequest request) {
        if(Tools.isEmpty(formName) || Tools.isEmpty(fileKey) || fileKey.length() > 100 || fileKey.matches("[A-Za-z0-9]+") == false) return null;

        Set<String> fileFieldSuffixes = getFormItemsForValidation(formName).stream()
            .filter(item -> isFileUploadField(item.getFieldType()))
            .map(item -> "_" + item.getItemFormId())
            .collect(Collectors.toSet());
        if(fileFieldSuffixes.isEmpty()) return null;

        HttpSession session = request.getSession(false);
        if(session == null) return null;

        String sessionPrefix = SESSION_PREFIX + formName + "_" + CloudToolsForCore.getDomainId() + "_";
        Enumeration<String> attributeNames = session.getAttributeNames();
        while(attributeNames.hasMoreElements()) {
            String attributeName = attributeNames.nextElement();
            if(attributeName.startsWith(sessionPrefix) == false) continue;

            Object sessionValue = session.getAttribute(attributeName);
            if(sessionValue == null) continue;

            List<String> fileValues = new ArrayList<>();
            int draftSuffix = attributeName.lastIndexOf(DRAFT_SESSION_KEY_SUFFIX);
            boolean stepDraft = draftSuffix >= sessionPrefix.length()
                && session.getAttribute(attributeName.substring(0, draftSuffix) + MultistepFormApp.COUNTER) instanceof Integer;
            if(stepDraft && sessionValue instanceof String json) {
                JSONObject draft = new JSONObject(json);
                for(String suffix : fileFieldSuffixes) fileValues.add(draft.optString(suffix.substring(1), ""));
            } else if(fileFieldSuffixes.stream().anyMatch(attributeName::endsWith)) {
                fileValues.add(sessionValue.toString());
            }
            for(String savedFileKey : Tools.getTokens(String.join(";", fileValues), ";")) {
                if(fileKey.equals(savedFileKey)) {
                    String filePath = XhrFileUploadServlet.getService().getTempFilePath(fileKey);
                    if(Tools.isEmpty(filePath)) return null;

                    IwcmFile file = new IwcmFile(filePath);
                    String originalFileName = XhrFileUploadServlet.getService().getOriginalFileName(fileKey);
                    boolean previewableImage = file.exists() && Tools.isNotEmpty(originalFileName) && FileTools.isImage(originalFileName) && originalFileName.toLowerCase(Locale.ROOT).endsWith(".svg") == false;
                    return previewableImage ? file : null;
                }
            }
        }

        return null;
    }

    /**
     * Return matching configured options for an autocomplete form item.
     *
     * @param formName form name used to validate the current session; the item's form name is used when empty
     * @param stepId current form step
     * @param itemId autocomplete form item
     * @param term text entered by the user; at least two characters are required
     * @param request current form request
     * @return matching label/value options
     */
    public final List<LabelValue> getAutocompleteOptions(String formName, Long stepId, Long itemId, String term, HttpServletRequest request) {
        List<LabelValue> options = new ArrayList<>();
        if(stepId == null || stepId < 1L || itemId == null || itemId < 1L) return options;

        FormItemEntity item = formItemsRepository.findById(itemId).orElse(null);
        int domainId = CloudToolsForCore.getDomainId();
        if(item == null) return options;

        String sessionFormName = Tools.isNotEmpty(formName) ? formName : item.getFormName();
        if(AUTOCOMPLETE_FIELD_TYPE.equals(item.getFieldType()) == false ||
            stepId.equals(item.getStepId()) == false || item.getDomainId() == null || item.getDomainId() != domainId ||
            Tools.isEmpty(item.getFormName()) || item.getFormName().equalsIgnoreCase(sessionFormName) == false ||
            validateFormInfo(sessionFormName, stepId, request) == false) {
            return options;
        }

        String normalizedTerm = normalizeAutocompleteValue(term);
        if(normalizedTerm.length() < AUTOCOMPLETE_MIN_TERM_LENGTH) return options;

        for(LabelValue option : FormsService.getIterableOptions(item.getValue(), item.getFieldType(), Prop.getInstance(request))) {
            if(normalizeAutocompleteValue(option.getLabel()).contains(normalizedTerm) || normalizeAutocompleteValue(option.getValue()).contains(normalizedTerm)) {
                options.add(option);
                if(options.size() >= AUTOCOMPLETE_MAX_OPTIONS) break;
            }
        }

        return options;
    }

    /**
     * Backward-compatible variant for callers that do not provide the form instance name.
     *
     * @param stepId current form step
     * @param itemId autocomplete form item
     * @param term text entered by the user
     * @param request current form request
     * @return matching label/value options
     */
    public final List<LabelValue> getAutocompleteOptions(Long stepId, Long itemId, String term, HttpServletRequest request) {
        return getAutocompleteOptions(null, stepId, itemId, term, request);
    }

    private static String normalizeAutocompleteValue(String value) {
        return DB.internationalToEnglish(Tools.getStringValue(value, "")).trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Build available source fields for condition builder up to the current step.
     *
     * @param formName logical form name
     * @param stepId   current step id
     * @param prop     localization provider
     * @return sorted condition field options grouped by step labels
     */
    public final List<LabelValue> getAvailableConditionFields(String formName, Long stepId, Prop prop) {
        return getAvailableConditionFields(formName, stepId, null, prop);
    }

    /**
     * Builds condition sources excluding the edited field and all radio options sharing its logical ID.
     *
     * @param formName logical form name
     * @param stepId current step ID
     * @param itemId edited item ID, or {@code null} to include all fields
     * @param prop localization provider
     * @return available source fields in form display order
     */
    public final List<LabelValue> getAvailableConditionFields(String formName, Long stepId, Long itemId, Prop prop) {
        int currentPosition = new SimpleQuery().forInt("SELECT current_position FROM form_steps WHERE id = ? AND domain_id = ?", stepId, CloudToolsForCore.getDomainId());

        Map<Long, String> stepNames = new HashMap<>();
        Map<Long, Integer> stepPositions = new HashMap<>();
        List<Long> stepsIds = new ArrayList<>();
        for(FormStepEntity fse : formStepsRepository.getStepsUpToPosition(formName, currentPosition, CloudToolsForCore.getDomainId())) {
            stepNames.put(fse.getId(), prop.getText("components.form_items.step_title") + " " + fse.getCurrentPosition());
            stepPositions.put(fse.getId(), fse.getCurrentPosition());
            stepsIds.add(fse.getId());
        }

        List<FormItemEntity> fields = formItemsRepository.findAllByFormNameAndStepIdInAndDomainId(formName, stepsIds, CloudToolsForCore.getDomainId());
        String excludedItemFormId = fields.stream()
            .filter(field -> itemId != null && itemId.equals(field.getId()))
            .map(FormItemEntity::getItemFormId)
            .findFirst().orElse(null);
        List<LabelValue> options = sortFields(fields, stepPositions, stepNames, prop);
        if (excludedItemFormId != null) {
            options.removeIf(option -> excludedItemFormId.equals(option.getValue()));
        }
        return options;
    }

    /**
     * Build condition field options from arbitrary field collection.
     *
     * @param fields   fields to transform into options
     * @param formName logical form name used to resolve step labels/positions
     * @param prop     localization provider
     * @return sorted options in format {@code (Step X) Field Name}
     */
    public final List<LabelValue> prepareConditionFieldOptions(List<FormItemEntity> fields, String formName, Prop prop) {
        Map<Long, String> stepNames = new HashMap<>();
        Map<Long, Integer> stepPositions = new HashMap<>();

        for(FormStepEntity fse : formStepsRepository.findAllByFormNameAndDomainId(formName, CloudToolsForCore.getDomainId())) {
            stepNames.put(fse.getId(), prop.getText("components.form_items.step_title") + " " + fse.getCurrentPosition());
            stepPositions.put(fse.getId(), fse.getCurrentPosition());
        }

        return sortFields(fields, stepPositions, stepNames, prop);
    }

    /**
     * Resolves selectable condition values from fields in the current and preceding steps.
     * Radio options sharing a logical ID contribute to the same list, regardless of their adjacency.
     *
     * @param formName logical form name
     * @param stepId current step ID
     * @param prop localization provider
     * @return options by logical field ID; text fields have no entry
     */
    public Map<String, List<LabelValue>> getConditionValueOptions(String formName, Long stepId, Prop prop) {
        int domainId = CloudToolsForCore.getDomainId();
        int position = new SimpleQuery().forInt("SELECT current_position FROM form_steps WHERE id = ? AND domain_id = ?", stepId, domainId);
        Map<Long, Integer> stepPositions = new HashMap<>();
        for (FormStepEntity step : formStepsRepository.getStepsUpToPosition(formName, position, domainId)) {
            stepPositions.put(step.getId(), step.getCurrentPosition());
        }
        List<FormItemEntity> fields = formItemsRepository.findAllByFormNameAndStepIdInAndDomainId(formName, new ArrayList<>(stepPositions.keySet()), domainId)
            .stream().sorted(Comparator.comparingInt((FormItemEntity field) -> stepPositions.get(field.getStepId()))
                .thenComparingInt(field -> field.getSortPriority() == null ? 0 : field.getSortPriority())).toList();
        return prepareConditionValueOptions(fields, prop);
    }

    /** Resolves configured choices using the same option parser as the rendered form. */
    static Map<String, List<LabelValue>> prepareConditionValueOptions(List<FormItemEntity> fields, Prop prop) {
        Map<String, List<LabelValue>> result = new LinkedHashMap<>();
        for (FormItemEntity field : fields) {
            boolean iterable = isFieldtypeIterable(field.getFieldType(), prop);
            boolean singleChoice = "radio".equals(field.getFieldType()) || "checkbox".equals(field.getFieldType());
            if (iterable == false && singleChoice == false) continue;

            List<LabelValue> options = result.computeIfAbsent(field.getItemFormId(), key -> new ArrayList<>());
            List<LabelValue> choices = iterable ? FormsService.getIterableOptions(field.getValue(), field.getFieldType(), prop)
                : List.of(new LabelValue(field.getValue(), field.getValue()));
            for (LabelValue choice : choices) {
                // Empty answers use the is_empty / is_not_empty operators.
                if (Tools.isNotEmpty(choice.getValue()) && options.stream().noneMatch(option -> choice.getValue().equals(option.getValue()))) {
                    options.add(choice);
                }
            }
        }
        return result;
    }

    /**
     * Builds reverse-condition links using the first referenced item in form display order.
     *
     * @param fields referenced items scoped to the form and current domain
     * @param formName form whose step positions and labels are used
     * @param prop localization provider
     * @return one link per logical field identifier, with the selected item's ID, step and label
     */
    public final List<FormItemUsage> prepareFieldUsage(List<FormItemEntity> fields, String formName, Prop prop) {
        Map<Long, Integer> stepPositions = new HashMap<>();
        for(FormStepEntity step : formStepsRepository.findAllByFormNameAndDomainId(formName, CloudToolsForCore.getDomainId())) {
            stepPositions.put(step.getId(), step.getCurrentPosition());
        }

        Set<String> fieldIds = new HashSet<>();
        return fields.stream()
            .sorted(Comparator
                .comparingInt((FormItemEntity field) -> stepPositions.getOrDefault(field.getStepId(), 0))
                .thenComparingInt(field -> field.getSortPriority() != null ? field.getSortPriority() : 0))
            .filter(field -> fieldIds.add(field.getItemFormId()))
            .map(field -> new FormItemUsage(
                field.getId(),
                field.getStepId(),
                "(" + prop.getText("components.form_items.step_title") + " " + stepPositions.get(field.getStepId()) + ") " + getFieldName(field, prop),
                field.getItemFormId()))
            .toList();
    }

    /**
     * Sort fields by step and field order and convert them into label/value options.
     *
     * @param fields        source field list
     * @param stepPositions map of step id to step position
     * @param stepNames     map of step id to localized step title
     * @param prop          localization provider
     * @return options ordered by step position and sort priority, retaining only the first occurrence of each field ID
     */
    private final List<LabelValue> sortFields(List<FormItemEntity> fields, Map<Long, Integer> stepPositions, Map<Long, String> stepNames, Prop prop) {
        List<FormItemEntity> sortedFields = fields
            .stream()
            .sorted(Comparator
                .comparingInt((FormItemEntity fie) -> stepPositions.getOrDefault(fie.getStepId(), 0))
                .thenComparingInt(fie -> fie.getSortPriority() != null ? fie.getSortPriority() : 0))
            .toList();

        List<LabelValue> options = new ArrayList<>();
        Set<String> addedItemFormIds = new HashSet<>();

        for (FormItemEntity fie : sortedFields) {
            if (addedItemFormIds.add(fie.getItemFormId()) == false) continue;

            StringBuilder itemName = new StringBuilder("");
            itemName.append("(").append(stepNames.get(fie.getStepId())).append(") ");
            itemName.append( MultistepFormsService.getFieldName(fie, prop) );
            options.add(new LabelValue(itemName.toString(), fie.getItemFormId()));
        }

        return options;
    }

    /**
     * Build human-readable options for steps of a form suitable for selection inputs.
     *
     * @param formName logical form name
     * @param prop localization provider used for step labels
     * @return list of label/value pairs for the form steps
     */
    public final List<LabelValue> getFormStepsOptions(String formName, Prop prop) {
        List<LabelValue> options = new ArrayList<>();

        if(Tools.isEmpty(formName)) return options;

        int counter = 1;
        for(FormStepEntity step : formStepsRepository.findAllByFormNameAndDomainIdOrderBySortPriorityAsc(formName, CloudToolsForCore.getDomainId())) {
            StringBuilder label = new StringBuilder();
            label.append(prop.getText("components.form_items.step_title")).append(" ").append(counter);

            options.add(new LabelValue(label.toString(), step.getId() + ""));
            counter++;
        }

        return options;
    }

    /**
     * Generates a valid {@code itemFormId} for a form item within a form.
     * <p>
     * For {@code radio} fields, derives the identifier from the label or field type and
     * required flag, allowing radio buttons to share the same logical identifier.
     * For other fields, adds a numeric suffix to avoid collisions within the form and domain.
     *
     * @param entity form item to generate id for
     * @return identifier safe for storage and queries, unique for non-radio fields
     */
    public final String getValidItemFormId(FormItemEntity entity) {
        String label = entity.getLabel();
        if (Tools.isNotEmpty(label)) label = new Html2Text(label).getText();

        // type radio use placeholder or label as itemFormId, so we can join them - here same id is wanted outcome
        String fieldType = entity.getFieldType();
        if("radio".equals(fieldType)) {
            String postfix = "-" + (Tools.isTrue(entity.getRequired()) ? "true" : "false");
            String baseFormId = Tools.getStringValue(fieldType, "");
            baseFormId = StringEscapeUtils.unescapeHtml4(baseFormId);

            String itemFormId = "";
            if (Tools.isNotEmpty(label)) {
                label = ResponseUtils.filter(label);
                baseFormId = DB.prepareString(label, 200);
            }

            itemFormId = baseFormId + postfix;

            return DocTools.removeChars(itemFormId, true);
        }

        // Try set field ID from user filled label value
        String itemFormId = "";
        if (Tools.isNotEmpty(label)) {
            label = ResponseUtils.filter(label);
            itemFormId = DB.prepareString(label, 200);
        }

        if(Tools.isEmpty(itemFormId)) {
            itemFormId = fieldType;
        }

        itemFormId = DocTools.removeChars(itemFormId, true);

        // Generate unique itemFormId with numeric postfix.
        // Collect existing itemFormIds for this form across all field types.
        List<String> existingIds = formItemsRepository.getItemFormIds(entity.getFormName(), CloudToolsForCore.getDomainId());

        String prefix = itemFormId + "-";
        int biggestPostfix = 0;

        // Determine highest numeric postfix used so far for the given prefix.
        for (String existing : existingIds) {
            if (existing != null && existing.startsWith(prefix)) {
                int lastDash = existing.lastIndexOf('-');
                if (lastDash > -1 && lastDash + 1 < existing.length()) {
                    String numberPart = existing.substring(lastDash + 1);
                    int num = Tools.getIntValue(numberPart, -1);
                    if (num > biggestPostfix) biggestPostfix = num;
                }
            }
        }

        // Next available postfix.
        int nextPostfix = biggestPostfix + 1;
        String candidate = prefix + nextPostfix;

        // Safety loop if duplicates somehow appear in the loaded list.
        while (existingIds.contains(candidate)) {
            nextPostfix++;
            candidate = prefix + nextPostfix;
        }

        return candidate;
    }

    /* ********** PUBLIC - main logic methods to work with form ********** */

    /**
     * Updates or creates the pattern entity for a form by concatenating its validation
     * item identifiers in order.
     * Upload fields append the {@code -fileNames} postfix.
     *
     * @param formName logical form name
     */
    public final void updateFormPattern(String formName) {
        //First get from pattern entity
        FormsEntity patternEntity = formsRepository.findFirstByFormNameAndDomainIdAndCreateDateIsNullOrderByIdAsc(formName, CloudToolsForCore.getDomainId());
        if(patternEntity == null) {
            patternEntity = new FormsEntity();
            patternEntity.setFormName(formName);
            patternEntity.setDomainId(CloudToolsForCore.getDomainId());
            patternEntity.setCreateDate(null);
            patternEntity.setDocId(-1);
        }

        //Get form items in order
        StringBuilder patternData = new StringBuilder();
        for(FormItemEntity stepItem : prepareFormItems(formItemsRepository.findAllForValidation(formName, CloudToolsForCore.getDomainId()))) {
            if(stepItem.getFieldType().startsWith("captcha")) continue; // captcha is not saved in DB

            if(patternData.isEmpty()) patternData.append(stepItem.getItemFormId());
            else patternData.append("|~").append(stepItem.getItemFormId());

            if(isFileUploadField(stepItem.getFieldType())) patternData.append("-fileNames");
        }

        if (patternData.isEmpty() == false) patternEntity.setData(patternData.toString());
        formsRepository.save(patternEntity);
    }

    /**
     * Validates one field without saving values or invoking step processors and statistics.
     * Conditional visibility and requirement rules are evaluated only during step submission.
     *
     * @param formName logical form name
     * @param stepId current step identifier
     * @param fieldId logical identifier of the field to validate
     * @param request request containing the field value and the form session
     * @return localized errors for the requested field, or an empty map when valid
     * @throws SaveFormException when CSRF, cookie, or XSS checks fail
     * @throws IOException when reading the request body fails
     * @throws IllegalStateException when the form or step is not permitted, the form counter is invalid,
     *         or the request body is empty
     * @throws IllegalArgumentException when the field is not in the step or is an upload, CAPTCHA, or WYSIWYG field
     */
    public final Map<String, String> validateField(String formName, Long stepId, String fieldId, HttpServletRequest request) throws SaveFormException, IOException {
        return validateField(formName, stepId, fieldId, request, new JSONObject());
    }

    /** Include the same optional error details on blur as on step submission. */
    public final Map<String, String> validateField(String formName, Long stepId, String fieldId, HttpServletRequest request, JSONObject response) throws SaveFormException, IOException {
        if (getValidStepEntity(formName, stepId, request) == null) throw new IllegalStateException("Invalid form or step for field validation.");
        beforeStepSaveCheck(false, request);

        List<FormItemEntity> fields = getStepItemsForValidation(formName, stepId).stream()
            .filter(item -> fieldId.equals(item.getItemFormId()))
            .toList();
        if (fields.isEmpty()) throw new IllegalArgumentException("Field does not belong to the requested step.");
        FormItemEntity field = fields.get(0);

        if (isFileUploadField(field.getFieldType()) || "captcha".equalsIgnoreCase(field.getFieldType()) || "wysiwyg".equalsIgnoreCase(field.getFieldType())) {
            throw new IllegalArgumentException("Field type does not support blur validation.");
        }

        String value = readLogicalFormValues(formName, request).getString(fieldId);
        JSONObject received = prepareSubmittedValues(new JSONObject().put(fieldId, value), List.of(field), request);

        Map<String, String> errors = new HashMap<>();
        Prop prop = Prop.getInstance(PageLng.getUserLng(request));
        FormSettingsEntity formSettings = getChoiceTemplate(field.getFieldType(), prop).isEmpty()
            ? null : formSettingsRepository.findByFormNameAndDomainId(formName, CloudToolsForCore.getDomainId());
        var details = validateFields(formName, fields, received, false, null, request, errors, Set.of(), formSettings);
        applyFieldErrors(List.of(field), errors, details, prop, response);
        return errors;
    }

    /** Trim all eligible values before any visibility or requirement condition is evaluated. */
    private JSONObject prepareSubmittedValues(JSONObject received, List<FormItemEntity> fields, HttpServletRequest request) {
        received = removeStorageSeparators(received, fields, request);
        for (String itemFormId : getTrimFieldIds(fields, request)) {
            String value = received.optString(itemFormId, "");
            received.put(itemFormId, value.trim());
        }
        return received;
    }

    /** Use the same fields for condition evaluation in the browser and on the server. */
    List<String> getTrimFieldIds(String formName, Long stepId, HttpServletRequest request) {
        return getTrimFieldIds(getStepItemsForValidation(formName, stepId), request);
    }

    private List<String> getTrimFieldIds(List<FormItemEntity> stepItems, HttpServletRequest request) {
        Prop prop = Prop.getInstance(PageLng.getUserLng(request));
        List<String> trimFieldIds = new ArrayList<>();
        for (FormItemEntity stepItem : stepItems) {
            if (stepItem.getFieldType().startsWith(MULTIUPLOAD_PREFIX) || "captcha".equals(stepItem.getFieldType())) continue;

            // Preserve exact choice values even if a previous field type had trimming enabled.
            if (Tools.isTrue(stepItem.getTrimValue()) && !isChoiceField(stepItem.getFieldType(), prop) && !"wysiwyg".equalsIgnoreCase(stepItem.getFieldType())) {
                trimFieldIds.add(stepItem.getItemFormId());
            }
        }
        return trimFieldIds;
    }

    /** Keep exact choice values for membership checks while removing legacy storage separators from free input. */
    private JSONObject removeStorageSeparators(JSONObject received, List<FormItemEntity> fields, HttpServletRequest request) {
        String json = received.toString();
        if (!json.contains("|") && !json.contains("~")) return received;

        JSONObject cleaned = new JSONObject(json.replace("|", "").replace("~", ""));
        Prop prop = Prop.getInstance(PageLng.getUserLng(request));
        for (FormItemEntity field : fields) {
            if (isChoiceField(field.getFieldType(), prop)) {
                cleaned.put(field.getItemFormId(), received.opt(field.getItemFormId()));
            }
        }
        return cleaned;
    }

    /**
     * Reads logical JSON field keys without removing a prefix that may be part of the identifier.
     * Drafts retain separator characters until the step is actually submitted.
     *
     * @param formName logical form name
     * @param request request containing the JSON body and form-instance counter
     * @return submitted values with their logical field identifiers unchanged
     * @throws IOException when reading the request body fails
     * @throws IllegalStateException when the form counter is invalid or the request body is empty
     */
    private JSONObject readLogicalFormValues(String formName, HttpServletRequest request) throws IOException {
        int formCounter = getFormCounter(formName, request);
        if (formCounter < 1) throw new IllegalStateException("Invalid formCounter for form processing");

        String body = request.getReader().lines().collect(Collectors.joining());
        if (Tools.isEmpty(body)) throw new IllegalStateException("Empty request body.");
        return new JSONObject(body);
    }

    /**
     * Validate and persist a single step of a multistep form into session, and optionally
     * finalize the form submission. Performs CSRF/CAPTCHA/file validations and invokes
     * custom processors. When the last step is completed, triggers final save into DB.
     * Omitted current-step values are cleared before condition evaluation, and hidden answers
     * are excluded from confirmed data while their drafts are retained. Field validation
     * errors are returned through {@code response} without saving the submitted step.
     * On completion, adds the configured redirect or rendered thank-you page content to the response;
     * unavailable inline content leaves the client to display its standard success message.
     *
     * @param formName logical form name
     * @param stepId   current step identifier
     * @param request  HTTP request containing JSON body of field values
     * @param response JSON response to be enriched with errors, next step, forward or thank-you content
     * @throws SaveFormException when validation or processing fails in a controlled way
     * @throws IOException       when reading request body fails
     */
    public final void saveFormStep(String formName, Long stepId, HttpServletRequest request, JSONObject response) throws SaveFormException, IOException {
        // Serialize draft/confirmation/final consumption for this local HTTP session.
        synchronized (request.getSession()) {
            saveFormStepLocked(formName, stepId, request, response);
        }
    }

    private void saveFormStepLocked(String formName, Long stepId, HttpServletRequest request, JSONObject response) throws SaveFormException, IOException {
        FormStepEntity validStepEntity = getValidStepEntity(formName, stepId, request);
        if(validStepEntity == null) throw new UnconfirmedStepException(request);

        JSONObject received = removeFormCounter(readLogicalFormValues(formName, request), getFormCounter(formName, request));
        // Only top-level keys carry the legacy prefix. Keep draft values out of conditions and processor hooks.
        JSONObject draftValues = received.has("draftValues") ? received.getJSONObject("draftValues") : null;
        received.remove("draftValues");

        Map<String, String> errors = new HashMap<>();

        /* Prepare support values */
        FormSettingsEntity formSettings = formSettingsRepository.findByFormNameAndDomainId(formName, CloudToolsForCore.getDomainId());
        Integer iLastDocId = getiLastDocId(formName, request, formSettings);
        boolean spamProtectionEnabled = getSpamProtectionEnabled(iLastDocId);

        /* check like CRSF and Cookies */
        beforeStepSaveCheck(spamProtectionEnabled, request);

        // PERMITTED and a client step ID authorize access, never successful completion of earlier steps.
        requireStepConfirmations(formName, validStepEntity, false, spamProtectionEnabled, formSettings, null, request);
        FormStepEntity nextStep = getNextStep(formName, validStepEntity, formStepsRepository);
        // A rate-limited retry must retain its CAPTCHA token and must not run processor hooks.
        if (nextStep == null) {
            SaveFormService.checkSubmissionRate(formSettings, request, true);
            if (reportInvalidConfirmedOptions(formName, stepId, request, response, formSettings)) {
                SpamProtection.cancelPost("form", request);
                return;
            }
        }

        String attemptKey = getSessionKey(formName, request) + ATTEMPT_SUFFIX;
        if (request.getSession().getAttribute(attemptKey) == null) request.getSession().setAttribute(attemptKey, java.util.UUID.randomUUID().toString());
        invalidateStepConfirmations(getSessionKey(formName, request), validStepEntity.getCurrentPosition(), request.getSession());

        /* validate required / captcha / XSS (for names and values) */
        List<FormItemEntity> stepItems = getStepItemsForValidation(formName, stepId);
        JSONObject edits = nextStep != null && draftValues != null ? filterDraftValues(stepItems, draftValues, false) : new JSONObject();
        received = prepareSubmittedValues(received, stepItems, request);
        // Omitted current-step fields are empty, clear values from a previous submission.
        for (FormItemEntity stepItem : stepItems) {
            String fieldId = stepItem.getItemFormId();
            if (received.has(fieldId) == false) {
                received.put(fieldId, "");
            }
        }
        FormConditionsHandler formConditions = new FormConditionsHandler(formName, request,
            stepItems.stream().map(FormItemEntity::getItemFormId).collect(Collectors.toSet()));
        String validationRules = getConfirmationRules(stepItems, formConditions, spamProtectionEnabled, formSettings, request);
        StepVisibility visibility = clearHiddenAnswers(stepItems, received, formConditions);
        var details = validateFields(formName, stepItems, received, spamProtectionEnabled, formConditions, request, errors, visibility.hiddenRadioIds(), formSettings);

        /* Separate validate file fields */
        validateFileFields(formName, formSettings, stepItems, received, errors, request);

        JSONObject pendingAnswers = new JSONObject();
        for (FormItemEntity item : stepItems) {
            if (!"captcha".equals(item.getFieldType()) && !errors.containsKey(item.getItemFormId())) {
                pendingAnswers.put(item.getItemFormId(), Tools.join(asArray(item.getItemFormId(), received), ","));
            }
        }
        // Later-step answers may control earlier requirements. Reject changed dependencies before hooks.
        requireStepConfirmations(formName, validStepEntity, false, spamProtectionEnabled, formSettings, pendingAnswers, request);

        // GET form processor that can have custom validation / interceptor / form save
        FormProcessorInterface formProcessor = getFormProcessor(request, formName, stepId, formSettings);

        // STEP VALIDATION
        customStepValidation(formProcessor, formName, formSettings, validStepEntity, received, request, errors);

        if(errors.isEmpty()) {
            // RUN STEP INTERCEPTOR
            customStepInterceptor(formProcessor, formName, formSettings, validStepEntity, received, request, errors);
        }

        // Processor changes can affect other fields. Recheck the step without consuming CAPTCHA again.
        if (formProcessor != null && errors.isEmpty()) {
            visibility = clearHiddenAnswers(stepItems, received, formConditions);
            details = validateFields(formName, stepItems, received, false, formConditions, request, errors, visibility.hiddenRadioIds(), formSettings);
        }

        if(errors.isEmpty()) {
            //Save step of form - its LOCAL save into session, NOT db save
            saveStepData(formName, stepId, received, request);
            JSONObject confirmed = getConfirmedValues(formName, stepId, request);
            if (nextStep != null) updateDraftAfterSave(formName, stepId, stepItems, visibility, edits, confirmed, request);
            StepConfirmation confirmation = new StepConfirmation(request.getSession().getId(), getSessionKey(formName, request),
                (String) request.getSession().getAttribute(attemptKey), validStepEntity.getCurrentPosition(), confirmed.toString(),
                formConditions.getSessionDependencies(), validationRules, visibility.hiddenRadioIds());
            request.getSession().setAttribute(getSessionKey(formName, request) + CONFIRMED_STEP_SUFFIX + stepId, confirmation);

            // Validation success
            if(nextStep == null) {
                String forwardOk = formSettings.getForward();
                // Recheck after processor/session updates, then consume before the first final effect.
                requireStepConfirmations(formName, validStepEntity, true, spamProtectionEnabled, formSettings, null, request);
                endFormAttempt(formName, request);
                // Because we are going save form for real now, add count to attempts of form submission
                FormSettingsService.tryIncrementResponseAttempts(formName, CloudToolsForCore.getDomainId(), formSettingsRepository);

                if (customFormSave(formProcessor, formName, request, formSettings, iLastDocId)) {
                    saveFormService.saveFormAnswersAfterRateCheck(formName, formSettings, iLastDocId, request);
                }
                if (Tools.isTrue(formSettings.getForwardAsContent())) {
                    String thankYouHtml = getForwardHtml(forwardOk, request);
                    if (Tools.isNotEmpty(thankYouHtml)) response.put("thankYouHtml", thankYouHtml);
                } else if (Tools.isNotEmpty(forwardOk)) {
                    response.put("forward", forwardOk);
                }
            }

            response.put("form-name", formName);
            response.put("step-id", nextStep == null ? -1L : nextStep.getId()); // -1L means that form ends, there is no more steps

        } else {
            // Correcting field errors is still part of the same unsubmitted form.
            if (nextStep == null) SpamProtection.cancelPost("form", request);
            applyFieldErrors(stepItems, errors, details, Prop.getInstance(PageLng.getUserLng(request)), response);

            // increment field error count
            tryIncrementFieldErrorCount(formName, CloudToolsForCore.getDomainId(), new ArrayList<>(errors.keySet()));
        }
    }

    private record FieldErrorDetail(String type, String message, String remaining) { }

    /** Only standard errors left intact by the processor can be dismissed by the browser. */
    private static void applyFieldErrors(List<FormItemEntity> fields, Map<String, String> errors, Map<String, FieldErrorDetail> details,
            Prop prop, JSONObject response) {
        JSONObject fieldDetails = new JSONObject();
        details.forEach((id, detail) -> {
            if (detail.message() != null && detail.message().equals(errors.get(id))) {
                fieldDetails.put(id, new JSONObject().put("type", detail.type()).put("remaining", detail.remaining()));
            }
        });
        for (FormItemEntity field : fields) {
            String id = field.getItemFormId();
            if (!errors.containsKey(id) || Tools.isEmpty(field.getCustomError())) continue;
            String custom = prop.getText(field.getCustomError());
            errors.put(id, custom);
            JSONObject detail = fieldDetails.optJSONObject(id);
            if (detail != null && detail.has("remaining")) detail.put("remaining", custom);
        }
        response.put("fieldErrors", errors);
        if (!fieldDetails.isEmpty()) response.put("fieldErrorDetails", fieldDetails);
    }

    private record StepVisibility(Set<String> hiddenFields, Set<Long> hiddenRadioIds) { }

    /** Clear hidden answers in batches so dependent conditions see the same values regardless of field order. */
    private StepVisibility clearHiddenAnswers(List<FormItemEntity> items, JSONObject received, FormConditionsHandler conditions) {
        Map<String, Object> cleared = new HashMap<>();
        for (int pass = 0; ; pass++) {
            Set<Long> hiddenRadioIds = new HashSet<>();
            Map<String, Boolean> hiddenByField = new HashMap<>();
            for (FormItemEntity item : items) {
                boolean hidden = Tools.isTrue(conditions.isFieldHiddenByCondition(item, received));
                if (hidden && "radio".equals(item.getFieldType())) hiddenRadioIds.add(item.getId());
                // Radio options share an answer. Clear it only when every option is hidden.
                hiddenByField.merge(item.getItemFormId(), hidden, Boolean::logicalAnd);
            }
            boolean changed = false;
            for (Entry<String, Boolean> field : hiddenByField.entrySet()) {
                String id = field.getKey();
                if (field.getValue() && !"".equals(received.opt(id))) {
                    cleared.put(id, received.opt(id));
                    received.put(id, "");
                    changed = true;
                } else if (!field.getValue() && cleared.containsKey(id) && pass < hiddenByField.size()) {
                    // EMPTY can reveal a submitted answer. Stop restoring after the longest possible acyclic chain.
                    received.put(id, cleared.remove(id));
                    changed = true;
                }
            }
            if (!changed) {
                hiddenByField.values().removeIf(Boolean.FALSE::equals);
                return new StepVisibility(hiddenByField.keySet(), hiddenRadioIds);
            }
        }
    }

    private record StepConfirmation(String sessionId, String sessionKey, String attemptId, int position, String answers,
            Map<String, String> dependencies, String rules, Set<Long> hiddenRadioIds) implements Serializable { }

    /** Recheck earlier selections against the current options and form settings before the final save. */
    private boolean reportInvalidConfirmedOptions(String formName, Long finalStepId, HttpServletRequest request, JSONObject response,
            FormSettingsEntity formSettings) throws UnconfirmedStepException {
        String key = getSessionKey(formName, request);
        HttpSession session = request.getSession();
        Prop prop = Prop.getInstance(PageLng.getUserLng(request));
        Map<Long, List<FormItemEntity>> earlierSteps = getValidationFields(formName).stream()
            .filter(field -> !finalStepId.equals(field.getStepId()))
            .collect(Collectors.groupingBy(FormItemEntity::getStepId, LinkedHashMap::new, Collectors.toList()));
        for (var step : earlierSteps.entrySet()) {
            if (!(session.getAttribute(key + CONFIRMED_STEP_SUFFIX + step.getKey()) instanceof StepConfirmation proof)) {
                throw new UnconfirmedStepException(request);
            }
            JSONObject answers = new JSONObject(proof.answers());
            Set<String> invalidChoices = getInvalidChoices(formName, step.getValue(), answers, proof.hiddenRadioIds(), prop, request, formSettings);
            Map<String, String> errors = new LinkedHashMap<>();
            for (FormItemEntity field : step.getValue()) {
                String id = field.getItemFormId();
                if (invalidChoices.contains(id)) {
                    errors.put(id, prop.getText(Tools.isEmpty(field.getCustomError()) ? INVALID_OPTION_KEY : field.getCustomError()));
                }
            }
            if (errors.isEmpty()) continue;
            response.put("fieldErrors", errors);
            response.put("errorStepId", step.getKey());
            tryIncrementFieldErrorCount(formName, CloudToolsForCore.getDomainId(), new ArrayList<>(errors.keySet()));
            return true;
        }
        return false;
    }

    /** A recoverable flow rejection that must not enter the controller's persistent error audit. */
    public static class UnconfirmedStepException extends SaveFormException {
        private final Long errorStepId;

        private UnconfirmedStepException(HttpServletRequest request) {
            this(request, null);
        }

        private UnconfirmedStepException(HttpServletRequest request, Long errorStepId) {
            super(Prop.getInstance(PageLng.getUserLng(request)).getText("checkform.fail_requiredFields"), false, null);
            this.errorStepId = errorStepId;
        }

        Long getErrorStepId() {
            return errorStepId;
        }
    }

    private void requireStepConfirmations(String formName, FormStepEntity current, boolean includeCurrent,
            boolean spamProtectionEnabled, FormSettingsEntity settings, JSONObject pendingAnswers, HttpServletRequest request) throws UnconfirmedStepException {
        String key = getSessionKey(formName, request);
        HttpSession session = request.getSession();
        FormConditionsHandler conditions = new FormConditionsHandler(formName, request);
        int end = current.getCurrentPosition() - (includeCurrent ? 0 : 1);
        // Positions are the server's actual step model; even an empty/optional step can be confirmed normally.
        for (int position = 1; position <= end; position++) {
            FormStepEntity step = formStepsRepository.getStepByPosition(formName, position, CloudToolsForCore.getDomainId()).orElse(null);
            if (step == null) throw new UnconfirmedStepException(request);
            Object stored = session.getAttribute(key + CONFIRMED_STEP_SUFFIX + step.getId());
            if (!(stored instanceof StepConfirmation proof) || !session.getId().equals(proof.sessionId()) || !key.equals(proof.sessionKey())
                    || !proof.attemptId().equals(session.getAttribute(key + ATTEMPT_SUFFIX))
                    || position != proof.position()) {
                throw new UnconfirmedStepException(request);
            }
            if (!proof.rules().equals(getConfirmationRules(getStepItemsForValidation(formName, step.getId()), conditions, spamProtectionEnabled, settings, request))) {
                throw new UnconfirmedStepException(request, step.getId());
            }
            if (!new JSONObject(proof.answers()).similar(getConfirmedValues(formName, step.getId(), request))) {
                throw new UnconfirmedStepException(request);
            }
            for (Entry<String, String> dependency : proof.dependencies().entrySet()) {
                Object value = pendingAnswers != null && pendingAnswers.has(dependency.getKey())
                    ? pendingAnswers.get(dependency.getKey()) : session.getAttribute(key + "_" + dependency.getKey());
                if (!dependency.getValue().equals(value == null ? "" : value.toString())) throw new UnconfirmedStepException(request);
            }
        }
    }

    private String getConfirmationRules(List<FormItemEntity> items, FormConditionsHandler conditions,
            boolean spamProtectionEnabled, FormSettingsEntity settings, HttpServletRequest request) {
        JSONArray fields = new JSONArray();
        for (FormItemEntity item : items) {
            fields.put(new JSONArray().put(item.getId()).put(item.getItemFormId()).put(item.getFieldType())
                .put(item.getRequired()).put(item.getRegexValidation()).put(item.getTrimValue()));
        }
        return new JSONArray().put(fields).put(conditions.getValidationRules(items)).put(spamProtectionEnabled)
            .put(getEffectiveCaptchaType()).put(Captcha.isRequired(null, request)).put(settings.getAfterSendInterceptor()).toString();
    }

    private JSONObject getConfirmedValues(String formName, Long stepId, HttpServletRequest request) {
        JSONObject values = new JSONObject();
        String key = getSessionKey(formName, request);
        for (FormItemEntity item : getStepItemsForValidation(formName, stepId)) {
            if ("captcha".equals(item.getFieldType())) continue;
            String id = item.getItemFormId();
            Object value = request.getSession().getAttribute(key + "_" + id);
            String[] selections = getSavedSelectedValues(key, id, value, request.getSession());
            values.put(id, selections == null ? (value == null ? "" : value.toString()) : new JSONArray(selections));
        }
        return values;
    }

    private static void invalidateStepConfirmations(String sessionKey, int fromPosition, HttpSession session) {
        String prefix = sessionKey + CONFIRMED_STEP_SUFFIX;
        for (String key : java.util.Collections.list(session.getAttributeNames())) {
            if (!key.startsWith(prefix)) continue;
            Object value = session.getAttribute(key);
            if (!(value instanceof StepConfirmation proof) || proof.position() >= fromPosition) session.removeAttribute(key);
        }
    }

    /** Starts a fresh rendered attempt without treating restored answers or drafts as confirmed. */
    public static void resetStepConfirmations(String sessionKey, HttpSession session) {
        synchronized (session) {
            invalidateStepConfirmations(sessionKey, 1, session);
            session.setAttribute(sessionKey + ATTEMPT_SUFFIX, java.util.UUID.randomUUID().toString());
        }
    }

    /** Consumes the attempt before final effects, including custom saves that skip the standard service. */
    public void endFormAttempt(String formName, HttpServletRequest request) {
        synchronized (request.getSession()) {
            invalidateStepConfirmations(getSessionKey(formName, request), 1, request.getSession());
            request.getSession().removeAttribute(getSessionKey(formName, request) + ATTEMPT_SUFFIX);
            clearStepDrafts(formName, request);
            request.getSession().setAttribute(getSessionKey(formName, request) + MultistepFormApp.PERMITTED, Boolean.FALSE);
        }
    }

    private void tryIncrementFieldErrorCount(String formName, int domainId, List<String> itemFormIds) {
        if (ClusterDB.isPublicNode()) return;

        try {
            formItemsRepository.incrementErrorCountByItemFormIds(formName, domainId, itemFormIds);
        } catch (RuntimeException exception) {
            Logger.warn(MultistepFormsService.class,
                "Unable to increment form field error count for formName=" + formName + ", domainId=" + domainId,
                exception);
        }
    }

    /**
     * Adds the configured error redirect or its page content to a failed submission response.
     * Unavailable inline content leaves the original error message as the fallback.
     *
     * @param formName logical form name
     * @param forward error target supplied by the failed submission
     * @param request current visitor request
     * @param response error response to enrich
     */
    void addErrorForward(String formName, String forward, HttpServletRequest request, JSONObject response) {
        if (Tools.isEmpty(forward)) return;
        FormSettingsEntity formSettings = formSettingsRepository.findByFormNameAndDomainId(formName, CloudToolsForCore.getDomainId());
        if (formSettings != null && Tools.isTrue(formSettings.getForwardAsContent())) {
            String errorHtml = getForwardHtml(forward, request);
            if (Tools.isNotEmpty(errorHtml)) response.put("errorHtml", errorHtml);
        } else {
            response.put("err_redirect", forward);
        }
    }

    /* ********** PRIVATE - main logic methods ********** */

    /**
     * Renders the published success or error page body for the current visitor without its layout.
     * An unavailable or forbidden page, or a rendering failure, uses the standard result message.
     *
     * @param forward configured URL of a page on the current website
     * @param request current visitor request used for permissions and embedded applications
     * @return rendered body HTML, or {@code null} to use the standard result message
     */
    private String getForwardHtml(String forward, HttpServletRequest request) {
        if (Tools.isEmpty(forward)) return null;
        try {
            // Accept page references on this website; reject credentials and non-HTTP(S) schemes.
            URI target = new URI(forward.trim()).normalize();
            String scheme = target.getScheme();
            if (scheme != null && !"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) return null;
            if (target.getUserInfo() != null) return null;

            String domain = DocDB.getDomain(request);
            String host = target.getHost();
            if (target.getRawAuthority() != null && (host == null ||
                    (!host.equalsIgnoreCase(domain) && !host.equalsIgnoreCase(Tools.getServerName(request, false))))) return null;

            // Resolve the URL through the CMS instead of fetching it over HTTP.
            String path = target.getPath();
            if (Tools.isEmpty(path) || !path.startsWith("/")) return null;
            DocDB docDB = DocDB.getInstance();
            int docId = "/showdoc.do".equals(path)
                ? Tools.getIntValue(UriComponentsBuilder.fromUri(target).build().getQueryParams().getFirst("docid"), -1)
                : docDB.getDocIdFromURLImpl(path, domain);
            if (docId < 1) return null;
            // Read published content without the shared cache because permission inheritance below modifies the document.
            DocDetails doc = docDB.getDoc(docId, -1, false);
            if (doc == null || !doc.isAvailable() || !CloudToolsForCore.isGroupFromMyDomain(doc.getGroupId())) return null;
            if (Constants.getBoolean("showOnlyActualPublishedDoc") && !docDB.canBeShown(doc)) return null;

            Identity user = UsersDB.getCurrentUser(request);
            GroupDetails group = GroupsDB.getInstance().getGroup(doc.getGroupId());
            if (group == null) return null;
            // DocDB.canAccess does not enforce internal-folder visibility. Match ShowDoc's
            // exceptions for administrators, publicly enabled internal pages and 404 pages.
            if (!Constants.getBoolean("webpagesAvailableInInternalFolders") && (user == null || !user.isAdmin())
                    && group.isInternal() && (doc.getVirtualPath() == null || !doc.getVirtualPath().contains("404.html"))) return null;

            // DocDB.canAccess also omits passwordProtectedAutoId. Resolve protection as ShowDoc does:
            // page first, then folder, then global. Do not merge groups, since any matching group grants access.
            if (Tools.isEmpty(doc.getPasswordProtected())) doc.setPasswordProtected(group.getPasswordProtected());
            if (Tools.isEmpty(doc.getPasswordProtected())) doc.setPasswordProtected(Constants.getString("passwordProtectedAutoId"));
            if (!DocDB.canAccess(doc, user) || Tools.isEmpty(doc.getData())) return null;

            // Execute embedded applications only after the page passes all visibility and permission checks above.
            return EditorToolsForCore.renderIncludes(doc, false, request);
        } catch (Exception e) {
            // A result page lookup or rendering failure must not change the submission outcome.
            Logger.error(MultistepFormsService.class, "Unable to render inline form result", e);
            return null;
        }
    }

    /**
     * Instantiate optional custom form processor configured in form settings.
     *
     * @param request      HTTP request used for localized error messages
     * @param formName     logical form name
     * @param stepId       current step id
     * @param formSettings form settings containing processor class name
     * @return processor instance or {@code null} when no valid processor is configured
     * @throws SaveFormException when processor class cannot be instantiated
     */
    private FormProcessorInterface getFormProcessor(HttpServletRequest request, String formName, Long stepId, FormSettingsEntity formSettings) throws SaveFormException {
        String className = formSettings.getAfterSendInterceptor();
        if (Tools.isEmpty(className)) return null;

        try {
            // Load class dynamically
            Class<?> clazz = Class.forName(className);

            // The interface we want to check
            if (FormProcessorInterface.class.isAssignableFrom(clazz)) {
                // return instance
                return (FormProcessorInterface) clazz.getDeclaredConstructor().newInstance();
            } else {
                Logger.error(MultistepFormsService.class, "Provided form processor " + className + " , do NOT implement required FormProcessorInterface. For formName: " + formName + " stepId:" + stepId);
            }
        } catch (Exception e) {
            Logger.error(MultistepFormsService.class, "Failed to get instance of " + className + ". Cause: " + e.getLocalizedMessage());
            throw new SaveFormException(Prop.getInstance( PageLng.getUserLng(request) ).getText("datatable.error.unknown"), e, false, null);
        }

        return null;
    }

    /**
     * Execute custom step validation hook.
     *
     * @param formProcessor optional processor implementation
     * @param formName      logical form name
     * @param formSettings settings already loaded for the current form and domain
     * @param stepEntity    current step entity
     * @param received      submitted step payload
     * @param request       current HTTP request
     * @param errors        mutable map for field-level validation errors
     * @throws SaveFormException when custom validation fails
     */
    private void customStepValidation(FormProcessorInterface formProcessor, String formName, FormSettingsEntity formSettings, FormStepEntity stepEntity, JSONObject received, HttpServletRequest request, Map<String, String> errors) throws SaveFormException {
        if(formProcessor != null) {
            try {
                formProcessor.validateStep(formName, formSettings, stepEntity, received, request, errors);
            } catch (SaveFormException sfe) {
                throw sfe;
            } catch (Exception e) {
                Logger.error(MultistepFormsService.class, "FormName: " + formName + " stepId:" + stepEntity.getId() + " failed step validation. Cause: " + e.getLocalizedMessage());
                throw new SaveFormException(Prop.getInstance( PageLng.getUserLng(request) ).getText("datatable.error.unknown"), e, false, null);
            }
        }
    }

    /**
     * Execute custom step interceptor hook after successful validation.
     *
     * @param formProcessor optional processor implementation
     * @param formName      logical form name
     * @param formSettings settings already loaded for the current form and domain
     * @param stepEntity    current step entity
     * @param received      submitted step payload
     * @param request       current HTTP request
     * @param errors        mutable map for interceptor-reported errors
     * @throws SaveFormException when custom interceptor fails
     */
    private void customStepInterceptor(FormProcessorInterface formProcessor, String formName, FormSettingsEntity formSettings, FormStepEntity stepEntity, JSONObject received, HttpServletRequest request, Map<String, String> errors) throws SaveFormException {
        if(formProcessor != null) {
            try {
                formProcessor.runStepInterceptor(formName, formSettings, stepEntity, received, request, errors);
            } catch (SaveFormException sfe) {
                throw sfe;
            } catch (Exception e) {
                Logger.error(MultistepFormsService.class, "FormName: " + formName + " stepId:" + stepEntity.getId() + " failed run step interceptor. Cause: " + e.getLocalizedMessage());
                throw new SaveFormException(Prop.getInstance( PageLng.getUserLng(request) ).getText("datatable.error.unknown"), e, false, null);
            }
        }
    }

    /**
     * Lets the configured processor handle the final form save.
     *
     * @param formProcessor optional processor implementation
     * @param formName logical form name
     * @param request current form request
     * @param formSettings settings used for the submission
     * @param iLastDocId document containing the form, or {@code null} when unavailable
     * @return {@code true} to continue with the standard WebJET save; {@code false} to skip it
     * @throws SaveFormException when the custom processor cannot complete the save
     */
    private boolean customFormSave(FormProcessorInterface formProcessor, String formName, HttpServletRequest request, FormSettingsEntity formSettings, Integer iLastDocId) throws SaveFormException {
        if(formProcessor != null) {
            try {
                return formProcessor.handleFormSave(formName, formSettings, iLastDocId, request);
            } catch (SaveFormException sfe) {
                throw sfe;
            } catch (Exception e) {
                Logger.error(MultistepFormsService.class, "FormName: " + formName + " failed run custom save. Cause: " + e.getLocalizedMessage());
                throw new SaveFormException(Prop.getInstance( PageLng.getUserLng(request) ).getText("datatable.error.unknown"), e, false, null);
            }
        }
        return true; // CONTINUE with basic saving
    }

    /**
     * Store validated step values into HTTP session using stable field keys.
     * Checkboxes, radios and multiple selects also retain their exact values in a separate array
     * so values containing commas can be restored alongside the legacy joined string.
     *
     * @param formName logical form name
     * @param stepId   current step id
     * @param received submitted step payload
     * @param request  HTTP request with session storage
     */
    private void saveStepData(String formName, Long stepId, JSONObject received, HttpServletRequest request) {
        String sessionKey = getSessionKey(formName, request);
        String prefix = sessionKey + "_";
        Prop prop = Prop.getInstance(request);

        for(FormItemEntity stepItem : getStepItemsForValidation(formName, stepId)) {
            String[] values = asArray(stepItem.getItemFormId(), received);
            String stringValue = Tools.join(values, ",");
            if("captcha".equals(stepItem.getFieldType())) {
                // Skip captcha fields
            } else {
                request.getSession().setAttribute(prefix + stepItem.getItemFormId(), stringValue);
                String selectedValuesKey = sessionKey + SELECTED_VALUES_SESSION_KEY_SUFFIX + stepItem.getItemFormId();
                if (hasChoiceControl(stepItem.getFieldType(), prop, MULTIPLE_CHOICE_SELECTOR + ", input[type=radio]")) {
                    // Keep exact choices for restoration without changing the legacy string session value.
                    request.getSession().setAttribute(selectedValuesKey, values);
                } else {
                    request.getSession().removeAttribute(selectedValuesKey);
                }
            }
        }
    }

    /**
     * Validates step fields against allowed choices, required, CAPTCHA, XSS, and regular-expression rules.
     * Multi-upload fields are handled separately by {@link #validateFileFields}.
     * When condition evaluation is disabled, only the static required flag is used and visibility rules are ignored.
     * Regular-expression rules also check empty required fields, but skip empty optional fields.
     *
     * @param formName              name used to resolve the current form instance
     * @param stepItems             field definitions belonging to the current step
     * @param received              prepared submitted field values
     * @param spamProtectionEnabled whether CAPTCHA validation is active
     * @param formConditionsHandler shared evaluator for this validation, or {@code null} to skip conditions
     * @param request               HTTP request with localization/session context
     * @param errors                mutable map collecting field validation errors
     * @param hiddenRadioIds        individual radio rows excluded by visibility conditions
     * @param formSettings          settings used to render options in custom field templates
     * @return standard error reasons before processor and custom message overrides
     * @throws SaveFormException when anti-spam XSS checks fail
     */
    private Map<String, FieldErrorDetail> validateFields(String formName, List<FormItemEntity> stepItems, JSONObject received, boolean spamProtectionEnabled,
            FormConditionsHandler formConditionsHandler, HttpServletRequest request, Map<String, String> errors,
            Set<Long> hiddenRadioIds, FormSettingsEntity formSettings) throws SaveFormException {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );
        Map<String, FieldErrorDetail> details = new HashMap<>();
        Set<String> invalidChoices = getInvalidChoices(formName, stepItems, received, hiddenRadioIds, prop, request, formSettings);
        List<RegExpEntity> allRegExps = FormDB.getInstance().getAllRegularExpressionAsEntity();

        for(FormItemEntity stepItem : stepItems) {
            // multiupload fields are validated in method validateFileFields()
            if(stepItem.getFieldType().startsWith(MULTIUPLOAD_PREFIX)) continue;

            // Skip validation for fields hidden by visibility conditions
            if (formConditionsHandler != null && Tools.isTrue(formConditionsHandler.isFieldHiddenByCondition(stepItem, received))) continue;

            String itemFormId = stepItem.getItemFormId();
            String fieldName = getFieldName(stepItem, prop);

            // CAPTCHA check
            if("captcha".equals(stepItem.getFieldType())) {
                String value = received.optString("wjcaptcha", "");
                if(Tools.isEmpty(value)) value = received.optString("wjcaptcha1", "");

                String captchaType = Constants.getString("captchaType");
                if ("reCaptchaV3".equals(captchaType) || "invisible".equals(captchaType) || "reCaptcha".equals(captchaType)) {
                    value = received.optString("g-recaptcha-response", "");
                }

                // Captcha can be empty, because for example reCaptcha do not have "value"
                if (spamProtectionEnabled == true && checkCaptcha(request, value) == false) {
                    errors.put(stepItem.getItemFormId(), fieldName + " - " + prop.getText("captcha.textNotCorrect"));
                }

                continue;
            }

            // XSS check of name
            if (DocTools.testXss(fieldName) || fieldName.indexOf('"') != -1 || fieldName.indexOf('\'') != -1) {
                throw new SaveFormException(prop.getText("checkform.fail_probablySpamBot"), "probablySpamBot", false, null);
            }

            // XSS check of values
            Object answer = received.opt(itemFormId);
            Iterable<?> submittedValues = answer instanceof JSONArray array ? array : List.of(received.optString(itemFormId, ""));
            for (Object value : submittedValues) {
                if(DocTools.testXss(value.toString())) {
                    throw new SaveFormException(prop.getText("checkform.fail_probablySpamBot"), "probablySpamBot", false, null);
                }
            }

            if (invalidChoices.contains(itemFormId)) {
                errors.put(itemFormId, prop.getText(INVALID_OPTION_KEY));
                details.put(itemFormId, new FieldErrorDetail("invalidOption", errors.get(itemFormId), null));
                continue;
            }

            // Check if field is required (static flag or dynamic requirement conditions) - IF requiredByFields is set (is not null) use it as higher priority indicator
            Boolean requiredByFields = formConditionsHandler == null ? null : formConditionsHandler.isFieldRequiredByCondition(stepItem, received);
            boolean isRequired;
            if (requiredByFields == null) {
                isRequired = Tools.isTrue(stepItem.getRequired());
            } else {
                isRequired = Tools.isTrue(requiredByFields);
            }
            boolean missing = false;
            if(isRequired) {
                String[] values = asArray(itemFormId, received);
                missing = values.length == 0;
                if (values.length == 1 && "wysiwyg".equalsIgnoreCase(stepItem.getFieldType())) {
                    String value = values[0].trim();
                    missing = Tools.isEmpty(value) || "<br>".equals(value) || "<p></p>".equals(value) || Tools.isEmpty(Html2Text.html2text(value));
                }
                if (missing) errors.put(itemFormId, fieldName + " - " + prop.getText("checkform.title.required"));
            }

            //if field is not required skip empty values
            if(isRequired == false && Tools.isEmpty(received.optString(itemFormId, ""))) continue;

            String formatErrors = null;
            for(RegExpEntity regExp : allRegExps) {
                boolean needTovalidate = false;
                for(int i : Tools.getTokensInt(stepItem.getRegexValidation(), "+")) {
                    if(regExp.getId().intValue() == i) {
                        needTovalidate = true;
                        break;
                    }
                }

                if(needTovalidate == false) continue;

                //need validation
				String regex = Tools.replace(regExp.getRegExp(), "\\\\", "\\");
                String value = received.optString(itemFormId, "");

                if(value.matches(regex) == false) {
                    if (DocTools.testXss(value)) value = "";
                    if (DocTools.testXss(itemFormId)) itemFormId = "";

                    value = ResponseUtils.filter(value);

                    String className = regExp.getType();
                    String regExpErr = "";
                    if(className.indexOf("email") != -1)
                        regExpErr = Tools.replace(prop.getText("converter.email.invalidEmail"), "{1}", value);
                    else if(className.indexOf("minLen") != -1)
                        regExpErr = Tools.replace(Tools.replace(prop.getText("validation.minlength.valueTooShort"), "{2}", FormMailAction.getMinLen(className)), "{0}", fieldName);
                    else if(className.indexOf("number") != -1)
                        regExpErr = Tools.replace(Tools.replace(prop.getText("converter.number.invalidNumber"), "{1}", value), "{0}", fieldName);
                    else
                        regExpErr = Tools.replace(Tools.replace(prop.getText("validation.expression.valueFailedExpression"), "{1}", value), "{0}", fieldName);

                    formatErrors = formatErrors == null ? regExpErr : formatErrors + "\n" + regExpErr;
                }
            }
            if (formatErrors != null) errors.merge(itemFormId, formatErrors, (first, next) -> first + "\n" + next);
            if (missing || formatErrors != null) {
                details.put(itemFormId, new FieldErrorDetail(missing ? "required" : "format", errors.get(itemFormId), missing ? formatErrors : null));
            }
        }
        return details;
    }

    /** A standalone choice needs a submitted value even when selecting it is optional. */
    static boolean isMissingChoiceValue(FormItemEntity field, Prop prop) {
        if (Tools.isNotEmpty(field.getValue())) return false;

        String type = field.getFieldType();
        String html = getChoiceTemplate(type, prop);
        if (html.contains("${iterable}")) return false;

        Elements controls = getTemplateChoiceControls(html);
        if (controls.size() != 1 || !controls.first().nameIs("input")) return false;

        String value = controls.first().attr("value").strip();
        if (!"${value}".equals(value) && !"${valueSanitized}".equals(value)) return false;
        return !List.of(Tools.getTokens(prop.getText(ITEM_KEY_HIDE_FIELDS_PREFIX + type), ",")).contains("value");
    }

    private static boolean isChoiceField(String type, Prop prop) {
        return "radio".equals(type) || isFieldtypeIterable(type, prop) || !getTemplateChoiceControls(getChoiceTemplate(type, prop)).isEmpty();
    }

    /** Insert one sample item where it is rendered so option elements belong to their select. */
    private static boolean hasChoiceControl(String type, Prop prop, String selector) {
        String html = prop.getText(ITEM_KEY_INPUT_PREFIX + type);
        if (Tools.isEmpty(html)) return false;
        if (html.contains("${iterable}")) {
            html = html.replace("${iterable}", prop.getText("components.formsimple.iterable." + type));
        }
        return Jsoup.parseBodyFragment(html).selectFirst(selector) != null;
    }

    /** Autocomplete loads its options from a separate endpoint. */
    private static String getChoiceTemplate(String type, Prop prop) {
        if (AUTOCOMPLETE_FIELD_TYPE.equals(type)) return "";
        String html = prop.getText(ITEM_KEY_INPUT_PREFIX + type);
        return Strings.CI.containsAny(html, "checkbox", "radio", "<select", "${iterable}") ? html : "";
    }

    /** Apply the same field and form placeholders as the HTML sent to the browser. */
    private static Elements renderChoiceControls(String formName, FormItemEntity field, String domIdPrefix,
            Prop prop, HttpServletRequest request, FormSettingsEntity formSettings) {
        String html = getChoiceTemplate(field.getFieldType(), prop);
        if (html.isEmpty()) return new Elements();
        JSONObject item = FormHtmlHandler.getTemplateItem(field, domIdPrefix, prop);
        String recipients = formSettings == null ? "" : formSettings.getRecipients();
        html = FormsService.replaceFields(html, formName, formSettings, recipients, item,
            prop.getText("components.formsimple.requiredLabelAdd"), false, false, null, prop, request);
        return getTemplateChoiceControls(html);
    }

    /** Finds checkboxes, radio buttons or a single select even when its last option has been removed. */
    private static Elements getTemplateChoiceControls(String html) {
        if (html.isEmpty()) return new Elements();
        var template = Jsoup.parseBodyFragment(html);
        var inputs = template.select("input[type=checkbox], input[type=radio]");
        if (!inputs.isEmpty()) return inputs;
        var selects = template.select("select");
        return selects.size() == 1 ? selects : new Elements();
    }

    /** A disabled fieldset exempts controls inside its first direct legend. */
    private static boolean isDisabledControl(Element control) {
        if (control.hasAttr("disabled")) return true;
        for (Element child = control; child.parent() != null; child = child.parent()) {
            Element parent = child.parent();
            if (parent.nameIs("fieldset") && parent.hasAttr("disabled") && child != parent.selectFirst("> legend")) return true;
        }
        return false;
    }

    /** Allow one radio choice or one value per enabled checkbox, even when several share a value. */
    private static boolean hasInvalidInputSelection(Elements inputs, String fieldId, String domIdPrefix, JSONArray selected) {
        List<String> allowed = new ArrayList<>();
        String groupType = null;
        for (Element input : inputs) {
            if (isDisabledControl(input)) continue;
            // Match the browser's name/id lookup and strip only this form instance's prefix.
            String name = input.attr("name");
            if (name.isEmpty()) name = input.id();
            if (name.startsWith(domIdPrefix)) name = name.substring(domIdPrefix.length());
            String type = input.attr("type");
            if (!name.equals(fieldId) && (inputs.size() > 1 || "radio".equalsIgnoreCase(type))) continue;
            if (groupType == null) groupType = type;
            if (!groupType.equalsIgnoreCase(type)) continue;
            allowed.add(input.hasAttr("value") ? input.attr("value") : "on");
        }
        if ("radio".equalsIgnoreCase(groupType) && selected.length() != 1) return true;
        return hasInvalidSelection(allowed, selected);
    }

    /** Validate each logical choice once, combining visible radio rows before checking their shared answer. */
    private Set<String> getInvalidChoices(String formName, List<FormItemEntity> fields, JSONObject answers, Set<Long> hiddenRadioIds,
            Prop prop, HttpServletRequest request, FormSettingsEntity formSettings) {
        String domIdPrefix = FormHtmlHandler.getDomIdPrefix(getFormCounter(formName, request));
        Set<String> invalid = new HashSet<>();
        Map<String, Elements> inputGroups = new HashMap<>();
        for (FormItemEntity field : fields) {
            String id = field.getItemFormId();
            Object answer = answers.opt(id);
            if (answer == null || "".equals(answer)) continue;
            if (answer instanceof JSONArray array && (array.isEmpty() || (array.length() == 1 && "".equals(array.get(0))))) continue;

            if ("radio".equals(field.getFieldType())) {
                Elements group = inputGroups.computeIfAbsent(id, key -> new Elements());
                // Older confirmations without visibility data cannot establish an allowed radio choice.
                if (hiddenRadioIds == null || hiddenRadioIds.contains(field.getId())) continue;
                Elements controls = renderChoiceControls(formName, field, domIdPrefix, prop, request, formSettings);
                group.addAll(controls.select("input[type=radio]"));
                continue;
            }

            Elements controls = renderChoiceControls(formName, field, domIdPrefix, prop, request, formSettings);
            if (!controls.isEmpty() && controls.first().nameIs("input")) {
                inputGroups.put(id, controls);
            } else if (!controls.isEmpty() || isFieldtypeIterable(field.getFieldType(), prop)) {
                if (hasInvalidSelectOption(field, controls.first(), selectedValues(answer), prop)) invalid.add(id);
            }
        }
        for (Entry<String, Elements> group : inputGroups.entrySet()) {
            String id = group.getKey();
            if (hasInvalidInputSelection(group.getValue(), id, domIdPrefix, selectedValues(answers.opt(id)))) invalid.add(id);
        }
        return invalid;
    }

    private static JSONArray selectedValues(Object answer) {
        return answer instanceof JSONArray array ? array : new JSONArray().put(answer);
    }

    private static boolean hasInvalidSelectOption(FormItemEntity field, Element control, JSONArray selected, Prop prop) {
        List<String> allowed = new ArrayList<>();
        if (control != null) {
            if (isDisabledControl(control) || (selected.length() > 1 && !control.hasAttr("multiple"))) return true;
            for (Element option : control.select("option:not([disabled])")) {
                if (option.closest("optgroup[disabled]") != null) continue;
                // Without a value attribute, browsers collapse ASCII whitespace in the option text.
                String value = option.hasAttr("value") ? option.val() : StringUtils.strip(option.wholeText().replaceAll("[\\t\\n\\f\\r ]+", " "), " ");
                allowed.add(value);
            }
        } else {
            if (!AUTOCOMPLETE_FIELD_TYPE.equals(field.getFieldType()) || selected.length() != 1) return true;
            for (LabelValue option : FormsService.getIterableOptions(field.getValue(), field.getFieldType(), prop)) {
                allowed.add(option.getValue());
            }
        }
        return hasInvalidSelection(allowed, selected);
    }

    /** Each rendered option can be selected once, even when several options share a value. */
    private static boolean hasInvalidSelection(List<String> allowed, JSONArray selected) {
        for (Object value : selected) {
            if (!(value instanceof String text) || !allowed.remove(text)) return true;
        }
        return false;
    }

    /**
     * Validates upload fields against file restrictions and duplicate file names.
     *
     * @param formName     logical form name
     * @param formSettings already-loaded form settings (may be null)
     * @param stepItems    trusted field definitions belonging to the current step
     * @param received     submitted step payload
     * @param errors       mutable map collecting file validation errors
     * @param request      HTTP request with localization context
     * @throws SaveFormException when the combined upload size exceeds the configured limit
     */
    private void validateFileFields(String formName, FormSettingsEntity formSettings, List<FormItemEntity> stepItems, JSONObject received, Map<String, String> errors, HttpServletRequest request) throws SaveFormException {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );

        String sessionKey = getSessionKey(formName, request);
        String fileSizeMapKey = sessionKey + ALL_FILES_SIZE_SESSION_KEY_SUFFIX;

        // Load existing file size map from session (fileKey -> sizeInKB)
        Map<String, Long> fileSizeMap = new HashMap<>();
        Object mapObj = request.getSession().getAttribute(fileSizeMapKey);
        if (mapObj instanceof Map<?, ?> existingMap) {
            for (Map.Entry<?, ?> entry : existingMap.entrySet()) {
                if (entry.getKey() instanceof String k && entry.getValue() instanceof Long v) {
                    fileSizeMap.put(k, v);
                }
            }
        }

        List<FormItemEntity> currentStepFileItems = stepItems.stream()
            .filter(item -> isFileUploadField(item.getFieldType()))
            .toList();
        if (currentStepFileItems.isEmpty()) return;

        Set<String> currentStepFileFields = currentStepFileItems.stream()
            .map(FormItemEntity::getItemFormId)
            .collect(Collectors.toSet());

        Set<String> activeFileKeys = getActiveFileKeys(formName, currentStepFileFields, received, request);

        // Build restriction from already-loaded formSettings to avoid redundant DB queries
        FormFileRestriction restriction = FormSettingsService.getFileRestriction(formName, formSettings);

        XhrFileUploadService uploadService = XhrFileUploadServlet.getService();

        for (FormItemEntity fileItem : currentStepFileItems) {
            String uploadedFilesParamName = fileItem.getItemFormId();

            // Skip if there is no value for this parameter
            if (Tools.isEmpty(received.optString(uploadedFilesParamName, ""))) continue;

            boolean singleFileInput = FILE_INPUT_FIELD_TYPE.equals(fileItem.getFieldType());
            int uploadedFileCount = 0;
            Map<String, Integer> sameImageCount = new HashMap<>();
            StringBuilder fileNames = new StringBuilder(); // collected names (currently unused, kept for compatibility)

            String[] uploadedValues = asArray(uploadedFilesParamName, received);
            for (String uploadedValue : uploadedValues) {
                if (Tools.isEmpty(uploadedValue)) continue;

                for (String fileKey : Tools.getTokens(uploadedValue, ";")) {
                    if (Tools.isEmpty(fileKey)) continue;
                    uploadedFileCount++;

                    // Validate restriction
                    if (restriction != null) {
                        String filePath = uploadService.getTempFilePath(fileKey);
                        Logger.debug(FormMailAction.class, "Multiupload, fileKey=" + fileKey + " path=" + filePath);
                        if (filePath != null) {
                            IwcmFile file = new IwcmFile(filePath);
                            String errMsg = restriction.isSentFileValid(file, prop);
                            if (file.exists() && errMsg != null) {
                                errors.merge(
                                    uploadedFilesParamName,
                                    errMsg,
                                    (oldVal, newVal) -> oldVal + "\n" + newVal
                                );
                            } else {
                                // Always put/overwrite size for this fileKey (handles re-submits)
                                long fileSizeInKB = file.length() / 1024;
                                fileSizeMap.put(fileKey, fileSizeInKB);
                            }
                        }
                    }

                    // Collect file name
                    String tempFileName = uploadService.getTempFileName(fileKey);
                    if (Tools.isNotEmpty(tempFileName)) {
                        if (fileNames.isEmpty() == false) fileNames.append(",");
                        fileNames.append(tempFileName);

                        String originalFileName = uploadService.getOriginalFileName(fileKey);
                        if (Tools.isNotEmpty(originalFileName))
                            sameImageCount.merge(originalFileName, 1, (oldValue, newValue) -> oldValue + newValue);
                    }
                }
            }

            if (singleFileInput && uploadedFileCount > 1) {
                errors.merge(
                    uploadedFilesParamName,
                    prop.getText("multistep_form.only_one_file"),
                    (oldVal, newVal) -> oldVal + "\n" + newVal
                );
            }

            // Check duplicates
            sameImageCount.forEach((fileName, count) -> {
                if (count > 1) {
                    errors.merge(
                        uploadedFilesParamName,
                        prop.getText("multistep_form.duplicate_file", ResponseUtils.filter(fileName)),
                        (oldVal, newVal) -> oldVal + "\n" + newVal
                    );
                }
            });
        }

        // Drop deleted, expired or deselected files from the accumulated size map.
        fileSizeMap.entrySet().removeIf(e -> activeFileKeys.contains(e.getKey()) == false || uploadService.getTempFilePath(e.getKey()) == null);

        // Save file size map back to session
        request.getSession().setAttribute(fileSizeMapKey, fileSizeMap);

        // Check combined size of all files across all steps
        if (restriction != null && restriction.getMaxCombinedSizeInKilobytes() > 0) {
            long totalSizeInKB = fileSizeMap.values().stream().mapToLong(value -> value == null ? 0L : value.longValue()).sum();
            if (totalSizeInKB > restriction.getMaxCombinedSizeInKilobytes()) {
                throw new SaveFormException(prop.getText("components.forms.combined_files_to_big_err", FileTools.formatFileSizeFromKb(restriction.getMaxCombinedSizeInKilobytes())), "bad_file", false, null);
            }
        }
    }

    /**
     * Collects temporary upload keys still referenced by the submitted step or session.
     *
     * @param formName logical form name
     * @param currentStepFileFields upload fields defined for the current step
     * @param received submitted step payload
     * @param request request containing values saved for other steps
     * @return active temporary upload keys across the form
     */
    private Set<String> getActiveFileKeys(String formName, Set<String> currentStepFileFields, JSONObject received, HttpServletRequest request) {
        Set<String> activeFileKeys = new HashSet<>();
        String sessionPrefix = getSessionKey(formName, request) + "_";

        for(FormItemEntity formItem : getFormItemsForValidation(formName)) {
            if(isFileUploadField(formItem.getFieldType()) == false) continue;

            String itemFormId = formItem.getItemFormId();
            String[] values;
            if(currentStepFileFields.contains(itemFormId)) {
                values = asArray(itemFormId, received);
            } else {
                Object sessionValue = request.getSession().getAttribute(sessionPrefix + itemFormId);
                values = new String[] {sessionValue == null ? "" : sessionValue.toString()};
            }

            for(String value : values) {
                for(String fileKey : Tools.getTokens(value, ";")) {
                    if(Tools.isNotEmpty(fileKey)) activeFileKeys.add(fileKey);
                }
            }
        }

        return activeFileKeys;
    }

    /* ********** PRIVATE - support methods ********** */

    /**
     * Resolve document id used for current form submission context.
     *
     * @param formName     logical form name
     * @param request      current HTTP request
     * @param formSettings form settings which may override document id
     * @return resolved document id or {@code null} when unavailable
     */
    private final Integer getiLastDocId(String formName, HttpServletRequest request, FormSettingsEntity formSettings) {
        Integer iLastDocId = (Integer) request.getSession().getAttribute( getSessionKey(formName, request) + MultistepFormApp.DOC_ID );

        // Forms embedded outside the main content, such as in a sidebar, may need an explicit document ID.
        if (formSettings.getUseFormDocId() != null && formSettings.getUseFormDocId() > 0)
            iLastDocId = formSettings.getUseFormDocId();

        return iLastDocId;
    }

    /**
     * Determine whether spam protection should be enabled for current submission context.
     *
     * @param iLastDocId resolved document id, may be {@code null}
     * @return {@code true} when spam protection is enabled
     */
    private final boolean getSpamProtectionEnabled(Integer iLastDocId) {
        boolean spamProtectionEnabled = true;

        if (iLastDocId != null) {
            DocDetails doc = DocDB.getInstance().getDoc(iLastDocId, -1, false);
            if (doc != null) {
                TemplateDetails temp = TemplatesDB.getInstance().getTemplate(doc.getTempId());
                if (temp != null) spamProtectionEnabled = temp.isDisableSpamProtection() == false;
            }
        }

        //conf value overrides everything
        if (Constants.getBoolean("spamProtection") == false) spamProtectionEnabled = false;

        return spamProtectionEnabled;
    }

    /**
     * Validate that step belongs to form/domain and session has permission to continue.
     *
     * @param formName      logical form name
     * @param currentStepId candidate step id
     * @param request       current HTTP request
     * @return valid step entity or {@code null} when validation fails
     */
    final FormStepEntity getValidStepEntity(String formName, Long currentStepId, HttpServletRequest request) {
        if(Tools.isEmpty(formName)) return null;
        if(currentStepId < 1L) return null;
        FormStepEntity validStep = formStepsRepository.getValidStep(formName, currentStepId, CloudToolsForCore.getDomainId()).orElse(null);
        if(validStep == null) return null;
        else {
            Object permitted = request.getSession().getAttribute(getSessionKey(formName, request) + MultistepFormApp.PERMITTED);
            if (permitted == null) return null;
            if (permitted instanceof Boolean b)
                return Tools.isTrue(b) ? validStep : null;
            else return null;
        }
    }

    /**
     * Read JSON field value as non-empty string array.
     * <p>
     * Supports scalar string or JSON array input while filtering empty values.
     *
     * @param name     JSON key to read
     * @param received JSON payload
     * @return normalized array of submitted values, never {@code null}
     */
    static String[] asArray(String name, JSONObject received) {
        if(received.has(name) == false) return new String[0];

        Object raw = received.opt(name);
        if(raw == null) return new String[0];

        if (raw instanceof JSONArray arr) {
            List<String> notNull = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++)
                if(Tools.isNotEmpty(arr.getString(i))) notNull.add(arr.getString(i));
            return notNull.toArray(new String[0]);
        }

        if(Tools.isEmpty(raw.toString())) return new String[0];
        return new String[] {raw.toString()};
    }

    /**
     * Reads the cached validation fields belonging to a single step.
     *
     * @param formName logical form name
     * @param stepId step identifier
     * @return independent simplified item copies in display order, including individual radio options
     */
    private List<FormItemEntity> getStepItemsForValidation(String formName, Long stepId) {
        return getValidationFields(formName).stream()
            .filter(item -> stepId.equals(item.getStepId()))
            .toList();
    }

    /**
     * Returns independent validation-field copies for the form in the current domain.
     * Consecutive radio options sharing a logical identifier are collapsed for form-wide processing.
     *
     * @param formName logical form name
     * @return simplified items in step and item display order, or an empty list for an empty form name
     */
    public static List<FormItemEntity> getFormItemsForValidation(String formName) {
        return prepareFormItems(getValidationFields(formName));
    }

    /**
     * Collapses radio options whose logical identifier matches the previously retained item.
     * Preserves the input order and retains every non-radio item.
     *
     * @param fields ordered form items, including individual radio options
     * @return new list containing the retained item references
     */
    private static List<FormItemEntity> prepareFormItems(List<FormItemEntity> fields) {
        List<FormItemEntity> values = new ArrayList<>();
        for (FormItemEntity field : fields) {
            // Consecutive radio options with the same field ID produce one saved value.
            String previous = values.isEmpty() ? "" : values.get(values.size() - 1).getItemFormId();
            if ("radio".equals(field.getFieldType()) && previous.equals(field.getItemFormId())) continue;
            values.add(field);
        }
        return values;
    }

    /**
     * Caches a form's validation definitions for one hour per domain and returns independent copies.
     * Uses the same monitor as eviction so a concurrent load cannot restore stale fields
     * after local or cluster invalidation. Only fully loaded, detached definitions enter the cache.
     *
     * @param formName logical form name
     * @return independent validation-field copies in display order, including individual radio options,
     *         or an empty list for an empty form name
     * @throws IllegalStateException when uncached fields cannot be loaded because the repository bean is unavailable
     */
    private static synchronized List<FormItemEntity> getValidationFields(String formName) {
        if (Tools.isEmpty(formName)) return List.of();
        Integer domainId = CloudToolsForCore.getDomainId();
        String cacheKey = getValidationFieldsCacheKey(formName, domainId);
        Cache cache = Cache.getInstance();
        @SuppressWarnings("unchecked")
        List<FormItemEntity> fields = (List<FormItemEntity>) cache.getObject(cacheKey);
        if (fields == null) {
            FormItemsRepository repository = Tools.getSpringBean("formItemsRepository", FormItemsRepository.class);
            if (repository == null) throw new IllegalStateException("FormItemsRepository is not available.");
            fields = repository.findAllForValidation(formName, domainId).stream()
                .map(MultistepFormsService::copyValidationField)
                .toList();
            cache.setObjectSeconds(cacheKey, fields, VALIDATION_FIELDS_CACHE_MINUTES * 60, false);
        }
        return fields.stream().map(MultistepFormsService::copyValidationField).collect(Collectors.toList());
    }

    private static String getValidationFieldsCacheKey(String formName, Integer domainId) {
        // Keep cache keys a fixed length even for long form names.
        return VALIDATION_FIELDS_CACHE_PREFIX + domainId + "." + DigestUtils.sha256Hex(formName.toLowerCase());
    }

    /**
     * Evicts validation fields for the domain locally and across the cluster. A case-insensitive
     * database can resolve several differently spelled cache keys to the same form.
     * Called explicitly after saving, deleting, duplicating, or reordering the form structure.
     *
     * @param formName logical form name
     * @param domainId domain owning the form
     */
    public static synchronized void clearValidationFieldsCache(String formName, Integer domainId) {
        if (Tools.isEmpty(formName) || domainId == null) return;
        String cacheKey = getValidationFieldsCacheKey(formName, domainId);
        Cache.getInstance().removeObject(cacheKey, true);
    }

    /**
     * Copies the identifiers and field settings needed for validation and saved-value restoration.
     * Omits unrelated editor state so cached definitions and returned copies can be used independently.
     *
     * @param source form item supplying validation settings
     * @return detached item containing only the properties used by validation and restoration
     */
    private static FormItemEntity copyValidationField(FormItemEntity source) {
        FormItemEntity copy = new FormItemEntity();
        copy.setId(source.getId());
        copy.setStepId(source.getStepId());
        copy.setItemFormId(source.getItemFormId());
        copy.setLabel(source.getLabel());
        copy.setPlaceholder(source.getPlaceholder());
        copy.setHint(source.getHint());
        copy.setTooltip(source.getTooltip());
        copy.setFieldType(source.getFieldType());
        copy.setValue(source.getValue());
        copy.setRegexValidation(source.getRegexValidation());
        copy.setRequired(source.getRequired());
        copy.setCustomError(source.getCustomError());
        copy.setTrimValue(source.getTrimValue());
        return copy;
    }

    /**
     * Perform pre-save anti-spam checks based on cookies and CSRF token.
     *
     * @param spamProtectionEnabled current spam-protection setting, retained for compatibility but not used
     * @param request               current HTTP request
     * @throws SaveFormException when anti-spam checks fail
     */
    private void beforeStepSaveCheck(boolean spamProtectionEnabled, HttpServletRequest request) throws SaveFormException {
        Prop prop = Prop.getInstance( PageLng.getUserLng(request) );

        // Check for cookies, which spam bots often omit.
		if (request.getCookies() == null || request.getCookies().length == 0) {
            throw new SaveFormException(prop.getText("checkform.fail_probablySpamBot"), "probablySpamBot", false, null);
        }

        // Check CRSF
		if (checkCsrf(request) == false) {
            throw new SaveFormException(prop.getText("checkform.fail_probablySpamBotCsrf"), "probablySpamBotCsrf", false, null);
        }
    }

    /**
     * Validate captcha response according to configured captcha provider.
     *
     * @param request         current HTTP request
     * @param captchaResponse submitted captcha token/value
     * @return {@code true} when captcha is valid or captcha validation is disabled
     */
    private boolean checkCaptcha(HttpServletRequest request, String captchaResponse) {
		if ("none".equals(getEffectiveCaptchaType()) == false)
			return Captcha.validateResponse(request, captchaResponse, null);

		return true;
	}

    private String getEffectiveCaptchaType() {
		String captchaType = Constants.getString("captchaType");
		if (Tools.isEmpty(captchaType)) captchaType = "none";

		if ("internal".equals(captchaType) == false) {
			// Validation is unavailable when the required configuration is missing.
			if(!Constants.getBoolean("reCaptchaEnabled") || Tools.isEmpty(Constants.getString("reCaptchaSiteKey")) || Tools.isEmpty(Constants.getString("reCaptchaSecret")))
				captchaType = "none";
		}

		return captchaType;
	}

    /**
     * Validate CSRF token for AJAX form submission when CSRF protection is configured.
     *
     * @param request current HTTP request
     * @return {@code true} when token is valid or CSRF check is not required
     */
    private boolean checkCsrf(HttpServletRequest request) {
		String spamProtectionJavascript = Constants.getString("spamProtectionJavascript");
	    if (spamProtectionJavascript.contains("formmailCsrf") == false) {
			// CSRF tokens are not enabled.
			return true;
		}
		//return if is correct
		return CSRF.verifyTokenAjax(request.getSession(), request.getHeader("X-CSRF-Token"));
	}

    /**
     * Refresh step positions after row reorder operation payload.
     *
     * @param rowReorderDto datatable row reorder payload
     */
    public void updateStepsPositions(RowReorderDto rowReorderDto) {
        if(rowReorderDto == null) return;

        List<RowReorderValue> values = rowReorderDto.getValues();
        if(values == null || values.size() == 0) return;

        // Get form name by step id
        String formName = formStepsRepository.getFormNameByStepId(values.get(0).getId(), CloudToolsForCore.getDomainId()).orElse(null);
        if(Tools.isEmpty(formName)) return;

        // call update
        updateStepsPositions(formName);
    }

    /**
     * Recompute current and max positions for all steps in a form.
     *
     * @param formName logical form name
     */
    public void updateStepsPositions(String formName) {
        if(Tools.isEmpty(formName)) return;

        List<FormStepEntity> steps = formStepsRepository.findAllByFormNameAndDomainIdOrderBySortPriorityAsc(formName, CloudToolsForCore.getDomainId());
        List<FormStepEntity> stepsToUpdate = new ArrayList<>();

        int currentPosition = 1;
        int maxPosition = steps.size();

        for(FormStepEntity stepEntity : steps) {
            if(stepEntity.getCurrentPosition() != currentPosition || stepEntity.getMaxPosition() != maxPosition) {
                stepEntity.setCurrentPosition(currentPosition);
                stepEntity.setMaxPosition(maxPosition);
                stepsToUpdate.add(stepEntity);
            }
            currentPosition++;
        }

        if(stepsToUpdate.size() > 0) formStepsRepository.saveAll(stepsToUpdate);
    }

    /**
     * Retrieve the form instance counter for the current request.
     * <p>
     * When multiple instances of the same form appear on a single page,
     * each gets a unique counter value stored in the session
     * during {@link MultistepFormApp#view}.
     *
     * @param formName logical form name
     * @param request  HTTP request with session containing the counter
     * @return stored form instance counter clamped to at least {@code -1}, or {@code -1} when absent
     */
    public int getFormCounter(String formName, HttpServletRequest request) {
        if(Tools.isEmpty(formName)) return -1;
        Object formCounter = request.getSession().getAttribute(getSessionKey(formName, request) + MultistepFormApp.COUNTER);
        if (formCounter instanceof Number n) return Math.max(-1, n.intValue());
        return -1;
    }

    /**
     * Removes the rendered form-instance prefix from submitted field names.
     *
     * <p>The same prefix is also removed from upload marker values so custom processors
     * receive field references consistent with the normalized payload keys.</p>
     *
     * @param received submitted form payload
     * @param formCounter rendered form instance counter
     * @return payload with normalized field names
     */
    private JSONObject removeFormCounter(JSONObject received, int formCounter) {
        // loop received and remove form counter + "-" as prefix from keys
        String prefix = FormHtmlHandler.getDomIdPrefix(formCounter);
        JSONObject cleaned = new JSONObject();
        for (String key : received.keySet()) {
            Object value = received.get(key);

            // The multiupload marker input value references a field name that is
            // rendered with the form-counter prefix, so keep it consistent with
            // the counter-stripped payload keys.
            if ("Multiupload.formElementName".equals(key)) {
                value = removeFormCounterFromValue(value, prefix);
            }

            if (key.startsWith(prefix)) {
                cleaned.put(key.substring(prefix.length()), value);
            } else {
                cleaned.put(key, value);
            }
        }
        return cleaned;
    }

    /**
     * Strip the form-counter prefix from a value that references a field name.
     * Handles both a single string value and a JSON array of values.
     *
     * @param value  raw value (String or JSONArray)
     * @param prefix form-counter prefix to remove (e.g. {@code f1-})
     * @return value with the prefix removed from string entries
     */
    private Object removeFormCounterFromValue(Object value, String prefix) {
        if (value instanceof String s) {
            return s.startsWith(prefix) ? s.substring(prefix.length()) : s;
        }
        if (value instanceof JSONArray arr) {
            JSONArray result = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                Object item = arr.opt(i);
                if (item instanceof String s && s.startsWith(prefix)) {
                    result.put(s.substring(prefix.length()));
                } else {
                    result.put(item);
                }
            }
            return result;
        }
        return value;
    }

    /**
     * Replaces form value placeholders with values stored for the current session.
     *
     * @param formName logical form name
     * @param request request containing values saved by earlier steps
     * @param formHtml form markup containing {@code !fieldId!} placeholders
     * @return updated markup, {@code null} when {@code formHtml} is {@code null}
     */
    public static final StringBuilder updateFormValues(String formName, HttpServletRequest request, StringBuilder formHtml) {
        if (formHtml == null) return null;
        if (Tools.isEmpty(formName) || request == null) return formHtml;
        if (formHtml.indexOf("!") == -1) return formHtml;

        List<FormItemEntity> stepItems = getFormItemsForValidation(formName);
        boolean hasPlaceholder = stepItems.stream().anyMatch(item ->
            "captcha".equals(item.getFieldType()) == false && Tools.isNotEmpty(item.getItemFormId())
                && formHtml.indexOf("!" + item.getItemFormId() + "!") != -1);
        if (hasPlaceholder == false) return formHtml;

        String sessionKey = getSessionKey(formName, request);
        String sessionPrefix = sessionKey + "_";

        Map<String, String> formData = new LinkedHashMap<>();

        // Get data from Session, it can be called on step 3 out of 5 so there is not sure if there are all data of form
        for (FormItemEntity stepItem : stepItems) {
            if ("captcha".equals(stepItem.getFieldType())) continue;

            String itemFormId = stepItem.getItemFormId();
            if (Tools.isEmpty(itemFormId)) continue;

            Object value = request.getSession().getAttribute(sessionPrefix + itemFormId);
            formData.put(itemFormId, value == null ? "" : ResponseUtils.filter(value.toString()));
        }

        return updateFormValues(formData, formHtml);
    }

    /**
     * Replaces placeholders using prepared values without reading the submission session.
     * HTML entities are normalized before escaping to avoid double-escaping filtered values.
     *
     * @param formData values keyed by logical field IDs, containing HTML-escaped text,
     *                           sanitized WYSIWYG HTML, saved filenames and empty answers;
     *                           markup in these values is escaped for placeholder replacement
     * @param formHtml markup containing {@code !fieldId!} placeholders
     * @return updated markup, or {@code null} when {@code formHtml} is {@code null}
     */
    public static final StringBuilder updateFormValues(Map<String, String> formData, StringBuilder formHtml) {
        if (formHtml == null) return null;

        for (Map.Entry<String, String> field : formData.entrySet()) {
            String replaceValue = field.getValue();
            if (replaceValue == null) replaceValue = "";

            Tools.replace(formHtml, "!" + field.getKey() + "!", ResponseUtils.filter(StringEscapeUtils.unescapeHtml4(replaceValue)));
        }

        return formHtml;
    }
}
