package sk.iway.iwcm.editor.rest;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.springframework.beans.DirectFieldAccessor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.Transient;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.components.ai.tools.AiTool;
import sk.iway.iwcm.components.ai.tools.AiToolCallFilter;
import sk.iway.iwcm.components.ai.tools.AiToolDescription;
import sk.iway.iwcm.components.ai.tools.AiToolEndpoint;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.ai.tools.AiToolResultLink;
import sk.iway.iwcm.components.ai.tools.AiToolEndpoint.Query;
import sk.iway.iwcm.components.structuremirroring.GroupMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.MirroringService;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyEntity;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyRepository;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupEditorField;
import sk.iway.iwcm.doc.GroupPublisher;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.GroupsTreeService;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.service.DeleteMirrorsService;
import sk.iway.iwcm.editor.service.DeleteRequestContext;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableResponse;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.multiweb.MultiWebService;
import sk.iway.iwcm.system.spring.NullAwareBeanUtils;
import sk.iway.iwcm.system.spring.events.WebjetEvent;
import sk.iway.iwcm.system.spring.events.WebjetEventType;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

/**
 * Rest controlle pre dtatabulku v administracii web stranky #44836
 */
@RestController
@Datatable(clientSidePaging = true)
@RequestMapping(value = "/admin/rest/groups")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
@AiTool(description = "components.ai.tools.groups.context", exclude = {"findByColumns", "getSum", "rowReorder"})
@AiToolResultLink(value = "/admin/v9/webpages/web-pages-list/?groupid={id}", idField = "groupId",
    excludeSubmittedIds = true, permission = "menuWebpages")
@AiToolEndpoint(method = "getAll", query = {
    @Query(name = "groupId", description = "Parent folder to list. For template or user-group searches, supply it to search direct children or omit it to search all accessible folders."),
    @Query(name = "userGroupId", description = "List folders restricted to this user group."),
    @Query(name = "tempId", description = "List folders using this template.")
})
@AiToolEndpoint(method = "getOne", query = {
    @Query(name = "groupId", description = "Parent folder when loading defaults with id=-1."),
    @Query(name = "schedulerId", description = "Scheduled version of the selected existing folder.")
})
@AiToolEndpoint(method = "add", requiredBody = {"editorFields.parentGroupDetails.groupId", "editorFields.defaultDocDetails.docId"})
@AiToolEndpoint(method = "edit", requiredBody = {"editorFields.parentGroupDetails.groupId", "editorFields.defaultDocDetails.docId"})
public class GroupsRestController extends DatatableRestControllerV2<GroupDetails, Long> {

    // The route, derived values and GroupEditorField.toGroupDetails supply these independently of folder settings.
    private static final Set<String> NON_SETTING_FIELDS = Set.of("groupId", "navbar", "fullPath", "editorFields",
            "parentGroupId", "defaultDocId", "logonPageDocId", "passwordProtected");

    private final GroupSchedulerDtoRepository groupSchedulerDtoRepository;
    private TranslationKeyRepository translationKeyRepository;
    private EditorFacade editorFacade;
    private final ApproveService approveService;
    private final DeleteMirrorsService deleteMirrorsService;

    public GroupsRestController(GroupSchedulerDtoRepository groupSchedulerDtoRepository, TranslationKeyRepository translationKeyRepository, EditorFacade editorFacade, ApproveService approveService, DeleteMirrorsService deleteMirrorsService) {
        super(null);
        this.groupSchedulerDtoRepository = groupSchedulerDtoRepository;
        this.translationKeyRepository = translationKeyRepository;
        this.editorFacade = editorFacade;
        this.approveService = approveService;
        this.deleteMirrorsService = deleteMirrorsService;
    }

    /** Checks a folder ID without loading its editor fields. */
    @GetMapping("/exists/{id}")
    public boolean exists(@PathVariable("id") int id) {
        return WebpagesService.isExistingGroupEditable(getUser(), id);
    }

    /**
     * Previews additional mirrored folders affected by deleting the selected folders, without deleting data.
     * Called by {@code bindDeleteMirrors} when the folder delete confirmation opens, before submission is enabled.
     *
     * @param ids IDs of the folders selected for deletion
     * @return unique additional mirrors with accessible paths and a flag indicating any inaccessible mirrors
     */
    @AiToolDescription(readOnly = true)
    @PostMapping("/deletion-preview")
    public DeleteMirrorsResult getDeletionPreview(@RequestParam("ids") List<Integer> ids) {
        return deleteMirrorsService.getGroupMirrors(ids, getUser());
    }

    @Override
    public Page<GroupDetails> getAllItems(Pageable pageable) {
        HttpServletRequest request = getRequest();
        int userGroupId = Tools.getIntValue(request.getParameter("userGroupId"), -1);
        int tempId = Tools.getIntValue(request.getParameter("tempId"), -1);
        int groupId = Tools.getIntValue(request.getParameter("groupId"), 0);
        if (userGroupId == -1 && tempId == -1) {
            DatatablePageImpl<GroupDetails> page = getAllItems(groupId, request);
            if (page == null) return new DatatablePageImpl<>(List.of());
            processFromEntity(page, ProcessItemAction.GETALL);
            return page;
        }

        // The editor gives userGroupId precedence. Tools can combine both filters and specify a parent.
        var results = userGroupId != -1 ? getAllItemsByUserGroupId(groupId, request, userGroupId)
                : getAllItemsByTempId(groupId, request, tempId);
        if (!AiToolService.isToolRequest(request, GroupsRestController.class)) return results;
        Identity user = getUser();
        boolean parentSpecified = request.getParameter("groupId") != null;
        return new DatatablePageImpl<>(results.stream()
                .filter(folder -> !parentSpecified || folder.getParentGroupId() == groupId)
                .filter(folder -> tempId == -1 || folder.getTempId() == tempId)
                .filter(WebpagesService::isInCurrentDomain)
                .filter(folder -> GroupsDB.isGroupEditable(user, folder.getGroupId()))
                .toList());
    }

    public static DatatablePageImpl<GroupDetails> getAllItemsByUserGroupId(int groupId, HttpServletRequest request, int userGroupId) {
        return searchGroups(groupId, request, service -> service.getGroupsByPasswordProtected(userGroupId));
    }

    public static DatatablePageImpl<GroupDetails> getAllItemsByTempId(int groupId, HttpServletRequest request, int tempId) {
        return searchGroups(groupId, request, service -> service.getGroupsByTemplateId(tempId));
    }

    private static DatatablePageImpl<GroupDetails> searchGroups(int groupId, HttpServletRequest request,
            Function<WebpagesService, List<GroupDetails>> search) {
        Identity user = UsersDB.getCurrentUser(request);
        if (user == null) return new DatatablePageImpl<>(List.of());
        WebpagesService ws = new WebpagesService(groupId, user, Prop.getInstance(request), request);
        return new DatatablePageImpl<>(GroupsTreeService.filterByPerms(search.apply(ws), user));
    }

    public static DatatablePageImpl<GroupDetails> getAllItems(int groupId, HttpServletRequest request) {

        Identity user = UsersDB.getCurrentUser(request);

        if (GroupsDB.isGroupEditable(user, groupId)==false) return null;

        WebpagesService ws = new WebpagesService(groupId, user, Prop.getInstance(request), request);
        List<GroupDetails> result = new ArrayList<>();

        GroupDetails group = ws.getGroup();
        if (group != null)
            result.add(group);

        if (groupId > 0) {
            //ziskaj aj podadresare
            List<GroupDetails> subGroups = GroupsDB.getInstance().getGroups(groupId);
            if (subGroups != null) result.addAll(subGroups);
        }

        DatatablePageImpl<GroupDetails> page = new DatatablePageImpl<>(result);

        addOptions(page, ws, user, group, request);

        return page;
    }

