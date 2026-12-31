package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.doc.PlannedAccess;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.EditorForm;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.tags.WriteTag;
import sk.iway.iwcm.test.SerializingMockHttpSession;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

/** Verifies unsaved preview URLs, content and planned media, including session serialization. */
class PreviewControllerTest {
    private MockedStatic<DocDB> documents;
    private MockedStatic<GroupsDB> groups;
    private MockedStatic<MultigroupMappingDB> mappings;
    private MockedStatic<UserGroupsDB> userGroups;
    private MockedStatic<Prop> properties;
    private MockedStatic<TemplatesDB> templates;
    private MockedStatic<UsersDB> users;
    private MockedStatic<EditorDB> editor;
    private MockedStatic<EditorService> permissions;
    private MockedStatic<PlannedAccess> planned;
    private MockedStatic<SetCharacterEncodingFilter> requests;

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final PreviewController controller = new PreviewController();
    private final Identity admin = mock(Identity.class);

    @BeforeEach
    void mockApplicationServices() {
        documents = mockStatic(DocDB.class);
        groups = mockStatic(GroupsDB.class);
        mappings = mockStatic(MultigroupMappingDB.class);
        userGroups = mockStatic(UserGroupsDB.class);
        properties = mockStatic(Prop.class);
        templates = mockStatic(TemplatesDB.class);
        users = mockStatic(UsersDB.class);
        editor = mockStatic(EditorDB.class);
        permissions = mockStatic(EditorService.class);
        planned = mockStatic(PlannedAccess.class);
        requests = mockStatic(SetCharacterEncodingFilter.class);

        documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
        groups.when(GroupsDB::getInstance).thenReturn(mock(GroupsDB.class));
        userGroups.when(UserGroupsDB::getInstance).thenReturn(mock(UserGroupsDB.class));
        properties.when(Prop::getInstance).thenReturn(mock(Prop.class));
        templates.when(TemplatesDB::getInstance).thenReturn(mock(TemplatesDB.class));
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(admin);
        DocDetails original = new DocDetails();
        original.setGroupId(67);
        when(DocDB.getInstance().getDoc(42, -1, false)).thenReturn(original);
        permissions.when(() -> EditorService.hasPagePermission(admin, original)).thenReturn(true);
        when(GroupsDB.getInstance().getGroup(67)).thenReturn(new GroupDetails());
        when(GroupsDB.getInstance().getGroup(88)).thenReturn(new GroupDetails());
        groups.when(() -> GroupsDB.isGroupEditable(admin, 67)).thenReturn(true);
        groups.when(() -> GroupsDB.isGroupEditable(admin, 88)).thenReturn(true);
        editor.when(() -> EditorDB.isPageEditable(admin, 42)).thenReturn(true);
        planned.when(() -> PlannedAccess.masterId(42)).thenReturn(41);
    }

    @AfterEach
    void closeApplicationServices() {
        for (MockedStatic<?> service : List.of(requests, planned, permissions, editor, users, templates, properties, userGroups, mappings, groups, documents)) {
            service.close();
        }
    }

    /** Restored previews retain unsaved content and select the correct live or planned media. */
    @ParameterizedTest
    @CsvSource({
        "false, false, false, false",
        "true,  false, false, false",
        "false, true,  false, false",
        "true,  true,  false, true",
        "true,  false, true,  true"
    })
    void restoresSerializedPreview(boolean enabled, boolean publicable, boolean scheduled, boolean expectedPlanned) throws Exception {
        planned.when(PlannedAccess::enabled).thenReturn(enabled);
        DocDetails doc = previewDocument();
        doc.setPublicable(publicable);
        doc.getEditorFields().setPublishAfterStart(scheduled);

        DocDetails restored = submitAndSerialize(doc);

        assertEquals("forward:/showdoc.do", controller.preview(request, response));
        assertNotNull(restored.getEditorFields());
        assertEquals(scheduled, restored.getEditorFields().isPublishAfterStart());
        assertEquals(expectedPlanned ? Integer.valueOf(41) : null, request.getAttribute(PlannedAccess.PREVIEW_DOC));
        assertSame(restored, request.getAttribute("ShowdocAction.showDocData"));
        assertEquals("<p>Unsaved preview content</p>", restored.getData());
        assertEquals("/preview-test.html", request.getAttribute("path_filter_orig_path"));
        assertEquals(Boolean.TRUE, request.getAttribute("isPreview"));
        assertEquals(200, response.getStatus());
    }

    /** New pages also receive reconstructed fields without selecting another page's planned media. */
    @Test
    void restoresSerializedNewPage() throws Exception {
        DocDetails doc = previewDocument();
        doc.setDocId(-1);
        DocDetails restored = submitAndSerialize(doc);

        assertEquals("forward:/showdoc.do", controller.preview(request, response));
        assertNotNull(restored.getEditorFields());
        assertEquals(-1, restored.getDocId());
        assertNull(request.getAttribute(PlannedAccess.PREVIEW_DOC));
    }

