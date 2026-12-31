package sk.iway.iwcm.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.EditorToolsForCore;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.system.spring.services.WebjetSecurityService;
import sk.iway.iwcm.system.spring.webjet_component.WebjetComponentParser;

class EditorDataAscTest {

    private RequestBean originalBean;

    @BeforeEach
    void saveContext() {
        originalBean = SetCharacterEncodingFilter.getCurrentRequestBean();
        SetCharacterEncodingFilter.setCurrentRequestBean(null);
    }

    @AfterEach
    void restoreContext() {
        SetCharacterEncodingFilter.setCurrentRequestBean(originalBean);
    }

    @ParameterizedTest
    @CsvSource({
        "false,false,false", "false,false,true", "false,true,false", "false,true,true",
        "true,false,false", "true,false,true", "true,true,false", "true,true,true"
    })
    void restoresExistingContextAfterSuccessOrFailure(boolean hasRequest, boolean isLucene, boolean fail) {
        HttpServletRequest request = null;
        if (hasRequest) request = new MockHttpServletRequest();
        HttpServletRequest expectedRequest = request;
        RequestBean bean = new RequestBean();
        bean.setRequest(request);
        bean.setDomain("tenant-a.example");
        bean.setUserId(42);
        SetCharacterEncodingFilter.setCurrentRequestBean(bean);
        EditorForm form = new EditorForm();
        form.setGroupId(7);
        form.setVirtualPath("/indexed-page.html");
        GroupDetails group = new GroupDetails();
        group.setDomainName("tenant-b.example");
        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getGroup(7)).thenReturn(group);

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<GroupsDB> groupInstances = mockStatic(GroupsDB.class);
                MockedStatic<DocDB> documents = mockStatic(DocDB.class);
                MockedStatic<EditorToolsForCore> editor = mockStatic(EditorToolsForCore.class)) {
            constants.when(() -> Constants.getString(anyString())).thenReturn("");
            constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
            groupInstances.when(GroupsDB::getInstance).thenReturn(groups);
            documents.when(() -> DocDB.getDomain(any(HttpServletRequest.class)))
                    .thenAnswer(invocation -> ((HttpServletRequest) invocation.getArgument(0)).getServerName());
            editor.when(() -> EditorToolsForCore.getDataAsc(eq("source"), eq(form), eq(isLucene), any()))
                    .thenAnswer(invocation -> {
                        HttpServletRequest actualRequest = invocation.getArgument(3);
                        if (hasRequest && isLucene == false) {
                            assertSame(expectedRequest, actualRequest);
                            assertSame(bean, SetCharacterEncodingFilter.getCurrentRequestBean());
                        }
                        else {
                            assertNotNull(actualRequest);
                            assertNotNull(actualRequest.getSession());
                            assertEquals("tenant-b.example", actualRequest.getServerName());
                            if (hasRequest) assertNotSame(expectedRequest, actualRequest);
                            assertNotSame(bean, SetCharacterEncodingFilter.getCurrentRequestBean());
                            assertEquals("tenant-b.example", CloudToolsForCore.getDomainName());
                        }
                        assertEquals("tenant-a.example", bean.getDomain());
                        assertEquals(42, bean.getUserId());
                        if (fail) throw new IllegalStateException("Preparation failed");
                        return "prepared";
                    });

            if (fail) {
                assertThrows(IllegalStateException.class, () -> EditorDB.getDataAsc("source", form, isLucene));
            } else {
                assertEquals("prepared", EditorDB.getDataAsc("source", form, isLucene));
            }
            assertSame(bean, SetCharacterEncodingFilter.getCurrentRequestBean());
            assertEquals("tenant-a.example", bean.getDomain());
            assertEquals(42, bean.getUserId());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void luceneRendersAnonymouslyAndRestoresCallerSecurityContext(boolean fail) {
        SecurityContext originalSecurityContext = SecurityContextHolder.getContext();
        SecurityContext adminContext = SecurityContextHolder.createEmptyContext();
        adminContext.setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", "password", List.of(new SimpleGrantedAuthority("ROLE_Group_admin"))));
        SecurityContextHolder.setContext(adminContext);

        RequestBean callerBean = new RequestBean();
        callerBean.setRequest(new MockHttpServletRequest());
        Identity admin = new Identity();
        admin.setAdmin(true);
        callerBean.getRequest().getSession().setAttribute(Constants.USER_KEY, admin);
        SetCharacterEncodingFilter.setCurrentRequestBean(callerBean);
        EditorForm form = new EditorForm();

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<DocDB> documents = mockStatic(DocDB.class);
                MockedStatic<EditorToolsForCore> editor = mockStatic(EditorToolsForCore.class)) {
            constants.when(() -> Constants.getString(anyString())).thenReturn("");
            constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
            documents.when(() -> DocDB.getDomain(any(HttpServletRequest.class))).thenReturn("");
            editor.when(() -> EditorToolsForCore.getDataAsc(eq("source"), eq(form), eq(true), any()))
                    .thenAnswer(invocation -> {
                        HttpServletRequest renderingRequest = invocation.getArgument(3);
                        assertNotSame(callerBean.getRequest(), renderingRequest);
                        assertNull(SecurityContextHolder.getContext().getAuthentication());
                        WebjetSecurityService security = new WebjetSecurityService(
                                renderingRequest.getSession(), renderingRequest);
                        assertFalse(security.isLogged());
                        assertFalse(security.isAdmin());
                        if (fail) throw new IllegalStateException("Rendering failed");
                        return "prepared";
                    });

            assertTrue(new WebjetSecurityService(callerBean.getRequest().getSession(), callerBean.getRequest()).isAdmin());
            if (fail) {
                assertThrows(IllegalStateException.class, () -> EditorDB.getDataAsc("source", form, true));
            } else {
                assertEquals("prepared", EditorDB.getDataAsc("source", form, true));
            }
            assertSame(adminContext, SecurityContextHolder.getContext());
            assertSame(callerBean, SetCharacterEncodingFilter.getCurrentRequestBean());
        } finally {
            SecurityContextHolder.setContext(originalSecurityContext);
        }
    }

    @ParameterizedTest
    @CsvSource(value = {
        "/products/detail.html,example.com,true,configured.example,/products/detail.html,example.com",
        "'',example.com,true,'',/LuceneFulltextSearch,example.com",
        "NULL,example.com,true,'',/LuceneFulltextSearch,example.com",
        "'   ',NULL,true,www.example.com,/LuceneFulltextSearch,www.example.com",
        "/products/,NULL,false,https://www.example.com:8443,/products/,www.example.com",
        "/products/,NULL,false,'',/products/,''",
        "/products/,NULL,false,http://[invalid,/products/,''"
    }, nullValues = "NULL")
    void mockUsesPagePathAndGroupDomainWithFallbacks(String virtualPath, String domain, boolean groupExists, String configuredServerName,
            String expectedPath, String expectedDomain) {
        EditorForm form = new EditorForm();
        form.setVirtualPath(virtualPath);
        form.setGroupId(7);
        GroupDetails group = new GroupDetails();
        group.setDomainName(domain);
        GroupsDB groups = mock(GroupsDB.class);
        if (groupExists) when(groups.getGroup(7)).thenReturn(group);

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<GroupsDB> groupInstances = mockStatic(GroupsDB.class);
                MockedStatic<DocDB> documents = mockStatic(DocDB.class);
                MockedStatic<EditorToolsForCore> editor = mockStatic(EditorToolsForCore.class)) {
            constants.when(() -> Constants.getString(anyString())).thenReturn("");
            constants.when(() -> Constants.getString("httpServerName")).thenReturn(configuredServerName);
            constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
            groupInstances.when(GroupsDB::getInstance).thenReturn(groups);
            documents.when(() -> DocDB.getDomain(any(HttpServletRequest.class)))
                    .thenAnswer(invocation -> ((HttpServletRequest) invocation.getArgument(0)).getServerName());
            editor.when(() -> EditorToolsForCore.getDataAsc(eq("source"), eq(form), eq(true), any()))
                    .thenAnswer(invocation -> {
                        HttpServletRequest request = invocation.getArgument(3);
                        assertEquals(expectedPath, request.getRequestURI());
                        assertEquals(expectedDomain, request.getServerName());
                        assertNotNull(request.getSession());
                        RequestBean bean = SetCharacterEncodingFilter.getCurrentRequestBean();
                        assertEquals(expectedPath, bean.getUrl());
                        assertEquals(expectedDomain, bean.getDomain());
                        return "prepared";
                    });

            assertEquals("prepared", EditorDB.getDataAsc("source", form, true));
            verify(groups).getGroup(7);
            assertNull(SetCharacterEncodingFilter.getCurrentRequestBean());
        }
    }

    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void closesRenderingEntityManagersWithoutClosingCallerEntityManagers(boolean hasCallerManagers, boolean fail) {
        EditorForm form = new EditorForm();
        EntityManagerFactory factory = mock(EntityManagerFactory.class);
        EntityManager manager = mock(EntityManager.class);
        EntityTransaction transaction = mock(EntityTransaction.class);
        when(manager.isOpen()).thenReturn(true);
        when(manager.getTransaction()).thenReturn(transaction);
        when(transaction.isActive()).thenReturn(true);
        EntityManager renderingManager = mock(EntityManager.class);
        EntityTransaction renderingTransaction = mock(EntityTransaction.class);
        when(factory.createEntityManager()).thenReturn(renderingManager);
        when(renderingManager.isOpen()).thenReturn(true);
        when(renderingManager.getTransaction()).thenReturn(renderingTransaction);
        when(renderingTransaction.isActive()).thenReturn(true);
        @SuppressWarnings("unchecked")
        ThreadLocal<Map<EntityManagerFactory, EntityManager>> managers =
                (ThreadLocal<Map<EntityManagerFactory, EntityManager>>) ReflectionTestUtils.getField(
                        SetCharacterEncodingFilter.class, "threadEntityManagers");
        Map<EntityManagerFactory, EntityManager> originalManagers = managers.get();
        Map<EntityManagerFactory, EntityManager> callerManagers = null;
        if (hasCallerManagers) callerManagers = Map.of(factory, manager);
        if (callerManagers == null) managers.remove();
        else managers.set(callerManagers);

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<DBPool> database = mockStatic(DBPool.class);
                MockedStatic<DocDB> documents = mockStatic(DocDB.class);
                MockedStatic<EditorToolsForCore> editor = mockStatic(EditorToolsForCore.class)) {
            constants.when(() -> Constants.getString(anyString())).thenReturn("");
            constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
            database.when(() -> DBPool.getEntityManagerFactory("iwcm")).thenReturn(factory);
            documents.when(() -> DocDB.getDomain(any(HttpServletRequest.class))).thenReturn("");
            editor.when(() -> EditorToolsForCore.getDataAsc(eq("source"), eq(form), eq(true), any()))
                    .thenAnswer(invocation -> {
                        HttpServletRequest request = invocation.getArgument(3);
                        assertNotNull(request);
                        assertNotNull(request.getSession());
                        assertEquals("", request.getServerName());
                        assertEquals("/LuceneFulltextSearch", request.getServletPath());
                        assertNotNull(SetCharacterEncodingFilter.getCurrentRequestBean());
                        assertSame(renderingManager, SetCharacterEncodingFilter.getEntityManager());
                        if (fail) throw new IllegalStateException("Preparation failed");
                        return "prepared";
                    });

            if (fail) {
                assertThrows(IllegalStateException.class, () -> EditorDB.getDataAsc("source", form, true));
            } else {
                assertEquals("prepared", EditorDB.getDataAsc("source", form, true));
            }
            assertNull(SetCharacterEncodingFilter.getCurrentRequestBean());
            assertSame(callerManagers, managers.get());
            verify(renderingTransaction).rollback();
            verify(renderingManager).close();
            verify(manager, never()).close();
            verify(transaction, never()).rollback();
        } finally {
            if (originalManagers == null) managers.remove();
            else managers.set(originalManagers);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/webjet"})
    void backgroundMockUsesServletContextDispatcherWithoutLoopback(String contextPath) throws Exception {
        Thread caller = Thread.currentThread();
        ServletContext servletContext = mock(ServletContext.class);
        when(servletContext.getContextPath()).thenReturn(contextPath);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(servletContext.getRequestDispatcher("/components/_common/fulltext_preview.jsp")).thenReturn(dispatcher);
        doAnswer(invocation -> {
            HttpServletRequest request = invocation.getArgument(0);
            HttpServletResponse response = invocation.getArgument(1);
            assertSame(caller, Thread.currentThread());
            assertEquals("GET", request.getMethod());
            assertFalse(request.isAsyncSupported());
            assertFalse(request.isAsyncStarted());
            assertSame(servletContext, request.getServletContext());
            assertSame(servletContext, request.getSession().getServletContext());
            assertEquals(contextPath, request.getContextPath());
            assertEquals("/background.html", request.getServletPath());
            assertEquals(contextPath + "/background.html", request.getRequestURI());
            assertEquals("/background.html", SetCharacterEncodingFilter.getCurrentRequestBean().getUrl());
            assertNull(new WebjetComponentParser().getRedirectLocation(response));
            response.getWriter().write("<p>Application rendered on the calling thread</p>");
            return null;
        }).when(dispatcher).include(any(), any());
        EditorForm form = new EditorForm();
        form.setVirtualPath("/background.html");

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<DocDB> documents = mockStatic(DocDB.class);
                MockedStatic<EditorToolsForCore> editor = mockStatic(EditorToolsForCore.class, CALLS_REAL_METHODS);
                MockedStatic<Tools> tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getString(anyString())).thenReturn("");
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            documents.when(() -> DocDB.getDomain(any(HttpServletRequest.class))).thenReturn("");
            editor.when(() -> EditorToolsForCore.getDataAsc(eq("source"), eq(form), eq(true), any()))
                    .thenAnswer(invocation -> EditorToolsForCore.renderIncludes("source", false, invocation.getArgument(3)));
            tools.when(() -> Tools.downloadUrl(anyString())).thenThrow(new AssertionError("Loopback must not be used"));
            tools.clearInvocations();

            assertEquals("<p>Application rendered on the calling thread</p>", EditorDB.getDataAsc("source", form, true));
            tools.verify(() -> Tools.downloadUrl(anyString()), never());
            verify(dispatcher).include(any(), any());
            assertNull(SetCharacterEncodingFilter.getCurrentRequestBean());
        }
    }
}
