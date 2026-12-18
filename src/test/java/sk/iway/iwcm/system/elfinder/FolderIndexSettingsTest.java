package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.filebrowser.EditForm;
import sk.iway.iwcm.filebrowser.FbrowserDirController;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Covers folder index settings when saving or copying folder properties against the real repository. */
class FolderIndexSettingsTest extends BaseWebjetTest {
    private static final String DIR = "/files/index-settings-test/child";

    enum Dialog { JSP, CREATE, EDIT }

    private record SaveCase(boolean canIndex, Boolean submitted, boolean expected) { }

    @ParameterizedTest
    @CsvSource({"JSP, false", "CREATE, false", "EDIT, false", "JSP, true", "CREATE, true"})
    void onlyAnIndexerCanChangeTheStoredFlag(Dialog dialog, boolean indexedAncestor) throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("dirprop"), FolderPropertiesEntity.class);
                var manager = tables.createEntityManager()) {
            tables.jdbc().execute("ALTER TABLE dirprop MODIFY id INT AUTO_INCREMENT PRIMARY KEY, ADD UNIQUE (dir_url)");
            var repository = new JpaRepositoryFactory(manager).getRepository(FolderPropertiesRepository.class);
            var actor = mock(Identity.class);
            when(actor.isAdmin()).thenReturn(true);
            when(actor.isFolderWritable(DIR + "/")).thenReturn(true);
            var request = new MockHttpServletRequest();
            request.getSession().setAttribute(Constants.USER_KEY, actor);
            var response = new MockHttpServletResponse();
            var rest = new FolderPropertiesRestController(repository, response);
            rest.setRequest(request);
            rest.setValidator(mock(Validator.class));

            try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS); var filter = mockStatic(PathFilter.class)) {
                tools.when(() -> Tools.getSpringBean("folderPropertiesRepository", FolderPropertiesRepository.class)).thenReturn(repository);
                manager.getTransaction().begin();
                if (indexedAncestor) {
                    var ancestor = new FolderPropertiesEntity();
                    ancestor.setDirUrl("/files");
                    ancestor.setIndexFullText(true);
                    ancestor.setLogonDocId(-1);
                    repository.save(ancestor);
                }
                // EDIT needs an existing row. The other dialogs save the folder properties for the first time.
                if (dialog == Dialog.EDIT) {
                    var initial = new FolderPropertiesEntity();
                    initial.setDirUrl(DIR);
                    initial.setLogonDocId(-1);
                    repository.save(initial);
                } else {
                    // The restricted editor omits the checkbox. Also cover a submitted value when no ancestor is configured.
                    save(dialog, null, indexedAncestor ? null : Boolean.TRUE, 1, request, response, rest);
                }
                manager.flush();
                manager.clear();
                var stored = repository.findByDirUrl(DIR).orElseThrow();
                long id = stored.getId();
                assertEquals(indexedAncestor, stored.isIndexFullText());
                if (dialog != Dialog.EDIT) assertEquals("42", stored.getPasswordProtected());

                var saves = List.of(
                    new SaveCase(false, true, indexedAncestor),
                    new SaveCase(true, true, true),
                    new SaveCase(false, null, true),
                    new SaveCase(false, false, true),
                    new SaveCase(true, false, false));
                int logonDocId = 10;
                for (SaveCase change : saves) {
                    when(actor.isEnabledItem("fileIndexer")).thenReturn(change.canIndex());
                    save(dialog, id, change.submitted(), ++logonDocId, request, response, rest);
                    manager.flush();
                    manager.clear();
                    stored = repository.findById(id).orElseThrow();
                    assertEquals(change.expected(), stored.isIndexFullText(), change.toString());
                    assertEquals(logonDocId, stored.getLogonDocId());
                    assertEquals("42", stored.getPasswordProtected());
                }
                assertEquals(indexedAncestor ? 2 : 1, repository.count());
                manager.getTransaction().commit();
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"false, false", "false, true", "true, false", "true, true"})
    void copiesIndexSettingOnlyWithPermission(boolean canIndex, boolean sourceIndexed) throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("dirprop"), FolderPropertiesEntity.class);
                var manager = tables.createEntityManager()) {
            tables.jdbc().execute("ALTER TABLE dirprop MODIFY id INT AUTO_INCREMENT PRIMARY KEY, ADD UNIQUE (dir_url)");
            boolean destinationIndexed = !sourceIndexed;
            tables.jdbc().update("""
                INSERT INTO dirprop (dir_url, index_fulltext, logon_doc_id, password_protected)
                VALUES ('/files/source/docs', ?, 17, '42'), ('/files/existing/docs', ?, -1, NULL), ('/files/parent', ?, -1, NULL)
                """, sourceIndexed, destinationIndexed, destinationIndexed);
            var repository = new JpaRepositoryFactory(manager).getRepository(FolderPropertiesRepository.class);
            var actor = mock(Identity.class);
            when(actor.isFolderWritable(anyString())).thenReturn(true);
            when(actor.isEnabledItem("fileIndexer")).thenReturn(canIndex);
            var request = new MockHttpServletRequest();
            request.getSession().setAttribute(Constants.USER_KEY, actor);

            try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
                tools.when(() -> Tools.getSpringBean("folderPropertiesRepository", FolderPropertiesRepository.class)).thenReturn(repository);
                manager.getTransaction().begin();
                FolderPropertiesService.copyFolderProperties("/files/source/docs", "/files/existing/docs", request);
                FolderPropertiesService.copyFolderProperties("/files/source/docs", "/files/parent/docs", request);
                FolderPropertiesService.copyFolderProperties("/files/source/empty", "/files/parent/empty", request);
                manager.getTransaction().commit();
                manager.clear();

                for (String target : List.of("/files/existing/docs", "/files/parent/docs")) {
                    var stored = repository.findByDirUrl(target).orElseThrow();
                    assertEquals(canIndex ? sourceIndexed : destinationIndexed, stored.isIndexFullText(), target);
                    assertEquals(17, stored.getLogonDocId());
                    assertEquals("42", stored.getPasswordProtected());
                }
                assertTrue(repository.findByDirUrl("/files/parent/empty").isEmpty());
                assertEquals(sourceIndexed, repository.findByDirUrl("/files/source/docs").orElseThrow().isIndexFullText());
            }
        }
    }

    private void save(Dialog dialog, Long id, Boolean index, int logonDocId, MockHttpServletRequest request,
            MockHttpServletResponse response, FolderPropertiesRestController rest) {
        if (dialog == Dialog.JSP) {
            EditForm form = new EditForm();
            form.setOrigDir(DIR);
            if (index != null) form.setIndexFulltext(index);
            form.setLogonDocId(logonDocId);
            form.setPasswordProtected(new int[]{42});
            new FbrowserDirController().submit(form, request, response);
        } else {
            FolderPropertiesEntity entity = new FolderPropertiesEntity();
            entity.setId(id);
            entity.setDirUrl(DIR);
            entity.setLogonDocId(logonDocId);
            if (index != null) entity.setIndexFullText(index);
            entity.setEditorFields(new FolderPropertiesEditorFields());
            entity.getEditorFields().setPermisions(new Integer[]{42});
            if (dialog == Dialog.EDIT) rest.edit(id, entity);
            else rest.add(entity);
        }
    }
}
