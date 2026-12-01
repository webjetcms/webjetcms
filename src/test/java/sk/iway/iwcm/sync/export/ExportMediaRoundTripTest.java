package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import net.sourceforge.stripes.action.ActionBeanContext;
import org.eclipse.persistence.jpa.JpaEntityManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.editor.DocNoteDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.gallery.GalleryDB;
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
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "none"));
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
    @CsvSource({"true, false", "true, true", "false, false", "false, true"})
    void restoresBothAttachments(boolean fastLoading, boolean exportCopy, @TempDir Path root) throws Exception {
        int folderId = nextId("SELECT MAX(group_id) FROM groups");
        int master = nextId("SELECT MAX(doc_id) FROM documents");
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
        addMedia(id, master, "documents", "first.pdf", "First");
        addMedia(id + 1, master, "documents", "second.pdf", "Second");
        addMedia(id + 2, master, "planned_documents", "draft.pdf", "Draft");
        addMedia(id + 3, localMaster, "documents", "first.pdf", "Old first");
        addMedia(id + 4, localMaster, "documents", "second.pdf", "Old second");
        int groupId = nextId("SELECT MAX(media_group_id) FROM media_groups");
        em.createNativeQuery("INSERT INTO media_groups (media_group_id, media_group_name) VALUES (?, 'Downloads')")
                .setParameter(1, groupId).executeUpdate();
        em.createNativeQuery("INSERT INTO media_group_to_media (media_group_id, media_id) VALUES (?, ?)")
                .setParameter(1, groupId).setParameter(2, id).executeUpdate();
        Files.createDirectory(root.resolve("files"));
        for (String file : List.of("first.pdf", "second.pdf", "draft.pdf")) {
            Files.writeString(root.resolve("files").resolve(file), file);
        }

        // Keep JDBC and legacy DAO work inside the fixture transaction.
        var jdbc = new SingleConnectionDataSource(em.unwrap(Connection.class), true);
        var daoManager = mock(JpaEntityManager.class, delegatesTo(em.unwrap(JpaEntityManager.class)));
        doNothing().when(daoManager).close();
        doReturn(mock(EntityTransaction.class)).when(daoManager).getTransaction();
        var servletContext = new MockServletContext(root.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        request.getSession().setAttribute(Constants.USER_KEY, new Identity());
        var folder = new GroupDetails();
        folder.setGroupId(folderId);
        GroupsDB cache = mock(GroupsDB.class);
        when(cache.getGroupsTree(folderId, true, true)).thenReturn(new ArrayList<>(List.of(folder)));

        var docCache = mock(DocDB.class);
        when(docCache.getDocLink(anyInt(), any(), isNull())).thenReturn("/");
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var pool = mockStatic(DBPool.class);
             var jpa = mockStatic(JpaTools.class);
             var groups = mockStatic(GroupsDB.class);
             var users = mockStatic(UserGroupsDB.class, RETURNS_DEEP_STUBS);
             var docs = mockStatic(DocDB.class, call -> "getInstance".equals(call.getMethod().getName()) ? docCache : call.callRealMethod());
             var gallery = mockStatic(GalleryDB.class);
             var templates = mockStatic(TemplatesDB.class, RETURNS_DEEP_STUBS);
             var notes = mockStatic(DocNoteDB.class, RETURNS_DEEP_STUBS);
             var audit = mockStatic(Adminlog.class)) {
            config.when(Constants::getServletContext).thenReturn(servletContext);
            config.when(() -> Constants.getBoolean("galleryUseFastLoading")).thenReturn(fastLoading);
            pool.when(DBPool::getConnectionReadUncommited).thenAnswer(call -> jdbc.getConnection());
            pool.when(() -> DBPool.getConnection("iwcm")).thenAnswer(call -> jdbc.getConnection());
            jpa.when(JpaTools::getEntityManager).thenReturn(daoManager);
            jpa.when(JpaTools::getEclipseLinkEntityManager).thenReturn(daoManager);
            jpa.when(() -> JpaTools.getEclipseLinkEntityManager("iwcm")).thenReturn(daoManager);
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            var mediaGroup = em.find(MediaGroupBean.class, (long) groupId);
            jpa.when(() -> JpaTools.findFirstByProperties(eq(MediaGroupBean.class), any(Pair[].class)))
                    .thenReturn(mediaGroup);
            users.when(() -> UserGroupsDB.getInstance().getUserGroups()).thenReturn(new ArrayList<>());
            templates.when(() -> TemplatesDB.getInstance().getTemplates()).thenReturn(new ArrayList<>());
            notes.when(() -> DocNoteDB.getInstance().getCurrentDocNotes()).thenReturn(new ArrayList<>());

            ExportManager.create(request, request.getSession()).exportGroup(folderId);
            Path archive = root.resolve(((String) request.getAttribute("zipfile")).substring(1));
            unpackTestArchive(archive, root);
            restorePageMedia(request, selectedPage, exportCopy ? localCopy : localMaster);
            em.flush();
            assertEquals(List.of("First", "Second"), em.createNativeQuery(
                    "SELECT media_title_sk FROM media WHERE media_fk_id=? AND media_fk_table_name='documents' ORDER BY media_id")
                    .setParameter(1, localMaster).getResultList());
            assertEquals(groupId, ((Number) em.createNativeQuery("SELECT media_group_id FROM media_group_to_media WHERE media_id=?")
                    .setParameter(1, id + 3).getSingleResult()).intValue());
        }
    }

    private void unpackTestArchive(Path archive, Path root) throws Exception {
        try (var zip = new ZipFile(archive.toFile())) {
            List<String> files = zip.stream().map(entry -> entry.getName()).filter(name -> name.startsWith("content/")).toList();
            assertEquals(List.of("content/0000_first.pdf", "content/0001_second.pdf"), files);
            for (String file : files) {
                try (var input = zip.getInputStream(zip.getEntry(file))) {
                    assertEquals(file.substring(file.indexOf('_') + 1), new String(input.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
            try (var xml = zip.getInputStream(zip.getEntry("media.xml"))) {
                Files.copy(xml, root.resolve("media.xml"));
            }
        }
    }

    private void restorePageMedia(MockHttpServletRequest request, int selectedPage, int targetPage) {
        var action = new SyncDirAction();
        var context = new ActionBeanContext();
        context.setRequest(request);
        action.setContext(context);
        action.setSyncDir("/");
        List<Media> manifest = action.getRemoteMedia();
        assertEquals(List.of("/files/first.pdf", "/files/second.pdf"), manifest.stream().map(Media::getMediaLink).toList());
        assertTrue(manifest.stream().allMatch(item -> item.getMediaFkId() == selectedPage));
        assertEquals("Downloads", manifest.get(0).getGroups().get(0).getMediaGroupName());
        DocDetails remote = new DocDetails();
        remote.setDocId(selectedPage);
        EditorForm local = new EditorForm();
        local.setDocId(targetPage);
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

    private void addMedia(int id, int owner, String table, String filename, String title) {
        em.createNativeQuery("INSERT INTO media (media_id, media_fk_id, media_fk_table_name, media_link, media_title_sk) " +
                "VALUES (?, ?, ?, ?, ?)").setParameter(1, id).setParameter(2, owner).setParameter(3, table)
                .setParameter(4, "/files/" + filename).setParameter(5, title).executeUpdate();
    }
}
