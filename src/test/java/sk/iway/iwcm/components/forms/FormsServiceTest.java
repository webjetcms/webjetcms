package sk.iway.iwcm.components.forms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.enumerations.EnumerationDataDB;
import sk.iway.iwcm.components.enumerations.model.EnumerationDataBean;
import sk.iway.iwcm.components.form_settings.rest.FormSettingsService;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemEntity;
import sk.iway.iwcm.components.multistep_form.jpa.FormItemsRepository;
import sk.iway.iwcm.components.multistep_form.jpa.FormStepsRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.form.FormDetails;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.users.PermissionGroupBean;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupsDB;

class FormsServiceTest {

    @Test
    void exportsCheckboxCommasAsTextWithoutDecodingLiteralEntitiesTwice() {
        String data = "combined~A&#44;B|separate~A,B|literal~&amp;#44;";
        FormsEntity submission = new FormsEntity();
        submission.setId(1L);
        submission.setData(data);
        FormsRepository forms = mock(FormsRepository.class);
        FormsServiceImpl service = spy(new FormsServiceImpl(forms, null, null, null));
        Identity admin = new Identity();
        doReturn(true).when(service).isFormAccessible("autotest", admin);
        var pageable = PageRequest.of(0, 10);
        when(forms.findAll(ArgumentMatchers.<Specification<FormsEntity>>any(), eq(pageable)))
            .thenReturn(new PageImpl<>(List.of(submission)));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("detail", "true");
        request.setParameter("formName", "autotest");
        request.setParameter("export", "true");
        request.setParameter("size", "10");
        var exported = service.getAllItems(null, pageable, request, admin).getContent().get(0);
        assertEquals(Map.of("combined", "A,B", "separate", "A,B", "literal", "&#44;"),
            exported.getColumnNamesAndValues());

        FormDetails row = new FormDetails();
        row.setData(data);
        assertEquals("A,B", row.getNameValueTable().get("combined"));
    }

    /** Removing a hidden empty option preserves the remaining label and submitted value before and after saving. */
    @ParameterizedTest
    @CsvSource({"'I agree',yes", "'Sales, Europe',sales", "Consent,'yes please'", "Region,'Europe, West'"})
    void preservesSingleOptionWhenRemovingEmptyOption(String label, String value) {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.hide.checkboxgroup")).thenReturn("placeholder,emptyOption");
        when(prop.getText("components.formsimple.iterable.checkboxgroup")).thenReturn(
            "<label><input type=\"checkbox\" value=\"${value}\">${value-label}</label>");
        String configured = ":|" + label + ":" + value;
        String filtered = FormsService.removeUnsupportedEmptyOption(configured, "checkboxgroup", prop);
        assertArrayEquals(new String[] {label + ":" + value}, FormsService.parseIterableValues(filtered));

        for (String options : new String[] {configured, filtered}) {
            JSONObject item = new JSONObject().put("fieldType", "checkboxgroup").put("label", "Choice")
                .put("labelOriginal", "Choice").put("itemFormId", "autotest-choice").put("value", options);
            String html = FormsService.replaceFields("<div>${iterable}</div>", "autotest", "", item,
                "", false, false, new HashSet<>(), prop, null);
            Document document = Jsoup.parseBodyFragment(html);
            assertEquals(1, document.select("input").size());
            assertEquals(value, document.selectFirst("input").val());
            assertEquals(label, document.selectFirst("label").text());
        }
    }

    @Test
    void splitsEscapedOptionsBeforeDecodingEachRowOnce() {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.hide.select")).thenReturn("");
        when(prop.getText("components.formsimple.iterable.select")).thenReturn("<option value='${value}'>${value-label}</option>");
        String configured = ":|BA &#124; Centrum:BA1|Košice:KE&#124;2|A&amp;B, &#124;:X&amp;#124;Y";
        assertArrayEquals(new String[] {":", "BA | Centrum:BA1", "Košice:KE|2", "A&B, |:X&#124;Y"},
            FormsService.parseIterableValues(configured));

        JSONObject item = new JSONObject().put("fieldType", "select").put("label", "City").put("value", configured);
        String html = FormsService.replaceFields("<select>${iterable}</select>", "autotest", "", item,
            "", false, false, new HashSet<>(), prop, null);
        var options = Jsoup.parseBodyFragment(html).select("option");
        assertEquals(List.of("", "BA | Centrum", "Košice", "A&B, |"), options.stream().map(Element::text).toList());
        assertEquals(List.of("", "BA1", "KE|2", "X&#124;Y"), options.stream().map(Element::val).toList());
    }

    @Test
    void removingEmptyOptionPreservesEscapedSingleChoice() {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.hide.checkboxgroup")).thenReturn("emptyOption");
        String configured = ":|BA, &#124; Centrum:BA,SK&#124;1";
        String filtered = FormsService.removeUnsupportedEmptyOption(configured, "checkboxgroup", prop);
        assertArrayEquals(new String[] {"BA, | Centrum:BA,SK|1"}, FormsService.parseIterableValues(filtered));
    }

