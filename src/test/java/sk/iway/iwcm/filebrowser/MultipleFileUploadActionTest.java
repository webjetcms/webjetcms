package sk.iway.iwcm.filebrowser;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.fileupload2.core.DiskFileItem;
import org.apache.commons.fileupload2.core.FileUploadException;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.common.ImageTools;
import sk.iway.iwcm.common.UploadFileTools;
import sk.iway.iwcm.editor.UploadFileAction;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.stat.SessionHolder;
import sk.iway.iwcm.system.metadata.MetadataCleaner;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.upload.DiskMultiPartRequestHandler;
import sk.iway.upload.UploadedFile;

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

    @Nested
    class MetadataCleaning {
        private final String originalCommand = Constants.getString("metadataRemoverCommand");
        private final String originalExtensions = Constants.getString("metadataRemoverExtensions");
        private final long originalMinimum = Constants.getLong("metadataRemoveMinFileSize");
        private final ArgumentCaptor<IwcmFile> copies = ArgumentCaptor.forClass(IwcmFile.class);

        @BeforeEach
        void configureCleaner() {
            Constants.setString("metadataRemoverCommand", "");
            Constants.setString("metadataRemoverExtensions", "jpg, png");
            Constants.setLong("metadataRemoveMinFileSize", 0);
        }

        @AfterEach
        void restoreCleaner() throws IOException {
            Constants.setString("metadataRemoverCommand", originalCommand);
            Constants.setString("metadataRemoverExtensions", originalExtensions);
            Constants.setLong("metadataRemoveMinFileSize", originalMinimum);
            for (IwcmFile file : copies.getAllValues()) {
                Files.deleteIfExists(Path.of(file.getPath()));
            }
        }

        @Test
        void deletesMetadataCopyWhenGalleryRejectsFileType() throws Exception {
            doReturn(false).when(user).isEnabledItem("editor_unlimited_upload");
            doReturn(false).when(user).isDisabledItem("editorMiniEdit");
            try (var cleaner = mockStatic(MetadataCleaner.class, CALLS_REAL_METHODS);
                    var validation = mockStatic(UploadFileAction.class, CALLS_REAL_METHODS)) {
                cleaner.when(() -> MetadataCleaner.removeMetadata(copies.capture())).thenReturn(true);
                Constants.setString("metadataRemoverCommand", "test");
                Constants.setString("metadataRemoverExtensions", "txt");

                assertEquals("Invalid filetype", upload("/images/gallery", "sample.txt"));
                var upload = ArgumentCaptor.forClass(UploadedFile.class);
                validation.verify(() -> UploadFileAction.isFileAllowed(upload.capture(), eq(user), eq("image"), any()));
                assertFalse(Files.exists(Path.of(upload.getValue().getFilePath())), "The rejected upload left a cleaned copy");
            }
        }

        @ParameterizedTest
        @ValueSource(strings = { "failure", "missing", "empty" })
        void rejectsUnusableCleanerOutputBeforeSaving(String mode) throws Exception {
            request.setParameter("returnJson", "true");
            try (var cleaner = mockStatic(MetadataCleaner.class, CALLS_REAL_METHODS);
                    var gallery = mockStatic(GalleryDB.class);
                    var storage = mockStatic(IwcmFsDB.class);
                    var audit = mockStatic(Adminlog.class);
                    var indexer = mockStatic(FileIndexer.class)) {
                cleaner.when(() -> MetadataCleaner.removeMetadata(copies.capture())).thenAnswer(call -> {
                    Path path = Path.of(copies.getValue().getPath());
                    Files.copy(path, path.resolveSibling(path.getFileName() + "_original"));
                    if ("failure".equals(mode)) return false;
                    if ("missing".equals(mode)) Files.delete(path);
                    else Files.write(path, new byte[0]);
                    return true;
                });
                Constants.setString("metadataRemoverCommand", "test");

                JSONObject result = new JSONObject(upload("/files", "photo.JPG"));
                assertFalse(result.getBoolean("result"));
                assertEquals("Upload error", result.getString("message"));
                assertFalse(Files.exists(Path.of(copies.getValue().getPath()).getParent()), "A cleaner backup was left on disk");
                storage.verify(() -> IwcmFsDB.writeFiletoDest(any(InputStream.class), any(File.class), anyInt()), never());
                audit.verifyNoInteractions();
                indexer.verifyNoInteractions();
            }
        }

        @Test
        void continuesBatchAndWritesOnlyCleanedContent() throws Exception {
            List<String> saved = new ArrayList<>();
            try (var cleaner = mockStatic(MetadataCleaner.class, CALLS_REAL_METHODS);
                    var gallery = mockStatic(GalleryDB.class);
                    var storage = mockStatic(IwcmFsDB.class);
                    var audit = mockStatic(Adminlog.class);
                    var indexer = mockStatic(FileIndexer.class)) {
                cleaner.when(() -> MetadataCleaner.removeMetadata(copies.capture())).thenReturn(false).thenAnswer(call -> {
                    Files.writeString(Path.of(copies.getValue().getPath()), "cleaned");
                    return true;
                });
                Constants.setString("metadataRemoverCommand", "test");
                storage.when(() -> IwcmFsDB.writeFiletoDest(any(InputStream.class), any(File.class), anyInt()))
                    .thenAnswer(call -> {
                        try (InputStream input = call.getArgument(0)) {
                            saved.add(new String(input.readAllBytes(), StandardCharsets.US_ASCII));
                        }
                        return null;
                    });

                String result = uploadFiles("/files", "original", "first.jpg", "second.png");
                assertEquals(List.of("Upload error", "OK"), result.lines().toList());
                assertEquals(List.of("cleaned"), saved);
                assertEquals(2, copies.getAllValues().size());
                for (IwcmFile file : copies.getAllValues()) assertFalse(file.exists());
            }
        }

        @ParameterizedTest
        @ValueSource(booleans = { true, false })
        void neverFallsBackToOriginalAfterCleaning(boolean missing, @TempDir Path dir) throws Exception {
            DiskFileItem original = mock(DiskFileItem.class);
            UploadedFile file = new UploadedFile(original);
            byte[] cleaned = "cleaned".getBytes(StandardCharsets.US_ASCII);
            Path copy = Files.write(dir.resolve("cleaned.jpg"), cleaned);
            file.setLocalFile(new IwcmFile(copy));

            if (missing) {
                Files.delete(copy);
                assertThrows(IOException.class, file::getInputStream);
                assertThrows(IOException.class, file::getFileData);
                assertEquals(0, file.getFileSize());
            } else {
                assertArrayEquals(cleaned, file.getFileData());
                assertEquals(cleaned.length, file.getFileSize());
                try (InputStream input = file.getInputStream()) {
                    assertArrayEquals(cleaned, input.readAllBytes());
                }
            }
            verifyNoInteractions(original);
        }

        @ParameterizedTest
        @ValueSource(booleans = { true, false })
        void propagatesCopyFailureWithoutUsingOriginal(boolean interrupted) throws Exception {
            Constants.setString("metadataRemoverCommand", "test");
            UploadedFile file = mock(UploadedFile.class);
            when(file.getFileName()).thenReturn("photo.jpg");
            when(file.getFileSize()).thenReturn(100);
            if (interrupted) when(file.getInputStream()).thenThrow(new IOException("Interrupted upload"));
            else when(file.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[50]));

            try (var cleaner = mockStatic(MetadataCleaner.class, CALLS_REAL_METHODS)) {
                assertThrows(UncheckedIOException.class, () -> MultipleFileUploadAction.cleanMetadata(file));
                cleaner.verify(() -> MetadataCleaner.removeMetadata(any(IwcmFile.class)), never());
            }
            verify(file, never()).setLocalFile(any(IwcmFile.class));
        }

        @Test
        void missingCommandOnlyRejectsMatchingFilesAtOrAboveMinimum(@TempDir Path dir) throws Exception {
            Constants.setString("metadataRemoverCommand", dir.resolve("missing-cleaner").toString());
            Constants.setLong("metadataRemoveMinFileSize", 4);
            IwcmFile pdf = new IwcmFile(Files.writeString(dir.resolve("document.pdf"), "test"));
            IwcmFile image = new IwcmFile(Files.writeString(dir.resolve("photo.PNG"), "test"));

            assertTrue(MetadataCleaner.removeMetadata(pdf));
            assertFalse(MetadataCleaner.removeMetadata(image));
            Constants.setLong("metadataRemoveMinFileSize", 5);
            assertTrue(MetadataCleaner.removeMetadata(image));
        }

        @ParameterizedTest
        @ValueSource(strings = { "jpg", "jpeg" })
        void reportsGalleryCleaningFailure(String extension, @TempDir Path dir) throws Exception {
            Constants.setString("metadataRemoverCommand", dir.resolve("missing-cleaner").toString());
            Constants.setString("metadataRemoverExtensions", extension);
            request.setParameter("type", "gallery");
            try (var gallery = mockStatic(GalleryDB.class);
                    var storage = mockStatic(IwcmFsDB.class);
                    var audit = mockStatic(Adminlog.class)) {
                gallery.when(() -> GalleryDB.getDimension("/images/gallery"))
                    .thenThrow(new AssertionError("Gallery processing started after cleaning failed"));
                assertEquals("Upload error", upload("/images/gallery", "photo.jpeg"));
                storage.verify(() -> IwcmFsDB.writeFiletoDest(any(InputStream.class), any(File.class), anyInt()), never());
            }
        }

        @ParameterizedTest
        @ValueSource(booleans = { true, false })
        void reportsEachGalleryResultWhenOneCleanedCopyDisappears(boolean completeWrite, @TempDir Path dir) throws Exception {
            request.setParameter("type", "gallery");
            request.setParameter("returnJson", "true");
            try (var cleaner = mockStatic(MetadataCleaner.class, CALLS_REAL_METHODS);
                    var validation = mockStatic(UploadFileAction.class);
                    var gallery = mockStatic(GalleryDB.class);
                    var images = mockStatic(ImageTools.class);
                    var props = mockStatic(Prop.class);
                    var paths = mockStatic(Tools.class, CALLS_REAL_METHODS);
                    var storage = mockStatic(IwcmFsDB.class);
                    var audit = mockStatic(Adminlog.class)) {
                cleaner.when(() -> MetadataCleaner.removeMetadata(copies.capture())).thenAnswer(call -> {
                    Files.writeString(Path.of(copies.getValue().getPath()), "cleaned");
                    return true;
                });
                Constants.setString("metadataRemoverCommand", "test");
                validation.when(() -> UploadFileAction.isFileAllowed(any(UploadedFile.class), eq(user), eq("image"), any()))
                    .thenAnswer(call -> {
                        UploadedFile file = call.getArgument(0);
                        Files.delete(Path.of(file.getFilePath()));
                        return true;
                    }).thenReturn(true);
                paths.when(() -> Tools.getRealPath("/images/gallery/photo.jpg")).thenReturn(dir.resolve("photo.jpg").toString());
                paths.when(() -> Tools.getRealPath("/images/gallery/o_photo.jpg")).thenReturn(dir.resolve("o_photo.jpg").toString());
                storage.when(() -> IwcmFsDB.writeFiletoDest(any(InputStream.class), any(File.class), anyInt()))
                    .thenAnswer(call -> {
                        try (InputStream input = call.getArgument(0)) {
                            Path destination = call.getArgument(1, File.class).toPath();
                            assertEquals(dir.resolve("photo.jpg"), destination);
                            if (completeWrite) Files.copy(input, destination);
                            else Files.write(destination, input.readNBytes(1));
                        }
                        return null;
                    });

                String result = uploadFiles("/images/gallery", "original", "Photo.JpEg", "Photo.JpEg");
                List<JSONObject> responses = result.lines().map(JSONObject::new).toList();
                assertEquals(2, responses.size());
                assertFalse(responses.get(0).getBoolean("result"));
                assertEquals("Upload error", responses.get(0).getString("message"));
                assertEquals(completeWrite, responses.get(1).getBoolean("result"));
                if (completeWrite) {
                    assertEquals("cleaned", Files.readString(dir.resolve("photo.jpg")));
                    assertEquals("photo.jpg", responses.get(1).getString("fileName"));
                } else {
                    assertEquals("Upload error", responses.get(1).getString("message"));
                    audit.verifyNoInteractions();
                }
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
        return uploadFiles(dir, content, fileName);
    }

    private String uploadFiles(String dir, String content, String... fileNames) throws Exception {
        request.setParameter("dir", dir);
        request.setContentType("multipart/form-data; boundary=example");
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < fileNames.length; i++) {
            String field = i == 0 ? "file" : "file" + i;
            body.append("--example\r\nContent-Disposition: form-data; name=\"").append(field)
                .append("\"; filename=\"").append(fileNames[i]).append("\"\r\n\r\n")
                .append(content).append("\r\n");
        }
        request.setContent(body.append("--example--\r\n").toString().getBytes(StandardCharsets.US_ASCII));
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (var context = SetCharacterEncodingFilter.openIsolatedDataContext(null)) {
            new MultipleFileUploadAction().execute(request, response);
            return response.getContentAsString().trim();
        }
    }
}
