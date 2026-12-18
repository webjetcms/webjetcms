package sk.iway.iwcm.editor.rest;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.ProcessItemAction;

@RestController
@Datatable
@RequestMapping(value = "/admin/rest/group-scheduler")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
public class GroupSchedulerRestController extends DatatableRestControllerV2<GroupSchedulerDto, Long>{

    private final GroupSchedulerDtoRepository repository;
    private final ApproveService approveService;

    public GroupSchedulerRestController(GroupSchedulerDtoRepository repository, ApproveService approveService) {
        super(repository);
        this.repository = repository;
        this.approveService = approveService;
    }

    @Override
    public Page<GroupSchedulerDto> getAllItems(Pageable pageable) {
        return getAllItemsIncludeSpecSearch(new GroupSchedulerDto(), pageable);
    }

    private boolean canAccessGroup(Integer groupId) {
        Identity user = getUser();
        if (user == null || groupId == null || groupId < 1 || GroupsDB.getInstance().getGroup(groupId) == null) return false;
        return GroupsDB.isGroupEditable(user, groupId) || approveService.canCurrentUserApproveGroup(groupId);
    }

    @Override
    public boolean checkItemPerms(GroupSchedulerDto entity, Long id) {
        if (id == null || id < 1) return false;
        GroupSchedulerDto stored = repository.findById(id).orElse(null);
        return stored != null && canAccessGroup(stored.getGroupId());
    }

    @Override
    public GroupSchedulerDto getOneItem(long id) {
        GroupSchedulerDto stored = repository.findById(id).orElse(null);
        if (stored == null || !canAccessGroup(stored.getGroupId())) {
            throwError("components.file_archiv.file_rename.nemate_pravo_na_tuto_editaciu");
        }
        return processFromEntity(stored, ProcessItemAction.GETONE);
    }

    @Override
    public GroupSchedulerDto processFromEntity(GroupSchedulerDto entity, ProcessItemAction action) {
        GroupSchedulerEditorFields gsef = new GroupSchedulerEditorFields();
        Long actual = entity.getGroupId() != null ? repository.findActualUsedGroupScheduler(entity.getGroupId()) : null;
        gsef.fromGroupScheduler(entity, actual, getProp());
        return entity;
    }

    @Override
    public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<GroupSchedulerDto> root, CriteriaBuilder builder) {
        int groupId = Tools.getIntValue(getRequest().getParameter("groupId"), -1);
        if (!canAccessGroup(groupId)) {
            predicates.add(builder.disjunction());
            return;
        }
        predicates.add(builder.equal(root.get("groupId"), groupId));
        super.addSpecSearch(params, predicates, root, builder);

        String selectType = getRequest().getParameter("selectType");
        // Preserve the existing distinction: planned = any non-null date, history = null date.
        if ("plannedChanges".equals(selectType)) predicates.add(builder.isNotNull(root.get("whenToPublish")));
        else if ("changeHistory".equals(selectType)) predicates.add(builder.isNull(root.get("whenToPublish")));
        else predicates.add(builder.disjunction());
    }

    @Override
	public void beforeSave(GroupSchedulerDto entity) {
		throwError("datatables.error.recordIsNotEditable");
	}

	@Override
    public boolean beforeDelete(GroupSchedulerDto entity) {
        GroupSchedulerDto stored = entity == null || entity.getId() == null ? null : repository.findById(entity.getId()).orElse(null);
        if (stored == null || !canAccessGroup(stored.getGroupId())) {
            throwError("components.file_archiv.file_rename.nemate_pravo_na_tuto_editaciu");
        }
		if (stored.getId()>0 && stored.getWhenToPublish()!=null && stored.getWhenToPublish().getTime()>Tools.getNow()) return true;

		throwError("admin.cong_editor.youCanOnlyDeleteFutureRecords");
		return false;
    }

    @Override
    public boolean deleteItem(GroupSchedulerDto entity, long id) {
        GroupSchedulerDto stored = repository.findById(id).orElse(null);
        if (!beforeDelete(stored)) return false;
        repository.delete(stored);
        return true;
    }
}
