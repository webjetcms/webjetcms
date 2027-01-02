package sk.iway.iwcm.editor.approve;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.RequestScope;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveEntity;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveRepository;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocBasic;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocHistory;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.rest.GroupSchedulerDto;
import sk.iway.iwcm.editor.rest.GroupSchedulerDtoMapper;
import sk.iway.iwcm.editor.rest.GroupSchedulerDtoRepository;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.helpers.BeanDiff;
import sk.iway.iwcm.helpers.BeanDiffPrinter;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.utils.Pair;

/**
 * Sluzby spojene so schvalovanim web stranok
 */
@Service
@RequestScope
public class ApproveService {

    //repozitare
    private GroupsApproveRepository approveRepo;

    //autowired
    private HttpServletRequest request;

    //privatne objekty
    private DocDB docDB;
    private GroupsDB groupsDB;
    private Identity currentUser;
    private Prop prop;

	//Users that are approvers
    private Map<Integer, UserDetails> approveByTable;
	//approve table for level2
	private Map<Integer, UserDetails> approveByTableLevel2;
	//Users that we need notify
    private Map<Integer, UserDetails> notifyTable;

	//To check if page was self approved
	private boolean selfApproved = false;
	public boolean isSelfApproved() {
		return this.selfApproved;
	}

	// To check if user can approve first level in two level approve system
	private boolean canApproveFirstLevel = false;
	public boolean isCanApproveFirstLevel() {
		return canApproveFirstLevel;
	}

	private static final String[] diffBlacklistedProperties = {
		"data",
		"dataAsc",
		"fileName",
		"lastUpdateDate",
		"dateCreatedString",
		"perex",
		"authorId",
		"rootGroupL1",
		"rootGroupL2",
		"rootGroupL3",
		"perexPre",
		"timeCreatedString",
		"syncStatus",
		"lastUpdateTime",
		"historyApprovedBy",
		"groupId",
		"perexImageOriginal",
		"historyApprovedByName",
		"historySaveDate",
		"publishStartString",
		"syncId",
		"historyDisapprovedByName",
		"perexImageNormal",
		"historyId",
		"perexGroupIdsString",
		"lazyLoaded",
		"syncDefaultForGroupId",
		"docLink",
		"viewsTotal",
		"syncRemotePath",
		"historyActual",
		"forumCount",
		"authorEmail",
		"historyApproveDate",
		"docId",
		"publicable",
		"publishStartStringExtra",
		"authorPhoto",
		"tempName",
		"perexImageSmall",
		"currency",
		"eventDateString",
		"quantity",
		"publishEndTimeString",
		"pageNewChangedStatus",
		"publishEndString",
		"historyDisapprovedBy",
		"publishStartTimeString",
		"logonPageDocId",
		"eventTimeString",
		"navbarName",
		"navbarNameNoAparam",
		"parentFullPath",
		"groupIdName",
		"groupNameJS",
		"groupNameShortNoJS",
		"navbar",
		"groupNameShort",
		"fullPath",
		"schedulerId",
		"isDelete"
	};

    @Autowired
    public ApproveService(GroupsApproveRepository approveRepo, DocHistoryRepository docHistoryRepo, HttpServletRequest request) {
        this.approveRepo = approveRepo;
        this.request = request;
        this.prop = Prop.getInstance(request);

        this.docDB = DocDB.getInstance();
        this.groupsDB = GroupsDB.getInstance();
        this.currentUser = UsersDB.getCurrentUser(request);

		this.approveByTable = new HashMap<>();
        this.notifyTable = new HashMap<>();
    }

	/******************** MAIN LOGIC ********************************/

    /**
     * Initializes hash tables approveByTable and notifyTable (also set selfApproved)
     * @param currentGroupId
    */
	public void loadApproveTables(int currentGroupId) {
		loadApproveTables(currentGroupId, false);
	}

	private void loadApproveTables(int currentGroupId, boolean decidingHistory) {
		selfApproved = false;
		canApproveFirstLevel = false;
        approveByTable = new HashMap<>();
        notifyTable = new HashMap<>();
		approveByTableLevel2 = new HashMap<>();

		loadApproveTablesLogic(currentGroupId, decidingHistory);
	}

