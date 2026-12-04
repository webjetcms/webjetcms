package sk.iway.iwcm.utils;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import sk.iway.iwcm.Tools;

/**
 * Matches client IP addresses against the allowlists used by public REST services and monitoring pages.
 * A complete IPv4 or IPv6 rule requires an exact text match, including IPv6 spelling and any zone ID.
 * A partial address matches any address that starts with the same text.
 */
public final class IpAddressMatcher {
    private static final Pattern IPV4_ADDRESS_FORMAT = Pattern.compile("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}");

    private IpAddressMatcher() {}

    /**
     * Returns whether any entry in a comma-separated allowlist matches the client address.
     * Surrounding whitespace is trimmed and empty entries are skipped.
     *
     * <pre>{@code
     * String rules = "192.0.2.5, 192.168., 2001:db8::5";
     * matches("192.0.2.5", rules);       // true: exact IPv4 address
     * matches("192.0.2.50", rules);      // false: a complete address only matches itself
     * matches("192.168.10.8", rules);    // true: matches the 192.168. prefix
     * matches("2001:db8::5", rules);     // true: exact IPv6 address
     * matches("192.168.10.8", "192.168.1"); // true: the prefix ends mid-octet
     * }</pre>
     *
     * <p>Use a trailing dot when an IPv4 prefix should end at an octet boundary.
     * The REST controller handles its standalone {@code *} setting before calling this method.
     *
     * @param remoteIp client IP address as seen by WebJET
     * @param allowedIps comma-separated complete addresses or text prefixes
     * @return {@code true} if any rule matches, or {@code false} if either argument is blank
     *         or {@code null}, or no rule matches
     */
    public static boolean matches(String remoteIp, String allowedIps) {
        if (Tools.isEmpty(remoteIp)) return false;
        String address = remoteIp.trim();
        for (String rule : Tools.getTokens(allowedIps, ",")) {
            if (rule.isEmpty()) continue;
            if (address.equals(rule)) return true;
            if (address.startsWith(rule) && !isCompleteIpAddress(rule)) return true;
        }
        return false;
    }

    /**
     * Determines whether a rule requires exact matching. IPv4 candidates must have four decimal
     * components. Rules containing a colon are checked as IPv6 candidates.
     *
     * @param rule trimmed, non-empty allowlist entry
     * @return {@code true} if the rule contains a complete IP literal
     */
    private static boolean isCompleteIpAddress(String rule) {
        if (!rule.contains(":") && !IPV4_ADDRESS_FORMAT.matcher(rule).matches()) return false;

        // Check the numeric host without DNS. The exact string comparison includes any IPv6 zone.
        String host = StringUtils.substringBefore(rule, '%');
        try {
            return new URI(null, host, null, null).getHost() != null;
        } catch (URISyntaxException ex) {
            return false;
        }
    }
}
