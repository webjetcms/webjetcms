package sk.iway.iwcm.components.seo.jpa;

import java.util.Date;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import sk.iway.iwcm.admin.layout.DocDetailsDto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.system.adminlog.EntityListenersType;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditor;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditorAttr;

@Entity
@Table(name = "seo_keywords")
@Cacheable(false) // The scheduler and permanent page deletion also update these rows directly via JDBC.
@Getter
@Setter
@EntityListeners(sk.iway.iwcm.system.adminlog.AuditEntityListener.class)
@EntityListenersType(sk.iway.iwcm.Adminlog.TYPE_SEO)
public class ManagementKeywordsEntity {

    @Id
    @Column(name = "seo_keyword_id")
    @GeneratedValue(strategy = GenerationType.IDENTITY, generator = "S_seo_keywords")
    @DataTableColumn(inputType = DataTableColumnType.ID)
    private Long id;

    @Column(name = "name")
    @NotBlank
    @DataTableColumn(
        inputType = DataTableColumnType.OPEN_EDITOR,
        title="components.seo.keywords.name"
    )
    @Size(max = 100)
    private String name;

    @Column(name = "domain_id")
    private Integer domainId;

    @Column(name = "doc_id")
    private Integer docId;

    @Transient
    @DataTableColumn(inputType = DataTableColumnType.JSON, title = "components.seo.keywords.page",
        className = "dt-tree-page-null", filter = true, orderable = false,
        editor = @DataTableColumnEditor(attr = @DataTableColumnEditorAttr(key = "data-dt-import-hidden", value = "true")))
    private KeywordPage webPage;

    /** The tree sends an object. Its Excel export contains just the display path. */
    public static class KeywordPage extends DocDetailsDto {
        public KeywordPage() {}

        public KeywordPage(String path) {
            setFullPath(path);
        }
    }

    @Transient
    @com.fasterxml.jackson.annotation.JsonIgnore
    private boolean pageSubmitted;

    public void setWebPage(KeywordPage page) {
        this.webPage = page;
        pageSubmitted = true;
    }

    // The measured host is independent of the owner, e.g. for competitor monitoring.
    @Column(name = "domain")
	@DataTableColumn(
        inputType = DataTableColumnType.TEXT,
		title="components.seo.keywords.domain",
        editor = {
			@DataTableColumnEditor(
				attr = {
					@DataTableColumnEditorAttr(key = "data-ac-url", value = "/admin/rest/seo/management-keywords/domain-autocomplete"),
					@DataTableColumnEditorAttr(key = "data-ac-min-length", value = "1"),
					@DataTableColumnEditorAttr(key = "data-ac-select", value = "true")
				}
			)
		}
    )
    @Size(max = 255)
	private String domain;

    @Column(name = "search_bot")
    @DataTableColumn(
        inputType = DataTableColumnType.TEXT,
        title="components.seo.keywords.searchBot",
        editor = {
			@DataTableColumnEditor(
                attr = {
					@DataTableColumnEditorAttr(key = "data-ac-url", value = "/admin/rest/seo/management-keywords/searchBot-autocomplete"),
					@DataTableColumnEditorAttr(key = "data-ac-min-length", value = "1"),
					@DataTableColumnEditorAttr(key = "data-ac-select", value = "true")
				}
			)
		}
    )
    @NotBlank
    @Size(max = 150)
    private String searchBot;

    @Column(name = "track_position")
    @DataTableColumn(inputType = DataTableColumnType.BOOLEAN, title = "components.seo.keywords.track")
    private Boolean trackPosition;

    @Column(name = "created_time")
	@DataTableColumn(
        inputType = DataTableColumnType.DATETIME,
        title="components.seo.keywords.createdTime",
		hiddenEditor = true
    )
	private Date createdTime;

    @Column(name = "author")
    @DataTableColumn(
        inputType = DataTableColumnType.SELECT,
        title="components.seo.keywords.author",
        hiddenEditor = true
    )
    private Integer author;

    @Column(name = "actual_position")
    @DataTableColumn(
        inputType = DataTableColumnType.NUMBER,
        title="components.seo.keywords.position",
        hiddenEditor = true
    )
    private Integer actualPosition;
}
