package sk.iway.iwcm.doc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.components.structuremirroring.DocMirroringServiceV9;
import sk.iway.iwcm.editor.DocNoteDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UsersDB;

class DocPublishMultigroupTest extends BaseWebjetTest {

    /** Scheduled publication must skip Trash and its descendants with planned assets enabled or disabled. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void publishesOnlyCopiesOutsideTrash(boolean planned) {
        var publisher = new DocPublishService();
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        ReflectionTestUtils.setField(publisher, "ddr", pages);
        ReflectionTestUtils.setField(publisher, "dhr", history);
        var cache = mock(DocDB.class);
        var groups = mock(GroupsDB.class);
        var revision = new DocHistory();
        revision.setId(123L);
        revision.setDocId(42);
        revision.setGroupId(10);
        revision.setTitle("Scheduled title");
        revision.setDocLink("/scheduled.html");
        revision.setPublicable(true);
        revision.setPublishStartDate(new Date(1));
        when(history.findById(123L)).thenReturn(Optional.of(revision));
        when(pages.findById(42)).thenReturn(page(42, 10));
        var published = page(42, 10);
        published.setTitle(revision.getTitle());
        published.setAvailable(true);
        when(cache.getDoc(42, -1, false)).thenReturn(published);
        when(cache.getBasicDocDetails(51, false)).thenReturn(page(51, 11));
        when(cache.getBasicDocDetails(52, false)).thenReturn(page(52, 12));
        when(cache.getBasicDocDetails(53, false)).thenReturn(page(53, 13));
        when(groups.getPath(10)).thenReturn("/Site");
        when(groups.getPath(11)).thenReturn("/System/Trash");
        when(groups.getPath(12)).thenReturn("/System/Trash/Archive");
        when(groups.getPath(13)).thenReturn("/Site/News");
        when(groups.getGroup(anyInt())).thenReturn(new GroupDetails());
        when(groups.isInTrash(anyInt())).thenCallRealMethod();
        var prop = mock(Prop.class);
        when(prop.getText("config.trash_dir")).thenReturn("/System/Trash");

        try (var access = mockStatic(PlannedAccess.class); var plans = mockStatic(PlannedChangesService.class);
             var folders = mockStatic(GroupsDB.class); var docs = mockStatic(DocDB.class);
             var notes = mockStatic(DocNoteDB.class); var mappings = mockStatic(MultigroupMappingDB.class);
             var mirrors = mockStatic(DocMirroringServiceV9.class); var props = mockStatic(Prop.class);
             var users = mockStatic(UsersDB.class); var editor = mockStatic(EditorDB.class);
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            config.when(() -> Constants.getBoolean("webpagesNotifyAutorOnPublish")).thenReturn(false);
            props.when(() -> Prop.getInstance(Constants.getString("defaultLanguage"))).thenReturn(prop);
            access.when(PlannedAccess::enabled).thenReturn(planned);
            var service = mock(PlannedChangesService.class);
            plans.when(PlannedChangesService::getInstance).thenReturn(service);
            when(service.activeHistory(42)).thenReturn(123L);
            folders.when(GroupsDB::getInstance).thenReturn(groups);
            DocDBForTest.stubInstances(docs, cache);
            docs.when(() -> DocDB.getRootGroupL(anyInt(), any(), anyInt())).thenReturn(new int[3]);
            notes.when(DocNoteDB::getInstance).thenReturn(mock(DocNoteDB.class));
            mappings.when(() -> MultigroupMappingDB.getSlaveDocIds(42)).thenReturn(List.of(51, 52, 53));
            List<Integer> writes = new ArrayList<>();
            docs.when(() -> DocDB.saveDoc(any(DocDetails.class))).thenAnswer(call -> {
                DocDetails saved = call.getArgument(0);
                assertTrue(saved.isAvailable());
                assertEquals("Scheduled title", saved.getTitle());
                writes.add(saved.getDocId());
                return true;
            });

            assertNotNull(publisher.copyDHistory(revision, cache));
            assertEquals(List.of(53), writes);
            mirrors.verify(() -> DocMirroringServiceV9.getSyncId(51), never());
            mirrors.verify(() -> DocMirroringServiceV9.getSyncId(52), never());
        }
    }

    private static DocDetails page(int id, int groupId) {
        var page = new DocDetails();
        page.setDocId(id);
        page.setGroupId(groupId);
        page.setAvailable(false);
        return page;
    }
}