    public static void addOptions(DatatablePageImpl<GroupDetails> page, WebpagesService ws, Identity user, GroupDetails group, HttpServletRequest request) {
        page.addOptions("lng", ws.getOptionsLanguages(request), "label", "value", false);
        page.addOptions("internal", ws.getOptionsInternal(), "label", "value", false);
        page.addOptions("tempId", ws.getTemplates(false), "tempName", "tempId", false);
        page.addOptions("newPageDocIdTemplate", ws.getOptionsNewPageHTMLCode(), "label", "value", false);
        page.addOptions("showInNavbar", ws.getOptionsNavbar(false), "label", "value", false);
        page.addOptions("loggedShowInNavbar", ws.getOptionsNavbar(true), "label", "value", false);
        page.addOptions("showInSitemap", ws.getOptionsSitemap(false), "label", "value", false);
        page.addOptions("loggedShowInSitemap", ws.getOptionsSitemap(true), "label", "value", false);
        page.addOptions("menuType", ws.getMenuType(false), "label", "value", false);
        page.addOptions("loggedMenuType", ws.getMenuType(true), "label", "value", false);
        page.addOptions("editorFields.emails", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_EMAIL), "userGroupName", "userGroupId", false);
        page.addOptions("editorFields.permisions", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_PERMS), "userGroupName", "userGroupId", false);
    }

    @Override
    public GroupDetails getOneItem(long id) {
        Identity user = UsersDB.getCurrentUser(getRequest());

        GroupsDB groupsDB = GroupsDB.getInstance();
        GroupDetails group = null;
        int schedulerId = Tools.getIntValue(getRequest().getParameter("schedulerId"), -1);

        // Create new group
        if (id == -1) {
            // Get groupID from new group is made (it's parentGroupId)
            int parentGroupId = Tools.getIntValue(getRequest().getParameter("groupId"), 0);

            if (GroupsDB.isGroupEditable(user, parentGroupId)==false)
                throwError("admin.editor_dir.dontHavePermsForThisDir");
            if (parentGroupId > 0 && groupsDB.getGroup(parentGroupId) == null)
                throwError("java.GroupsTreeRestController.move.group_not_found", String.valueOf(parentGroupId));

            group = groupsDB.getNewGroupDetails("", parentGroupId);
            group.setDomainName(Constants.getBoolean("multiDomainEnabled") ? DocDB.getDomain(getRequest()) : "");
        } else if (schedulerId > 0) {
            // A scheduler ID identifies a version independently of the folder ID in the URL.
            group = groupSchedulerDtoRepository.findById((long) schedulerId)
                    .filter(version -> version.getGroupId() != null && version.getGroupId().longValue() == id)
                    .map(GroupSchedulerDtoMapper.INSTANCE::groupSchedulerDtoToGroup).orElse(null);
            if (group == null) throwError("datatables.error.recordIsNotEditable");
        } else {
            group = groupsDB.getGroup((int) id);
            if (group == null) throwError("java.GroupsTreeRestController.move.group_not_found", String.valueOf(id));
        }
        GroupEditorField gef = new GroupEditorField();
        group = gef.fromGroupDetails(group);

        if (group.getGroupId()>0 && GroupsDB.isGroupEditable(user, group.getGroupId())==false) {
            throwError("admin.editor_dir.dontHavePermsForThisDir");
        }

        return group;
    }

    @Override
    public GroupDetails insertItem(GroupDetails entity) {
        return editItem(entity, 0);
    }

    @Override
    protected void prepareEntityForCreate(GroupDetails entity) {
        super.prepareEntityForCreate(entity);
        prepareToolFolderId(getRequest(), entity, null);
    }

    @Override
    protected void prepareEntityIdForUpdate(GroupDetails entity, long id) {
        super.prepareEntityIdForUpdate(entity, id);
        prepareToolFolderId(getRequest(), entity, id);
    }

    /** GroupDetails has no JPA identifier. A null target means a new folder. */
    private static void prepareToolFolderId(HttpServletRequest request, GroupDetails entity, Long id) {
        if (!AiToolService.isToolRequest(request, GroupsRestController.class)) return;
        if (id == null) {
            if (entity.getGroupId() > 0) throw new InvalidFolderToolInput("Omit groupId when creating a folder.");
            return;
        }
        if (id <= 0 || id > Integer.MAX_VALUE) {
            throw new InvalidFolderToolInput("The target groupId must be a positive 32-bit integer.");
        }
        if (entity.getGroupId() > 0 && entity.getGroupId() != id) {
            throw new InvalidFolderToolInput("groupId must match the target folder ID.");
        }
        int groupId = id.intValue();
        // A parent or mirror may already have deleted this row during the same batch.
        if (!DeleteRequestContext.isDeleted(GroupDetails.class, groupId)
                && !WebpagesService.isExistingGroupEditable(UsersDB.getCurrentUser(request), groupId)) {
            throw InvalidFolderToolInput.unavailable(groupId);
        }
        entity.setGroupId(groupId);
    }

    @Override
    public void beforeSave(GroupDetails entity) {
        if (InitServlet.isTypeCloud() && "cloud".equals(Constants.getInstallName()) && CloudToolsForCore.isControllerDomain()==false) {
            //force current domain for WebJET Cloud
            entity.setDomainName(CloudToolsForCore.getDomainName());
        }
        super.beforeSave(entity);
    }

    @Override
    public void beforeDuplicate(GroupDetails entity) {
        entity.setSyncId(0);
        entity.setDefaultDocId(-1);
        entity.getEditorFields().getDefaultDocDetails().setDocId(0);
    }

    @Override
    public GroupDetails editItem(GroupDetails entity, long id) { //NOSONAR
        validateToolEditorFields(getRequest(), entity, null);
        boolean toolRequest = AiToolService.isToolRequest(getRequest(), GroupsRestController.class);
        // A tool may resubmit editor fields from an earlier response.
        if (toolRequest) entity.getEditorFields().setNotify(null);
        GroupsDB groupsDB = GroupsDB.getInstance();
        GroupDetails groupDetails = groupsDB.getGroup(entity.getGroupId());
        if (entity.getGroupId() > 0 && toolRequest) {
            // The folder may have disappeared since validation. Never fall back to a new folder for an edit.
            if (groupDetails == null) throw InvalidFolderToolInput.unavailable(entity.getGroupId());
            restoreOmittedToolFields(entity, groupDetails, id);
        }
        // insertItem delegates here with id 0, even when the submitted folder has a source ID.
        validatePublicationPlan(entity.getEditorFields(), id > 0 && groupDetails != null, null, null);
        entity.getEditorFields().toGroupDetails(entity);
        Identity user = getUser();
        List<String> errors = new ArrayList<>();
        if (!this.canModifyThisGroup(entity, user, "editDir", errors)) {
            throwError(errors);
            return entity;
        }

        // Check the proposed parent chain before saving, including for direct REST calls that skip Editor validation.
        // Reject missing ancestors, cycles, and moves into the folder itself or any of its descendants.
        String parentError = getParentHierarchyError(groupsDB, entity.getGroupId(), entity.getParentGroupId());
        if (parentError != null) throwConstraintViolation(parentError);

        if (entity.getSortPriority() == -1) {
            //calculate new sort priority
            entity.setSortPriority(groupsDB.getDefaultSortPriority(entity.getParentGroupId()));
        }

        GroupDetails oldGroupDetails = null;
        try {
            if (groupDetails != null) {
                oldGroupDetails = (GroupDetails) groupDetails.clone();
            }
        } catch (CloneNotSupportedException e) {
            Logger.error(GroupsRestController.class, e);
        }
        if (groupDetails == null) {
            groupDetails = new GroupDetails();
        }

        // With neither checkbox selected, only the edited folder's stored domain changes.
        // "Change domain redirects" also applies the domain to its subtree and migrates domain settings.
        // "All folders" includes all language roots on the old domain. The redirects choice stays independent.
        boolean changeDomainSettings = entity.getEditorFields().isForceDomainNameChange();
        // Creating a folder or assigning its first domain leaves no previous domain to migrate.
        boolean namedDomainChanged = oldGroupDetails != null && Tools.isNotEmpty(oldGroupDetails.getDomainName())
            && Tools.isNotEmpty(entity.getDomainName()) && !oldGroupDetails.getDomainName().equalsIgnoreCase(entity.getDomainName());
        Set<Integer> allDomainGroupIds = Set.of();
        if (namedDomainChanged && entity.getEditorFields().isRenameAllDomainGroups() && Constants.getBoolean("multiDomainEnabled")
                && !InitServlet.isTypeCloud() && oldGroupDetails.getParentGroupId() == 0 && entity.getParentGroupId() == 0) {
            allDomainGroupIds = getDomainGroupsToRename(groupsDB, oldGroupDetails.getDomainName(), user);
        }
        boolean renameAll = !allDomainGroupIds.isEmpty();

        // Renaming a root can change the domain inherited by System even with both checkboxes off.
        String systemGroupIds = null;
        if (namedDomainChanged && (entity.getParentGroupId() == 0 || changeDomainSettings)
                && Constants.getBoolean("templatesUseDomainLocalSystemFolder")) {
            GroupDetails sourceSystem = groupsDB.getLocalSystemGroup(oldGroupDetails.getDomainName());
            if (sourceSystem != null) {
                GroupDetails targetSystem = groupsDB.getLocalSystemGroup(entity.getDomainName());
                if (targetSystem != null && targetSystem.getGroupId() != sourceSystem.getGroupId()) {
                    // An explicit nested domain stays in place unless we also update the subtree.
                    boolean followsParent = sourceSystem.getParentGroupId() == entity.getGroupId()
                        && (changeDomainSettings || !Constants.getBoolean("multiDomainEnableNested") || Tools.isEmpty(sourceSystem.getDomainName()));
                    if (renameAll || followsParent || sourceSystem.getGroupId() == entity.getGroupId()) {
                        throwError("groupedit.domainSystemConflict");
                    }
                } else if (changeDomainSettings && !renameAll && sourceSystem.getParentGroupId() == 0) {
                    // A top-level System needs a separate update. Nested folders follow their language root.
                    systemGroupIds = groupsDB.getSubgroupsIds(sourceSystem.getGroupId());
                }
            }
        }

        if (changeDomainSettings) {
            if (oldGroupDetails != null && entity.getGroupName().equals(oldGroupDetails.getDomainName())) {
                //if group name is same as domain name, we also update group name to reflect new domain name
                entity.setGroupName(entity.getDomainName());
            }
            if (oldGroupDetails != null && entity.getNavbarName().equals(oldGroupDetails.getDomainName())) {
                //if group name is same as domain name, we update group navbar too
                entity.setNavbarName(entity.getDomainName());
            }
        }

        boolean forceReload = false;
        boolean forceReloadNewDomainName = false;

        //data for multiweb
        boolean isControllerDomain = CloudToolsForCore.isControllerDomain();
        UserDetails controllerUser = null;
        String oldDomain = null;
        if (isControllerDomain) {
            //we use this user later as new user for new domain
            controllerUser = UsersDB.getUser(user.getUserId());
        }

        RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
        if (Tools.isNotEmpty(entity.getDomainName()) && Constants.getBoolean("multiDomainEnabled")==true) {
            //nastav do RequestBeanu domenu nastavenu v entite
            if (rb.getDomain().equalsIgnoreCase(entity.getDomainName())==false) {
                oldDomain = rb.getDomain();
                rb.setDomain(entity.getDomainName());
                forceReloadNewDomainName = true;
            }
        }

        boolean isEdit = entity.getGroupId() > 0;
        // Only mirroring assigns sync IDs. A tool may send a copied or stale editor record.
        if (toolRequest) entity.setSyncId(isEdit ? groupDetails.getSyncId() : 0);

        boolean needApproval = false;

        // If its create, we need use parent group id
        approveService.loadApproveTables( isEdit ? groupDetails.getGroupId() : entity.getParentGroupId() );

        // Check if folder change needs approval
        if (approveService.needApprove() && approveService.isSelfApproved() == false) {
            needApproval = true;
            try {
                //groupDetails musime naklonovat lebo je z cache a pre futureSchedule ho nemozeme zmenit
                groupDetails = (GroupDetails) groupDetails.clone();
            } catch (CloneNotSupportedException e) {
                Logger.error(GroupsRestController.class, e);
            }
        }

        // A requested plan must never fall through to a live save if its date expires.
        boolean isScheduledForPublication = entity.getEditorFields().isPublishPlan();
        if (isScheduledForPublication) {
            if(needApproval) {
                throwError("Cant schedule for publication when approval is needed.");
                return entity;
            }

            try {
                //groupDetails musime naklonovat lebo je z cache a pre futureSchedule ho nemozeme zmenit
                groupDetails = (GroupDetails) groupDetails.clone();
            } catch (CloneNotSupportedException e) {
                Logger.error(GroupsRestController.class, e);
            }
        }

        if (renameAll && (needApproval || isScheduledForPublication)) {
            // Scheduled and pending edits store one folder and cannot replay a domain-wide rename.
            throwError("groupedit.domainRenameImmediate");
        }

        // External /images and /files follow the domain name even when redirects stay unchanged.
        // Check for a collision before updating the cached folder or saving it to the database.
        IwcmFile oldDir = null;
        IwcmFile newDir = null;
        boolean moveStaticFiles = false;
        if ((changeDomainSettings || renameAll) && namedDomainChanged
                && Constants.getBoolean("enableStaticFilesExternalDir") && FilePathTools.isExternalDirs()) {
            oldDir = new IwcmFile(FilePathTools.getDomainBaseFolder(oldGroupDetails.getDomainName()));
            newDir = new IwcmFile(FilePathTools.getDomainBaseFolder(entity.getDomainName()));
            // Adding or removing "www." can leave both domains in the same directory.
            moveStaticFiles = !oldDir.getAbsolutePath().equals(newDir.getAbsolutePath()) && oldDir.exists();
            if (renameAll && moveStaticFiles && newDir.exists()) {
                throwError("java.GalleryTreeRestController.directory_already_exists", newDir.getName());
            }
        }

        //aby sa nam do entity dokopirovali chybajuce property
        String[] alwaysCopyProperties = {"showInNavbar", "showInSitemap", "loggedShowInNavbar", "loggedShowInSitemap"};
        NullAwareBeanUtils.copyProperties(entity, groupDetails, Arrays.asList(alwaysCopyProperties), (String[]) null);
        entity.getEditorFields().toGroupDetails(groupDetails);

        if (isScheduledForPublication) {
            // musime spravit kopiu GroupDetails aby sme si neprepisali cachovany/aktualny zaznam
            scheduleFutureUpdate(groupDetails, user);
            return entity;
        }

        boolean autoCreatePages = Constants.getBoolean("groupCreateBlankWebpageAfterCreate") && !user.isDisabledItem("addPage");
        boolean createBlankPage = !isEdit && groupDetails.getDefaultDocId() < 1 && autoCreatePages;
        boolean deferAfterSave = isEdit && !needApproval && entity.getEditorFields().appliesToSubgroups();
        if (!isEdit) {
            if (needApproval) groupDetails.setInternal(true);
            // The pending approval or the assignment of the new default page writes the first history entry.
            boolean saveHistoryNow = !needApproval && !createBlankPage;
            if (!groupsDB.setGroup(groupDetails, true, saveHistoryNow)) {
                throwError("datatables.error.system.js");
                return entity;
            }
        } else if (!needApproval) {
            if (deferAfterSave) new WebjetEvent<>(groupDetails, WebjetEventType.ON_START).publishEvent();
            boolean saved;
            if (deferAfterSave && entity.getEditorFields().isForceInternalToSubgroups()) {
                saved = groupsDB.updateGroupWithSubgroupVisibility(groupDetails);
                groupsDB = GroupsDB.getInstance();
                forceReload = true;
            } else {
                saved = groupsDB.setGroup(groupDetails, !deferAfterSave);
            }
            if (!saved) {
                throwError("datatables.error.system.js");
                return entity;
            }
        }
        entity.setGroupId(groupDetails.getGroupId());

        int createdEmptyWebPageDocId = -1;
        if (createBlankPage) {
            if (needApproval) EditorFacade.setSkipApproving(groupDetails.getGroupId());
            DocDetails docDetails = editorFacade.createEmptyWebPage(groupDetails, null);
            if (docDetails != null) createdEmptyWebPageDocId = docDetails.getDocId();
        }

        if (needApproval) {
            // Create a pending approval record in groups_scheduler
            GroupSchedulerDto pendingDto = buildPendingGroupSchedulerDto(groupDetails, false, user);
            pendingDto.setGroupId(groupDetails.getGroupId());
            if(createdEmptyWebPageDocId != -1) pendingDto.setDefaultDocId(createdEmptyWebPageDocId);
            // Keep the requested visibility for approval even when the new folder is temporarily hidden.
            pendingDto.setInternal(entity.isInternal());
            pendingDto = groupSchedulerDtoRepository.save(pendingDto);

            approveService.sendGroupApproveRequestEmail(pendingDto, oldGroupDetails, null);
            var notice = new NotifyBean(getProp().getText("approve.group.notification.title"),
                    approveService.getApproverNotifBody(isEdit ? "approve.group.notification.text" : "approve.group.new.notification.text"),
                    NotifyBean.NotifyType.INFO, 5000);
            addNotify(notice);

            if (toolRequest && !AiToolService.isEditorToolRequest(getRequest())) {
                // Direct writes return just the row. Its editor fields can be shared with a cached folder.
                GroupDetails result = isEdit ? oldGroupDetails : entity;
                var fields = new GroupEditorField();
                if (result.getEditorFields() != null) NullAwareBeanUtils.copyProperties(result.getEditorFields(), fields);
                // The tool input schema requires an array if a later request echoes the notice.
                notice.setButtons(List.of());
                fields.setNotify(List.of(notice));
                result.setEditorFields(fields);
                if (!isEdit) result.setInternal(groupDetails.isInternal());
            }
            if (isEdit) return oldGroupDetails;
        }

        if (createdEmptyWebPageDocId > 0) {
            // The folder cache can share the submitted editor fields. Replace the page selector only on the returned row.
            entity.setDefaultDocIdNoNavbar(createdEmptyWebPageDocId);
            var fields = new GroupEditorField();
            NullAwareBeanUtils.copyProperties(entity.getEditorFields(), fields);
            fields.setDefaultDocDetails(WebpagesService.getBasicDoc(createdEmptyWebPageDocId));
            entity.setEditorFields(fields);
        }

        boolean docsRefresh = false;
        boolean refreshGroupsDB = false;
        int groupId = entity.getGroupId();
        try {
            if (entity.getEditorFields().isForceLngToSubFolders()) {
                refreshGroupsDB = true;
                groupsDB.setLngToSubGroups(groupId, entity.getLng());
            }

            if (entity.getEditorFields().isPasswordProtectedSubFolders()) {
                refreshGroupsDB = true;
                groupsDB.setPermissionToSubgroups(groupId, groupDetails.getPasswordProtected());
            }

            if (entity.getEditorFields().isForceTemplateToSubgroupsAndPages()) {
                // Use the committed hierarchy even if a cluster cache refresh is still pending.
                refreshGroupsDB = true;
                groupsDB = GroupsDB.getInstance(true);
                groupsDB.setTemplateToSubgroups(groupId, groupDetails.getTempId());
                groupsDB.setTemplateToSubpages(groupId, groupDetails.getTempId());
                docsRefresh = true;
            }
        } finally {
            if (refreshGroupsDB) groupsDB = GroupsDB.getInstance(true);
        }

        if (entity.getEditorFields().isForceUrlDirNameChange()) {
            WebpagesService.regenerateUrl(groupId, user, getRequest(), false);
        }

        WebpagesService ws = new WebpagesService(groupId, UsersDB.getCurrentUser(getRequest()), getProp(), getRequest());
        if (entity.getEditorFields().isForceMenuTypeSubfolders()) {
            ws.setAttributeToSubgroups(groupId, "menu_type", entity.getMenuType());
            forceReload = true;
        }
        if (entity.getEditorFields().isForceNavbarSubfolders()) {
            ws.setAttributeToSubgroups(groupId, "show_in_navbar", entity.getShowInNavbar());
            forceReload = true;
        }
        if (entity.getEditorFields().isForceSitemapSubfolders()) {
            ws.setAttributeToSubgroups(groupId, "show_in_sitemap", entity.getShowInSitemap());
            forceReload = true;
        }
        if (entity.getEditorFields().isForceLoggedMenuTypeSubfolders()) {
            ws.setAttributeToSubgroups(groupId, "logged_menu_type", entity.getLoggedMenuType());
            forceReload = true;
        }
        if (entity.getEditorFields().isForceLoggedNavbarSubfolders()) {
            ws.setAttributeToSubgroups(groupId, "logged_show_in_navbar", entity.getLoggedShowInNavbar());
            forceReload = true;
        }
        if (entity.getEditorFields().isForceLoggedSitemapSubfolders()) {
            ws.setAttributeToSubgroups(groupId, "logged_show_in_sitemap", entity.getLoggedShowInSitemap());
            forceReload = true;
        }

        if (!isEdit && entity.getEditorFields().isForceInternalToSubgroups()) {
            ws.setAttributeToSubgroups(groupId, "internal", groupDetails.isInternal());
            forceReload = true;
        }

        if (entity.getEditorFields().isForcePriorityRecalculation()) {
            groupsDB.regenerateSortPriority(groupId);
            forceReload = true;
        }

        /*
        TODO: tuto moznost Zmeniť podstránkam spôsob zobrazovania na: v novom forme nemame navrhnutu, da sa cez DT a hromadnu editaciu
        if (entity.getMenuTypeSubdocs() != null && !("noChange".equals(entity.getMenuTypeSubdocs()))) {
            groupsDB.setMenuVisibilityToSubpages(groupId, entity.getMenuTypeSubdocs());
            docsRefresh = true;
        }*/

        if(entity.getEditorFields().isPasswordProtectedSubFolders()) {
            ws.setAttributeToSubgroups(groupId, "password_protected", entity.getPasswordProtected());
            forceReload = true;
        }
        if (entity.getEditorFields().isForceNewPageDocIdTemplateSubFolders()) {
            ws.setAttributeToSubgroups(groupId, "new_page_docid_template", entity.getNewPageDocIdTemplate());
            forceReload = true;
        }

        Set<String> originalDomains = new LinkedHashSet<>();
        if (namedDomainChanged && Constants.getBoolean("multiDomainEnabled")) {
            originalDomains.add(oldGroupDetails.getDomainName());
        }

        int parGroupId = entity.getParentGroupId();
        boolean domainRenamed = false;
        if ((parGroupId < 1 || Constants.getBoolean("multiDomainEnableNested")) && Tools.isNotEmpty(entity.getDomainName()) && (changeDomainSettings || renameAll))
        {
            if(parGroupId < 1) {
                docsRefresh = true;
            }

            domainRenamed = true;
            forceReloadNewDomainName = true;

            if (renameAll) {
                // Update only explicit matches. Children inherit the rename and nested domains keep their own names.
                Adminlog.add(Adminlog.TYPE_GROUP, "Rename domain from " + oldGroupDetails.getDomainName() + " to " + entity.getDomainName(), entity.getGroupId(), entity.getTempId());
                new SimpleQuery().execute("UPDATE groups SET domain_name=? WHERE LOWER(domain_name)=? AND " + DB.getInCondition("group_id", allDomainGroupIds),
                    entity.getDomainName(), oldGroupDetails.getDomainName());
            } else if (InitServlet.isTypeCloud() && oldGroupDetails != null && Tools.isNotEmpty(oldGroupDetails.getDomainName())) {
                // MultiWeb always renames the entire domain.
                Adminlog.add(Adminlog.TYPE_GROUP, "Rename MultiWeb domain from " + oldGroupDetails.getDomainName() + " to " + entity.getDomainName(), entity.getGroupId(), entity.getTempId());
                new SimpleQuery().execute("UPDATE groups SET domain_name=? WHERE domain_name=?", entity.getDomainName(), oldGroupDetails.getDomainName());
            } else {
                // A single-branch rename also includes a top-level System if the target has none.
                String groupIds = groupsDB.getSubgroupsIds(entity.getGroupId());
                if (!originalDomains.isEmpty() && Constants.getBoolean("multiDomainEnableNested")) {
                    // The root is already saved. Capture the nested hosts before the subtree updates overwrite them.
                    String affectedIds = systemGroupIds == null ? groupIds : groupIds + "," + systemGroupIds;
                    for (int folderId : Tools.getTokensInt(affectedIds, ",")) {
                        GroupDetails folder = groupsDB.getGroup(folderId);
                        if (folder != null && Tools.isNotEmpty(folder.getDomainName())) originalDomains.add(folder.getDomainName());
                    }
                    originalDomains.remove(entity.getDomainName());
                }
                Adminlog.add(Adminlog.TYPE_GROUP, "Force domain to subgroups: " + groupIds, entity.getGroupId(), entity.getTempId());
                new SimpleQuery().execute("UPDATE groups SET domain_name=? WHERE " + DB.getInCondition("group_id", groupIds),entity.getDomainName());

                if (systemGroupIds!=null) {
                    Adminlog.add(Adminlog.TYPE_GROUP, "Force domain to system subgroups: " + systemGroupIds, -1, -1);

                    new SimpleQuery().execute("UPDATE groups SET domain_name=? WHERE " + DB.getInCondition("group_id", systemGroupIds), entity.getDomainName());
                }
            }

            // Only the redirects checkbox migrates redirects, dictionary entries and domain-prefixed settings.
            if (changeDomainSettings && namedDomainChanged)
            {
                new SimpleQuery().execute("UPDATE url_redirect SET domain_name=? WHERE domain_name=?",entity.getDomainName(), oldGroupDetails.getDomainName());
                new SimpleQuery().execute("UPDATE dictionary SET domain=? WHERE domain=?",entity.getDomainName(),oldGroupDetails.getDomainName());
            }

            if (moveStaticFiles) {
                Adminlog.add(Adminlog.TYPE_GROUP, "Changed domain, old domain: '"+oldGroupDetails.getDomainName()+"', new domain: '"+entity.getDomainName()+"', files from "+oldDir.getAbsolutePath()+" to "+newDir.getAbsolutePath(), 0, 0);
                // Across filesystems, keep the source until every file has been copied.
                if (!oldDir.renameTo(newDir)) {
                    // A bulk rename must not merge into a directory created during the save.
                    if ((!renameAll || newDir.mkdirs()) && FileTools.copyTree(oldDir, newDir)) {
                        FileTools.deleteDirTree(oldDir);
                    } else {
                        addNotify(new NotifyBean(getProp().getText("java.GroupsTreeRestController.move.renamed_failed"), newDir.getName(), NotifyBean.NotifyType.ERROR));
                    }
                }
            }

            // Reload after the SQL updates so the System lookup below sees the renamed folders.
            groupsDB = GroupsDB.getInstance(true);

            if (changeDomainSettings && namedDomainChanged && Constants.isConstantsAliasSearch()) {
                //premenovat konf. premenne s domenovym prefixom
                List<ConfDetails> confList = ConfDB.getConfig(oldGroupDetails.getDomainName());
                for (ConfDetails conf : confList) {
                    String name = Tools.replace(conf.getName(), oldGroupDetails.getDomainName(), entity.getDomainName());
                    ConfDB.setName(name, conf.getValue());
                    ConfDB.deleteName(conf.getName());
                }

                //premenovat prekladove texty s domenovym prefixom
                List<TranslationKeyEntity> props = translationKeyRepository.findAllByKeyStartsWith(oldGroupDetails.getDomainName());
                for (TranslationKeyEntity prop : props) {
                    String key = Tools.replace(prop.getKey(), oldGroupDetails.getDomainName(), entity.getDomainName());
                    try {
                        prop.setKey(key);
                        translationKeyRepository.save(prop);
                    } catch (Exception ex) {
                        //mozno uz existuje
                    }
                }
                if (props.size()>0) {
                    Prop.getInstance(true);
                }
            }

            getRequest().getSession().setAttribute("preview.editorDomainName", entity.getDomainName());
            setForceReload(true);
        }

        if (!originalDomains.isEmpty()) {
            if (!domainRenamed) groupsDB = GroupsDB.getInstance(true);
            PageKeywordsService keywords = PageKeywordsService.getInstance();
            for (String originalDomain : originalDomains) {
                keywords.renameDomain(originalDomain, entity.getDomainName());
            }
        }

        boolean restoreControllerDomain = false;
        // Reuse an existing System even when it lives under a language root. Create one only for a domain without it.
        if (entity.getParentGroupId()<1 && Tools.isNotEmpty(entity.getDomainName()) && Constants.getBoolean("templatesUseDomainLocalSystemFolder")) {
            GroupDetails localSystem = groupsDB.getLocalSystemGroup(entity.getDomainName());
            if (localSystem == null) {
                localSystem = new GroupDetails();
                localSystem.setGroupName("System");
                localSystem.setNavbarName("System");
                localSystem.setParentGroupId(0);
                localSystem.setInternal(true);
                localSystem.setUrlDirName("system");
                localSystem.setDomainName(entity.getDomainName());
                localSystem.setTempId(entity.getTempId());
                localSystem.setSortPriority(1000);
                localSystem.setMenuType(GroupDetails.MENU_TYPE_HIDDEN);
                localSystem.setLoggedMenuType(-1);
                groupsDB.setGroup(localSystem, true, !autoCreatePages);
                groupsDB = GroupsDB.getInstance(true);

                DocDetails localSystemDoc = null;
                if (autoCreatePages) {
                    localSystemDoc = editorFacade.createEmptyWebPage(localSystem, null);
                }

                //vytvor podadresare Hlavicky, Paticky, Menu
                Prop prop = getProp();
                String[] keys = {"groupslist.system.header", "groupslist.system.footer", "groupslist.system.menu"};
                Map<String, Integer> systemDocIds = new HashMap<>();
                if (localSystemDoc != null) systemDocIds.put("localSystemDoc", localSystemDoc.getDocId());
                int sortPriority = 0;
                for (String key : keys) {
                    String name = prop.getText(key);

                    sortPriority+=Constants.getInt("sortPriorityIncrementGroup");
                    //vytvor podadresare
                    GroupDetails subgroup = new GroupDetails();
                    subgroup.setGroupName(name);
                    subgroup.setNavbarName(name);
                    subgroup.setParentGroupId(localSystem.getGroupId());
                    subgroup.setInternal(true);
                    subgroup.setUrlDirName(DocTools.removeChars(name, true));
                    subgroup.setDomainName(entity.getDomainName());
                    subgroup.setTempId(entity.getTempId());
                    subgroup.setSortPriority(sortPriority);
                    subgroup.setMenuType(GroupDetails.MENU_TYPE_HIDDEN);
                    subgroup.setLoggedMenuType(-1);
                    // The shared System page stays the default when the header, footer or menu page is added.
                    if (localSystemDoc != null) subgroup.setDefaultDocId(localSystemDoc.getDocId());
                    groupsDB.setGroup(subgroup, true, true);

                    if (localSystemDoc != null) {
                        DocDetails webpage = editorFacade.createEmptyWebPage(subgroup, prop.getText(key+".pagetitle"));
                        systemDocIds.put(key, webpage.getDocId());
                    }
                }
                groupsDB = GroupsDB.getInstance(true);

                //for multiweb create also new user
                if (isControllerDomain && controllerUser != null) {
                    MultiWebService multiWebService = new MultiWebService(entity, localSystem, controllerUser, systemDocIds, getProp());
                    multiWebService.createNewDomain();

                    if (multiWebService.getUserNotify() != null) addNotify(multiWebService.getUserNotify());

                    //reset domain back to controller domain because otherwise page will be reloaded
                    restoreControllerDomain = true;
                    forceReload = false;
                    forceReloadNewDomainName = false;
                }
            }
        }

        try {
            if (docsRefresh) {
                DocDB.getInstance(true);
                setForceReload(true);
            }

            if (deferAfterSave) {
                // The bulk updates can replace GroupsDB. Keep the submitted options on the event only.
                GroupDetails savedGroup = GroupsDB.getInstance().getGroup(groupId);
                if (savedGroup == null) throwError("datatables.error.system.js");
                GroupDetails eventGroup = (GroupDetails) savedGroup.clone();
                eventGroup.setEditorFields(groupDetails.getEditorFields());
                new WebjetEvent<>(eventGroup, WebjetEventType.AFTER_SAVE).publishEvent();
            }
        } catch (CloneNotSupportedException ex) {
            throw new IllegalStateException(ex);
        } finally {
            if (restoreControllerDomain) {
                if (rb != null) rb.setDomain(oldDomain);
                getRequest().getSession().setAttribute("preview.editorDomainName", oldDomain);
            }
        }
        if (RequestBean.getAttribute("forceReloadTree") != null) setForceReload(true);

        if (forceReloadNewDomainName) {
            if (domainRenamed && InitServlet.isTypeCloud()) {
                //force reload to new domain after change domain name
                GroupDetails entityReload = new GroupDetails();
                entityReload.setDomainName(entity.getDomainName());
                entityReload.setGroupId(-2);
                entityReload.setEditorFields(new GroupEditorField());
                entity = entityReload;
            }

            // In the response this flag tells the editor to reload, even when only "all folders" was selected.
            entity.getEditorFields().setForceDomainNameChange(true);
            setForceReload(true);
        }

        if (oldGroupDetails!=null) {
            if (oldGroupDetails.getDefaultDocId()!=entity.getDefaultDocId()) forceReload = true;
        }
        if (forceReload) {
            setForceReload(true);
        }

        return entity;
    }

    /** Checks access and approval before any of the affected folders are saved. */
    private Set<Integer> getDomainGroupsToRename(GroupsDB groupsDB, String oldDomain, Identity user) {
        if (user.isDisabledItem("multiDomain")) throwError("admin.editor_dir.dontHavePermsForThisDir");
        Set<Integer> ids = new HashSet<>();
        for (GroupDetails group : groupsDB.getGroupsAll()) {
            int id = group.getGroupId();
            // Inherited domains change with their parent even when the folder's own row is unchanged.
            if (!oldDomain.equals(group.getDomainName()) && !oldDomain.equals(groupsDB.getDomain(id))) continue;
            // System follows the domain rename. The user ID restriction applies only to direct edits in canModifyThisGroup.
            if (!GroupsDB.isGroupEditable(user, id)) throwError("admin.editor_dir.dontHavePermsForThisDir");
            ids.add(id);
        }

        // Descendants inherit approval unless the folder has its own assignment.
        Set<Integer> checkApproval = new HashSet<>(new SimpleQuery().forListInteger(
            "SELECT DISTINCT group_id FROM groups_approve WHERE " + DB.getInCondition("group_id", ids)));
        for (int id : ids) {
            if (!ids.contains(groupsDB.getGroup(id).getParentGroupId())) checkApproval.add(id);
        }
        for (int id : checkApproval) {
            approveService.loadApproveTables(id);
            if (approveService.needApprove() && !approveService.isSelfApproved()) throwError("groupedit.domainRenameImmediate");
        }

        // Without nested domains, a pending child edit takes its named parent's domain when it is saved.
        String checkParent = Constants.getBoolean("multiDomainEnableNested") ? "" :
            " AND NOT EXISTS (SELECT 1 FROM groups p WHERE p.group_id=s.parent_group_id AND NULLIF(p.domain_name, '') IS NOT NULL)";
        int pendingGroupId = new SimpleQuery().forInt("SELECT MIN(s.group_id) FROM groups_scheduler s WHERE LOWER(s.domain_name)=? AND "
            + DB.getInCondition("s.group_id", ids) + checkParent
            + " AND ((s.when_to_publish IS NOT NULL AND s.date_published IS NULL) OR (s.awaiting_approve IS NOT NULL AND s.is_delete=?))", oldDomain, false);
        if (pendingGroupId > 0) throwError("groupedit.domainRenamePending", String.valueOf(pendingGroupId));
        return ids;
    }

    @Override
    public void validateEditor(HttpServletRequest request, DatatableRequest<Long, GroupDetails> target, Identity user, Errors errors, Long id, GroupDetails entity) {
        try {
            validateFolderRow(request, target, user, errors, id, entity);
        } catch (InvalidFolderToolInput ex) {
            // Only binder validation runs before the first save. A later row can fail after earlier writes.
            ex.rejectedBeforeBatch = true;
            throw ex;
        }
    }

    private void validateFolderRow(HttpServletRequest request, DatatableRequest<Long, GroupDetails> target,
            Identity user, Errors errors, Long id, GroupDetails entity) {
        // Check the entire batch before writing. A positive create key identifies the source of a duplicate.
        prepareToolFolderId(request, entity, target.isInsert() && id <= 0 ? null : id);

        if (InitServlet.isTypeCloud() && "cloud".equals(Constants.getInstallName()) && CloudToolsForCore.isControllerDomain()==false) {
            //force current domain for WebJET Cloud
            entity.setDomainName(CloudToolsForCore.getDomainName());
        }

        if (entity.getGroupId()>0 && GroupsDB.isGroupEditable(user, entity.getGroupId())==false) {
            errors.rejectValue("errorField.groupId", "403", Prop.getInstance().getText("user.rights.no_folder_rights"));
            return;
        }

        GroupsDB groupsDB = GroupsDB.getInstance();

        if (InitServlet.isTypeCloud() && entity.getGroupId()>0)
		{
			//kontrola prav
			GroupDetails oldGroup = groupsDB.getGroup(entity.getGroupId());
			if (oldGroup == null || oldGroup.getDomainName().equals(CloudToolsForCore.getDomainName())==false)
			{
				errors.rejectValue("errorField.domainName", "403", Prop.getInstance().getText("user.rights.no_folder_rights"));
	            return;
			}

            if (Tools.isNotEmpty(entity.getDomainName()) && oldGroup.getDomainName().equalsIgnoreCase(entity.getDomainName())==false) {
                int domainCount = new SimpleQuery().forInt("SELECT COUNT(*) FROM groups WHERE LOWER(domain_name)=LOWER(?)", entity.getDomainName());
                if (domainCount > 0) {
                    errors.rejectValue("errorField.domainName", "403", Prop.getInstance(request).getText("groupedit.domain_already_exists"));
                    return;
                }
            }
		}

        if ("remove".equals(target.getAction())) {
            // Validate every selected folder before the editor starts processing the batch.
            checkToolDeletion(request, entity.getGroupId());
            return;
        }

        validateToolEditorFields(request, entity, id);
        // A duplicate has a positive source ID but still uses the create action.
        validatePublicationPlan(entity.getEditorFields(), target.isUpdate() && id > 0, id, errors);
        int parentGroupId = entity.getEditorFields().getParentGroupDetails().getGroupId();
        if (!GroupsDB.isGroupEditable(user, parentGroupId)) {
            errors.rejectValue("errorField.editorFields.parentGroupDetails", "403", Prop.getInstance().getText("user.rights.no_folder_rights"));
            return;
        }

        String parentError = getParentHierarchyError(groupsDB, entity.getGroupId(), parentGroupId);
        if (parentError != null) {
            errors.rejectValue("errorField.editorFields.parentGroupDetails", "403", Prop.getInstance(request).getText(parentError));
        }
    }

    /** Validate every Editor row before the first write and recheck direct or delayed saves. */
    private void validatePublicationPlan(GroupEditorField fields, boolean edit, Long rowId, Errors errors) {
        if (!fields.isPublishPlan()) return;
        if (edit && fields.getPublishDate() != null && fields.getPublishDate().getTime() > Tools.getNow()) return;

        String field = edit ? "editorFields.publishDate" : "editorFields.publishPlan";
        if (AiToolService.isToolRequest(getRequest(), GroupsRestController.class)) {
            String path = rowId == null ? field : "data." + rowId + "." + field;
            throw new InvalidFolderToolInput(path + (edit
                    ? " must be a future date in milliseconds since the Unix epoch or ISO 8601 format."
                    : " is only supported when editing an existing folder."));
        }

        String key = edit ? "groupedit.scheduler.futureDate" : "groupedit.scheduler.editOnly";
        if (errors == null) throwConstraintViolation(key);
        else errors.rejectValue("errorField." + field, "400", getProp().getText(key));
    }

    /** Preserve settings that a partial tool edit would otherwise overwrite with Java defaults. */
    private void restoreOmittedToolFields(GroupDetails entity, GroupDetails stored, long id) {
        Map<?, ?> row = AiToolService.submittedRow(getRequest(), id);
        // GroupDetails uses JDBC. Read the cached fields directly since getUrlDirName can change the URL and priority.
        var source = new DirectFieldAccessor(stored);
        var target = new DirectFieldAccessor(entity);
        for (var field : GroupDetails.class.getDeclaredFields()) {
            String name = field.getName();
            if (Modifier.isStatic(field.getModifiers()) || field.isAnnotationPresent(Transient.class)
                    || NON_SETTING_FIELDS.contains(name) || row.containsKey(name)) continue;
            // beforeSave can force the current Cloud domain.
            if ("domainName".equals(name) && entity.getDomainName() != null) continue;
            target.setPropertyValue(name, source.getPropertyValue(name));
        }

        // Derive an empty URL on a separate object so language names cannot reset this folder's priority.
        // Only an explicit URL reset should use the new navigation label.
        if (Tools.isEmpty((String) target.getPropertyValue("urlDirName"))) {
            var urlSource = new GroupDetails();
            urlSource.setNavbarName(row.containsKey("urlDirName") ? entity.getNavbarName() : stored.getNavbarName());
            if (Tools.isNotEmpty(urlSource.getNavbarName())) entity.setUrlDirName(urlSource.getUrlDirName());
        }

        restoreOmittedAccessGroups(entity.getEditorFields(), stored);
    }

    /** Both conversions rebuild passwordProtected. Only an explicit empty list clears a selection. */
    private static void restoreOmittedAccessGroups(GroupEditorField fields, GroupDetails stored) {
        if (Tools.isEmpty(stored.getPasswordProtected()) || (fields.getPermisions() != null && fields.getEmails() != null)) return;

        // An unresolved ID may already be included in the submitted selection.
        Set<Integer> seen = new HashSet<>();
        if (fields.getPermisions() != null) seen.addAll(Arrays.asList(fields.getPermisions()));
        if (fields.getEmails() != null) seen.addAll(Arrays.asList(fields.getEmails()));
        UserGroupsDB userGroups = UserGroupsDB.getInstance();
        List<Integer> permissions = new ArrayList<>();
        List<Integer> emails = new ArrayList<>();
        for (int groupId : Tools.getTokensInt(stored.getPasswordProtected(), ",")) {
            if (!seen.add(groupId)) continue;
            UserGroupDetails group = userGroups.getUserGroup(groupId);
            // Keep unresolved IDs in the omitted list so a partial edit cannot make a protected folder public.
            boolean email = group == null ? fields.getPermisions() != null : group.getUserGroupType() == UserGroupDetails.TYPE_EMAIL;
            if (email) emails.add(groupId);
            else permissions.add(groupId);
        }
        if (fields.getPermisions() == null) fields.setPermisions(permissions.toArray(Integer[]::new));
        if (fields.getEmails() == null) fields.setEmails(emails.toArray(Integer[]::new));
    }

    /** Check every tool row before the batch starts and direct writes before conversion. */
    private static void validateToolEditorFields(HttpServletRequest request, GroupDetails entity, Long rowId) {
        if (!AiToolService.isToolRequest(request, GroupsRestController.class)) return;
        GroupEditorField fields = entity.getEditorFields();
        if (fields == null) throw InvalidFolderToolInput.missing("editorFields");
        if (fields.getParentGroupDetails() == null) throw InvalidFolderToolInput.missing("editorFields.parentGroupDetails");
        if (fields.getDefaultDocDetails() == null) throw InvalidFolderToolInput.missing("editorFields.defaultDocDetails");
        // Direct writes require these IDs in their schema. Batch rows must distinguish an omitted ID from zero.
        if (rowId != null) {
            for (String path : List.of("editorFields.parentGroupDetails.groupId", "editorFields.defaultDocDetails.docId")) {
                if (!AiToolService.hasSubmittedField(request, rowId, path)) {
                    throw InvalidFolderToolInput.missing("data." + rowId + "." + path);
                }
            }
        }
        if (fields.isUseDefaultLogonPage()) return;
        if (fields.getLogonPage() == null) throw InvalidFolderToolInput.missing("editorFields.logonPage");

        // The editor already checked the original row key before insert or duplication reset the ID.
        if (rowId == null && AiToolService.isEditorToolRequest(request)) return;
        String path = "editorFields.logonPage.docId";
        if (!AiToolService.hasSubmittedField(request, rowId == null ? entity.getGroupId() : rowId, path)) {
            throw InvalidFolderToolInput.missing(rowId == null ? path : "data." + rowId + "." + path);
        }
    }

    private static class InvalidFolderToolInput extends IllegalArgumentException {
        private boolean rejectedBeforeBatch;

        InvalidFolderToolInput(String message) {
            super(message);
        }

        static InvalidFolderToolInput missing(String field) {
            return new InvalidFolderToolInput(field + " is required. Load the complete folder with groups_get_one.");
        }

        static InvalidFolderToolInput unavailable(int groupId) {
            return new InvalidFolderToolInput("Folder with groupId " + groupId + " does not exist or is not editable.");
        }
    }

    /** Keep tool input errors out of the DataTable handler that returns HTTP 200. */
    @ExceptionHandler(InvalidFolderToolInput.class)
    public ResponseEntity<Map<String, String>> invalidFolderToolInput(InvalidFolderToolInput ex, HttpServletResponse response) {
        if (ex.rejectedBeforeBatch) AiToolCallFilter.markInvalidArguments(response);
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    private static class PermanentFolderDeletion extends RuntimeException {}

    /** Keep this conflict separate from correctable argument errors and ordinary DataTable responses. */
    @ExceptionHandler(PermanentFolderDeletion.class)
    public ResponseEntity<Map<String, String>> permanentFolderDeletion() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", getProp().getText("editor.aiTrashOnly")));
    }

    private static void checkToolDeletion(HttpServletRequest request, int groupId) {
        if (!AiToolService.isToolRequest(request, GroupsRestController.class)) return;
        GroupsDB groups = GroupsDB.getInstance();
        requireTrashDestination(groups, groupId);
        if (!MirroringService.isEnabled(groupId)) return;
        GroupDetails stored = groups.getGroup(groupId);
        if (stored == null || "Nový podadresár".equals(stored.getGroupName())
                || Prop.getInstance(request).getText("editor.dir.new_dir").equals(stored.getGroupName())) return;
        int syncId = stored.getSyncId() > 0 ? stored.getSyncId() : GroupMirroringServiceV9.getSyncId(groupId);
        if (syncId > 1) {
            for (GroupDetails mirror : GroupMirroringServiceV9.getGroupsBySyncId(syncId, groupId)) {
                if (!DeleteRequestContext.isDeleted(GroupDetails.class, mirror.getGroupId())) {
                    requireTrashDestination(groups, mirror.getGroupId());
                }
            }
        }
    }

    private static void requireTrashDestination(GroupsDB groups, int groupId) {
        GroupDetails trash = GroupsService.groupTrashDestination(groups, groupId);
        if (trash == null || trash.getGroupId() < 1) throw new PermanentFolderDeletion();
    }

    private static String getParentHierarchyError(GroupsDB groupsDB, int groupId, int parentGroupId) {
        if (parentGroupId == 0) return null;
        if (parentGroupId < 0) return "editor.parent_group_error_missing";
        if (parentGroupId == groupId) return "editor.parent_group_error_same_folder";

        Set<Integer> visited = new HashSet<>();
        int ancestorId = parentGroupId;
        while (ancestorId > 0) {
            if (ancestorId == groupId) return "editor.parent_group_error_child_folder";
            if (!visited.add(ancestorId)) return "editor.parent_group_error_cycle";

            GroupDetails ancestor = groupsDB.getGroup(ancestorId);
            if (ancestor == null) return "editor.parent_group_error_missing";
            ancestorId = ancestor.getParentGroupId();
        }
        return null;
    }

    @Override
    public boolean deleteItem(GroupDetails entity, long id) {
        Identity user = getUser();
        if (user.isDisabledItem("deleteDir")) {
            throwError("admin.delete.deleteDirDisabled.error");
            return false;
        }
        if (entity == null || id < 1 || entity.getGroupId() != id) return false;
        int groupId = entity.getGroupId();

        // A previous selected folder may already have deleted this folder through mirroring or as a descendant.
        // Treat this row as completed instead of validating its new Trash location or deleting it again.
        if (DeleteRequestContext.isDeleted(GroupDetails.class, groupId)) return true;

        // A delete row may omit the parent or contain a stale one. Only an edit can request a move.
        GroupDetails currentGroup = GroupsDB.getInstance().getGroup(groupId);
        if (currentGroup == null) return false;

        List<String> errors = new ArrayList<>();
        if (!canModifyThisGroup(currentGroup, user, "editDir", errors)) {
            throwError(errors);
            return false;
        }

        checkToolDeletion(getRequest(), groupId);
        approveService.loadApproveTables(groupId);
        if (approveService.needApprove() && !approveService.isSelfApproved()) {
            GroupSchedulerDto pendingDto = buildPendingGroupSchedulerDto(currentGroup, true, user);
            pendingDto = groupSchedulerDtoRepository.save(pendingDto);

            approveService.sendGroupApproveDelRequestEmail(pendingDto, pendingDto.getId());

            addNotify(new NotifyBean(getProp().getText("approve.group.notification.title"), approveService.getApproverNotifBody("approve.group.delete.notification.text"), NotifyBean.NotifyType.INFO, 5000));
            return true;
        }

        return GroupsDB.deleteGroup(groupId, getRequest());
    }

    private boolean canModifyThisGroup(GroupDetails groupDetails, Identity user, String editPermName, List<String> errors) {
        if (groupDetails == null)
            return true;

        int groupIdCheck = groupDetails.getGroupId();
        if (groupIdCheck<1) {
            if (user.isDisabledItem("addSubdir")) {
                errors.add(getProp().getText("admin.editor_dir.dontHavePermsForThisDir"));
                return false;
            }
            groupIdCheck = groupDetails.getParentGroupId();
        } else {
            if (user.isDisabledItem(editPermName)) {
                errors.add(getProp().getText("admin.editor_dir.dontHavePermsForThisDir"));
                return false;
            }
        }

        boolean canModify = true;

        if (groupDetails.getGroupId()<1 && groupDetails.getParentGroupId()<1) {
            //je to novy zaznam ukladany do root adresara
            if (Tools.isNotEmpty(user.getEditableGroups())) {
                //ak ma povolene len niektore adresare nemoze pridat nic do root adresara
                errors.add(getProp().getText("admin.editor_dir.dontHavePermsForThisDir", groupDetails.getGroupName()));
                canModify = false;
            }
        }

        if (GroupsDB.isGroupEditable(user, groupIdCheck)==false) {
            errors.add(getProp().getText("admin.editor_dir.dontHavePermsForThisDir"));
            canModify = false;
        }

        if (groupDetails.getGroupId()>0) {
            //ak nastala zmena parent adresara over aj prava na parent adresar
            int parentGroupId = groupDetails.getParentGroupId();
            GroupDetails oldGroup = GroupsDB.getInstance().getGroup(groupDetails.getGroupId());
            if (oldGroup != null && parentGroupId!=oldGroup.getParentGroupId())
            {
                boolean isEditable = GroupsDB.isGroupEditable(user, parentGroupId);
                //ak je vybraty root tak musis mat prazdne povolene adresare
                if (parentGroupId < 1 && Tools.isNotEmpty(user.getEditableGroups())) isEditable = false;
                if (isEditable == false) {
                    errors.add(getProp().getText("admin.editor_dir.dontHavePermsForThisDir"));
                    canModify = false;
                }
            }
        }

        if (canModify && isSystemFolderProtected(groupDetails.getGroupId(), user, GroupsDB.getInstance().getLocalSystemGroup())) {
            errors.add(getProp().getText("grouptree.this_folder_cant_be_changed", groupDetails.getGroupName()));
            canModify = false;
        }
        return canModify;
    }

    private boolean isSystemFolderProtected(int groupId, Identity user, GroupDetails localSystem) {
        if (user.getUserId() == 1) return false;
        if (localSystem != null && groupId == localSystem.getGroupId()) return true;
        return "/system".equals(DB.internationalToEnglish(GroupsDB.getInstance().getGroupNamePath(groupId).toLowerCase()));
    }

    /**
     * Ulozi nastavenie grupy pre scheduled edit
     * @param group
     * @param user
     */
    private void scheduleFutureUpdate(GroupDetails group, Identity user)
    {
        validatePublicationPlan(group.getEditorFields(), true, null, null);
        Date date = group.getEditorFields().getPublishDate();

        int userId = -1;
        if(user != null) {
            userId = user.getUserId();
        }

        boolean saved = GroupPublisher.addRecord(group, date, userId);
        if (saved==false) throwError("datatables.error.system.js");
    }

    /**
     * Builds a GroupSchedulerDto snapshot from the given GroupDetails for use as a pending approval record.
     * The caller is responsible for setting awaitingApprove and pendingDelete before saving.
     */
    private GroupSchedulerDto buildPendingGroupSchedulerDto(GroupDetails group, boolean isDelete, Identity user) {
        GroupSchedulerDto dto = GroupSchedulerDtoMapper.INSTANCE.groupToGroupSchedulerDto(group);
        dto.setSaveDate(new Date());
        dto.setApprovedBy(-1);
        dto.setAwaitingApprove("," + approveService.getApproveUserIds() + ",");
        dto.setIsDelete(isDelete);
        if(isDelete == true) {
            dto.setGroupName("[DELETE] " + group.getGroupName());
            dto.setInternal(true);
        }
        if (user != null) dto.setUserId(user.getUserId());
        return dto;
    }

    /**
     * Vrati zoznam parent ID pre zadane ID adresara pre ich otvorenie v stromovej strukture
     * Nastavi domenove meno a kartu (System/Kos) ak je potrebne
     * @param groupId
     * @return
     */
    @RequestMapping(path="/parents/{id}")
    public ParentGroupsResult parentGroups(@PathVariable("id") int groupId) {
        ParentGroupsResult result = new ParentGroupsResult();

        if (GroupsDB.isGroupEditable(getUser(), groupId) || GroupsDB.isGroupViewable(getUser(), groupId)) {
            List<GroupDetails> parentGroups = GroupsDB.getInstance().getParentGroups(groupId);
            result.setParentGroups(GroupsDB.getInstance().getGroup(groupId), parentGroups);
        }

        return result;
    }

    @Override
    public GroupDetails processFromEntity(GroupDetails group, ProcessItemAction action) {
        GroupEditorField gef = new GroupEditorField();
        group = gef.fromGroupDetails(group);
        if (gef.getParentGroupDetails() == null) {
            // If we create new directori or update directory under root we need to set
            // empty parentGroupDetails
            GroupDetails rootParentGroupDetails = new GroupDetails();
            rootParentGroupDetails.setParentGroupId(0);
            rootParentGroupDetails.setGroupName("/");
            gef.setParentGroupDetails(rootParentGroupDetails);
        }
        return group;
    }

    @Override
    public boolean processAction(GroupDetails entity, String action) {
        if ("recoverGroup".equals(action) && entity != null) {
            boolean recovered = editorFacade.recoverGroupFromTrash(entity, getUser());
            addNotify(editorFacade.getNotify());
            editorFacade.clearNotify();
            if (recovered) setForceReload(true);
            return recovered;
        }
        return false;
    }

    @Override
    protected DatatableResponse<GroupDetails> actionResponse(String action, DatatableResponse<GroupDetails> response,
            List<Long> successfulIds, List<Long> failedIds) {
        if ("recoverGroup".equals(action)) return new RecoveryResponse<>(successfulIds, failedIds);
        return response;
    }

    @Override
    public boolean checkItemPerms(GroupDetails entity, Long id) {
        // Mirroring or parent deletion may already have processed this selected folder in the same request.
        // Allow the completed row through; deleteItem will skip it without checking its changed location again.
        if (id != null && DeleteRequestContext.isDeleted(GroupDetails.class, id.intValue())) return true;
        if (InitServlet.isTypeCloud() && entity.getGroupId()>0) {
            GroupDetails old = GroupsDB.getInstance().getGroup(entity.getGroupId());
            if (old != null && GroupsDB.isGroupEditable(getUser(), old.getGroupId())==false) return false;
        }
        return true;
    }

}
