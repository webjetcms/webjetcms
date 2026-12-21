package sk.iway.iwcm.doc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Date;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.editor.DocNoteDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

/** Covers publication paths that bypass EditorService.updateWebpage. */
class GroupTitlePublicationTest extends BaseWebjetTest {

    /** The scheduler must wait for a successful publication and use the published folder. */
    @ParameterizedTest
    @CsvSource({"false, 42", "true, 42", "false, -1", "true, -1", "false, 60", "true, 60"})
    void updatesFolderAfterPublication(boolean planned, int initialDefault) {
        var publisher = new DocPublishService();
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        ReflectionTestUtils.setField(publisher, "ddr", pages);
        ReflectionTestUtils.setField(publisher, "dhr", history);
        var current = new DocDetails();
        current.setDocId(42);
        current.setGroupId(10);
        when(pages.findById(42)).thenReturn(current);
        var revision = new DocHistory();
        revision.setId(123L);
        revision.setDocId(42);
        revision.setGroupId(20);
        revision.setTitle("Scheduled title");
        revision.setDocLink("/scheduled.html");
        revision.setPublicable(true);
        revision.setPublishStartDate(new Date(1));
        when(history.findById(123L)).thenReturn(Optional.of(revision));
        var cache = mock(DocDB.class);
        var groups = mock(GroupsDB.class);
        int groupId = planned ? 10 : 20;
        var folder = new GroupDetails();
        folder.setGroupId(groupId);
        folder.setDefaultDocId(initialDefault);
        when(groups.getGroup(groupId)).thenReturn(folder);
        when(groups.setGroup(folder)).thenAnswer(call -> {
            verify(cache).updateInternalCaches(42);
            return true;
        });
        if (initialDefault > 0) when(cache.getBasicDocDetails(initialDefault, false)).thenReturn(new DocDetails());

        try (var access = mockStatic(PlannedAccess.class); var plans = mockStatic(PlannedChangesService.class);
             var folders = mockStatic(GroupsDB.class); var docs = mockStatic(DocDB.class);
             var sync = mockStatic(GroupsService.class); var users = mockStatic(UsersDB.class);
             var notes = mockStatic(DocNoteDB.class); var mappings = mockStatic(MultigroupMappingDB.class);
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            access.when(PlannedAccess::enabled).thenReturn(planned);
            var service = mock(PlannedChangesService.class);
            plans.when(PlannedChangesService::getInstance).thenReturn(service);
            when(service.activeHistory(42)).thenReturn(123L);
            folders.when(GroupsDB::getInstance).thenReturn(groups);
            DocDBForTest.stubInstances(docs, cache);
            docs.when(() -> DocDB.getRootGroupL(anyInt(), any(), anyInt())).thenReturn(new int[3]);
            notes.when(DocNoteDB::getInstance).thenReturn(mock(DocNoteDB.class));
            config.when(() -> Constants.getBoolean("webpagesNotifyAutorOnPublish")).thenReturn(false);
            sync.when(() -> GroupsService.canSyncTitle(42, groupId)).thenReturn(true);
            docs.when(() -> DocDB.changeGroupTitle(groupId, 42, "Scheduled title")).thenAnswer(call -> {
                verify(cache).updateInternalCaches(42);
                return true;
            });
            revision.setDisapprovedBy(9);
            assertNull(publisher.copyDHistory(revision, cache));
            revision.setDisapprovedBy(null);
            when(pages.saveAndFlush(any(DocDetails.class))).thenThrow(new IllegalStateException())
                .thenAnswer(call -> call.getArgument(0));
            assertThrows(IllegalStateException.class, () -> publisher.copyDHistory(revision, cache));
            docs.verify(() -> DocDB.changeGroupTitle(anyInt(), anyInt(), anyString()), never());
            assertEquals(initialDefault, folder.getDefaultDocId());
            verify(groups, never()).setGroup(any());
            assertNotNull(publisher.copyDHistory(revision, cache));
            docs.verify(() -> DocDB.changeGroupTitle(groupId, 42, "Scheduled title"), times(initialDefault == 42 ? 1 : 0));
            assertEquals(initialDefault < 1 ? 42 : initialDefault, folder.getDefaultDocId());
            verify(groups, times(initialDefault < 1 ? 1 : 0)).setGroup(folder);
        }
    }

    /** Legacy inline edits can request publication and still be deferred by scheduling. */
    @ParameterizedTest
    @ValueSource(strings = {"draft", "scheduled", "publish", "sync-disabled"})
    void legacyEditorSyncsOnlyLiveUpdates(String mode) {
        var request = new MockHttpServletRequest();
        var form = new EditorForm();
        form.setDocId(42);
        form.setGroupId(10);
        form.setAuthorId(7);
        form.setTitle("New title");
        form.setPublish(mode.equals("draft") ? "0" : "1");
        form.setPublicable(mode.equals("scheduled"));
        form.setApproveHistoryId(0);
        try (var editor = mockStatic(EditorDB.class); var docs = mockStatic(DocDB.class);
             var groups = mockStatic(GroupsDB.class); var sync = mockStatic(GroupsService.class);
             var pool = mockStatic(DBPool.class, RETURNS_DEEP_STUBS); var users = mockStatic(UsersDB.class);
             var notes = mockStatic(DocNoteDB.class); var props = mockStatic(Prop.class);
             var events = mockStatic(WebjetEventPublisher.class); var audit = mockStatic(Adminlog.class)) {
            editor.when(() -> EditorDB.saveEditorForm(form, request)).thenCallRealMethod();
            users.when(() -> UsersDB.getUser(7)).thenReturn(new UserDetails());
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            groups.when(GroupsDB::getInstance).thenReturn(mock(GroupsDB.class));
            notes.when(DocNoteDB::getInstance).thenReturn(mock(DocNoteDB.class));
            sync.when(() -> GroupsService.canSyncTitle(42, 10)).thenReturn(!mode.equals("sync-disabled"));
            EditorDB.saveEditorForm(form, request);
            assertNull(request.getSession().getAttribute("cssError"));
            assertEquals(mode.equals("publish") || mode.equals("sync-disabled") ? "1" : "0", form.getPublish());
            docs.verify(() -> DocDB.changeGroupTitle(10, 42, "New title"), times(mode.equals("publish") ? 1 : 0));
        }
    }
}
