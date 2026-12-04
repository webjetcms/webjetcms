package sk.iway.iwcm.components.configuration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.servlet.http.HttpServletRequest;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.configuration.model.ConfPreparedEntity;
import sk.iway.iwcm.components.configuration.model.ConfPreparedRepository;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.jpa.JpaTools;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Provides planned configuration changes and configuration history to administrators with menuConfig.
 * List, search and export require one readable configuration name; details also check the stored name.
 */
@RestController
@Datatable
@RequestMapping(value = "/admin/rest/settings/prepared")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuConfig')")
@ComponentScan("configuration")
public class ConfigurationPreparedController extends DatatableRestControllerV2<ConfPreparedEntity, Long> {

    private final ConfPreparedRepository confPreparedRepository;
    @Autowired
    public ConfigurationPreparedController(ConfPreparedRepository confPreparedRepository) {
        super(confPreparedRepository);
        this.confPreparedRepository = confPreparedRepository;
    }

    /**
     * Restricts the inherited search filters to the required, readable configuration name and planned/history mode.
     * History contains null datePrepared values; every other mode selects non-null dates, including past dates.
     *
     * @param params requested search filters
     * @param predicates query conditions to extend before counting and pagination
     * @param root prepared configuration entity in the query
     * @param builder criteria builder for the query
     */
    @Override
    public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<ConfPreparedEntity> root, CriteriaBuilder builder) {
        super.addSpecSearch(params, predicates, root, builder);
        predicates.add(createReadPermissionPredicate(root, builder));

        String mode = getRequest().getParameter("mode");
        if ("history".equals(mode)) {
            predicates.add(builder.isNull(root.get("datePrepared")));
        } else {
            predicates.add(builder.isNotNull(root.get("datePrepared")));
        }
    }

    /**
     * Reads one configuration key's permitted rows, applying all conditions before counting and pagination.
     * Missing or unreadable names produce no rows. Search and /all share the same mandatory name and date filters.
     *
     * @param pageable requested page and sort order
     * @return permitted rows with counts calculated from the same filtered query
     */
    @Override
    public Page<ConfPreparedEntity> getAllItems(Pageable pageable) {
        Specification<ConfPreparedEntity> filters = getSearchConditions(Map.of(), getParamsMap(getRequest()), new ConfPreparedEntity());
        return confPreparedRepository.findAll(filters, pageable);
    }

    /**
     * Keeps the required name as an exact key selector instead of an inherited free-text search condition.
     * addSpecSearch applies it separately, so SQL LIKE syntax cannot change the meaning of a name containing wildcards.
     *
     * @param params requested search filters
     * @param pageable requested page and sort order
     * @param search search entity used by the inherited DataTable workflow
     * @return matching rows of the selected, readable configuration key
     */
    @Override
    public Page<ConfPreparedEntity> searchItem(Map<String, String> params, Pageable pageable, ConfPreparedEntity search) {
        Map<String, String> searchParams = new HashMap<>(params);
        searchParams.remove("name");
        return super.searchItem(searchParams, pageable, search);
    }

    /**
     * Authorizes the required request name and restricts the query to that configuration key.
     * Database name equality identifies the selected configuration variable and all its versions.
     * Without an identity or a readable nonblank name, an empty disjunction denies every row.
     *
     * @param root prepared configuration entity in the query
     * @param builder criteria builder for the query
     * @return condition restricting the query to readable stored rows
     */
    private Predicate createReadPermissionPredicate(Root<ConfPreparedEntity> root, CriteriaBuilder builder) {
        Identity user = getUser();
        String name = getRequest().getParameter("name");
        if (user == null || Tools.isEmpty(name)) {
            return builder.disjunction();
        }
        if (ConfDB.isKeyVisibleToUser(user, name) == false) {
            return builder.disjunction();
        }

        return builder.equal(root.get("name"), name);
    }

    /** Applies the case-sensitive visibility policy to stored names before pagination. */
    @Override
    protected Specification<ConfPreparedEntity> getSearchConditions(Map<String, String> properties, Map<String, String> params, ConfPreparedEntity entity) {
        Identity user = getUser();
        String name = getRequest().getParameter("name");
        if (user == null || Tools.isEmpty(name) || !ConfDB.isKeyVisibleToUser(user, name)) {
            return (root, query, builder) -> builder.disjunction();
        }
        Specification<ConfPreparedEntity> filters = super.getSearchConditions(properties, params, entity);
        String enabledKeys = Constants.getStringExecuteMacro("configEnabledKeys");
        if (ConfDB.canViewAllKeys(user, enabledKeys)) return filters;

        String[] prefixes = Tools.getTokens(enabledKeys, ",");
        // A case-insensitive database collation can match a hidden stored name.
        List<Long> visibleIds = confPreparedRepository.findBy(filters, query -> query.as(StoredKey.class).all()).stream()
            .filter(key -> Tools.isNotEmpty(key.name()) && ConfDB.isKeyVisibleToUser(user, prefixes, key.name()))
            .map(StoredKey::id).toList();
        return filters.and((root, query, builder) -> JpaTools.in(root.get("id"), visibleIds, builder));
    }

    public record StoredKey(Long id, String name) {}

    @Override
    public boolean checkItemPerms(ConfPreparedEntity entity, Long id) {
        Identity user = getUser();
        if (user == null || id == null || id <= 0) return false;
        // The submitted row is untrusted: check the stored key for the target ID.
        return confPreparedRepository.findById(id).map(ConfPreparedEntity::getName)
            .filter(Tools::isNotEmpty).filter(name -> ConfDB.isKeyVisibleToUser(user, name)).isPresent();
    }

    @Override
    public JSONObject sumItems(ConfPreparedEntity entity, String[] columns) {
        if (!canViewAllKeys()) return null;
        return super.sumItems(entity, columns);
    }

    @Override
    public Map<Long, ConfPreparedEntity> preImportDataEdit(HttpServletRequest request, Map<Long, ConfPreparedEntity> data, String importMode) {
        if (!canViewAllKeys()) throwError("datatables.error.recordIsNotEditable");
        return super.preImportDataEdit(request, data, importMode);
    }

    private boolean canViewAllKeys() {
        Identity user = getUser();
        return user != null && ConfDB.canViewAllKeys(user, Constants.getStringExecuteMacro("configEnabledKeys"));
    }

    /**
     * Returns a detail only when its stored name passes the current user's read policy.
     * The method security helper evaluates the class-level menuConfig requirement and checkAccessAllowed,
     * matching the inherited DataTable routes. Per-key visibility is a separate check on the loaded record.
     * The internal getOneItem lookup remains unchanged because the inherited delete workflow also uses it.
     *
     * @param id requested stored row ID
     * @return permitted detail, or null if the identity or row is missing or the stored key is hidden
     */
    @Override
    @PreAuthorize(value = "@WebjetSecurityService.checkAccessAllowedOnController(this)")
    @GetMapping("/{id}")
    public ConfPreparedEntity getOne(@PathVariable("id") long id) {
        Identity user = getUser();
        if (user == null || !checkItemPerms(null, id)) {
            return null;
        }

        ConfPreparedEntity entity = super.getOne(id);
        if (entity == null) {
            return null;
        }
        if (ConfDB.isKeyVisibleToUser(user, entity.getName()) == false) {
            return null;
        }

        return entity;
    }

    @Override
    public void beforeSave(ConfPreparedEntity entity) {
        throwError("datatables.error.recordIsNotEditable");
    }

    /**
     * Retains the existing rule that only future planned records can be deleted.
     *
     * @param entity record being deleted
     * @return true for a stored record with a future preparation date
     */
    @Override
    public boolean beforeDelete(ConfPreparedEntity entity) {
        if (entity.getId() > 0 && entity.getDatePrepared() != null && entity.getDatePrepared().getTime() > Tools.getNow()) {
            return true;
        }

        throwError("admin.cong_editor.youCanOnlyDeleteFutureRecords");
        return false;
    }
}
