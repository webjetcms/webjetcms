package sk.iway.iwcm.components.configuration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.validation.Validator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor.SpecificationFluentQuery;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import sk.iway.iwcm.*;
import sk.iway.iwcm.components.configuration.model.ConfPreparedEntity;
import sk.iway.iwcm.components.configuration.model.ConfPreparedRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.spring.services.WebjetSecurityService;
import sk.iway.iwcm.users.UsersDB;

/** Real controller and inherited DataTable reads, with isolated identity, bootstrap and side effects. */
class ConfigurationPreparedReadTest {
    private final List<AutoCloseable> isolation = new ArrayList<>();
    protected final Map<Long, ConfPreparedEntity> rows = new LinkedHashMap<>();
    protected ConfPreparedRepository repository;
    protected ConfigurationPreparedController controller;
    private MockHttpServletRequest request;
    private MockedStatic<Constants> constants;
    private MockedStatic<UsersDB> users;
    private MockedStatic<Adminlog> audit;
    protected Identity actor;
    private String prefix = "allowed.";
    private int exports;
    private Map<Long, Map<String, Object>> before;
    private final Map<String, String> effective = new LinkedHashMap<>();
    private Map<String, String> beforeEffective;

    private <T extends AutoCloseable> T keep(T item) {
        isolation.add(item);
        return item;
    }

