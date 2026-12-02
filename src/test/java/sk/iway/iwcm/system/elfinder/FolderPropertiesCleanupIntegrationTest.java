package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;
import sk.iway.iwcm.users.UsersDB;

/** Checks the actual deleted rows under case-sensitive and case-insensitive collations. */
class FolderPropertiesCleanupIntegrationTest extends BaseWebjetTest {
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void deletesOnlyTheRequestedSubtree(boolean caseSensitive) throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("dirprop"), FolderPropertiesEntity.class);
                var manager = tables.createEntityManager()) {
            var jdbc = tables.jdbc();
            String collation = caseSensitive ? "utf8mb4_bin" : "utf8mb4_general_ci";
            jdbc.execute("ALTER TABLE dirprop MODIFY dir_url VARCHAR(255) COLLATE " + collation);
            jdbc.update("""
                INSERT INTO dirprop (id, dir_url)
                VALUES (1, '/files/A_'), (2, '/files/A_/child'), (3, '/files/A_sibling'), (4, '/files/AX')
                """);
            var repo = new JpaRepositoryFactory(manager).getRepository(FolderPropertiesRepository.class);
            var request = new MockHttpServletRequest();
            var actor = mock(Identity.class);
            when(actor.isFolderWritable(anyString())).thenReturn(true);
            try (var users = mockStatic(UsersDB.class); var tools = mockStatic(Tools.class)) {
                users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(actor);
                tools.when(() -> Tools.getSpringBean("folderPropertiesRepository", FolderPropertiesRepository.class)).thenReturn(repo);
                manager.getTransaction().begin();
                try {
                    FolderPropertiesService.deleteFolderProperties("/files/A_", request);
                    assertEquals(caseSensitive ? 4 : 2, repo.count());
                    FolderPropertiesService.deleteFolderProperties("/files/a_", request);
                    assertEquals(List.of("/files/AX", "/files/A_sibling"),
                        jdbc.queryForList("SELECT dir_url FROM dirprop ORDER BY BINARY dir_url", String.class));
                } finally {
                    manager.getTransaction().rollback();
                }
            }
        }
    }
}
