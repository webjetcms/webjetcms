package sk.iway.iwcm.doc;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.apache.commons.beanutils.BeanUtils;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.system.adminlog.AuditEntityListener;
import sk.iway.iwcm.system.adminlog.EntityListenersType;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableTab;
import sk.iway.iwcm.system.datatable.annotations.DataTableTabs;

@Entity
@Table(name = "documents")
@EntityListeners(AuditEntityListener.class)
@EntityListenersType(Adminlog.TYPE_SAVEDOC)
@DataTableTabs(tabs = {
	@DataTableTab(id = "content", title = "editor.tab.editor", selected = true, content = ""),
	@DataTableTab(id = "basic", title = "editor.tab.basic_info"),
	@DataTableTab(id = "template", title = "editor.tab.template"),
	@DataTableTab(id = "menu", title = "editor.tab.navigation"),
	@DataTableTab(id = "access", title = "editor.tab.permissions"),
	@DataTableTab(id = "perex", title = "editor.tab.public"),
	@DataTableTab(id = "media", title = "editor.tab.media", content = "<div class=\"mediaContentPlaceholder\"><div>"),
	@DataTableTab(id = "fields", title = "editor.tab.fields"),
	@DataTableTab(id = "attributes", title = "editor.tab.atributes"),
	@DataTableTab(id = "history", title = "editor.tab.history", content = "<div class=\"historyContentPlaceholder\"><div>")
})
public class DocDetails extends DocBasic {

	public DocDetails(){}

	/**
	 * Konstruktor z cesty, napr. /Newsletter/Testovaci newsletter
	 * Pouziva sa pri importe a inych operaciach kde dostaneme cestu k adresaru
	 * @param path
	 */
	public DocDetails(String path) {
		this(DocDetails.getCreateDoc(path));
	}

	private static DocDetails getCreateDoc(String path) {

		//check if path is number, then return doc with this id
		try {
			int id = Integer.parseInt(path);
			return DocDB.getInstance().getDoc(id);
		} catch (Exception e) {
			//not a number, continue
		}

		if (path.contains("/")==false) {
			return null;
		}

		return DocDB.getInstance().getCreateDoc(path);
	}

	/**
	 * skopiruje do seba doc copyFrom
	 * @param copyFrom
	 */
	public DocDetails(DocDetails copyFrom) {
		try
		{
			if (copyFrom != null) BeanUtils.copyProperties(this, copyFrom);
		}
		catch (Exception ex)
		{
			Logger.error(DocDetails.class, ex);
		}
	}

	@PrePersist
    public void prePersist() {
        //log.debug("prePersist");
		//Logger.debug(getClass(), "prePersist, id1"+id);
		if (id != null && (id.intValue()==0 || id.intValue()==-1)) {
			id = null;
			//Logger.debug(getClass(), "prePersist, id2="+id);
		}
    }

	@Id
	@Column(name = "doc_id")
	@GeneratedValue(strategy = GenerationType.IDENTITY, generator="S_documents")
	@DataTableColumn(inputType = DataTableColumnType.ID)
	protected Long id;

	@Column(name = "root_group_l1")
	private Integer rootGroupL1;

	@Column(name = "root_group_l2")
	private Integer rootGroupL2;

	@Column(name = "root_group_l3")
	private Integer rootGroupL3;

	@Override
	public Long getId()
	{
		if (this.id != null && this.id.longValue()<1) return null;
		return this.id;
	}

	@Override
	public void setId(Long id)
	{
		this.id = id;
	}

	@Override
	public int getDocId()
	{
		if(this.id == null) return 0;
		return this.id.intValue();
	}

	@Override
	public void setDocId(int newDocId)
	{
		this.id = Long.valueOf(newDocId);
	}

	public void setDocId(Long newDocId)
	{
		this.id = newDocId;
	}

	//atributy potrebne pre spatnu kompatibilitu pre history tabulku, neukladaju sa
	@Transient
	private boolean publicable = false;
	@Transient
	private boolean historyActual = false;
	@Transient
	private boolean historyAwaitingApprove = false;
	/** Outcome of a direct webpage tool edit, computed after saving. */
	@Transient
	@Getter
	@Setter
	@JsonInclude(JsonInclude.Include.NON_NULL)
	@JsonProperty(access = JsonProperty.Access.READ_ONLY)
	private String publicationStatus;
	@Transient
	private String historyApproveDate;
	@Transient
	private String historyApprovedByName;
	@Transient
	private String historyDisapprovedByName;
	@Transient
	private String historySaveDate;
	@Transient
	@DataTableColumn(inputType = DataTableColumnType.HIDDEN, hidden = true)
	private int historyId;
	@Transient
	private int historyApprovedBy;
	@Transient
	private int historyDisapprovedBy;

	//*************** GETTER/SETTERS AUTO GENERATED *****************************/
	public Integer getRootGroupL1() {
		return rootGroupL1;
	}

	public void setRootGroupL1(Integer rootGroupL1) {
		this.rootGroupL1 = rootGroupL1;
	}

	public Integer getRootGroupL2() {
		return rootGroupL2;
	}

	public void setRootGroupL2(Integer rootGroupL2) {
		this.rootGroupL2 = rootGroupL2;
	}

	public Integer getRootGroupL3() {
		return rootGroupL3;
	}

	public void setRootGroupL3(Integer rootGroupL3) {
		this.rootGroupL3 = rootGroupL3;
	}

	public boolean isHistoryActual() {
		return historyActual;
	}

	public void setHistoryActual(boolean historyActual) {
		this.historyActual = historyActual;
	}

	public boolean isHistoryAwaitingApprove() {
		return historyAwaitingApprove;
	}

	public void setHistoryAwaitingApprove(boolean historyAwaitingApprove) {
		this.historyAwaitingApprove = historyAwaitingApprove;
	}

	public String getHistoryApproveDate() {
		return historyApproveDate;
	}

	public void setHistoryApproveDate(String historyApproveDate) {
		this.historyApproveDate = historyApproveDate;
	}

	public String getHistoryApprovedByName() {
		return historyApprovedByName;
	}

	public void setHistoryApprovedByName(String historyApprovedByName) {
		this.historyApprovedByName = historyApprovedByName;
	}

	public String getHistoryDisapprovedByName() {
		return historyDisapprovedByName;
	}

	public void setHistoryDisapprovedByName(String historyDisapprovedByName) {
		this.historyDisapprovedByName = historyDisapprovedByName;
	}

	public String getHistorySaveDate() {
		return historySaveDate;
	}

	public void setHistorySaveDate(String historySaveDate) {
		this.historySaveDate = historySaveDate;
	}

	public int getHistoryId() {
		return historyId;
	}

	public void setHistoryId(int historyId) {
		this.historyId = historyId;
	}

	public int getHistoryApprovedBy() {
		return historyApprovedBy;
	}

	public void setHistoryApprovedBy(int historyApprovedBy) {
		this.historyApprovedBy = historyApprovedBy;
	}

	public int getHistoryDisapprovedBy() {
		return historyDisapprovedBy;
	}

	public void setHistoryDisapprovedBy(int historyDisapprovedBy) {
		this.historyDisapprovedBy = historyDisapprovedBy;
	}

	public boolean isPublicable()
	{
		return publicable;
	}

	public void setPublicable(boolean publicable) {
		this.publicable = publicable;
	}

}
