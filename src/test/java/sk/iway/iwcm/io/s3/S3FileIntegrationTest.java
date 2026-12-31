package sk.iway.iwcm.io.s3;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.admin.upload.AdminUploadController;
import sk.iway.iwcm.admin.upload.AdminUploadServlet;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.MultipartFileSender;
import sk.iway.iwcm.components.file_archiv.FileArchivatorBean;
import sk.iway.iwcm.components.file_archiv.FileArchivatorEditorFields;
import sk.iway.iwcm.components.file_archiv.FileArchiveRepository;
import sk.iway.iwcm.components.file_archiv.FileArchiveService;
import sk.iway.iwcm.components.forms.FormsService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocHistory;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.PlannedAssetPaths;
import sk.iway.iwcm.form.FormMailAction;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.helpers.MailHelper;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmInputStream;
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.system.elfinder.FilePropertiesDTO;
import sk.iway.iwcm.system.elfinder.FilePropertiesService;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies S3 uploads, history, HTTP serving and planned publication. */
@Tag("s3-integration")
class S3FileIntegrationTest extends BaseWebjetTest {
    @TempDir Path webroot;
    private final Map<String, String> previous = new HashMap<>();
    private IwcmFile directory;
    private MinioClient client;
    private String bucket;
    private String previousBase;
    private final java.util.List<IwcmFile> additionalDirectories = new java.util.ArrayList<>();

    @BeforeEach
    void configure() {
        previousBase = System.getProperty("webjetTestBasepath");
        System.setProperty("webjetTestBasepath", webroot.toString());
        Map<String, String> settings = Map.ofEntries(
                Map.entry("s3Enabled", "true"), Map.entry("s3UseForDirs", "/files,/images,/shared,/WEB-INF/imgcache,/WEB-INF/formfiles"),
                Map.entry("s3Url", env("S3_ENDPOINT", "http://localhost:9000")),
                Map.entry("s3AccessKey", env("S3_ACCESS_KEY", "webjet-local")),
                Map.entry("s3SecretKey", env("S3_SECRET_KEY", "webjet-local-secret")),
                Map.entry("s3BucketName", env("S3_BUCKET", "webjet-autotest")), Map.entry("s3AwsEnable", "false"),
                Map.entry("s3AwsRegion", "us-east-1"), Map.entry("s3MetaCacheTtlSec", "5"), Map.entry("s3MetaCacheMaxDirs", "500"),
                Map.entry("multiDomainEnabled", "false"), Map.entry("enableStaticFilesExternalDir", "false"),
                Map.entry("cloudStaticFilesDir", ""));
        settings.forEach((key, value) -> { previous.put(key, Constants.getString(key)); Constants.setString(key, value); });
        S3Storage.reset();
        bucket = Constants.getString("s3BucketName");
        client = MinioClient.builder().endpoint(Constants.getString("s3Url")).region("us-east-1")
                .credentials(Constants.getString("s3AccessKey"), Constants.getString("s3SecretKey")).build();
        directory = IwcmFile.fromVirtualPath("/files/autotest-s3-" + UUID.randomUUID());
        assertTrue(directory.mkdirs());
    }

    @AfterEach
    void cleanup() {
        try {
            for (IwcmFile extra : additionalDirectories) if (extra.exists()) assertTrue(FileTools.deleteDirTree(extra));
            if (directory != null && directory.exists()) assertTrue(FileTools.deleteDirTree(directory));
        }
        finally {
            S3Storage.reset();
            previous.forEach(Constants::setString);
            if (previousBase == null) System.clearProperty("webjetTestBasepath");
            else System.setProperty("webjetTestBasepath", previousBase);
        }
    }

    /** File Manager can open configured roots on first startup and existing content survives the next startup. */
    @Test
    void startupMakesEmptyS3RootsVisibleInFileManager() throws Exception {
        String parent = directory.getVirtualPath();
        Constants.setString("s3UseForDirs", parent + "/images," + parent + "/files," + parent + "/shared");
        Path localParent = webroot.resolve(parent.substring(1));
        Files.createDirectories(localParent.resolve("images"));
        Files.createDirectories(localParent.resolve("files"));

        S3Path.initializeDirectories();
        IwcmFile[] folders = IwcmFile.fromVirtualPath(parent).listFiles(IwcmFile::isDirectory);
        assertEquals(List.of("files", "images", "shared"),
                Arrays.stream(folders).map(IwcmFile::getName).sorted().toList());
        for (IwcmFile folder : folders) {
            assertTrue(folder.isS3());
            assertEquals(0, folder.listFiles().length);
        }

        IwcmFile uploaded = IwcmFile.fromVirtualPath(parent + "/images/example.png");
        write(uploaded, new byte[] {1, 2, 3});
        S3Path.initializeDirectories();
        assertArrayEquals(new byte[] {1, 2, 3}, read(uploaded));
    }

    /** Uploads bytes, checks the actual bucket, overwrites them and verifies empty-file semantics. */
    @Test
    void createsReadsOverwritesAndDeletesUnicodeFile() throws Exception {
        IwcmFile file = new IwcmFile(directory, "žltý kôň + medzera.pdf");
        byte[] bytes = "S3 obsah — žľť".getBytes(StandardCharsets.UTF_8);
        write(file, bytes);
        assertTrue(file.isFile());
        assertEquals(bytes.length, file.length());
        assertTrue(file.lastModified() > 0);
        assertFalse(Files.exists(Path.of(file.getPath())));
        try (InputStream direct = client.getObject(GetObjectArgs.builder().bucket(bucket).object(key(file)).build())) {
            assertArrayEquals(bytes, direct.readAllBytes());
        }
        assertFalse(file.createNewFile());
        assertArrayEquals(bytes, read(file));
        try (IwcmOutputStream output = new IwcmOutputStream(file)) { output.flush(); }
        assertEquals(0, file.length());
        assertEquals(0, read(file).length);
        assertTrue(file.delete());
        assertFalse(file.delete());
        assertThrows(FileNotFoundException.class, () -> new IwcmInputStream(file));
    }

    /** Direct S3 objects create implicit directories and cache invalidation exposes mutations. */
    @Test
    void listsDirectoriesAndPreservesNonEmptyDirectories() throws Exception {
        IwcmFile nested = new IwcmFile(directory, "nested");
        client.putObject(PutObjectArgs.builder().bucket(bucket).object(key(nested) + "/direct.txt")
                .stream(new ByteArrayInputStream(new byte[] {42}), 1L, 8L * 1024 * 1024).build());
        S3Storage.getInstance().clearCache();
        assertTrue(nested.isDirectory());
        assertEquals(1, nested.listFiles().length);
        assertFalse(nested.delete());
        IwcmFile empty = new IwcmFile(directory, "empty");
        assertTrue(empty.mkdirs());
        assertFalse(empty.mkdirs());
        assertEquals(2, directory.listFiles().length);
        assertTrue(empty.delete());
        assertEquals(1, directory.listFiles().length);
    }

