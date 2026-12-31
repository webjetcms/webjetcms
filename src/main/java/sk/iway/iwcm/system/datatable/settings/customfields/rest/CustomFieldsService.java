package sk.iway.iwcm.system.datatable.settings.customfields.rest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.validation.Errors;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsEntity;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsRepository;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsSearchDto;
import sk.iway.iwcm.components.enumerations.model.EnumerationDataBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeRepository;
import sk.iway.iwcm.components.enumerations.rest.EnumerationService;
import sk.iway.iwcm.system.datatable.settings.fields.rest.FieldsSettingsService;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.doc.TemplatesGroupDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.json.LabelValue;
import sk.iway.iwcm.system.multidomain.DomainIdScopeResolver;

/**
 * Resolves and validates custom field configurations, using shared class discovery for autocomplete.
 */
@Service
public class CustomFieldsService {

    private static final String FIELD_TYPE_KEY_PREFIX = "settings.custom-fields.type.";
    private static final List<String> FIELD_TYPES = List.of(
        "text", "textarea", "jsoneditor", "select", "multiselect", "radio", "checkbox", "boolean", "number", "date", "none",
        "autocomplete", "image", "link", "json_group", "json_doc", "dir", "docsIn", "uuid", "color"
    );

    public static final Map<String, String> BONUS_PARAMS = Map.of(
        "sk.iway.iwcm.doc.DocDetails", "tempId"
    );

    private final CustomFieldsRepository customFieldsRepository;
    private final EnumerationTypeRepository enumerationTypeRepository;
    private final FieldsSettingsService fieldsSettingsService;

    @Autowired
    public CustomFieldsService(CustomFieldsRepository customFieldsRepository, EnumerationTypeRepository enumerationTypeRepository, FieldsSettingsService fieldsSettingsService) {
        this.customFieldsRepository = customFieldsRepository;
        this.enumerationTypeRepository = enumerationTypeRepository;
        this.fieldsSettingsService = fieldsSettingsService;
    }

    /* PUBLIC STATIC METHODS */

    /**
     * Retrieves custom fields as a map indexed by their character alphabet key.
     *
     * <p>All populated restrictions must match. Matching configurations are ordered by installation,
     * entity ID, template group and bonus context, with bonus context taking highest priority.</p>
     *
     * @param main the search context containing className and entityId
     * @return map of custom fields indexed by their single-character alphabet key, or empty map if invalid params
     * @see #getCustomFields(CustomFieldsSearchDto)
     */
    @SuppressWarnings("null")
    public static Map<Character, CustomFieldsEntity> getCustomFieldsMap(CustomFieldsSearchDto main) {
        List<CustomFieldsEntity> customFields = getCustomFields(main);

        return customFields.stream()
            .collect(Collectors.toMap(
                CustomFieldsEntity::getCharacterAlphabet,
                customField -> customField
            ));
    }

    /**
     * Resolves the configured type using the same database precedence as field generation.
     * @param customField effective database configuration, or null for a translation-defined field
     * @param labelKey translation key of the field label
     * @param typeProp translations in the default language
     * @return configured field type
     */
    public static String getConfiguredFieldType(CustomFieldsEntity customField, String labelKey, Prop typeProp) {
        if (customField != null) return customField.getValue();
        return Tools.isEmpty(labelKey) ? "" : typeProp.getText(labelKey + ".type", false, true);
    }

    /**
     * Retrieves custom fields for the given search context.
     *
     * <p>Derives the page template context and applies all restrictions before resolving priority.</p>
     *
     * @param main the search context containing className and entityId
     * @return list of merged custom fields with priority handling, or empty list if invalid params
     * @see #getCustomFields(CustomFieldsSearchDto, CustomFieldsSearchDto)
     */
    public static List<CustomFieldsEntity> getCustomFields(CustomFieldsSearchDto main) {
        if(main == null || main.isValid() == false) {
            Logger.debug(CustomFieldsService.class, "Invalid custom fields search context for getCustomFields. Returning empty list.");
            return List.of();
        }

        return getCustomFields(main, tryGetBonus(main));
    }

