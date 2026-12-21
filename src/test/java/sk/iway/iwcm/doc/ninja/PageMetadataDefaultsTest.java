package sk.iway.iwcm.doc.ninja;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupsDB;

/** Tests canonical URL resolution and the fallback order for page descriptions, images and alternative text. */
class PageMetadataDefaultsTest {

    private DocDetails doc;
    private MockHttpServletRequest request;
    private Ninja ninja;
    private Temp temp;
    private TempGroup tempGroup;
    private Page page;

    @BeforeEach
    void setUp() {
        doc = new DocDetails();
        request = new MockHttpServletRequest();
        request.setAttribute("docDetails", doc);

        ninja = mock(Ninja.class);
        temp = mock(Temp.class);
        tempGroup = mock(TempGroup.class);

        when(ninja.getRequest()).thenReturn(request);
        when(ninja.getTemp()).thenReturn(temp);
        when(ninja.getConfig("defaultSeoImage")).thenReturn(null);
        when(temp.getGroup()).thenReturn(tempGroup);
        when(temp.getBasePathImg()).thenReturn("/templates/test/assets/images/");
        when(tempGroup.getDescription()).thenReturn("");
        when(tempGroup.getSeoImage()).thenReturn("");
        when(tempGroup.getSeoImageAlt()).thenReturn("");

        page = new Page(ninja);
    }

    /** A new page's canonical URL keeps the site port and context path, escapes quotes and omits route wildcards. */
    @Test
    void newPagePreviewUsesResolvedPathAndSiteBase() {
        request.setAttribute("isPreview", true);
        request.setAttribute("ShowdocAction.showDocData", doc);
        request.setServerName("site.test");
        request.setServerPort(8080);
        request.setContextPath("/cms");
        doc.setDocId(-1);
        doc.setVirtualPath("/news/new-page.html");

        try (MockedStatic<Constants> constants = mockStatic(Constants.class)) {
            constants.when(() -> Constants.getInt("httpServerPort")).thenReturn(-1);
            assertEquals("http://site.test:8080/cms/news/new-page.html", page.getCanonical());
            doc.setVirtualPath("/news/\"arts&culture\"/*");
            assertEquals("http://site.test:8080/cms/news/&quot;arts&culture&quot;/", page.getCanonical());
        }
    }

