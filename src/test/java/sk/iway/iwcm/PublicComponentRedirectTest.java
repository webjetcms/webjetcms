package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.view.RedirectView;

import sk.iway.iwcm.common.EmailToolsForCore;
import sk.iway.iwcm.common.RedirectUrlTools;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.dmail.Sender;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.inquiry.InquiryDB;
import sk.iway.iwcm.qa.QABean;
import sk.iway.iwcm.qa.QADB;
import sk.iway.iwcm.system.spring.webjet_component.WebjetViewResolver;

class PublicComponentRedirectTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"https://example.invalid/", "//example.invalid/", "///", "/%2Fpage",
            "/%252fpage", "/%5Cpage", "/%09page", "https%3Apage", "/%2e%2e/page", "/%", " /page"})
    void rejectsInvalidLocalPaths(String value) {
        assertNull(RedirectUrlTools.getPath(value, ""));
    }

    @Test
    void preservesEncodedLocalPathAndQuery() {
        String page = "nov%C3%A1%20strana?next=%2Fdetail%2F#obsah";
        assertEquals("/ctx/" + page, RedirectUrlTools.getPath("old/../" + page, "/ctx"));
        assertEquals("/ctx/" + page, RedirectUrlTools.getPath("/ctx/" + page, "/ctx"));
        assertEquals("/" + page, RedirectUrlTools.getPath("/" + page, "/ctx"));
    }

    @Test
    void configuredHostsMatchWholeDomainLabels() {
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            String page = "https://shop.example.invalid:8443/path?q=1#top";
            config.when(() -> Constants.getString("allowedExternalHosts")).thenReturn("");
            assertNull(RedirectUrlTools.getTarget(page, "/ctx", true));
            config.when(() -> Constants.getString("allowedExternalHosts")).thenReturn(" Example.INVALID,\nother.test ");
            assertEquals(page, RedirectUrlTools.getTarget(page, "/ctx", true));
            assertNull(RedirectUrlTools.getPath(page, "/ctx"));
            for (String url : List.of("http://example.invalid", "https://OTHER.test/news", "https://a.b.other.test")) {
                assertEquals(url, RedirectUrlTools.getTarget(url, "", true));
            }
            for (String url : List.of("https://notexample.invalid", "https://example.invalid.other.invalid",
                    "https://other.invalid/?host=example.invalid", "https://other.invalid@example.invalid",
                    "//example.invalid/news", "ftp://example.invalid/news")) {
                assertNull(RedirectUrlTools.getTarget(url, "", true), url);
            }
        }
    }

    @Test
    void questionAndPollUseTheirDefaultResultForExternalTargets() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("forward", "//example.invalid/");
        request.setParameter("resultUrl", "//example.invalid/");
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (var showDoc = mockStatic(ShowDoc.class); var spam = mockStatic(SpamProtection.class)) {
            assertEquals("redirect:/components/qa/admin_answer_result", QADB.addQuestion(new QABean(), request, response));
            assertEquals("/components/inquiry/fail", InquiryDB.saveAnswer(request, response));
        }
    }

    @Test
    void questionAndPollAppendStatusBeforeFragment() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("forward", "/questions?lang=sk#form");
        request.setParameter("resultUrl", "/poll?lang=sk#result");
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (var showDoc = mockStatic(ShowDoc.class); var spam = mockStatic(SpamProtection.class)) {
            assertEquals("redirect:/questions?lang=sk&qasend=fail#form", QADB.addQuestion(new QABean(), request, response));
            assertEquals("redirect:/poll?lang=sk&fail=1&qID=-1#result", InquiryDB.saveAnswer(request, response));
            showDoc.when(() -> ShowDoc.getXssRedirectUrl(request)).thenReturn("/questions");
            assertEquals("redirect:/questions?lang=sk&qasend=xss#form", QADB.addQuestion(new QABean(), request, response));
        }
    }

    @Test
    void questionAndPollCanReturnToConfiguredSubdomain() throws Exception {
        String page = "https://help.example.invalid/result?lang=sk";
        var request = new MockHttpServletRequest();
        request.setParameter("forward", page);
        request.setParameter("resultUrl", page);
        var response = new MockHttpServletResponse();
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var showDoc = mockStatic(ShowDoc.class); var spam = mockStatic(SpamProtection.class)) {
            config.when(() -> Constants.getString("allowedExternalHosts")).thenReturn("example.invalid");
            assertEquals("redirect:" + page + "&qasend=fail", QADB.addQuestion(new QABean(), request, response));
            assertEquals("redirect:" + page + "&fail=1&qID=-1", InquiryDB.saveAnswer(request, response));
        }
    }

    @Test
    void viewResolverPreservesTheValidatedTarget() throws Exception {
        WebjetViewResolver resolver = new WebjetViewResolver();
        resolver.setViewResolvers(new ArrayList<>());
        String path = "/help/redirect:/notes?topic=redirect:";
        RedirectView view = (RedirectView) resolver.resolveViewName("redirect:" + path, Locale.ROOT);
        assertEquals(path, view.getUrl());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void campaignRedirectsFollowCurrentExternalLinkSetting(boolean replaceExternalLinks) throws Exception {
        String path = "/novinky?a=sk#obsah";
        var request = new MockHttpServletRequest();
        request.setParameter("campaign", "click-id");
        try (var stats = mockStatic(EmailToolsForCore.class); var sender = mockStatic(Sender.class);
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            stats.when(() -> EmailToolsForCore.handleDmailTracking(anyString(), any(), any())).thenCallRealMethod();
            stats.when(() -> EmailToolsForCore.redirectDmailClick(anyInt(), anyString(), any(), any())).thenCallRealMethod();
            sender.when(() -> Sender.getEmailIdFromClickHash("click-id")).thenReturn(42);
            config.when(() -> Constants.getString("dmailStatParam")).thenReturn("campaign");
            config.when(() -> Constants.getBoolean("replaceExternalLinks")).thenReturn(replaceExternalLinks);
            config.when(() -> Constants.getString("allowedExternalHosts")).thenReturn("example.invalid");
            for (String invalid : List.of("https://other.invalid/news", Tools.base64Encode("https://other.invalid/news"),
                    "//example.invalid/", Tools.base64Encode("/%2fpage"), Tools.base64Encode("mailto:info@example.invalid"), "invalid!")) {
                var response = new MockHttpServletResponse();
                request.setParameter("extURL", invalid);
                assertTrue(EmailToolsForCore.handleDmailTracking("/", request, response));
                assertEquals(400, response.getStatus());
                assertNull(response.getRedirectedUrl());
            }
            stats.verify(() -> EmailToolsForCore.addStatClick(anyInt(), any(), any(), any(), any()), never());
            String external = "https://example.invalid/news?a=1&b=2#top";
            for (String link : List.of(external, Tools.base64Encode(external).replace('=', '|'))) {
                var response = new MockHttpServletResponse();
                request.setParameter("extURL", link);
                assertTrue(EmailToolsForCore.handleDmailTracking("/", request, response));
                if (replaceExternalLinks) {
                    assertEquals(external, response.getRedirectedUrl());
                    stats.verify(() -> EmailToolsForCore.addStatClick(42, external, null, request, response));
                } else {
                    assertEquals(400, response.getStatus());
                    assertNull(response.getRedirectedUrl());
                    stats.verify(() -> EmailToolsForCore.addStatClick(anyInt(), any(), any(), any(), any()), never());
                }
            }
            for (String local : List.of(path, Tools.base64Encode(path).replace('=', '|'))) {
                var response = new MockHttpServletResponse();
                request.setParameter("extURL", local);
                assertTrue(EmailToolsForCore.handleDmailTracking("/", request, response));
                assertEquals(path, response.getRedirectedUrl());
                stats.verify(() -> EmailToolsForCore.addStatClick(42, path, null, request, response));
            }
        }
    }

    @Test
    void campaignOpenAndDirectClickContinueToRequestedResource() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        try (var stats = mockStatic(EmailToolsForCore.class); var sender = mockStatic(Sender.class);
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            stats.when(() -> EmailToolsForCore.handleDmailTracking(anyString(), any(), any())).thenCallRealMethod();
            config.when(() -> Constants.getString("dmailTrackopenGif")).thenReturn("/track.gif");
            config.when(() -> Constants.getString("dmailStatParam")).thenReturn("campaign");
            request.setParameter("emailId", "7");
            assertFalse(EmailToolsForCore.handleDmailTracking("/track.gif", request, response));
            stats.verify(() -> EmailToolsForCore.addStatOpen(7));
            sender.verifyNoInteractions();

            request.setParameter("campaign", "unknown");
            request.setParameter("extURL", "/news");
            sender.when(() -> Sender.getEmailIdFromClickHash("unknown")).thenReturn(-1);
            assertFalse(EmailToolsForCore.handleDmailTracking("/", request, response));
            stats.verify(() -> EmailToolsForCore.redirectDmailClick(anyInt(), anyString(), any(), any()), never());
            stats.verify(() -> EmailToolsForCore.addStatClick(anyInt(), any(), any(), any(), any()), never());

            request.removeParameter("extURL");
            request.setParameter("campaign", "click-id");
            request.setQueryString("edition=2&campaign=click-id");
            sender.when(() -> Sender.getEmailIdFromClickHash("click-id")).thenReturn(42);
            assertFalse(EmailToolsForCore.handleDmailTracking("/news", request, response));
            stats.verify(() -> EmailToolsForCore.addStatClick(42, "/news", "edition=2&campaign=click-id", request, response));
            assertFalse(response.isCommitted());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void senderWrapsExternalLinksOnlyWhenEnabled(boolean replaceExternalLinks) {
        String baseHref = "https://cms.invalid";
        String destination = "https://example.invalid/news";
        String external = "<a href=\"" + destination + "\">news</a>";
        String local = "<a href=\"/events\">events</a>";
        String other = "<a href=\"https://other.invalid/news\">other</a>";
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                     when(query.forString(anyString(), eq(42))).thenReturn("click-id"))) {
            config.when(() -> Constants.getBoolean("replaceExternalLinks")).thenReturn(replaceExternalLinks);
            config.when(() -> Constants.getString("allowedExternalHosts")).thenReturn("example.invalid");
            String tracking = "?" + Constants.getString("dmailStatParam") + "=click-id";
            String expectedHref = destination;
            if (replaceExternalLinks) {
                String encoded = Tools.base64Encode(destination).replace('=', '|');
                expectedHref = baseHref + tracking + "&extURL=" + Tools.URLEncode(encoded);
            }
            assertEquals("<a href=\"" + expectedHref + "\">news</a><a href=\"/events" + tracking + "\">events</a>" + other,
                    Sender.addClickInfo(external + local + other, 42, baseHref));
        }
    }
}
