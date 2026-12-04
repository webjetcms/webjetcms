package sk.iway.iwcm.utils;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import sk.iway.iwcm.Tools;

/** Matches complete IP addresses and legacy text prefixes in WebJET configuration. */
public final class IpAddressMatcher {
    private static final Pattern IPV4_ADDRESS_FORMAT = Pattern.compile("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}");

    private IpAddressMatcher() {}

    /** Checks a client address against a comma-separated list of addresses and prefixes. */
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
