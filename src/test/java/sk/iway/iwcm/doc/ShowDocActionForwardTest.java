package sk.iway.iwcm.doc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;

class ShowDocActionForwardTest {

    @Test
    void allowsOnlyConfiguredLocalActionPaths() {
        assertTrue(ShowDoc.isDoShowdocActionAllowed("/usrlogon.do"));
        assertFalse(ShowDoc.isDoShowdocActionAllowed("/components/news/save-item.do"));
    }

    @Test
    void allowsExplicitlyConfiguredActionPath() {
        String original = Constants.getString("doShowdocActionAllowedPaths");
        try {
            Constants.setString("doShowdocActionAllowedPaths", "/usrlogon.do, /components/news/save-item.do");
            assertTrue(ShowDoc.isDoShowdocActionAllowed("/components/news/save-item.do"));
            assertFalse(ShowDoc.isDoShowdocActionAllowed("/components/news/save-item.do?next=.do"));
        } finally {
            Constants.setString("doShowdocActionAllowedPaths", original);
        }
    }

    @Test
    void rejectsQueryParametersAndUnsafePaths() {
        assertFalse(ShowDoc.isDoShowdocActionAllowed("/usrlogon.do?next=/admin/index.do"));
        assertFalse(ShowDoc.isDoShowdocActionAllowed("/usrlogon.do?next=.do"));
        assertFalse(ShowDoc.isDoShowdocActionAllowed("/components/../admin/save.do"));
        assertFalse(ShowDoc.isDoShowdocActionAllowed("/ADMIN/save.do"));
        assertFalse(ShowDoc.isDoShowdocActionAllowed("//usrlogon.do"));
        assertFalse(ShowDoc.isDoShowdocActionAllowed("/usrlogon%2edo"));
    }

    @Test
    void allowsOnlyTemplateOverridesForNormalPages() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String original = "/templates/site.jsp";
        for (String template : new String[] { "print.jsp", "/templates/site/print.jsp" }) {
            request.setParameter("forward", template);
            assertEquals(template, ShowDoc.getRequestedForward(original, request));
        }
        for (String path : new String[] { "/WEB-INF/classes/text.properties", "/admin/unrelated.jsp",
                "/templates/../admin/unrelated.jsp", "/templates/print.jsp?view=print.jsp" }) {
            request.setParameter("forward", path);
            assertEquals(original, ShowDoc.getRequestedForward(original, request));
        }
    }

    @Test
    void specialViewsCannotBeReplacedByForwardParameter() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("forward", "/admin/unrelated.jsp");

        request.addParameter("forumiframe", "yes");
        assertEquals("/components/forum/iframe.jsp", ShowDoc.getRequestedForward("/templates/site.jsp", request));

        request.addParameter("forwarddoccompare", "true");
        assertEquals("/admin/tmp_compare_blank.jsp", ShowDoc.getRequestedForward("/templates/site.jsp", request));

        request.setAttribute(ShowDoc.DISABLE_REQUEST_FORWARD_OVERRIDES, true);
        assertEquals("/templates/site.jsp", ShowDoc.getRequestedForward("/templates/site.jsp", request));
    }
}
