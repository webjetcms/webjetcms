package sk.iway.iwcm.components.ai.stat.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Timestamp;
import java.util.List;

import org.junit.jupiter.api.Test;

import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.stat.jpa.AiStatEntity;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

class AiStatServiceTest extends BaseWebjetTest {

    @Test
    void topTenUsesTheSameRankedUserTotalsAsTheFullTable() throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("ai_stats"), AiStatEntity.class)) {
            var jdbc = tables.jdbc();
            int domain = CloudToolsForCore.getDomainId();
            var from = Timestamp.valueOf("2026-01-01 00:00:00");
            var to = Timestamp.valueOf("2026-01-02 00:00:00");
            String insert = "INSERT INTO ai_stats (id, assistant_id, user_id, used_tokens, created, domain_id) VALUES (?, 1, ?, ?, ?, ?)";
            for (int user = 1; user <= 12; user++) {
                int tokens = user == 1 ? 11 : user;
                jdbc.update(insert, user, user, tokens, from, domain);
                jdbc.update(insert, 12 + user, user, tokens, to, domain);
            }
            // Three smaller records put user 1 ahead of the largest individual record.
            jdbc.update(insert, 25, 1, 3, from, domain);
            jdbc.update(insert, 26, 2, 1000, Timestamp.valueOf("2026-01-03 00:00:00"), domain);

            var all = jdbc.query(AiStatService.userTokenTotalsSql(false),
                (rs, row) -> new Total(rs.getInt("user_id"), rs.getInt("used_tokens")), from, to);
            var top = jdbc.query(AiStatService.userTokenTotalsSql(true),
                (rs, row) -> new Total(rs.getInt("user_id"), rs.getInt("used_tokens")), from, to);

            assertEquals(12, all.size());
            assertEquals(new Total(1, 25), all.get(0));
            assertEquals(new Total(12, 24), all.get(1));
            assertEquals(new Total(4, 8), all.get(9));
            assertEquals(all.subList(0, 10), top);
        }
    }

    private record Total(int user, int tokens) { }
}
