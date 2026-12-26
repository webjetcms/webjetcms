package sk.iway.iwcm.system.fulltext.lucene;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.lucene.store.SimpleFSDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.system.fulltext.FulltextSearch;
import sk.iway.iwcm.system.fulltext.cdb.CdbFactory;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies node isolation, storage compatibility and exclusive ownership of the Lucene root. */
class LuceneIndexStorageTest extends BaseWebjetTest {
    @TempDir
    Path temp;
    private Path web;
    private Path external;
    private MockedStatic<Constants> constants;

    @BeforeEach
    void setUp() throws IOException {
        web = Files.createDirectory(temp.resolve("web")).toRealPath();
        external = Files.createDirectory(temp.resolve("external"));
        constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
        constants.when(Constants::getServletContext).thenReturn(new MockServletContext() {
            @Override public String getRealPath(String path) { return web.toString(); }
        });
        configure("cloudStaticFilesDir", external.toString());
        configure("clusterNames", "");
        configure("clusterMyNodeName", "");
    }

    @AfterEach
    void tearDown() {
        constants.close();
    }

    private void configure(String key, String value) {
        constants.when(() -> Constants.getStringNoDomainAlias(key)).thenReturn(value);
    }

    /** A local installation keeps its original path and the external standalone root omits the domain. */
    @Test
    void resolvesAutomaticRoots() throws IOException {
        assertEquals("auto", Constants.getString("luceneIndexDir"));
        assertEquals(external.resolve("WEB-INF/lucene_index/standalone"), LuceneIndexStorage.resolveIndexDirectory());
        configure("cloudStaticFilesDir", "");
        assertEquals(web.resolve("WEB-INF/lucene_index"), LuceneIndexStorage.resolveIndexDirectory());
        Files.createDirectory(web.resolve("static-files"));
        configure("cloudStaticFilesDir", "{FILE_ROOT}static-files/");
        assertEquals(web.resolve("static-files/WEB-INF/lucene_index/standalone"), LuceneIndexStorage.resolveIndexDirectory());
        assertFalse(Files.exists(external.resolve("WEB-INF")));
    }

    /** The first request domain must not determine the index location for the whole application. */
    @Test
    void ignoresDomainOverridesEvenOnFirstAccess() throws IOException {
        String domain = "lucene-storage-test.example";
        RequestBean request = new RequestBean();
        request.setDomain(domain);
        configure("clusterMyNodeName", "node1");
        try (var requests = mockStatic(SetCharacterEncodingFilter.class); var domains = mockStatic(MultiDomainFilter.class)) {
            constants.when(Constants::isConstantsAliasSearch).thenReturn(true);
            requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(request);
            domains.when(() -> MultiDomainFilter.getDomainAlias(domain)).thenReturn(domain);
            Constants.setString(domain + "-luceneIndexDir", "/WEB-INF/other/");
            Constants.setString(domain + "-cloudStaticFilesDir", web.toString());
            try {
                assertEquals(web.toString(), Constants.getString("cloudStaticFilesDir"));
                assertEquals("auto", Constants.getString("luceneIndexDir"));
                assertEquals(external.resolve("WEB-INF/lucene_index/node1"), LuceneIndexStorage.resolveIndexDirectory());
            } finally {
                Constants.deleteConstant(domain + "-luceneIndexDir");
                Constants.deleteConstant(domain + "-cloudStaticFilesDir");
            }
        }
    }

    /** Two nodes can use the same mount concurrently without picking up an older web root index. */
    @Test
    void isolatesNodesWithoutMigratingExistingFiles() throws IOException {
        Path legacy = Files.createDirectories(web.resolve("WEB-INF/lucene_index/sk")).resolve("segments_1");
        Files.writeString(legacy, "old index");
        configure("clusterNames", "node1,node2");
        configure("clusterMyNodeName", "node1");
        try (var first = new LuceneIndexStorage(); var second = new LuceneIndexStorage()) {
            Path root = first.open();
            assertEquals(external.resolve("WEB-INF/lucene_index/node1"), root);
            assertFalse(Files.exists(root.resolve("sk")));
            Files.createDirectory(root.resolve("sk"));
            configure("clusterMyNodeName", "node2");
            assertEquals(external.resolve("WEB-INF/lucene_index/node2"), second.open());
            assertFalse(Files.exists(second.open().resolve("sk")));
            assertEquals(root, first.open());
            assertEquals("old index", Files.readString(legacy));
        }
    }

    /** Kubernetes node names are already shortened by the cluster startup code. */
    @Test
    void usesConfiguredHostnameSuffix() throws IOException {
        configure("clusterNames", "auto");
        constants.when(() -> Constants.getBoolean("clusterHostnameTrimFromEnd")).thenReturn(true);
        String node = ReflectionTestUtils.invokeMethod(InitServlet.class, "trimHostname", "webjet-production-0123456789-abcde");
        assertEquals("0123456789-abcde", node);
        configure("clusterMyNodeName", node);
        assertEquals(external.resolve("WEB-INF/lucene_index/0123456789-abcde"), LuceneIndexStorage.resolveIndexDirectory());
    }

