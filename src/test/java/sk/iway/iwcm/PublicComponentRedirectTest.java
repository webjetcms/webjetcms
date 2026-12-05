package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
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
import sk.iway.iwcm.common.LocalRedirect;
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
        assertNull(LocalRedirect.getPath(value, ""));
    }

    @Test
    void preservesEncodedLocalPathAndQuery() {
        String page = "nov%C3%A1%20strana?next=%2Fdetail%2F#obsah";
        assertEquals("/ctx/" + page, LocalRedirect.getPath("old/../" + page, "/ctx"));
        assertEquals("/ctx/" + page, LocalRedirect.getPath("/ctx/" + page, "/ctx"));
        assertEquals("/" + page, LocalRedirect.getPath("/" + page, "/ctx"));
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
    void viewResolverPreservesTheValidatedTarget() throws Exception {
        WebjetViewResolver resolver = new WebjetViewResolver();
        resolver.setViewResolvers(new ArrayList<>());
        String path = "/help/redirect:/notes?topic=redirect:";
        RedirectView view = (RedirectView) resolver.resolveViewName("redirect:" + path, Locale.ROOT);
        assertEquals(path, view.getUrl());
    }

    @Test
    void olderCampaignLinksAcceptOnlyLocalDestinations() throws Exception {
        String path = "/novinky?a=sk#obsah";
        var request = new MockHttpServletRequest();
        try (var stats = mockStatic(EmailToolsForCore.class)) {
            for (String invalid : List.of("https://example.invalid/", Tools.base64Encode("https://example.invalid/"), "invalid!")) {
                var response = new MockHttpServletResponse();
                PathFilter.redirectDmailClick(42, invalid, request, response);
                assertEquals(400, response.getStatus());
                assertNull(response.getRedirectedUrl());
            }
            stats.verifyNoInteractions();
            for (String local : List.of(path, Tools.base64Encode(path).replace('=', '|'))) {
                var response = new MockHttpServletResponse();
                PathFilter.redirectDmailClick(42, local, request, response);
                assertEquals(path, response.getRedirectedUrl());
                stats.verify(() -> EmailToolsForCore.addStatClick(42, path, null, request, response));
            }
        }
    }

    @Test
    void newCampaignsTrackLocalLinksAndKeepExternalLinksDirect() {
        String external = "<a href=\"https://example.invalid/news\">news</a>";
        String local = "<a href=\"/events\">events</a>";
        try (var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                when(query.forString(anyString(), eq(42))).thenReturn("click-id"))) {
            assertEquals(external + "<a href=\"/events?" + Constants.getString("dmailStatParam") + "=click-id\">events</a>",
                    Sender.addClickInfo(external + local, 42, "https://cms.invalid"));
        }
    }
}
