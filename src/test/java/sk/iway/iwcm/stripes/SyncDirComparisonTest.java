package sk.iway.iwcm.stripes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.ForwardResolution;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.media.MediaRepository;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.helpers.BeanDiffPrinter;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.cluster.PageImportCache;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.spirit.model.Media;

/** Covers page comparison and synchronization during XML import. */
class SyncDirComparisonTest {
    @ParameterizedTest(name = "Overwrite page with existing media, media.xml = {0}")
    @CsvSource(delimiter = '|', value = {
        "missing | | false",
        "legacy query failure | <object class='java.util.Collections' method='emptyList'/> | false",
        "explicitly empty | <object class='java.util.ArrayList'/> | true"
    })
    void clearsExistingMediaOnlyWithAnExplicitEmptyManifest(String manifest, String xmlObject, boolean clearsMedia, @TempDir Path archive)
            throws IOException {
        if (xmlObject != null) {
            Files.writeString(archive.resolve("media.xml"),
                    "<java class='java.beans.XMLDecoder'>" + xmlObject + "</java>");
        }

        var servletContext = new MockServletContext(archive.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        var context = new ActionBeanContext();
        context.setRequest(request);
        SyncDirAction action = new SyncDirAction();
        action.setContext(context);
        ReflectionTestUtils.setField(action, "importDirectory", archive);
        EditorForm page = new EditorForm();
        page.setDocId(42);
        Media first = mock(Media.class);
        Media second = mock(Media.class);

        try (var spring = new StaticApplicationContext();
             var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var mappings = mockStatic(MultigroupMappingDB.class)) {
            var repository = mock(MediaRepository.class);
            spring.getBeanFactory().registerSingleton("mediaRepository", repository);
            servletContext.setAttribute("springContext", spring);
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            mappings.when(() -> MultigroupMappingDB.getMasterDocId(42, true)).thenReturn(42);
            when(repository.findAllByMediaFkIdAndMediaFkTableNameAndDomainId(42, "documents", 1))
                    .thenReturn(List.of(first, second));

            ReflectionTestUtils.invokeMethod(action, "syncMedia", new DocDetails(), page);

            if (clearsMedia) {
                verify(repository).delete(first);
                verify(repository).delete(second);
            } else {
                verifyNoInteractions(repository);
            }
        }
    }

    @Test
    void deniesPreviewAndImportBeforeReadingFilesWithoutTheSyncPermission() {
        SyncDirAction action = spy(new SyncDirAction());
        doReturn(false).when(action).isAdminLoggedWithPerms("cmp_sync");

        ForwardResolution preview = assertInstanceOf(ForwardResolution.class, action.btnLoadData());
        ForwardResolution sync = assertInstanceOf(ForwardResolution.class, action.btnSync());

        assertEquals(SyncDirAction.RESOLUTION_NOT_LOGGED, preview.getPath());
        assertEquals(SyncDirAction.RESOLUTION_NOT_LOGGED, sync.getPath());
        verify(action, times(2)).isAdminLoggedWithPerms("cmp_sync");
        verify(action, never()).getRemoteGroups();
    }

    @ParameterizedTest(name = "Show the size limit in the import dialog, confirm import = {0}")
    @ValueSource(booleans = {false, true})
    void showsTheXmlFilenameAndSizeLimit(boolean confirmImport, @TempDir Path archive) throws IOException {
        Files.writeString(archive.resolve("groups.xml"), """
                <java class='java.beans.XMLDecoder'><object class='java.util.ArrayList'>
                <void method='add'><object class='sk.iway.iwcm.doc.GroupDetails'>
                <void property='groupName'><string>
                """ + "a".repeat(1024 * 1024) + "</string></void></object></void></object></java>");

        var servletContext = new MockServletContext(archive.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        var context = new ActionBeanContext();
        context.setRequest(request);
        context.setResponse(new MockHttpServletResponse());
        var action = spy(new SyncDirAction());
        action.setContext(context);
        ReflectionTestUtils.setField(action, "importDirectory", archive);
        action.setRemoteGroupId(42);
        doReturn(true).when(action).isAdminLoggedWithPerms("cmp_sync");

        var prop = mock(Prop.class);
        String expectedMessage = "The XML file groups.xml exceeds the limit of 1 MiB.";
        when(prop.getText("components.sync.xmlImportSizeLimitExceeded", "groups.xml", "1")).thenReturn(expectedMessage);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var messages = mockStatic(Prop.class)) {
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            constants.when(() -> Constants.getInt("xmlImportMaxSizeMB", 64)).thenReturn(1);
            messages.when(() -> Prop.getInstance(request)).thenReturn(prop);

            var resolution = assertInstanceOf(ForwardResolution.class, confirmImport ? action.btnSync() : action.btnLoadData());

            assertEquals("/components/maybeError.jsp", resolution.getPath());
            assertEquals(expectedMessage, request.getAttribute("errorText"));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void importsMissingFoldersUnderTheSelectedRootEvenWhenTheParentIsUnchecked(boolean targetParentExists) {
        GroupDetails sourceRoot = folder(225, 0, "/Test", "source.example");
        GroupDetails sourceParent = folder(227, 225, "/Test/Parent", "source.example");
        GroupDetails sourceChild = folder(228, 227, "/Test/Parent/Child", "source.example");
        GroupDetails targetRoot = folder(42, 0, "/Test", "target.example");
        GroupDetails targetParent = folder(43, 42, "/Test/Parent", "target.example");
        GroupDetails nestedDomain = folder(50, 42, "/Test/Parent", "other.example");
        List<GroupDetails> stored = new ArrayList<>(List.of(sourceRoot, sourceParent, sourceChild, targetRoot, nestedDomain));
        if (targetParentExists) stored.add(targetParent);

        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getGroup(42)).thenReturn(targetRoot);
        when(groups.getGroups(anyInt())).thenAnswer(call -> stored.stream()
                .filter(group -> group.getParentGroupId() == (int) call.getArgument(0)).toList());
        when(groups.getNewGroupDetails("Parent", 42)).thenReturn(folder(-1, 42, "/Test/Parent", "target.example"));
        when(groups.setGroup(any())).thenAnswer(call -> {
            GroupDetails group = call.getArgument(0);
            assertEquals("target.example", group.getDomainName());
            if (group.getGroupId() < 1) {
                if (group.getGroupName().equals("Parent")) {
                    assertEquals(42, group.getParentGroupId());
                    group.setGroupId(43);
                } else {
                    assertEquals(43, group.getParentGroupId());
                    group.setGroupId(44);
                }
            } else {
                assertEquals(44, group.getGroupId());
                assertEquals(43, group.getParentGroupId());
                stored.removeIf(existing -> existing.getGroupId() == group.getGroupId());
            }
            stored.add((GroupDetails) group.clone());
            return true;
        });

        SyncDirAction action = spy(new SyncDirAction());
        GroupDetails archived = folder(67, 66, "/Test/Parent/Child", "source.example");
        doReturn(List.of(sourceRoot, archived)).when(action).getRemoteGroups();
        action.setCreateMissingTemplates(false);
        try (var groupCache = mockStatic(GroupsDB.class);
             var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            groupCache.when(GroupsDB::getInstance).thenReturn(groups);
            groupCache.when(() -> GroupsDB.sanitizeGroupName(anyString(), anyBoolean())).thenCallRealMethod();
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            action.setLocalGroupId(42);

            assertSame(targetRoot, action.getLocalGroup(sourceRoot));
            assertNull(action.getLocalGroup(archived.getFullPath()));
            ReflectionTestUtils.invokeMethod(action, "createLocalGroup", archived);
            GroupDetails imported = action.getLocalGroup(archived.getFullPath());
            assertNotNull(imported);
            assertEquals(44, imported.getGroupId());
            assertSame(imported, action.getLocalGroup(archived.getGroupId()));

            archived.setFieldA("Updated");
            ReflectionTestUtils.invokeMethod(action, "createLocalGroup", archived);
            assertEquals("Updated", action.getLocalGroup(archived).getFieldA());
            assertNotEquals("Updated", sourceChild.getFieldA());
            verify(groups, times(targetParentExists ? 2 : 3)).setGroup(any());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void savesThePageAndDefaultPageReferenceInTheTargetFolder(boolean targetPageExists, @TempDir Path archive) {
        GroupDetails sourceRoot = folder(225, 0, "/Test", "source.example");
        GroupDetails sourceChild = folder(228, 225, "/Test/Child", "source.example");
        sourceChild.setDefaultDocId(271);
        GroupDetails targetRoot = folder(42, 0, "/Test", "target.example");
        targetRoot.setTempId(5);
        GroupDetails targetChild = folder(43, 42, "/Test/Child", "target.example");
        DocDetails page = new DocDetails();
        page.setGroupId(228);
        page.setDocId(271);
        page.setTitle("Child page");
        page.setData("Imported content");
        DocDetails targetPage = new DocDetails();
        targetPage.setTitle(page.getTitle());
        targetPage.setDocId(81);

        var request = new MockHttpServletRequest();
        var context = new ActionBeanContext();
        context.setRequest(request);
        SyncDirAction action = spy(new SyncDirAction());
        action.setContext(context);
        action.setCreateMissingTemplates(false);
        ReflectionTestUtils.setField(action, "importDirectory", archive);
        doReturn(List.of(sourceRoot, sourceChild)).when(action).getRemoteGroups();
        doReturn(List.of(page)).when(action).getLocalDocs(sourceChild);
        doReturn(targetPageExists ? List.of(targetPage) : List.of()).when(action).getLocalDocs(targetChild);
        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getGroup(42)).thenReturn(targetRoot);
        when(groups.getGroups(42)).thenReturn(List.of(targetChild));
        try (var groupCache = mockStatic(GroupsDB.class);
             var users = mockStatic(UsersDB.class);
             var editor = mockStatic(EditorDB.class)) {
            groupCache.when(GroupsDB::getInstance).thenReturn(groups);
            users.when(() -> UsersDB.getCurrentUser(context)).thenReturn(new Identity());
            editor.when(() -> EditorDB.saveEditorForm(any(), same(request))).thenAnswer(call -> {
                EditorForm saved = call.getArgument(0);
                assertEquals(43, saved.getGroupId());
                assertEquals(targetPageExists ? 81 : -1, saved.getDocId());
                saved.setDocId(81);
                return 91;
            });
            action.setLocalGroupId(42);
            assertEquals(targetPageExists ? targetPage : null, action.getLocalDoc(page));
            int historyId = ReflectionTestUtils.invokeMethod(action, "createLocalDoc", page);
            assertEquals(91, historyId);
            assertEquals(81, targetChild.getDefaultDocId());
            assertEquals(271, sourceChild.getDefaultDocId());
            verify(groups).setGroup(targetChild);
            verify(groups, never()).setGroup(sourceChild);
            verify(action, never()).getLocalDocs(sourceChild);
        }
    }

    @Test
    void firstImportedPageKeepsItsTitleWhenTemporarilyAssignedAsHomePage() throws Exception {
        GroupDetails target = folder(43, 42, "/Target/News", "target.example");
        DocDetails first = new DocDetails();
        first.setDocId(81);
        first.setGroupId(43);
        first.setTitle("Members only");
        DocDetails home = new DocDetails();
        home.setTitle("News");
        SyncDirAction action = new SyncDirAction();

        var groups = mock(GroupsDB.class);
        var documents = mock(DocDB.class);
        var connection = mock(Connection.class);
        when(connection.prepareStatement(anyString())).thenReturn(mock(PreparedStatement.class));
        try (var groupCache = mockStatic(GroupsDB.class);
             var docCache = mockStatic(DocDB.class);
             var pool = mockStatic(DBPool.class);
             var queries = mockConstruction(SimpleQuery.class);
             var diffs = mockConstruction(BeanDiffPrinter.class);
             var audit = mockStatic(Adminlog.class);
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            config.when(() -> Constants.getBoolean("syncGroupAndWebpageTitle")).thenReturn(true);
            groupCache.when(GroupsDB::getInstance).thenReturn(groups);
            groupCache.when(() -> GroupsDB.sanitizeGroupName(anyString(), anyBoolean())).thenCallRealMethod();
            docCache.when(DocDB::getInstance).thenReturn(documents);
            when(documents.getDoc(81)).thenReturn(first);
            when(groups.getGroup(43)).thenReturn(target);
            pool.when(DBPool::getConnection).thenReturn(connection);
            doCallRealMethod().when(groups).setGroup(target, false, false);
            when(groups.setGroup(target)).thenAnswer(call -> groups.setGroup(target, false, false));
            target.setNavbar("<a href='/news/'>News</a>");

            PageImportCache.run(() -> {
                EditorDB.setDefaultDocId(43, 81);
                assertEquals(81, target.getDefaultDocId());
                assertNull(action.findLocalDoc(home, List.of(first)), "The second page needs its own record");
                assertEquals("Members only", first.getTitle());
                assertFalse(GroupsService.canSyncTitle(81, 43));
            });
            assertTrue(GroupsService.canSyncTitle(target));
            assertTrue(GroupsService.canSyncTitle(81, 43));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void mapsSiblingHomePagesAfterBothSavesOrOnlyTheMissingPage(boolean retryMissingPage) {
        GroupDetails sourceRoot = folder(67, 0, "/Source", "source.example");
        GroupDetails sourceSibling = folder(226, 67, "/Source/Members", "source.example");
        GroupDetails sourceOwner = folder(228, 67, "/Source/News", "source.example");
        sourceSibling.setDefaultDocIdNoNavbar(272);
        sourceOwner.setDefaultDocIdNoNavbar(274);
        DocDetails members = new DocDetails();
        members.setDocId(272);
        members.setGroupId(228);
        DocDetails news = new DocDetails();
        news.setDocId(274);
        news.setGroupId(228);

        GroupDetails targetRoot = folder(42, 0, "/Target", "target.example");
        GroupDetails sibling = folder(43, 42, "/Target/Members", "target.example");
        GroupDetails owner = folder(44, 42, "/Target/News", "target.example");
        Map<Integer, Integer> savedDefaults = new HashMap<>();
        if (retryMissingPage) {
            // Both folders pointed at the one surviving page after the faulty import.
            sibling.setDefaultDocIdNoNavbar(82);
            owner.setDefaultDocIdNoNavbar(82);
            savedDefaults.put(owner.getGroupId(), 82);
            savedDefaults.put(sibling.getGroupId(), 82);
        }

        var action = spy(new SyncDirAction());
        doReturn(List.of(sourceRoot, sourceSibling, sourceOwner)).when(action).getRemoteGroups();
        var groups = mock(GroupsDB.class);
        when(groups.getGroup(42)).thenReturn(targetRoot);
        when(groups.getGroup(44)).thenReturn(owner);
        when(groups.getGroups(42)).thenReturn(List.of(sibling, owner));
        when(groups.setGroup(any())).thenAnswer(call -> {
            GroupDetails saved = call.getArgument(0);
            savedDefaults.put(saved.getGroupId(), saved.getDefaultDocId());
            return true;
        });
        var docs = mock(DocDB.class);
        when(docs.getBasicDocDetails(81, false)).thenReturn(members);
        when(docs.getBasicDocDetails(82, false)).thenReturn(news);
        try (var groupCache = mockStatic(GroupsDB.class); var docCache = mockStatic(DocDB.class, RETURNS_DEEP_STUBS)) {
            groupCache.when(GroupsDB::getInstance).thenReturn(groups);
            docCache.when(DocDB::getInstance).thenReturn(docs);
            action.setLocalGroupId(42);
            assertSame(owner, action.getLocalGroup(members.getGroupId()));
            assertSame(owner, action.getLocalGroup(news.getGroupId()));

            EditorDB.setDefaultDocId(owner.getGroupId(), 81);
            ReflectionTestUtils.invokeMethod(action, "fixDefaultDocId", members, 81);
            if (!retryMissingPage) {
                EditorDB.setDefaultDocId(owner.getGroupId(), 82);
                ReflectionTestUtils.invokeMethod(action, "fixDefaultDocId", news, 82);
            }
            assertEquals(Map.of(sibling.getGroupId(), 81, owner.getGroupId(), 82), savedDefaults);
        }
    }

    private static GroupDetails folder(int id, int parentId, String path, String domain) {
        GroupDetails group = new GroupDetails();
        group.setGroupId(id);
        group.setParentGroupId(parentId);
        group.setGroupName(path.substring(path.lastIndexOf('/') + 1));
        group.setFullPath(path);
        group.setDomainName(domain);
        return group;
    }

    @Test
    void readsTheNewlyStoredPageOnTheNextComparison() throws Exception {
        GroupDetails target = new GroupDetails();
        target.setGroupId(42);
        SyncDirAction action = new SyncDirAction();
        Connection connection = mock(Connection.class);
        PreparedStatement query = mock(PreparedStatement.class);
        ResultSet before = mock(ResultSet.class);
        ResultSet after = mock(ResultSet.class);
        when(connection.prepareStatement(contains("WHERE group_id = ?"))).thenReturn(query);
        when(query.executeQuery()).thenReturn(before, after);
        when(after.next()).thenReturn(true, false);
        when(after.getInt("doc_id")).thenReturn(73);
        when(after.getString("title")).thenReturn("Second");
        when(after.getString("virtual_path")).thenReturn("import/second.html");
        when(after.getTimestamp("date_created")).thenReturn(new Timestamp(123456L));
        when(after.getString("field_a")).thenReturn("A");
        when(after.getString("field_b")).thenReturn("B");
        when(after.getString("field_c")).thenReturn("C");

        try (var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getConnection).thenReturn(connection);
            assertTrue(action.getLocalDocs(target).isEmpty());
            List<DocDetails> stored = action.getLocalDocs(target);
            verify(query, times(2)).setInt(1, target.getGroupId());
            assertEquals(1, stored.size());
            DocDetails page = stored.get(0);
            assertEquals(73, page.getDocId());
            assertEquals(123456L, page.getDateCreated());

            DocDetails remote = new DocDetails();
            remote.setTitle("Second");
            assertSame(page, action.findLocalDoc(remote, stored));
            remote.setTitle("First");
            assertNull(action.findLocalDoc(remote, stored));
            remote.setVirtualPath("/import/second.html");
            assertSame(page, action.findLocalDoc(remote, stored));
            MockHttpServletRequest request = new MockHttpServletRequest();
            ActionBeanContext context = new ActionBeanContext();
            context.setRequest(request);
            for (String mode : List.of("url", "fieldA", "fieldB", "fieldC", "none")) {
                request.setParameter("compareBy", mode);
                action.setContext(context);
                DocDetails candidate = new DocDetails();
                switch (mode) {
                    case "url" -> candidate.setVirtualPath("/import/second.html");
                    case "fieldA" -> candidate.setFieldA("A");
                    case "fieldB" -> candidate.setFieldB("B");
                    case "fieldC" -> candidate.setFieldC("C");
                    case "none" -> candidate = page;
                }
                assertEquals("none".equals(mode) ? null : page, action.findLocalDoc(candidate, stored), mode);
                assertNull(action.findLocalDoc(new DocDetails(), stored), mode);
            }
        }
    }
}