    /** A moved page resolves relative canonical paths on the destination domain and preserves absolute overrides. */
    @Test
    void movedPagePreviewUsesDestinationDomainAndRespectsCanonicalOverrides() {
        request.setAttribute("isPreview", true);
        request.setAttribute("ShowdocAction.showDocData", doc);
        request.setSecure(true);
        doc.setDocId(123);
        doc.setGroupId(88);
        doc.setVirtualPath("/renamed.html");

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<GroupsDB> groups = mockStatic(GroupsDB.class)) {
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            groups.when(GroupsDB::getInstance).thenReturn(mock(GroupsDB.class));
            when(GroupsDB.getInstance().getDomain(88)).thenReturn("moved.test");

            assertEquals("https://moved.test/renamed.html", page.getCanonical());
            doc.setVirtualPath("/");
            doc.setFieldQ("/original.html");
            assertEquals("https://moved.test/original.html", page.getCanonical());
            doc.setFieldQ("https://other.test/original.html");
            assertEquals("https://other.test/original.html", page.getCanonical());
        }
    }

    /** Without an unsaved editor snapshot, even a history preview resolves canonicals against the published URL. */
    @Test
    void publishedAndHistoryPagesKeepUsingThePublishedUrl() {
        doc.setDocId(123);
        doc.setVirtualPath("/unpublished.html");
        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            when(DocDB.getInstance().getDocLink(123, "", true, request)).thenReturn("https://site.test/current.html");
            assertEquals("https://site.test/current.html", page.getCanonical());
            request.setAttribute("isPreview", true);
            assertEquals("https://site.test/current.html", page.getCanonical());
            doc.setFieldQ("/original.html");
            assertEquals("https://site.test/original.html", page.getCanonical());
        }
    }

    @Test
    void seoDescriptionUsesDocumentFieldBeforeOtherValues() {
        doc.setFieldS("<strong>Page \"description\"</strong>");
        doc.setHtmlData("Perex description");
        when(tempGroup.getDescription()).thenReturn("Group description");

        assertEquals("&lt;strong&gt;Page &quot;description&quot;&lt;/strong&gt;", page.getSeoDescription());
    }

    @Test
    void seoDescriptionFallsBackToPerex() {
        doc.setHtmlData("Perex \"description\"");
        when(tempGroup.getDescription()).thenReturn("Group description");

        assertEquals("Perex &quot;description&quot;", page.getSeoDescription());
    }

    @Test
    void seoDescriptionFallsBackToLocalizedTemplateGroupValue() {
        when(tempGroup.getDescription()).thenReturn("<strong>Group \"description\"</strong>");

        assertEquals("&lt;strong&gt;Group &quot;description&quot;&lt;/strong&gt;", page.getSeoDescription());
    }

    @Test
    void seoImageUsesValidDocumentFieldBeforeOtherValues() {
        doc.setFieldT("/images/page.jpg");
        doc.setPerexImage("/images/perex.jpg");
        when(tempGroup.getSeoImage()).thenReturn("/images/group.jpg");
        when(ninja.getConfig("defaultSeoImage")).thenReturn("legacy.jpg");

        assertEquals("/images/page.jpg", page.getSeoImage());
    }

    @Test
    void seoImageIgnoresInvalidDocumentFieldAndFallsBackToPerex() {
        doc.setFieldT("not-an-image");
        doc.setPerexImage("/images/perex.jpg");
        when(tempGroup.getSeoImage()).thenReturn("/images/group.jpg");

        assertEquals("/images/perex.jpg", page.getSeoImage());
    }

    @Test
    void seoImageFallsBackToTemplateGroupValue() {
        when(tempGroup.getSeoImage()).thenReturn("/images/group.jpg");
        when(ninja.getConfig("defaultSeoImage")).thenReturn("legacy.jpg");

        assertEquals("/images/group.jpg", page.getSeoImage());
    }

    @Test
    void seoImageFallsBackToNonBlankLegacyConfiguration() {
        when(ninja.getConfig("defaultSeoImage")).thenReturn("legacy.jpg");

        assertEquals("/templates/test/assets/images/legacy.jpg", page.getSeoImage());
    }

    @Test
    void seoImageIgnoresInvalidTemplateGroupValue() {
        when(tempGroup.getSeoImage()).thenReturn("not-an-image");
        when(ninja.getConfig("defaultSeoImage")).thenReturn("legacy.jpg");

        assertEquals("/templates/test/assets/images/legacy.jpg", page.getSeoImage());
    }

    @Test
    void seoImageIsEmptyWhenLegacyConfigurationIsBlank() {
        when(ninja.getConfig("defaultSeoImage")).thenReturn("   ");

        assertEquals("", page.getSeoImage());
    }

    @Test
    void seoImageAltUsesDocumentFieldBeforeTemplateGroupValue() {
        doc.setFieldP("<strong>Page \"image\"</strong>");
        when(tempGroup.getSeoImageAlt()).thenReturn("Group image");

        assertEquals("&lt;strong&gt;Page &quot;image&quot;&lt;/strong&gt;", page.getSeoImageAlt());
    }

    @Test
    void seoImageAltFallsBackToLocalizedTemplateGroupValue() {
        when(tempGroup.getSeoImageAlt()).thenReturn("<strong>Group \"image\"</strong>");

        assertEquals("&lt;strong&gt;Group &quot;image&quot;&lt;/strong&gt;", page.getSeoImageAlt());
    }

    @Test
    void metadataGettersAreNullSafeWithoutDocumentOrTemplate() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        Ninja emptyNinja = mock(Ninja.class);
        when(emptyNinja.getRequest()).thenReturn(request);
        when(emptyNinja.getTemp()).thenReturn(null);
        when(emptyNinja.getConfig("defaultSeoImage")).thenReturn(null);

        Page emptyPage = new Page(emptyNinja);

        assertEquals("", emptyPage.getSeoDescription());
        assertEquals("", emptyPage.getSeoImage());
        assertEquals("", emptyPage.getSeoImageAlt());
    }
}
