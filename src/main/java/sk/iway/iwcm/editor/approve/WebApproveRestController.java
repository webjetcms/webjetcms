package sk.iway.iwcm.editor.approve;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocHistory;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.GroupsTreeService;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.datatable.SpecSearch;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;

/**
 * REST pre vratenie zoznamu stranok na schvalenie aktualne prihlasenym pouzivatelom
 */
@RestController
@Datatable
@RequestMapping(value = "/admin/rest/webpages/toapprove")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
public class WebApproveRestController extends DatatableRestControllerV2<DocHistory, Long>{

    private final DocHistoryRepository docHistoryRepository;

    @Autowired
    public WebApproveRestController(DocHistoryRepository docHistoryRepository) {
        super(docHistoryRepository);
        this.docHistoryRepository = docHistoryRepository;
    }

    @Override
    public DocHistory getOneItem(long id) {
        Identity user = getUser();
        if (user == null) return null;

        // Authorize the stored history ID before processFromEntity swaps it with docId.
        Specification<DocHistory> conditions = getToApproveConditions(user.getUserId())
            .and((root, query, builder) -> builder.equal(root.get("id"), id));
        DocHistory history = docHistoryRepository.findOne(conditions).orElse(null);
        if (history == null) return null;

        return processFromEntity(history, ProcessItemAction.GETONE, 1);
    }

    @Override
    public Page<DocHistory> getAllItems(Pageable pageable) {

        Page<DocHistory> historyList = docHistoryRepository.findAll(getToApproveConditions(getUser().getUserId()), pageable);

        processFromEntity(historyList, ProcessItemAction.GETALL);

        DatatablePageImpl<DocHistory> pageImpl = new DatatablePageImpl<>(historyList);

        WebpagesService ws = new WebpagesService(-1, getUser(), getProp(), getRequest());

        pageImpl.addOptions("tempId", ws.getTemplates(false), "tempName", "tempId", true);
        WebpagesService.addDocOptions(pageImpl, "menuDocId,rightMenuDocId", ws.getMenuList(true));
        WebpagesService.addDocOptions(pageImpl, "headerDocId,footerDocId", ws.getHeaderList(true));
        pageImpl.addOptions("editorFields.emails", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_EMAIL), "userGroupName", "userGroupId", false);
        pageImpl.addOptions("editorFields.permisions", UserGroupsDB.getInstance().getUserGroupsByTypeId(UserGroupDetails.TYPE_PERMS), "userGroupName", "userGroupId", false);
        pageImpl.addOptions("perexGroups", ws.getPerexGroups(false), "label", "value", false);

