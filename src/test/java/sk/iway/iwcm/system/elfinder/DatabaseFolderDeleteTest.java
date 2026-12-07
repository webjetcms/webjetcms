package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.cluster.ClusterDB;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Exercises elFinder deletion against connection-local copies of the database storage tables. */
class DatabaseFolderDeleteTest extends BaseWebjetTest {
    @Test
    void requiresAccessToEveryDirectoryAndDeletesOnlyTheSelectedTree() throws Exception {
        try (Connection connection = DBPool.getConnection()) {
            assumeTrue(Set.of("MariaDB", "MySQL").contains(connection.getMetaData().getDatabaseProductName()));
            var source = new SingleConnectionDataSource(connection, true);
            var jdbc = new JdbcTemplate(source);
            try {
                jdbc.execute("CREATE TEMPORARY TABLE file_fat (file_fat_id INT PRIMARY KEY, virtual_path VARCHAR(255), last_modified BIGINT)");
                jdbc.execute("CREATE TEMPORARY TABLE file_data (file_fat_id INT PRIMARY KEY)");
                jdbc.update("""
                    INSERT INTO file_fat VALUES (1, '/files/projects', 0), (2, '/files/projects/README', 1),
                    (3, '/files/projects/contracts', 0), (4, '/files/projects/contracts/form.txt', 1),
                    (5, '/files/projects-archive', 0), (6, '/files/projects-archive/keep.txt', 1)
                    """);
                jdbc.update("INSERT INTO file_data SELECT file_fat_id FROM file_fat WHERE last_modified > 0");
                checkDeletion(source, jdbc);
            } finally {
                jdbc.execute("DROP TEMPORARY TABLE IF EXISTS file_data, file_fat");
            }
        }
    }

    private void checkDeletion(SingleConnectionDataSource source, JdbcTemplate jdbc) throws Exception {
        Map<String, Integer> ids = new HashMap<>();
        Map<String, Long> modified = new HashMap<>();
        jdbc.query("SELECT virtual_path, file_fat_id, last_modified FROM file_fat", row -> {
            ids.put(row.getString(1), row.getInt(2));
            modified.put(row.getString(1), row.getLong(3));
        });
        Identity user = mock(Identity.class);
        when(user.getWritableFolders()).thenReturn("/files/\n/files/projects/");
        try (var storage = mockStatic(IwcmFsDB.class); var pool = mockStatic(DBPool.class);
                var session = mockStatic(FsService.class); var audit = mockStatic(Adminlog.class);
                var index = mockStatic(FileIndexerTools.class); var cluster = mockStatic(ClusterDB.class)) {
            storage.when(() -> IwcmFsDB.getVirtualPath(anyString())).thenCallRealMethod();
            storage.when(() -> IwcmFsDB.useDBStorage(anyString())).thenReturn(true);
            storage.when(IwcmFsDB::getFatIdTable).thenReturn(ids);
            storage.when(IwcmFsDB::getModifiedTable).thenReturn(modified);
            pool.when(DBPool::getConnection).thenAnswer(call -> source.getConnection());
            session.when(FsService::getCurrentUser).thenReturn(user);

            var volume = new IwcmFsVolume("Files", "/files");
            var target = new IwcmFsItem(volume, IwcmFile.fromVirtualPath("/files/projects"));
            assertFalse(volume.deleteFolder(target));
            pool.verifyNoInteractions();
            audit.verifyNoInteractions();
            index.verifyNoInteractions();
            assertEquals(6, jdbc.queryForObject("SELECT COUNT(*) FROM file_fat", Integer.class));
            assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM file_data", Integer.class));

            when(user.getWritableFolders()).thenReturn("/files/\n/files/projects/\n/files/projects/contracts/");
            assertTrue(volume.deleteFolder(target));
            assertEquals(List.of("/files/projects-archive", "/files/projects-archive/keep.txt"),
                jdbc.queryForList("SELECT virtual_path FROM file_fat ORDER BY file_fat_id", String.class));
            assertEquals(List.of(6), jdbc.queryForList("SELECT file_fat_id FROM file_data", Integer.class));
        }
    }
}
