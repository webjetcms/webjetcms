package sk.iway.iwcm.components.multistep_form.rest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.EditorToolsForCore;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.forms.FormsService;
import sk.iway.iwcm.components.forms.FormsServiceImpl;
import sk.iway.iwcm.components.forms.RegExpRepository;
import sk.iway.iwcm.components.multistep_form.jpa.ConditionType;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsConditionsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsRepository;
import sk.iway.iwcm.components.multistep_form.support.FormItemUsage;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.stat.ChartType;
import sk.iway.iwcm.stat.rest.StatService;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepsRepository;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.NotifyBean.NotifyType;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.datatable.RowReorderDto;
import sk.iway.iwcm.system.datatable.json.LabelValue;
import sk.iway.iwcm.utils.Pair;

/**
 * Manages multistep form items through the administration DataTable.
 *
 * <p>The controller scopes records to a form, step, and domain, prepares editor
 * options and previews, validates field dependencies, and keeps the generated form
 * pattern synchronized after changes.</p>
 */
@RestController
@RequestMapping("/admin/rest/form-items")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_form')")
@Datatable
public class FormItemsRestController extends DatatableRestControllerV2<FormItemEntity, Long> {

    private static final String MISSING_CHOICE_VALUE = "components.form_items.missing_choice_value";

    private final FormItemsRepository formItemsRepository;
    private final RegExpRepository regExpRepository;
    private final MultistepFormsService multistepFormsService;
    private final FormSettingsRepository formSettingsRepository;
    private final FormItemsConditionsRepository formItemsConditionsRepository;
    private final FormStepsRepository formStepsRepository;
    private final FormsServiceImpl formsService;

    @Autowired
    public FormItemsRestController(FormItemsRepository formItemsRepository, RegExpRepository regExpRepository, MultistepFormsService multistepFormsService, FormSettingsRepository formSettingsRepository, FormItemsConditionsRepository formItemsConditionsRepository, FormStepsRepository formStepsRepository, FormsServiceImpl formsService) {
        super(formItemsRepository);
        this.formItemsRepository = formItemsRepository;
        this.regExpRepository = regExpRepository;
        this.multistepFormsService = multistepFormsService;
        this.formSettingsRepository = formSettingsRepository;
        this.formItemsConditionsRepository = formItemsConditionsRepository;
        this.formStepsRepository = formStepsRepository;
        this.formsService = formsService;
    }

    @Override
    public Page<FormItemEntity> searchItem(Map<String, String> params, Pageable pageable, FormItemEntity search) {
        formsService.requireFormAccess(MultistepFormsService.getFormName(params), getUser());
        return super.searchItem(params, pageable, search);
    }

    /**
     * Loads form items and enriches the page with row styling and editor options.
     *
     * @param pageable  requested page and sorting information
     * @return page of form items prepared for the administration DataTable
     */
    @Override
    public Page<FormItemEntity> getAllItems(Pageable pageable) {
        DatatablePageImpl<FormItemEntity> page = new DatatablePageImpl<>(super.getAllItemsIncludeSpecSearch(new FormItemEntity(), pageable));

        //
        Long lastStep = null;
        boolean even = false;
        for(FormItemEntity item : page.getContent()) {
            if(lastStep == null) lastStep = item.getStepId();
            else if(!lastStep.equals(item.getStepId())) {
                lastStep = item.getStepId();
                even = !even;
            }

            if(even) item.setRowClass("even-step");
            else item.setRowClass("odd-step");

            if(MultistepFormsService.getRowViewItemTypes().contains(item.getFieldType())) {
                item.addRowClass("form-item-support");
            }
        }

        Pair<List<LabelValue>, List<LabelValue>> optionsPair = MultistepFormsService.getFieldTypes(getRequest());
        page.addOptions("fieldType", optionsPair.getFirst(), "label", "value", false);
        page.addOptions("inputType", optionsPair.getSecond(), "label", "value", false);

        page.addOptions("hiddenFieldsByType", MultistepFormsService.getFiledTypeVisibility(getRequest()), "label", "value", false);
        page.addOptions("stepId", multistepFormsService.getFormStepsOptions(MultistepFormsService.getFormName(getRequest()), getProp()), "label", "value", false);
        page.addOptions("regexValidationArr", MultistepFormsService.getRegExOptions(regExpRepository, getRequest()), "label", "value", false);
        page.addOptions("chartType", ChartType.getOptions(getProp()), "label", "value", false);
        page.addOptions("colorScheme", StatService.getColorSchemeOptions(), "label", "value", true);
        page.addOptions("hiddenTabsByType", MultistepFormsService.getFieldTabVisibility(getRequest()), "label", "value", false);

        processFromEntity(page, ProcessItemAction.GETALL);

        return page;
    }