    /**
     * Retrieves custom fields for the given main and bonus search contexts.
     *
     * <p>Each populated restriction must match. Priority increases with installation name, entity ID,
     * template group, bonus class and bonus ID, in that order. Additional restrictions break ties
     * within the same higher-priority context.</p>
     *
     * @param main primary search context with className and entityId
     * @param bonus optional secondary context for dependency class and ID restrictions
     * @return merged list of custom fields with priority-based deduplication, or empty list if invalid params
     */
    public static List<CustomFieldsEntity> getCustomFields(CustomFieldsSearchDto main, CustomFieldsSearchDto bonus) {

        if(main == null || main.isValid() == false) {
            Logger.debug(CustomFieldsService.class, "Invalid custom fields search context for getCustomFields. Returning empty list.");
            return List.of();
        }

        CustomFieldsRepository customFieldsRepository = Tools.getSpringBean("customFieldsRepository", CustomFieldsRepository.class);
        if(customFieldsRepository == null) {
            Logger.error(CustomFieldsService.class, "Could not get customFieldsRepository bean from spring context, skipping custom fields retrieval and returning empty list");
            return List.of();
        }

        int domainId = DomainIdScopeResolver.resolve(main.getClassName());

        String installName = CustomFieldsEntity.normalizeInstallName(Constants.getInstallName());
        Long templatesGroupId = null;
        if (bonus != null && TemplateDetails.class.getName().equals(bonus.getClassName())) {
            // Use one template for both the ID and group, even when the caller overrides the page template.
            Long templateId = bonus.getEntityId();
            TemplateDetails template = hasId(templateId) && templateId <= Integer.MAX_VALUE
                ? TemplatesDB.getInstance().getTemplate(templateId.intValue()) : null;
            if (template == null) bonus = null;
            else {
                templatesGroupId = template.getTemplatesGroupId();
                // A template can retain the ID of a deleted group.
                if (hasId(templatesGroupId) && TemplatesGroupDB.getInstance().getByIdCached(templatesGroupId) == null) {
                    templatesGroupId = null;
                }
            }
        }
        Map<Character, CustomFieldsEntity> effective = new LinkedHashMap<>();
        for (CustomFieldsEntity field : customFieldsRepository.findAllCandidates(main.getClassName(), main.getEntityId(), domainId)) {
            if (field.getCharacterAlphabet() == null || matchesRestrictions(field, main, bonus, templatesGroupId, installName) == false) continue;
            CustomFieldsEntity previous = effective.get(field.getCharacterAlphabet());
            if (previous == null || restrictionPriority(field) > restrictionPriority(previous)) {
                effective.put(field.getCharacterAlphabet(), field);
            }
        }
        return new ArrayList<>(effective.values());
    }

