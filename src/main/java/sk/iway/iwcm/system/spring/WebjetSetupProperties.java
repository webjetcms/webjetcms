package sk.iway.iwcm.system.spring;

import java.nio.charset.StandardCharsets;

import org.springframework.core.env.Environment;

public final class WebjetSetupProperties {

    static final String ENABLED_PROPERTY = "webjet.setup.enabled";
    static final String TOKEN_PROPERTY = "webjet.setup.token";
    static final int MINIMUM_TOKEN_LENGTH = 16;
    static final int MAXIMUM_TOKEN_BYTES = 72;

    private WebjetSetupProperties() {
    }

    public static boolean isEnabled(Environment environment) {
        return environment.getProperty(ENABLED_PROPERTY, Boolean.class, false);
    }

    public static String requireToken(Environment environment) {
        String token = environment.getProperty(TOKEN_PROPERTY);
        if (token == null || token.isBlank() || token.length() < MINIMUM_TOKEN_LENGTH) {
            throw new IllegalStateException("WebJET setup mode requires webjet.setup.token with at least "
                + MINIMUM_TOKEN_LENGTH + " characters");
        }
        // BCrypt measures the password limit in bytes.
        if (token.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_TOKEN_BYTES) {
            throw new IllegalStateException(TOKEN_PROPERTY + " must not exceed " + MAXIMUM_TOKEN_BYTES + " bytes in UTF-8");
        }
        return token;
    }
}
