package sk.iway.iwcm.system.datatable.settings.customfields.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.validation.BeanPropertyBindingResult;

import jakarta.validation.ConstraintViolationException;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.enumerations.model.EnumerationDataBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeRepository;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsEntity;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsRepository;
import sk.iway.iwcm.system.datatable.settings.fields.rest.FieldsSettingsService;
import sk.iway.iwcm.system.multidomain.DomainIdScopeResolver;
import sk.iway.iwcm.system.spring.DatatableExceptionHandlerV2;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Exercises partial requests before validation, import lookup and merging with stored rules. */
class CustomFieldsRestControllerTest {
    private final CustomFieldsRepository repository = mock(CustomFieldsRepository.class);
    private final EnumerationTypeRepository types = mock(EnumerationTypeRepository.class);
    private final CustomFieldsService service = new CustomFieldsService(repository, types, null);
    private final CustomFieldsRestController controller = spy(new CustomFieldsRestController(repository, service, null));
    private final JsonMapper mapper = JsonMapper.builder().build();

    @AfterEach
    void clearThreadData() {
        ReflectionTestUtils.invokeMethod(controller, "clearThreadData");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void checksForCollisionsBetweenMergedRowsBeforeBulkSave(boolean collide) {
        var request = new MockHttpServletRequest();
        var target = new DatatableRequest<Long, CustomFieldsEntity>();
        var prop = mock(Prop.class);
        doReturn(prop).when(controller).getProp();
        when(prop.getText("settings.custom-fields.duplicity-err")).thenReturn("Duplicate");
        when(repository.findFirstByIdAndDomainId(1L, 1)).thenReturn(Optional.of(rule(1L, "one")));
        when(repository.findFirstByIdAndDomainId(2L, 1)).thenReturn(Optional.of(rule(2L, "two")));
        var first = new CustomFieldsEntity();
        first.setInstallName(" Shop ");
        var second = new CustomFieldsEntity();
        second.setInstallName(collide ? "SHOP" : "another");
        target.setAction("edit");
        target.setData(Map.of(1L, first, 2L, second));

        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var cloud = mockStatic(CloudToolsForCore.class)) {
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(1);
            tools.when(() -> Tools.getSpringBean("fieldsSettingsService", FieldsSettingsService.class)).thenReturn(null);
            var errors = new BeanPropertyBindingResult(target, "datatableRequest");
            target.setErrorField(first);
            controller.validateEditor(request, target, null, errors, 1L, first);
            assertFalse(errors.hasErrors());
            target.setErrorField(second);
            controller.validateEditor(request, target, null, errors, 2L, second);
            assertEquals(collide, errors.hasFieldErrors("errorField.alphabet"));
        }
    }

