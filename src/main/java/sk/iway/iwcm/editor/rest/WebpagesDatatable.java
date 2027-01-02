package sk.iway.iwcm.editor.rest;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import jakarta.persistence.Column;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.json.JSONObject;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.DirectFieldAccessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.Html2Text;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.doc.DocBasic;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefRepository;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.editor.service.DeleteRequestContext;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.WebpageReadScope;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableResponse;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;

/**
 * Shared REST handlers for modules using the page editor. Inherited preview handlers
 * need method-level {@code @PreAuthorize} checks because each module has its own permissions.
 */
public class WebpagesDatatable extends DatatableRestControllerV2<DocDetails, Long> {

    protected final DocDetailsRepository docDetailsRepository;
    protected final EditorFacade editorFacade;
    protected final DocAtrDefRepository docAtrDefRepository;

    private static final String GROUP_ID_PARAM_NAME = "groupId";
    // Matches Unicode space separators (including non-breaking spaces) and combining diacritical marks.
    private static final Pattern URL_TEXT_CHARACTERS = Pattern.compile("[\\p{Zs}\\p{InCombiningDiacriticalMarks}]");

    @Autowired
    public WebpagesDatatable(DocDetailsRepository docDetailsRepository, EditorFacade editorFacade, DocAtrDefRepository docAtrDefRepository) {
        super(docDetailsRepository);
        this.docDetailsRepository = docDetailsRepository;
        this.editorFacade = editorFacade;
        this.docAtrDefRepository = docAtrDefRepository;
    }

    /**
     * Evaluates header rules for the unsaved page in its selected folder.
     *
     * @param doc submitted editor values
     * @param request current editor request
     * @param response response wrapped to collect the preview headers
     * @return applicable robots, referrer policy and redirect headers
     * @throws AccessDeniedException if the user cannot preview the page in this folder
     */
    @PreAuthorize(value = "@WebjetSecurityService.checkAccessAllowedOnController(this)")
    @PostMapping("/http-headers")
    public Map<String, String> httpHeaders(@RequestBody DocDetails doc, HttpServletRequest request, HttpServletResponse response) {
        return withPreviewDomain(doc, request, domain -> PathFilter.previewPageHeaders(resolvePreviewPath(doc), doc, request, response));
    }

    /**
     * Checks access and temporarily applies the selected folder's domain to this request.
     * The editor session may also serve tabs open on other domains.
     *
     * @param <T> result type of the preview operation
     * @param doc submitted page whose selected folder replaces its original group ID
     * @param request request identifying the current user
     * @param action operation to run with the destination domain
     * @return result of the preview operation
     * @throws AccessDeniedException if the page or destination is outside the user's scope
     */
    private <T> T withPreviewDomain(DocDetails doc, HttpServletRequest request, Function<String, T> action) {
        if (doc.getEditorFields() != null && doc.getEditorFields().getGroupDetails() != null) {
            doc.setGroupId(doc.getEditorFields().getGroupDetails().getGroupId());
        }
        if (!canPreview(UsersDB.getCurrentUser(request), doc.getDocId(), doc.getGroupId())) {
            throw new AccessDeniedException("Access Denied");
        }
        String domain = GroupsDB.getInstance().getDomain(doc.getGroupId());
        RequestBean bean = SetCharacterEncodingFilter.getCurrentRequestBean();
        if (bean == null || Tools.isEmpty(domain) || domain.equalsIgnoreCase(bean.getDomain())) return action.apply(domain);
        String previousDomain = bean.getDomain();
        try {
            bean.setDomain(domain);
            return action.apply(domain);
        } finally {
            bean.setDomain(previousDomain);
        }
    }