    @Test
    void preservesLegacySeparatorsAndDecodesManualOptionsOnce() {
        for (String options : List.of("A:one|B:two", "A:one,B:two", "A:one B:two")) {
            assertArrayEquals(new String[] {"A:one", "B:two"}, FormsService.parseIterableValues(options));
        }
        assertArrayEquals(new String[] {"A|B:one&two"}, FormsService.parseIterableValues("A&#124;B:one&amp;two|"));
        assertArrayEquals(new String[] {"A&#124;B:one&amp;two"}, FormsService.parseIterableValues("A&amp;#124;B:one&amp;amp;two|"));
        // The original row boundaries cannot be recovered from an already split list.
        assertArrayEquals(new String[] {":", "BA", "Centrum:BA1", "Košice:KE", "2"},
            FormsService.parseIterableValues(":|BA | Centrum:BA1|Košice:KE|2"));
    }

    /** Hidden empty entries are ignored with legacy separators and with multiple or no remaining choices. */
    @Test
    void preservesLegacyAndMultipleOptionsWhenRemovingEmptyOption() {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.hide.checkboxgroup")).thenReturn("emptyOption");
        for (String configured : new String[] {":,I agree:yes", ": Agree:yes"}) {
            String filtered = FormsService.removeUnsupportedEmptyOption(configured, "checkboxgroup", prop);
            assertArrayEquals(new String[] {configured.substring(2)}, FormsService.parseIterableValues(filtered));
        }
        String filtered = FormsService.removeUnsupportedEmptyOption(":|First:one| : |Second:two", "checkboxgroup", prop);
        assertArrayEquals(new String[] {"First:one", "Second:two"}, FormsService.parseIterableValues(filtered));
        assertArrayEquals(new String[0], FormsService.parseIterableValues(
            FormsService.removeUnsupportedEmptyOption(":", "checkboxgroup", prop)));
        assertEquals("First:one|Second:two", FormsService.removeUnsupportedEmptyOption("First:one|Second:two", "checkboxgroup", prop));
    }

    /** Field types that allow empty options retain the sentinel. */
    @ParameterizedTest
    @ValueSource(strings = {"radiogroup", "select"})
    void preservesAllowedEmptyOption(String fieldType) {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.hide." + fieldType)).thenReturn("trimValue");
        assertEquals(":|I agree:yes", FormsService.removeUnsupportedEmptyOption(":|I agree:yes", fieldType, prop));
    }

    /** Enumeration expressions are not rewritten as manual option lists. */
    @ParameterizedTest
    @ValueSource(strings = {"enumeration-options|1|string1|string2", "{enumeration-options|1|string1|string2}"})
    void preservesEnumerationOptions(String value) {
        Prop prop = mock(Prop.class);
        assertEquals(value, FormsService.removeUnsupportedEmptyOption(value, "checkboxgroup", prop));
        verifyNoInteractions(prop);
    }

    /** Enumeration columns stay separate even when the template only displays the submitted value. */
    @ParameterizedTest
    @CsvSource({"09:00,AM", "Morning,09:00", "Start: 09:00,slot:AM", "BA | Centrum,KE|2", "A&#124;B,X&#124;Y"})
    void preservesColonsInEnumerationLabelsAndValues(String label, String value) {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.iterable.select")).thenReturn("<option>${value}</option>");
        String config = "{enumeration-options|slots|string1|string2}";
        EnumerationDataBean row = new EnumerationDataBean();
        row.setString1(label);
        row.setString2(value);
        try (var enumerations = mockStatic(EnumerationDataDB.class)) {
            enumerations.when(() -> EnumerationDataDB.getEnumerationDataByType("slots")).thenReturn(List.of(row));
            var option = FormsService.getIterableOptions(config, "select", prop).get(0);
            assertEquals(label, option.getLabel());
            assertEquals(value, option.getValue());
            assertArrayEquals(new String[] {label + ":" + value}, FormsService.parseIterableValues(config));
        }
    }

    @Test
    void manualOptionsSplitBeforeDecodingColonsAndPipes() {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.hide.select")).thenReturn("");
        when(prop.getText("components.formsimple.iterable.select")).thenReturn("<option value='${value}'>${value-label}</option>");
        String configured = ":|Ráno 09&#58;30:AM|Popoludnie:14&#58;00|Štart 09&#58;30 &#124; A:slot&#58;AM&#124;1"
            + "|Čas 10&#58;00&#58;15:slot&#58;10&#58;00|Dvojbodka:&#58;|&amp;#58;:&amp;#124;|R&amp;D:&amp;#58;";
        JSONObject item = new JSONObject().put("fieldType", "select").put("label", "Time").put("value", configured);
        String html = FormsService.replaceFields("<select>${iterable}</select>", "autotest", "", item,
            "", false, false, new HashSet<>(), prop, null);
        var options = Jsoup.parseBodyFragment(html).select("option");
        assertEquals(List.of("", "Ráno 09:30", "Popoludnie", "Štart 09:30 | A", "Čas 10:00:15", "Dvojbodka", "&#58;", "R&D"),
            options.stream().map(Element::text).toList());
        assertEquals(List.of("", "AM", "14:00", "slot:AM|1", "slot:10:00", ":", "&#124;", "&#58;"),
            options.stream().map(Element::val).toList());
        assertArrayEquals(new String[] {"Ráno 09:30:AM", "Popoludnie:14:00"},
            FormsService.parseIterableValues("Ráno 09&#58;30:AM|Popoludnie:14&#58;00"));
    }

