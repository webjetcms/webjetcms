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
import java.util.List;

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
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.components.media.MediaRepository;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.i18n.Prop;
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

    @Test
    void usesTheSelectedDomainForThePreviewAndTheImport() {
        GroupDetails root = new GroupDetails();
        root.setDomainName("target.example");
        GroupDetails remote = new GroupDetails();
        GroupDetails target = new GroupDetails();
        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getGroup(42)).thenReturn(root);
        when(groups.getGroupByPathAndDomain("/import", "target.example")).thenReturn(target);
        SyncDirAction action = spy(new SyncDirAction());
        doReturn("/import").when(action).getLocalPath(remote);
        try (var groupCache = mockStatic(GroupsDB.class)) {
            groupCache.when(GroupsDB::getInstance).thenReturn(groups);
            action.setLocalGroupId(42);
            assertSame(target, action.getLocalGroup("/import"));
            assertSame(target, action.getLocalGroup(remote));
        }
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
