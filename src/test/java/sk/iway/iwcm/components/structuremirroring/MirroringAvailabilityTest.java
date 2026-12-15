package sk.iway.iwcm.components.structuremirroring;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.clone_structure.CloneStructureService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.events.WebjetEventType;
import sk.iway.iwcm.users.UsersDB;

/** Covers the license boundary between persistent mirroring and a one-time structure clone. */
class MirroringAvailabilityTest {

    @Test
    void configuredRootsRequireTheMirroringModule() {
        GroupDetails root = new GroupDetails();
        root.setGroupId(10);
        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getParentGroups(11, true)).thenReturn(List.of(root));
        Modules modules = mock(Modules.class);
        try (var registry = mockStatic(Modules.class);
                var constants = mockStatic(Constants.class);
                var groupAccess = mockStatic(GroupsDB.class);
                var docAccess = mockStatic(DocDB.class)) {
            registry.when(Modules::getInstance).thenReturn(modules);
            constants.when(() -> Constants.getString("structureMirroringConfig")).thenReturn("10,20");
            groupAccess.when(GroupsDB::getInstance).thenReturn(groups);

            DocDetails doc = new DocDetails();
            doc.setGroupId(11);
            doc.setSyncId(77);
            assertFalse(MirroringService.isEnabled(11));
            assertNull(MirroringService.getRootIds(10));
            MirroringService.checkRootGroupsConfig();
            new DocMirroringServiceV9().handleDocSave(doc, WebjetEventType.AFTER_SAVE);
            new GroupMirroringServiceV9().handleGroupSave(root, WebjetEventType.AFTER_SAVE, null);
            DocMirroringServiceV9.handleMultigroupMapping(doc, List.of(12), false, null);
            assertTrue(DocMirroringServiceV9.getDeletedDocBySyncId(77, 12).isEmpty());
            assertTrue(GroupMirroringServiceV9.getDeletedGroupsBySyncId(77, 10).isEmpty());
            assertTrue(DocMirroringServiceV9.getOtherLanguages(doc).isEmpty());
            assertTrue(DocMirroringServiceV9.getHrefLang(doc, null).isEmpty());
            groupAccess.verifyNoInteractions();
            docAccess.verifyNoInteractions();

            when(modules.isAvailable("cmp_mirroring")).thenReturn(true);
            assertTrue(MirroringService.isEnabled(11));
            assertFalse(MirroringService.isEnabled(30));
            assertArrayEquals(new int[]{10, 20}, Arrays.stream(MirroringService.getRootIds(10)).sorted().toArray());
        }
    }

    @ParameterizedTest
    @CsvSource({"false, true, false", "true, false, false", "true, true, true", "false, true, true", "true, false, true"})
    void clonesFolderOnlyWhenRequestedMirroringIsAllowed(boolean licensed, boolean permitted, boolean keepMirroring) throws Exception {
        GroupsDB groups = mock(GroupsDB.class);
        Identity user = mock(Identity.class);
        when(user.isEnabledItem("cmp_mirroring")).thenReturn(permitted);
        var request = new MockHttpServletRequest();
        try (var spring = new AnnotationConfigApplicationContext(SaveListener.class);
                var registry = mockStatic(Modules.class);
                var constants = mockStatic(Constants.class);
                var domain = mockStatic(CloudToolsForCore.class);
                var users = mockStatic(UsersDB.class);
                var context = mockStatic(SetCharacterEncodingFilter.class);
                var groupAccess = mockStatic(GroupsDB.class);
                var docAccess = mockStatic(DocDB.class);
                var translations = mockStatic(Prop.class);
                var queries = mockConstruction(SimpleQuery.class);
                var mirrorLookups = mockConstruction(ComplexQuery.class);
                var config = mockStatic(ConfDB.class)) {
            Modules modules = mock(Modules.class);
            registry.when(Modules::getInstance).thenReturn(modules);
            when(modules.isAvailable("cmp_mirroring")).thenReturn(licensed);
            constants.when(() -> Constants.getString("structureMirroringConfig")).thenReturn("10,30:old");
            domain.when(CloudToolsForCore::getDomainName).thenReturn("example.test");
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            Prop prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance(request)).thenReturn(prop);
            translations.when(Prop::getInstance).thenReturn(prop);
            when(prop.getText("editor.dir.new_dir")).thenReturn("New folder");
            RequestBean requestBean = new RequestBean();
            requestBean.setSpringContext(spring);
            context.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(requestBean);
            context.when(() -> SetCharacterEncodingFilter.selectEncoding(request)).thenReturn("UTF-8");
            groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
            groupAccess.when(() -> GroupsDB.sanitizeGroupName("News", false)).thenCallRealMethod();
            docAccess.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            groupAccess.when(() -> GroupsDB.isGroupEditable(user, 10)).thenReturn(true);
            groupAccess.when(() -> GroupsDB.isGroupEditable(user, 20)).thenReturn(true);
            GroupDetails source = new GroupDetails();
            source.setGroupId(10);
            GroupDetails destination = new GroupDetails();
            destination.setGroupId(20);
            destination.setSyncId(88);
            destination.setLng("sk");
            GroupDetails child = new GroupDetails();
            child.setGroupId(11);
            child.setParentGroupId(10);
            child.setGroupName("News");
            child.setLng("sk");
            child.setSyncId(77);
            GroupDetails copy = new GroupDetails();
            when(groups.getGroup(10)).thenReturn(source);
            when(groups.getGroup(20)).thenReturn(destination);
            when(groups.getParentGroups(11, true)).thenReturn(List.of(source, child));
            when(groups.getParentGroups(20, true)).thenReturn(List.of(destination));
            when(groups.getNewGroupDetails("News", 20)).thenReturn(copy);
            when(groups.getGroupsTree(10, true, true)).thenAnswer(call -> {
                assertTrue(MirroringService.isCloneAction());
                assertArrayEquals(new int[]{10, 20}, MirroringService.getRootIds(10));
                assertEquals(keepMirroring ? "10,30,20:old" : "10,20:example.test", RequestBean.getAttribute("structureMirroringConfig"));
                if (!keepMirroring) assertNull(MirroringService.getRootIds(30));
                return List.of(child);
            }).thenReturn(List.of());

            var response = new MockHttpServletResponse();
            CloneStructureService.cloneStructure(10, 20, keepMirroring, false, request, response);

            if (keepMirroring && (!licensed || !permitted)) {
                assertEquals(403, response.getStatus());
                verify(groups, never()).getGroupsTree(anyInt(), anyBoolean(), anyBoolean());
                assertTrue(queries.constructed().isEmpty());
                config.verifyNoInteractions();
                return;
            }

            verify(groups).setGroup(copy, false);
            assertEquals(20, copy.getParentGroupId());
            assertEquals(child.getSyncId(), copy.getSyncId());
            assertFalse(MirroringService.isCloneAction());
            if (keepMirroring) {
                config.verify(() -> ConfDB.setName("structureMirroringConfig", "10,30,20:old"));
            } else {
                verify(groups, times(2)).getGroupsTree(10, true, true);
                verify(groups).getGroupsTree(20, true, true);
                assertNull(MirroringService.getRootIds(20));
                config.verifyNoInteractions();
            }
        }
    }
}