    @ParameterizedTest
    @ValueSource(strings = {":|Dvojbodka:&#58;", "Dvojbodka:&#58;|", "Dvojbodka:&#58;"})
    void aLiteralColonIsNotAnEmptyOption(String configured) {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.hide.checkboxgroup")).thenReturn("emptyOption");
        when(prop.getText("components.formsimple.iterable.checkboxgroup")).thenReturn("${value-label}");
        var options = FormsService.getIterableOptions(configured, "checkboxgroup", prop);
        assertEquals(1, options.size());
        assertEquals("Dvojbodka", options.get(0).getLabel());
        assertEquals(":", options.get(0).getValue());
    }

    @ParameterizedTest
    @CsvSource({"Morning:09:00,Morning,09:00", "Ráno 09:30:AM|,Ráno 09,30:AM", "Dvojbodka::,Dvojbodka,:"})
    void manualOptionsStillSplitAtTheFirstColon(String configured, String label, String value) {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.iterable.select")).thenReturn("<option value='${value}'>${value-label}</option>");
        when(prop.getText("components.formsimple.hide.select")).thenReturn("");
        var option = FormsService.getIterableOptions(configured, "select", prop).get(0);
        assertEquals(label, option.getLabel());
        assertEquals(value, option.getValue());
    }

    @Test
    void replaceFieldsPreservesReplacementValuesAndUnknownExpressions() {
        Map<String, String> fields = Map.of("id", "field-${stepId}");

        assertEquals(
            "field-${stepId}|${unknown}|${unknown:-fallback}|$field-${stepId}",
            FormsService.replaceFields("${id}|${unknown}|${unknown:-fallback}|$${id}", fields)
        );
    }

