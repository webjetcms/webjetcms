package cn.bluejoe.elfinder.controller.executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import jakarta.servlet.ServletContext;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.service.FsVolume;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.system.elfinder.FsService;
import sk.iway.iwcm.system.elfinder.IwcmFsVolume;
import sk.iway.iwcm.test.BaseWebjetTest;

@Isolated
class ExtractCommandExecutorTest extends BaseWebjetTest {
    private ServletContext previous;
    private Path files;
    private FsService service;
    private FsItemEx item;
    private final JSONArray warning = new JSONArray();

    @BeforeEach
    void setUp(@TempDir Path webRoot) throws IOException {
        previous = Constants.getServletContext();
        files = Files.createDirectory(webRoot.resolve("files"));
        Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
        IwcmFsVolume volume = new IwcmFsVolume("temp", "/");
        service = new FsService(FsService.TYPE_FILES);
        service.setVolumes(new FsVolume[] { volume });
        item = new FsItemEx(volume.fromPath("/files/reports.zip"), service);
    }

    @AfterEach
    void restoreContext() {
        Constants.setServletContext(previous);
    }

    @ParameterizedTest
    @CsvSource({
        "./report.pdf, report.pdf",
        "././report.pdf, report.pdf",
        "./docs/report.pdf, docs/report.pdf"
    })
    void reportsExtractedItemsInTheCurrentFolder(String entryName, String relativePath) throws IOException {
        createArchive(entryName);
        FsItemEx folder = item.getParent();

        List<FsItemEx> added = extract();

        assertEquals(entryName, Files.readString(files.resolve(relativePath)));
        assertEquals("/files/" + relativePath, added.get(added.size() - 1).getPath());
        assertEquals("/files/" + Path.of(relativePath).getName(0), added.get(0).getPath());
        assertEquals(folder.getHash(), added.get(0).getParent().getHash());
    }

    @ParameterizedTest
    @ValueSource(strings = { "report%20final.pdf", "drafts@/notes.txt", "docs/report..final.pdf", "docs../report.pdf" })
    void skipsForbiddenNamesAndKeepsValidFiles(String forbiddenName) throws IOException {
        Path existing = Files.writeString(files.resolve("report final.pdf"), "original");
        createArchive(forbiddenName, "next report.pdf");

        List<FsItemEx> added = extract();

        assertEquals("original", Files.readString(existing));
        Path entry = Path.of(forbiddenName);
        assertFalse(Files.exists(files.resolve(entry.getName(0))));
        if (entry.getNameCount() > 1) {
            assertFalse(Files.exists(files.resolve(entry.getFileName())));
        }
        assertEquals("next report.pdf", Files.readString(files.resolve("next report.pdf")));
        assertEquals(List.of("next report.pdf"), added.stream().map(FsItemEx::getName).toList());
    }

    @Test
    void warnsAboutWriteFailureAndStopsExtraction() throws IOException {
        createArchive("first.txt", "second.txt", "last.txt");
        Files.createDirectory(files.resolve("second.txt"));

        List<FsItemEx> added = extract();

        assertEquals(List.of("errExtractExec", "second.txt"), warning.toList());
        assertEquals(List.of("first.txt"), added.stream().map(FsItemEx::getName).toList());
        assertEquals("first.txt", Files.readString(files.resolve("first.txt")));
        assertFalse(Files.exists(files.resolve("last.txt")));
    }

    @Test
    void abortsOutputStreamWhenWriteFails() throws IOException {
        createArchive("report.txt");
        IOException failure = new IOException("Write failed");

        try (var streams = mockConstruction(IwcmOutputStream.class, (stream, context) ->
                doThrow(failure).when(stream).write(any(byte[].class), anyInt(), anyInt()))) {
            assertTrue(extract().isEmpty());
            assertEquals(List.of("errExtractExec", "report.txt"), warning.toList());
            verify(streams.constructed().get(0)).abort();
            verify(streams.constructed().get(0), never()).close();
        }
    }

