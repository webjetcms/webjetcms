package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.FileBean;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PkeyGenerator;
import sk.iway.iwcm.components.media.MediaRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.editor.DocNoteDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.stripes.SyncArchiveActionBean;
import sk.iway.iwcm.stripes.SyncDirAction;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.system.jpa.WebJETPersistenceProvider;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.utils.Pair;
import sk.iway.spirit.model.Media;
import sk.iway.spirit.model.MediaGroupBean;

/** Exercises the folder ZIP and the overwrite step against the same rollback-only database fixture. */
class ExportMediaRoundTripTest extends BaseWebjetTest {
    private static LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;

    @BeforeAll
    static void openFactory() {
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setPersistenceUnitName("export-media");
        factory.setPersistenceProvider(new WebJETPersistenceProvider());
        factory.setDataSource(DBPool.getInstance().getDataSource("iwcm"));
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(Media.class.getName(), MediaGroupBean.class.getName()));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "none",
                "eclipselink.session.customizer", "sk.iway.webjet.v9.JpaSessionCustomizer"));
        factory.afterPropertiesSet();
    }

    @AfterAll
    static void closeFactory() {
        factory.destroy();
    }

    @BeforeEach
    void openTransaction() {
        em = factory.getObject().createEntityManager();
        em.getTransaction().begin();
    }

    @AfterEach
    void rollBackChanges() {
        em.getTransaction().rollback();
        em.close();
    }

    @ParameterizedTest
    @CsvSource({"true, false, standard", "false, true, standard", "false, false, external", "true, true, cloud", "false, true, external"})
    void restoresOnlyTheSelectedDomainsAttachments(boolean fastLoading, boolean exportCopy, String mode, @TempDir Path root, @TempDir Path storage) throws Exception {
        int folderId = nextId("SELECT MAX(group_id) FROM groups");
        int targetFolderId = folderId + 2;
        boolean separateDomains = !"standard".equals(mode);
        int sourceDomainId = separateDomains ? 71 : 1;
        int targetDomainId = separateDomains ? 92 : 1;
        int master = Math.max(nextId("SELECT MAX(doc_id) FROM documents"), nextId("SELECT MAX(doc_id) FROM multigroup_mapping"));
        int selectedPage = exportCopy ? master + 1 : master;
        int localMaster = master + 2;
        int localCopy = master + 3;
        addPage(master, exportCopy ? folderId + 1 : folderId);
        if (exportCopy) {
            addPage(selectedPage, folderId);
            addMapping(selectedPage, master);
            addMapping(localCopy, localMaster);
        }
        int id = nextId("SELECT MAX(media_id) FROM media");
        addMedia(id, master, sourceDomainId, "documents", "first.pdf", "First");
        addMedia(id + 1, master, sourceDomainId, "documents", "second.pdf", "Second");
        addMedia(id + 2, master, sourceDomainId, "planned_documents", "draft.pdf", "Draft");
        addMedia(id + 3, localMaster, targetDomainId, "documents", "first.pdf", "Old first");
        if (!separateDomains) addMedia(id + 4, localMaster, targetDomainId, "documents", "second.pdf", "Old second");
        addMedia(id + 5, master, 83, "documents", "foreign.pdf", "Other domain");
        addMedia(id + 6, localMaster, 83, "documents", "foreign.pdf", "Keep this attachment");
        addMedia(id + 7, localMaster, 83, "documents", "second.pdf", "Keep this title");
        addMedia(id + 8, localMaster, targetDomainId, "documents", "removed.pdf", "Remove on restore");
        int groupId = nextId("SELECT MAX(media_group_id) FROM media_groups");
        em.createNativeQuery("INSERT INTO media_groups (media_group_id, media_group_name) VALUES (?, 'Downloads')")
                .setParameter(1, groupId).executeUpdate();
        em.createNativeQuery("INSERT INTO media_group_to_media (media_group_id, media_id) VALUES (?, ?)")
                .setParameter(1, groupId).setParameter(2, id).executeUpdate();
        Files.createDirectory(root.resolve("files"));
        for (String file : List.of("first.pdf", "second.pdf", "draft.pdf", "foreign.pdf")) {
            Files.writeString(root.resolve("files").resolve(file), file);
        }

        // Keep the export queries and the import repository inside the fixture transaction.
        var jdbc = new SingleConnectionDataSource(em.unwrap(Connection.class), true);
        var daoManager = mock(EntityManager.class, delegatesTo(em));
        doNothing().when(daoManager).close();
        var servletContext = new MockServletContext(root.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        Identity admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.isEnabledItem("cmp_sync")).thenReturn(true);
        request.getSession().setAttribute(Constants.USER_KEY, admin);
        var folder = new GroupDetails();
        folder.setGroupId(folderId);
        GroupsDB cache = mock(GroupsDB.class);
        when(cache.getGroup(folderId)).thenReturn(folder);
        when(cache.getGroupsTree(folderId, true, true)).thenReturn(new ArrayList<>(List.of(folder)));

        when(cache.getDomain(folderId)).thenReturn("source.example");
        when(cache.getDomain(targetFolderId)).thenReturn("target.example");

        var docCache = mock(DocDB.class);
        when(docCache.getPerexGroups()).thenReturn(new ArrayList<>());
        when(docCache.getDocLink(anyInt(), any(), isNull())).thenReturn("/");
        try (var spring = new StaticApplicationContext();
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var domains = mockStatic(CloudToolsForCore.class, CALLS_REAL_METHODS);
             var pool = mockStatic(DBPool.class);
             var jpa = mockStatic(JpaTools.class);
             var keys = mockStatic(PkeyGenerator.class);
             var groups = mockStatic(GroupsDB.class);
             var users = mockStatic(UserGroupsDB.class, RETURNS_DEEP_STUBS);
             var docs = mockStatic(DocDB.class, call -> "getInstance".equals(call.getMethod().getName()) ? docCache : call.callRealMethod());
             var gallery = mockStatic(GalleryDB.class);
             var templates = mockStatic(TemplatesDB.class, RETURNS_DEEP_STUBS);
             var notes = mockStatic(DocNoteDB.class, RETURNS_DEEP_STUBS);
             var audit = mockStatic(Adminlog.class)) {
            spring.getBeanFactory().registerSingleton("mediaRepository", new JpaRepositoryFactory(em).getRepository(MediaRepository.class));
            servletContext.setAttribute("springContext", spring);
            config.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(storage.toString());
            domains.when(CloudToolsForCore::getDomainId).thenReturn(sourceDomainId);
            domains.when(CloudToolsForCore::getDomainName).thenReturn("source.example");
            groups.when(() -> GroupsDB.isGroupEditable(admin, folderId)).thenReturn(true);
            config.when(Constants::getServletContext).thenReturn(servletContext);
            config.when(() -> Constants.getBoolean("galleryUseFastLoading")).thenReturn(fastLoading);
            config.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn("external".equals(mode));
            if ("cloud".equals(mode)) {
                config.when(() -> Constants.getString("wjVersion")).thenReturn("M");
                config.when(Constants::getInstallName).thenReturn("cloud");
                Path backup = Files.createDirectories(root.resolve("files/protected/backup/" + folderId));
                Files.writeString(backup.resolve("cloud-" + LocalDate.now() + "-" + folderId + ".zip"), "old unscoped export");
            }
            keys.when(() -> PkeyGenerator.getNextValue("media")).thenReturn(id + 9);
            groups.when(() -> GroupsDB.getDomainId("source.example")).thenReturn(sourceDomainId);
            groups.when(() -> GroupsDB.getDomainId("target.example")).thenReturn(targetDomainId);
            pool.when(DBPool::getConnection).thenAnswer(call -> jdbc.getConnection());
            pool.when(DBPool::getConnectionReadUncommited).thenAnswer(call -> jdbc.getConnection());
            pool.when(() -> DBPool.getConnection("iwcm")).thenAnswer(call -> jdbc.getConnection());
            jpa.when(JpaTools::getEntityManager).thenReturn(daoManager);
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            var mediaGroup = em.find(MediaGroupBean.class, (long) groupId);
            jpa.when(() -> JpaTools.findFirstByProperties(eq(MediaGroupBean.class), any(Pair[].class)))
                    .thenReturn(mediaGroup);
            users.when(() -> UserGroupsDB.getInstance().getUserGroups()).thenReturn(new ArrayList<>());
            templates.when(() -> TemplatesDB.getInstance().getTemplates()).thenReturn(new ArrayList<>());
            notes.when(() -> DocNoteDB.getInstance().getCurrentDocNotes()).thenReturn(new ArrayList<>());

            ExportManager.create(request, request.getSession()).exportGroup(folderId);
            String link = (String) request.getAttribute("zipfile");
            String exportId = link.substring(link.indexOf("?exportId=") + "?exportId=".length());
            Path archive = SyncExportStorage.findArchive(admin, exportId).path();
            assertTrue(archive.startsWith(storage));
            domains.when(CloudToolsForCore::getDomainId).thenReturn(targetDomainId);
            domains.when(CloudToolsForCore::getDomainName).thenReturn("target.example");
            when(cache.getGroup(targetFolderId)).thenReturn(new GroupDetails());
            groups.when(() -> GroupsDB.isGroupEditable(admin, targetFolderId)).thenReturn(true);
            request.setParameter("localGroupId", Integer.toString(targetFolderId));
            var upload = new SyncArchiveActionBean();
            var uploadContext = new ActionBeanContext();
            uploadContext.setRequest(request);
            upload.setContext(uploadContext);
            upload.setArchive(new FileBean(archive.toFile(), "application/zip", "pages.zip"));
            upload.sync();
            String importId = (String) request.getAttribute("importId");
            Path workspace = SyncImportStorage.findDirectory(admin, targetFolderId, importId);
            assertNotNull(workspace);
            assertEquals(storage.toRealPath(), workspace.getParent());
            Path content = workspace.resolve("content");
            try (var files = Files.list(content)) {
                assertEquals(List.of("0000_first.pdf", "0001_second.pdf"), files.map(f -> f.getFileName().toString()).sorted().toList());
            }
            assertEquals("first.pdf", Files.readString(content.resolve("0000_first.pdf")));
            assertEquals("second.pdf", Files.readString(content.resolve("0001_second.pdf")));
            request.setParameter("importId", importId);
            var preview = importAction(request, targetFolderId);
            preview.btnLoadData();
            assertNull(request.getAttribute("errorText"));
            assertEquals(2, preview.getRemoteContentFiles().size());

            Files.writeString(root.resolve("files/first.pdf"), "old attachment");
            Files.writeString(root.resolve("files/second.pdf"), "keep this attachment");
            request.setParameter("file_options", "file_0,");
            var sync = importAction(request, targetFolderId);
            sync.btnSync();
            assertNull(request.getAttribute("errorText"));
            assertEquals("first.pdf", Files.readString(root.resolve("files/first.pdf")));
            assertEquals("keep this attachment", Files.readString(root.resolve("files/second.pdf")));
            restorePageMedia(sync, selectedPage, exportCopy ? localCopy : localMaster, targetFolderId);
            em.flush();
            assertEquals(List.of("First", "Second"), em.createNativeQuery(
                    "SELECT media_title_sk FROM media WHERE media_fk_id=? AND media_fk_table_name='documents' AND domain_id=? ORDER BY media_id")
                    .setParameter(1, localMaster).setParameter(2, targetDomainId).getResultList());
            assertEquals(List.of("Keep this attachment", "Keep this title"), em.createNativeQuery(
                    "SELECT media_title_sk FROM media WHERE media_fk_id=? AND domain_id=83 ORDER BY media_id")
                    .setParameter(1, localMaster).getResultList());
            assertEquals(groupId, ((Number) em.createNativeQuery("SELECT media_group_id FROM media_group_to_media WHERE media_id=?")
                    .setParameter(1, id + 3).getSingleResult()).intValue());
        }
    }

    private SyncDirAction importAction(MockHttpServletRequest request, int targetFolderId) {
        var action = new SyncDirAction();
        var context = new ActionBeanContext();
        context.setRequest(request);
        context.setResponse(new MockHttpServletResponse());
        action.setContext(context);
        action.setLocalGroupId(targetFolderId);
        action.setRemoteGroupId(targetFolderId);
        return action;
    }

    private void restorePageMedia(SyncDirAction action, int selectedPage, int targetPage, int targetFolderId) {
        List<Media> manifest = action.getRemoteMedia();
        assertEquals(List.of("/files/first.pdf", "/files/second.pdf"), manifest.stream().map(Media::getMediaLink).toList());
        assertTrue(manifest.stream().allMatch(item -> item.getMediaFkId() == selectedPage));
        assertEquals("Downloads", manifest.get(0).getGroups().get(0).getMediaGroupName());
        DocDetails remote = new DocDetails();
        remote.setDocId(selectedPage);
        EditorForm local = new EditorForm();
        local.setDocId(targetPage);
        local.setGroupId(targetFolderId);
        ReflectionTestUtils.invokeMethod(action, "syncMedia", remote, local);
    }

    private void addPage(int pageId, int folderId) {
        em.createNativeQuery("INSERT INTO documents (doc_id, group_id, title, data, data_asc, navbar, external_link) " +
                "VALUES (?, ?, 'Attachments', 'Files', 'Files', 'Files', '/')")
                .setParameter(1, pageId).setParameter(2, folderId).executeUpdate();
    }

    private void addMapping(int copy, int master) {
        em.createNativeQuery("INSERT INTO multigroup_mapping (doc_id, master_id) VALUES (?, ?)")
                .setParameter(1, copy).setParameter(2, master).executeUpdate();
    }

    private int nextId(String sql) {
        Number max = (Number) em.createNativeQuery(sql).getSingleResult();
        return max == null ? 1 : max.intValue() + 1;
    }

    private void addMedia(int id, int owner, int domainId, String table, String filename, String title) {
        em.createNativeQuery("INSERT INTO media (media_id, media_fk_id, media_fk_table_name, media_link, media_title_sk, domain_id) " +
                "VALUES (?, ?, ?, ?, ?, ?)").setParameter(1, id).setParameter(2, owner).setParameter(3, table)
                .setParameter(4, "/files/" + filename).setParameter(5, title).setParameter(6, domainId).executeUpdate();
    }
}