    /**
     * Converts custom field configuration into its canonical string representation.
     *
     * <p>Transforms entity properties into a structured value format based on field type:
     * <ul>
     * <li>text: "text" or "text-{maxLength}" or "text-{maxLength}, warningLength-{warningLength}"</li>
     * <li>select/multiselect: options string with optional leading | for non-required fields</li>
     * <li>enumeration: "enumeration{_option1_option2}" with optional _null suffix</li>
     * <li>docsIn: "docsIn_{groupId}" with optional _null suffix</li>
     * <li>autocomplete: "autocomplete:{options}"</li>
     * <li>json_group/json_doc: type name with optional _null suffix</li>
     * </ul>
     * </p>
     *
     * @param entity the custom field entity to convert
     * @return the same entity with updated value field, never null
     * @throws IllegalStateException if entity or its type is null/empty
     * @see #fromEntity(CustomFieldsEntity)
     */
    public static CustomFieldsEntity toEntity(CustomFieldsEntity entity) {

        if(entity == null || Tools.isEmpty(entity.getType())) throw new IllegalStateException("CustomFieldsEntity or its type must not be null/empty");

        String type = entity.getType();
        if ("none".equalsIgnoreCase(type)) entity.setRequired(Boolean.FALSE);
        if("enumeration".equals(type)) {
            type = "select";
            entity.setType(type);
            entity.setOptionsSource("enumeration");
        }

        StringBuilder value = new StringBuilder("");
        if("text".equals(type)) {
            value.append("text");
            if(entity.getTextMaxLength() != null) value.append("-").append(entity.getTextMaxLength());
            if(entity.getTextWarningLength() != null) value.append(", warningLength-").append(entity.getTextWarningLength());
        } else if("select".equals(type) || "radio".equals(type)) {
            if("enumeration".equals(entity.getOptionsSource())) {
                value.append(getEnumerationValue(entity));
            } else {
                if("select".equals(type) && Tools.isFalse(entity.getRequired())) value.append("|"); //user can select empty value
                value.append(Tools.isNotEmpty(entity.getSelectOptions()) ? entity.getSelectOptions() : "");
            }
        } else if("multiselect".equals(type) || "checkbox".equals(type)) {
            if("multiselect".equals(type)) value.append("multiple:");
            if("enumeration".equals(entity.getOptionsSource())) {
                value.append(getEnumerationValue(entity));
            } else {
                value.append(Tools.isNotEmpty(entity.getSelectOptions()) ? entity.getSelectOptions() : "");
            }
        } else if("json_group".equals(type) || "json_doc".equals(type)) {
            value.append(type);
            if(Tools.isFalse(entity.getRequired())) value.append("_null");
        } else if("docsIn".equals(type)) {
            value.append("docsIn_");
            if(entity.getDocInGroup() != null) value.append(entity.getDocInGroup().getGroupId());
            if(Tools.isFalse(entity.getRequired())) value.append("_null");
        } else if("autocomplete".equals(type)) {
            value.append("autocomplete:");
            value.append(Tools.isNotEmpty(entity.getAutocompleteOptions()) ? entity.getAutocompleteOptions() : "");
        } else {
            value.append(type);
        }

        entity.setValue( value.toString() );

        return entity;
    }

