package sk.iway.iwcm.editor.rest;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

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
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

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
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefRepository;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.service.DeleteRequestContext;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.WebpageReadScope;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.users.UserDetails;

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
        GetAllItemsDocOptions options = getDefaultOptions(pageable, true);

        return WebpagesService.getAllItems(options);
    }

    @Override
    public DocDetails editItem(DocDetails entity, long id) {

        DocDetails original = DocDB.getInstance().getDoc(entity.getDocId(), -1, false);
        // EditorFacade saves the submitted entity without the default DataTable merge. Hidden editor fields
        // are omitted from the request, so their defaults (e.g. fieldA = "") would overwrite stored content.
        // Restore hidden/disabled fields using the shared DataTable rules and the version being edited,
        // including history selection and multigroup mapping, rather than always using the published page.
        List<String> nonEditableProperties = getNonEditableProperties(entity);
        DocDetails one = editorFacade.getExistingDocForEditor((int) id, entity.getHistoryId());
        if (one == null) throwError("datatables.error.recordIsNotEditable");
        cleanSubmittedVirtualPaths(entity);
        // DocBasic setters ignore empty strings, so restore protected fields directly, including empty values.
        // Keep the other submitted fields intact: merging them into the stored bean would prevent clearing them.
        DirectFieldAccessor submittedFields = new DirectFieldAccessor(entity);
        DirectFieldAccessor storedFields = new DirectFieldAccessor(one);
        for (String property : nonEditableProperties) {
            submittedFields.setPropertyValue(property, storedFields.getPropertyValue(property));
        }
        DocDetails saved = editorFacade.save(entity);

        List<UserDetails> approveByUsers = editorFacade.getApprovers();
        addInsertEditNotify(false, approveByUsers);

        if (editorFacade.isForceReload()) setForceReload(true);

        if (isRefreshMenuRequired(original, saved)) setForceReload(true);

        addNotify(editorFacade.getNotify());

        if (RequestBean.getAttribute("forceReloadTree")!=null) setForceReload(true);

        return saved;
    }

    @Override
    public DocDetails insertItem(DocDetails entity) {
        //Cant insert in TRASH group
        Prop propSystem = Prop.getInstance(Constants.getString("defaultLanguage"));
        String trashDirName = propSystem.getText("config.trash_dir");
        if(entity.getEditorFields() != null && entity.getEditorFields().getGroupDetails() != null && entity.getEditorFields().getGroupDetails().getFullPath().startsWith(trashDirName) ) { //starts with so it block insert in trash and child folders
            addNotify( new NotifyBean(getProp().getText("webpage.insert_into_trash.title"), getProp().getText("webpage.insert_into_trash.text"), NotifyBean.NotifyType.ERROR, 60000) );
            return null;
        }

        cleanSubmittedVirtualPaths(entity);
        DocDetails saved = editorFacade.save(entity);
        addNotify(editorFacade.getNotify());

        //ak je zapnute zobrazenie zoznamu stranok pre novu stranku musim spravit reload
        //ostatne ako zmena adresara vyvolava reload uz standardne
        if (WebpagesService.isTreeShowPages(getUser())) setForceReload(true);

        List<UserDetails> approveByUsers = editorFacade.getApprovers();
        addInsertEditNotify(true, approveByUsers);

        if (RequestBean.getAttribute("forceReloadTree")!=null) setForceReload(true);

        return saved;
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
        int groupId = getGroupIdParam();
        int historyId = Tools.getIntValue(getRequest().getParameter("historyId"), -1);

        List<NotifyBean> notifyList = new ArrayList<>();
        DocDetails docToReturn = WebpagesService.getOneItem(id, groupId, historyId, editorFacade, docAtrDefRepository, notifyList, getRequest());
        addNotify(notifyList);

        return docToReturn;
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
            .and(WebpageReadScope.forUser(getUser(), docDetailsRepository));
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
            Specification<DocDetails> columnsSpecification = super.getSearchConditions(searchProperties, params, search);

            GetAllItemsDocOptions options = new GetAllItemsDocOptions(getRequest());

            options.setGroupId(groupId);
            options.setUserGroupId(Tools.getIntValue(getRequest().getParameter("userGroupId"), -1));
            options.setPageable(pageable);
            options.setDocDetailsRepository(docDetailsRepository);
            options.setDocAtrDefRepository(docAtrDefRepository);
            options.setColumnsSpecification(columnsSpecification);

            //If second param columnsSpecification is set, method will join columnsSpecification to created specification by method
            Page<DocDetails> page = WebpagesService.getAllItems(options);
            return page;
        }

        return super.findByColumns(params, pageable, search);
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
        setPreviewObject(saved, getRequest());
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
            editorFacade.recoverWebpageFromTrash(entity);

            addNotify(editorFacade.getNotify());

            return true;
        }

        return false;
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

    /**
     * Show notification to user if action need to be appoved by approver by sending email ( + approver full name).
     * @param isInsert - true if its insert, false if its edit (change notify text)
     * @param approveByUsers - list of users that one of them need approve this action
     */
    protected void addInsertEditNotify(boolean isInsert, List<UserDetails> approveByUsers) {
        String needApproveText = isInsert ? "editor.approveRequestInsert" : "editor.approveRequestGet";

        if(approveByUsers != null && approveByUsers.isEmpty()==false) {
            StringBuilder userNames = new StringBuilder();
            for (UserDetails approveUser : approveByUsers) {
                if (userNames.length()>0) userNames.append(", ");
                userNames.append(approveUser.getFullName());
            }

            NotifyBean notify = new NotifyBean(getProp().getText("editor.approve.notifyTitle"), getProp().getText(needApproveText)+": "+userNames.toString(), NotifyBean.NotifyType.INFO, 60000);
            addNotify(notify);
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
        GetAllItemsDocOptions options = new GetAllItemsDocOptions(getRequest());

        int groupId = getGroupIdParam();
        getRequest().getSession().setAttribute(Constants.SESSION_GROUP_ID, String.valueOf(groupId));

        options.setGroupId(groupId);
        options.setUserGroupId(Tools.getIntValue(getRequest().getParameter("userGroupId"), -1));
        options.setPageable(pageable);

        options.setDocDetailsRepository(docDetailsRepository);
        options.setDocAtrDefRepository(docAtrDefRepository);

        options.setTempId(Tools.getIntValue(getRequest().getParameter("tempId"), -1));

        if("true".equals(getRequest().getParameter("recursive"))) options.setRecursiveSubfolders(true);

        if (checkPerms) {
            if (options.getGroupId()!=Constants.getInt("systemPagesRecentPages") && GroupsDB.isGroupEditable(getUser(), options.getGroupId())==false && GroupsDB.isGroupViewable(getUser(), options.getGroupId())==false) {
                throwError("components.jstree.access_denied__group");
            }
        }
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