	/**
	 * Initializes hash tables approveByTable and notifyTable (also set selfApproved), whole logic
	 *
	 * @param currentGroupId
	 */
	private void loadApproveTablesLogic(int currentGroupId, boolean decidingHistory) {

		boolean isLevel2Approver = false;
		boolean isApprover = false;

		int depth = 0;
		int maxDepth = 30;
		GroupDetails group;
		int mode;
		int failsafe = 0;

		while (failsafe++<100) {
			group = groupsDB.getGroup(currentGroupId);
            depth++;
			if (group == null || depth > maxDepth || currentGroupId == 0) {
				//group doesn't exist
				break;
			}

			//Inicialize support hashmaps
			HashMap<Integer, UserDetails> groupApprovers = new HashMap<>();
			HashMap<Integer, UserDetails> level2GroupApprovers = new HashMap<>();
			HashMap<Integer, UserDetails> notifyTableGroup = new HashMap<>();

			// Iterate groupsApprove list and check if currentUser isAdmin and isAuthorized
			// If yes set variables and etc, or remove GroupsApproveEntity from List
			for (GroupsApproveEntity entity : approveRepo.findByGroup(group)) {

				UserDetails groupApprover = UsersDB.getUserCached(entity.getUserId().intValue());

				//Must be authotized admin
				if(groupApprover==null || !groupApprover.isAdmin() || !groupApprover.isAuthorized()) continue;

                //Mode of approve
				mode = entity.getApproveMode();

				//Is currentUser (current logged) also groupApprover ?
				if(groupApprover.getUserId() == currentUser.getUserId()) {
					//Yes, currentUser is group approver

                    if(mode == UsersDB.APPROVE_LEVEL2) isLevel2Approver = true;
					//
					else if(mode == UsersDB.APPROVE_APPROVE) isApprover = true;
					//
					else if(mode == UsersDB.APPROVE_NOTIFY) notifyTableGroup.put(Integer.valueOf(groupApprover.getUserId()), groupApprover);

					//Can do anything on his own
					else if(mode == UsersDB.APPROVE_NONE && !decidingHistory) isLevel2Approver = true;
				} else {
					//No, currentUser is not group approver

					//
					if (mode == UsersDB.APPROVE_LEVEL2) level2GroupApprovers.put(Integer.valueOf(groupApprover.getUserId()), groupApprover);
					//
					else if (mode == UsersDB.APPROVE_APPROVE) groupApprovers.put(Integer.valueOf(groupApprover.getUserId()), groupApprover);
					//
					else if (mode == UsersDB.APPROVE_NOTIFY && groupApprover.getUserId() != currentUser.getUserId()) notifyTableGroup.put(Integer.valueOf(groupApprover.getUserId()), groupApprover);

					//if (mode == UsersDB.APPROVE_NONE) user can do what he want BUT he is NO approver and dont want to get any email -> so not involved
				}
			}

			currentGroupId = group.getParentGroupId();

			//pouzivame system best match
			if (approveByTable.isEmpty()) approveByTable.putAll(groupApprovers);

			//pouzivame system best match
			if (approveByTableLevel2.isEmpty()) approveByTableLevel2.putAll(level2GroupApprovers);

			//notify davame vsetkym
			notifyTable.putAll(notifyTableGroup);
		}

		if (isApprover == false && approveByTable.isEmpty() && approveByTableLevel2.isEmpty()==false) {
			//we dont have first level approver but have second, so the second level will be first
			approveByTable.putAll(approveByTableLevel2);
			approveByTableLevel2.clear();
			if (isLevel2Approver) {
				isLevel2Approver = false;
				isApprover = true;
			}
		}

		//Check if currentUser is level2Approver, highest approve right
		if(isLevel2Approver) {
			//currentUser IS level2Approver

			//Clear approve table (dont need approve)
			approveByTable.clear();
			approveByTableLevel2.clear();
			//Mark as self approved
			selfApproved = true;
		} else {
			//currentUser ISN'T level2Approver
			if(isApprover) {
				//currentUser IS approver

				//Clear approve table (dont need approve)
				approveByTable.clear();
				selfApproved = true;

				//Mark as self approved
				if (approveByTableLevel2.isEmpty()==false) {
					//simulate level2 in approveByTable (it's the same process)
					approveByTable.putAll(approveByTableLevel2);
					selfApproved = false;
					canApproveFirstLevel = true;
				}
			} else {
				/**
				 * Just to understand, currentUser ISNT'T level2Approver nor approver.
				 *
				 * If "approveByTable.size() > 0", then this must by approved (but not by currentUser).
				 *
				 * If "! approveByTable.size() > 0", then this dont need to be approved so anyone can do insert/edit.
				 */
			}
		}
	}

	/******************** SUPPORT METHODS ********************************/

	/**
	 * Return true, if webpage need's approve (approveByTable isn't empty).
	 * @return
	 */
    public boolean needApprove() {
        return approveByTable != null && approveByTable.isEmpty() == false;
    }

	public boolean needApproveLevel2() {
        return approveByTableLevel2 != null && approveByTableLevel2.isEmpty() == false;
    }

	/**
	 *
	 * @return
	 */
	public boolean needNotification() {
		return notifyTable != null && notifyTable.isEmpty() == false;
	}

	/**
	 * If approving is needed, return list of approvers.
	 * !! If action is selfApproved, there are no set approvers.
	 * @return
	*/
	public List<UserDetails> getApprovers() {
		return new ArrayList<>(approveByTable.values());
	}

	/**
	 * Vrati ciarkou oddeleny zoznam ID pouzivatelov, ktory schvaluju web stranku
	 * @return
	 */
    public String getApproveUserIds() {
        StringBuilder approveByUsersId = new StringBuilder(",");
        for (UserDetails approveUser : approveByTable.values())
            approveByUsersId.append(approveUser.getUserId()).append(',');

        return approveByUsersId.toString();
    }

	/**
	 *
	 * @return
	 */
	private String getApproveUserEmails() {
		StringBuilder approveEmails = new StringBuilder();
		for (UserDetails approveUser : approveByTable.values()) {
			if(Tools.isEmail(approveUser.getEmail())) {
				if(approveEmails.isEmpty() == false) approveEmails.append(",");
				approveEmails.append(approveUser.getEmail());
			}
		}

		return approveEmails.toString();
	}

	public String getApproveUserNames() {
		StringBuilder approveEmails = new StringBuilder();
		for (UserDetails approveUser : approveByTable.values()) {
			if(approveEmails.isEmpty() == false) approveEmails.append(",");
			approveEmails.append(approveUser.getFullName());
		}

		return approveEmails.toString();
	}


	public String getEmailsToNotify(String authorEmail) {
		StringBuilder notifyEmails = new StringBuilder();

		for (UserDetails approveUser : notifyTable.values()) {
			if(Tools.isEmail(approveUser.getEmail())) {
				//There is no need send notify to approver, who approve action (hi did it)
				if(currentUser.getUserId() == approveUser.getUserId()) continue;
				if(notifyEmails.isEmpty() == false) notifyEmails.append(",");
				notifyEmails.append(approveUser.getEmail());
			}
		}

		//Add author email
		if (Tools.isEmail(authorEmail)) {
			if(notifyEmails.isEmpty() == false) notifyEmails.append(",");
			notifyEmails.append(authorEmail);
		}

		return notifyEmails.toString();
	}

	/**
	 * Builds the document changes shown to approvers in notification emails.
	 *
	 * @param editedDoc edited document whose changes are described
	 * @param historyDoc original document to compare with, or {@code null} for a new document
	 * @param prop localized message provider used for change labels
	 * @return HTML-formatted description of the changed fields
	 */
	public static StringBuilder getDiff(DocBasic editedDoc, DocBasic historyDoc, Prop prop) {
		StringBuilder message = new StringBuilder();
		if(editedDoc != null) {
			BeanDiff diff = new BeanDiff().skipEmpty().setNew(editedDoc).setOriginal(historyDoc);
			diff.blacklist(diffBlacklistedProperties);

			if(diff.diff().size() > 0) {
				// Add to message compare with changed values
				message.append("<br>\n<br>\n");

				if (historyDoc == null) message.append(prop.getText("doc.approve.new_params"));
				else message.append(prop.getText("doc.approve.changed_params"));

				message.append(": ");

				String adminlogChanges = new BeanDiffPrinter(diff).toString(prop);
				adminlogChanges = ResponseUtils.filter(adminlogChanges);
				adminlogChanges = Tools.replaceRegex(adminlogChanges, "(?m)^", "<br>\n", true);
				message.append( adminlogChanges );
			}
		}
		return message;
	}

