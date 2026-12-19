package sk.iway.iwcm.components.ai.tools.registry;

import java.lang.reflect.Modifier;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.webjetcms.ai.AiToolArgumentValidator;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.components.ai.tools.AiTool;
import sk.iway.iwcm.components.ai.tools.AiToolDescription;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolDefinition;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;

/** Indexes opted-in MVC mappings. User authorization is evaluated by the catalog. */
@Component
public class AiToolRegistry {
    public record Entry(HandlerMethod handler, RequestMappingInfo mapping, RequestMethod method, String path,
            AiToolDefinition definition, AiToolInputs inputs) {
        public Class<?> controllerType() {
            return ClassUtils.getUserClass(handler.getBeanType());
        }

        public String assignmentGroup() {
            Class<?> type = controllerType();
            String component = StringUtils.substringBefore(
                    StringUtils.substringAfter(type.getPackageName(), ".components."), '.');
            return component.isEmpty() ? type.getName() : component;
        }

        public AiToolDefinition definition(Prop language) {
            if (language == null) return definition;
            return new AiToolDefinition(definition.name(), operationDescription(handler, language, inputs), definition.inputSchema(),
                    path, method.name(), definition.conditions(), definition.responseType(), definition.outputSchema(), definition.readOnlyPost());
        }
    }

    private record Operation(String baseName, HandlerMethod handler, RequestMappingInfo mapping,
            String path, RequestMethod verb) {
        String name(boolean duplicate) {
            if (!duplicate && baseName.length() <= 64) return baseName;
            String suffix = "_" + verb.name().toLowerCase(Locale.ROOT) + "_"
                    + DigestUtils.sha256Hex(identity()).substring(0, 12);
            return baseName.substring(0, Math.min(baseName.length(), 64 - suffix.length())) + suffix;
        }

        Entry entry(String name) {
            var inputs = new AiToolInputs(handler, mapping, path);
            AiToolOutput output;
            try {
                output = AiToolOutput.from(handler, mapping, verb);
            } catch (IllegalArgumentException | IllegalStateException unsupportedModel) {
                Logger.warn(AiToolRegistry.class, "Cannot describe the response for AI tool {}", name, unsupportedModel);
                output = new AiToolOutput("dynamic", null);
            }
            var description = handler.getMethodAnnotation(AiToolDescription.class);
            boolean readOnlyPost = verb == RequestMethod.POST && description != null && description.readOnly();
            var definition = new AiToolDefinition(name, operationDescription(handler, null, inputs), inputs.schema(), path,
                    verb.name(), conditions(mapping, true), output.responseType(), output.schema(), readOnlyPost);
            return new Entry(handler, mapping, verb, path, definition, inputs);
        }

        private String identity() {
            return handler.getBeanType().getName() + "|" + handler.getMethod().toGenericString() + "|" + path + "|" + verb
                    + "|" + conditions(mapping, false);
        }
    }

    private record Index(List<Entry> entries, Map<String, Entry> byName, Map<String, List<Entry>> byGroup, Map<String, Entry> previous) {}

    private final RequestMappingHandlerMapping handlerMapping;
    private Index index;

    public AiToolRegistry(@Lazy RequestMappingHandlerMapping handlerMapping) {
        this.handlerMapping = handlerMapping;
    }

    public List<Entry> entries() {
        return index().entries();
    }

    public Entry lookup(String name) {
        return index().byName().get(name);
    }

    /** A pending call issued before a schema change can still dispatch to its original secured handler. */
    public Entry validateCall(Entry current, Map<String, Object> arguments) {
        try {
            AiToolArgumentValidator.validate(current.definition().inputSchema(), arguments);
            return current;
        } catch (AiToolArgumentValidator.InvalidArguments invalid) {
            Entry previous = index().previous().get(current.definition().name());
            if (previous != null && AiToolArgumentValidator.matches(previous.definition().inputSchema(), arguments)) return previous;
            throw invalid;
        }
    }

