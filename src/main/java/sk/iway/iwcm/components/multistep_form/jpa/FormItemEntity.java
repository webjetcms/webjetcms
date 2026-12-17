package sk.iway.iwcm.components.multistep_form.jpa;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import sk.iway.iwcm.components.multistep_form.rest.MultistepFormsService;
import sk.iway.iwcm.components.multistep_form.support.FormItemUsage;
import sk.iway.iwcm.system.adminlog.EntityListenersType;
import sk.iway.iwcm.system.datatable.BaseEditorFields;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditor;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditorAttr;
import sk.iway.iwcm.system.datatable.annotations.DataTableTab;
import sk.iway.iwcm.system.datatable.annotations.DataTableTabs;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlWithBlankTargetConverter;

/**
 * Defines a field or layout item within a multistep form in a specific domain.
 * Stores rendering, validation, and statistics settings used by the form editor
 * and submission services. Radio options can share a logical field identifier.
 */
@Entity
@Table(name = "form_items")
@Getter
@Setter
@EntityListeners(sk.iway.iwcm.system.adminlog.AuditEntityListener.class)
@EntityListenersType(sk.iway.iwcm.Adminlog.TYPE_MULTISTEP_FORM)
@DataTableTabs(tabs = {
    @DataTableTab(id = "basic", title = "datatable.tab.basic", selected = true),
    @DataTableTab(id = "advanced", title = "datatable.tab.advanced"),
    @DataTableTab(id = MultistepFormsService.VISIBILITY_TAB, title = "components.form_items_condition.visibility_tab"),
    @DataTableTab(id = MultistepFormsService.REQUIREMENT_TAB, title = "components.form_items_condition.requirement_tab"),
    @DataTableTab(id = "relations", title = "components.form_items.relations.tab"),
    @DataTableTab(id = "stat", title = "components.form_items.stat_tab")
})
public class FormItemEntity extends BaseEditorFields {

    @Id
    @Column(name = "id")
    @GeneratedValue(strategy = GenerationType.IDENTITY, generator = "S_form_items")
    @DataTableColumn(inputType = DataTableColumnType.ID, hidden = true, tab = "basic")
    @Accessors(chain = false)
    private Long id;

