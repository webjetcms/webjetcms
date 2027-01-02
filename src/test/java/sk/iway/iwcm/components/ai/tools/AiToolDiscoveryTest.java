package sk.iway.iwcm.components.ai.tools;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.listeners.MockCreationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.handler.MappedInterceptor;

import jakarta.servlet.FilterRegistration;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRegistration;
import com.webjetcms.ai.AiToolArgumentValidator;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.chat.AiChatEntry.WriteOutcome;
import sk.iway.iwcm.components.ai.dto.AiChatRequest;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionRepository;
import sk.iway.iwcm.components.ai.rest.AiChatStore;
import sk.iway.iwcm.components.ai.rest.AssistantDefinitionRestController;
import sk.iway.iwcm.components.ai.skills.AiSkillEntity;
import sk.iway.iwcm.components.ai.skills.AiSkillRepository;
import sk.iway.iwcm.components.ai.skills.AiSkillRestController;
import sk.iway.iwcm.components.ai.tools.advice.ConfigurationToolResponseAdvice;
import sk.iway.iwcm.components.ai.tools.advice.WebpageCreateToolResponseAdvice;
import sk.iway.iwcm.components.ai.tools.advice.WebpageListToolResponseAdvice;
import sk.iway.iwcm.components.ai.tools.catalog.AiToolEntity;
import sk.iway.iwcm.components.ai.tools.catalog.AiToolsController;
import sk.iway.iwcm.components.ai.tools.registry.AiToolInputs;
import sk.iway.iwcm.components.ai.tools.registry.AiToolRegistry;
import sk.iway.iwcm.components.ai.tools.runtime.AiAssistantRuntime;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolDefinition;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol.Result;
import sk.iway.iwcm.components.configuration.ConfigurationController;
import sk.iway.iwcm.components.configuration.ConfigurationService;
import sk.iway.iwcm.components.configuration.ServerMaintenanceRestController;
import sk.iway.iwcm.components.configuration.model.ConfDetailsDto;
import sk.iway.iwcm.components.structuremirroring.GroupMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.MirroringService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDBForTest;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupEditorField;
import sk.iway.iwcm.doc.GroupPublisher;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.rest.GroupSchedulerDto;
import sk.iway.iwcm.editor.rest.GroupSchedulerDtoRepository;
import sk.iway.iwcm.editor.rest.GroupsRestController;
import sk.iway.iwcm.editor.rest.WebpagesRestController;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.adminlog.AdminlogNotifyManager;
import sk.iway.iwcm.system.datatable.DatatableExceptionHandler;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.NotifyBean;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.datatable.events.DatatableEvent;
import sk.iway.iwcm.system.datatable.events.DatatableEventType;
import sk.iway.iwcm.system.datatable.settings.customfields.rest.CustomFieldsService;
import sk.iway.iwcm.system.spring.SpringAppInitializer;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.spring.services.WebjetSecurityService;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Exercises both discovery steps through the same named-call filter and MVC handlers used by assistants. */
class AiToolDiscoveryTest {
    private static final String BASE = "/admin/rest/ai/tools";
    private final List<Object> mocks = new ArrayList<>();
    private final MockCreationListener trackMocks = (mock, settings) -> mocks.add(mock);
    private final AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
    private final MockHttpSession session = new MockHttpSession();
    private final JsonMapper json = JsonMapper.builder().build();
    private MockMvc mvc;
    private AiToolService tools;
    private AiToolRegistry registry;
    private AiSkillRepository skills;
    private final int domain = CloudToolsForCore.getDomainId();
    private final Set<String> permissions = new HashSet<>(Set.of("cmp_ai_button", "cmp_quiz"));
    private AssistantDefinitionEntity assistant;

    @RestController
    @PreAuthorize("@WebjetSecurityService.hasPermission('cmp_result_probe')")
    @AiTool(include = "createItem")
    static class ItemProbeController {
        record Item(@com.fasterxml.jackson.annotation.JsonProperty("id") UUID key, int revision, List<String> data) {}

        @PostMapping("/admin/rest/probe/items")
        @AiToolResultLink(value = "/custom/item.jsp#record-{id}", optionalQueryId = "revision=revision")
        public Item createItem() {
            return new Item(UUID.fromString("e89f5017-e970-4f97-a74d-e88d867e8921"), 3, List.of("content"));
        }
    }

    @RestController
    @PreAuthorize("@WebjetSecurityService.hasPermission('cmp_quiz')")
    @AiTool(include = "batch")
    static class AuditProbeController {
        @PostMapping("/admin/rest/probe/batch")
        public ResponseEntity<Void> batch() {
            new DatatableEvent<>(11L, DatatableEventType.BEFORE_SAVE).publishEvent();
            Adminlog.add(Adminlog.TYPE_QUIZ, "UPDATE:\nid: 11", 11, -1);
            new DatatableEvent<>(12L, DatatableEventType.BEFORE_DELETE).publishEvent();
            Adminlog.add(Adminlog.TYPE_QUIZ, "DELETE:\nid: 12", 12, -1);
            return ResponseEntity.status(207).build();
        }
    }

    @EnableWebMvc
    @EnableSpringDataWebSupport
    @EnableMethodSecurity(proxyTargetClass = true, securedEnabled = true)
    @Import({AiToolsController.class, AiToolRegistry.class, AiToolService.class, AiToolAuthorization.class,
            AiToolCallFilter.class, AiToolAudit.class, AiChatStore.class, ConfigurationToolResponseAdvice.class,
            WebpageCreateToolResponseAdvice.class, WebpageListToolResponseAdvice.class, AiCreatedEntityResponseAdvice.class,
            ConfigurationController.class, ServerMaintenanceRestController.class, AuditProbeController.class, ItemProbeController.class})
    static class Config {
        @ControllerAdvice(assignableTypes = GroupsRestController.class)
        static class FolderErrors extends DatatableExceptionHandler {}

        @Bean(name = "WebjetSecurityService")
        WebjetSecurityService security() { return mock(WebjetSecurityService.class); }
        @Bean AssistantDefinitionRepository assistants() { return mock(AssistantDefinitionRepository.class); }
        @Bean AiSkillRepository skills() { return mock(AiSkillRepository.class); }
        @Bean AiSkillRestController skillDefinitions(AiSkillRepository skills, AiToolService tools) {
            return new AiSkillRestController(skills, tools);
        }
        @Bean AssistantDefinitionRestController assistantDefinitions(AssistantDefinitionRepository assistants,
                AiSkillRepository skills, AiToolService tools) {
            return new AssistantDefinitionRestController(assistants, null, null, tools, null, skills);
        }
        @Bean ConfigurationService configurationService() { return mock(ConfigurationService.class); }
        @Bean EditorFacade editor() { return mock(EditorFacade.class); }
        @Bean WebpagesRestController webpages(EditorFacade editor) { return spy(new WebpagesRestController(null, editor, null, null, null)); }
        @Bean ApproveService approval() { return mock(ApproveService.class); }
        @Bean GroupSchedulerDtoRepository schedules() { return mock(GroupSchedulerDtoRepository.class); }
        @Bean GroupsRestController groups(GroupSchedulerDtoRepository schedules, ApproveService approval, EditorFacade editor) {
            return spy(new GroupsRestController(schedules, null, editor, approval, null));
        }
        @Bean MappedInterceptor guard(AiToolAuthorization authorization) {
            return new MappedInterceptor(null, new AiToolInterceptor(authorization));
        }
    }

