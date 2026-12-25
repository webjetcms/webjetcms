package sk.iway.iwcm.system.datatable.settings.customfields.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.enumerations.model.EnumerationDataBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeRepository;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.doc.TemplatesGroupBean;
import sk.iway.iwcm.doc.TemplatesGroupDB;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsEntity;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsRepository;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsSearchDto;

/** Covers the effective field configuration shared by the editor and server validation. */
class CustomFieldsLookupTest {

    @Test
    void appliesAllRestrictionsBeforeResolvingPriorityAndRequiredFields() {
        var page = new DocDetails();
        page.setDocId(42);
        page.setTempId(7);
        var context = new CustomFieldsSearchDto(page);
        var templates = mock(TemplatesDB.class);
        when(templates.getTemplate(7)).thenReturn(template(7, 3));
        when(templates.getTemplate(8)).thenReturn(template(8, 3));
        when(templates.getTemplate(9)).thenReturn(template(9, 4));
        var groups = mock(TemplatesGroupDB.class);
        when(groups.getByIdCached(3L)).thenReturn(new TemplatesGroupBean());
        when(groups.getByIdCached(4L)).thenReturn(new TemplatesGroupBean());

        var global = rule("A", false);
        var installation = rule("A", true);
        installation.setInstallName("shop");
        var specificPage = rule("A", false);
        specificPage.setEntityId(42L);
        var group = templateRule(null, 3L, false);
        var groupInShop = templateRule(null, 3L, true);
        groupInShop.setInstallName("shop");
        var specificTemplate = templateRule(7L, null, false);
        var otherPage = templateRule(7L, null, true);
        otherPage.setEntityId(43L);
        var invalidCombination = templateRule(7L, 3L, true);
        var repository = mock(CustomFieldsRepository.class);
        when(repository.findAllCandidates(DocDetails.class.getName(), 42L, 5)).thenReturn(List.of(
            otherPage, invalidCombination, groupInShop, specificTemplate, group, specificPage, installation, global));

        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var constants = mockStatic(Constants.class);
                var cloud = mockStatic(CloudToolsForCore.class);
                var templateDb = mockStatic(TemplatesDB.class);
                var groupDb = mockStatic(TemplatesGroupDB.class)) {
            tools.when(() -> Tools.getSpringBean("customFieldsRepository", CustomFieldsRepository.class)).thenReturn(repository);
            constants.when(Constants::getInstallName).thenReturn("SHOP");
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(5);
            templateDb.when(TemplatesDB::getInstance).thenReturn(templates);
            groupDb.when(TemplatesGroupDB::getInstance).thenReturn(groups);

            assertEquals(List.of(specificTemplate), CustomFieldsService.getCustomFields(context));
            verify(templates).getTemplate(7);
            assertEquals(List.of(), CustomFieldsService.getRequiredFieldsAlphabets(context));
            var sameGroup = new CustomFieldsSearchDto(TemplateDetails.class.getName(), 8);
            assertEquals(List.of(groupInShop), CustomFieldsService.getCustomFields(context, sameGroup));
            assertEquals(List.of('A'), CustomFieldsService.getRequiredFieldsAlphabets(context, sameGroup));
            var differentGroup = new CustomFieldsSearchDto(TemplateDetails.class.getName(), 9);
            assertEquals(List.of(specificPage), CustomFieldsService.getCustomFields(context, differentGroup));
            constants.when(Constants::getInstallName).thenReturn("another");
            assertEquals(List.of(group), CustomFieldsService.getCustomFields(context, sameGroup));
        }
    }

    @Test
    void ignoresDeletedGroupButKeepsRulesForTheTemplate() {
        var context = new CustomFieldsSearchDto(DocDetails.class.getName(), 42L);
        context.setBonusParam(7);
        var templates = mock(TemplatesDB.class);
        when(templates.getTemplate(7)).thenReturn(template(7, 3));
        var groups = mock(TemplatesGroupDB.class);
        when(groups.getByIdCached(3L)).thenReturn(null);

        var global = rule("A", false);
        var deletedGroup = templateRule(null, 3L, true);
        var specificTemplate = templateRule(7L, null, true);
        specificTemplate.setAlphabet("B");
        var repository = mock(CustomFieldsRepository.class);
        when(repository.findAllCandidates(DocDetails.class.getName(), 42L, 5))
            .thenReturn(List.of(global, deletedGroup, specificTemplate));

        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var constants = mockStatic(Constants.class);
                var cloud = mockStatic(CloudToolsForCore.class);
                var templateDb = mockStatic(TemplatesDB.class);
                var groupDb = mockStatic(TemplatesGroupDB.class)) {
            tools.when(() -> Tools.getSpringBean("customFieldsRepository", CustomFieldsRepository.class)).thenReturn(repository);
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(5);
            templateDb.when(TemplatesDB::getInstance).thenReturn(templates);
            groupDb.when(TemplatesGroupDB::getInstance).thenReturn(groups);

            assertEquals(List.of(global, specificTemplate), CustomFieldsService.getCustomFields(context));
            assertEquals(List.of('B'), CustomFieldsService.getRequiredFieldsAlphabets(context));
        }
    }

    @Test
    void ignoresTemplateRulesWithoutAnAvailableTemplate() {
        var context = new CustomFieldsSearchDto(DocDetails.class.getName(), 42L);
        var global = rule("A", true);
        var anyTemplate = templateRule(null, null, false);
        var missingTemplate = templateRule(7L, null, false);
        var templates = mock(TemplatesDB.class);
        var repository = mock(CustomFieldsRepository.class);
        when(repository.findAllCandidates(DocDetails.class.getName(), 42L, 5)).thenReturn(List.of(global, anyTemplate, missingTemplate));

        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var constants = mockStatic(Constants.class);
                var cloud = mockStatic(CloudToolsForCore.class);
                var templateDb = mockStatic(TemplatesDB.class)) {
            tools.when(() -> Tools.getSpringBean("customFieldsRepository", CustomFieldsRepository.class)).thenReturn(repository);
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(5);
            templateDb.when(TemplatesDB::getInstance).thenReturn(templates);

            assertEquals(List.of(global), CustomFieldsService.getCustomFields(context));
            context.setBonusParam(7);
            assertEquals(List.of(global), CustomFieldsService.getCustomFields(context));
            for (long id : List.of(-1L, 7L, Long.MAX_VALUE)) {
                var explicit = new CustomFieldsSearchDto(TemplateDetails.class.getName(), id);
                assertEquals(List.of(global), CustomFieldsService.getCustomFields(context, explicit));
            }
        }
    }

    @Test
    void validatesOnlyNamedStringsOfTheSelectedEnumerationType() {
        String className = EnumerationDataBean.class.getName();
        var context = new CustomFieldsSearchDto(className, 42L);
        var global = rule("A", true);
        global.setClassName(className);
        global.setLabel("Hidden in this type");
        var installation = rule("B", true);
        installation.setClassName(className);
        installation.setInstallName("shop");
        var repository = mock(CustomFieldsRepository.class);
        when(repository.findAllCandidates(className, 42L, 17)).thenReturn(List.of(global, installation));
        var parent = new EnumerationTypeBean();
        parent.setString2Name("Visible");
        var types = mock(EnumerationTypeRepository.class);
        when(types.getNonHiddenByEnumId(42, false)).thenReturn(parent);

        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var constants = mockStatic(Constants.class)) {
            tools.when(() -> Tools.getSpringBean("customFieldsRepository", CustomFieldsRepository.class)).thenReturn(repository);
            tools.when(() -> Tools.getSpringBean("enumerationTypeRepository", EnumerationTypeRepository.class)).thenReturn(types);
            constants.when(() -> Constants.getInt("domainIdCommon")).thenReturn(17);
            constants.when(Constants::getInstallName).thenReturn("shop");

            assertEquals(List.of('B'), CustomFieldsService.getRequiredFieldsAlphabets(context));
            verify(types).getNonHiddenByEnumId(42, false);
        }
    }

    private static TemplateDetails template(int id, int groupId) {
        var template = new TemplateDetails();
        template.setTempId(id);
        template.setTemplatesGroupId(groupId);
        return template;
    }

    private static CustomFieldsEntity templateRule(Long templateId, Long groupId, boolean required) {
        var field = rule("A", required);
        field.setBonusClassName(TemplateDetails.class.getName());
        field.setBonusEntityId(templateId);
        field.setTemplatesGroupId(groupId);
        return field;
    }

    private static CustomFieldsEntity rule(String alphabet, boolean required) {
        var field = new CustomFieldsEntity();
        field.setClassName(DocDetails.class.getName());
        field.setAlphabet(alphabet);
        field.setType("text");
        field.setRequired(required);
        return field;
    }
}