    /** Directory listing must traverse S3 pagination beyond the first 1,000 objects. */
    @Test
    void listsMoreThanOneThousandObjects() throws Exception {
        for (int i = 0; i < 1005; i++) {
            client.putObject(PutObjectArgs.builder().bucket(bucket).object(key(directory) + "/entry-" + i)
                    .stream(new ByteArrayInputStream(new byte[0]), 0L, 8L * 1024 * 1024).build());
        }
        S3Storage.getInstance().clearCache();
        assertEquals(1005, directory.listFiles().length);
    }

    /** Moves both files and complete trees between disk and S3 without leaving the source behind. */
    @Test
    void movesBetweenStorageBackends() throws Exception {
        Path local = webroot.resolve("local/source.txt");
        Files.createDirectories(local.getParent());
        Files.writeString(local, "local data");
        IwcmFile remote = new IwcmFile(directory, "remote.txt");
        assertTrue(FileTools.moveFile(new IwcmFile(local), remote));
        assertFalse(Files.exists(local));
        assertEquals("local data", new String(read(remote), StandardCharsets.UTF_8));
        assertTrue(FileTools.moveFile(remote, new IwcmFile(local)));
        assertFalse(remote.exists());
        assertEquals("local data", Files.readString(local));
        IwcmFile remoteTree = new IwcmFile(directory, "tree");
        assertTrue(new IwcmFile(local.getParent()).renameTo(remoteTree));
        assertFalse(Files.exists(local));
        IwcmFile renamed = new IwcmFile(directory, "renamed");
        assertTrue(remoteTree.renameTo(renamed));
        assertFalse(remoteTree.exists());
        assertTrue(new IwcmFile(renamed, "source.txt").exists());
        assertFalse(renamed.renameTo(new IwcmFile(renamed, "inside")));
        assertTrue(renamed.renameTo(new IwcmFile(local.getParent())));
        assertEquals("local data", Files.readString(local));
    }

    /** Renaming in File Properties must work even when the document exists only in S3. */
    @Test
    void renamesS3FileFromFileProperties() throws Exception {
        IwcmFile source = new IwcmFile(directory, "original.pdf");
        IwcmFile target = new IwcmFile(directory, "renamed.pdf");
        byte[] content = {1, 2, 3};
        write(source, content);
        assertFalse(Files.exists(Path.of(source.getPath())));

        FilePropertiesDTO properties = new FilePropertiesDTO();
        properties.setDirPath(directory.getVirtualPath());
        properties.setOriginalFileName(source.getName());
        properties.setFileName(target.getName());
        MockHttpServletRequest request = new MockHttpServletRequest();
        try (var audit = mockStatic(Adminlog.class); var documents = mockStatic(DocDB.class);
                var pool = mockStatic(DBPool.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            Connection connection = mock(Connection.class);
            pool.when(() -> DBPool.getConnection(request)).thenReturn(connection);
            when(connection.prepareStatement(anyString())).thenReturn(mock(PreparedStatement.class));
            FilePropertiesService.saveFile(properties, request, new Identity());
        }

        assertFalse(source.exists());
        assertArrayEquals(content, read(target));
    }

    /** The Document Manager stores the new filename after renaming the S3 object. */
    @Test
    void renamesS3FileFromDocumentManager() throws Exception {
        IwcmFile source = new IwcmFile(directory, "original.pdf");
        IwcmFile target = new IwcmFile(directory, "renamed.pdf");
        byte[] content = {4, 5, 6};
        write(source, content);

        FileArchivatorEditorFields fields = new FileArchivatorEditorFields();
        fields.setRenameFile(true);
        fields.setNewFileName("renamed");
        FileArchivatorBean document = new FileArchivatorBean();
        document.setId(1L);
        document.setFilePath(directory.getVirtualPath() + "/");
        document.setFileName(source.getName());
        document.setUploaded(1);
        document.setEditorFields(fields);
        FileArchiveRepository repository = mock(FileArchiveRepository.class);
        when(repository.findFirstByIdAndDomainId(eq(document.getId()), anyInt()))
                .thenReturn(java.util.Optional.of(document));
        FileArchiveService service = new FileArchiveService(new Identity(), mock(Prop.class), document, repository);

        assertEquals(1, service.checkAndRenameFile());
        assertFalse(source.exists());
        assertArrayEquals(content, read(target));
        assertEquals(target.getName(), document.getFileName());
        verify(repository).save(document);
    }

    /** Verifies that S3 conflict backups skip occupied names and retain the original content after replacement. */
    @Test
    void backsUpExplorerConflictBeforeReplacingObject() throws Exception {
        IwcmFile original = new IwcmFile(directory, "document.pdf");
        IwcmFile existingBackup = new IwcmFile(directory, "document-1.pdf");
        write(original, new byte[] {1});
        write(existingBackup, new byte[] {9});
        var folder = mock(cn.bluejoe.elfinder.controller.executor.FsItemEx.class);
        when(folder.getPath()).thenReturn(directory.getVirtualPath());
        var added = new java.util.ArrayList<cn.bluejoe.elfinder.controller.executor.FsItemEx>();
        try (var items = mockConstruction(cn.bluejoe.elfinder.controller.executor.FsItemEx.class,
                (item, context) -> {
                    when(item.getPath()).thenReturn(directory.getVirtualPath() + "/" + context.arguments().get(1));
                    when(item.isWritable(item)).thenReturn(true);
                })) {
            Boolean copied = ReflectionTestUtils.invokeMethod(new cn.bluejoe.elfinder.controller.executors.UploadCommandExecutor(),
                    "backupExistingFile", folder, original.getName(), added);
            assertEquals(Boolean.TRUE, copied);
        }
        assertArrayEquals(new byte[] {1}, read(original));
        assertArrayEquals(new byte[] {9}, read(existingBackup));
        IwcmFile backup = new IwcmFile(directory, "document-2.pdf");
        write(original, new byte[] {2});
        assertArrayEquals(new byte[] {2}, read(original));
        assertArrayEquals(new byte[] {1}, read(backup));
    }

    /** Both upload modes replace the selected object only if its filename is allowed for the editor. */
    @ParameterizedTest
    @CsvSource({"false,true", "true,true", "false,false", "true,false"})
    void updatesSelectedFile(boolean chunked, boolean targetAllowed) throws Exception {
        IwcmFile original = new IwcmFile(directory, "original.txt");
        write(original, new byte[] {1});
        var response = updateSelectedFile(original, chunked, targetAllowed);
        assertEquals(!targetAllowed, response.has("error"), response.toString());
        assertArrayEquals(targetAllowed ? new byte[] {2} : new byte[] {1}, read(original));
        assertEquals(1, directory.listFiles().length);
    }

    /** Both elFinder upload modes publish cleaned bytes only when the configured command succeeds. */
    @ParameterizedTest
    @EnabledOnOs({OS.LINUX, OS.MAC})
    @CsvSource({"false,0", "true,0", "false,1", "true,1"})
    void cleansMetadataBeforePublishing(boolean chunked, int exitCode) throws Exception {
        Path cleaner = webroot.resolve("metadata-cleaner");
        Files.writeString(cleaner, "#!/bin/sh\nprintf cleaned > \"$1\"\nexit \"$2\"\n");
        assertTrue(cleaner.toFile().setExecutable(true));
        for (String name : new String[] {"metadataRemoverCommand", "metadataRemoverParams", "metadataRemoverExtensions"}) {
            previous.put(name, Constants.getString(name));
        }
        Constants.setString("metadataRemoverCommand", cleaner.toString());
        Constants.setString("metadataRemoverParams", "{filePath} " + exitCode);
        Constants.setString("metadataRemoverExtensions", "txt");
        IwcmFile original = new IwcmFile(directory, "original.txt");
        write(original, new byte[] {1});

        var response = updateSelectedFile(original, chunked, true);
        assertEquals(exitCode != 0, response.has("error"), response.toString());
        try (InputStream stored = client.getObject(GetObjectArgs.builder().bucket(bucket).object(key(original)).build())) {
            assertArrayEquals(exitCode == 0 ? "cleaned".getBytes(StandardCharsets.UTF_8) : new byte[] {1}, stored.readAllBytes());
        }
    }

    /** Replacing original.txt with replacement.csv checks both filenames and the minimum size. */
    @ParameterizedTest
    @CsvSource({"pdf,0,false", "txt,2,false", "csv,0,true", "txt,0,true"})
    void missingCleanerBlocksOnlyMatchingUploads(String extensions, int minimumSize, boolean cleaningRequired) throws Exception {
        for (String name : new String[] {"metadataRemoverCommand", "metadataRemoverExtensions", "metadataRemoveMinFileSize"}) {
            previous.put(name, Constants.getString(name));
        }
        Constants.setString("metadataRemoverCommand", webroot.resolve("absent-cleaner").toString());
        Constants.setString("metadataRemoverExtensions", extensions);
        Constants.setLong("metadataRemoveMinFileSize", minimumSize);
        IwcmFile original = new IwcmFile(directory, "original.txt");
        write(original, new byte[] {1});
        var response = updateSelectedFile(original, false, true);
        assertEquals(cleaningRequired, response.has("error"), response.toString());
        if (cleaningRequired) assertEquals("components.elfinder.commands.upload.metadataError", response.getJSONArray("error").getString(2));
        assertArrayEquals(cleaningRequired ? new byte[] {1} : new byte[] {2}, read(original));
    }

    private org.json.JSONObject updateSelectedFile(IwcmFile original, boolean chunked, boolean targetAllowed) throws Exception {
        var editor = (sk.iway.iwcm.Identity) adminSession().getAttribute(Constants.USER_KEY);
        editor.addDisabledItem("editor_unlimited_upload");
        editor.addDisabledItem("editorMiniEdit");
        String types = "FCKConfig.UploadFileTypes[Default][file]";
        previous.put(types, Constants.getString(types));
        Constants.setString(types, targetAllowed ? "csv,txt" : "csv");
        var service = mock(cn.bluejoe.elfinder.service.FsService.class);
        var target = mock(cn.bluejoe.elfinder.controller.executor.FsItemEx.class);
        var parent = mock(cn.bluejoe.elfinder.controller.executor.FsItemEx.class);
        when(target.getPath()).thenReturn(original.getVirtualPath());
        when(target.getName()).thenReturn(original.getName());
        when(target.getMimeType()).thenReturn("text/plain");
        when(target.getVolumeId()).thenReturn("files");
        when(target.getParent()).thenReturn(parent);
        when(target.isWritable(target)).thenReturn(true);
        var upload = mock(org.apache.commons.fileupload2.core.FileItem.class);
        when(upload.getSize()).thenReturn(1L);
        when(upload.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[] {2}));
        var request = new MockHttpServletRequest();
        request.addParameter("target", "selected");
        request.setAttribute("MultipartWrapper.files", Map.of(chunked ? "upload[]" : "replacement.csv", upload));
        if (chunked) {
            request.addParameter("cid", "update");
            request.addParameter("chunk", "replacement.csv.0_0.part");
            request.addParameter("range", "0,1,1");
        }
        var response = new org.json.JSONObject();
        try (var finder = mockStatic(cn.bluejoe.elfinder.util.FsServiceUtils.class);
             var users = mockStatic(sk.iway.iwcm.system.elfinder.FsService.class, CALLS_REAL_METHODS);
             var audit = mockStatic(sk.iway.iwcm.Adminlog.class);
             var indexer = mockStatic(sk.iway.iwcm.findexer.FileIndexer.class);
             var items = mockConstruction(cn.bluejoe.elfinder.controller.executor.FsItemEx.class, (item, context) -> {
                 when(item.getPath()).thenReturn(directory.getVirtualPath() + "/" + context.arguments().get(1));
                 when(item.isWritable(item)).thenReturn(true);
             })) {
            finder.when(() -> cn.bluejoe.elfinder.util.FsServiceUtils.findItem(service, "selected")).thenReturn(target);
            users.when(sk.iway.iwcm.system.elfinder.FsService::getCurrentUser).thenReturn(editor);
            new cn.bluejoe.elfinder.controller.executors.UploadCommandExecutor().execute(service, request, null, response);
        }
        return response;
    }