	/******************** DOC APPROVE LOGIC ********************************/

	/** Decides an assigned, pending page edit request using its stored target. */
	public boolean approveDocAction(DocHistoryRepository histories, DocDetailsRepository documents, EditorService editor) {
		return decideDocHistory(histories, documents, editor, false);
	}

	/** Decides an assigned, pending page deletion request using its stored target. */
	public boolean approveDocDelAction(DocHistoryRepository histories, DocDetailsRepository documents, EditorService editor) {
		return decideDocHistory(histories, documents, editor, true);
	}

	private boolean denyDocHistoryDecision() {
		request.setAttribute("message", prop.getText("approveAction.err.cantApprove"));
		return false;
	}

	/**
	 * Processes approval or rejection of a pending page change or deletion stored in {@link DocHistory}.
	 *
	 * <p>The request parameter {@code historyid} selects the saved request. The presence of
	 * {@code zamietni} selects rejection; otherwise the request is approved. The current user
	 * must be assigned to the saved request and must still have approval authority for its folder.
	 *
	 * <p>First-level approval forwards the request to the second level when required. Final
	 * approval delegates the page change or deletion to {@link EditorService}. Rejection records
	 * disapproval of a page change, or removes a deletion request and restores page availability.
	 * Rejection and forwarding recheck the pending state in their database writes before notifications.
	 *
	 * @param histories repository for the saved request and its approval state transitions
	 * @param documents page repository used to restore availability after rejecting deletion
	 * @param editor service that applies an approved page change or deletion
	 * @param deletion {@code true} for a deletion request, {@code false} for page creation or editing
	 * @return {@code true} when approval, rejection or forwarding to the second level succeeds;
	 *         {@code false} when the request cannot be processed or the editor declines deletion
	 */
	private boolean decideDocHistory(DocHistoryRepository histories, DocDetailsRepository documents, EditorService editor, boolean deletion) {
		int historyId = Tools.getIntValue(request.getParameter("historyid"), -1);
		if (historyId <= 0 || currentUser == null) return denyDocHistoryDecision();
		Optional<DocHistory> stored = histories.findById(Long.valueOf(historyId));
		if (stored.isEmpty()) return denyDocHistoryDecision();
		DocHistory history = stored.get();
		String awaiting = history.getAwaitingApprove();
		if (history.getDocId() <= 0 || Boolean.TRUE.equals(history.getActual())
				|| !Integer.valueOf(-1).equals(history.getApprovedBy())
				|| (history.getDisapprovedBy() != null && history.getDisapprovedBy() > 0)
				|| Boolean.TRUE.equals(history.getIsDelete()) != deletion
				|| awaiting == null || !commaDelimitedIds(awaiting).contains("," + currentUser.getUserId() + ",")) {
			return denyDocHistoryDecision();
		}

		UserDetails actor = UsersDB.getUserCached(currentUser.getUserId());
		if (actor == null || !actor.isAdmin() || !actor.isAuthorized()) return denyDocHistoryDecision();
		Long currentGroupId = documents.getGroupId(history.getDocId());
		if (currentGroupId == null || groupsDB.isInTrash(currentGroupId.intValue()) || groupsDB.isInTrash(history.getGroupId()))
			return denyDocHistoryDecision();
		// Re-evaluate real approval authority. APPROVE_NONE exempts the actor's own edits only.
		loadApproveTables(history.getGroupId(), true);
		if (!selfApproved && !canApproveFirstLevel) return denyDocHistoryDecision();
		// A first-level approver cannot decide a request already assigned to the second level.
		if (canApproveFirstLevel && approveByTableLevel2.keySet().stream()
				.anyMatch(id -> commaDelimitedIds(awaiting).contains("," + id + ","))) return denyDocHistoryDecision();

		boolean reject = request.getParameter("zamietni") != null;
		if (!reject && canApproveFirstLevel) {
			String next = getApproveUserIds();
			if (histories.updatePendingApprovalState(history, next, history.getDisapprovedBy()) != 1)
				return denyDocHistoryDecision();
			history.setAwaitingApprove(next);
			sendNextLevelNotification(history, documents, deletion);
			return true;
		}

		if (reject) {
			int changed;
			if (deletion) {
				changed = histories.deletePendingApproval(history);
				if (changed != 1) return denyDocHistoryDecision();
				documents.updateAvailableStatus(true, history.getDocId());
			} else {
				changed = histories.updatePendingApprovalState(history, "", currentUser.getUserId());
				if (changed != 1) return denyDocHistoryDecision();
			}
			if (deletion) sendWebpageApproveDelNotification(false, history);
			else sendWebpageApproveNotification(false, history);
			request.setAttribute("rejected", "true");
			return true;
		}

		if (deletion) {
			if (!"success".equals(editor.deleteWebpageLogic(history.getDocId(), this, true))) return denyDocHistoryDecision();
		} else {
			editor.approveDocHistory(history);
		}
		if (deletion) sendWebpageApproveDelNotification(true, history);
		else sendWebpageApproveNotification(true, history);
		request.setAttribute("approved", "true");
		return true;
	}

	private static String commaDelimitedIds(String ids) {
		return "," + ids + ",";
	}

