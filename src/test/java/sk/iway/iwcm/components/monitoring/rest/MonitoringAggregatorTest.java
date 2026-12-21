package sk.iway.iwcm.components.monitoring.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageImpl;

import sk.iway.iwcm.components.monitoring.jpa.MonitoringEntity;

class MonitoringAggregatorTest {

    @Test
    void retainsEachNodesPeaksWithoutChangingRecordedSamples() {
        MonitoringEntity first = sample("node1", "2026-01-02T08:18:12.123");
        first.setId(1L);
        first.setCache(7);
        first.setMemFree(200L);
        first.setDbActive(4);
        MonitoringEntity second = sample("node1", "2026-01-02T08:41:54.456");
        second.setId(2L);
        second.setCache(2);
        second.setMemFree(300L);
        second.setCpuUsage(0.75);
        MonitoringEntity other = sample("node2", "2026-01-02T08:30");
        other.setCache(99);

        List<MonitoringEntity> results = aggregate(14, first, second, other);

        assertEquals(2, results.size());
        MonitoringEntity peak = results.stream().filter(row -> "node1".equals(row.getNodeName())).findFirst().orElseThrow();
        assertEquals(date("2026-01-02T08:30"), peak.getDayDate());
        assertEquals(2L, peak.getId());
        assertEquals(7, peak.getCache());
        assertEquals(4, peak.getDbActive());
        assertEquals(300L, peak.getMemFree());
        assertEquals(0.75, peak.getCpuUsage());
        assertNull(peak.getSessions());
        assertEquals(200L, first.getMemFree());
        assertEquals(2, second.getCache());
        assertEquals(date("2026-01-02T08:18:12.123"), first.getDayDate());
    }

    @ParameterizedTest
    @CsvSource({
        "5,  2026-01-02T08:14:59.999, 2026-01-02T08:14:59.999",
        "10, 2026-01-02T08:05:00.001, 2026-01-02T08:10",
        "14, 2026-01-02T08:14:59.999, 2026-01-02T08:00",
        "14, 2026-01-02T08:15,        2026-01-02T08:30",
        "14, 2026-01-02T08:45,        2026-01-02T09:00",
        "30, 2026-01-02T23:30,        2026-01-03T00:00",
        "60, 2026-01-02T10:00,        2026-01-02T12:00",
        "61, 2026-01-02T05:59,        2026-01-02T00:00",
        "61, 2026-01-02T06:00,        2026-01-02T12:00",
        "61, 2026-01-02T18:00,        2026-01-03T00:00"
    })
    void roundsToNearestLocalInterval(int days, String time, String expected) {
        MonitoringEntity sample = sample(null, time);
        MonitoringEntity result = aggregate(days, sample).get(0);
        assertEquals(date(expected), result.getDayDate());
        assertEquals("empty", result.getNodeName());
        assertNull(sample.getNodeName());
    }

    private static List<MonitoringEntity> aggregate(int days, MonitoringEntity... samples) {
        Date from = date("2026-01-01T00:00");
        Date to = new Date(from.getTime() + TimeUnit.DAYS.toMillis(days));
        return new MonitoringAggregator(new PageImpl<>(List.of(samples)), from, to).returnAggregatedData();
    }

    private static MonitoringEntity sample(String node, String time) {
        MonitoringEntity sample = new MonitoringEntity();
        sample.setNodeName(node);
        sample.setDayDate(date(time));
        return sample;
    }

    private static Date date(String time) {
        return Date.from(LocalDateTime.parse(time).atZone(ZoneId.systemDefault()).toInstant());
    }
}
