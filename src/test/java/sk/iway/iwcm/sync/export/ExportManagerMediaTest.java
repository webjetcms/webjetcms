package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.TypedQuery;
import jakarta.servlet.jsp.JspWriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.spirit.model.Media;

class ExportManagerMediaTest {
    @Test
    void stopsBeforeExportingWhenTheFoldersDomainIsUnknown(@TempDir Path webRoot) {
        var servletContext = new MockServletContext(webRoot.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        request.getSession().setAttribute(Constants.USER_KEY, new Identity());
        var cache = mock(GroupsDB.class);
        when(cache.getDomain(42)).thenReturn("unmapped.example");

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class)) {
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            groups.when(() -> GroupsDB.getDomainId("unmapped.example")).thenReturn(-1);
            var exporter = ExportManager.create(request, request.getSession());

            assertThrows(IllegalStateException.class, () -> exporter.exportGroup(42));
            assertNull(request.getAttribute("zipfile"));
            verify(cache, never()).getGroupsTree(42, true, true);
        }
    }

    @Test
    void failsBeforeWritingArchiveWhenPageMediaQueryFails(@TempDir Path webRoot) throws Exception {
        var servletContext = new MockServletContext(webRoot.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        var session = request.getSession();
        session.setAttribute(Constants.USER_KEY, new Identity());
        var entityManager = mock(EntityManager.class);
        @SuppressWarnings("unchecked")
        TypedQuery<Media> query = mock(TypedQuery.class, RETURNS_SELF);
        var databaseFailure = new PersistenceException("Media query failed");
        when(entityManager.createQuery(anyString(), eq(Media.class))).thenReturn(query);
        when(query.getResultList()).thenThrow(databaseFailure);
        GroupDetails folder = new GroupDetails();
        folder.setGroupId(42);
        var groupCache = mock(GroupsDB.class);
        when(groupCache.getGroupsTree(42, true, true)).thenReturn(List.of(folder));
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var rows = mock(ResultSet.class);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true, false);
        when(rows.getInt("doc_id")).thenReturn(123);

        var writer = mock(JspWriter.class);
        var prop = mock(Prop.class);
        var errorMessage = "The archive could not be created because the page media could not be read.";
        when(prop.getText("components.sync.errorReadingMediaForExport")).thenReturn(errorMessage);

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class);
             var pool = mockStatic(DBPool.class);
             var jpa = mockStatic(JpaTools.class);
             var messages = mockStatic(Prop.class)) {
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            constants.when(Constants::getInstallName).thenReturn("test");
            groups.when(GroupsDB::getInstance).thenReturn(groupCache);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(connection);
            jpa.when(JpaTools::getEntityManager).thenReturn(entityManager);
            messages.when(() -> Prop.getInstance(request)).thenReturn(prop);
            var exporter = ExportManager.create(request, session);
            exporter.setOut(writer);

            IOException failure = assertThrows(IOException.class, () -> exporter.exportGroup(42));

            assertSame(databaseFailure, failure.getCause());
            assertNull(request.getAttribute("zipfile"));
            verify(writer).println(contains(errorMessage));
            verify(entityManager).close();
            try (var files = Files.walk(webRoot)) {
                assertFalse(files.anyMatch(Files::isRegularFile));
            }
        }
    }
}
