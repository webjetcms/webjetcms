package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.basket.rest.ProductListRestController;
import sk.iway.iwcm.components.blog.rest.BlogRestController;
import sk.iway.iwcm.components.news.NewsRestController;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsEntity;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsRepository;
import sk.iway.iwcm.system.datatable.settings.fields.jpa.FieldsSettingsEntity;
import sk.iway.iwcm.system.datatable.settings.fields.rest.FieldsSettingsService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.doc.TemplatesGroupBean;
import sk.iway.iwcm.doc.TemplatesGroupDB;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefRepository;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import tools.jackson.databind.json.JsonMapper;

/** Verifies preparation of submitted page edits before the editor save workflow. */
class WebpagesDatatableTest {
    @AutoClose private static final ValidatorFactory validators = Validation.buildDefaultValidatorFactory();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private WebpagesRestController controller;
    private EditorFacade facade;
    private DocDetailsRepository repository;
    private FieldsSettingsService settings;
    private DocDetails published;
    @AutoClose private MockedStatic<Constants> constants;
    @AutoClose private MockedStatic<InitServlet> initServlet;
    @AutoClose private MockedStatic<DocDB> documents;
    @AutoClose private MockedStatic<Tools> tools;
    @AutoClose private MockedStatic<CloudToolsForCore> cloud;

