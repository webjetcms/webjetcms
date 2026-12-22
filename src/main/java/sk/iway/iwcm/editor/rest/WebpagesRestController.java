package sk.iway.iwcm.editor.rest;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import com.fasterxml.jackson.annotation.JsonInclude;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.tools.AiTool;
import sk.iway.iwcm.components.ai.tools.AiToolDescription;
import sk.iway.iwcm.components.ai.tools.AiToolEndpoint;
import sk.iway.iwcm.components.ai.tools.AiToolEndpoint.Query;
import sk.iway.iwcm.components.ai.tools.AiToolResultLink;
import sk.iway.iwcm.components.users.userdetail.UserDetailsService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.PerexGroupBean;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefRepository;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.service.DeleteMirrorsService;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.PageMediaCleanup.PageFiles;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableResponse;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.OptionDto;
import sk.iway.iwcm.system.spring.DatatableExceptionHandlerV2;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;

/**
 * Handles page editor requests, including deletion of individual pages and selections.
 * The outermost delete request owns file cleanup so shared files can be checked
 * against the pages that actually survived the operation.
 */
@Datatable
@RestController
@RequestMapping(value = "/admin/rest/web-pages")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
// The batch editor defaults missing publication flags. AI edits must use the explicit webpages_edit schema.
@AiTool(description = "components.ai.tools.webpages.context", exclude = {"getSum", "rowReorder", "preview", "handleEditor", "getDeletionFilePreview"})
@AiToolResultLink(value = "/admin/v9/webpages/web-pages-list/?docid={id}", optionalQueryId = "historyid=historyId",
    permission = "menuWebpages", labelKey = "components.ai_assistants.chat.createdPage.{status}.js", statusField = "publicationStatus")
@AiToolEndpoint(method = "getOne", query = {
    @Query(name = "groupId", description = "Folder ID. Required with id=-1 to inspect new-page defaults."),
    @Query(name = "historyId", description = "Revision of an existing page."),
    @Query(name = "newPageTitleKey", type = String.class, description = "Optional translation key for the initial title of a new page.")
})
@AiToolEndpoint(method = "getAll", query = {
    @Query(name = "groupId", description = "Folder to list. Defaults to the selected domain root."),
    @Query(name = "recursive", type = boolean.class, description = "Include pages in subfolders."),
    @Query(name = "userGroupId", description = "List pages restricted to this user group."),
    @Query(name = "tempId", description = "List pages using this template."),
    @Query(name = "auditVersion", type = boolean.class, description = "List recently changed pages in audit order. Requires audit access.")
})
@AiToolEndpoint(method = "findByColumns", query = {
    @Query(name = "groupId", description = "Folder or special recent-pages group to search."),
    @Query(name = "groupIdList", type = String.class, description = "Comma-separated folder IDs. Append * to an ID to include its subfolders."),
    @Query(name = "recursive", type = boolean.class, description = "Include subfolders of the selected folder."),
    @Query(name = "userGroupId", description = "Find pages restricted to this user group.")
})
@AiToolEndpoint(method = "add", requiredBody = "editorFields.groupDetails.groupId")
@AiToolEndpoint(method = "createFromFolder", requiredBody = "title", query =
    @Query(name = "groupId", required = true, description = "Positive ID of the destination webpage folder."))
@AiToolEndpoint(method = "edit", requiredBody = {"editorFields.groupDetails.groupId", "data", "available", "editorFields.requestPublish"})
@AiToolEndpoint(method = "action", query = @Query(name = "customData",
    description = "Required tag ID for addPerexGroup/removePerexGroup or user group ID for addUserGroup/removeUserGroup."))
public class WebpagesRestController extends WebpagesDatatable {

    private final DeleteMirrorsService deleteMirrorsService;
    private final EditorService editorService;

