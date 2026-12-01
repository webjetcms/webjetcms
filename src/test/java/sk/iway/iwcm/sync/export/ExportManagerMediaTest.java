package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import jakarta.servlet.jsp.JspWriter;

import org.eclipse.persistence.jpa.JpaEntityManager;
import org.eclipse.persistence.queries.ReadAllQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.jpa.JpaTools;

class ExportManagerMediaTest {
    @Test
    void failsBeforeWritingArchiveWhenPageMediaQueryFails(@TempDir Path webRoot) throws IOException {
        var servletContext = new MockServletContext(webRoot.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        var session = request.getSession();
        session.setAttribute(Constants.USER_KEY, new Identity());
        var entityManager = mock(JpaEntityManager.class);
        var query = mock(Query.class);
        var databaseFailure = new PersistenceException("Media query failed");
        when(entityManager.createQuery(any(ReadAllQuery.class))).thenReturn(query);
        when(query.getResultList()).thenThrow(databaseFailure);

        var writer = mock(JspWriter.class);
        var prop = mock(Prop.class);
        var errorMessage = "The archive could not be created because the page media could not be read.";
        when(prop.getText("components.sync.errorReadingMediaForExport")).thenReturn(errorMessage);

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class);
             var mappings = mockStatic(MultigroupMappingDB.class);
             var jpa = mockStatic(JpaTools.class);
             var messages = mockStatic(Prop.class)) {
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            constants.when(Constants::getInstallName).thenReturn("test");
            mappings.when(() -> MultigroupMappingDB.getMasterDocId(-1)).thenReturn(-1);
            jpa.when(JpaTools::getEclipseLinkEntityManager).thenReturn(entityManager);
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
