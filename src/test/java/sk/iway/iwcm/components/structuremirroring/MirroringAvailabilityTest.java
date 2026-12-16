package sk.iway.iwcm.components.structuremirroring;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PkeyGenerator;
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
    void languageSwitcherUsesConfiguredRootBelowStaleAncestor() {
        GroupDetails stale = new GroupDetails();
        stale.setGroupId(1);
        stale.setSyncId(41);
        GroupDetails root = new GroupDetails();
        root.setGroupId(10);
        root.setSyncId(42);
        GroupDetails peer = new GroupDetails();
        peer.setDefaultDocId(200);
        DocDetails page = new DocDetails();
        page.setGroupId(10);
        DocDetails homepage = new DocDetails();
        homepage.setDocId(200);
        homepage.setAvailable(true);

        try (var groupAccess = mockStatic(GroupsDB.class);
                var docAccess = mockStatic(DocDB.class);
                var mapping = mockStatic(MirroringService.class)) {
            GroupsDB groups = mock(GroupsDB.class);
            groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
            when(groups.getParentGroups(10, true)).thenReturn(List.of(root, stale));
            when(groups.getGroup(20)).thenReturn(peer);
            DocDB docs = mock(DocDB.class);
            docAccess.when(DocDB::getInstance).thenReturn(docs);
            when(docs.getBasicDocDetails(200, false)).thenReturn(homepage);
            when(docs.getDocLink(200, homepage.getExternalLink(), null)).thenReturn("/en/");
            mapping.when(MirroringService::hasMapping).thenReturn(true);
            mapping.when(() -> MirroringService.getRootIds(10)).thenReturn(new int[]{10, 20});

            var languages = DocMirroringServiceV9.getOtherLanguages(page);
            assertEquals(1, languages.size());
            assertEquals("/en/", languages.get(0).getValue());
        }
    }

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
    @CsvSource({
        "false, true, false, 0, false",
        "true, false, false, 0, false",
        "true, false, false, 66, false",
        "true, true, true, 66, false",
        "false, true, true, 0, false",
        "true, false, true, 0, false",
        "true, true, false, 0, true"
    })
    void clonesFolderOnlyWhenRequestedMirroringIsAllowed(boolean licensed, boolean permitted, boolean keepMirroring, int sourceSyncId, boolean failCleanup) throws Exception {
        GroupsDB groups = mock(GroupsDB.class);
        Identity user = mock(Identity.class);
        when(user.isEnabledItem("cmp_mirroring")).thenReturn(permitted);
        var request = new MockHttpServletRequest();
        List<String> cleanupUpdates = new ArrayList<>();
        try (var spring = new AnnotationConfigApplicationContext(SaveListener.class);
                var registry = mockStatic(Modules.class);
                var constants = mockStatic(Constants.class);
                var domain = mockStatic(CloudToolsForCore.class);
                var users = mockStatic(UsersDB.class);
                var context = mockStatic(SetCharacterEncodingFilter.class);
                var groupAccess = mockStatic(GroupsDB.class);
                var docAccess = mockStatic(DocDB.class);
                var translations = mockStatic(Prop.class);
                var keys = mockStatic(PkeyGenerator.class);
                var queries = mockConstruction(SimpleQuery.class, (query, construction) -> {
                    when(query.forInt("SELECT sync_id FROM groups WHERE group_id=?", 10)).thenReturn(sourceSyncId);
                    doAnswer(call -> {
                        cleanupUpdates.add(call.getArgument(0));
                        if (failCleanup && cleanupUpdates.size() == 1) throw new IllegalStateException("Batch failed");
                        return null;
                    }).when(query).execute(contains("SET sync_id=0"));
                });
                var mirrorLookups = mockConstruction(ComplexQuery.class);
                var config = mockStatic(ConfDB.class)) {
            Modules modules = mock(Modules.class);
            registry.when(Modules::getInstance).thenReturn(modules);
            when(modules.isAvailable("cmp_mirroring")).thenReturn(licensed);
            constants.when(() -> Constants.getString("structureMirroringConfig")).thenReturn("10,30:old");
            if (failCleanup) constants.when(() -> Constants.getInt("dbInClauseMaxItems")).thenReturn(2);
            domain.when(CloudToolsForCore::getDomainName).thenReturn("example.test");
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            Prop prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance(request)).thenReturn(prop);
            translations.when(Prop::getInstance).thenReturn(prop);
            when(prop.getText("editor.dir.new_dir")).thenReturn("New folder");
            when(prop.getText("components.clone-structure.cleanup-incomplete")).thenReturn("Incomplete cleanup");
            RequestBean requestBean = new RequestBean();
            requestBean.setSpringContext(spring);
            context.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(requestBean);
            context.when(() -> SetCharacterEncodingFilter.selectEncoding(request)).thenReturn("UTF-8");
            groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
            groupAccess.when(() -> GroupsDB.sanitizeGroupName("News", false)).thenCallRealMethod();
            DocDB docs = mock(DocDB.class);
            docAccess.when(DocDB::getInstance).thenReturn(docs);
            groupAccess.when(() -> GroupsDB.isGroupEditable(user, 10)).thenReturn(true);
            groupAccess.when(() -> GroupsDB.isGroupEditable(user, 20)).thenReturn(true);
            keys.when(() -> PkeyGenerator.getNextValue("structuremirroring")).thenReturn(77, 78, 79);
            GroupDetails source = new GroupDetails();
            source.setGroupId(10);
            source.setSyncId(sourceSyncId);
            GroupDetails destination = new GroupDetails();
            destination.setGroupId(20);
            if (keepMirroring) destination.setSyncId(88);
            destination.setLng("sk");
            GroupDetails child = new GroupDetails();
            child.setGroupId(11);
            child.setParentGroupId(10);
            child.setGroupName("News");
            child.setLng("sk");
            DocDetails page = new DocDetails();
            page.setDocId(12);
            page.setGroupId(11);
            DocDetails linkedPage = new DocDetails();
            linkedPage.setDocId(13);
            linkedPage.setGroupId(11);
            linkedPage.setSyncId(99);
            when(docs.getDocByGroup(11, DocDB.ORDER_ID, true, -1, -1, false, false))
                .thenReturn(sourceSyncId > 0 ? List.of(page, linkedPage) : List.of(page));
            GroupDetails copy = new GroupDetails();
            when(groups.getGroup(10)).thenReturn(source);
            when(groups.getGroup(20)).thenReturn(destination);
            when(groups.getParentGroups(11, true)).thenReturn(List.of(source, child));
            when(groups.getParentGroups(20, true)).thenReturn(List.of(destination));
            when(groups.getNewGroupDetails("News", 20)).thenReturn(copy);
            when(groups.getGroupsTree(10, true, true)).thenAnswer(call -> {
                if (MirroringService.isCloneAction()) {
                    assertArrayEquals(new int[]{10, 20}, MirroringService.getRootIds(10));
                    assertEquals(keepMirroring ? "10,30,20:old" : "10,20:example.test", RequestBean.getAttribute("structureMirroringConfig"));
                    if (!keepMirroring) assertNull(MirroringService.getRootIds(30));
                }
                return List.of(source, child);
            });
            GroupDetails copiedFolder = new GroupDetails();
            copiedFolder.setGroupId(21);
            GroupDetails copiedSubfolder = new GroupDetails();
            copiedSubfolder.setGroupId(22);
            when(groups.getGroupsTree(20, true, true)).thenReturn(List.of(destination))
                .thenReturn(List.of(destination, copiedFolder, copiedSubfolder));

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
            assertEquals(failCleanup, response.getContentAsString().contains("Incomplete cleanup"));
            if (keepMirroring) {
                verify(groups, never()).getGroupsTree(20, true, true);
                assertTrue(cleanupUpdates.isEmpty());
                config.verify(() -> ConfDB.setName("structureMirroringConfig", "10,30,20:old"));
            } else {
                List<String> conditions;
                if (failCleanup) {
                    conditions = List.of(
                        DB.getInCondition("group_id", "10,11") + " AND " + DB.getInCondition("sync_id", "77,78"),
                        DB.getInCondition("group_id", "11") + " AND " + DB.getInCondition("sync_id", "79"),
                        DB.getInCondition("group_id", "20,21"), DB.getInCondition("group_id", "22"));
                } else {
                    String sourceCondition = DB.getInCondition("group_id", sourceSyncId > 0 ? "11" : "10,11") + " AND "
                        + DB.getInCondition("sync_id", sourceSyncId > 0 ? "77,78" : "77,78,79");
                    conditions = List.of(sourceCondition, DB.getInCondition("group_id", "20,21,22"));
                }
                List<String> expectedUpdates = new ArrayList<>();
                for (String condition : conditions) {
                    expectedUpdates.add("UPDATE groups SET sync_id=0 WHERE " + condition);
                    expectedUpdates.add("UPDATE documents SET sync_id=0 WHERE " + condition);
                }
                assertEquals(expectedUpdates, cleanupUpdates);
                docAccess.verify(() -> DocDB.getInstance(true));
                groupAccess.verify(() -> GroupsDB.getInstance(true));
                assertNull(MirroringService.getRootIds(20));
                config.verifyNoInteractions();
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
        "20, groups, destination",
        "20, documents, destination",
        "10, groups, source",
        "10, documents, source"
    })
    void oneTimeCloneRejectsExistingLinksBeforeWriting(int rootId, String table, String side) throws Exception {
        GroupsDB groups = mock(GroupsDB.class);
        Identity user = mock(Identity.class);
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        String errorKey = "components.clone-structure." + side + "-mirrored";
        String lookup = "SELECT COUNT(*) FROM " + table + " WHERE sync_id > 0 AND " + DB.getInCondition("group_id", List.of(rootId + 1));
        try (var constants = mockStatic(Constants.class);
                var domain = mockStatic(CloudToolsForCore.class);
                var users = mockStatic(UsersDB.class);
                var groupAccess = mockStatic(GroupsDB.class);
                var docAccess = mockStatic(DocDB.class);
                var translations = mockStatic(Prop.class);
                var queries = mockConstruction(SimpleQuery.class, (query, context) -> when(query.forInt(lookup)).thenReturn(1));
                var config = mockStatic(ConfDB.class)) {
            constants.when(() -> Constants.getInt("dbInClauseMaxItems")).thenReturn(1);
            domain.when(CloudToolsForCore::getDomainName).thenReturn("example.test");
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            Prop prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance(request)).thenReturn(prop);
            when(prop.getText(errorKey)).thenReturn("Existing links in " + side);
            groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
            for (int id : List.of(10, 20)) {
                GroupDetails root = new GroupDetails();
                root.setGroupId(id);
                root.setDomainName("example.test");
                when(groups.getGroup(id)).thenReturn(root);
                groupAccess.when(() -> GroupsDB.isGroupEditable(user, id)).thenReturn(true);
                GroupDetails child = new GroupDetails();
                child.setGroupId(id + 1);
                when(groups.getGroupsTree(id, true, true)).thenReturn(List.of(root, child));
            }

            CloneStructureService.cloneStructure(10, 20, false, false, request, response);

            assertEquals("/components/clone_structure/clone_structure.jsp", response.getRedirectedUrl());
            assertEquals("Existing links in " + side, request.getSession().getAttribute("err_msg"));
            docAccess.verifyNoInteractions();
            verify(groups, never()).setGroup(any(GroupDetails.class), anyBoolean());
            for (SimpleQuery query : queries.constructed()) verify(query, never()).execute(anyString(), any(Object[].class));
            config.verifyNoInteractions();
        }
    }
}