    /** Renders entity hints as HTML in page and email templates without expanding their contents again. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void replaceFieldsRendersHintHtmlAndDefaultsMissingHintsToEmpty(boolean isEmailRender) {
        Prop prop = mock(Prop.class);
        FormItemEntity entity = new FormItemEntity();
        entity.setFieldType("text");
        entity.setLabel("Name");
        entity.setItemFormId("name-1");
        entity.setHint("<p><strong>First paragraph</strong> &amp; text</p><p>&lt;em&gt; ${id} ${settings.subject}</p>");
        String template = "<label for=\"${id}\">${label}</label><div class=\"form-hint\">${hint}</div>";

        String html = FormsService.replaceFields(template, "contact", "", new JSONObject(entity),
            "", isEmailRender, false, new HashSet<>(), prop, null);

        assertEquals("<label for=\"name-1\">Name</label><div class=\"form-hint\">" + entity.getHint() + "</div>", html);

        entity.setHint(null);
        html = FormsService.replaceFields(template, "contact", "", new JSONObject(entity),
            "", isEmailRender, false, new HashSet<>(), prop, null);
        assertEquals("<label for=\"name-1\">Name</label><div class=\"form-hint\"></div>", html);

        entity.setHint("");
        assertEquals(html, FormsService.replaceFields(template, "contact", "", new JSONObject(entity),
            "", isEmailRender, false, new HashSet<>(), prop, null));
    }

    @Test
    void replaceFieldsResolvesTooltipPlaceholdersAndAriaRelation() {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.tooltipCode")).thenReturn(
            "<button type=\"button\" class=\"custom-tooltip-trigger ${classes}\" " +
                "aria-label=\"Help for ${labelSanitized}\" aria-describedby=\"${tooltipId}\" " +
                "data-description-id=\"${tooltipId}\" data-field-id=\"${id}\" data-item-id=\"${itemId}\" " +
                "data-label-sanitized=\"${labelSanitized}\" data-value=\"${value}\" " +
                "data-value-sanitized=\"${valueSanitized}\" data-placeholder=\"${placeholder}\"></button>" +
                "<span id=\"${tooltipId}\" role=\"tooltip\">${label} (${stepId})</span>"
        );

        JSONObject item = new JSONObject()
            .put("fieldType", "text")
            .put("id", 42)
            .put("stepId", 7)
            .put("itemFormId", "f2-customer.name=1")
            .put("label", "Customer <b>\"name\"</b>")
            .put("labelOriginal", "Customer <b>\"name\"</b>")
            .put("required", true)
            .put("value", "Some value")
            .put("placeholder", "Enter a value")
            .put("tooltip", "Enter ${id}, ${itemId} and ${stepId} literally");

        String result = FormsService.replaceFields(
            "<label for=\"${id}\">${label}</label>${tooltip}",
            "contact-form",
            "",
            item,
            "",
            false,
            false,
            new HashSet<>(),
            prop,
            null
        );

        Document document = Jsoup.parseBodyFragment(result);
        Element trigger = document.selectFirst(".custom-tooltip-trigger");
        assertNotNull(trigger);

        String tooltipId = "info-tooltip-f2-customer-name-1-42";
        assertEquals("button", trigger.tagName());
        assertEquals("button", trigger.attr("type"));
        assertEquals(tooltipId, trigger.attr("aria-describedby"));
        assertEquals(tooltipId, trigger.attr("data-description-id"));
        assertEquals("Help for Customer \"name\"", trigger.attr("aria-label"));
        assertEquals("f2-customer.name=1", trigger.attr("data-field-id"));
        assertEquals("42", trigger.attr("data-item-id"));
        assertEquals("Customer \"name\"", trigger.attr("data-label-sanitized"));
        assertEquals("Some value", trigger.attr("data-value"));
        assertEquals("some-value", trigger.attr("data-value-sanitized"));
        assertEquals("Enter a value", trigger.attr("data-placeholder"));
        assertEquals("custom-tooltip-trigger required", trigger.className());
        assertFalse("label".equals(trigger.parent().tagName()));

        Element tooltip = document.getElementById(tooltipId);
        assertNotNull(tooltip);
        assertEquals(1, document.select("#" + tooltipId).size());
        assertEquals("tooltip", tooltip.attr("role"));
        assertEquals("Enter ${id}, ${itemId} and ${stepId} literally (7)", tooltip.text());
        assertFalse(trigger.outerHtml().contains("${"));
        assertFalse(tooltip.attr("id").contains("${"));
    }

    /** Exposes only the documented settings and preserves raw HTML in the eight HTML fields. */
    @Test
    void exposesSettingsWithContextAppropriateEscaping() {
        FormSettingsEntity settings = new FormSettingsEntity();
        String html = "<strong title=\"A & B\">${id} ${settings.subject}</strong>";
        String storedHtml = ResponseUtils.filter(html);
        settings.setFieldA(storedHtml);
        settings.setFieldB(html);
        settings.setFieldC("C");
        settings.setFieldD("D");
        settings.setFieldE("E");
        settings.setFieldF("F");
        settings.setEmailTextBefore(storedHtml);
        settings.setEmailTextAfter(storedHtml);
        settings.setFormName("Contact Form");
        settings.setRecipients("a@example.org");
        settings.setCcEmails("cc@example.org");
        settings.setBccEmails("bcc@example.org");
        settings.setReplyTo("reply@example.org");
        settings.setSubject(ResponseUtils.filter("<subject> \" & '"));
        settings.setForward("/ok?a=1&b=2");
        settings.setForwardFail("/error");
        settings.setMaxSizeInKilobytes(1024);
        settings.setMaxCombinedSizeInKilobytes(4096L);
        settings.setAllowedExtensions("pdf,docx");
        settings.setPictureHeight(600);
        settings.setPictureWidth(800);
        settings.setFormAddClasses("form-wide");
        settings.setRowView(false);
        settings.setEncryptKey("must-not-be-exposed");
        settings.setAfterSendInterceptor("internal.Processor");

        Map<String, String> fields = FormsService.getSettingsReplacementMap(settings);
        assertEquals(Map.ofEntries(
            Map.entry("settings.fieldA", html), Map.entry("settings.fieldB", html),
            Map.entry("settings.fieldC", "C"), Map.entry("settings.fieldD", "D"),
            Map.entry("settings.fieldE", "E"), Map.entry("settings.fieldF", "F"),
            Map.entry("settings.emailTextBefore", html), Map.entry("settings.emailTextAfter", html),
            Map.entry("settings.formName", "Contact Form"), Map.entry("settings.recipients", "a@example.org"),
            Map.entry("settings.ccEmails", "cc@example.org"), Map.entry("settings.bccEmails", "bcc@example.org"),
            Map.entry("settings.replyTo", "reply@example.org"),
            Map.entry("settings.subject", "&lt;subject&gt; &quot; &amp; &#39;"),
            Map.entry("settings.forward", "/ok?a=1&amp;b=2"), Map.entry("settings.forwardFail", "/error"),
            Map.entry("settings.maxSizeInKilobytes", "1024"), Map.entry("settings.maxCombinedSizeInKilobytes", "4096"),
            Map.entry("settings.allowedExtensions", "pdf,docx"), Map.entry("settings.pictureHeight", "600"),
            Map.entry("settings.pictureWidth", "800"), Map.entry("settings.formAddClasses", "form-wide"),
            Map.entry("settings.rowView", "false")
        ), fields);
        settings.setRowView(true);
        assertEquals("true", FormsService.getSettingsReplacementMap(settings).get("settings.rowView"));
        assertEquals(storedHtml, settings.getFieldA(), "Rendering must not modify the entity");
    }