    /** Checks explicit references against the full catalog before user permissions are applied. */
    public boolean hasAllReferences(Set<String> names, Set<String> groups) {
        var catalog = index();
        return catalog.byName().keySet().containsAll(names) && catalog.byGroup().keySet().containsAll(groups);
    }

    /** Named links follow instruction order. Including a group orders the combined tools by catalog name. */
    public List<Entry> assignedEntries(Set<String> names, Set<String> groups) {
        if (names.isEmpty() && groups.isEmpty()) return List.of();
        var catalog = index();
        var named = names.stream().map(catalog.byName()::get).filter(Objects::nonNull).toList();
        if (groups.isEmpty()) return named;
        if (named.isEmpty() && groups.size() == 1) return catalog.byGroup().getOrDefault(groups.iterator().next(), List.of());

        var assigned = new TreeMap<String, Entry>();
        for (var entry : named) assigned.put(entry.definition().name(), entry);
        for (String group : groups) {
            for (var entry : catalog.byGroup().getOrDefault(group, List.of())) {
                assigned.put(entry.definition().name(), entry);
            }
        }
        return List.copyOf(assigned.values());
    }

    // Handler mappings are complete when the first request arrives, including customer controllers.
    private synchronized Index index() {
        if (index != null) return index;
        List<Operation> operations = new ArrayList<>();
        handlerMapping.getHandlerMethods().forEach((mapping, handler) -> collect(operations, mapping, handler));
        Map<String, Integer> counts = new HashMap<>();
        for (Operation op : operations) counts.merge(op.baseName(), 1, Integer::sum);

        Map<String, Entry> result = new TreeMap<>();
        Map<String, Entry> replacements = new HashMap<>();
        for (Operation op : operations) {
            var description = op.handler().getMethodAnnotation(AiToolDescription.class);
            boolean replaces = description != null && !description.replaces().isEmpty();
            String name = replaces
                    ? resource(ClassUtils.getUserClass(op.handler().getBeanType())) + "_" + identifier(description.replaces())
                    : op.name(counts.get(op.baseName()) > 1);
            if ((replaces ? replacements : result).put(name, op.entry(name)) != null) {
                throw new IllegalStateException("Duplicate AI tool name: " + name);
            }
        }
        Map<String, Entry> previous = new HashMap<>();
        replacements.forEach((name, replacement) -> {
            Entry original = result.put(name, replacement);
            if (original == null || original.controllerType() != replacement.controllerType() || original.method() != replacement.method()) {
                throw new IllegalStateException("No matching AI tool to replace: " + name);
            }
            previous.put(name, original);
        });
        var entries = List.copyOf(result.values());
        var byGroup = entries.stream().collect(Collectors.groupingBy(Entry::assignmentGroup, Collectors.toUnmodifiableList()));
        index = new Index(entries, Map.copyOf(result), Map.copyOf(byGroup), Map.copyOf(previous));
        return index;
    }

    private static void collect(List<Operation> operations, RequestMappingInfo mapping, HandlerMethod handler) {
        Class<?> type = ClassUtils.getUserClass(handler.getBeanType());
        AiTool annotation = type.getDeclaredAnnotation(AiTool.class);
        if (annotation == null || Modifier.isAbstract(type.getModifiers())) return;
        String methodName = handler.getMethod().getName();
        var included = Arrays.asList(annotation.include());
        if (included.isEmpty() && !DatatableRestControllerV2.class.isAssignableFrom(type)) return;
        if (!included.isEmpty() && !included.contains(methodName)) return;
        if (Arrays.asList(annotation.exclude()).contains(methodName)) return;
        String baseName = resource(type) + "_" + identifier(methodName);
        Set<RequestMethod> methods = mapping.getMethodsCondition().getMethods();
        if (methods.isEmpty()) {
            boolean hasBody = Arrays.stream(handler.getMethodParameters()).anyMatch(p -> p.hasParameterAnnotation(RequestBody.class));
            methods = Set.of(!annotation.readOnly() && hasBody ? RequestMethod.POST : RequestMethod.GET);
        }
        for (RequestMethod verb : methods) {
            if (annotation.readOnly() && verb != RequestMethod.GET) continue;
            for (String path : mapping.getPatternValues()) {
                operations.add(new Operation(baseName, handler, mapping, path, verb));
            }
        }
    }

