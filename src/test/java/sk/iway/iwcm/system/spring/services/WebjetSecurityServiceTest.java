package sk.iway.iwcm.system.spring.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.system.ModuleInfo;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Verifies session-based administrator status independently of Spring role snapshots. */
class WebjetSecurityServiceTest {
    private static final String PERMISSION = "cmp_file_archiv";
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private MockHttpServletRequest request;
    private WebjetSecurityService service;
    private Modules catalog;

    private <T extends AutoCloseable> T keep(T resource) { isolation.add(resource); return resource; }

    @BeforeEach
    void isolate() {
        keep(mockStatic(DBPool.class, call -> { throw new AssertionError("Default DBPool forbidden"); }));
        var constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("session-admin-dummy");
        constants.when(() -> Constants.getString("testPermission")).thenReturn(PERMISSION);
        keep(mockStatic(InitServlet.class));
        for (Class<?> type : List.of(GroupsDB.class, DocDB.class, Prop.class, PropDB.class, Cache.class,
                Adminlog.class, SendMail.class, FileIndexerTools.class, WebjetEventPublisher.class)) {
            keep(mockStatic(type, call -> { throw new AssertionError("Unexpected bootstrap/effect: " + call.getMethod()); }));
        }
        keep(mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return call.callRealMethod();
            throw new AssertionError("Unexpected UsersDB entry");
        }));
        keep(mockStatic(DB.class, call -> {
            if (call.getMethod().getName().equals("internationalToEnglish")) return call.callRealMethod();
            throw new AssertionError("Unexpected DB entry");
        }));
        keep(mockStatic(Tools.class, call -> {
            if (call.getMethod().getName().equals("getSpringBean")) return null;
            if (call.getMethod().getName().equals("getRealPath")) throw new AssertionError("FS forbidden");
            return call.callRealMethod();
        }));
        request = new MockHttpServletRequest();
        request.getServletContext().setAttribute("springContext", mock(ApplicationContext.class));
        constants.when(Constants::getServletContext).thenReturn(request.getServletContext());
        catalog = mock(Modules.class);
        when(catalog.isAllowedForDomain(anyString())).thenReturn(true);
        request.getServletContext().setAttribute(Modules.CONTEXT_KEY, catalog);
        service = new WebjetSecurityService(request.getSession(), request);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void release() throws Exception {
        try {
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    static Stream<Arguments> administrators() {
        return Stream.of("missing", "public", "admin").flatMap(identity ->
            Stream.of(false, true).map(role -> Arguments.of(identity, role)));
    }

    /** A Spring admin role neither creates a session administrator nor overrides a public identity. */
    @ParameterizedTest @MethodSource("administrators")
    void requiresSessionAdministrator(String identity, boolean adminRole) {
        sessionIdentity(identity);
        roles(adminRole, true);
        assertEquals(identity.equals("admin"), service.isAdmin());
    }

    static Stream<Arguments> permissions() {
        return administrators().flatMap(args -> Stream.of(false, true)
            .map(permission -> Arguments.of(args.get()[0], args.get()[1], permission)));
    }

    /** Permission authorities remain necessary after the session administrator check. */
    @ParameterizedTest @MethodSource("permissions")
    void requiresSessionAdminAndModuleAuthority(String identity, boolean adminRole, boolean permission) {
        sessionIdentity(identity);
        roles(adminRole, permission);
        assertEquals(identity.equals("admin") && permission, service.hasPermission(PERMISSION));
    }

    /** Existing OR, AND, invalid-mixed and Constants-backed permission rules are retained. */
    @Test
    void preservesPermissionExpressions() {
        sessionIdentity("admin");
        roles(false, true);
        assertTrue(service.hasPermission(PERMISSION + "|second"));
        assertFalse(service.hasPermission(PERMISSION + "&second"));
        assertFalse(service.hasPermission(PERMISSION + "|second&third"));
        assertTrue(service.hasPermission("Constants:testPermission"));
        assertFalse(service.hasPermission("second"));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("dummy", "unused",
            List.of(new SimpleGrantedAuthority("ROLE_Permission_" + PERMISSION), new SimpleGrantedAuthority("ROLE_Permission_second"))));
        assertTrue(service.hasPermission(PERMISSION + "&second"));
    }

    /** Each evaluation reads current session state instead of retaining the previous administrator result. */
    @Test
    void observesSessionIdentityChanges() {
        roles(true, true);
        for (String state : List.of("missing", "admin", "public", "admin", "missing")) {
            sessionIdentity(state);
            assertEquals(state.equals("admin"), service.isAdmin());
            assertEquals(state.equals("admin"), service.hasPermission(PERMISSION));
        }
    }

    /** The shared login bridge synchronizes both contexts before permission evaluation. */
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void sharedLoginBridgeKeepsSessionAndRolesSynchronized(boolean admin) {
        Identity identity = mock(Identity.class);
        when(identity.isAuthorized()).thenReturn(true);
        when(identity.isAdmin()).thenReturn(admin);
        when(identity.getLogin()).thenReturn("dummy-login");
        when(identity.getUserGroupsNames()).thenReturn("");
        ModuleInfo module = new ModuleInfo();
        module.setItemKey(PERMISSION);
        when(catalog.getAvailableModules()).thenReturn(List.of(module));
        // Isolate the provider's permission-copy constructor from its legacy DB/cache bootstrap.
        try (var copies = mockConstruction(Identity.class)) {
            Authentication authentication = LogonTools.setUserToSession(request.getSession(), identity);
            assertNotNull(authentication);
            assertSame(identity, UsersDB.getCurrentUser(request));
            assertSame(authentication, SecurityContextHolder.getContext().getAuthentication());
            var saved = (org.springframework.security.core.context.SecurityContext) request.getSession()
                .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
            assertSame(authentication, saved.getAuthentication());
            Set<String> expected = admin ? Set.of("ROLE_Group_admin", "ROLE_Permission_" + PERMISSION)
                : Set.of("ROLE_Permission_" + PERMISSION);
            assertEquals(expected, authentication.getAuthorities().stream().map(role -> role.getAuthority())
                .collect(java.util.stream.Collectors.toSet()));
            assertEquals(admin, service.isAdmin());
            assertEquals(admin, service.hasPermission(PERMISSION));
            assertEquals(1, copies.constructed().size());
        }
    }

    private void sessionIdentity(String state) {
        request.getSession().removeAttribute(Constants.USER_KEY);
        if (!state.equals("missing")) {
            Identity identity = mock(Identity.class);
            when(identity.isAdmin()).thenReturn(state.equals("admin"));
            request.getSession().setAttribute(Constants.USER_KEY, identity);
        }
    }

    private void roles(boolean admin, boolean permission) {
        List<SimpleGrantedAuthority> roles = new ArrayList<>();
        if (admin) roles.add(new SimpleGrantedAuthority("ROLE_Group_admin"));
        if (permission) roles.add(new SimpleGrantedAuthority("ROLE_Permission_" + PERMISSION));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("dummy", "unused", roles));
    }
}
