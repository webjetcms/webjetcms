package sk.iway.iwcm.io;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.system.cluster.ClusterDB;

class IwcmFileRenameTest {
    private static final String SOURCE = "/files/old.txt";
    private static final String TARGET = "/files/new.txt";

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void databaseRenameRollsBackOnMissingRowOrSqlError(boolean missingRow) throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement update = mock(PreparedStatement.class);
        when(connection.prepareStatement(anyString())).thenReturn(update);
        if (!missingRow) when(update.executeUpdate()).thenReturn(1).thenThrow(new SQLException("History update failed"));
        Map<String, Integer> ids = new HashMap<>(Map.of(SOURCE, 17));
        Map<String, Long> modified = new HashMap<>(Map.of(SOURCE, 23L));
        try (var database = mockStatic(DBPool.class); var storage = mockStatic(IwcmFsDB.class);
                var cluster = mockStatic(ClusterDB.class); var logger = mockStatic(Logger.class)) {
            database.when(DBPool::getConnection).thenReturn(connection);
            configurePaths(storage);
            storage.when(() -> IwcmFsDB.useDBStorage(anyString())).thenReturn(true);
            storage.when(IwcmFsDB::getFatIdTable).thenReturn(ids);
            storage.when(IwcmFsDB::getModifiedTable).thenReturn(modified);

            assertFalse(Tools.renameFile(SOURCE, TARGET));
            verify(connection).setAutoCommit(false);
            verify(connection).rollback();
            verify(connection, never()).commit();
            verify(connection).close();
            assertEquals(Map.of(SOURCE, 17), ids);
            assertEquals(Map.of(SOURCE, 23L), modified);
            cluster.verifyNoInteractions();

            ids.clear();
            assertFalse(Tools.renameFile(SOURCE, TARGET));
            database.verify(DBPool::getConnection, times(1));
        }
    }

    @Test
    void failedCopyKeepsOriginalFile(@TempDir Path directory) throws Exception {
        Path source = Files.writeString(directory.resolve("source.txt"), "original");
        Path blockedParent = Files.createFile(directory.resolve("file-instead-of-directory"));
        try (var storage = mockStatic(IwcmFsDB.class); var logger = mockStatic(Logger.class)) {
            configurePaths(storage);
            assertFalse(FileTools.moveFile(new IwcmFile(source), new IwcmFile(blockedParent.resolve("target.txt"))));
            assertEquals("original", Files.readString(source));
        }
    }

    @Test
    void failedCopyToDatabaseKeepsOriginalFile(@TempDir Path directory) throws Exception {
        Path source = Files.writeString(directory.resolve("source.txt"), "original");
        try (var storage = mockStatic(IwcmFsDB.class); var database = mockStatic(DBPool.class);
                var logger = mockStatic(Logger.class)) {
            configurePaths(storage);
            storage.when(() -> IwcmFsDB.useDBStorage(TARGET)).thenReturn(true);
            storage.when(() -> IwcmFsDB.copyFileToDB(source.toFile(), new java.io.File(TARGET))).thenCallRealMethod();
            database.when(DBPool::getConnection).thenThrow(new IllegalStateException("Storage unavailable"));
            assertFalse(Tools.renameFile(source.toString(), TARGET));
            assertEquals("original", Files.readString(source));
        }
    }

    private static void configurePaths(MockedStatic<IwcmFsDB> storage) {
        storage.when(() -> IwcmFsDB.getVirtualPath(anyString())).thenAnswer(call -> call.getArgument(0));
    }
}
