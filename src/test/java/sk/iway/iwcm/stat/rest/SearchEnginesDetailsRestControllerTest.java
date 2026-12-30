package sk.iway.iwcm.stat.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.stat.FilterHeaderDto;
import sk.iway.iwcm.stat.StatTableDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.services.WebjetSecurityService;

class SearchEnginesDetailsRestControllerTest {
    /** Only statistics users may request visits outside the current SEO domain. */
    @ParameterizedTest
    @CsvSource(useHeadersInDisplayName = true, textBlock = """
        cmp_stat, cmp_seo, currentDomainOnly, allowed, domainOnly
        false,    false,   true,              false,   false
        false,    true,    ,                  true,    true
        false,    true,    false,             true,    true
        false,    true,    true,              true,    true
        true,     false,   ,                  true,    false
        true,     false,   true,              true,    true
        true,     true,    false,             true,    false
        true,     true,    true,              true,    true
        """)
    void checksAccessAndVisitScope(boolean stat, boolean seo, String requested, boolean allowed, boolean domainOnly) {
        var request = new MockHttpServletRequest();
        if (requested != null) request.setParameter("currentDomainOnly", requested);
        var user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.isEnabledItem("cmp_stat")).thenReturn(stat);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        var roles = new ArrayList<SimpleGrantedAuthority>();
        if (stat) roles.add(new SimpleGrantedAuthority("ROLE_Permission_cmp_stat"));
        if (seo) roles.add(new SimpleGrantedAuthority("ROLE_Permission_cmp_seo"));
        var security = new WebjetSecurityService(request.getSession(), request);
        try (var modules = mockStatic(Modules.class); var visits = mockStatic(StatTableDB.class)) {
            var catalog = mock(Modules.class);
            modules.when(Modules::getInstance).thenReturn(catalog);
            when(catalog.isAllowedForDomain(anyString())).thenReturn(true);
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin", null, roles));
            var controller = spy(new SearchEnginesDetailsRestController());
            doReturn(request).when(controller).getRequest();
            assertEquals(allowed, security.checkAccessAllowedOnController(controller));
            if (!allowed) return;

            if (requested == null) controller.getAllItems(null);
            else controller.searchItem(Map.of(), null, null);
            visits.verify(() -> StatTableDB.getQueries(any(FilterHeaderDto.class), eq(domainOnly)));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
