package sk.iway.iwcm.doc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.editor.DocNoteBean;
import sk.iway.iwcm.editor.DocNoteDB;
import sk.iway.iwcm.editor.util.EditorUtils;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.media.MediaRepository;
import sk.iway.iwcm.components.seo.SeoKeyword;
import sk.iway.iwcm.components.seo.SeoManager;
import sk.iway.iwcm.components.seo.jpa.GooglePositionEntity;
import sk.iway.iwcm.components.seo.jpa.GooglePositionRepository;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.components.seo.rest.GooglePositionRestController;
import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.components.seo.rest.SeoService;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.editor.rest.DocDetailsToDocHistoryMapper;
import sk.iway.iwcm.stat.FilterHeaderDto;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.stat.StatTableDB;
import sk.iway.iwcm.stat.rest.StatService;
import sk.iway.iwcm.system.jpa.WebJETPersistenceProvider;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.spirit.model.Media;
import sk.iway.spirit.model.MediaGroupBean;

/** Exercises publication retries with committed partial writes on the configured WebJET database. */
class PlannedChangesIntegrationTest extends BaseWebjetTest {
    @TempDir
    Path assets;
    private final List<MockedStatic<?>> staticMocks = new ArrayList<>();
    private AnnotationConfigApplicationContext context;
    private DocDetailsRepository docs;
    private DocHistoryRepository history;
    private MediaRepository media;
    private PlannedChangesService service;
    private DocPublishService publisher;
    private DocDB docsCache;
    private GroupsDB groupDB;
    private GroupDetails group;
    private Identity user;
    private DocDetails page;
    private MediaGroupBean mediaGroup;
    private TransactionTemplate transaction;
    private MockedStatic<UsersDB> users;
    private MockedStatic<MultigroupMappingDB> mappings;
    private MockedStatic<DocNoteDB> notes;
    private MockedStatic<DocDB> docCache;
    private MockedStatic<Constants> constants;
    private MockedStatic<CloudToolsForCore> domains;
    private MockedStatic<Tools> tools;
    private MockedStatic<PlannedAccess> access;