    @BeforeEach
    void setUp() {
        constants = mockStatic(Constants.class);
        MockServletContext servletContext = new MockServletContext();
        constants.when(Constants::getServletContext).thenReturn(servletContext);
        initServlet = mockStatic(InitServlet.class);
        documents = mockStatic(DocDB.class);
        tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
        cloud = mockStatic(CloudToolsForCore.class);
        cloud.when(CloudToolsForCore::getDomainId).thenReturn(9);
        settings = mock(FieldsSettingsService.class);
        tools.when(() -> Tools.getSpringBean("fieldsSettingsService", FieldsSettingsService.class)).thenReturn(settings);
        when(settings.getFieldsSettings(DocDetails.class.getName(), 9)).thenReturn(new FieldsSettingsEntity[0]);
        when(settings.getFieldsSettings(DocEditorFields.class.getName(), 9)).thenReturn(new FieldsSettingsEntity[0]);

        DocDB database = mock(DocDB.class);
        documents.when(DocDB::getInstance).thenReturn(database);
        published = page("Published value");
        when(database.getDoc(123, -1, false)).thenReturn(published);
        facade = mock(EditorFacade.class);
        repository = mock(DocDetailsRepository.class);
        controller = spy(new WebpagesRestController(repository, facade, mock(DocAtrDefRepository.class), null, null));
        controller.setRequest(request);
        controller.setValidator(validators.getValidator());
        doNothing().when(controller).addInsertEditNotify(anyBoolean(), anyList());
        doReturn(false).when(controller).isRefreshMenuRequired(any(), any());
        when(facade.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    /** Omitted optional values come from the selected version, for work saves and publication alike. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesHiddenFieldFromSelectedHistory(boolean publish) {
        fieldSetting("fieldA").setHiddenEditor(true);
        DocDetails history = page("Work version value");
        when(facade.getExistingDocForEditor(123, 456)).thenReturn(history);
        DocDetails submitted = JsonMapper.builder().build().readValue(
            "{\"docId\":123,\"historyId\":456,\"title\":\"Changed title\",\"navbar\":\"Menu\"}", DocDetails.class);
        submitted.setEditorFields(new DocEditorFields());
        submitted.getEditorFields().setRequestPublish(publish);
        assertEquals("", submitted.getFieldA());

        DocDetails saved = controller.editItem(submitted, 123);

        assertEquals("Work version value", saved.getFieldA());
        assertEquals("Changed title", saved.getTitle());
        assertEquals(publish, saved.getEditorFields().isRequestPublish());
        assertEquals("Published value", published.getFieldA());
        verify(facade).save(submitted);
        verify(settings).getFieldsSettings(DocDetails.class.getName(), 9);
        verifyNoInteractions(repository);
    }

    /** Template 7 requires A. Its group requires B and hides the globally required C. */
    @ParameterizedTest
    @CsvSource({"hidden, 0, 7", "disabled, 8, 7", "editable, 8, 8"})
    void validatesCustomFieldsUsingTheTemplateThatWillBeSaved(String setting, int submittedId, int expectedId) {
        if ("hidden".equals(setting)) fieldSetting("tempId").setHiddenEditor(true);
        if ("disabled".equals(setting)) fieldSetting("tempId").setDisabled(true);
        var revision = page("");
        revision.setTempId(7);
        when(facade.getExistingDocForEditor(123, 456)).thenReturn(revision);

        var templateField = requiredTextField("A");
        templateField.setBonusClassName(TemplateDetails.class.getName());
        templateField.setBonusEntityId(7L);
        var groupField = requiredTextField("B");
        groupField.setBonusClassName(TemplateDetails.class.getName());
        groupField.setTemplatesGroupId(3L);
        var hidden = new CustomFieldsEntity();
        hidden.setAlphabet("C");
        hidden.setType("none");
        hidden.setValue("none");
        hidden.setBonusClassName(TemplateDetails.class.getName());
        hidden.setTemplatesGroupId(3L);
        mockCustomFields(templateField, groupField, requiredTextField("C"), hidden);

        var template = new TemplateDetails();
        template.setTempId(7);
        template.setTemplatesGroupId(3L);
        var templates = mock(TemplatesDB.class);
        when(templates.getTemplate(7)).thenReturn(template);
        when(templates.getTemplate(8)).thenReturn(new TemplateDetails());
        var groups = mock(TemplatesGroupDB.class);
        when(groups.getByIdCached(3L)).thenReturn(new TemplatesGroupBean());
        try (var db = mockStatic(TemplatesDB.class); var groupDb = mockStatic(TemplatesGroupDB.class)) {
            db.when(TemplatesDB::getInstance).thenReturn(templates);
            groupDb.when(TemplatesGroupDB::getInstance).thenReturn(groups);
            var attributes = mock(DocAtrDefRepository.class);
            for (WebpagesDatatable editor : List.of(controller, new NewsRestController(repository, facade, attributes),
                    new BlogRestController(repository, facade, attributes))) {
                var submitted = page("");
                submitted.setTempId(submittedId);
                submitted.setHistoryId(456);

                var errors = validateCustomFields(editor, submitted, 123L, new DatatableRequest<>());

                String name = editor.getClass().getSimpleName();
                assertEquals(expectedId, submitted.getTempId(), name);
                assertEquals(expectedId == 7, errors.hasFieldErrors("errorField.fieldA"), name);
                assertEquals(expectedId == 7, errors.hasFieldErrors("errorField.fieldB"), name);
                assertEquals(expectedId != 7, errors.hasFieldErrors("errorField.fieldC"), name);
            }
        }
        if ("editable".equals(setting)) verifyNoInteractions(facade);
    }

    /** A product import matched by column uses a spreadsheet row key until the product is resolved. */
    @Test
    void doesNotLoadPageForProductImportRowKey() {
        fieldSetting("tempId").setHiddenEditor(true);
        mockCustomFields();
        var products = new ProductListRestController(repository, facade, mock(DocAtrDefRepository.class));
        var target = new DatatableRequest<Long, DocDetails>();
        target.setDztotalchunkcount(1);
        target.setUpdateByColumn("title");

        validateCustomFields(products, page(""), 2L, target);

        verifyNoInteractions(facade);
    }

    private static CustomFieldsEntity requiredTextField(String alphabet) {
        var field = new CustomFieldsEntity();
        field.setAlphabet(alphabet);
        field.setType("text");
        field.setValue("text");
        field.setRequired(true);
        return field;
    }

    private void mockCustomFields(CustomFieldsEntity... fields) {
        var customFields = mock(CustomFieldsRepository.class);
        when(customFields.findAllCandidates(DocDetails.class.getName(), 123L, 9)).thenReturn(List.of(fields));
        tools.when(() -> Tools.getSpringBean("customFieldsRepository", CustomFieldsRepository.class)).thenReturn(customFields);
    }

    private BeanPropertyBindingResult validateCustomFields(WebpagesDatatable editor, DocDetails submitted,
            long rowKey, DatatableRequest<Long, DocDetails> target) {
        editor.setRequest(request);
        target.setAction("edit");
        target.setErrorField(submitted);
        var errors = new BeanPropertyBindingResult(target, "request");
        var prop = mock(Prop.class);
        try (var props = mockStatic(Prop.class)) {
            props.when(() -> Prop.getInstance(Constants.getString("defaultLanguage"))).thenReturn(prop);
            props.when(() -> Prop.getInstance(request)).thenReturn(prop);
            editor.validateEditorForCustomFields(request, target, null, errors, rowKey, submitted);
        }
        return errors;
    }

    @Test
    void rejectsToolEditWithoutPageContent() {
        doReturn(true).when(controller).isWebpageToolRequest();
        DocDetails submitted = page("");
        submitted.setTitle("Changed title");
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> controller.editItem(submitted, 123)).getStatusCode().value());
        verify(facade, never()).save(any());
    }