	private void sendNextLevelNotification(DocHistory history, DocDetailsRepository documents, boolean deletion) {
		int historyId = history.getHistoryId();
		String notes = request.getParameter("notes");
		if (Tools.isEmpty(notes)) notes = prop.getText("components.reservation.reservation_list.accept");
		notes = prop.getText("approve.page.approvedToNextLevel.comment", currentUser.getFullName(), notes);
		String approverNames = getApproveUserNames();
		if (deletion) sendWebpageApproveDelRequestEmail(history, historyId, historyId);
		else sendWebpageApproveRequestEmail(history, historyId, currentUser.getUserId(), notes, documents);
		request.setAttribute("approvedToNextLevel", prop.getText("approve.page.approvedToNextLevel", approverNames));

		String subject = deletion ? prop.getText("approve.delete.subject") + " " + history.getTitle()
			: prop.getText("approve.page.approvedToNextLevel.editorSubject", history.getTitle());
		String url = Tools.getBaseHref(request) + "/showdoc.do?docid=" + history.getDocId() + "&historyid=" + historyId;
		StringBuilder message = new StringBuilder(prop.getText("approve.page.approvedToNextLevel.editorText", history.getTitle(), approverNames)).append("<br>\n");
		message.append(prop.getText("approve.dir")).append(": ").append(groupsDB.getGroupNamePath(history.getGroupId())).append("<br><br>\n");
		message.append(prop.getText("approve.url")).append(":<br>\n");
		message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n");
		message.append(notes).append("<br>\n");
		UserDetails author = UsersDB.getUserCached(history.getAuthorId());
		if (author != null && Tools.isEmail(author.getEmail())) {
			SendMail.send(currentUser.getFullName(), currentUser.getEmail(), author.getEmail(), subject, message.toString(), request);
		}
	}

	/**
	 * Odoslanie emailov o schvalovani alebo notifikacii o zmene (ak je zoznam schvalovani prazdny)
	 * @param editedDoc
	 * @param historyId
	 */
    public void sendEmails(DocDetails editedDoc, int historyId, DocDetailsRepository docDetailsRepository) {
        //Posielanie ziadosti o schvaleni web stranky
		if (approveByTable != null && approveByTable.size() > 0) {
			//Posielanie ziadosti o schvaleni web stranky
			sendWebpageApproveRequestEmail(editedDoc, historyId, currentUser.getUserId(), null, docDetailsRepository);
		} else if (notifyTable != null && notifyTable.size() > 0) {
			//Posielanie notifikacii o zmene vo web stranke, neposiela sa, ak sa stranka musi schvalit, preto v else podmienke
			sendWebpageChangeNotification(editedDoc);
		}
    }

	/* Request email */

	/**
	 * Odosle email schvalovatelom web stranky s odkazom na schvalenie/zamietnutie stranky
	 * @param editedDoc
	 * @param historyId
	 * @param senderUserId
	 * @param comment
	 */
    public void sendWebpageApproveRequestEmail(DocBasic editedDoc, int historyId, int senderUserId, String comment, DocDetailsRepository docDetailsRepository) {

        if (approveByTable == null || approveByTable.isEmpty() || editedDoc == null) return;

		String title = editedDoc.getTitle();
		int docId = editedDoc.getDocId();
		int groupId = editedDoc.getGroupId();

		if (title == null || docId < 0 || groupId < 0) return;

		UserDetails senderUser = UsersDB.getUser(senderUserId);
		if(senderUser == null) return;

		String url = Tools.getBaseHref(request) + "/admin/approve.jsp?docid="+docId+"&historyid=" + historyId;

		StringBuilder message = new StringBuilder("<strong>").append(prop.getText("approve.ask")).append(":</strong><br>\n");
		message.append("<strong>").append(title).append("</strong><br>\n");
		message.append(prop.getText("approve.dir")).append(":<br>\n");
		message.append(groupsDB.getPath(groupId)).append("<br><br>\n\n");
		message.append(prop.getText("approve.url")).append(":<br>\n");
		message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n\n");

		if (Tools.isNotEmpty(comment)) { message.append(comment).append("<br><br>\n\n"); }

		message.append(senderUser.getFullName()).append(" &lt;").append(senderUser.getEmail()).append("&gt;");

		//test if this is a new document - for new one there will be only one record
		DocBasic historyDoc = null;
		int historyCount = (new SimpleQuery()).forInt("SELECT COUNT(*) FROM documents_history WHERE doc_id = ?", editedDoc.getDocId());
		if (historyCount > 1) {
			historyDoc = docDetailsRepository.findById( editedDoc.getDocId() );
		}
		message.append(getDiff(editedDoc, historyDoc, prop));

		String subject = prop.getText("approve.subject") + ": " + title;
		SendMail.send(senderUser.getFullName(), senderUser.getEmail(), getApproveUserEmails(), subject, message.toString(), request);

		auditApproveRequestEmail(editedDoc, historyId);
	}

	/**
	 * Zapise audit odoslaneho emailu pre ziadost o schvalenie
	 * @param editedHistory
	 * @param historyId
	 * @param approveByTable
	 */
	private void auditApproveRequestEmail(DocBasic editedDoc, int historyId) {
		//start- navrh na zmenu logovania v CMS (#19820)
		StringBuilder approveByUsersEmail = new StringBuilder();
		for (UserDetails u : approveByTable.values()) {
			if (Tools.isEmail(u.getEmail())) {
				if (approveByUsersEmail.isEmpty() == false) approveByUsersEmail.append(",");
				approveByUsersEmail.append(u.getEmail());
			}
		}

		//Popis pre adminLog prerobený cez StringBuilder kvôli lepšej prehľadnosti + ľahšia úprava
		StringBuilder adminLogSB = new StringBuilder();
		adminLogSB.append("Poziadane o schvalenie stranky ");
		adminLogSB.append(editedDoc.getTitle() + " / " + editedDoc.getDocId() + " / " + historyId);
		adminLogSB.append(", ziadost zaslana na emaili: " + approveByUsersEmail.toString());
		Adminlog.add(Adminlog.TYPE_SAVEDOC, adminLogSB.toString(), editedDoc.getDocId(), historyId);
		//koniec- navrh na zmenu logovania v CMS (#19820)
	}