    /**
     * Restricts table search to the requested form and, when supplied, its step.
     *
     * @param params  submitted search parameters
     * @param predicates  predicates to extend with form-specific constraints
     * @param root  form item query root
     * @param builder  criteria builder used to create predicates
     */
    @Override
    public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<FormItemEntity> root, CriteriaBuilder builder) {

        super.addSpecSearch(params, predicates, root, builder);
        predicates.add(builder.equal(root.get("formName"), MultistepFormsService.getFormName(params)));

        String stepId = params.get("stepId");
        if(Tools.isNotEmpty(stepId)) {
            predicates.add(builder.equal(root.get("stepId"), Tools.getLongValue(stepId, -1L)));
        }
    }

    /**
     * Applies the fixed step and item-priority ordering required by the form editor.
     *
     * @param params  request parameters from which any client-provided sort is removed
     * @param pageable  requested paging information
     * @return paging information ordered by step and item priority
     */
    @Override
    public Pageable addSpecSort(Map<String, String> params, Pageable pageable) {
         //remove default sort
        if(params.containsKey("sort"))
            params.remove("sort");

        Pageable pageableNew = PageRequest.of(
            pageable.getPageNumber(),
            pageable.getPageSize(),
            Sort.by(
                Sort.Order.asc("stepId"),
                Sort.Order.asc("sortPriority")
            )
        );

        return pageableNew;
    }

    /**
     * Validates form identity, row-view compatibility, choice values, and field condition dependencies.
     *
     * <p>Chart-statistics edits bypass these form-item checks because they only update
     * reporting options on an existing field.</p>
     *
     * @param request  current HTTP request
     * @param target  submitted DataTable request, including the editor action
     * @param user  authenticated user performing the operation
     * @param errors  validation result to which inherited checks may add errors
     * @param id  identifier of the edited item
     * @param entity  submitted form item
     */
    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, FormItemEntity> target, Identity user, Errors errors, Long id, FormItemEntity entity) {
        super.validateEditor(request, target, user, errors, id, entity);

        // Do not check
        if(MultistepFormsService.getChartStatInfo(request) != null) return;

        //
        if(Tools.isEmpty(entity.getFormName()))
            throw new IllegalStateException(getProp().getText("datatable.error.unknown") + " - formName is empty");
        if(entity.getStepId() == null)
            throw new IllegalStateException(getProp().getText("datatable.error.unknown") + " - stepId is null");
        if(entity.getStepId() < 1)
            throw new IllegalStateException(getProp().getText("datatable.error.unknown") + " - stepId < 1");

        //
        boolean isRowView = Tools.isTrue(formSettingsRepository.isRowView(entity.getFormName(), CloudToolsForCore.getDomainId()) );
        if(isRowView == false && MultistepFormsService.getRowViewItemTypes().contains(entity.getFieldType()))
            throw new IllegalStateException(getProp().getText("components.form_items.formIsNotRowView"));

        if (!target.isDelete() && MultistepFormsService.isMissingChoiceValue(entity, getProp())) {
            errors.rejectValue("errorField.value", null, getProp().getText(MISSING_CHOICE_VALUE));
            return;
        }

        if("edit".equals(target.getAction()) && Boolean.TRUE.equals(entity.getAllowSaveWhenCondition()) == false) {
            validateFieldConditionDependencies(entity, false);
        }
    }

    /**
     * Loads an item for editing or creates an editor model with context-specific defaults.
     *
     * <p>Chart-statistics requests resolve the field identified by the chart context;
     * an ID of {@code -1} creates a new item for the requested form and step.</p>
     *
     * @param id  item identifier, or {@code -1} when preparing a new item
     * @return form item prepared for the editor
     */
    @Override
    public FormItemEntity getOneItem(long id) {
        FormItemEntity entity;

        Pair<String, String> chartStatInfo = MultistepFormsService.getChartStatInfo(getRequest());
        if(chartStatInfo != null) {
            entity = formItemsRepository.findFirstByFormNameAndItemFormIdAndDomainIdOrderBySortPriorityAsc(chartStatInfo.getFirst(), chartStatInfo.getSecond(), CloudToolsForCore.getDomainId());
            return processFromEntity(entity, ProcessItemAction.GETONE);
        }

        if(id == -1) {
            entity = new FormItemEntity();
            entity.setFormName(MultistepFormsService.getFormName(getRequest()));
            entity.setShowStat(true);
            entity.setShowOtherCount(true);

            long stepId = Tools.getLongValue(getRequest().getParameter("stepId"), -1L);
            if(stepId != -1L) {
                entity.setStepId(stepId);
                entity.setSortPriority(formItemsRepository.getMaxSortPriority(entity.getFormName(), stepId, CloudToolsForCore.getDomainId()) + 10);
            }
        } else {
            entity = formItemsRepository.getReferenceById(id);
        }

        return processFromEntity(entity, ProcessItemAction.GETONE);
    }

    /**
     * Inserts a form item or updates only reporting options in chart-statistics mode.
     *
     * @param entity  submitted form item
     * @return persisted form item, or {@code null} when chart-statistics mode receives no entity
     */
    @Override
    public FormItemEntity insertItem(FormItemEntity entity) {
        Pair<String, String> chartStatInfo = MultistepFormsService.getChartStatInfo(getRequest());
        if(chartStatInfo != null) {
            FormItemEntity originalEntity = formItemsRepository.findFirstByFormNameAndItemFormIdAndDomainIdOrderBySortPriorityAsc(chartStatInfo.getFirst(), chartStatInfo.getSecond(), CloudToolsForCore.getDomainId());
            if(entity != null) {
                entity = processToEntity(entity, null);

                // copy only allowed params
                originalEntity.setShowStat( entity.getShowStat() );
                originalEntity.setChartType( entity.getChartType() );
                originalEntity.setTopCount( entity.getTopCount() );
                originalEntity.setShowOtherCount( entity.getShowOtherCount() );
                originalEntity.setShowUnanswered( entity.getShowUnanswered() );
                originalEntity.setCompareInsensitive( entity.getCompareInsensitive() );
                originalEntity.setColorScheme( entity.getColorScheme() );
                return formItemsRepository.save( originalEntity );
            }

            return entity;
        }

        return super.insertItem(entity);
    }

    /**
     * Normalizes a form item before persistence.
     *
     * <p>The hook removes unsupported values, enforces CAPTCHA requirements, serializes
     * regular-expression selections, assigns a valid item identifier, and prevents
     * duplicate sort priorities within a step.</p>
     *
     * @param entity  form item to normalize
     */
    @Override
    public void beforeSave(FormItemEntity entity) {
        //
        if(MultistepFormsService.getChartStatInfo(getRequest()) != null) return;

        MultistepFormsService.clearUnsupportedItemValues(entity, getRequest());
        // Direct add/edit requests bypass the DataTable editor validator.
        if (MultistepFormsService.isMissingChoiceValue(entity, getProp())) throwError(MISSING_CHOICE_VALUE);

        if("captcha".equalsIgnoreCase(entity.getFieldType()))
            entity.setRequired(true); //captcha is allways required

        StringBuilder sb = new StringBuilder("");
        for(Integer regexId : entity.getRegexValidationArr()) sb.append(regexId).append("+");
        entity.setRegexValidation(sb.isEmpty() == false ? sb.substring(0, sb.length() - 1) : "");

        //Prepare itemFormId - if insert OR always for radio (because you can change the field label)
        if(entity.getId() == null || entity.getId() < 1 || "radio".equals(entity.getFieldType())) {
            //Set itemFormId
            String itemFormId = multistepFormsService.getValidItemFormId(entity); // generate unique
            entity.setItemFormId(itemFormId);
        }

        // sort_priority bugfix - when new item have same sort_priority as existing one, get max sort_priority for step and add 10
        int samePriorityCount = formItemsRepository.countByFormNameAndStepIdAndSortPriorityAndIdNot(entity.getFormName(), entity.getStepId(), entity.getSortPriority(), entity.getId() != null ? entity.getId().intValue() : -1);
        if(samePriorityCount > 0) {
            int maxSortPriority = formItemsRepository.findAll((root, query, builder) ->
                    builder.and(
                        builder.equal(root.get("formName"), entity.getFormName()),
                        builder.equal(root.get("stepId"), entity.getStepId())
                    ),
                    PageRequest.of(0, 1, Sort.by(Sort.Order.desc("sortPriority")))
                ).getContent().stream()
                .findFirst()
                .map(FormItemEntity::getSortPriority)
                .orElse(0);

            entity.setSortPriority(maxSortPriority + 10);
        }
    }

    /**
     * Verifies that an item belongs to an accessible form, valid step, and current domain.
     *
     * @param entity  submitted form item
     * @param id  persisted item identifier, or {@code null} or a non-positive value for a new item
     * @return {@code true} when the current user may access the item
     */
    @Override
    public boolean checkItemPerms(FormItemEntity entity, Long id) {
        if(entity == null || Tools.isEmpty(entity.getFormName()) || entity.getStepId() == null) return false;

        int domainId = CloudToolsForCore.getDomainId();
        if(entity.getDomainId() != null && entity.getDomainId().intValue() != domainId) return false;

        String formName = entity.getFormName();
        if(id != null && id.longValue() > 0) {
            FormItemEntity stored = formItemsRepository.findFirstByIdAndDomainId(id, domainId).orElse(null);
            if(stored == null || Objects.equals(stored.getFormName(), formName) == false) return false;
            formName = stored.getFormName();
        }

        boolean validStep = formStepsRepository.getValidStep(formName, entity.getStepId().longValue(), domainId).isPresent();
        return validStep && getUser() != null && formsService.isFormAccessible(formName, getUser());
    }

    /**
     * Clears cached validation fields and regenerates the form pattern after a standard item save.
     *
     * @param entity  submitted form item
     * @param saved  persisted form item
     */
    @Override
    public void afterSave(FormItemEntity entity, FormItemEntity saved) {
        //
        if(MultistepFormsService.getChartStatInfo(getRequest()) != null) return;

        MultistepFormsService.clearValidationFieldsCache(saved.getFormName(), saved.getDomainId());
        // After save ensure that form pattern is updated
        multistepFormsService.updateFormPattern(entity.getFormName());
    }

    /**
     * Prevents deletion of a field referenced by another field condition.
     *
     * @param entity  form item requested for deletion
     * @return result of the inherited pre-delete hook when no dependency blocks deletion
     */
    @Override
    public boolean beforeDelete(FormItemEntity entity) {
        //
        validateFieldConditionDependencies(entity, true);

        return super.beforeDelete(entity);
    }

    /**
     * Removes the deleted item's conditions, clears cached fields, and regenerates the form pattern.
     *
     * @param entity  deleted form item
     * @param id  identifier of the deleted item
     */
    @Override
    public void afterDelete(FormItemEntity entity, long id) {
        FormConditionsHandler.deleteItemConditions(List.of(id), CloudToolsForCore.getDomainId());
        MultistepFormsService.clearValidationFieldsCache(entity.getFormName(), CloudToolsForCore.getDomainId());
        // After save ensure that form pattern is updated
        multistepFormsService.updateFormPattern(entity.getFormName());
    }

    /**
     * Clears cached field ordering after a successful row reorder, which bypasses the save hooks.
     *
     * @param request request identifying the form and step
     * @param rowReorderDto requested item order
     * @return result of the data-table reorder operation
     */
    @Override
    @PostMapping(value = "/row-reorder", consumes = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Boolean> rowReorder(HttpServletRequest request, @RequestBody RowReorderDto rowReorderDto) {
        ResponseEntity<Boolean> response = super.rowReorder(request, rowReorderDto);
        if(response.getStatusCode().is2xxSuccessful() && response.getBody() == Boolean.TRUE) {
            MultistepFormsService.clearValidationFieldsCache(MultistepFormsService.getFormName(request), CloudToolsForCore.getDomainId());
        }
        return response;
    }

    /**
     * Renders an item preview using its configured or localized default label.
     *
     * @param stepItem  form item to enrich with generated preview markup
     */
    private void setItemPreview(FormItemEntity stepItem) {
        JSONObject item = new JSONObject(stepItem);
        String fieldType = item.getString("fieldType");

        item.put("labelOriginal", stepItem.getLabel());
        if (Tools.isEmpty(stepItem.getLabel())) {
            item.put("label", getProp().getText("components.formsimple.label." + fieldType));
        }

        // Cache missing settings as well, but only within this request and domain.
        String settingsKey = FormItemsRestController.class.getName() + ".settings." + CloudToolsForCore.getDomainId() + "." + stepItem.getFormName();
        Object cachedSettings = getRequest().getAttribute(settingsKey);
        FormSettingsEntity formSettings;
        if (cachedSettings instanceof Optional<?> cached) {
            formSettings = (FormSettingsEntity) cached.orElse(null);
        } else {
            formSettings = formSettingsRepository.findByFormNameAndDomainId(stepItem.getFormName(), CloudToolsForCore.getDomainId());
            getRequest().setAttribute(settingsKey, Optional.ofNullable(formSettings));
        }
        String itemHtml = FormsService.replaceFields(getProp().getText("components.formsimple.input." + fieldType), stepItem.getFormName(), formSettings, "", item, getProp().getText("components.formsimple.requiredLabelAdd"), false, false, new HashSet<>(), getProp(), getRequest());

        if(itemHtml.contains("!INCLUDE")) {
            itemHtml = EditorToolsForCore.renderIncludes(itemHtml, false, getRequest());
        }

        stepItem.setGeneratedItem(itemHtml);
    }

    /**
     * Prepares persisted values and transient editor fields for a DataTable response.
     *
     * @param entity  form item returned from persistence
     * @param action  operation for which the entity is being prepared
     * @return the enriched form item
     */
    @Override
    public FormItemEntity processFromEntity(FormItemEntity entity, ProcessItemAction action) {

        if(ProcessItemAction.GETALL.equals(action))
            setItemPreview(entity);

        String generatedTitle = "";
        if (Tools.isNotEmpty(entity.getLabel())) generatedTitle = entity.getLabel();
        else generatedTitle = getProp().getText("components.formsimple.label." + entity.getFieldType());

        generatedTitle = Tools.html2text(generatedTitle);
        entity.setGeneratedTitle(generatedTitle);

        if(ProcessItemAction.GETONE.equals(action)) {
            setFieldUsage(entity);
            entity.setRegexValidationArr( Tools.getTokensInteger(entity.getRegexValidation(), "+") );

            // IF colorScheme is set, useColorScheme is true and vice versa
            entity.setUseColorScheme( Tools.isNotEmpty( entity.getColorScheme() ) );

            if(Tools.isEmpty(entity.getChartType())) entity.setChartType( ChartType.BAR_HORIZONTAL.getKey() );
            if(Tools.isEmpty(entity.getColorScheme())) entity.setColorScheme( StatService.DEFAULT_COLORSET_NAME );
            if(entity.getTopCount() == null) entity.setTopCount(5);

            // if field type is iterable, value must be copied to valueAsOptions
            if(MultistepFormsService.isFieldtypeIterable(entity.getFieldType(), getRequest())) {
                if(Tools.isNotEmpty(entity.getValue())) {
                    if(entity.getValue().startsWith("enumeration-options")) {
                        entity.setValueAsEnumeration( entity.getValue() );
                        entity.setValueAsOptions("");
                        entity.setValue("");
                        entity.setUseValueAsEnumeration(Boolean.TRUE);
                    } else {
                        entity.setValueAsOptions( entity.getValue() );
                        entity.setValueAsEnumeration("");
                        entity.setValue("");
                        entity.setUseValueAsEnumeration(Boolean.FALSE);
                    }
                } else {
                    entity.setValueAsOptions("");
                    entity.setValueAsEnumeration("");
                    entity.setUseValueAsEnumeration(Boolean.FALSE);
                }
            }
        }

        return entity;
    }

    /** Populates reverse condition references only for a persisted field in the current domain. */
    private void setFieldUsage(FormItemEntity entity) {
        entity.setVisibilityUsage(List.of());
        entity.setRequirementUsage(List.of());

        if(entity.getId() == null || entity.getId() < 1 || Tools.isEmpty(entity.getFormName()) ||
            Tools.isEmpty(entity.getItemFormId()) ||
            Objects.equals(entity.getDomainId(), CloudToolsForCore.getDomainId()) == false ||
            MultistepFormsService.getChartStatInfo(getRequest()) != null) return;

        entity.setVisibilityUsage(getFieldUsage(entity, ConditionType.VISIBILITY));
        entity.setRequirementUsage(getFieldUsage(entity, ConditionType.REQUIREMENT));
    }

    /** Returns referenced fields in form order, with one entry per logical field identifier. */
    private List<FormItemUsage> getFieldUsage(FormItemEntity entity, ConditionType conditionType) {
        int domainId = CloudToolsForCore.getDomainId();
        List<Long> ids = formItemsConditionsRepository.getDependedItems(entity.getFormName(), entity.getItemFormId(), conditionType, domainId);
        if(ids.isEmpty()) return List.of();

        List<FormItemEntity> fields = formItemsRepository.findAllByFormNameAndIdInAndDomainId(entity.getFormName(), ids, domainId)
            .stream()
            .filter(field -> Objects.equals(field.getItemFormId(), entity.getItemFormId()) == false)
            .toList();
        if(fields.isEmpty()) return List.of();

        return multistepFormsService.prepareFieldUsage(fields, entity.getFormName(), getProp());
    }

    /**
     * Maps transient editor values to persistent fields and clears incompatible settings.
     *
     * @param entity  submitted form item
     * @param action  operation for which the entity is being prepared
     * @return normalized form item ready for persistence
     */
    @Override
    public FormItemEntity processToEntity(FormItemEntity entity, ProcessItemAction action) {
        // if field type is iterable, value is stored in valueAsOptions
        if(MultistepFormsService.isFieldtypeIterable(entity.getFieldType(), getRequest())) {
            if(Tools.isTrue(entity.getUseValueAsEnumeration())) {
                entity.setValue( entity.getValueAsEnumeration() );
                entity.setValueAsOptions("");
            } else {
                entity.setValue( FormsService.removeUnsupportedEmptyOption(entity.getValueAsOptions(), entity.getFieldType(), getProp()) );
                entity.setValueAsEnumeration("");
            }
        } else {
            entity.setValueAsOptions("");
            entity.setValueAsEnumeration("");
        }

        // When usage of colorScheme is not allowed, remove value
        if(Tools.isTrue(entity.getShowStat()) == false || Tools.isTrue(entity.getUseColorScheme()) == false)
            entity.setColorScheme("");

        MultistepFormsService.clearUnsupportedItemValues(entity, getRequest());
        if("captcha".equalsIgnoreCase(entity.getFieldType())) entity.setRequired(true);

        return entity;
    }

    /**
     * Verifies that every reordered item belongs to the requested form, step, and domain.
     *
     * @param request  current HTTP request containing the form and step scope
     * @param entities  complete batch of form items requested for reordering
     * @return {@code true} when the batch is within an accessible and valid step
     */
    @Override
    protected boolean checkRowReorderScope(HttpServletRequest request, List<FormItemEntity> entities) {
        String formName = MultistepFormsService.getFormName(request);
        int stepId = Tools.getIntValue(request.getParameter("stepId"), -1);
        if(Tools.isEmpty(formName) || stepId < 1 || entities == null || entities.isEmpty() || getUser() == null) return false;

        int domainId = CloudToolsForCore.getDomainId();
        for(FormItemEntity entity : entities) {
            if(entity == null || Objects.equals(formName, entity.getFormName()) == false ||
                entity.getStepId() == null || entity.getStepId().intValue() != stepId ||
                entity.getDomainId() == null || entity.getDomainId().intValue() != domainId) return false;
        }

        if(formStepsRepository.getValidStep(formName, Long.valueOf(stepId), domainId).isEmpty()) return false;
        return formsService.isFormAccessible(formName, getUser());
    }

    /**
     * Resolves default regular-expression validators from a field template's input classes.
     *
     * @param fieldType  form field type whose template is inspected
     * @return identifiers of matching regular-expression validators, or an empty list when none apply
     */
    @GetMapping("/default-regex")
    public List<Long> getDefaultRegex(@RequestParam("fieldType") String fieldType) {
        List<Long> regexIds = new ArrayList<>();
        if(Tools.isEmpty(fieldType)) return regexIds;

        String ITEM_KEY_INPUT_PREFIX = "components.formsimple.input.";
        String fieldHtml = getProp().getText(ITEM_KEY_INPUT_PREFIX + fieldType);
        if(Tools.isEmpty(fieldHtml)) return regexIds;

        Pattern classesPattern = Pattern.compile("<input\\s*class=\"([^\"]*)\"", Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);
		Matcher classesMatcher = classesPattern.matcher(fieldHtml);

        List<String> inputClasses = new ArrayList<>();
        while(classesMatcher.find()) {
            String classAttr = classesMatcher.group(1);
            classAttr = Tools.replace(classAttr, "${classes}", "");
            String[] classes = classAttr.split("\\s+");
            for(String cls : classes) {
                if(!inputClasses.contains(cls) && "form-control".equalsIgnoreCase(cls) == false)
                    inputClasses.add(cls);
            }
        }

        if(inputClasses.size() < 1) return regexIds;
        else return regExpRepository.findRegexIdsByTypeIn(inputClasses);
    }

    /**
     * Rejects a save or deletion when other field conditions depend on the item.
     *
     * <p>A notification listing the dependent fields is attached to the editor error.</p>
     *
     * @param entity  form item whose dependencies are checked
     * @param isDelete  whether to use the deletion-specific error message
     */
    private void validateFieldConditionDependencies(FormItemEntity entity, boolean isDelete) {
        List<Long> conditionsUsingField = formItemsConditionsRepository.getDependedItems(entity.getFormName(), entity.getItemFormId(), CloudToolsForCore.getDomainId());
        if(conditionsUsingField != null && conditionsUsingField.size() > 0) {
            List<FormItemEntity> items = formItemsRepository.findAllByFormNameAndIdInAndDomainId(entity.getFormName(), conditionsUsingField, CloudToolsForCore.getDomainId());
            if (items.isEmpty()) return;

            Prop prop = getProp();
            StringBuilder sb = new StringBuilder(prop.getText("components.form_items.bind_condition_notif.msg"));
            sb.append("<ul>");

            for(LabelValue item : multistepFormsService.prepareConditionFieldOptions(items, entity.getFormName(), prop))
                sb.append("<li>").append( item.getLabel() ).append("</li>");
            sb.append("</ul>");

            addNotify(new NotifyBean(prop.getText("components.form_items.bind_condition_notif.title"), sb.toString(), NotifyType.WARNING, 15000));

            if(isDelete == true) {
                throwError(prop.getText("components.form_items.bind_condition.delete_err"), true);
            } else {
                throwError(prop.getText("components.form_items.bind_condition.save_err"), true);
            }
        }
    }
}