    /** Both REST and tool edits must pass the draft request to the editor's history check unchanged. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesDraftRequestWithoutHistory(boolean tool) {
        constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(true);
        doReturn(tool).when(controller).isWebpageToolRequest();
        when(facade.getExistingDocForEditor(123, 0)).thenReturn(published);
        DocDetails submitted = page("");
        submitted.setData("<p>Draft</p>");
        submitted.setAvailable(true);
        submitted.getEditorFields().setRequestPublish(false);

        controller.editItem(submitted, 123);

        verify(facade).save(submitted);
        assertFalse(submitted.getEditorFields().isRequestPublish());
        assertTrue(submitted.isAvailable());
    }

    /** Explicit direct saves keep the submitted visibility and omitted copy destinations. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void savesDirectlyWithoutHistory(boolean available) {
        constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(true);
        doReturn(true).when(controller).isWebpageToolRequest();
        var copies = List.of(new GroupDetails());
        published.getEditorFields().setGroupCopyDetails(copies);
        when(facade.getExistingDocForEditor(123, 0)).thenReturn(published);
        DocDetails submitted = page("");
        submitted.setData("<p>Updated</p>");
        submitted.setAvailable(available);
        submitted.getEditorFields().setRequestPublish(true);
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.submittedRow(request, 123)).thenReturn(Map.of(
                    "data", submitted.getData(), "available", available, "editorFields", Map.of("requestPublish", true)));

            DocDetails saved = controller.editItem(submitted, 123);

            assertTrue(saved.getEditorFields().isRequestPublish());
            assertEquals(available, saved.isAvailable());
            assertEquals(copies, saved.getEditorFields().getGroupCopyDetails());
        }
    }

    /** A tool can clear either access list explicitly and inherits omitted lists from the selected revision. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        11,22    | {}                            | 11,22
        11,22    | {"permisions":[]}             | 22
        11,22    | {"emails":[33]}               | 11,33
        11,22    | {"permisions":[],"emails":[]} | ''
        11,22,99 | {}                            | 11,99,22
        11,22,99 | {"permisions":[]}             | 22,99
        11,22,99 | {"emails":[]}                 | 11,99
        11,22,99 | {"emails":[99]}               | 11,99
        11,22,99 | {"permisions":[99]}           | 99,22
        11,22,99 | {"permisions":[],"emails":[]} | ''
        """)
    void toolEditPreservesOmittedAccessGroups(String originalGroups, String accessFields, String expectedGroups) {
        doReturn(true).when(controller).isWebpageToolRequest();
        DocDetails revision = page("Draft");
        // The editor only resolves 11 and 22. An unknown ID must survive in an omitted list.
        revision.setPasswordProtected(originalGroups);
        revision.getEditorFields().setPermisions(new Integer[] {11});
        revision.getEditorFields().setEmails(new Integer[] {22});
        when(facade.getExistingDocForEditor(123, 456)).thenReturn(revision);
        DocDetails submitted = page("");
        submitted.setHistoryId(456);
        submitted.setData("<p>New text</p>");
        submitted.setAvailable(true);
        DocEditorFields fields = JsonMapper.builder().build().readValue(accessFields, DocEditorFields.class);
        fields.setGroupDetails(new GroupDetails());
        fields.getGroupDetails().setGroupId(25);
        fields.setRequestPublish(true);
        submitted.setEditorFields(fields);
        when(facade.save(submitted)).thenAnswer(call -> {
            submitted.getEditorFields().toDocDetails(submitted);
            return submitted;
        });

        DocDetails saved = controller.editItem(submitted, 123);

        assertEquals(expectedGroups, saved.getPasswordProtected());
    }

    /** Both the editor and tools must use the selected revision for protected nested fields. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesLockedEditorFields(boolean tool) {
        doReturn(tool).when(controller).isWebpageToolRequest();
        fieldSetting("editorFields.permisions").setDisabled(true);
        var copies = new FieldsSettingsEntity();
        copies.setFieldName("groupCopyDetails");
        copies.setHiddenEditor(true);
        when(settings.getFieldsSettings(DocEditorFields.class.getName(), 9)).thenReturn(new FieldsSettingsEntity[] {copies});
        DocDetails revision = page("Draft");
        revision.setPasswordProtected("11,22,99"); // The editor could not resolve group 99.
        revision.getEditorFields().setPermisions(new Integer[] {11});
        revision.getEditorFields().setEmails(new Integer[] {22});
        revision.getEditorFields().setGroupCopyDetails(List.of(new GroupDetails()));
        when(facade.getExistingDocForEditor(123, 456)).thenReturn(revision);
        DocDetails submitted = page("");
        submitted.setHistoryId(456);
        submitted.setData("<p>Updated</p>");
        var fields = submitted.getEditorFields();
        fields.setGroupDetails(new GroupDetails());
        fields.setPermisions(new Integer[0]);
        fields.setEmails(new Integer[0]);
        fields.setGroupCopyDetails(List.of());

        DocDetails saved = controller.editItem(submitted, 123);
        saved.getEditorFields().toDocDetails(saved);
        assertEquals("11,99", saved.getPasswordProtected());
        assertEquals(revision.getEditorFields().getGroupCopyDetails(), saved.getEditorFields().getGroupCopyDetails());
    }

    /** Access and email groups share a database column. Only the editable type may be submitted. */
    @Test
    void checksGroupTypeWhenOneSelectionIsLocked() {
        fieldSetting("editorFields.permisions").setDisabled(true);
        when(facade.getExistingDocForEditor(123, 0)).thenReturn(published);
        doThrow(new IllegalArgumentException()).when(controller).throwError("editor.user_groups.invalid");
        var submitted = page("");
        submitted.getEditorFields().setEmails(new Integer[] {22});
        var group = new UserGroupDetails();
        try (var groups = mockStatic(UserGroupsDB.class)) {
            var database = mock(UserGroupsDB.class);
            groups.when(UserGroupsDB::getInstance).thenReturn(database);
            when(database.getUserGroup(22)).thenReturn(group);
            group.setUserGroupType(UserGroupDetails.TYPE_PERMS);
            assertThrows(IllegalArgumentException.class, () -> controller.editItem(submitted, 123));
            verify(facade, never()).save(any());
            group.setUserGroupType(UserGroupDetails.TYPE_EMAIL);
            assertArrayEquals(new Integer[] {22}, controller.editItem(submitted, 123).getEditorFields().getEmails());
        }
    }

