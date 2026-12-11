package sk.iway.iwcm.components.ai.tools.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Checks the reference grammar and the rendering of the same instructions for different callers. */
class AiInstructionTemplateTest {

    /** Only general chats and their legacy tool-preview defaults open the permitted catalog. */
    @Test
    void keepsExplicitAssignmentsScoped() {
        assertTrue(AiInstructionTemplate.parse(null).discoversCatalog("live_chat"));
        assertTrue(AiInstructionTemplate.parse("@tool(ai_tools_preview) @tool(ai_skill_preview)").discoversCatalog("live_chat"));
        for (String links : List.of("@skill(Pages)", "@group(ai)", "@tool(webpages_add)", "@tool(unknown)")) {
            assertFalse(AiInstructionTemplate.parse("@tool(ai_tools_preview) " + links).discoversCatalog("live_chat"));
        }
        assertFalse(AiInstructionTemplate.parse("@tool(ai_skill_preview)").discoversCatalog("live_chat"));
        assertFalse(AiInstructionTemplate.parse("").discoversCatalog("generate_text"));
    }

    /** Chat defaults depend independently on the original links and leave cached templates unchanged. */
    @Test
    void fillsOnlyMissingCatalogs() {
        var skill = AiInstructionTemplate.parse("@skill(Quiz)");
        assertEquals(Set.of("ai_tools_preview"), skill.interactiveToolNames("live_chat"));
        assertEquals(Set.of(), skill.interactiveToolNames("generate_text"));
        for (String input : List.of("@group(configuration)", "@tool(ai_skill_preview)", "@tool(ai_skill_get_by_name)")) {
            assertEquals(Set.of("ai_skill_preview", "ai_skill_get_by_name"),
                    AiInstructionTemplate.parse(input).interactiveToolNames("live_chat"));
        }
        for (String input : List.of("@group(ai)", "@tool(read) @skill(Quiz)", "@group(config) @skill(Quiz)")) {
            var template = AiInstructionTemplate.parse(input);
            assertEquals(template.toolNames(), template.interactiveToolNames("live_chat"));
        }
    }

    @Test
    void rendersRepeatedReferencesInPlaceAndLeavesSkillLinksLiteralInSkillBodies() {
        var template = AiInstructionTemplate.parse("@skill(Výber kvízu) @tool(x.$-1) @group(g) @tool(x.$-1) @skill(Výber kvízu)");

        assertEquals(List.of("Výber kvízu"), List.copyOf(template.skillNames()));
        assertEquals(List.of("x.$-1"), List.copyOf(template.toolNames()));
        assertEquals(List.of("g"), List.copyOf(template.groupNames()));
        assertEquals("#Výber kvízu x.$-1 [$1] x.$-1 #Výber kvízu",
                template.render(name -> name, group -> "[$1]", name -> "#" + name));
        assertEquals("@skill(Výber kvízu) hidden [] hidden @skill(Výber kvízu)",
                template.render(name -> "hidden", group -> "[]", null));
    }

    @Test
    void preservesMalformedLinksAndResolvesNumericSkillNamesLiterally() {
        String malformed = "mail@example.com @tool() @group(two words) @skill()";
        assertFalse(AiInstructionTemplate.parse(malformed).hasReferences());
        var template = AiInstructionTemplate.parse(malformed + " @skill(0042) @skill(42)");
        assertEquals(List.of("0042", "42"), List.copyOf(template.skillNames()));
    }

    @Test
    void readsSkillNamesWithSpecialCharactersInsideBrowserJson() throws Exception {
        String name = "Kvíz (SK) \"50%\" \\ $1";
        String token = AiInstructionTemplate.skillToken(name);
        String json = "{\"context\":\"" + token + " / @skill(Other) @group(quiz) @tool(read) " + token + "\"}";
        new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
        assertEquals(List.of(name, "Other"), List.copyOf(AiInstructionTemplate.parse(json).skillNames()));
    }
}
