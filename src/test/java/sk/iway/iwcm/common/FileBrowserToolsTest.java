package sk.iway.iwcm.common;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.metadata.MetadataCleaner;
import sk.iway.iwcm.test.BaseWebjetTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

public class FileBrowserToolsTest extends BaseWebjetTest {

    /** A directory at the destination rejects both direct writes and publication after cleaning. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void reportsLocalUploadWriteFailure(boolean clean, @TempDir Path root) throws IOException {
        Path target = Files.createDirectory(root.resolve("photo.jpg"));
        String oldCommand = Constants.getString("metadataRemoverCommand");
        String oldMinimum = Constants.getString("metadataRemoveMinFileSize");
        try (var cleaner = mockStatic(MetadataCleaner.class)) {
            Constants.setString("metadataRemoverCommand", clean ? "cleaner" : "");
            Constants.setInt("metadataRemoveMinFileSize", 0);
            cleaner.when(() -> MetadataCleaner.matchesExtension("photo.jpg")).thenReturn(true);
            cleaner.when(() -> MetadataCleaner.removeMetadata(any(IwcmFile.class))).thenReturn(true);
            var result = FileBrowserTools.saveUploadWithResult(new ByteArrayInputStream(new byte[]{1}), new IwcmFile(target.toFile()), 1, "photo.jpg");
            assertEquals(FileBrowserTools.UploadResult.WRITE_FAILED, result);
            if (clean) cleaner.verify(() -> MetadataCleaner.removeMetadata(any(IwcmFile.class)));
        } finally {
            Constants.setString("metadataRemoverCommand", oldCommand);
            Constants.setString("metadataRemoveMinFileSize", oldMinimum);
        }
    }

    @Test
    void interruptedUploadDoesNotRecordFileHistory(@TempDir Path root) {
        InputStream interrupted = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("Upload interrupted");
            }
        };
        try (var storage = mockStatic(IwcmFsDB.class, CALLS_REAL_METHODS)) {
            assertFalse(FileBrowserTools.saveUpload(interrupted, root.resolve("upload.txt").toFile(), 1, "upload.txt"));
            storage.verify(() -> IwcmFsDB.saveFileHistory(any(IwcmFile.class), eq(false)), never());
        }
    }

    /** A database error on close must propagate all the way to the boolean upload API. */
    @Test
    void reportsDatabaseUploadWriteFailure(@TempDir Path root) {
        Path target = root.resolve("upload.txt");
        try (var storage = mockStatic(IwcmFsDB.class, CALLS_REAL_METHODS); var database = mockStatic(DBPool.class)) {
            storage.when(() -> IwcmFsDB.getVirtualPath(target.toString())).thenReturn("/files/upload.txt");
            storage.when(() -> IwcmFsDB.useDBStorage("/files/upload.txt")).thenReturn(true);
            database.when(DBPool::getConnection).thenThrow(new IllegalStateException("Database unavailable"));
            assertFalse(FileBrowserTools.saveUpload(new ByteArrayInputStream(new byte[]{1}), target.toFile(), 1, "upload.txt"));
            database.verify(DBPool::getConnection);
        }
    }

    @Test
    public void testHasForbiddenSymbol() {
        assertFalse(FileBrowserTools.hasForbiddenSymbol("filename"));
        assertFalse(FileBrowserTools.hasForbiddenSymbol("file name.txt"));
        assertTrue(FileBrowserTools.hasForbiddenSymbol("file'name"));
        assertFalse(FileBrowserTools.hasForbiddenSymbol(null));
        assertTrue(FileBrowserTools.hasForbiddenSymbol("file.java"));
        assertTrue(FileBrowserTools.hasForbiddenSymbol("~file.java"));

        //loaded from constants
        assertTrue(FileBrowserTools.hasForbiddenSymbol("file#name"));
        assertTrue(FileBrowserTools.hasForbiddenSymbol("file@name"));
        assertFalse(FileBrowserTools.hasForbiddenSymbol("file(name"));
    }

    /** Allows parentheses in ordinary file names and directory paths. */
    @ParameterizedTest
    @ValueSource(strings = {
        "report (final).png", "file)name.pdf", "Draft B · 08 · System notifications (B11a–c).png",
        "/files/reports (2026)/report (final).pdf"
    })
    void shouldAllowParentheses(String name) {
        assertFalse(FileBrowserTools.hasForbiddenSymbol(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Name$subname.class", "Name$1.class", "Name$Nested$Inner.class",
        "/WEB-INF/classes/example/Name$subname.class", "example\\Name$subname.class"
    })
    void shouldAllowDollarSignsInClassFileNames(String path) {
        assertFalse(FileBrowserTools.hasForbiddenSymbol(path));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Name$subname.txt", "Name$subname.class.zip", "Name$subname.class/",
        "folder$/Name.class", "folder$/Name$subname.class", "folder$\\Name.class",
        "../Name$subname.class", "Name$subname;.class", "Name$subname.java.class",
        "Name$subname@2x.class"
    })
    void shouldKeepOtherForbiddenNamesBlocked(String path) {
        assertTrue(FileBrowserTools.hasForbiddenSymbol(path));
    }
}
