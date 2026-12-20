package sk.iway.iwcm.components.ai.tools.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webjetcms.ai.AiResponse;
import com.webjetcms.ai.AiToolCall;
import com.webjetcms.ai.AiToolStep;
import com.webjetcms.ai.TokenUsage;

import sk.iway.iwcm.components.ai.chat.AiChatEntry.WriteOutcome;
import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
import sk.iway.iwcm.components.ai.dto.InputDataDTO;
import sk.iway.iwcm.components.ai.dto.WebpageEditorContext;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.i18n.Prop;

/** Checks deferred contracts, content versions and server validation independently of provider behavior. */
class AiToolProtocolTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Map<String, Object> schema = Map.of("type", "object", "properties", Map.of("body", Map.of("$ref", "#/$defs/Record")),
            "required", List.of("body"), "$defs", Map.of("Record", Map.of("type", "object", "properties",
                Map.of("title", Map.of("type", "string")), "required", List.of("title"))));
    private final AiToolDefinition save = new AiToolDefinition("save", "Save a record", schema, "/records", "POST", Map.of());

    private static AssistantResponseDTO decide(AiToolProtocol protocol, String text) {
        return decide(input(protocol, false), text, null, null);
    }

    private static void assertCorrection(AssistantResponseDTO response, String reason) {
        assertNull(response.getToolCall());
        assertTrue(response.getToolCorrection().contains(reason), response::getToolCorrection);
    }

    private static AiToolProtocol chat(AiToolDefinition tool, AiToolProtocol.Result... results) {
        var assistant = new AssistantDefinitionEntity();
        assistant.setAction("live_chat");
        return AiToolProtocol.prepare(new AiAssistantRuntime(assistant, "", List.of(tool), tool.writes()), List.of(results));
    }

    /** Native and text decisions must dispatch the same target through the ordinary endpoint validation. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void bindsLibraryCallsOnlyForAnImplicitEditorTarget(boolean nativeCall) {
        var saved = new WebpageEditorContext(42, 3, 7, true, null);
        var draft = new WebpageEditorContext(null, 3, 7, true, null);
        for (String action : List.of("list", "describe", "prepare")) {
            String name = "page_builder_library_" + action;
            assertEquals(Map.of("docId", 42, "groupId", 3, "tempId", 7), libraryDecision(nativeCall, name, "{}", saved).getToolCall().arguments());
            assertEquals(Map.of("groupId", 3, "tempId", 7), libraryDecision(nativeCall, name, "{}", draft).getToolCall().arguments());
        }
        String name = "page_builder_library_list";
        assertTrue(AiToolProtocol.sameJson(Map.of("groupId", 99),
            libraryDecision(nativeCall, name, "{\"groupId\":99}", saved).getToolCall().arguments()));
        assertCorrection(libraryDecision(nativeCall, name, "{\"docId\":\"wrong\"}", saved), "must have type integer");
        assertEquals(Map.of(), libraryDecision(nativeCall, name, "{}", null).getToolCall().arguments());
        assertEquals(Map.of(), libraryDecision(nativeCall, "other_tool", "{}", saved).getToolCall().arguments());
    }

    private static AssistantResponseDTO libraryDecision(boolean nativeCall, String name, String args, WebpageEditorContext editor) {
        var id = Map.of("type", "integer");
        var schema = Map.<String, Object>of("type", "object", "properties", Map.of("docId", id, "groupId", id, "tempId", id));
        var tool = new AiToolDefinition(name, "Read", schema, "/library", "GET", Map.of());
        String text = nativeCall ? null : "{\"type\":\"call\",\"name\":\"" + name + "\",\"arguments\":" + args + "}";
        var input = input(new AiToolProtocol(List.of(tool), List.of()), nativeCall);
        input.setWebpageEditor(editor);
        return decide(input, text, nativeCall ? new AiToolCall("call", name, args) : null, null);
    }

    private static InputDataDTO input(AiToolProtocol protocol, boolean nativeTools) {
        var input = new InputDataDTO();
        input.getExecution().setToolProtocol(protocol);
        if (nativeTools) input.getExecution().setNativeTools(protocol.nativeTools());
        return input;
    }

    private static AssistantResponseDTO decide(InputDataDTO input, String text, AiToolCall call, Prop prop) {
        var step = new AiToolStep(new AiResponse(text, List.of(), TokenUsage.EMPTY, "completed", "turn"), call);
        var result = new AssistantResponseDTO();
        AiToolProtocol.applyStep(step, input, result, prop, Map.of());
        return result;
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void requestsFolderSelectionOnlyForAStandaloneChatDecision(boolean nativeTools) {
        var prop = mock(Prop.class);
        org.mockito.Mockito.when(prop.getText("components.ai_assistants.chat.chooseFolder.js")).thenReturn("Select a folder");
        var input = input(chat(save), nativeTools);
        String marker = "[[WEBJET_SELECT_PAGE_FOLDER]]";
        assertFalse(decide(input, "Example: " + marker, null, prop).isFolderRequested());
        assertFalse(decide(new AiToolProtocol(List.of(save), List.of()), marker).isFolderRequested());
        var response = decide(input, " " + marker + "\n", null, prop);
        assertTrue(response.isFolderRequested());
        assertEquals("Select a folder", response.getResponse());
    }

    /** Native chat adds one optional field to the offered schema without changing the registered contract. */
    @Test
    void offersProgressOnlyOnNativeChatSchemas() throws Exception {
        var chat = chat(save);
        assertEquals(1, chat.nativeTools().size());
        var offered = JSON.readTree(chat.nativeTools().get(0).inputSchema());
        var expected = JSON.valueToTree(schema);
        expected.withObject("/properties").putObject("_progress").put("type", "string");
        assertEquals(expected, offered);
        var ordinary = AiToolProtocol.prepare(new AiAssistantRuntime(new AssistantDefinitionEntity(), "", List.of(save), true), List.of());
        assertFalse(ordinary.nativeTools().get(0).inputSchema().contains("_progress"));
        assertFalse(ordinary.instructions().contains("_progress"));
    }

    /** Ignore malformed display hints and compare only endpoint arguments when a chat resumes. */
    @Test
    void stripsTextProgressBeforeValidationAndDuplicateChecks() {
        var read = new AiToolDefinition("read", "Read", Map.of("type", "object", "additionalProperties", false), "/records", "GET", Map.of());
        var chat = chat(read);
        String call = """
                {"type":"call","name":"read","arguments":{"_progress":%s}}
                """;
        assertEquals(new AiToolProtocol.Call("read", Map.of(), false), decide(chat, call.formatted("{}")).getToolCall());
        var first = decide(chat, call.formatted("\"1|Read|Check\"")).getToolCall();
        assertEquals(new AiToolProtocol.Call("read", Map.of(), false, false, "1|Read|Check"), first);

        var lookup = new AiToolProtocol.Result(first.name(), first.arguments(), 200, Map.of(), false, first.progress());
        var resumed = chat(read, lookup);
        assertTrue(resumed.observations(false).contains("1|Read|Check"));
        assertTrue(resumed.nativeResult("id").output().contains("success"));
        assertCorrection(decide(resumed, call.formatted("\"2\"")), "same read");
        var results = new ArrayList<>(Collections.nCopies(AiToolProtocol.MAX_CALLS, lookup));
        AiToolProtocol.validateResults(results);
        results.add(lookup);
        assertThrows(IllegalArgumentException.class, () -> AiToolProtocol.validateResults(results));
    }

    /** Counts and write outcomes come from the existing round, including validation failures returned with HTTP 200. */
    @Test
    void keepsPartialAndRejectedStepsVisible() {
        var first = new AiToolProtocol.Result("save", Map.of(), 200, Map.of(), false, "1:4/8|Update records|Check values|Save changes");
        var rejected = new AiToolProtocol.Result("save", Map.of(), 200, Map.of("fieldErrors", List.of("invalid")), false, "3");
        var plan = AiTaskPlan.replay(new AiToolProtocol(List.of(save), List.of(first, rejected)), null);
        assertEquals(new AiTaskPlan.Step("Update records", "unfinished", 4, 8), plan.steps().get(0));
        assertEquals("completed", plan.steps().get(1).status());
        assertEquals("failed", plan.steps().get(2).status());
        var uncertain = new AiToolProtocol.Result("save", Map.of(), 503, null, true, "2");
        plan = AiTaskPlan.replay(new AiToolProtocol(List.of(save), List.of(first, uncertain)), null);
        assertEquals("unfinished", plan.steps().get(1).status());
        assertNull(AiTaskPlan.sanitize("2:9/8"));
        assertNull(AiTaskPlan.sanitize("1|"));
    }

    /** Reopened numbered plans can have gaps between successful operations. Preserve explicit outcomes. */
    @Test
    void fillsOnlyPendingIntermediateSteps() {
        var saved = new AiTaskPlan(List.of(
            new AiTaskPlan.Step("Find section", "completed", null, null),
            new AiTaskPlan.Step("Draft content", "pending", null, null),
            new AiTaskPlan.Step("Upload", "failed", null, null),
            new AiTaskPlan.Step("Review", "unfinished", 1, 2),
            new AiTaskPlan.Step("Save page", "completed", null, null),
            new AiTaskPlan.Step("Publish", "pending", null, null)));
        assertEquals(List.of("completed", "completed", "failed", "unfinished", "completed", "pending"),
            saved.withIntermediateSteps().steps().stream().map(AiTaskPlan.Step::status).toList());
    }

    /** A real endpoint field or composed root schema retains its own meaning. */
    @Test
    void preservesIncompatibleAndCollidingSchemas() throws Exception {
        var fields = Map.<String, Object>of("properties", Map.of("_progress", Map.of("type", "integer")));
        for (var contract : List.of(fields, Map.<String, Object>of("oneOf", List.of(fields)))) {
            var tool = new AiToolDefinition("read", "Read", contract, "/records", "GET", Map.of());
            var chat = chat(tool);
            assertEquals(JSON.valueToTree(contract), JSON.readTree(chat.nativeTools().get(0).inputSchema()));
            var call = decide(chat, "{\"type\":\"call\",\"name\":\"read\",\"arguments\":{\"_progress\":5}}").getToolCall();
            assertNull(call.progress());
            assertEquals(5, ((Number) call.arguments().get("_progress")).intValue());
        }
    }

    /** The version identifies the complete contract, including changes omitted from the short preview. */
    @Test
    void versionsIgnoreMapOrderButChangeWithTheContract() throws Exception {
        var reordered = new LinkedHashMap<String, Object>();
        schema.keySet().stream().sorted(java.util.Comparator.reverseOrder()).forEach(key -> reordered.put(key, schema.get(key)));
        var same = new AiToolDefinition(save.name(), save.description(), reordered, save.path(), save.httpMethod(), save.conditions());
        assertEquals(save.version(), same.version());
        assertEquals(save.version(), save.preview().version());
        assertEquals(save.version(), JSON.readTree(JSON.writeValueAsString(save)).path("version").asText());
        assertEquals(save.version(), tools.jackson.databind.json.JsonMapper.builder().build().valueToTree(save).path("version").asText());

        var changed = new LinkedHashMap<>(schema);
        changed.put("required", List.of());
        assertNotEquals(save.version(), new AiToolDefinition(save.name(), save.description(), changed, save.path(), save.httpMethod(), save.conditions()).version());
        assertNotEquals(save.version(), new AiToolDefinition(save.name(), save.description(), schema, "/records/new", save.httpMethod(), save.conditions()).version());
        assertNotEquals(save.version(), new AiToolDefinition(save.name(), save.description(), schema, save.path(), "PUT", save.conditions()).version());
        assertNotEquals(save.version(), new AiToolDefinition(save.name(), save.description(), schema, save.path(), save.httpMethod(),
                save.conditions(), "json", Map.of("type", "object")).version());
        String description = "Guidance. ".repeat(30);
        var first = new AiToolDefinition("save", description + "First", schema, "/records", "POST", Map.of());
        var second = new AiToolDefinition("save", description + "Second", schema, "/records", "POST", Map.of());
        assertEquals(first.preview().description(), second.preview().description());
        assertTrue(first.preview().description().length() <= 161);
        assertNotEquals(first.version(), second.version());
    }

    private static AssistantResponseDTO decideCall(AiToolProtocol protocol, boolean nativeCall, String name, String args, Prop prop) {
        String text = nativeCall ? null : "{\"type\":\"call\",\"name\":\"" + name + "\",\"arguments\":" + args + "}";
        var call = nativeCall ? new AiToolCall("call", name, args) : null;
        return decide(input(protocol, nativeCall), text, call, prop);
    }

    /** A valid history must still have room for the write arguments and the endpoint response. */
    @ParameterizedTest
    @CsvSource({"webpages_edit,json,360,true", "webpages_edit,json,360,false",
            "groups_handle_editor,json,360,true", "groups_handle_editor,json,360,false",
            "save,json,476,true", "save,text,440,false", "save,dynamic,440,true"})
    void reservesHistorySpaceBeforeDispatchingWrites(String name, String responseType, int pageKiB, boolean nativeCall) {
        var read = new AiToolDefinition("webpages_get_one", "Read", Map.of(), "/pages", "GET", Map.of());
        var write = new AiToolDefinition(name, "Write", schema, "/pages", "PUT", Map.of(), responseType, null);
        var tools = List.of(read, write);
        // After four reads the 128 KiB arguments fit, but the full response would exceed 2 MiB.
        var page = new AiToolProtocol.Result(read.name(), Map.of("id", 1), 200, "ž".repeat(pageKiB * 512), false);
        var history = Collections.nCopies(4, page);
        AiToolProtocol.validateResults(history);
        var prop = mock(Prop.class);
        org.mockito.Mockito.when(prop.getText(AiToolProtocol.TOOL_LIMIT_MESSAGE)).thenReturn("Limit reached");
        String args = "{\"body\":{\"title\":\"" + "x".repeat(128 * 1024) + "\"}}";

        var smaller = new AiToolProtocol(tools, history.subList(0, 3));
        assertEquals(name, decideCall(smaller, nativeCall, name, args, prop).getToolCall().name());
        var result = decideCall(new AiToolProtocol(tools, history), nativeCall, name, args, prop);
        assertEquals(AiToolProtocol.TOOL_LIMIT_REACHED, result.getErrorCategory());
        assertNull(result.getToolCall());
        assertNull(result.getToolCorrection());
    }

    /** The browser's response cap must fit alongside the existing results and the next call's metadata. */
    @ParameterizedTest
    @CsvSource({
            "webpages_get_one,json,512,true", "webpages_get_one,json,512,false", "groups_get_all,json,512,false",
            "page_builder_library_prepare,json,512,true", "page_builder_library_describe,json,512,false",
            "ai_tools_preview,json,1024,true", "ai_tools_details,json,1024,false", "ai_tools_load_skill,json,1024,true",
            "ai_skill_preview,json,1024,true", "ai_skill_get_by_name,json,1024,false",
            "lookup,json,32,false", "lookup,text,192,true", "lookup,dynamic,192,false"
    })
    void reservesHistorySpaceBeforeDispatchingReads(String name, String responseType, int reservedKiB, boolean nativeCall) {
        boolean readOnlyPost = "page_builder_library_prepare".equals(name);
        var tool = new AiToolDefinition(name, "Read", Map.of(), "/lookup", readOnlyPost ? "POST" : "GET",
                Map.of(), responseType, null, readOnlyPost);
        var prop = mock(Prop.class);
        org.mockito.Mockito.when(prop.getText(AiToolProtocol.TOOL_LIMIT_MESSAGE)).thenReturn("Limit reached");

        // Four UTF-8 page bodies leave the response budget plus 1 KiB for the JSON envelopes.
        int pageBytes = (2048 - reservedKiB - 1) * 1024 / 4;
        String data = "ž".repeat(pageBytes / 2);
        var history = new ArrayList<AiToolProtocol.Result>();
        for (int id = 1; id <= 4; id++) {
            history.add(new AiToolProtocol.Result("webpages_get_one", Map.of("id", id), 200, Map.of("data", data), false));
        }
        AiToolProtocol.validateResults(history);
        var protocol = new AiToolProtocol(List.of(tool), history);
        var allowed = decideCall(protocol, nativeCall, name, "{}", prop);
        assertEquals(new AiToolProtocol.Call(name, Map.of(), false), allowed.getToolCall());

        String args = "{\"query\":\"" + "x".repeat(1024) + "\"}";
        var blocked = decideCall(protocol, nativeCall, name, args, prop);
        assertEquals(AiToolProtocol.TOOL_LIMIT_REACHED, blocked.getErrorCategory());
        assertNull(blocked.getToolCall());
        assertNull(blocked.getToolCorrection());
    }

    /** Recovery IDs determine the outcome independently of translated notices. Only partial writes block a new write. */
    @ParameterizedTest
    @CsvSource({"webpages_action, recoverDoc", "groups_action, recoverGroup"})
    void distinguishesRecoveryOutcomes(String name, String action) {
        var tool = new AiToolDefinition(name, "Restore", Map.of(), "/action/{action}", "POST", Map.of());
        var args = Map.<String, Object>of("action", action, "ids[]", List.of(10, 20));
        for (var state : List.of("success", "rejected", "partial")) {
            var restored = switch (state) {
                case "success" -> List.of(10L, 20L);
                case "partial" -> List.of(10L);
                default -> List.<Long>of();
            };
            var failed = List.of(10L, 20L).stream().filter(id -> !restored.contains(id)).toList();
            var result = new AiToolProtocol.Result(name, args, 200, Map.of("recoveredIds", restored, "failedIds", failed), false);
            var protocol = new AiToolProtocol(List.of(tool, save), List.of(result));
            assertTrue(protocol.observations(false).contains("\"outcome\":\"" + state + "\""), () -> protocol.observations(false));
            var summary = WriteOutcome.from(result, false);
            assertEquals(restored, summary.ids());
            assertEquals(failed, summary.failedIds());
            assertEquals(!failed.isEmpty(), summary.rejected());
            assertFalse(summary.uncertain());
            var next = decide(protocol, """
                    {"type":"call","name":"save","arguments":{"body":{"title":"Other"}}}
                    """);
            if ("partial".equals(state)) assertCorrection(next, "unknown or partial");
            else assertEquals("save", next.getToolCall().name());
        }
    }

    /** A legacy warning or missing or conflicting IDs cannot confirm that a batch completed. */
    @Test
    void incompleteRecoveryCannotAuthorizeAnotherWrite() {
        var tool = new AiToolDefinition("groups_action", "Restore", Map.of(), "/action/{action}", "POST", Map.of());
        var args = Map.<String, Object>of("action", "recoverGroup", "ids[]", List.of(10, 20));
        for (var body : List.of(Map.of("notify", List.of(Map.of("type", "warning"))),
                Map.of("recoveredIds", List.of(10), "failedIds", List.of()),
                Map.of("recoveredIds", List.of(10), "failedIds", List.of(10, 20)))) {
            var result = new AiToolProtocol.Result(tool.name(), args, 200, body, false);
            var protocol = new AiToolProtocol(List.of(tool, save), List.of(result));
            assertTrue(WriteOutcome.from(result, false).uncertain());
            assertCorrection(decide(protocol, """
                    {"type":"call","name":"save","arguments":{"body":{"title":"Other"}}}
                    """), "unknown or partial");
        }
    }

    /** A warning about an ordinary successful operation is informational. */
    @Test
    void ordinaryWarningsDoNotRejectWrites() {
        var result = new AiToolProtocol.Result("save", Map.of(), 200,
                Map.of("notify", List.of(Map.of("type", "warning"))), false);
        assertFalse(WriteOutcome.from(result, false).rejected());
    }

    /** A later operation permits a fresh read but cannot make a repeated write safe. */
    @Test
    void checksReadsAgainstTheLastCallAndWritesAgainstTheWholeTurn() {
        var read = new AiToolDefinition("read", "Read a record", schema, "/records", "GET", Map.of());
        var tools = List.of(read, save);
        var arguments = Map.<String, Object>of("body", Map.of("title", "Page"));
        var lookup = new AiToolProtocol.Result("read", arguments, 200, Map.of(), false);
        var saved = new AiToolProtocol.Result("save", arguments, 200, Map.of(), false);
        var uncertain = new AiToolProtocol.Result("save", arguments, 0, Map.of(), true);
        String call = "{\"type\":\"call\",\"name\":\"%s\",\"arguments\":{\"body\":{\"title\":\"Page\"}}}";

        var afterSave = new AiToolProtocol(tools, List.of(lookup, saved));
        var afterRead = new AiToolProtocol(tools, List.of(saved, lookup));
        var afterUncertainWrite = new AiToolProtocol(tools, List.of(saved, uncertain));
        assertEquals("read", decide(afterSave, call.formatted("read")).getToolCall().name());
        assertCorrection(decide(afterRead, call.formatted("read")), "same read");
        assertCorrection(decide(afterRead, call.formatted("save")), "identical write");
        assertCorrection(decide(afterUncertainWrite, call.formatted("save")), "unknown or partial");
    }

    /** Hiding a schema from the prompt does not hide it from argument validation or allow unassigned calls. */
    @Test
    void validatesDeferredArgumentsAndAllowsOrdinaryAnswers() {
        var protocol = new AiToolProtocol(List.of(save), List.of());
        assertFalse(protocol.instructions().contains("\"title\"") || protocol.instructions().contains("\"$defs\""));
        var answer = decide(protocol, "Hello!");
        assertEquals("Hello!", answer.getResponse());
        assertNull(answer.getToolCall());
        assertCorrection(decide(protocol, "{\"type\":\"call\",\"name\":\"save\",\"arguments\":{\"body\":{}}}"),
                "arguments.body.title is required");
        String call = "{\"type\":\"call\",\"name\":\"%s\",\"arguments\":{\"body\":{\"title\":\"%s\"}}}";
        assertEquals(new AiToolProtocol.Call("save", Map.of("body", Map.of("title", "Page")), true),
                decide(protocol, call.formatted("save", "Page")).getToolCall());
        for (String invalid : List.of(call.formatted("unassigned", "Page"), call.formatted("save", "Page") + " {}",
                call.formatted("save", "€".repeat(AiToolProtocol.MAX_ARGUMENT_BYTES / 3)))) {
            assertEquals(AiToolProtocol.INVALID_TOOL_STEP, decide(protocol, invalid).getErrorCategory());
        }
    }

}
