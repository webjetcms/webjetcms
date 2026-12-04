package sk.iway.iwcm.headless.rest;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.headless.service.HeadlessNavigationService;
import sk.iway.iwcm.headless.service.HeadlessPageService;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;

/** Exercises the headless HTTP access rules with in-memory page and folder fixtures. */
class HeadlessPageAccessTest {
    private static final String API = "/rest/headless/v1";
    private static final String RENDERED_BODY = "<p>Vykreslený obsah</p>";
    private final DocDB documents = mock(DocDB.class);
    private final GroupsDB folders = mock(GroupsDB.class);
    private final HeadlessPageService pages = spy(new HeadlessPageService());
    private final MockHttpSession session = new MockHttpSession();
    private MockedStatic<DocDB> docDB;
    private MockedStatic<GroupsDB> groupsDB;
    private MockedStatic<UserGroupsDB> userGroupsDB;
    private MockedStatic<Constants> config;
    private MockMvc mvc;
    private GroupDetails root;
    private DocDetails page;

    @BeforeEach
    void setUp() {
        config = mockStatic(Constants.class);
        config.when(() -> Constants.getString("restAllowedIpAddresses-HeadlessPageRestController")).thenReturn("127.0.0.1");
        docDB = mockStatic(DocDB.class);
        docDB.when(DocDB::getInstance).thenReturn(documents);
        docDB.when(() -> DocDB.getDomain(any(HttpServletRequest.class))).thenReturn("example.test");
        docDB.when(() -> DocDB.isPageVisibleToUser(nullable(DocDetails.class), nullable(Identity.class))).thenCallRealMethod();
        docDB.when(() -> DocDB.getLogonPageDocId(any(DocDetails.class), same(folders))).thenCallRealMethod();
        docDB.when(() -> DocDB.canAccessPageGroups(any(DocDetails.class), any(GroupDetails.class), nullable(Identity.class))).thenCallRealMethod();
        docDB.when(() -> DocDB.canAccess(nullable(String.class), nullable(Identity.class))).thenCallRealMethod();
        when(documents.canBeShown(any(DocDetails.class))).thenCallRealMethod();
        groupsDB = mockStatic(GroupsDB.class);
        groupsDB.when(GroupsDB::getInstance).thenReturn(folders);
        UserGroupsDB memberships = mock(UserGroupsDB.class);
        userGroupsDB = mockStatic(UserGroupsDB.class);
        userGroupsDB.when(UserGroupsDB::getInstance).thenReturn(memberships);
        UserGroupDetails permissionGroup = new UserGroupDetails();
        permissionGroup.setUserGroupType(UserGroupDetails.TYPE_PERMS);
        when(memberships.getUserGroup(anyInt())).thenReturn(permissionGroup);

        root = folder(1, 0);
        page = defaultPage(root);
        doReturn(RENDERED_BODY).when(pages).extractBody(any(), any());
        mvc = MockMvcBuilders.standaloneSetup(new HeadlessPageRestController(pages, new HeadlessNavigationService()))
                .setControllerAdvice(new HeadlessExceptionHandler()).build();
    }