    /**
     * Parses the canonical string representation back into custom field properties.
     *
     * <p>Reverse operation of {@link #toEntity(CustomFieldsEntity)}. Extracts type-specific
     * properties from the value field:
     * <ul>
     * <li>text: parses maxLength and warningLength from value</li>
     * <li>select/multiselect: extracts selectOptions</li>
     * <li>enumeration: parses enumeration options from underscore-separated format</li>
     * <li>docsIn: resolves groupId to GroupDetails object</li>
     * <li>autocomplete: extracts autocompleteOptions</li>
     * </ul>
     * </p>
     *
     * @param entity the custom field entity with populated value field
     * @return the same entity with type-specific properties set, or original if type/value empty
     * @see #toEntity(CustomFieldsEntity)
     */
    public static CustomFieldsEntity fromEntity(CustomFieldsEntity entity) {
        if (entity == null || Tools.isEmpty(entity.getType())) return entity;

        String type = entity.getType();
        if("enumeration".equals(type)) {
            type = "select";
            entity.setType(type);
        }

        String value = entity.getValue();
        if(Tools.isEmpty(value)) return entity;

        if ("text".equals(type)) {
            // value format: "text" or "text-{maxLength}" or "text-{maxLength}, warningLength-{warningLength}" or "text, warningLength-{warningLength}"
            String remainder = value.startsWith("text-") ? value.substring(5) : value.startsWith("text") ? value.substring(4).trim() : value;
            if (remainder.contains(", warningLength-")) {
                int sepIdx = remainder.indexOf(", warningLength-");
                String maxPart = remainder.substring(0, sepIdx).trim();
                String warnPart = remainder.substring(sepIdx + 16).trim();
                if (Tools.isNotEmpty(maxPart)) entity.setTextMaxLength(Tools.getIntValue(maxPart, 0) > 0 ? Tools.getIntValue(maxPart, 0) : null);
                if (Tools.isNotEmpty(warnPart)) entity.setTextWarningLength(Tools.getIntValue(warnPart, 0) > 0 ? Tools.getIntValue(warnPart, 0) : null);
            } else if (Tools.isNotEmpty(remainder)) {
                entity.setTextMaxLength(Tools.getIntValue(remainder, 0) > 0 ? Tools.getIntValue(remainder, 0) : null);
            }
        } else if ("select".equals(type) || "radio".equals(type)) {
            if(isEnumerationValue(value)) {
                entity.setOptionsSource("enumeration");
                setEnumerationValue(entity, value);
            } else {
                entity.setOptionsSource("static");
                entity.setSelectOptions(value.startsWith("|") ? value.substring(1) : value);
            }
        } else if ("multiselect".equals(type) || "checkbox".equals(type)) {
            String remainder = value.startsWith("multiple:") ? value.substring(9) : value;
            if(isEnumerationValue(remainder)) {
                entity.setOptionsSource("enumeration");
                setEnumerationValue(entity, remainder);
            } else {
                entity.setOptionsSource("static");
                entity.setSelectOptions(remainder.startsWith("|") ? remainder.substring(1) : remainder);
            }
        } else if ("docsIn".equals(type)) {
            // value format: "docsIn_{groupId}" or "docsIn_{groupId}_null"
            String remainder = value.startsWith("docsIn_") ? value.substring(7) : value;
            if (remainder.endsWith("_null")) {
                remainder = remainder.substring(0, remainder.length() - 5);
            }
            long groupId = Tools.getLongValue(remainder, -1L);
            if (groupId > 0) {
                GroupDetails group = GroupsDB.getInstance().getGroup((int) groupId);
                if(group != null) entity.setDocInGroup(group);
            }
        } else if("autocomplete".equals(type)) {
            String remainder = value.startsWith("autocomplete:") ? value.substring(13) : value;
            entity.setAutocompleteOptions(remainder);
        }

        return entity;
    }

    /**
     * Returns all available custom field types with localized labels.
     *
     * <p>Provides the complete list of supported field types for use in UI dropdowns or
     * configuration interfaces. Labels are retrieved from the i18n property bundle using
     * the key pattern "settings.custom-fields.type.{fieldType}".</p>
     *
     * @param prop the property bundle for label localization
     * @return list of LabelValue pairs with localized type names and their identifiers
     * @see #getFieldTypeLabel(Prop, String)
     */
    public static List<LabelValue> getFieldsTypes(Prop prop) {
        List<LabelValue> fieldTypes = new ArrayList<>();
        for (String fieldType : FIELD_TYPES) {
            fieldTypes.add(new LabelValue(getFieldTypeLabel(prop, fieldType), fieldType));
        }
        return fieldTypes;
    }

    /**
     * Checks whether a custom field type can be persisted by this service.
     * @param type custom field type
     * @return true for a supported field type
     */
    public static boolean isSupportedFieldType(String type) {
        return FIELD_TYPES.contains(type) || "enumeration".equals(type);
    }

    /**
     * Retrieves the localized label for a custom field type.
     *
     * @param prop the property bundle for label localization
     * @param fieldKey the field type key (e.g., "text", "select", "enumeration")
     * @return the localized label, retrieved using key "settings.custom-fields.type.{fieldKey}"
     */
    public static String getFieldTypeLabel(Prop prop, String fieldKey) {
        return prop.getText(FIELD_TYPE_KEY_PREFIX + fieldKey, false, true);
    }

