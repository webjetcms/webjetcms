package sk.iway.iwcm.rag.vectorstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.rag.vectorstore.VectorStoreDataSourceResolver.Resolution;
import sk.iway.iwcm.system.multidomain.DomainRequestBeanScope;

/** Tests PostgreSQL vector table creation and shared schema migration. */
class PgVectorStoreTest {

    /** Checks the configured dimension and the installation-wide defaults used for legacy rows and indexes. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void createsTableWithConfiguredDimensions(boolean failInitialization) {
        try (DomainRequestBeanScope tenantScope = DomainRequestBeanScope.open("schema-test.example");
             MockedStatic<Constants> constants = mockStatic(Constants.class);
             MockedStatic<VectorStoreDataSourceResolver> resolver = mockStatic(VectorStoreDataSourceResolver.class);
             MockedStatic<Logger> logger = mockStatic(Logger.class);
             MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class, (query, context) -> {
                 if (failInitialization) {
                     doThrow(new IllegalStateException("Schema creation failed"))
                         .when(query).execute(startsWith("CREATE TABLE IF NOT EXISTS rag_embedding_chunks"));
                 }
             })) {
            resolver.when(VectorStoreDataSourceResolver::resolve).thenReturn(
                new Resolution("rag_jpa", VectorStoreType.POSTGRESQL, "PostgreSQL", "test", null, true)
            );

            RequestBean tenantRequest = SetCharacterEncodingFilter.getCurrentRequestBean();
            constants.when(() -> Constants.getInt("ragEmbeddingDimensions")).thenAnswer(call -> {
                assertSame(tenantRequest, SetCharacterEncodingFilter.getCurrentRequestBean());
                return 1536;
            });
            constants.when(() -> Constants.getStringNoDomainAlias("ragEmbeddingProvider")).thenReturn("openai");
            constants.when(() -> Constants.getStringNoDomainAlias("ragSearchDistanceMetric")).thenReturn("cosine");

            assertEquals(failInitialization == false, new PgVectorStore().initializeSchema());

            assertSame(tenantRequest, SetCharacterEncodingFilter.getCurrentRequestBean());
            verify(queries.constructed().get(0)).execute(argThat(sql ->
                sql.startsWith("CREATE TABLE IF NOT EXISTS rag_embedding_chunks")
                    && sql.contains("vector(1536)")
            ));
        }
    }
}