    @Autowired
    public WebpagesRestController(DocDetailsRepository docDetailsRepository, EditorFacade editorFacade, DocAtrDefRepository docAtrDefRepository, DeleteMirrorsService deleteMirrorsService, EditorService editorService) {
        super(docDetailsRepository, editorFacade, docAtrDefRepository);
        this.deleteMirrorsService = deleteMirrorsService;
        this.editorService = editorService;
    }

    public record NewPage(@NotBlank String title, String data, String navbar, Boolean publish, Integer tempId) {
        public NewPage(String title, String data, String navbar, Boolean publish) {
            this(title, data, navbar, publish, null);
        }
    }

    public enum PublicationStatus { DRAFT, AWAITING_APPROVAL, SCHEDULED, PUBLISHED }

    /** Identifies the saved page and revision without echoing the editor record to the assistant. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CreatedPage(int id, Integer historyId, PublicationStatus publicationStatus) {
        public static CreatedPage from(DocDetails saved, EditorFacade editor) {
            Integer revision = saved.getHistoryId() > 0 ? saved.getHistoryId() : null;
            PublicationStatus status = PublicationStatus.DRAFT;
            if (editor.isPageSavedToPublic()) status = PublicationStatus.PUBLISHED;
            else if (revision != null && !editor.getApprovers().isEmpty()) status = PublicationStatus.AWAITING_APPROVAL;
            else if (revision != null && editor.getPublihStart() != null) status = PublicationStatus.SCHEDULED;
            return new CreatedPage(saved.getDocId(), revision, status);
        }
    }

    /** Creates a page from the destination's editor defaults using the regular insert and approval workflow. */
    @AiToolDescription(value = "components.ai.tools.webpages_add.description", replaces = "add")
    @PreAuthorize("@WebjetSecurityService.checkAccessAllowedOnController(this)")
    @PostMapping("/add-from-folder")
    public ResponseEntity<CreatedPage> createFromFolder(@Valid @RequestBody NewPage changes) {
        if (!isWebpageToolRequest()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        startCreateRequest();
        DocDetails page = getOneItem(-1);
        if (changes.tempId() != null) {
            GroupDetails folder = page.getEditorFields().getGroupDetails();
            int templateId = WebpagesService.requirePageTemplate(folder, page.getTempId(), changes.tempId()).getTempId();
            if (templateId != page.getTempId() && getNonEditableProperties(page).contains("tempId"))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "The page template is read-only.");
            page.setTempId(templateId);
        }
        page.setTitle(changes.title());
        page.setNavbar(Tools.isEmpty(changes.navbar()) ? changes.title() : changes.navbar());
        if (changes.data() != null) page.setData(changes.data().isBlank() ? "<p>&nbsp;</p>" : changes.data());
        if (changes.publish() != null) {
            page.setAvailable(changes.publish());
            page.getEditorFields().setRequestPublish(changes.publish());
        }
        var saved = add(page);
        return ResponseEntity.status(saved.getStatusCode()).body(CreatedPage.from(saved.getBody(), editorFacade));
    }

    /** Checks a page ID using cached permission metadata without loading HTML or editor fields. */
    @GetMapping("/exists/{id}")
    public boolean exists(@PathVariable("id") int id) {
        if (id < 1) return false;
        return canAccessPage(DocDB.getInstance().getBasicDocDetails(id, false));
    }

    private boolean canAccessPage(DocDetails doc) {
        if (doc == null) return false;
        Identity user = getUser();
        if (InitServlet.isTypeCloud() && !WebpagesService.isExistingGroupEditable(user, doc.getGroupId())) return false;
        return EditorService.hasPagePermission(user, doc);
    }

    /** Preserve pre-save rejections for named tool calls and direct REST clients. */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> rejected(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", ex.getMessage()));
    }

    /**
     * Previews additional mirrored pages affected by deleting the selected pages, without deleting data.
     * Called by {@code bindDeleteMirrors} when the page delete confirmation opens, before submission is enabled.
     *
     * @param ids IDs of the pages selected for deletion
     * @return unique additional mirrors with accessible paths and a flag indicating any inaccessible mirrors
     */
    @AiToolDescription(readOnly = true)
    @PostMapping("/deletion-preview")
    public DeleteMirrorsResult getDeletionPreview(@RequestParam("ids") List<Integer> ids) {
        return deleteMirrorsService.getPageMirrors(ids, getUser());
    }