    /** webpages_action changes the loaded page directly and submits no editor body. */
    @Test
    void toolActionKeepsTheUpdatedTags() {
        doReturn(true).when(controller).isWebpageToolRequest();
        published.setPerexGroups(new Integer[] {11});
        when(facade.getExistingDocForEditor(123, 0)).thenReturn(published);
        DocDetails updated = page("Original");
        updated.setData("<p>Text</p>");
        updated.setPerexGroups(new Integer[] {11, 12});

        assertArrayEquals(new Integer[] {11, 12}, controller.editItem(updated, 123).getPerexGroups());
    }

    /** Disabled values are retained even if a client explicitly submits a replacement. */
    @ParameterizedTest
    @ValueSource(strings = {"Stored value", ""})
    void preservesDisabledField(String storedValue) {
        fieldSetting("fieldA").setDisabled(true);
        DocDetails stored = page(storedValue);
        when(facade.getExistingDocForEditor(123, 0)).thenReturn(stored);

        DocDetails saved = controller.editItem(page("Submitted replacement"), 123);

        assertEquals(storedValue, saved.getFieldA());
    }

    @Nested
    class ToolPageCreation {
        @AutoClose final MockedStatic<AiToolService> dispatch = mockStatic(AiToolService.class);
        @AutoClose final MockedStatic<WebpagesService> pages = mockStatic(WebpagesService.class);
        final GroupDetails folder = new GroupDetails();
        final DocDetails draft = page("Inherited value");
        final DocDetails defaults = page("Folder default");

        @BeforeEach
        void selectFolder() {
            var user = new Identity();
            request.getSession().setAttribute(Constants.USER_KEY, user);
            request.getSession().setAttribute(Constants.SESSION_GROUP_ID, "10");
            request.setParameter("groupId", "25");
            folder.setGroupId(25);
            draft.setDocId(-1);
            draft.setGroupId(25);
            draft.getEditorFields().setGroupDetails(folder);
            draft.getEditorFields().setRequestPublish(false);
            dispatch.when(() -> AiToolService.isToolRequest(request, WebpagesRestController.class)).thenReturn(true);
            pages.when(() -> WebpagesService.requireCreateFolder(user, 25)).thenReturn(folder);
            pages.when(() -> WebpagesService.getOneItem(eq(-1L), eq(25), eq(-1), eq(facade), any(), anyList(), eq(request)))
                    .thenReturn(draft);
            doReturn(defaults).when(facade).getDocForEditor(-1, -1, 25);
            doReturn(defaults).when(facade).getDocForEditor(-1, -1, 25, false);
        }