    /**
     * Checks the stored page and any proposed move. A multigroup copy may use its master's
     * folder through a page grant, subject to the master's access group restrictions.
     *
     * @param user current editor
     * @param docId requested page ID, or a nonpositive value for a new page
     * @param groupId selected destination folder
     * @return whether the user may preview the page in that folder
     */
    private static boolean canPreview(Identity user, int docId, int groupId) {
        if (user == null || groupId < 1 || GroupsDB.getInstance().getGroup(groupId) == null) return false;
        if (docId < 1) return GroupsDB.isGroupEditable(user, groupId);
        DocDetails original = DocDB.getInstance().getDoc(docId, -1, false);
        if (!canAccessPage(user, original)) return false;
        if (original.getGroupId() == groupId) return true;

        // A multigroup editor uses the slave ID with the master's fields, including its folder.
        int masterId = MultigroupMappingDB.getMasterDocId(docId);
        if (masterId > 0) {
            DocDetails master = DocDB.getInstance().getDoc(masterId, -1, false);
            if (master != null && master.getGroupId() == groupId) {
                return !Constants.getBoolean("adminCheckUserGroups") || DocDB.canAccess(master, user, true);
            }
        }
        return GroupsDB.isGroupEditable(user, groupId);
    }

    /**
     * Uses the editor's save rules for generated, inherited and explicit paths.
     *
     * @param doc unsaved page with the selected folder already applied
     * @return virtual path, falling back to the document servlet URL
     */
    private static String resolvePreviewPath(DocDetails doc) {
        cleanSubmittedVirtualPaths(doc);
        EditorForm form = new EditorForm(doc);
        if (Boolean.TRUE.equals(doc.getGenerateUrlFromTitle())) form.setVirtualPath("");
        else if (Boolean.TRUE.equals(doc.getUrlInheritGroup())) form.setVirtualPath(doc.getEditorVirtualPath() == null ? "" : doc.getEditorVirtualPath());
        EditorDB.setVirtualPath(form);
        String path = form.getVirtualPath();
        if (path == null || path.isEmpty()) path = "/showdoc.do?docid=" + doc.getDocId();
        return path;
    }

    @Override
    public Page<DocDetails> getAllItems(Pageable pageable) {
        return checkListAccess(WebpagesService.getAllItems(getDefaultOptions(pageable, true)));
    }

    boolean isWebpageToolRequest() {
        return AiToolService.isToolRequest(getRequest(), WebpagesRestController.class);
    }

    List<String> getNonEditablePageFields() {
        return getNonEditableFields(DocDetails.class, "editorFields.", DocEditorFields.class);
    }

    @Override
    public void validateEditorForCustomFields(HttpServletRequest request, DatatableRequest<Long, DocDetails> target,
            Identity user, Errors errors, Long id, DocDetails entity) {

        // Validate against the same revision that editItem uses to restore a hidden or disabled template.
        // With updateByColumn the row key is not a page ID.
        if (entity != null && target.isUpdate() && id != null && id > 0 && id <= Integer.MAX_VALUE
                && Tools.isEmpty(target.getUpdateByColumn()) && getNonEditableProperties(entity).contains("tempId")) {
            DocDetails revision = editorFacade.getExistingDocForEditor(id.intValue(), entity.getHistoryId());
            if (revision != null) entity.setTempId(revision.getTempId());
        }

        // Resolve custom field translations for the template used by this row.
        RequestBean.clearTextKeyPrefixes();
        if (entity != null) DocEditorFields.setRequestBeanTextPrefixes(entity.getTempId());

        super.validateEditorForCustomFields(request, target, user, errors, id, entity);
    }

