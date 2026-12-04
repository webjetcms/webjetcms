package sk.iway.iwcm.doc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.admin.jstree.JsTreeMoveItem;
import sk.iway.iwcm.editor.service.GroupsService;

/** Checks the session state read on the next visit to the page list. */
class GroupsTreeTabRootTest {

    /** A tree refresh arriving after the page table must preserve the selected tab's folder. */
    @ParameterizedTest
    @CsvSource({
        "dt-tree-group-system, 17, false",
        "dt-tree-system, 17, true",
        "dt-tree-group-trash, 42, false",
        "dt-tree-trash, 42, true",
        "dt-tree-group-filter-system-trash, 0, false"
    })
    void remembersTabFolderWhenLoadingVirtualRoot(String click, int expectedFolder, boolean showPages) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("click", click);
        Identity user = mock(Identity.class);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        request.getSession().setAttribute(Constants.SESSION_GROUP_ID, String.valueOf(expectedFolder));

        GroupsTreeService tree = mock(GroupsTreeService.class);
        GroupsTreeRestController controller = new GroupsTreeRestController(tree, null);
        controller.setRequest(request);
        JsTreeMoveItem root = new JsTreeMoveItem();
        root.setId("0");

        GroupDetails system = new GroupDetails();
        system.setGroupId(17);
        GroupDetails trash = new GroupDetails();
        trash.setGroupId(42);
        try (MockedStatic<GroupsService> groups = mockStatic(GroupsService.class)) {
            groups.when(GroupsService::getSystemGroupDetails).thenReturn(system);
            groups.when(GroupsService::getTrashGroupDetails).thenReturn(trash);
            controller.tree(root);
        }

        assertEquals(String.valueOf(expectedFolder), request.getSession().getAttribute(Constants.SESSION_GROUP_ID));
        verify(tree).getItems(user, 0, showPages, click, null, request, GroupsTreeScope.ordinary());
    }
}
