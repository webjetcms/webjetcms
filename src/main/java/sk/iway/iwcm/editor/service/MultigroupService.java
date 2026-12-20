package sk.iway.iwcm.editor.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.RequestScope;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.structuremirroring.DocMirroringServiceV9;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.users.UsersDB;

/**
 * Web stranky je mozne ukladat do viacerych adresarov, deje sa to pomocou tabulky multigroup_mapping,
 * kde je urceny vztah medzi hlavnou (master) strankou a kopiami (slave) strankami.
 *
 * Technicky sa vzdy primarne pracuje s master strankou, ale po jej ulozeni sa jej obsah nakopiruje
 * aj do slave stranok (v tabulke documents).
 */
@Service
@RequestScope
public class MultigroupService {

    private DocDB docDB;
    private GroupsDB groupsDB;
    private HttpServletRequest request;
	private EditorService editorService;

    @Autowired
    public MultigroupService(HttpServletRequest httpServletRequest, EditorService editorService) {
        this.docDB = DocDB.getInstance();
        this.groupsDB = GroupsDB.getInstance();
        this.request = httpServletRequest;
		this.editorService = editorService;
    }

    /**
     * Requires {@code addPage} and an editable destination only for newly linked copies.
     * Tools must retain every copy outside Trash. Deleted copies are preserved independently of the submitted list.
     * Permissions for the master page itself are checked by {@link EditorService#checkSavePermissions}.
     *
     * @param masterDocId resolved master ID, or a non-positive ID for a new page
     * @param otherGroups submitted copy folders; {@code null} leaves the caller's behavior unchanged
     */
    public void checkNewCopyGroupPermissions(int masterDocId, List<GroupDetails> otherGroups) {
        if (otherGroups == null) return;
        boolean toolRequest = AiToolService.isToolRequest(request);
        if (otherGroups.isEmpty() && !toolRequest) return;

        Set<Integer> newGroupIds = new HashSet<>();
        for (GroupDetails group : otherGroups) {
            if (group == null || group.getGroupId() < 1) {
                throw new RuntimeException(editorService.getProp().getText("admin.editPage.error"));
            }
            newGroupIds.add(group.getGroupId());
        }
        if (masterDocId > 0) {
            for (Integer docId : MultigroupMappingDB.getSlaveDocIds(masterDocId)) {
                DocDetails slave = docDB.getBasicDocDetails(docId, true);
                boolean retained = slave != null && newGroupIds.remove(slave.getGroupId());
                if (toolRequest && !retained && (slave == null || !groupsDB.isInTrash(slave.getGroupId()))) {
                    throw permanentCopyDeletion();
                }
            }
        }

        if (newGroupIds.isEmpty()) return;

        Identity user = UsersDB.getCurrentUser(request);
        if (user == null || user.isDisabledItem("addPage")) {
            throw new RuntimeException(editorService.getProp().getText("admin.addPage.addPageDisabled.error"));
        }
        for (Integer groupId : newGroupIds) {
            if (groupsDB.getGroup(groupId) == null || groupsDB.isInTrash(groupId) || !GroupsDB.isGroupEditable(user, groupId)) {
                throw new RuntimeException(editorService.getProp().getText("admin.editPage.error"));
            }
        }
    }

    private ResponseStatusException permanentCopyDeletion() {
        return new ResponseStatusException(HttpStatus.CONFLICT, editorService.getProp().getText("editor.aiTrashOnly"));
    }

