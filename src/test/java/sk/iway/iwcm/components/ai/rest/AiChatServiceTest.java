package sk.iway.iwcm.components.ai.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import com.webjetcms.ai.AiClient;
import com.webjetcms.ai.AiErrorCategory;
import com.webjetcms.ai.AiLifecycleListener;
import com.webjetcms.ai.AiRequestLifecycle;
import com.webjetcms.ai.AiRequestLifecycle.State;
import com.webjetcms.ai.AiProviderConfig;
import com.webjetcms.ai.AiProviderException;
import com.webjetcms.ai.AiResponse;
import com.webjetcms.ai.AiResponseDeletion;
import com.webjetcms.ai.TokenUsage;
import com.webjetcms.ai.provider.gemini.GeminiProvider;
import com.webjetcms.ai.provider.openai.OpenAiProvider;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.chat.AiChatEntry.WriteOutcome;
import sk.iway.iwcm.components.ai.chat.AiChatFiles;
import sk.iway.iwcm.components.ai.dto.AiChatRequest;
import sk.iway.iwcm.components.ai.dto.AiChatContext;
import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
import sk.iway.iwcm.components.ai.dto.InputDataDTO;
import sk.iway.iwcm.components.ai.dto.TokenBreakdown;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionRepository;
import sk.iway.iwcm.components.ai.providers.LibrarySupportLogic;
import sk.iway.iwcm.components.ai.providers.WebjetAiConfigurationService;
import sk.iway.iwcm.components.ai.providers.gemini.GeminiService;
import sk.iway.iwcm.components.ai.providers.openai.OpenAiService;
import sk.iway.iwcm.components.ai.security.PromptInjectionDefense.BlockedException;
import sk.iway.iwcm.components.ai.stat.jpa.AiStatRepository;
import sk.iway.iwcm.components.ai.stat.jpa.AiStatEntity;
import sk.iway.iwcm.components.ai.tools.runtime.AiAssistantRuntime;
import sk.iway.iwcm.components.ai.tools.runtime.AiTaskPlan;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolDefinition;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol.Result;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.ai.tools.AiCreatedEntity;
import sk.iway.iwcm.i18n.Prop;

