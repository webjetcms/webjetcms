package sk.iway.iwcm.components.ai.tools.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.util.ConcurrentLruCache;

/** Reusable syntax of an assistant or skill instruction, independent of domain and user permissions. */
public final class AiInstructionTemplate {
    private static final Pattern RESERVED = Pattern.compile("[%()\"\\\\{}<>\\p{Cntrl}]");
    private static final Pattern ESCAPE = Pattern.compile("%([0-9a-fA-F]{2})");

    private static final Pattern LINK = Pattern.compile("@(tool|group)\\(([A-Za-z0-9_.$-]+)\\)|@skill\\(([^()\\r\\n]+)\\)");
    private static final int MAX_CACHED_CHARS = 8_192;
    private static final ConcurrentLruCache<String, AiInstructionTemplate> CACHE =
            new ConcurrentLruCache<>(256, AiInstructionTemplate::new);

    private enum Kind { TOOL, GROUP, SKILL }
    private record Link(int start, int end, Kind kind, String name) {}

    private final String source;
    private final List<Link> links;
    private final Map<Kind, Set<String>> names = new EnumMap<>(Kind.class);

    /** Encodes a skill name for insertion into plain instructions or a JSON string. */
    public static String skillToken(String name) {
        String encoded = RESERVED.matcher(name).replaceAll(match ->
                "%" + HexFormat.of().withUpperCase().toHexDigits((byte) match.group().charAt(0)));
        return "@skill(" + encoded + ")";
    }

    private static String decodeSkillName(String name) {
        return ESCAPE.matcher(name).replaceAll(match -> Matcher.quoteReplacement(
                Character.toString(Integer.parseInt(match.group(1), 16))));
    }

    public static AiInstructionTemplate parse(String source) {
        String text = source == null ? "" : source;
        return text.length() <= MAX_CACHED_CHARS ? CACHE.get(text) : new AiInstructionTemplate(text);
    }

    private AiInstructionTemplate(String source) {
        this.source = source;
        var matcher = LINK.matcher(source);
        var matches = new ArrayList<Link>();
        while (matcher.find()) {
            Kind kind = Kind.SKILL;
            String name;
            if (matcher.group(3) != null) {
                name = decodeSkillName(matcher.group(3));
            } else {
                kind = "tool".equals(matcher.group(1)) ? Kind.TOOL : Kind.GROUP;
                name = matcher.group(2);
            }
            names.computeIfAbsent(kind, ignored -> new LinkedHashSet<>()).add(name);
            matches.add(new Link(matcher.start(), matcher.end(), kind, name));
        }
        links = List.copyOf(matches);
        names.replaceAll((kind, values) -> Collections.unmodifiableSet(values));
    }

    public Set<String> skillNames() { return names.getOrDefault(Kind.SKILL, Set.of()); }
    Set<String> toolNames() { return names.getOrDefault(Kind.TOOL, Set.of()); }
    public Set<String> groupNames() { return names.getOrDefault(Kind.GROUP, Set.of()); }
    public boolean hasReferences() { return !links.isEmpty(); }

    static final Set<String> DISCOVERY_TOOLS = Set.of("ai_tools_preview", "ai_skill_preview", "ai_skill_get_by_name",
            AiAssistantRuntime.LOAD_TOOLS, AiAssistantRuntime.LOAD_SKILL);

    /** Older general chats have explicit catalog links inserted by the assistant editor. */
    boolean discoversCatalog(String action) {
        return "live_chat".equals(action) && skillNames().isEmpty() && groupNames().isEmpty()
                && (toolNames().isEmpty() || toolNames().contains("ai_tools_preview"))
                && DISCOVERY_TOOLS.containsAll(toolNames());
    }

    /** Adds discovery tools to chat requests without changing the stored template or its cached links. */
    public Set<String> interactiveToolNames(String action) {
        if (!"live_chat".equals(action)) return toolNames();
        var tools = new LinkedHashSet<>(toolNames());
        if (tools.isEmpty() && groupNames().isEmpty()) tools.add("ai_tools_preview");
        if (skillNames().isEmpty() && !groupNames().contains("ai")) {
            tools.add("ai_skill_preview");
            tools.add("ai_skill_get_by_name");
        }
        return tools;
    }

    /** Expands each reference at its original position. A missing resolver or replacement leaves the original link intact. */
    String render(Function<String, String> tool, Function<String, String> group, Function<String, String> skill) {
        if (links.isEmpty()) return source;
        var result = new StringBuilder(source.length());
        int cursor = 0;
        for (Link link : links) {
            result.append(source, cursor, link.start());
            var resolver = switch (link.kind()) {
                case TOOL -> tool;
                case GROUP -> group;
                case SKILL -> skill;
            };
            String replacement = resolver == null ? null : resolver.apply(link.name());
            if (replacement == null) result.append(source, link.start(), link.end());
            else result.append(replacement);
            cursor = link.end();
        }
        return result.append(source, cursor, source.length()).toString();
    }
}