    /**
	 * Vyriesi zapis slave mapovani pri ukladani web stranky
	 * @param editedDoc
	 * @param docIdOriginal - docid of originally edited doc (aka slave edited docId)
	 * @param otherGroups
	 * @param redirect
	 * @return true, ak je potrebne refreshnut lave menu (pribudla/zmenila sa niekde polozka)
	 */
	public boolean multigroupHandleSlaves(DocDetails editedDoc, int docIdOriginal, List<GroupDetails> otherGroups, boolean redirect) {

		checkNewCopyGroupPermissions(editedDoc.getDocId(), otherGroups);

		boolean refreshMenu = false;

		Map<Integer, Integer> groupMapping = new HashMap<>();
		List<Integer> toDelete = new ArrayList<>();

		if (otherGroups != null) {
			for(GroupDetails group : otherGroups) {
				int groupId = group.getGroupId();
				if(groupId > 0)
					groupMapping.put(groupId, -1);
			}
		}
		for(Integer docId : MultigroupMappingDB.getSlaveDocIds(editedDoc.getDocId())) {
			DocDetails doc1 = docDB.getBasicDocDetails(docId, true);
			// Several deleted copies can share the same folder. Keep them out of both writes and removals.
			if (groupsDB.isInTrash(doc1.getGroupId())) {
				groupMapping.remove(doc1.getGroupId());
				continue;
			}
			if(groupMapping.get(doc1.getGroupId()) != null) {
				groupMapping.put(doc1.getGroupId(), docId);
			} else {
				// nejaky adresar bol odstraneny, refreshni lavy strom
				refreshMenu = true;
				toDelete.add(docId);
			}
		}

		// Recheck the actual removal list in case the mappings changed after validation.
		if (!toDelete.isEmpty() && AiToolService.isToolRequest(request)) throw permanentCopyDeletion();

		//multikategorie (praca so slave clankami)
		DocDetails masterDoc = docDB.getDoc(editedDoc.getDocId(), -1, false);
		// newMultigroupMapping updates existing links. Only unlink removed copies before mirroring.
		for (int docId : toDelete) {
			MultigroupMappingDB.deleteSlaveDocFromMapping(docId);
		}

		if(redirect) { masterDoc.setExternalLink(masterDoc.getVirtualPath()); }

		boolean multiGroupkeepSortPriority = Constants.getBoolean("multiGroupKeepSortPriority");
		int formSortPriority = editedDoc.getSortPriority();

		for(Map.Entry<Integer, Integer> me : groupMapping.entrySet()) {
			Integer groupId = me.getKey();
			Integer docId = me.getValue();
			if(docId != null) {
				Logger.debug(MultigroupService.class, "Saving slave doc: "+docId+" to group "+groupId);
				//every group of master-slave mapping has its own syncId, so we need to get it for each slave doc
				int syncId = -1;
				if(docId < 0) {
					masterDoc.setVirtualPath("");
				} else {
					masterDoc.setVirtualPath(docDB.getBasicDocDetails(docId, true).getVirtualPath());
					//restore syncId for existing slave doc
					syncId = DocMirroringServiceV9.getSyncId(docId);
				}
				masterDoc.setSyncId(syncId);

				if (docIdOriginal == docId.intValue()) {
					//keep virtual path for edited doc (slave)
					masterDoc.setVirtualPath(editedDoc.getVirtualPath());
				}

				if(Boolean.TRUE.equals(editedDoc.getGenerateUrlFromTitle())) {
					masterDoc.setVirtualPath("");
					masterDoc.setEditorVirtualPath("");
				}

				//ak chcem zachovat sort priority
				if(multiGroupkeepSortPriority) {
					if(docIdOriginal != docId.intValue()) {
						//ak to nie je masterDocId zachovaj sort prioritu
						multiGroupKeepSortPriority(masterDoc, docId);
					} else {
						masterDoc.setSortPriority(formSortPriority);
					}
				}

				masterDoc.setDocId(docId);
				masterDoc.setGroupId(groupId.intValue());
				DocDB.saveDoc(masterDoc);
				setDefaultDocId(masterDoc.getGroupId(), masterDoc.getDocId());
				//POZOR: teraz uz mame v masterDoc.getDocId hodnotu ulozeneho SLAVE
				MultigroupMappingDB.newMultigroupMapping(masterDoc.getDocId(), editedDoc.getDocId(), redirect);
				docDB.updateInternalCaches(masterDoc.getDocId());

				if(docId < 0) {
					// nejaky adresar bol pridany, refreshni lavy strom
					refreshMenu = true;
				}

				//handle AtrDB, always clean because we receive ID of master attributes
				editorService.saveAttrs(masterDoc, editedDoc.getEditorFields().getAttrs(), true);
			}
		}

		//must be before DocDB.deleteDoc because DocDB.deleteDoc() will remove also the mapping
		DocMirroringServiceV9.handleMultigroupMapping(editedDoc, toDelete, redirect, request);

		// odstranime DocDetails pre zmazane slave mappingy
		for(Integer docId : toDelete) {
			DocDB.deleteDoc(docId, request, false);
		}

		//ak sme nieco zmazali refreshneme DocDB
		if(toDelete.isEmpty()==false)	{
			DocDB.getInstance(true);
		} else {
			docDB.forceRefreshMasterSlaveMappings(); //refreshnem master-slave mapy
		}

		return refreshMenu;
	}

    /**
	 * Skontroluje a nastavi default docid adresara (ak je neplatne alebo nenastavene)
	 * @param groupId
	 * @param docId
	 */
	public void setDefaultDocId(int groupId, int docId) {
		setDefaultDocId(groupId, docId, false);
	}

	/**
	 * Skontroluje a nastavi default docid adresara (ak je neplatne alebo nenastavene)
	 * @param groupId
	 * @param docId
	 * @param addGroupSchedulerRecord - true, ak chceme pri zmene default docu pridat zaznam do GroupSchedulerDto
	 */
	public void setDefaultDocId(int groupId, int docId, boolean addGroupSchedulerRecord) {
		//ak je to prva stranka v adresari a adresar nema defaultDoc, nastav
		GroupDetails group = groupsDB.getGroup(groupId);
		if (group != null) {
			DocDetails doc = docDB.getBasicDocDetails(group.getDefaultDocId(), false);

			if ((group.getDefaultDocId() < 1 && group.getNavbar().indexOf("<a") == -1) || doc == null) {
				group.setDefaultDocId(docId);
				groupsDB.setGroup(group, true, addGroupSchedulerRecord);
			}
		}
	}

	/**
	 * Slave strankam nastavi prioritu na existujucu hodnotu v DB.
	 * Pouziva sa, ked maju slave stranky rozdielnu sort prioritu.
	 * @param doc
	 * @param slaveDocId
	 */
    private void multiGroupKeepSortPriority(DocDetails doc, int slaveDocId) {
		DocDetails slaveDoc = docDB.getBasicDocDetails(slaveDocId, false);
		if(slaveDoc != null) {
			doc.setSortPriority(slaveDoc.getSortPriority());
		}
	}

    /**
     * Pre zadane docId vrati ID master dokumentu, alebo -1 ak web starnka nie je vo viacerych adresaroch
     * @param docId
     * @return
     */
    public int getMasterDocId(int docId) {
        return MultigroupMappingDB.getMasterDocId(docId);
    }
}
