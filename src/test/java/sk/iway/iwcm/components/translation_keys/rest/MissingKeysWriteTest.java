package sk.iway.iwcm.components.translation_keys.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.components.translation_keys.jpa.MissingKeysDto;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyEntity;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.events.DatatableEvent;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Tests payload-key authorization before effects through real missing-key edit and Editor dispatch. */
class MissingKeysWriteTest {
    private static final String ERROR = "Dummy translation key permission denied";
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Long, TranslationKeyEntity> stored = new LinkedHashMap<>();
    private final ConcurrentHashMap<String, Set<MissingKeysDto>> missing = new ConcurrentHashMap<>();
    private final List<String> effects = new ArrayList<>();
    private final List<DatatableEvent<?>> published = new ArrayList<>();
    private Field cacheField;
    private Object previousCache;
    private MockedStatic<Constants> constants;
    private MockedStatic<UsersDB> users;
    private MockedStatic<Adminlog> audit;
    private MockedStatic<SendMail> mail;
    private MockedStatic<WebjetEventPublisher> events;
    private TranslationKeyRepository repository;
    private TranslationKeyService service;
    private MissingKeysRestController controller;
    private MockHttpServletRequest request;
    private Identity actor;
    private boolean writeAllowed;

    private <T extends AutoCloseable> T keep(T resource) {
        isolation.add(resource);
        return resource;
    }

