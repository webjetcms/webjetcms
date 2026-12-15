package cn.bluejoe.elfinder.controller.executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.json.JSONObject;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import cn.bluejoe.elfinder.service.FsItem;
import cn.bluejoe.elfinder.service.FsSecurityChecker;
import cn.bluejoe.elfinder.service.FsService;
import cn.bluejoe.elfinder.service.FsVolume;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.io.s3.S3Storage;
import sk.iway.iwcm.system.elfinder.IwcmFsVolume;

class PasteCommandExecutorS3Test {

    /** A paste over an existing document may publish only the complete replacement. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void replacesDocumentOnlyAfterReadingSource(boolean interrupted, @TempDir Path temp) throws Exception {
        String key = "defaulthost/files/guide.pdf";
        byte[] original = {1, 2, 3};
        byte[] replacement = {4, 5, 6, 7};
        Path published = Files.write(temp.resolve("published.pdf"), original);
        S3Storage storage = mock(S3Storage.class);
        when(storage.metadata("defaulthost/files")).thenReturn(new S3Storage.Metadata("defaulthost/files", true, 0, 0, ""));
        when(storage.metadata(key)).thenReturn(new S3Storage.Metadata(key, false, original.length, 0, ""));
        doAnswer(call -> {
            Files.copy(call.<Path>getArgument(1), published, StandardCopyOption.REPLACE_EXISTING);
            return null;
        }).when(storage).upload(eq(key), any(Path.class));

        FsService service = mock(FsService.class);
        FsSecurityChecker permissions = mock(FsSecurityChecker.class);
        when(service.getSecurityChecker()).thenReturn(permissions);
        when(permissions.isWritable(eq(service), any())).thenReturn(true);
        FsItem source = mock(FsItem.class);
        FsVolume sourceVolume = mock(FsVolume.class);
        when(service.fromHash("source")).thenReturn(source);
        when(source.getVolume()).thenReturn(sourceVolume);
        when(service.getVolumeId(sourceVolume)).thenReturn("sourceVolume");
        when(sourceVolume.getName(source)).thenReturn("guide.pdf");
        when(sourceVolume.getPath(source)).thenReturn("/original/guide.pdf");
        when(sourceVolume.openInputStream(source)).thenAnswer(call -> {
            assertArrayEquals(original, Files.readAllBytes(published));
            InputStream input = new ByteArrayInputStream(replacement);
            if (!interrupted) return input;
            return new SequenceInputStream(input, new InputStream() {
                @Override public int read() throws IOException { throw new IOException("Source read interrupted"); }
            });
        });

        Identity editor = mock(Identity.class);
        when(editor.getWritableFolders()).thenReturn("/files/");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("targets[]", "source");
        request.addParameter("dst", "folder");
        request.addParameter("cut", interrupted ? "1" : "0");
        Files.copy(Path.of("src/main/webapp/WEB-INF/mime.types"), Files.createDirectories(temp.resolve("WEB-INF")).resolve("mime.types"));
        MockServletContext web = new MockServletContext() {
            @Override public String getRealPath(String path) { return temp.resolve(path.substring(1)).toString(); }
        };
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var s3 = mockStatic(S3Storage.class);
             var currentUser = mockStatic(sk.iway.iwcm.system.elfinder.FsService.class);
             var audit = mockStatic(Adminlog.class)) {
            config.when(Constants::getServletContext).thenReturn(web);
            config.when(() -> Constants.getBoolean("s3Enabled")).thenReturn(true);
            s3.when(S3Storage::getInstance).thenReturn(storage);
            currentUser.when(sk.iway.iwcm.system.elfinder.FsService::getCurrentUser).thenReturn(editor);
            IwcmFsVolume destination = new IwcmFsVolume("files", "/");
            FsItem folder = destination.fromPath("/files");
            when(service.fromHash("folder")).thenReturn(folder);
            PasteCommandExecutor paste = new PasteCommandExecutor();
            JSONObject result = new JSONObject();
            if (interrupted) {
                assertThrows(IOException.class, () -> paste.execute(service, request, web, result));
                verify(storage, never()).upload(anyString(), any());
                verify(sourceVolume, never()).deleteFile(source);
                assertArrayEquals(original, Files.readAllBytes(published));
            } else {
                paste.execute(service, request, web, result);
                assertEquals(1, ((Object[]) result.get("added")).length);
                verify(storage).upload(eq(key), any());
                assertArrayEquals(replacement, Files.readAllBytes(published));
            }
            verify(storage, never()).create(key);
        }
    }
}