        return pageImpl;
    }

    private static List<Predicate> getPredicates(int userId, Root<DocHistory> root, CriteriaBuilder builder) {
        final List<Predicate> predicates = new ArrayList<>();

        predicates.add(builder.isNotNull(root.get("awaitingApprove")));
        predicates.add(builder.like(root.get("awaitingApprove"), "%," + userId + ",%"));

        DocDB docDB = DocDB.getInstance();
        GroupsDB groupsDB = GroupsDB.getInstance();
        String trashPath = GroupsTreeService.getTrashDirPath();
        Set<Integer> awaitingGroupIds = new HashSet<>();
        List<Integer> skipHistoryId = new ArrayList<>();

        ComplexQuery cq = new ComplexQuery();
        cq.setSql("SELECT group_id, doc_id, history_id FROM documents_history WHERE awaiting_approve LIKE ?");
        cq.setParams("%," + userId + ",%");
        cq.list(new sk.iway.iwcm.database.Mapper<DocDetails>()
		{
			public DocDetails map(ResultSet rs) throws SQLException
			{
                int groupId = rs.getInt("group_id");
                int docId = rs.getInt("doc_id");
                int historyId = rs.getInt("history_id");

                awaitingGroupIds.add(groupId);

                //verify current doc_id is not in trash
                DocDetails currentDoc = docDB.getBasicDocDetails(docId, false);
                if (currentDoc == null) {
                    skipHistoryId.add(historyId);
                } else {
                    GroupDetails docGroup = groupsDB.getGroup(currentDoc.getGroupId());
                    if (docGroup == null || docGroup.getFullPath().contains(trashPath)) {
                        skipHistoryId.add(historyId);
                    }
                }
                return null;
            }
        });

        //TODO: pridat do history tabulky root_group_l1 atd ako je aj v documents tabulke a testovat to podla toho
        int domainId = CloudToolsForCore.getDomainId();
        if (domainId>0) {
            //ziskaj zoznam vsetkych groupId v tejto domene

            GroupDetails group = groupsDB.getGroup(domainId);
            if (group != null) {
                String domainName = group.getDomainName();
                if (Tools.isNotEmpty(domainName)) {
                    List<Integer> groupIdsInDomain = new ArrayList<>();

                    //check if group is in domain
                    for (Integer groupId : awaitingGroupIds) {
                        GroupDetails groupDetails = groupsDB.getGroup(groupId);
                        if (groupDetails != null) {
                            if (groupDetails.getDomainName().equals(domainName)) {
                                groupIdsInDomain.add(groupId);
                            }
                        }
                    }

                    //we must add something non existent otherwise it will select all data
                    if (groupIdsInDomain.isEmpty()) groupIdsInDomain.add(-1);

                    if (groupIdsInDomain.size()>0) {
                        predicates.add(JpaTools.in(root.get("groupId"), groupIdsInDomain, builder));
                    }
                }
            }
        }

        //remove groups in trash - we must check CURRENT doc if it is in trash (in history group is not current)
        List<Integer> groupIdsInTrash = new ArrayList<>();

        for (Integer groupId : awaitingGroupIds) {
            GroupDetails groupDetails = groupsDB.getGroup(groupId);
            if (groupDetails != null) {
                if (groupDetails.getFullPath().contains(trashPath)) {
                    groupIdsInTrash.add(groupId);
                }
            }
        }
        if (groupIdsInTrash.isEmpty()==false) {
            predicates.add(JpaTools.notIn(root.get("groupId"), groupIdsInTrash, builder));
        }

        //remove pages which current version is in Trash
        if (skipHistoryId.isEmpty()==false) predicates.add(JpaTools.notIn(root.get("id"), skipHistoryId, builder));

        return predicates;
    }

    public static Specification<DocHistory> getToApproveConditions(int userId) {
		return (Specification<DocHistory>) (root, query, builder) -> {
			final List<Predicate> predicates = getPredicates(userId, root, builder);

			return builder.and(predicates.toArray(new Predicate[predicates.size()]));
		};
	}

    @Override
    public Page<DocHistory> searchItem(Map<String, String> params, Pageable pageable, DocHistory search) {
        int docId = Tools.getIntValue(params.get("searchId"), -1);
        if (docId > 0) {
            params.remove("searchId");
            params.put("searchDocId", String.valueOf(docId));
        }

        return super.searchItem(params, pageable, search);
    }

    @Override
    public void addSpecSearch(Map<String, String> params, List<Predicate> predicates, Root<DocHistory> root, CriteriaBuilder builder) {
        // It filter using ID but in reality its doc_id
        String searchId = params.get("searchId");
        if(Tools.isNotEmpty(searchId)) {
            params.remove("searchId");
            int docId = Tools.getIntValue(searchId, -1);
            if(docId > 0) predicates.add(builder.equal(root.get("docId"), docId));
        }

        String searchAuthorName = params.get("searchAuthorName");
        if(Tools.isNotEmpty(searchAuthorName)) {
            SpecSearch<DocHistory> specSearch = new SpecSearch<>();
            specSearch.addSpecSearchUserFullName(searchAuthorName, "authorId", predicates, root, builder);
        }

        predicates.addAll(getPredicates(getUser().getUserId(), root, builder));
    }

    @Override
    public DocHistory processFromEntity(DocHistory entity, ProcessItemAction action, int rowCount) {
        //otoc nastavenie docId a historyId, lebo tak to pozaduje DT
        int docId = entity.getDocId();
        entity.setDocId(entity.getHistoryId());
        entity.setHistoryId(docId);

        WebpagesService.processFromEntity(entity, ProcessItemAction.GETALL, getRequest(), rowCount == 1);

        return entity;
    }
}
