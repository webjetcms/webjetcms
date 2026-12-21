package sk.iway.iwcm.editor.service;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.components.structuremirroring.DocMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.GroupMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.MirroringService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.rest.DeleteMirrorsResult;

/**
 * Previews direct mirrors targeted by deletion without expanding folder contents or deleting data.
 * The mandatory mirror warning and the optional file list have separate failure handling
 * so a storage problem cannot hide the other pages affected by deletion.
 */
@Service
public class DeleteMirrorsService {
    private final EditorService editorService;
    private final PageMediaCleanup fileCleanup;

    public DeleteMirrorsService(EditorService editorService, PageMediaCleanup fileCleanup) {
        this.editorService = editorService;
        this.fileCleanup = fileCleanup;
    }

    /**
     * Returns unique mirrors of the selected pages, excluding the selection itself.
     * Paths inaccessible to the user are represented only by the hidden-mirrors flag.
     *
     * @param ids selected page IDs
     * @param user current administration user
     * @return mirror warnings and whether at least one selected page can offer cleanup
     */
    public DeleteMirrorsResult getPageMirrors(List<Integer> ids, Identity user) {
        Set<Integer> selectedIds = getSelectedIds(ids);
        Set<Integer> seenIds = new HashSet<>(selectedIds);
        DeleteMirrorsResult result = new DeleteMirrorsResult();
        GroupsDB groupsDB = GroupsDB.getInstance();

        for (int id : selectedIds) {
            DocDetails doc = getSelectedPage(id, user);

            if (!result.isPageFileCleanupAvailable() && offerFileCleanup(doc)) {
                result.setPageFileCleanupAvailable(true);
                result.setPageFileCleanupDefaultChecked(Constants.getBoolean("editorDeleteUnusedPageFilesDefault"));
            }
            int syncId = DocMirroringServiceV9.getSyncId(id);
            // Match ON_DELETE even in Trash: only configured mirroring trees participate.
            if (syncId <= 1 || MirroringService.isEnabled(doc.getGroupId()) == false) continue;

            for (DocDetails mirror : DocMirroringServiceV9.getDocBySyncId(syncId, id)) {
                if (seenIds.add(mirror.getDocId()) == false) continue;
                if (canAccessPage(mirror, user) == false) {
                    result.setHiddenMirrors(true);
                    continue;
                }
                result.getItems().add(new DeleteMirrorsResult.Item(mirror.getDocId(), mirror.getFullPath(), groupsDB.getDomain(mirror.getGroupId())));
            }
        }
        return result;
    }

    /**
     * Offers cleanup only when eligibility can be established. If the history
     * lookup fails, the dialog can still show the mandatory mirror warning.
     *
     * @param page selected page whose access has already been checked
     * @return true if the editor can offer immediate cleanup for this page
     */
    private boolean offerFileCleanup(DocDetails page) {
        try {
            return editorService.canChooseFileCleanup(page);
        } catch (RuntimeException ex) {
            // A failed media lookup must not prevent the mandatory mirror preview or ordinary deletion.
            Logger.error(DeleteMirrorsService.class, ex);
            return false;
        }
    }

    /**
     * Rechecks access and cleanup eligibility for the separate file request.
     * A failed scan must reach the dialog so it can disable cleanup instead of
     * presenting a partial list as a complete preview.
     *
     * @param ids selected page IDs, which may include duplicates or pages requiring approval
     * @param user administrator requesting the preview
     * @return one file list per distinct eligible page, including empty lists
     * @throws IOException if a storage location or site source cannot be read
     * @throws SQLException if page or file references cannot be queried
     */
    public List<PageMediaCleanup.PageFiles> getPageFiles(List<Integer> ids, Identity user) throws IOException, SQLException {
        List<DocDetails> pages = new ArrayList<>();
        for (int id : getSelectedIds(ids)) {
            DocDetails page = getSelectedPage(id, user);
            if (editorService.canChooseFileCleanup(page)) pages.add(page);
        }
        return fileCleanup.preview(pages, user);
    }

    private DocDetails getSelectedPage(int id, Identity user) {
        DocDB docDB = DocDB.getInstance();
        DocDetails doc = docDB.getBasicDocDetails(id, false);
        // A page saved on another node may already be listed before its metadata reaches this cache.
        if (doc == null) doc = docDB.getDoc(id, -1, false);
        if (doc == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (!canAccessPage(doc, user)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return doc;
    }

    /**
     * Returns unique mirrors of the selected folders without looking up their pages or descendants.
     *
     * @param ids selected folder IDs
     * @param user current administration user
     * @return direct folder mirrors, with an indicator for paths inaccessible to the user
     */
    public DeleteMirrorsResult getGroupMirrors(List<Integer> ids, Identity user) {
        if (user == null || user.isDisabledItem("deleteDir") || user.isDisabledItem("editDir")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        Set<Integer> selectedIds = getSelectedIds(ids);
        Set<Integer> seenIds = new HashSet<>(selectedIds);
        DeleteMirrorsResult result = new DeleteMirrorsResult();
        GroupsDB groupsDB = GroupsDB.getInstance();

        for (int id : selectedIds) {
            GroupDetails group = groupsDB.getGroup(id);
            if (group == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            if (WebpagesService.isInTenant(group) == false || GroupsDB.isGroupEditable(user, id) == false) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }

            int syncId = GroupMirroringServiceV9.getSyncId(id);
            // A configured root can remain enabled after the whole folder moves to Trash.
            if (syncId <= 1 || MirroringService.isEnabled(id) == false) continue;

            for (GroupDetails mirror : GroupMirroringServiceV9.getGroupsBySyncId(syncId, id)) {
                if (seenIds.add(mirror.getGroupId()) == false) continue;
                if (WebpagesService.isInTenant(mirror) == false || (GroupsDB.isGroupEditable(user, mirror.getGroupId()) == false
                        && GroupsDB.isGroupViewable(user, mirror.getGroupId()) == false)) {
                    result.setHiddenMirrors(true);
                    continue;
                }
                result.getItems().add(new DeleteMirrorsResult.Item(mirror.getGroupId(), mirror.getFullPath(), mirror.getDomainName()));
            }
        }
        return result;
    }

    private Set<Integer> getSelectedIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return new LinkedHashSet<>(ids);
    }

    private boolean canAccessPage(DocDetails doc, Identity user) {
        return user != null && WebpagesService.isInTenant(GroupsDB.getInstance().getGroup(doc.getGroupId()))
                && editorService.isPageEditable(user, doc, true);
    }
}
