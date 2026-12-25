package sk.iway.iwcm.system.datatable.settings.customfields.jpa;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.database.ActiveRecordRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditor;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditorAttr;
import sk.iway.iwcm.system.datatable.annotations.DataTableTab;
import sk.iway.iwcm.system.datatable.annotations.DataTableTabs;

@Entity
@Table(name = "dt_customfields")
@Getter
@Setter
@DataTableTabs(tabs = {
    @DataTableTab(id = "basic", title = "datatable.tab.basic", selected = true),
    @DataTableTab(id = "bonus", title = "settings.custom-fields.tabs.bonus")
})
public class CustomFieldsEntity extends ActiveRecordRepository {

    @Id
    @Column(name = "id")
    @GeneratedValue(strategy = GenerationType.IDENTITY, generator = "S_dt_customfields")
    @DataTableColumn(inputType = DataTableColumnType.ID)
    private Long id;

    @Column(name = "class_name")
    @DataTableColumn(inputType = DataTableColumnType.OPEN_EDITOR, title = "settings.custom-fields.class_name", tab = "basic", className = "ai-off",
        editor = {
			@DataTableColumnEditor(
				attr = {
					@DataTableColumnEditorAttr(key = "data-ac-url", value = "/admin/rest/custom-fields/autocomplete-class"),
					@DataTableColumnEditorAttr(key = "data-ac-min-length", value = "1"),
					@DataTableColumnEditorAttr(key = "data-ac-select", value = "true")
				}
			)
		}
    )
    @NotBlank
    private String className;

