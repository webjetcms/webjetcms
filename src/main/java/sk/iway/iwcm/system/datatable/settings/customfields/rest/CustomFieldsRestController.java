package sk.iway.iwcm.system.datatable.settings.customfields.rest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.template_groups.TemplateGroupsService;
import sk.iway.iwcm.system.datatable.json.LabelValue;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsEntity;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsRepository;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.ProcessItemAction;

@RestController
@RequestMapping("/admin/rest/custom-fields/")
@PreAuthorize("@WebjetSecurityService.hasPermission('dataTablesConfig')")
@Datatable
public class CustomFieldsRestController extends DatatableRestControllerV2<CustomFieldsEntity, Long> {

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

    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, CustomFieldsEntity> target, Identity user, Errors errors, Long id, CustomFieldsEntity entity) {
        entity.normalizeRestrictions();
        super.validateEditor(request, target, user, errors, id, entity);

        if(errors.hasErrors()) return;

        if("create".equals(target.getAction()) || "edit".equals(target.getAction())) {
            if (customFieldsService.validateSpecificClass(entity, target.getAction(), errors, id, getProp()) == false) return;

            // Validate imported dependencies after merging; the database constraint checks duplicates.
            if (isImporting()) return;

            String dependencyError = CustomFieldsService.getDependencyError(entity);
            if (dependencyError != null) {
                errors.rejectValue("errorField.templatesGroupId", null, getProp().getText(dependencyError)); //NOSONAR
                if (entity.getBonusEntityId() > 0) {
                    errors.rejectValue("errorField.bonusEntityId", null, getProp().getText(dependencyError)); //NOSONAR
                }
                return;
            }

            Long existingId = customFieldsRepository.findDuplicate(entity.getClassName(), entity.getAlphabet(), entity.getEntityId(),
                Tools.isEmpty(entity.getBonusClassName()) ? null : entity.getBonusClassName(), entity.getBonusEntityId(), entity.getTemplatesGroupId(),
                Tools.isEmpty(entity.getInstallName()) ? null : entity.getInstallName(), CloudToolsForCore.getDomainId()).orElse(-1L);

            boolean isDuplicate = false;
            if("create".equals(target.getAction()) && existingId > 0) isDuplicate = true;
            if("edit".equals(target.getAction()) && existingId > 0 && existingId.equals(id) == false) isDuplicate = true;

            if(isDuplicate) {
                String errorMessage = getProp().getText("settings.custom-fields.duplicity-err");
                // Reject the complete combination of entity and dependency restrictions.
                errors.rejectValue("errorField.className", null, errorMessage); //NOSONAR
                errors.rejectValue("errorField.alphabet", null, errorMessage); //NOSONAR
                errors.rejectValue("errorField.entityId", null, errorMessage); //NOSONAR
            }
        }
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

        if (entity.getEntityId() != null && entity.getEntityId() < 1) {
            entity.setEntityId(null);
        }
        if (entity.getBonusEntityId() != null && entity.getBonusEntityId() < 1) {
            entity.setBonusEntityId(null);
        }

        if(ProcessItemAction.GETONE.equals(action)) {
            entity = CustomFieldsService.fromEntity(entity);
        }

        return entity;
    }

    /** Preserves omitted import restrictions and validates the merged configuration. */
    @Override
    protected void copyEntityIntoOriginal(CustomFieldsEntity entity, CustomFieldsEntity original) {
        if (isImporting()) {
            Set<String> columns = getImportedColumns();
            // Normalization supplies defaults even for columns absent from the spreadsheet.
            if (columns == null || columns.contains("entityId") == false) entity.setEntityId(original.getEntityId());
            if (columns == null || columns.contains("bonusClassName") == false) entity.setBonusClassName(original.getBonusClassName());
            if (columns == null || columns.contains("bonusEntityId") == false) entity.setBonusEntityId(original.getBonusEntityId());
            if (columns == null || columns.contains("templatesGroupId") == false) entity.setTemplatesGroupId(original.getTemplatesGroupId());
            if (columns == null || columns.contains("installName") == false) entity.setInstallName(original.getInstallName());
        }
        super.copyEntityIntoOriginal(entity, original);
        validateRestrictions(original);
    }

    @Override
    public CustomFieldsEntity insertItem(CustomFieldsEntity entity) {
        validateRestrictions(entity);
        return super.insertItem(entity);
    }

    @Override
    public void beforeSave(CustomFieldsEntity entity) {
        entity.normalizeRestrictions();
    }

    /** Validates complete restrictions after an update merge or before insertion. */
    private void validateRestrictions(CustomFieldsEntity entity) {
        entity.normalizeRestrictions();
        String dependencyError = CustomFieldsService.getDependencyError(entity);
        if (dependencyError != null) throwError(dependencyError);
    }

    @Override
    public CustomFieldsEntity processToEntity(CustomFieldsEntity entity, ProcessItemAction action) {
        customFieldsService.synchronizeSpecificClassFields(entity);
        entity = CustomFieldsService.toEntity(entity);
        return entity;
    }

}