    @Override
    public DocDetails editItem(DocDetails entity, long id) {
        boolean toolRequest = isWebpageToolRequest();
        if (toolRequest && Tools.isEmpty(entity.getData()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page HTML (data) is required. Load the full page with webpages_get_one before editing.");

        DocDetails original = DocDB.getInstance().getDoc(entity.getDocId(), -1, false);
        // EditorFacade saves the submitted entity without the default DataTable merge. Hidden editor fields
        // are omitted from the request, so their defaults (e.g. fieldA = "") would overwrite stored content.
        // Restore hidden/disabled fields using the shared DataTable rules and the version being edited,
        // including history selection and multigroup mapping, rather than always using the published page.
        DocDetails one = editorFacade.getExistingDocForEditor((int) id, entity.getHistoryId());
        if (one == null) throwError("datatables.error.recordIsNotEditable");
        cleanSubmittedVirtualPaths(entity);
        List<String> fieldsToRestore = getNonEditablePageFields();
        Map<?, ?> toolRow = toolRequest ? AiToolService.submittedRow(getRequest(), id) : Map.of();
        if (toolRequest) restoreOmittedToolFields(entity, one, toolRow, fieldsToRestore);
        restoreNonEditableFields(entity, one, fieldsToRestore);

        // A missing or elapsed start would let the editor publish a scheduled tool edit immediately.
        if (!toolRow.isEmpty()) {
            DocEditorFields fields = entity.getEditorFields();
            if (fields.isRequestPublish() && fields.isPublishAfterStart() && entity.getPublishStart() <= Tools.getNow()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Scheduled publication requires a future publishStart in milliseconds since the Unix epoch.");
            }
        }
        DocDetails saved = editorFacade.save(entity);

        // Bulk actions have no submitted row and collect notifications in the DataTable response.
        if (toolRow.isEmpty()) addInsertEditNotify(false, editorFacade.getApprovers());
        else setToolEditResult(saved);

        if (editorFacade.isForceReload()) setForceReload(true);

        if (isRefreshMenuRequired(original, saved)) setForceReload(true);

        addNotify(editorFacade.getNotify());

        if (RequestBean.getAttribute("forceReloadTree")!=null) setForceReload(true);

        return saved;
    }

    /** Return only this save's approval notice, never a previous request's thread or submitted notifications. */
    private void setToolEditResult(DocDetails saved) {
        var status = WebpagesRestController.CreatedPage.from(saved, editorFacade).publicationStatus();
        saved.setPublicationStatus(status.name());
        saved.getEditorFields().setNotify(null);
        if (status == WebpagesRestController.PublicationStatus.AWAITING_APPROVAL) {
            NotifyBean notice = approvalNotice(false, editorFacade.getApprovers());
            // The input schema expects an array when the editor fields are resubmitted.
            notice.setButtons(List.of());
            saved.getEditorFields().setNotify(List.of(notice));
        }
    }

    /** Keep omitted page settings from the selected revision. Tool actions already operate on a loaded page. */
    private static void restoreOmittedToolFields(DocDetails entity, DocDetails one, Map<?, ?> body, List<String> fieldsToRestore) {
        DocEditorFields fields = entity.getEditorFields();
        if (fields == null) return;
        if (!(body.get("editorFields") instanceof Map<?, ?> editor)) return;

        DocEditorFields stored = one.getEditorFields();
        if (!editor.containsKey("publishAfterStart")) fields.setPublishAfterStart(stored.isPublishAfterStart());
        if (!editor.containsKey("disableAfterEnd")) fields.setDisableAfterEnd(stored.isDisableAfterEnd());
        if (!editor.containsKey("redactorNote")) fields.setRedactorNote(stored.getRedactorNote());
        if (fields.isRequestPublish() && !editor.containsKey("groupCopyDetails")) {
            fields.setGroupCopyDetails(stored.getGroupCopyDetails());
        }

        // DocBasic contains the stored page columns. The editor rebuilds dataAsc from the new HTML.
        for (var field : DocBasic.class.getDeclaredFields()) {
            String name = field.getName();
            if (!field.isAnnotationPresent(Column.class) || "dataAsc".equals(name) || body.containsKey(name)) continue;
            // publishStartDate, publishEndDate and eventDateDate also accept timestamps without the Date suffix.
            if (name.endsWith("Date") && body.containsKey(name.substring(0, name.length() - 4))) continue;
            fieldsToRestore.add(name);
        }
    }

    /** Both selections become passwordProtected. Treat locked selections as omitted to retain unresolved IDs. */
    private void restoreAccessGroups(DocDetails entity, DocDetails one, List<String> protectedFields) {
        DocEditorFields fields = entity.getEditorFields();
        boolean permissionsLocked = protectedFields.remove("editorFields.permisions");
        boolean emailsLocked = protectedFields.remove("editorFields.emails");
        if (permissionsLocked) fields.setPermisions(null);
        if (emailsLocked) fields.setEmails(null);
        if (permissionsLocked || emailsLocked) {
            // An ID from the locked selection must not be added through the editable one.
            Integer[] editable = permissionsLocked ? fields.getEmails() : fields.getPermisions();
            if (editable != null) {
                for (Integer id : editable) {
                    if (id == null) continue;
                    var group = UserGroupsDB.getInstance().getUserGroup(id);
                    if (group == null || (group.getUserGroupType() == UserGroupDetails.TYPE_EMAIL ? emailsLocked : permissionsLocked))
                        throwError("editor.user_groups.invalid");
                }
            }
        } else if (entity.getDocId() < 1 || !isWebpageToolRequest()) return;

        if (fields.getPermisions() != null && fields.getEmails() != null) return;
        DocEditorFields stored = one.getEditorFields();
        var permissions = new LinkedHashSet<Integer>();
        var emails = new LinkedHashSet<Integer>();
        if (stored.getPermisions() != null) permissions.addAll(Arrays.asList(stored.getPermisions()));
        if (stored.getEmails() != null) emails.addAll(Arrays.asList(stored.getEmails()));
        // Count explicitly submitted IDs as resolved, but only write back omitted lists.
        if (fields.getPermisions() != null) permissions.addAll(Arrays.asList(fields.getPermisions()));
        if (fields.getEmails() != null) emails.addAll(Arrays.asList(fields.getEmails()));
        // The editor skips unresolved group IDs. Keep them in an omitted list, as for folder edits.
        for (int id : Tools.getTokensInt(one.getPasswordProtected(), ",")) {
            if (permissions.contains(id) || emails.contains(id)) continue;
            if (fields.getPermisions() == null) permissions.add(id);
            else emails.add(id);
        }
        if (fields.getPermisions() == null) fields.setPermisions(permissions.toArray(Integer[]::new));
        if (fields.getEmails() == null) fields.setEmails(emails.toArray(Integer[]::new));
    }

    /**
     * Restores hidden, disabled or omitted page fields, including nested editor paths.
     *
     * @param entity submitted page to update
     * @param defaults matching object from the edited revision or the destination folder's new-page defaults
     * @param fields names of the fields whose values should come from {@code defaults}
     */
    private void restoreNonEditableFields(DocDetails entity, DocDetails defaults, List<String> fields) {
        var editor = entity.getEditorFields();
        if (editor != null) {
            restoreAccessGroups(entity, defaults, fields);
            // A stored publication flag must never turn a draft request into a publication.
            if (!editor.isRequestPublish()) fields.remove("editorFields.requestPublish");
        }
        // Direct access preserves empty defaults even for setters that ignore empty strings.
        var target = new DirectFieldAccessor(entity);
        var source = new DirectFieldAccessor(defaults);
        for (String name : fields) {
            if (editor == null && name.startsWith("editorFields.")) continue;
            target.setPropertyValue(name, source.getPropertyValue(name));
        }
    }

    @Override
    public DocDetails insertItem(DocDetails entity) {
        cleanSubmittedVirtualPaths(entity);
        boolean toolRequest = isWebpageToolRequest();
        if (toolRequest) {
            validateToolCreate(entity); // Checks the persisted folder, including Trash.
        } else if (entity.getEditorFields() != null && entity.getEditorFields().getGroupDetails() != null) {
            String trash = Prop.getInstance(Constants.getString("defaultLanguage")).getText("config.trash_dir");
            if (entity.getEditorFields().getGroupDetails().getFullPath().startsWith(trash)) {
                addNotify(new NotifyBean(getProp().getText("webpage.insert_into_trash.title"), getProp().getText("webpage.insert_into_trash.text"), NotifyBean.NotifyType.ERROR, 60000));
                return null;
            }
            // Only configured nested fields need folder defaults here. Status icons are display-only.
            var protectedFields = getNonEditablePageFields();
            protectedFields.removeIf(name -> !name.startsWith("editorFields.") || "editorFields.statusIcons".equals(name));
            if (!protectedFields.isEmpty()) {
                int groupId = entity.getEditorFields().getGroupDetails().getGroupId();
                var defaults = editorFacade.getDocForEditor(-1, -1, groupId, false);
                if (defaults == null) throwError("datatables.error.recordIsNotEditable");
                restoreNonEditableFields(entity, defaults, protectedFields);
            }
        }

        DocDetails saved = editorFacade.save(entity);
        addNotify(editorFacade.getNotify());

        //ak je zapnute zobrazenie zoznamu stranok pre novu stranku musim spravit reload
        //ostatne ako zmena adresara vyvolava reload uz standardne
        if (WebpagesService.isTreeShowPages(getUser())) setForceReload(true);

        addInsertEditNotify(true, editorFacade.getApprovers());
        if (toolRequest) addNotifyToEditorFields(saved);

        if (RequestBean.getAttribute("forceReloadTree")!=null) setForceReload(true);

        return saved;
    }

    /**
     * Validates and prepares a webpage submitted by an AI tool before saving it.
     * Checks the destination and copy folders and restores non-editable defaults from the destination.
     *
     * @param entity submitted page to update in place with the validated folder and defaults
     * @throws ResponseStatusException if a destination is missing or disallowed
     */
    private void validateToolCreate(DocDetails entity) {
        var fields = entity.getEditorFields();
        if (fields == null || fields.getGroupDetails() == null || fields.getGroupDetails().getGroupId() < 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A positive editorFields.groupDetails.groupId is required.");
        var folder = WebpagesService.requireCreateFolder(getUser(), fields.getGroupDetails().getGroupId());
        var defaults = editorFacade.getDocForEditor(-1, -1, folder.getGroupId());
        restoreNonEditableFields(entity, defaults, getNonEditablePageFields());
        fields.setGroupDetails(folder);
        if (fields.getGroupCopyDetails() != null)
            for (var copy : fields.getGroupCopyDetails()) WebpagesService.requireCreateFolder(getUser(), copy.getGroupId());
    }

    /**
     * Cleans the submitted full path and inherited suffix independently before the editor resolves the page URL.
     *
     * @param doc submitted page whose URL fields may be updated
     */
    private static void cleanSubmittedVirtualPaths(DocDetails doc) {
        String virtualPath = doc.getVirtualPath();
        if (needsUrlCleanup(virtualPath)) doc.setVirtualPath(cleanUrl(virtualPath));

        String editorVirtualPath = doc.getEditorVirtualPath();
        if (needsUrlCleanup(editorVirtualPath)) doc.setEditorVirtualPath(cleanUrl(editorVirtualPath));
    }

    /**
     * Checks the URL field for spaces or diacritics.
     * Unicode decomposition exposes accents on precomposed letters such as {@code č}.
     *
     * @param path submitted URL field value, which may be null
     * @return whether the value contains a character matched by {@link #URL_TEXT_CHARACTERS}
     */
    private static boolean needsUrlCleanup(String path) {
        return path != null && URL_TEXT_CHARACTERS.matcher(Normalizer.normalize(path, Normalizer.Form.NFD)).find();
    }

    /**
     * Removes HTML and uses the existing directory-name cleanup to form a lowercase URL path.
     *
     * @param path submitted URL field value that needs cleanup
     * @return cleaned URL path with stop words retained
     */
    private static String cleanUrl(String path) {
        return DocTools.removeCharsDir(Html2Text.html2text(path), false).toLowerCase(Locale.ROOT);
    }

    @Override
    public DocDetails getOneItem(long id) {
        boolean tool = isWebpageToolRequest();
        String history = getRequest().getParameter("historyId");
        int groupId;
        if (tool && id == -1) {
            // New pages must specify the destination explicitly, without the editor's root fallback.
            groupId = Tools.getIntValue(getRequest().getParameter(GROUP_ID_PARAM_NAME), 0);
            if (groupId < 1 || history != null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use id=-1 with a positive groupId and no historyId.");
            WebpagesService.requireCreateFolder(getUser(), groupId);
        } else {
            groupId = getGroupIdParam();
            if (tool && (id < 1 || id > Integer.MAX_VALUE || groupId < 1 || groupId == Constants.getInt("systemPagesDocsToApprove")))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a page ID and optional historyId.");
        }

        List<NotifyBean> notifyList = new ArrayList<>();
        DocDetails docToReturn = WebpagesService.getOneItem(id, groupId, Tools.getIntValue(history, -1), editorFacade, docAtrDefRepository, notifyList, getRequest());
        if (tool && id > 0 && docToReturn == null) throw unavailablePage(id);
        addNotify(notifyList);

        return docToReturn;
    }

    static ResponseStatusException unavailablePage(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Webpage " + id + " is unavailable.");
    }

    @Override
    public boolean deleteItem(DocDetails entity, long id) {
        boolean deleted = editorFacade.delete(entity);
        addNotify(editorFacade.getNotify());

        //ak je zapnute zobrazenie zoznamu stranok pre novu stranku musim spravit reload
        //ostatne ako zmena adresara vyvolava reload uz standardne
        if (WebpagesService.isTreeShowPages(getUser())) setForceReload(true);

        return deleted;
    }

    @Override
    public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<DocDetails> root, CriteriaBuilder builder) {

        WebpagesService.addSpecSearch(params, predicates, root, builder, getUser());

        super.addSpecSearch(params, predicates, root, builder);
    }

    @Override
    protected Specification<DocDetails> getSearchConditions(Map<String, String> properties, Map<String, String> params, DocDetails search) {
        return super.getSearchConditions(properties, params, search)
            .and(WebpageReadScope.forUser(getUser(), docDetailsRepository, isWebpageToolRequest()));
    }

    @Override
    public DocDetails processFromEntity(DocDetails entity, ProcessItemAction action, int rowCount) {
        return (DocDetails)WebpagesService.processFromEntity(entity, action, getRequest(), rowCount == 1);
    }

    @Override
    public Page<DocDetails> findByColumns(@RequestParam Map<String, String> params, Pageable pageable, DocDetails search) {

        int groupId = getGroupIdParam();

        //ak chcem zobrazit recentPages
        if(groupId == Constants.getInt("systemPagesRecentPages")) {

            //Key groupId (and other) must be removed because we set this params in special way inside getAllItems method
            params.remove(GROUP_ID_PARAM_NAME);
            params.remove("size");
            params.remove("page");
            params.remove("sort");

            BeanWrapperImpl searchWrapped = new BeanWrapperImpl(search);
            final Map<String, String> searchProperties = new HashMap<>();
            getSearchProperties(params, searchProperties, searchWrapped, null, false);

            // Use the base search filters here. WebpagesService adds the read scope when it builds the recent-pages query.
            GetAllItemsDocOptions options = listOptions(groupId, pageable);
            options.setColumnsSpecification(super.getSearchConditions(searchProperties, params, search));
            return checkListAccess(WebpagesService.getAllItems(options));
        }

        return checkListAccess(super.findByColumns(params, pageable, search));
    }

    /**
     * Checks domain and page permissions for every result in an AI tool's list or search response.
     *
     * @param pages paginated webpage results to check
     * @return the supplied result page
     * @throws ResponseStatusException if any result in an AI tool request is outside the current domain or inaccessible
     */
    private Page<DocDetails> checkListAccess(Page<DocDetails> pages) {
        if (!isWebpageToolRequest()) return pages;
        for (DocDetails page : pages) {
            if (!WebpagesService.isInCurrentDomain(GroupsDB.getInstance().getGroup(page.getGroupId())) || !EditorService.hasPagePermission(getUser(), page))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "List pages within an accessible folder.");
        }
        return pages;
    }

    /**
     * Stores an unsaved page for {@link PreviewController}. Requests with
     * {@code X-WebJET-Review: true} keep their marked content separate from the regular preview.
     *
     * @param entity submitted page and editor fields
     * @param request editor request carrying the session and optional review header
     * @return JSON with the resolved path, domain and optional review ID, or {@code ok=false}
     *         when the editor omits the destination folder
     * @throws AccessDeniedException if the user cannot preview the page in this folder
     */
    @PreAuthorize(value = "@WebjetSecurityService.checkAccessAllowedOnController(this)")
    @PostMapping(value="/preview/", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public String preview(@RequestBody DocDetails entity, HttpServletRequest request) {

        if (entity.getEditorFields() == null || entity.getEditorFields().getGroupDetails() == null) {
            return new JSONObject().put("ok", false).toString();
        }
        entity.getEditorFields().toDocDetails(entity);
        JSONObject result = withPreviewDomain(entity, request, domain -> {
            String path = resolvePreviewPath(entity);
            entity.setVirtualPath(path);
            return new JSONObject().put("ok", true).put("virtualPath", path).put("domainName", domain == null ? "" : domain);
        });
        if ("true".equals(request.getHeader("X-WebJET-Review"))) {
            result.put("reviewId", PreviewController.storeReview(request, entity));
        } else {
            setPreviewObject(entity, request);
        }
        return result.toString();
    }

    @Override
    public void afterSave(DocDetails entity, DocDetails saved) {
        if (!isWebpageToolRequest()) setPreviewObject(saved, getRequest());
    }

    /**
     * Ulozi do session DocDetails objekt pre nahlad stranky
     * @param entity
     * @param request
     */
    private void setPreviewObject(DocDetails entity, HttpServletRequest request) {
        request.getSession().setAttribute("ShowdocAction.showDocData", entity);
    }

    @Override
    public boolean processAction(DocDetails entity, String action) {
        if ("saveAsAbTest".equals(action)) {
            //sprav kopiu entity a uloz ako B variant
            DocDetails saved = editorFacade.saveAsBVariant(entity);
            if (saved != null) setForceReload(true);

            addNotify(editorFacade.getNotify());

            return true;
        } else if("recoverDoc".equals(action)) {
            boolean recovered = editorFacade.recoverWebpageFromTrash(entity);
            addNotify(editorFacade.getNotify());
            editorFacade.clearNotify();
            if (recovered) setForceReload(true);
            return recovered;
        }

        return false;
    }

    @Override
    protected DatatableResponse<DocDetails> actionResponse(String action, DatatableResponse<DocDetails> response,
            List<Long> successfulIds, List<Long> failedIds) {
        if ("recoverDoc".equals(action)) return new RecoveryResponse<>(successfulIds, failedIds);
        return response;
    }


    /**
     * Overi, ci je potrebne obnovit aj stromovu strukturu (ak su zobrazene aj stranky) v jstree
     * @param entity
     * @param saved
     * @return
     */
    protected boolean isRefreshMenuRequired(DocDetails entity, DocDetails saved) {
        if (WebpagesService.isTreeShowPages(getUser())==false) return false;

		if (entity.getDocId() < 1) return true;

		if (saved != null) {
			if (saved.getTitle().equals(entity.getTitle()) == false) return true;
			if (saved.getExternalLink().equals(entity.getExternalLink()) == false) return true;
			if (saved.getVirtualPath().equals(entity.getVirtualPath()) == false) return true;
			if (saved.isAvailable() != entity.isAvailable()) return true;
			if (saved.getGroupId() != entity.getGroupId()) return true;
			if (saved.getSortPriority() != entity.getSortPriority()) return true;
		}

		return false;
	}

    @Override
    public void afterDuplicate(DocDetails entity, Long originalId) {
        if (originalId!=null && entity.getDocId()>0) editorFacade.duplicateMedia(originalId.intValue(), entity.getDocId());
    }

    private NotifyBean approvalNotice(boolean isInsert, List<UserDetails> approveByUsers) {
        String key = isInsert ? "editor.approveRequestInsert" : "editor.approveRequestGet";
        String names = String.join(", ", approveByUsers.stream().map(UserDetails::getFullName).toList());
        return new NotifyBean(getProp().getText("editor.approve.notifyTitle"), getProp().getText(key) + ": " + names,
                NotifyBean.NotifyType.INFO, 60000);
    }

    /**
     * Show notification to user if action need to be appoved by approver by sending email ( + approver full name).
     * @param isInsert - true if its insert, false if its edit (change notify text)
     * @param approveByUsers - list of users that one of them need approve this action
     */
    protected void addInsertEditNotify(boolean isInsert, List<UserDetails> approveByUsers) {
        if(approveByUsers != null && approveByUsers.isEmpty()==false) {
            addNotify(approvalNotice(isInsert, approveByUsers));
        } else {
            if (editorFacade.isPageSavedAsWorkVersion()) {
                NotifyBean notify = new NotifyBean(getProp().getText("text.info"), getProp().getText("editor.pageSaved"), NotifyBean.NotifyType.INFO, 15000);
                addNotify(notify);
            }

            if (editorFacade.getPublihStart() != null) {
                String publishDateTime = Tools.formatDateTimeSeconds(editorFacade.getPublihStart());
                NotifyBean notify = new NotifyBean(getProp().getText("text.warning"), getProp().getText("editor.publish.pagesaved")+" "+publishDateTime, NotifyBean.NotifyType.WARNING, 30000);
                addNotify(notify);
            }
        }
    }

    @Override
    public boolean checkItemPerms(DocDetails entity, Long id) {
        if (getUser() == null) return false;

        // A selected page may already have been deleted through its mirror in this request.
        // Its permissions were checked before deletion; do not reject it now because it is in Trash or missing.
        // The deletion service also checks this marker and skips deleting the page again.
        if (id != null && DeleteRequestContext.isDeleted(DocDetails.class, id.intValue())) return true;

        // The action endpoint uses -1 for actions without a selected record.
        if (entity == null) return Long.valueOf(-1L).equals(id);
        if (entity.getDocId()>0) {
            DocDetails original = DocDB.getInstance().getDoc(entity.getDocId(), -1, false);
            return canAccessPage(getUser(), original);
        }
        return true;
    }

    private static boolean canAccessPage(Identity user, DocDetails original) {
        if (original == null) return false;
        if (InitServlet.isTypeCloud() && !GroupsDB.isGroupEditable(user, original.getGroupId())) return false;
        // Check object access without requiring pageSave merely to open an editor or delete a page.
        return EditorService.hasPagePermission(user, original);
    }

    /**
     * Prepare options for getAllItems method, read parameters from request
     * - groupId, if not present, set to Constants.rootGroupId
     * - userGroupId, if not present, set to -1
     * - recursive, if not present, set to false
     * @param pageable
     * @param checkPerms - true to verify user permissions for groupId
     * @return
     */
    public GetAllItemsDocOptions getDefaultOptions(Pageable pageable, boolean checkPerms) {
        int groupId = getGroupIdParam();
        GetAllItemsDocOptions options = listOptions(groupId, pageable);
        if (!isWebpageToolRequest()) {
            getRequest().getSession().setAttribute(Constants.SESSION_GROUP_ID, String.valueOf(groupId));
        }
        options.setTempId(Tools.getIntValue(getRequest().getParameter("tempId"), -1));
        options.setRecursiveSubfolders("true".equals(getRequest().getParameter("recursive")));

        if (checkPerms && groupId != Constants.getInt("systemPagesRecentPages")
                && !GroupsDB.isGroupEditable(getUser(), groupId) && !GroupsDB.isGroupViewable(getUser(), groupId)) {
            throwError("components.jstree.access_denied__group");
        }
        return options;
    }

    private GetAllItemsDocOptions listOptions(int groupId, Pageable pageable) {
        GetAllItemsDocOptions options = new GetAllItemsDocOptions(getRequest());
        options.setCurrentDomainOnly(isWebpageToolRequest());
        options.setGroupId(groupId);
        options.setUserGroupId(Tools.getIntValue(getRequest().getParameter("userGroupId"), -1));
        options.setPageable(pageable);
        options.setDocDetailsRepository(docDetailsRepository);
        options.setDocAtrDefRepository(docAtrDefRepository);
        return options;
    }

    private int getGroupIdParam() {
        String groupIdParam = getRequest().getParameter(GROUP_ID_PARAM_NAME);
        int defaultId = Constants.getInt("rootGroupId");

        if (Tools.isEmpty(groupIdParam)) {
            //for multidomain use groupid by root group for domain
            int domainId = CloudToolsForCore.getDomainId();
            if (domainId > 1) {
                defaultId = domainId;
            }
        }

        return Tools.getIntValue(groupIdParam, defaultId);
    }
}
