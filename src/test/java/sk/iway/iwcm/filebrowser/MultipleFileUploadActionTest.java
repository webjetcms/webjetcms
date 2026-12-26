package sk.iway.iwcm.filebrowser;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.withSettings;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.apache.commons.fileupload.FileUploadException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.common.UploadFileTools;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.stat.SessionHolder;
import sk.iway.iwcm.system.metadata.MetadataCleaner;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.upload.DiskMultiPartRequestHandler;

class MultipleFileUploadActionTest extends BaseWebjetTest {

    private final Identity user = spy(new Identity());
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/multiplefileupload.do");

    @BeforeEach
    void setUp() {
        user.setAdmin(true);
        doReturn(true).when(user).isDisabledItem("menuFbrowser");
        doReturn(true).when(user).isEnabledItem("editor_unlimited_upload");
        request.getSession().setAttribute(Constants.USER_KEY, user);
    }

    @ParameterizedTest
    @ValueSource(strings = { "page.jsp", "page.jspx", "page.JspX" })
    void rejectsServerPagesEvenWithUnlimitedUpload(String name) {
        assertFalse(UploadFileTools.isFileAllowed("file", name, 1, user, request));
        assertEquals("fileType", request.getAttribute("permissionDenied"));
    }

    @Test
    void requiresLoggedInUserWithoutLookingUpSessionParameter() throws Exception {
        request.getSession().removeAttribute(Constants.USER_KEY);
        request.setParameter("sessionId", "unused");
        try (var sessions = mockStatic(SessionHolder.class)) {
            assertRejected("/files", "document.pdf", "Security Error");
            sessions.verifyNoInteractions();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void allowsAuthorizedUsersWithAnExistingSession(boolean admin) throws Exception {
        if (admin == false) {
            user.setAdmin(false);
            request.setAttribute("allowUpload", "true");
        }
        try (var gallery = mockStatic(GalleryDB.class);
                var storage = mockStatic(IwcmFsDB.class);
                var audit = mockStatic(Adminlog.class);
                var indexer = mockStatic(FileIndexer.class);
                var indexing = mockStatic(FileIndexerTools.class)) {
            indexer.when(FileIndexer::isFileIndexerConfigured).thenReturn(true);
            assertEquals("OK", upload("/files", "document.pdf"));
            storage.verify(() -> IwcmFsDB.writeFiletoDest(any(InputStream.class), any(File.class), eq(4)));
            indexing.verify(() -> FileIndexerTools.indexFile(eq("/files/document.pdf"), anyList(),
                argThat(req -> UsersDB.getCurrentUser(req) == user)));
            assertSame(user, request.getSession().getAttribute(Constants.USER_KEY));
        }
    }

    @Test
    void rejectsNonAdminWithoutUploadPermission() throws Exception {
        user.setAdmin(false);
        assertRejected("/files", "document.pdf", "Security Error");
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void deletesTemporaryFileWhenUploadIsRejectedBeforeFileLoop(boolean loggedIn) throws Exception {
        if (loggedIn == false) request.getSession().removeAttribute(Constants.USER_KEY);

        // Keep the real multipart data reachable so garbage collection cannot hide a missing cleanup.
        try (var handlers = mockConstruction(DiskMultiPartRequestHandler.class,
                withSettings().defaultAnswer(CALLS_REAL_METHODS))) {
            String result = upload("/components", "document.pdf", "x".repeat(16 * 1024));
            var handler = handlers.constructed().get(0);
            try {
                assertEquals("Security Error", result);
                File temporaryFile = new File(handler.getFileElements().get("file").getFilePath());
                assertFalse(temporaryFile.exists(), "The rejected upload left a multipart file on disk");
            } finally {
                handler.rollback();
            }
        }
    }

    @Test
    void rollbackIsSafeAfterMultipartParsingFails() {
        var handler = new DiskMultiPartRequestHandler();
        request.setContentType("multipart/form-data");

        assertThrows(FileUploadException.class, () -> handler.handleRequest(request));
        assertDoesNotThrow(handler::rollback);
    }

    @Test
    void rejectsJspxWithDefaultEditorFileTypes() {
        doReturn(false).when(user).isEnabledItem("editor_unlimited_upload");
        doReturn(true).when(user).isDisabledItem("editorMiniEdit");
        assertFalse(UploadFileTools.isFileAllowed("file", "page.jspx", 1, user, request));
        assertEquals("fileType", request.getAttribute("permissionDenied"));
    }

    @Test
    void deletesMetadataCopyWhenGalleryRejectsFileType() throws Exception {
        doReturn(false).when(user).isEnabledItem("editor_unlimited_upload");
        doReturn(false).when(user).isDisabledItem("editorMiniEdit");
        String originalCommand = Constants.getString("metadataRemoverCommand");
        var copy = ArgumentCaptor.forClass(IwcmFile.class);
        try (var cleaner = mockStatic(MetadataCleaner.class)) {
            Constants.setString("metadataRemoverCommand", "test");
            cleaner.when(() -> MetadataCleaner.removeMetadata(copy.capture())).thenReturn(true);

            assertEquals("Invalid filetype", upload("/images/gallery", "sample.txt"));
            assertFalse(copy.getValue().exists(), "The rejected upload left a temporary copy");
        } finally {
            Constants.setString("metadataRemoverCommand", originalCommand);
            for (IwcmFile file : copy.getAllValues()) {
                Files.deleteIfExists(new File(file.getPath()).toPath());
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
        "/components, document.pdf, Security Error",
        "/files, page.JspX, Invalid filetype",
        "/images, subfolder/photo.jpg, Invalid filetype"
    })
    void checksDestinationAndFileBeforeWriting(String dir, String fileName, String error) throws Exception {
        assertRejected(dir, fileName, error);
    }

    private void assertRejected(String dir, String fileName, String error) throws Exception {
        try (var gallery = mockStatic(GalleryDB.class);
                var storage = mockStatic(IwcmFsDB.class)) {
            assertEquals(error, upload(dir, fileName));
            storage.verifyNoInteractions();
        }
    }

    private String upload(String dir, String fileName) throws Exception {
        return upload(dir, fileName, "test");
    }

    private String upload(String dir, String fileName, String content) throws Exception {
        request.setParameter("dir", dir);
        request.setContentType("multipart/form-data; boundary=example");
        String body = "--example\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName
            + "\"\r\n\r\n" + content + "\r\n--example--\r\n";
        request.setContent(body.getBytes(StandardCharsets.US_ASCII));
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (var context = SetCharacterEncodingFilter.openIsolatedDataContext(null)) {
            new MultipleFileUploadAction().execute(request, response);
            return response.getContentAsString().trim();
        }
    }
}
