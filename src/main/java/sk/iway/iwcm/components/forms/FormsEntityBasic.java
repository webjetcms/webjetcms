package sk.iway.iwcm.components.forms;

import java.util.Date;
import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.components.users.userdetail.UserDetailsEntity;
import sk.iway.iwcm.components.users.userdetail.UserDetailsService;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditor;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditorAttr;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnNested;
import sk.iway.iwcm.system.datatable.annotations.DataTableTab;
import sk.iway.iwcm.system.datatable.annotations.DataTableTabs;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter;

@MappedSuperclass
@Setter
@Getter
@DataTableTabs(tabs = {
    @DataTableTab(id = "basic", title = "datatable.tab.basic", selected = true),
    @DataTableTab(id = "content", title = "components.form_items.navbar_title.js"),
    @DataTableTab(id = "personalInfo", title = "components.form.personal_info.js"),
    @DataTableTab(id = "contactTab", title = "components.form.contact.js"),
    @DataTableTab(id = "freeItems", title = "editor.tab.fields")
})
public class FormsEntityBasic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY, generator = "S_forms")
    @DataTableColumn(inputType = DataTableColumnType.ID, tab = "basic")
    private Long id;

    @Transient
    @DataTableColumn(
        inputType = DataTableColumnType.TEXT,
        title = "formslist.tools",
        tab = "basic",
        renderFormatLinkTemplate = "javascript:openFormHtml('{{id}}');",
        renderFormatPrefix = "<i class=\"ti ti-eye\"></i>",
        renderFormatAriaLabel = "button.show",
        orderable = false,
        hiddenEditor = true
    )
    private String preview;

    @Column(name = "form_name")
    @NotBlank
    @DataTableColumn(
        inputType = DataTableColumnType.OPEN_EDITOR,
        title = "formslist.nazov_formularu", tab = "basic",
        export = false,
        editor = {
            @DataTableColumnEditor(
                attr = { @DataTableColumnEditorAttr(key = "disabled", value = "disabled") }
            )
        }
    )
    private String formName;

    @Column(name = "form_type")
    @DataTableColumn(inputType = DataTableColumnType.SELECT,
        title = "components.form.form_type.title", tab = "basic", sortAfter = "formName"
    )
    private String formType;

    @Column(name = "duration")
    private Long duration;

    @Column(name = "referer")
    @Size(max = 255)
    private String referer;

    @Column(name = "language")
    @Size(max = 3)
    private String language;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.NUMBER, title="formslist.pocet_zaznamov", tab = "basic",
        editor = {
            @DataTableColumnEditor(
                attr = { @DataTableColumnEditorAttr(key = "disabled", value = "disabled") }
            )
        }
    )
    private transient Integer count;

    @Lob
    @jakarta.persistence.Convert(converter = FormDataAttributeConverter.class)
    private String data;

    @Column(name = "create_date")
    //deprecated, not need anymore @Temporal(TemporalType.TIMESTAMP)
    @DataTableColumn(inputType = DataTableColumnType.DATETIME, title="formslist.createDate", tab = "basic",
        editor = {
            @DataTableColumnEditor(
                attr = { @DataTableColumnEditorAttr(key = "disabled", value = "disabled") }
            )
        }
    )
    private Date createDate;

    @Column(name = "last_export_date")
    //deprecated, not need anymore @Temporal(TemporalType.TIMESTAMP)
    @DataTableColumn(inputType = DataTableColumnType.DATETIME, title="formlist.export.lastExportDate", tab = "basic",
        editor = {
            @DataTableColumnEditor(
                attr = { @DataTableColumnEditorAttr(key = "disabled", value = "disabled") }
            )
        }
    )
    private Date lastExportDate;

    @Lob
    @DataTableColumn(inputType = DataTableColumnType.QUILL, title="formslist.note", tab = "basic")
    @jakarta.persistence.Convert(converter = AllowSafeHtmlAttributeConverter.class)
    private String note;

    @Lob
    @DataTableColumn(
        inputType = DataTableColumnType.TEXTAREA, tab = "basic",
        title="formslist.attachments", className = "cell-not-editable"
    )
    private String files;

    @Lob
    private String html;

    // Numeric value of the same column (user_id)
    @Column(name = "user_id")
    private Long userId;

    // Relation to users table; load lazily, only readable
    @Transient
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @DataTableColumnNested(sortPrefix = "userDetails.")
    private UserDetailsEntity userDetails;

    @Column(name = "doc_id")
    private int docId;

    @Column(name = "domain_id")
    private int domainId;

    @Column(name = "double_optin_confirmation_date")
    //deprecated, not need anymore @Temporal(TemporalType.TIMESTAMP)
    private Date doubleOptinConfirmationDate;

    @Column(name = "double_optin_hash")
    private String doubleOptinHash;

    @Transient
    private Map<String, String> columnNamesAndValues;

    public UserDetailsEntity getUserDetails() {
        return UserDetailsService.getUserDetailsCached(userId);
    }
}
