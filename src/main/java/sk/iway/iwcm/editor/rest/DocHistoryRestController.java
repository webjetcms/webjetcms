package sk.iway.iwcm.editor.rest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.DocBasic;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocHistory;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.HistoryDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.stat.heat_map.HeatMapHistoryService;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.system.datatable.BaseEditorFields;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.ProcessItemAction;

/**
 * Lists page history and deletes authorized versions while preserving the current version and pending approvals.
 */
@RestController
@Datatable
@RequestMapping(value = "/admin/rest/web-pages/history")
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('Constants:webpagesFunctionsPerms')")
public class DocHistoryRestController extends DatatableRestControllerV2<DocHistoryDto, Long>{

    private final DocHistoryRepository docHistoryRepository;

    @Autowired
    public DocHistoryRestController(DocHistoryRepository docHistoryRepository) {
        super(null);
        this.docHistoryRepository = docHistoryRepository;
    }

    @Override
    public Page<DocHistoryDto> getAllItems(Pageable pageable) {

        DatatablePageImpl<DocHistoryDto> page;

        if("true".equals(getRequest().getParameter("auditVersion"))) {
            // The audit log lists scheduled pages globally under its own permission.
            if(!getUser().isEnabledItem("cmp_adminlog")) throw new IllegalArgumentException("Access is denied");

            GroupDetails gd = null;
            DocDB docDB = DocDB.getInstance();
            GroupsDB groupsDB = GroupsDB.getInstance();
            List<DocBasic> publicableDocs = docDB.getPublicableDocs();
            List<DocHistoryDto> docDetailsList = new ArrayList<>();

            for(DocBasic publicableDoc : publicableDocs) {
                gd = groupsDB.getGroup(publicableDoc.getGroupId());
                if(gd != null) { //ak stranka ma adresar, pridam ju do zoznamu
                    if (publicableDoc instanceof DocDetails) {
                        DocHistoryDto dto = DocHistoryDtoMapper.INSTANCE.docToHistoryDto((DocDetails)publicableDoc);
                        BaseEditorFields ef = new BaseEditorFields();
                        ef.addRowClass("is-disabled");
                        dto.setEditorFields(ef);
                        docDetailsList.add(dto);
                    } else if (publicableDoc instanceof DocHistory) {
                        docDetailsList.add(DocHistoryDtoMapper.INSTANCE.docHistoryToHistoryDto((DocHistory)publicableDoc));
                    }
                }
            }

            docDetailsList.sort(Comparator.comparing(DocHistoryDto::getPublishStartDate, Comparator.nullsFirst(Comparator.naturalOrder())));
            page = new DatatablePageImpl<>(docDetailsList);
        } else {
            Identity user = getUser();
            if (user == null || !user.isEnabledItem("menuWebpages")) throw new IllegalArgumentException("Access is denied");

            int requestedId = Tools.getIntValue(getRequest().getParameter("docId"), -1);
            if (requestedId < 1) return new DatatablePageImpl<>(List.of());

            // Authorize the current stored page before looking up any of its revisions.
            DocDB docDB = DocDB.getInstance();
            DocDetails requested = docDB.getDoc(requestedId, -1, false);
            if (!isSameDocId(requested, requestedId) || !EditorService.hasPagePermission(user, requested)) {
                return new DatatablePageImpl<>(List.of());
            }

            int masterId = MultigroupMappingDB.getMasterDocId(requestedId);
            int docId = masterId > 0 ? masterId : requestedId;
            boolean checkAccessGroups = Constants.getBoolean("adminCheckUserGroups");
            if (docId != requestedId) {
                // A permitted slave can read its master's shared history. Check the real
                // source and its access groups before replacing the ID in the response.
                DocDetails source = docDB.getDoc(docId, -1, false);
                if (!isSameDocId(source, docId) || (checkAccessGroups && !DocDB.canAccess(source, user, true))) {
                    return new DatatablePageImpl<>(List.of());
                }
            }

            HistoryDB historyDB = new HistoryDB(DBPool.getDBName(getRequest()));
            List<DocDetails> docDetailsList = historyDB.getHistory(docId, false, false);
            if (docDetailsList.isEmpty()) return new DatatablePageImpl<>(List.of());

            // The edit check controls which versions offer the delete action.
            boolean editable = EditorDB.isPageEditable(user, docId);
            boolean cleanup = user.isEnabledItem("cmp_data_deleting");
            long now = Tools.getNow();
            List<DocHistoryDto> historyDtos = new ArrayList<>();
            for (DocDetails doc : docDetailsList) {
                // Check the revision against its actual source before creating the DTO or remapping its page ID.
                if (doc.getDocId() != docId || doc.getHistoryId() < 1 ||
                        (checkAccessGroups && !DocDB.canAccess(doc, user, true))) continue;
                DocHistoryDto dto = DocHistoryDtoMapper.INSTANCE.docToHistoryDto(doc);
                dto.setDeleteAllowed(editable && !doc.isHistoryActual() && !doc.isHistoryAwaitingApprove()
                    && (cleanup || (doc.isPublicable() && doc.getPublishStart() > now)));
                if (docId != requestedId) {
                    // Preserve docId from the original request for multigroup mappings.
                    dto.setDocId(requestedId);
                }
                historyDtos.add(dto);
            }
            page = new DatatablePageImpl<>(historyDtos);
        }

        processFromEntity(page, ProcessItemAction.GETALL);
        return page;
    }

    private static boolean isSameDocId(DocDetails doc, int docId) {
        return doc != null && doc.getDocId() == docId;
    }

    @Override
    public boolean deleteItem(DocHistoryDto entity, long id) {
        DocHistory history = docHistoryRepository.findById(id).orElse(null);
        if (history == null || !EditorDB.isPageEditable(getUser(), history.getDocId())) return false;

        boolean deleted = docHistoryRepository.deleteDeletableById(history.getId(), history.getDocId(),
            getUser().isEnabledItem("cmp_data_deleting"), new Date(Tools.getNow())) > 0;
        if (deleted) {
            HeatMapHistoryService.historyDeleted(history.getDocId());
            Adminlog.add(Adminlog.TYPE_DATA_DELETING, getUser().getUserId(),
                "Deleted page history: docId=" + history.getDocId() + ", historyId=" + history.getId(),
                history.getDocId(), history.getHistoryId());
        }
        return deleted;
    }

    @Override
    public void beforeSave(DocHistoryDto entity) {
        throwError("datatables.error.recordIsNotEditable");
    }

    @Override
    public DocHistoryDto processFromEntity(DocHistoryDto entity, ProcessItemAction action) {
        if (entity.isHistoryActual()) {
            BaseEditorFields ef = entity.getEditorFields();
            if (ef == null) ef = new BaseEditorFields();
            ef.addRowClass("is-default-page");
            entity.setEditorFields(ef);
        }
        if (entity.isDisableAfterEnd()) {
            entity.setPublishEndExtra(entity.getPublishEndDate());
        }
        //If history record is disapproved, set it's color to red in table
        if(entity.getHistoryDisapprovedByName() != null && !entity.getHistoryDisapprovedByName().isEmpty()) {
            if(entity.getEditorFields() == null) {
                BaseEditorFields ef = new BaseEditorFields();
                entity.setEditorFields(ef);
            }
            entity.getEditorFields().addRowClass("is-disapproved");
        }
        return entity;
    }
}
