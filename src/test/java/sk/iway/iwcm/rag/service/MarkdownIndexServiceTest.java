package sk.iway.iwcm.rag.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import com.webjetcms.ai.EmbeddingInputType;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.rag.embedding.EmbeddingBatchResult;
import sk.iway.iwcm.rag.embedding.EmbeddingService;
import sk.iway.iwcm.rag.indexing.MarkdownContentExtractor;
import sk.iway.iwcm.rag.indexing.MarkdownChunker;
import sk.iway.iwcm.rag.indexing.SlidingWindowChunker.Chunk;
import sk.iway.iwcm.rag.vectorjpa.EmbeddingChunkEntity;
import sk.iway.iwcm.rag.vectorjpa.EmbeddingChunkRepository;
import sk.iway.iwcm.rag.vectorjpa.EmbeddingChunkStatus;
import sk.iway.iwcm.rag.vectorstore.VectorStore;
import sk.iway.iwcm.system.cron.CronTask;

/**
 * Tests vector reuse, shared source metadata, accounting-domain usage, and preservation after provider failure.
 */
class MarkdownIndexServiceTest {
    private static final String ROOT = "/admin/docs/test";
    private final MarkdownChunker chunker = mock(MarkdownChunker.class);
    private final EmbeddingService embeddings = mock(EmbeddingService.class);
    private final RagEmbeddingStatService statistics = mock(RagEmbeddingStatService.class);
    private final EmbeddingChunkRepository repository = mock(EmbeddingChunkRepository.class);
    private final VectorStore store = mock(VectorStore.class);
    private final AssistantDefinitionEntity assistant = new AssistantDefinitionEntity();
    private final ArgumentCaptor<List<EmbeddingChunkEntity>> savedChunks = ArgumentCaptor.captor();
    private final MarkdownIndexService service = new MarkdownIndexService(new MarkdownSourceService(),
        new MarkdownContentExtractor(), chunker, embeddings, statistics, repository, store);

    @BeforeEach
    void setup() {
        assistant.setProvider("local");
        assistant.setDomainId(2);
        assistant.setModel("model");
        when(embeddings.getDimensions()).thenReturn(2);
        when(repository.saveAllAndFlush(anyList())).thenAnswer(call -> {
            List<EmbeddingChunkEntity> rows = call.getArgument(0);
            for (int i = 0; i < rows.size(); i++) rows.get(i).setId((long) i + 1);
            return rows;
        });
    }