    /**
     * Returns the mapping of field types to their type-specific property names.
     *
     * <p>Specifies which properties should be visible in the UI editor for each field type.
     * Used to control which configuration options are shown when editing custom fields of
     * different types.</p>
     *
     * @return list of LabelValue pairs mapping field types to comma-separated property names
     */
    public static List<LabelValue> getSpecificFieldVisibility() {
        return List.of(
            new LabelValue("text", "textMaxLength,textWarningLength,warningText"),
            new LabelValue("select", "optionsSource"),
            new LabelValue("multiselect", "optionsSource"),
            new LabelValue("radio", "optionsSource"),
            new LabelValue("checkbox", "optionsSource"),
            new LabelValue("autocomplete", "autocompleteOptions"),
            new LabelValue("docsIn", "docInGroup")
        );
    }

    /**
     * Retrieves the alphabet characters of required custom fields for the given context.
     *
     * <p>Returns only fields marked as required, extracting the first character from
     * their alphabet identifier. Automatically derives bonus context when applicable.</p>
     *
     * @param main the search context containing className and entityId
     * @return list of single-character alphabet keys for required fields, or empty list if invalid params
     * @see #getRequiredFieldsAlphabets(CustomFieldsSearchDto, CustomFieldsSearchDto)
     */
    public static List<Character> getRequiredFieldsAlphabets(CustomFieldsSearchDto main) {
        if(main == null || main.isValid() == false) {
            Logger.debug(CustomFieldsService.class, "Invalid custom fields search context for getRequiredFieldsAlphabets. Returning empty list.");
            return List.of();
        }

        return getRequiredFieldsAlphabets(main, tryGetBonus(main));
    }

    /**
     * Retrieves the alphabet characters of required custom fields for the given contexts.
     *
     * <p>Filters custom fields from both main and bonus contexts to return only those marked as
     * required, extracting the first character from each field's alphabet identifier. Maintains
     * insertion order via LinkedHashSet.</p>
     *
     * @param main primary search context with className and entityId
     * @param bonus optional secondary context for bonus class fields
     * @return ordered list of single-character alphabet keys for required fields
     * @see #getCustomFields(CustomFieldsSearchDto, CustomFieldsSearchDto)
     */
    public static List<Character> getRequiredFieldsAlphabets(CustomFieldsSearchDto main, CustomFieldsSearchDto bonus) {
        // return only required fields
        Set<Character> requiredAlphabets = new LinkedHashSet<>();
        for(CustomFieldsEntity customField : getCustomFields(main, bonus)) {
            if (customField == null || Tools.isTrue(customField.getRequired()) == false || Tools.isEmpty(customField.getAlphabet())) continue;
            if ("none".equalsIgnoreCase(customField.getType())) continue;
            requiredAlphabets.add(customField.getAlphabet().charAt(0));
        }
        if (!requiredAlphabets.isEmpty() && EnumerationDataBean.class.getName().equals(main.getClassName())) {
            // A global or installation-specific rule cannot determine which strings the selected type exposes.
            EnumerationTypeBean parent = getEnumerationType(main);
            requiredAlphabets.removeIf(alphabet -> Tools.isEmpty(EnumerationService.getStringFieldName(parent, alphabet)));
        }
        return new ArrayList<>(requiredAlphabets);
    }

    /** Resolves the selected type for required-field and JSON validation. */
    static EnumerationTypeBean getEnumerationType(CustomFieldsSearchDto context) {
        Long typeId = context.getEntityId();
        if (!hasId(typeId) || typeId > Integer.MAX_VALUE) return null;
        EnumerationTypeRepository repository = Tools.getSpringBean("enumerationTypeRepository", EnumerationTypeRepository.class);
        if (repository == null) throw new IllegalStateException("Cannot resolve the enumeration custom-field context");
        return repository.getNonHiddenByEnumId(typeId.intValue(), false);
    }

    /* PRIVATE STATIC METHODS */

    private static String getEnumerationValue(CustomFieldsEntity entity) {
        String enumValue = entity.getEnumeration();
        if(Tools.isNotEmpty(enumValue)) {
            if(enumValue.startsWith("enumeration-options")) enumValue = enumValue.substring("enumeration-options".length());
            enumValue = Tools.replace(enumValue, "|", "_");
        } else {
            enumValue = "";
        }

        StringBuilder value = new StringBuilder("enumeration").append(enumValue);
        if(Tools.isFalse(entity.getRequired())) value.append("_null");
        return value.toString();
    }