    /** Missing settings are empty, while unsupported expressions remain literal. */
    @Test
    void handlesMissingSettingsAndUnknownExpressions() {
        Map<String, String> fields = FormsService.getSettingsReplacementMap(null);
        assertEquals(23, fields.size());
        assertTrue(fields.values().stream().allMatch(String::isEmpty));
        assertEquals(fields, FormsService.getSettingsReplacementMap(new FormSettingsEntity()));
        assertEquals("||${settings.encryptKey}|${settings.fieldZ}", FormsService.replaceFields(
            "${settings.fieldA}|${settings.subject}|${settings.encryptKey}|${settings.fieldZ}", fields));
    }

    /** The loader never reuses settings from another domain or another form. */
    @Test
    void loadsSettingsForTheCurrentFormAndDomain() {
        FormSettingsRepository repository = mock(FormSettingsRepository.class);
        FormSettingsEntity first = new FormSettingsEntity();
        first.setFieldA("first domain");
        FormSettingsEntity second = new FormSettingsEntity();
        second.setFieldA("second domain");
        when(repository.findByFormNameAndDomainId("contact", 1)).thenReturn(first);
        when(repository.findByFormNameAndDomainId("contact", 2)).thenReturn(second);
        try (MockedStatic<Tools> tools = mockStatic(Tools.class);
             MockedStatic<CloudToolsForCore> cloud = mockStatic(CloudToolsForCore.class)) {
            tools.when(() -> Tools.getSpringBean("formSettingsRepository", FormSettingsRepository.class)).thenReturn(repository);
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(1);
            org.junit.jupiter.api.Assertions.assertSame(first, FormSettingsService.loadEntity("contact"));
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(2);
            org.junit.jupiter.api.Assertions.assertSame(second, FormSettingsService.loadEntity("contact"));
            org.junit.jupiter.api.Assertions.assertNull(FormSettingsService.loadEntity("other"));
            verify(repository).findByFormNameAndDomainId("contact", 1);
            verify(repository).findByFormNameAndDomainId("contact", 2);
            verify(repository).findByFormNameAndDomainId("other", 2);
        }
    }

    /** A heading belongs to a logical choice, independently of label formatting and option order. */
    @ParameterizedTest
    @ValueSource(strings = {"checkbox", "radio"})
    void rendersChoiceHeadingOncePerDomName(String type) {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.firstTimeHeading." + type, false))
            .thenReturn("<div class=\"form-group mt-3\"><label class=\"first-time\">${label}</label></div>");
        String input = "<div class=\"form-check\"><input class=\"${classes}form-check-input\" type=\"" + type
            + "\" name=\"${id}\" id=\"${id}-${valueSanitized}\" value=\"${value}\"><label for=\"${id}-${valueSanitized}\">${value}</label></div>";
        String mark = "<span class=\"text-danger requirement-mark\">&nbsp;*</span>";
        JSONObject item = new JSONObject().put("fieldType", type).put("itemFormId", "f2-choice")
            .put("label", "Choice").put("required", true).put("value", "One");
        HashSet<String> seen = new HashSet<>();
        String first = FormsService.replaceFields(input, "form", "", item, mark, false, true, seen, prop, null);
        Document doc = Jsoup.parseBodyFragment(first);
        assertEquals(1, doc.select(".col > [data-mf-heading=f2-choice] .first-time .requirement-mark").size());
        assertEquals("f2-choice", doc.selectFirst("input").attr("name"));
        assertEquals(doc.selectFirst("input").id(), doc.selectFirst(".form-check label").attr("for"));
        item.put("label", "<em>Choice</em>").put("value", "Two");
        String second = FormsService.replaceFields(input, "form", "", item, mark, false, true, seen, prop, null);
        assertFalse(second.contains("first-time"));
        item.put("itemFormId", "f2-different").put("label", "Choice");
        String other = FormsService.replaceFields(input, "form", "", item, mark, false, false, seen, prop, null);
        assertTrue(other.contains("data-mf-heading=\"f2-different\""));
        if ("checkbox".equals(type)) {
            assertEquals("Choice", doc.selectFirst("[data-mf-heading]").attr("data-mf-checkbox-label"));
            assertEquals("Choice", Jsoup.parseBodyFragment(other).selectFirst("[data-mf-heading]").attr("data-mf-checkbox-label"));
        }
        String email = FormsService.replaceFields(input, "form", "", item, mark, true, false, new HashSet<>(), prop, null);
        assertFalse(email.contains("data-mf-heading"));
        assertTrue(email.contains("first-time"));
    }