        /** The parent path controls the new page's inherited selection for both entry points. */
        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void preservesHiddenEditorDefault(boolean tool) {
            doReturn(tool).when(controller).isWebpageToolRequest();
            fieldSetting("editorFields.emails").setHiddenEditor(true);
            defaults.getEditorFields().setEmails(new Integer[] {22});
            draft.getEditorFields().setEmails(new Integer[0]);
            folder.setFullPath("/Site");
            try (var translations = mockStatic(Prop.class)) {
                var prop = mock(Prop.class);
                translations.when(() -> Prop.getInstance(Constants.getString("defaultLanguage"))).thenReturn(prop);
                when(prop.getText("config.trash_dir")).thenReturn("/Trash");
                assertArrayEquals(new Integer[] {22}, controller.insertItem(draft).getEditorFields().getEmails());
                if (!tool) verify(facade).getDocForEditor(-1, -1, 25, false);
            }
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void fullBodyKeepsProtectedFolderDefaultAndCurrentEditorFolder(boolean disableHistory) {
            constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(disableHistory);
            fieldSetting("fieldA").setHiddenEditor(true);
            assertEquals(25, controller.getDefaultOptions(Pageable.unpaged(), false).getGroupId());
            assertEquals("10", request.getSession().getAttribute(Constants.SESSION_GROUP_ID));
            assertSame(draft, controller.insertItem(draft));
            assertEquals("Folder default", draft.getFieldA());
            assertFalse(draft.getEditorFields().isRequestPublish());
            verify(facade).save(draft);
        }

        @ParameterizedTest
        @CsvSource({
            ", , , <p>Folder template</p>, About",
            "'', Menu label, false, <p>&nbsp;</p>, Menu label",
            "<p>New content</p>, Menu label, true, <p>New content</p>, Menu label"
        })
        void compactBodyOverridesOnlyRequestedDefaults(String html, String navbar, Boolean publish, String expectedHtml, String expectedNavbar) {
            draft.setTempId(17);
            draft.setSortPriority(80);
            draft.setData("<p>Folder template</p>");
            DatatableRestControllerV2.addNotify(new NotifyBean("Previous request", "Old message", NotifyBean.NotifyType.WARNING));
            when(facade.save(draft)).thenReturn(published);
            var response = controller.createFromFolder(new WebpagesRestController.NewPage("About", html, navbar, publish));
            assertEquals(201, response.getStatusCode().value());
            assertEquals(published.getDocId(), response.getBody().id());
            assertFalse(controller.hasNotify());
            assertEquals("About", draft.getTitle());
            assertEquals(expectedNavbar, draft.getNavbar());
            assertEquals(expectedHtml, draft.getData());
            assertEquals(Boolean.TRUE.equals(publish), draft.isAvailable());
            assertEquals(Boolean.TRUE.equals(publish), draft.getEditorFields().isRequestPublish());
            assertEquals(25, draft.getGroupId());
            assertSame(folder, draft.getEditorFields().getGroupDetails());
            assertEquals(17, draft.getTempId());
            assertEquals(80, draft.getSortPriority());
            assertEquals("Inherited value", draft.getFieldA());
            verify(facade).save(draft);
        }

        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void compactCreateSavesTheEffectiveTemplateWithTheDefaultPublicationState(boolean forceFolderTemplate) {
            folder.setTempId(8);
            folder.setForceTheUseOfGroupTemplate(forceFolderTemplate);
            draft.setTempId(8);
            pages.when(() -> WebpagesService.requirePageTemplate(folder, 8, 15)).thenCallRealMethod();
            var folderTemplate = new TemplateDetails();
            folderTemplate.setTempId(8);
            var selected = new TemplateDetails();
            selected.setTempName("Landing page");
            selected.setTempId(15);
            var templates = mock(TemplatesDB.class);
            when(templates.getTemplate(8)).thenReturn(folderTemplate);
            when(templates.getTemplates(25)).thenReturn(List.of(selected));
            when(facade.save(draft)).thenReturn(published);
            try (var db = mockStatic(TemplatesDB.class)) {
                db.when(TemplatesDB::getInstance).thenReturn(templates);
                db.when(() -> TemplatesDB.filterDeviceTemplates(anyList())).thenCallRealMethod();
                var response = controller.createFromFolder(new WebpagesRestController.NewPage("About", "<p>Library</p>", null, null, 15));
                assertEquals(201, response.getStatusCode().value());
                assertEquals(forceFolderTemplate ? 8 : 15, draft.getTempId());
                assertFalse(draft.getEditorFields().isRequestPublish());
                verify(facade).save(draft);
            }
        }

        @Test
        void rejectsAnExplicitChangeToAProtectedTemplateBeforeSaving() {
            draft.setTempId(8);
            var selected = new TemplateDetails();
            selected.setTempId(15);
            pages.when(() -> WebpagesService.requirePageTemplate(folder, 8, 15)).thenReturn(selected);
            fieldSetting("tempId").setDisabled(true);
            var change = new WebpagesRestController.NewPage("About", null, null, null, 15);
            assertEquals(403, assertThrows(ResponseStatusException.class, () -> controller.createFromFolder(change)).getStatusCode().value());
            verify(facade, never()).save(any());
        }

        @Test
        void invalidFolderCannotFallBackToCurrentEditorFolder() {
            request.setParameter("groupId", "0");
            assertEquals(400, assertThrows(ResponseStatusException.class, () -> controller.createFromFolder(
                    new WebpagesRestController.NewPage("About", null, null, null))).getStatusCode().value());
            pages.verifyNoInteractions();
            verifyNoInteractions(facade);
        }
    }