    private static void setEnumerationValue(CustomFieldsEntity entity, String value) {
        String remainder = value.startsWith("enumeration") ? value.substring("enumeration".length()) : value;
        if(remainder.endsWith("_null")) {
            remainder = remainder.substring(0, remainder.length() - 5);
        }

        entity.setEnumeration("enumeration-options" + Tools.replace(remainder, "_", "|"));
    }

    private static boolean isEnumerationValue(String value) {
        return "enumeration".equals(value) || value.startsWith("enumeration_");
    }

    /**
     * Tries to derive a bonus lookup context from the main DTO.
     *
     * <p>Currently supports document details by reading {@code tempId}.</p>
     *
     * @param main main custom fields lookup context
     * @return derived bonus lookup context, or {@code null} when not applicable
     */
    private static CustomFieldsSearchDto tryGetBonus(CustomFieldsSearchDto main) {
        if ("sk.iway.iwcm.doc.DocDetails".equals(main.getClassName()) && main.getBonusParam() instanceof Number value) {
            return new CustomFieldsSearchDto(TemplateDetails.class.getName(), value.longValue());
        }
        return null;
    }

    private static boolean matchesRestrictions(CustomFieldsEntity field, CustomFieldsSearchDto main,
            CustomFieldsSearchDto bonus, Long templatesGroupId, String installName) {
        if (getDependencyError(field) != null) return false;
        if (hasId(field.getEntityId()) && Objects.equals(field.getEntityId(), main.getEntityId()) == false) return false;
        if (Tools.isNotEmpty(field.getBonusClassName())
                && (bonus == null || bonus.isValid() == false || field.getBonusClassName().equals(bonus.getClassName()) == false)) return false;
        if (hasId(field.getBonusEntityId())
                && (bonus == null || bonus.isValid() == false || Objects.equals(field.getBonusEntityId(), bonus.getEntityId()) == false)) return false;
        if (hasId(field.getTemplatesGroupId()) && Objects.equals(field.getTemplatesGroupId(), templatesGroupId) == false) return false;
        return Tools.isEmpty(field.getInstallName()) || CustomFieldsEntity.normalizeInstallName(field.getInstallName()).equals(installName);
    }

    /** Each higher-priority restriction outweighs every combination of lower-priority restrictions. */
    private static int restrictionPriority(CustomFieldsEntity field) {
        int priority = 0;
        if (Tools.isNotEmpty(field.getInstallName())) priority += 1;
        if (hasId(field.getEntityId())) priority += 2;
        if (hasId(field.getTemplatesGroupId())) priority += 4;
        if (Tools.isNotEmpty(field.getBonusClassName())) priority += 8;
        if (hasId(field.getBonusEntityId())) priority += 16;
        return priority;
    }

    private static boolean hasId(Long id) {
        return id != null && id > 0;
    }

    /** Returns the validation message key for an unsupported dependency combination, or null when valid. */
    static String getDependencyError(CustomFieldsEntity entity) {
        if (hasId(entity.getTemplatesGroupId()) == false) return null;
        if (TemplateDetails.class.getName().equals(entity.getBonusClassName()) == false) {
            return "settings.custom-fields.templatesGroupId.templateOnly";
        }
        if (hasId(entity.getBonusEntityId())) return "settings.custom-fields.templatesGroupId.exclusive";
        return null;
    }

    /* PUBLIC METHODS  */

    /**
     * Runs additional validation selected by the configured entity class name.
     * @param entity custom field configuration
     * @param action datatable editor action
     * @param errors validation errors
     * @param id custom field configuration ID
     * @param prop current translations
     * @return true when the class-specific validation passed or is not defined
     */
    public boolean validateSpecificClass(CustomFieldsEntity entity, String action, Errors errors, Long id, Prop prop) {
        if (entity == null) return true;

        if (EnumerationDataBean.class.getName().equals(entity.getClassName())) {
            return validateEnumerationStringField(entity, action, errors, id, prop);
        }

        return true;
    }