    /** Successful S3 writes save recoverable history once; aborted writes add no revision. */
    @Test
    void savesHistoryOnlyAfterPublication() throws Exception {
        previous.put("iwfs_useVersioning", Constants.getString("iwfs_useVersioning"));
        Constants.setBoolean("iwfs_useVersioning", true);
        var revisions = new java.util.ArrayList<sk.iway.iwcm.io.FileHistoryBean>();
        IwcmFile file = new IwcmFile(directory, "history.txt");
        try (var database = mockConstruction(sk.iway.iwcm.io.FileHistoryDB.class, (db, context) ->
                when(db.save(org.mockito.ArgumentMatchers.any(sk.iway.iwcm.io.FileHistoryBean.class))).thenAnswer(call -> {
                    sk.iway.iwcm.io.FileHistoryBean revision = call.getArgument(0);
                    revision.setId(revisions.size() + 1);
                    revisions.add(revision);
                    return true;
                }))) {
            IwcmOutputStream first = new IwcmOutputStream(file);
            first.write(1);
            first.close();
            first.close();
            IwcmOutputStream aborted = new IwcmOutputStream(file);
            aborted.write(9);
            aborted.abort();
            aborted.close();
            assertEquals(1, revisions.size());
            var revision = revisions.get(0);
            assertArrayEquals(new byte[] {1}, read(IwcmFile.fromVirtualPath(revision.getHistoryPath() + revision.getId())));
            assertArrayEquals(new byte[] {1}, read(file));
        }
    }