    /**
     * Loads file lists separately from the required mirror warning. This lets the user
     * decline cleanup and delete the pages while a slow scan is still running.
     *
     * @param ids page IDs selected in the delete dialog
     * @return eligible pages with their IDs and the paths the user can confirm for each page
     * @throws IOException if a storage location or site source cannot be read
     * @throws SQLException if the database cannot supply the references needed for the preview
     */
    @PostMapping("/deletion-preview/files")
    public List<PageFiles> getDeletionFilePreview(@RequestParam("ids") List<Integer> ids) throws IOException, SQLException {
        return deleteMirrorsService.getPageFiles(ids, getUser());
    }

    /**
     * Registers rows that request file cleanup before deleting any page, so the batch shares one cleanup pass.
     *
     * @param request current Editor request
     * @param batch Editor action and submitted page rows
     * @return Editor response with a cleanup summary when available
     */
    @Override
    public ResponseEntity<DatatableResponse<DocDetails>> handleEditor(HttpServletRequest request,
            @RequestBody DatatableRequest<Long, DocDetails> batch) {
        if (!batch.isDelete()) return super.handleEditor(request, batch);
        batch.getData().forEach(this::selectForFileCleanup);
        return deleteWithFileCleanup(() -> super.handleEditor(request, batch), DatatableResponse::addNotify);
    }

    /**
     * Registers the cleanup choice once per page. The Editor batch and the single-row
     * delete handler both see the same row, so only the first caller owns cleanup.
     *
     * @param id page ID from the request path or Editor row key
     * @param entity submitted row with its optional list of confirmed paths
     * @return true only when this call registers a new cleanup request
     */
    private boolean selectForFileCleanup(Long id, DocDetails entity) {
        return entity != null && entity.getEditorFields() != null && entity.getEditorFields().isDeleteUnusedPageFiles()
            && editorService.selectForFileCleanup(Math.toIntExact(id), entity.getEditorFields().getPreviewedPageFiles());
    }

    /**
     * Appends the cleanup summary to a standalone deletion's existing notifications
     * so warnings from the page editor reach the caller too. For a batch, the
     * enclosing Editor request reports one summary after processing all rows.
     *
     * @param id page ID to delete
     * @param entity submitted page containing the cleanup choice
     * @return deletion result with a cleanup notification when a standalone deletion produces one
     */
    @Override
    public ResponseEntity<Map<String, Object>> delete(@PathVariable("id") long id, @RequestBody DocDetails entity) {
        // The enclosing Editor request already selected its rows and will finish the whole batch.
        if (!selectForFileCleanup(id, entity)) return super.delete(id, entity);
        return deleteWithFileCleanup(() -> super.delete(id, entity), (body, summary) -> {
            List<Object> notices = new ArrayList<>();
            if (body.get("notify") instanceof List<?> existing) notices.addAll(existing);
            notices.add(summary);
            body.put("notify", notices);
        });
    }

    /**
     * Finishes cleanup for completed deletions even if a later row fails. On failure, makes any
     * summary available to the error handler and rethrows the original deletion exception.
     *
     * @param <T> type of the deletion response body
     * @param delete operation that deletes a page or batch
     * @param addSummary attaches the cleanup notification to the successful response body
     * @return the operation's response with any cleanup notification attached
     */
    private <T> ResponseEntity<T> deleteWithFileCleanup(Supplier<ResponseEntity<T>> delete, BiConsumer<T, NotifyBean> addSummary) {
        ResponseEntity<T> response;
        try {
            response = delete.get();
        } catch (RuntimeException ex) {
            try {
                NotifyBean summary = editorService.finishFileCleanup(true);
                if (summary != null) RequestBean.setAttribute(DatatableExceptionHandlerV2.ERROR_NOTIFY, summary);
            } catch (RuntimeException cleanupError) {
                ex.addSuppressed(cleanupError);
                Logger.error(WebpagesRestController.class, cleanupError);
            }
            throw ex;
        }
        NotifyBean summary = editorService.finishFileCleanup(false);
        if (summary != null && response.getBody() != null) addSummary.accept(response.getBody(), summary);
        return response;
    }

