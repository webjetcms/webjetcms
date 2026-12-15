package sk.iway.iwcm.rag.vectorstore;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.rag.service.RagEntityType;
import sk.iway.iwcm.rag.service.RagSettingsService;

/** Native SQL Server 2025 vector storage, exact nearest-neighbor ranking and optional full-text retrieval. */
@Service
public class MsSqlVectorStore implements VectorStore {

    private static final String CREATE_CHUNKS = """
        IF OBJECT_ID('rag_embedding_chunks', 'U') IS NULL
        BEGIN
            CREATE TABLE rag_embedding_chunks (
                id BIGINT IDENTITY CONSTRAINT pk_rag_embedding_chunks PRIMARY KEY CLUSTERED,
                entity_type NVARCHAR(100) NOT NULL, entity_id BIGINT NOT NULL, chunk_index INT NOT NULL,
                chunk_text NVARCHAR(MAX) NOT NULL, content_hash VARCHAR(64) NOT NULL,
                source_path NVARCHAR(MAX) COLLATE Latin1_General_100_BIN2, source_title NVARCHAR(512),
                source_hash VARCHAR(64), embedding VECTOR(%d) NULL,
                embedding_provider NVARCHAR(100) NOT NULL, embedding_model NVARCHAR(100) NOT NULL,
                dimensions INT NOT NULL, language NVARCHAR(10), domain_id INT,
                group_id INT, root_group_l1 INT, root_group_l2 INT, root_group_l3 INT,
                status VARCHAR(20) NOT NULL DEFAULT 'PENDING', error_message NVARCHAR(500),
                create_date DATETIME2 DEFAULT CURRENT_TIMESTAMP,
                CONSTRAINT uq_rag_chunk UNIQUE (entity_type, entity_id, chunk_index, embedding_provider, embedding_model)
            );
            CREATE INDEX idx_rag_chunk_entity ON rag_embedding_chunks(entity_type, entity_id);
            CREATE INDEX idx_rag_chunk_domain_lang ON rag_embedding_chunks(domain_id, language, status);
        END
        """;
    private static final String COLUMN_DIMENSIONS = """
        SELECT vector_dimensions FROM sys.columns
        WHERE object_id = OBJECT_ID('rag_embedding_chunks') AND name = 'embedding'
        """;
    private static final String FTS_INSTALLED = "SELECT FULLTEXTSERVICEPROPERTY('IsFullTextInstalled')";
    private static final String HAS_FTS = "SELECT OBJECTPROPERTY(OBJECT_ID('rag_embedding_chunks'), 'TableHasActiveFulltextIndex')";
    private static final String UPDATE_VECTOR = """
        UPDATE rag_embedding_chunks SET embedding = CAST(? AS VARCHAR(MAX)), status = 'COMPLETED', error_message = NULL
        WHERE id = ?
        """;

    private static String dataSourceName() {
        var resolution = VectorStoreDataSourceResolver.resolve();
        return resolution.backend() == VectorStoreType.MSSQL ? resolution.dataSourceName() : null;
    }

    private static Connection connect(String dataSource) throws SQLException {
        Connection connection = DBPool.getConnection(dataSource);
        if (connection == null) throw new SQLException("Cannot connect to RAG datasource " + dataSource);
        return connection;
    }

    private static boolean validDimensions(int dimensions) {
        return dimensions >= 1 && dimensions <= 1998;
    }

    @Override
    public boolean isAvailable() {
        return Constants.getBoolean("ragSemanticSearchEnabled") && dataSourceName() != null;
    }

    @Override
    public boolean isAvailableAndInitialized() {
        if (!Constants.getBoolean("ragSemanticSearchEnabled")) return false;
        String ds = dataSourceName();
        if (ds == null) return false;
        int dimensions = RagSettingsService.getGlobalEmbeddingDimensions();
        if (!validDimensions(dimensions)) return false;
        try (Connection connection = connect(ds); Statement sql = connection.createStatement()) {
            return scalar(sql, COLUMN_DIMENSIONS) == dimensions;
        } catch (SQLException e) {
            Logger.error(MsSqlVectorStore.class, e);
            return false;
        }
    }

