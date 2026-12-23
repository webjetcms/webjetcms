package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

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
}