    private FieldsSettingsEntity fieldSetting(String name) {
        var field = new FieldsSettingsEntity();
        field.setFieldName(name);
        when(settings.getFieldsSettings(DocDetails.class.getName(), 9)).thenReturn(new FieldsSettingsEntity[] {field});
        return field;
    }

    /** Empty strings still clear editable optional fields. */
    @Test
    void allowsClearingEditableField() {
        DocDetails stored = page("Stored value");
        when(facade.getExistingDocForEditor(123, 0)).thenReturn(stored);

        DocDetails saved = controller.editItem(page(""), 123);

        assertEquals("", saved.getFieldA());
    }

    /** Both URL fields are cleaned only when the submitted value contains spaces or diacritics. */
    @ParameterizedTest
    @CsvSource({
        "'Orange vypína 3G sieť, aby mohol ďalej vylepšovať parametre modernejších sietí, vrátane 5G', orange-vypina-3g-siet-aby-mohol-dalej-vylepsovat-parametre-modernejsich-sieti-vratane-5g",
        "Nova sprava.html, nova-sprava.html",
        "správa.html, sprava.html",
        "Sprava.html, Sprava.html",
        "Pobocky/*, Pobocky/*",
        "pobocky/Detail*, pobocky/Detail*",
        "<b>Nová správa</b>.html, nova-sprava.html",
        "archiv--2026.html, archiv--2026.html"
    })
    void cleansSubmittedUrlFields(String input, String expected) {
        constants.when(() -> Constants.getString("DocTools.removeCharsDir")).thenReturn("[^a-zA-Z/_0-9\\-\\.=]");
        when(facade.getExistingDocForEditor(123, 0)).thenReturn(published);
        DocDetails submitted = page("");
        submitted.setVirtualPath("/novinky/" + input);
        submitted.setEditorVirtualPath(input);

        DocDetails saved = controller.editItem(submitted, 123);

        assertEquals("/novinky/" + expected, saved.getVirtualPath());
        assertEquals(expected, saved.getEditorVirtualPath());
    }

    /** Required fields remain subject to validation before any stored values are merged. */
    @Test
    void rejectsMissingRequiredTitleBeforeMerge() {
        DocDetails submitted = JsonMapper.builder().build().readValue(
            "{\"docId\":123,\"navbar\":\"Menu\"}", DocDetails.class);
        assertThrows(ConstraintViolationException.class, () -> controller.edit(123, submitted));
        verifyNoInteractions(facade, repository);
    }

    private DocDetails page(String fieldA) {
        DocDetails page = new DocDetails();
        page.setDocId(123);
        page.setTitle("Original title");
        page.setNavbar("Menu");
        page.setFieldA(fieldA);
        page.setEditorFields(new DocEditorFields());
        return page;
    }
}