    /** A task with empty parameters indexes every configured language root, then embeds only a new file. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void cronWithoutParametersIndexesConfiguredRoots(boolean multiWeb, @TempDir Path webRoot) throws Exception {
        String domain = "docs.example.sk";
        int domainId = multiWeb ? 2 : 1;
        assistant.setDomainId(domainId);
        List<String> roots = List.of("/latest/sk", "/latest/en", "/latest/cs");
        for (String root : roots) {
            Path folder = Files.createDirectories(webRoot.resolve(root.substring(1)));
            Files.writeString(folder.resolve("README.md"), "Guide " + root);
        }
        when(store.isAvailable()).thenReturn(true);
        when(store.isAvailableAndInitialized()).thenReturn(true);
        when(statistics.getIndexingAssistant(domainId)).thenReturn(assistant);
        when(chunker.chunkWithOffsets(anyString())).thenAnswer(call -> List.of(new Chunk(0, call.getArgument(0))));
        when(embeddings.embedWithUsage(anyList(), eq(assistant), eq(multiWeb ? domain : null), eq(EmbeddingInputType.DOCUMENT)))
            .thenReturn(new EmbeddingBatchResult(List.of(new float[] {1, 0}), 0));

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<Tools> tools = mockStatic(Tools.class);
                MockedStatic<GroupsDB> domains = mockStatic(GroupsDB.class)) {
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(multiWeb);
            constants.when(() -> Constants.getStringNoDomainAlias("ragMarkdownFolders")).thenReturn("/latest/sk,/latest/en, /latest/cs");
            constants.when(() -> Constants.getStringNoDomainAlias("languages")).thenReturn("");
            tools.when(() -> Tools.getTokens("", ",\n")).thenReturn(new String[0]);
            tools.when(() -> Tools.isEmpty("")).thenReturn(true);
            tools.when(() -> Tools.isNotEmpty(domain)).thenReturn(true);
            tools.when(() -> Tools.getRealPath("/")).thenReturn(webRoot.toString());
            tools.when(() -> Tools.getSpringBean("markdownIndexService", MarkdownIndexService.class)).thenReturn(service);
            GroupsDB groups = mock(GroupsDB.class);
            domains.when(GroupsDB::getInstance).thenReturn(groups);
            domains.when(() -> GroupsDB.getDomainId(domain)).thenReturn(domainId);
            when(groups.getAllDomainsList()).thenReturn(List.of(domain));
            CronTask task = new CronTask();

            MarkdownIndexCronTask.main(task.receiveArgs());

            verify(repository, times(3)).saveAllAndFlush(savedChunks.capture());
            List<EmbeddingChunkEntity> indexed = savedChunks.getAllValues().stream().flatMap(List::stream).toList();
            assertEquals(roots.stream().map(root -> root + "/README.md").toList(),
                indexed.stream().map(EmbeddingChunkEntity::getSourcePath).toList());
            for (int i = 0; i < roots.size(); i++) {
                EmbeddingChunkEntity chunk = indexed.get(i);
                chunk.setStatus(EmbeddingChunkStatus.COMPLETED);
                when(repository.findByEntityTypeAndDomainIdAndSourcePathStartingWith(RagEntityType.MARKDOWN, 0, roots.get(i) + "/"))
                    .thenReturn(List.of(chunk));
            }
            Files.writeString(webRoot.resolve("latest/sk/new.md"), "New guide");
            clearInvocations(embeddings, repository);

            MarkdownIndexCronTask.main(task.receiveArgs());

            verify(repository).saveAllAndFlush(savedChunks.capture());
            assertEquals("/latest/sk/new.md", savedChunks.getValue().get(0).getSourcePath());
            verify(embeddings).embedWithUsage(anyList(), eq(assistant), eq(multiWeb ? domain : null), eq(EmbeddingInputType.DOCUMENT));
        }
    }

    /** A task with multiple domains requires an explicit domain and accepts it with or without a root. */
    @Test
    void cronUsesExplicitAccountingDomainWhenMultipleDomainsExist() {
        MarkdownIndexService index = mock(MarkdownIndexService.class);
        GroupsDB groups = mock(GroupsDB.class);
        String domain = "docs.example.sk";
        when(groups.getAllDomainsList()).thenReturn(List.of(domain, "other.example.sk"));
        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<Tools> tools = mockStatic(Tools.class);
                MockedStatic<GroupsDB> domains = mockStatic(GroupsDB.class);
                MockedStatic<Logger> logger = mockStatic(Logger.class)) {
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
            tools.when(() -> Tools.getSpringBean("markdownIndexService", MarkdownIndexService.class)).thenReturn(index);
            domains.when(GroupsDB::getInstance).thenReturn(groups);
            domains.when(() -> GroupsDB.getDomainId(domain)).thenReturn(2);

            MarkdownIndexCronTask.main(new String[0]);
            verifyNoInteractions(index);
            logger.verify(() -> Logger.error(eq(MarkdownIndexCronTask.class), contains("requires a valid accounting domain"),
                isA(IllegalArgumentException.class)));

            CronTask task = new CronTask();
            task.setParams("|" + domain);
            MarkdownIndexCronTask.main(task.receiveArgs());
            verify(index).indexConfiguredRoots("");

            task.setParams(ROOT + "|" + domain);
            MarkdownIndexCronTask.main(task.receiveArgs());
            verify(index).indexConfiguredRoots(ROOT);
        }
    }

    /** Reuses matching context, refreshes changed headings, and keeps source metadata and usage accounting intact. */
    @Test
    void reusesMatchingContextAndRefreshesChangedHeading() throws Exception {
        float[] reused = {1, 0};
        float[] updated = {0, 1};
        String markdown = "# Guide\n\n## Overview\n\nunchanged\n\n## Advanced settings\n\nupdated";
        String unchangedInput = "Guide > Overview\n\nunchanged";
        String updatedInput = "Guide > Advanced settings\n\nupdated";
        long id = MarkdownIndexService.entityId(ROOT, "sk/guide.md", 0);
        when(chunker.chunkWithOffsets(markdown)).thenReturn(List.of(
            new Chunk(markdown.indexOf("unchanged"), "unchanged"), new Chunk(markdown.indexOf("updated"), "updated")));
        when(store.getExistingEmbeddingsByHash("MARKDOWN", id, "local", "model", 0))
            .thenReturn(Map.of(MarkdownIndexService.hash(unchangedInput), reused,
                MarkdownIndexService.hash("Guide > Settings\n\nupdated"), new float[] {1, 1}));
        when(embeddings.embedWithUsage(List.of(updatedInput), assistant, "billing.example", EmbeddingInputType.DOCUMENT))
            .thenReturn(new EmbeddingBatchResult(List.of(updated), 7));

        service.indexFile(ROOT, "sk/guide.md", markdown, assistant, List.of(), "billing.example");

        verify(embeddings).embedWithUsage(List.of(updatedInput), assistant, "billing.example", EmbeddingInputType.DOCUMENT);
        verify(statistics).recordIndexingTokens(assistant, 7, 2);
        verify(repository).saveAllAndFlush(savedChunks.capture());
        assertEquals(List.of(unchangedInput, updatedInput), savedChunks.getValue().stream().map(EmbeddingChunkEntity::getChunkText).toList());
        assertEquals(List.of(MarkdownIndexService.hash(unchangedInput), MarkdownIndexService.hash(updatedInput)),
            savedChunks.getValue().stream().map(EmbeddingChunkEntity::getContentHash).toList());
        EmbeddingChunkEntity row = savedChunks.getValue().get(0);
        assertEquals(ROOT + "/sk/guide.md", row.getSourcePath());
        assertEquals("Guide", row.getSourceTitle());
        assertEquals("sk", row.getLanguage());
        assertEquals(0, row.getDomainId());
        assertEquals(MarkdownIndexService.hash(markdown), row.getSourceHash());
        verify(store).updateEmbeddingBatch(List.of(1L, 2L), List.of(reused, updated));
    }

    /** Preserves stored chunks when the embedding provider fails. */
    @Test
    void providerFailureKeepsPreviousIndex() throws Exception {
        when(chunker.chunkWithOffsets("changed")).thenReturn(List.of(new Chunk(0, "changed")));
        when(embeddings.embedWithUsage(anyList(), eq(assistant), anyString(), any()))
            .thenThrow(new IllegalStateException("Provider unavailable"));
        assertThrows(IllegalStateException.class,
            () -> service.indexFile(ROOT, "sk/guide.md", "changed", assistant, List.of(), "billing.example"));
        verifyNoInteractions(repository);
    }

    /** Restores missing stored context using cached vectors, then skips the fully updated source. */
    @Test
    void updatesStoredContextAndSkipsUnchangedSource() throws Exception {
        String body = "Enable this option.";
        String markdown = "# Guide\n\n## Settings\n\n" + body;
        String contextual = "Guide > Settings\n\n" + body;
        EmbeddingChunkEntity existing = new EmbeddingChunkEntity();
        existing.setChunkIndex(0);
        existing.setEmbeddingProvider("local");
        existing.setEmbeddingModel("model");
        existing.setSourceHash(MarkdownIndexService.hash(markdown));
        existing.setContentHash(MarkdownIndexService.hash(contextual));
        existing.setChunkText(body);
        existing.setDimensions(2);
        existing.setLanguage("en");
        existing.setStatus(EmbeddingChunkStatus.COMPLETED);
        when(chunker.chunkWithOffsets(markdown)).thenReturn(List.of(new Chunk(markdown.indexOf(body), body)));
        long id = MarkdownIndexService.entityId(ROOT, "en/guide.md", 0);
        when(store.getExistingEmbeddingsByHash("MARKDOWN", id, "local", "model", 0))
            .thenReturn(Map.of(existing.getContentHash(), new float[] {1, 0}));

        service.indexFile(ROOT, "en/guide.md", markdown, assistant, List.of(existing), "billing.example");

        verify(repository).saveAllAndFlush(savedChunks.capture());
        EmbeddingChunkEntity updated = savedChunks.getValue().get(0);
        assertEquals(contextual, updated.getChunkText());
        updated.setStatus(EmbeddingChunkStatus.COMPLETED);
        clearInvocations(repository, store);

        service.indexFile(ROOT, "en/guide.md", markdown, assistant, List.of(updated), "billing.example");

        verify(embeddings, never()).embedWithUsage(anyList(), any(), anyString(), any());
        verifyNoInteractions(statistics, repository, store);
    }

    /** Deletes stale chunks without calling the embedding provider when cleanup leaves no content. */
    @Test
    void removesChunksForNoiseOnlySources() throws Exception {
        when(chunker.chunkWithOffsets("")).thenReturn(List.of());
        long id = MarkdownIndexService.entityId(ROOT, "en/empty.md", 0);

        service.indexFile(ROOT, "en/empty.md", "![](screen.png)\n\n<!-- internal -->", assistant, List.of(), "billing.example");

        verify(repository).deleteByEntityTypeAndEntityIdAndDomainId(RagEntityType.MARKDOWN, id, 0);
        verifyNoInteractions(embeddings, statistics, store);
    }
}
