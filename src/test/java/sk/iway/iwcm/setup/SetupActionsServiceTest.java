package sk.iway.iwcm.setup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.system.UpdateDatabase;

class SetupActionsServiceTest {

    @Test
    void savesOnlyTheVerifiedCredentialsOnRetry() {
        String poolman = "/WEB-INF/classes/poolman.xml";
        SetupFormBean form = new SetupFormBean();
        form.setDbUsername("installer");
        form.setDbPassword("incorrect");
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        SQLException failedLogin = new SQLException("Login failed");
        try (var init = mockStatic(InitServlet.class); var pool = mockStatic(DBPool.class);
                var files = mockStatic(FileTools.class); var jdbc = mockStatic(DriverManager.class);
                var database = mockStatic(UpdateDatabase.class)) {
            Connection connection = mock(Connection.class);
            jdbc.when(() -> DriverManager.getConnection(anyString(), eq("installer"), eq("incorrect")))
                .thenThrow(failedLogin);
            jdbc.when(() -> DriverManager.getConnection(anyString(), eq("installer"), eq("correct&verified")))
                .thenReturn(connection);
            files.when(() -> FileTools.saveFileContent(eq(poolman), anyString())).thenReturn(true);
            database.when(UpdateDatabase::fillEmptyDatabaseMySQL).thenReturn("Stop before writing settings");

            SetupActionsService.setupSaveAction(form, new ExtendedModelMap(), request, response);
            files.verify(() -> FileTools.saveFileContent(eq(poolman), anyString()), never());
            pool.verify(() -> DBPool.getInstance(true), never());
            assertEquals("", form.getDbPassword());

            form.setDbPassword("correct&verified");
            SetupActionsService.setupSaveAction(form, new ExtendedModelMap(), request, response);
            var xml = ArgumentCaptor.forClass(String.class);
            files.verify(() -> FileTools.saveFileContent(eq(poolman), xml.capture()));
            assertTrue(xml.getValue().contains("<password>correct&amp;verified</password>"));
            pool.verify(() -> DBPool.getInstance(true));
        }
    }

    @Test
    void onlyPrefillsNonSecretDatabaseParameters() {
        assertEquals(
            "currentSchema=webjet_cms",
            SetupActionsService.getSafeDbParameters(
                "org.postgresql.Driver",
                "password=secret&currentSchema=webjet_cms&accessToken=hidden"
            )
        );
        assertEquals(
            "encoding=utf-8",
            SetupActionsService.getSafeDbParameters(
                "net.sourceforge.jtds.jdbc.Driver",
                "password=secret;encoding=utf-8"
            )
        );
        assertEquals(
            "",
            SetupActionsService.getSafeDbParameters(
                "org.mariadb.jdbc.Driver",
                "password=secret&sslKeyStorePassword=hidden"
            )
        );
    }
}
