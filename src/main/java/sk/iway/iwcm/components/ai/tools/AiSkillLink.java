package sk.iway.iwcm.components.ai.tools;

import java.util.Collection;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** A named skill reference usable in plain text and inside a browser provider's JSON string. */
public final class AiSkillLink {
    private static final Pattern RESERVED = Pattern.compile("[%()\"\\\\{}<>\\p{Cntrl}]");
    private static final Pattern ESCAPE = Pattern.compile("%([0-9a-fA-F]{2})");

    private AiSkillLink() {}

    public static String token(String name) {
        return "@skill(" + encode(name) + ")";
    }

    /** Returns the case-insensitive identity without changing the stored or displayed name. */
    public static String nameKey(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /** Deduplicates references before their domain-scoped repository lookup. */
    public static Set<String> nameKeys(Collection<String> names) {
        return names.stream().map(AiSkillLink::nameKey).collect(Collectors.toSet());
    }

    /** Excludes ambiguous database rows instead of assigning an arbitrary skill's instructions or tools. */
    public static Set<String> unambiguousNameKeys(Collection<String> names) {
        return names.stream().collect(Collectors.groupingBy(AiSkillLink::nameKey, Collectors.counting()))
                .entrySet().stream().filter(entry -> entry.getValue() == 1L)
                .map(java.util.Map.Entry::getKey).collect(Collectors.toSet());
    }

    private static String encode(String name) {
        return RESERVED.matcher(name).replaceAll(match -> "%" + HexFormat.of().withUpperCase().toHexDigits((byte) match.group().charAt(0)));
    }

    static String decode(String name) {
        return ESCAPE.matcher(name).replaceAll(match -> Matcher.quoteReplacement(
                Character.toString(Integer.parseInt(match.group(1), 16))));
    }
}
