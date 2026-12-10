package sk.iway.iwcm.components.ai.tools.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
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