    @Column(name="alphabet")
    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "settings.custom-fields.alphabet", tab = "basic", className = "ai-off")
    @NotBlank
    private String alphabet;

    @Column(name = "entity_id")
    @DataTableColumn(inputType = DataTableColumnType.NUMBER, title = "settings.custom-fields.entity_id", tab = "basic", className = "ai-off")
    private Long entityId;

    @Column(name="type")
    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "settings.custom-fields.type", tab = "basic", className = "ai-off")
    private String type;

    @Column(name="label")
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "settings.custom-fields.label", tab = "basic")
    private String label;

    @Column(name="tooltip")
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "settings.custom-fields.tooltip", tab = "basic")
    private String tooltip;

    @Column(name="required")
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN_TEXT, title = "settings.custom-fields.required", tab = "basic")
    private Boolean required;

    @Column(name = "bonus_class_name")
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "settings.custom-fields.bonus_class_name", tab = "bonus", className = "ai-off",
        editor = {
			@DataTableColumnEditor(
				attr = {
					@DataTableColumnEditorAttr(key = "data-ac-url", value = "/admin/rest/custom-fields/autocomplete-class"),
					@DataTableColumnEditorAttr(key = "data-ac-min-length", value = "1"),
					@DataTableColumnEditorAttr(key = "data-ac-select", value = "false")
				}
			)
		}
    )
    private String bonusClassName;

    @Column(name = "bonus_entity_id")
    @DataTableColumn(inputType = DataTableColumnType.NUMBER, title = "settings.custom-fields.bonus_entity_id", tab = "bonus", className = "ai-off")
    private Long bonusEntityId;

    @Column(name = "templates_group_id")
    @DataTableColumn(inputType = DataTableColumnType.SELECT, title = "settings.custom-fields.templatesGroupId", tab = "bonus", className = "ai-off",
        editor = @DataTableColumnEditor(attr = @DataTableColumnEditorAttr(key = "data-dt-import-skip-empty", value = "true")))
    private Long templatesGroupId;

    @Column(name = "install_name", length = 128)
    @Size(max = 128)
    @DataTableColumn(inputType = DataTableColumnType.TEXT, title = "settings.custom-fields.installName", tab = "bonus", className = "ai-off",
        editor = @DataTableColumnEditor(attr = @DataTableColumnEditorAttr(key = "maxlength", value = "128")))
    private String installName;

    @Column(name="domain_id")
	private Integer domainId;

    @Lob
    @Column(name="value")
	private String value;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.NUMBER, title = "settings.custom-fields.textMaxLength", tab = "basic", hidden = true, className = "ai-off specific-field")
    private Integer textMaxLength;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.NUMBER, title = "settings.custom-fields.textWarningLength", tab = "basic", hidden = true, className = "ai-off specific-field")
    private Integer textWarningLength;

    // Jackson calls the setter for a cleared number but skips it for an omitted property.
    @JsonIgnore
    @Getter(AccessLevel.NONE)
    private final transient Set<String> submittedNumbers = new HashSet<>();

    // I need to store it somewhere, now, only text supports it but in future maybe other fields will also use custom warning text
    @Column(name="warning_text")
    @DataTableColumn(inputType = DataTableColumnType.TEXTAREA, title = "settings.custom-fields.warningText", tab = "basic", hidden = true, className = "ai-off specific-field")
    private String warningText;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.RADIO, title = "settings.custom-fields.optionsSource", tab = "basic", hidden = true, className = "ai-off specific-field",
        editor = {
            @DataTableColumnEditor(
                options = {
                    @DataTableColumnEditorAttr(key = "settings.custom-fields.optionsSource.static", value = "static"),
                    @DataTableColumnEditorAttr(key = "settings.custom-fields.optionsSource.enumeration", value = "enumeration")
                }
            )
        }
    )
    private String optionsSource;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.OPTIONS, title = "settings.custom-fields.selectOptions", tab = "basic", hidden = true, className = "specific-field")
    private String selectOptions;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.OPTIONS_SIMPLE, title = "settings.custom-fields.autocompleteOptions", tab = "basic", hidden = true, className = "specific-field")
    private String autocompleteOptions;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.JSON, title = "settings.custom-fields.docInGroup", tab = "basic", hidden = true, className = "dt-tree-group specific-field")
    private GroupDetails docInGroup;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.ENUMERATION, title = "settings.custom-fields.enumeration", tab = "basic", hidden = true, className = "specific-field")
    private String enumeration;

    public void setAlphabet(String alphabet) {
        this.alphabet = Tools.isEmpty(alphabet) ? "" : alphabet.toUpperCase(Locale.ROOT);
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
        submittedNumbers.add("entityId");
    }

    public void setBonusEntityId(Long bonusEntityId) {
        this.bonusEntityId = bonusEntityId;
        submittedNumbers.add("bonusEntityId");
    }

    public void setTextMaxLength(Integer textMaxLength) {
        this.textMaxLength = textMaxLength;
        submittedNumbers.add("textMaxLength");
    }

    public void setTextWarningLength(Integer textWarningLength) {
        this.textWarningLength = textWarningLength;
        submittedNumbers.add("textWarningLength");
    }

    public boolean wasNumberSubmitted(String name) {
        return submittedNumbers.contains(name);
    }

    public Character getCharacterAlphabet() {
        if(Tools.isEmpty(alphabet)) return null;
        return alphabet.charAt(0);
    }

    private static long restrictionId(Long id) {
        return id == null || id < 1 ? 0L : id;
    }

    public void setBonusClassName(String bonusClassName) {
        this.bonusClassName = StringUtils.trimToEmpty(bonusClassName);
    }

    public void setInstallName(String installName) {
        this.installName = normalizeInstallName(installName);
    }

    /** Uses one key for matching rules and for the database unique constraint. */
    public static String normalizeInstallName(String installName) {
        return StringUtils.trimToEmpty(installName).toLowerCase(Locale.ROOT);
    }

    /** Displays unrestricted numeric inputs as blank in the editor. */
    public void clearEmptyIdsForEditor() {
        if (entityId != null && entityId < 1) entityId = null;
        if (bonusEntityId != null && bonusEntityId < 1) bonusEntityId = null;
    }

    /** Applies restriction defaults to a complete row before validation and persistence. */
    @PrePersist
    @PreUpdate
    public void normalizeRestrictions() {
        entityId = restrictionId(entityId);
        bonusEntityId = restrictionId(bonusEntityId);
        templatesGroupId = restrictionId(templatesGroupId);
        setBonusClassName(bonusClassName);
        setInstallName(installName);
    }
}