    /** Restoring a preview uses the page's planned media settings even after another tab switches domains. */
    @Test
    void restoresPlannedMediaUsingThePreviewDomain() throws Exception {
        DocDetails doc = previewDocument();
        doc.setPublicable(true);
        submitAndSerialize(doc);
        RequestBean bean = new RequestBean();
        bean.setDomain("other-tab.test");
        requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(bean);
        when(GroupsDB.getInstance().getDomain(67)).thenReturn("preview.test");
        planned.when(PlannedAccess::enabled).thenAnswer(call -> "preview.test".equals(bean.getDomain()));

        assertEquals("forward:/showdoc.do", controller.preview(request, response));
        assertEquals(41, request.getAttribute(PlannedAccess.PREVIEW_DOC));
    }

    /** Existing editor fields keep their current media selection instead of being reconstructed. */
    @Test
    void preservesExistingEditorFields() {
        DocDetails doc = previewDocument();
        DocEditorFields fields = doc.getEditorFields();
        fields.setPlannedMedia(true);
        request.getSession().setAttribute("ShowdocAction.showDocData", doc);

        assertEquals("forward:/showdoc.do", controller.preview(request, response));
        assertSame(fields, doc.getEditorFields());
        assertEquals(41, request.getAttribute(PlannedAccess.PREVIEW_DOC));
    }

    /** Reconstructing planned media does not bypass the page-specific permission check. */
    @Test
    void deniesUnauthorizedSerializedPlannedPreview() throws Exception {
        planned.when(PlannedAccess::enabled).thenReturn(true);
        editor.when(() -> EditorDB.isPageEditable(admin, 42)).thenReturn(false);
        DocDetails doc = previewDocument();
        doc.setPublicable(true);
        submitAndSerialize(doc);

        assertNull(controller.preview(request, response));
        assertEquals(404, response.getStatus());
        assertNull(request.getAttribute(PlannedAccess.PREVIEW_DOC));
        assertNull(request.getAttribute("ShowdocAction.showDocData"));
    }

    /** A session without a preview document still forwards to the existing not-found page. */
    @Test
    void handlesMissingPreview() {
        assertEquals("forward:/404.jsp", controller.preview(request, response));
    }

    /** Preview URLs and header rules use the destination folder and the current URL mode. */
    @ParameterizedTest
    @CsvSource({
        "false, true, renamed.html, /moved/renamed.html",
        "true, true, '', /moved/unsaved-title.html",
        "false, false, /preview-test.html, /preview-test.html"
    })
    void resolvesUnsavedPreviewAndHeaders(boolean automatic, boolean inherited, String generationInput, String resolvedPath) throws Exception {
        DocDetails doc = previewDocument();
        doc.setGroupId(67);
        doc.getEditorFields().getGroupDetails().setGroupId(88);
        doc.setGenerateUrlFromTitle(automatic);
        doc.setUrlInheritGroup(inherited);
        doc.setEditorVirtualPath("renamed.html");
        when(GroupsDB.getInstance().getDomain(88)).thenReturn("moved.test");
        RequestBean bean = new RequestBean();
        bean.setDomain("original.test");
        requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(bean);
        editor.when(() -> EditorDB.setVirtualPath(any(EditorForm.class))).thenAnswer(invocation -> {
            EditorForm form = invocation.getArgument(0);
            assertEquals("moved.test", bean.getDomain());
            assertEquals(88, form.getGroupId());
            assertEquals(generationInput, form.getVirtualPath());
            form.setVirtualPath(resolvedPath);
            return null;
        });
        WebpagesDatatable datatable = new WebpagesDatatable(null, null, null);
        Map<String, String> expected = Map.of("X-Robots-Tag", "noindex");
        try (MockedStatic<PathFilter> filter = mockStatic(PathFilter.class)) {
            filter.when(() -> PathFilter.previewPageHeaders(resolvedPath, doc, request, response)).thenAnswer(call -> {
                assertEquals("moved.test", bean.getDomain());
                return expected;
            });
            assertEquals(expected, datatable.httpHeaders(doc, request, response));
            assertEquals("original.test", bean.getDomain());
            assertEquals(88, doc.getGroupId());
        }
        doc.setGroupId(67);
        JSONObject result = new JSONObject(datatable.preview(doc, request));
        assertEquals("original.test", bean.getDomain());
        assertEquals(resolvedPath, result.getString("virtualPath"));
        assertEquals("moved.test", result.getString("domainName"));
        assertEquals(resolvedPath, ((DocDetails) request.getSession().getAttribute("ShowdocAction.showDocData")).getVirtualPath());
        request.getSession().setAttribute("preview.editorDomainName", "original.test");
        assertEquals("forward:/showdoc.do", controller.preview(request, response));
        assertEquals("moved.test", bean.getDomain());
        assertEquals("original.test", request.getSession().getAttribute("preview.editorDomainName"));
    }