    @AfterEach
    void tearDown() {
        userGroupsDB.close();
        groupsDB.close();
        docDB.close();
        config.close();
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "text/html"})
    void deniedIpReturns401BeforePageOrPreviewLookup(String accept) throws Exception {
        login("", true);
        mvc.perform(pageRequest().param("preview", "true").accept(accept).with(request -> {
            request.setRemoteAddr("192.0.2.10");
            return request;
        })).andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(content().string(containsString("\"status\":401")));
        verify(documents, never()).getVirtualPathDocId(anyString(), anyString());
    }

    @Test
    void deniedIpReturns401BeforeReadingNavigation() throws Exception {
        config.when(() -> Constants.getString("restAllowedIpAddresses-HeadlessPageRestController")).thenReturn("192.0.2.10");
        mvc.perform(get(API + "/navigation").param("rootGroupId", "1")).andExpect(status().isUnauthorized());
        verify(folders, never()).getGroup(anyInt());
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "text/html"})
    void unavailablePageReturns404BeforeRendering(String accept) throws Exception {
        page.setAvailable(false);
        mvc.perform(pageRequest().accept(accept)).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(content().string(not(containsString(page.getTitle()))));
        verify(pages, never()).extractBody(any(), any());
        verify(pages, never()).renderPageBody(anyInt(), any(), any());
    }

    @Test
    void publicPageHiddenFromMenuCanStillBeReadByPathInBothFormats() throws Exception {
        page.setShowInMenu(false);
        mvc.perform(pageRequest()).andExpect(status().isOk()).andExpect(content().string(containsString(RENDERED_BODY)));
        assertRendersHtmlOnce(pageRequest());
    }

    @Test
    void adminCanReadRenderedHtmlOfUnpublishedPageById() throws Exception {
        page.setAvailable(false);
        login("", true);
        assertRendersHtmlOnce(previewByIdRequest());
    }

    @Test
    void internalPagesFollowTheSiteConfiguration() throws Exception {
        root.setInternal(true);
        mvc.perform(pageRequest()).andExpect(status().isNotFound());
        config.when(() -> Constants.getBoolean("webpagesAvailableInInternalFolders")).thenReturn(true);
        mvc.perform(pageRequest()).andExpect(status().isOk());
    }

    @Test
    void publicationWindowIsAppliedOnlyWhenConfigured() throws Exception {
        page.setPublishEnd(1L);
        mvc.perform(pageRequest()).andExpect(status().isOk());
        config.when(() -> Constants.getBoolean("showOnlyActualPublishedDoc")).thenReturn(true);
        mvc.perform(pageRequest()).andExpect(status().isNotFound());
        page.setPublishEndDate(null);
        page.setPublishStart(Long.MAX_VALUE);
        mvc.perform(pageRequest()).andExpect(status().isNotFound());
        page.setPublishStart(1L);
        mvc.perform(pageRequest()).andExpect(status().isOk());
    }

    @Test
    void effectivePermissionsUsePageThenFolderThenSiteDefault() throws Exception {
        config.when(() -> Constants.getString("passwordProtectedAutoId")).thenReturn("10");
        mvc.perform(pageRequest()).andExpect(status().isNotFound());
        login("10", false);
        mvc.perform(pageRequest()).andExpect(status().isOk());
        root.setPasswordProtected("20");
        mvc.perform(pageRequest()).andExpect(status().isNotFound());
        login("20", false);
        mvc.perform(pageRequest()).andExpect(status().isOk());
        page.setPasswordProtected("30");
        mvc.perform(pageRequest()).andExpect(status().isNotFound());
        login("30", false);
        mvc.perform(pageRequest()).andExpect(status().isOk());
    }

    @Test
    void protectedFolderAllowsAnonymousAccessOnlyToItsPublishedLoginPage() throws Exception {
        GroupDetails members = folder(2, root.getGroupId());
        members.setPasswordProtected("10");
        DocDetails form = defaultPage(members);
        DocDetails otherPage = document(200, members);
        root.setLogonPageDocId(form.getDocId());
        when(folders.getRecursiveLogonPageDocId(members.getGroupId())).thenCallRealMethod();

        mvc.perform(pageRequest(form)).andExpect(status().isOk()).andExpect(content().string(containsString(RENDERED_BODY)));
        mvc.perform(pageRequest(otherPage)).andExpect(status().isNotFound());
        try (MockedStatic<CloudToolsForCore> domain = mockStatic(CloudToolsForCore.class)) {
            domain.when(() -> CloudToolsForCore.isGroupFromMyDomain(members.getGroupId())).thenReturn(false);
            mvc.perform(pageRequest(form)).andExpect(status().isNotFound());
        }
        form.setAvailable(false);
        mvc.perform(pageRequest(form)).andExpect(status().isNotFound());

        form.setAvailable(true);
        root.setLogonPageDocId(otherPage.getDocId());
        mvc.perform(pageRequest(form)).andExpect(status().isNotFound());
        mvc.perform(pageRequest(otherPage)).andExpect(status().isOk());
    }

    @Test
    void unavailablePagesRequireExplicitAdminPreviewOnTheCurrentDomain() throws Exception {
        page.setAvailable(false);
        login("10", false);
        assertPreviewStatus("application/json", status().isForbidden());
        login("", true);
        mvc.perform(pageRequest()).andExpect(status().isNotFound());
        assertPreviewStatus("application/json", status().isOk());

        try (MockedStatic<CloudToolsForCore> domain = mockStatic(CloudToolsForCore.class)) {
            domain.when(() -> CloudToolsForCore.isGroupFromMyDomain(root.getGroupId())).thenReturn(false);
            assertPreviewStatus("application/json", status().isNotFound());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "text/html"})
    void previewChecksEffectiveGroupsForUnpublishedPages(String accept) throws Exception {
        page.setAvailable(false);
        config.when(() -> Constants.getString("passwordProtectedAutoId")).thenReturn("10");
        config.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);

        login("", true);
        assertPreviewStatus(accept, status().isNotFound());
        verify(pages, never()).extractBody(any(), any());
        verify(pages, never()).renderPageBody(anyInt(), any(), any());
        login("10", true);
        assertPreviewStatus(accept, status().isOk());

        root.setPasswordProtected("20");
        assertPreviewStatus(accept, status().isNotFound());
        login("20", true);
        assertPreviewStatus(accept, status().isOk());

        page.setPasswordProtected("30");
        assertPreviewStatus(accept, status().isNotFound());
        login("30", true);
        assertPreviewStatus(accept, status().isOk());

        config.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(false);
        login("", true);
        assertPreviewStatus(accept, status().isOk());
    }

    @Test
    void navigationOmitsHiddenBranchesAndChecksDirectlySelectedSubtrees() throws Exception {
        GroupDetails open = folder(2, 1);
        DocDetails publicPage = defaultPage(open);
        GroupDetails members = folder(3, 1);
        members.setPasswordProtected("10");
        GroupDetails nested = folder(4, 3);
        GroupDetails leaf = folder(5, 4);
        GroupDetails draft = folder(6, 1);
        defaultPage(draft).setAvailable(false);
        GroupDetails hidden = folder(7, 1);
        hidden.setMenuType(GroupDetails.MENU_TYPE_HIDDEN);
        GroupDetails internal = folder(8, 1);
        internal.setInternal(true);
        GroupDetails protectedPage = folder(9, 2);
        defaultPage(protectedPage).setPasswordProtected("10");
        when(folders.getGroups(1)).thenReturn(List.of(open, members, draft, hidden, internal));
        when(folders.getGroups(2)).thenReturn(List.of(protectedPage));
        when(folders.getGroups(3)).thenReturn(List.of(nested));
        when(folders.getGroups(4)).thenReturn(List.of(leaf));
        when(folders.getParentGroups(1)).thenReturn(List.of(root));

        JsonNode anonymous = navigation("rootGroupId", "1");
        assertEquals(1, anonymous.size());
        assertEquals(publicPage.getVirtualPath(), anonymous.get(0).get("virtualPath").asText());
        assertFalse(anonymous.get(0).get("hasChildren").asBoolean());
        assertEquals(anonymous, navigation("rootPath", page.getVirtualPath()));
        assertEquals(0, navigation("rootGroupId", "4").size());
        login("10", false);
        JsonNode authenticated = navigation("rootGroupId", "1");
        assertEquals(2, authenticated.size());
        assertTrue(authenticated.get(0).get("hasChildren").asBoolean());
        assertEquals(leaf.getNavbarName(), navigation("rootGroupId", "4").get(0).get("title").asText());
    }

    @Test
    void navigationUsesPublicFallbackForInaccessiblePathsAndOmitsProtectedStructuralFolders() throws Exception {
        GroupDetails otherRoot = folder(12, 0);
        GroupDetails child = folder(13, 12);
        DocDetails privatePage = defaultPage(otherRoot);
        privatePage.setPasswordProtected("10");
        when(folders.getParentGroups(12)).thenReturn(List.of(otherRoot));
        when(folders.getGroups(12)).thenReturn(List.of(child));
        GroupDetails structural = folder(14, 1);
        when(folders.getGroups(1)).thenReturn(List.of(structural));

        JsonNode fallback = navigation("rootPath", "/unknown");
        assertEquals(1, fallback.size());
        assertEquals(fallback, navigation("rootPath", privatePage.getVirtualPath()));
        assertEquals(0, navigation("rootGroupId", "12").size());
        page.setPasswordProtected("20");
        config.when(() -> Constants.getString("passwordProtectedAutoId")).thenReturn("10");
        login("20", false);
        assertEquals(0, navigation("rootGroupId", "1").size());
        login("10", false);
        assertEquals(child.getNavbarName(), navigation("rootPath", privatePage.getVirtualPath()).get(0).get("title").asText());
    }

    private MockHttpServletRequestBuilder pageRequest() {
        return pageRequest(page);
    }

    private MockHttpServletRequestBuilder pageRequest(DocDetails doc) {
        return get(API + "/pages/by-path").param("path", doc.getVirtualPath()).param("lng", "sk").session(session);
    }

    private MockHttpServletRequestBuilder previewByIdRequest() {
        return get(API + "/preview/pages/by-id").param("docId", String.valueOf(page.getDocId())).param("lng", "sk").session(session);
    }

    private void assertRendersHtmlOnce(MockHttpServletRequestBuilder request) throws Exception {
        HttpServletRequest htmlRequest = mvc.perform(request.accept("text/html")).andExpect(status().isOk())
                .andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(content().string(RENDERED_BODY)).andReturn().getRequest();
        verify(pages).extractBody(same(page), same(htmlRequest));
        verify(pages, never()).renderPageBody(anyInt(), any(), any());
    }

    private void assertPreviewStatus(String accept, ResultMatcher expectedStatus) throws Exception {
        mvc.perform(pageRequest().param("preview", "true").accept(accept)).andExpect(expectedStatus);
        mvc.perform(previewByIdRequest().accept(accept)).andExpect(expectedStatus);
    }

    private JsonNode navigation(String parameter, String value) throws Exception {
        String json = mvc.perform(get(API + "/navigation").param(parameter, value).session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readTree(json);
    }

    private void login(String groups, boolean admin) {
        Identity user = new Identity();
        user.setUserGroupsIds(groups);
        user.setAdmin(admin);
        session.setAttribute(Constants.USER_KEY, user);
    }

    private GroupDetails folder(int id, int parent) {
        GroupDetails group = new GroupDetails();
        group.setGroupId(id);
        group.setParentGroupId(parent);
        group.setNavbarName("Folder " + id);
        when(folders.getGroup(id)).thenReturn(group);
        when(folders.findGroup(id)).thenReturn(group);
        return group;
    }

    private DocDetails defaultPage(GroupDetails group) {
        int id = 100 + group.getGroupId();
        group.setDefaultDocId(id);
        return document(id, group);
    }

    private DocDetails document(int id, GroupDetails group) {
        DocDetails doc = new DocDetails();
        doc.setDocId(id);
        doc.setGroupId(group.getGroupId());
        doc.setTitle("Document " + id);
        doc.setVirtualPath("/page-" + id);
        doc.setData("<p>Page " + id + "</p>");
        doc.setAvailable(true);
        when(documents.getDoc(id)).thenReturn(doc);
        when(documents.getDoc(eq(id), eq(-1), anyBoolean())).thenReturn(doc);
        when(documents.getVirtualPathDocId(doc.getVirtualPath(), "example.test")).thenReturn(id);
        return doc;
    }
}
