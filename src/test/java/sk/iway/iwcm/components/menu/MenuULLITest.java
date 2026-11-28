package sk.iway.iwcm.components.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;

/** Checks menu navigation when a page preview and its published copy belong to different folders. */
class MenuULLITest {
    @AutoClose private final MockedStatic<DocDB> documents = mockStatic(DocDB.class);
    @AutoClose private final MockedStatic<GroupsDB> folders = mockStatic(GroupsDB.class);
    private final DocDB docDB = mock(DocDB.class);
    private final GroupsDB groupsDB = mock(GroupsDB.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @BeforeEach
    void setUp() {
        documents.when(DocDB::getInstance).thenReturn(docDB);
        folders.when(GroupsDB::getInstance).thenReturn(groupsDB);
        GroupDetails publishedRoot = group(1, 0);
        GroupDetails previewRoot = group(2, 0);
        GroupDetails publishedFolder = group(11, 1);
        GroupDetails previewFolder = group(22, 2);
        when(groupsDB.getRoot(11)).thenReturn(1);
        when(groupsDB.getRoot(22)).thenReturn(2);
        when(groupsDB.getParentGroups(11)).thenReturn(List.of(publishedFolder, publishedRoot));
        when(groupsDB.getParentGroups(22)).thenReturn(List.of(previewFolder, previewRoot));
        when(groupsDB.getGroupsAll()).thenReturn(List.of(publishedRoot, previewRoot, publishedFolder, previewFolder));
        when(docDB.getBasicDocDetails(42, false)).thenReturn(page(42, 11));
        request.setAttribute("docDetails", page(42, 22));
    }

    /** Both editor and gateway URLs use the rendered page for the root and highlighted folder. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "42")
    void highlightsPreviewFolder(String docId) {
        if (docId != null) request.setParameter("docid", docId);
        String html = MenuULLI.doTree(0, 1, 0, request);
        assertEquals("2", request.getAttribute("!ROOT_GROUP_ID!"));
        assertTrue(html.contains("menuULDirOpen group22 "), html);
    }

    @Test
    void sectionOffsetUsesPreviewFolder() {
        request.setParameter("docid", "42");
        MenuULLI.doTree(0, 1, 1, request);
        assertEquals("22", request.getAttribute("!ROOT_GROUP_ID!"));
    }

    @Test
    void forcedPageOverridesPreviewFolder() {
        request.setParameter("docid", "42");
        request.setAttribute("ulLiForceDocid", "43");
        when(docDB.getBasicDocDetails(43, false)).thenReturn(page(43, 11));
        String html = MenuULLI.doTree(0, 1, 0, request);
        assertEquals("1", request.getAttribute("!ROOT_GROUP_ID!"));
        assertTrue(html.contains("menuULDirOpen group11 "), html);
    }

    @Test
    void resolvesPageByIdWhenRequestHasNoDocument() {
        request.removeAttribute("docDetails");
        request.setParameter("docid", "42");
        MenuULLI.doTree(0, 1, 0, request);
        assertEquals("1", request.getAttribute("!ROOT_GROUP_ID!"));
    }

    private GroupDetails group(int id, int parentId) {
        GroupDetails group = new GroupDetails();
        group.setGroupId(id);
        group.setParentGroupId(parentId);
        group.setNavbarName("Folder " + id);
        when(groupsDB.getGroup(id)).thenReturn(group);
        return group;
    }

    private static DocDetails page(int id, int groupId) {
        DocDetails page = new DocDetails();
        page.setDocId(id);
        page.setGroupId(groupId);
        return page;
    }
}
