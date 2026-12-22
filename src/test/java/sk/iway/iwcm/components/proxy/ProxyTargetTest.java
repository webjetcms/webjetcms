package sk.iway.iwcm.components.proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.Query;

import org.eclipse.persistence.jpa.JpaEntityManager;
import org.eclipse.persistence.queries.ReadAllQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.bind.WebDataBinder;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.components.proxy.jpa.ProxyBean;
import sk.iway.iwcm.components.proxy.jpa.ProxyRepository;
import sk.iway.iwcm.components.proxy.rest.ProxyRestController;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.test.BaseWebjetTest;

class ProxyTargetTest extends BaseWebjetTest {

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

    @ParameterizedTest
    @ValueSource(strings = {"shop/", "^/shop/", "^shop/$", "$", "^$", "/shop/?x=1", "/ok/\r\nshop/", "  \n "})
    void rejectsMalformedLocalRules(String local) {
        assertEquals("localUrl", ProxyTarget.invalidField(mapping(local, "/remote/")));
    }

    @Test
    void trimsSingleRulesAndKeepsSuffixesWithoutLeadingSlashes() {
        ProxyBean proxy = mapping("  /shop/  ", "/remote/");
        assertNull(ProxyTarget.invalidField(proxy));
        assertEquals("/remote/item", new ProxyTarget(proxy, "/shop/item", null).requestUri().getPath());
        proxy.setLocalUrl(".jsp$");
        assertNull(ProxyTarget.invalidField(proxy));
        assertEquals("/remote/", new ProxyTarget(proxy, "/shop/item.jsp", null).requestUri().getPath());
    }

    @Test
    void allowsExplicitProtocolOnlyForHttpClients() {
        ProxyBean proxy = mapping("/shop/", "/remote/");
        proxy.setRemoteServer("https://example.org");
        assertNull(ProxyTarget.invalidField(proxy));
        proxy.setProxyMethod("ProxyBySocket");
        assertEquals("remoteServer", ProxyTarget.invalidField(proxy));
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
        assertNull(target.resolveRedirect(target.requestUri(), "/remote-other/item"));
        assertEquals("/local/next", target.localRedirect(target.resolveRedirect(target.requestUri(), "/remote/next"), ""));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"ProxyBySocket", "unknown"})
    void keepsLegacySocketMapping(String method) {
        ProxyBean proxy = mapping("/local", "/remote/");
        proxy.setProxyMethod(method);
        assertNull(ProxyTarget.invalidField(proxy));
        assertEquals("/local", ProxyDB.matchLocalUrl(proxy, "/local-item"));
        proxy.setRemoteServer("https://example.org");
        assertEquals("remoteServer", ProxyTarget.invalidField(proxy));
    }

    @Test
    void rejectsIncompatiblePrefixesBeforeOpeningADatabaseConnection() {
        ProxyDB proxyDB = mock(ProxyDB.class, CALLS_REAL_METHODS);
        try (var database = mockStatic(DBPool.class)) {
            assertFalse(proxyDB.saveProxy(mapping("/local/", "/remote")));
            assertFalse(proxyDB.saveProxy(mapping("shop/", "/remote/")));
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
                () -> controller.insertItem(proxy));
        assertEquals("Invalid mapping", error.getMessage());
    }

    /** A neighbouring URL can match a later rule or fall through to a CMS page. */
    @Test
    void matchesWholeHttpPathSegmentsAndPreservesLegacySocketPrefixes() {
        ProxyBean proxy = mapping("/shop\n/shop-help", "/catalog");
        assertNull(ProxyDB.matchLocalUrl(proxy, "/shopping"));
        assertEquals("/catalog/faq", new ProxyTarget(proxy, "/shop-help/faq", null).requestUri().getPath());
        proxy.setProxyMethod("ProxyBySocket");
        assertEquals("/shop", ProxyDB.matchLocalUrl(proxy, "/shopping"));
    }

    /** Import lookup accepts a partial row and persistence checks the merged mapping. */
    @Test
    void importsSelectedColumnsIntoAnExistingProxy() throws Exception {
        ProxyBean original = mapping("/local/", "/remote/");
        original.setId(1L);
        original.setKeepCropEnd(true);
        original.setKeepCropStart(true);
        ProxyRepository repository = mock(ProxyRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.of(original));
        when(repository.existsById(1L)).thenReturn(true);
        when(repository.save(original)).thenReturn(original);
        var controller = new ProxyRestController(repository) {
            void bindImport(DatatableRequest<Long, ProxyBean> data) {
                initBinder(new MockHttpServletRequest("POST", "/admin/rest/proxy/editor"), new WebDataBinder(data));
            }
        };
        ProxyBean row = new ProxyBean();
        row.setName("example");
        row.setId(1L);
        row.setEncoding("utf-8");
        DatatableRequest<Long, ProxyBean> data = new DatatableRequest<>();
        data.setData(Map.of(1L, row));
        data.setDztotalchunkcount(1);
        data.setImportedColumns(Set.of("name", "encoding", "keepCropStart"));
        JpaEntityManager manager = mock(JpaEntityManager.class);
        Query query = mock(Query.class);
        when(manager.createQuery(any(ReadAllQuery.class))).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(original));
        try (var jpa = mockStatic(JpaTools.class)) {
            jpa.when(() -> JpaTools.getSpringEntityManager(ProxyBean.class)).thenReturn(manager);
            controller.bindImport(data);
            assertEquals(List.of(original), controller.findItemBy("name", row));
            ProxyBean saved = controller.editItem(row, 1L);
            assertEquals("utf-8", saved.getEncoding());
            assertEquals(443, saved.getRemotePort());
            assertFalse(saved.isKeepCropStart());
            assertTrue(saved.isKeepCropEnd());
        } finally {
            controller.getOne(-1L);
        }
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