    /** S3 publication replaces assets, clears thumbnails and preserves backups across retries and cleanup. */
    @Test
    void publishesPlannedAssetsAndRetainsBackups() throws Exception {
        int docId = java.util.concurrent.ThreadLocalRandom.current().nextInt(1_000_000_000, Integer.MAX_VALUE);
        IwcmFile plannedRoot = IwcmFile.fromVirtualPath(sk.iway.iwcm.doc.PlannedAssetPaths.ROOT + docId);
        additionalDirectories.add(plannedRoot);
        IwcmFile target = new IwcmFile(directory, "existing.png");
        IwcmFile source = new IwcmFile(plannedRoot, target.getVirtualPath().substring(1));
        assertTrue(source.getParentFile().mkdirs());
        write(source, new byte[] {2});
        write(target, new byte[] {1});

        IwcmFile cache = IwcmFile.fromVirtualPath("/WEB-INF/imgcache/files/" + directory.getName());
        additionalDirectories.add(cache);
        assertTrue(cache.mkdirs());
        IwcmFile thumbnail = new IwcmFile(cache, "existing-40x30.png");
        write(thumbnail, new byte[] {8});

        var service = new sk.iway.iwcm.doc.PlannedChangesService(
                mock(sk.iway.iwcm.doc.DocDetailsRepository.class),
                mock(sk.iway.iwcm.doc.DocHistoryRepository.class),
                mock(sk.iway.iwcm.components.media.MediaRepository.class));
        var page = new sk.iway.iwcm.doc.DocDetails();
        page.setDocId(docId);
        page.setHistoryId(123);
        String plannedContent = "<img src=\"" + source.getVirtualPath() + "\">";
        page.setData(plannedContent);
        var user = (sk.iway.iwcm.Identity) adminSession().getAttribute(Constants.USER_KEY);
        ReflectionTestUtils.invokeMethod(service, "preparePublication", page, user);
        assertEquals("<img src=\"" + target.getVirtualPath() + "\">", page.getData());
        assertArrayEquals(new byte[] {2}, read(target));
        assertFalse(thumbnail.exists());

        IwcmFile backup = new IwcmFile(plannedRoot, "backup/123" + target.getVirtualPath());
        assertArrayEquals(new byte[] {1}, read(backup));
        write(source, new byte[] {3});
        page.setData(plannedContent);
        ReflectionTestUtils.invokeMethod(service, "preparePublication", page, user);
        ReflectionTestUtils.invokeMethod(service, "cleanupPublishedFiles", docId);
        assertFalse(source.exists());
        assertArrayEquals(new byte[] {1}, read(backup));
        assertArrayEquals(new byte[] {3}, read(target));
    }

    /** A pending page on another domain can reserve a shared S3 destination. */
    @Test
    void rejectsConflictingPlansOnSharedStorage() throws Exception {
        Constants.setBoolean("multiDomainEnabled", true);
        int pendingId = java.util.concurrent.ThreadLocalRandom.current().nextInt(1_000_000_000, Integer.MAX_VALUE);
        IwcmFile plannedRoot = IwcmFile.fromVirtualPath(PlannedAssetPaths.ROOT + pendingId);
        additionalDirectories.add(plannedRoot);
        String target = directory.getVirtualPath() + "/price.pdf";
        IwcmFile staged = new IwcmFile(plannedRoot, target.substring(1));
        assertTrue(staged.getParentFile().mkdirs());
        write(staged, new byte[] {1});

        DocHistory pending = new DocHistory();
        pending.setDocId(pendingId);
        pending.setGroupId(2);
        var history = mock(DocHistoryRepository.class);
        when(history.findByPublicableTrue()).thenReturn(java.util.List.of(pending));
        var service = new sk.iway.iwcm.doc.PlannedChangesService(mock(sk.iway.iwcm.doc.DocDetailsRepository.class),
                history, mock(sk.iway.iwcm.components.media.MediaRepository.class));
        var otherGroup = new GroupDetails();
        otherGroup.setDomainName("b.example");
        var groups = mock(GroupsDB.class);
        when(groups.getGroup(2)).thenReturn(otherGroup);
        try (var groupLookup = mockStatic(GroupsDB.class); var domains = mockStatic(CloudToolsForCore.class)) {
            groupLookup.when(GroupsDB::getInstance).thenReturn(groups);
            domains.when(CloudToolsForCore::getDomainName).thenReturn("a.example");
            var conflict = assertThrows(IllegalArgumentException.class, () -> ReflectionTestUtils.invokeMethod(
                    service, "checkConflicts", pendingId - 1, Map.of(PlannedAssetPaths.ROOT + (pendingId - 1) + target, target)));
            assertEquals("Another active planned page uses the same public asset: " + pendingId, conflict.getMessage());
        }
    }

