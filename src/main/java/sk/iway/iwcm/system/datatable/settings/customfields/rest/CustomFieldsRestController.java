package sk.iway.iwcm.system.datatable.settings.customfields.rest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.template_groups.TemplateGroupsService;
import sk.iway.iwcm.system.datatable.json.LabelValue;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsEntity;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsRepository;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.multidomain.DomainIdScopeResolver;

@RestController
@RequestMapping("/admin/rest/custom-fields/")
@PreAuthorize("@WebjetSecurityService.hasPermission('dataTablesConfig')")
@Datatable
public class CustomFieldsRestController extends DatatableRestControllerV2<CustomFieldsEntity, Long> {

    private static final List<String> RESTRICTION_FIELDS = List.of("entityId", "bonusClassName", "bonusEntityId", "templatesGroupId", "installName");
    private static final Set<String> KEEP_WHEN_BLANK = Set.of("className", "alphabet", "type", "optionsSource");

    public final CustomFieldsRepository customFieldsRepository;
    public final CustomFieldsService customFieldsService;

    private final TemplateGroupsService templateGroupsService;

    @Autowired
    public CustomFieldsRestController(CustomFieldsRepository customFieldsRepository, CustomFieldsService customFieldsService, TemplateGroupsService templateGroupsService) {
        super(customFieldsRepository, CustomFieldsEntity.class);
        this.customFieldsRepository = customFieldsRepository;
        this.customFieldsService = customFieldsService;
        this.templateGroupsService = templateGroupsService;
    }

    /** The inherited edit method validates the required fields after omitted values are filled in. */
    private interface PartialEdit {}

