package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PkeyGenerator;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupPublisher;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.system.cluster.ClusterDB;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Exercises domain renames through the folder editor with two language roots and a shared System page. */
class GroupDomainRenameTest extends BaseWebjetTest {
    private final String prefix = "autotest-" + UUID.randomUUID();
    private final String source = prefix + "-old.invalid";
    private final String target = prefix + "-new.invalid";
    private final String other = prefix + "-other.invalid";
    private final RequestBean requestBean = new RequestBean();
    private final Identity user = mock(Identity.class);
    private final ApproveService approval = mock(ApproveService.class);
    private final PageKeywordsService phrases = mock(PageKeywordsService.class);
    private final GroupsRestController controller = new GroupsRestController(null, null, null, approval, null);
    private Object savedGroups;
    private RequestBean savedRequest;
    @TempDir Path storage;
    private String staticFilesDir;
    private boolean multiDomain, nestedDomains, localSystem, createPage, externalFiles;

    @BeforeEach
    void setup() {
        savedGroups = Constants.getServletContext().getAttribute(Constants.A_GROUPS_DB);
        savedRequest = SetCharacterEncodingFilter.getCurrentRequestBean();
        multiDomain = Constants.getBoolean("multiDomainEnabled");
        nestedDomains = Constants.getBoolean("multiDomainEnableNested");
        localSystem = Constants.getBoolean("templatesUseDomainLocalSystemFolder");
        createPage = Constants.getBoolean("groupCreateBlankWebpageAfterCreate");
        externalFiles = Constants.getBoolean("enableStaticFilesExternalDir");
        staticFilesDir = Constants.getString("cloudStaticFilesDir");
        Constants.setBoolean("multiDomainEnabled", true);
        Constants.setBoolean("templatesUseDomainLocalSystemFolder", true);
        Constants.setBoolean("groupCreateBlankWebpageAfterCreate", false);
        Constants.setBoolean("enableStaticFilesExternalDir", true);
        Constants.setString("cloudStaticFilesDir", storage + File.separator);
        requestBean.setDomain(source);
        var spring = mock(org.springframework.context.ApplicationContext.class);
        when(spring.containsBean("pageKeywordsService")).thenReturn(true);
        when(spring.getBean("pageKeywordsService", PageKeywordsService.class)).thenReturn(phrases);
        requestBean.setSpringContext(spring);
        SetCharacterEncodingFilter.setCurrentRequestBean(requestBean);
        var request = new MockHttpServletRequest();
        when(user.getUserId()).thenReturn(1);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        controller.setRequest(request);
    }

    @AfterEach
    void cleanup() {
        query.execute("DELETE FROM seo_keywords WHERE name=?", prefix);
        query.execute("DELETE FROM documents WHERE title=?", prefix);
        query.execute("DELETE FROM url_redirect WHERE old_url=?", "/" + prefix);
        query.execute("DELETE FROM groups WHERE domain_name IN (?, ?, ?)", source, target, other);
        Constants.setBoolean("multiDomainEnabled", multiDomain);
        Constants.setBoolean("multiDomainEnableNested", nestedDomains);
        Constants.setBoolean("templatesUseDomainLocalSystemFolder", localSystem);
        Constants.setBoolean("groupCreateBlankWebpageAfterCreate", createPage);
        Constants.setBoolean("enableStaticFilesExternalDir", externalFiles);
        Constants.setString("cloudStaticFilesDir", staticFilesDir);
        SetCharacterEncodingFilter.setCurrentRequestBean(savedRequest);
        Constants.getServletContext().setAttribute(Constants.A_GROUPS_DB, savedGroups);
    }

