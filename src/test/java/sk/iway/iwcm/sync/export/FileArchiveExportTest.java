package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.file_archiv.FileArchivatorBean;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.io.s3.S3Storage;
import sk.iway.iwcm.sync.ExportXmlReader;

class FileArchiveExportTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void downloadsDocumentsWithImportableMetadata(boolean useS3, @TempDir Path temp) throws Exception {
        String path = "/files/archiv/manuals/";
        String key = "defaulthost/files/archiv/manuals/guide.pdf";
        String name = "file_archiv_export_site.zip";
        FileArchivatorBean document = new FileArchivatorBean();
        document.setId(42L);
        document.setFilePath(path);
        document.setFileName("guide.pdf");
        byte[] content = {0, 3, 5, -1};
        if (!useS3) {
            Files.write(Files.createDirectories(temp.resolve("files/archiv/manuals")).resolve("guide.pdf"), content);
        }
        S3Storage storage = mock(S3Storage.class);
        when(storage.metadata(key)).thenReturn(new S3Storage.Metadata(key, false, content.length, 0, ""));
        when(storage.open(key)).thenReturn(new ByteArrayInputStream(content));
        Identity admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.isEnabledItem("menuFileArchivExportFiles")).thenReturn(true);
        Path exports = temp.resolve("private");
        var web = new MockServletContext() {
            @Override
            public String getRealPath(String path) {
                return temp.resolve(path.substring(1)).toString();
            }
        };
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var s3 = mockStatic(S3Storage.class)) {
            constants.when(Constants::getServletContext).thenReturn(web);
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(exports.toString());
            constants.when(() -> Constants.getBoolean("s3Enabled")).thenReturn(useS3);
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(false);
            s3.when(S3Storage::getInstance).thenReturn(storage);

            String id = FileArchiveExport.create(admin, name, List.of(document, document));
            var request = new MockHttpServletRequest();
            request.getSession().setAttribute(Constants.USER_KEY, admin);
            request.setParameter("fileArchiveId", id);
            var response = new MockHttpServletResponse();
            new ExportSyncServlet().doGet(request, response);
            assertEquals(200, response.getStatus());
            assertEquals("application/zip", response.getContentType());
            assertEquals("private, no-store", response.getHeader("Cache-Control"));
            try (var zip = new ZipInputStream(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                assertEquals("file_archiv_export_objects.xml", zip.getNextEntry().getName());
                var records = ExportXmlReader.readList(new ByteArrayInputStream(zip.readAllBytes()), FileArchivatorBean.class);
                assertEquals(2, records.size());
                assertEquals(42L, records.get(0).getId());
                assertEquals("manuals/guide.pdf", records.get(0).getVirtualPath());
                assertEquals("manuals/guide.pdf", zip.getNextEntry().getName());
                assertArrayEquals(content, zip.readAllBytes());
                assertNull(zip.getNextEntry());
            }
            assertEquals(path, document.getFilePath());
            if (useS3) {
                when(storage.open(key)).thenThrow(new IOException("S3 read failed"));
                assertThrows(java.io.UncheckedIOException.class, () -> FileArchiveExport.create(admin, name, List.of(document)));
                try (var remaining = Files.list(exports)) {
                    assertEquals(List.of(exports.resolve(id)), remaining.toList());
                }
            }
            assertEquals(name, FileArchiveExport.delete(admin, id));
            assertFalse(Files.exists(exports.resolve(id)));
        }
    }

    @Test
    void checksPermissionAndDomainForBothDownloadAndDeletion(@TempDir Path temp) throws Exception {
        Identity admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.isEnabledItem("menuFileArchivExportFiles")).thenReturn(true);
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, admin);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var domains = mockStatic(CloudToolsForCore.class);
             var groups = mockStatic(GroupsDB.class)) {
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(temp.toString());
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            domains.when(CloudToolsForCore::getDomainName).thenReturn("first.example");
            groups.when(() -> GroupsDB.getDomainId("first.example")).thenReturn(1);
            groups.when(() -> GroupsDB.getDomainId("second.example")).thenReturn(2);
            String id = FileArchiveExport.create(admin, "file_archiv_export_test.zip", List.of());
            request.setParameter("fileArchiveId", id);

            domains.when(CloudToolsForCore::getDomainName).thenReturn("second.example");
            var foreign = new MockHttpServletResponse();
            new ExportSyncServlet().doGet(request, foreign);
            assertEquals(404, foreign.getStatus());
            assertNull(FileArchiveExport.delete(admin, id));

            domains.when(CloudToolsForCore::getDomainName).thenReturn("first.example");
            when(admin.isEnabledItem("menuFileArchivExportFiles")).thenReturn(false);
            var forbidden = new MockHttpServletResponse();
            new ExportSyncServlet().doGet(request, forbidden);
            assertEquals(403, forbidden.getStatus());
            assertThrows(AccessDeniedException.class, () -> FileArchiveExport.delete(admin, id));
            when(admin.isEnabledItem("menuFileArchivExportFiles")).thenReturn(true);
            assertEquals("file_archiv_export_test.zip", FileArchiveExport.delete(admin, id));
        }
    }
}
