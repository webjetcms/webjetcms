package sk.iway.iwcm.components.translation_keys.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.*;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyComparator;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyEntity;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.IwayProperties;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Exercises stored-key read decisions through the real controller and inherited DataTable entry points. */
class TranslationKeyReadTest {
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Long, TranslationKeyEntity> stored = new LinkedHashMap<>();
    private final Map<String, IwayProperties> bundles = new LinkedHashMap<>();
    private MockedStatic<Constants> constants;
    private MockedStatic<UsersDB> users;
    private MockedStatic<Adminlog> audit;
    private MockedStatic<SendMail> mail;
    private MockedStatic<WebjetEventPublisher> events;
    private TranslationKeyRepository repository;
    private TranslationKeyService service;
    private TranslationKeyController controller;
    private MockHttpServletRequest request;
    private Identity actor;
    private Cache cache;
    private Map<String, Date> dates;
    private Map<Long, Map<String, Object>> originalRows;
    private Map<String, String> originalBundles;

    private <T extends AutoCloseable> T keep(T resource) {
        isolation.add(resource);
        return resource;
    }

    @BeforeEach
    void isolate() throws Exception {
        // Install the pool blocker before any controller, translation or cache bootstrap.
        keep(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f064-dummy");
        constants.when(() -> Constants.getArray("languages")).thenReturn(new String[]{"sk", "en"});
        prefixes("allowed.");
        keep(mockStatic(InitServlet.class));
        keep(mockStatic(GroupsDB.class));
        keep(mockStatic(DocDB.class));
        users = keep(mockStatic(UsersDB.class));
        audit = keep(mockStatic(Adminlog.class));
        mail = keep(mockStatic(SendMail.class));
        events = keep(mockStatic(WebjetEventPublisher.class));
        var props = keep(mockStatic(Prop.class));
        props.when(() -> Prop.getInstance(anyBoolean())).thenThrow(new AssertionError("Translation reload forbidden"));
        props.when(Prop::clearMissingTexts).thenThrow(new AssertionError("Missing-cache mutation forbidden"));
        props.when(() -> Prop.deleteMissingText(anyString(), anyString())).thenThrow(new AssertionError("Missing-cache deletion forbidden"));
        var caches = keep(mockStatic(Cache.class));

        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isEnabledItem("edit_text")).thenReturn(true);
        request = new MockHttpServletRequest();
        request.setRequestURI("/admin/v9/settings/translation-keys/all");
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(actor);

        add(101, "allowed.title", "en"); add(102, "allowed.title", "sk");
        add(202, "forbidden.title", "en");
        // DB ID 1 collides with the permitted list row's synthetic ID, but belongs to B.
        add(1, "forbidden.collision", "sk");
        add(303, "allowedSibling.title", "en"); add(404, "second.title", "en");
        add(505, "allowe.title", "en");
        dates = new TreeMap<>();
        for (var entity : stored.values()) dates.put(entity.getKey(), new Date(entity.getUpdateDate().getTime()));
        cache = mock(Cache.class, call -> {
            if (call.getMethod().getName().equals("getObject")) return Collections.unmodifiableMap(dates);
            throw new AssertionError("Unexpected cache operation: " + call.getMethod().getName());
        });
        caches.when(Cache::getInstance).thenReturn(cache);
        Prop labels = mock(Prop.class);
        when(labels.getText(anyString())).thenAnswer(call -> "Dummy " + call.getArgument(0));
        props.when(Prop::getInstance).thenReturn(labels);
        for (String lng : List.of("sk", "en")) {
            IwayProperties bundle = new IwayProperties();
            IwayProperties defaults = new IwayProperties();
            for (var entity : stored.values()) {
                bundle.put(entity.getKey(), "Dummy " + lng + " " + entity.getKey());
                defaults.put(entity.getKey(), "Original " + lng + " " + entity.getKey());
            }
            bundles.put(lng, bundle);
            Prop translations = mock(Prop.class);
            when(translations.getProperties()).thenReturn(bundle);
            props.when(() -> Prop.getInstance(lng)).thenReturn(translations);
            props.when(() -> Prop.getDefaulProperties(lng, lng, null)).thenReturn(defaults);
        }

        repository = mock(TranslationKeyRepository.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("findById")) return Optional.ofNullable(copy(stored.get(call.getArgument(0))));
            if (method.equals("existsById")) return stored.containsKey(call.getArgument(0));
            throw new AssertionError("Unexpected repository operation: " + method);
        });
        service = spy(new TranslationKeyService(repository, new TranslationKeyComparator()));
        controller = spy(new TranslationKeyController(service));
        controller.setRequest(request);
        clearInvocations(service, controller);
        originalRows = snapshot();
        originalBundles = bundleSnapshot();
    }

    @AfterEach
    void release() throws Exception {
        try {
            if (originalRows != null) assertEquals(originalRows, snapshot());
            if (originalBundles != null) assertEquals(originalBundles, bundleSnapshot());
        } finally {
            for (int i = isolation.size()-1; i >= 0; i--) isolation.get(i).close();
        }
    }

    /** Both direct and inherited reads must reject B before editor fields or options can be built. */
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void deniesStoredKeyOutsidePrefixBeforeEnrichment(boolean inherited) throws Exception {
        for (long id : List.of(202L, 1L, 303L, 404L, 505L)) {
            assertNull(read(id, inherited));
            verify(controller, never()).processFromEntity(any(TranslationKeyEntity.class), eq(ProcessItemAction.GETONE), anyInt());
            verify(service, never()).getLanguageFieldCombination();
        }
    }

    /** A permitted DB row retains its identity, persisted columns and normal language-field definitions. */
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void returnsStoredFieldsAndNormalEnrichment(boolean inherited) throws Exception {
        for (long id : List.of(101L, 102L)) {
            TranslationKeyEntity result = read(id, inherited);
            TranslationKeyEntity original = stored.get(id);
            assertNotSame(original, result);
            assertEquals(original.getId(), result.getId());
            assertEquals(original.getKey(), result.getKey());
            assertEquals(original.getValue(), result.getValue());
            assertEquals(original.getLng(), result.getLng());
            assertEquals(original.getUpdateDate(), result.getUpdateDate());
            assertEquals("", result.getFieldA());
            assertNull(result.getOriginalValueA());
            var definitions = result.getEditorFields().getFieldsDefinition();
            assertEquals(20, definitions.size());
            assertEquals("Dummy language.sk", definitions.get(0).getLabel());
            assertEquals("Dummy language.en", definitions.get(1).getLabel());
            assertEquals("textarea", definitions.get(0).getType());
            assertTrue(definitions.stream().noneMatch(field -> field.getLabel() != null && field.getLabel().contains("forbidden")));
        }
    }

    /** Missing identity never reaches the repository, even if the requested DB ID exists. */
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void rejectsMissingIdentityWithoutLookup(boolean inherited) throws Exception {
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(null);
        assertNull(read(101, inherited));
        verifyNoInteractions(repository);
        verify(service, never()).getLanguageFieldCombination();
    }

    /** This controller has no entityClass create default; /-1 returns null without probing the DB. */
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void createSentinelDoesNotLookUpDatabase(boolean inherited) throws Exception {
        assertNull(read(-1, inherited));
        verifyNoInteractions(repository);
        verify(service, never()).getLanguageFieldCombination();
    }

    /** Nonexistent ordinary IDs return no response object or metadata. */
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void missingRowHasNoMetadata(boolean inherited) throws Exception {
        for (long id : List.of(999L, 0L, -2L)) assertNull(read(id, inherited));
        verify(service, never()).getLanguageFieldCombination();
    }

    static Stream<Arguments> policies() {
        return Stream.of(
            Arguments.of("allowed.", false, Set.of(101L, 102L)),
            Arguments.of("allowed", false, Set.of(101L, 102L, 303L)),
            Arguments.of("allowed.,second.", false, Set.of(101L, 102L, 404L)),
            Arguments.of("allowed.x", false, Set.of()),
            Arguments.of("unmatched.", false, Set.of()),
            Arguments.of("", false, Set.of(101L, 102L, 202L, 1L, 303L, 404L, 505L)),
            Arguments.of(null, false, Set.of(101L, 102L, 202L, 1L, 303L, 404L, 505L)),
            Arguments.of("allowed.", true, Set.of(101L, 102L, 202L, 1L, 303L, 404L, 505L))
        ).flatMap(args -> Stream.of(false, true).map(inherited -> Arguments.of(
            args.get()[0], args.get()[1], args.get()[2], inherited)));
    }

    /** Detail scope agrees with the unchanged list/search/export policy, including its literal startsWith contract. */
    @ParameterizedTest @MethodSource("policies")
    void matchesExistingReadScope(String prefix, boolean all, Set<Long> permitted, boolean inherited) throws Exception {
        prefixes(prefix);
        when(actor.isEnabledItem("prop.show_all_texts")).thenReturn(all);
        Set<String> expected = new TreeSet<>();
        for (var entry : stored.entrySet()) {
            TranslationKeyEntity result = read(entry.getKey(), inherited);
            if (permitted.contains(entry.getKey())) {
                assertNotNull(result); expected.add(entry.getValue().getKey());
            } else assertNull(result);
        }
        assertEquals(expected, new TreeSet<>(PropDB.filterByPerms(actor, new ArrayList<>(bundles.get("en").keySet()))));
        assertEquals(expected, service.getVisibleTranslationKeys(actor));
        for (boolean export : List.of(false, true)) {
            request.setParameter("export", Boolean.toString(export));
            assertPageScope(controller.getAll(PageRequest.of(0, 100)), expected);
            assertPageScope(controller.findByColumns(new HashMap<>(Map.of("sort", "key,asc")), PageRequest.of(0, 100), new TranslationKeyEntity()), expected);
        }
        audit.verify(() -> Adminlog.add(Adminlog.TYPE_FORM_EXPORT, request.getRequestURI(), -1, -1), times(2));
        audit.verifyNoMoreInteractions();
        mail.verifyNoInteractions(); events.verifyNoInteractions();
        assertNull(read(999, inherited));
    }

    /** A visible synthetic row must not authorize a different stored key with the same numeric ID. */
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void numericListIdCollisionDoesNotAuthorizeDatabaseRow(boolean inherited) throws Exception {
        var page = controller.getAll(PageRequest.of(0, 100));
        assertPageScope(page, Set.of("allowed.title"));
        TranslationKeyEntity row = page.getContent().get(0);
        assertEquals(1L, row.getId());
        assertNotEquals(101L, row.getId());
        assertNotEquals(102L, row.getId());
        assertEquals("forbidden.collision", stored.get(row.getId()).getKey());
        assertNull(read(row.getId(), inherited));
        assertEquals("allowed.title", read(101, inherited).getKey());
        request.setParameter("keyPrefix", "forbidden");
        assertPageScope(controller.findByColumns(new HashMap<>(Map.of("keyPrefix", "forbidden", "sort", "key,asc")), PageRequest.of(0, 100), new TranslationKeyEntity()), Set.of());
    }

    private TranslationKeyEntity read(long id, boolean inherited) throws Exception {
        var before = snapshot();
        Map<String, String> beforeBundles = bundleSnapshot();
        var beforeDates = dateSnapshot();
        TranslationKeyEntity result = inherited ? controller.getOne(id) : controller.getOneItem(id);
        assertEquals(before, snapshot());
        assertEquals(beforeBundles, bundleSnapshot());
        assertEquals(beforeDates, dateSnapshot());
        mail.verifyNoInteractions(); events.verifyNoInteractions();
        audit.verifyNoMoreInteractions();
        return result;
    }

    private void assertPageScope(Page<TranslationKeyEntity> page, Set<String> expected) throws Exception {
        assertEquals(expected, new TreeSet<>(page.getContent().stream().map(TranslationKeyEntity::getKey).toList()));
        assertEquals(expected.size(), page.getTotalElements());
        var metadata = (DatatablePageImpl<TranslationKeyEntity>) page;
        assertNull(metadata.getOptions()); assertNull(metadata.getSummary()); assertNull(metadata.getRedirect());
        for (var row : page.getContent()) {
            assertNotNull(row.getEditorFields());
            assertEquals("Dummy sk " + row.getKey(), row.getFieldA());
            assertEquals("Original en " + row.getKey(), row.getOriginalValueB());
        }
        assertTrue(stored.values().stream().allMatch(entity -> entity.getEditorFields() == null));
        verify(cache, atLeast(0)).getObject("TranslationKeyService.updateDateMap");
        verifyNoMoreInteractions(cache);
    }

    private void prefixes(String value) {
        constants.when(() -> Constants.getStringExecuteMacro("propertiesEnabledKeys")).thenReturn(value);
    }

    private void add(long id, String key, String lng) {
        TranslationKeyEntity entity = new TranslationKeyEntity();
        entity.setId(id); entity.setKey(key); entity.setLng(lng);
        entity.setValue("Dummy stored " + id); entity.setUpdateDate(new Date(1700000000000L + id * 1000));
        stored.put(id, entity);
    }

    private TranslationKeyEntity copy(TranslationKeyEntity original) {
        if (original == null) return null;
        TranslationKeyEntity entity = new TranslationKeyEntity();
        entity.setId(original.getId()); entity.setKey(original.getKey()); entity.setLng(original.getLng());
        entity.setValue(original.getValue()); entity.setUpdateDate(new Date(original.getUpdateDate().getTime()));
        return entity;
    }

    private Map<Long, Map<String, Object>> snapshot() throws Exception {
        Map<Long, Map<String, Object>> snapshot = new TreeMap<>();
        for (var entry : stored.entrySet()) {
            Map<String, Object> fields = new TreeMap<>();
            for (var field : TranslationKeyEntity.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                Object value = field.get(entry.getValue());
                fields.put(field.getName(), value instanceof Date date ? date.getTime() : value);
            }
            snapshot.put(entry.getKey(), fields);
        }
        return snapshot;
    }

    private Map<String, String> bundleSnapshot() {
        Map<String, String> snapshot = new TreeMap<>();
        bundles.forEach((lng, bundle) -> bundle.forEach((key, value) -> snapshot.put(lng + ":" + key, value)));
        return snapshot;
    }

    private Map<String, Long> dateSnapshot() {
        Map<String, Long> snapshot = new TreeMap<>();
        dates.forEach((key, date) -> snapshot.put(key, date.getTime()));
        return snapshot;
    }
}
