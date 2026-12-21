package sk.iway.iwcm.components.monitoring.rest;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.data.domain.Page;

import sk.iway.iwcm.components.monitoring.jpa.MonitoringEntity;

/** Collects the peak of each metric per node and chart interval without changing the source records. */
public class MonitoringAggregator {

    private record Bucket(String nodeName, long timestamp) {}

    private final Map<Bucket, MonitoringEntity> peaks = new HashMap<>();

    public MonitoringAggregator(Page<MonitoringEntity> data, Date fromDate, Date toDate) {
        long days = Math.abs(TimeUnit.MILLISECONDS.toDays(toDate.getTime() - fromDate.getTime()));
        int interval = intervalMinutes(days);
        ZoneId zone = ZoneId.systemDefault();
        for (MonitoringEntity sample : data) {
            String node = sample.getNodeName();
            if (node == null || node.isBlank()) node = "empty";

            Bucket bucket = new Bucket(node, roundDate(sample.getDayDate(), interval, zone));
            MonitoringEntity peak = peaks.computeIfAbsent(bucket, key -> {
                MonitoringEntity result = new MonitoringEntity();
                result.setNodeName(key.nodeName());
                result.setDayDate(new Date(key.timestamp()));
                return result;
            });
            updatePeaks(peak, sample);
        }
    }

    private static int intervalMinutes(long days) {
        if (days <= 5) return 0;
        if (days <= 10) return 10;
        if (days <= 14) return 30;
        if (days <= 30) return 60;
        if (days <= 60) return 4 * 60;
        return 12 * 60;
    }

    private static long roundDate(Date date, int interval, ZoneId zone) {
        if (interval == 0) return date.getTime();

        ZonedDateTime sample = Instant.ofEpochMilli(date.getTime()).atZone(zone);
        int minute = sample.get(ChronoField.MINUTE_OF_DAY);
        int rounded = (minute + interval / 2) / interval * interval;
        LocalDateTime time = sample.toLocalDate().atStartOfDay().plusMinutes(rounded);
        // Keep the sample's offset when the same local hour occurs twice.
        return ZonedDateTime.ofLocal(time, zone, sample.getOffset()).toInstant().toEpochMilli();
    }

    private static void updatePeaks(MonitoringEntity peak, MonitoringEntity sample) {
        peak.setId(max(peak.getId(), sample.getId()));
        peak.setCache(max(peak.getCache(), sample.getCache()));
        peak.setCpuUsage(max(peak.getCpuUsage(), sample.getCpuUsage()));
        peak.setDbActive(max(peak.getDbActive(), sample.getDbActive()));
        peak.setDbIdle(max(peak.getDbIdle(), sample.getDbIdle()));
        peak.setMemFree(max(peak.getMemFree(), sample.getMemFree()));
        peak.setMemTotal(max(peak.getMemTotal(), sample.getMemTotal()));
        peak.setProcessUsage(max(peak.getProcessUsage(), sample.getProcessUsage()));
        peak.setSessions(max(peak.getSessions(), sample.getSessions()));
    }

    private static <T extends Comparable<T>> T max(T current, T value) {
        if (current == null) return value;
        if (value == null) return current;
        return current.compareTo(value) >= 0 ? current : value;
    }

    public List<MonitoringEntity> returnAggregatedData() {
        return new ArrayList<>(peaks.values());
    }
}