    /** A failed database read or write preserves the source during a cross-storage move. */
    @ParameterizedTest
    @CsvSource({"1, false", "2, true"})
    void movesBetweenDatabaseAndS3(int blockSize, boolean missingReadBlock) throws Exception {
        String dbPath = "/WEB-INF/" + directory.getName();
        Map<String, String> settings = new HashMap<>();
        for (String name : new String[] {"iwfs_useDB", "iwfs_dirsInDB", "iwfs_useVersioning", "s3UseForDirs"}) settings.put(name, Constants.getString(name));
        IwcmFile dbDirectory = null;
        try (java.sql.Connection realConnection = sk.iway.iwcm.DBPool.getConnection()) {
            java.sql.Connection connection = org.mockito.Mockito.mock(java.sql.Connection.class, org.mockito.AdditionalAnswers.delegatesTo(realConnection));
            org.mockito.Mockito.doNothing().when(connection).close();
            try (var statement = realConnection.createStatement()) {
                statement.execute("CREATE TEMPORARY TABLE file_fat (file_fat_id INT PRIMARY KEY, virtual_path VARCHAR(1024), fsize BIGINT, depth INT, last_modified BIGINT, is_directory BOOLEAN DEFAULT FALSE, is_deleted BOOLEAN DEFAULT FALSE)");
                statement.execute("CREATE TEMPORARY TABLE file_data (node_id INT AUTO_INCREMENT PRIMARY KEY, file_fat_id INT, data LONGBLOB CHECK (data <> X'06'))");
            }
            try (var database = org.mockito.Mockito.mockStatic(sk.iway.iwcm.DBPool.class);
                    var keys = org.mockito.Mockito.mockStatic(sk.iway.iwcm.PkeyGenerator.class);
                    var cluster = org.mockito.Mockito.mockStatic(sk.iway.iwcm.system.cluster.ClusterDB.class);
                    var fileTables = org.mockito.Mockito.mockStatic(sk.iway.iwcm.io.IwcmFsDB.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
                database.when(sk.iway.iwcm.DBPool::getConnection).thenReturn(connection);
                java.util.concurrent.atomic.AtomicInteger nextId = new java.util.concurrent.atomic.AtomicInteger();
                keys.when(() -> sk.iway.iwcm.PkeyGenerator.getNextValue(org.mockito.ArgumentMatchers.anyString())).thenAnswer(invocation -> nextId.incrementAndGet());
                fileTables.when(sk.iway.iwcm.io.IwcmFsDB::getFatIdTable).thenReturn(new HashMap<>());
                fileTables.when(sk.iway.iwcm.io.IwcmFsDB::getModifiedTable).thenReturn(new HashMap<>());
            Constants.setBoolean("iwfs_useDB", true);
            Constants.setBoolean("iwfs_useVersioning", false);
            Constants.setString("iwfs_dirsInDB", dbPath);
            sk.iway.iwcm.io.IwcmFsDB.init();
            dbDirectory = IwcmFile.fromVirtualPath(dbPath);
            assertTrue(dbDirectory.mkdirs());
            IwcmFile dbFile = new IwcmFile(dbDirectory, "source.txt");
            write(dbFile, new byte[] {3, 7});
            assertArrayEquals(new byte[] {3, 7}, read(dbFile));
            int fatId = sk.iway.iwcm.io.IwcmFsDB.getFatIdTable().get(dbFile.getVirtualPath());
            Constants.setString("s3UseForDirs", settings.get("s3UseForDirs") + "," + dbPath);
            try (IwcmInputStream history = new IwcmInputStream(dbFile.getVirtualPath(), fatId)) {
                assertArrayEquals(new byte[] {3, 7}, history.readAllBytes());
            }
            Constants.setString("s3UseForDirs", settings.get("s3UseForDirs"));
            IwcmFile remote = new IwcmFile(directory, "database.txt");
            assertTrue(dbFile.renameTo(remote));
            assertFalse(dbFile.exists());
            assertArrayEquals(new byte[] {3, 7}, read(remote));
            assertTrue(remote.renameTo(dbFile));
            assertFalse(remote.exists());
            assertArrayEquals(new byte[] {3, 7}, read(dbFile));

            try (IwcmOutputStream pending = new IwcmOutputStream(dbFile)) {
                pending.write(8);
                pending.abort();
            }
            assertArrayEquals(new byte[] {3, 7}, read(dbFile));

            // The constraint rejects a single 0x06 byte during write (size 1) or close (size 2).
            fileTables.when(sk.iway.iwcm.io.IwcmFsDB::getBlockSize).thenReturn(blockSize);
            byte[] original = {4, 6, 6};
            write(remote, original);
            assertFalse(remote.renameTo(new IwcmFile(dbDirectory, "incomplete.txt")));
            assertArrayEquals(original, read(remote));

            // Fail the second source block after the first has been copied to S3 staging.
            byte[] databaseContent = {1, 3, 5};
            write(dbFile, databaseContent);
            var failedRead = mock(java.sql.PreparedStatement.class);
            if (missingReadBlock) when(failedRead.executeQuery()).thenReturn(mock(java.sql.ResultSet.class));
            else when(failedRead.executeQuery()).thenThrow(new java.sql.SQLException("Read failed"));
            var readNormally = org.mockito.AdditionalAnswers.delegatesTo(realConnection);
            doAnswer(readNormally).doReturn(failedRead).doAnswer(readNormally)
                    .when(connection).prepareStatement(startsWith("select data from file_data"));
            assertFalse(dbFile.renameTo(remote));
            assertArrayEquals(databaseContent, read(dbFile));
            assertArrayEquals(original, read(remote));

            IwcmFile readme = new IwcmFile(dbDirectory, "README");
            write(readme, databaseContent);
            assertTrue(new IwcmFile(dbDirectory, "empty").mkdirs());
            IwcmFile movedDirectory = new IwcmFile(directory, "moved");
            assertTrue(dbDirectory.renameTo(movedDirectory));
            assertArrayEquals(databaseContent, read(new IwcmFile(movedDirectory, "README")));
            assertTrue(new IwcmFile(movedDirectory, "empty").isDirectory());
            assertFalse(readme.exists());
            assertFalse(dbDirectory.exists());
            } finally {
                try (var statement = realConnection.createStatement()) {
                    statement.execute("DROP TEMPORARY TABLE IF EXISTS file_data");
                    statement.execute("DROP TEMPORARY TABLE IF EXISTS file_fat");
                }
            }
        } finally {
            settings.forEach(Constants::setString);
            sk.iway.iwcm.io.IwcmFsDB.init();
        }
    }

    /** Existing external-directory flags do not require a dummy filesystem location for S3. */
    @Test
    void supportsExternalFlagWithoutDummyDirectory() throws Exception {
        Constants.setBoolean("enableStaticFilesExternalDir", true);
        Constants.setString("cloudStaticFilesDir", "");
        IwcmFile file = new IwcmFile(directory, "external.txt");
        write(file, new byte[] {6});
        assertArrayEquals(new byte[] {6}, read(IwcmFile.fromVirtualPath(file.getVirtualPath())));
    }

    /** A read failure must not publish a partial replacement. */
    @Test
    void failedCopyPreservesPreviousContent() throws Exception {
        IwcmFile target = new IwcmFile(directory, "existing.txt");
        write(target, new byte[] {5, 6});
        InputStream broken = new InputStream() {
            private int calls;
            @Override public int read() throws IOException {
                if (calls++ > 1) throw new IOException("Simulated source failure");
                return 1;
            }
        };
        assertFalse(FileTools.copyFile(broken, target));
        assertArrayEquals(new byte[] {5, 6}, read(target));
    }

    /** Real HTTP serving supports HEAD, cache validation and independent byte ranges. */
    @Test
    void servesHeadRangesAndChangedContent() throws Exception {
        IwcmFile file = new IwcmFile(directory, "download.txt");
        write(file, "0123456789".getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse full = serve(file, "GET", null, null);
        assertEquals(200, full.getStatus());
        assertEquals("0123456789", full.getContentAsString());
        MockHttpServletResponse head = serve(file, "HEAD", null, null);
        assertEquals("10", head.getHeader("Content-Length"));
        assertEquals(0, head.getContentAsByteArray().length);
        MockHttpServletResponse range = serve(file, "GET", "bytes=3-5", null);
        assertEquals(206, range.getStatus());
        assertEquals("345", range.getContentAsString());
        MockHttpServletResponse multipart = serve(file, "GET", "bytes=5-7,1-2", null);
        assertEquals(206, multipart.getStatus());
        assertTrue(multipart.getContentAsString().contains("567"));
        assertTrue(multipart.getContentAsString().contains("12"));
        assertEquals(416, serve(file, "GET", "bytes=20-30", null).getStatus());
        String etag = full.getHeader("ETag");
        assertEquals(304, serve(file, "GET", null, etag).getStatus());
        write(file, new byte[] {42});
        assertEquals(200, serve(file, "GET", null, etag).getStatus());
    }

    /** An external replacement is served with its own headers even while the old listing is cached. */
    @Test
    void downloadsCompleteExternalReplacement() throws Exception {
        IwcmFile file = new IwcmFile(directory, "replacement.txt");
        write(file, new byte[] {1, 2});
        String oldEtag = file.getETag();
        byte[] replacement = {3, 4, 5, 6, 7};
        String etag = client.putObject(PutObjectArgs.builder().bucket(bucket).object(key(file))
                .stream(new ByteArrayInputStream(replacement), (long) replacement.length, -1L).build()).etag();

        MockHttpServletResponse full = serve(file, "GET", null, null);
        assertEquals(200, full.getStatus());
        assertEquals("\"" + etag + "\"", full.getHeader("ETag"));
        assertEquals(replacement.length, full.getContentLengthLong());
        assertArrayEquals(replacement, full.getContentAsByteArray());
        assertEquals(200, serve(file, "GET", null, oldEtag).getStatus());

        MockHttpServletResponse range = serve(file, "GET", "bytes=3-", null);
        assertEquals(206, range.getStatus());
        assertEquals("bytes 3-4/5", range.getHeader("Content-Range"));
        assertArrayEquals(new byte[] {6, 7}, range.getContentAsByteArray());

        MockHttpServletRequest request = new MockHttpServletRequest("GET", file.getVirtualPath());
        request.addHeader("Range", "bytes=3-");
        request.addHeader("If-Range", oldEtag);
        MockHttpServletResponse fallback = new MockHttpServletResponse();
        MultipartFileSender.fromFile(file).with(request).with(fallback).serveResource();
        assertEquals(200, fallback.getStatus());
        assertEquals(full.getHeader("ETag"), fallback.getHeader("ETag"));
        assertArrayEquals(replacement, fallback.getContentAsByteArray());
    }

    /** An overwrite between two ranges must stop the response before the second object's bytes are sent. */
    @Test
    void rejectsReplacementBetweenRanges() throws Exception {
        IwcmFile file = spy(new IwcmFile(directory, "ranges.txt"));
        write(file, "abcdef".getBytes(StandardCharsets.UTF_8));
        doAnswer(call -> {
            write(file, "UVWXYZ".getBytes(StandardCharsets.UTF_8));
            return call.callRealMethod();
        }).when(file).openS3Object(eq(3L), eq(3L), anyString());

        MockHttpServletRequest request = new MockHttpServletRequest("GET", file.getVirtualPath());
        request.addHeader("Range", "bytes=0-2,3-5");
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertThrows(IOException.class, () -> MultipartFileSender.fromFile(file).with(request).with(response).serveResource());
        assertTrue(response.getContentAsString().contains("abc"));
        assertFalse(response.getContentAsString().contains("XYZ"));
    }

    /** Two domains share one object until external directories are enabled. Open streams retain their prefix. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void mapsTheSamePathAcrossDomains(boolean externalDirs) throws Exception {
        sk.iway.iwcm.RequestBean previousRequest = sk.iway.iwcm.SetCharacterEncodingFilter.getCurrentRequestBean();
        Constants.setBoolean("multiDomainEnabled", true);
        Constants.setBoolean("enableStaticFilesExternalDir", externalDirs);
        try {
            sk.iway.iwcm.RequestBean request = new sk.iway.iwcm.RequestBean();
            request.setDomain("www.autotest-a.example");
            sk.iway.iwcm.SetCharacterEncodingFilter.setCurrentRequestBean(request);
            IwcmFile first = IwcmFile.fromVirtualPath(directory.getVirtualPath());
            additionalDirectories.add(first);
            first.mkdirs();
            IwcmFile original = new IwcmFile(first, "same.txt");
            IwcmOutputStream pending = new IwcmOutputStream(original);
            pending.write(new byte[] {1});
            IwcmFile shared = IwcmFile.fromVirtualPath("/shared/" + directory.getName());
            additionalDirectories.add(shared);
            shared.mkdirs();
            write(new IwcmFile(shared, "common.txt"), new byte[] {7});
            request.setDomain("autotest-b.example");
            IwcmFile second = IwcmFile.fromVirtualPath(directory.getVirtualPath());
            additionalDirectories.add(second);
            second.mkdirs();
            write(new IwcmFile(second, "same.txt"), new byte[] {2});
            pending.close();
            assertArrayEquals(new byte[] {1}, read(first.listFiles()[0]));
            assertArrayEquals(externalDirs ? new byte[] {2} : new byte[] {1}, read(new IwcmFile(second, "same.txt")));
            assertArrayEquals(new byte[] {7}, read(IwcmFile.fromVirtualPath(shared.getVirtualPath() + "/common.txt")));
            sk.iway.iwcm.SetCharacterEncodingFilter.setCurrentRequestBean(null);
            assertArrayEquals(new byte[] {1}, read(new IwcmFile(first, "same.txt")));
            if (externalDirs) {
                assertThrows(IllegalStateException.class, () -> IwcmFile.fromVirtualPath(original.getVirtualPath()));
            } else {
                assertArrayEquals(new byte[] {1}, read(IwcmFile.fromVirtualPath(original.getVirtualPath())));
            }
        } finally {
            sk.iway.iwcm.SetCharacterEncodingFilter.setCurrentRequestBean(previousRequest);
            Constants.setBoolean("multiDomainEnabled", false);
        }
    }

    /** Permission and bucket errors remain errors, even when stale local bytes exist. */
    @Test
    void storageFailuresNeverFallBackToDisk() throws Exception {
        IwcmFile target = new IwcmFile(directory, "stale.txt");
        Files.createDirectories(Path.of(target.getPath()).getParent());
        Files.writeString(Path.of(target.getPath()), "stale local data");
        assertFalse(target.exists());
        assertThrows(FileNotFoundException.class, () -> new IwcmInputStream(target));
        S3Storage denied = new S3Storage(MinioClient.builder().endpoint(Constants.getString("s3Url"))
                .region("us-east-1").credentials("invalid-autotest-key", "invalid-autotest-secret").build(), bucket, 0, 0);
        assertThrows(java.io.UncheckedIOException.class, () -> denied.metadata(key(target)));
        S3Storage missingBucket = new S3Storage(client, "autotest-missing-" + UUID.randomUUID(), 0, 0);
        assertThrows(java.io.UncheckedIOException.class, () -> missingBucket.list("defaulthost/files"));
        assertThrows(IOException.class, () -> missingBucket.open(key(target)));
        assertEquals("stale local data", Files.readString(Path.of(target.getPath())));
    }

    /** File ancestors and directory targets must never become ambiguous S3 prefixes. */
    @Test
    void rejectsFileDirectoryConflicts() throws Exception {
        IwcmFile parentFile = new IwcmFile(directory, "parent");
        assertTrue(parentFile.createNewFile());
        assertFalse(parentFile.createNewFile());
        IwcmFile nested = new IwcmFile(parentFile, "child.txt");
        assertThrows(IOException.class, () -> write(nested, new byte[] {3}));
        assertFalse(nested.exists());
        assertTrue(parentFile.isFile());
        assertThrows(IOException.class, () -> write(directory, new byte[] {4}));
        assertTrue(directory.isDirectory());
    }

    /** Multipart writes exceed the SDK part size without loading the file into one heap buffer. */
    @Test
    void streamsLargeMultipartObject() throws Exception {
        IwcmFile large = new IwcmFile(directory, "large.bin");
        byte[] block = new byte[1024 * 1024];
        new java.util.Random(42).nextBytes(block);
        java.security.MessageDigest expected = java.security.MessageDigest.getInstance("SHA-256");
        try (IwcmOutputStream out = new IwcmOutputStream(large)) {
            for (int i = 0; i < 18; i++) { out.write(block); expected.update(block); }
        }
        assertEquals(18L * block.length, large.length());
        java.security.MessageDigest actual = java.security.MessageDigest.getInstance("SHA-256");
        try (InputStream in = new IwcmInputStream(large)) {
            int count;
            while ((count = in.read(block)) != -1) actual.update(block, 0, count);
        }
        assertArrayEquals(expected.digest(), actual.digest());
    }

    /** The administrative endpoint publishes only the final chunk and supports replacement modes. */
    @Test
    void uploadsChunksAndMultipleFilesThroughAdminServlet() throws Exception {
        org.springframework.mock.web.MockHttpSession session = adminSession();
        String name = "autotest-document.pdf";
        for (int i = 0; i < 3; i++) {
            org.json.JSONObject result = upload(session, directory, name, new byte[] {(byte)i}, i, 3, "overwrite", false);
            assertTrue(result.getBoolean("success"), result.toString());
            assertEquals(i == 2, new IwcmFile(directory, name).exists());
        }
        assertArrayEquals(new byte[] {0, 1, 2}, read(new IwcmFile(directory, name)));
        assertTrue(upload(session, directory, name, new byte[] {4}, 0, 1, "keepboth", false).getBoolean("success"));
        assertEquals(2, directory.listFiles().length);
        assertTrue(upload(session, directory, "autotest-second.pdf", new byte[0], 0, 1, "overwrite", false).getBoolean("success"));
        assertEquals(0, new IwcmFile(directory, "autotest-second.pdf").length());
        org.json.JSONObject denied = upload(new org.springframework.mock.web.MockHttpSession(), directory, "forbidden.pdf", new byte[] {9}, 0, 1, "overwrite", false);
        assertFalse(denied.getBoolean("success"));
        assertFalse(new IwcmFile(directory, "forbidden.pdf").exists());
    }

    /** A conflict processes the new object once on success and leaves the old one alone on write failure. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void processesConflictOnlyAfterSuccessfulMove(boolean rejectWrite) throws Exception {
        IwcmFile file = new IwcmFile(directory, "document.txt");
        write(file, new byte[] {1});
        var session = adminSession();
        var pending = upload(session, directory, file.getName(), new byte[] {2}, 0, 1, "", false);
        assertTrue(pending.getBoolean("exists"));
        String uploadKey = pending.getString("key");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/upload/overwrite");
        request.setSession(session);
        S3Storage storage = spy(S3Storage.getInstance());
        try (var s3 = mockStatic(S3Storage.class, CALLS_REAL_METHODS); var gallery = mockStatic(GalleryDB.class)) {
            s3.when(S3Storage::getInstance).thenReturn(storage);
            if (rejectWrite) doThrow(new IOException("Write denied")).when(storage).upload(eq(key(file)), any(Path.class));

            var result = new org.json.JSONObject(new AdminUploadController().overwrite(uploadKey,
                    directory.getVirtualPath(), file.getName(), "file", request));
            assertEquals(!rejectWrite, result.getBoolean("success"), result.toString());
            if (rejectWrite) assertEquals("multiple_files_upload.upload_error", result.getString("error"));
            gallery.verify(() -> GalleryDB.applyWatermarkOnUpload(any()), times(rejectWrite ? 0 : 1));
            assertArrayEquals(rejectWrite ? new byte[] {1} : new byte[] {2}, read(file));
        } finally {
            AdminUploadServlet.deleteTempFile(uploadKey);
        }
    }

    /** Image-editor saves and gallery resizing use S3 originals and thumbnails independently of database metadata and indexing. */
    @Test
    void uploadsEditsAndResizesGalleryImage() throws Exception {
        for (String setting : new String[] {"imageAlwaysCreateGalleryBean", "galleryWatermarkApplyOnUpload", "galleryConvertCmykToRgb"}) {
            previous.put(setting, Constants.getString(setting));
            Constants.setBoolean(setting, false);
        }
        IwcmFile images = IwcmFile.fromVirtualPath("/images/" + directory.getName());
        additionalDirectories.add(images);
        images.mkdirs();
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        assertTrue(javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(80, 60, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", bytes));
        org.json.JSONObject result;
        try (var indexer = mockStatic(sk.iway.iwcm.findexer.FileIndexer.class)) {
            result = upload(adminSession(), images, "autotest-image.png", java.util.Base64.getEncoder().encode(bytes.toByteArray()), 0, 1, "overwrite", true);
        }
        assertTrue(result.getBoolean("success"), result.toString());
        IwcmFile original = new IwcmFile(images, "autotest-image.png");
        assertArrayEquals(bytes.toByteArray(), read(original));
        IwcmFile thumbnail = new IwcmFile(images, "s_autotest-image.png");
        try (var metadata = mockStatic(sk.iway.iwcm.gallery.GalleryDB.class, CALLS_REAL_METHODS)) {
            metadata.when(() -> sk.iway.iwcm.gallery.GalleryDB.setImage(images.getVirtualPath(), original.getName())).thenReturn(1);
            assertEquals(0, sk.iway.iwcm.gallery.GalleryDB.resizePicture(original.getPath(), thumbnail.getPath(), 40, 30, "A"));
        }
        try (InputStream in = new IwcmInputStream(thumbnail)) {
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(in);
            assertEquals(40, image.getWidth());
            assertEquals(30, image.getHeight());
        }
        assertFalse(Files.exists(Path.of(thumbnail.getPath())));
        IwcmFile thumbCache = IwcmFile.fromVirtualPath("/WEB-INF/imgcache/images/" + directory.getName());
        additionalDirectories.add(thumbCache);
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/thumb" + original.getVirtualPath());
            request.setSession(adminSession());
            request.addParameter("w", "40");
            request.addParameter("h", "30");
            MockHttpServletResponse response = new MockHttpServletResponse();
            sk.iway.iwcm.editor.ThumbServlet.getThumbImage(original.getVirtualPath(), request, response);
            assertEquals(200, response.getStatus());
            assertEquals(40, javax.imageio.ImageIO.read(new ByteArrayInputStream(response.getContentAsByteArray())).getWidth());
        }
        assertTrue(thumbCache.exists());
        assertFalse(upload(adminSession(), images, "autotest-image.png", "invalid!base64".getBytes(StandardCharsets.UTF_8), 0, 1, "overwrite", true).getBoolean("success"));
        assertArrayEquals(bytes.toByteArray(), read(original));
    }

    /** Public XHR uploads keep temporary chunks local and publish form attachments to S3. */
    @Test
    void movesXhrFormAttachmentIntoS3() throws Exception {
        IwcmFile formDirectory = IwcmFile.fromVirtualPath("/WEB-INF/formfiles/" + directory.getName());
        additionalDirectories.add(formDirectory);
        formDirectory.mkdirs();
        var service = new sk.iway.iwcm.components.upload.XhrFileUploadService() {
            @Override public sk.iway.iwcm.components.upload.XhrFileUploadResponse processUpload(jakarta.servlet.http.HttpServletRequest request) {
                return super.processUpload(request);
            }
        };
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/xhr-upload/");
        request.addPart(new org.springframework.mock.web.MockPart("file", "autotest-document.pdf", new byte[] {8, 9}));
        try (var events = org.mockito.Mockito.mockStatic(sk.iway.iwcm.system.spring.events.WebjetEventPublisher.class)) {
            var response = service.processUpload(request);
            assertTrue(response.isSuccess(), response.getError());
            String fileKey = response.getKey().get(0);
            String temporary = service.getTempFilePath(fileKey);
            assertTrue(Files.exists(Path.of(temporary)));
            String savedName = service.moveFile(fileKey, formDirectory.getPath() + "/");
            assertNotNull(savedName);
            assertFalse(Files.exists(Path.of(temporary)));
            IwcmFile attachment = new IwcmFile(formDirectory, savedName);
            assertArrayEquals(new byte[] {8, 9}, read(attachment));

            MimeMultipart parts = new MimeMultipart();
            FormMailAction.attFile(attachment, parts, "UTF-8");
            SendMail.attFile(attachment.getVirtualPath(), savedName, parts);
            Session session = Session.getInstance(new java.util.Properties());
            MimeMessage message = new MimeMessage(session);
            message.setContent(parts);
            ByteArrayOutputStream eml = new ByteArrayOutputStream();
            message.writeTo(eml);
            MimeMessage received = new MimeMessage(session, new ByteArrayInputStream(eml.toByteArray()));
            MimeMultipart receivedParts = (MimeMultipart) received.getContent();
            assertEquals(2, receivedParts.getCount());
            for (int i = 0; i < receivedParts.getCount(); i++) {
                assertEquals(savedName, receivedParts.getBodyPart(i).getFileName());
                try (InputStream content = receivedParts.getBodyPart(i).getInputStream()) {
                    assertArrayEquals(new byte[] {8, 9}, content.readAllBytes());
                }
            }
        }
    }

    /** A root-relative image stored only in S3 is embedded in the serialized HTML email. */
    @Test
    void embedsS3ImageInHtmlEmail() throws Exception {
        IwcmFile images = IwcmFile.fromVirtualPath("/images/" + directory.getName());
        additionalDirectories.add(images);
        IwcmFile logo = new IwcmFile(images, "logo.png");
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        assertTrue(javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", png));
        write(logo, png.toByteArray());
        assertFalse(Files.exists(Path.of(logo.getPath())));

        Map.of("sendMailSaveEmail", "true", "sendMailSaveEmailPath", "/mail", "dmailDisableInlineImages", "false")
                .forEach((key, value) -> { previous.put(key, Constants.getString(key)); Constants.setString(key, value); });
        MailHelper mail = new MailHelper().setFromName("WebJET").setFromEmail("sender@example.invalid")
                .setToEmail("recipient@example.invalid").setSubject("Logo").setBaseHref("https://example.invalid")
                .setMessage("<p>Our logo</p><img src=\"" + logo.getVirtualPath() + "\">")
                .setSendLaterWhenException(false).setWriteToAuditLog(false);
        try (var audit = mockStatic(sk.iway.iwcm.Adminlog.class)) {
            var result = mail.sendCapturingException();
            assertNull(result.getSecond());
            assertTrue(result.getFirst());
        }

        try (var files = Files.list(webroot.resolve("mail"));
                InputStream eml = Files.newInputStream(files.findFirst().orElseThrow())) {
            MimeMessage received = new MimeMessage(Session.getInstance(new java.util.Properties()), eml);
            MimeMultipart mixed = (MimeMultipart) received.getContent();
            MimeMultipart alternatives = (MimeMultipart) mixed.getBodyPart(0).getContent();
            MimeMultipart related = (MimeMultipart) alternatives.getBodyPart(alternatives.getCount() - 1).getContent();
            String html = (String) related.getBodyPart(0).getContent();
            String src = Jsoup.parse(html).selectFirst("img").attr("src");
            assertTrue(src.startsWith("cid:"), html);
            var image = related.getBodyPart("<" + src.substring(4) + ">");
            assertNotNull(image);
            assertEquals("inline", image.getDisposition());
            assertTrue(image.isMimeType("image/png"));
            try (InputStream content = image.getInputStream()) {
                assertArrayEquals(png.toByteArray(), content.readAllBytes());
            }
        }
    }

    /** A generated form PDF is readable through the administration download on S3. */
    @Test
    void downloadsGeneratedFormPdf() throws Exception {
        int formId = java.util.concurrent.ThreadLocalRandom.current().nextInt(1_000_000_000, Integer.MAX_VALUE);
        IwcmFile pdf = IwcmFile.fromVirtualPath(FormMailAction.FORM_FILE_DIR + formId + "_pdf.pdf");
        assertFalse(pdf.exists());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(adminSession());
        try {
            String html = "<html><body>Submitted answer</body></html>";
            assertFalse(FormMailAction.saveFormAsPdf(html, formId, request).isEmpty());
            assertTrue(pdf.isFile());
            assertFalse(Files.exists(Path.of(pdf.getPath())));

            MockHttpServletResponse response = new MockHttpServletResponse();
            try (var formLookup = mockConstruction(sk.iway.iwcm.database.SimpleQuery.class)) {
                new FormsService<>(null, null, null, null).downloadAttachment(pdf.getName(), request, response);
            }
            assertArrayEquals(read(pdf), response.getContentAsByteArray());
            try (var document = org.apache.pdfbox.Loader.loadPDF(response.getContentAsByteArray())) {
                assertTrue(new org.apache.pdfbox.text.PDFTextStripper().getText(document).contains("Submitted answer"));
            }
            assertEquals("", FormMailAction.saveFormAsPdf("", formId, request));
            assertArrayEquals(response.getContentAsByteArray(), read(pdf));
        } finally {
            if (pdf.exists()) {
                assertTrue(pdf.delete());
            }
        }
    }

    private org.springframework.mock.web.MockHttpSession adminSession() {
        sk.iway.iwcm.Identity user = new sk.iway.iwcm.Identity();
        user.setAdmin(true);
        user.setWritableFolders("*");
        org.springframework.mock.web.MockHttpSession session = new org.springframework.mock.web.MockHttpSession();
        session.setAttribute(Constants.USER_KEY, user);
        return session;
    }

    private org.json.JSONObject upload(org.springframework.mock.web.MockHttpSession session, IwcmFile folder, String name,
            byte[] bytes, int chunk, int chunks, String overwrite, boolean image) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/upload/chunk");
        request.setSession(session);
        request.addParameter("name", name);
        request.addParameter("uploadType", image ? "image" : "file");
        request.addParameter("destinationFolder", folder.getVirtualPath() + "/");
        request.addParameter("writeDirectlyToDestination", "true");
        request.addParameter("overwriteMode", overwrite);
        request.addParameter("dztotalfilesize", Integer.toString(bytes.length));
        request.addParameter("chunk", Integer.toString(chunk));
        request.addParameter("chunks", Integer.toString(chunks));
        if (image) request.addParameter("encoding", "base64");
        request.addPart(new org.springframework.mock.web.MockPart("file", name, bytes));
        MockHttpServletResponse response = new MockHttpServletResponse();
        new sk.iway.iwcm.admin.upload.AdminUploadServlet().service(request, response);
        return new org.json.JSONObject(response.getContentAsString(StandardCharsets.UTF_8));
    }

    private MockHttpServletResponse serve(IwcmFile file, String method, String range, String etag) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, file.getVirtualPath());
        if (range != null) request.addHeader("Range", range);
        if (etag != null) request.addHeader("If-None-Match", etag);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MultipartFileSender.fromFile(file).with(request).with(response).serveResource();
        return response;
    }

    private static void write(IwcmFile file, byte[] bytes) throws IOException {
        try (IwcmOutputStream output = new IwcmOutputStream(file)) { output.write(bytes); }
    }

    private static byte[] read(IwcmFile file) throws IOException {
        try (IwcmInputStream input = new IwcmInputStream(file)) { return input.readAllBytes(); }
    }

    private static String key(IwcmFile file) { return "defaulthost" + file.getVirtualPath(); }
    private static String env(String name, String fallback) { return System.getenv().getOrDefault(name, fallback); }
}
