package sk.iway.iwcm.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import tools.jackson.databind.ObjectMapper;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.calendar.jpa.CalendarTypesEntity;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Verifies the module gate and the anonymous calendar type response through Spring MVC. */
class CalendarServiceTest extends BaseWebjetTest {
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new CalendarService()).build();

    @ParameterizedTest
    @ValueSource(strings = {"", "/types", "/2026/12", "/2026/12/11"})
    void disabledCalendarReturnsNotFound(String path) throws Exception {
        try (var modules = mockStatic(Modules.class)) {
            modules.when(Modules::getInstance).thenReturn(mock(Modules.class));
            mvc.perform(get("/rest/v1/events-calendar" + path).param("from", "2026-12-01").param("to", "2026-12-31"))
                .andExpect(status().isNotFound());
        }
    }

    @Test
    void publicTypesContainOnlyIdsAndNamesVisibleOnTheCurrentDomain() throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("calendar_types"), CalendarTypesEntity.class);
             var modules = mockStatic(Modules.class);
             var pool = mockStatic(DBPool.class);
             var caches = mockStatic(Cache.class);
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var domain = mockStatic(CloudToolsForCore.class, CALLS_REAL_METHODS)) {
            var registry = mock(Modules.class);
            modules.when(Modules::getInstance).thenReturn(registry);
            when(registry.isAvailable("cmp_calendar")).thenReturn(true);
            tables.jdbc().update("INSERT INTO calendar_types (type_id, name, schvalovatel_id, domain_id) VALUES "
                + "(11, 'Shared', 41, 1), (12, 'Concert', 42, 3), (13, 'Festival', 43, 4)");
            pool.when(DBPool::getConnection).thenAnswer(call -> tables.jdbc().getDataSource().getConnection());
            caches.when(Cache::getInstance).thenReturn(mock(Cache.class));
            config.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
            config.when(() -> Constants.getInt("domainIdCommon")).thenReturn(1);

            domain.when(CloudToolsForCore::getDomainId).thenReturn(3);
            assertTypes("""
                [{"id":11,"name":"Shared"},{"id":12,"name":"Concert"}]
                """);
            domain.when(CloudToolsForCore::getDomainId).thenReturn(4);
            assertTypes("""
                [{"id":11,"name":"Shared"},{"id":13,"name":"Festival"}]
                """);
        }
    }

    private void assertTypes(String expected) throws Exception {
        var response = mvc.perform(get("/rest/v1/events-calendar/types"))
            .andExpect(status().isOk()).andReturn().getResponse();
        var json = new ObjectMapper();
        assertEquals(json.readTree(expected), json.readTree(response.getContentAsByteArray()));
    }
}
