package sk.iway.iwcm.stat.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.Date;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.abtesting.ABTesting;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UsersDB;

class DocNewReportingScopeTest extends BaseWebjetTest {
    @Test
    void permittedFilterRootCannotAuthorizeAnotherPagesReports() {
        try (var users = mockStatic(UsersDB.class); var docs = mockStatic(DocDB.class);
                var groups = mockStatic(GroupsDB.class); var stats = mockStatic(StatNewDB.class);
                var variants = mockStatic(ABTesting.class)) {
            var user = mock(Identity.class);
            when(user.isAdmin()).thenReturn(true);
            when(user.getEditableGroups(true)).thenReturn("10");
            var request = new MockHttpServletRequest();
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            var details = spy(new DocNewRestController());
            var traffic = spy(new DocNewInOutRestController());
            doReturn(request).when(details).getRequest();
            doReturn(request).when(traffic).getRequest();

            var groupsDB = mock(GroupsDB.class);
            groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
            var assigned = folder(10, "site.invalid");
            when(groupsDB.getGroup(10)).thenReturn(assigned);
            when(groupsDB.getGroup(20)).thenReturn(folder(20, "site.invalid"));
            when(groupsDB.expandGroupIdsToChilds(any(int[].class))).thenReturn(new int[0]);
            groups.when(() -> GroupsDB.getGroupsList("10")).thenReturn(List.of(assigned));
            groups.when(() -> GroupsDB.isGroupEditable(user, 10)).thenReturn(true);
            var docDB = mock(DocDB.class);
            docs.when(DocDB::getInstance).thenReturn(docDB);
            when(docDB.getBasicDocDetails(101, false)).thenReturn(page(10, "Allowed"));
            when(docDB.getBasicDocDetails(202, false)).thenReturn(page(20, "Restricted"));

            request.setParameter("docId", "202");
            request.setParameter("searchRootDir", "10");
            assertThrows(AccessDeniedException.class, () -> details.getAllItems(null));
            assertThrows(AccessDeniedException.class, () -> details.searchItem(Map.of("searchRootDir", "10"), null, null));
            assertThrows(AccessDeniedException.class, () -> details.getDocTitle(202));
            assertThrows(AccessDeniedException.class, () -> details.getDocTitle(303));
            assertThrows(AccessDeniedException.class, () -> details.getBvariantChartData("202", "", false));
            for (String type : List.of("incoming", "outgoing")) {
                request.setParameter("type", type);
                assertThrows(AccessDeniedException.class, () -> traffic.findByColumns(Map.of(), null, null));
            }
            stats.verifyNoInteractions();
            variants.verifyNoInteractions();

            assertEquals("Allowed", details.getDocTitle(101));
            variants.when(() -> ABTesting.getAllVariantsDocIds(101)).thenReturn(List.of(202));
            details.getBvariantChartData("101", "", false);
            details.getBvariantChartData("101", "", true);
            stats.verifyNoInteractions();

            when(user.isEnabledItem("cmp_stat_seeallgroups")).thenReturn(true);
            assertEquals("Restricted", details.getDocTitle(202));
            assertEquals("Page 303", details.getDocTitle(303));
            details.getBvariantChartData("101", "", false);
            stats.verify(() -> StatNewDB.getPageViews(eq(202), any(Date.class), any(Date.class)));
        }
    }

    @Test
    void reportingAcrossAllGroupsStillRespectsTheMultiWebDomain() {
        try (var servlet = mockStatic(InitServlet.class); var cloud = mockStatic(CloudToolsForCore.class);
                var docs = mockStatic(DocDB.class); var groups = mockStatic(GroupsDB.class)) {
            servlet.when(InitServlet::isTypeCloud).thenReturn(true);
            cloud.when(CloudToolsForCore::getDomainName).thenReturn("site.invalid");
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(10);
            cloud.when(() -> CloudToolsForCore.fixRootGroupId(anyInt())).thenCallRealMethod();
            var user = mock(Identity.class);
            when(user.isAdmin()).thenReturn(true);
            when(user.isEnabledItem("cmp_stat_seeallgroups")).thenReturn(true);
            var groupsDB = mock(GroupsDB.class);
            groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
            when(groupsDB.getGroup(10)).thenReturn(folder(10, "site.invalid"));
            when(groupsDB.getGroup(20)).thenReturn(folder(20, "other.invalid"));
            var docDB = mock(DocDB.class);
            docs.when(DocDB::getInstance).thenReturn(docDB);
            when(docDB.getBasicDocDetails(101, false)).thenReturn(page(10, "Allowed"));
            when(docDB.getBasicDocDetails(202, false)).thenReturn(page(20, "Other tenant"));

            assertEquals("Allowed", DocNewRestController.requireReportingPage(101, user).getTitle());
            assertThrows(AccessDeniedException.class, () -> DocNewRestController.requireReportingPage(202, user));
            assertThrows(AccessDeniedException.class, () -> DocNewRestController.requireReportingPage(303, user));
        }
    }

    private GroupDetails folder(int id, String domain) {
        var group = new GroupDetails();
        group.setGroupId(id);
        group.setDomainName(domain);
        return group;
    }

    private DocDetails page(int groupId, String title) {
        var page = new DocDetails();
        page.setGroupId(groupId);
        page.setTitle(title);
        return page;
    }
}
