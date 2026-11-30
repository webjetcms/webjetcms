package sk.iway.iwcm.rag.vectorstore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.rag.search.SemanticSearchService;
import sk.iway.iwcm.rag.service.RagEntityType;
import sk.iway.iwcm.rag.vectorjpa.EmbeddingChunkEntity;
import sk.iway.iwcm.rag.vectorjpa.EmbeddingChunkRepository;
import sk.iway.iwcm.rag.vectorjpa.EmbeddingChunkStatus;
import sk.iway.iwcm.rag.vectorjpa.VectorJpaConfig;
import sk.iway.iwcm.system.multidomain.DomainRequestBeanScope;

/** Exercises the production jTDS transport, EclipseLink repository and vector SQL on a disposable database. */
@EnabledIfEnvironmentVariable(named = "WEBJET_MSSQL_TEST_PORT", matches = "[0-9]+")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MsSqlVectorStoreIntegrationTest {
    private static final float[] QUERY_VECTOR = {7, 0};
    private final VectorStore store = new VectorStoreRouter(new PgVectorStore(), new MariaDbVectorStore(), new MsSqlVectorStore());
    private MockedStatic<DBPool> pools;
    private MockedStatic<Constants> config;
    private AnnotationConfigApplicationContext context;
    private EmbeddingChunkRepository chunks;
    private long entityId;
    private JdbcTemplate database;
    private JdbcTemplate master;
    private final String catalog = "webjet_rag_test_" + UUID.randomUUID().toString().replace("-", "");
    private final boolean fulltextInstalled = !"0".equals(System.getenv("WEBJET_MSSQL_TEST_FTS"));

    @BeforeAll
    void connectToDisposableSqlServer() {
        String url = "jdbc:jtds:sqlserver://127.0.0.1:" + System.getenv("WEBJET_MSSQL_TEST_PORT") + "/";
        String password = System.getenv("WEBJET_DB_PASS");
        JdbcTemplate admin = new JdbcTemplate(new DriverManagerDataSource(url + "master", "sa", password));
        assertEquals(17, admin.queryForObject("SELECT CAST(SERVERPROPERTY('ProductMajorVersion') AS INT)", Integer.class));
        assertEquals(fulltextInstalled, admin.queryForObject("SELECT FULLTEXTSERVICEPROPERTY('IsFullTextInstalled')", Boolean.class));
        admin.execute("CREATE DATABASE " + catalog);
        master = admin;
        var dataSource = new DriverManagerDataSource(url + catalog, "sa", password);
        database = new JdbcTemplate(dataSource);
        DBPool pool = mock(DBPool.class);
        when(pool.getDataSource("rag_jpa")).thenReturn(dataSource);
        pools = mockStatic(DBPool.class);
        pools.when(DBPool::getInstance).thenReturn(pool);
        pools.when(() -> DBPool.getConnection("rag_jpa")).thenAnswer(call -> dataSource.getConnection());
        config = mockStatic(Constants.class);
        config.when(() -> Constants.getBoolean("ragSemanticSearchEnabled")).thenReturn(true);
        config.when(() -> Constants.getInt("ragEmbeddingDimensions")).thenReturn(QUERY_VECTOR.length);
        assertEquals(VectorStoreType.MSSQL, VectorStoreDataSourceResolver.resolve().backend());
        assertTrue(store.initializeSchema());
        context = new AnnotationConfigApplicationContext(VectorJpaConfig.class);
        chunks = context.getBean(EmbeddingChunkRepository.class);
    }

    @AfterAll
    void closePersistence() {
        try {
            if (context != null) context.close();
        } finally {
            if (config != null) config.close();
            if (pools != null) pools.close();
            if (master != null) master.execute("DROP DATABASE " + catalog);
        }
    }

    @BeforeEach
    void startWithEmptyChunks() {
        config.when(() -> Constants.getString("ragSearchDistanceMetric")).thenReturn("cosine");
        config.when(() -> Constants.getBoolean("ragHybridFtsUseIlikeFallback")).thenReturn(false);
        config.when(() -> Constants.getInt("ragEmbeddingDimensions")).thenReturn(QUERY_VECTOR.length);
        if (store.isAvailableAndInitialized()) chunks.deleteAllInBatch();
        else resetDimensions(QUERY_VECTOR.length);
    }

    private void resetDimensions(int dimensions) {
        config.when(() -> Constants.getInt("ragEmbeddingDimensions")).thenReturn(dimensions);
        assertTrue(store.resetDimensions(dimensions));
        assertTrue(store.isAvailableAndInitialized());
    }

    @Test
    void writesAndSearchesLargeVectorsWithinTheirScope() {
        resetDimensions(1536);
        var first = chunk("first", "/Docs/first", 0);
        var second = chunk("second", "/Docs/second", 0);
        float[] vector = new float[1536];
        for (int i = 0; i < vector.length; i++) vector[i] = (i + 1) / 1537f;
        assertTrue(VectorStoreSql.vectorToString(vector).length() > 8000);
        store.updateEmbeddingBatch(List.of(first.getId(), second.getId()), List.of(vector, vector));
        var matches = store.search(vector, "provider", "model", null, 0, "sk", 2, null);
        assertEquals(List.of(first.getId(), second.getId()), matches.stream().map(VectorSearchResult::getChunkId).toList());
        assertTrue(store.search(vector, "other", "model", null, 0, "sk", 1, null).isEmpty());
        assertTrue(store.search(vector, "provider", "other", null, 0, "sk", 1, null).isEmpty());
        assertTrue(store.search(vector, "provider", "model", null, 0, "cs", 1, null).isEmpty());
        assertTrue(store.initializeSchema());
        assertFalse(store.resetDimensions(0));
        assertFalse(store.resetDimensions(1999));
        config.when(() -> Constants.getInt("ragEmbeddingDimensions")).thenReturn(768);
        assertFalse(store.initializeSchema());
        assertArrayEquals(vector, storedVectors(first, 0).get(first.getContentHash()), 0.000001f);
        assertTrue(storedVectors(first, 1).isEmpty());
    }

    @Test
    void retriesValidBatchRowsAndClearsErrorsOnRepair() {
        var first = chunk("first", "/Docs/first", 0);
        var second = chunk("second", "/Docs/second", 0);
        assertThrows(IllegalStateException.class, () -> store.updateEmbeddingBatch(
            List.of(first.getId(), second.getId()), List.of(QUERY_VECTOR, new float[]{1})));
        assertEquals(EmbeddingChunkStatus.COMPLETED, chunks.findById(first.getId()).orElseThrow().getStatus());
        var failed = chunks.findById(second.getId()).orElseThrow();
        assertEquals(EmbeddingChunkStatus.ERROR, failed.getStatus());
        assertFalse(failed.getErrorMessage().isBlank());
        store.updateEmbedding(second.getId(), QUERY_VECTOR);
        assertNull(chunks.findById(second.getId()).orElseThrow().getErrorMessage());
    }

    @Test
    void initializesAndChecksSharedDimensionsFromATenantRequest() {
        String tenant = "schema-test.example";
        config.when(() -> Constants.getInt("ragEmbeddingDimensions")).thenAnswer(call -> {
            RequestBean request = SetCharacterEncodingFilter.getCurrentRequestBean();
            return request != null && tenant.equals(request.getDomain()) ? 768 : 1024;
        });
        database.execute("DROP TABLE rag_embedding_chunks");
        try (DomainRequestBeanScope ignored = DomainRequestBeanScope.open(tenant)) {
            RequestBean tenantRequest = SetCharacterEncodingFilter.getCurrentRequestBean();
            assertEquals(768, Constants.getInt("ragEmbeddingDimensions"));
            assertTrue(store.initializeSchema());
            assertEquals(1024, database.queryForObject("""
                SELECT vector_dimensions FROM sys.columns
                WHERE object_id = OBJECT_ID('rag_embedding_chunks') AND name = 'embedding'
                """, Integer.class));
            assertTrue(store.isAvailableAndInitialized());
            assertSame(tenantRequest, SetCharacterEncodingFilter.getCurrentRequestBean());
        }
        assertTrue(store.isAvailableAndInitialized());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 1998})
    void replacesOldChunksAndPersistsResizedVectors(int dimensions) {
        chunk("old", "/Docs/old", 0);
        resetDimensions(dimensions);
        assertEquals(0, chunks.count());
        var hit = chunk("resized", "/Docs/new", 0);
        float[] vector = new float[dimensions];
        vector[dimensions - 1] = 1;
        store.updateEmbedding(hit.getId(), vector);
        assertArrayEquals(vector, storedVectors(hit, 0).get(hit.getContentHash()));
    }

    @ParameterizedTest
    @CsvSource({
        "cosine,        close, large,   1,  0.8",
        "l2,            close, large,   1,  0.0625",
        "inner_product, large, close, 112, 49"
    })
    void ranksFilteredChunks(String metric, String first, String second, double firstScore, double secondScore) {
        String root = "/Docs/[10%_!]";
        indexMarkdown("close", root + "/a", 0, QUERY_VECTOR);
        indexMarkdown("large", root + "/b", 0, new float[]{16, 12});
        indexMarkdown("case", "/docs/[10%_!]/c", 0, QUERY_VECTOR);
        indexMarkdown("domain", root + "/d", 1, QUERY_VECTOR);
        assertEquals(2, chunks.findByEntityTypeAndDomainIdAndSourcePathStartingWith(
            RagEntityType.MARKDOWN, 0, root + "/").size());
        config.when(() -> Constants.getString("ragSearchDistanceMetric")).thenReturn(metric);
        assertTrue(store.recreateIndex());
        var results = store.search(QUERY_VECTOR, "provider", "model", RagEntityType.MARKDOWN, 0, "sk", 2, Map.of("sourceRoots", List.of(root)));
        assertEquals(List.of(first, second), results.stream().map(VectorSearchResult::getChunkText).toList());
        assertEquals(firstScore, results.get(0).getSimilarity(), 0.000001);
        assertEquals(secondScore, results.get(1).getSimilarity(), 0.000001);
    }

    @Test
    void appliesDocumentFolderRestrictionsBeforeTakingTheTopResult() {
        EmbeddingChunkEntity outside = chunk("outside", null, 1);
        outside.setEntityType(RagEntityType.DOCUMENT);
        outside.setRootGroupL1(9);
        chunks.saveAndFlush(outside);
        EmbeddingChunkEntity inside = chunk("inside", null, 1);
        inside.setEntityType(RagEntityType.DOCUMENT);
        inside.setGroupId(10);
        chunks.saveAndFlush(inside);
        store.updateEmbeddingBatch(List.of(outside.getId(), inside.getId()), List.of(QUERY_VECTOR, new float[]{3, 4}));
        var results = store.search(QUERY_VECTOR, "provider", "model", RagEntityType.DOCUMENT, 1, "sk", 1,
            Map.of("rootGroupL1", List.of(5), "rootGroups", List.of(10)));
        assertEquals(List.of(inside.getId()), results.stream().map(VectorSearchResult::getChunkId).toList());
    }

    @Test
    void canSearchWithoutAFulltextIndexAndRestoreIt() {
        database.execute("DROP TABLE rag_embedding_chunks");
        if (fulltextInstalled) {
            database.execute("DROP FULLTEXT CATALOG webjet_rag");
            database.execute("""
                CREATE TRIGGER deny_rag_catalog ON DATABASE FOR CREATE_FULLTEXT_CATALOG
                AS THROW 50000, 'Full-text catalogs are managed by the DBA', 1
                """);
        }
        try {
            assertFalse(store.isAvailableAndInitialized());
            assertTrue(new SemanticSearchService(null, store, null, null, null).isAvailable());
            assertTrue(store.isAvailableAndInitialized());
            var hit = indexMarkdown("lupine", "/Docs/flower", 0, QUERY_VECTOR);
            var matches = store.search(QUERY_VECTOR, "provider", "model", RagEntityType.MARKDOWN, 0, "sk", 1, null);
            assertEquals(hit.getId(), matches.get(0).getChunkId());
            assertTrue(fulltext("lupine", null).isEmpty());
            config.when(() -> Constants.getBoolean("ragHybridFtsUseIlikeFallback")).thenReturn(true);
            assertEquals(hit.getId(), fulltext("upin", null).get(0).getChunkId());
        } finally {
            if (fulltextInstalled) database.execute("DROP TRIGGER deny_rag_catalog ON DATABASE");
            assertTrue(store.initializeSchema());
        }
        assertEquals(fulltextInstalled, database.queryForObject(
            "SELECT COUNT(*) FROM sys.fulltext_indexes WHERE object_id = OBJECT_ID('rag_embedding_chunks') AND is_enabled = 1", Boolean.class));
    }

    @Test
    @DisabledIfEnvironmentVariable(named = "WEBJET_MSSQL_TEST_FTS", matches = "0")
    void searchesFulltextAndLiteralSubstrings() throws InterruptedException {
        var hit = indexMarkdown("Žltý tulipán heliotrope", "/Docs/page", 0, QUERY_VECTOR);
        indexMarkdown("heliotrope", "/docs/page", 0, QUERY_VECTOR);
        Map<String, Object> nativeOnly = Map.of("sourceRoot", "/Docs", "hybridFtsUseIlikeFallback", false);
        var results = fulltext("heliotrope", nativeOnly);
        long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
        while (results.isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(250);
            results = fulltext("heliotrope", nativeOnly);
        }
        assertEquals(List.of(hit.getId()), results.stream().map(VectorSearchResult::getChunkId).toList());
        assertEquals(hit.getChunkText(), results.get(0).getChunkText());
        assertTrue(fulltext("eliotro", nativeOnly).isEmpty());
        var fallback = fulltext("eliotro", Map.of("sourceRoot", "/Docs", "hybridFtsUseIlikeFallback", true));
        assertEquals(List.of(hit.getId()), fallback.stream().map(VectorSearchResult::getChunkId).toList());
    }

    private List<VectorSearchResult> fulltext(String query, Map<String, Object> options) {
        return store.searchFulltext(query, "provider", "model", RagEntityType.MARKDOWN, 0, "sk", 2, options);
    }

    private Map<String, float[]> storedVectors(EmbeddingChunkEntity chunk, int domain) {
        return store.getExistingEmbeddingsByHash("MARKDOWN", chunk.getEntityId(), "provider", "model", domain);
    }

    private EmbeddingChunkEntity indexMarkdown(String text, String path, int domain, float[] embedding) {
        var chunk = chunk(text, path, domain);
        store.updateEmbedding(chunk.getId(), embedding);
        return chunk;
    }

    private EmbeddingChunkEntity chunk(String text, String path, int domain) {
        EmbeddingChunkEntity chunk = new EmbeddingChunkEntity();
        chunk.setEntityType(RagEntityType.MARKDOWN);
        chunk.setEntityId(++entityId);
        chunk.setChunkIndex(0);
        chunk.setContentHash("hash" + entityId);
        chunk.setChunkText(text);
        chunk.setSourcePath(path);
        chunk.setDomainId(domain);
        chunk.setLanguage("sk");
        chunk.setDimensions(Constants.getInt("ragEmbeddingDimensions"));
        chunk.setEmbeddingProvider("provider");
        chunk.setEmbeddingModel("model");
        return chunks.saveAndFlush(chunk);
    }
}