    /**
     * Applies class-specific derived values to a custom field configuration.
     * @param entity custom field configuration
     */
    public void synchronizeSpecificClassFields(CustomFieldsEntity entity) {
        if (entity == null) return;

        if (EnumerationDataBean.class.getName().equals(entity.getClassName())) {
            synchronizeEnumerationFieldLabel(entity);
        }
    }

    /**
     * Checks whether the alphabet value identifies a configurable enumeration string field.
     * @param alphabet custom field alphabet value
     * @return true for values A through L
     */
    public static boolean isEnumerationStringAlphabet(String alphabet) {
        return Tools.isNotEmpty(alphabet)
            && alphabet.length() == 1
            && alphabet.charAt(0) >= 'A'
            && alphabet.charAt(0) <= 'L';
    }

    /**
     * Returns eligible custom-field classes from the shared field-settings discovery cache.
     *
     * @param term substring to match, without wildcard expansion
     * @return case-insensitively sorted matching class names, or an empty list for blank input
     */
    public List<String> getClassOptions(String term) {
        return fieldsSettingsService.getCustomFieldClassOptions(term);
    }

    /* PRIVATE METHODS */

    private boolean validateEnumerationStringField(CustomFieldsEntity entity, String action, Errors errors, Long id, Prop prop) {
        String alphabet = entity.getAlphabet();
        if (isEnumerationStringAlphabet(alphabet) == false) {
            errors.rejectValue("errorField.alphabet", null, prop.getText("enum_type.string_field_type.invalid_error")); //NOSONAR
            return false;
        }

        if (entity.getEntityId() == null || entity.getEntityId() < 1) return true;
        EnumerationTypeBean enumerationType = enumerationTypeRepository.findById(entity.getEntityId()).orElse(null);
        if (enumerationType == null) {
            errors.rejectValue("errorField.entityId", null, prop.getText("enum_type.string_field_type.invalid_error")); //NOSONAR
            return false;
        }

        String fieldName = EnumerationService.getStringFieldName(enumerationType, alphabet.charAt(0));
        if (Tools.isNotEmpty(fieldName)) return true;

        CustomFieldsEntity stored = id != null && id > 0 ? customFieldsRepository.findById(id).orElse(null) : null;
        boolean editingExistingField = "edit".equals(action)
            && stored != null
            && EnumerationDataBean.class.getName().equals(stored.getClassName())
            && Objects.equals(entity.getEntityId(), stored.getEntityId())
            && Objects.equals(DomainIdScopeResolver.resolve(entity.getClassName()), stored.getDomainId())
            && Tools.isEmpty(stored.getBonusClassName())
            && (stored.getBonusEntityId() == null || stored.getBonusEntityId() == 0)
            && (stored.getTemplatesGroupId() == null || stored.getTemplatesGroupId() == 0)
            && Objects.equals(alphabet, stored.getAlphabet());
        if (editingExistingField) return true;

        errors.rejectValue("errorField.alphabet", null, prop.getText("enum_type.string_field_type.unnamed_error")); //NOSONAR
        return false;
    }

    private void synchronizeEnumerationFieldLabel(CustomFieldsEntity entity) {
        if (entity.getEntityId() == null || entity.getEntityId() < 1 || Tools.isEmpty(entity.getAlphabet())) return;

        char alphabet = entity.getAlphabet().charAt(0);
        if (alphabet < 'A' || alphabet > 'L') return;

        EnumerationTypeBean enumerationType = enumerationTypeRepository.findById(entity.getEntityId()).orElse(null);
        if (enumerationType != null) {
            entity.setLabel(EnumerationService.getStringFieldName(enumerationType, alphabet));
        }
    }

}
