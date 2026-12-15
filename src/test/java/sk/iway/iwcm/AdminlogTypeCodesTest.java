package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/**
 * Audit types are stored and filtered by their numeric code, so two {@code TYPE_*} constants
 * with the same code make their records indistinguishable. {@code TYPE_FORUM_DELETE} and
 * {@code TYPE_FORUM_CLOSE} both used 860.
 */
class AdminlogTypeCodesTest {

    /** Every public audit type has its own code. */
    @Test
    void typeCodesAreUnique() throws IllegalAccessException {
        Map<Integer, String> names = new HashMap<>();
        List<String> duplicates = new ArrayList<>();
        for (Field field : Adminlog.class.getFields()) {
            int modifiers = field.getModifiers();
            if (!field.getName().startsWith("TYPE_") || field.getType() != int.class || !Modifier.isStatic(modifiers) || !Modifier.isFinal(modifiers)) continue;
            String previous = names.put(field.getInt(null), field.getName());
            if (previous != null) duplicates.add(previous + " = " + field.getName() + " = " + field.getInt(null));
        }
        assertTrue(names.size() > 100, "audit types found by reflection");
        assertTrue(duplicates.isEmpty(), "duplicate audit codes: " + duplicates);
    }

    /** Deleting and closing a forum post are separate types with their own labels. */
    @Test
    void forumDeleteHasItsOwnCodeAndLabel() throws IOException {
        assertNotEquals(Adminlog.TYPE_FORUM_CLOSE, Adminlog.TYPE_FORUM_DELETE);
        for (String lng : new String[] {"", "_cz", "_de", "_en", "_hu"}) {
            Properties texts = load("src/main/webapp/WEB-INF/classes/text" + lng + ".properties");
            assertEquals("FORUM_DELETE", texts.getProperty("components.adminlog." + Adminlog.TYPE_FORUM_DELETE), "text" + lng);
            assertEquals("FORUM_CLOSE", texts.getProperty("components.adminlog." + Adminlog.TYPE_FORUM_CLOSE), "text" + lng);
        }
    }

    private static Properties load(String file) throws IOException {
        Properties properties = new Properties();
        try (InputStream is = Files.newInputStream(Path.of(file))) {
            properties.load(new InputStreamReader(is, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