    private static int scalar(Statement sql, String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            return rows.next() ? rows.getInt(1) : 0;
        }
    }

    @Override
    public boolean initializeSchema() {
        return configureSchema(RagSettingsService.getGlobalEmbeddingDimensions(), false);
    }

    @Override
    public boolean resetDimensions(int dimensions) {
        return configureSchema(dimensions, true);
    }

    /** Serialize schema changes across CMS nodes, including full-text DDL which requires autocommit. */
    private boolean configureSchema(int dimensions, boolean reset) {
        if (!validDimensions(dimensions)) {
            Logger.error(MsSqlVectorStore.class, "SQL Server embedding dimensions must be between 1 and 1998: " + dimensions);
            return false;
        }
        String ds = dataSourceName();
        if (ds == null) return false;
        try (Connection connection = connect(ds); Statement sql = connection.createStatement()) {
            sql.execute("""
                DECLARE @result INT;
                EXEC @result = sp_getapplock @Resource='WebJET.RagSchema', @LockMode='Exclusive',
                     @LockOwner='Session', @LockTimeout=30000;
                IF @result < 0 THROW 50000, 'Cannot lock the WebJET RAG schema', 1;
                """);
            try {
                connection.setAutoCommit(false);
                try {
                    sql.execute(CREATE_CHUNKS.formatted(dimensions));
                    if (reset) {
                        sql.executeUpdate("DELETE FROM rag_embedding_chunks");
                        sql.execute("ALTER TABLE rag_embedding_chunks DROP COLUMN embedding");
                        sql.execute("ALTER TABLE rag_embedding_chunks ADD embedding VECTOR(" + dimensions + ") NULL");
                    }
                    if (scalar(sql, COLUMN_DIMENSIONS) != dimensions) {
                        throw new SQLException("Existing SQL Server vector dimensions differ from ragEmbeddingDimensions");
                    }
                    connection.commit();
                } catch (SQLException e) {
                    connection.rollback();
                    throw e;
                } finally {
                    connection.setAutoCommit(true);
                }
                initializeFulltextIndex(sql);
                return true;
            } finally {
                sql.execute("EXEC sp_releaseapplock @Resource='WebJET.RagSchema', @LockOwner='Session'");
            }
        } catch (SQLException e) {
            Logger.error(MsSqlVectorStore.class, e);
            return false;
        }
    }

    /** Attempts optional full-text setup after the vector schema transaction has committed. */
    private static void initializeFulltextIndex(Statement sql) {
        try {
            if (scalar(sql, FTS_INSTALLED) != 1 || scalar(sql, HAS_FTS) == 1) return;
            sql.execute("""
                IF NOT EXISTS (SELECT 1 FROM sys.fulltext_catalogs WHERE name = 'webjet_rag')
                    CREATE FULLTEXT CATALOG webjet_rag
                """);
            sql.execute("""
                CREATE FULLTEXT INDEX ON rag_embedding_chunks(chunk_text LANGUAGE 0)
                KEY INDEX pk_rag_embedding_chunks ON webjet_rag
                WITH CHANGE_TRACKING AUTO, STOPLIST = OFF
                """);
        } catch (SQLException e) {
            Logger.warn(MsSqlVectorStore.class, "Optional SQL Server full-text setup failed. Vector search remains available.", e);
        }
    }

    @Override
    public boolean recreateIndex() {
        // Exact ranking reads the metric for each query.
        return isAvailable() && similarityExpression() != null;
    }

    @Override
    public void updateEmbedding(Long id, float[] embedding) {
        if (id == null || embedding == null || embedding.length == 0) return;
        String ds = dataSourceName();
        if (ds != null) updateRow(ds, id, embedding);
    }

    private static void bindVector(PreparedStatement update, Long id, float[] vector) throws SQLException {
        if (id == null || vector == null || !validDimensions(vector.length)) throw new SQLException("Invalid embedding or chunk ID");
        update.setString(1, VectorStoreSql.vectorToString(vector));
        update.setLong(2, id);
    }

    private boolean updateRow(String ds, Long id, float[] vector) {
        try (Connection connection = connect(ds); PreparedStatement sql = connection.prepareStatement(UPDATE_VECTOR)) {
            bindVector(sql, id, vector);
            if (sql.executeUpdate() != 1) throw new SQLException("Missing embedding chunk " + id);
            return true;
        } catch (SQLException e) {
            Logger.error(MsSqlVectorStore.class, e);
            String message = e.getMessage() == null ? "Embedding update failed" : e.getMessage();
            try (Connection connection = connect(ds); PreparedStatement sql = connection.prepareStatement(
                    "UPDATE rag_embedding_chunks SET status='ERROR', error_message=? WHERE id=?")) {
                sql.setString(1, message.substring(0, Math.min(500, message.length())));
                sql.setObject(2, id);
                sql.executeUpdate();
            } catch (SQLException statusError) {
                Logger.error(MsSqlVectorStore.class, statusError);
            }
            return false;
        }
    }

    @Override
    public void updateEmbeddingBatch(List<Long> ids, List<float[]> vectors) {
        if (ids == null || ids.isEmpty() || vectors == null) return;
        if (ids.size() != vectors.size()) throw new IllegalArgumentException("IDs/embeddings count mismatch");
        String ds = dataSourceName();
        if (ds == null) return;
        try (Connection connection = connect(ds); PreparedStatement sql = connection.prepareStatement(UPDATE_VECTOR)) {
            connection.setAutoCommit(false);
            try {
                for (int i = 0; i < ids.size(); i++) {
                    bindVector(sql, ids.get(i), vectors.get(i));
                    sql.addBatch();
                }
                int[] counts = sql.executeBatch();
                if (counts.length != ids.size()) throw new SQLException("Incomplete embedding batch");
                for (int count : counts) {
                    if (count != 1) throw new SQLException("Cannot verify embedding row update");
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            int failed = 0;
            for (int i = 0; i < ids.size(); i++) {
                if (!updateRow(ds, ids.get(i), vectors.get(i))) failed++;
            }
            if (failed > 0) throw new IllegalStateException("Failed to update " + failed + " embedding rows", e);
        }
    }

    @Override
    public Map<String, float[]> getExistingEmbeddingsByHash(String entityType, long entityId, String provider, String model, int domainId) {
        String ds = dataSourceName();
        if (ds == null) return Map.of();
        try (Connection connection = connect(ds); PreparedStatement sql = connection.prepareStatement("""
                SELECT content_hash, CAST(embedding AS VARCHAR(MAX)) FROM rag_embedding_chunks
                WHERE entity_type=? AND entity_id=? AND embedding_provider=? AND embedding_model=?
                  AND domain_id=? AND status='COMPLETED' AND embedding IS NOT NULL
                """)) {
            sql.setString(1, entityType);
            sql.setLong(2, entityId);
            sql.setString(3, provider);
            sql.setString(4, model);
            sql.setInt(5, domainId);
            try (ResultSet rows = sql.executeQuery()) {
                Map<String, float[]> result = new HashMap<>();
                while (rows.next()) result.put(rows.getString(1), VectorStoreSql.parseVector(rows.getString(2)));
                return result;
            }
        } catch (SQLException e) {
            Logger.error(MsSqlVectorStore.class, e);
            return Map.of();
        }
    }

    private static String similarityExpression() {
        return switch (Constants.getString("ragSearchDistanceMetric")) {
            case "cosine" -> "1 - VECTOR_DISTANCE('cosine', c.embedding, %s)";
            case "l2" -> "1.0 / (1 + VECTOR_DISTANCE('euclidean', c.embedding, %s))";
            case "inner_product" -> "-VECTOR_DISTANCE('dot', c.embedding, %s)";
            default -> null;
        };
    }

    @Override
    public List<VectorSearchResult> search(float[] vector, String provider, String model, RagEntityType entityType,
            Integer domainId, String language, int limit, Map<String, Object> options) {
        if (vector == null || !validDimensions(vector.length) || limit <= 0) return List.of();
        String ds = dataSourceName();
        if (ds == null) return List.of();
        String score = similarityExpression();
        if (score == null) throw new IllegalArgumentException("Unsupported SQL Server vector distance metric");
        String queryVector = "CAST(CAST(? AS VARCHAR(MAX)) AS VECTOR(" + vector.length + "))";
        var params = new ArrayList<Object>();
        params.add(limit);
        params.add(VectorStoreSql.vectorToString(vector));
        try (Connection connection = connect(ds)) {
            return searchChunks(connection, score.formatted(queryVector), "", " AND c.embedding IS NOT NULL", params,
                provider, model, entityType, domainId, language, options);
        } catch (SQLException e) {
            throw new IllegalStateException("SQL Server vector search failed", e);
        }
    }

    @Override
    public List<VectorSearchResult> searchFulltext(String query, String provider, String model, RagEntityType entityType,
            Integer domainId, String language, int limit, Map<String, Object> options) {
        if (Tools.isEmpty(query) || limit <= 0) return List.of();
        String ds = dataSourceName();
        if (ds == null) return List.of();
        try (Connection connection = connect(ds); Statement sql = connection.createStatement()) {
            var params = new ArrayList<Object>();
            params.add(limit);
            params.add(query);
            if (scalar(sql, HAS_FTS) == 1) {
                var results = searchChunks(connection, "ft.[RANK]",
                    " JOIN FREETEXTTABLE(rag_embedding_chunks, chunk_text, ?, LANGUAGE 0) ft ON ft.[KEY]=c.id",
                    "", new ArrayList<>(params), provider, model, entityType, domainId, language, options);
                if (!results.isEmpty()) return results;
            }
            boolean fallback = Constants.getBoolean("ragHybridFtsUseIlikeFallback");
            if (options != null && options.containsKey("hybridFtsUseIlikeFallback")) {
                fallback = Tools.getBooleanValue(String.valueOf(options.get("hybridFtsUseIlikeFallback")), fallback);
            }
            if (!fallback) return List.of();
            // CHARINDEX treats wildcard characters in the visitor's query literally.
            return searchChunks(connection, "1.0", "", " AND CHARINDEX(LOWER(?), LOWER(c.chunk_text)) > 0", params,
                provider, model, entityType, domainId, language, options);
        } catch (SQLException e) {
            throw new IllegalStateException("SQL Server full-text search failed", e);
        }
    }

    private List<VectorSearchResult> searchChunks(Connection connection, String score, String join, String condition,
            List<Object> params, String provider, String model, RagEntityType entityType, Integer domainId,
            String language, Map<String, Object> options) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT TOP (?) c.id, c.entity_type, c.entity_id, c.chunk_index, c.chunk_text, ");
        sql.append(score).append(" AS similarity FROM rag_embedding_chunks c").append(join)
            .append(" WHERE c.status='COMPLETED'").append(condition)
            .append(" AND c.embedding_provider = ? AND c.embedding_model = ?");
        params.add(provider);
        params.add(model);
        VectorStoreSql.appendFilters(sql, params, entityType, domainId, language, options, VectorStoreType.MSSQL);
        sql.append(" ORDER BY similarity DESC, c.id ASC");
        try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) statement.setObject(i + 1, params.get(i));
            try (ResultSet rows = statement.executeQuery()) {
                List<VectorSearchResult> results = new ArrayList<>();
                while (rows.next()) {
                    results.add(new VectorSearchResult(rows.getLong(1), rows.getString(2), rows.getLong(3),
                        rows.getInt(4), rows.getString(5), rows.getDouble(6)));
                }
                return results;
            }
        }
    }
}