    /** Virtual overrides retain their original meaning and file: accepts an absolute node-local path. */
    @Test
    void supportsExplicitPathsAndNodeMacro() throws IOException {
        configure("clusterMyNodeName", "node1");
        configure("luceneIndexDir", "/WEB-INF/lucene_index/");
        assertEquals(web.resolve("WEB-INF/lucene_index"), LuceneIndexStorage.resolveIndexDirectory());
        configure("luceneIndexDir", "WEB-INF/custom/{CLUSTER_NAME}/");
        assertEquals(web.resolve("WEB-INF/custom/node1"), LuceneIndexStorage.resolveIndexDirectory());
        configure("luceneIndexDir", "file:" + temp + "/local index/");
        assertEquals(temp.resolve("local index"), LuceneIndexStorage.resolveIndexDirectory());
        configure("luceneIndexDir", "file:" + temp + "/indexes/{CLUSTER_NAME}/");
        assertEquals(temp.resolve("indexes/node1"), LuceneIndexStorage.resolveIndexDirectory());
    }

    /** A second owner is refused until the first one closes, even for an explicit shared path. */
    @Test
    void refusesConcurrentOwnersAndReleasesOnShutdown() throws IOException {
        configure("luceneIndexDir", "file:" + external);
        try (var second = new LuceneIndexStorage()) {
            try (var first = new LuceneIndexStorage()) {
                assertEquals(external, first.open());
                configure("clusterMyNodeName", "node2");
                assertThrows(IOException.class, second::open);
            }
            assertEquals(external, second.open());
        }
    }

    /** Cluster configuration errors must never send multiple nodes to a fallback directory. */
    @Test
    void rejectsMissingOrInvalidNodeNames() throws IOException {
        configure("clusterNames", "auto");
        try (var storage = new LuceneIndexStorage()) {
            for (String node : List.of("", ".", "..", "../node", "node/2", "node\\2", "{DOMAIN_NAME}")) {
                configure("clusterMyNodeName", node);
                assertThrows(IOException.class, storage::open, node);
            }
        }
        assertFalse(Files.exists(external.resolve("WEB-INF")));
        assertFalse(Files.exists(web.resolve("WEB-INF")));
    }

    /** Neither invalid overrides nor a missing external mount permit writes to the web root. */
    @Test
    void rejectsUnavailableStorageWithoutFallback() throws IOException {
        Path missing = temp.resolve("missing");
        try (var storage = new LuceneIndexStorage()) {
            for (String path : List.of(missing.toString(), Files.createFile(temp.resolve("file")).toString(),
                    "relative/", temp + "/{DOMAIN_NAME}")) {
                configure("cloudStaticFilesDir", path);
                assertThrows(IOException.class, storage::open, path);
            }
            for (String path : List.of("file:", "file:relative", "file:" + temp + "/{UNKNOWN}")) {
                configure("luceneIndexDir", path);
                assertThrows(IOException.class, storage::open, path);
            }
        }
        assertFalse(Files.exists(missing));
        assertFalse(Files.exists(web.resolve("WEB-INF")));
    }

    /** Language indexes and both kinds of dictionary use the locked root, with no sibling access. */
    @Test
    void resolvesLanguageAndDictionaryFilesUnderOneRoot() throws IOException {
        try (var storage = new LuceneIndexStorage(); var caches = mockStatic(Cache.class)) {
            Path root = storage.open();
            Cache cache = mock(Cache.class);
            caches.when(Cache::getInstance).thenReturn(cache);
            try (var application = mockStatic(LuceneIndexStorage.class)) {
                application.when(LuceneIndexStorage::root).thenReturn(root);
                application.when(() -> LuceneIndexStorage.languageName(anyString())).thenCallRealMethod();
                try (var dir = (SimpleFSDirectory) FulltextSearch.getIndexDirectory("sk")) {
                    assertEquals(root.resolve("sk").toRealPath(), dir.getDirectory().toPath().toRealPath());
                }
                assertEquals(root.resolve("lemmas/sk.cdb"), CdbFactory.dictionaryPath("sk", CdbFactory.Type.LEMMAS));
                assertEquals(root.resolve("synonyms/sk.cdb"), CdbFactory.dictionaryPath("sk", CdbFactory.Type.SYNONYMS));
                assertThrows(IOException.class, () -> FulltextSearch.getIndexDirectory("../node2"));
                assertThrows(IOException.class, () -> CdbFactory.dictionaryPath("../node2", CdbFactory.Type.LEMMAS));
            }
        }
    }
}