    @Test
    void emailRadioHeadingsFollowTheFieldIdRegardlessOfLabelFormatting() {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.firstTimeHeading.radio", false)).thenReturn("<h3>${label}</h3>");
        JSONObject item = new JSONObject().put("fieldType", "radio").put("itemFormId", "delivery-true")
            .put("label", "Delivery").put("required", true);
        HashSet<String> seen = new HashSet<>();
        String input = "<input type='radio' name='${id}'>";
        String first = FormsService.replaceFields(input, "form", "", item, "*", true, false, seen, prop, null);
        item.put("label", "<em>Delivery</em>");
        String second = FormsService.replaceFields(input, "form", "", item, "*", true, false, seen, prop, null);
        item.put("itemFormId", "delivery-false").put("label", "Delivery");
        String other = FormsService.replaceFields(input, "form", "", item, "*", true, false, seen, prop, null);
        assertTrue(first.contains("<h3>"));
        assertFalse(second.contains("<h3>"));
        assertTrue(other.contains("<h3>"));
    }

    /** An optional choice keeps its custom marker ready without marking the option itself. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void preservesOptionalChoiceMarkWithOrWithoutHeading(boolean hasHeading) {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.firstTimeHeading.checkbox", false))
            .thenReturn(hasHeading ? "<h3>${label}</h3>" : "");
        JSONObject item = new JSONObject().put("fieldType", "checkbox").put("itemFormId", "f1-check")
            .put("label", "Confirm:").put("required", false);
        String html = FormsService.replaceFields("<label><input name=\"${id}\" type=\"checkbox\">${label}</label>",
            "form", "", item, "<b>Required</b>", false, false, new HashSet<>(), prop, null);
        Document doc = Jsoup.parseBodyFragment(html);
        String selector = hasHeading ? "div[data-mf-heading] h3" : "template[data-mf-heading]";
        assertEquals("Required", doc.selectFirst(selector + " [data-mf-mark][hidden] b").text());
        assertEquals("Confirm:", doc.selectFirst("label").text());
    }

    /** Nested templates expand settings once and never interpret expressions in inserted values. */
    @Test
    void rendersSettingsInFieldsHeadingsTooltipsAndIterableOptions() {
        FormSettingsEntity settings = new FormSettingsEntity();
        settings.setFieldA("<b>${id}|${settings.subject}|${cs-error}|${counter}</b>");
        settings.setSubject("A & B");
        Prop prop = mock(Prop.class);
        when(prop.getText("components.formsimple.tooltipCode")).thenReturn("<aside>${settings.fieldA} ${label}${cs-error}</aside>");
        when(prop.getText("components.formsimple.firstTimeHeading.select", false)).thenReturn("<h2>${settings.subject}</h2>");
        when(prop.getText("components.formsimple.iterable.select")).thenReturn(
            "<option value=\"${value}\" data-counter=\"${counter}\" data-title=\"${settings.subject}\">${value-label} ${settings.fieldA}</option>${cs-error}");
        JSONObject item = new JSONObject().put("fieldType", "select").put("label", "Choice")
            .put("labelOriginal", "Choice").put("itemFormId", "f1-choice").put("id", 1)
            .put("value", "One:${settings.subject}|Two:2").put("tooltip", "Literal ${settings.subject}");

        String result = FormsService.replaceFields(
            "<label>${label}</label>${tooltip}<select>${iterable}</select><footer>${settings.fieldA}</footer>${cs-error}",
            "form", settings, "", item, "", false, false, new HashSet<>(), prop, null);
        Document document = Jsoup.parseBodyFragment(result);
        assertEquals("A & B", document.selectFirst("h2").text());
        assertEquals("Literal ${settings.subject}", document.selectFirst("aside").ownText());
        assertEquals(4, result.split(java.util.regex.Pattern.quote(settings.getFieldA()), -1).length - 1);
        assertEquals(2, document.select("b").size());
        for (Element element : document.select("b")) {
            assertEquals("${id}|${settings.subject}|${cs-error}|${counter}", element.text());
        }
        assertEquals("${settings.subject}", document.selectFirst("option").attr("value"));
        assertEquals("A & B", document.selectFirst("option").attr("data-title"));
        assertEquals("0", document.selectFirst("option").attr("data-counter"));
        assertNotNull(document.selectFirst(".cs-error-f1-choice-1"));
        assertEquals(4, result.split(java.util.regex.Pattern.quote(
            "<div class=\"help-block cs-error cs-error-f1-choice cs-error-f1-choice-0 cs-error-f1-choice-1\"></div>"), -1).length - 1);

        String email = FormsService.replaceFields("${tooltip}${settings.emailTextBefore}${settings.fieldA}",
            "form", settings, "", item, "", true, false, new HashSet<>(), prop, null);
        assertFalse(email.contains("<aside>"));
        assertTrue(email.contains(settings.getFieldA()));
        assertEquals("<b>${id}|${settings.subject}|${cs-error}|${counter}</b>|form", FormsService.replaceFields(
            "${settings.fieldA}|${formname}", "form", settings, "", null, "", false, false, null, prop, null));
    }