	public void sendWebpageApproveDelRequestEmail(DocBasic editedDoc, int historyId, int actualPublishedHistoryId) {
		String title = editedDoc.getTitle();
		title = Tools.replace(title, "[DELETE] ", "");
		String navbar = GroupsDB.getInstance().getNavbar(editedDoc.getGroupId());
		int docId = editedDoc.getDocId();

		if (actualPublishedHistoryId == 0) actualPublishedHistoryId = historyId;
		String url = Tools.getBaseHref(request) + "/admin/approve_delete.jsp?historyid=" + historyId + "&docid=" + docId + "&lasthid=" + actualPublishedHistoryId;

        StringBuilder message = new StringBuilder("<b>").append(prop.getText("approve.delete.ask")).append(":</b><br>\n");
        message.append(title).append("<br>\n");
        message.append(prop.getText("approve.dir")).append(":<br>\n");
        message.append(navbar).append("<br><br>\n\n");
        message.append(prop.getText("approve.url")).append(":<br>\n");
        message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n\n");
        message.append(currentUser.getFullName()).append(" &lt;").append(currentUser.getEmail()).append("&gt;");

        String subject = prop.getText("approve.delete.subject") + ": " + title;

        SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getApproveUserEmails(), subject, message.toString(), request);
	}

	/* Notification emails */

	/**
	 * Send email with notification about web page change to all notify users
	 * @param editedHistory
	 */
	private void sendWebpageChangeNotification(DocDetails editedHistory) {
		//If there is no one to notify, return
		if(!needNotification()) return;

		String url = docDB.getDocLink(editedHistory.getDocId(), null, true, request);
		StringBuilder message = new StringBuilder("<strong>").append(prop.getText("doc.notify.intro")).append(":</strong><br>\n");
		message.append("<strong>").append( editedHistory.getTitle() ).append("</strong><br>\n");
		message.append(prop.getText("doc.notify.dir")).append(":<br>\n");
		message.append(groupsDB.getPath(editedHistory.getGroupId())).append("<br><br>\n\n");
		message.append(prop.getText("doc.notify.url")).append(":<br>\n");
		message.append("<a href='"+url+"'>").append(url).append("</a><br><br>\n\n");
		message.append(currentUser.getFullName()).append(" &lt;").append(currentUser.getEmail()).append("&gt;");
		String subject = prop.getText("doc.notify.subject") + ": " + editedHistory.getTitle();
		SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getEmailsToNotify(null), subject, message.toString(), request);
	}

	/**
	 * Send email with notification about status (Approved / Reject) of requestet web page change to all notify users + author of change
	 * @param isApproved - true change was Approved, else Rejected
	 * @param docHistory - change represented by docHistory entity that was approved/rejected
	 */
	private void sendWebpageApproveNotification(boolean isApproved, DocHistory docHistory) {
		if(isApproved) {
			//DocHistory Create/Edit action - APPROVED

			String url = Tools.getBaseHref(request) + "/showdoc.do?docid=" + docHistory.getDocId();
			StringBuilder message = new StringBuilder("<b>").append(prop.getText("approve.ok.webPage")).append(":</b><br>\n");
			message.append( docHistory.getTitle() ).append( "<br>\n");
			message.append(prop.getText("approve.dir")).append(": ").append( groupsDB.getGroupNamePath(docHistory.getGroupId()) ).append( "<br>\n");
			message.append("<font color='green'>").append(prop.getText("approve.ok")).append("</font><br><br>\n");
			message.append(prop.getText("approve.url")).append( ":<br>\n");
			message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n\n");
			message.append("<b>").append(prop.getText("approve.reject.notes") ).append( ":</b><br>\n");
			message.append( Tools.getStringValue(request.getParameter("notes"), "") );
			String subject = prop.getText("approve.ok.subject") + ": " + docHistory.getTitle();
			SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getEmailsToNotify(docHistory.getUserDetails().getEmail()), subject, message.toString(), request);
		} else {
			//DocHistory Create/Edit action - REJECTED

			String url = Tools.getBaseHref(request) + "/showdoc.do?docid=" + docHistory.getDocId() + "&historyid=" + docHistory.getHistoryId();
			StringBuilder message = new StringBuilder("<font color='red'>").append(prop.getText("approve.reject")).append(":</font><br>\n");
			message.append( docHistory.getTitle() ).append( "<br>");
			message.append(prop.getText("approve.dir")).append(": " ).append( groupsDB.getGroupNamePath(docHistory.getGroupId()) ).append( "<br><br>\n");
			message.append(prop.getText("approve.url") ).append( ":<br>\n");
			message.append("<a href='").append(url).append("'>" ).append( url ).append( "</a><br><br>\n");
			message.append("<b>").append(prop.getText("approve.reject.notes") ).append( ":</b><br>\n");
			message.append( Tools.getStringValue(request.getParameter("notes"), "") );
			String subject = prop.getText("approve.reject.subject") + ": " + docHistory.getTitle();
			SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getEmailsToNotify(docHistory.getUserDetails().getEmail()), subject, message.toString(), request);
		}
	}

	/**
	 * Send email with notification about status (Approved / Reject) of requested web page delete to all notify users + author of change
	 * @param isApproved
	 * @param docHistory
	 */
	private void sendWebpageApproveDelNotification(boolean isApproved, DocHistory docHistory) {
		StringBuilder message;
		String subject;
		String url = Tools.getBaseHref(request) + "/showdoc.do?docid=" + docHistory.getDocId();

		if(isApproved) {
			//DocHistory Delete action - APPROVED
			message = new StringBuilder("<font color='green'>").append(prop.getText("approve.del.approved") ).append( ":</font><br>\n");
			subject = prop.getText("approve.del.approve.subject") + ": " + docHistory.getTitle();
		} else {
			//DocHistory Delete action - REJECT
			message = new StringBuilder("<font color='red'>").append(prop.getText("approve.del.reject") ).append( ":</font><br>\n");
			subject = prop.getText("approve.del.reject.subject") + ": " + docHistory.getTitle();
		}

		message.append( docHistory.getTitle() ).append( "<br>");
		message.append(prop.getText("approve.dir")).append(": " ).append( groupsDB.getGroupNamePath(docHistory.getGroupId()) ).append( "<br><br>\n");

		if(!isApproved) {
			message.append(prop.getText("approve.url") ).append( ":<br>\n");
			message.append("<a href='").append(url).append("'>" ).append( url ).append( "</a><br><br>\n");
		}

		message.append("<b>").append(prop.getText("approve.reject.notes") ).append( ":</b><br>\n");
		message.append( Tools.getStringValue(request.getParameter("notes"), "") );
		SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getEmailsToNotify(docHistory.getUserDetails().getEmail()), subject, message.toString(), request);
	}

	/******************** GROUP / FOLDER APPROVE LOGIC ********************************/

	/**
	 * Tests explicit approval authority on a folder or its ancestors, without treating
	 * the absence of an approval requirement as permission to access the folder.
	 * This lookup does not reuse the mutable state of an earlier approval evaluation.
	 * @param groupId the current folder ID
	 * @return whether the current authorized administrator has an approval assignment
	 */
	public boolean canCurrentUserApproveGroup(int groupId) {
		if (currentUser == null) return false;
		UserDetails user = UsersDB.getUserCached(currentUser.getUserId());
		if (user == null || !user.isAdmin() || !user.isAuthorized()) return false;

		for (int depth = 0; groupId > 0 && depth < 30; depth++) {
			GroupDetails group = groupsDB.getGroup(groupId);
			if (group == null) return false;
			for (GroupsApproveEntity assignment : approveRepo.findByGroup(group)) {
				int mode = assignment.getApproveMode();
				if (assignment.getUserId().intValue() == currentUser.getUserId()
					&& (mode == UsersDB.APPROVE_APPROVE || mode == UsersDB.APPROVE_LEVEL2)) return true;
			}
			groupId = group.getParentGroupId();
		}
		return false;
	}

	public boolean canApprove(int groupId) {
		loadApproveTables(groupId);
		return needApprove() == false || selfApproved || canApproveFirstLevel;
	}

	/**
	 * Approve or reject a pending folder edit change stored as a GroupSchedulerDto record.
	 * Request param "zamietni" presence indicates rejection (no change to folder), absence indicates approval (folder is updated).
	 * @param groupSchedulerDtoRepository
	 * @param groupsDB
	 * @return true if action was successful
	 */
	public Pair<Boolean, String> approveGroupAction(GroupSchedulerDto dto, GroupSchedulerDtoRepository groupSchedulerDtoRepository, GroupsDB groupsDB) {

		// Load approve tables based on the parent group of the folder being changed
		loadApproveTables(dto.getGroupId());

		if (needApprove() == false || selfApproved) {
			// Current user IS self-approver (or no approval needed) — can approve or reject

			String approveAction = Tools.getStringValue(request.getParameter("approveAction"), null);
			String approveNote = Tools.getStringValue(request.getParameter("note"), "");
			if("approve".equals(approveAction)) {
				// APPROVE the folder change
				GroupDetails groupToSave = GroupSchedulerDtoMapper.INSTANCE.groupSchedulerDtoToGroup(dto);

				//addGroupSchedulerRecord MUST be false, we are handlikng scheduler record here
				if (!groupsDB.publishGroupChange(groupToSave, false)) return new Pair<>(Boolean.FALSE, prop.getText("approve.group.failed"));

				dto.setApprovedBy(currentUser.getUserId());
				dto.setDisapprovedBy(null);
				dto.setApproveDate(new Date());
				dto.setAwaitingApprove(null);

				// Scheduler do not contain defaultDocId, so we need to get it from DB based on groupId
				GroupDetails groupDetails = groupsDB.getGroup(dto.getGroupId());
				if(groupDetails != null) {
					dto.setDefaultDocId(groupDetails.getDefaultDocId());
				}

				dto = groupSchedulerDtoRepository.save(dto);

				sendGroupApproveNotification(true, dto, approveNote);

				// Now check, if scheduler dto is main record for group (AKA if it was create action)
				Integer count = groupSchedulerDtoRepository.countByGroupId(dto.getGroupId());
				if(count != null && count == 1) {
					// It was create action - update DOC
					DocDetails defaultDoc = DocDB.getInstance().getDoc(dto.getDefaultDocId());
					if(defaultDoc != null && defaultDoc.getGroupId() == dto.getGroupId()) {
						defaultDoc.setAvailable(true);
						DocDB.saveDoc(defaultDoc);
					}
				}

				// Group was changed, do refresh
				GroupsDB.getInstance(true);
				//mohla sa zmenit URL linka adresara
				DocDB.getInstance(true);

			} else if("reject".equals(approveAction)) {
				// REJECT the folder change
				dto.setApprovedBy(null);
				dto.setDisapprovedBy(currentUser.getUserId());
				dto.setApproveDate(new Date());
				dto.setAwaitingApprove(null);
				dto = groupSchedulerDtoRepository.save(dto);

				sendGroupApproveNotification(false, dto, approveNote);
			} else { return new Pair<>(Boolean.FALSE, prop.getText("approve.group.failed")); }
		} else if (approveByTableLevel2.isEmpty() == false) {
			// this PAGE need level 2 approve BUT before that check, that action is doing level 1 aprover, if not, then current user cant approve this action, because he is not level 1 approver
			if (canApproveFirstLevel == false) {
				// Current user is not level 1 approver, so he can't approve this action -> aka move it to lvl 2
				return new Pair<>(Boolean.FALSE, prop.getText("approve.group.cant_approve"));
			}

			// Route to level-2 approvers
			String level2approvers = "," + getApproveUserIds() + ",";
			if (level2approvers.equals(dto.getAwaitingApprove()) == false) {
				dto.setAwaitingApprove(level2approvers);
				dto = groupSchedulerDtoRepository.save(dto);

				Identity user = UsersDB.getCurrentUser(request);
				String notes = request.getParameter("notes");
				if (Tools.isEmpty(notes)) notes = prop.getText("components.reservation.reservation_list.accept");
				notes = prop.getText("approve.page.approvedToNextLevel.comment", user.getFullName(), notes);
				String approverNames = getApproveUserNames();

				sendGroupApproveRequestEmail(dto, null, notes);
				request.setAttribute("approvedToNextLevel", prop.getText("approve.page.approvedToNextLevel", approverNames));

				// Notify author that request moved to next level
				String groupName = Tools.replace(dto.getGroupName(), "[DELETE] ", "");
				String subject = prop.getText("approve.group.approvedToNextLevel.subject", groupName);
				String url = Tools.getBaseHref(request) + "/admin/v9/webpages/web-pages-list/?groupid=" + dto.getGroupId() + "&scheduleId=" + dto.getId();

				StringBuilder message = new StringBuilder(prop.getText("approve.group.approvedToNextLevel.text", groupName, approverNames)).append("<br><br>\n\n");
				message.append(prop.getText("approve.url")).append(":<br>\n");
				message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n");
				message.append(notes).append("<br>\n");
				UserDetails author = UsersDB.getUserCached(dto.getUserId());
				if (author != null && Tools.isEmail(author.getEmail())) {
					SendMail.send(user.getFullName(), user.getEmail(), author.getEmail(), subject, message.toString(), request);
				}

				return new Pair<>(Boolean.TRUE, prop.getText("approve.page.approvedToNextLevel", approverNames)); // Indicate success of lvl 1 -> send request to lvl 2
			}
		} else {
			// Current user cannot approve this
			return new Pair<>(Boolean.FALSE, prop.getText("approve.group.cant_approve"));
		}

		return new Pair<>(Boolean.TRUE, prop.getText("approve.group.success")); // Indicate success
	}

	/**
	 * Approve or reject a pending folder DELETE stored as a GroupSchedulerDto record (pendingDelete=true).
	 * Request param "zamietni" presence = reject deletion, absence = approve deletion.
	 * @param groupSchedulerDtoRepository
	 * @param groupsDB
	 * @return true if action was successful
	 */
	public Pair<Boolean, String> approveGroupDelAction(GroupSchedulerDto dto, GroupSchedulerDtoRepository groupSchedulerDtoRepository, GroupsDB groupsDB) {

		// Load approve tables based on the parent group
		loadApproveTables(dto.getGroupId());

		if (needApprove() == false || selfApproved) {
			// Current user IS self-approver (or no approval needed) — can approve or reject

			String approveAction = Tools.getStringValue(request.getParameter("approveAction"), null);
			String approveNote = Tools.getStringValue(request.getParameter("note"), "");
			if("approve".equals(approveAction)) {
				// APPROVE the delete
				boolean deleted = GroupsDB.deleteGroup(dto.getGroupId(), request);
				if (deleted) {
					dto.setApprovedBy(currentUser.getUserId());
					dto.setDisapprovedBy(null);
					dto.setApproveDate(new Date());
					dto.setAwaitingApprove(null);
					dto = groupSchedulerDtoRepository.save(dto);

					sendGroupApproveNotification(true, dto, approveNote);
				} else {
					return new Pair<>(Boolean.FALSE, prop.getText("approve.group.delete.failed"));
				}

			} else if("reject".equals(approveAction)) {
				// REJECT the delete
				dto.setApprovedBy(null);
				dto.setDisapprovedBy(currentUser.getUserId());
				dto.setApproveDate(new Date());
				dto.setAwaitingApprove(null);
				dto = groupSchedulerDtoRepository.save(dto);

				sendGroupApproveNotification(false, dto, approveNote);
			} else { return new Pair<>(Boolean.FALSE, prop.getText("approve.group.delete.failed")); }
		} else if (approveByTableLevel2.isEmpty() == false) {
			// this PAGE need level 2 approve BUT before that check, that action is doing level 1 aprover, if not, then current user cant approve this action, because he is not level 1 approver
			if (canApproveFirstLevel == false) {
				// Current user is not level 1 approver, so he can't approve this action -> aka move it to lvl 2
				return new Pair<>(Boolean.FALSE, prop.getText("approve.group.cant_approve"));
			}

			// Route to level-2 approvers
			String level2approvers = "," + getApproveUserIds() + ",";
			if (level2approvers.equals(dto.getAwaitingApprove()) == false) {
				dto.setAwaitingApprove(level2approvers);
				dto = groupSchedulerDtoRepository.save(dto);

				Identity user = UsersDB.getCurrentUser(request);
				String notes = request.getParameter("notes");
				if (Tools.isEmpty(notes)) notes = prop.getText("components.reservation.reservation_list.accept");
				notes = prop.getText("approve.page.approvedToNextLevel.comment", user.getFullName(), notes);
				String approverNames = getApproveUserNames();

				sendGroupApproveDelRequestEmail(dto, dto.getId());
				request.setAttribute("approvedToNextLevel", prop.getText("approve.page.approvedToNextLevel", approverNames));

				// Notify author that request moved to next level
				String subject = prop.getText("approve.delete.subject") + " " + dto.getGroupName();
				String url = Tools.getBaseHref(request) + "/admin/v9/webpages/web-pages-list/?groupid=" + dto.getGroupId() + "&scheduleId=" + dto.getId();
				StringBuilder message = new StringBuilder(prop.getText("approve.group.approvedToNextLevel.text", dto.getGroupName(), approverNames)).append("<br><br>\n\n");
				message.append(prop.getText("approve.url")).append(":<br>\n");
				message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n");
				message.append(notes).append("<br>\n");
				UserDetails author = UsersDB.getUserCached(dto.getUserId());
				if (author != null && Tools.isEmail(author.getEmail())) {
					SendMail.send(user.getFullName(), user.getEmail(), author.getEmail(), subject, message.toString(), request);
				}

				return new Pair<>(Boolean.TRUE, prop.getText("approve.page.approvedToNextLevel", approverNames)); // Indicate success of lvl 1 -> send request to lvl 2
			}
		} else {
			// Current user cannot approve this
			return new Pair<>(Boolean.FALSE, prop.getText("approve.group.delete.cant_approve"));
		}

		return new Pair<>(Boolean.TRUE, prop.getText("approve.group.delete.success")); // Indicate success
	}

	/**
	 * Sends an approval request email to the configured approvers for a folder change.
	 * @param dto the pending GroupSchedulerDto record
	 * @param originalGroup original folder state, or {@code null} for a new folder
	 * @param comment optional comment to include
	 */
	public void sendGroupApproveRequestEmail(GroupSchedulerDto dto, GroupDetails originalGroup, String comment) {
		if (approveByTable == null || approveByTable.isEmpty()) return;

		String url = Tools.getBaseHref(request) + "/admin/v9/webpages/web-pages-list/?groupid=" + dto.getGroupId() + "&scheduleId=" + dto.getId();
		String diff = getDiffForEmail(GroupSchedulerDtoMapper.INSTANCE.groupSchedulerDtoToGroup(dto), originalGroup, prop).toString();

		if(originalGroup == null) {
			// Its insert
			originalGroup = GroupSchedulerDtoMapper.INSTANCE.groupSchedulerDtoToGroup(dto);
		}

		StringBuilder message = new StringBuilder("<strong>").append(prop.getText("approve.group.ask")).append(":</strong><br>\n");
		message.append("<strong>").append(originalGroup.getGroupName()).append("</strong><br><br>\n\n");
		message.append(prop.getText("approve.url")).append(":<br>\n");
		message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n\n");
		if (Tools.isNotEmpty(comment)) { message.append(comment).append("<br><br>\n\n"); }
		message.append(currentUser.getFullName()).append(" &lt;").append(currentUser.getEmail()).append("&gt;");

		message.append(diff);

		String subject = prop.getText("approve.group.subject") + ": " + originalGroup.getGroupName();
		SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getApproveUserEmails(), subject, message.toString());

		Adminlog.add(Adminlog.TYPE_SAVEDOC, "Poziadane o schvalenie adresara " + originalGroup.getGroupName() + " / " + originalGroup.getGroupId() + " / " + dto.getId() + ", ziadost zaslana na: " + getApproveUserEmails(), originalGroup.getGroupId(), dto.getId().intValue());
	}

	public static StringBuilder getDiffForEmail(GroupDetails editedGroup, GroupDetails historyGroup, Prop prop) {
		return getDiff(editedGroup, historyGroup, prop, true, true);
	}

	public static StringBuilder getDiff(GroupDetails editedGroup, GroupDetails historyGroup, Prop prop, boolean addHeader, boolean addNewLines) {
		StringBuilder message = new StringBuilder();
		if(editedGroup != null) {
			BeanDiff diff = new BeanDiff().skipEmpty().setNew(editedGroup).setOriginal(historyGroup);
			diff.blacklist(diffBlacklistedProperties);

			if(diff.diff().size() > 0) {
				if(addHeader) {
					// Add to message compare with changed values
					message.append("<br>\n<br>\n");

					if (historyGroup == null) message.append(prop.getText("approve.group.new_params"));
					else message.append(prop.getText("approve.group.changed_params"));

					message.append(": ");
				}

				String adminlogChanges = new BeanDiffPrinter(diff).toHtmlTable(prop);
				//adminlogChanges = ResponseUtils.filter(adminlogChanges);
				//if(addNewLines) adminlogChanges = Tools.replaceRegex(adminlogChanges, "(?m)^", "<br>\n", true);
				message.append( adminlogChanges );
			}
		}
		return message;
	}

	/**
	 * Sends an approval request email for a folder DELETE action.
	 * @param dto the pending GroupSchedulerDto record (pendingDelete=true)
	 * @param scheduleId the schedule ID
	 */
	public void sendGroupApproveDelRequestEmail(GroupSchedulerDto dto, long scheduleId) {
		if (approveByTable == null || approveByTable.isEmpty()) return;

		String url = Tools.getBaseHref(request) + "/admin/v9/webpages/web-pages-list/?groupid=" + dto.getGroupId() + "&scheduleId=" + dto.getId() + "&act=delete";
		String groupName = Tools.replace(dto.getGroupName(), "[DELETE] ", "");

		StringBuilder message = new StringBuilder("<b>").append(prop.getText("approve.group.delete.ask")).append(":</b><br>\n");
		message.append(groupName).append("<br><br>\n\n");
		message.append(prop.getText("approve.url")).append(":<br>\n");
		message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n\n");
		message.append(currentUser.getFullName()).append(" &lt;").append(currentUser.getEmail()).append("&gt;");

		String subject = prop.getText("approve.group.delete.subject") + ": " + groupName;
		SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getApproveUserEmails(), subject, message.toString(), request);
	}

	/**
	 * Sends a notification email about folder change approval/rejection result.
	 * @param isApproved true = approved, false = rejected
	 * @param dto the GroupSchedulerDto record
	 */
	private void sendGroupApproveNotification(boolean isApproved, GroupSchedulerDto dto, String note) {
		String subject;
		StringBuilder message;

		String groupName = Tools.replace(dto.getGroupName(), "[DELETE] ", "");

		if (isApproved) {
			if (Boolean.TRUE.equals(dto.getIsDelete())) {
				// Delete APPROVED
				message = new StringBuilder("<font color='green'>").append(prop.getText("approve.group.delete.approved")).append(":</font><br>\n");
				subject = prop.getText("approve.group.delete.subject") + ": " + groupName;
			} else {
				// Edit APPROVED
				message = new StringBuilder("<font color='green'>").append(prop.getText("approve.group.ok")).append(":</font><br>\n");
				subject = prop.getText("approve.group.ok.subject") + ": " + groupName;
			}
		} else {
			if (Boolean.TRUE.equals(dto.getIsDelete())) {
				// Delete REJECTED
				message = new StringBuilder("<font color='red'>").append(prop.getText("approve.group.delete.reject")).append(":</font><br>\n");
				subject = prop.getText("approve.group.reject.subject") + ": " + groupName;
			} else {
				// Edit REJECTED
				message = new StringBuilder("<font color='red'>").append(prop.getText("approve.group.reject")).append(":</font><br>\n");
				subject = prop.getText("approve.group.reject.subject") + ": " + groupName;
			}
		}

		message.append(groupName).append("<br><br>\n\n");
		message.append("<b>").append(prop.getText("approve.reject.notes")).append(":</b><br>\n");
		message.append(note).append("<br>\n");

		String url = Tools.getBaseHref(request) + "/admin/v9/webpages/web-pages-list/?groupid=" + dto.getGroupId();
		message.append("<br>\n");
		message.append(prop.getText("approve.url")).append(":<br>\n");
		message.append("<a href='").append(url).append("'>").append(url).append("</a><br><br>\n");

		UserDetails author = UsersDB.getUserCached(dto.getUserId());
		String authorEmail = author != null ? author.getEmail() : null;
		SendMail.send(currentUser.getFullName(), currentUser.getEmail(), getEmailsToNotify(authorEmail), subject, message.toString(), request);
	}

	public String getApproverNotifBody(String msgKey) {
		StringBuilder notificationText = new StringBuilder();
        notificationText.append( prop.getText(msgKey) ).append(": ");
        for(int approverId : Tools.getTokensInt(this.getApproveUserIds(), ",")) {
            UserDetails approver = UsersDB.getUser(approverId);
            if(approver != null) notificationText.append(approver.getFullName()).append(", ");
        }
        if (notificationText.toString().endsWith(", "))  notificationText.setLength(notificationText.length() - 2); // remove last comma and space

		return notificationText.toString();
	}
}