    @BeforeEach
    void isolate() throws Exception {
        // This must precede every bootstrap, repository factory and controller construction.
        keep(mockStatic(DBPool.class, call -> { throw new AssertionError("Default pool forbidden: " + call.getMethod()); }));
        constants = keep(mockStatic(Constants.class, call -> {
            return switch (call.getMethod().getName()) {
                case "getStringExecuteMacro" -> prefix;
                case "getString" -> effective.getOrDefault(call.getArgument(0), "");
                case "getBoolean" -> false;
                case "getInt" -> 0;
                case "getInstallName" -> "f036-dummy";
                default -> throw new AssertionError("Unexpected Constants operation: " + call.getMethod());
            };
        }));
        Modules modules = mock(Modules.class);
        when(modules.isAllowedForDomain("menuConfig")).thenReturn(true);
        keep(mockStatic(Modules.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return modules;
            throw new AssertionError("Unexpected Modules operation: " + call.getMethod());
        }));
        keep(mockStatic(InitServlet.class));
        keep(mockStatic(GroupsDB.class, call -> { throw new AssertionError("Groups bootstrap forbidden"); }));
        keep(mockStatic(DocDB.class, call -> { throw new AssertionError("Docs bootstrap forbidden"); }));
        users = keep(mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return actor;
            throw new AssertionError("User lookup forbidden: " + call.getMethod());
        }));
        keep(mockStatic(Prop.class, call -> { throw new AssertionError("Prop bootstrap/reload forbidden"); }));
        keep(mockStatic(PropDB.class, call -> { throw new AssertionError("PropDB forbidden"); }));
        keep(mockStatic(ConfDB.class, call -> {
            if (Set.of("isKeyVisibleToUser", "canViewAllKeys", "filterByPerms", "filterConfDetailsByPerms").contains(call.getMethod().getName()))
                return call.callRealMethod();
            throw new AssertionError("Configuration mutation/bootstrap forbidden: " + call.getMethod());
        }));
        keep(mockStatic(Cache.class, call -> { throw new AssertionError("Cache forbidden"); }));
        keep(mockStatic(FileIndexerTools.class, call -> { throw new AssertionError("Index forbidden"); }));
        keep(mockStatic(SendMail.class, call -> { throw new AssertionError("Mail forbidden"); }));
        keep(mockStatic(WebjetEventPublisher.class, call -> { throw new AssertionError("Event forbidden"); }));
        audit = keep(mockStatic(Adminlog.class));
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isEnabledItem("menuConfig")).thenReturn(true);
        request = new MockHttpServletRequest();
        request.setRequestURI("/admin/rest/settings/prepared/all");
        String[] keys = {"forbidden.title", "allowed.title", "allowedSibling.title", "second.title", "allowe.title",
            "mixedCase.title", "allowed.%_\\tail", "allowed.xyz", "allowed.%x\\tail", "", null};
        List<String> canonicalKeys = Arrays.stream(keys).filter(Objects::nonNull).map(key -> key.toLowerCase(Locale.ROOT)).toList();
        assertEquals(canonicalKeys.size(), new HashSet<>(canonicalKeys).size(), "Fixture must not define distinct keys differing only in case");
        long id = 1;
        for (String key : keys) {
            for (int date = 0; date < 3; date++) {
                ConfPreparedEntity row = new ConfPreparedEntity();
                row.setId(id++); row.setName(key); row.setValue("dummy-value-" + row.getId());
                row.setDateChanged(new Date(1700000000000L + row.getId() * 1000));
                row.setDatePrepared(date == 0 ? null : new Date(date == 1 ? 1900000000000L : 1600000000000L));
                row.setUserId(42);
                rows.put(row.getId(), row);
            }
            effective.put(key, "dummy-effective-" + key);
        }
        before = snapshot(rows.values());
        beforeEffective = new LinkedHashMap<>(effective);
        openRepository();
        controller = new ConfigurationPreparedController(repository);
        controller.setRequest(request);
    }

    @AfterEach
    void release() throws Exception {
        try {
            if (before != null) {
                assertEquals(before, snapshot(rows.values()), "Every original field of every dummy entity");
                assertEquals(before, snapshot(reloadedRows()), "Repository state after read");
                assertEquals(beforeEffective, effective, "Effective configuration unchanged");
            }
            if (audit != null) {
                audit.verify(() -> Adminlog.add(Adminlog.TYPE_FORM_EXPORT, request.getRequestURI(), -1, -1), times(exports));
                audit.verifyNoMoreInteractions();
            }
        } finally {
            try { closeRepository(); }
            finally {
                SecurityContextHolder.clearContext();
                for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
            }
        }
    }

    /** Only explicit read methods are available; all writes fail at entry. */
    protected void openRepository() {
        repository = mock(ConfPreparedRepository.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("existsById")) return rows.containsKey(call.getArgument(0));
            if (method.equals("findById")) return Optional.ofNullable(rows.get(call.getArgument(0)));
            if (method.equals("findBy") && call.getArgument(0) instanceof Specification) {
                List<ConfigurationPreparedController.StoredKey> keys = select(call.getArgument(0)).stream()
                    .map(row -> new ConfigurationPreparedController.StoredKey(row.getId(), row.getName())).toList();
                @SuppressWarnings({"rawtypes", "unchecked"})
                SpecificationFluentQuery query = mock(SpecificationFluentQuery.class, RETURNS_SELF);
                when(query.all()).thenReturn(keys);
                @SuppressWarnings("unchecked")
                Function<SpecificationFluentQuery<?>, ?> project = call.getArgument(1);
                return project.apply(query);
            }
            if (method.equals("findAll") && call.getArgument(0) instanceof Specification) {
                List<ConfPreparedEntity> selected = select(call.getArgument(0));
                if (call.getArguments().length == 1) return selected;
                Pageable page = call.getArgument(1);
                if (page.getSort().isSorted()) selected = selected.stream().sorted(Comparator.comparing(ConfPreparedEntity::getId)).toList();
                int start = (int) Math.min(page.getOffset(), selected.size());
                return new PageImpl<>(selected.subList(start, Math.min(start + page.getPageSize(), selected.size())), page, selected.size());
            }
            throw new AssertionError("Unexpected repository entry: " + call.getMethod());
        });
    }

    protected Collection<ConfPreparedEntity> reloadedRows() { return rows.values(); }
    protected void closeRepository() { }

    static Stream<Arguments> policies() {
        return Stream.of(
            Arguments.of("allowed.", false), Arguments.of("allowed", false),
            Arguments.of("allowed.title", false), Arguments.of("allowed.titleX", false),
            Arguments.of("allowed., second.", false), Arguments.of("mixedCase.", false),
            Arguments.of("allowed.%_\\", false), Arguments.of("allowed.%", false),
            Arguments.of("unmatched.", false), Arguments.of(",,", false),
            Arguments.of("", false), Arguments.of(null, false), Arguments.of("allowed.", true)
        ).flatMap(policy -> Stream.of("planned", "history").map(mode -> Arguments.of(policy.get()[0], policy.get()[1], mode)));
    }

    /** Canonical key policy, original fields and date interpretation across direct, list, search and export reads. */
    @ParameterizedTest @MethodSource("policies")
    void matchesExistingReadPolicyForCanonicalKeys(String configured, boolean showAll, String mode) throws Exception {
        prefix = configured;
        when(actor.isEnabledItem("conf.show_all_variables")).thenReturn(showAll);
        request.setParameter("mode", mode);
        request.setParameter("name", "allowed.title");
        List<Long> permitted = rows.values().stream().filter(row -> ConfDB.isKeyVisibleToUser(actor, row.getName()))
            .map(ConfPreparedEntity::getId).toList();
        List<ConfDetails> details = rows.values().stream().map(row -> new ConfDetails(row.getName(), row.getValue())).toList();
        assertEquals(permitted.size(), ConfDB.filterConfDetailsByPerms(actor, details).size());
        assertEquals(permitted.size(), ConfDB.filterByPerms(actor, new ArrayList<>(rows.values().stream().map(ConfPreparedEntity::getName).toList())).size());
        for (String name : new String[]{"allowed.title", "forbidden.title", "allowedSibling.title", "second.title", "mixedCase.title", "allowed.%_\\tail", ""}) {
            request.setParameter("name", name);
            List<Long> expected = expected(mode, name);
            assertPage(controller.searchItem(new HashMap<>(), page(0, 100), new ConfPreparedEntity()), expected, expected.size());
            assertPage(read(false, false, page(0, 100), Map.of()), expected, expected.size());
            assertPage(read(false, true, page(0, 100), Map.of()), expected, expected.size());
            assertPage(controller.getAllItems(page(0, 100)), expected, expected.size());
            assertPage(read(true, false, page(0, 100), Map.of()), expected, expected.size());
            assertPage(read(true, true, page(0, 100), Map.of()), expected, expected.size());
        }
        for (ConfPreparedEntity row : rows.values()) {
            ConfPreparedEntity result = controller.getOne(row.getId());
            if (permitted.contains(row.getId()) && Tools.isNotEmpty(row.getName())) assertEquals(before.get(row.getId()), snapshot(List.of(result)).get(row.getId()));
            else assertNull(result, "No hidden row/name/value/ID");
        }
    }

    /** Every list route requires a nonblank URL name, including show_all and empty/null prefix exceptions. */
    @ParameterizedTest @ValueSource(strings = {"planned", "history", "invalid"})
    void requiresNonblankRequestName(String mode) {
        request.setParameter("mode", mode);
        when(actor.isEnabledItem("conf.show_all_variables")).thenReturn(true);
        for (String configuration : new String[]{"allowed.", "", null}) {
            prefix = configuration;
            for (String name : new String[]{null, "", " ", "\t"}) {
                if (name == null) {
                    request.removeParameter("name");
                } else {
                    request.setParameter("name", name);
                }
                assertPage(controller.getAllItems(page(0, 100)), List.of(), 0);
                assertPage(controller.searchItem(new HashMap<>(), null, new ConfPreparedEntity()), List.of(), 0);
                assertPage(read(true, false, page(0, 100), Map.of()), List.of(), 0);
                assertPage(read(true, true, page(0, 100), Map.of()), List.of(), 0);
                assertPage(read(false, false, page(0, 100), Map.of("searchName", "^allowed.title$")), List.of(), 0);
                assertPage(read(false, true, page(0, 100), Map.of("name", "^allowed.title$")), List.of(), 0);
            }
        }
    }

    /** The trusted key comes from the stored ID, never forged name, ID or mode parameters. */
    @ParameterizedTest @ValueSource(strings = {"planned", "history", "invalid"})
    void rejectsForgedContext(String mode) {
        request.setParameter("name", "allowed.title"); request.setParameter("id", "4"); request.setParameter("mode", mode);
        for (long id : new long[]{1, 2, 3, 0, -1, 999}) assertNull(controller.getOne(id));
        ConfPreparedEntity forged = new ConfPreparedEntity();
        forged.setId(4L); forged.setName("allowed.title");
        assertPage(controller.findByColumns(new HashMap<>(Map.of("searchId", "1")), page(0, 1), forged), List.of(), 0);
        request.setParameter("name", "forbidden.title");
        assertPage(read(true, true, page(0, 1), Map.of()), List.of(), 0);
        assertNull(controller.getOne(1));
    }

    /** An allowed URL key cannot authorize another allowed key selected by an ID or search payload. */
    @ParameterizedTest @ValueSource(strings = {"planned", "history", "invalid"})
    void cannotWidenRequestedKey(String mode) {
        prefix = "allowed.,second.";
        request.setParameter("name", "allowed.title");
        request.setParameter("mode", mode);
        ConfPreparedEntity forged = new ConfPreparedEntity();
        forged.setId(11L);
        forged.setName("second.title");
        assertPage(controller.searchItem(new HashMap<>(Map.of("searchId", "11")), page(0, 100), forged), List.of(), 0);
        List<Long> selectedIds;
        if ("history".equals(mode)) {
            selectedIds = List.of(4L);
        } else {
            selectedIds = List.of(5L, 6L);
        }
        assertPage(read(false, true, page(0, 100), Map.of("name", "^second.title$")), selectedIds, selectedIds.size());
        request.removeParameter("name");
        assertPage(read(false, false, page(0, 100), Map.of("name", "^allowed.title$")), List.of(), 0);
    }

    /** No identity gets no data or metadata, including configured global exceptions. */
    @ParameterizedTest @ValueSource(strings = {"allowed.", "", "null"})
    void requiresIdentity(String configured) {
        prefix = configured.equals("null") ? null : configured;
        actor = null;
        request.setParameter("name", "allowed.title");
        for (long id : new long[]{1, 4, -1, 999}) assertNull(controller.getOne(id));
        for (String mode : new String[]{"planned", "history"}) {
            request.setParameter("mode", mode);
            assertPage(read(true, false, page(0, 1), Map.of()), List.of(), 0);
            assertPage(read(false, true, page(0, 1), Map.of()), List.of(), 0);
        }
        verify(repository, never()).findById(anyLong());
    }

    /** The selected key limits pagination and count, with no other keys occupying pages. */
    @ParameterizedTest @ValueSource(strings = {"planned", "history"})
    void preservesCountsAndPagination(String mode) {
        request.setParameter("mode", mode);
        request.setParameter("name", "allowed.title");
        List<Long> expected = expected(mode, "allowed.title");
        for (int index = 0; index <= expected.size(); index++) {
            assertPage(read(false, false, page(index, 1), Map.of()), index < expected.size() ? List.of(expected.get(index)) : List.of(), expected.size());
        }
        request.setParameter("name", "allowed.title");
        List<Long> named = expected(mode, "allowed.title");
        for (int index = 0; index <= named.size(); index++)
            assertPage(read(true, false, page(index, 1), Map.of()), index < named.size() ? List.of(named.get(index)) : List.of(), named.size());
    }

    /** Permissions are reevaluated on every read without keeping an earlier user's broad result. */
    @Test
    void reevaluatesShowAllWithoutMutatingStoredRows() {
        when(actor.isEnabledItem("conf.show_all_variables")).thenReturn(true);
        assertNotNull(controller.getOne(1));
        when(actor.isEnabledItem("conf.show_all_variables")).thenReturn(false);
        assertNull(controller.getOne(1));
        request.setParameter("name", "forbidden.title");
        assertPage(read(true, false, page(0, 1), Map.of()), List.of(), 0);
    }

    /** Missing/unknown mode retains planned semantics, including past dates and unpaged export. */
    @Test
    void preservesDefaultModeAndUnpagedReads() {
        request.setParameter("name", "allowed.title");
        List<Long> expected = expected("planned", "allowed.title");
        assertPage(controller.searchItem(new HashMap<>(), null, new ConfPreparedEntity()), expected, expected.size());
        request.setParameter("mode", "unknown");
        assertPage(read(false, true, null, Map.of()), expected, expected.size());
        request.setParameter("name", "allowed.title");
        List<Long> named = expected("planned", "allowed.title");
        assertPage(read(true, false, page(0, 100), Map.of()), named, named.size());
        assertNotNull(controller.getOne(5));
        assertNotNull(controller.getOne(6));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity(securedEnabled = true, prePostEnabled = true)
    static class MethodSecurity { }

    static Stream<Arguments> securityStates() {
        return Stream.of("permitted", "noMenuConfig", "nonAdmin", "missingIdentity", "noAuthentication")
            .flatMap(state -> Stream.of(0, 1, 2).map(entry -> Arguments.of(state, entry)));
    }

    /** Class permission and inherited method guards deny before lookup; permitted administrators still get per-key filtering. */
    @ParameterizedTest @MethodSource("securityStates")
    void requiresMenuConfigThroughMethodSecurity(String state, int entry) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_Group_admin"));
        if ("noMenuConfig".equals(state) == false) {
            authorities.add(new SimpleGrantedAuthority("ROLE_Permission_menuconfig"));
        }
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("dummy-admin", "unused", authorities));
        if ("nonAdmin".equals(state)) {
            when(actor.isAdmin()).thenReturn(false);
        } else if ("missingIdentity".equals(state)) {
            actor = null;
        } else if ("noAuthentication".equals(state)) {
            SecurityContextHolder.clearContext();
        }

        AnnotationConfigApplicationContext context = keep(new AnnotationConfigApplicationContext());
        context.register(MethodSecurity.class);
        context.getBeanFactory().registerSingleton("WebjetSecurityService", new WebjetSecurityService(request.getSession(), request));
        context.getBeanFactory().registerSingleton("request", request);
        context.getBeanFactory().registerSingleton("validator", mock(Validator.class));
        context.registerBean("preparedController", ConfigurationPreparedController.class, () -> controller);
        context.refresh();
        ConfigurationPreparedController secured = context.getBean(ConfigurationPreparedController.class);
        assertTrue(AopUtils.isAopProxy(secured), "Exercise real method-security interception");
        verifyNoInteractions(repository);
        request.setParameter("name", "allowed.title");

        if ("permitted".equals(state)) {
            if (entry == 0) {
                ConfPreparedEntity result = secured.getOne(5);
                assertEquals(before.get(5L), snapshot(List.of(result)).get(5L));
                assertNull(secured.getOne(2), "Module permission does not authorize a hidden key");
            } else if (entry == 1) {
                assertPage(secured.getAll(page(0, 100)), List.of(5L, 6L), 2);
                request.setParameter("name", "forbidden.title");
                assertPage(secured.getAll(page(0, 100)), List.of(), 0);
            } else {
                assertPage(secured.findByColumns(new HashMap<>(Map.of("searchId", "5")), page(0, 100), new ConfPreparedEntity()), List.of(5L), 1);
                assertPage(secured.findByColumns(new HashMap<>(Map.of("searchId", "2")), page(0, 100), new ConfPreparedEntity()), List.of(), 0);
            }
        } else {
            RuntimeException failure = assertThrows(RuntimeException.class, () -> {
                if (entry == 0) {
                    secured.getOne(5);
                } else if (entry == 1) {
                    secured.getAll(page(0, 100));
                } else {
                    secured.findByColumns(new HashMap<>(), page(0, 100), new ConfPreparedEntity());
                }
            });
            assertTrue(failure instanceof AccessDeniedException || failure instanceof AuthenticationCredentialsNotFoundException);
            verifyNoInteractions(repository);
        }
    }

    private Page<ConfPreparedEntity> read(boolean all, boolean export, Pageable pageable, Map<String, String> params) {
        request.setParameter("export", Boolean.toString(export));
        if (export) exports++;
        Map<String, String> requestParams = new HashMap<>(params);
        if (request.getParameter("name") != null) {
            requestParams.putIfAbsent("name", request.getParameter("name"));
        }
        return all ? controller.getAll(pageable) : controller.findByColumns(requestParams, pageable, new ConfPreparedEntity());
    }

    private static Pageable page(int index, int size) { return PageRequest.of(index, size, Sort.by("id")); }

    protected List<Long> expected(String mode, String name) {
        if (name == null || name.isBlank() || actor == null || ConfDB.isKeyVisibleToUser(actor, name) == false) {
            return List.of();
        }
        return rows.values().stream()
            .filter(row -> name == null || name.equals(row.getName()))
            .filter(row -> mode == null || ("history".equals(mode) ? row.getDatePrepared() == null : row.getDatePrepared() != null))
            .map(ConfPreparedEntity::getId).toList();
    }

    private void assertPage(Page<ConfPreparedEntity> result, List<Long> expected, long total) {
        assertNotNull(result);
        assertEquals(expected, result.getContent().stream().map(ConfPreparedEntity::getId).toList(), "Only permitted stored rows");
        assertEquals(total, result.getTotalElements());
        assertEquals((total + result.getSize() - 1) / result.getSize(), result.getTotalPages());
        assertEquals(expected.size(), result.getNumberOfElements());
        for (ConfPreparedEntity row : result) assertEquals(before.get(row.getId()), snapshot(List.of(row)).get(row.getId()));
        if (result instanceof DatatablePageImpl<ConfPreparedEntity> table) {
            assertNull(table.getOptions(), "No hidden options");
            assertNull(table.getSummary(), "No derived hidden counts");
            assertNull(table.getNotify()); assertNull(table.getRedirect());
        }
    }

    protected static Map<Long, Map<String, Object>> snapshot(Collection<ConfPreparedEntity> values) {
        Map<Long, Map<String, Object>> result = new LinkedHashMap<>();
        for (ConfPreparedEntity row : values) {
            Map<String, Object> fields = new TreeMap<>();
            for (var field : ConfPreparedEntity.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) continue;
                field.setAccessible(true);
                try {
                    Object value = field.get(row);
                    fields.put(field.getName(), value instanceof Date date ? date.getTime() : value);
                } catch (IllegalAccessException ex) { throw new AssertionError(ex); }
            }
            result.put(row.getId(), fields);
        }
        return result;
    }

    /** Criteria doubles execute only the generated predicates; this is not SQL/JPA evidence. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<ConfPreparedEntity> select(Specification<ConfPreparedEntity> spec) {
        Map<Object, Function<ConfPreparedEntity, Object>> paths = new HashMap<>();
        Map<Predicate, java.util.function.Predicate<ConfPreparedEntity>> predicates = new HashMap<>();
        Root<ConfPreparedEntity> root = mock(Root.class);
        when(root.get(anyString())).thenAnswer(call -> {
            String field = call.getArgument(0);
            Function<ConfPreparedEntity, Object> value = switch (field) {
                case "name" -> ConfPreparedEntity::getName;
                case "id" -> ConfPreparedEntity::getId;
                case "datePrepared" -> ConfPreparedEntity::getDatePrepared;
                default -> throw new AssertionError("Unexpected Criteria field: " + field);
            };
            Path path = mock(Path.class);
            paths.put(path, value);
            when(path.in(any(Collection.class))).thenAnswer(in -> {
                Collection<?> values = in.getArgument(0);
                return condition(predicates, row -> values.contains(value.apply(row)));
            });
            when(path.getJavaType()).thenReturn(field.equals("id") ? Long.class : field.equals("name") ? String.class : Date.class);
            return path;
        });
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        when(builder.equal(any(), any(Object.class))).thenAnswer(call -> condition(predicates, row -> Objects.equals(paths.get(call.getArgument(0)).apply(row), call.getArgument(1))));
        when(builder.isNull(any())).thenAnswer(call -> condition(predicates, row -> paths.get(call.getArgument(0)).apply(row) == null));
        when(builder.isNotNull(any())).thenAnswer(call -> condition(predicates, row -> paths.get(call.getArgument(0)).apply(row) != null));
        when(builder.disjunction()).thenAnswer(call -> condition(predicates, row -> false));
        when(builder.and(any(Predicate[].class))).thenAnswer(call -> {
            Predicate[] parts = (Predicate[]) call.getRawArguments()[0];
            return condition(predicates, row -> Arrays.stream(parts).allMatch(p -> predicates.get(p).test(row)));
        });
        when(builder.and(any(jakarta.persistence.criteria.Expression.class), any(jakarta.persistence.criteria.Expression.class)))
            .thenAnswer(call -> condition(predicates, row -> predicates.get(call.getArgument(0)).test(row) && predicates.get(call.getArgument(1)).test(row)));
        Predicate predicate = spec.toPredicate(root, null, builder);
        return rows.values().stream().filter(predicates.get(predicate)).toList();
    }

    private static Predicate condition(Map<Predicate, java.util.function.Predicate<ConfPreparedEntity>> predicates,
            java.util.function.Predicate<ConfPreparedEntity> predicate) {
        Predicate result = mock(Predicate.class);
        predicates.put(result, predicate);
        return result;
    }
}
