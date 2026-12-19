package sk.iway.iwcm.components.multistep_form.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.audit.jpa.AuditLogEntity;

/**
 * Verifies answer aggregation and date handling in form statistics.
 */
@ResourceLock(Resources.TIME_ZONE)
class FormStatServiceTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void countsLegacyAndEscapedCheckboxAnswersTogether(boolean lax) {
        FormItemEntity field = new FormItemEntity();
        field.setFieldType("checkboxgroup");
        field.setShowUnanswered(true);
        field.setTopCount(10);
        field.setShowOtherCount(false);
        field.setCompareInsensitive(lax);
        var fields = Map.of("choices", field);
        List<String> rows = List.of("choices~A,B", "choices~A&#44;B", "choices~A&#44;B,C", "choices~á&#44;b", "choices~");
        var service = new FormStatService(null, null, null, null, null);
        Map<String, List<String>> answers = ReflectionTestUtils.invokeMethod(service, "convertFromListToMap", rows, fields, "Unanswered");
        JSONArray charts = ReflectionTestUtils.invokeMethod(service, "mapDataToJsonArray", answers, Map.of(), fields, mock(Prop.class));
        JSONArray values = charts.getJSONObject(0).getJSONArray("values");
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < values.length(); i++) {
            JSONObject item = values.getJSONObject(i);
            counts.put(item.getString("name"), item.getInt("count"));
        }
        Map<String, Integer> expected = new HashMap<>(Map.of("A", 1, "B", 1, "C", 1, "Unanswered", 1));
        expected.put("A,B", lax ? 3 : 2);
        if (!lax) expected.put("á,b", 1);
        assertEquals(expected, counts);
    }

    /**
     * Verifies that the spring transition does not hide events later on the transition day.
     */
    @Test
    void keepsEventsAfterSpringDaylightSavingChange() {
        TimeZone originalTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Bratislava"));
        try {
            Prop prop = mock(Prop.class);
            when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
            AuditLogEntity event = new AuditLogEntity();
            event.setCreateDate(Timestamp.valueOf("2026-03-29 15:30:00"));
            event.setSubId2(FormStatService.AUDIT_SUBID_ERROR_STEP_GET);

            FormStatService service = new FormStatService(null, null, null, null, null);
            JSONArray values = service.getTimelineErrorData(1, prop, List.of(event),
                Timestamp.valueOf("2026-03-28 00:00:00"), Timestamp.valueOf("2026-03-29 23:59:59"))
                .getJSONArray("components.multistep_form.system_errors.error_get_step");

            assertEquals(2, values.length());
            assertEquals(Timestamp.valueOf("2026-03-29 12:00:00").getTime(), values.getJSONObject(1).getLong("dayDate"));
            assertEquals(1, values.getJSONObject(1).getInt("count"));
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }
}