    @BeforeEach
    void setUp() {
        register(mockStatic(Adminlog.class));
        tools = register(mockStatic(Tools.class, CALLS_REAL_METHODS));
        access = register(mockStatic(PlannedAccess.class));
        domains = register(mockStatic(CloudToolsForCore.class));
        var groups = register(mockStatic(GroupsDB.class));
        docCache = register(mockStatic(DocDB.class));
        users = register(mockStatic(UsersDB.class));
        mappings = register(mockStatic(MultigroupMappingDB.class));
        notes = register(mockStatic(DocNoteDB.class));
        constants = register(mockStatic(Constants.class, CALLS_REAL_METHODS));
        context = new AnnotationConfigApplicationContext(RepositoryConfiguration.class);
        docs = context.getBean(DocDetailsRepository.class);
        history = context.getBean("docHistoryRepository", DocHistoryRepository.class);
        media = context.getBean(MediaRepository.class);
        service = context.getBean(PlannedChangesService.class);
        publisher = publisher(docs);
        transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        user = new Identity();
        user.setUserId(1);
        user.setAdmin(true);
        user.setWritableFolders("*");
        group = new GroupDetails();
        group.setDomainName("planned-autotest.example.com");
        docsCache = mock(DocDB.class);
        when(docsCache.getDocLink(anyInt(), anyString(), isNull())).thenReturn("/autotest-planned");
        DocDBForTest.stubInstances(docCache, docsCache);
        docCache.when(() -> DocDB.getRootGroupL(anyInt(), any(), anyInt())).thenReturn(new int[] {1, 0, 0});
        notes.when(DocNoteDB::getInstance).thenReturn(mock(DocNoteDB.class));
        constants.when(() -> Constants.getBoolean("webpagesNotifyAutorOnPublish")).thenReturn(false);
        constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(false);
        groupDB = mock(GroupsDB.class);
        when(groupDB.getGroup(anyInt())).thenReturn(group);
        groups.when(GroupsDB::getInstance).thenReturn(groupDB);
        access.when(PlannedAccess::enabled).thenReturn(true);
        tools.when(() -> Tools.getRealPath(anyString())).thenAnswer(call -> assets.resolve(((String)call.getArgument(0)).substring(1)).toString());
        domains.when(CloudToolsForCore::getDomainId).thenReturn(1);
        domains.when(() -> CloudToolsForCore.findDomainIdForGroup(anyInt())).thenAnswer(call -> call.getArgument(0));
        domains.when(CloudToolsForCore::getDomainName).thenReturn(group.getDomainName());
        users.when(() -> UsersDB.getUser(anyInt())).thenReturn(user);
        users.when(() -> UsersDB.isFolderWritable(anyString(), anyString())).thenReturn(true);

        page = new DocDetails();
        page.setTitle("autotest-planned-" + UUID.randomUUID());
        page.setData("Live content");
        page.setDataAsc("Live content");
        page.setNavbar(page.getTitle());
        page.setGroupId(1);
        page.setAuthorId(1);
        page.setDateCreated(System.currentTimeMillis());
        page.setVirtualPath("/autotest-planned");
        page = docs.saveAndFlush(page);
        var em = org.springframework.orm.jpa.SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory.class));
        mediaGroup = new MediaGroupBean();
        mediaGroup.setMediaGroupName(page.getTitle());
        transaction.executeWithoutResult(status -> em.persist(mediaGroup));
    }

    @AfterEach
    void tearDown() {
        try {
            SimpleQuery cleanup = new SimpleQuery();
            if (page != null && page.getDocId() > 0) {
                cleanup.execute("DELETE FROM media_group_to_media WHERE media_id IN (SELECT media_id FROM media WHERE media_fk_id=? AND media_fk_table_name IN ('documents','planned_documents'))", page.getDocId());
                cleanup.execute("DELETE FROM media WHERE media_fk_id=? AND media_fk_table_name IN ('documents','planned_documents')", page.getDocId());
                cleanup.execute("DELETE FROM seo_keywords WHERE doc_id=?", page.getDocId());
                cleanup.execute("DELETE FROM documents_history WHERE doc_id=?", page.getDocId());
                cleanup.execute("DELETE FROM documents WHERE doc_id=?", page.getDocId());
            }
            if (mediaGroup != null && mediaGroup.getId() != null) {
                cleanup.execute("DELETE FROM media_groups WHERE media_group_id=?", mediaGroup.getId());
            }
        } finally {
            try {
                if (context != null) context.close();
            } finally {
                for (int i = staticMocks.size() - 1; i >= 0; i--) staticMocks.get(i).close();
            }
        }
    }

    /** Publishing an earlier revision must leave the latest list, settings and measurements intact. */
    @Test
    void publishingAnOlderRevisionDoesNotRestoreItsPhrases() {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var fields = new DocEditorFields();
        page.setEditorFields(fields);
        fields.setSeoOriginal(List.of());
        fields.setSeoKeyphrases(List.of("autotest A", "autotest B"));
        var live = phrases.prepare(page, 1, Prop.getInstance());
        phrases.sync(page, 1, live);
        phrases.sync(page, 1, live);
        var initial = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId());
        assertEquals(2, initial.size());
        var first = initial.get(0);
        var kept = initial.get(1);
        assertTrue(first.getId() < kept.getId());
        assertFalse(kept.getTrackPosition());
        kept.setTrackPosition(true);
        keywords.saveAndFlush(kept);
        assertTrue(keywords.findFirstByIdAndDomainId(kept.getId(), 2).isEmpty());
        SimpleQuery sql = new SimpleQuery();
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", first.getId(), 4, new Date());
            fields.setSeoKeyphrases(List.of("autotest C", kept.getName()));
            assertThrows(IllegalArgumentException.class, () -> phrases.prepare(page, 1, Prop.getInstance()));
            fields.setSeoOriginal(List.of(first.getName(), kept.getName()));
            var draft = revision(page);
            service.initialize(page.getDocId());
            draft = history.saveAndFlush(draft);
            phrases.sync(page, 1, phrases.prepare(page, 1, Prop.getInstance()));
            fields.setSeoKeyphrases(null);
            assertNull(phrases.prepare(page, 1, Prop.getInstance()));
            var previous = DocDetailsToDocHistoryMapper.INSTANCE.docHistoryToDocDetails(draft);
            phrases.load(previous, fields);
            var expected = List.of(kept.getName(), "autotest C");
            assertEquals(expected, fields.getSeoKeyphrases());
            assertNotNull(publish(draft.getId()));
            var result = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId());
            assertEquals(expected, result.stream().map(ManagementKeywordsEntity::getName).toList());
            assertEquals(kept.getId(), result.get(0).getId());
            assertTrue(result.get(0).getTrackPosition());
            assertFalse(result.get(1).getTrackPosition());
            var archived = keywords.findById(first.getId()).orElseThrow();
            assertNull(archived.getDocId());
            assertFalse(archived.getTrackPosition());
            assertEquals(4, sql.forInt("SELECT position FROM seo_google_position WHERE keyword_id=?", first.getId()));
            fields.setSeoKeyphrases(List.of());
            fields.setSeoOriginal(expected);
            phrases.sync(page, 1, phrases.prepare(page, 1, Prop.getInstance()));
            assertTrue(keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId()).isEmpty());
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", first.getId());
            keywords.deleteById(first.getId());
        }
    }

    /** A revision keeps its old folder, but its phrases come from the current page. */
    @Test
    void loadsCurrentPhrasesForRevisionFromAnotherDomain() {
        var phrases = context.getBean(PageKeywordsService.class);
        phrases.sync(page, 1, List.of(page.getTitle()));
        var old = revision(page);
        old.setGroupId(2);
        var revision = DocDetailsToDocHistoryMapper.INSTANCE.docHistoryToDocDetails(history.saveAndFlush(old));
        var fields = new DocEditorFields();
        phrases.load(revision, fields);
        assertEquals(List.of(page.getTitle()), fields.getSeoKeyphrases());
        assertEquals(2, revision.getGroupId());
        domains.when(CloudToolsForCore::getDomainId).thenReturn(2);
        var other = new DocEditorFields();
        phrases.load(revision, other);
        assertNull(other.getSeoKeyphrases());
    }

    /** Only assignments under the renamed host follow the page. Ranks stay with the old host. */
    @Test
    void renamesOnlyAffectedPageKeywords() {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        String oldHost = page.getTitle() + ".invalid";
        String newHost = "new-" + oldHost;
        int id = page.getDocId();
        when(docsCache.getBasicDocDetails(id, false)).thenReturn(page);
        when(groupDB.getDomain(1)).thenReturn(oldHost);
        phrases.sync(page, 1, List.of("measured", "plain"));
        var rows = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, id);
        var measured = rows.get(0);
        measured.setActualPosition(7);
        measured.setTrackPosition(true);
        keywords.saveAndFlush(measured);
        var standalone = new ManagementKeywordsEntity();
        standalone.setName("standalone");
        standalone.setDomainId(1);
        standalone.setDomain(oldHost);
        standalone.setSearchBot("google.sk");
        standalone.setTrackPosition(true);
        standalone = keywords.saveAndFlush(standalone);
        try {
            phrases.renameDomain(oldHost, newHost);
            assertEquals(oldHost, keywords.findById(measured.getId()).orElseThrow().getDomain());
            when(groupDB.getDomain(1)).thenReturn(newHost);
            domains.when(() -> CloudToolsForCore.findDomainIdForGroup(1)).thenReturn(3);
            phrases.renameDomain(oldHost, newHost);
            var active = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(3, id);
            assertEquals(2, active.size());
            assertEquals(rows.get(1).getId(), active.get(0).getId());
            assertTrue(active.stream().allMatch(row -> newHost.equals(row.getDomain())));
            assertEquals(measured.getName(), active.get(1).getName());
            assertTrue(active.get(1).getTrackPosition());
            assertNull(active.get(1).getActualPosition());
            var archived = keywords.findById(measured.getId()).orElseThrow();
            assertEquals(oldHost, archived.getDomain());
            assertEquals(1, archived.getDomainId());
            assertEquals(7, archived.getActualPosition());
            assertNull(archived.getDocId());
            assertFalse(archived.getTrackPosition());
            assertEquals(oldHost, keywords.findById(standalone.getId()).orElseThrow().getDomain());
        } finally {
            keywords.deleteById(standalone.getId());
            keywords.deleteById(measured.getId());
        }
    }

    /** Direct deletion by the trash cleaner keeps measured rows and their positions. */
    @Test
    void permanentlyRemovesKeywordAssignments() {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        int id = page.getDocId();
        phrases.sync(page, 1, List.of("plain", "rank", "history"));
        var rows = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, id);
        var rank = rows.get(1);
        rank.setActualPosition(5);
        rank.setTrackPosition(true);
        keywords.saveAndFlush(rank);
        var historyId = rows.get(2).getId();
        var sql = new SimpleQuery();
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", historyId, 9, new Date());
            docCache.when(() -> DocDB.deleteDoc(id, null, false, true, false)).thenCallRealMethod();
            assertTrue(DocDB.deleteDoc(id, null, false, true, false));
            assertEquals(0, sql.forInt("SELECT COUNT(*) FROM documents WHERE doc_id=?", id));
            assertTrue(keywords.findAllByDocId(id).isEmpty());
            assertTrue(keywords.findById(rows.get(0).getId()).isEmpty());
            for (Long keywordId : List.of(rank.getId(), historyId)) {
                var archived = keywords.findById(keywordId).orElseThrow();
                assertNull(archived.getDocId());
                assertFalse(archived.getTrackPosition());
            }
            assertEquals(9, sql.forInt("SELECT position FROM seo_google_position WHERE keyword_id=?", historyId));
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", historyId);
            keywords.deleteById(rank.getId());
            keywords.deleteById(historyId);
        }
    }

    /** Reordering or retrying the same list must preserve keyword IDs and their measurements. */
    @Test
    void loadsPhrasesByKeywordIdAfterReordering() {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        phrases.sync(page, 1, List.of("Zulu"));
        phrases.sync(page, 1, List.of("Alpha", "Zulu"));
        var rows = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId());
        var ids = rows.stream().map(ManagementKeywordsEntity::getId).toList();
        assertTrue(ids.get(0) < ids.get(1));
        var sql = new SimpleQuery();
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", ids.get(0), 7, new Date());
            var fields = new DocEditorFields();
            page.setEditorFields(fields);
            fields.setSeoOriginal(List.of("Zulu"));
            fields.setSeoKeyphrases(List.of("Alpha", "Zulu"));
            phrases.sync(page, 1, phrases.prepare(page, 1, Prop.getInstance()));
            phrases.load(page, fields);
            assertEquals(List.of("Zulu", "Alpha"), fields.getSeoKeyphrases());
            assertEquals(ids, keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId()).stream().map(ManagementKeywordsEntity::getId).toList());
            assertEquals(7, sql.forInt("SELECT position FROM seo_google_position WHERE keyword_id=?", ids.get(0)));
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", ids.get(0));
        }
    }

    /** The editor collapses repeated phrases, while SEO rejects a duplicate insert or rename on the same page. */
    @Test
    void checksDuplicatePhrasesInBothEditors() {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var prop = Prop.getInstance();
        var fields = new DocEditorFields();
        page.setEditorFields(fields);
        fields.setSeoOriginal(List.of());
        fields.setSeoKeyphrases(List.of("Žltý kôň", " ŽLTÝ  KÔŇ ", "Zlty kon"));
        phrases.sync(page, 1, phrases.prepare(page, 1, prop));
        var rows = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId());
        assertEquals(2, rows.size());
        var accented = rows.stream().filter(row -> "Žltý kôň".equals(row.getName())).findFirst().orElseThrow();
        var plain = rows.stream().filter(row -> "Zlty kon".equals(row.getName())).findFirst().orElseThrow();

        var input = new ManagementKeywordsEntity();
        input.setName("ŽLTÝ KÔŇ");
        input.setSearchBot("bing.com");
        assertThrows(IllegalArgumentException.class, () -> phrases.saveKeyword(input, null, page, 1, prop));
        assertThrows(IllegalArgumentException.class, () -> phrases.saveKeyword(input, plain, page, 1, prop));
        var updated = phrases.saveKeyword(input, accented, page, 1, prop);
        assertEquals(accented.getId(), updated.getId());
        phrases.load(page, fields);
        assertEquals(List.of("Zlty kon", "ŽLTÝ KÔŇ"), fields.getSeoKeyphrases().stream().sorted().toList());
    }

    /** A rename from SEO must not save page content or move measurements to the new expression. */
    @Test
    void editingAnAssignedKeywordNeverCreatesAPageRevision() {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var input = new ManagementKeywordsEntity();
        input.setName("autotest phrase");
        input.setSearchBot("bing.com");
        input.setTrackPosition(false);
        var prop = Prop.getInstance();
        var original = phrases.saveKeyword(input, null, page, 1, prop);
        var sql = new SimpleQuery();
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", original.getId(), 6, new Date());
            input.setName("autotest updated");
            var replacement = phrases.saveKeyword(input, original, page, 1, prop);
            assertNotEquals(original.getId(), replacement.getId());
            assertEquals(page.getDocId(), replacement.getDocId());
            assertNull(replacement.getActualPosition());
            var archived = keywords.findById(original.getId()).orElseThrow();
            assertEquals("autotest phrase", archived.getName());
            assertNull(archived.getDocId());
            assertFalse(archived.getTrackPosition());
            assertEquals(6, sql.forInt("SELECT position FROM seo_google_position WHERE keyword_id=?", original.getId()));
            var fields = new DocEditorFields();
            phrases.load(page, fields);
            assertEquals(List.of("autotest updated"), fields.getSeoKeyphrases());
            assertFalse(phrases.retire(archived));
            assertTrue(keywords.existsById(original.getId()));
            assertTrue(phrases.retire(replacement));
            assertFalse(keywords.existsById(replacement.getId()));
            assertEquals(0, sql.forInt("SELECT COUNT(*) FROM documents_history WHERE doc_id=?", page.getDocId()));
            assertEquals("Live content", docs.findById(page.getDocId()).getData());
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", original.getId());
            keywords.deleteById(original.getId());
        }
    }

    /** Assigning a pasted URL to a page on the same host keeps its original position history. */
    @Test
    void assigningTheSameMeasuredHostKeepsOneKeyword() {
        var phrases = context.getBean(PageKeywordsService.class);
        var input = new ManagementKeywordsEntity();
        input.setName(page.getTitle());
        input.setDomain("https://" + group.getDomainName().toUpperCase(Locale.ROOT) + "/landing?test=1");
        input.setSearchBot(" Google.SK ");
        input.setTrackPosition(true);
        var sql = new SimpleQuery();
        var original = phrases.saveKeyword(input, null, null, 1, Prop.getInstance());
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", original.getId(), 6, new Date());
            input.setSearchBot("google.sk");
            var assigned = phrases.saveKeyword(input, original, page, 1, Prop.getInstance());
            assertEquals(original.getId(), assigned.getId());
            assertEquals(page.getDocId(), assigned.getDocId());
            assertEquals(group.getDomainName(), assigned.getDomain());
            assertTrue(assigned.getTrackPosition());
            assertEquals(1, sql.forInt("SELECT COUNT(*) FROM seo_keywords WHERE name=?", input.getName()));
            assertEquals(6, sql.forInt("SELECT position FROM seo_google_position WHERE keyword_id=?", assigned.getId()));
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", original.getId());
            sql.execute("DELETE FROM seo_keywords WHERE name=?", input.getName());
        }
    }

    /** A measured standalone keyword can change its host through the page picker as well as direct input. */
    @ParameterizedTest
    @ValueSource(strings = {"host", "bot", "assignment"})
    void preservesPositionForTheOriginalMeasurement(String change) {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var input = new ManagementKeywordsEntity();
        input.setName(page.getTitle());
        input.setDomain("original.invalid");
        input.setSearchBot("google.sk");
        input.setTrackPosition(true);
        var prop = Prop.getInstance();
        var original = phrases.saveKeyword(input, null, null, 1, prop);
        try {
            original.setActualPosition(7);
            original = keywords.saveAndFlush(original);
            input.setDomain("ORIGINAL.INVALID");
            var unchanged = phrases.saveKeyword(input, original, null, 1, prop);
            assertEquals(original.getId(), unchanged.getId());
            if (change.equals("host")) input.setDomain("new.invalid");
            if (change.equals("bot")) input.setSearchBot("bing.com");
            DocDetails target = change.equals("assignment") ? page : null;
            var replacement = phrases.saveKeyword(input, unchanged, target, 1, prop);
            assertNotEquals(original.getId(), replacement.getId());
            assertEquals(target == null ? null : page.getDocId(), replacement.getDocId());
            assertEquals(target == null ? input.getDomain() : group.getDomainName(), replacement.getDomain());
            assertEquals(input.getSearchBot(), replacement.getSearchBot());
            assertTrue(replacement.getTrackPosition());
            assertNull(replacement.getActualPosition());
            var archived = keywords.findById(original.getId()).orElseThrow();
            assertEquals("ORIGINAL.INVALID", archived.getDomain());
            assertEquals("google.sk", archived.getSearchBot());
            assertEquals(7, archived.getActualPosition());
            assertNull(archived.getDocId());
            assertFalse(archived.getTrackPosition());
        } finally {
            new SimpleQuery().execute("DELETE FROM seo_keywords WHERE name=?", page.getTitle());
        }
    }

    /** An incomplete legacy entry must not prevent the scheduler from processing the next valid expression. */
    @Test
    void skipsIncompleteTrackedKeywords() {
        var sql = new SimpleQuery();
        int docId = page.getDocId();
        String insert = "INSERT INTO seo_keywords (doc_id, name, domain, search_bot, track_position) VALUES (?, ?, ?, ?, ?)";
        for (String invalid : new String[] {null, "   "}) {
            sql.execute(insert, docId, invalid, group.getDomainName(), "google.sk", true);
            sql.execute(insert, docId, page.getTitle(), invalid, "google.sk", true);
            sql.execute(insert, docId, page.getTitle(), group.getDomainName(), invalid, true);
        }
        sql.execute(insert, docId, page.getTitle(), group.getDomainName(), "google.sk", true);
        var ids = context.getBean(ManagementKeywordsRepository.class).findAllByDocId(docId).stream()
            .map(row -> row.getId().intValue()).toList();
        assertEquals(7, ids.size());
        assertEquals(List.of(page.getTitle()), SeoManager.getTrackedKeywords().stream()
            .filter(row -> ids.contains(row.getSeoKeywordId())).map(row -> row.getName()).toList());
    }

    /** Legacy null names and hosts are retained, while search bots use WebJET string conversion. */
    @Test
    void preservesNullableKeywordFilterValues() {
        var sql = new SimpleQuery();
        int docId = page.getDocId();
        String bot = page.getTitle() + ".invalid";
        sql.execute("INSERT INTO seo_keywords (doc_id, search_bot, track_position) VALUES (?, ?, ?)", docId, "  " + bot + "  ", false);
        assertTrue(SeoManager.getDistinctSeoKeywords().contains(null));
        assertTrue(SeoManager.getUniqueDomains().contains(null));
        assertTrue(SeoManager.getUniqueSearchBots().contains(bot));
        assertFalse(context.getBean(ManagementKeywordsRepository.class).getDistinctUserIds(1).contains(null));
    }

    /** A nested host without its own partition must not hide a later valid measurement. */
    @Test
    void skipsUnresolvedPageDomain() {
        int id = page.getDocId();
        var phrases = context.getBean(PageKeywordsService.class);
        var sql = new SimpleQuery();
        String insert = "INSERT INTO seo_keywords (doc_id, name, domain, search_bot, track_position) VALUES (?, ?, ?, ?, ?)";
        sql.execute(insert, id, page.getTitle(), group.getDomainName(), "google.sk", true);
        sql.execute(insert, null, page.getTitle(), group.getDomainName(), "google.sk", true);
        try {
            domains.when(() -> CloudToolsForCore.findDomainIdForGroup(1)).thenReturn(null);
            var fields = new DocEditorFields();
            phrases.load(page, fields);
            assertNull(fields.getSeoKeyphrases());
            assertTrue(SeoService.getWebPageSelectValues(1, docs).isEmpty());
            phrases.sync(page, 1, null);
            assertEquals(1, sql.forInt("SELECT COUNT(*) FROM seo_keywords WHERE doc_id=?", id));
            int standalone = sql.forInt("SELECT seo_keyword_id FROM seo_keywords WHERE name=? AND doc_id IS NULL", page.getTitle());
            assertEquals(List.of(standalone), SeoManager.getTrackedKeywords().stream()
                .filter(row -> page.getTitle().equals(row.getName())).map(SeoKeyword::getSeoKeywordId).toList());
        } finally {
            sql.execute("DELETE FROM seo_keywords WHERE name=?", page.getTitle());
        }
    }

    /** A chart covers the entire selected period, including missing ranks, in chronological order. */
    @Test
    void positionChartIncludesMoreThanOneHundredMeasurements() {
        context.getBean(PageKeywordsService.class).sync(page, 1, List.of(page.getTitle()));
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var keyword = keywords.findAllByDocId(page.getDocId()).get(0);
        var chart = new GooglePositionRestController(context.getBean(GooglePositionRepository.class), keywords);
        var sql = new SimpleQuery();
        long start = 1700000000000L;
        try (var stats = mockStatic(StatService.class)) {
            stats.when(() -> StatService.processDateRangeString("period"))
                .thenReturn(new Date[] {new Date(start), new Date(start + 104000)});
            for (int i = 105; i >= -1; i--) {
                sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)",
                    keyword.getId(), i == 3 ? -1 : i + 1, new Date(start + i * 1000L));
            }
            var history = chart.getLineChartData(keyword.getId().intValue(), "period").values().iterator().next();
            assertEquals(105, history.size());
            assertEquals(-1, history.get(3).getPosition());
            for (int i = 0; i < history.size(); i++) assertEquals(start + i * 1000L, history.get(i).getDayDate().getTime());
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", keyword.getId());
        }
    }

    /** A rename during the first HTTP request can reuse the ID, but never its old result. */
    @ParameterizedTest
    @ValueSource(strings = {"name", "domain", "search_bot", "unchanged"})
    void recordsOnlyTheRequestedMeasurement(String change) {
        var sql = new SimpleQuery();
        sql.execute("INSERT INTO seo_keywords (doc_id, name, domain, search_bot, track_position) VALUES (?, ?, ?, ?, ?)",
            page.getDocId(), "Žltý kôň", "autotest.invalid", "google.sk", true);
        int id = sql.forInt("SELECT seo_keyword_id FROM seo_keywords WHERE doc_id=?", page.getDocId());
        var keyword = SeoManager.getSeoKeyword(id);
        constants.when(() -> Constants.getString("seo.serpApiKey")).thenReturn("autotest");
        try (var manager = mockStatic(SeoManager.class);
             var clients = mockConstruction(org.springframework.web.client.RestTemplate.class, (client, ignored) ->
                 when(client.getForObject(any(java.net.URI.class), eq(String.class))).thenAnswer(request -> {
                     switch (change) {
                         case "name" -> sql.execute("UPDATE seo_keywords SET name=? WHERE seo_keyword_id=?", "Zlty kon", id);
                         case "domain" -> sql.execute("UPDATE seo_keywords SET domain=? WHERE seo_keyword_id=?", "other.invalid", id);
                         case "search_bot" -> sql.execute("UPDATE seo_keywords SET search_bot=? WHERE seo_keyword_id=?", "bing.com", id);
                     }
                     return "{\"organic_results\":[{\"link\":\"https://autotest.invalid/page\",\"position\":7}]}";
                 }))) {
            manager.when(SeoManager::getTrackedKeywords).thenReturn(List.of(keyword));
            SeoService.saveKeywordsPositions();
            boolean unchanged = "unchanged".equals(change);
            assertEquals(unchanged ? 1 : 0, sql.forInt("SELECT COUNT(*) FROM seo_google_position WHERE keyword_id=?", id));
            assertEquals(unchanged ? 7 : -1, sql.forInt("SELECT COALESCE(actual_position,-1) FROM seo_keywords WHERE seo_keyword_id=?", id));
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", id);
        }
    }

    /** A phrase cannot start in the title and end in the body. Both fields still count as one page. */
    @Test
    void countsTitleAndBodySeparately() {
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
        var phrases = context.getBean(PageKeywordsService.class);
        phrases.sync(page, 1, List.of("internet pre nevidiacich", "internet", "mobilná sieť", "bezpečný internet"));
        page.setTitle("Bezpečný internet");
        page.setData("<p>Pre nevidiacich je internet</p><p>pre nevidiacich</p><p>Mobilná &nbsp;<strong>sieť</strong></p>");
        constants.when(() -> Constants.getBoolean("fulltextExecuteApps")).thenReturn(false);
        page.setDataAsc(EditorUtils.getDataAsc(page.getData(), page, false, null));
        assertTrue(page.getDataAsc().contains("<h1>bezpecny internet</h1>"));
        docs.saveAndFlush(page);
        var filter = new FilterHeaderDto();
        filter.setWebPageId(page.getDocId());
        var rows = SeoService.getNumberKeywordsTableData(filter);
        var across = rows.stream().filter(row -> row.getName().equals("internet pre nevidiacich")).findFirst().orElseThrow();
        assertEquals(0, across.getNumberOfPages());
        assertEquals(0, across.getNumberOfKeywords());
        assertEquals(0, across.getNumberOfKeywordsSubstring());
        var both = rows.stream().filter(row -> row.getName().equals("internet")).findFirst().orElseThrow();
        assertEquals(1, both.getNumberOfPages());
        assertEquals(2, both.getNumberOfKeywords());
        assertEquals(2, both.getNumberOfKeywordsSubstring());
        for (String phrase : List.of("bezpečný internet", "mobilná sieť")) {
            var row = rows.stream().filter(r -> r.getName().equals(phrase)).findFirst().orElseThrow();
            assertEquals(1, row.getNumberOfKeywords());
            assertEquals(1, row.getNumberOfKeywordsSubstring());
        }
    }

    /** Match the editor's visible text and whole-word rules, retaining literal punctuation. */
    @Test
    void countsVisibleLiteralPhrases() {
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
        var names = List.of("c++", "c#", "mail", "seo", "a.b", "zlty kon");
        context.getBean(PageKeywordsService.class).sync(page, 1, names);
        new SimpleQuery().execute("UPDATE documents SET data=? WHERE doc_id=?",
            "<p>C, C# a C<strong>++</strong> C++x e-mail SEO-friendly a.b axb Z\u030Clty\u0301 &nbsp; kôň</p>"
            + "<p style='display: none !important'>C++</p><p style='color:red; visibility: hidden'>C#</p>"
            + "!INCLUDE(/components/formsimple/form.jsp, formName=\"C++\")!", page.getDocId());
        var filter = new FilterHeaderDto();
        filter.setWebPageId(page.getDocId());
        var rows = SeoService.getNumberKeywordsTableData(filter);
        for (String name : names) {
            var row = rows.stream().filter(r -> name.equals(r.getName())).findFirst().orElseThrow();
            assertEquals(List.of("mail", "seo").contains(name) ? 0 : 1, row.getNumberOfKeywords(), name);
            assertEquals("c++".equals(name) ? 2 : 1, row.getNumberOfKeywordsSubstring(), name);
        }
    }

    /** The chart sorts by whole matches and still counts substrings separately for every phrase. */
    @Test
    void countsLiteralPhrasesInOneDocument() {
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
        var phrases = context.getBean(PageKeywordsService.class);
        phrases.sync(page, 1, List.of("Autotest C++", "Autotest a.b", "Autotest absent"));
        new SimpleQuery().execute("UPDATE documents SET data=? WHERE doc_id=?",
            "Autotest a.b, autotest axb, AUTOTEST C++ autotest C++ autotest c++x", page.getDocId());
        var filter = new FilterHeaderDto();
        filter.setWebPageId(page.getDocId());
        var rows = SeoService.getNumberKeywordsBarChartData(filter).stream()
            .filter(row -> row.getName().startsWith("autotest ")).toList();
        assertEquals(List.of("autotest c++", "autotest a.b", "autotest absent"), rows.stream().map(row -> row.getName()).toList());
        assertEquals(List.of(2, 1, 0), rows.stream().map(row -> row.getNumberOfKeywords()).toList());
        assertEquals(List.of(3, 1, 0), rows.stream().map(row -> row.getNumberOfKeywordsSubstring()).toList());
        assertEquals(List.of(1, 1, 0), rows.stream().map(row -> row.getNumberOfPages()).toList());
    }

    /** A search counts once even if two keywords compare equal without accents. */
    @Test
    void countsOneSearchForEquivalentKeywords() {
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
        String prefix = page.getTitle() + " ";
        context.getBean(PageKeywordsService.class).sync(page, 1, List.of(prefix + "Žltý kôň", prefix + "zlty kon"));
        var header = new FilterHeaderDto();
        header.setDateFrom(new Date(System.currentTimeMillis() - 60000));
        header.setDateTo(new Date(System.currentTimeMillis() + 60000));
        header.setWebPageId(page.getDocId());
        var sql = new SimpleQuery();
        sql.execute("INSERT INTO stat_searchengine (search_date, server, query, doc_id, group_id) VALUES (?, ?, ?, ?, ?)",
            new Date(), "autotest", prefix + "zlty kon", page.getDocId(), 1);
        try (var stats = mockStatic(StatNewDB.class, CALLS_REAL_METHODS)) {
            stats.when(() -> StatNewDB.getTableSuffix(eq("stat_searchengine"), anyLong(), anyLong())).thenReturn(new String[] {""});
            var hits = SeoService.getStatKeywordsTableData(header).stream().filter(row -> row.getQueryName().startsWith(prefix)).toList();
            assertEquals(1, hits.size());
            assertEquals(1, hits.get(0).getQueryCount());
        } finally {
            sql.execute("DELETE FROM stat_searchengine WHERE doc_id=?", page.getDocId());
        }
    }

    /** The report, visit rows and chart totals must reflect exactly the same selection. */
    @Test
    void keywordDetailKeepsFolderPageEngineDateAndDomain() {
        int id = page.getDocId();
        String name = page.getTitle();
        context.getBean(PageKeywordsService.class).sync(page, 1, List.of(name));
        when(docsCache.getBasicDocDetails(id, true)).thenReturn(page);
        group.setGroupId(1);
        when(groupDB.getGroupsAll()).thenReturn(List.of(group));
        when(groupDB.getDomain(1)).thenReturn(group.getDomainName());
        when(groupDB.expandGroupIdsToChilds(any(int[].class))).thenReturn(new int[0]);
        var filter = new FilterHeaderDto();
        filter.setDateFrom(new Date(System.currentTimeMillis() - 60000));
        filter.setDateTo(new Date(System.currentTimeMillis() + 60000));
        filter.setUrl(name);
        filter.setWebPageId(id);
        filter.setSearchEngineName("Search & Find");
        filter.setRootGroupId(1);
        String insert = "INSERT INTO stat_searchengine (search_date, server, query, doc_id, group_id) VALUES (?, ?, ?, ?, ?)";
        var sql = new SimpleQuery();
        try (var stats = mockStatic(StatNewDB.class, CALLS_REAL_METHODS)) {
            stats.when(() -> StatNewDB.getTableSuffix(eq("stat_searchengine"), anyLong(), anyLong())).thenReturn(new String[] {""});
            sql.execute(insert, new Date(), "Search & Find", name, id, 1);
            sql.execute(insert, new Date(), "Other", name, id, 1);
            sql.execute(insert, new Date(), "Search & Find", name, id + 1, 1);
            sql.execute(insert, new Date(), "Search & Find", name, id, 2);
            sql.execute(insert, new Date(System.currentTimeMillis() - 120000), "Search & Find", name, id, 1);
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
            assertEquals(1, SeoService.getStatKeywordsTableData(filter).stream()
                .filter(row -> row.getQueryName().equals(name)).findFirst().orElseThrow().getQueryCount());
            var visits = StatTableDB.getQueries(filter, true);
            assertEquals(1, visits.size());
            assertEquals("Search & Find", visits.get(0).getColumn1());
            var totals = SeoService.getStatKeywordsDetailsTableData(filter);
            assertEquals(1, totals.size());
            assertEquals(1, totals.get(0).getAccesCount());
            assertEquals(100.0, totals.get(0).getPercentage());
            filter.setRootGroupIdQuery("");
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
            assertEquals(1, StatTableDB.getQueries(filter, true).size());
            assertEquals(1, SeoService.getStatKeywordsDetailsTableData(filter).get(0).getAccesCount());
        } finally {
            sql.execute("DELETE FROM stat_searchengine WHERE query=?", name);
        }
    }

    /** All folders includes both domains in statistics, while SEO stays on the current domain. */
    @Test
    void searchEngineReportsKeepTheirDomainScopeInVisitsAndSelectors() {
        int id = page.getDocId();
        String query = page.getTitle();
        String engine = "QA & " + UUID.randomUUID().toString().substring(0, 8);
        context.getBean(PageKeywordsService.class).sync(page, 1, List.of(query));
        group.setGroupId(1);
        when(groupDB.getGroupsAll()).thenReturn(List.of(group));
        when(groupDB.getDomain(1)).thenReturn(group.getDomainName());
        when(groupDB.expandGroupIdsToChilds(any(int[].class))).thenReturn(new int[0]);
        when(docsCache.getBasicDocDetails(id, true)).thenReturn(page);
        var other = new DocDetails();
        other.setDocId(id + 1);
        other.setGroupId(2);
        other.setTitle("Other page");
        when(docsCache.getBasicDocDetails(id + 1, true)).thenReturn(other);
        var pages = mock(DocDetailsRepository.class);
        when(pages.findAllByGroupId(2)).thenReturn(List.of(other));
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
        var filter = new FilterHeaderDto();
        filter.setDateFrom(new Date(System.currentTimeMillis() - 60000));
        filter.setDateTo(new Date(System.currentTimeMillis() + 60000));
        filter.setUrl(query);
        String range = "daterange:" + filter.getDateFrom().getTime() + "-" + filter.getDateTo().getTime();
        String insert = "INSERT INTO stat_searchengine (search_date, server, query, doc_id, group_id) VALUES (?, ?, ?, ?, ?)";
        var sql = new SimpleQuery();
        try (var stats = mockStatic(StatNewDB.class, CALLS_REAL_METHODS)) {
            stats.when(() -> StatNewDB.getTableSuffix(eq("stat_searchengine"), anyLong(), anyLong())).thenReturn(new String[] {""});
            sql.execute(insert, new Date(), "First", query, id, 1);
            sql.execute(insert, new Date(), engine, query, id + 1, 2);

            assertEquals(2, StatService.getSearchEnginesTableData(filter).stream()
                .filter(row -> query.equals(row.getQueryName())).findFirst().orElseThrow().getQueryCount());
            assertEquals(2, StatTableDB.getQueries(filter, false).size());
            assertEquals(1, SeoService.getStatKeywordsTableData(filter).stream()
                .filter(row -> query.equals(row.getQueryName())).findFirst().orElseThrow().getQueryCount());
            assertEquals("First", StatTableDB.getQueries(filter, true).get(0).getColumn1());
            assertEquals(1, StatTableDB.getQueries(filter, true).size());
            assertTrue(SeoService.getSearchEnginesSelectValues(range, -1, -1, false).contains(engine));
            assertFalse(SeoService.getSearchEnginesSelectValues(range, -1, -1).contains(engine));
            assertEquals(Map.of(id + 1, other.getTitle()), SeoService.getWebPageSelectValues(2, pages, false));
            assertTrue(SeoService.getWebPageSelectValues(2, pages).isEmpty());

            filter.setRootGroupId(2);
            filter.setSearchEngineName(engine);
            filter.setWebPageId(id + 1);
            assertEquals(1, StatService.getSearchEnginesTableData(filter).get(0).getQueryCount());
            assertEquals(1, StatTableDB.getQueries(filter, false).size());
            assertTrue(StatTableDB.getQueries(filter, true).isEmpty());
            filter.setRootGroupId(1);
            assertTrue(StatTableDB.getQueries(filter, false).isEmpty());
        } finally {
            sql.execute("DELETE FROM stat_searchengine WHERE query=?", query);
        }
    }

    /** The editor, SEO filters, JDBC queries and statistics use the same domain ID. */
    @ParameterizedTest
    @CsvSource({"false,1,1", "true,1,2", "true,2,1", "true,2,2"})
    void scopesKeywordQueriesToTheCurrentDomain(boolean separated, int domainId, int pageDomainId) {
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(separated);
        domains.when(CloudToolsForCore::getDomainId).thenReturn(domainId);
        domains.when(() -> CloudToolsForCore.findDomainIdForGroup(1)).thenReturn(pageDomainId);
        group.setGroupId(1);
        when(groupDB.getGroupsAll()).thenReturn(List.of(group));
        when(groupDB.getDomain(1)).thenReturn(group.getDomainName());
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var sql = new SimpleQuery();
        String name = page.getTitle();
        int docId = page.getDocId();
        String bot = name + ".invalid";
        boolean visible = domainId == pageDomainId;
        sql.execute("INSERT INTO seo_keywords (name, domain, search_bot, author, created_time, domain_id, doc_id) VALUES (?, ?, ?, ?, ?, ?, ?)",
            name, group.getDomainName(), bot, docId, new Date(), pageDomainId, docId);
        int id = sql.forInt("SELECT seo_keyword_id FROM seo_keywords WHERE doc_id=? AND name=?", docId, name);
        assertTrue(id > 0);
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", id, 4, new Date());
            assertEquals(visible, keywords.assignedPages(domainId).contains(docId));
            assertEquals(visible, keywords.getDistinctUserIds(domainId).contains(docId));
            assertEquals(visible, keywords.getDistinctDomainsLike(domainId, group.getDomainName()).contains(group.getDomainName()));
            assertEquals(visible, keywords.getMostUsedBotsLike(domainId, bot).contains(bot));
            assertEquals(visible ? name : null, SeoManager.getSeoKeywordName(id));
            assertEquals(visible ? id : 0, SeoManager.getSeoKeywordId(name));
            assertEquals(visible, SeoManager.getDistinctSeoKeywords().contains(name));
            assertEquals(visible, SeoManager.getUniqueDomains().contains(group.getDomainName()));
            assertEquals(visible, SeoManager.getUniqueSearchBots().contains(bot));
            assertEquals(visible, SeoManager.getUniqueAuthors().stream().anyMatch(a -> a.getIntColumn1() == docId));
            assertEquals(visible, SeoManager.getActualPosition(id).getIntColumn1() == 4);
            assertEquals(visible ? 1 : 0, StatTableDB.getGooglePositionsList(10, null, null, id).size());
            // Scheduled measurements have no selected administration domain.
            var tracked = SeoManager.getTrackedKeywords().stream().filter(k -> k.getSeoKeywordId() == id).findFirst().orElseThrow();
            assertNull(tracked.getAuthor());
            assertEquals(name, tracked.getName());
            assertEquals(bot, tracked.getSearchBot());
            when(groupDB.isInTrash(1)).thenReturn(true);
            assertTrue(SeoManager.getTrackedKeywords().stream().noneMatch(k -> k.getSeoKeywordId() == id));
            when(groupDB.isInTrash(1)).thenReturn(false);

            var fields = new DocEditorFields();
            phrases.load(page, fields);
            assertEquals(visible ? List.of(name) : null, fields.getSeoKeyphrases());

            var header = new FilterHeaderDto();
            header.setDateFrom(new Date(System.currentTimeMillis() - 60000));
            header.setDateTo(new Date(System.currentTimeMillis() + 60000));
            header.setSearchEngineName("autotest");
            // A second spelling in the same domain must not multiply visits in the statistics join.
            sql.execute("INSERT INTO seo_keywords (name, domain_id, track_position) VALUES (?, ?, ?)",
                name.toUpperCase(Locale.ROOT), pageDomainId, false);
            sql.execute("INSERT INTO stat_searchengine (search_date, server, query, doc_id, group_id) VALUES (?, ?, ?, ?, ?)",
                new Date(), "autotest", name, docId, 1);
            try (var stats = mockStatic(StatNewDB.class, CALLS_REAL_METHODS)) {
                stats.when(() -> StatNewDB.getTableSuffix(eq("stat_searchengine"), anyLong(), anyLong())).thenReturn(new String[] {""});
                var hits = SeoService.getStatKeywordsTableData(header).stream().filter(row -> name.equals(row.getQueryName())).toList();
                assertEquals(visible ? 1 : 0, hits.size());
                if (visible) assertEquals(1, hits.get(0).getQueryCount());
            }
        } finally {
            sql.execute("DELETE FROM stat_searchengine WHERE doc_id=? AND query=?", docId, name);
            sql.execute("DELETE FROM seo_keywords WHERE doc_id IS NULL AND name=? AND domain_id=?", name.toUpperCase(Locale.ROOT), pageDomainId);
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", id);
        }
    }

    /** Legacy SQL operations must not update or delete a different domain's standalone keyword. */
    @Test
    void scopesStandaloneKeywordWritesToTheCurrentDomain() {
        var keyword = new SeoKeyword();
        keyword.setName(page.getTitle());
        keyword.setDomain("competitor.invalid");
        keyword.setSearchBot("bing.com");
        domains.when(CloudToolsForCore::getDomainId).thenReturn(2);
        assertTrue(SeoManager.saveSeoKeyword(keyword, 1));
        var sql = new SimpleQuery();
        try {
            int id = SeoManager.getSeoKeywordId(keyword.getName());
            assertTrue(id > 0);
            assertFalse(SeoManager.isKeywordNonExist(keyword));
            assertEquals(id, SeoManager.getSeoKeyword(id).getSeoKeywordId());
            assertEquals(id, SeoManager.getSameSeoKeywords(keyword.getName()).get(0).getSeoKeywordId());
            var result = SeoManager.getSeoKeywords(1, keyword.getDomain(), keyword.getSearchBot()).get(0);
            assertEquals(id, result.getSeoKeywordId());
            assertSame(user, result.getAuthor());
            assertTrue(SeoManager.getSeoKeywords(1, null, null).stream().anyMatch(k -> k.getSeoKeywordId() == id));
            assertTrue(SeoManager.getSeoKeywords(-1, keyword.getDomain()).stream().anyMatch(k -> k.getSeoKeywordId() == id));
            assertTrue(SeoManager.getSeoKeywords(0, "other.invalid").stream().anyMatch(k -> k.getSeoKeywordId() == id));
            assertTrue(SeoManager.getSeoKeywords(-1, "other.invalid").stream().noneMatch(k -> k.getSeoKeywordId() == id));
            assertTrue(SeoManager.getSeoKeywords(2).stream().noneMatch(k -> k.getSeoKeywordId() == id));
            assertTrue(SeoManager.getSeoKeywords(-1, "", "other.bot").stream().noneMatch(k -> k.getSeoKeywordId() == id));

            domains.when(CloudToolsForCore::getDomainId).thenReturn(1);
            assertTrue(SeoManager.isKeywordNonExist(keyword));
            assertTrue(SeoManager.getSameSeoKeywords(keyword.getName()).isEmpty());
            assertFalse(SeoManager.saveSeoKeyword(keyword, 2, id));
            assertFalse(SeoManager.deleteSeoKeyword(id));

            domains.when(CloudToolsForCore::getDomainId).thenReturn(2);
            keyword.setSearchBot("google.sk");
            sql.execute("UPDATE seo_keywords SET actual_position=7 WHERE seo_keyword_id=?", id);
            assertFalse(SeoManager.saveSeoKeyword(keyword, 2, id));
            assertFalse(SeoManager.deleteSeoKeyword(id));
            assertEquals("bing.com", SeoManager.getSeoKeyword(id).getSearchBot());
            sql.execute("UPDATE seo_keywords SET actual_position=NULL WHERE seo_keyword_id=?", id);
            assertTrue(SeoManager.saveSeoKeyword(keyword, 2, id));
            assertEquals("google.sk", SeoManager.getSeoKeyword(id).getSearchBot());
            assertTrue(SeoManager.deleteSeoKeyword(id));
        } finally {
            sql.execute("DELETE FROM seo_keywords WHERE name=? AND domain_id=2", page.getTitle());
        }
    }

    /** Legacy scheduled publication can move a page between two hosts sharing the same domain ID. */
    @Test
    void scheduledMoveStartsANewMeasurementOnlyOnPublication() {
        access.when(PlannedAccess::enabled).thenReturn(false);
        domains.when(() -> CloudToolsForCore.findDomainIdForGroup(2)).thenReturn(1);
        when(groupDB.getDomain(1)).thenReturn("old.invalid");
        when(groupDB.getDomain(2)).thenReturn("new.invalid");
        var phrases = context.getBean(PageKeywordsService.class);
        tools.when(() -> Tools.getSpringBean("pageKeywordsService", PageKeywordsService.class)).thenReturn(phrases);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var scheduled = revision(page);
        scheduled.setGroupId(2);
        scheduled = history.saveAndFlush(scheduled);
        phrases.sync(page, 1, List.of(page.getTitle()));
        var original = keywords.findAllByDocId(page.getDocId()).get(0);
        original.setSearchBot("bing.com");
        original.setTrackPosition(true);
        original.setActualPosition(3);
        keywords.saveAndFlush(original);
        try {
            assertEquals(2, publish(scheduled.getId()).getGroupId());
            var active = keywords.findAllByDocId(page.getDocId());
            assertEquals(1, active.size());
            var moved = active.get(0);
            assertNotEquals(original.getId(), moved.getId());
            assertEquals(page.getTitle(), moved.getName());
            assertEquals("new.invalid", moved.getDomain());
            assertEquals("bing.com", moved.getSearchBot());
            assertTrue(moved.getTrackPosition());
            assertNull(moved.getActualPosition());
            var archived = keywords.findById(original.getId()).orElseThrow();
            assertEquals("old.invalid", archived.getDomain());
            assertEquals(3, archived.getActualPosition());
            assertNull(archived.getDocId());
            assertFalse(archived.getTrackPosition());
        } finally {
            keywords.deleteById(original.getId());
        }
    }

    /** A page move must not transfer the old domain's measurements to the destination. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void keepsMeasurementsInTheOriginalDomainWhenMovingAPage(boolean submitted) {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var names = List.of(page.getTitle());
        int docId = page.getDocId();
        phrases.sync(page, 1, names);
        var original = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, docId).get(0);
        var sql = new SimpleQuery();
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", original.getId(), 6, new Date());
            domains.when(CloudToolsForCore::getDomainId).thenReturn(2);
            page.setGroupId(2);
            phrases.sync(page, 2, submitted ? names : null);
            var moved = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(2, docId);
            assertEquals(submitted ? 1 : 0, moved.size());
            if (submitted) assertNotEquals(original.getId(), moved.get(0).getId());
            var detached = keywords.findFirstByIdAndDomainId(original.getId(), 1).orElseThrow();
            assertNull(detached.getDocId());
            assertFalse(detached.getTrackPosition());
            assertEquals(6, sql.forInt("SELECT position FROM seo_google_position WHERE keyword_id=?", original.getId()));
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", original.getId());
            keywords.deleteById(original.getId());
        }
    }

    /** Legacy inserts inherit domain 1 and retain their own measurements across page assignments. */
    @Test
    void isolatesPageAssignmentsFromStandaloneAndForeignKeywords() {
        var phrases = context.getBean(PageKeywordsService.class);
        var keywords = context.getBean(ManagementKeywordsRepository.class);
        var sql = new SimpleQuery();
        String name = page.getTitle();
        sql.execute("INSERT INTO seo_keywords (name, domain, search_bot, author, created_time) VALUES (?, ?, ?, ?, ?)",
            name, "competitor.invalid", "bing.com", 1, new Date());
        int legacy = sql.forInt("SELECT seo_keyword_id FROM seo_keywords WHERE name=?", name);
        var other = new DocDetails();
        other.setTitle(name + "-copy");
        other.setGroupId(2);
        other.setData("autotest");
        other.setDataAsc("autotest");
        other.setAuthorId(1);
        other.setDateCreated(System.currentTimeMillis());
        other.setNavbar(other.getTitle());
        other.setVirtualPath("/autotest-other");
        try {
            sql.execute("INSERT INTO seo_google_position (keyword_id, position, search_datetime) VALUES (?, ?, ?)", legacy, 8, new Date());
            var old = keywords.findFirstByIdAndDomainId((long)legacy, 1).orElseThrow();
            assertTrue(old.getTrackPosition());
            assertNull(old.getDocId());
            assertEquals("competitor.invalid", old.getDomain());
            assertTrue(keywords.findFirstByIdAndDomainId(old.getId(), 2).isEmpty());

            var fields = new DocEditorFields();
            page.setEditorFields(fields);
            fields.setSeoKeyphrases(List.of(name));
            fields.setSeoOriginal(List.of());
            var names = phrases.prepare(page, 1, Prop.getInstance());
            phrases.sync(page, 1, names);
            assertTrue(keywords.assignedPages(1).contains(page.getDocId()));
            var own = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId()).get(0);
            assertNotEquals(old.getId(), own.getId());

            other = docs.saveAndFlush(other);
            phrases.sync(other, 2, names);
            var copy = keywords.findAllByDomainIdAndDocIdOrderByIdAsc(2, other.getDocId()).get(0);
            assertEquals(2, copy.getDomainId());
            assertNotEquals(own.getId(), copy.getId());
            // Only exercise the scheduler's local selection. No network request is made.
            copy.setTrackPosition(true);
            keywords.saveAndFlush(copy);
            int copyId = copy.getId().intValue();
            var tracked = SeoManager.getTrackedKeywords().stream().filter(k -> name.equals(k.getName()))
                .map(k -> k.getSeoKeywordId()).sorted().toList();
            assertEquals(List.of(legacy, copyId), tracked);
            when(groupDB.getDomain(2)).thenReturn("moved.invalid");
            assertTrue(SeoManager.getTrackedKeywords().stream().noneMatch(k -> k.getSeoKeywordId() == copyId));
            when(groupDB.getDomain(2)).thenReturn(group.getDomainName());
            copy.setTrackPosition(false);
            keywords.saveAndFlush(copy);
            assertTrue(SeoManager.getTrackedKeywords().stream().noneMatch(k -> k.getSeoKeywordId() == copyId));
            fields.setSeoKeyphrases(null);
            phrases.load(other, fields);
            assertNull(fields.getSeoKeyphrases());
            assertNull(phrases.prepare(page, 1, Prop.getInstance()));
            assertTrue(keywords.existsById(own.getId()));
            phrases.removePage(page.getDocId());
            assertFalse(keywords.existsById(own.getId()));
            assertTrue(keywords.existsById(copy.getId()));
            phrases.sync(page, 1, names);
            assertEquals(name, keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, page.getDocId()).get(0).getName());
            assertEquals(8, sql.forInt("SELECT position FROM seo_google_position WHERE keyword_id=?", legacy));
        } finally {
            sql.execute("DELETE FROM seo_google_position WHERE keyword_id=?", legacy);
            sql.execute("DELETE FROM seo_keywords WHERE seo_keyword_id=? AND name=?", legacy, name);
            if (other.getDocId() > 0) {
                phrases.removePage(other.getDocId());
                sql.execute("DELETE FROM documents WHERE doc_id=?", other.getDocId());
            }
        }
    }

    /** A committed partial copy is replaced on retry; later initialization and ordinary saves retain it. */
    @Test
    void initializesMediaOnceAndRecoversPartialCopies() {
        Media original = originalMedia();
        PlannedChangesService interrupted = interruptedService();
        assertThrows(IllegalStateException.class, () -> interrupted.initialize(page.getDocId()));
        assertFalse(docs.isPlannedMediaInitialized(page.getDocId()));
        assertEquals(1, plannedMedia().size());

        // Retrying initialization must replace the partial copy, not duplicate it.
        service.initialize(page.getDocId());
        service.initialize(page.getDocId());
        List<Media> planned = plannedMedia();
        assertEquals(1, planned.size());
        assertNotEquals(original.getId(), planned.get(0).getId());
        assertEquals(mediaGroup.getId(), planned.get(0).getGroups().get(0).getId());
        assertTrue(docs.isPlannedMediaInitialized(page.getDocId()));

        // Ordinary saves cannot overwrite operational initialization state.
        docs.saveAndFlush(page);
        assertTrue(docs.isPlannedMediaInitialized(page.getDocId()));
    }

    /** Failures at page, media and history writes remain retryable without duplicating completed media. */
    @Test
    void retriesPublicationWithoutDuplicatingLiveMedia() {
        Media original = originalMedia();
        long originalId = original.getId();
        service.initialize(page.getDocId());
        List<Media> planned = plannedMedia();
        PlannedChangesService interrupted = interruptedService();
        planned.get(0).setMediaTitleSk("Future");
        media.saveAndFlush(planned.get(0));
        media.saveAndFlush(item(page.getDocId(), PlannedChangesService.PLANNED_MEDIA_TABLE, "Second"));
        DocHistory revision = revision(page);
        revision = history.saveAndFlush(revision);
        long revisionId = revision.getId();

        DocDetailsRepository failingDocs = mock(DocDetailsRepository.class, org.mockito.AdditionalAnswers.delegatesTo(docs));
        doThrow(new IllegalStateException("Injected page save failure")).when(failingDocs).saveAndFlush(any(DocDetails.class));
        ReflectionTestUtils.setField(publisher, "ddr", failingDocs);
        assertThrows(IllegalStateException.class, () -> publish(revisionId));
        assertTrue(history.findById(revisionId).orElseThrow().getPublicable());
        assertEquals(originalId, liveMedia().get(0).getId());
        ReflectionTestUtils.setField(publisher, "ddr", docs);

        // A failed replacement leaves a partial live set but the complete source set survives.
        assertThrows(IllegalStateException.class, () -> publish(publisher, interrupted, revisionId));
        assertEquals(1, liveMedia().size());
        assertEquals(2, plannedMedia().size());
        assertTrue(docs.isPlannedMediaInitialized(page.getDocId()));
        assertTrue(history.findById(revisionId).orElseThrow().getPublicable());

        // A later failure in history completion must keep the already completed live set.
        context.getBean(AtomicBoolean.class).set(true);
        assertThrows(IllegalStateException.class, () -> publish(revisionId));
        List<Media> completedMedia = liveMedia();
        assertEquals(2, completedMedia.size());
        assertTrue(history.findById(revisionId).orElseThrow().getPublicable());
        assertFalse(docs.isPlannedMediaInitialized(page.getDocId()));

        assertNotNull(publish(revisionId));
        assertNull(publish(revisionId));
        List<Media> live = liveMedia();
        assertEquals(2, live.size());
        assertEquals(completedMedia.stream().map(Media::getId).sorted().toList(), live.stream().map(Media::getId).sorted().toList());
        Media futureMedia = live.stream().filter(item -> "Future".equals(item.getMediaTitleSk())).findFirst().orElseThrow();
        assertEquals(mediaGroup.getId(), futureMedia.getGroups().get(0).getId());
        assertNotEquals(planned.get(0).getId(), futureMedia.getId());
        assertFalse(docs.isPlannedMediaInitialized(page.getDocId()));
        assertFalse(history.findById(revisionId).orElseThrow().getPublicable());
        assertTrue(live.get(0).getLastUpdate().getTime() <= docs.findById(page.getDocId()).getDateCreated());
    }

    /** An initialized empty set deliberately removes live media instead of copying them again. */
    @Test
    void publishesIntentionallyEmptyMediaSet() {
        originalMedia();
        service.initialize(page.getDocId());
        transaction.executeWithoutResult(status -> {
            List<Media> removed = plannedMedia();
            removed.forEach(item -> item.getGroups().clear());
            media.flush();
            media.deleteAll(removed);
        });
        service.initialize(page.getDocId());
        assertTrue(plannedMedia().isEmpty());
        DocHistory empty = history.saveAndFlush(revision(page));
        assertNotNull(publish(empty.getId()));
        assertTrue(liveMedia().isEmpty());
    }

    /** With either JAR packaging setting, failures preserve sources and successful publication retains backups. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void publishesAssetsOnlyAfterPreflightAndRetainsSourcesUntilCompletion(boolean jarPackaging) throws Exception {
        constants.when(() -> Constants.getBoolean("enableJspJarPackaging")).thenReturn(jarPackaging);
        PlannedChangesService interrupted = interruptedService();
        // All staged assets are published; preflight failure leaves all public files unchanged.
        String privateRoot = PlannedAssetPaths.ROOT + page.getDocId();
        Path source = assets.resolve(privateRoot.substring(1) + "/images/photo.webp");
        Path target = assets.resolve("images/photo.webp");
        Files.createDirectories(source.getParent());
        Files.createDirectories(target.getParent());
        Files.writeString(source, "future image");
        Files.writeString(source.resolveSibling("unused.webp"), "unreferenced image");
        Files.writeString(target, "old image");
        users.when(() -> UsersDB.isFolderWritable(anyString(), anyString())).thenReturn(true);
        service.initialize(page.getDocId());
        Media pdf = item(page.getDocId(), PlannedChangesService.PLANNED_MEDIA_TABLE, "PDF");
        pdf.setMediaLink(privateRoot + "/files/spec.pdf");
        media.saveAndFlush(pdf);
        DocHistory older = revision(page);
        older.setPublicable(false);
        older.setData("<img src='" + privateRoot + "/images/photo.webp'>");
        older = history.saveAndFlush(older);
        long olderId = older.getId();
        DocHistory withFiles = revision(page);
        withFiles.setPerexImage(privateRoot + "/images/photo.webp");
        withFiles.setData("<img srcset='" + privateRoot + "/images/photo.webp 1x, " + privateRoot + "/images/photo.webp?v=1634319328 2x'>!INCLUDE(component.jsp, image=" + privateRoot + "/images/missing.webp)!");
        withFiles = history.saveAndFlush(withFiles);
        long withFilesId = withFiles.getId();
        try (var filesystem = mockStatic(IwcmFsDB.class); var cache = mockStatic(sk.iway.iwcm.Cache.class)) {
            filesystem.when(() -> IwcmFsDB.getVirtualPath(anyString())).thenAnswer(call ->
                "/" + assets.relativize(Path.of(call.getArgument(0, String.class))).toString().replace('\\', '/'));
            sk.iway.iwcm.Cache cacheInstance = mock(sk.iway.iwcm.Cache.class);
            cache.when(sk.iway.iwcm.Cache::getInstance).thenReturn(cacheInstance);
            Path pdfSource = assets.resolve(privateRoot.substring(1) + "/files/spec.pdf");
            Files.createDirectories(pdfSource.getParent());
            Files.writeString(pdfSource, "future PDF");
            Path unreferenced = pdfSource.resolveSibling("nested/unused.pdf");
            Files.createDirectories(unreferenced.getParent());
            Files.writeString(unreferenced, "unreferenced PDF");
            users.when(() -> UsersDB.isFolderWritable(anyString(), eq("/files/nested/"))).thenReturn(false);
            assertThrows(IllegalArgumentException.class, () -> publish(withFilesId));
            assertEquals("old image", Files.readString(target), "Validate unreferenced assets before copying any file");
            users.when(() -> UsersDB.isFolderWritable(anyString(), eq("/files/nested/"))).thenReturn(true);
            assertThrows(IllegalStateException.class, () -> publish(publisher, interrupted, withFilesId));
            assertEquals(privateRoot + "/files/spec.pdf", plannedMedia().get(0).getMediaLink(),
                "Rewriting the live copy must preserve private source URLs for a retry");
            assertTrue(Files.exists(source));
            assertTrue(Files.exists(unreferenced));
            assertEquals(privateRoot + "/images/photo.webp", history.findById(withFilesId).orElseThrow().getPerexImage());
            context.getBean(AtomicBoolean.class).set(true);
            assertThrows(IllegalStateException.class, () -> publish(withFilesId));
            assertTrue(Files.exists(source), "Keep staged assets until history completion succeeds");

            // Boolean save failures must also keep history pending and staged files available for retry.
            List<Long> completedMediaIds = liveMedia()
                .stream().map(Media::getId).sorted().toList();
            DocDetails slave = new DocDetails();
            slave.setDocId(910083);
            slave.setGroupId(1);
            slave.setVirtualPath("/autotest-planned-copy");
            mappings.when(() -> MultigroupMappingDB.getSlaveDocIds(page.getDocId())).thenReturn(List.of(slave.getDocId()));
            when(docsCache.getBasicDocDetails(slave.getDocId(), false)).thenReturn(slave);
            when(docsCache.getDoc(page.getDocId(), -1, false)).thenAnswer(call ->
                DocDetailsToDocHistoryMapper.INSTANCE.docHistoryToDocDetails(history.findById(withFilesId).orElseThrow()));
            docCache.when(() -> DocDB.saveDoc(any(DocDetails.class))).thenReturn(false, true);
            IllegalStateException slaveFailure = assertThrows(IllegalStateException.class, () -> publish(withFilesId));
            assertTrue(slaveFailure.getMessage().contains(Integer.toString(slave.getDocId())));
            assertTrue(history.findById(withFilesId).orElseThrow().getPublicable());
            assertTrue(Files.exists(source));
            assertTrue(Files.exists(unreferenced));

            DocNoteDB noteDB = mock(DocNoteDB.class);
            DocNoteBean publishedNote = mock(DocNoteBean.class);
            when(noteDB.getDocNote(-1, (int) withFilesId)).thenReturn(mock(DocNoteBean.class));
            when(noteDB.getDocNote(page.getDocId(), -1)).thenReturn(publishedNote);
            when(publishedNote.save()).thenReturn(false, true);
            notes.when(DocNoteDB::getInstance).thenReturn(noteDB);
            IllegalStateException noteFailure = assertThrows(IllegalStateException.class, () -> publish(withFilesId));
            assertTrue(noteFailure.getMessage().contains(Integer.toString(page.getDocId())));
            assertTrue(history.findById(withFilesId).orElseThrow().getPublicable());
            assertTrue(Files.exists(source));
            assertTrue(Files.exists(unreferenced));

            DocDetails published = publish(withFilesId);
            assertNotNull(published);
            verify(publishedNote, times(2)).save();
            docCache.verify(() -> DocDB.saveDoc(any(DocDetails.class)), times(3));
            assertEquals(completedMediaIds, liveMedia()
                .stream().map(Media::getId).sorted().toList(), "Retries must preserve the completed live media set");
            mappings.when(() -> MultigroupMappingDB.getSlaveDocIds(page.getDocId())).thenReturn(List.of());
            notes.when(DocNoteDB::getInstance).thenReturn(mock(DocNoteDB.class));
            assertFalse(published.getData().contains(PlannedAssetPaths.ROOT));
            assertEquals("<img srcset='/images/photo.webp 1x, /images/photo.webp?v=1634319328 2x'>!INCLUDE(component.jsp, image=/images/missing.webp)!", published.getData());
            assertEquals("/images/photo.webp", published.getPerexImage());
            assertEquals("/files/spec.pdf", liveMedia().get(0).getMediaLink());
            assertEquals("future image", Files.readString(target));
            assertEquals("future PDF", Files.readString(assets.resolve("files/spec.pdf")));
            assertEquals("old image", Files.readString(assets.resolve(privateRoot.substring(1) + "/backup/" + withFilesId + "/images/photo.webp")));
            assertEquals("unreferenced image", Files.readString(assets.resolve("images/unused.webp")));
            assertEquals("unreferenced PDF", Files.readString(assets.resolve("files/nested/unused.pdf")));
            assertFalse(Files.exists(source.getParent()));
            assertFalse(Files.exists(pdfSource.getParent()));
            DocHistory publishedHistory = history.findById(withFilesId).orElseThrow();
            assertEquals(published.getData(), publishedHistory.getData());
            assertEquals("/images/photo.webp", publishedHistory.getPerexImage());
            assertEquals("<img src='" + privateRoot + "/images/photo.webp'>", history.findById(olderId).orElseThrow().getData());
            assertNull(publish(withFilesId));
        }
    }

    /** Preparing a replacement keeps the old plan; only a successfully saved newer revision supersedes it. */
    @Test
    void replacesOnlyOlderPlansAfterSave() {
        String privateRoot = PlannedAssetPaths.ROOT + page.getDocId();
        service.initialize(page.getDocId());
        DocHistory future = revision(page);
        future.setPublishStartDate(new Date(System.currentTimeMillis() + 60000));
        future = history.saveAndFlush(future);
        assertNull(publish(future.getId()));
        DocDetails replacement = DocDetailsToDocHistoryMapper.INSTANCE.docHistoryToDocDetails(future);
        replacement.setHistoryId(future.getHistoryId());
        service.prepareSave(replacement, user);
        assertTrue(history.findById(future.getId()).orElseThrow().getPublicable(), "Preparing a replacement must keep the existing plan active");
        DocHistory next = revision(page);
        next.setPublishStartDate(future.getPublishStartDate());
        next.setData("<img src='" + privateRoot + "/images/cancel.webp'>");
        next = history.saveAndFlush(next);
        service.completeSave(next);
        assertFalse(history.findById(future.getId()).orElseThrow().getPublicable());
        assertTrue(history.findById(next.getId()).orElseThrow().getPublicable());
        service.completeSave(future);
        assertTrue(history.findById(next.getId()).orElseThrow().getPublicable(), "An older save must not cancel a newer plan");
    }

    /** Cancellation removes only working assets and planned media, preserving live data, history and backups. */
    @Test
    void cancelsWorkingAssetsWithoutChangingLiveDataOrBackups() throws Exception {
        Media original = originalMedia();
        service.initialize(page.getDocId());
        String privateRoot = PlannedAssetPaths.ROOT + page.getDocId();
        DocHistory next = revision(page);
        next.setData("<img src='" + privateRoot + "/images/cancel.webp'>");
        next = history.saveAndFlush(next);
        Path source = assets.resolve(privateRoot.substring(1) + "/images/cancel.webp");
        Path backup = assets.resolve(privateRoot.substring(1) + "/backup/123/images/photo.webp");
        Files.createDirectories(backup.getParent());
        Files.writeString(backup, "old image");
        Files.createDirectories(source.getParent());
        Files.writeString(source, "cancelled image");
        Path cancelledFile = assets.resolve(privateRoot.substring(1) + "/files/nested/cancel.pdf");
        Files.createDirectories(cancelledFile.getParent());
        Files.writeString(cancelledFile, "cancelled file");
        String liveData = docs.findById(page.getDocId()).getData();
        service.cancel(page.getDocId());
        assertFalse(Files.exists(source.getParent()));
        assertFalse(Files.exists(cancelledFile.getParent().getParent()));
        assertFalse(Files.exists(assets.resolve("images/cancel.webp")));
        assertFalse(Files.exists(assets.resolve("files/nested/cancel.pdf")));
        assertEquals(liveData, docs.findById(page.getDocId()).getData());
        assertEquals(next.getData(), history.findById(next.getId()).orElseThrow().getData());
        assertEquals("old image", Files.readString(backup));
        assertFalse(history.findById(next.getId()).orElseThrow().getPublicable());
        assertNull(publish(next.getId()));
        assertFalse(docs.isPlannedMediaInitialized(page.getDocId()));
        assertEquals(original.getId(), liveMedia().get(0).getId());
        assertTrue(plannedMedia().isEmpty());
    }

    /** Different publisher instances cannot write the same page while the first publication is in progress. */
    @Test
    void preventsOverlappingPublicationAcrossPublisherInstances() throws Exception {
        originalMedia();
        service.initialize(page.getDocId());
        long historyId = history.saveAndFlush(revision(page)).getId();
        CountDownLatch beforePageWrite = new CountDownLatch(1);
        CountDownLatch allowPageWrite = new CountDownLatch(1);
        DocDetailsRepository blockedDocs = mock(DocDetailsRepository.class, org.mockito.AdditionalAnswers.delegatesTo(docs));
        doAnswer(call -> {
            beforePageWrite.countDown();
            assertTrue(allowPageWrite.await(20, TimeUnit.SECONDS), "The test must release the first publisher");
            return docs.saveAndFlush(call.getArgument(0));
        }).when(blockedDocs).saveAndFlush(any(DocDetails.class));
        DocDetailsRepository competingDocs = mock(DocDetailsRepository.class, org.mockito.AdditionalAnswers.delegatesTo(docs));
        DocPublishService firstPublisher = publisher(blockedDocs);
        DocPublishService secondPublisher = publisher(competingDocs);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var first = executor.submit(() -> publishInWorker(firstPublisher, historyId));
            assertTrue(beforePageWrite.await(20, TimeUnit.SECONDS), "The first publisher must reach the write boundary");
            assertNull(publish(secondPublisher, service, historyId));
            verifyNoInteractions(competingDocs);
            assertTrue(history.findById(historyId).orElseThrow().getPublicable());
            allowPageWrite.countDown();
            assertNotNull(first.get(20, TimeUnit.SECONDS));
            assertFalse(history.findById(historyId).orElseThrow().getPublicable());
            assertEquals("Future content", docs.findById(page.getDocId()).getData());
            assertEquals(1, liveMedia().size());
        } finally {
            allowPageWrite.countDown();
            executor.shutdown();
            if (!executor.awaitTermination(20, TimeUnit.SECONDS)) {
                executor.shutdownNow();
                fail("Publisher worker did not terminate before fixture cleanup");
            }
        }
    }

    /** Unrewritable body and media references must not cancel or overwrite the existing plan. */
    @ParameterizedTest
    @CsvSource({"body,foreign", "media,foreign", "body,urlEncoded", "media,urlEncoded", "body,htmlEncoded", "media,htmlEncoded"})
    void rejectsUnrewritableReferencesWithoutCancellingPlan(String target, String variant) {
        originalMedia();
        service.initialize(page.getDocId());
        DocHistory pending = history.saveAndFlush(revision(page));
        DocDetails replacement = DocDetailsToDocHistoryMapper.INSTANCE.docHistoryToDocDetails(pending);
        String root = PlannedAssetPaths.ROOT + page.getDocId();
        String reference = switch (variant) {
            case "foreign" -> PlannedAssetPaths.ROOT + (page.getDocId() + 1) + "/images/foreign.webp";
            case "urlEncoded" -> root.replace("/", "%2F") + "%2Fimages%2Fphoto.webp";
            case "htmlEncoded" -> root.replace("/", "&#47;") + "&#47;images&#47;photo.webp";
            default -> throw new IllegalArgumentException(variant);
        };
        Media planned = plannedMedia().get(0);
        if ("body".equals(target)) replacement.setData("<img src='" + reference + "'>");
        else {
            planned.setMediaLink(reference);
            media.saveAndFlush(planned);
        }
        String submittedBody = replacement.getData();
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service.prepareSave(replacement, user));
        assertEquals(Prop.getInstance().getText("planned.unrewritableReferences"), error.getMessage());
        assertEquals(submittedBody, replacement.getData());
        assertEquals(pending.getId(), service.activeHistory(page.getDocId()));
        assertEquals(pending.getData(), history.findById(pending.getId()).orElseThrow().getData());
        assertEquals("Live content", docs.findById(page.getDocId()).getData());
        assertEquals(planned.getMediaLink(), plannedMedia().get(0).getMediaLink());
        assertTrue(docs.isPlannedMediaInitialized(page.getDocId()));
    }

    /** Save validation simulates rewriting but retains private URLs for preview and later publication. */
    @Test
    void acceptsOwnReferencesWithoutRewritingSources() {
        originalMedia();
        service.initialize(page.getDocId());
        DocHistory pending = history.saveAndFlush(revision(page));
        DocDetails replacement = DocDetailsToDocHistoryMapper.INSTANCE.docHistoryToDocDetails(pending);
        String root = PlannedAssetPaths.ROOT + page.getDocId();
        String body = "<img src='" + root + "/images/photo.webp?w=200&amp;v=old#view'>";
        String link = root + "/files/future.pdf?download=1#page=2";
        replacement.setData(body);
        Media planned = plannedMedia().get(0);
        planned.setMediaLink(link);
        media.saveAndFlush(planned);
        service.prepareSave(replacement, user);
        assertEquals(body, replacement.getData());
        assertEquals(link, plannedMedia().get(0).getMediaLink());
        assertEquals(pending.getId(), service.activeHistory(page.getDocId()));
        assertEquals(pending.getData(), history.findById(pending.getId()).orElseThrow().getData());
        assertEquals("Live content", docs.findById(page.getDocId()).getData());
    }

    private <T> MockedStatic<T> register(MockedStatic<T> mocked) {
        staticMocks.add(mocked);
        return mocked;
    }

    private DocPublishService publisher(DocDetailsRepository documents) {
        DocPublishService result = new DocPublishService();
        ReflectionTestUtils.setField(result, "ddr", documents);
        ReflectionTestUtils.setField(result, "dhr", context.getBean("publicationHistory", DocHistoryRepository.class));
        return result;
    }

    private Media originalMedia() {
        Media original = item(page.getDocId(), "documents", "Original");
        original.getGroups().add(mediaGroup);
        return media.saveAndFlush(original);
    }

    private List<Media> plannedMedia() {
        return media.findAllByMediaFkIdAndMediaFkTableNameAndDomainId(page.getDocId(), PlannedChangesService.PLANNED_MEDIA_TABLE, 1);
    }

    private List<Media> liveMedia() {
        return media.findAllByMediaFkIdAndMediaFkTableNameAndDomainId(page.getDocId(), "documents", 1);
    }

    private PlannedChangesService interruptedService() {
        MediaRepository failingMedia = mock(MediaRepository.class, org.mockito.AdditionalAnswers.delegatesTo(media));
        doAnswer(call -> {
            media.saveAndFlush(call.getArgument(0));
            throw new IllegalStateException("Injected failure after a committed media copy");
        }).when(failingMedia).saveAndFlush(any(Media.class));
        return new PlannedChangesService(docs, history, failingMedia);
    }

    private DocDetails publish(long historyId) {
        return publish(publisher, service, historyId);
    }

    private DocDetails publish(DocPublishService selectedPublisher, PlannedChangesService selectedService, long historyId) {
        try (var planned = mockStatic(PlannedChangesService.class)) {
            planned.when(PlannedChangesService::getInstance).thenReturn(selectedService);
            return selectedPublisher.copyDHistory(history.findById(historyId).orElseThrow(), docsCache);
        }
    }

    private DocDetails publishInWorker(DocPublishService worker, long historyId) {
        // Mockito static mocks are thread-local: reproduce only the publication infrastructure.
        try (var workerAccess = mockStatic(PlannedAccess.class); var workerGroups = mockStatic(GroupsDB.class);
             var workerTools = mockStatic(Tools.class, CALLS_REAL_METHODS);
             var workerUsers = mockStatic(UsersDB.class); var workerDomains = mockStatic(CloudToolsForCore.class);
             var workerDocs = mockStatic(DocDB.class); var workerAudit = mockStatic(Adminlog.class);
             var workerMappings = mockStatic(MultigroupMappingDB.class); var workerNotes = mockStatic(DocNoteDB.class);
             var workerConstants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            workerAccess.when(PlannedAccess::enabled).thenReturn(true);
            workerNotes.when(DocNoteDB::getInstance).thenReturn(mock(DocNoteDB.class));
            workerConstants.when(() -> Constants.getBoolean("webpagesNotifyAutorOnPublish")).thenReturn(false);
            workerDocs.when(() -> DocDB.getRootGroupL(anyInt(), any(), anyInt())).thenReturn(new int[] {1, 0, 0});
            workerTools.when(() -> Tools.getRealPath(anyString())).thenAnswer(call -> assets.resolve(((String)call.getArgument(0)).substring(1)).toString());
            workerGroups.when(GroupsDB::getInstance).thenReturn(groupDB);
            workerUsers.when(() -> UsersDB.getUser(anyInt())).thenReturn(user);
            workerDomains.when(CloudToolsForCore::getDomainId).thenReturn(1);
            workerDomains.when(CloudToolsForCore::getDomainName).thenReturn(group.getDomainName());
            DocDBForTest.stubInstances(workerDocs, docsCache);
            return publish(worker, service, historyId);
        }
    }

    private static Media item(int docId, String table, String title) {
        Media item = new Media();
        item.setMediaFkId(docId);
        item.setMediaFkTableName(table);
        item.setMediaTitleSk(title);
        item.setMediaSortOrder(20);
        item.setMediaLink("/files/current.pdf");
        item.setDomainId(1);
        item.setGroups(new ArrayList<>());
        return item;
    }

    private static DocHistory revision(DocDetails page) {
        DocHistory revision = DocDetailsToDocHistoryMapper.INSTANCE.docDetailsToDocHistory(page);
        revision.setPublicable(true);
        revision.setActual(false);
        revision.setPublishStartDate(new Date(System.currentTimeMillis() - 1000));
        revision.setData("Future content");
        revision.setSaveDate(new Date());
        return revision;
    }

    @Configuration
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = {DocDetailsRepository.class, MediaRepository.class, ManagementKeywordsRepository.class},
        includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {DocDetailsRepository.class, DocHistoryRepository.class, MediaRepository.class, ManagementKeywordsRepository.class, GooglePositionRepository.class}))
    static class RepositoryConfiguration {
        @Bean
        LocalContainerEntityManagerFactoryBean entityManagerFactory() {
            LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
            factory.setPersistenceUnitName("planned-autotest-" + UUID.randomUUID());
            factory.setPersistenceProvider(new WebJETPersistenceProvider());
            factory.setDataSource(DBPool.getInstance().getDataSource("iwcm"));
            factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
            factory.setManagedTypes(PersistenceManagedTypes.of(ManagementKeywordsEntity.class.getName(), GooglePositionEntity.class.getName(), DocDetails.class.getName(), DocHistory.class.getName(), Media.class.getName(), MediaGroupBean.class.getName(),
                "sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter", "sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter",
                "sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave", "sk.iway.iwcm.system.jpa.PageTitleAttributeConverter",
                "sk.iway.iwcm.system.jpa.XssAttributeConverter",
                "sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter", "sk.iway.iwcm.users.jpa.UserBasicDtoConverter"));
            factory.setJpaPropertyMap(Map.of("eclipselink.session.customizer", "sk.iway.webjet.v9.JpaSessionCustomizer", "eclipselink.weaving", "false", "eclipselink.ddl-generation", "none", "eclipselink.logging.level", "WARNING"));
            return factory;
        }

        @Bean({"transactionManager", "webjet2022TransactionManager"})
        PlatformTransactionManager transactionManager(EntityManagerFactory factory) { return new JpaTransactionManager(factory); }

        @Bean
        DocHistoryRepository publicationHistory(@org.springframework.beans.factory.annotation.Qualifier("docHistoryRepository") DocHistoryRepository repository, AtomicBoolean failPublication) {
            return (DocHistoryRepository) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {DocHistoryRepository.class}, (proxy, method, args) -> {
                if (method.getName().equals("updatePublicableAndActual") && failPublication.getAndSet(false)) throw new IllegalStateException("Injected database failure");
                try { return method.invoke(repository, args); }
                catch (java.lang.reflect.InvocationTargetException exception) { throw exception.getCause(); }
            });
        }

        @Bean
        AtomicBoolean failPublication() { return new AtomicBoolean(); }

        @Bean
        PageKeywordsService pageKeywordsService(ManagementKeywordsRepository keywords, GooglePositionRepository positions, DocDetailsRepository documents) {
            return new PageKeywordsService(keywords, positions, documents);
        }

        @Bean
        PlannedChangesService plannedChangesService(DocDetailsRepository docs, @org.springframework.beans.factory.annotation.Qualifier("publicationHistory") DocHistoryRepository histories, MediaRepository media) {
            return new PlannedChangesService(docs, histories, media);
        }
    }
}
