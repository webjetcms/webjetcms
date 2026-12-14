package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import sk.iway.iwcm.doc.DocDB;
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
        SetCharacterEncodingFilter.setCurrentRequestBean(requestBean);
        var request = new MockHttpServletRequest();
        when(user.getUserId()).thenReturn(1);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        controller.setRequest(request);
    }

    @AfterEach
    void cleanup() {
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