    private static Map<String, List<String>> conditions(RequestMappingInfo mapping, boolean publicDescriptor) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        add(result, "params", mapping.getParamsCondition().getExpressions());
        if (!mapping.getHeadersCondition().isEmpty()) {
            result.put("headers", mapping.getHeadersCondition().getExpressions().stream()
                    .map(header -> publicDescriptor && !AiToolInputs.safeMappingHeader(header.getName())
                            ? header.getName() + " (from authenticated request)" : header.toString()).sorted().toList());
        }
        add(result, "consumes", mapping.getConsumesCondition().getExpressions());
        add(result, "produces", mapping.getProducesCondition().getExpressions());
        if (!mapping.getVersionCondition().isEmpty()) result.put("version", List.of(mapping.getVersionCondition().toString()));
        if (mapping.getCustomCondition() != null) result.put("custom", List.of(mapping.getCustomCondition().toString()));
        return Collections.unmodifiableMap(result);
    }

    private static void add(Map<String, List<String>> result, String key, Collection<?> values) {
        if (!values.isEmpty()) result.put(key, values.stream().map(Object::toString).sorted().toList());
    }

    public static String resource(Class<?> type) {
        return identifier(type.getSimpleName().replaceFirst("(?:RestController|Controller)$", ""));
    }

    public static String controllerDescription(Class<?> controllerType, Prop language) {
        String description = controllerType.getDeclaredAnnotation(AiTool.class).description().strip();
        return description.isEmpty() ? "" : translated(language, description, description);
    }

    private static String operationDescription(HandlerMethod handler, Prop language, AiToolInputs inputs) {
        String description = resolvedOperationDescription(handler, language);
        if (inputs.clientSidePaging()) {
            description += " " + translated(language, "components.ai.tools.client_side_paging.description",
                    "Uses frontend paging and returns the complete matching list. Do not send page or size.");
        }
        return description;
    }

    private static String resolvedOperationDescription(HandlerMethod handler, Prop language) {
        AiToolDescription annotation = handler.getMethodAnnotation(AiToolDescription.class);
        if (annotation != null && !annotation.value().isBlank()) {
            String description = annotation.value().strip();
            return translated(language, description, description);
        }

        String resource = resource(ClassUtils.getUserClass(handler.getBeanType()));
        String method = identifier(handler.getMethod().getName());
        String text = translated(language, "components.ai.tools." + resource + "_" + method + ".description", null);
        if (text != null) return text;
        String template = translated(language, "components.ai.tools.operation." + method, null);
        if (template != null) {
            String title = translated(language, "components." + resource + ".title", resource.replace('_', ' '));
            return template.replace("{1}", title);
        }
        String words = words(handler.getMethod().getName());
        return Character.toUpperCase(words.charAt(0)) + words.substring(1) + ".";
    }

    public static String translated(Prop language, String key, String fallback) {
        if (language != null) {
            String text = language.getTextProp(key);
            if (text != null) return text;
        }
        return translated(key, fallback);
    }

    static String identifier(String name) {
        String token = Normalizer.normalize(name, Normalizer.Form.NFKD).replaceAll("\\p{M}+", "")
                .replaceAll("([A-Z]+)([A-Z][a-z])", "$1_$2").replaceAll("([a-z0-9])([A-Z])", "$1_$2")
                .replaceAll("[^a-zA-Z0-9]+", "_").replaceAll("^_+|_+$", "").toLowerCase(Locale.ROOT);
        return token.isEmpty() ? "operation_" + DigestUtils.sha256Hex(name).substring(0, 12) : token;
    }

    static String words(String name) {
        return identifier(name).replace('_', ' ').replaceAll("\\bid\\b", "ID");
    }

    static String translated(String key, String fallback) {
        if (key.isBlank() || Constants.getServletContext() == null) return fallback;
        // Read the English bundle without the session language, domain prefixes or missing-key fallback.
        return Prop.getInstance("en").getProperties().getProperty(key, fallback);
    }
}
