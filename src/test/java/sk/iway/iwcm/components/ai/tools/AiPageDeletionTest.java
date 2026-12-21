package sk.iway.iwcm.components.ai.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.components.ai.tools.registry.AiToolRegistry;
import sk.iway.iwcm.components.structuremirroring.DocMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.MirroringService;
import sk.iway.iwcm.components.structuremirroring.SaveListener;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.service.DeleteRequestContext;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.editor.service.PageMediaCleanup;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEvent;
import sk.iway.iwcm.users.UsersDB;

/** Exercises page deletion and its real mirror listener with isolated storage and separate request contexts. */
class AiPageDeletionTest {
    private final RequestBean previous = SetCharacterEncodingFilter.getCurrentRequestBean();
    private final Identity user = mock(Identity.class);
    private final DocDetailsRepository pages = mock(DocDetailsRepository.class);
    private final DocHistoryRepository history = mock(DocHistoryRepository.class);
    private final ApproveService approval = mock(ApproveService.class);
    private final PageMediaCleanup fileCleanup = mock(PageMediaCleanup.class);
    private final GroupsDB groups = mock(GroupsDB.class);
    private final ApplicationContext context = mock(ApplicationContext.class);
    private final DocDetails sk = page(42, 10);
    private final DocDetails en = page(43, 11);