    @Test
    void distinguishesClearedIdsFromOmittedIds() {
        var stored = rule(1L, "");
        stored.setBonusEntityId(25L);
        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
            tools.when(() -> Tools.getSpringBean("fieldsSettingsService", FieldsSettingsService.class)).thenReturn(null);
            controller.copyEntityIntoOriginal(mapper.readValue("{\"tooltip\":\"edited\"}", CustomFieldsEntity.class), stored);
            assertEquals(42L, stored.getEntityId());
            assertEquals(25L, stored.getBonusEntityId());
            controller.copyEntityIntoOriginal(mapper.readValue("{\"entityId\":null,\"bonusEntityId\":\"\"}", CustomFieldsEntity.class), stored);
            assertEquals(0L, stored.getEntityId());
            assertEquals(0L, stored.getBonusEntityId());
        }
    }

    @Test
    void partialImportConvertsOnlyTheMergedRowAndPreservesEmptyRestrictions() {
        var stored = rule(1L, "old");
        stored.setTemplatesGroupId(8L);
        var submitted = mapper.readValue("{\"id\":1,\"entityId\":null,\"installName\":\"NEW\"}", CustomFieldsEntity.class);
        ReflectionTestUtils.invokeMethod(controller, "setImporting", true);
        ReflectionTestUtils.invokeMethod(controller, "setImportedColumns", Set.of("id", "entityId", "installName", "templatesGroupId"));

        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
            tools.when(() -> Tools.getSpringBean("fieldsSettingsService", FieldsSettingsService.class)).thenReturn(null);
            assertEquals(1L, controller.processToEntity(submitted, ProcessItemAction.EDIT).getId());
            controller.copyEntityIntoOriginal(submitted, stored);
            assertEquals("text", controller.processToEntity(stored, ProcessItemAction.EDIT).getValue());
            assertEquals("new", stored.getInstallName());
            assertEquals(8L, stored.getTemplatesGroupId());
            assertEquals(42L, stored.getEntityId());

            var clearGroup = mapper.readValue("{\"id\":1,\"templatesGroupId\":0}", CustomFieldsEntity.class);
            controller.copyEntityIntoOriginal(clearGroup, stored);
            assertEquals(0L, stored.getTemplatesGroupId());
        }
    }

    /** SheetJS skips the blank second row, so the first submitted record belongs to Excel row 3. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void reportsConflictingDependenciesAfterMergingImportedRow(boolean skipWrongData) throws Exception {
        var batch = mapper.readValue("""
            {"action":"edit","importMode":"update","updateByColumn":"id","dztotalchunkcount":1,
             "importedColumns":["id","bonusEntityId"],"data":{"0":{"__rowNum__":2,"id":1,"bonusEntityId":25}}}
            """, new TypeReference<DatatableRequest<Long, CustomFieldsEntity>>() {});
        batch.setSkipWrongData(skipWrongData);
        var request = new MockHttpServletRequest("POST", "/admin/rest/custom-fields/editor");
        controller.setRequest(request);
        var stored = rule(1L, "");
        stored.setTemplatesGroupId(8L);
        doReturn(List.of(stored)).when(controller).findItemBy("id", batch.getData().get(0L));
        doReturn(stored).when(controller).getOneItem(1L);
        var prop = mock(Prop.class);
        doReturn(prop).when(controller).getProp();
        when(prop.getText("settings.custom-fields.templatesGroupId.exclusive")).thenReturn("Conflicting template");
        when(prop.getText(eq("datatable.error.importRow"), anyString(), anyString()))
            .thenAnswer(call -> "Row " + call.getArgument(1) + ": " + call.getArgument(2));
        ReflectionTestUtils.invokeMethod(controller, "setImporting", true);
        doReturn(Set.of()).when(controller).getInvalidImportedRows();
        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var cloud = mockStatic(CloudToolsForCore.class);
                var events = mockStatic(WebjetEventPublisher.class);
                var props = mockStatic(Prop.class)) {
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(1);
            props.when(Prop::getInstance).thenReturn(prop);
            tools.when(() -> Tools.getSpringBean("fieldsSettingsService", FieldsSettingsService.class)).thenReturn(null);
            if (skipWrongData) {
                var response = controller.handleEditor(request, batch).getBody();
                assertEquals("Row 3: Conflicting template<br> <br>", response.getNotify().get(0).getText());
            } else {
                var error = assertThrows(ConstraintViolationException.class, () -> controller.handleEditor(request, batch));
                var response = new DatatableExceptionHandlerV2().handleException(error).getBody();
                assertEquals("Row 3: Conflicting template", response.getError());
            }
        }
    }

    @Test
    void reportsConflictingDependenciesWithoutRowOnDirectInsert() {
        var prop = mock(Prop.class);
        doReturn(prop).when(controller).getProp();
        when(prop.getText("settings.custom-fields.templatesGroupId.exclusive")).thenReturn("Conflicting template");
        var field = rule(null, "");
        field.setTemplatesGroupId(8L);
        field.setBonusEntityId(25L);
        var error = assertThrowsExactly(RuntimeException.class, () -> controller.insertItem(field));
        assertEquals("Conflicting template", error.getMessage());
    }

    @Test
    void allowsEditingExistingInstallationRuleWhenEnumerationStringLosesItsName() {
        var stored = rule(1L, "shop");
        stored.setClassName(EnumerationDataBean.class.getName());
        stored.setDomainId(DomainIdScopeResolver.getCommonDomainId());
        stored.setBonusClassName("");
        when(repository.findById(1L)).thenReturn(Optional.of(stored));
        when(types.findById(42L)).thenReturn(Optional.of(new EnumerationTypeBean()));
        var target = new DatatableRequest<Long, CustomFieldsEntity>();
        target.setErrorField(stored);
        var errors = new BeanPropertyBindingResult(target, "datatableRequest");
        var prop = mock(Prop.class);

        assertTrue(service.validateSpecificClass(stored, "edit", errors, 1L, prop));
        assertFalse(service.validateSpecificClass(stored, "create", errors, -1L, prop));
        assertTrue(errors.hasFieldErrors("errorField.alphabet"));
    }

    @Test
    void rejectsUnsupportedEnumerationStringOnDirectInsert() {
        var prop = mock(Prop.class);
        doReturn(prop).when(controller).getProp();
        when(prop.getText("enum_type.string_field_type.invalid_error")).thenReturn("Invalid string");
        var field = rule(null, "");
        field.setClassName(EnumerationDataBean.class.getName());
        field.setAlphabet("Z");
        var error = assertThrows(IllegalArgumentException.class, () -> controller.insertItem(field));
        assertEquals("Invalid string", error.getMessage());
    }

    private CustomFieldsEntity rule(Long id, String installation) {
        var field = new CustomFieldsEntity();
        field.setId(id);
        field.setClassName(DocDetails.class.getName());
        field.setAlphabet("A");
        field.setType("text");
        field.setEntityId(42L);
        field.setBonusClassName(TemplateDetails.class.getName());
        field.setInstallName(installation);
        field.setDomainId(1);
        return field;
    }
}