    @Override
    public ResponseEntity<CustomFieldsEntity> edit(@PathVariable("id") long id, @Validated(PartialEdit.class) @RequestBody CustomFieldsEntity entity) {
        if (Tools.isEmpty(entity.getClassName()) || Tools.isEmpty(entity.getAlphabet())) {
            customFieldsRepository.findFirstByIdAndDomainId(id, getDomainId()).ifPresent(stored -> {
                if (Tools.isEmpty(entity.getClassName())) entity.setClassName(stored.getClassName());
                if (Tools.isEmpty(entity.getAlphabet())) entity.setAlphabet(stored.getAlphabet());
            });
        }
        return super.edit(id, entity);
    }

    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, CustomFieldsEntity> target, Identity user, Errors errors, Long id, CustomFieldsEntity entity) {
        if (errors.hasErrors() || (!target.isInsert() && !target.isUpdate())) return;

        if (target.isUpdate() && !isImporting()) {
            entity = mergeForValidation(id, entity);
        }
        if (!customFieldsService.validateSpecificClass(entity, target.getAction(), errors, id, getProp())) return;

        // Import row IDs may be spreadsheet positions. Validate restrictions after merging.
        if (isImporting()) return;

        entity.normalizeRestrictions();
        String dependencyError = CustomFieldsService.getDependencyError(entity);
        if (dependencyError != null) {
            String message = getProp().getText(dependencyError);
            errors.rejectValue("errorField.templatesGroupId", null, message); //NOSONAR
            if (entity.getBonusEntityId() > 0) errors.rejectValue("errorField.bonusEntityId", null, message); //NOSONAR
            return;
        }

        if (hasDuplicate(entity, target.isUpdate() ? id : -1L)) {
            String message = getProp().getText("settings.custom-fields.duplicity-err");
            errors.rejectValue("errorField.className", null, message); //NOSONAR
            errors.rejectValue("errorField.alphabet", null, message); //NOSONAR
            errors.rejectValue("errorField.entityId", null, message); //NOSONAR
        }
    }

    /** Applies the normal edit rules to a copy, keeping both the stored row and the partial request intact. */
    private CustomFieldsEntity mergeForValidation(Long id, CustomFieldsEntity submitted) {
        CustomFieldsEntity merged = new CustomFieldsEntity();
        customFieldsRepository.findFirstByIdAndDomainId(id, getDomainId())
            .ifPresent(stored -> BeanUtils.copyProperties(stored, merged));
        super.copyEntityIntoOriginal(submitted, merged);
        return merged;
    }

    @GetMapping("/autocomplete-class")
    public List<String> getAutocompleteClass(@RequestParam String term) {
        return customFieldsService.getClassOptions(term);
    }

    @Override
    public void getOptions(DatatablePageImpl<CustomFieldsEntity> page) {
        List<String> options = new ArrayList<>();
        options.add(""); //empty option
        //generate options from A-Z
        for(char c = 'A'; c <= 'Z'; c++) {
            options.add(String.valueOf(c));
        }

        List<LabelValue> templateGroups = new ArrayList<>();
        templateGroups.add(new LabelValue("", "0"));
        templateGroupsService.getTemplateGroups(getUser()).forEach(group ->
            templateGroups.add(new LabelValue(group.getName(), String.valueOf(group.getTemplatesGroupId()))));
        page.addOptions("templatesGroupId", templateGroups, "label", "value", false);
        page.addOptions("alphabet", options, null, null, false);
        page.addOptions("type", CustomFieldsService.getFieldsTypes(getProp()), "label", "value", false);
        page.addOptions("specificFieldsVisibility", CustomFieldsService.getSpecificFieldVisibility(), "label", "value", false);
    }

    @Override
    public CustomFieldsEntity processFromEntity(CustomFieldsEntity entity, ProcessItemAction action) {
        if (entity == null) return null;
        customFieldsService.synchronizeSpecificClassFields(entity);

        // For GETONE keep type="enumeration" so that fromEntity can detect the source and set optionsSource accordingly.
        // For all other actions (save, list) normalize to "select" before persisting.
        if("enumeration".equals(entity.getType()) && ProcessItemAction.GETONE.equals(action) == false) {
            entity.setType("select");
        }

        entity.clearEmptyIdsForEditor();

        if(ProcessItemAction.GETONE.equals(action)) {
            entity = CustomFieldsService.fromEntity(entity);
        }
        if (entity.getOptionsSource() == null) entity.setOptionsSource("static");

        return entity;
    }

    @Override
    protected List<String> getNonEditableProperties(CustomFieldsEntity entity) {
        List<String> ignored = super.getNonEditableProperties(entity);
        ignored.add("domainId");
        if (!entity.isTextMaxLengthSubmitted()) ignored.add("textMaxLength");
        if (!entity.isTextWarningLengthSubmitted()) ignored.add("textWarningLength");
        // The folder picker submits a placeholder with ID -1 when it is empty.
        if (entity.getDocInGroup() != null && entity.getDocInGroup().getGroupId() < 1) ignored.add("docInGroup");
        boolean importing = isImporting();
        Set<String> importedColumns = importing ? getImportedColumns() : null;
        BeanWrapperImpl submitted = new BeanWrapperImpl(entity);
        for (var property : submitted.getPropertyDescriptors()) {
            if (property.getWriteMethod() == null) continue;
            String name = property.getName();
            Object value = submitted.getPropertyValue(name);
            boolean keepBlank = KEEP_WHEN_BLANK.contains(name) || (importing && RESTRICTION_FIELDS.contains(name));
            if ((keepBlank && value instanceof String text && text.isBlank())
                    || (importedColumns != null && !importedColumns.contains(name))) {
                ignored.add(name);
            }
        }
        if (importing && importedColumns == null) ignored.addAll(RESTRICTION_FIELDS);
        return ignored;
    }

    /** Preserves omitted import restrictions and validates the merged configuration. */
    @Override
    protected void copyEntityIntoOriginal(CustomFieldsEntity entity, CustomFieldsEntity original) {
        if (original == null) throwError("datatables.error.recordIsNotEditable");
        super.copyEntityIntoOriginal(entity, original);
        validateRestrictions(original, original.getId());
    }

    @Override
    public CustomFieldsEntity insertItem(CustomFieldsEntity entity) {
        entity.setDomainId(getDomainId());
        validateRestrictions(entity, -1L);
        return super.insertItem(entity);
    }

    /** Validates complete restrictions after an update merge or before insertion. */
    private void validateRestrictions(CustomFieldsEntity entity, Long excludedId) {
        entity.normalizeRestrictions();
        String dependencyError = CustomFieldsService.getDependencyError(entity);
        if (dependencyError != null) throwError(dependencyError);
        if (Tools.isEmpty(entity.getInstallName())) return;

        if (DomainIdScopeResolver.isCommon(entity.getClassName())) {
            int commonDomainId = DomainIdScopeResolver.getCommonDomainId();
            if (!Objects.equals(entity.getDomainId(), commonDomainId) || getDomainId() != commonDomainId) {
                throwError("settings.custom-fields.installName.commonDomain", String.valueOf(commonDomainId));
            }
        }
        // Imports and direct saves can encounter mixed-case names written by an earlier build.
        if (hasDuplicate(entity, excludedId)) throwError("settings.custom-fields.duplicity-err");
    }

    private boolean hasDuplicate(CustomFieldsEntity entity, Long excludedId) {
        List<String> names = customFieldsRepository.findOtherInstallNames(entity.getClassName(), entity.getAlphabet(), entity.getEntityId(),
            Tools.isEmpty(entity.getBonusClassName()) ? null : entity.getBonusClassName(), entity.getBonusEntityId(), entity.getTemplatesGroupId(),
            getDomainId(), excludedId);
        return names.stream().anyMatch(name -> CustomFieldsEntity.normalizeInstallName(name).equals(entity.getInstallName()));
    }

    @Override
    public CustomFieldsEntity processToEntity(CustomFieldsEntity entity, ProcessItemAction action) {
        customFieldsService.synchronizeSpecificClassFields(entity);
        entity = CustomFieldsService.toEntity(entity);
        return entity;
    }

}