    @AutoClose private final MockedStatic<Constants> constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
    @AutoClose private final MockedStatic<GroupsDB> folders = mockStatic(GroupsDB.class);
    @AutoClose private final MockedStatic<DocDB> documents = mockStatic(DocDB.class);
    @AutoClose private final MockedStatic<UsersDB> users = mockStatic(UsersDB.class);
    @AutoClose private final MockedStatic<Prop> translations = mockStatic(Prop.class);
    @AutoClose private final MockedStatic<MirroringService> mirroring = mockStatic(MirroringService.class);
    @AutoClose private final MockedStatic<DocMirroringServiceV9> mirrors = mockStatic(DocMirroringServiceV9.class);
    @AutoClose private final MockedStatic<MultigroupMappingDB> mappings = mockStatic(MultigroupMappingDB.class);
    @AutoClose private final MockedStatic<Adminlog> audit = mockStatic(Adminlog.class);
    @AutoClose private final MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class);

    @BeforeEach
    void setUp() {
        constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(false);
        constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(false);
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(user);
        users.when(() -> UsersDB.checkUserPerms(eq(user), any())).thenReturn(true);
        folders.when(() -> GroupsDB.isGroupEditable(eq(user), anyInt())).thenReturn(true);
        folders.when(GroupsDB::getInstance).thenReturn(groups);
        documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        translations.when(Prop::getInstance).thenReturn(prop);
        translations.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        GroupDetails trash = new GroupDetails();
        trash.setGroupId(99);
        when(groups.getTrashGroup()).thenReturn(trash);
        when(groups.getGroup(99)).thenReturn(trash);
        when(groups.getParentGroups(99, true)).thenReturn(List.of(trash));
        when(groups.getURLPath(99)).thenReturn("/System/Trash");
        when(groups.getURLPath(10)).thenReturn("/SK");
        when(groups.getURLPath(11)).thenReturn("/EN");
        when(pages.findById(42L)).thenReturn(Optional.of(sk));
        when(pages.findById(43L)).thenReturn(Optional.of(en));
        when(history.findMaxHistoryId(anyInt())).thenReturn(1);
        doAnswer(call -> {
            DocDetails page = call.<Integer>getArgument(2) == 42 ? sk : en;
            page.setGroupId(call.getArgument(1));
            return null;
        }).when(pages).moveToTrash(eq(false), anyInt(), anyInt());
        mirroring.when(() -> MirroringService.isEnabled(10)).thenReturn(true);
        mirrors.when(() -> DocMirroringServiceV9.getSyncId(42)).thenReturn(500);
        mirrors.when(() -> DocMirroringServiceV9.getDocBySyncId(500, 42)).thenReturn(List.of(en));
        when(context.containsBean("editorService")).thenReturn(true);
        doAnswer(call -> {
            new SaveListener().handleDocSave(call.getArgument(0));
            return null;
        }).when(context).publishEvent(any(WebjetEvent.class));
    }

    @AfterEach
    void restoreRequest() {
        SetCharacterEncodingFilter.setCurrentRequestBean(previous);
    }

    private EditorService newRequest(boolean tool) {
        var bean = new RequestBean();
        bean.setSpringContext(context);
        SetCharacterEncodingFilter.setCurrentRequestBean(bean);
        var request = new MockHttpServletRequest();
        if (tool) request.setAttribute(AiToolService.TARGET, mock(AiToolRegistry.Entry.class));
        var editor = new EditorService(pages, history, null, null, null, approval, request);
        ReflectionTestUtils.setField(editor, "fileCleanup", fileCleanup);
        when(context.getBean("editorService", EditorService.class)).thenReturn(editor);
        return editor;
    }

    private static DocDetails page(int id, int groupId) {
        DocDetails page = new DocDetails();
        page.setDocId(id);
        page.setGroupId(groupId);
        return page;
    }

    /** A later tool call must use the stored location even if the request still contains the original folder. */
    @Test
    void separateToolRequestsKeepBothMirrorsInTrash() {
        assertTrue(newRequest(true).deleteWebpage(sk, true));
        assertEquals(99, sk.getGroupId());
        assertEquals(99, en.getGroupId());
        assertTrue(DeleteRequestContext.isDeleted(DocDetails.class, 43));
        var next = newRequest(true);
        assertFalse(DeleteRequestContext.isDeleted(DocDetails.class, 43));
        var rejected = assertThrows(ResponseStatusException.class, () -> next.deleteWebpage(page(43, 11), true));
        assertEquals(HttpStatus.CONFLICT, rejected.getStatusCode());
        verify(pages, never()).deleteById(any(Long.class));
        verify(pages, never()).deleteByDocIdIn(any());
        verify(pages, times(2)).moveToTrash(eq(false), eq(99), anyInt());
    }

    /** No listener, approval request or write may start if the page or a mirror would be permanently deleted. */
    @ParameterizedTest
    @ValueSource(strings = {"disabled", "missing", "invalid", "trash", "subfolder", "custom-url", "ancestor", "mirror", "approval"})
    void refusesPermanentDeletionBeforeSideEffects(String reason) {
        switch (reason) {
            case "disabled" -> constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(true);
            case "missing" -> when(groups.getTrashGroup()).thenReturn(null);
            case "invalid" -> groups.getTrashGroup().setGroupId(-1);
            case "trash" -> sk.setGroupId(99);
            case "subfolder" -> when(groups.getURLPath(10)).thenReturn("/System/Trash/Archive");
            case "custom-url" -> when(groups.isInTrash(10)).thenReturn(true);
            case "ancestor" -> when(groups.getParentGroups(10, true)).thenAnswer(call -> List.of(groups.getTrashGroup()));
            case "mirror" -> en.setGroupId(99);
            case "approval" -> { sk.setGroupId(99); when(approval.needApprove()).thenReturn(true); }
            default -> fail(reason);
        }
        var editor = newRequest(true);
        var rejected = assertThrows(ResponseStatusException.class, () -> editor.deleteWebpage(sk, true));
        assertEquals(HttpStatus.CONFLICT, rejected.getStatusCode());
        assertEquals("editor.aiTrashOnly", rejected.getReason());
        verify(context, never()).publishEvent(any(WebjetEvent.class));
        verify(pages, never()).moveToTrash(anyBoolean(), anyInt(), anyInt());
        verify(pages, never()).deleteById(any(Long.class));
        verifyNoInteractions(history, fileCleanup);
    }

    /** Verifies that a user without {@code pageSave} cannot preview cleanup or trigger file checks. */
    @Test
    void hidesCleanupWithoutPageSavePermission() {
        sk.setGroupId(99);
        when(user.isDisabledItem("pageSave")).thenReturn(true);
        assertFalse(newRequest(false).canChooseFileCleanup(sk));
        verifyNoInteractions(fileCleanup);
    }

    /** Verifies that Trash is a valid destination for a similarly named live folder but never for itself or its descendants. */
    @Test
    void administrativeFolderDeletionUsesTrashAncestry() {
        GroupDetails trash = groups.getTrashGroup();
        GroupDetails archive = new GroupDetails();
        archive.setGroupId(11);
        archive.setFullPath("/System/Trash-archive");
        when(groups.isInTrash(11)).thenReturn(true);
        when(groups.getParentGroups(11, true)).thenReturn(List.of(archive));
        assertSame(trash, GroupsService.groupTrashDestination(groups, 11));

        when(groups.getParentGroups(11, true)).thenReturn(List.of(archive, trash));
        assertNull(GroupsService.groupTrashDestination(groups, 11));
        assertNull(GroupsService.groupTrashDestination(groups, trash.getGroupId()));
    }

    /** A mirrored folder deletion has no request parameter and must still stop before deleting its pages via SQL. */
    @Test
    void folderMirrorCannotPermanentlyDeleteItsPages() {
        var attributes = RequestContextHolder.getRequestAttributes();
        var request = new MockHttpServletRequest();
        request.setAttribute(AiToolService.TARGET, mock(AiToolRegistry.Entry.class));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try (var pool = mockStatic(DBPool.class); var installation = mockStatic(InitServlet.class)) {
            when(groups.isInTrash(11)).thenReturn(true);
            folders.when(() -> GroupsDB.deleteGroup(11, true, false, false)).thenCallRealMethod();
            folders.when(() -> GroupsDB.deleteGroup(11, true, false, false, false, true)).thenCallRealMethod();
            assertFalse(GroupsDB.deleteGroup(11, true, false, false));
            pool.verifyNoInteractions();
        } finally {
            RequestContextHolder.setRequestAttributes(attributes);
        }
    }

    /** The editor still skips the second selected mirror and allows a later manual deletion from Trash. */
    @Test
    void administrativeDeletionKeepsTheExistingLifecycle() {
        when(groups.getURLPath(10)).thenReturn("/System/Trash-archive");
        var editor = newRequest(false);
        assertTrue(editor.deleteWebpage(sk, true));
        assertTrue(editor.deleteWebpage(en, true));
        verify(pages, times(2)).moveToTrash(eq(false), eq(99), anyInt());
        verify(pages, never()).deleteById(any(Long.class));
        verifyNoInteractions(fileCleanup);
        assertTrue(newRequest(false).deleteWebpage(en, true));
        var order = inOrder(fileCleanup, context, pages);
        order.verify(fileCleanup).capture(eq(en), any(Identity.class));
        order.verify(context).publishEvent(any(WebjetEvent.class));
        order.verify(pages).deleteById(43L);
    }
}
