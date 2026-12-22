package sk.iway.iwcm.components.ai.tools;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.skills.AiSkillRepository;
import sk.iway.iwcm.components.ai.tools.AiToolAuthorization.Access;
import sk.iway.iwcm.components.ai.tools.catalog.AiToolGroup;
import sk.iway.iwcm.components.ai.tools.registry.AiToolRegistry;
import sk.iway.iwcm.components.ai.tools.runtime.AiAssistantRuntime;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolDefinition;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import sk.iway.iwcm.i18n.Prop;
import tools.jackson.databind.json.JsonMapper;

/** Provides tool catalogs and assistant runtime metadata in an authenticated CMS request. */
@Service
@RequiredArgsConstructor
public class AiToolService {

    static final String TARGET = AiToolService.class.getName() + ".target";
    static final String WRITE = AiToolService.class.getName() + ".write";
    // The browser accepts up to 1 MiB per catalog response in ai-tool-transport.js.
    private static final int MAX_CATALOG_BYTES = 1024 * 1024;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final AiToolRegistry registry;
    private final AiToolAuthorization authorization;

    /** Returns whether the request is being dispatched as a named tool call. */
    public static boolean isToolRequest(HttpServletRequest request) {
        return request != null && request.getAttribute(TARGET) != null;
    }

    /** True while the named tool dispatcher is invoking a handler of this controller. */
    public static boolean isToolRequest(HttpServletRequest request, Class<?> controller) {
        return request != null && request.getAttribute(TARGET) instanceof AiToolRegistry.Entry entry
                && controller.isAssignableFrom(entry.controllerType());
    }

    /** True also while the DataTable editor delegates a row to add or edit. */
    public static boolean isEditorToolRequest(HttpServletRequest request) {
        return request != null && request.getAttribute(TARGET) instanceof AiToolRegistry.Entry entry
                && "handleEditor".equals(entry.handler().getMethod().getName());
    }

    /** Returns the original direct write or DataTable row before binding supplies defaults. Actions have no row. */
    public static Map<?, ?> submittedRow(HttpServletRequest request, long rowId) {
        if (!(request.getAttribute(WRITE) instanceof AiToolProtocol.Call call)
                || !(call.arguments().get("body") instanceof Map<?, ?> body)) return Map.of();
        if (body.containsKey("action") && body.get("data") instanceof Map<?, ?> rows) {
            return rows.get(Long.toString(rowId)) instanceof Map<?, ?> row ? row : Map.of();
        }
        return body;
    }

    /** Checks a dot-separated path in the original direct write or DataTable row before binding supplies defaults. */
    public static boolean hasSubmittedField(HttpServletRequest request, long rowId, String path) {
        Object value = submittedRow(request, rowId);
        for (String part : path.split("\\.")) {
            if (!(value instanceof Map<?, ?> fields)) return false;
            value = fields.get(part);
        }
        return value != null;
    }

    public List<AiToolDefinition> list(HttpServletRequest request) {
        return list(request, null);
    }

    public List<AiToolDefinition.Preview> preview(HttpServletRequest request) {
        return authorization.visibleEntries(request)
                .map(entry -> entry.definition().preview()).toList();
    }

    public List<AiToolDefinition> details(List<String> names, HttpServletRequest request) {
        return names.stream().distinct().flatMap(name -> findVisible(name, request, null).stream()).toList();
    }

    public AiAssistantRuntime resolve(AssistantDefinitionEntity assistant, int domainId, HttpServletRequest request) {
        return authorization.resolve(assistant, domainId, request);
    }

    /** Backend calls include linked instructions eagerly because they cannot run the browser tool loop. */
    public AiAssistantRuntime resolveForBackend(AssistantDefinitionEntity assistant, int domainId, HttpServletRequest request) {
        return authorization.resolveForBackend(assistant, domainId, request);
    }

