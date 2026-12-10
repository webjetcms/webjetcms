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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webjetcms.ai.AiResponse;
import com.webjetcms.ai.AiToolCall;
import com.webjetcms.ai.AiToolStep;

import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
import sk.iway.iwcm.components.ai.dto.InputDataDTO;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.i18n.Prop;

/** Checks deferred contracts, content versions and server validation independently of provider behavior. */
class AiToolProtocolTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Map<String, Object> schema = Map.of("type", "object", "properties", Map.of("body", Map.of("$ref", "#/$defs/Record")),
            "required", List.of("body"), "$defs", Map.of("Record", Map.of("type", "object", "properties",
                Map.of("title", Map.of("type", "string")), "required", List.of("title"))));
    private final AiToolDefinition save = new AiToolDefinition("save", "Save a record", schema, "/records", "POST", Map.of());

    /** Both provider prompts explain that chat references do not confirm writes. */
    @Test
    void explainsChatReferencesAndWriteConfirmation() {
        var protocol = new AiToolProtocol(List.of(save), List.of());
        for (String instructions : List.of(protocol.instructions(), protocol.nativeInstructions(protocol.nativeTools()))) {
            assertTrue(instructions.contains("@skill(name)"));
            assertTrue(instructions.contains("@tool(name)"));
            assertTrue(instructions.contains("References grant no permissions or write confirmation"));
        }
        var response = new AssistantResponseDTO();
        protocol.apply("""
                {"type":"call","name":"save","arguments":{"body":{"title":"Page"}}}
                """, response, null);
        assertTrue(response.getToolCall().write());
    }

    @Test
    void requestsFolderSelectionOnlyForAStandaloneDecision() {
        var prop = mock(Prop.class);
        org.mockito.Mockito.when(prop.getText("components.ai_assistants.chat.chooseFolder.js")).thenReturn("Select a folder");
        var response = new AssistantResponseDTO();
        response.setResponse("Example: [[WEBJET_SELECT_PAGE_FOLDER]]");
        AiToolProtocol.resolveFolderRequest(response, prop);
        assertFalse(response.isFolderRequested());
        response.setResponse(" [[WEBJET_SELECT_PAGE_FOLDER]]\n");
        AiToolProtocol.resolveFolderRequest(response, prop);
        assertTrue(response.isFolderRequested());
        assertEquals("Select a folder", response.getResponse());
    }

    /** Native chat adds one optional field to the offered schema without changing the registered contract. */
    @Test
    void carriesProgressOnTheExistingNativeCall() throws Exception {
        var runtime = new AiAssistantRuntime(new AssistantDefinitionEntity(), "", List.of(save), true);
        var chat = AiToolProtocol.prepareForChat(runtime, List.of(), "", Map.of());
        assertEquals(1, chat.nativeTools().size());
        var offered = JSON.readTree(chat.nativeTools().get(0).inputSchema());
        var expected = JSON.valueToTree(schema);
        expected.withObject("/properties").putObject("_progress").put("type", "string");
        assertEquals(expected, offered);
        var ordinary = AiToolProtocol.prepare(runtime, List.of());
        assertFalse(ordinary.nativeTools().get(0).inputSchema().contains("_progress"));
        assertFalse(ordinary.instructions().contains("_progress"));
        assertFalse(chat.instructions().contains(AiTaskPlan.LEGACY_TOOL));

        var input = new InputDataDTO();
        input.getExecution().setToolProtocol(chat);
        var response = new AssistantResponseDTO();
        var call = new AiToolCall("id", "save", """
                {"body":{"title":"Page"},"_progress":"1|Save draft|Publish"}
                """);
        AiToolProtocol.applyStep(new AiToolStep(AiResponse.text(""), call), input, response, null, Map.of());
        assertEquals("1|Save draft|Publish", response.getToolCall().progress());
        assertEquals(Map.of("body", Map.of("title", "Page")), response.getToolCall().arguments());
        assertTrue(response.getToolCall().write());
    }

    /** Ignore malformed display hints and compare only endpoint arguments, including across old progress acknowledgements. */
    @Test
    void stripsTextProgressBeforeValidationAndDuplicateChecks() {
        var read = new AiToolDefinition("read", "Read", Map.of("type", "object", "additionalProperties", false), "/records", "GET", Map.of());
        var runtime = new AiAssistantRuntime(new AssistantDefinitionEntity(), "", List.of(read), false);
        var chat = AiToolProtocol.prepareForChat(runtime, List.of(), "", Map.of());
        String call = """
                {"type":"call","name":"read","arguments":{"_progress":%s}}
                """;
        var response = new AssistantResponseDTO();
        chat.apply(call.formatted("{}"), response, null);
        assertEquals(new AiToolProtocol.Call("read", Map.of(), false), response.getToolCall());
        response = new AssistantResponseDTO();
        chat.apply(call.formatted("\"1|Read|Check\""), response, null);
        var first = response.getToolCall();
        assertEquals("1|Read|Check", first.progress());
        assertEquals(Map.of(), first.arguments());

        var lookup = new AiToolProtocol.Result(first.name(), first.arguments(), 200, Map.of(), false, first.progress());
        var legacy = new AiToolProtocol.Result(AiTaskPlan.LEGACY_TOOL, Map.of("steps", List.of()), 200, Map.of("accepted", true), false);
        var resumed = AiToolProtocol.prepareForChat(runtime, List.of(lookup, legacy), "", Map.of());
        assertTrue(resumed.observations(false).contains("1|Read|Check"));
        assertTrue(resumed.nativeResult("id").output().contains("accepted"));
        response = new AssistantResponseDTO();
        resumed.apply(call.formatted("\"2\""), response, null);
        assertNull(response.getToolCall());
        assertTrue(response.getToolCorrection().contains("same read"));
        var results = new ArrayList<>(Collections.nCopies(AiToolProtocol.MAX_CALLS, lookup));
        results.add(legacy);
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
            var runtime = new AiAssistantRuntime(new AssistantDefinitionEntity(), "", List.of(tool), false);
            var chat = AiToolProtocol.prepareForChat(runtime, List.of(), "", Map.of());
            assertEquals(JSON.valueToTree(contract), JSON.readTree(chat.nativeTools().get(0).inputSchema()));
            var response = new AssistantResponseDTO();
            chat.apply("""
                    {"type":"call","name":"read","arguments":{"_progress":5}}
                    """, response, null);
            assertNull(response.getToolCall().progress());
            assertEquals(5, ((Number) response.getToolCall().arguments().get("_progress")).intValue());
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

        var response = new AssistantResponseDTO();
        new AiToolProtocol(tools, List.of(lookup, saved)).apply(call.formatted("read"), response, null);
        assertEquals("read", response.getToolCall().name());

        response = new AssistantResponseDTO();
        var afterRead = new AiToolProtocol(tools, List.of(saved, lookup));
        afterRead.apply(call.formatted("read"), response, null);
        assertNull(response.getToolCall());
        assertTrue(response.getToolCorrection().contains("same read"));

        response = new AssistantResponseDTO();
        afterRead.apply(call.formatted("save"), response, null);
        assertNull(response.getToolCall());
        assertTrue(response.getToolCorrection().contains("identical write"));

        response = new AssistantResponseDTO();
        new AiToolProtocol(tools, List.of(saved, uncertain)).apply(call.formatted("save"), response, null);
        assertNull(response.getToolCall());
        assertTrue(response.getToolCorrection().contains("unknown or partial"));
    }

    /** Hiding a schema from the prompt does not hide it from argument validation or allow unassigned calls. */
    @Test
    void validatesDeferredArgumentsAndAllowsOrdinaryAnswers() {
        var protocol = new AiToolProtocol(List.of(save), List.of());
        assertFalse(protocol.instructions().contains("\"title\"") || protocol.instructions().contains("\"$defs\""));
        var answer = new AssistantResponseDTO();
        protocol.apply("Hello!", answer, mock(Prop.class));
        assertEquals("Hello!", answer.getResponse());
        assertNull(answer.getToolCall());
        protocol.apply("{\"type\":\"call\",\"name\":\"save\",\"arguments\":{\"body\":{}}}", answer, mock(Prop.class));
        assertNull(answer.getToolCall());
        assertTrue(answer.getToolCorrection().contains("arguments.body.title is required"));

        answer = new AssistantResponseDTO();
        protocol.apply("{\"type\":\"call\",\"name\":\"save\",\"arguments\":{\"body\":{\"title\":\"Page\"}}}", answer, mock(Prop.class));
        assertEquals("save", answer.getToolCall().name());
        assertTrue(answer.getToolCall().write());
        String call = "{\"type\":\"call\",\"name\":\"%s\",\"arguments\":{\"body\":{\"title\":\"%s\"}}}";
        for (String invalid : List.of(call.formatted("unassigned", "Page"), call.formatted("save", "Page") + " {}",
                call.formatted("save", "€".repeat(AiToolProtocol.MAX_ARGUMENT_BYTES / 3)))) {
            answer = new AssistantResponseDTO();
            protocol.apply(invalid, answer, null);
            assertEquals(AiToolProtocol.INVALID_TOOL_STEP, answer.getErrorCategory());
        }
    }

}