    @Test
    void doesNotFlushIncompleteEntryToDatabase() throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(data)) {
            zip.putNextEntry(new ZipEntry("report.txt"));
            zip.write(42);
            zip.closeEntry();
            // Truncate the entry descriptor so the read fails after the data has been buffered.
            Files.write(files.resolve("reports.zip"), Arrays.copyOf(data.toByteArray(), data.size() - 1));
        }

        try (var storage = mockStatic(IwcmFsDB.class); var database = mockStatic(DBPool.class)) {
            storage.when(() -> IwcmFsDB.getVirtualPath(any(String.class))).thenCallRealMethod();
            storage.when(() -> IwcmFsDB.useDBStorage("/files/report.txt")).thenReturn(true);
            storage.when(IwcmFsDB::getBlockSize).thenReturn(1024);

            assertTrue(extract().isEmpty());
            assertEquals(List.of("errExtractExec", "report.txt"), warning.toList());
            assertFalse(Files.exists(files.resolve("report.txt")));
            database.verifyNoInteractions();
        }
    }

    @Test
    void reportsOriginalPathsOfSkippedEntriesAndExtractsTheNextFile() throws Exception {
        createArchive("docs/report..final.pdf", "docs../report.pdf", "next.txt");

        JSONObject json = executeExtract();

        assertFalse(json.has("error"));
        assertEquals(List.of("Skipped files", "$1", "/files/docs/report..final.pdf", "$1", "/files/docs../report.pdf"),
                json.getJSONArray("warning").toList());
        assertEquals(1, json.getJSONArray("added").length());
        assertEquals("next.txt", json.getJSONArray("added").getJSONObject(0).getString("name"));
        assertEquals("next.txt", Files.readString(files.resolve("next.txt")));
        assertFalse(Files.exists(files.resolve("report..final.pdf")));
        assertFalse(Files.exists(files.resolve("report.pdf")));
    }

    @Test
    void reportsExtractionWarningWithCompletedFiles() throws Exception {
        createArchive("first.txt", "second.txt");
        Files.createDirectory(files.resolve("second.txt"));

        JSONObject json = executeExtract();

        assertFalse(json.has("error"));
        assertEquals(List.of("errExtractExec", "second.txt"), json.getJSONArray("warning").toList());
        assertEquals(1, json.getJSONArray("added").length());
        assertEquals("first.txt", json.getJSONArray("added").getJSONObject(0).getString("name"));
        assertEquals("first.txt", Files.readString(files.resolve("first.txt")));
    }

    @Test
    void reportsBothSkippedPathsAndWriteFailureWithCompletedFiles() throws Exception {
        createArchive("docs/report..final.pdf", "first.txt", "second.txt", "last.txt");
        Files.createDirectory(files.resolve("second.txt"));

        JSONObject json = executeExtract();

        assertFalse(json.has("error"));
        assertEquals(List.of("errExtractExec", "second.txt", "Skipped files", "$1", "/files/docs/report..final.pdf"),
                json.getJSONArray("warning").toList());
        assertEquals(1, json.getJSONArray("added").length());
        assertEquals("first.txt", json.getJSONArray("added").getJSONObject(0).getString("name"));
        assertFalse(Files.exists(files.resolve("last.txt")));
    }

    private JSONObject executeExtract() throws Exception {
        Files.copy(Path.of("src/main/webapp/WEB-INF/mime.types"),
                Files.createDirectories(files.resolveSibling("WEB-INF")).resolve("mime.types"));
        Identity user = mock(Identity.class);
        when(user.getWritableFolders()).thenReturn("/files/*");
        Prop prop = mock(Prop.class);
        when(prop.getText("components.elfinder.commands.extract.skipped")).thenReturn("Skipped files");
        MockHttpServletRequest request = new MockHttpServletRequest(Constants.getServletContext());
        request.setParameter("target", item.getHash());
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (var users = mockStatic(FsService.class); var props = mockStatic(Prop.class)) {
            users.when(FsService::getCurrentUser).thenReturn(user);
            props.when(() -> Prop.getInstance(request)).thenReturn(prop);
            new ExtractCommandExecutor().execute(service, request, response, Constants.getServletContext());
        }

        return new JSONObject(response.getContentAsString());
    }

    private List<FsItemEx> extract() throws IOException {
        return new ExtractCommandExecutor().unZipFile(item.getPath(), item.getParent().getPath(), item, new ArrayList<>(), warning);
    }

    private void createArchive(String... names) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(files.resolve("reports.zip")))) {
            for (String name : names) {
                zip.putNextEntry(new ZipEntry(name));
                zip.write(name.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
    }
}