    /** The System tab keeps its original page whether both roots move together or CZ is followed by the lower-ID EN. */
    @ParameterizedTest
    @CsvSource({"false,true,false", "true,false,false", "true,true,false", "true,false,true"})
    void preservesSystemPage(boolean all, boolean settings, boolean topLevelSystem) throws IOException {
        try (var cluster = mockStatic(ClusterDB.class); var audit = mockStatic(Adminlog.class);
             var history = mockStatic(GroupPublisher.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS);
             var events = mockStatic(WebjetEventPublisher.class)) {
            int en = folder("EN", 0, source);
            int cz = folder("CZ", 0, source);
            int system = folder("System", topLevelSystem ? 0 : cz, source);
            int header = folder("Header", system, source);
            int unrelated = folder("Other", all ? cz : 0, other);
            query.execute("INSERT INTO documents (title, data, data_asc, navbar, group_id) VALUES (?, ?, ?, ?, ?)", prefix, prefix, prefix, prefix, header);
            query.execute("INSERT INTO url_redirect (url_redirect_id, old_url, new_url, domain_name, redirect_code, insert_date) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                PkeyGenerator.getNextValue("url_redirect"), "/" + prefix, "/", source, 301);
            GroupsDB.getInstance(true);
            Path logo = storage.resolve(source).resolve("images/logo.png");
            Files.createDirectories(logo.getParent());
            Files.writeString(logo, prefix);
            rename(cz, all, settings);
            verify(phrases).renameDomain(source, target);
            // Files follow the new domain even when redirects stay on the original domain.
            assertEquals(prefix, Files.readString(Path.of(Tools.getRealPath("/images/logo.png"))));
            assertFalse(Files.exists(logo));
            assertEquals(all ? target : source, domain(en));
            if (!all) {
                // Opening the old domain can create a temporary System folder for its Trash.
                requestBean.setDomain(source);
                GroupsDB.getInstance().getTrashGroup();
                rename(en, false, true);
            }
            assertEquals(target, domain(en));
            assertEquals(other, domain(unrelated));
            assertEquals(settings ? target : source, query.forString("SELECT domain_name FROM url_redirect WHERE old_url=?", "/" + prefix));
            assertEquals(1, query.forInt("SELECT COUNT(*) FROM groups WHERE group_name='System' AND domain_name=?", target));
            assertEquals(system, GroupsService.getSystemGroupDetails().getGroupId());
            assertEquals(topLevelSystem ? 0 : cz, GroupsDB.getInstance().getGroup(system).getParentGroupId());
            assertEquals(target, domain(header));
            assertEquals(header, query.forInt("SELECT group_id FROM documents WHERE title=?", prefix));
        }
    }

    /** A domain rename can include System even when the administrator cannot edit System directly. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void distinguishesDomainRenameFromDirectSystemEdit(boolean topLevelSystem) {
        try (var cluster = mockStatic(ClusterDB.class); var audit = mockStatic(Adminlog.class);
             var history = mockStatic(GroupPublisher.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS);
             var events = mockStatic(WebjetEventPublisher.class)) {
            when(user.getUserId()).thenReturn(42);
            when(user.isAdmin()).thenReturn(true);
            int en = folder("EN", 0, source);
            int cz = folder("CZ", 0, source);
            int system = folder("System", topLevelSystem ? 0 : cz, source);
            GroupsDB.getInstance(true);

            String expected = controller.getProp().getText("grouptree.this_folder_cant_be_changed", "System");
            assertEquals(expected, assertThrows(RuntimeException.class, () -> rename(system, false, false)).getMessage());
            assertEquals(source, domain(system));

            rename(en, true, false);
            assertEquals(target, domain(cz));
            assertEquals(target, domain(system));
            assertEquals(system, GroupsService.getSystemGroupDetails().getGroupId());
        }
    }

    /** A nested hostname is valid even when only the parent has an entry in the domain ID map. */
    @Test
    void nestedHostWithoutARootHasNoKeywordPartition() {
        try (var cluster = mockStatic(ClusterDB.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS)) {
            Constants.setBoolean("multiDomainEnableNested", true);
            int root = folder("Root", 0, source);
            int child = folder("Child", root, other);
            GroupsDB.getInstance(true);
            assertEquals(root, CloudToolsForCore.findDomainIdForGroup(root));
            assertNull(CloudToolsForCore.findDomainIdForGroup(child));
            assertThrows(IllegalStateException.class, () -> CloudToolsForCore.getDomainIdForGroup(child));
        }
    }

    /** A forced rename replaces nested hosts only inside the affected subtree, including a separate System. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void renamesNestedKeywordsOnlyInAffectedFolders(boolean inSystem) {
        try (var cluster = mockStatic(ClusterDB.class); var audit = mockStatic(Adminlog.class);
             var history = mockStatic(GroupPublisher.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS);
             var events = mockStatic(WebjetEventPublisher.class)) {
            Constants.setBoolean("multiDomainEnableNested", true);
            Constants.setBoolean("enableStaticFilesExternalDir", false);
            Constants.setBoolean("templatesUseDomainLocalSystemFolder", inSystem);
            int root = folder("Root", 0, source);
            int parent = inSystem ? folder("System", 0, source) : root;
            int products = folder("Products", parent, other);
            folder("Details", products, other);
            int outside = folder("Outside", 0, other);
            GroupsDB.getInstance(true);

            var cache = mock(DocDB.class);
            docs.when(DocDB::getInstance).thenReturn(cache);
            var moved = trackedKeyword(cache, 42, products);
            var unchanged = trackedKeyword(cache, 43, outside);
            var keywords = mock(ManagementKeywordsRepository.class);
            when(keywords.findAssignmentsForRename(other, target)).thenReturn(List.of(moved, unchanged));
            when(requestBean.getSpringContext().getBean("pageKeywordsService", PageKeywordsService.class))
                .thenReturn(new PageKeywordsService(keywords, null, null));

            rename(root, false, true);

            assertEquals(target, domain(products));
            assertEquals(other, domain(outside));
            verify(keywords).findAssignmentsForRename(source, target);
            verify(keywords).findAssignmentsForRename(other, target);
            verify(keywords).save(argThat(row -> Integer.valueOf(42).equals(row.getDocId())
                && target.equals(row.getDomain()) && row.getTrackPosition() && row.getActualPosition() == null));
            assertNull(moved.getDocId());
            assertFalse(moved.getTrackPosition());
            assertEquals(5, moved.getActualPosition());
            verify(keywords, never()).save(unchanged);
            assertEquals(other, unchanged.getDomain());
            assertEquals(43, unchanged.getDocId());
            assertTrue(unchanged.getTrackPosition());
        }
    }

    private ManagementKeywordsEntity trackedKeyword(DocDB cache, int docId, int groupId) {
        var page = new DocDetails();
        page.setGroupId(groupId);
        when(cache.getBasicDocDetails(docId, false)).thenReturn(page);
        var row = new ManagementKeywordsEntity();
        row.setId((long) docId);
        row.setDocId(docId);
        row.setName(prefix);
        row.setDomain(other);
        row.setDomainId(1);
        row.setSearchBot("google.sk");
        row.setActualPosition(5);
        row.setTrackPosition(true);
        return row;
    }

    /** Renaming the oldest root changes the owner of the other language, but not its measurement. */
    @ParameterizedTest
    @ValueSource(strings = {"immediate", "approved", "scheduled"})
    void retainsAssignmentsOnTheRemainingLanguageRoot(String mode) throws CloneNotSupportedException {
        try (var cluster = mockStatic(ClusterDB.class); var audit = mockStatic(Adminlog.class);
             var docs = mockStatic(DocDB.class, RETURNS_MOCKS); var events = mockStatic(WebjetEventPublisher.class)) {
            Constants.setBoolean("templatesUseDomainLocalSystemFolder", false);
            when(user.isAdmin()).thenReturn(true);
            int sk = folder("SK", 0, source);
            int en = folder("EN", 0, source);
            var cache = mock(DocDB.class);
            docs.when(DocDB::getInstance).thenReturn(cache);
            docs.when(() -> DocDB.getInstance(true)).thenReturn(cache);
            var groups = GroupsDB.getInstance(true);
            assertEquals(sk, GroupsDB.getDomainId(source));
            var page = new DocDetails();
            page.setGroupId(en);
            when(cache.getBasicDocDetails(42, false)).thenReturn(page);
            var row = new ManagementKeywordsEntity();
            row.setId(123L);
            row.setDocId(42);
            row.setDomain(source);
            row.setDomainId(sk);
            row.setActualPosition(5);
            row.setTrackPosition(true);
            var keywords = mock(ManagementKeywordsRepository.class);
            when(keywords.findAssignmentsForRename(source, target)).thenReturn(List.of(row));
            var service = new PageKeywordsService(keywords, null, null);
            when(requestBean.getSpringContext().getBean("pageKeywordsService", PageKeywordsService.class)).thenReturn(service);
            try {
                if ("immediate".equals(mode)) {
                    rename(sk, false, false);
                } else {
                    GroupDetails change = (GroupDetails)groups.getGroup(sk).clone();
                    change.setDomainName(target);
                    if ("approved".equals(mode)) {
                        assertTrue(groups.publishGroupChange(change, false));
                    } else {
                        assertTrue(GroupPublisher.addRecord(change, new java.util.Date(), 1));
                        verifyNoInteractions(keywords);
                        int history = query.forInt("SELECT MAX(schedule_id) FROM groups_scheduler WHERE group_id=?", sk);
                        assertEquals(Boolean.TRUE, org.springframework.test.util.ReflectionTestUtils.invokeMethod(GroupPublisher.class, "publish", history));
                    }
                }
                assertEquals(en, GroupsDB.getDomainId(source));
                assertEquals(sk, GroupsDB.getDomainId(target));
                verify(keywords).save(row);
                assertEquals(en, row.getDomainId());
                assertEquals(source, row.getDomain());
                assertEquals(5, row.getActualPosition());
                assertTrue(row.getTrackPosition());
                assertEquals(42, row.getDocId());
            } finally {
                query.execute("DELETE FROM groups_scheduler WHERE group_id=?", sk);
            }
        }
    }

    /** The trash cleaner removes page assignments throughout the subtree, keeping measured expressions. */
    @Test
    void permanentFolderDeletionRetiresKeywordsInChildren() {
        try (var cluster = mockStatic(ClusterDB.class); var audit = mockStatic(Adminlog.class)) {
            int root = folder("Root", 0, source);
            int parent = folder("Parent", root, source);
            int child = folder("Child", parent, source);
            query.execute("INSERT INTO documents (title, data, data_asc, navbar, group_id) VALUES (?, ?, ?, ?, ?)", prefix, prefix, prefix, prefix, child);
            int docId = query.forInt("SELECT doc_id FROM documents WHERE title=?", prefix);
            String insert = "INSERT INTO seo_keywords (doc_id, name, actual_position, track_position) VALUES (?, ?, ?, ?)";
            query.execute(insert, docId, prefix, 0, true);
            query.execute(insert, docId, prefix, 6, true);
            GroupsDB.getInstance(true);
            assertTrue(GroupsDB.deleteGroup(parent, true, true, false, true, false));
            assertEquals(0, query.forInt("SELECT COUNT(*) FROM documents WHERE doc_id=?", docId));
            assertEquals(1, query.forInt("SELECT COUNT(*) FROM seo_keywords WHERE name=?", prefix));
            assertEquals(6, query.forInt("SELECT actual_position FROM seo_keywords WHERE name=? AND doc_id IS NULL AND track_position=?", prefix, false));
        }
    }

    /** A bulk rename must not merge two domains' files or save the new domain on conflict. */
    @Test
    void rejectsExistingStorageBeforeSaving() throws IOException {
        try (var cluster = mockStatic(ClusterDB.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS)) {
            int cz = folder("CZ", 0, source);
            GroupsDB.getInstance(true);
            Path oldFile = Files.createDirectory(storage.resolve(source)).resolve("logo.png");
            Path newFile = Files.createDirectory(storage.resolve(target)).resolve("logo.png");
            Files.writeString(oldFile, "original");
            Files.writeString(newFile, "existing");
            assertRejected(cz, "java.GalleryTreeRestController.directory_already_exists", target);
            assertEquals(source, domain(cz));
            assertEquals("original", Files.readString(oldFile));
            assertEquals("existing", Files.readString(newFile));
        }
    }

    /** A user limited to one language root cannot rename its sibling by enabling the domain-wide option. */
    @Test
    void checksAllAffectedFoldersBeforeSaving() {
        try (var cluster = mockStatic(ClusterDB.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS)) {
            int cz = folder("CZ", 0, source);
            int en = folder("EN", 0, source);
            GroupsDB.getInstance(true);
            when(user.getEditableGroups(true)).thenReturn(String.valueOf(cz));
            assertRejected(cz, "admin.editor_dir.dontHavePermsForThisDir");
            assertEquals(source, domain(cz));
            assertEquals(source, domain(en));
        }
    }

    /** A rename must not hide an existing target System or bypass approval on a sibling root. */
    @ParameterizedTest
    @CsvSource({"true,groupedit.domainSystemConflict", "false,groupedit.domainRenameImmediate"})
    void rejectsConflictBeforeSaving(boolean targetHasSystem, String expectedError) {
        try (var cluster = mockStatic(ClusterDB.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS)) {
            int cz = folder("CZ", 0, source);
            int en = folder("EN", 0, source);
            int system = folder("System", cz, source);
            if (targetHasSystem) {
                folder("System", 0, target);
            } else {
                doAnswer(call -> {
                    when(approval.needApprove()).thenReturn(Integer.valueOf(en).equals(call.getArgument(0)));
                    return null;
                }).when(approval).loadApproveTables(anyInt());
            }
            GroupsDB.getInstance(true);
            assertRejected(cz, expectedError);
            assertEquals(source, domain(cz));
            assertEquals(source, domain(en));
            assertEquals(source, domain(system));
        }
    }

    /** After EN gets a new System, CZ can join it only if its own System keeps its explicit nested domain. */
    @ParameterizedTest
    @CsvSource({"false,false,true", "true,false,false", "true,true,true"})
    void checksSystemWhenRenamingRootsSeparately(boolean nested, boolean settingsOnCz, boolean expectConflict) {
        Constants.setBoolean("multiDomainEnableNested", nested);
        try (var cluster = mockStatic(ClusterDB.class); var audit = mockStatic(Adminlog.class);
             var history = mockStatic(GroupPublisher.class); var docs = mockStatic(DocDB.class, RETURNS_MOCKS);
             var events = mockStatic(WebjetEventPublisher.class)) {
            int cz = folder("CZ", 0, source);
            int en = folder("EN", 0, source);
            int system = folder("System", cz, source);
            GroupsDB.getInstance(true);
            rename(en, false, true);
            assertEquals(source, domain(system));
            assertEquals(system, GroupsDB.getInstance().getLocalSystemGroup(source).getGroupId());
            GroupDetails created = GroupsService.getSystemGroupDetails();
            assertNotEquals(system, created.getGroupId());
            assertEquals(0, created.getParentGroupId());
            assertEquals(target, domain(created.getGroupId()));

            requestBean.setDomain(source);
            if (expectConflict) {
                String expected = controller.getProp().getText("groupedit.domainSystemConflict");
                assertEquals(expected, assertThrows(RuntimeException.class, () -> rename(cz, false, settingsOnCz)).getMessage());
                assertEquals(source, domain(cz));
                assertEquals(system, GroupsService.getSystemGroupDetails().getGroupId());
            } else {
                rename(cz, false, settingsOnCz);
                assertEquals(target, domain(cz));
            }
            assertEquals(source, GroupsDB.getInstance(true).getDomain(system));
            assertEquals(created.getGroupId(), GroupsDB.getInstance().getLocalSystemGroup(target).getGroupId());
        }
    }

    private void assertRejected(int id, String errorKey, String... params) {
        String expected = controller.getProp().getTextWithParams(errorKey, params);
        assertEquals(expected, assertThrows(RuntimeException.class, () -> rename(id, true, false)).getMessage());
    }

    private int folder(String name, int parent, String domain) {
        query.execute("INSERT INTO groups (group_name, navbar, parent_group_id, domain_name) VALUES (?, ?, ?, ?)", name, name, parent, domain);
        return query.forInt("SELECT group_id FROM groups WHERE group_name=? AND parent_group_id=? AND domain_name=?", name, parent, domain);
    }

    private String domain(int id) {
        return query.forString("SELECT domain_name FROM groups WHERE group_id=?", id);
    }

    private void rename(int id, boolean all, boolean settings) {
        GroupDetails group = controller.getOneItem(id);
        group.setDomainName(target);
        group.getEditorFields().setRenameAllDomainGroups(all);
        group.getEditorFields().setForceDomainNameChange(settings);
        controller.editItem(group, id);
    }
}
