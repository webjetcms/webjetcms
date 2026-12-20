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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.components.forms.FormDataAttributeConverter;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.audit.jpa.AuditLogEntity;

/**
 * Verifies answer aggregation and date handling in form statistics.
 */
@ResourceLock(Resources.TIME_ZONE)
class FormStatServiceTest {

    /** A note with HTML or a comma inside a checkbox choice must not split another field's chart category. */
    @ParameterizedTest
    @CsvSource({
        "EU~West,EU&#126;West",
        "EU&#124;West,EU&#124;West",
        "R&amp;D,R&amp;D",
        "EU&amp;#126;West,EU&amp;#126;West"
    })
    void groupsSelectAnswersIndependentlyOfOtherFields(String configured, String stored) {
        FormItemEntity field = new FormItemEntity();
        field.setFieldType("select");
        field.setValue("Západ:" + configured + "|Východ:East");
        field.setCompareInsensitive(false);
        List<String> rows = List.of(
            "zone~" + stored + "|extras~X&#44;Y|note~<p>Text</p>",
            "note~<p>Text</p>|zone~" + stored + "|extras~Z",
            "zone~" + stored + "|extras~X,Y|note~Text"
        );

        assertEquals(Map.of("Západ", 3), chartCounts("zone", field, rows));
    }

    /** Keep a single choice with separators distinct from multiple choices and literal entity text. */
    @Test
    void preservesCheckboxValuesAlongsideHtml() {
        FormItemEntity field = new FormItemEntity();
        field.setFieldType("checkboxgroup");
        field.setCompareInsensitive(false);
        List<String> rows = List.of(
            "choices~A&#44;B&#124;C&#126;D,R&amp;D|note~<p>Text</p>",
            "choices~A&#44;B&#124;C&#126;D,R&amp;D",
            "note~<p>Text</p>|choices~A,B,&amp;#44;,&amp;#124;,&amp;#126;"
        );

        assertEquals(Map.of("A,B|C~D", 2, "R&amp;D", 2, "A", 1, "B", 1,
            "&amp;#44;", 1, "&amp;#124;", 1, "&amp;#126;", 1), chartCounts("choices", field, rows));
    }

    /** Match saved select answers to the complete manual values before counting chart labels. */
    @Test
    void countsSelectLabelsWithColonsAndPipes() {
        FormItemEntity field = new FormItemEntity();
        field.setFieldType("select");
        field.setValue(":|Ráno 09&#58;30:AM|Popoludnie:14&#58;00|Štart 09&#58;30 &#124; A:slot&#58;AM&#124;1");
        field.setCompareInsensitive(false);
        List<String> rows = List.of("time~AM", "time~14:00", "time~slot:AM&#124;1", "time~AM", "time~", "time~14");
        assertEquals(Map.of("Ráno 09:30", 2, "Popoludnie", 1, "Štart 09:30 | A", 1, "Unanswered", 1, "14", 1),
            chartCounts("time", field, rows));
    }

    /** Legacy and re-saved options must resolve identically without interpreting literal entities twice. */
    @ParameterizedTest
    @CsvSource({
        // Older editors omitted the trailing pipe. Split a single pair at the colon so spaces
        // stay in the label or value, while two complete pairs can still be separated by a space.
        "Osobný odber:pickup,pickup,Osobný odber",
        "Odber:store pickup,store pickup,Odber",
        "A:one B:two,one,A",
        "A:one B:two,two,B",
        "Morning:09:00,09:00,Morning",
        "Morning:09&#58;00|,09:00,Morning",
        "Morning:09:00,00,00",
        "BA &#124; Centrum:BA&#124;1|,BA&#124;1,BA | Centrum",
        "R&amp;D &amp;#58; &amp;#124;:A&amp;B&#58;1|,A&amp;B:1,R&amp;D &amp;#58; &amp;#124;",
        "&lt;b&gt;09&#58;30&lt;/b&gt;:&#58;|,:,&lt;b&gt;09:30&lt;/b&gt;",
        "First:AM|Second:AM,AM,First",
        "enumeration-options|7|string1|string2,09:00,09:00"
    })
    void matchesOnlyCompleteSelectValues(String options, String stored, String expected) {
        FormItemEntity field = new FormItemEntity();
        field.setFieldType("select");
        field.setValue(options);
        field.setCompareInsensitive(false);
        assertEquals(Map.of(expected, 1), chartCounts("time", field, List.of("time~" + stored)));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void countsLegacyAndEscapedCheckboxAnswersTogether(boolean lax) {
        FormItemEntity field = new FormItemEntity();
        field.setFieldType("checkboxgroup");
        field.setCompareInsensitive(lax);
        List<String> rows = List.of("choices~A,B", "choices~A&#44;B", "choices~A&#44;B,C", "choices~á&#44;b", "choices~");
        Map<String, Integer> expected = new HashMap<>(Map.of("A", 1, "B", 1, "C", 1, "Unanswered", 1));
        expected.put("A,B", lax ? 3 : 2);
        if (!lax) expected.put("á,b", 1);
        assertEquals(expected, chartCounts("choices", field, rows));
    }

    private Map<String, Integer> chartCounts(String key, FormItemEntity field, List<String> storedRows) {
        List<String> rows = storedRows.stream().map(new FormDataAttributeConverter()::convertToEntityAttribute).toList();
        field.setShowUnanswered(true);
        field.setTopCount(10);
        field.setShowOtherCount(false);
        var fields = Map.of(key, field);
        var service = new FormStatService(null, null, null, null, null);
        Map<String, List<String>> answers = ReflectionTestUtils.invokeMethod(service, "convertFromListToMap", rows, fields, "Unanswered");
        JSONArray charts = ReflectionTestUtils.invokeMethod(service, "mapDataToJsonArray", answers, Map.of(), fields, mock(Prop.class));
        JSONArray values = charts.getJSONObject(0).getJSONArray("values");
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < values.length(); i++) {
            JSONObject item = values.getJSONObject(i);
            counts.put(item.getString("name"), item.getInt("count"));
        }
        return counts;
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
