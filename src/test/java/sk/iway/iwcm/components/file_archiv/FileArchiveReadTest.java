package sk.iway.iwcm.components.file_archiv;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.stream.Stream;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import jakarta.validation.Validator;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.datatable.settings.customfields.rest.CustomFieldsService;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.spring.services.WebjetSecurityService;
import sk.iway.iwcm.users.UsersDB;

/** Exercises stored-domain reads through real method security, controller and inherited detail dispatch. */
class FileArchiveReadTest {
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Long, FileArchivatorBean> rows = new LinkedHashMap<>();
    private final List<Long> enriched = new ArrayList<>(), options = new ArrayList<>(), waiting = new ArrayList<>();
    private final List<List<Object>> history = new ArrayList<>();
    private MockedStatic<InitServlet> init;
    private MockedStatic<Constants> constants;
    private FileArchiveRepository repository;
    private FileArchiveRestController controller;
    private FileArchiveRestController securedController;
    private MockHttpServletRequest request;
    private Identity actor;
    private boolean allowProjection;
    private Map<Long, Map<String, Object>> before;

    private <T extends AutoCloseable> T keep(T resource) { isolation.add(resource); return resource; }

    @BeforeEach
    void isolate() throws Exception {
        // Install before any identity, controller, cache or factory can bootstrap a default pool.
        keep(mockStatic(DBPool.class, call -> { throw new AssertionError("Default DBPool forbidden"); }));
        constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f029-dummy");
        constants.when(() -> Constants.getString("fileArchivDefaultDirPath")).thenReturn("files/archiv/a/");
        init = keep(mockStatic(InitServlet.class));
        Modules modules = mock(Modules.class);
        when(modules.isAllowedForDomain("cmp_file_archiv")).thenReturn(true);
        keep(mockStatic(Modules.class)).when(Modules::getInstance).thenReturn(modules);
        keep(mockStatic(GroupsDB.class, call -> {
            assertEquals("getDomainId", call.getMethod().getName(), "No group bootstrap/cache");
            assertEquals("a.invalid", call.getArgument(0));
            return 3;
        }));
        keep(mockStatic(DocDB.class, call -> { throw new AssertionError("DocDB forbidden"); }));
        keep(mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return call.callRealMethod();
            throw new AssertionError("Unexpected UsersDB entry");
        }));
        keep(mockStatic(DB.class, call -> {
            if (call.getMethod().getName().equals("internationalToEnglish")) return call.callRealMethod();
            throw new AssertionError("Unexpected DB entry");
        }));
        keep(mockStatic(PropDB.class, call -> { throw new AssertionError("PropDB forbidden"); }));
        keep(mockStatic(Adminlog.class, call -> { throw new AssertionError("Audit forbidden"); }));
        keep(mockStatic(SendMail.class, call -> { throw new AssertionError("Mail forbidden"); }));
        keep(mockStatic(FileIndexerTools.class, call -> { throw new AssertionError("Index forbidden"); }));
        keep(mockStatic(WebjetEventPublisher.class, call -> { throw new AssertionError("Event forbidden"); }));
        keep(mockStatic(Cache.class, call -> { throw new AssertionError("Cache forbidden"); }));
        keep(mockStatic(IwcmFsDB.class, call -> { throw new AssertionError("FS forbidden"); }));
        keep(mockStatic(FileArchivatorKit.class, call -> { throw new AssertionError("Archive cache forbidden"); }));
        keep(mockStatic(FileArchivatorDB.class, call -> { throw new AssertionError("Legacy archive DB forbidden"); }));
        keep(mockStatic(Tools.class, call -> {
            if (Set.of("getRealPath", "getSpringBean").contains(call.getMethod().getName()))
                throw new AssertionError("Unexpected FS/Spring lookup");
            return call.callRealMethod();
        }));
        Prop labels = mock(Prop.class);
        when(labels.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        keep(mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return labels;
            throw new AssertionError("Unexpected Prop entry");
        }));
        keep(mockStatic(CustomFieldsService.class, call -> {
            assertTrue(allowProjection, "Rejected record reached custom fields");
            if (call.getMethod().getName().equals("getCustomFieldsMap")) return Map.of();
            if (call.getMethod().getName().equals("getConfiguredFieldType")) return call.getArgument(1) + ".type";
            throw new AssertionError("Unexpected custom fields entry");
        }));
        keep(mockStatic(FileArchiveService.class, call -> {
            assertTrue(allowProjection, "Rejected record reached waiting lookup");
            assertEquals("getWaitingFileList", call.getMethod().getName());
            waiting.add(call.getArgument(0));
            return List.of();
        }));
        RequestBean context = new RequestBean();
        context.setDomain("a.invalid");
        var requests = keep(mockStatic(SetCharacterEncodingFilter.class));
        requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(context);
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isEnabledItem("cmp_file_archiv")).thenReturn(true);
        when(actor.getEmail()).thenReturn("dummy@a.invalid");
        request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, actor);
        authenticate(true);
        for (long id : new long[]{11, 12, 13, 14, 21, 22, 23, 31, 41}) add(id);
        before = snapshot(false);
        repository = mock(FileArchiveRepository.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("existsById")) return rows.containsKey(call.getArgument(0));
            if (method.equals("findById")) return Optional.ofNullable(rows.get(call.getArgument(0)));
            if (method.equals("findFirstByIdAndDomainId")) {
                FileArchivatorBean row = rows.get(call.getArgument(0));
                return row != null && row.getDomainId().equals(call.getArgument(1)) ? Optional.of(row) : Optional.empty();
            }
            if (method.equals("findAllByReferenceIdAndUploadedAndDomainId")) {
                assertTrue(allowProjection, "Rejected record reached history lookup");
                history.add(List.of(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
                return rows.values().stream().filter(row -> row.getReferenceId().equals(call.getArgument(0))
                    && row.getUploaded().equals(call.getArgument(1)) && row.getDomainId().equals(call.getArgument(2))).toList();
            }
            throw new AssertionError("Unexpected repository entry: " + method);
        });
    }

    @AfterEach
    void release() throws Exception {
        try {
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void configure(int mode) {
        init.when(InitServlet::isTypeCloud).thenReturn(mode == 0);
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(mode == 1);
        assertEquals(mode == 2 ? 1 : 3, CloudToolsForCore.getDomainId(), "Real domain resolver");
        controller = spy(new FileArchiveRestController(repository));
        controller.setRequest(request);
        doAnswer(call -> {
            FileArchivatorBean row = call.getArgument(0);
            if (row != null) {
                assertTrue(allowProjection, "Rejected record reached processFromEntity");
                enriched.add(row.getId());
            }
            return call.callRealMethod();
        }).when(controller).processFromEntity(nullable(FileArchivatorBean.class), any(), anyInt());
        AnnotationConfigApplicationContext context = keep(new AnnotationConfigApplicationContext());
        context.register(MethodSecurity.class);
        context.getBeanFactory().registerSingleton("WebjetSecurityService", new WebjetSecurityService(request.getSession(), request));
        context.getBeanFactory().registerSingleton("request", request);
        context.getBeanFactory().registerSingleton("validator", mock(Validator.class));
        context.registerBean("archiveController", FileArchiveRestController.class, () -> controller);
        context.refresh();
        securedController = context.getBean(FileArchiveRestController.class);
        assertTrue(AopUtils.isAopProxy(securedController), "Exercise the real method-security interceptor");
        clearInvocations(controller);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity(securedEnabled = true, prePostEnabled = true)
    static class MethodSecurity { }

    private void authenticate(boolean permission) {
        List<SimpleGrantedAuthority> roles = new ArrayList<>();
        roles.add(new SimpleGrantedAuthority("ROLE_Group_admin"));
        if (permission) roles.add(new SimpleGrantedAuthority("ROLE_Permission_cmp_file_archiv"));
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("dummy-admin", "unused", roles));
    }

    static Stream<Arguments> separated() {
        return Stream.of(0, 1).flatMap(mode -> Stream.of(0, 1, 2).flatMap(entry -> Stream.of(21L, 22L)
            .flatMap(id -> Stream.of(false, true).map(forged -> Arguments.of(mode, entry, id, forged)))));
    }

    /** Neither a main/history type nor a submitted domain can authorize a stored B record. */
    @ParameterizedTest @MethodSource("separated")
    void deniesForeignBeforeProjection(int mode, int entry, long id, boolean forged) throws Exception {
        configure(mode);
        if (forged) request.setParameter("domainId", "3");
        assertHidden(entry, id);
        if (entry != 2) {
            verify(repository).existsById(id);
            verify(controller).processFromEntity(null, ProcessItemAction.GETONE, 1);
        }
        verify(repository).findFirstByIdAndDomainId(id, 3);
        verifyNoMoreInteractions(repository);
    }

    static Stream<Arguments> reads() {
        return Stream.of(0, 1, 2).flatMap(mode -> Stream.of(0, 1, 2).map(entry -> Arguments.of(mode, entry)));
    }

    /** Same-domain main and historical IDs retain their complete fields and original option contract. */
    @ParameterizedTest @MethodSource("reads")
    void permitsOwnMainAndHistorical(int mode, int entry) throws Exception {
        configure(mode);
        permit(entry, 11, mode);
        permit(entry, 12, mode);
    }

    /** Shared mode keeps global first-record reads while the versions query still uses domain 1. */
    @ParameterizedTest @MethodSource("sharedEntries")
    void preservesSharedForeignReads(int entry) throws Exception {
        configure(2);
        permit(entry, 21, 2);
        permit(entry, 22, 2);
    }

    static Stream<Integer> sharedEntries() { return Stream.of(0, 1, 2); }

    /** Missing stored IDs have no projection or dependent lookup in either domain mode. */
    @ParameterizedTest @MethodSource("reads")
    void missingStoredTargetHasNoOutput(int mode, int entry) throws Exception {
        configure(mode);
        assertHidden(entry, 999);
    }

    /** The detail creation sentinel remains a fresh editable object, never a repository lookup. */
    @ParameterizedTest @MethodSource("reads")
    void preservesCreationSentinel(int mode, int entry) throws Exception {
        configure(mode);
        if (entry == 2) {
            allowProjection = true;
            List<?> result = (List<?>) read(entry, -1);
            long mainId = mode == 2 ? 41L : 11L;
            assertEquals(List.of(mainId), options);
            assertEquals(1, result.size());
            JSONObject option = new JSONObject((String) result.get(0));
            assertEquals(Set.of("id", "order", "path"), option.keySet());
            assertEquals(mainId, option.getLong("id"));
            assertEquals(1, option.getInt("order"));
            assertEquals("components.file_archiv.main_file", option.getString("path"));
            assertEquals(List.of(List.of(-1L, -1, mode == 2 ? 1 : 3)), history);
            assertTrue(enriched.isEmpty()); assertTrue(waiting.isEmpty());
            assertEquals(before, snapshot(false));
        } else {
            allowProjection = true;
            FileArchivatorBean result = (FileArchivatorBean) read(entry, -1);
            assertNotNull(result);
            assertNull(result.getId());
            assertEquals(-1, result.getReferenceId());
            assertTrue(result.getShowFile());
            assertEquals("/files/archiv/a/", result.getEditorFields().getDir());
            assertEquals("dummy@a.invalid", result.getEditorFields().getEmails());
            verify(controller).processFromEntity(result, ProcessItemAction.CREATE, 1);
            verifyNoInteractions(repository);
            assertEquals(before, snapshot(false));
        }
    }

    /** Absent identity fails before every lookup, even for shared mode and the create sentinel. */
    @ParameterizedTest @MethodSource("reads")
    void deniesMissingIdentityBeforeLookup(int mode, int entry) throws Exception {
        configure(mode);
        request.getSession().removeAttribute(Constants.USER_KEY);
        for (long id : new long[]{11, 12, 21, 22, 999, -1}) {
            Map<Long, Map<String, Object>> allFields = snapshot(true);
            assertThrows(AccessDeniedException.class, () -> read(entry, id));
            assertEquals(allFields, snapshot(true));
        }
        verifyNoInteractions(repository);
        verifyNoInteractions(controller);
        assertNoProjection();
    }

    static Stream<Arguments> unauthorized() {
        return reads().flatMap(args -> Stream.of("nonAdmin", "missingPermission", "noAuthentication")
            .map(state -> Arguments.of(args.get()[0], args.get()[1], state)));
    }

    /** Session admin status and module authorities are required at the proxy before every archive entry. */
    @ParameterizedTest @MethodSource("unauthorized")
    void deniesUnauthorizedBeforeLookup(int mode, int entry, String state) throws Exception {
        configure(mode);
        if (state.equals("nonAdmin")) when(actor.isAdmin()).thenReturn(false);
        if (state.equals("missingPermission")) authenticate(false);
        if (state.equals("noAuthentication")) SecurityContextHolder.clearContext();
        Map<Long, Map<String, Object>> allFields = snapshot(true);
        RuntimeException failure = assertThrows(RuntimeException.class, () -> read(entry, 11));
        assertTrue(failure instanceof AccessDeniedException || failure instanceof AuthenticationCredentialsNotFoundException);
        verifyNoInteractions(repository);
        verifyNoInteractions(controller);
        assertNoProjection();
        assertEquals(allFields, snapshot(true));
    }

    private Object read(int entry, long id) {
        if (entry == 0) return securedController.getOneItem(id);
        if (entry == 1) return securedController.getOne(id);
        return securedController.getHistoryVersions(id);
    }

    private void assertHidden(int entry, long id) throws Exception {
        Map<Long, Map<String, Object>> allFields = snapshot(true);
        Object result = read(entry, id);
        if (entry == 2) assertEquals(List.of(), result, "No id/order/path options");
        else assertNull(result, "No entity or editor metadata");
        assertNoProjection();
        assertEquals(allFields, snapshot(true), "Every field of every dummy record");
    }

    private void assertNoProjection() {
        assertTrue(enriched.isEmpty()); assertTrue(options.isEmpty());
        assertTrue(waiting.isEmpty()); assertTrue(history.isEmpty());
    }

    private void permit(int entry, long id, int mode) throws Exception {
        allowProjection = true;
        enriched.clear(); options.clear(); waiting.clear(); history.clear();
        Map<Long, Map<String, Object>> allFields = snapshot(true);
        Object result = read(entry, id);
        if (entry == 2) {
            List<Long> expected = id == 11 ? (mode == 2 ? List.of(11L, 31L) : List.of(11L, 12L)) : id == 12 && mode != 2 ? List.of(12L, 14L) : List.of(id);
            assertEquals(expected, options);
            List<?> values = (List<?>) result;
            assertEquals(expected.size(), values.size());
            for (int i = 0; i < expected.size(); i++) {
                FileArchivatorBean row = rows.get(expected.get(i));
                JSONObject option = new JSONObject((String) values.get(i));
                assertEquals(Set.of("id", "order", "path"), option.keySet());
                assertEquals(row.getId().longValue(), option.getLong("id"));
                assertEquals(row.getReferenceId() == -1 ? 1 : row.getOrderId(), option.getInt("order"));
                assertEquals(row.getReferenceId() == -1 ? "components.file_archiv.main_file" : row.getFilePath() + row.getFileName(), option.getString("path"));
            }
            assertEquals(List.of(List.of(id, -1, mode == 2 ? 1 : 3)), history);
            assertTrue(enriched.isEmpty()); assertTrue(waiting.isEmpty());
        } else {
            assertSame(rows.get(id), result);
            assertEquals(List.of(id), enriched);
            assertEquals(List.of(id), waiting);
            FileArchivatorEditorFields fields = rows.get(id).getEditorFields();
            assertNotNull(fields);
            assertEquals(rows.get(id).getFilePath(), fields.getDir());
            assertEquals("dummy@a.invalid", fields.getEmails());
            assertTrue(fields.getStatusIcons().contains(id == 11 || id == 21 ? "ti-star" : "ti-star-off"));
            verify(controller).processFromEntity(rows.get(id), ProcessItemAction.GETONE, 1);
            assertTrue(options.isEmpty()); assertTrue(history.isEmpty());
        }
        assertEquals(before, snapshot(false), "Original stored fields stay unchanged");
        Map<Long, Map<String, Object>> after = snapshot(true);
        for (long otherId : rows.keySet())
            if (entry == 2 || otherId != id) assertEquals(allFields.get(otherId), after.get(otherId), "Untouched record " + otherId);
    }

    private void add(long id) {
        FileArchivatorBean row = spy(new FileArchivatorBean());
        row.setId(id); row.setGlobalId((int) id + 100);
        row.setDomainId(id == 21 || id == 22 || id == 23 ? 4 : id == 31 || id == 41 ? 1 : 3);
        row.setReferenceId(id == 12 || id == 13 || id == 23 || id == 31 ? 11 : id == 14 ? 12 : id == 22 ? 21 : -1);
        row.setUploaded(id == 13 ? 0 : -1); row.setOrderId((int) id);
        row.setFilePath("files/archiv/" + id + "/"); row.setFileName("dummy" + id + ".pdf");
        row.setVirtualFileName("Title " + id); row.setNote("Private note " + id);
        row.setProduct("Product " + id); row.setCategory("Category " + id);
        row.setFieldA("Custom " + id); row.setDateInsert(new Date(1700000000000L + id));
        doAnswer(call -> { throw new AssertionError("Save forbidden"); }).when(row).save();
        doAnswer(call -> { throw new AssertionError("Delete forbidden"); }).when(row).delete();
        doAnswer(call -> { throw new AssertionError("Save forbidden"); }).when(row).saveAndReturnId();
        doAnswer(call -> { throw new AssertionError("Save forbidden"); }).when(row).saveWithDebugLog(any(), anyString());
        doAnswer(call -> {
            assertTrue(allowProjection, "Rejected record reached toStringForOption");
            options.add(row.getId());
            return call.callRealMethod();
        }).when(row).toStringForOption();
        rows.put(id, row);
    }

    private Map<Long, Map<String, Object>> snapshot(boolean includeEditor) throws Exception {
        Map<Long, Map<String, Object>> result = new LinkedHashMap<>();
        for (FileArchivatorBean row : rows.values()) {
            Map<String, Object> fields = new TreeMap<>();
            for (Class<?> type = FileArchivatorBean.class; type != Object.class; type = type.getSuperclass()) {
                for (var field : type.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()
                        || (!includeEditor && field.getName().equals("editorFields"))) continue;
                    field.setAccessible(true);
                    Object value = field.get(row);
                    fields.put(type.getName() + "." + field.getName(), value instanceof Date ? ((Date) value).getTime() : value);
                }
            }
            result.put(row.getId(), fields);
        }
        return result;
    }
}