    /** Returns groups available on every selected page, or assigned to at least one page for removal. */
    @AiToolDescription(readOnly = true)
    @PostMapping(value = "/perex-groups", consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<OptionDto> perexGroupOptions(@RequestBody Long[] ids, @RequestParam boolean remove) {
        if (ids.length == 0) return List.of();
        DocDB docDB = DocDB.getInstance();
        List<PerexGroupBean> groups = new ArrayList<>(docDB.getPerexGroups());
        Set<Integer> assigned = new LinkedHashSet<>();
        for (Long id : ids) {
            // Resolve linked copies/slave docs in the same way as the editor data used by processAction.
            DocDetails doc = editorService.prepareDocForEditor(id.intValue(), -1);
            editorService.checkPermissions(getUser(), doc, false);
            if (remove) {
                if (doc.getPerexGroups() != null) assigned.addAll(Arrays.asList(doc.getPerexGroups()));
            } else {
                Set<Integer> available = new LinkedHashSet<>();
                for (PerexGroupBean group : docDB.getPerexGroups(doc.getGroupId())) available.add(group.getPerexGroupId());
                groups.removeIf(group -> available.contains(group.getPerexGroupId()) == false);
            }
        }
        if (remove) groups.removeIf(group -> assigned.contains(group.getPerexGroupId()) == false);
        return DocDB.fixPerexNameDuplicityForOptions(groups);
    }

    /** Returns both user group types, limited to assigned groups when removing them. */
    @AiToolDescription(readOnly = true)
    @PostMapping(value = "/user-groups", consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<OptionDto> userGroupOptions(@RequestBody Long[] ids, @RequestParam boolean remove) {
        if (ids.length == 0) return List.of();
        Set<Integer> assigned = new LinkedHashSet<>();
        for (Long id : ids) {
            DocDetails doc = editorService.prepareDocForEditor(id.intValue(), -1);
            editorService.checkPermissions(getUser(), doc, false);
            if (remove) {
                for (int groupId : Tools.getTokensInt(doc.getPasswordProtected(), ",")) assigned.add(groupId);
            }
        }
        return UserGroupsDB.getInstance().getUserGroups().stream()
            .filter(group -> remove == false || assigned.contains(group.getUserGroupId()))
            .map(group -> new OptionDto(group.getUserGroupName(), String.valueOf(group.getUserGroupId()), null))
            .toList();
    }

    /** Check all tool targets before the DataTable starts applying the action one page at a time. */
    @Override
    @PreAuthorize("@WebjetSecurityService.checkAccessAllowedOnController(this)")
    @PostMapping("/action/{action}")
    public ResponseEntity<DatatableResponse<DocDetails>> action(@PathVariable String action, @RequestParam("ids[]") Long[] ids) {
        if (isWebpageToolRequest()) {
            for (Long id : ids) {
                if (id == null || id < 1 || id > Integer.MAX_VALUE || !exists(id.intValue())) throw unavailablePage(id);
            }
        }
        return super.action(action, ids);
    }

    /** Applies a group delta to freshly loaded editor data through the normal save workflow. */
    @Override
    public boolean processAction(DocDetails entity, String action) {
        boolean userGroup = "addUserGroup".equals(action) || "removeUserGroup".equals(action);
        boolean remove = "removePerexGroup".equals(action) || "removeUserGroup".equals(action);
        if (userGroup == false && remove == false && "addPerexGroup".equals(action) == false) return super.processAction(entity, action);

        editorService.checkPermissions(getUser(), entity, false);
        String invalidGroup = userGroup ? "editor.user_groups.invalid" : "editor.perex_groups.invalid";
        if (entity.getDocId() < 1 || Tools.getIntValue(getRequest().getParameter("historyId"), -1) > 0
                || Tools.getIntValue(getRequest().getParameter("groupId"), -1) == Constants.getInt("systemPagesDocsToApprove")) {
            throwError(invalidGroup);
        }
        int groupId = Tools.getIntValue(getRequest().getParameter("customData"), -1);
        if (userGroup) return changeUserGroup(entity, groupId, remove);

        DocDB docDB = DocDB.getInstance();
        List<PerexGroupBean> available = remove ? docDB.getPerexGroups() : docDB.getPerexGroups(entity.getGroupId());
        if (groupId < 1 || available.stream().noneMatch(group -> group.getPerexGroupId() == groupId)) {
            throwError("editor.perex_groups.invalid");
        }

        Set<Integer> groups = new LinkedHashSet<>();
        if (entity.getPerexGroups() != null) groups.addAll(Arrays.asList(entity.getPerexGroups()));
        boolean changed = remove ? groups.remove(groupId) : groups.add(groupId);
        if (changed) {
            entity.setPerexGroups(groups.toArray(Integer[]::new));
            editItem(entity, entity.getDocId());
        }
        return true;
    }

    /** Keeps the editor's split fields in sync so saving does not overwrite passwordProtected. */
    private boolean changeUserGroup(DocDetails entity, int groupId, boolean remove) {
        var selected = UserGroupsDB.getInstance().getUserGroups().stream()
                .filter(group -> group.getUserGroupId() == groupId).findFirst().orElse(null);
        if (groupId < 1 || selected == null || getNonEditablePageFields().contains(
                selected.getUserGroupType() == UserGroupDetails.TYPE_EMAIL ? "editorFields.emails" : "editorFields.permisions")) {
            throwError("editor.user_groups.invalid");
        }
        Set<Integer> groups = new LinkedHashSet<>();
        for (int id : Tools.getTokensInt(entity.getPasswordProtected(), ",")) groups.add(id);
        boolean changed = remove ? groups.remove(groupId) : groups.add(groupId);
        if (changed) {
            List<Integer[]> split = UserDetailsService.splitGroupsToPermsAndEmails(groups.stream().mapToInt(Integer::intValue).toArray());
            entity.getEditorFields().setPermisions(split.get(0));
            entity.getEditorFields().setEmails(split.get(1));
            entity.setPasswordProtected(UserDetailsService.getUserGroupIds(split.get(0), split.get(1)));
            editItem(entity, entity.getDocId());
        }
        return true;
    }

    /**
     * Vrati zoznam parent adresarov pre zadane docid, nastavi aj domenu ak je odlisna
     * a kartu (System/Kos) v ktorej sa nachadza koren adresarov
     * @param docId
     * @return
     */
    @RequestMapping(path="/parents/{id}")
    public ParentGroupsResult parentGroups(@PathVariable("id") int docId) {
        ParentGroupsResult result = new ParentGroupsResult();

        DocDetails doc = DocDB.getInstance().getBasicDocDetails(docId, false);
        if (canAccessPage(doc)) {
            List<GroupDetails> parentGroups = GroupsDB.getInstance().getParentGroups(doc.getGroupId());
            result.setParentGroups(doc.getGroup(), parentGroups);
        }

        return result;
    }

    @Override
    public void validateEditorForCustomFields(HttpServletRequest request, DatatableRequest<Long, DocDetails> target,
            Identity user, Errors errors, Long id, DocDetails entity) {

        //set textKeyPrefix to properly resolve custom fields
        RequestBean.clearTextKeyPrefixes();
        if (entity != null) DocEditorFields.setRequestBeanTextPrefixes(entity.getTempId());

        super.validateEditorForCustomFields(request, target, user, errors, id, entity);
    }



}