    /** The list and detail respect inherited page and folder permissions, including the all-folders override. */
    @ParameterizedTest
    @CsvSource(value = {
        // Latest submission page, inherited folder, inherited page, all folders, expected access
        "none,9,0,false,true", "none,0,123,false,true", "none,0,122,false,false",
        "0,9,0,false,true", "-1,0,123,false,true", "-1,0,456,false,false",
        "456,9,0,false,false", "123,9,0,false,true", "123,0,123,false,true",
        "none,0,456,true,true"
    }, nullValues = "none")
    void checksFormAccessWithAndWithoutSubmissionPage(Integer submittedDocId, int editableGroup, int editablePage,
            boolean allFolders, boolean expected) {
        String name = "Multistepform_screens~100%";
        String prefix = "%!INCLUDE(sk.iway.iwcm.components.multistep~_form.mvc.MultistepFormApp, formName=";
        String escapedName = "Multistepform~_screens~~100~%";
        String encodedQuotePattern = prefix + "&quot;" + escapedName + "&quot;%";
        String doubleQuotePattern = prefix + "\"" + escapedName + "\"%";
        String unquotedEndPattern = prefix + escapedName + ")!%";
        String unquotedPattern = prefix + escapedName + ",%";
        FormsEntity form = new FormsEntity();
        form.setFormName(name);
        form.setFormType("multistep");
        form.setDocId(-1);
        form.setDomainId(42);

        FormsRepository forms = mock(FormsRepository.class);
        FormsServiceImpl service = new FormsServiceImpl(forms, null, null, null);
        when(forms.findAllByCreateDateIsNullAndDomainId(42)).thenReturn(List.of(form));
        when(forms.findFirstByFormNameAndDomainIdAndCreateDateIsNullOrderByIdAsc(name, 42)).thenReturn(form);
        when(forms.findDocIdsByFormInclude(encodedQuotePattern, doubleQuotePattern, unquotedEndPattern, unquotedPattern))
            .thenReturn(List.of(122L, 123L));
        if (submittedDocId != null) {
            FormsEntity response = new FormsEntity();
            response.setFormName(name);
            response.setDomainId(42);
            response.setDocId(submittedDocId);
            response.setCreateDate(new Date());
            when(forms.findTopByFormNameAndDomainIdAndCreateDateNotNullOrderByCreateDateDesc(name, 42)).thenReturn(response);
        }

        Identity user = spy(new Identity());
        user.setUserId(21);
        user.setEditableGroups("");
        user.setEditablePages("");
        doReturn(true).when(user).isEnabledItem("menuWebpages");
        doReturn(false).when(user).isDisabledItem("menuFbrowser");
        user.setWritableFolders("");
        PermissionGroupBean scope = new PermissionGroupBean();
        if (editableGroup > 0) scope.setEditableGroups(Integer.toString(editableGroup));
        if (editablePage > 0) scope.setEditablePages(Integer.toString(editablePage));
        PermissionGroupBean additionalGroup = new PermissionGroupBean();
        additionalGroup.setAllEditableGroups(allFolders);
        GroupsDB groupsDB = mock(GroupsDB.class);
        when(groupsDB.expandGroupIdsToChilds(any(int[].class), eq(true)))
                .thenAnswer(call -> call.getArgument(0));
        DocDB docDB = mock(DocDB.class);
        DocDetails local = new DocDetails();
        local.setDocId(123);
        local.setGroupId(9);
        DocDetails foreign = new DocDetails();
        foreign.setDocId(122);
        foreign.setGroupId(8);
        when(docDB.getBasicDocDetails(122, false)).thenReturn(foreign);
        when(docDB.getBasicDocDetails(123, false)).thenReturn(local);
        when(groupsDB.getDomain(8)).thenReturn("other.example");
        when(groupsDB.getDomain(9)).thenReturn("local.example");

        try (var cloud = mockStatic(CloudToolsForCore.class); var groups = mockStatic(GroupsDB.class);
                var docs = mockStatic(DocDB.class); var constants = mockStatic(Constants.class);
                var mappings = mockStatic(MultigroupMappingDB.class); var permissions = mockStatic(UserGroupsDB.class)) {
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(42);
            docs.when(DocDB::getInstance).thenReturn(docDB);
            groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
            groups.when(() -> GroupsDB.isGroupEditable(user, 9)).thenCallRealMethod();
            groups.when(() -> GroupsDB.getDomainId("other.example")).thenReturn(17);
            groups.when(() -> GroupsDB.getDomainId("local.example")).thenReturn(42);
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
            constants.when(() -> Constants.getInt("systemPagesMyPages")).thenReturn(99);
            permissions.when(() -> UserGroupsDB.getPermissionGroupsFor(21)).thenReturn(List.of(scope, additionalGroup));
            LogonTools.setUserPerms(user);

            assertEquals(expected, service.getFormsList(user).contains(form));
            assertEquals(expected, service.isFormAccessible(name, user));
            int expectedLookups = !allFolders && (submittedDocId == null || submittedDocId < 1) ? 2 : 0;
            verify(forms, times(expectedLookups)).findDocIdsByFormInclude(
                encodedQuotePattern, doubleQuotePattern, unquotedEndPattern, unquotedPattern);
        }
    }

