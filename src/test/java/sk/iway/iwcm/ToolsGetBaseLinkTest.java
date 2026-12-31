package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.util.HtmlUtils;

class ToolsGetBaseLinkTest {

    @Test
    void preservesRepeatedFiltersInOrderAndSkipsDocIdAndCurrentPage() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("path_filter_orig_path", "/news/");
        request.addParameter("docid", "123");
        request.addParameter("search[docid_in]", "14", "16");
        request.addParameter("page", "1");

        assertEquals("/news/?search%5Bdocid_in%5D=14&amp;search%5Bdocid_in%5D=16",
                Tools.getBaseLink(request, new String[] { "page" }));
    }

    @Test
    void encodesEachFilterValueSeparately() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("path_filter_orig_path", "/news/");
        request.addParameter("search[docid_in]", "14,15", "16|17");

        assertEquals("/news/?search%5Bdocid_in%5D=14%2C15&amp;search%5Bdocid_in%5D=16%7C17",
                Tools.getBaseLink(request, null));
    }

    @Test
    void preservesTextAndRepeatedIdsWhenFollowingAPagingLink() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("path_filter_orig_path", "/news/");
        request.addParameter("search[title_co]", "R&D");
        request.addParameter("search[docid_in]", "14", "16");

        MockHttpServletRequest nextRequest = followLinkToSecondPage(request);

        assertEquals("R&D", nextRequest.getParameter("search[title_co]"));
        assertArrayEquals(new String[] { "14", "16" }, nextRequest.getParameterValues("search[docid_in]"));
        assertEquals("2", nextRequest.getParameter("page"));
    }

    @Test
    void preservesDocIdAndRepeatedFiltersWhenPagingOnShowDoc() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/showdoc.do");
        request.setAttribute("path_filter_orig_path", "/showdoc.do");
        request.addParameter("docid", "123");
        request.addParameter("search[docid_in]", "14", "16");
        request.addParameter("page", "1");

        MockHttpServletRequest nextRequest = followLinkToSecondPage(request);

        assertEquals("/showdoc.do", nextRequest.getRequestURI());
        assertArrayEquals(new String[] { "123" }, nextRequest.getParameterValues("docid"));
        assertArrayEquals(new String[] { "14", "16" }, nextRequest.getParameterValues("search[docid_in]"));
        assertArrayEquals(new String[] { "2" }, nextRequest.getParameterValues("page"));
    }

    private static MockHttpServletRequest followLinkToSecondPage(MockHttpServletRequest request) {
        String baseLink = Tools.getBaseLink(request, new String[] { "page" });
        String nextPageLink = Tools.addParameterToUrlNoAmp(baseLink, "page", "2");
        URI nextPageUri = URI.create(HtmlUtils.htmlUnescape(nextPageLink));
        return MockMvcRequestBuilders.get(nextPageUri).buildRequest(request.getServletContext());
    }
}
