package sk.iway.iwcm.components.monitoring.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mockStatic;

import java.sql.Timestamp;
import java.util.Date;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.components.monitoring.jpa.MonitoringEntity;
import sk.iway.iwcm.components.monitoring.jpa.MonitoringRepository;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Exercises the table, chart and export queries against connection-local monitoring samples. */
class MonitoringRestControllerTest extends BaseWebjetTest {
    private static final long START = Timestamp.valueOf("2020-07-17 09:01:00").getTime();
    private static final String PERIOD = "daterange:" + START + "-" + (START + 60_000);
    private static final PageRequest PAGE = PageRequest.of(0, 500, Sort.by("dayDate"));
    private static TemporaryJpaTables tables;
    private EntityManager manager;
    private MonitoringRestController controller;
    private Long startId;
    private Long endId;

    @BeforeAll
    static void openTables() throws Exception {
        tables = TemporaryJpaTables.open(List.of("monitoring"), MonitoringEntity.class);
        tables.jdbc().execute("ALTER TABLE monitoring MODIFY monitoring_id INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
    }

    @AfterAll
    static void closeTables() throws Exception {
        if (tables != null) tables.close();
    }

    @BeforeEach
    void insertSamples() {
        manager = tables.createEntityManager();
        var repository = new JpaRepositoryFactory(manager).getRepository(MonitoringRepository.class);
        controller = new MonitoringRestController(repository);
        manager.getTransaction().begin();
        var start = sample(0, "web-a", 2);
        var end = sample(60, "web-a", 3);
        repository.saveAllAndFlush(List.of(sample(-30, "web-a", 2), start, sample(30, "web-a", 4),
            sample(30, "web-b", 2), end, sample(90, "web-a", 2)));
        startId = start.getId();
        endId = end.getId();
        manager.clear();
    }

    @AfterEach
    void rollbackSamples() {
        if (manager != null) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            manager.close();
        }
    }

    private static MonitoringEntity sample(int seconds, String node, int active) {
        var sample = new MonitoringEntity();
        sample.setDayDate(new Date(START + seconds * 1000L));
        sample.setNodeName(node);
        sample.setDbActive(active);
        sample.setDbIdle(1);
        sample.setMemFree(100L);
        sample.setMemTotal(200L);
        sample.setCache(1);
        sample.setSessions(0);
        sample.setCpuUsage(0d);
        sample.setProcessUsage(0d);
        return sample;
    }

    private List<Long> search(Map<String, String> filters) {
        var request = new MockHttpServletRequest("GET", "/admin/rest/monitoring/search/findByColumns");
        filters.forEach(request::setParameter);
        controller.setRequest(request);
        var page = controller.findByColumns(DatatableRestControllerV2.getParamsMap(request), PAGE, new MonitoringEntity());
        return page.map(MonitoringEntity::getId).getContent();
    }

    @Test
    void combinesColumnFiltersWithBothExactTimeBounds() {
        assertEquals(List.of(startId, endId), search(Map.of("searchDayDate", PERIOD,
            "searchNodeName", "^web-a$", "searchDbActive", "range:2-3")));
        assertEquals(List.of(endId), search(Map.of("searchDayDate", PERIOD, "searchId", " " + endId + " ",
            "searchNodeName", "web-a", "searchDbActive", "range:2-3")));
        assertEquals(List.of(startId), search(Map.of("searchId", " " + startId + " ")));
        assertEquals(List.of(startId), search(Map.of("searchId", "range:" + startId + "-" + startId)));
    }

    @Test
    void invalidInputNeverBroadensTheSearch() {
        assertEquals(List.of(), search(Map.of("searchId", "abc")));
        assertEquals(List.of(), search(Map.of("searchId", "range:abc")));
        assertEquals(List.of(), search(Map.of("searchId", "99999999999999999999", "searchDayDate", PERIOD)));
        assertEquals(List.of(), search(Map.of("searchDayDate", "daterange:NaN")));
        assertEquals(List.of(), search(Map.of("searchDayDate", "daterange:" + START + "-")));
    }

    @Test
    void acceptsOneSidedPeriodsAndIncludesTheFinalDayForMidnight() {
        assertEquals(List.of(startId), search(Map.of("searchDayDate", "daterange:" + START, "searchId", startId.toString())));
        assertEquals(List.of(), search(Map.of("searchDayDate", "daterange:-" + START, "searchId", endId.toString())));
        long midnight = Timestamp.valueOf("2020-07-17 00:00:00").getTime();
        assertEquals(6, search(Map.of("searchDayDate", "daterange:" + midnight + "-" + midnight)).size());
    }

    @Test
    void onlyChartRequestsAggregateSamplesOnLargePages() {
        String week = "daterange:" + (START - 7 * 86_400_000L) + "-" + (START + 90_000);
        assertEquals(6, controller.getAllItems(PAGE).getTotalElements());
        assertEquals(6, search(Map.of("searchDayDate", week)).size());
        assertEquals(2, search(Map.of("searchDayDate", week, "pagination", "true")).size());
    }

    @Test
    void onlyFilteredExportsApplyTheSelectedPeriodAndColumns() {
        try (var audit = mockStatic(Adminlog.class)) {
            assertEquals(6, search(Map.of("export", "true", "searchdayDate", PERIOD)).size());
            assertEquals(List.of(startId, endId), search(Map.of("export", "true", "searchdayDate", PERIOD,
                "searchDayDate", PERIOD, "searchNodeName", "web-a", "searchDbActive", "range:2-3")));
        }
    }
}