    @BeforeEach
    void setUp() {
        Mockito.framework().addListener(trackMocks);
        var dispatcher = mock(ServletRegistration.class);
        when(dispatcher.getMappings()).thenReturn(List.of("/"));
        context.setServletContext(new MockServletContext() {
            @Override public Map<String, ? extends ServletRegistration> getServletRegistrations() {
                return Map.of(SpringAppInitializer.DISPATCHER_NAME, dispatcher);
            }
            @Override public Map<String, ? extends FilterRegistration> getFilterRegistrations() { return Map.of(); }
        });
        context.register(Config.class, Config.FolderErrors.class);
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context).defaultRequest(get("/").session(session))
                .addFilters(context.getBean(AiToolCallFilter.class)).build();
        tools = context.getBean(AiToolService.class);
        registry = context.getBean(AiToolRegistry.class);
        skills = context.getBean(AiSkillRepository.class);
        var admin = new Identity();
        admin.setAdmin(true);
        session.setAttribute(Constants.USER_KEY, admin);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("admin", "", List.of()));
        var security = context.getBean(WebjetSecurityService.class);
        when(security.isAdmin()).thenReturn(true);
        when(security.hasPermission(anyString())).thenAnswer(call -> permissions.contains(call.getArgument(0)));
        when(security.checkAccessAllowedOnController(any())).thenReturn(true);
        assistant = new AssistantDefinitionEntity();
        assistant.setId(7L);
        assistant.setName("Quiz editor");
        assistant.setAction("live_chat");
        assistant.setInstructions("@tool(ai_tools_preview) @tool(ai_tools_details) @tool(audit_probe_batch)");
        when(context.getBean(AssistantDefinitionRepository.class).findByIdAndDomainId(eq(7L), anyInt()))
                .thenReturn(Optional.of(assistant));
    }

    @AfterEach
    void tearDown() {
        try {
            SecurityContextHolder.clearContext();
            context.close();
        } finally {
            // Recorded MVC requests and stubbed answers can keep the closed context and its tool schemas alive.
            Mockito.framework().removeListener(trackMocks);
            mocks.forEach(Mockito.framework()::clearInlineMock);
        }
    }

    @Test
    void configurationPublishesOnlyImplementedOperationsAndValidFields() {
        var names = registry.assignedEntries(Set.of(), Set.of("configuration")).stream()
                .map(entry -> entry.definition().name()).toList();
        assertEquals(List.of("configuration_add", "configuration_delete", "configuration_edit", "configuration_get_all",
                "configuration_get_autocomplete", "configuration_get_autocomplete_detail", "configuration_get_one",
                "configuration_handle_editor", "server_maintenance_restart"), names);

        var schema = registry.lookup("configuration_add").definition().inputSchema();
        AiToolArgumentValidator.validate(schema, Map.of("body", Map.of("name", "example", "encrypt", true)));
        assertThrows(AiToolArgumentValidator.InvalidArguments.class, () ->
                AiToolArgumentValidator.validate(schema, Map.of("body", Map.of("name", "example", "encrypted", true))));
    }

    @Test
    void restartRequiresItsOwnPermissionForDirectAndToolCalls() throws Exception {
        assistant.setInstructions("@group(configuration)");
        String tool = "server_maintenance_restart";
        String path = "/admin/rest/settings/configuration/restart";
        try (var restart = mockStatic(InitServlet.class)) {
            permissions.add("menuConfig");
            var denied = assertThrows(ServletException.class, () -> mvc.perform(post(path)));
            assertInstanceOf(AccessDeniedException.class, denied.getCause());
            assertTrue(tools.findVisible(tool, adminRequest(), null).isEmpty());
            perform(toolRequest(tool, "{}"), 404);
            restart.verify(InitServlet::restart, never());

            permissions.remove("menuConfig");
            permissions.add("modRestart");
            var accessibleTools = tools.list(adminRequest()).stream().map(AiToolDefinition::name).toList();
            assertTrue(accessibleTools.contains(tool));
            assertFalse(accessibleTools.contains("configuration_add"));
            perform(post(path), 200);
            var response = perform(toolRequest(tool, "{}"), 200);
            assertEquals("empty", response.getHeader(AiToolCallFilter.TOOL_RESPONSE_HEADER));
            restart.verify(InitServlet::restart, times(2));
        }
    }

    @Test
    void configurationToolRedactsSensitiveValuesAndPreservesOrdinaryRows() throws Exception {
        assistant.setInstructions("@group(configuration)");
        permissions.add("menuConfig");
        var service = context.getBean(ConfigurationService.class);
        var password = configurationRow("smtpPassword", "private-stored", "private-display", "private-default");
        var port = configurationRow("smtpPort", "25", "587", "2525");
        var custom = configurationRow("tenantMailLabel", "Office", "Mail", null);
        var encrypted = configurationRow("deliverySetting", "encrypted:private-stored", "private-display", "private-default");
        when(service.getAutocompleteDetail(any(), eq("smtpPassword"))).thenReturn(password);
        when(service.getAll(any(), any(), any())).thenReturn(List.of(password, port, custom, encrypted));

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getString("smtpPassword")).thenReturn("private-runtime");
            var detail = configurationCall("get_autocomplete_detail", Map.of("name", "smtpPassword"));
            assertTrue(detail.path("configured").asBoolean());
            assertTrue(detail.path("redacted").asBoolean());
            assertFalse(detail.has("value") || detail.has("displayValue") || detail.has("oldValue"));

            var rows = configurationCall("get_all", Map.of()).path("content");
            assertEquals(detail, rows.get(0));
            assertEquals(json.valueToTree(port), rows.get(1));
            assertEquals(json.valueToTree(custom), rows.get(2));
            assertTrue(rows.get(3).required("redacted").asBoolean());

            constants.when(() -> Constants.getString("smtpPassword")).thenReturn("");
            detail = configurationCall("get_autocomplete_detail", Map.of("name", "smtpPassword"));
            assertFalse(detail.required("configured").asBoolean());
        }
        var direct = perform(get("/admin/rest/settings/configuration/autocomplete/detail").param("name", "smtpPassword"), 200);
        assertEquals(json.readTree(json.writeValueAsBytes(password)), json.readTree(direct.getContentAsByteArray()));
    }

    @Test
    void existenceToolsReturnJsonBooleans() throws Exception {
        useWebsiteBuilder();
        for (String name : List.of("webpages_exists", "groups_exists")) {
            mvc.perform(toolRequest(name, "{\"id\":-1}")).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)).andExpect(content().string("false"));
        }
    }

    /** A missing folder or parent of a new folder must produce a translated error on both read routes. */
    @ParameterizedTest
    @CsvSource({"true, 999", "false, 999", "true, -1", "false, -1"})
    void missingFolderReportsRequestedId(boolean tool, int id) throws Exception {
        useWebsiteBuilder();
        assertNotNull(registry.lookup("groups_get_one"));
        var args = id == -1 ? Map.of("id", id, "groupId", 999) : Map.of("id", id);
        var request = tool ? toolRequest("groups_get_one", args) : get("/admin/rest/groups/{id}", id);
        if (!tool && id == -1) request.param("groupId", "999");
        try (var access = mockStatic(GroupsDB.class); var translations = mockStatic(Prop.class)) {
            var groups = mock(GroupsDB.class, CALLS_REAL_METHODS);
            doReturn(null).when(groups).getGroup(999);
            access.when(GroupsDB::getInstance).thenReturn(groups);
            access.when(() -> GroupsDB.isGroupEditable(any(Identity.class), eq(999))).thenCallRealMethod();
            var prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
            when(prop.getTextWithParams("java.GroupsTreeRestController.move.group_not_found", "999"))
                    .thenReturn("Folder 999 not found");

            var response = perform(request, 200);
            assertEquals("exception: Folder 999 not found", json.readTree(response.getContentAsByteArray()).required("error").asString());
            verify(groups).getGroup(999);
            verify(groups, never()).getNewGroupDetails("", 999);
        }
    }

    /** Folder defaults must not reveal whether a parent outside the user's editable tree exists. */
    @ParameterizedTest
    @CsvSource({"false, 30", "false, 999", "true, 30", "true, 999"})
    void folderDefaultsRejectInaccessibleParents(boolean multiWeb, int parentId) throws Exception {
        useWebsiteBuilder();
        assertNotNull(registry.lookup("groups_get_one"));
        ((Identity) session.getAttribute(Constants.USER_KEY)).setEditableGroups("25");
        try (var init = mockStatic(InitServlet.class); var access = mockStatic(GroupsDB.class); var translations = mockStatic(Prop.class)) {
            init.when(InitServlet::isTypeCloud).thenReturn(multiWeb);
            var groups = mock(GroupsDB.class, CALLS_REAL_METHODS);
            var outside = new GroupDetails();
            outside.setGroupId(30);
            doReturn(outside).when(groups).getGroup(30);
            doReturn(null).when(groups).getGroup(999);
            access.when(GroupsDB::getInstance).thenReturn(groups);
            access.when(() -> GroupsDB.isGroupEditable(any(Identity.class), eq(parentId))).thenCallRealMethod();
            var prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
            when(prop.getText("admin.editor_dir.dontHavePermsForThisDir")).thenReturn("Folder access denied");

            for (var request : List.of(toolRequest("groups_get_one", Map.of("id", -1, "groupId", parentId)),
                    get("/admin/rest/groups/-1").param("groupId", String.valueOf(parentId)))) {
                var response = perform(request, 200);
                assertEquals("exception: Folder access denied", json.readTree(response.getContentAsByteArray()).required("error").asString());
            }
            verify(groups, never()).getNewGroupDetails("", parentId);
        }
    }

    @Test
    void inheritedEndpointsForwardDeclaredQueriesAndValidateNestedFields() {
        var get = registry.lookup("webpages_get_one").inputs();
        assertEquals(Map.of("groupId", List.of("25")), get.bind(Map.of("id", -1, "groupId", 25)).query());
        assertTrue(get.bind(Map.of("id", 8)).query().isEmpty());
        var list = registry.lookup("webpages_get_all").inputs().bind(Map.of("recursive", true, "tempId", 4)).query();
        assertEquals(List.of("true"), list.get("recursive"));
        assertEquals(List.of("4"), list.get("tempId"));
        assertThrows(IllegalArgumentException.class, () -> registry.lookup("groups_get_all").inputs().bind(Map.of("recursive", true)));
        var action = registry.lookup("webpages_action").inputs();
        assertEquals(List.of("30"), action.bind(Map.of("action", "addPerexGroup", "ids[]", List.of(1), "customData", 30)).query().get("customData"));
        assertFalse(action.bind(Map.of("action", "recoverDoc", "ids[]", List.of(1))).query().containsKey("customData"));
        var editTool = registry.lookup("webpages_edit").definition();
        var edit = editTool.inputSchema();
        assertTrue(json.valueToTree(editTool.outputSchema()).path("properties").has("publicationStatus"));
        assertFalse(json.valueToTree(edit).at("/properties/body/properties").has("publicationStatus"));
        assertFeedback(edit, Map.of("id", 1, "body", Map.of("title", "A", "navbar", "A", "data", "<p>A</p>", "available", true,
                "editorFields", Map.of("requestPublish", false, "groupDetails", Map.of("groupName", "Test", "navbarName", "Test")))),
                "arguments.body.editorFields.groupDetails.groupId is required.");
        assertFeedback(edit, Map.of("id", 1, "body", Map.of("title", "A", "navbar", "A", "available", true,
                "editorFields", Map.of("requestPublish", false, "groupDetails", Map.of("groupId", 25, "groupName", "Test", "navbarName", "Test")))),
                "arguments.body.data is required.");
    }

    /** Folder writes require explicit selector IDs, including zero for the root and an unset page. */
    @ParameterizedTest
    @ValueSource(strings = {"groups_add", "groups_edit"})
    void folderToolsRequireSelectorIds(String tool) throws Exception {
        useWebsiteBuilder();
        var entry = registry.lookup(tool);
        var schema = entry.definition().inputSchema();
        var body = new HashMap<String, Object>(Map.of("groupName", "News", "navbarName", "News"));
        Map<String, Object> args = "groups_add".equals(tool) ? Map.of("body", body) : Map.of("id", 10, "body", body);
        assertFeedback(schema, args, "arguments.body.editorFields is required.");
        var rejected = perform(toolRequest(tool, args), 400);
        assertEquals("invalid-arguments", rejected.getHeader(AiToolCallFilter.TOOL_RESPONSE_HEADER));

        var parent = new HashMap<String, Object>(Map.of("groupName", "Root", "navbarName", "Root"));
        var page = new HashMap<String, Object>(Map.of("title", "Unset", "navbar", "Unset", "docId", 0));
        var fields = new HashMap<String, Object>(Map.of("parentGroupDetails", parent, "defaultDocDetails", page, "useDefaultLogonPage", true));
        body.put("editorFields", fields);
        assertFeedback(schema, args, "arguments.body.editorFields.parentGroupDetails.groupId is required.");
        parent.put("groupId", 0);
        page.remove("docId");
        assertFeedback(schema, args, "arguments.body.editorFields.defaultDocDetails.docId is required.");
        page.put("docId", 0);
        assertEquals(entry, registry.validateCall(entry, args));

        fields.put("useDefaultLogonPage", false);
        var stored = new GroupDetails();
        stored.setGroupId(10);
        stored.setLogonPageDocId(35);
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var groups = stubFolderSave(access, documents, stored);
            var missingLogon = perform(toolRequest(tool, args), 400);
            assertTrue(missingLogon.getContentAsString().contains("editorFields.logonPage"));

            fields.put("logonPage", Map.of("title", "Login", "navbar", "Login"));
            var missingId = perform(toolRequest(tool, args), 400);
            assertTrue(missingId.getContentAsString().contains("editorFields.logonPage.docId"));
            verify(groups, never()).setGroup(any(), anyBoolean());
            assertEquals(35, stored.getLogonPageDocId());
        }
    }

    /** A requested schedule must never fall back to an immediate tool write. */
    @ParameterizedTest
    @CsvSource({"groups_edit, missing", "groups_edit, past", "groups_edit, seconds", "groups_add, future"})
    void folderToolsRejectInvalidPlans(String tool, String date) throws Exception {
        useWebsiteBuilder();
        var row = plannedFolderRow(date);
        boolean edit = "groups_edit".equals(tool);
        var args = edit ? Map.of("id", 10, "body", row) : Map.of("body", row);
        var stored = new GroupDetails();
        stored.setGroupId(10);
        stored.setGroupName("Original");
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var publisher = mockStatic(GroupPublisher.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var groups = stubFolderSave(access, documents, stored);
            var rejected = perform(toolRequest(tool, args), 400);
            assertTrue(rejected.getContentAsString().contains(edit ? "editorFields.publishDate" : "editorFields.publishPlan"));
            assertEquals("Original", stored.getGroupName());
            verify(groups, never()).setGroup(any(), anyBoolean());
            verify(groups, never()).setGroup(any(), anyBoolean(), anyBoolean());
            publisher.verifyNoInteractions();
        }
    }

    /** Even a valid first row must wait for the remaining schedules, including duplicate sources. */
    @ParameterizedTest
    @CsvSource({"edit, 20, missing", "edit, 20, past", "edit, 20, seconds", "create, -2, future", "create, 20, future"})
    void folderEditorRejectsInvalidPlansBeforeWriting(String action, String key, String date) throws Exception {
        String field = "edit".equals(action) ? "publishDate" : "publishPlan";
        try (var publisher = mockStatic(GroupPublisher.class)) {
            assertFolderBatchRejected(action, key, plannedFolderRow(date), "data." + key + ".editorFields." + field);
            publisher.verifyNoInteractions();
        }
    }

    private static Map<String, Object> plannedFolderRow(String date) {
        var fields = folderEditorFields();
        fields.put("publishPlan", true);
        long future = System.currentTimeMillis() + 60000;
        switch (date) {
            case "past" -> fields.put("publishDate", System.currentTimeMillis() - 60000);
            case "seconds" -> fields.put("publishDate", future / 1000);
            case "future" -> fields.put("publishDate", future);
            case "iso" -> fields.put("publishDate", java.time.Instant.ofEpochMilli(future).toString());
            case "missing" -> { }
            default -> throw new IllegalArgumentException(date);
        }
        return Map.of("groupName", "Changed", "navbarName", "Changed", "editorFields", fields);
    }

    /** Both numeric milliseconds and ISO dates reach the scheduler without changing the live folder. */
    @ParameterizedTest
    @CsvSource({"groups_edit, future", "groups_handle_editor, iso"})
    void folderToolsScheduleFutureEdits(String tool, String date) throws Exception {
        useWebsiteBuilder();
        var row = plannedFolderRow(date);
        var args = "groups_edit".equals(tool) ? Map.of("id", 10, "body", row)
                : Map.of("body", Map.of("action", "edit", "data", Map.of("10", row)));
        var stored = new GroupDetails();
        stored.setGroupId(10);
        stored.setGroupName("Original");
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var publisher = mockStatic(GroupPublisher.class); var events = mockStatic(WebjetEventPublisher.class);
                var customFields = mockStatic(CustomFieldsService.class)) {
            var groups = stubFolderSave(access, documents, stored);
            publisher.when(() -> GroupPublisher.addRecord(any(), any(), anyInt())).thenReturn(true);
            perform(toolRequest(tool, args), 200);
            publisher.verify(() -> GroupPublisher.addRecord(any(), any(), anyInt()));
            verify(groups, never()).setGroup(any(), anyBoolean());
            assertEquals("Original", stored.getGroupName());
        }
    }

    /** A new folder or duplicate keeps its logon page after the editor resets the original row ID. */
    @ParameterizedTest
    @CsvSource({"-1, 0", "10, 35"})
    void folderEditorAcceptsExplicitLogonPageIdsOnCreate(String key, int docId) throws Exception {
        useWebsiteBuilder();
        var fields = folderEditorFields();
        fields.put("useDefaultLogonPage", false);
        fields.put("logonPage", Map.of("docId", docId, "title", "Login", "navbar", "Login"));
        var row = Map.of("groupName", "News", "navbarName", "News", "editorFields", fields);
        var batch = Map.of("action", "create", "data", Map.of(key, row));
        var source = new GroupDetails();
        source.setGroupId(10);
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var groups = stubFolderSave(access, documents, source);
            when(groups.setGroup(any(GroupDetails.class), eq(true), anyBoolean())).thenAnswer(call -> {
                GroupDetails saved = call.getArgument(0);
                assertTrue(saved.getGroupId() <= 0);
                assertEquals(docId, saved.getLogonPageDocId());
                saved.setGroupId(123);
                return true;
            });

            perform(toolRequest("groups_handle_editor", Map.of("body", batch)), 200);
            verify(groups).setGroup(any(GroupDetails.class), eq(true), anyBoolean());
        }
    }

    /** A rename keeps omitted folder settings, while explicit false, zero and empty values still take effect. */
    @ParameterizedTest
    @ValueSource(strings = {"groups_edit", "groups_handle_editor"})
    void folderToolPreservesOmittedSettings(String tool) throws Exception {
        useWebsiteBuilder();
        var fields = folderEditorFields();
        fields.put("useDefaultLogonPage", false);
        fields.put("logonPage", Map.of("docId", 35, "title", "Login", "navbar", "Login"));
        var row = new HashMap<String, Object>(Map.of("groupName", "Renamed", "navbarName", "Renamed", "editorFields", fields));
        var stored = new GroupDetails();
        stored.setGroupId(10);
        stored.setParentGroupId(5);
        stored.setDefaultDocId(42);
        stored.setPasswordProtected("11");
        stored.setInternal(true);
        stored.setTempId(7);
        stored.setForceTheUseOfGroupTemplate(true);
        stored.setNewPageDocIdTemplate(34);
        stored.setDomainName("example.org");
        stored.setUrlDirName("keep-url");
        stored.setSortPriority(80);
        stored.setLng("sk");
        stored.setHtmlHead("<meta name=\"test\">");
        stored.setFieldA("Keep");
        stored.setFieldD("Last field");
        stored.setMenuType(2);
        stored.setLoggedMenuType(3);
        stored.setShowInNavbar(0);
        stored.setShowInSitemap(2);
        stored.setLoggedShowInNavbar(1);
        stored.setLoggedShowInSitemap(0);
        stored.setLinkGroupId(27);
        stored.setHiddenInAdmin(true);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
                var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class); var users = mockStatic(UserGroupsDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            // This MockMvc setup has no WebJET request context for domain switching.
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(false);
            var userGroups = mock(UserGroupsDB.class);
            users.when(UserGroupsDB::getInstance).thenReturn(userGroups);
            when(userGroups.getUserGroup(11)).thenReturn(new UserGroupDetails());
            var groups = stubFolderSave(access, documents, stored);
            var args = "groups_edit".equals(tool) ? Map.of("id", 10, "body", row)
                    : Map.of("body", Map.of("action", "edit", "data", Map.of("10", row)));

            // The path or editor row key identifies the folder even if the body omits groupId.
            perform(toolRequest(tool, args), 200);
            verify(groups).setGroup(stored, true);
            assertEquals(10, stored.getGroupId());
            assertEquals(0, stored.getParentGroupId());
            assertEquals(0, stored.getDefaultDocId());
            assertEquals(35, stored.getLogonPageDocId());
            assertEquals("Renamed", stored.getGroupName());
            assertEquals("11", stored.getPasswordProtected());
            assertTrue(stored.isInternal());
            assertEquals(7, stored.getTempId());
            assertTrue(stored.isForceTheUseOfGroupTemplate());
            assertEquals(34, stored.getNewPageDocIdTemplate());
            assertEquals("example.org", stored.getDomainName());
            assertEquals("keep-url", stored.getUrlDirName());
            assertEquals(80, stored.getSortPriority());
            assertEquals("sk", stored.getLng());
            assertEquals("<meta name=\"test\">", stored.getHtmlHead());
            assertEquals("Keep", stored.getFieldA());
            assertEquals("Last field", stored.getFieldD());
            assertEquals(2, stored.getMenuType());
            assertEquals(3, stored.getLoggedMenuType());
            assertEquals(0, stored.getShowInNavbar());
            assertEquals(2, stored.getShowInSitemap());
            assertEquals(1, stored.getLoggedShowInNavbar());
            assertEquals(0, stored.getLoggedShowInSitemap());
            assertEquals(27, stored.getLinkGroupId());
            assertTrue(stored.isHiddenInAdmin());

            fields.put("permisions", List.of());
            fields.put("logonPage", Map.of("docId", 0, "title", "Unset", "navbar", "Unset"));
            row.put("groupId", 10);
            row.put("internal", false);
            row.put("tempId", 0);
            row.putAll(Map.of("forceTheUseOfGroupTemplate", false, "newPageDocIdTemplate", 0,
                    "urlDirName", "changed-url", "sortPriority", 0, "lng", "", "fieldA", "",
                    "showInSitemap", 0, "loggedMenuType", -1, "linkGroupId", 0, "hiddenInAdmin", false));
            perform(toolRequest(tool, args), 200);
            verify(groups, times(2)).setGroup(stored, true);
            assertEquals(0, stored.getLogonPageDocId());
            assertNull(stored.getPasswordProtected());
            assertFalse(stored.isInternal());
            assertEquals(0, stored.getTempId());
            assertFalse(stored.isForceTheUseOfGroupTemplate());
            assertEquals(0, stored.getNewPageDocIdTemplate());
            assertEquals("changed-url", stored.getUrlDirName());
            assertEquals(0, stored.getSortPriority());
            assertEquals("", stored.getLng());
            assertEquals("", stored.getFieldA());
            assertEquals("Last field", stored.getFieldD());
            assertEquals(0, stored.getShowInSitemap());
            assertEquals(-1, stored.getLoggedMenuType());
            assertEquals(0, stored.getLinkGroupId());
            assertFalse(stored.isHiddenInAdmin());
        }
    }

    /** Each batch row keeps its own defaults, even when the original URL was derived from the folder name. */
    @Test
    void folderToolPreservesSettingsPerBatchRow() throws Exception {
        useWebsiteBuilder();
        var first = new GroupDetails();
        first.setGroupId(10);
        first.setLng("sk");
        first.setSortPriority(80);
        first.setUrlDirName("custom");
        first.setEditorFields(new GroupEditorField());
        first.getEditorFields().setForceLngToSubFolders(true);
        var second = new GroupDetails();
        second.setGroupId(20);
        second.setGroupName("About");
        second.setLng("cs");
        second.setSortPriority(90);
        var rows = Map.of(
                "10", Map.of("groupName", "Deutsch", "navbarName", "Deutsch", "urlDirName", "", "sortPriority", 0,
                        "editorFields", folderEditorFields()),
                "20", Map.of("groupName", "English", "navbarName", "English", "lng", "en", "editorFields", folderEditorFields()));
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var groups = stubFolderSave(access, documents, first);
            when(groups.getGroup(20)).thenReturn(second);
            when(groups.setGroup(second, true)).thenReturn(true);

            perform(toolRequest("groups_handle_editor", Map.of("body", Map.of("action", "edit", "data", rows))), 200);

            verify(groups).setGroup(first, true);
            verify(groups).setGroup(second, true);
            verify(groups, never()).setLngToSubGroups(anyInt(), anyString());
            assertEquals(0, first.getSortPriority());
            assertEquals("de", first.getUrlDirName());
            assertEquals("sk", first.getLng());
            assertEquals("en", second.getLng());
            assertEquals(90, second.getSortPriority());
            assertEquals("about", second.getUrlDirName());
        }
    }

    private GroupsDB stubFolderSave(MockedStatic<GroupsDB> access, MockedStatic<DocDB> documents, GroupDetails stored) {
        var admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.getUserId()).thenReturn(1);
        session.setAttribute(Constants.USER_KEY, admin);
        var groups = mock(GroupsDB.class);
        access.when(GroupsDB::getInstance).thenReturn(groups);
        access.when(() -> GroupsDB.isGroupEditable(any(Identity.class), anyInt())).thenReturn(true);
        access.when(() -> GroupsDB.sanitizeGroupName(anyString(), anyBoolean())).thenCallRealMethod();
        var docs = mock(DocDB.class);
        DocDBForTest.stubInstances(documents, docs);
        when(docs.getDocLink(anyInt(), any(), any())).thenReturn("/");
        when(groups.getGroup(stored.getGroupId())).thenReturn(stored);
        when(groups.setGroup(stored, true)).thenReturn(true);
        return groups;
    }

    /** The row or its target can become invalid after an earlier row has already been saved. */
    @ParameterizedTest
    @CsvSource({"removed, groupId 20", "missing, editorFields.defaultDocDetails", "expired, editorFields.publishDate"})
    void folderEditorDoesNotMarkAPartiallySavedBatchAsInvalidArguments(String reason, String expectedError) throws Exception {
        useWebsiteBuilder();
        var stored = new GroupDetails();
        stored.setGroupId(10);
        var second = new GroupDetails();
        second.setGroupId(20);
        var rows = new LinkedHashMap<String, Object>();
        rows.put("10", Map.of("groupName", "News", "navbarName", "News", "editorFields", folderEditorFields()));
        rows.put("20", "expired".equals(reason) ? plannedFolderRow("future")
                : Map.of("groupName", "Sports", "navbarName", "Sports", "editorFields", folderEditorFields()));
        var batch = Map.of("action", "edit", "data", rows);
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class);
                var publisher = mockStatic(GroupPublisher.class)) {
            var groups = stubFolderSave(access, documents, stored);
            when(groups.getGroup(20)).thenReturn(second);
            events.when(() -> WebjetEventPublisher.publishEvent(any(DatatableEvent.class))).thenAnswer(call -> {
                DatatableEvent<?> event = call.getArgument(0);
                if (event.getEventType() == DatatableEventType.BEFORE_SAVE && event.getSource() instanceof GroupDetails folder
                        && folder.getGroupId() == 20) {
                    switch (reason) {
                        case "removed" -> when(groups.getGroup(20)).thenReturn(null);
                        case "missing" -> folder.getEditorFields().setDefaultDocDetails(null);
                        case "expired" -> folder.getEditorFields().setPublishDate(new java.util.Date(0));
                    }
                }
                return null;
            });

            var response = perform(toolRequest("groups_handle_editor", Map.of("body", batch)), 400);
            verify(groups).setGroup(stored, true);
            verify(groups).setGroup(any(), anyBoolean());
            publisher.verifyNoInteractions();
            assertTrue(response.getContentAsString().contains(expectedError));
            assertEquals(List.of("json"), response.getHeaders(AiToolCallFilter.TOOL_RESPONSE_HEADER));
        }
    }

    /** The tool reports the same error for stale and inaccessible folder IDs. */
    @ParameterizedTest
    @CsvSource({"groups_edit, 999", "groups_delete, 999", "groups_edit, 10", "groups_delete, 10"})
    void folderToolsRejectUnavailableTargetsBeforeWriting(String tool, int id) throws Exception {
        useWebsiteBuilder();
        var row = Map.of("groupName", "News", "navbarName", "News", "editorFields", folderEditorFields());
        var stored = new GroupDetails();
        stored.setGroupId(10);
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var groups = stubFolderSave(access, documents, stored);
            access.when(() -> GroupsDB.isGroupEditable(any(Identity.class), eq(10))).thenReturn(false);
            var rejected = perform(toolRequest(tool, Map.of("id", id, "body", row)), 400);
            assertEquals("Folder with groupId " + id + " does not exist or is not editable.",
                    json.readTree(rejected.getContentAsByteArray()).required("error").asString());
            events.verifyNoInteractions();
            verify(groups, never()).setGroup(any(), anyBoolean());
            access.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
        }
    }

    /** Neither an inconsistent body nor an invalid target can redirect a folder write. */
    @ParameterizedTest
    @CsvSource({
        "groups_edit, 10, 20",
        "groups_delete, 10, 20",
        "groups_add, , 20",
        "groups_edit, 0, 0",
        "groups_delete, -1, 0",
        "groups_edit, 2147483648, 0"
    })
    void folderToolsRejectInvalidTargetIds(String tool, Long id, int groupId) throws Exception {
        useWebsiteBuilder();
        var row = Map.of("groupId", groupId, "groupName", "News", "navbarName", "News", "editorFields", folderEditorFields());
        var args = id == null ? Map.of("body", row) : Map.of("id", id, "body", row);
        try (var access = mockStatic(GroupsDB.class); var events = mockStatic(WebjetEventPublisher.class)) {
            access.when(() -> GroupsDB.sanitizeGroupName(anyString(), anyBoolean())).thenCallRealMethod();
            var rejected = perform(toolRequest(tool, args), 400);
            assertTrue(rejected.getContentAsString().contains("groupId"));
            events.verifyNoInteractions();
            access.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
        }
    }

    private static Map<String, Object> folderEditorFields() {
        var fields = new HashMap<String, Object>();
        fields.put("parentGroupDetails", Map.of("groupId", 0, "groupName", "Root", "navbarName", "Root"));
        fields.put("defaultDocDetails", Map.of("docId", 0, "title", "Unset", "navbar", "Unset"));
        fields.put("useDefaultLogonPage", true);
        return fields;
    }

    /** A missing edit target, deletion target or duplication source invalidates the entire batch. */
    @ParameterizedTest
    @ValueSource(strings = {"edit", "remove", "create"})
    void folderEditorRejectsMissingTargetsBeforeWriting(String action) throws Exception {
        var row = Map.of("groupName", "Sports", "navbarName", "Sports", "editorFields", folderEditorFields());
        assertFolderBatchRejected(action, "999", row, "groupId 999");
    }

    /** Validate every target before the first row is saved, duplicated or deleted. */
    @ParameterizedTest
    @CsvSource({"edit, 20", "remove, 20", "create, -2", "create, 20"})
    void folderEditorRejectsConflictingIdsBeforeWriting(String action, String secondKey) throws Exception {
        var row = Map.of("groupId", 30, "groupName", "Sports", "navbarName", "Sports", "editorFields", folderEditorFields());
        assertFolderBatchRejected(action, secondKey, row, "groupId");
    }

    /** A selector with a label but no ID must not move a folder to the root or clear a page selection. */
    @ParameterizedTest
    @CsvSource({
        "edit, 20, parentGroupDetails.groupId",
        "edit, 20, defaultDocDetails.docId",
        "edit, 20, logonPage.docId",
        "create, -2, parentGroupDetails.groupId",
        "create, -2, defaultDocDetails.docId",
        "create, -2, logonPage.docId",
        "create, 20, parentGroupDetails.groupId",
        "create, 20, defaultDocDetails.docId",
        "create, 20, logonPage.docId"
    })
    void folderEditorRejectsMissingSelectorIdsBeforeWriting(String action, String secondKey, String missing) throws Exception {
        var fields = folderEditorFields();
        if ("parentGroupDetails.groupId".equals(missing)) {
            fields.put("parentGroupDetails", Map.of("groupName", "Root", "navbarName", "Root"));
        } else if ("logonPage.docId".equals(missing)) {
            fields.remove("useDefaultLogonPage");
            fields.put("logonPage", Map.of("title", "Login", "navbar", "Login"));
        } else {
            fields.put("defaultDocDetails", Map.of("title", "Unset", "navbar", "Unset"));
        }
        var row = Map.of("groupName", "Sports", "navbarName", "Sports", "editorFields", fields);
        assertFolderBatchRejected(action, secondKey, row, "data." + secondKey + ".editorFields." + missing);
    }

    private void assertFolderBatchRejected(String action, String secondKey, Map<String, ?> secondRow, String field) throws Exception {
        useWebsiteBuilder();
        // Resolve English tool descriptions before stubbing the editor's translation lookups.
        String tool = "groups_handle_editor";
        assertNotNull(registry.lookup(tool));
        var rows = new LinkedHashMap<String, Object>();
        rows.put("create".equals(action) ? "-1" : "10", Map.of("groupName", "News", "navbarName", "News", "editorFields", folderEditorFields()));
        rows.put(secondKey, secondRow);
        var batch = Map.of("action", action, "data", rows);
        try (var access = mockStatic(GroupsDB.class); var customFields = mockStatic(CustomFieldsService.class);
                var events = mockStatic(WebjetEventPublisher.class); var translations = mockStatic(Prop.class)) {
            var groups = mock(GroupsDB.class);
            access.when(GroupsDB::getInstance).thenReturn(groups);
            access.when(() -> GroupsDB.isGroupEditable(any(Identity.class), anyInt())).thenReturn(true);
            access.when(() -> GroupsDB.sanitizeGroupName(anyString(), anyBoolean())).thenCallRealMethod();
            var trash = new GroupDetails();
            trash.setGroupId(99);
            when(groups.getTrashGroup()).thenReturn(trash);
            for (int id : List.of(2, 10, 20)) {
                var folder = new GroupDetails();
                folder.setGroupId(id);
                when(groups.getGroup(id)).thenReturn(folder);
            }
            var rejected = perform(toolRequest(tool, Map.of("body", batch)), 400);
            assertEquals(List.of("invalid-arguments"), rejected.getHeaders(AiToolCallFilter.TOOL_RESPONSE_HEADER));
            assertTrue(rejected.getContentAsString().contains(field), rejected.getContentAsString());
            verify(groups, never()).setGroup(any(), anyBoolean());
            verify(groups, never()).setGroup(any(), anyBoolean(), anyBoolean());
            events.verifyNoInteractions();
            access.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
        }
    }

    /** A later incomplete row must fail validation before the editor starts saving the batch. */
    @ParameterizedTest
    @CsvSource({"create, editorFields", "edit, parentGroupDetails", "create, defaultDocDetails", "edit, logonPage"})
    void folderEditorRejectsIncompleteToolRowsBeforeSaving(String action, String missing) throws Exception {
        assertIncompleteFolderRowRejected(action, missing);
    }

    /** A previous BaseWebjetTest can leave a servlet context available when the registry first loads translations. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void folderEditorRejectsIncompleteRowsWithOrWithoutServletContext(boolean initialized) throws Exception {
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(Constants::getServletContext).thenReturn(initialized ? context.getServletContext() : null);
            assertIncompleteFolderRowRejected("edit", "parentGroupDetails");
        }
    }

    private void assertIncompleteFolderRowRejected(String action, String missing) throws Exception {
        var incomplete = new HashMap<String, Object>(Map.of("groupName", "Sports", "navbarName", "Sports"));
        if (!"editorFields".equals(missing)) {
            var fields = folderEditorFields();
            fields.remove(missing);
            if ("logonPage".equals(missing)) fields.put("useDefaultLogonPage", false);
            incomplete.put("editorFields", fields);
        }
        assertFolderBatchRejected(action, "2", incomplete, missing);
    }

    /** A default page of results must fit the browser limit even with large annotations and editor options. */
    @ParameterizedTest
    @CsvSource({"webpages_get_all, /all", "webpages_find_by_columns, /search/findByColumns"})
    void webpageToolsReturnCompactListsOnlyForAssistantCalls(String tool, String path) throws Exception {
        useWebsiteBuilder();
        WebpagesRestController controller = AopTestUtils.getUltimateTargetObject(context.getBean(WebpagesRestController.class));
        var pageable = PageRequest.of(1, 20);
        var pages = new ArrayList<DocDetails>();
        String annotation = "ž".repeat(1024);
        for (int id = 21; id <= 40; id++) {
            var page = new DocDetails();
            page.setDocId(id);
            page.setGroupId(25);
            page.setTitle("News " + id);
            page.setVirtualPath("/news/" + id + ".html");
            page.setDocLink(page.getVirtualPath());
            page.setFullPath("/News/" + page.getTitle());
            page.setAvailable(id % 2 == 0);
            page.setHtmlData(annotation);
            page.setEditorFields(new DocEditorFields());
            pages.add(page);
        }
        var result = new DatatablePageImpl<>(pages, pageable, 47);
        for (int id = 1; id <= 60; id++) {
            result.addDefaultOption("tempId", "Template " + id, String.valueOf(id));
        }
        doReturn(result).when(controller).getAllItems(pageable);
        doReturn(result).when(controller).findByColumns(any(), eq(pageable), any(DocDetails.class));

        var response = perform(toolRequest(tool, Map.of("groupId", 25, "page", 1)), 200);
        byte[] bytes = response.getContentAsByteArray();
        assertTrue(bytes.length <= 32 * 1024, () -> tool + " returned " + bytes.length + " bytes");
        var list = json.readTree(bytes);
        assertFalse(list.has("options"));
        assertEquals(1, list.required("number").asInt());
        assertEquals(20, list.required("size").asInt());
        assertEquals(47, list.required("totalElements").asInt());
        assertEquals(3, list.required("totalPages").asInt());
        assertEquals(20, list.required("content").size());
        for (int i = 0; i < pages.size(); i++) {
            var page = pages.get(i);
            assertEquals(json.valueToTree(Map.of("id", page.getDocId(), "groupId", 25, "title", page.getTitle(),
                    "virtualPath", page.getVirtualPath(), "available", page.isAvailable())), list.get("content").get(i));
        }

        var admin = perform(get("/admin/rest/web-pages" + path).param("groupId", "25").param("page", "1").param("size", "20"), 200);
        var full = json.readTree(admin.getContentAsByteArray());
        assertEquals(60, full.at("/options/tempId").size());
        assertEquals(annotation, full.at("/content/0/htmlData").asString());
        assertTrue(full.at("/content/0/editorFields").isObject());
    }

    /** Folder lists have no paging fallback. Keep the parent and all children within the browser limit. */
    @Test
    void folderToolReturnsCompactListAndPreservesAdminAndDetailResponses() throws Exception {
        useWebsiteBuilder();
        GroupsRestController controller = AopTestUtils.getUltimateTargetObject(context.getBean(GroupsRestController.class));
        var parent = listedFolder(25, 0);
        parent.setEditorFields(new GroupEditorField());
        var folders = new ArrayList<GroupDetails>();
        folders.add(parent);
        for (int id = 26; id <= 1024; id++) folders.add(listedFolder(id, 25));
        var result = new DatatablePageImpl<>(folders);
        result.addDefaultOption("tempId", "News", "7");
        doReturn(result).when(controller).getAllItems(any());
        doReturn(parent).when(controller).getOneItem(25L);

        byte[] bytes;
        try (var documents = mockStatic(DocDB.class)) {
            DocDBForTest.stubInstances(documents, mock(DocDB.class));
            bytes = perform(toolRequest("groups_get_all", Map.of("groupId", 25)), 200).getContentAsByteArray();
            var direct = perform(get("/admin/rest/groups/all").param("groupId", "25"), 200);
            var full = json.readTree(direct.getContentAsByteArray());
            assertEquals(1, full.at("/options/tempId").size());
            assertTrue(full.at("/content/0/editorFields").isObject());
            var detail = perform(toolRequest("groups_get_one", Map.of("id", 25)), 200);
            assertTrue(json.readTree(detail.getContentAsByteArray()).required("editorFields").isObject());
        }
        assertTrue(bytes.length <= 512 * 1024, () -> "groups_get_all returned " + bytes.length + " bytes");
        var list = json.readTree(bytes);
        assertFalse(list.has("options"));
        assertEquals(1000, list.required("totalElements").asInt());
        assertEquals(1, list.required("totalPages").asInt());
        var rows = list.required("content");
        assertEquals(1000, rows.size());
        assertEquals(25, rows.get(0).required("groupId").asInt());
        assertEquals(0, rows.get(0).required("parentGroupId").asInt());
        assertFalse(rows.get(0).has("editorFields"));
        assertEquals(json.valueToTree(Map.of("groupId", 26, "parentGroupId", 25, "groupName", "Folder 26",
                "fullPath", "/Folder 25/Folder 26", "defaultDocId", 726, "tempId", 7)), rows.get(1));
        assertEquals(1024, rows.get(999).required("groupId").asInt());
    }

    /** The projection must reflect the controller's permission, parent and template filters. */
    @Test
    void folderToolSummarizesOnlyMatchingEditableChildren() throws Exception {
        useWebsiteBuilder();
        var otherTemplate = listedFolder(29, 25);
        otherTemplate.setTempId(8);
        var candidates = new DatatablePageImpl<>(List.of(listedFolder(26, 25), listedFolder(27, 25),
                listedFolder(28, 26), otherTemplate));
        try (var source = mockStatic(GroupsRestController.class); var access = mockStatic(GroupsDB.class);
                var documents = mockStatic(DocDB.class)) {
            DocDBForTest.stubInstances(documents, mock(DocDB.class));
            source.when(() -> GroupsRestController.getAllItemsByUserGroupId(eq(25), any(), eq(9))).thenReturn(candidates);
            access.when(() -> GroupsDB.isGroupEditable(any(Identity.class), anyInt())).thenReturn(true);
            access.when(() -> GroupsDB.isGroupEditable(any(Identity.class), eq(27))).thenReturn(false);
            var response = perform(toolRequest("groups_get_all", Map.of("groupId", 25, "userGroupId", 9, "tempId", 7)), 200);
            var list = json.readTree(response.getContentAsByteArray());
            assertEquals(1, list.required("totalElements").asInt());
            assertEquals(1, list.required("content").size());
            assertEquals(26, list.at("/content/0/groupId").asInt());
            assertFalse(list.at("/content/0").has("editorFields"));
        }
    }

    private static GroupDetails listedFolder(int id, int parentId) {
        var folder = new GroupDetails();
        folder.setGroupId(id);
        folder.setParentGroupId(parentId);
        folder.setGroupName("Folder " + id);
        folder.setFullPath((parentId == 0 ? "" : "/Folder " + parentId) + "/" + folder.getGroupName());
        folder.setUrlDirName("folder-" + id);
        folder.setDefaultDocIdNoNavbar(700 + id);
        folder.setTempId(7);
        return folder;
    }

    /** The tool catalog must describe the same rows the assistant receives. */
    @ParameterizedTest
    @ValueSource(strings = {"webpages_get_all", "webpages_find_by_columns", "groups_get_all"})
    void pageAndFolderListSchemasDescribeOnlySummaryFields(String tool) {
        var schema = json.valueToTree(registry.lookup(tool).definition().outputSchema());
        var fields = schema.required("properties");
        assertFalse(fields.has("options"));
        for (String field : List.of("number", "size", "totalElements", "totalPages")) {
            assertEquals("integer", fields.required(field).required("type").asString());
        }
        var ref = fields.requiredAt("/content/items/anyOf/0/$ref").asString();
        var row = schema.at(ref.substring(1)).required("properties");
        var expected = "groups_get_all".equals(tool)
                ? Set.of("groupId", "parentGroupId", "groupName", "fullPath", "defaultDocId", "tempId")
                : Set.of("id", "groupId", "title", "virtualPath", "available");
        assertEquals(expected, row.propertyNames());
    }

    /** Recovery reports every selected ID, even when the last folder fails without a notice. */
    @ParameterizedTest
    @CsvSource({"false, false", "true, false", "false, true", "true, true"})
    void recoveryReportsPartialSuccessForEditorAndTools(boolean folder, boolean tool) throws Exception {
        useWebsiteBuilder();
        var facade = context.getBean(EditorFacade.class);
        WebpagesRestController pages = AopTestUtils.getUltimateTargetObject(context.getBean(WebpagesRestController.class));
        GroupsRestController groups = AopTestUtils.getUltimateTargetObject(context.getBean(GroupsRestController.class));
        for (int id : List.of(10, 20, 30)) {
            if (folder) {
                var group = new GroupDetails();
                group.setGroupId(id);
                doReturn(group).when(groups).getOneItem(id);
                doReturn(true).when(groups).checkItemPerms(group, (long) id);
                when(facade.recoverGroupFromTrash(eq(group), any())).thenReturn(id == 20);
            } else {
                var page = new DocDetails();
                page.setDocId(id);
                doReturn(true).when(pages).exists(id);
                doReturn(page).when(pages).getOneItem(id);
                doReturn(true).when(pages).checkItemPerms(page, (long) id);
                when(facade.recoverWebpageFromTrash(page)).thenReturn(id == 20);
            }
        }
        String action = folder ? "recoverGroup" : "recoverDoc";
        String name = folder ? "groups_action" : "webpages_action";
        String path = folder ? "/admin/rest/groups/action/" : "/admin/rest/web-pages/action/";
        for (var ids : List.of(List.of(10), List.of(20), List.of(10, 20, 30))) {
            if (!folder) {
                var notices = ids.contains(10) ? List.of(new NotifyBean("Recovery", "No history", NotifyBean.NotifyType.WARNING)) : List.<NotifyBean>of();
                when(facade.getNotify()).thenReturn(notices).thenReturn(List.of());
            }
            var request = tool ? toolRequest(name, Map.of("action", action, "ids[]", ids))
                    : post(path + action).param("ids[]", ids.stream().map(Object::toString).toArray(String[]::new));
            var result = json.readTree(perform(request, 200).getContentAsByteArray());
            assertEquals(json.valueToTree(ids.stream().filter(id -> id == 20).toList()), result.get("recoveredIds"));
            assertEquals(json.valueToTree(ids.stream().filter(id -> id != 20).toList()), result.get("failedIds"));
            assertEquals(ids.contains(20), result.required("forceReload").asBoolean());
            assertFalse(result.hasNonNull("error"));
            if (!folder && ids.contains(10)) assertEquals("warning", result.at("/notify/0/type").asString());
        }
    }

    /** A stale selection must not produce an empty success in the regular editor. */
    @Test
    void recoveryReportsMissingPageInEditor() throws Exception {
        WebpagesRestController pages = AopTestUtils.getUltimateTargetObject(context.getBean(WebpagesRestController.class));
        doReturn(null).when(pages).getOneItem(999);
        var response = perform(post("/admin/rest/web-pages/action/recoverDoc").param("ids[]", "999"), 200);
        var result = json.readTree(response.getContentAsByteArray());
        assertTrue(result.required("recoveredIds").isEmpty());
        assertEquals(json.valueToTree(List.of(999)), result.get("failedIds"));
        assertFalse(result.required("forceReload").asBoolean());
        verify(pages, never()).processAction(any(), anyString());
    }

    @Test
    void webpageActionsCheckAllTargetsBeforeProcessingTheFirstPage() throws Exception {
        useWebsiteBuilder();
        WebpagesRestController controller = AopTestUtils.getUltimateTargetObject(context.getBean(WebpagesRestController.class));
        var page = new DocDetails();
        page.setDocId(101);
        doReturn(true).when(controller).exists(101);
        doReturn(false).when(controller).exists(999);
        doReturn(page).when(controller).getOneItem(101);
        doReturn(true).when(controller).checkItemPerms(page, 101L);
        doReturn(true).when(controller).processAction(page, "addPerexGroup");

        var response = perform(toolRequest("webpages_action", Map.of(
                "action", "addPerexGroup", "ids[]", List.of(101, 999), "customData", 30)), 404);
        assertTrue(response.getContentAsString().contains("999"));
        verify(controller, never()).getOneItem(101);

        var success = perform(toolRequest("webpages_action", Map.of(
                "action", "addPerexGroup", "ids[]", List.of(101), "customData", 30)), 200);
        var result = json.readTree(success.getContentAsByteArray());
        assertFalse(result.has("recoveredIds"));
        assertFalse(result.has("failedIds"));
        verify(controller).processAction(page, "addPerexGroup");
    }

    @Test
    void webpageActionsReportPagesThatDisappearAfterValidation() throws Exception {
        useWebsiteBuilder();
        WebpagesRestController controller = AopTestUtils.getUltimateTargetObject(context.getBean(WebpagesRestController.class));
        doReturn(true).when(controller).exists(999);

        var response = perform(toolRequest("webpages_action", Map.of(
                "action", "addPerexGroup", "ids[]", List.of(999), "customData", 30)), 404);
        assertTrue(response.getContentAsString().contains("999"));
        verify(context.getBean(EditorFacade.class)).getDocForEditor(eq(999), eq(-1), anyInt());

        perform(post("/admin/rest/web-pages/action/addPerexGroup").param("ids[]", "999").param("customData", "30"), 200);
        verify(controller, never()).processAction(any(), anyString());
    }

    @Test
    void webpageToolsRequireExplicitPublicationChoicesAndCannotUseTheBatchEditor() throws Exception {
        useWebsiteBuilder();
        var folder = Map.of("groupId", 25, "groupName", "Site", "navbarName", "Site");
        var page = Map.of("title", "A", "navbar", "A", "data", "<p>A</p>", "available", true,
                "editorFields", Map.of("groupDetails", folder));
        var missingPublish = perform(toolRequest("webpages_edit", Map.of("id", 1, "body", page)), 400);
        assertEquals("arguments.body.editorFields.requestPublish is required.", missingPublish.getContentAsString());
        var missingAvailability = perform(toolRequest("webpages_edit", Map.of("id", 1, "body", Map.of(
                "title", "A", "navbar", "A", "data", "<p>A</p>",
                "editorFields", Map.of("groupDetails", folder, "requestPublish", false)))), 400);
        assertEquals("arguments.body.available is required.", missingAvailability.getContentAsString());

        assertNull(registry.lookup("webpages_handle_editor"));
        var batch = Map.of("action", "edit", "data", Map.of("1", page, "2", page));
        perform(toolRequest("webpages_handle_editor", Map.of("body", batch)), 404);
        verifyNoInteractions(context.getBean(EditorFacade.class));

        // The normal admin editor still accepts DataTable requests.
        perform(post("/admin/rest/web-pages/editor").contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"edit\",\"data\":{}}"), 200);
    }

    /** The tool body distinguishes skipped settings from deliberate clears, even after editor conversion. */
    @ParameterizedTest
    @CsvSource({"false, false", "true, false", "false, true", "true, true"})
    void partialPageEditPreservesOnlyOmittedSettings(boolean clear, boolean publish) throws Exception {
        useWebsiteBuilder();
        assertNotNull(registry.lookup("webpages_edit"));
        var editor = context.getBean(EditorFacade.class);
        var folder = new GroupDetails();
        folder.setGroupId(25);
        var published = new DocDetails();
        published.setDocId(123);
        published.setGroupId(25);
        var revision = new DocDetails();
        revision.setDocId(123);
        revision.setGroupId(25);
        revision.setTempId(7);
        revision.setSortPriority(80);
        revision.setShowInMenu(true);
        revision.setLoggedShowInSitemap(false);
        revision.setSearchable(true);
        revision.setGenerateUrlFromTitle(false);
        revision.setVirtualPath("/keep/");
        revision.setFieldA("Keep");
        revision.setHtmlData("Summary");
        revision.setDataAsc("Old search text");
        revision.setPerexGroups(new Integer[] {42});
        revision.setEventDate(1700000000000L);
        long start = System.currentTimeMillis() + 86_400_000L;
        revision.setPublishStartDate(new java.util.Date(start));
        revision.setEditorFields(new DocEditorFields());
        revision.getEditorFields().setPublishAfterStart(true);
        revision.getEditorFields().setDisableAfterEnd(true);
        revision.getEditorFields().setRedactorNote("Review");
        var copyFolder = new GroupDetails();
        copyFolder.setGroupId(33);
        revision.getEditorFields().setGroupCopyDetails(List.of(copyFolder));
        var fields = new HashMap<String, Object>(Map.of("requestPublish", publish,
                "groupDetails", Map.of("groupId", 25, "groupName", "Site", "navbarName", "Site")));
        var body = new HashMap<String, Object>(Map.of("title", "New", "navbar", "New", "historyId", 456,
                "data", "<p>New text</p>", "available", true, "editorFields", fields));
        if (clear) {
            body.putAll(Map.of("tempId", 0, "showInMenu", false, "fieldA", "", "perexGroups", List.of(),
                    "eventDate", 1800000000000L));
            fields.putAll(Map.of("publishAfterStart", false, "disableAfterEnd", false, "redactorNote", "", "groupCopyDetails", List.of()));
        }
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var service = mockStatic(EditorService.class);
                var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            constants.when(Constants::getServletContext).thenReturn(context.getServletContext());
            constants.when(() -> Constants.getString("webpagesTreeDefaultSettings")).thenReturn("{}");
            stubFolderSave(access, documents, folder);
            when(DocDB.getInstance().getDoc(123, -1, false)).thenReturn(published);
            service.when(() -> EditorService.hasPagePermission(any(), eq(published))).thenReturn(true);
            when(editor.getExistingDocForEditor(123, 456)).thenReturn(revision);
            when(editor.save(any())).thenAnswer(call -> {
                DocDetails page = call.getArgument(0);
                page.getEditorFields().toDocDetails(page);
                return page;
            });

            perform(toolRequest("webpages_edit", Map.of("id", 123, "body", body)), 200);

            var saved = ArgumentCaptor.forClass(DocDetails.class);
            verify(editor).save(saved.capture());
            var page = saved.getValue();
            assertEquals(123, page.getDocId());
            assertEquals(456, page.getHistoryId());
            assertEquals("New", page.getTitle());
            assertEquals("<p>New text</p>", page.getData());
            assertEquals("", page.getDataAsc());
            assertTrue(page.isAvailable());
            assertEquals(publish, page.getEditorFields().isRequestPublish());
            assertEquals(clear ? 0 : 7, page.getTempId());
            assertEquals(80, page.getSortPriority());
            assertEquals(!clear, page.isShowInMenu());
            assertEquals(Boolean.FALSE, page.getLoggedShowInSitemap());
            assertTrue(page.isSearchable());
            assertEquals("/keep/", page.getVirtualPath());
            assertEquals(clear ? "" : "Keep", page.getFieldA());
            assertEquals("Summary", page.getHtmlData());
            assertArrayEquals(clear ? new Integer[0] : new Integer[] {42}, page.getPerexGroups());
            assertEquals(clear ? 1800000000000L : 1700000000000L, page.getEventDate());
            assertEquals(start, page.getPublishStart());
            assertEquals(!clear, page.isPublishAfterStart());
            assertEquals(!clear, page.isDisableAfterEnd());
            assertEquals(clear ? "" : "Review", page.getEditorFields().getRedactorNote());
            var copies = page.getEditorFields().getGroupCopyDetails();
            if (clear) assertEquals(List.of(), copies);
            else if (publish) assertEquals(List.of(copyFolder), copies);
            else assertNull(copies);
            assertEquals("Keep", revision.getFieldA());
        }
    }

    /** A missing or elapsed start, including a future Unix timestamp in seconds, must never publish a scheduled edit. */
    @ParameterizedTest
    @CsvSource({
        "true, true, , , 400",
        "true, true, publishStart, 0, 400",
        "true, true, publishStart, 1700000000000, 400",
        "true, true, publishStart, 4102444800, 400",
        "true, true, publishStartDate, 4102444800, 400",
        "true, , publishStart, 1700000000000, 400",
        "true, true, publishStartDate, 4102444800000, 200",
        "true, false, publishStart, 1700000000000, 200",
        "false, true, , , 200"
    })
    void webpageEditValidatesScheduledPublication(boolean publish, Boolean scheduled, String field, Long start, int status) throws Exception {
        useWebsiteBuilder();
        var editor = context.getBean(EditorFacade.class);
        var fields = new HashMap<String, Object>(Map.of("requestPublish", publish,
                "groupDetails", Map.of("groupId", 25, "groupName", "Site", "navbarName", "Site")));
        if (scheduled != null) fields.put("publishAfterStart", scheduled);
        var body = new HashMap<String, Object>(Map.of("title", "News", "navbar", "News", "data", "<p>Change</p>",
                "available", true, "editorFields", fields));
        if (field != null) body.put(field, start);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var service = mockStatic(EditorService.class);
                var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var stored = stubPageEdit(constants, service, access, documents, editor);
            if (scheduled == null) stored.getEditorFields().setPublishAfterStart(true);
            var response = perform(toolRequest("webpages_edit", Map.of("id", 123, "body", body)), status);
            if (status == 400) {
                var error = json.readTree(response.getContentAsByteArray()).path("error").asText();
                assertTrue(error.contains("publishStart") && error.contains("milliseconds"), error);
                verify(editor, never()).save(any());
            } else {
                verify(editor).save(any());
            }
        }
    }

    /** An approval request takes precedence over a future date. A later edit must not repeat its notice. */
    @ParameterizedTest
    @CsvSource({"true, true, SCHEDULED", "false, true, PUBLISHED", "false, false, DRAFT"})
    void webpageEditReportsCurrentPublicationStatus(boolean scheduled, boolean publishNext, String nextStatus) throws Exception {
        useWebsiteBuilder();
        var editor = context.getBean(EditorFacade.class);
        var approver = mock(Identity.class);
        when(approver.getFullName()).thenReturn("Alex");
        when(editor.getApprovers()).thenReturn(List.of(approver));
        long start = System.currentTimeMillis() + 86_400_000L;
        when(editor.getPublihStart()).thenReturn(scheduled ? start : null);
        var fields = new HashMap<String, Object>(Map.of("requestPublish", true, "publishAfterStart", scheduled,
                "groupDetails", Map.of("groupId", 25, "groupName", "Site", "navbarName", "Site")));
        var body = new HashMap<String, Object>(Map.of("title", "News", "navbar", "News", "data", "<p>Change</p>",
                "available", true, "editorFields", fields));
        if (scheduled) body.put("publishStart", start);
        var args = Map.of("id", 123, "body", body);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var service = mockStatic(EditorService.class);
                var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            stubPageEdit(constants, service, access, documents, editor);
            var pending = json.readTree(perform(toolRequest("webpages_edit", args), 200).getContentAsByteArray());
            assertEquals("AWAITING_APPROVAL", pending.path("publicationStatus").asText());
            assertEquals(457, pending.path("historyId").asInt());
            assertEquals("<p>Change</p>", pending.path("data").asText());
            var notices = pending.at("/editorFields/notify");
            assertEquals(1, notices.size());
            assertEquals("info", notices.at("/0/type").asText());
            assertTrue(notices.at("/0/text").asText().contains("Alex"));

            fields.put("notify", notices);
            fields.put("requestPublish", publishNext);
            when(editor.getApprovers()).thenReturn(List.of());
            when(editor.isPageSavedToPublic()).thenReturn(publishNext && !scheduled);
            var next = json.readTree(perform(toolRequest("webpages_edit", args), 200).getContentAsByteArray());
            assertEquals(nextStatus, next.path("publicationStatus").asText());
            assertFalse(next.path("editorFields").hasNonNull("notify"));
        }
    }

    /** Ordinary REST edits return the row and the DataTable editor keeps its batch notification. */
    @Test
    void ordinaryPageEditsKeepTheirResponseFormat() throws Exception {
        permissions.add("menuWebpages");
        var editor = context.getBean(EditorFacade.class);
        when(editor.getApprovers()).thenReturn(List.of(new Identity()));
        var body = Map.of("title", "News", "navbar", "News", "data", "<p>Change</p>", "available", true,
                "publicationStatus", "PUBLISHED", "editorFields", Map.of("requestPublish", true,
                        "groupDetails", Map.of("groupId", 25, "groupName", "Site", "navbarName", "Site")));
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var service = mockStatic(EditorService.class);
                var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var customFields = mockStatic(CustomFieldsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            stubPageEdit(constants, service, access, documents, editor);
            var direct = post("/admin/rest/web-pages/edit/123").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(body));
            var row = json.readTree(perform(direct, 200).getContentAsByteArray());
            assertEquals("<p>Change</p>", row.path("data").asText());
            assertFalse(row.has("publicationStatus"));
            assertFalse(row.path("editorFields").hasNonNull("notify"));

            var batch = post("/admin/rest/web-pages/editor").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(Map.of("action", "edit", "data", Map.of("123", body))));
            var response = json.readTree(perform(batch, 200).getContentAsByteArray());
            assertEquals(1, response.path("notify").size(), response::toString);
            assertEquals("<p>Change</p>", response.at("/data/0/data").asText());
            assertFalse(response.at("/data/0").has("publicationStatus"));
            assertFalse(response.at("/data/0/editorFields").hasNonNull("notify"));
        }
    }

    private DocDetails stubPageEdit(MockedStatic<Constants> constants, MockedStatic<EditorService> service,
            MockedStatic<GroupsDB> access, MockedStatic<DocDB> documents, EditorFacade editor) {
        constants.when(Constants::getServletContext).thenReturn(context.getServletContext());
        constants.when(() -> Constants.getString("webpagesTreeDefaultSettings")).thenReturn("{}");
        var folder = new GroupDetails();
        folder.setGroupId(25);
        stubFolderSave(access, documents, folder);
        var page = new DocDetails();
        page.setDocId(123);
        page.setGroupId(25);
        page.setEditorFields(new DocEditorFields());
        when(DocDB.getInstance().getDoc(123, -1, false)).thenReturn(page);
        service.when(() -> EditorService.hasPagePermission(any(), eq(page))).thenReturn(true);
        when(editor.getExistingDocForEditor(123, 0)).thenReturn(page);
        when(editor.save(any())).thenAnswer(call -> {
            DocDetails saved = call.getArgument(0);
            saved.setHistoryId(457);
            return saved;
        });
        return page;
    }

    @Test
    void editorPreviewRemainsAvailableOutsideAiTools() throws Exception {
        assertNull(registry.lookup("webpages_preview"));
        permissions.add("menuWebpages");

        var folder = new GroupDetails();
        folder.setGroupId(25);
        var admin = (Identity) session.getAttribute(Constants.USER_KEY);
        admin.setEditableGroups("25");
        try (var access = mockStatic(GroupsDB.class); var editor = mockStatic(EditorDB.class)) {
            var groups = mock(GroupsDB.class);
            access.when(GroupsDB::getInstance).thenReturn(groups);
            when(groups.getGroup(25)).thenReturn(folder);
            access.when(() -> GroupsDB.isGroupEditable(admin, 25)).thenCallRealMethod();

            var response = perform(post("/admin/rest/web-pages/preview/").contentType(MediaType.APPLICATION_JSON).content("""
                    {"title":"Editor preview","editorFields":{"groupDetails":{"groupId":25}}}
                    """), 200);
            assertTrue(json.readTree(response.getContentAsByteArray()).path("ok").asBoolean());
        }
        var preview = assertInstanceOf(DocDetails.class, session.getAttribute("ShowdocAction.showDocData"));
        assertEquals("Editor preview", preview.getTitle());
    }

    @Test
    void pageCreationPublishesOnlyTheCompactSchemaUnderTheExistingToolName() throws Exception {
        useWebsiteBuilder();
        var create = registry.lookup("webpages_add");
        assertNull(registry.lookup("webpages_create_from_folder"));
        Map<String, Object> compact = Map.of("groupId", 25, "body", Map.of("title", "About"));
        assertEquals(create, registry.validateCall(create, compact));
        assertEquals(Map.of("groupId", List.of("25")), create.inputs().bind(compact).query());
        var selectedTemplate = Map.<String, Object>of("groupId", 25, "body", Map.of("title", "About", "tempId", 17));
        assertEquals(create, registry.validateCall(create, selectedTemplate));
        assertEquals(selectedTemplate.get("body"), create.inputs().bind(selectedTemplate).body());
        var legacyBody = Map.of("title", "About", "navbar", "About", "data", "<p>Content</p>", "available", false,
                "editorFields", Map.of("requestPublish", false, "groupDetails", Map.of("groupId", 25, "groupName", "Site", "navbarName", "Site")));
        var legacy = Map.<String, Object>of("body", legacyBody);
        var original = registry.validateCall(create, legacy);
        assertEquals("/admin/rest/web-pages/add", original.path());
        assertEquals(legacyBody, original.inputs().bind(legacy).body());
        assertTrue(AiToolEntity.detail(original.definition(), null).getRequired().contains("body.editorFields.groupDetails.groupId"));

        var saved = new DocDetails();
        saved.setDocId(84);
        saved.setHistoryId(38);
        saved.setDocLink("/about/");
        saved.setFullPath("/Site/About");
        saved.setData("x".repeat(64 * 1024));
        WebpagesRestController controller = AopTestUtils.getUltimateTargetObject(context.getBean(WebpagesRestController.class));
        doReturn(ResponseEntity.status(201).body(saved)).when(controller).add(any(DocDetails.class));
        when(context.getBean(EditorFacade.class).getApprovers()).thenReturn(List.of(new Identity()));
        var receipt = perform(toolRequest("webpages_add", legacy), 201);
        assertEquals(json.valueToTree(Map.of("id", 84, "historyId", 38, "publicationStatus", "AWAITING_APPROVAL")),
                json.readTree(receipt.getContentAsByteArray()));
        var link = json.readTree(receipt.getHeader(AiCreatedEntityResponseAdvice.HEADER)).path(0);
        assertEquals("/admin/v9/webpages/web-pages-list/?docid=84&historyid=38", link.path("href").asString());
        assertEquals("components.ai_assistants.chat.createdPage.AWAITING_APPROVAL.js", link.path("labelKey").asString());
        var direct = post(original.path()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(legacyBody));
        assertEquals(saved.getData(), json.readTree(perform(direct, 201).getContentAsByteArray()).path("data").asString());

        var bad = perform(toolRequest("webpages_add", """
                {"groupId":25,"body":{"title":"About","editorFields":{"plannedPublishingEnabled":true}}}
                """), 400);
        assertEquals("invalid-arguments", bad.getHeader(AiToolCallFilter.TOOL_RESPONSE_HEADER));
        assertTrue(bad.getContentAsString().contains("arguments.body contains an unknown field"));
        assertFolderAccessChecked(json.writeValueAsString(compact));
        permissions.remove("menuWebpages");
        for (var arguments : List.of(compact, legacy)) perform(toolRequest("webpages_add", arguments), 404);
    }

    @Test
    void registeredCreateHandlersProvideLinksForCustomIdsAndEachCreatedDatatableRow() throws Exception {
        permissions.add("cmp_result_probe");
        assistant.setInstructions("@tool(item_probe_create_item)");
        var response = perform(toolRequest("item_probe_create_item", "{}"), 200);
        String key = "e89f5017-e970-4f97-a74d-e88d867e8921";
        assertEquals(key, json.readTree(response.getContentAsByteArray()).path("id").asString());
        var link = json.readTree(response.getHeader(AiCreatedEntityResponseAdvice.HEADER)).path(0);
        assertEquals("/custom/item.jsp?revision=3#record-" + key, link.path("href").asString());
        var opaque = new Result("item_probe_create_item", Map.of(), 200,
                Map.of("id", "item A&B", "data", List.of("content")), false);
        assertEquals("/custom/item.jsp#record-item%20A%26B", tools.createdEntities(opaque).get(0).href());

        var rows = Map.of("data", List.of(Map.of("groupId", 9), Map.of("groupId", 17)));
        var create = new Result("groups_handle_editor", Map.of("body", Map.of("action", "create")), 200, rows, false);
        assertEquals(List.of(9L, 17L), WriteOutcome.from(create, false).ids());
        assertEquals(List.of("/admin/v9/webpages/web-pages-list/?groupid=9", "/admin/v9/webpages/web-pages-list/?groupid=17"),
                tools.createdEntities(create).stream().map(AiCreatedEntity::href).toList());
        assertTrue(tools.createdEntities(new Result(create.name(), Map.of("body", Map.of("action", "edit")), 200, rows, false)).isEmpty());
        assertTrue(tools.createdEntities(new Result(create.name(), create.arguments(), 500, rows, true)).isEmpty());
        assertTrue(tools.createdEntities(new Result(create.name(), create.arguments(), 200,
                Map.of("data", rows.get("data"), "fieldErrors", List.of(Map.of("name", "title"))), false)).isEmpty());
        assertTrue(tools.createdEntities(new Result("groups_add", Map.of("body", Map.of("groupId", 9)),
                201, Map.of("groupId", 9), false)).isEmpty());
        assertTrue(tools.createdEntities(new Result("webpages_add", Map.of(), 201,
                Map.of("id", 1, "historyId", "not-a-number", "publicationStatus", "DRAFT"), false)).isEmpty());
        assertTrue(tools.createdEntities(new Result("configuration_add", Map.of(), 201, Map.of("id", 55), false)).isEmpty());
    }

    /** A partially saved batch retains its numeric IDs for the write summary and omits navigation links. */
    @Test
    void partialWritesReportIdsAndSuppressLinksForEveryDatatableError() {
        var rows = List.of(Map.of("id", 42), Map.of("id", 1.5), Map.of("id", "opaque"), Map.of("id", 9_007_199_254_740_992L));
        var errors = Map.of("error", "Failed", "result", false, "fieldErrors", List.of(Map.of("name", "title")),
                "notify", List.of(Map.of("type", "error")));
        for (var error : errors.entrySet()) {
            var body = Map.of("data", rows, error.getKey(), error.getValue());
            var observed = new Result("item_probe_create_item", Map.of(), 200, body, false);
            var outcome = WriteOutcome.from(observed, false);
            assertTrue(outcome.rejected(), error.getKey());
            assertEquals(List.of(42L), outcome.ids());
            assertTrue(tools.createdEntities(observed).isEmpty(), error.getKey());
        }
    }

    /** JSON instructions expose the page and folder tools and load both linked skills independently. */
    @Test
    void websiteBuilderJsonAssignsWebpageToolsAndSkills() throws Exception {
        useWebsiteBuilder();
        var runtime = resolveAssistant();
        assertEquals("DOC-HTML-01 Website Builder", runtime.assistant().getName());
        assertEquals(Set.of("Webpages_Management_1.0", "PageBuilder_1.0"), runtime.skills().keySet());
        assertTrue(runtime.hasWriteTool());
        assertFalse(runtime.assistant().getInstructions().contains("unavailable"));
        var instructions = json.readTree(runtime.assistant().getInstructions());
        assertEquals("DOC-HTML-01 Website Builder", instructions.path("name").asText());
        var links = instructions.required("required_tools_and_skills");
        assertEquals("skill PageBuilder_1.0", links.get(4).asText());
        assertEquals(links.get(4), links.get(5));

        var names = toolNames(call("ai_tools_preview", "{}", 200));
        assertTrue(names.containsAll(List.of("webpages_add", "webpages_edit", "webpages_exists", "groups_edit", "groups_exists",
                "ai_tools_preview", "ai_tools_details", "ai_tools_load_skill")));
        assertFalse(names.contains("configuration_add"));
        var management = loadSkill("Webpages_Management_1.0");
        assertEquals("Webpages_Management_1.0", management.required("name").asText());
        assertEquals("Create a draft with webpages_add.", management.required("instructions").asText());
        assertEquals("webpages_add", management.at("/tools/0/name").asText());
        var builder = loadSkill("pAgEbUiLdEr_1.0");
        assertEquals("PageBuilder_1.0", builder.required("name").asText());
        assertEquals("Generate Bootstrap HTML.", builder.required("instructions").asText());
        assertTrue(tools.resolveForBackend(assistant, domain, adminRequest()).assistant().getInstructions()
                .contains(management.required("instructions").asText()));
        perform(toolRequest("ai_tools_load_skill", "{\"name\":\"UNASSIGNED\"}"), 404);
    }

    private void assertFolderAccessChecked(String arguments) throws Exception {
        var user = (Identity) session.getAttribute(Constants.USER_KEY);
        try (var pages = mockStatic(WebpagesService.class)) {
            pages.when(() -> WebpagesService.requireCreateFolder(user, 25)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
            perform(toolRequest("webpages_add", arguments), 403);
            pages.verify(() -> WebpagesService.requireCreateFolder(user, 25));
        }
    }

    private void useWebsiteBuilder() {
        assistant.setName("DOC-HTML-01 Website Builder");
        assistant.setProvider("gemini");
        assistant.setInstructions("""
                {
                  "name": "DOC-HTML-01 Website Builder",
                  "required_tools_and_skills": ["@group(sk.iway.iwcm.editor.rest.WebpagesRestController)",
                    "@group(sk.iway.iwcm.editor.rest.GroupsRestController)", "@group(ai)",
                    "@skill(Webpages_Management_1.0)", "@skill(pagebuilder_1.0)", "@skill(PAGEBUILDER_1.0)"],
                  "create_page": "Use @tool(webpages_add) with groupId and body.title; put HTML in body.data."
                }
                """);
        linkSkills(skill("Webpages_Management_1.0", "Create a draft with @tool(webpages_add)."),
                skill("PageBuilder_1.0", "Generate Bootstrap HTML."));
        permissions.add("menuWebpages");
    }

    private AiAssistantRuntime resolveAssistant() {
        return tools.resolve(assistant, domain, adminRequest());
    }

    private void linkSkills(AiSkillEntity... linked) {
        var rows = List.of(linked);
        var keys = AiSkillRepository.nameKeys(rows.stream().map(AiSkillEntity::getName).toList());
        when(skills.findByDomainIdAndNameInIgnoreCase(domain, keys)).thenReturn(rows);
    }

    private static AiSkillEntity skill(String name, String instructions) {
        var skill = new AiSkillEntity();
        skill.setName(name);
        skill.setInstructions(instructions);
        return skill;
    }

    private static ConfDetailsDto configurationRow(String name, String value, String displayValue, String oldValue) {
        var row = new ConfDetailsDto();
        row.setName(name);
        row.setValue(value);
        row.setDisplayValue(displayValue);
        row.setOldValue(oldValue);
        return row;
    }

    private MockHttpServletResponse perform(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        return mvc.perform(request).andExpect(status().is(expectedStatus)).andReturn().getResponse();
    }

    private static List<String> toolNames(JsonNode tools) {
        return tools.valueStream().map(tool -> tool.required("name").asString()).toList();
    }

    private JsonNode configurationCall(String operation, Map<String, ?> arguments) throws Exception {
        var response = perform(toolRequest("configuration_" + operation, arguments), 200);
        assertFalse(response.getContentAsString().contains("private-"));
        return json.readTree(response.getContentAsByteArray());
    }

    private MockHttpServletRequest adminRequest() {
        var request = new MockHttpServletRequest(context.getServletContext());
        request.setSession(session);
        return request;
    }

    /** A successful page request can still be waiting for approval. A later delete must not inherit that notice. */
    @Test
    void webpageDeleteReturnsApprovalNoticeOnlyWhenPresent() throws Exception {
        useWebsiteBuilder();
        var editor = context.getBean(EditorFacade.class);
        var notice = new NotifyBean("Approval", "Page deletion requested", NotifyBean.NotifyType.INFO);
        when(editor.delete(any())).thenReturn(true);
        when(editor.getNotify()).thenReturn(List.of(notice)).thenReturn(List.of());
        var page = new DocDetails();
        page.setDocId(42);
        try (var documents = mockStatic(DocDB.class); var service = mockStatic(EditorService.class);
                var pages = mockStatic(WebpagesService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var docs = mock(DocDB.class);
            DocDBForTest.stubInstances(documents, docs);
            when(docs.getDoc(42, -1, false)).thenReturn(page);
            service.when(() -> EditorService.hasPagePermission(any(), eq(page))).thenReturn(true);
            var args = Map.of("id", 42, "body", Map.of("title", "News", "navbar", "News"));
            var pending = perform(toolRequest("webpages_delete", args), 200);
            assertDeleteNotice(pending, notice.getText());
            var completed = perform(toolRequest("webpages_delete", args), 200);
            assertEquals(json.valueToTree(Map.of("result", true)), json.readTree(completed.getContentAsByteArray()));
        }
    }

    /** A new folder or duplicate returns its own landing page without changing cached editor fields. */
    @ParameterizedTest
    @CsvSource({
        "groups_add, , false", "groups_add, , true",
        "groups_handle_editor, -1, false", "groups_handle_editor, 10, true",
        "/admin/rest/groups/add, , false", "/admin/rest/groups/add, , true",
        "/admin/rest/groups/editor, -1, true", "/admin/rest/groups/editor, 10, false"
    })
    void folderCreationReturnsAutomaticDefaultPage(String endpoint, String rowKey, boolean approval) throws Exception {
        useWebsiteBuilder();
        boolean tool = !endpoint.startsWith("/");
        boolean batch = rowKey != null;
        var source = new GroupDetails();
        source.setGroupId(10);
        source.setDefaultDocIdNoNavbar(433);
        var fields = folderEditorFields();
        if ("10".equals(rowKey)) fields.put("defaultDocDetails", Map.of("docId", 433, "title", "Original", "navbar", "Original"));
        var row = Map.of("groupName", "Sports", "navbarName", "Sports", "editorFields", fields);
        var body = batch ? Map.of("action", "create", "data", Map.of(rowKey, row)) : row;
        var request = tool ? toolRequest(endpoint, Map.of("body", body))
                : post(endpoint).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var schedules = context.getBean(GroupSchedulerDtoRepository.class);
        when(schedules.save(any(GroupSchedulerDto.class))).thenAnswer(call -> call.getArgument(0));
        when(context.getBean(ApproveService.class).needApprove()).thenReturn(approval);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var access = mockStatic(GroupsDB.class);
                var documents = mockStatic(DocDB.class); var events = mockStatic(WebjetEventPublisher.class);
                var customFields = mockStatic(CustomFieldsService.class); var facade = mockStatic(EditorFacade.class)) {
            constants.when(Constants::getServletContext).thenReturn(context.getServletContext());
            constants.when(() -> Constants.getBoolean("groupCreateBlankWebpageAfterCreate")).thenReturn(true);
            constants.when(() -> Constants.getString("webpagesTreeDefaultSettings")).thenReturn("{}");
            var groups = stubFolderSave(access, documents, source);
            when(groups.setGroup(any(GroupDetails.class), eq(true), eq(false))).thenAnswer(call -> {
                call.<GroupDetails>getArgument(0).setGroupId(12);
                return true;
            });
            var page = new DocDetails();
            page.setDocId(789);
            page.setData("<p>Page HTML</p>");
            var basic = new DocDetails();
            basic.setDocId(789);
            basic.setTitle("Sports");
            when(DocDB.getInstance().getBasicDocDetails(789, true)).thenReturn(basic);
            when(context.getBean(EditorFacade.class).createEmptyWebPage(any(), Mockito.isNull())).thenReturn(page);

            var response = perform(request, batch ? 200 : 201);
            var result = json.readTree(response.getContentAsByteArray());
            var folder = batch ? result.at("/data/0") : result;
            assertEquals(789, folder.required("defaultDocId").asInt());
            assertEquals(789, folder.at("/editorFields/defaultDocDetails/docId").asInt());
            assertEquals("Sports", folder.at("/editorFields/defaultDocDetails/title").asText());
            assertFalse(response.getContentAsString().contains("Page HTML"));
            assertEquals(433, source.getDefaultDocId());
            var saved = ArgumentCaptor.forClass(GroupDetails.class);
            verify(groups).setGroup(saved.capture(), eq(true), eq(false));
            assertEquals(0, saved.getValue().getEditorFields().getDefaultDocDetails().getDocId());
            if (approval) {
                var pending = ArgumentCaptor.forClass(GroupSchedulerDto.class);
                verify(schedules).save(pending.capture());
                assertEquals(789, pending.getValue().getDefaultDocId());
                if (tool || batch) assertEquals(1, result.at(batch ? "/notify" : "/editorFields/notify").size());
            }
        }
    }

    /** Direct folder writes return the current approval notice on the row. The editor reports it once per batch. */
    @ParameterizedTest
    @CsvSource({"groups_add, false", "groups_edit, false", "groups_edit, true", "groups_handle_editor, false"})
    void folderSaveReturnsApprovalNoticeOnlyWhenPending(String tool, boolean cachedFields) throws Exception {
        useWebsiteBuilder();
        boolean create = "groups_add".equals(tool);
        boolean batch = "groups_handle_editor".equals(tool);
        var approval = context.getBean(ApproveService.class);
        when(approval.needApprove()).thenReturn(true);
        String key = create ? "approve.group.new.notification.text" : "approve.group.notification.text";
        when(approval.getApproverNotifBody(key)).thenReturn("Sent to Alex for approval");
        var schedules = context.getBean(GroupSchedulerDtoRepository.class);
        when(schedules.save(any(GroupSchedulerDto.class))).thenAnswer(call -> call.getArgument(0));
        var stored = new GroupDetails();
        stored.setGroupId(10);
        stored.setGroupName("News");
        if (cachedFields) stored.setEditorFields(new GroupEditorField());
        var fields = folderEditorFields();
        var row = Map.of("groupName", "Sports", "navbarName", "Sports", "internal", false, "editorFields", fields);
        Map<String, ?> args = switch (tool) {
            case "groups_add" -> Map.of("body", row);
            case "groups_edit" -> Map.of("id", 10, "body", row);
            default -> Map.of("body", Map.of("action", "edit", "data", Map.of("10", row)));
        };
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var access = mockStatic(GroupsDB.class);
                var documents = mockStatic(DocDB.class); var events = mockStatic(WebjetEventPublisher.class);
                var customFields = mockStatic(CustomFieldsService.class); var facade = mockStatic(EditorFacade.class)) {
            constants.when(Constants::getServletContext).thenReturn(context.getServletContext());
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(false);
            constants.when(() -> Constants.getBoolean("groupCreateBlankWebpageAfterCreate")).thenReturn(true);
            constants.when(() -> Constants.getString("webpagesTreeDefaultSettings")).thenReturn("{}");
            var groups = stubFolderSave(access, documents, stored);
            var admin = (Identity) session.getAttribute(Constants.USER_KEY);
            when(admin.isDisabledItem("addPage")).thenReturn(true);
            when(groups.setGroup(any(GroupDetails.class), eq(true), eq(false))).thenAnswer(call -> {
                GroupDetails hidden = call.getArgument(0);
                assertTrue(hidden.isInternal());
                hidden.setGroupId(12);
                return true;
            });
            var response = perform(toolRequest(tool, args), create ? 201 : 200);
            var body = json.readTree(response.getContentAsByteArray());
            var notices = batch ? body.required("notify") : body.at("/editorFields/notify");
            assertEquals(1, notices.size(), body::toString);
            assertEquals("info", notices.at("/0/type").asText());
            assertEquals("Sent to Alex for approval", notices.at("/0/text").asText());
            var pending = ArgumentCaptor.forClass(GroupSchedulerDto.class);
            verify(schedules).save(pending.capture());
            assertFalse(pending.getValue().getInternal());
            if (create) {
                assertEquals(12, pending.getValue().getGroupId());
                assertEquals(0, pending.getValue().getDefaultDocId());
                verify(approval).sendGroupApproveRequestEmail(pending.getValue(), null, null);
                facade.verifyNoInteractions();
            }
            if (batch) {
                assertFalse(body.at("/data/0/editorFields").hasNonNull("notify"));
                return;
            }
            assertEquals(create ? 12 : 10, body.required("groupId").asInt());
            assertEquals(create ? "Sports" : "News", body.required("groupName").asText());
            assertEquals(create, body.required("internal").asBoolean());
            if (cachedFields) assertNull(stored.getEditorFields().getNotify());

            // A subsequent write can resubmit editor fields from an earlier response.
            fields.put("notify", notices);
            when(approval.needApprove()).thenReturn(!create);
            when(approval.isSelfApproved()).thenReturn(!create);
            when(groups.setGroup(any(GroupDetails.class), eq(true))).thenReturn(true);
            when(groups.setGroup(any(GroupDetails.class), eq(true), eq(true))).thenReturn(true);
            var completed = perform(toolRequest(tool, args), create ? 201 : 200);
            var saved = json.readTree(completed.getContentAsByteArray());
            assertEquals("Sports", saved.required("groupName").asText());
            assertFalse(saved.required("editorFields").hasNonNull("notify"));
            verify(schedules).save(any(GroupSchedulerDto.class));
            verify(context.getBean(EditorFacade.class), never()).createEmptyWebPage(any(), any());
        }
    }

    /** A permanent target or mirror must stop the whole selection before any folder or approval is written. */
    @ParameterizedTest
    @CsvSource({"groups_delete,history", "groups_delete,missing", "groups_delete,trash",
            "groups_delete,mirror", "groups_handle_editor,subfolder", "groups_handle_editor,history"})
    void folderToolsRefusePermanentDeletion(String tool, String reason) throws Exception {
        useWebsiteBuilder();
        assertNotNull(registry.lookup(tool));
        var folder = new GroupDetails();
        folder.setGroupId(10);
        folder.setSyncId(500);
        var second = new GroupDetails();
        second.setGroupId(20);
        var trash = new GroupDetails();
        trash.setGroupId("trash".equals(reason) ? 10 : 99);
        var row = Map.of("groupName", "News", "navbarName", "News");
        var rows = new LinkedHashMap<String, Object>();
        rows.put("10", row);
        rows.put("20", row);
        var args = "groups_delete".equals(tool) ? Map.of("id", 10, "body", row)
                : Map.of("body", Map.of("action", "remove", "data", rows));
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var translations = mockStatic(Prop.class);
                var events = mockStatic(WebjetEventPublisher.class); var fields = mockStatic(CustomFieldsService.class);
                var mirroring = mockStatic(MirroringService.class); var mirrors = mockStatic(GroupMirroringServiceV9.class)) {
            constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn("history".equals(reason));
            var prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
            when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
            var groups = stubFolderSave(access, documents, folder);
            when(groups.getGroup(20)).thenReturn(second);
            if (!"missing".equals(reason)) when(groups.getTrashGroup()).thenReturn(trash);
            when(groups.isInTrash(20)).thenReturn(true);
            mirroring.when(() -> MirroringService.isEnabled(10)).thenReturn("mirror".equals(reason));
            mirrors.when(() -> GroupMirroringServiceV9.getGroupsBySyncId(500, 10)).thenReturn(List.of(second));
            var response = perform(toolRequest(tool, args), 409);
            assertTrue(response.getContentAsString().contains("editor.aiTrashOnly"), response.getContentAsString());
            access.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
            verify(context.getBean(GroupSchedulerDtoRepository.class), never()).save(any());
        }
    }

    /** A delete must not interpret a missing or stale parent as a request to move the folder. */
    @ParameterizedTest
    @CsvSource({
        "groups_delete, ", "groups_delete, 23",
        "groups_handle_editor, ", "groups_handle_editor, 23",
        "/admin/rest/groups/10, ", "/admin/rest/groups/10, 23",
        "/admin/rest/groups/editor, ", "/admin/rest/groups/editor, 23"
    })
    void folderDeletionUsesStoredParent(String endpoint, Integer submittedParent) throws Exception {
        useWebsiteBuilder();
        var row = new HashMap<String, Object>(Map.of("groupName", "News", "navbarName", "News"));
        if (endpoint.startsWith("/")) row.put("groupId", 10);
        if (submittedParent != null) row.put("parentGroupId", submittedParent);
        var batch = Map.of("action", "remove", "data", Map.of("10", row));
        var request = switch (endpoint) {
            case "groups_delete" -> toolRequest(endpoint, Map.of("id", 10, "body", row));
            case "groups_handle_editor" -> toolRequest(endpoint, Map.of("body", batch));
            case "/admin/rest/groups/editor" -> post(endpoint).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsBytes(batch));
            default -> delete(endpoint).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(row));
        };
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var events = mockStatic(WebjetEventPublisher.class)) {
            stubBranchFolderDeletion(access, documents);
            access.when(() -> GroupsDB.deleteGroup(eq(10), any())).thenReturn(true);

            var result = json.readTree(perform(request, 200).getContentAsByteArray());
            assertFalse(result.hasNonNull("error"), result::toString);
            if (!endpoint.endsWith("editor")) assertTrue(result.required("result").booleanValue());
            access.verify(() -> GroupsDB.deleteGroup(eq(10), any()));
        }
    }

    /** The folder tool must return the pending approval notice without deleting the folder. */
    @Test
    void folderDeleteReturnsApprovalNotice() throws Exception {
        useWebsiteBuilder();
        var approval = context.getBean(ApproveService.class);
        when(approval.needApprove()).thenReturn(true);
        when(approval.getApproverNotifBody("approve.group.delete.notification.text")).thenReturn("Folder deletion requested");
        var pending = new GroupSchedulerDto();
        pending.setId(17L);
        var schedules = context.getBean(GroupSchedulerDtoRepository.class);
        when(schedules.save(any(GroupSchedulerDto.class))).thenReturn(pending);
        try (var access = mockStatic(GroupsDB.class); var documents = mockStatic(DocDB.class);
                var events = mockStatic(WebjetEventPublisher.class)) {
            stubBranchFolderDeletion(access, documents);
            var args = Map.of("id", 10, "body", Map.of("groupName", "News", "navbarName", "News"));
            var response = perform(toolRequest("groups_delete", args), 200);
            assertDeleteNotice(response, "Folder deletion requested");
            var submitted = ArgumentCaptor.forClass(GroupSchedulerDto.class);
            verify(schedules).save(submitted.capture());
            assertEquals(10, submitted.getValue().getGroupId());
            assertEquals(5, submitted.getValue().getParentGroupId());
            verify(approval).sendGroupApproveDelRequestEmail(pending, 17L);
            access.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
        }
    }

    private void stubBranchFolderDeletion(MockedStatic<GroupsDB> access, MockedStatic<DocDB> documents) {
        var folder = new GroupDetails();
        folder.setGroupId(10);
        folder.setParentGroupId(5);
        folder.setGroupName("News");
        var groups = stubFolderSave(access, documents, folder);
        var user = (Identity) session.getAttribute(Constants.USER_KEY);
        when(user.getUserId()).thenReturn(27);
        when(user.getEditableGroups()).thenReturn("5");
        when(user.getEditableGroups(true)).thenReturn("5");
        when(groups.getParents(10)).thenReturn("5");
        when(groups.getGroupNamePath(10)).thenReturn("/Site/News");
        access.when(() -> GroupsDB.isGroupEditable(eq(user), anyInt())).thenCallRealMethod();
        var trash = new GroupDetails();
        trash.setGroupId(99);
        when(groups.getTrashGroup()).thenReturn(trash);
    }

    private void assertDeleteNotice(MockHttpServletResponse response, String text) {
        var body = json.readTree(response.getContentAsByteArray());
        assertTrue(body.required("result").booleanValue(), body::toString);
        assertEquals(1, body.required("notify").size());
        assertEquals("info", body.at("/notify/0/type").asText());
        assertEquals(text, body.at("/notify/0/text").asText());
    }

    /** Only result is mandatory. The optional notification list uses the DataTable notice schema. */
    @ParameterizedTest
    @ValueSource(strings = {"webpages_delete", "groups_delete"})
    void deleteToolDescribesOptionalNotifications(String tool) {
        var schema = json.valueToTree(registry.lookup(tool).definition().outputSchema());
        assertEquals(json.valueToTree(List.of("result")), schema.required("required"));
        assertEquals("boolean", schema.at("/properties/result/type").asText());
        assertEquals("array", schema.at("/properties/notify/type").asText());
        var ref = schema.at("/properties/notify/items/$ref").asString();
        var fields = schema.at(ref.substring(1)).required("properties");
        assertTrue(fields.has("type") && fields.has("title") && fields.has("text"));
    }

    /** The assistant needs the history flag in both deletion preview response schemas. */
    @ParameterizedTest
    @ValueSource(strings = {"webpages_get_deletion_preview", "groups_get_deletion_preview"})
    void deletionPreviewExposesHistorySetting(String tool) {
        var schema = registry.lookup(tool).definition().outputSchema();
        assertEquals("boolean", json.valueToTree(schema).at("/properties/historyDisabled/type").asText());
    }

    @Test
    void groupLookupsAndDeletionPreviewsAreReadOnlyForTextPresets() {
        assistant.setAction("generate_text");
        assistant.setProvider("openai");
        permissions.add("menuWebpages");
        for (String name : List.of("webpages_perex_group_options", "webpages_user_group_options",
                "webpages_get_deletion_preview", "groups_get_deletion_preview")) {
            assistant.setInstructions("@tool(" + name + ")");
            var runtime = tools.runtimeMetadata(7, adminRequest());
            assertTrue(runtime.toolsEnabled(), name);
            assertFalse(runtime.toolsWrite(), name);
        }
    }

    /** The picker needs visible context; execution must still recognize a preset with inaccessible writes. */
    @ParameterizedTest
    @CsvSource({"@tool(audit_probe_batch), cmp_quiz", "@group(configuration), menuConfig"})
    void serverRuntimeDistinguishesAssignedAndPermittedWrites(String reference, String permission) {
        assistant.setAction("generate_text");
        assistant.setProvider("openai");
        assistant.setInstructions(reference);
        permissions.add(permission);
        for (boolean permitted : List.of(true, false)) {
            if (!permitted) permissions.remove(permission);
            var request = adminRequest();
            var runtime = tools.runtimeMetadata(7, request);
            assertTrue(runtime.toolsWrite());
            assertEquals(permitted, runtime.toolsEnabled());
            assertNull(runtime.tools());
            assertEquals(permitted, tools.hasInstructionContext(assistant, request));
        }
    }

    /** A missing write reference can otherwise turn a successful reply into a field replacement. */
    @ParameterizedTest
    @CsvSource({
        "@tool(removed_write),",
        "@group(removed_group),",
        "@tool(ai_tools_preview) @skill(Quiz), @tool(removed_write)",
        "@tool(ai_tools_preview) @skill(Quiz), @group(removed_group)"
    })
    void editorRejectsMissingToolReferences(String instructions, String skillInstructions) {
        assistant.setAction("generate_text");
        assistant.setProvider("openai");
        assistant.setInstructions(instructions);
        if (skillInstructions != null) linkSkills(skill("Quiz", skillInstructions));

        var failure = assertThrows(ResponseStatusException.class, () -> tools.runtimeMetadata(7, adminRequest()));
        assertEquals(HttpStatus.CONFLICT, failure.getStatusCode());
        assertEquals("assistantChanged", failure.getReason());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, this::resolveAssistant).getStatusCode());
    }

    @Test
    void backendTextGenerationKeepsUnavailableToolFallback() {
        assistant.setAction("generate_text");
        assistant.setProvider("openai");
        assistant.setInstructions("@tool(removed_write)");
        var runtime = tools.resolveForBackend(assistant, domain, adminRequest());
        assertEquals("[tool unavailable]", runtime.assistant().getInstructions());
    }

    /** A broken skill link must not turn a write preset into a field replacement. */
    @Test
    void editorRejectsMissingOrAmbiguousLinkedSkills() {
        assistant.setAction("generate_text");
        assistant.setProvider("openai");
        assistant.setInstructions("@skill(quiz) @skill(QUIZ) @skill(Style)");
        var write = skill("Quiz", "@tool(audit_probe_batch)");
        var style = skill("Style", "Use short sentences.");
        when(skills.findByDomainIdAndNameInIgnoreCase(domain, Set.of("quiz", "style")))
                .thenReturn(List.of(write, style), List.of(style), List.of(write, skill("QUIZ", "Other"), style));

        assertTrue(tools.runtimeMetadata(7, adminRequest()).toolsWrite());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> tools.runtimeMetadata(7, adminRequest())).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, this::resolveAssistant).getStatusCode());
    }

    @Test
    void editorChecksSkillExistenceOnceWithoutLoadingItsInstructions() throws Exception {
        assistant.setAction("generate_text");
        assistant.setProvider("openai");
        assistant.setInstructions("@skill(quiz) @skill(QUIZ)");
        when(skills.findLinkedNamesIgnoreCase(domain, Set.of("quiz"))).thenReturn(List.of("Quiz"), List.of());

        var request = adminRequest();
        assertTrue(tools.hasInstructionContext(assistant, request));
        assertTrue(tools.hasInstructionContext(assistant, request));
        verify(skills).findLinkedNamesIgnoreCase(domain, Set.of("quiz"));
        assertFalse(tools.hasInstructionContext(assistant, adminRequest()));
        assistant.setProvider("browser");
        assertFalse(tools.hasInstructionContext(assistant, adminRequest()));
        verify(skills, times(2)).findLinkedNamesIgnoreCase(domain, Set.of("quiz"));
        verifyNoMoreInteractions(skills);
    }

    /** Picker entries, group counts and prompt references follow the same assignments and permissions. */
    @Test
    void chatReferencesRespectAssignmentsAndPermissions() {
        assistant.setInstructions("@tool(ai_tools_preview) @tool(ai_tools_details) @skill(Quiz)");
        var preview = new AiSkillRepository.SkillPreview("Quiz", "Create a quiz");
        linkSkills(skill("Quiz", "Use @tool(audit_probe_batch)"));
        when(skills.findPreviews(domain)).thenReturn(List.of(preview, new AiSkillRepository.SkillPreview("Other", "")));
        var references = tools.chatReferences(7, adminRequest(), null);
        assertEquals(List.of(preview), references.skills());
        var batch = references.tools().stream().filter(tool -> "audit_probe_batch".equals(tool.name())).findFirst().orElseThrow();
        assertEquals("POST", batch.httpMethod());
        assertFalse(references.tools().stream().anyMatch(tool -> "configuration_add".equals(tool.name())));
        assertEquals(1, references.groups().size());
        var group = references.groups().get(0);
        assertEquals("ai", group.name());
        assertFalse(group.description().isBlank());
        assertEquals(references.tools().size(), group.toolCount());

        var runtime = resolveAssistant();
        assertTrue(tools.referencedGroups(runtime, "No references").isEmpty());
        var groups = tools.referencedGroups(runtime, "@group(ai) @group(configuration) @group(ai) untrusted text");
        assertEquals(Map.of("ai", references.tools().stream().map(AiToolService.ToolReference::name).toList()), groups);
        var protocol = AiToolProtocol.prepare(runtime, List.of(), groups);
        for (String instructions : List.of(protocol.instructions(), protocol.nativeInstructions(protocol.nativeTools()))) {
            assertTrue(instructions.contains("@skill(name)"));
            assertTrue(instructions.contains("@tool(name)"));
            assertTrue(instructions.contains("@group(name)"));
            assertTrue(instructions.contains("References grant no permissions or write confirmation"));
            assertTrue(instructions.contains("\"ai\":["));
            assertFalse(instructions.contains("untrusted text"));
            assertFalse(instructions.contains("configuration_add"));
        }

        permissions.remove("cmp_quiz");
        var restricted = tools.chatReferences(7, adminRequest(), null);
        assertFalse(restricted.tools().contains(batch));
        assertEquals(group.toolCount() - 1, restricted.groups().get(0).toolCount());
        var updated = resolveAssistant();
        assertFalse(tools.referencedGroups(updated, "@group(ai)").get("ai").contains("audit_probe_batch"));
    }

    /** Legacy case-only duplicates cannot silently contribute either skill's instructions or tools. */
    @Test
    void ambiguousSkillNamesDoNotAssignInstructionsOrTools() {
        assistant.setInstructions("@skill(Quiz)");
        linkSkills(skill("Quiz", "@tool(audit_probe_batch)"), skill("QUIZ", "Other instructions"));
        when(skills.findLinkedNamesIgnoreCase(domain, Set.of("quiz"))).thenReturn(List.of("Quiz", "QUIZ"));

        var runtime = resolveAssistant();
        assertTrue(runtime.skills().isEmpty());
        assertEquals(Set.of("ai_tools_preview", AiAssistantRuntime.LOAD_TOOLS),
                runtime.tools().stream().map(AiToolDefinition::name).collect(Collectors.toSet()));
        assertEquals("[skill unavailable]", runtime.assistant().getInstructions());
        assertTrue(tools.hasInstructionContext(assistant, adminRequest()));
    }

    /** Discovery is authorized per chat request and leaves saved instructions unchanged. */
    @Test
    void chatCatalogsAreAvailableOnlyAtRuntime() throws Exception {
        permissions.add("cmp_ai_tools");
        var controller = context.getBean(AssistantDefinitionRestController.class);
        String instructions = "{\"prompt\":\"{inputText}\"}";
        assistant.setProvider("gemini");
        assistant.setInstructions(instructions);
        controller.processToEntity(assistant, ProcessItemAction.CREATE);
        assertEquals(instructions, assistant.getInstructions());

        var runtime = resolveAssistant();
        var protocol = AiToolProtocol.prepare(runtime, List.of());
        assertEquals(Set.of("ai_tools_preview", "ai_tools_details", "ai_skill_preview", "ai_skill_get_by_name", "ai_tools_load_skill"),
                protocol.nativeTools().stream().map(tool -> tool.name()).collect(Collectors.toSet()));
        assertTrue(protocol.instructions().contains("ai_skill_get_by_name"));
        assertEquals(instructions, runtime.assistant().getInstructions());
        assertEquals(instructions, assistant.getInstructions());
        assertTrue(tools.hasInstructionContext(assistant, adminRequest()));
        assertTrue(tools.resolveForBackend(assistant, domain, adminRequest()).tools().isEmpty());

        var preview = new AiSkillRepository.SkillPreview("Pages", "Edit pages");
        when(skills.findPreviews(domain)).thenReturn(List.of(preview,
                new AiSkillRepository.SkillPreview("Quiz", ""), new AiSkillRepository.SkillPreview("QUIZ", "")));
        assertEquals(List.of(preview), tools.chatReferences(7, adminRequest(), null).skills());
        perform(toolRequest("ai_skill_preview", "{}"), 200);
        permissions.remove("cmp_ai_tools");
        perform(toolRequest("ai_skill_preview", "{}"), 404);
        assertTrue(tools.chatReferences(7, adminRequest(), null).skills().isEmpty());

        assistant.setProvider("browser");
        assertTrue(resolveAssistant().tools().isEmpty());
        assistant.setProvider("gemini");
        assistant.setAction("generate_text");
        assertTrue(resolveAssistant().tools().isEmpty());
    }

    /** A general chat can discover a page write, load its schema and reach the normal folder permission check. */
    @Test
    void discoversWebpageCreationWithoutExplicitAssignments() throws Exception {
        assistant.setInstructions("Help with CMS tasks.");
        permissions.add("menuWebpages");
        var runtime = resolveAssistant();
        var initial = AiToolProtocol.prepare(runtime, List.of());
        assertTrue(runtime.hasWriteTool());
        assertEquals(Set.of("ai_tools_preview", "ai_tools_details"),
                initial.nativeTools().stream().map(tool -> tool.name()).collect(Collectors.toSet()));
        assertFalse(initial.instructions().contains("webpages_add"));
        assertFalse(initial.nativeInstructions(initial.nativeTools()).contains("webpages_add"));
        assertTrue(toolNames(call("ai_tools_preview", "{}", 200)).contains("webpages_add"));

        assertLoadsWebpageTool(runtime, "ai_tools_details", Map.of("names", List.of("webpages_add")));

        String arguments = "{\"groupId\":25,\"body\":{\"title\":\"About\"}}";
        assertFolderAccessChecked(arguments);
        permissions.remove("menuWebpages");
        assertTrue(call("ai_tools_details", "{\"names\":[\"webpages_add\"]}", 200).isEmpty());
        perform(toolRequest("webpages_add", arguments), 404);
        perform(toolRequest("ai_tools_load_skill", "{\"name\":\"Pages\"}"), 404);
        verifyNoInteractions(skills);
    }

    private JsonNode assertLoadsWebpageTool(AiAssistantRuntime runtime, String loader, Map<String, Object> arguments) throws Exception {
        var response = perform(toolRequest(loader, arguments), 200);
        var result = new Result(loader, arguments, 200, json.readValue(response.getContentAsByteArray(), Object.class), false);
        var next = AiToolProtocol.prepare(runtime, List.of(result));
        assertTrue(next.nativeTools().stream().anyMatch(tool -> "webpages_add".equals(tool.name())));
        return json.valueToTree(result.result());
    }

    /** Older assistants with only catalog links can load a domain skill and its permitted tools on demand. */
    @Test
    void discoversDomainSkillWithPermittedWebpageSchema() throws Exception {
        assistant.setInstructions("@tool(ai_tools_preview) @tool(ai_skill_preview) @tool(ai_skill_get_by_name)");
        permissions.addAll(Set.of("cmp_ai_tools", "menuWebpages"));
        permissions.remove("cmp_quiz");
        var runtime = resolveAssistant();
        verifyNoInteractions(skills);
        var skill = skill("Pages", "Use @tool(webpages_add) or @tool(audit_probe_batch).");
        when(skills.findCatalogMatches(domain, "Pages", PageRequest.of(0, 2)))
                .thenReturn(List.of(skill)).thenReturn(List.of(skill, skill));
        var arguments = Map.<String, Object>of("name", "Pages");
        var loaded = assertLoadsWebpageTool(runtime, "ai_tools_load_skill", arguments);
        assertEquals("Use webpages_add or [tool unavailable].", loaded.required("instructions").asText());
        assertEquals(List.of("webpages_add"), toolNames(loaded.required("tools")));

        perform(toolRequest("ai_tools_load_skill", arguments), 404);
        assistant.setInstructions("@tool(audit_probe_batch) @tool(ai_tools_preview) @tool(ai_tools_load_skill)");
        perform(toolRequest("ai_tools_load_skill", arguments), 404);
        assertTrue(call("ai_tools_details", "{\"names\":[\"webpages_add\"]}", 200).isEmpty());
        verify(skills, times(2)).findCatalogMatches(domain, "Pages", PageRequest.of(0, 2));
    }

    /** Assistant saves accept mixed-case references but reject missing or ambiguous skill identities. */
    @Test
    void assistantValidationUsesTheSameSkillIdentityAsRuntime() {
        permissions.add("cmp_ai_tools");
        assistant.setInstructions("@skill(quiz) @skill(QUIZ)");
        when(skills.findLinkedNamesIgnoreCase(domain, Set.of("quiz")))
                .thenReturn(List.of("Quiz"), List.of("Quiz", "QUIZ"), List.of());
        var controller = context.getBean(AssistantDefinitionRestController.class);
        controller.setRequest(adminRequest());

        assertEquals(assistant, controller.processToEntity(assistant, ProcessItemAction.EDIT));
        for (int attempt = 0; attempt < 2; attempt++) {
            var failure = assertThrows(RuntimeException.class, () -> controller.processToEntity(assistant, ProcessItemAction.EDIT));
            assertEquals(controller.getProp().getText("components.ai_assistants.skills.unavailable"), failure.getMessage());
        }
    }

    /** Only the compact catalog and single-name lookup are available to authorized assistants. */
    @Test
    void skillToolsExposeOnlyPreviewsAndOneUnambiguousSkill() throws Exception {
        var names = registry.assignedEntries(Set.of(), Set.of("ai")).stream()
                .filter(entry -> entry.controllerType() == AiSkillRestController.class)
                .map(entry -> entry.definition().name()).toList();
        assertEquals(List.of("ai_skill_get_by_name", "ai_skill_preview"), names);
        assistant.setInstructions("@tool(ai_skill_preview) @tool(ai_skill_get_by_name)");
        perform(toolRequest("ai_skill_preview", "{}"), 404);
        verifyNoInteractions(skills);

        permissions.add("cmp_ai_tools");
        when(skills.findPreviews(domain)).thenReturn(List.of(
                new AiSkillRepository.SkillPreview("Quiz", "Create quizzes"), new AiSkillRepository.SkillPreview("Legacy", null)));
        var preview = perform(toolRequest("ai_skill_preview", "{}"), 200);
        assertEquals(json.readTree("{\"Quiz\":\"Create quizzes\",\"Legacy\":\"\"}"), json.readTree(preview.getContentAsByteArray()));

        var skill = skill("Quiz", "Full instructions");
        String arguments = "{\"name\":\"QUIZ\"}";
        when(skills.findCatalogMatches(domain, "QUIZ", PageRequest.of(0, 2)))
                .thenReturn(List.of(skill)).thenReturn(List.of()).thenReturn(List.of(skill, skill));
        var details = perform(toolRequest("ai_skill_get_by_name", arguments), 200);
        assertEquals(json.readTree("{\"name\":\"Quiz\",\"instructions\":\"Full instructions\"}"),
                json.readTree(details.getContentAsByteArray()));
        perform(toolRequest("ai_skill_get_by_name", arguments), 404);
        perform(toolRequest("ai_skill_get_by_name", arguments), 409);
    }

    /** Catalog lookups require AI administration permission and use the server's domain and fixed result limit. */
    @Test
    void catalogMatchesArePermissionCheckedDomainScopedAndBounded() throws Exception {
        var repository = context.getBean(AssistantDefinitionRepository.class);
        when(repository.findCatalogMatches(domain, "QUIZ", "gemini", PageRequest.of(0, 2))).thenReturn(List.of(assistant));
        var skill = skill("Quiz", "Create a quiz");
        skill.setId(3L);
        when(skills.findCatalogMatches(domain, "QUIZ", PageRequest.of(0, 2))).thenReturn(List.of(skill));
        var assistantsRequest = get("/admin/rest/ai/assistant-definition/catalog-match")
                .param("name", "QUIZ").param("provider", "gemini").param("domainId", "999").param("size", "1000");
        var skillsRequest = get("/admin/rest/settings/ai-skills/catalog-match")
                .param("name", "QUIZ").param("domainId", "999").param("size", "1000");

        for (var request : List.of(assistantsRequest, skillsRequest)) {
            var failure = assertThrows(ServletException.class, () -> mvc.perform(request));
            assertInstanceOf(AccessDeniedException.class, failure.getCause());
        }
        verifyNoInteractions(repository, skills);
        permissions.add("cmp_ai_tools");
        assertEquals(7, json.readTree(perform(assistantsRequest, 200).getContentAsByteArray()).get(0).path("id").asInt());
        assertEquals(3, json.readTree(perform(skillsRequest, 200).getContentAsByteArray()).get(0).path("id").asInt());
        verify(repository).findCatalogMatches(domain, "QUIZ", "gemini", PageRequest.of(0, 2));
        verify(skills).findCatalogMatches(domain, "QUIZ", PageRequest.of(0, 2));
    }

    /** A linked skill advertises a short preview, while the loader returns full guidance and permitted direct tools. */
    @Test
    void loadsAssignedToolSchemasOnlyOnDemand() throws Exception {
        assistant.setInstructions("@skill(Quiz) @skill(Quiz)");
        permissions.addAll(Set.of("menuConfig", "modRestart"));
        permissions.remove("cmp_quiz");
        String introduction = "Quiz guidance. " + "Description. ".repeat(20);
        var skill = skill("Quiz", introduction + "@tool(configuration_add) @tool(configuration_add) @group(configuration) @tool(audit_probe_batch)");
        linkSkills(skill);
        var runtime = resolveAssistant();
        var groupTools = registry.assignedEntries(Set.of(), Set.of("configuration")).stream().map(entry -> entry.definition().name()).toList();
        var assigned = new HashSet<>(groupTools);
        assigned.addAll(List.of("ai_tools_preview", AiAssistantRuntime.LOAD_TOOLS, AiAssistantRuntime.LOAD_SKILL));
        assertEquals(assigned, runtime.tools().stream().map(AiToolDefinition::name).collect(Collectors.toSet()));
        assertTrue(runtime.hasWriteTool());
        assertEquals("skill Quiz skill Quiz", runtime.assistant().getInstructions());

        String prompt = AiToolProtocol.prepare(runtime, List.of()).instructions();
        assertTrue(prompt.contains("Quiz guidance."));
        assertFalse(prompt.contains(introduction));
        skill.setDescription("Use for quiz setup");
        var described = resolveAssistant();
        String describedPrompt = AiToolProtocol.prepare(described, List.of()).instructions();
        assertTrue(describedPrompt.contains("Use for quiz setup"));
        assertFalse(describedPrompt.contains("Quiz guidance."));
        var summaries = json.readTree(prompt.split("Assigned tool summaries:\n", 2)[1].split("\nLoader input schemas:", 2)[0]);
        var loaders = json.readTree(prompt.split("Loader input schemas:\n", 2)[1].split("\nLinked skills", 2)[0]);
        for (var summary : summaries) {
            assertEquals(Set.of("name", "description", "httpMethod", "path", "write", "version"), summary.propertyNames());
        }
        assertEquals(2, loaders.size());
        for (var loader : loaders) assertEquals(Set.of("name", "inputSchema"), loader.propertyNames());
        assertEquals(Set.of(AiAssistantRuntime.LOAD_TOOLS, AiAssistantRuntime.LOAD_SKILL), Set.copyOf(toolNames(loaders)));
        assertFalse(prompt.contains("\"encrypt\"") || prompt.contains("\"outputSchema\""));

        var details = call("ai_tools_details", "{\"names\":[\"configuration_add\",\"configuration_add\"]}", 200);
        assertEquals(1, details.size());
        var tool = runtime.tools().stream().filter(t -> t.name().equals("configuration_add")).findFirst().orElseThrow();
        assertEquals(json.valueToTree(tool.inputSchema()), details.get(0).get("inputSchema"));
        assertFalse(details.get(0).has("outputSchema"));
        var withOutput = call("ai_tools_details", "{\"names\":[\"configuration_add\"],\"includeOutputSchema\":true}", 200).get(0);
        assertEquals(json.valueToTree(tool.outputSchema()), withOutput.get("outputSchema"));
        assertEquals(tool.preview().version(), details.get(0).path("version").asText());
        var loaded = loadSkill("qUiZ");
        assertEquals("Quiz", skill.getName());
        assertEquals(Set.of("name", "version", "instructions", "tools"), loaded.propertyNames());
        assertEquals("Quiz", loaded.required("name").asText());
        assertEquals(introduction + "configuration_add configuration_add (choose an appropriate tool from: "
                + String.join(", ", groupTools) + ") [tool unavailable]", loaded.required("instructions").asText());
        String version = loaded.required("version").asText();
        assertFalse(version.isBlank());
        assertTrue(prompt.contains(version));
        assertEquals(json.valueToTree(List.of(Map.of("name", tool.name(), "description", tool.description(),
                "version", tool.version(), "write", true, "inputSchema", tool.inputSchema()))), loaded.required("tools"));
        permissions.remove("menuConfig");
        assertFalse(loadSkill("Quiz").has("tools"));

        permissions.add("cmp_quiz");
        skill.setInstructions("a".repeat(1024 * 1024 - 220) + " @tool(audit_probe_batch)");
        var large = loadSkill("Quiz");
        assertFalse(large.has("tools"));
        assertEquals(skill.getInstructions().replace("@tool(audit_probe_batch)", "audit_probe_batch"), large.required("instructions").asText());
        assertFalse(version.equals(large.required("version").asText()));
        perform(get(BASE + "/load-skill").param("name", "Unrelated").header(AiToolInputs.ASSISTANT_HEADER, "7"), 404);
        perform(get(BASE + "/load-skill").param("name", "Quiz"), 404);
    }

    /** Assistant discovery cannot expand assignments; direct administrative browsing remains permission-based. */
    @Test
    void scopesDiscoveryToTheAssistantAndRechecksPermissions() throws Exception {
        permissions.add("menuConfig");
        var details = call("ai_tools_details", "{\"names\":[\"audit_probe_batch\",\"configuration_add\",\"missing\"]}", 200);
        assertEquals(List.of("audit_probe_batch"), toolNames(details));
        verify(context.getBean(AssistantDefinitionRepository.class)).findByIdAndDomainId(7L, domain);
        var preview = call("ai_tools_preview", "{}", 200);
        var scopedRequest = adminRequest();
        scopedRequest.addHeader(AiToolInputs.ASSISTANT_HEADER, "7");
        var expectedNames = List.of("ai_tools_details", "ai_tools_preview", "audit_probe_batch");
        assertEquals(expectedNames, toolNames(preview));
        assertEquals(expectedNames, tools.preview(scopedRequest).stream().map(AiToolDefinition.Preview::name).toList());

        var administrative = perform(get(BASE + "/details").param("names", "configuration_add"), 200);
        assertEquals("configuration_add", json.readTree(administrative.getContentAsByteArray()).path("tools").get(0).path("name").asText());
        var administrativePreview = perform(get(BASE + "/preview"), 200);
        assertTrue(administrativePreview.getContentAsString().contains("configuration_add"));
        call("configuration_add", "{\"body\":{\"name\":\"test\"}}", 404);

        permissions.remove("cmp_quiz");
        assertEquals(0, call("ai_tools_details", "{\"names\":[\"audit_probe_batch\"]}", 200).size());
        assertEquals(List.of("ai_tools_details", "ai_tools_preview"),
                tools.preview(scopedRequest).stream().map(AiToolDefinition.Preview::name).toList());
        call("ai_tools_details", "{}", 400);
        perform(toolRequest("ai_tools_details", "{\"names\":[],\"names\":[\"ai_tools_details\"]}"), 400);

        assistant.setInstructions("@group(configuration) @tool(unknown)");
        var runtime = context.getBean(AiToolAuthorization.class).assistant(7L, adminRequest()).orElseThrow();
        assertTrue(runtime.hasTool("configuration_add"));
        assertTrue(runtime.assistant().getInstructions().endsWith("[tool unavailable]"));
        verifyNoInteractions(skills);
    }

    @Test
    void unavailableAssistantReturnsAnEmptyCatalogWithAtMostOneLookup() {
        for (String id : List.of("8", "invalid")) {
            var unknown = adminRequest();
            unknown.addHeader(AiToolInputs.ASSISTANT_HEADER, id);
            assertTrue(tools.preview(unknown).isEmpty(), id);
        }
        verify(context.getBean(AssistantDefinitionRepository.class)).findByIdAndDomainId(8L, domain);
    }

    @Test
    void browserRuntimeLeavesReferencesUnresolved() {
        assistant.setAction("generate_text");
        assistant.setProvider("browser");
        assistant.setInstructions("Writer: {\"sharedContext\":\"@skill(Quiz) @tool(audit_probe_batch) @group(quiz)\"}");
        var runtime = tools.runtimeMetadata(7, adminRequest());
        assertEquals(assistant.getInstructions(), runtime.instructions());
        assertEquals("", runtime.skillInstructions());
        assertTrue(runtime.tools().isEmpty());
        assertFalse(runtime.toolsEnabled());
        assertFalse(runtime.toolsWrite());
        verifyNoInteractions(skills);
    }

    private JsonNode loadSkill(String name) throws Exception {
        byte[] bytes = perform(toolRequest(AiAssistantRuntime.LOAD_SKILL, Map.of("name", name)), 200).getContentAsByteArray();
        assertTrue(bytes.length <= 1024 * 1024);
        return json.readTree(bytes);
    }

    private MockHttpServletRequestBuilder toolRequest(String tool, Map<String, ?> arguments) {
        return toolRequest(tool, json.writeValueAsString(arguments));
    }

    private MockHttpServletRequestBuilder toolRequest(String tool, String arguments) {
        return post(BASE + "/" + tool + "/call")
                .header(AiToolInputs.CHAT_HEADER, "unsaved")
                .header(AiToolInputs.ASSISTANT_HEADER, "7").contentType(MediaType.APPLICATION_JSON).content(arguments);
    }

    private JsonNode call(String tool, String arguments, int expectedStatus) throws Exception {
        var response = perform(toolRequest(tool, arguments), expectedStatus);
        String type = response.getHeader(AiToolCallFilter.TOOL_RESPONSE_HEADER);
        assertEquals(Map.of(200, "json", 207, "empty", 400, "invalid-arguments").get(expectedStatus), type);
        if (expectedStatus == 400) assertEquals("arguments.names is required.", response.getContentAsString());
        if (expectedStatus == 404) assertEquals("", response.getContentAsString());
        return expectedStatus == 200 ? json.readTree(response.getContentAsByteArray()).get("tools") : null;
    }

    @Test
    void savedWriteCanDispatchOnceAndOnlyBeforeStop(@TempDir Path root) throws Exception {
        UsersDB.getCurrentUser(session).setUserId(42);
        var chats = context.getBean(AiChatStore.class);
        var write = new AiToolProtocol.Call("audit_probe_batch", Map.of(), true);
        var servlet = new MockServletContext(root.toUri().toString());
        servlet.setAttribute("springContext", context);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS); var audit = mockStatic(Adminlog.class)) {
            constants.when(Constants::getServletContext).thenReturn(servlet);
            var scope = new AiChatStore.Scope(42, domain, CloudToolsForCore.getDomainName());
            for (boolean stopFirst : List.of(true, false)) {
                var input = new AiChatRequest(null, assistant.getId(), UUID.randomUUID().toString(), null, "Save", null);
                var turn = chats.begin(input, scope, assistant, "config");
                String id = turn.thread().getId();
                String message = turn.message().getId();
                assertTrue(chats.awaitToolResult(scope, id, message, write, 0));
                if (stopFirst) chats.stop(id, scope, false);
                var post = post(BASE + "/audit_probe_batch/call")
                        .header(AiToolInputs.ASSISTANT_HEADER, "7").contentType(MediaType.APPLICATION_JSON).content("{}");
                assertNull(perform(post, 404).getHeader(AiToolCallFilter.TOOL_RESPONSE_HEADER)); // Older tab without a chat ID.
                post.header(AiToolInputs.CHAT_HEADER, id + "/" + message);
                perform(post, stopFirst ? 404 : 207);
                assertEquals("write-claim-rejected", perform(post, 404).getHeader(AiToolCallFilter.TOOL_RESPONSE_HEADER));
                if (!stopFirst) chats.stop(id, scope, false);
                var reloaded = new AiChatStore();
                var stopped = reloaded.get(id, scope).messages().get(1);
                assertEquals(stopFirst ? "CANCELLED" : "TOOL_OUTCOME_UNKNOWN", stopped.getErrorCategory());
                assertEquals(stopFirst, stopped.getWriteOutcomes().isEmpty());
                assertEquals(!stopFirst, Boolean.FALSE.equals(stopped.getRetryable()));
                if (stopFirst) {
                    assertNull(stopped.getPendingToolCall());
                    assertFalse(stopped.isToolWriteIssued());
                    assertFalse(reloaded.claimPendingWrite(scope, id, message, assistant.getId(), write));
                    var retry = new AiChatRequest(id, assistant.getId(), UUID.randomUUID().toString(), 1L, "Save", message);
                    assertEquals(turn.question().getId(), chats.begin(retry, scope, assistant, "config").question().getId());
                }
            }
            audit.verify(() -> Adminlog.add(Adminlog.TYPE_QUIZ, "UPDATE:\nid: 11", 11, -1), times(1));
        }
    }

    @Test
    void auditAttributesEveryWriteAndReportsOnlyDispatchedToolCalls() throws Exception {
        var previous = SetCharacterEncodingFilter.getCurrentRequestBean();
        var request = new RequestBean();
        request.setUserId(42);
        request.setRemoteIP("127.0.0.1");
        request.setUrl("/admin/rest/probe/batch");
        request.setQueryString("value=private-query");
        request.setSpringContext(context);
        SetCharacterEncodingFilter.setCurrentRequestBean(request);
        try (var pool = mockStatic(DBPool.class); var notifications = mockStatic(AdminlogNotifyManager.class)) {
            var connection = mock(Connection.class);
            var statement = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(connection);
            when(connection.prepareStatement(anyString())).thenReturn(statement);

            call("audit_probe_batch", "{}", 207);
            assertFalse(request.getAuditValues(false).containsKey("AI tool"));
            assertEquals("value=private-query", request.getQueryString());
            call("ai_tools_preview", "{}", 200);
            perform(post(BASE + "/ai_tools_preview/call").contentType(MediaType.APPLICATION_JSON).content("{}"), 200);
            perform(post("/admin/rest/probe/batch").header(AiToolInputs.ASSISTANT_HEADER, "7"), 207);

            var descriptions = ArgumentCaptor.forClass(String.class);
            verify(statement, times(7)).setString(eq(6), descriptions.capture());
            var rows = descriptions.getAllValues();
            String source = "AI tool: audit_probe_batch via assistant Quiz editor (#7)\nEndpoint: POST /admin/rest/probe/batch";
            assertTrue(rows.get(0).startsWith("UPDATE:\nid: 11\n" + source));
            assertTrue(rows.get(1).startsWith("DELETE:\nid: 12\n" + source));
            assertTrue(rows.get(2).startsWith("Tool call (HTTP 207)\n" + source));
            assertTrue(rows.get(3).startsWith("Tool call (HTTP 200)\nAI tool: ai_tools_preview via assistant Quiz editor (#7)"));
            assertTrue(rows.get(4).contains("AI tool: ai_tools_preview (manual call)"));
            assertTrue(rows.subList(2, 5).stream().noneMatch(value -> value.contains("private-query")));
            assertFalse(rows.get(5).contains("AI tool:"));
            assertFalse(rows.get(6).contains("AI tool:"));
            verify(statement, times(3)).setInt(1, Adminlog.TYPE_AI);
            verify(statement, times(4)).setInt(1, Adminlog.TYPE_QUIZ);
            verify(statement, times(7)).setInt(2, 42);
        } finally {
            SetCharacterEncodingFilter.setCurrentRequestBean(previous);
        }
    }

    private void assertFeedback(Map<String, Object> schema, Object input, String expected) {
        assertEquals(expected, assertThrows(IllegalArgumentException.class, () -> AiToolArgumentValidator.validate(schema, input)).getMessage());
    }

    @Test
    void correctionsExcludeUntrustedPropertyNamesAndValues() {
        var details = registry.lookup("ai_tools_details").definition().inputSchema();
        assertFeedback(details, Map.of("names", List.of(), "secret", true), "arguments contains an unknown field. Allowed fields are [names, includeOutputSchema].");
        var number = Map.of("minimum", 1);
        var dynamic = Map.<String, Object>of("patternProperties", Map.of("^search", number), "additionalProperties", number);
        for (String key : List.of("search secret", "secret")) assertFeedback(dynamic, Map.of(key, -12345), "arguments.* must be at least 1.");
    }

}