    /** Loads a skill available to the active assistant in the current user's domain. */
    public AiAssistantRuntime.Skill loadSkill(String name, HttpServletRequest request) {
        var skill = authorization.assignedSkill(name, request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (skill.directTools().isEmpty() || JSON.writeValueAsBytes(skill).length <= MAX_CATALOG_BYTES) return skill;
        // Large schemas remain available individually through ai_tools_details.
        return new AiAssistantRuntime.Skill(skill.name(), skill.version(), skill.instructions());
    }

    public record BrowserTool(String name, boolean write) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RuntimeMetadata(String provider, String action, boolean toolsEnabled, boolean toolsWrite,
            String instructions, String skillInstructions, List<BrowserTool> tools) {}

    public record ToolReference(String name, String description, String httpMethod) {}
    public record GroupReference(String name, String description, int toolCount) {}
    public record ChatReferences(List<AiSkillRepository.SkillPreview> skills, List<GroupReference> groups, List<ToolReference> tools) {}

    /** Returns localized picker labels without exposing instructions or endpoint schemas. */
    public ChatReferences chatReferences(long assistantId, HttpServletRequest request, Prop language) {
        var runtime = requireRuntime(assistantId, request);
        var entries = runtime.tools().stream().map(tool -> registry.lookup(tool.name())).toList();
        var groups = entries.stream().collect(Collectors.groupingBy(AiToolRegistry.Entry::assignmentGroup))
                .entrySet().stream()
                .map(group -> new GroupReference(group.getKey(), groupLabel(group.getValue().get(0), language), group.getValue().size()))
                .sorted(Comparator.comparing(GroupReference::description, String.CASE_INSENSITIVE_ORDER).thenComparing(GroupReference::name))
                .toList();
        var tools = entries.stream()
                .map(entry -> entry.definition(language))
                .map(tool -> new ToolReference(tool.name(), tool.description(), tool.httpMethod()))
                .toList();
        return new ChatReferences(authorization.skillReferences(runtime), groups, tools);
    }

    /** Only registered names from the authorized runtime may enter provider instructions. */
    public Map<String, List<String>> referencedGroups(AiAssistantRuntime runtime, String prompt) {
        if (prompt == null || !prompt.contains("@group(")) return Map.of();
        var groups = runtime.tools().stream().map(tool -> registry.lookup(tool.name()))
                .collect(Collectors.groupingBy(AiToolRegistry.Entry::assignmentGroup,
                        Collectors.mapping(entry -> entry.definition().name(), Collectors.toList())));
        groups.keySet().removeIf(name -> !prompt.contains("@group(" + name + ")"));
        return groups;
    }

    private AiAssistantRuntime requireRuntime(long assistantId, HttpServletRequest request) {
        return authorization.assistant(assistantId, request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public RuntimeMetadata runtimeMetadata(long assistantId, HttpServletRequest request) {
        var runtime = requireRuntime(assistantId, request);
        var assistant = runtime.assistant();
        // Browser assistants do not resolve references, but their runtime response includes the original instructions.
        if ("browser".equals(assistant.getProvider())) {
            return new RuntimeMetadata(assistant.getProvider(), assistant.getAction(), false, false,
                    assistant.getInstructions(), "", List.of());
        }
        return new RuntimeMetadata(assistant.getProvider(), assistant.getAction(), !runtime.tools().isEmpty(),
                runtime.hasWriteTool(), null, null, null);
    }

    /** An editor can offer a preset on an empty field when its skills or visible tools supply context. */
    public boolean hasInstructionContext(AssistantDefinitionEntity assistant, HttpServletRequest request) {
        return authorization.hasInstructionContext(assistant, CloudToolsForCore.getDomainId(), request);
    }

    public boolean isWriteTool(String name) {
        var entry = registry.lookup(name);
        return entry != null && entry.definition().writes();
    }

    public boolean isRowReorderTool(String name) {
        var entry = registry.lookup(name);
        return entry != null && entry.definition().rowReorder();
    }

    /** Rebuilds history navigation from the registered destination and saved endpoint result. */
    public List<AiCreatedEntity> createdEntities(AiToolProtocol.Result observation) {
        if (observation.uncertain() || observation.status() < 200 || observation.status() >= 300) return List.of();
        return AiCreatedEntity.resolve(registry.lookup(observation.name()), observation.arguments(), observation::result);
    }

    public List<AiToolDefinition> list(HttpServletRequest request, Prop language) {
        return authorization.visibleEntries(request).map(entry -> entry.definition(language)).toList();
    }

    /** Tool and group metadata for the instruction link picker. */
    public record AssignmentTool(String name, String description, String group, String groupLabel, String httpMethod, String path) {}

    public List<AssignmentTool> assignmentTools(HttpServletRequest request, Prop language) {
        return authorization.visibleEntries(request).map(entry -> {
            var tool = entry.definition(language);
            return new AssignmentTool(tool.name(), tool.description(), entry.assignmentGroup(),
                    groupLabel(entry, language), tool.httpMethod(), tool.path());
        }).toList();
    }

    private static String groupLabel(AiToolRegistry.Entry entry, Prop language) {
        Class<?> type = entry.controllerType();
        String group = entry.assignmentGroup();
        String resource = group.equals(type.getName()) ? AiToolRegistry.resource(type) : group;
        return AiToolRegistry.translated(language, "components.ai_assistants.tools.group." + resource, resource.replace('_', ' '));
    }

    public List<AiToolGroup> listGroups(HttpServletRequest request, Prop language) {
        var groups = authorization.visibleEntries(request).collect(Collectors.groupingBy(AiToolRegistry.Entry::controllerType));
        return groups.entrySet().stream().map(group -> new AiToolGroup(group.getKey(), group.getValue(), language)).toList();
    }

    public Optional<AiToolDefinition> findVisible(String name, HttpServletRequest request, Prop language) {
        return Optional.ofNullable(registry.lookup(name))
            .filter(entry -> authorization.mayList(entry, request, Access.ASSIGNED))
            .map(entry -> entry.definition(language));
    }
}