    /** Ordinary and serialized sessions reject superseded review IDs and keep review markers out of regular previews. */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void reviewDoesNotReplaceNormalPreviewOrRenderAnotherTabsSnapshot(boolean serialized) {
        if (serialized) request.setSession(new SerializingMockHttpSession());
        WebpagesDatatable datatable = new WebpagesDatatable(null, null, null);
        datatable.preview(previewDocument(), request);
        request.addHeader("X-WebJET-Review", "true");
        String first = new JSONObject(datatable.preview(previewDocument(), request)).getString("reviewId");
        DocDetails marked = previewDocument();
        marked.setData("<p data-wj-review-node='0'>Review</p>");
        String second = new JSONObject(datatable.preview(marked, request)).getString("reviewId");

        request.setParameter("review", first);
        assertNull(controller.preview(request, response));
        assertEquals(404, response.getStatus());
        assertNull(request.getAttribute("ShowdocAction.showDocData"));
        request.setParameter("review", second);
        assertEquals("forward:/showdoc.do", controller.preview(request, new MockHttpServletResponse()));
        DocDetails rendered = (DocDetails) request.getAttribute("ShowdocAction.showDocData");
        assertEquals(second, request.getAttribute(WriteTag.REVIEW_ID));
        assertEquals(marked.getData(), rendered.getData());
        assertNotNull(rendered.getEditorFields());
        request.removeParameter("review");
        assertEquals("forward:/showdoc.do", controller.preview(request, new MockHttpServletResponse()));
        assertNull(request.getAttribute(WriteTag.REVIEW_ID));
        assertEquals("<p>Unsaved preview content</p>", ((DocDetails) request.getAttribute("ShowdocAction.showDocData")).getData());
    }

    /** A linked page may use its master's folder without edit rights there, but unrelated folders still require them. */
    @Test
    void allowsSharedMasterFolderForSlaveButNotAnUnrelatedDestination() {
        WebpagesDatatable datatable = new WebpagesDatatable(null, null, null);
        DocDetails doc = previewDocument();
        doc.getEditorFields().getGroupDetails().setGroupId(88);
        groups.when(() -> GroupsDB.isGroupEditable(admin, 88)).thenReturn(false);
        mappings.when(() -> MultigroupMappingDB.getMasterDocId(42)).thenReturn(41);
        DocDetails master = new DocDetails();
        master.setGroupId(88);
        when(DocDB.getInstance().getDoc(41, -1, false)).thenReturn(master);
        documents.when(() -> DocDB.canAccess(master, admin, true)).thenReturn(true);
        assertTrue(new JSONObject(datatable.preview(doc, request)).getBoolean("ok"));
        master.setGroupId(99);
        assertThrows(AccessDeniedException.class, () -> datatable.preview(doc, request));
    }

    /** Denied destinations block header lookup, and a denied page or folder leaves no preview in the session. */
    @Test
    void deniedPageOrDestinationDoesNotExposePreviewMetadata() {
        WebpagesDatatable datatable = new WebpagesDatatable(null, null, null);
        DocDetails doc = previewDocument();
        doc.getEditorFields().getGroupDetails().setGroupId(88);
        groups.when(() -> GroupsDB.isGroupEditable(admin, 88)).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> datatable.preview(doc, request));
        assertThrows(AccessDeniedException.class, () -> datatable.httpHeaders(doc, request, response));
        doc.getEditorFields().getGroupDetails().setGroupId(67);
        permissions.when(() -> EditorService.hasPagePermission(eq(admin), any())).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> datatable.preview(doc, request));
        assertNull(request.getSession().getAttribute("ShowdocAction.showDocData"));
    }

    private DocDetails previewDocument() {
        DocDetails doc = new DocDetails();
        doc.setDocId(42);
        doc.setData("<p>Unsaved preview content</p>");
        doc.setVirtualPath("/preview-test.html");
        doc.setGenerateUrlFromTitle(false);
        DocEditorFields fields = new DocEditorFields();
        fields.setGroupDetails(new GroupDetails());
        fields.getGroupDetails().setGroupId(67);
        doc.setEditorFields(fields);
        return doc;
    }

    private DocDetails submitAndSerialize(DocDetails doc) throws Exception {
        JSONObject result = new JSONObject(new WebpagesDatatable(null, null, null).preview(doc, request));
        assertTrue(result.getBoolean("ok"));
        assertEquals("/preview-test.html", result.getString("virtualPath"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(request.getSession().getAttribute("ShowdocAction.showDocData"));
        }
        DocDetails restored;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            restored = (DocDetails) in.readObject();
        }
        assertNull(restored.getEditorFields(), "Session serialization must reproduce the missing transient field");
        request.getSession().setAttribute("ShowdocAction.showDocData", restored);
        return restored;
    }
}
