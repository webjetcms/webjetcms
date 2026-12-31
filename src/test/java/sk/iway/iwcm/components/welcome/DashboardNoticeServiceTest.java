package sk.iway.iwcm.components.welcome;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.stat.rest.BrowserIdentifierMigrationService;
import sk.iway.iwcm.system.ntlm.AuthenticationFilter;
import sk.iway.iwcm.users.devices.AdminDeviceService;
import sk.iway.iwcm.users.devices.DeviceEntity;

/** Verifies that security notices retain their conditions and use data-only action descriptors. */
class DashboardNoticeServiceTest {
    @Test
    void includesAllWarningsAndEscapesDynamicHtmlValues() {
        UserDetailsRepository repository = mock(UserDetailsRepository.class);
        Identity user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.getUserId()).thenReturn(7);
        when(user.getLogin()).thenReturn("tester");
        when(user.isEnabledItem("modUpdate|users.edit_admins")).thenReturn(true);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(prop.getText(anyString(), anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(prop.getText(anyString(), anyString(), anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(prop.getText(eq("system.javaVersionWarningText"), anyString(), anyString()))
            .thenAnswer(invocation -> invocation.getArgument(2));
        when(prop.getText(eq("overview.license.expirationWarning"), anyString())).thenReturn("<a href=\"https://www.webjetcms.sk\">License</a>");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("javaVersion", "8.<script>alert(1)</script>");

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
             MockedStatic<Prop> properties = mockStatic(Prop.class);
             MockedStatic<Tools> tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
             MockedStatic<FileTools> files = mockStatic(FileTools.class);
             MockedStatic<AuthenticationFilter> authentication = mockStatic(AuthenticationFilter.class);
             MockedStatic<BrowserIdentifierMigrationService> migration = mockStatic(BrowserIdentifierMigrationService.class);
             MockedConstruction<IwcmFile> paths = mockConstruction(IwcmFile.class, (file, context) -> when(file.exists()).thenReturn(true))) {
            properties.when(() -> Prop.getInstance(request)).thenReturn(prop);
            tools.when(() -> Tools.getRealPath(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
            constants.when(() -> Constants.getBoolean("2factorAuthEnabled")).thenReturn(true);
            constants.when(() -> Constants.getBoolean("useAmazonSES")).thenReturn(true);
            constants.when(() -> Constants.getInt("javaMinimalVersion")).thenReturn(17);
            constants.when(() -> Constants.getLong("licenseExpiryDate")).thenReturn(System.currentTimeMillis());

            List<Map<String, Object>> result = new DashboardNoticeService(repository, mock(AdminDeviceService.class)).load(user, request);

            assertEquals(List.of("twoFactor", "database", "browserMigration", "update", "java", "license", "amazonSes"), result.stream().map(notice -> notice.get("id")).toList());
            assertEquals("8.&lt;script&gt;alert(1)&lt;/script&gt;", result.get(4).get("bodyHtml"));
            assertTrue(result.get(5).get("bodyHtml").toString().startsWith("<a href="));
            assertEquals("warning", result.get(0).get("severity"));
            for (Map<String, Object> notice : result) {
                assertNotNull(notice.get("description"), "Each notice must contain an explanation");
                assertFalse(notice.get("description").toString().isBlank(), "The explanation must not be empty");
                assertNotNull(notice.get("action"), "Each notice must provide an action");
            }
            assertEquals("popup", ((Map<?, ?>) result.get(0).get("action")).get("type"));
            assertEquals("/admin/v9/settings/stat-browser-migration/", ((Map<?, ?>) result.get(2).get("action")).get("url"));
            assertTrue(result.stream().noneMatch(notice -> notice.containsKey("onclick")));
            verify(repository).getMobileDeviceByUserId(7L);
        }
    }

    /** A restricted administrator must not trigger migration or disabled 2FA lookups. */
    @Test
    void permissionChecksSkipRestrictedNoticeSources() {
        UserDetailsRepository repository = mock(UserDetailsRepository.class);
        Identity user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        Prop prop = mock(Prop.class);
        MockHttpServletRequest request = new MockHttpServletRequest();
        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
             MockedStatic<Prop> properties = mockStatic(Prop.class);
             MockedStatic<Tools> tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
             MockedStatic<BrowserIdentifierMigrationService> migration = mockStatic(BrowserIdentifierMigrationService.class);
             MockedConstruction<IwcmFile> paths = mockConstruction(IwcmFile.class)) {
            properties.when(() -> Prop.getInstance(request)).thenReturn(prop);
            tools.when(() -> Tools.getRealPath(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
            constants.when(() -> Constants.getBoolean("statWebJET7Converted")).thenReturn(true);

            assertTrue(new DashboardNoticeService(repository, mock(AdminDeviceService.class)).load(user, request).isEmpty());
            verifyNoInteractions(repository);
            migration.verifyNoInteractions();
        }
    }

    /** A configured second factor suppresses the setup warning. */
    @Test
    void enabledSecondFactorSuppressesSetupWarning() {
        UserDetailsRepository repository = mock(UserDetailsRepository.class);
        when(repository.getMobileDeviceByUserId(7L)).thenReturn("autotest-secret");
        Identity user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.getUserId()).thenReturn(7);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        MockHttpServletRequest request = new MockHttpServletRequest();
        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
             MockedStatic<Prop> properties = mockStatic(Prop.class);
             MockedStatic<Tools> tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
             MockedStatic<AuthenticationFilter> authentication = mockStatic(AuthenticationFilter.class);
             MockedStatic<BrowserIdentifierMigrationService> migration = mockStatic(BrowserIdentifierMigrationService.class);
             MockedConstruction<IwcmFile> paths = mockConstruction(IwcmFile.class)) {
            properties.when(() -> Prop.getInstance(request)).thenReturn(prop);
            tools.when(() -> Tools.getRealPath(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
            constants.when(() -> Constants.getBoolean("2factorAuthEnabled")).thenReturn(true);
            constants.when(() -> Constants.getBoolean("statWebJET7Converted")).thenReturn(true);

            assertTrue(new DashboardNoticeService(repository, mock(AdminDeviceService.class)).load(user, request).isEmpty());
            verify(repository).getMobileDeviceByUserId(7L);
        }
    }

    @Test
    void deniedRequestsDoNotCheckUserSecurityOrDatabaseState() {
        UserDetailsRepository repository = mock(UserDetailsRepository.class);
        assertThrows(AccessDeniedException.class, () -> new DashboardNoticeService(repository, mock(AdminDeviceService.class)).load(mock(Identity.class), new MockHttpServletRequest()));
        verifyNoInteractions(repository);
    }

    @Test
    void understandsModernAndLegacyJavaVersionStrings() {
        assertEquals(17, DashboardNoticeService.javaMajorVersion("17.0.2"));
        assertEquals(25, DashboardNoticeService.javaMajorVersion("25"));
        assertEquals(8, DashboardNoticeService.javaMajorVersion("1.8.0_202"));
        assertEquals(-1, DashboardNoticeService.javaMajorVersion("unknown"));
        assertEquals(-1, DashboardNoticeService.javaMajorVersion(null));
    }

    /** Security events remain account-owned data and precede ordinary system warnings. */
    @Test
    void embedsAccountSecurityEventsWithoutGenericDismissalActions() {
        var repository = mock(UserDetailsRepository.class);
        var devices = mock(AdminDeviceService.class);
        var user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        var request = new MockHttpServletRequest();
        var prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        var event = new DeviceEntity();
        event.setId(42L);
        when(devices.getActiveEvents(user)).thenReturn(List.of(event));
        try (var constants = mockStatic(Constants.class);
             var properties = mockStatic(Prop.class);
             var tools = mockStatic(Tools.class);
             var files = mockConstruction(IwcmFile.class)) {
            constants.when(() -> Constants.getBoolean("statWebJET7Converted")).thenReturn(true);
            properties.when(() -> Prop.getInstance(request)).thenReturn(prop);
            tools.when(() -> Tools.getRealPath(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
            var notices = new DashboardNoticeService(repository, devices).load(user, request);
            assertEquals(1, notices.size());
            assertEquals("newDevice:42", notices.get(0).get("id"));
            assertEquals("newDevice", notices.get(0).get("kind"));
            assertSame(event, notices.get(0).get("securityEvent"));
            assertFalse(notices.get(0).containsKey("action"));
            assertFalse(notices.get(0).containsKey("bodyHtml"));
            verify(devices).getActiveEvents(user);
        }
    }

    /** Device emails need a trusted admin URL even when password recovery uses a custom method. */
    @ParameterizedTest
    @CsvSource({
        "true,  true,  portal.example.test, example.Custom.reset, true",
        "true,  true,  portal.example.test, '',                   true",
        "true,  true,  cms.example.test,    example.Custom.reset, false",
        "true,  false, portal.example.test, example.Custom.reset, false",
        "false, true,  portal.example.test, example.Custom.reset, false"
    })
    void warnsAboutUnavailableDeviceEmail(boolean canConfigure, boolean detectionEnabled, String host, String resetMethod, boolean expected) {
        var user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.isEnabledItem("menuConfig")).thenReturn(canConfigure);
        var request = new MockHttpServletRequest();
        request.setServerName(host);
        var prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        try (var constants = mockStatic(Constants.class);
             var properties = mockStatic(Prop.class);
             var files = mockConstruction(IwcmFile.class)) {
            properties.when(() -> Prop.getInstance(request)).thenReturn(prop);
            constants.when(Constants::getServletContext).thenReturn(request.getServletContext());
            constants.when(() -> Constants.getBoolean("statWebJET7Converted")).thenReturn(true);
            constants.when(() -> Constants.getBoolean("adminNewDeviceDetectionEnabled")).thenReturn(detectionEnabled);
            constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("cms.example.test");
            constants.when(() -> Constants.getString("sendPasswordMethod")).thenReturn(resetMethod);

            var notices = new DashboardNoticeService(mock(UserDetailsRepository.class), mock(AdminDeviceService.class)).load(user, request);
            assertEquals(expected ? 1 : 0, notices.size());
            if (expected) {
                assertEquals("deviceEmail", notices.get(0).get("id"));
                assertEquals("warning", notices.get(0).get("severity"));
                assertEquals("overview.deviceEmail.warning", notices.get(0).get("description"));
            }
        }
    }

    /** Device-storage failures leave other notices visible and add an error that cannot be dismissed. */
    @Test
    void retainsOrdinaryNoticesWhenDeviceStorageFails() {
        var repository = mock(UserDetailsRepository.class);
        var devices = mock(AdminDeviceService.class);
        var user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        var request = new MockHttpServletRequest();
        var prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(devices.getActiveEvents(user)).thenThrow(new IllegalStateException("Sensitive database details"));
        try (var constants = mockStatic(Constants.class);
             var properties = mockStatic(Prop.class);
             var tools = mockStatic(Tools.class);
             var files = mockConstruction(IwcmFile.class)) {
            properties.when(() -> Prop.getInstance(request)).thenReturn(prop);
            tools.when(() -> Tools.getRealPath(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

            var notices = new DashboardNoticeService(repository, devices).load(user, request);

            assertEquals(List.of("newDeviceUnavailable", "database"), notices.stream().map(notice -> notice.get("id")).toList());
            assertEquals("error", notices.get(0).get("severity"));
            assertEquals("admin.dashboard.newDevice.unavailable.js", notices.get(0).get("description"));
            assertFalse(notices.get(0).containsKey("kind"));
            assertFalse(notices.toString().contains("Sensitive database details"));
        }
    }
}