/** Verifies saved chat cleanup, retry metadata and continuation from completed turns only. */
class AiChatServiceTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    @TempDir Path root;
    private final AiToolService toolService = mock(AiToolService.class);
    private final AiChatStore store = new AiChatStore();
    private final LibrarySupportLogic provider = mock(LibrarySupportLogic.class);
    private final AiClient aiClient = mock(AiClient.class);
    private final AiTaskRegistry tasks = mock(AiTaskRegistry.class);
    private final AiStatRepository statistics = mock(AiStatRepository.class);
    private final AssistantDefinitionRepository assistants = mock(AssistantDefinitionRepository.class);
    private final WebjetAiConfigurationService configuration = mock(WebjetAiConfigurationService.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final AiProviderConfig config = AiProviderConfig.builder("key").build();
    private AiChatStore.Scope scope;
    private AiChatService service;
    private AssistantDefinitionEntity assistant;
    private MockedStatic<Adminlog> audit;
    private MockedStatic<Prop> translations;
    private MockedStatic<Tools> tools;

    @BeforeEach
    void configure() throws Exception {
        scope = new AiChatStore.Scope(42, 7, "example.test", root.toRealPath());
        assistant = new AssistantDefinitionEntity();
        assistant.setId(12L);
        assistant.setName("Assistant");
        assistant.setProvider("openai");
        assistant.setModel("model");
        assistant.setAction("live_chat");
        assistant.setClassName(AiAssistantsService.CHAT_TARGET);
        assistant.setActive(true);
        assistant.setUseTemporal(false);
        when(assistants.findByIdAndDomainId(12L, 7)).thenReturn(Optional.of(assistant));
        when(provider.getProviderId()).thenReturn("openai");
        when(provider.isInit()).thenReturn(true);
        when(provider.supportsPersistentChat(assistant)).thenReturn(true);
        doCallRealMethod().when(provider).getPersistentChatStep(any(), any(), any(), anyBoolean(), any(), any());
        doCallRealMethod().when(provider).extractAttachments(any(), any(), any(), any(), any());
        doCallRealMethod().when(provider).prepareChatAttachment(any(), any(), any(), any());
        when(configuration.resolveForDomain(provider, scope.domainName())).thenReturn(config);
        when(configuration.chatScope(config)).thenReturn("scope");
        when(configuration.auditMaxLength()).thenReturn(2000);
        when(tasks.runChatTask(anyString(), same(scope), any(), any())).thenAnswer(call ->
            call.<Callable<AssistantResponseDTO>>getArgument(2).call());
        service = new AiChatService(store, assistants, List.of(provider), tasks, aiClient, configuration, statistics, toolService);
        when(toolService.resolve(assistant, scope.domainId(), request)).thenReturn(new AiAssistantRuntime(assistant, "", List.of(), false));
        tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
        tools.when(() -> Tools.getSpringBean("assistantDefinitionRepository", AssistantDefinitionRepository.class))
            .thenReturn(assistants);
        audit = mockStatic(Adminlog.class);
        translations = mockStatic(Prop.class);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        translations.when(() -> Prop.getInstance(request)).thenReturn(prop);
        when(provider.getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any())).thenAnswer(call -> {
            call.<AiLifecycleListener>getArgument(5).onResponseId("response-one");
            return new AiResponse("Answer", List.of(), new TokenUsage(1, 2, 3, Map.of("cached_tokens", 1L)), "completed", "response-one");
        });
    }

    @AfterEach
    void close() { service.destroy(); translations.close(); audit.close(); tools.close(); }

    private static AiChatRequest question(String thread, Long revision) {
        return new AiChatRequest(thread, 12L, UUID.randomUUID().toString(), revision, "Question", null);
    }

    private AiChatService.Prepared prepare(String thread, Long revision) {
        return service.prepare(question(thread, revision), scope);
    }

    private AiChatService.Prepared replay(AiChatService.Prepared original) {
        var turn = original.turn();
        return service.prepare(new AiChatRequest(turn.thread().getId(), 12L, turn.message().getRequestId(), 0L, "Question", null), scope);
    }

    private AssistantResponseDTO execute(AiChatService.Prepared prepared) {
        return execute(prepared, false);
    }

    private AssistantResponseDTO execute(AiChatService.Prepared prepared, boolean streaming) {
        return service.execute(prepared, text -> { }, streaming, request);
    }

    private String auditEntry(int tokens, String prefix, String... details) {
        var entry = ArgumentCaptor.forClass(String.class);
        audit.verify(() -> Adminlog.add(eq(Adminlog.TYPE_AI), entry.capture(), eq(tokens), eq(-1)));
        String value = entry.getValue();
        assertTrue(value.startsWith(prefix), value);
        for (String detail : details) assertTrue(value.contains(detail), "Missing audit detail: " + detail);
        return value;
    }

    private void assertCharge(int tokens) {
        var records = ArgumentCaptor.forClass(AiStatEntity.class);
        verify(statistics).save(records.capture());
        var record = records.getValue();
        assertEquals(assistant.getId(), record.getAssistantId());
        assertEquals(scope.domainId(), record.getDomainId());
        assertEquals(tokens, record.getUsedTokens());
    }

    private AssistantResponseDTO continueTools(AssistantResponseDTO step, String requestId, List<Result> results) {
        var next = new AiChatRequest(step.getThreadId(), 12L, requestId, step.getRevision(), "Question", null, null, null, false, results, null);
        return execute(service.prepare(next, scope));
    }

    /** Opens the transcript through the history service after writing current or legacy outcome JSON. */
    private List<WriteOutcome> reopenHistory(List<?> outcomes, List<Result> results) throws Exception {
        String thread = prepare(null, null).turn().thread().getId();
        var file = root.resolve("7/42").resolve(thread).resolve("ai_chat.json").toFile();
        var transcript = JSON.readTree(file);
        var answer = (ObjectNode) transcript.requiredAt("/messages/1");
        answer.set("writeOutcomes", JSON.valueToTree(outcomes));
        answer.set("toolResults", JSON.valueToTree(results));
        JSON.writeValue(file, transcript);
        return service.detail(thread, scope).messages().get(1).writeOutcomes();
    }

    /** The history view keeps both sets of IDs and never treats recovery as creation. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void reopensRecoverySummary(boolean partial) throws Exception {
        var restored = partial ? List.of(11L) : List.of(11L, 22L);
        var failed = partial ? List.of(22L) : List.<Long>of();
        var result = new Result("webpages_action", Map.of("action", "recoverDoc", "ids[]", List.of(11, 22)), 200,
                Map.of("recoveredIds", restored, "failedIds", failed), false);
        var outcome = reopenHistory(List.of(WriteOutcome.from(result, false)), List.of(result)).get(0);
        assertEquals(restored, outcome.ids());
        assertEquals(failed, outcome.failedIds());
        assertEquals(partial, outcome.rejected());
        verify(toolService, never()).createdEntities(any());
    }

    /** A reopened chat resolves a link from its tool definition, including for old page summaries. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void restoresCreatedEntitiesFromHistory(boolean legacy) throws Exception {
        var result = new Result(legacy ? "webpages_add" : "products_create", Map.of(), 201,
            legacy ? Map.of("id", 42, "groupId", 9, "historyId", 85, "publicationStatus", "DRAFT") : Map.of("id", 42), false);
        ObjectNode stored = JSON.valueToTree(WriteOutcome.from(result, false));
        if (legacy) stored.set("createdPage", JSON.valueToTree(result.result()));
        String href = legacy ? "/admin/v9/webpages/web-pages-list/?docid=42&historyid=85" : "/admin/v9/products/?id=42";
        var entity = new AiCreatedEntity(42, href, null, null);
        when(toolService.createdEntities(result)).thenReturn(List.of(entity));
        var outcome = reopenHistory(List.of(stored), List.of(result)).get(0);
        assertEquals(List.of(42L), outcome.ids());
        assertEquals(List.of(entity), outcome.createdEntities());
        assertEquals(href, JSON.valueToTree(outcome).at("/createdEntities/0/href").textValue());
    }

    /** Unmatched and unsuccessful observations cannot add destinations to stored write summaries. */
    @Test
    void omitsLinksForUnconfirmedResults() throws Exception {
        String name = "products_create";
        var stored = List.of(
            new WriteOutcome(name, 201, false, false, List.of(41L)),
            new WriteOutcome(name, 201, false, true, List.of(42L)),
            new WriteOutcome(name, 201, true, false, List.of(43L)),
            new WriteOutcome("groups_add", 201, false, false, List.of(45L)),
            new WriteOutcome("old_tool", 201, false, false, List.of(44L),
                List.of(new AiCreatedEntity(44, "https://example.test/unverified", null, null))));
        var results = List.of(
            new Result(name, Map.of(), 201, Map.of("id", 40), false),
            new Result(name, Map.of(), 201, Map.of("id", 42, "error", "rejected"), false),
            new Result(name, Map.of(), 201, Map.of("id", 43), true),
            new Result("groups_add", Map.of(), 201, Map.of("groupId", 46), false));
        var outcomes = reopenHistory(stored, results);
        assertTrue(outcomes.stream().allMatch(outcome -> outcome.createdEntities().isEmpty()));
        verify(toolService, never()).createdEntities(any());
        assertEquals(List.of(41L), outcomes.get(0).ids());
        assertTrue(outcomes.get(1).rejected());
        assertTrue(outcomes.get(2).uncertain());
        assertEquals(List.of(45L), outcomes.get(3).ids());
    }

    /** Direct folder writes used to store empty ID lists even when the response contained groupId. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void restoresDirectFolderWrites(boolean legacy) throws Exception {
        var add = new Result("groups_add", Map.of(), 201, Map.of("groupId", 42), false);
        var edit = new Result("groups_edit", Map.of("id", 43), 200, Map.of("groupId", 43), false);
        var results = List.of(add, edit);
        var stored = results.stream().map(result -> legacy
            ? new WriteOutcome(result.name(), result.status(), false, false, List.of())
            : WriteOutcome.from(result, false)).toList();
        var folder = new AiCreatedEntity(42, "/admin/v9/webpages/web-pages-list/?groupid=42", null, null);
        when(toolService.createdEntities(add)).thenReturn(List.of(folder));

        var outcomes = reopenHistory(stored, results);
        assertEquals(List.of(42L), outcomes.get(0).ids());
        assertEquals(List.of(folder), outcomes.get(0).createdEntities());
        assertEquals(List.of(43L), outcomes.get(1).ids());
        assertTrue(outcomes.get(1).createdEntities().isEmpty());
    }

    /** Two calls to the same batch editor retain the links belonging to the creation action. */
    @Test
    void pairsBatchLinksWithTheirOriginalCall() throws Exception {
        var rows = Map.of("data", List.of(Map.of("groupId", 42), Map.of("groupId", 43)));
        var create = new Result("groups_handle_editor", Map.of("body", Map.of("action", "create")), 200, rows, false);
        var edit = new Result(create.name(), Map.of("body", Map.of("action", "edit")), 200, rows, false);
        var read = new Result("groups_get_all", Map.of(), 200, rows, false);
        var stored = List.of(WriteOutcome.from(create, false), WriteOutcome.from(edit, false));
        var entities = List.of(new AiCreatedEntity(42, "/admin/v9/webpages/web-pages-list/?groupid=42", null, null),
            new AiCreatedEntity(43, "/admin/v9/webpages/web-pages-list/?groupid=43", null, null));
        when(toolService.createdEntities(create)).thenReturn(entities);
        var outcomes = reopenHistory(stored, List.of(create, read, edit));
        assertEquals(2, outcomes.size());
        assertEquals(List.of(42L, 43L), outcomes.get(0).ids());
        assertEquals(entities, outcomes.get(0).createdEntities());
        assertTrue(outcomes.get(1).createdEntities().isEmpty());
        verify(toolService, never()).createdEntities(read);
    }

    /** Two operations plus the final answer cost exactly three provider decisions, including after redelivery. */
    @Test
    void savesProgressWithoutExtraProviderRounds() throws Exception {
        var inputs = stubToolDecisions("""
            {"type":"call","name":"ai_tools_details","arguments":{"names":["add_record"],"_progress":"1|Check fields|Prepare content|Save page"}}
            """, """
            {"type":"call","name":"add_record","arguments":{"title":"Page","_progress":"3"}}
            """, "Saved page.");
        var input = question(null, null);
        String id = input.requestId();
        var first = execute(service.prepare(input, scope));
        var lookup = first.getToolCall();
        assertEquals(Map.of("names", List.of("add_record")), lookup.arguments());
        assertEquals("in_progress", first.getPlan().steps().get(0).status());
        assertEquals(first.getPlan(), execute(service.prepare(input, scope)).getPlan());
        assertEquals(1, inputs.size());

        var loaded = new Result(lookup.name(), lookup.arguments(), 200, Map.of(), false, lookup.progress());
        var forged = new Result(lookup.name(), lookup.arguments(), 200, Map.of(), false, "2");
        assertThrows(ResponseStatusException.class, () -> continueTools(first, id, List.of(forged)));
        var second = continueTools(first, id, List.of(loaded));
        var write = second.getToolCall();
        assertEquals(Map.of("title", "Page"), write.arguments());
        assertEquals(List.of("completed", "completed", "in_progress"), second.getPlan().steps().stream().map(AiTaskPlan.Step::status).toList());
        assertEquals(second.getPlan(), service.detail(id, scope).messages().get(1).plan());
        assertTrue(store.claimPendingWrite(scope, id, second.getMessageId(), 12L, write));

        var saved = new Result(write.name(), write.arguments(), 201, Map.of("id", 42), false, write.progress());
        var last = continueTools(second, id, List.of(loaded, saved));
        assertEquals("Saved page.", last.getResponse());
        assertEquals(3, inputs.size());
        var answer = service.detail(id, scope).messages().get(1);
        assertEquals(last.getPlan(), answer.plan());
        assertTrue(answer.plan().steps().stream().allMatch(step -> "completed".equals(step.status())));
        assertEquals(List.of(lookup.name(), write.name()), answer.toolCalls());
        assertEquals(List.of(42L), answer.writeOutcomes().get(0).ids());
        assertEquals(last.getPlan(), AiTaskPlan.replay(inputs.get(2).getExecution().getToolProtocol(), null));
    }

    /** A fifth large page read must end the current answer without leaving the saved thread busy. */
    @Test
    void releasesSavedChatBeforeAnotherReadCanOverflowTheToolHistory() throws Exception {
        var read = new AiToolDefinition("webpages_get_one", "Read page", Map.of(), "/pages", "GET", Map.of(), "json", null);
        when(toolService.resolve(assistant, scope.domainId(), request)).thenReturn(new AiAssistantRuntime(assistant, "", List.of(read), false));
        String[] decisions = new String[6];
        for (int id = 1; id <= 5; id++) {
            decisions[id - 1] = "{\"type\":\"call\",\"name\":\"webpages_get_one\",\"arguments\":{\"id\":" + id + "}}";
        }
        decisions[5] = "Next answer";
        stubProviderDecisions(decisions);

        var input = question(null, null);
        var step = execute(service.prepare(input, scope));
        var results = new ArrayList<Result>();
        var page = Map.of("data", "x".repeat(420 * 1024));
        for (int id = 1; id <= 4; id++) {
            var call = step.getToolCall();
            assertNotNull(call);
            assertEquals(Map.of("id", id), call.arguments());
            results.add(new Result(call.name(), call.arguments(), 200, page, false));
            step = continueTools(step, input.requestId(), results);
        }

        assertEquals(AiToolProtocol.TOOL_LIMIT_REACHED, step.getErrorCategory());
        assertNull(step.getToolCall());
        var saved = store.get(step.getThreadId(), scope);
        var answer = saved.messages().get(1);
        assertEquals("error", answer.getStatus());
        assertEquals(AiToolProtocol.TOOL_LIMIT_REACHED, answer.getErrorCategory());
        assertNull(answer.getPendingToolCall());
        assertNull(saved.thread().getActiveMessageId());
        assertNull(saved.thread().getLeaseUntil());
        assertEquals("Next answer", execute(prepare(step.getThreadId(), step.getRevision())).getResponse());
    }

    /** Stopping while a marked tool is pending retains the last visible snapshot. */
    @Test
    void preservesPendingPlanOnStop() throws Exception {
        stubToolDecisions("""
            {"type":"call","name":"ai_tools_details","arguments":{"_progress":"1|Check fields|Save page"}}
            """);
        var first = execute(prepare(null, null));
        store.stop(first.getThreadId(), scope, false);
        var answer = service.detail(first.getThreadId(), scope).messages().get(1);
        assertEquals("stopped", answer.status());
        assertEquals("Check fields", answer.plan().steps().get(0).title());
        assertNull(answer.activeTool());
    }

    /** A lost write decision can be replayed while the tool is permitted and the write is unclaimed. */
    @Test
    void replaysOnlyPermittedUnclaimedWrites() throws Exception {
        var inputs = stubToolDecisions("{\"type\":\"call\",\"name\":\"add_record\",\"arguments\":{\"title\":\"Page\"}}");
        var input = question(null, null);
        var original = execute(service.prepare(input, scope));
        var call = original.getToolCall();
        assertNotNull(call);

        var granted = toolService.resolve(assistant, scope.domainId(), request);
        when(toolService.resolve(assistant, scope.domainId(), request))
            .thenReturn(new AiAssistantRuntime(assistant, "", List.of(), false), granted);
        assertEquals(AiToolProtocol.INVALID_TOOL_STEP, execute(service.prepare(input, scope)).getErrorCategory());
        assertEquals(call, execute(service.prepare(input, scope)).getToolCall());
        assertTrue(store.claimPendingWrite(scope, original.getThreadId(), original.getMessageId(), 12L, call));
        assertEquals("TOOL_OUTCOME_UNKNOWN", execute(service.prepare(input, scope)).getErrorCategory());
        assertEquals(1, inputs.size());
    }

    private List<InputDataDTO> stubToolDecisions(String... decisions) throws Exception {
        assistant.setInstructions("Use @tool(add_record)");
        var write = new AiToolDefinition("add_record", "Add record", Map.of("required", List.of("title")), "/records", "POST", Map.of());
        var loader = new AiToolDefinition(AiAssistantRuntime.LOAD_TOOLS, "Load definitions", Map.of(), "/details", "GET", Map.of());
        when(toolService.resolve(assistant, scope.domainId(), request)).thenReturn(new AiAssistantRuntime(assistant, "", List.of(write, loader), true));
        return stubProviderDecisions(decisions);
    }

    private List<InputDataDTO> stubProviderDecisions(String... decisions) throws Exception {
        var inputs = new ArrayList<InputDataDTO>();
        doAnswer(call -> {
            String decision = decisions[inputs.size()];
            inputs.add(call.getArgument(1));
            String id = "id-" + inputs.size();
            call.<AiLifecycleListener>getArgument(5).onResponseId(id);
            return new AiResponse(decision, List.of(), new TokenUsage(1, 2, 3, Map.of()), "completed", id);
        }).when(provider).getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any());
        return inputs;
    }

    private static MockMultipartFile imageUpload() {
        return new MockMultipartFile("files", "image.png", "image/png", new byte[] {(byte)137, 80, 78, 71, 13, 10, 26, 10});
    }

    private List<AiChatAttachments.Upload> notes(String text) throws Exception {
        return AiChatAttachments.read(List.of(new MockMultipartFile("files", "notes.txt", "text/plain", text.getBytes(StandardCharsets.UTF_8))));
    }

    /** Drives both a directly callable tool and the skill-discovery and repair path through the production adapters. */
    @ParameterizedTest
    @CsvSource({"openai,true,none", "gemini,true,none", "openai,false,schema", "gemini,false,schema",
        "openai,false,malformedJson", "openai,false,duplicateField", "openai,false,missingCallId",
        "gemini,false,nonObject", "gemini,false,missingCallId", "gemini,false,malformed_tool_call"})
    void continuesNativeToolsFromSavedChat(String providerId, boolean direct, String rejection) throws Exception {
        boolean gemini = "gemini".equals(providerId);
        int skippedReplies = direct ? 2 : 0; // The scripted replies end with a valid lookup and its final answer.
        var requests = new CopyOnWriteArrayList<JsonNode>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(gemini ? "/interactions" : "/responses", exchange -> {
            requests.add(JSON.readTree(exchange.getRequestBody()));
            byte[] bytes = nativeReply(gemini, requests.size() + skippedReplies, rejection);
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        try (var client = AiClient.of(gemini ? new GeminiProvider() : new OpenAiProvider())) {
            var endpoint = AiProviderConfig.builder("test").allowInsecureHttpForLocalTesting()
                .baseUri(URI.create("http://127.0.0.1:" + server.getAddress().getPort())).build();
            LibrarySupportLogic adapter = gemini ? new GeminiService(client, configuration) : new OpenAiService(client, configuration);
            when(configuration.isConfigured(adapter)).thenReturn(true);
            when(configuration.resolveForDomain(adapter, scope.domainName())).thenReturn(endpoint);
            when(configuration.chatScope(endpoint)).thenReturn("scope");
            service.destroy();
            service = new AiChatService(store, assistants, List.of(adapter), tasks, client, configuration, statistics, toolService);
            assistant.setProvider(providerId);
            assistant.setInstructions(direct ? "@tool(lookup) @tool(count) @tool(lookup) @tool(hidden) @group(records)"
                : "@skill(records) @group(records)");
            var lookup = new AiToolDefinition("lookup", "Find record", Map.of("type", "object", "properties",
                Map.of("id", Map.of("type", "integer")), "required", List.of("id")), "/lookup", "GET", Map.of());
            var skill = new AiToolDefinition(AiAssistantRuntime.LOAD_SKILL, "Load skill", Map.of("type", "object"), "/skill", "GET", Map.of());
            var details = new AiToolDefinition(AiAssistantRuntime.LOAD_TOOLS, "Load tools", Map.of("type", "object"), "/details", "GET", Map.of());
            var count = new AiToolDefinition("count", "Count records",
                Map.of("type", "object", "description", "Field help. ".repeat(300)), "/count", "GET", Map.of());
            var definitions = direct ? List.of(details, lookup, count) : List.of(skill, details, lookup);
            when(toolService.resolve(assistant, scope.domainId(), request)).thenReturn(new AiAssistantRuntime(assistant, "", definitions, false));
            var initial = question(null, null);
            String id = initial.requestId();
            var step = execute(service.prepare(initial, scope, notes("attachment-marker")));
            var observations = new ArrayList<Result>();
            if (!direct) {
                assertEquals(skill.name(), step.getToolCall().name());
                observations.add(new Result(skill.name(), Map.of("name", "records"), 200,
                    Map.of("instructions", "Load the record", "tools", List.of(lookup)), false));
                step = continueTools(step, id, observations);
            }
            assertNull(step.getError(), step.getErrorCategory());
            assertEquals("lookup", step.getToolCall().name());
            assertEquals(Map.of("id", 42), step.getToolCall().arguments());
            assertEquals("1|Read record", step.getToolCall().progress());
            assertEquals("Read record", step.getPlan().steps().get(0).title());
            observations.add(new Result("lookup", Map.of("id", 42), 200, Map.of("title", "Welcome"), false,
                step.getToolCall().progress()));
            var last = continueTools(step, id, observations);
            assertEquals("Welcome", last.getResponse());
            assertEquals("completed", last.getPlan().steps().get(0).status());
            assertEquals(direct ? 10 : 20, last.getTotalTokens());
            assertEquals(direct ? new TokenBreakdown(8, 2) : null, last.getTokenBreakdown());
            assertEquals("turn-4", store.get(id, scope).thread().getLastResponseId());
            assertEquals(observations.stream().map(Result::name).toList(),
                service.detail(step.getThreadId(), scope).messages().get(1).toolCalls());
            if (!direct) {
                audit.verify(() -> Adminlog.add(eq(Adminlog.TYPE_AI), argThat(value -> value.startsWith("TOOL_DECISION_REJECTED")
                    && value.contains("Provider response ID: turn-2") && value.contains("decision_validation")), eq(-1), eq(-1)));
            }
            assertEquals(direct ? 2 : 4, requests.size());
            assertTrue(requests.get(0).required("input").toString().contains("attachment-marker"));
            assertEquals(direct ? List.of(details.name(), "lookup", "count") : List.of(skill.name(), details.name()),
                requests.get(0).required("tools").findValuesAsText("name"));
            assertEquals(!direct, requests.get(0).toString().contains("lookup: Find record"));
            if (direct) {
                var schema = requests.get(0).at("/tools/2/parameters");
                assertEquals("string", schema.at("/properties/_progress/type").asText());
                assertEquals(count.inputSchema().get("description"), schema.required("description").asText());
            }
            assertTrue(requests.get(1).required("tools").findValuesAsText("name").contains("lookup"));
            for (int i = 1; i < requests.size(); i++) {
                int n = i + skippedReplies;
                var wire = requests.get(i);
                if (n == 2 && List.of("missingCallId", "malformed_tool_call").contains(rejection)) {
                    // Resubmit the last skill result to the provider without dispatching the skill again.
                    assertEquals(requests.get(i - 1), wire);
                    continue;
                }
                assertEquals("turn-" + n, wire.required(gemini ? "previous_interaction_id" : "previous_response_id").textValue());
                assertEquals(1, wire.required("input").size());
                assertEquals("call-" + n, wire.at("/input/0/call_id").textValue());
                assertEquals(gemini ? "function_result" : "function_call_output", wire.at("/input/0/type").textValue());
                if (gemini) assertEquals(n == 1 ? skill.name() : "lookup", wire.at("/input/0/name").textValue());
                String data = wire.at(gemini ? "/input/0/result/0/text" : "/input/0/output").textValue();
                assertTrue(data.contains(List.of("Load the record", "decision_validation", "Welcome").get(n - 1)));
                var payload = JSON.readTree(data);
                assertFalse(payload.has("arguments"));
                assertFalse(data.contains("inputSchema"));
                if (n == 2) {
                    assertFalse(payload.required("executed").booleanValue());
                    assertFalse(payload.has("rejectedDecision"));
                    if ("malformedJson".equals(rejection) || "duplicateField".equals(rejection) || "nonObject".equals(rejection)) assertTrue(data.contains("single JSON object"));
                }
            }
        } finally { server.stop(0); }
    }

    private static byte[] nativeReply(boolean gemini, int n, String rejection) throws java.io.IOException {
        var reply = JSON.createObjectNode().put("id", "turn-" + n).put("status", gemini && n < 4 ? "requires_action" : "completed");
        var usage = reply.putObject("usage").put("total_tokens", 5);
        if (n == 2 && "malformed_tool_call".equals(rejection)) {
            reply.put("object", "interaction").put("status", "failed").putArray("errors").addObject().put("code", rejection);
            return JSON.writeValueAsBytes(reply);
        }
        if (n >= 3) usage.put(gemini ? "total_input_tokens" : "input_tokens", 4).put(gemini ? "total_output_tokens" : "output_tokens", 1);
        var step = reply.putArray(gemini ? "steps" : "output").addObject();
        if (n < 4) {
            var args = switch (n) {
                case 1 -> Map.of("name", "records");
                case 2 -> Map.of(); // Missing required id.
                default -> Map.of("id", 42, "_progress", "1|Read record");
            };
            step.put("type", "function_call").put("name", n == 1 ? AiAssistantRuntime.LOAD_SKILL : "lookup")
                .put(gemini ? "id" : "call_id", "call-" + n);
            if (gemini) step.set("arguments", JSON.valueToTree(args));
            else step.put("arguments", JSON.writeValueAsString(args));
            if (n == 2) {
                switch (rejection) {
                    case "malformedJson" -> step.put("arguments", "{\"id\":");
                    case "duplicateField" -> step.put("arguments", "{\"body\":{\"editorFields\":{\"plannedPublishingEnabled\":true,\"plannedPublishingEnabled\":true}}}");
                    case "nonObject" -> step.putArray("arguments").add(42);
                    case "missingCallId" -> step.remove(gemini ? "id" : "call_id");
                }
            }
        } else {
            step.put("type", gemini ? "model_output" : "message").putArray("content").addObject()
                .put("type", gemini ? "text" : "output_text").put("text", "Welcome");
        }
        return JSON.writeValueAsBytes(reply);
    }

    /** A cancelled or failed response must not pass its already extracted attachment to a follow-up. */
    @ParameterizedTest
    @CsvSource({"CANCELLED,0", "UNKNOWN,503"})
    void skipsAttachmentsFromUnsuccessfulTurns(AiErrorCategory category, int status) throws Exception {
        var failure = new AiProviderException("openai", status, "Failed", null, true).withCategory(category);
        doThrow(failure).when(provider).getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any());
        var failed = execute(service.prepare(question(null, null), scope, notes("Discarded")));
        assertEquals(category.name(), failed.getErrorCategory());

        var inputs = stubToolDecisions("Follow-up answer");
        var next = execute(prepare(failed.getThreadId(), failed.getRevision()));
        assertEquals("Follow-up answer", next.getResponse());
        assertNull(inputs.get(0).getChatAttachmentContext());
    }

    /** Saved chat restores only missing context while repairing decisions and preserving the accepted continuation. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void continuesTextToolsWithCachedAttachments(boolean legacyReplay) throws Exception {
        String thread = null;
        Long revision = null;
        for (String source : List.of("First", "Second")) {
            var upload = new AiChatRequest(thread, 12L, UUID.randomUUID().toString(), revision, "Read " + source, null);
            var reply = execute(service.prepare(upload, scope, notes(source)));
            thread = reply.getThreadId();
            revision = reply.getRevision();
        }
        clearInvocations(provider, assistants);
        var plain = execute(prepare(thread, revision));
        verify(provider).getPersistentChatResponse(any(), argThat(input -> input.getChatAttachmentContext() == null && input.getInputValue().isEmpty()),
            any(), anyBoolean(), any(), any());

        var inputs = stubToolDecisions("{\"type\":\"call\",\"name\":\"ai_tools_details\",\"arguments\":{\"names\":[\"add_record\"]}}",
            "{", "```json\n{\"type\":\"call\",\"name\":\"add_record\",\"arguments\":{\"title\":\"Page\"}}\n```", "{", "Saved 1596");
        var prepared = prepare(thread, plain.getRevision());
        String requestId = prepared.turn().question().getRequestId();
        var first = execute(prepared);
        assertEquals(AiAssistantRuntime.LOAD_TOOLS, first.getToolCall().name());
        assertFalse(first.getToolCall().write());
        String source = inputs.get(0).getChatAttachmentContext();
        assertTrue(source.contains("Read Second"));
        assertTrue(source.contains("Attachment: notes.txt\nSecond\n"));
        assertFalse(source.contains("First"));
        if (legacyReplay) {
            Path path = root.resolve("7/42").resolve(thread).resolve("ai_chat.json");
            var doc = AiChatFiles.read(path);
            doc.getMessages().get(doc.getMessages().size() - 1).setToolResponseId(null);
            AiChatFiles.write(path, doc);
        }

        var loaded = new Result(first.getToolCall().name(), first.getToolCall().arguments(), 200,
            Map.of("tools", inputs.get(0).getExecution().getToolProtocol().definitions()), false);
        var write = continueTools(first, requestId, List.of(loaded));
        assertEquals("add_record", write.getToolCall().name());
        assertTrue(write.getToolCall().write());
        var messages = service.detail(thread, scope).messages();
        var pending = messages.get(messages.size() - 1);
        assertEquals("add_record", pending.activeTool());
        assertEquals("pending", pending.status());
        assertEquals("", pending.text());
        assertEquals(9, pending.totalTokens());
        assertEquals(new TokenBreakdown(3, 6), pending.tokenBreakdown());
        assertEquals(legacyReplay, inputs.get(1).getExecution().isReplayToolResults());
        assertEquals(legacyReplay ? source : null, inputs.get(1).getChatAttachmentContext());

        var saved = new Result(write.getToolCall().name(), write.getToolCall().arguments(), 200, Map.of("id", 1596), false);
        var last = continueTools(write, requestId, List.of(loaded, saved));
        assertEquals("Saved 1596", last.getResponse());
        var answer = service.detail(thread, scope).messages().get(messages.size() - 1);
        assertEquals(List.of(AiAssistantRuntime.LOAD_TOOLS, "add_record"), answer.toolCalls());
        assertEquals(15, answer.totalTokens());
        assertEquals(new TokenBreakdown(5, 10), answer.tokenBreakdown());
        String afterLoader = legacyReplay ? "response-one" : "id-1";
        assertEquals(List.of("response-one", afterLoader, afterLoader, "id-3", "id-3"), inputs.stream().map(InputDataDTO::getPreviousResponseId).toList());
        assertTrue(inputs.stream().allMatch(input -> "Question".equals(input.getUserPrompt())));
        assertEquals("id-5", store.get(thread, scope).thread().getLastResponseId());
        verify(assistants, times(6)).incrementUsedTokens(12L, 7, 3L);
        verify(provider, never()).prepareChatAttachment(any(), any(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({"3,INVALID_TOOL_STEP", "2,TOKEN_LIMIT_REACHED", "1,INVALID_TOOL_STEP"})
    void chargesRejectedDecisionsUntilAttemptOrQuotaLimit(int attempts, String category) throws Exception {
        stubToolDecisions("{", "{", "{");
        assistant.setTokenLimit(100L);
        if (attempts == 2) when(assistants.countWithReachedTokenLimit(12L, 7)).thenReturn(0L, 0L, 1L);
        if (attempts == 1) when(assistants.incrementUsedTokens(12L, 7, 3L)).thenThrow(new IllegalStateException("Counter unavailable"));
        var result = execute(prepare(null, null));
        assertEquals(category, result.getErrorCategory());
        assertEquals(attempts * 3, result.getTotalTokens());
        verify(assistants, times(attempts)).incrementUsedTokens(12L, 7, 3L);
        verify(statistics, times(attempts)).save(any());
        var saved = store.get(result.getThreadId(), scope);
        var answer = saved.messages().get(1);
        assertEquals(List.of("id-1", "id-2").subList(0, attempts - 1), answer.getEarlierProviderResponseIds());
        assertEquals("id-" + attempts, answer.getProviderResponseId());
        assertEquals(List.of("id-1", "id-2", "id-3").subList(0, attempts), answer.responsesToDelete());
        assertNull(answer.getPendingToolCall());
        assertNull(saved.thread().getLastResponseId());
    }

    /** Waits for an in-flight storage renewal before cleanup, preserving the shutdown caller's interrupt status. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shutdownWaitsForLeaseRenewalBeforeStorageCleanup(boolean interrupted) throws Exception {
        var heartbeatStarted = new CountDownLatch(1);
        var heartbeatFinished = new CountDownLatch(1);
        var shutdownStarted = new CountDownLatch(1);
        var releaseHeartbeat = new Semaphore(0);
        var delayedStore = spy(new AiChatStore());
        doAnswer(call -> {
            heartbeatStarted.countDown();
            try {
                // Match the non-interruptible JVM storage lock used by AiChatFiles.
                releaseHeartbeat.acquireUninterruptibly();
                return call.callRealMethod();
            } finally {
                heartbeatFinished.countDown();
            }
        }).when(delayedStore).heartbeat(any(), anyString(), anyString());
        service.destroy();
        service = new AiChatService(delayedStore, assistants, List.of(provider), tasks, aiClient, configuration, statistics, toolService);
        when(provider.getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any())).thenAnswer(call -> {
            assertTrue(heartbeatStarted.await(5, TimeUnit.SECONDS));
            return new AiResponse("Answer", List.of(), TokenUsage.EMPTY, "completed", "response-one");
        });
        var shutdown = Executors.newSingleThreadExecutor();
        try {
            assertEquals("Answer", execute(prepare(null, null)).getResponse());
            var destroyed = shutdown.submit(() -> {
                if (interrupted) Thread.currentThread().interrupt();
                shutdownStarted.countDown();
                service.destroy();
                return Thread.currentThread().isInterrupted();
            });
            assertTrue(shutdownStarted.await(5, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> destroyed.get(200, TimeUnit.MILLISECONDS),
                "Shutdown must wait until the running renewal stops touching storage");
            releaseHeartbeat.release();
            assertEquals(interrupted, destroyed.get(5, TimeUnit.SECONDS));
            assertEquals(0L, heartbeatFinished.getCount());
        } finally {
            releaseHeartbeat.release();
            shutdown.shutdownNow();
            assertTrue(shutdown.awaitTermination(5, TimeUnit.SECONDS));
            assertTrue(heartbeatFinished.await(5, TimeUnit.SECONDS));
        }
    }

    /** Checks current domain usage at execution time before any text or image provider call, then releases the turn. */
    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void rejectsReachedTokenLimitBeforeProcessingAttachments(boolean withAttachment, boolean streaming) throws Exception {
        assistant.setTokenLimit(100L);
        assistant.setUsedTokens(0L);
        List<AiChatAttachments.Upload> uploads = withAttachment ? AiChatAttachments.read(List.of(imageUpload())) : List.of();
        var input = question(null, null);
        var prepared = service.prepare(input, scope, uploads);
        // Another request exhausted the limit while this attempt was waiting to execute.
        when(assistants.countWithReachedTokenLimit(12L, 7)).thenReturn(1L);

        var response = service.execute(prepared, text -> fail("Blocked requests must not stream text"), streaming, request);

        assertEquals("TOKEN_LIMIT_REACHED", response.getErrorCategory());
        assertEquals("components.ai_assistants.token_limit.reached.js", response.getError());
        assertNull(response.getProviderStatusCode());
        assertTrue(response.getRetryable());
        verify(assistants).countWithReachedTokenLimit(12L, 7);
        verify(provider, never()).prepareChatAttachment(any(), any(), any(), any());
        verify(provider, never()).describeChatImage(any(), any(), any(), any());
        verify(provider, never()).getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any());
        verifyNoInteractions(statistics);
        var saved = new AiChatStore().get(prepared.turn().thread().getId(), scope);
        assertNull(saved.thread().getActiveMessageId());
        assertEquals("error", saved.messages().get(1).getStatus());
        assertEquals("TOKEN_LIMIT_REACHED", saved.messages().get(1).getErrorCategory());

        var duplicate = service.prepare(input, scope, uploads);
        assertEquals(response.getError(), execute(duplicate, streaming).getError());
        verify(assistants).countWithReachedTokenLimit(12L, 7);
    }

    /** Replays a completed delivery after the budget is exhausted without checking or charging it again. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void replaysCompletedResponseAfterTokenLimitIsReached(boolean streaming) throws Exception {
        var input = question(null, null);
        var first = service.prepare(input, scope);
        assertEquals("Answer", execute(first, streaming).getResponse());
        when(assistants.countWithReachedTokenLimit(12L, 7)).thenReturn(1L);

        var duplicate = service.prepare(input, scope);
        var replay = service.execute(duplicate, text -> fail("Replays must not call the provider"), streaming, request);

        assertTrue(duplicate.turn().duplicate());
        assertNull(replay.getError());
        assertEquals("Answer", replay.getResponse());
        verify(assistants).countWithReachedTokenLimit(12L, 7);
        verify(provider).getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any());
        verify(statistics).save(any());
        verify(assistants).incrementUsedTokens(12L, 7, 3L);
    }

    /** A new retry succeeds after resetting usage and preserves the failed attempt in history. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void retriesAfterTokenUsageReset(boolean streaming) {
        when(assistants.countWithReachedTokenLimit(12L, 7)).thenReturn(1L);
        var first = prepare(null, null);
        assertEquals("TOKEN_LIMIT_REACHED", execute(first, streaming).getErrorCategory());
        when(assistants.countWithReachedTokenLimit(12L, 7)).thenReturn(0L);
        var retry = service.prepare(new AiChatRequest(first.turn().thread().getId(), 12L, UUID.randomUUID().toString(),
            1L, "Question", first.turn().message().getId()), scope);

        var response = execute(retry, streaming);

        assertNull(response.getError());
        assertEquals("Answer", response.getResponse());
        verify(assistants, times(2)).countWithReachedTokenLimit(12L, 7);
        verify(statistics).save(any());
        var saved = store.get(first.turn().thread().getId(), scope);
        assertNull(saved.thread().getActiveMessageId());
        assertEquals("TOKEN_LIMIT_REACHED", saved.messages().get(1).getErrorCategory());
        assertEquals("complete", saved.messages().get(2).getStatus());
    }

    /** Saved turns use the standard AI audit and record consumption once, including after a replay. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void auditsAssistantInputAndUsage(boolean streaming) {
        assistant.setClassName("sk.iway.iwcm.doc.DocDetails");
        assistant.setFieldFrom("data");
        assistant.setFieldTo("data");
        assistant.setKeepHtml(true);
        var context = new AiChatContext("/admin/rest/web-pages", "42", "data");
        String requestId = UUID.randomUUID().toString();
        var prepared = service.prepare(new AiChatRequest(null, 12L, requestId, null, "Question", null,
            context, "<p>Original page</p>"), scope);

        var response = execute(prepared, streaming);
        assertEquals(3, response.getTotalTokens());
        var duplicate = service.prepare(new AiChatRequest(prepared.turn().thread().getId(), 12L, requestId, 0L,
            "Question", null, context, "<p>Original page</p>"), scope);
        execute(duplicate, streaming);

        auditEntry(3, "ANSWER_COMPLETED: Assistant (openai)", "Assistant ID: 12", "Assistant name: Assistant",
            "Provider: openai", "Model: model", "Field from: data", "Field to: data", "Thread ID: " + response.getThreadId(),
            "Action cost:", "input_tokens: 1", "output_tokens: 2", "total_tokens: 3", "cached_tokens: 1",
            "Input value:\n<p>Original page</p>", "User prompt:\nQuestion", "AI response:\nAnswer");
        assertCharge(3);
    }

    /** Errors retain their category and response stage, with bounded diagnostics available only in the audit. */
    @ParameterizedTest
    @CsvSource({"UNKNOWN,503,ERROR,0", "UNKNOWN,503,ERROR,40", "UNKNOWN,503,ERROR,2000", "CANCELLED,0,CANCELLED,2000"})
    void auditsFailedAndCancelledTurns(AiErrorCategory category, int status, String auditStatus, int limit) throws Exception {
        when(configuration.auditMaxLength()).thenReturn(limit);
        var failure = new AiProviderException("openai", status, "CHAT requires explicit store(true) for context; token=key", null, false);
        when(provider.getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any())).thenThrow(failure.withCategory(category));
        var turn = prepare(null, null);
        var result = execute(turn);
        assertEquals(category.name(), result.getErrorCategory());
        assertFalse(result.getError().contains("store(true)"));
        verifyNoInteractions(statistics);

        String value = auditEntry(0, auditStatus + ": Assistant (openai) getPersistentChatResponse",
            "Thread ID: " + result.getThreadId(), "Error category: " + category, "Failure stage: generation");
        assertFalse(value.contains("token=key"));
        if (status > 0) assertTrue(value.contains("Provider status: " + status));
        if (limit == 0) assertFalse(value.contains("Provider diagnostic:"));
        else {
            String diagnostic = value.split("Provider diagnostic:\n", 2)[1].split("\nInput value:", 2)[0];
            assertTrue(diagnostic.contains("store(true)"));
            assertTrue(diagnostic.length() <= limit);
        }
    }

    /** The content limit can omit, preserve or truncate a saved turn independently of its metadata. */
    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 40, Integer.MAX_VALUE})
    void respectsAuditContentLimit(int maxLength) {
        when(configuration.auditMaxLength()).thenReturn(maxLength);
        String question = "question ".repeat(150) + "end";
        var prepared = service.prepare(new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, question, null), scope);
        execute(prepared);

        String value = auditEntry(3, "ANSWER_COMPLETED", "Assistant ID: 12", "Thread ID: " + prepared.turn().thread().getId(), "total_tokens: 3");
        if (maxLength <= 0) {
            assertFalse(value.contains("Input value:"));
            assertFalse(value.contains("User prompt:"));
            assertFalse(value.contains("AI response:"));
        } else if (maxLength == Integer.MAX_VALUE) {
            assertTrue(value.contains(question));
            assertTrue(value.endsWith("AI response:\nAnswer"));
        } else {
            int contentStart = value.indexOf("\nInput value:\n");
            assertTrue(contentStart > 0);
            assertTrue(value.length() - contentStart <= maxLength);
        }
    }

    /** Audit storage errors cannot turn a completed answer into a failure or prevent saving its history. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void auditFailurePreservesCompletedAnswer(boolean statisticsUnavailable) {
        audit.when(() -> Adminlog.add(eq(Adminlog.TYPE_AI), anyString(), anyInt(), eq(-1)))
            .thenThrow(new IllegalStateException("Audit unavailable"));
        if (statisticsUnavailable) when(statistics.save(any(AiStatEntity.class))).thenThrow(new IllegalStateException("Statistics unavailable"));
        var prepared = prepare(null, null);

        assertEquals("Answer", execute(prepared).getResponse());
        var saved = store.get(prepared.turn().thread().getId(), scope);
        assertEquals("complete", saved.messages().get(1).getStatus());
        assertNull(saved.thread().getActiveMessageId());
        assertNull(saved.thread().getLeaseUntil());
        verify(statistics).save(any(AiStatEntity.class));
    }

    /** A completed provider response still incurs cost when a stop arrives before its answer is accepted. */
    @Test
    void recordsReportedUsageWhenStoppedAfterProviderResponse() throws Exception {
        when(provider.getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any())).thenAnswer(call -> {
            call.<InputDataDTO>getArgument(1).getCancellationToken().cancel();
            return new AiResponse("Late answer", List.of(), new TokenUsage(1, 2, 3, Map.of()), "completed");
        });
        var prepared = prepare(null, null);

        assertEquals("CANCELLED", execute(prepared).getErrorCategory());
        assertCharge(3);
        auditEntry(3, "CANCELLED: Assistant (openai)");
        assertEquals(3, store.get(prepared.turn().thread().getId(), scope).messages().get(1).getTotalTokens());
    }

    /** A locally blocked turn has no remote storage to clean up and retains its reason on replay. */
    @Test
    void retainsPromptInjectionBlockInHistory() throws Exception {
        doThrow(new BlockedException()).when(provider).getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any());
        var prepared = prepare(null, null);
        var response = execute(prepared);
        assertEquals(BlockedException.CATEGORY, response.getErrorCategory());
        assertEquals("components.ai_assistants.chat.history.promptInjectionBlocked.js", response.getError());
        assertFalse(response.getRetryable());
        String id = prepared.turn().thread().getId();
        var saved = new AiChatStore().get(id, scope).messages().get(1);
        assertFalse(saved.isStorageUnknown());
        assertEquals(0, saved.getTotalTokens());
        assertFalse(saved.getRetryable());
        assertEquals(response.getError(), execute(replay(prepared)).getError());
        verify(provider).getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any());
        verifyNoInteractions(statistics);
    }

    /** Provider retry recommendations survive both transports, a store reload and an idempotent result replay. */
    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void preservesProviderRetryRecommendation(boolean retryable, boolean streaming) throws Exception {
        var failure = new AiProviderException("openai", 400, "Rejected", null, retryable)
            .withLifecycle(new AiRequestLifecycle(State.REJECTED, null));
        when(provider.getPersistentChatResponse(any(), any(), any(), eq(streaming), same(config), any())).thenThrow(failure);
        var prepared = prepare(null, null);

        var response = execute(prepared, streaming);
        assertEquals(retryable, response.getRetryable());
        assertEquals("UNKNOWN", response.getErrorCategory());
        assertEquals(400, response.getProviderStatusCode());

        String id = prepared.turn().thread().getId();
        var saved = new AiChatStore().get(id, scope).messages().get(1);
        assertEquals(retryable, saved.getRetryable());
        assertEquals(retryable, service.detail(id, scope).messages().get(1).retryable());
        var duplicate = replay(prepared);
        assertTrue(duplicate.turn().duplicate());
        assertEquals(retryable, execute(duplicate, streaming).getRetryable());
        verify(provider).getPersistentChatResponse(any(), any(), any(), eq(streaming), same(config), any());
    }

    /** Removing the global binding preserves history but prevents new global conversations and continuation. */
    @ParameterizedTest
    @CsvSource({"CHAT_SEARCH,*", "*,dt-format-text;top-search-field"})
    void removedGlobalBindingMakesHistoryReadOnly(String entity, String fields) {
        assistant.setClassName(entity);
        assistant.setFieldTo(fields);
        var first = prepare(null, null);
        execute(first);
        String id = first.turn().thread().getId();
        assistant.setClassName("*");
        assistant.setFieldTo("dt-format-text");

        var detail = service.detail(id, scope);

        assertFalse(detail.thread().canContinue());
        assertEquals("assistantChanged", detail.thread().unavailableReason());
        assertEquals(2, detail.messages().size());
        assertEquals("Answer", detail.messages().get(1).text());
        assertEquals(1, service.list(scope, 0, "").items().size());
        assertThrows(ResponseStatusException.class, () -> prepare(id, 1L));
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> prepare(null, null));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("assistantChanged", error.getReason());
    }

    /** Attachments reach the provider unchanged and streamed replies survive a store reload. */
    @Test
    void savesAttachmentContextAndStreamedResponse() throws Exception {
        String text = "Before !INCLUDE(/components/gallery/gallery.jsp, perexGroup=1)! after";
        var files = AiChatAttachments.read(List.of(
            new MockMultipartFile("files", "notes.txt", "text/plain", text.getBytes(StandardCharsets.UTF_8)),
            imageUpload()));
        var prepared = service.prepare(new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Read these", null), scope, files);
        when(provider.describeChatImage(any(), any(), any(), same(config))).thenReturn(
            new AiResponse("Image description", List.of(), new TokenUsage(2, 2, 4, Map.of()), "completed"));
        when(provider.getPersistentChatResponse(any(), any(), any(), eq(true), same(config), any())).thenAnswer(call -> {
            InputDataDTO input = call.getArgument(1);
            assertTrue(input.getInputValue().contains(text));
            assertTrue(input.getInputValue().contains("Image description"));
            input.setAuditFinalPrompt("Summarize the attached documents.");
            call.<AiLifecycleListener>getArgument(5).onResponseId("response-one");
            call.<Consumer<String>>getArgument(2).accept(text);
            return new AiResponse(text, List.of(), new TokenUsage(1, 2, 3, Map.of()), "completed", "response-one");
        });
        StringBuilder streamed = new StringBuilder();
        var result = service.execute(prepared, streamed::append, true, request);
        assertEquals(text, streamed.toString());
        assertEquals(7, result.getTotalTokens());
        var saved = new AiChatStore().get(prepared.turn().thread().getId(), scope).messages();
        assertEquals(text, saved.get(1).getText());
        assertEquals(new TokenBreakdown(3, 4), saved.get(1).getTokenBreakdown());
        assertEquals(2, saved.get(0).getAttachments().size());
        assertCharge(7);
        auditEntry(7, "ANSWER_COMPLETED: Assistant (openai) getPersistentChatStreamResponse",
            "Final prompt:\nSummarize the attached documents.", "input_tokens: 3", "output_tokens: 4", "total_tokens: 7");
    }

    /** A later unreadable document does not discard the cost of an image already described for this attempt. */
    @Test
    void retainsImageUsageWhenFollowingAttachmentFails() throws Exception {
        var uploads = AiChatAttachments.read(List.of(
            imageUpload(),
            new MockMultipartFile("files", "broken.pdf", "application/pdf", "%PDF-broken".getBytes(StandardCharsets.UTF_8))));
        when(provider.describeChatImage(any(), any(), any(), same(config))).thenReturn(
            new AiResponse("Image description", List.of(), new TokenUsage(2, 2, 4, Map.of()), "completed"));
        var prepared = service.prepare(new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Read these", null), scope, uploads);

        var response = execute(prepared);
        assertEquals("ATTACHMENT_INVALID", response.getErrorCategory());
        assertFalse(response.getRetryable());
        var saved = new AiChatStore().get(prepared.turn().thread().getId(), scope).messages().get(1);
        assertEquals(4, saved.getTotalTokens());
        assertFalse(saved.isStorageUnknown());
        var duplicate = service.prepare(new AiChatRequest(prepared.turn().thread().getId(), 12L,
            prepared.turn().message().getRequestId(), 0L, "Read these", null), scope, uploads);
        assertFalse(execute(duplicate).getRetryable());
        verify(provider, never()).getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any());
        assertCharge(4);
        auditEntry(4, "ERROR: Assistant (openai)", "Error category: ATTACHMENT_INVALID",
            "input_tokens: 2", "output_tokens: 2", "total_tokens: 4");

        var inputs = stubToolDecisions("Follow-up answer");
        var next = execute(prepare(response.getThreadId(), response.getRevision()));
        assertEquals("Follow-up answer", next.getResponse());
        assertNull(inputs.get(0).getChatAttachmentContext());
    }

    /** Unexpected failures finish the saved turn and expose a localized error instead of provider diagnostics. */
    @Test
    void persistsUnexpectedFailureWithoutExposingProviderDetails() throws Exception {
        IllegalStateException cause = new IllegalStateException("Provider adapter failed");
        when(provider.getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any())).thenThrow(cause);
        var prepared = prepare(null, null);
        String id = prepared.turn().thread().getId();

        var response = execute(prepared);
        assertEquals("UNKNOWN", response.getErrorCategory());
        assertEquals("components.ai_assistants.chat.history.generationFailed.js", response.getError());
        assertTrue(response.getRetryable());
        assertEquals("error", new AiChatStore().get(id, scope).messages().get(1).getStatus());
        var duplicate = replay(prepared);
        assertTrue(execute(duplicate).getRetryable());
        verify(provider).getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any());
    }

    /** Keeps history after partial cleanup and retries only responses without confirmed deletion or absence. */
    @ParameterizedTest
    @EnumSource(AiResponseDeletion.class)
    void continuesDeduplicatesAndDeletesConversation(AiResponseDeletion outcome) throws Exception {
        var first = prepare(null, null);
        assertEquals("Answer", execute(first).getResponse());
        String id = first.turn().thread().getId();
        var duplicate = replay(first);
        assertEquals("Answer", execute(duplicate).getResponse());
        verify(provider).getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any());
        when(provider.getPersistentChatResponse(any(), any(), any(), anyBoolean(), same(config), any())).thenAnswer(call -> {
            assertEquals("response-one", call.<InputDataDTO>getArgument(1).getPreviousResponseId());
            call.<AiLifecycleListener>getArgument(5).onResponseId("response-two");
            return new AiResponse("Next answer", List.of(), new TokenUsage(1, 2, 3, Map.of()), "completed", "response-two");
        });
        assertEquals("Next answer", execute(prepare(id, 1L)).getResponse());
        when(aiClient.deleteResponse("openai", "response-one", config)).thenReturn(outcome);
        when(aiClient.deleteResponse("openai", "response-two", config))
            .thenThrow(new AiProviderException("openai", "Unavailable")).thenReturn(outcome);
        assertEquals("deleteFailed", service.delete(id, scope).error());
        var saved = new AiChatStore().get(id, scope);
        assertEquals("DELETE_PENDING", saved.thread().getStatus());
        assertEquals(4, saved.messages().size());
        assertTrue(saved.messages().get(1).isProviderDeleted());
        assertFalse(saved.messages().get(3).isProviderDeleted());
        assertTrue(service.delete(id, scope).deleted());
        verify(aiClient).deleteResponse("openai", "response-one", config);
        verify(aiClient, times(2)).deleteResponse("openai", "response-two", config);
        assertTrue(store.list(scope, 0).items().isEmpty());
    }

    /** Retention removes whole conversations and attachments, preserving recently used chats. */
    @Test
    void retentionUsesConversationActivityAndRetriesProviderFailures() throws Exception {
        var old = prepare(null, null);
        execute(old);
        String id = old.turn().thread().getId();
        Path directory = root.resolve("7/42").resolve(id);
        Files.writeString(directory.resolve("1.txt"), "old attachment");
        ageConversation(id);
        var recent = prepare(null, null);
        execute(recent);
        Path recentAttachment = root.resolve("7/42").resolve(recent.turn().thread().getId()).resolve("1.txt");
        Files.writeString(recentAttachment, "old attachment in an active conversation");
        Files.setLastModifiedTime(recentAttachment, java.nio.file.attribute.FileTime.fromMillis(1000));
        when(aiClient.deleteResponse("openai", "response-one", config))
            .thenThrow(new AiProviderException("openai", "Unavailable")).thenReturn(AiResponseDeletion.DELETED);
        Date cutoff = new Date(System.currentTimeMillis() - 86_400_000L);

        assertEquals(0, service.deleteOlderThan(scope, cutoff));
        assertEquals("DELETE_PENDING", store.get(id, scope).thread().getStatus());
        assertTrue(Files.exists(directory.resolve("1.txt")));
        // Pending cleanup is retried even though marking deletion updated the conversation timestamp.
        assertEquals(1, service.deleteOlderThan(scope, cutoff));
        assertFalse(Files.exists(directory));
        assertTrue(Files.exists(recentAttachment));
        assertEquals(recent.turn().thread().getId(), store.list(scope, 0).items().get(0).getId());
        verify(aiClient, times(2)).deleteResponse("openai", "response-one", config);
    }

    /** A live attempt and a conversation updated after candidate selection cannot be removed by retention. */
    @Test
    void retentionRechecksActivityAndSkipsActiveAttempts() throws Exception {
        var busy = prepare(null, null);
        String id = busy.turn().thread().getId();
        ageConversation(id);
        Date cutoff = new Date(System.currentTimeMillis() - 86_400_000L);
        assertTrue(store.olderThan(scope, cutoff).contains(id));
        assertEquals(0, service.deleteOlderThan(scope, cutoff));
        assertNotNull(store.get(id, scope).thread().getActiveMessageId());
        verifyNoInteractions(aiClient);

        store.finish(scope, id, busy.turn().message().getId(), "Answer", "complete", 0, null, null);
        assertFalse(store.stopOlderThan(id, scope, cutoff));
        assertNotEquals("DELETE_PENDING", store.get(id, scope).thread().getStatus());
    }

    /** Retention includes editor contexts and processes more than one history page without skipping entries. */
    @Test
    void retentionIncludesAllContextsAndHistoryPages() throws Exception {
        var context = new AiChatContext("/admin/rest/web-pages", "42", "data");
        for (int i = 0; i < 32; i++) {
            var input = new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Question", null,
                i % 2 == 0 ? context : null, "Original page");
            var turn = store.begin(input, scope, assistant, "scope");
            store.finish(scope, turn.thread().getId(), turn.message().getId(), "Answer", "complete", 0, null, null);
            ageConversation(turn.thread().getId());
        }
        var otherDomain = new AiChatStore.Scope(42, 8, "other.test", root);
        var other = store.begin(new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Other", null),
            otherDomain, assistant, "scope");
        var otherHost = new AiChatStore.Scope(42, 7, "other-host.test", root);
        var otherHostTurn = store.begin(new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Other host", null),
            otherHost, assistant, "scope");
        ageConversation(otherHostTurn.thread().getId());

        assertEquals(32, service.deleteOlderThan(scope, new Date(System.currentTimeMillis() - 86_400_000L)));
        assertTrue(store.list(scope, 0).items().isEmpty());
        assertTrue(store.list(scope, 0, "", context).items().isEmpty());
        assertNotNull(store.get(other.thread().getId(), otherDomain));
        assertNotNull(store.get(otherHostTurn.thread().getId(), otherHost));
    }

    private void ageConversation(String id) throws Exception {
        // A lease renewal can still be writing the same conversation after execute() returns.
        AiChatFiles.locked(scope.root(), scope.domainId(), scope.userId(), directory -> {
            Path path = directory.resolve(id).resolve("ai_chat.json");
            var document = AiChatFiles.read(path);
            document.getThread().setUpdated(new Date(1000));
            AiChatFiles.write(path, document);
            return null;
        });
    }

    /** Field chats honor the HTML preference on retries while preserving literal attachments and the original field snapshot. */
    @ParameterizedTest
    @CsvSource({"false,false,false", "false,true,true", "true,false,true", "true,true,false"})
    void fieldChatHonorsHtmlPreferenceAndPreservesRetryContext(boolean keepHtml, boolean streaming, boolean inputIsSelectedTextInEditor) throws Exception {
        assistant.setClassName("sk.iway.iwcm.doc.DocDetails");
        assistant.setKeepHtml(keepHtml);
        var context = new AiChatContext("/admin/rest/web-pages", "42", "data");
        String originalPage = "<p>Original page</p>!INCLUDE(/components/page.jsp)!";
        String document = "<p>Document context</p>!INCLUDE(/components/attachment.jsp)!";
        var files = notes(document);
        var first = service.prepare(new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Question", null,
            context, originalPage, inputIsSelectedTextInEditor), scope, files);
        when(provider.getPersistentChatResponse(any(), any(), any(), eq(streaming), same(config), any()))
            .thenThrow(new AiProviderException("openai", 503, "Try again", null, true));
        assertNotNull(execute(first, streaming).getError());
        String id = first.turn().thread().getId();
        var retry = service.prepare(new AiChatRequest(id, 12L, UUID.randomUUID().toString(), 1L, "Question", first.turn().message().getId(),
            context, "<p>Changed page</p>"), scope);
        assertNotNull(execute(retry, streaming).getError());

        var inputs = ArgumentCaptor.forClass(InputDataDTO.class);
        verify(provider, times(2)).getPersistentChatResponse(any(), inputs.capture(), any(), eq(streaming), same(config), any());
        String attachmentContext = "\nAttachment: notes.txt\n" + document + "\n";
        for (InputDataDTO input : inputs.getAllValues()) {
            assertEquals(inputIsSelectedTextInEditor, input.isInputIsSelectedTextInEditor());
            assertTrue(input.getInputValue().endsWith(attachmentContext));
            String pageContext = input.getInputValue().substring(0, input.getInputValue().length() - attachmentContext.length());
            assertEquals(keepHtml ? originalPage : "Original page", pageContext.strip());
        }
        var savedQuestion = new AiChatStore().get(id, scope).messages().get(0);
        assertEquals(originalPage, savedQuestion.getInputValue());
        assertEquals(inputIsSelectedTextInEditor, savedQuestion.isInputIsSelectedTextInEditor());
        assertEquals(files.get(0).attachment().sha256(), savedQuestion.getAttachments().get(0).sha256());
        assertEquals(context, service.detail(id, scope).thread().context());
        assertTrue(service.detail(id, scope).thread().canContinue());
        assertTrue(service.list(scope, 0, "").items().isEmpty());
        assertEquals(1, service.list(scope, 0, "", context).items().size());
    }

    /** Deletion finishes after a queued task is cancelled before generation starts. */
    @Test
    void deletesConversationWhenQueuedTaskIsCancelled() throws Exception {
        var prepared = prepare(null, null);
        String id = prepared.turn().thread().getId();
        doAnswer(call -> {
            assertFalse(service.delete(id, scope).deleted());
            return AssistantResponseDTO.fromError(new CancellationException());
        }).when(tasks).runChatTask(eq(id), same(scope), any(), any());

        assertEquals("CANCELLED", execute(prepared).getErrorCategory());
        assertEquals(HttpStatus.NOT_FOUND,
            assertThrows(ResponseStatusException.class, () -> store.get(id, scope)).getStatusCode());
        verify(provider, never()).getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any());
    }

    /** Failed turns keep the last continuation and use lifecycle facts, not HTTP status, for cleanup. */
    @ParameterizedTest
    @CsvSource({"NOT_SUBMITTED,503,", "REJECTED,503,", "UNKNOWN,429,", "RESPONSE_OBSERVED,404,failed-response", "RESPONSE_OBSERVED,429,"})
    void expirationKeepsHistoryAndDoesNotReplay(State state, int status, String responseId) throws Exception {
        var first = prepare(null, null);
        execute(first);
        String id = first.turn().thread().getId();
        when(provider.getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any())).thenThrow(
            new AiProviderException("openai", status, "Expired", null, false).withCategory(AiErrorCategory.INVALID_CONTINUATION)
                .withLifecycle(new AiRequestLifecycle(state, responseId)));
        assertEquals("INVALID_CONTINUATION", execute(prepare(id, 1L)).getErrorCategory());
        var detail = service.detail(id, scope);
        assertFalse(detail.thread().canContinue());
        assertEquals(4, detail.messages().size());
        var saved = new AiChatStore().get(id, scope);
        assertEquals("response-one", saved.thread().getLastResponseId());
        assertEquals(responseId, saved.messages().get(3).getProviderResponseId());
        boolean unknown = state == State.UNKNOWN || (state == State.RESPONSE_OBSERVED && responseId == null);
        assertEquals(unknown, saved.messages().get(3).isStorageUnknown());
        assertEquals(!unknown, service.delete(id, scope).deleted());
        if (unknown) assertTrue(service.deleteLocal(id, scope).deleted());
        assertTrue(store.list(scope, 0).items().isEmpty());
        verify(provider, times(2)).getPersistentChatResponse(any(), any(), any(), anyBoolean(), any(), any());
    }
}
