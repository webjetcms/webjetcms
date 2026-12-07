package sk.iway.iwcm.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.beans.XMLDecoder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

/**
 * The default crontab row of {@link ConfPreparedPublisher} was inserted with the year 2013,
 * so the task never ran and scheduled configuration changes were never applied.
 * Verifies the database update that repairs existing installations and the corrected seed data.
 */
class ConfPreparedPublisherCronTest {

    private static final String TASK = "sk.iway.iwcm.system.ConfPreparedPublisher";
    private static final String FIX_SQL = "UPDATE crontab SET year='*' WHERE task='" + TASK + "' AND year='2013'";

    /** Every database type gets the update, limited to the unchanged default row. */
    @Test
    void autoupdateRunsThePublisherEveryYear() throws IOException {
        List<UpdateDBBean> updates = readUpdates(Path.of("src/main/webapp/WEB-INF/sql/autoupdate-webjet9.xml"));
        List<UpdateDBBean> fixes = updates.stream()
            .filter(u -> u.getMysql() != null && u.getMysql().contains(TASK) && u.getMysql().contains("SET year=")).toList();
        assertEquals(1, fixes.size(), "one update of the publisher year");

        UpdateDBBean fix = fixes.get(0);
        Map<String, Function<UpdateDBBean, String>> dialects = Map.of(
            "mysql", UpdateDBBean::getMysql,
            "mssql", UpdateDBBean::getMssql,
            "oracle", UpdateDBBean::getOracle,
            "pgsql", UpdateDBBean::getPgsql);
        dialects.forEach((name, sql) -> assertEquals(FIX_SQL, sql.apply(fix), name));
    }

    /** The update must run after the row is created by the older autoupdate file. */
    @Test
    void defaultRowIsCreatedWithTheOldYear() throws IOException {
        List<UpdateDBBean> updates = readUpdates(Path.of("src/main/webapp/WEB-INF/sql/autoupdate.xml"));
        assertTrue(updates.stream().anyMatch(u -> u.getMysql() != null && u.getMysql().contains(TASK) && u.getMysql().contains("'2013'")),
            "autoupdate.xml inserts the row with 2013, autoupdate-webjet9.xml repairs it");
    }

    /** New installations from the PostgreSQL seed get a row that runs. */
    @Test
    void pgsqlSeedRunsThePublisherEveryYear() throws IOException {
        List<String> rows = Files.readAllLines(Path.of("src/main/webapp/WEB-INF/sql/blank_web_pgsql.sql"), StandardCharsets.UTF_8)
            .stream().filter(line -> line.contains("'" + TASK + "'")).toList();
        assertEquals(1, rows.size());
        assertFalse(rows.get(0).contains("'2013'"));
        assertTrue(rows.get(0).contains("'*', '*', '*', '*', '" + TASK + "'"), rows.get(0));
    }

    private static List<UpdateDBBean> readUpdates(Path file) throws IOException {
        try (InputStream is = Files.newInputStream(file); XMLDecoder decoder = new XMLDecoder(is)) {
            Object read = decoder.readObject();
            assertTrue(read instanceof List, file + " contains a list");
            return ((List<?>) read).stream().filter(UpdateDBBean.class::isInstance).map(UpdateDBBean.class::cast).toList();
        }
    }
}