    /** With no editable embedding page, only the creator of a form with zero submissions has access. */
    @ParameterizedTest
    @CsvSource(value = {
        // Author, latest submission page, Web Pages permission, expected access
        "21,none,true,true", "22,none,true,false", "none,none,true,false", "-1,none,true,false",
        "21,-1,true,false", "22,-1,true,false", "21,456,true,false",
        "21,none,false,true", "22,none,false,false", "21,-1,false,false"
    }, nullValues = "none")
    void checksAuthorOfUnembeddedForm(Long authorId, Integer submittedDocId, boolean hasWebPagesPermission, boolean expected) {
        FormsEntity definition = new FormsEntity();
        definition.setFormName("draft");
        definition.setUserId(authorId);
        definition.setDocId(-1);
        definition.setDomainId(42);

        Identity editor = spy(new Identity());
        doReturn(hasWebPagesPermission).when(editor).isEnabledItem("menuWebpages");
        editor.setUserId(21);
        editor.setEditablePages("123");
        FormsRepository forms = mock(FormsRepository.class);
        when(forms.findAllByCreateDateIsNullAndDomainId(42)).thenReturn(List.of(definition));
        when(forms.findFirstByFormNameAndDomainIdAndCreateDateIsNullOrderByIdAsc("draft", 42)).thenReturn(definition);
        if (submittedDocId != null) {
            FormsEntity response = new FormsEntity();
            response.setFormName("draft");
            response.setDomainId(42);
            response.setCreateDate(new Date());
            response.setDocId(submittedDocId);
            response.setUserId((long) editor.getUserId());
            when(forms.findTopByFormNameAndDomainIdAndCreateDateNotNullOrderByCreateDateDesc("draft", 42)).thenReturn(response);
        }
        when(forms.countAllByFormNameAndDomainId("draft", 42)).thenReturn(submittedDocId == null ? 1 : 2);

        try (var cloud = mockStatic(CloudToolsForCore.class); var groups = mockStatic(GroupsDB.class);
                var docs = mockStatic(DocDB.class)) {
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(42);
            groups.when(GroupsDB::getInstance).thenReturn(mock(GroupsDB.class));
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            FormsServiceImpl service = new FormsServiceImpl(forms, null, null, null);
            assertEquals(expected, service.getFormsList(editor).contains(definition));
            assertEquals(expected, service.isFormAccessible("draft", editor));
            if (expected || !hasWebPagesPermission) verify(forms, times(0)).findDocIdsByFormInclude(any(), any(), any(), any());
        }
    }

    @Test
    void isFormAccessibleReturnsFalseForRestrictedUserWhenSubmittedFormDoesNotExist() {
        int domainId = 42;
        String formName = "new-form";

        FormsRepository formsRepository = mock(FormsRepository.class);
        FormsService<FormsRepository, FormsEntity> formsService = new FormsService<>(
            formsRepository,
            mock(FormSettingsRepository.class),
            mock(FormStepsRepository.class),
            mock(FormItemsRepository.class)
        );

        UserDetails user = mock(UserDetails.class);
        when(user.getEditableGroups()).thenReturn("");
        when(user.getEditablePages()).thenReturn("123");

        GroupsDB groupsDB = mock(GroupsDB.class);
        when(groupsDB.expandGroupIdsToChilds(any(int[].class), eq(true))).thenReturn(new int[0]);
        DocDB docDB = mock(DocDB.class);
        when(formsRepository.findTopByFormNameAndDomainIdAndCreateDateNotNullOrderByCreateDateDesc(formName, domainId))
            .thenReturn(null);

        try (MockedStatic<CloudToolsForCore> cloudTools = mockStatic(CloudToolsForCore.class);
                MockedStatic<GroupsDB> groups = mockStatic(GroupsDB.class);
                MockedStatic<DocDB> docs = mockStatic(DocDB.class)) {
            cloudTools.when(CloudToolsForCore::getDomainId).thenReturn(domainId);
            groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
            docs.when(DocDB::getInstance).thenReturn(docDB);

            assertFalse(formsService.isFormAccessible(formName, user));
        }

        verify(formsRepository).findTopByFormNameAndDomainIdAndCreateDateNotNullOrderByCreateDateDesc(formName, domainId);
        verifyNoInteractions(docDB);
    }
}