    @Column(name = "step_id")
    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "components.form_items.step", hidden = true, tab = "advanced")
    private Long stepId;

    @Column(name = "sort_priority")
    @DataTableColumn(inputType = DataTableColumnType.ROW_REORDER, title = "", className = "icon-only", filter = false, tab = "advanced")
    private Integer sortPriority;

    @Column(name = "form_name")
    @NotBlank
    @DataTableColumn(inputType = DataTableColumnType.HIDDEN, tab = "basic")
    private String formName;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "components.formsimple.label-field", hiddenEditor = true)
    private transient String generatedTitle;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "components.form_items.item_preview", hidden = true, hiddenEditor = true, className = "allow-html")
    private transient String generatedItem;

    @Column(name = "item_form_id")
    @DataTableColumn(inputType = DataTableColumnType.DISABLED, title = "components.form_items.item_form_id", className = "ai-off", hidden = true, tab = "basic")
    private String itemFormId;

    @Column(name = "field_type")
    @NotBlank
    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "components.formsimple.fieldType", hidden = true, tab = "basic")
    private String fieldType;

    @DataTableColumn(inputType = DataTableColumnType.CHECKBOX, title = "components.formsimple.required", hidden = true, tab = "basic")
    private Boolean required;

    @Column(name = "trim_value")
    @DataTableColumn(inputType = DataTableColumnType.CHECKBOX, title = "components.form_items.trim_value", tab = "basic", hidden = true)
    private Boolean trimValue;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.MULTISELECT, title = "components.form_items.regex_validation", hidden = true, tab = "basic")
    private transient Integer[] regexValidationArr;

    @Column(name = "label")
    @DataTableColumn(inputType = DataTableColumnType.QUILL, title = "components.formsimple.label-field", className="quill-oneline quill-preserve-link-target", hidden = true)
    @jakarta.persistence.Convert(converter = AllowSafeHtmlWithBlankTargetConverter.class)
    private String label;

    @Lob
    @Column(name = "hint")
    @DataTableColumn(inputType = DataTableColumnType.QUILL, title = "components.form_items.hint", hidden = true, tab = "basic", sortAfter = "label")
    @jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)
    private String hint;

    @Column(name = "value")
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "components.formsimple.value", hidden = true, tab = "advanced")
    private String value;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title = "multistep_form.use_value_as_enumeration",  hidden = true, tab = "advanced")
    private Boolean useValueAsEnumeration;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.OPTIONS, title = "multistep_form.value_as_options",  hidden = true, tab = "advanced", className = "allowEmptyOption")
    private String valueAsOptions;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.ENUMERATION, title = "multistep_form.value_as_enumeration",  hidden = true, tab = "advanced")
    private String valueAsEnumeration;

    @Column(name = "placeholder")
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "components.formsimple.placeholder", hidden = true, tab = "advanced")
    private String placeholder;

    @Column(name = "tooltip")
    @DataTableColumn(inputType = DataTableColumnType.QUILL, title = "components.formsimple.tooltip", className="quill-oneline", hidden = true, tab = "advanced")
    @jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)
    private String tooltip;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title = "components.form_items.allowSaveWhenCondition", hidden = true, tab = "advanced")
    private Boolean allowSaveWhenCondition;

    @Column(name = "show_stat")
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title = "components.form_items.show_stat", tab = "stat", hidden = true)
    private Boolean showStat;

    @Column(name = "chart_type")
    @DataTableColumn(inputType = DataTableColumnType.RADIO, title = "components.form_items.chart_type", tab = "stat", hidden = true)
    private String chartType;

    @Column(name = "top_count")
    @DataTableColumn(inputType = DataTableColumnType.NUMBER, title = "components.form_items.top_count", tab = "stat", hidden = true)
    private Integer topCount;

    @Column(name = "show_other_count")
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title = "components.form_items.show_other_count", tab = "stat", hidden = true)
    private Boolean showOtherCount;

    @Column(name = "show_unanswered")
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title = "components.form_items.show_unanswered", tab = "stat", hidden = true)
    private Boolean showUnanswered;

    @Column(name = "compare_insensitive")
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title = "components.form_items.compare_insensitive", tab = "stat", hidden = true)
    private Boolean compareInsensitive;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title =  "components.form_items.useColorScheme", tab = "stat", className = "image-radio-horizontal image-radio-chart-colorset")
    private Boolean useColorScheme;

    @Column(name = "color_scheme")
    @DataTableColumn(inputType = DataTableColumnType.IMAGE_RADIO, title = "&nbsp;", tab = "stat", className = "image-radio-horizontal image-radio-chart-colorset")
    private String colorScheme;

    @Column(name = "regex_validation")
    private String regexValidation;

    @Column(name = "custom_error")
    @Size(max = 255)
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "components.form_items.custom_error", hidden = true, tab = "advanced")
    private String customError;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.DATATABLE, title="&nbsp;",
        tab = "visibilityConditions", className = "hide-on-create",
        editor = { @DataTableColumnEditor(
            attr = {
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-url", value = "/admin/rest/form-items-conditions?formName={formName}&itemId={id}&stepId={stepId}&conditionType=VISIBILITY"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-columns", value = "sk.iway.iwcm.components.multistep_form.jpa.FormItemsConditionEntity"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-serverSide", value = "true"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-hideButtons", value = "import,export,celledit"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-toggleStyle", value = "single"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-toggleSelector", value = "td")
            }
        )}
    )
    private List<FormItemsConditionEntity> visibilityConditions;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.DATATABLE, title="&nbsp;",
        tab = "requirementConditions", className = "hide-on-create",
        editor = { @DataTableColumnEditor(
            attr = {
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-url", value = "/admin/rest/form-items-conditions?formName={formName}&itemId={id}&stepId={stepId}&conditionType=REQUIREMENT"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-columns", value = "sk.iway.iwcm.components.multistep_form.jpa.FormItemsConditionEntity"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-serverSide", value = "true"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-hideButtons", value = "import,export,celledit"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-toggleStyle", value = "single"),
                @DataTableColumnEditorAttr(key = "data-dt-field-dt-toggleSelector", value = "td")
            }
        )}
    )
    private List<FormItemsConditionEntity> requirementConditions;

    @Transient
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private List<FormItemUsage> visibilityUsage = List.of();

    @Transient
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private List<FormItemUsage> requirementUsage = List.of();

    @Column(name = "error_count")
    private Integer errorCount;

    @Column(name = "domain_id")
    private Integer domainId;
}