    @BeforeEach
    void isolate() throws Exception {
        // This must precede all controller, service, cache and identity bootstrap.
        keep(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f067-dummy");
        constants.when(() -> Constants.getArray("languages")).thenReturn(new String[]{"sk", "en"});
        prefixes("allowed.");
        keep(mockStatic(InitServlet.class));
        keep(mockStatic(GroupsDB.class));
        keep(mockStatic(DocDB.class));
        users = keep(mockStatic(UsersDB.class));
        audit = keep(mockStatic(Adminlog.class));
        mail = keep(mockStatic(SendMail.class));
        keep(mockStatic(FileIndexerTools.class, call -> {
            throw new AssertionError("Unexpected index entry: " + call.getMethod().getName());
        }));
        keep(mockStatic(Cache.class, call -> {
            throw new AssertionError("Unexpected cache entry: " + call.getMethod().getName());
        }));
        events = keep(mockStatic(WebjetEventPublisher.class, call -> {
            assertTrue(writeAllowed, "Forbidden write reached event entry");
            DatatableEvent<?> event = call.getArgument(0);
            published.add(event);
            effects.add(event.getEventType().name());
            return null;
        }));
        Prop labels = mock(Prop.class);
        when(labels.getText(anyString())).thenReturn(ERROR);
        keep(mockStatic(Prop.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("getMissingTexts")) return call.callRealMethod();
            if (method.equals("getInstance")) {
                if (call.getMethod().getParameterCount() == 1 && call.getMethod().getParameterTypes()[0] == boolean.class) {
                    assertTrue(writeAllowed, "Forbidden write reached reload entry");
                    assertEquals(Boolean.TRUE, call.getArgument(0));
                    effects.add("reload");
                }
                return labels;
            }
            if (method.equals("deleteMissingText")) {
                assertTrue(writeAllowed, "Forbidden write reached missing-cache deletion");
                effects.add("delete:" + call.getArgument(0) + ":" + call.getArgument(1));
                return call.callRealMethod();
            }
            throw new AssertionError("Unexpected Prop entry: " + method);
        }));
        keep(mockStatic(PropDB.class, call -> {
            String method = call.getMethod().getName();
            if (Set.of("canEdit", "isKeyVisibleToUser", "filterByPerms").contains(method)) return call.callRealMethod();
            throw new AssertionError("Unexpected PropDB entry (including sanitization): " + method);
        }));

        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isEnabledItem("edit_text")).thenReturn(true);
        request = new MockHttpServletRequest();
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(actor);

        cacheField = Prop.class.getDeclaredField("missingTexts");
        cacheField.setAccessible(true);
        previousCache = cacheField.get(null);
        cacheField.set(null, missing);
        for (String lng : List.of("sk", "en", "de")) {
            Set<MissingKeysDto> rows = new LinkedHashSet<>();
            for (String key : List.of("allowed.title", "forbidden.title", "forbidden.collision", "allowedSibling.title", "second.title")) {
                MissingKeysDto row = payload(key, lng);
                row.setId(800L + rows.size());
                row.setTranslation("Original missing " + lng + " " + key);
                rows.add(row);
            }
            missing.put(lng, rows);
        }
        add(101, "allowed.title", "sk"); add(102, "allowed.title", "en");
        add(201, "forbidden.title", "sk"); add(202, "forbidden.title", "en");
        // Both possible synthetic A list IDs collide with stored B translation rows.
        add(1, "forbidden.collision", "sk"); add(2, "forbidden.collision", "en");
        add(301, "second.title", "sk"); add(302, "allowedSibling.title", "en");
        add(999, "untouched.title", "de");
        repository = mock(TranslationKeyRepository.class, call -> {
            assertTrue(writeAllowed, "Forbidden write reached repository entry");
            String method = call.getMethod().getName();
            if (method.equals("findByKeyAndLng")) {
                String key = call.getArgument(0), lng = call.getArgument(1);
                effects.add("lookup:" + key + ":" + lng);
                return stored.values().stream().filter(row -> key.equals(row.getKey()) && lng.equals(row.getLng()))
                    .findFirst().orElse(null);
            }
            if (method.equals("save")) {
                TranslationKeyEntity row = call.getArgument(0);
                effects.add("save:" + row.getKey() + ":" + row.getLng());
                if (row.getId() == null) row.setId(1000L);
                stored.put(row.getId(), row);
                return row;
            }
            throw new AssertionError("Unexpected repository entry: " + method);
        });
        service = spy(new TranslationKeyService(repository, null));
        controller = new MissingKeysRestController(service);
        controller.setRequest(request);
        controller.setValidator(mock(Validator.class));
        controller.setForceReload(false);
        clearInvocations(service);
    }

    @AfterEach
    void release() throws Exception {
        try {
            if (audit != null) {
                audit.verifyNoInteractions();
                mail.verifyNoInteractions();
            }
        } finally {
            if (controller != null) controller.setForceReload(false);
            if (cacheField != null) cacheField.set(null, previousCache);
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        }
    }

    static Stream<Arguments> entries() {
        return Stream.of(0, 1, 2).flatMap(mode -> Stream.of("sk", "en").map(lng -> Arguments.of(mode, lng)));
    }

    /** Module permission, language and permitted synthetic or DB IDs cannot authorize a forbidden payload key. */
    @ParameterizedTest @MethodSource("entries")
    void deniesForbiddenPayloadBeforeEveryEffect(int mode, String lng) throws Exception {
        MissingKeysDto allowed = controller.getAllItems(PageRequest.of(0, 100)).stream()
            .filter(row -> row.getKey().equals("allowed.title") && row.getLanguage().equals(lng)).findFirst().orElseThrow();
        for (String key : List.of("forbidden.title", "forbidden.collision")) {
            for (long id : List.of(101L, allowed.getId(), 777L)) {
                MissingKeysDto forged = payload(key, lng);
                forged.setId(allowed.getId());
                deny(mode, id, forged);
            }
        }
    }

    /** Both updates and new translations retain the original raw-value, reload and missing-cache deletion contract. */
    @ParameterizedTest @MethodSource("entries")
    void permitsAllowedExistingAndNewKeys(int mode, String lng) throws Exception {
        permit(mode, "allowed.title", lng);
        // No missing-cache membership is required; the language set exists but has no such key.
        permit(mode, "allowed.notInMissingCache", lng);
    }

    static Stream<Arguments> policies() {
        return Stream.of(
            Arguments.of("allowed", "allowedSibling.title", false, true),
            Arguments.of("allowed.", "allowedSibling.title", false, false),
            Arguments.of("allowed.title", "allowed.title", false, true),
            Arguments.of("allowed.titleX", "allowed.title", false, false),
            Arguments.of("Allowed.", "allowed.title", false, false),
            Arguments.of("allowed.,second.", "second.title", false, true),
            Arguments.of("allowed.,second.", "forbidden.title", false, false),
            Arguments.of("allowed.", "forbidden.title", true, true),
            Arguments.of("", "forbidden.title", false, true),
            Arguments.of(null, "forbidden.title", false, true)
        ).flatMap(args -> entries().map(entry -> Arguments.of(args.get()[0], args.get()[1], args.get()[2],
            args.get()[3], entry.get()[0], entry.get()[1])));
    }

    /** Write prefixes remain literal startsWith; show-all and the historical empty configuration remain allowed. */
    @ParameterizedTest @MethodSource("policies")
    void preservesPrefixAndGlobalPolicies(String prefix, String key, boolean showAll, boolean permitted, int mode, String lng) throws Exception {
        prefixes(prefix);
        when(actor.isEnabledItem("prop.show_all_texts")).thenReturn(showAll);
        if (permitted) permit(mode, key, lng);
        else deny(mode, 101, payload(key, lng));
    }

    /** A missing identity cannot save even under an otherwise unrestricted configuration. */
    @ParameterizedTest @MethodSource("entries")
    void rejectsMissingIdentity(int mode, String lng) throws Exception {
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(null);
        for (String prefix : Arrays.asList("allowed.", "", null)) {
            prefixes(prefix);
            deny(mode, 101, payload("allowed.title", lng));
        }
    }

    /** A new request must not inherit the previous user's show-all authorization. */
    @ParameterizedTest @MethodSource("entries")
    void reevaluatesPermissionsForEveryWrite(int mode, String lng) throws Exception {
        when(actor.isEnabledItem("prop.show_all_texts")).thenReturn(true);
        permit(mode, "forbidden.title", lng);
        when(actor.isEnabledItem("prop.show_all_texts")).thenReturn(false);
        clearInvocations(repository, service);
        events.clearInvocations();
        effects.clear(); published.clear();
        controller.setForceReload(false);
        deny(mode, 101, payload("forbidden.title", lng));
    }

    /** Records the known read/write policy difference without changing ordinary translation editing. */
    @ParameterizedTest @ValueSource(strings = {"", "allowed."})
    void comparesActualReadAndWritePolicy(String prefix) {
        prefixes(prefix);
        assertFalse(PropDB.canEdit(actor, "forbidden.title"));
        assertEquals(prefix.isEmpty() ? List.of("forbidden.title") : List.of(),
            PropDB.filterByPerms(actor, List.of("forbidden.title")));
    }

    private void deny(int mode, long pathId, MissingKeysDto payload) throws Exception {
        writeAllowed = false;
        var beforeRows = rowSnapshot();
        var beforeMissing = missingSnapshot();
        var beforePayload = fields(payload);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> write(mode, pathId, payload));
        assertEquals(ERROR, error.getMessage());
        assertEquals(beforeRows, rowSnapshot(), "All dummy translation fields must remain unchanged");
        assertEquals(beforeMissing, missingSnapshot(), "Every language's entire missing cache must remain unchanged");
        assertEquals(beforePayload, fields(payload));
        verifyNoInteractions(repository, service);
        events.verifyNoInteractions();
        assertTrue(effects.isEmpty());
        assertFalse(controller.isForceReload());
    }

    private void permit(int mode, String key, String lng) throws Exception {
        writeAllowed = true;
        effects.clear(); published.clear();
        clearInvocations(repository, service);
        controller.setForceReload(false);
        var beforeRows = rowSnapshot();
        var beforeMissing = missingSnapshot();
        MissingKeysDto input = payload(key, lng);
        var beforePayload = fields(input);
        long started = System.currentTimeMillis();
        write(mode, 101, input);
        TranslationKeyEntity saved = stored.values().stream()
            .filter(row -> key.equals(row.getKey()) && lng.equals(row.getLng())).findFirst().orElseThrow();
        assertEquals(input.getTranslation(), saved.getValue());
        assertEquals(key, saved.getKey()); assertEquals(lng, saved.getLng());
        assertTrue(saved.getUpdateDate().getTime() >= started && saved.getUpdateDate().getTime() <= System.currentTimeMillis());
        verify(service).saveTranslation(key, input.getTranslation(), lng);
        verifyNoMoreInteractions(service);
        verify(repository).findByKeyAndLng(key, lng);
        verify(repository).save(same(saved));
        verifyNoMoreInteractions(repository);
        List<String> expected = new ArrayList<>();
        if (mode != 0) expected.add("BEFORE_SAVE");
        expected.addAll(List.of("lookup:" + key + ":" + lng, "save:" + key + ":" + lng, "reload", "delete:" + key + ":" + lng));
        if (mode != 0) expected.add("AFTER_SAVE");
        assertEquals(expected, effects);
        assertEquals(mode == 0 ? 0 : 2, published.size());
        for (var event : published) assertSame(input, event.getSource());
        assertTrue(controller.isForceReload());
        assertEquals(beforePayload, fields(input));
        Map<Long, Map<String, Object>> expectedRows = new TreeMap<>(beforeRows);
        Map<String, Object> expectedSaved = new TreeMap<>(beforeRows.getOrDefault(saved.getId(), fields(new TranslationKeyEntity())));
        expectedSaved.put("id", saved.getId()); expectedSaved.put("key", key); expectedSaved.put("lng", lng);
        expectedSaved.put("value", input.getTranslation()); expectedSaved.put("updateDate", saved.getUpdateDate().getTime());
        expectedRows.put(saved.getId(), expectedSaved);
        assertEquals(expectedRows, rowSnapshot());
        var expectedMissing = new TreeMap<>(beforeMissing);
        expectedMissing.remove(lng + ":" + key);
        assertEquals(expectedMissing, missingSnapshot());
    }

    private void write(int mode, long id, MissingKeysDto input) {
        if (mode == 0) {
            assertSame(input, controller.editItem(input, id));
        } else if (mode == 1) {
            request.setRequestURI("/admin/v9/settings/missing-keys/edit/" + id);
            assertSame(input, controller.edit(id, input).getBody());
        } else {
            request.setRequestURI("/admin/v9/settings/missing-keys/editor");
            DatatableRequest<Long, MissingKeysDto> update = new DatatableRequest<>();
            update.setAction("edit"); update.setData(Map.of(id, input));
            assertNull(update.getUpdateByColumn());
            var response = controller.handleEditor(request, update).getBody();
            assertEquals(List.of(input), response.getData());
            assertTrue(response.getForceReload());
        }
    }

    private void prefixes(String value) {
        constants.when(() -> Constants.getStringExecuteMacro("propertiesEnabledKeys")).thenReturn(value);
    }

    private MissingKeysDto payload(String key, String lng) {
        MissingKeysDto dto = new MissingKeysDto(key, new Date(1700000000000L), lng, "https://dummy.invalid/" + key);
        dto.setId(1L);
        dto.setTranslation("Dummy <b>raw</b> value " + lng);
        return dto;
    }

    private void add(long id, String key, String lng) {
        TranslationKeyEntity row = new TranslationKeyEntity();
        row.setId(id); row.setKey(key); row.setLng(lng);
        row.setValue("Original " + lng + " " + key); row.setUpdateDate(new Date(1600000000000L));
        row.setFieldA("Untouched field A " + id); row.setOriginalValueB("Untouched original B " + id);
        stored.put(id, row);
    }

    private Map<Long, Map<String, Object>> rowSnapshot() throws Exception {
        Map<Long, Map<String, Object>> snapshot = new TreeMap<>();
        for (var entry : stored.entrySet()) snapshot.put(entry.getKey(), fields(entry.getValue()));
        return snapshot;
    }

    private Map<String, Map<String, Object>> missingSnapshot() throws Exception {
        Map<String, Map<String, Object>> snapshot = new TreeMap<>();
        for (var language : missing.entrySet()) {
            for (var row : language.getValue()) snapshot.put(language.getKey() + ":" + row.getKey(), fields(row));
        }
        return snapshot;
    }

    private Map<String, Object> fields(Object object) throws Exception {
        Map<String, Object> values = new TreeMap<>();
        for (Field field : object.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) continue;
            field.setAccessible(true);
            Object value = field.get(object);
            values.put(field.getName(), value instanceof Date date ? date.getTime() : value);
        }
        return values;
    }
}
