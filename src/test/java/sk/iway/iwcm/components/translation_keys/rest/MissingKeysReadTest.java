package sk.iway.iwcm.components.translation_keys.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.Answers;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.components.translation_keys.jpa.MissingKeysDto;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyComparator;
import sk.iway.iwcm.components.translation_keys.jpa.TranslationKeyRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.IwayProperties;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Exercises missing-cache reads through the real controller, inherited list/export and read policy. */
class MissingKeysReadTest {
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final ConcurrentHashMap<String, Set<MissingKeysDto>> missing = new ConcurrentHashMap<>();
    private final Map<String, IwayProperties> bundles = new LinkedHashMap<>();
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
    private Identity restricted;
    private Identity unrestricted;
    private String[] languages;
    private Map<String, List<Map<String, Object>>> before;
    private Map<String, Map<String, String>> beforeBundles;
    private int exports;

    private <T extends AutoCloseable> T keep(T resource) {
        isolation.add(resource);
        return resource;
    }

    @BeforeEach
    void isolate() throws Exception {
        // Block every default pool before any translation, user or controller bootstrap.
        keep(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f066-dummy");
        prefixes("allowed.");
        configureLanguages(true);
        keep(mockStatic(InitServlet.class));
        keep(mockStatic(GroupsDB.class));
        keep(mockStatic(DocDB.class));
        keep(mockStatic(FileIndexerTools.class, call -> {
            throw new AssertionError("Unexpected index operation: " + call.getMethod().getName());
        }));
        users = keep(mockStatic(UsersDB.class));
        audit = keep(mockStatic(Adminlog.class));
        mail = keep(mockStatic(SendMail.class));
        events = keep(mockStatic(WebjetEventPublisher.class));
        var props = keep(mockStatic(Prop.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("getMissingTexts")) return call.callRealMethod();
            if (method.equals("getInstance") && call.getMethod().getParameterCount() == 1
                    && call.getMethod().getParameterTypes()[0] == boolean.class)
                throw new AssertionError("Translation reload forbidden");
            if (method.equals("getInstance") || method.equals("getDefaulProperties"))
                return Answers.RETURNS_DEFAULTS.answer(call);
            throw new AssertionError("Unexpected Prop operation: " + method);
        }));
        keep(mockStatic(PropDB.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("filterByPerms") || method.equals("isKeyVisibleToUser")) return call.callRealMethod();
            throw new AssertionError("Unexpected PropDB operation: " + method);
        }));
        var caches = keep(mockStatic(Cache.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return null;
            throw new AssertionError("Unexpected static cache operation: " + call.getMethod().getName());
        }));
        Cache cache = mock(Cache.class, call -> {
            if (call.getMethod().getName().equals("getObject")
                    && "TranslationKeyService.updateDateMap".equals(call.getArgument(0))) return Map.of();
            throw new AssertionError("Unexpected cache operation: " + call.getMethod().getName());
        });
        caches.when(Cache::getInstance).thenReturn(cache);

        restricted = actor(42, false);
        unrestricted = actor(43, true);
        request = new MockHttpServletRequest();
        request.setRequestURI("/admin/v9/settings/missing-keys/all");
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(restricted);

        // Only this fresh JVM's dummy map is installed; neither production bootstrap nor cache mutators run.
        cacheField = Prop.class.getDeclaredField("missingTexts");
        cacheField.setAccessible(true);
        previousCache = cacheField.get(null);
        cacheField.set(null, missing);
        for (String lng : List.of("sk", "en", "de")) {
            Set<MissingKeysDto> rows = new LinkedHashSet<>();
            for (String key : List.of("forbidden.title", "allowed.title", "allowedSibling.title", "second.title", "allowe.title")) {
                MissingKeysDto row = new MissingKeysDto(key, new Date(1700000000000L + rows.size() * 1000), lng,
                    "https://dummy.invalid/" + lng + "/" + key + "?dummy=1");
                row.setTranslation("Dummy " + lng + " " + key);
                rows.add(row);
            }
            missing.put(lng, Collections.unmodifiableSet(rows));
            IwayProperties bundle = new IwayProperties();
            IwayProperties defaults = new IwayProperties();
            for (MissingKeysDto row : rows) {
                bundle.put(row.getKey(), "Dummy " + row.getKey());
                defaults.put(row.getKey(), "Original " + row.getKey());
            }
            bundles.put(lng, bundle);
            Prop translations = mock(Prop.class);
            when(translations.getProperties()).thenReturn(bundle);
            props.when(() -> Prop.getInstance(lng)).thenReturn(translations);
            props.when(() -> Prop.getDefaulProperties(lng, lng, null)).thenReturn(defaults);
        }
        Prop labels = mock(Prop.class);
        when(labels.getText(anyString())).thenAnswer(call -> "Dummy " + call.getArgument(0));
        props.when(Prop::getInstance).thenReturn(labels);
        repository = mock(TranslationKeyRepository.class, call -> {
            throw new AssertionError("Unexpected repository operation: " + call.getMethod().getName());
        });
        service = new TranslationKeyService(repository, new TranslationKeyComparator());
        controller = new MissingKeysRestController(service);
        controller.setRequest(request);
        checkpoint();
    }

    @AfterEach
    void release() throws Exception {
        try {
            if (before != null) unchanged();
            if (audit != null) {
                audit.verify(() -> Adminlog.add(Adminlog.TYPE_FORM_EXPORT, request.getRequestURI(), -1, -1), times(exports));
                audit.verifyNoMoreInteractions();
                mail.verifyNoInteractions(); events.verifyNoInteractions();
                verifyNoInteractions(repository);
            }
        } finally {
            if (cacheField != null) cacheField.set(null, previousCache);
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        }
    }

    static Stream<Arguments> policies() {
        return Stream.of(
            Arguments.of("allowed.", false, Set.of("allowed.title")),
            Arguments.of("allowed", false, Set.of("allowed.title", "allowedSibling.title")),
            Arguments.of("allowed.title", false, Set.of("allowed.title")),
            Arguments.of("allowed.titleX", false, Set.of()),
            Arguments.of("allowed.,second.", false, Set.of("allowed.title", "second.title")),
            Arguments.of("unmatched.", false, Set.of()),
            Arguments.of("", false, allKeys()),
            Arguments.of(null, false, allKeys()),
            Arguments.of("allowed.", true, allKeys())
        );
    }

    /** Direct, inherited and export reads agree with the normal translation list in one or several languages. */
    @ParameterizedTest @MethodSource("policies")
    void matchesTranslationReadScope(String prefix, boolean showAll, Set<String> expected) throws Exception {
        configureLanguages(true);
        prefixes(prefix);
        when(restricted.isEnabledItem("prop.show_all_texts")).thenReturn(showAll);
        assertPage(read(0), expected);
        assertEquals(expected, service.getVisibleTranslationKeys(restricted));
        var list = service.getTranslationKeys(request, PageRequest.of(0, 100));
        assertEquals(expected, new TreeSet<>(list.getContent().stream().map(row -> row.getKey()).toList()));
        assertEquals(expected.size(), list.getTotalElements());
        assertEquals(expected, new TreeSet<>(PropDB.filterByPerms(restricted, new ArrayList<>(allKeys()))));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void inheritedListAndExportApplyThePrefix(int mode) throws Exception {
        configureLanguages(false);
        assertPage(read(mode), Set.of("allowed.title"));
    }

    /** Entirely forbidden and empty caches return zero counts and only globally configured language options. */
    @ParameterizedTest @ValueSource(ints = {0, 1, 2})
    void allForbiddenAndEmptyCachesHaveNoRowMetadata(int mode) throws Exception {
        for (String lng : missing.keySet())
            missing.put(lng, Collections.unmodifiableSet(new LinkedHashSet<>(missing.get(lng).stream()
                .filter(row -> row.getKey().startsWith("forbidden.")).toList())));
        checkpoint();
        assertPage(read(mode), Set.of());
        for (String lng : missing.keySet()) missing.put(lng, Set.of());
        checkpoint();
        assertPage(read(mode), Set.of());
    }

    /** Identity is required even when the prefix configuration would otherwise allow all rows. */
    @ParameterizedTest @ValueSource(ints = {0, 1, 2})
    void missingIdentityCannotReadCache(int mode) throws Exception {
        prefixes("");
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(null);
        assertPage(read(mode), Set.of());
    }

    /** A broad and restricted user may read in either order without changing any cached DTO or collection. */
    @ParameterizedTest @ValueSource(ints = {0, 1, 2})
    void sharedCacheSurvivesBothUserOrdersAndResponseChanges(int mode) throws Exception {
        for (List<Identity> order : List.of(List.of(restricted, unrestricted), List.of(unrestricted, restricted))) {
            for (Identity actor : order) {
                users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(actor);
                DatatablePageImpl<MissingKeysDto> result = read(mode);
                assertPage(result, actor == restricted ? Set.of("allowed.title") : allKeys());
                MissingKeysDto response = result.getContent().get(0);
                response.setId(999L); response.setKey("response.only"); response.setLanguage("response");
                response.setUrlAddress("response"); response.setTranslation("response");
                response.getLastMissing().setTime(1);
                unchanged();
            }
        }
    }

    /** The existing empty-key helper exception is preserved without adopting write or segment-search policy. */
    @ParameterizedTest @ValueSource(ints = {0, 1, 2})
    void preservesExistingEmptyKeyReadException(int mode) throws Exception {
        MissingKeysDto emptyKey = new MissingKeysDto("", null, "en", "https://dummy.invalid/empty");
        missing.put("en", Collections.unmodifiableSet(new LinkedHashSet<>(List.of(emptyKey))));
        missing.put("sk", Set.of());
        checkpoint();
        assertPage(read(mode), Set.of(""));
    }

    private DatatablePageImpl<MissingKeysDto> read(int mode) throws Exception {
        request.setParameter("export", Boolean.toString(mode == 2));
        if (mode == 2) exports++;
        Page<MissingKeysDto> result = mode == 0 ? controller.getAllItems(PageRequest.of(0, 1))
            : controller.getAll(PageRequest.of(0, 1));
        unchanged();
        return (DatatablePageImpl<MissingKeysDto>) result;
    }

    private void assertPage(DatatablePageImpl<MissingKeysDto> page, Set<String> expected) {
        List<MissingKeysDto> expectedRows = Prop.getMissingTexts().stream().filter(row -> expected.contains(row.getKey())).toList();
        assertEquals(expectedRows.size(), page.getTotalElements());
        assertEquals(expectedRows.size(), page.getNumberOfElements());
        assertEquals(expectedRows.size(), page.getContent().size());
        assertEquals(expectedRows.isEmpty() ? 0 : 1, page.getTotalPages());
        assertEquals(Math.max(1, expectedRows.size()), page.getSize());
        assertEquals(0, page.getNumber());
        assertTrue(page.isFirst()); assertTrue(page.isLast());
        assertFalse(page.hasNext()); assertFalse(page.hasPrevious());
        Set<MissingKeysDto> unmatched = new HashSet<>(expectedRows);
        long id = 1;
        for (MissingKeysDto row : page.getContent()) {
            MissingKeysDto source = unmatched.stream().filter(original -> Objects.equals(original.getKey(), row.getKey())
                && Objects.equals(original.getLanguage(), row.getLanguage())).findFirst().orElseThrow();
            unmatched.remove(source);
            assertNotSame(source, row);
            assertEquals(id++, row.getId());
            assertEquals(source.getLastMissing(), row.getLastMissing());
            if (source.getLastMissing() != null) assertNotSame(source.getLastMissing(), row.getLastMissing());
            assertEquals(source.getUrlAddress(), row.getUrlAddress());
            assertEquals(source.getTranslation(), row.getTranslation());
        }
        assertTrue(unmatched.isEmpty());
        assertEquals(Set.of("language"), page.getOptions().keySet());
        var options = page.getOptions().get("language");
        assertEquals(Arrays.asList(languages), options.stream().map(option -> option.getValue()).toList());
        for (var option : options) {
            assertEquals("Dummy language." + option.getValue(), option.getLabel());
            assertEquals(false, option.getOriginal());
        }
        assertNull(page.getSummary()); assertNull(page.getRedirect());
        assertTrue(page.getNotify() == null || page.getNotify().isEmpty());
    }

    private Identity actor(int id, boolean all) {
        Identity actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(id);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isEnabledItem("edit_text")).thenReturn(true);
        when(actor.isEnabledItem("prop.show_all_texts")).thenReturn(all);
        return actor;
    }

    private static Set<String> allKeys() {
        return Set.of("forbidden.title", "allowed.title", "allowedSibling.title", "second.title", "allowe.title");
    }

    private void prefixes(String value) {
        constants.when(() -> Constants.getStringExecuteMacro("propertiesEnabledKeys")).thenReturn(value);
    }

    private void configureLanguages(boolean multi) {
        languages = multi ? new String[]{"sk", "en"} : new String[]{"en"};
        constants.when(() -> Constants.getArray("languages")).thenReturn(languages);
    }

    private void checkpoint() throws Exception {
        before = snapshot();
        beforeBundles = bundleSnapshot();
    }

    private void unchanged() throws Exception {
        assertSame(missing, cacheField.get(null));
        assertEquals(before, snapshot());
        assertEquals(beforeBundles, bundleSnapshot());
        for (String lng : missing.keySet()) assertSame(missing.get(lng), Prop.getMissingTexts(lng));
        assertNull(Prop.getMissingTexts("absent"));
    }

    private Map<String, List<Map<String, Object>>> snapshot() throws Exception {
        Map<String, List<Map<String, Object>>> result = new TreeMap<>();
        for (var entry : missing.entrySet()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (MissingKeysDto row : entry.getValue()) {
                Map<String, Object> fields = new TreeMap<>();
                for (Field field : MissingKeysDto.class.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers())) continue;
                    field.setAccessible(true);
                    Object value = field.get(row);
                    fields.put(field.getName(), value instanceof Date date ? date.getTime() : value);
                }
                fields.put("fixtureIdentity", row);
                rows.add(fields);
            }
            result.put(entry.getKey(), rows);
        }
        return result;
    }

    private Map<String, Map<String, String>> bundleSnapshot() {
        Map<String, Map<String, String>> result = new TreeMap<>();
        for (var entry : bundles.entrySet()) result.put(entry.getKey(), new TreeMap<>(entry.getValue()));
        return result;
    }
}
