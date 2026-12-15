package sk.iway.iwcm.components.proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.validation.BeanPropertyBindingResult;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.components.proxy.jpa.ProxyBean;
import sk.iway.iwcm.components.proxy.rest.ProxyRestController;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.ProcessItemAction;

class ProxyTargetTest {

    @ParameterizedTest
    @CsvSource({
        "/local/, /remote/, /local/item, /remote/item",
        "/local/, /, /local/item, /item",
        "/local, /remote, /local/item, /remote/item",
        "^/local/$, /remote, /local/, /remote",
        "/local/$, /remote/report-, /other/local/, /remote/report-"
    })
    void acceptsCompatibleMappings(String local, String remote, String request, String expected) {
        ProxyBean proxy = mapping(local, remote);
        assertNull(ProxyTarget.invalidField(proxy));
        assertEquals(expected, new ProxyTarget(proxy, request, null).requestUri().getRawPath());
    }

    @ParameterizedTest
    @CsvSource({
        "/local/, /remote",
        "/local/, /remote/report-",
        "/local, /remote/"
    })
    void rejectsIncompatiblePrefixesOnSaveAndAtRuntime(String local, String remote) {
        ProxyBean proxy = mapping(local, remote);
        assertThrows(IllegalArgumentException.class, () -> new ProxyTarget(proxy, "/local/item", null));
        assertEquals("localUrl", ProxyTarget.invalidField(proxy));
    }

    @Test
    void checksEveryPrefixButSkipsExactAndSuffixRules() {
        ProxyBean proxy = mapping("^/page/$\r\n/end/$\r\n/first\r\n  /local/  ", "/remote");
        proxy.setProxyMethod("ProxyByHttpClient");
        assertEquals("localUrl", ProxyTarget.invalidField(proxy));

        proxy.setLocalUrl("^/page/$\r\n/end/$\r\n/first\r\n  /local  ");
        assertNull(ProxyTarget.invalidField(proxy));
        assertEquals("/remote/item", new ProxyTarget(proxy, "/local/item", null).requestUri().getRawPath());
    }

    @Test
    void ignoresBlankLinesAroundASinglePrefix() {
        ProxyBean proxy = mapping("\r\n/local/\r\n", "/remote/");
        assertNull(ProxyTarget.invalidField(proxy));
        assertEquals("/remote/item", new ProxyTarget(proxy, "/local/item", null).requestUri().getRawPath());
    }

    @Test
    void preservesDirectoryBoundaryForRequestsAndRedirects() {
        ProxyBean proxy = mapping("/local", "/remote");
        assertThrows(IllegalArgumentException.class, () -> new ProxyTarget(proxy, "/locality", null));
        ProxyTarget target = new ProxyTarget(proxy, "/local/item", null);
        assertNull(target.localRedirect("/remote-other/item", ""));
        assertEquals("/local/next", target.localRedirect("/remote/next", ""));
    }

    @Test
    void keepsLegacySocketMapping() {
        ProxyBean proxy = mapping("/local/", "/remote/report-");
        proxy.setProxyMethod("ProxyBySocket");
        assertNull(ProxyTarget.invalidField(proxy));
    }

    @Test
    void rejectsIncompatiblePrefixesBeforeOpeningADatabaseConnection() {
        ProxyDB proxyDB = mock(ProxyDB.class, CALLS_REAL_METHODS);
        try (var database = mockStatic(DBPool.class)) {
            assertFalse(proxyDB.saveProxy(mapping("/local/", "/remote")));
            database.verifyNoInteractions();
        }
    }

    @Test
    void reportsTheEditorFieldAndRejectsTheCompletedEntity() {
        Prop prop = mock(Prop.class);
        when(prop.getText("components.proxy.invalid.localUrl")).thenReturn("Invalid mapping");
        ProxyRestController controller = new ProxyRestController(null) {
            @Override
            public Prop getProp() {
                return prop;
            }
        };
        ProxyBean proxy = mapping("/local/", "/remote");
        DatatableRequest<Long, ProxyBean> request = new DatatableRequest<>();
        request.setAction("edit");
        request.setErrorField(proxy);
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(request, "request");
        controller.validateEditor(null, request, null, errors, 1L, proxy);
        assertEquals("Invalid mapping", errors.getFieldError("errorField.localUrl").getDefaultMessage());
        RuntimeException error = assertThrows(RuntimeException.class,
                () -> controller.processToEntity(proxy, ProcessItemAction.EDIT));
        assertEquals("Invalid mapping", error.getMessage());
    }

    private static ProxyBean mapping(String local, String remote) {
        ProxyBean proxy = new ProxyBean();
        proxy.setProxyMethod("ProxyByHttpClient4");
        proxy.setLocalUrl(local);
        proxy.setRemoteServer("example.org");
        proxy.setRemotePort(443);
        proxy.setRemoteUrl(remote);
        return proxy;
    }
}
