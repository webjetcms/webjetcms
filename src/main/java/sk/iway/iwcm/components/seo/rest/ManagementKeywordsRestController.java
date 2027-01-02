package sk.iway.iwcm.components.seo.rest;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity.KeywordPage;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.jpa.JpaTools;

@RestController
@RequestMapping("/admin/rest/seo/management-keywords")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_seo')")
@Datatable
public class ManagementKeywordsRestController extends DatatableRestControllerV2<ManagementKeywordsEntity, Long> {
    private final ManagementKeywordsRepository keywords;
    private final EditorFacade editor;
    private final PageKeywordsService phrases;

    public ManagementKeywordsRestController(ManagementKeywordsRepository keywords, EditorFacade editor,
            PageKeywordsService phrases) {
        super(keywords, ManagementKeywordsEntity.class);
        this.keywords = keywords;
        this.editor = editor;
        this.phrases = phrases;
    }

    @Override
    public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<ManagementKeywordsEntity> root, CriteriaBuilder builder) {
        super.addSpecSearch(params, predicates, root, builder);
        String filter = params.get("searchWebPage");
        if (Tools.isEmpty(filter)) return;
        String term = getCleanValue(filter);
        if ("null".equals(term) || getProp().getText("components.seo.keywords.unassigned.js").equalsIgnoreCase(term)) {
            predicates.add(builder.isNull(root.get("docId")));
            return;
        }

        var matches = pageFilter(filter);
        DocDB docs = DocDB.getInstance();
        var ids = keywords.assignedPages(getDomainId()).stream().filter(id -> {
            if (id.toString().equals(term)) return true;
            DocDetails doc = docs.getBasicDocDetails(id, false);
            return doc != null && (matches.test(doc.getTitle()) || matches.test(docs.getDocLink(id, null, true, getRequest())));
        }).toList();
        predicates.add(ids.isEmpty() ? builder.disjunction() : JpaTools.in(root.get("docId"), ids, builder));
    }

    static java.util.function.Predicate<String> pageFilter(String filter) {
        String term = getCleanValue(filter).toLowerCase(Locale.ROOT);
        boolean start = filter.startsWith("^");
        boolean end = filter.endsWith("$");
        return value -> {
            if (value == null) return false;
            String text = value.toLowerCase(Locale.ROOT);
            if (start && end) return text.equals(term);
            if (start) return text.startsWith(term);
            if (end) return text.endsWith(term);
            return text.contains(term);
        };
    }

    @Override
    public void getOptions(DatatablePageImpl<ManagementKeywordsEntity> page) {
        page.addOptions("author", SeoService.getUsersFromIds(keywords.getDistinctUserIds(getDomainId())), "fullName", "userId", false);
    }

    @Override
    public ManagementKeywordsEntity processFromEntity(ManagementKeywordsEntity entity, ProcessItemAction action) {
        if (entity == null) return null;
        if (entity.getId() == null || entity.getId() < 1) {
            entity.setDomain(CloudToolsForCore.getDomainName());
            entity.setSearchBot(Constants.getString("seo.defaultSearchBot"));
            entity.setTrackPosition(true);
        } else if (entity.getDocId() != null) {
            DocDetails doc = DocDB.getInstance().getBasicDocDetails(entity.getDocId(), true);
            KeywordPage page = new KeywordPage();
            page.setDocId(doc.getDocId());
            page.setGroupId(doc.getGroupId());
            page.setTitle(doc.getTitle());
            page.setFullPath(doc.getFullPath());
            page.setVirtualPath(DocDB.getInstance().getDocLink(doc.getDocId(), null, true, getRequest()));
            entity.setWebPage(page);
        }
        return entity;
    }

    @Override
    public ManagementKeywordsEntity insertItem(ManagementKeywordsEntity entity) {
        return saveKeyword(entity, null);
    }

    @Override
    public ManagementKeywordsEntity editItem(ManagementKeywordsEntity entity, long id) {
        var old = existing(id);
        // Compare with the untouched original even when Excel only supplies ID and tracking.
        var columns = getImportedColumns();
        if (isImporting() && columns != null) {
            if (!columns.contains("name")) entity.setName(old.getName());
            if (!columns.contains("domain")) entity.setDomain(old.getDomain());
            if (!columns.contains("searchBot")) entity.setSearchBot(old.getSearchBot());
        }
        return saveKeyword(entity, old);
    }

    @Override
    public void beforeDuplicate(ManagementKeywordsEntity entity, Long originalId) {
        // During an import the map key is the row index, not a keyword ID.
        if (!isImporting()) existing(originalId);
    }

    @Override
    public Map<Long, ManagementKeywordsEntity> preImportDataEdit(HttpServletRequest request,
            Map<Long, ManagementKeywordsEntity> data, String importMode) {
        // Resolve paths once per batch. Do not create pages or silently choose between identical paths.
        Map<String, Integer> paths = new HashMap<>();
        for (var row : data.values()) {
            KeywordPage page = row.getWebPage();
            if (page != null && page.getDocId() < 1 && Tools.isNotEmpty(page.getFullPath())) paths.put(page.getFullPath(), 0);
        }
        if (paths.isEmpty()) return data;
        int domainId = getDomainId();
        for (DocDetails doc : DocDB.getInstance().getBasicDocDetailsAll()) {
            String path = doc.getFullPath();
            if (paths.containsKey(path) && Objects.equals(domainId, CloudToolsForCore.findDomainIdForGroup(doc.getGroupId()))) {
                paths.compute(path, (key, id) -> id == 0 ? doc.getDocId() : -1);
            }
        }
        for (var row : data.values()) {
            KeywordPage page = row.getWebPage();
            if (page != null && page.getDocId() < 1) page.setDocId(paths.getOrDefault(page.getFullPath(), -1));
        }
        return data;
    }

    private ManagementKeywordsEntity existing(long id) {
        ManagementKeywordsEntity row = keywords.findFirstByIdAndDomainId(id, getDomainId()).orElse(null);
        if (row == null) throwError("datatables.error.recordIsNotEditable");
        return row;
    }

    private ManagementKeywordsEntity saveKeyword(ManagementKeywordsEntity input, ManagementKeywordsEntity old) {
        Integer from = old == null ? null : old.getDocId();
        Integer to = input.getDocId();
        if (input.getWebPage() != null) {
            to = input.getWebPage().getDocId();
            if (to < 1 && Tools.isNotEmpty(input.getWebPage().getFullPath())) throwError("components.seo.keywords.pageNotFound");
        }
        if (old != null && !input.isPageSubmitted() && to == null) to = from;
        if (to != null && to < 1) to = null;
        DocDetails target = null;
        if (to != null) {
            DocDB docs = DocDB.getInstance();
            target = docs.getBasicDocDetails(to, false);
            if (!editor.isPageEditable(getUser(), target, false)) throwError("admin.editPage.error");
            int masterId = MultigroupMappingDB.getMasterDocId(to, true);
            if (masterId != to) {
                target = docs.getBasicDocDetails(masterId, false);
                if (target == null) throwError("admin.editPage.error");
            }
            String name = PageKeywordsService.normalizePhrase(input.getName());
            if (!PageKeywordsService.isValidPhrase(name)) throwError("components.seo.keywords.invalid");
            input.setName(name);
        }

        // An assigned row gets its domain from the resolved page, including during Excel import.
        if (StringUtils.isAnyBlank(input.getName(), input.getSearchBot()) || (target == null && StringUtils.isBlank(input.getDomain()))) {
            throwError("components.seo.keywords.missingData");
        }
        var saved = phrases.saveKeyword(input, old, target, getUser().getUserId(), getProp());
        if (old != null && (!saved.getId().equals(old.getId()) || !Objects.equals(from, saved.getDocId()))) setForceReload(true);
        return processFromEntity(saved, ProcessItemAction.EDIT);
    }

    @Override
    public boolean deleteItem(ManagementKeywordsEntity entity, long id) {
        if (!phrases.retire(existing(id))) {
            addNotify(new NotifyBean(getProp().getText("components.seo.keywords.keywords"),
                getProp().getText("components.seo.keywords.measurementsKept"), NotifyBean.NotifyType.INFO, 5000));
        }
        return true;
    }

    @GetMapping("/domain-autocomplete")
    public List<String> getDomainAutocomplete(@RequestParam String term) {
        return keywords.getDistinctDomainsLike(getDomainId(), "%" + term + "%");
    }

    @GetMapping("/searchBot-autocomplete")
    public List<String> getSearchBotAutocomplete(@RequestParam String term) {
        return keywords.getMostUsedBotsLike(getDomainId(), "%" + term + "%");
    }
}
