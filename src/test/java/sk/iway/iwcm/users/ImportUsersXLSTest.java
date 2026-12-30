package sk.iway.iwcm.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import jxl.Cell;
import jxl.Sheet;
import jxl.Workbook;
import jxl.write.Label;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.i18n.Prop;

class ImportUsersXLSTest {

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final InputStream input = InputStream.nullInputStream();
    private final Prop prop = mock(Prop.class);
    private final String originalEncoding = System.getProperty("jxl.encoding");
    private MockedStatic<Workbook> workbooks;

    @BeforeEach
    void setUp() {
        workbooks = mockStatic(Workbook.class);
        workbooks.when(() -> Workbook.getWorkbook(input)).thenReturn(mock(Workbook.class));
        when(prop.getText("datatables.accessDenied.title.js")).thenReturn("Access denied");
    }

    @AfterEach
    void tearDown() {
        workbooks.close();
        if (originalEncoding == null) System.clearProperty("jxl.encoding");
        else System.setProperty("jxl.encoding", originalEncoding);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsImportWithoutLoggedInUser(boolean importAdmins) {
        assertImportDenied(importAdmins);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsImportForNonAdminEvenWithPermissions(boolean importAdmins) {
        login(false, true, true);
        assertImportDenied(importAdmins);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsImportWithoutUserManagementPermissions(boolean importAdmins) {
        login(true, false, false);
        assertImportDenied(importAdmins);
    }

    @Test
    void rejectsAdminImportWithOnlyPublicUserPermission() {
        login(true, false, true);
        assertImportDenied(true);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void allowsAdminImportWithEditAdminsPermission(boolean canEditPublicUsers) {
        login(true, true, canEditPublicUsers);
        request.setParameter("admin", "yes");
        new ImportUsersXLS(input, request, null).doImport(null, prop);
        workbooks.verify(() -> Workbook.getWorkbook(input));
    }

    @ParameterizedTest
    @CsvSource({"true, false", "false, true", "true, true"})
    void allowsRegularUserImportWithEitherPermission(boolean canEditAdmins, boolean canEditPublicUsers) {
        login(true, canEditAdmins, canEditPublicUsers);
        new ImportUsersXLS(input, request, null).doImport(prop);
        workbooks.verify(() -> Workbook.getWorkbook(input));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void skipsExistingAdminWithoutPermission(boolean overwrite) throws Exception {
        login(true, false, true);
        ImportUsersXLS importer = existingUserImport(overwrite);
        ResultSet matches = mock(ResultSet.class);
        when(matches.next()).thenReturn(true, false);
        when(matches.getInt("user_id")).thenReturn(10);
        when(matches.getBoolean("is_admin")).thenReturn(true);

        try (var users = mockStatic(UsersDB.class)) {
            importRow(importer, matches);
            users.verify(() -> UsersDB.addUserGroups(any(), any()), never());
            users.verify(() -> UsersDB.saveUser(any()), never());
            verify(prop).getText("datatables.accessDenied.title.js");
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void updatesRegularUserWithSharedEmailAndChecksPermissionForAdmin(boolean canEditAdmins) throws Exception {
        login(true, canEditAdmins, true);
        ImportUsersXLS importer = existingUserImport(true);
        ResultSet matches = mock(ResultSet.class);
        when(matches.next()).thenReturn(true, true, false);
        when(matches.getInt("user_id")).thenReturn(10, 20);
        when(matches.getBoolean("is_admin")).thenReturn(true, false);
        UserDetails admin = new UserDetails();
        admin.setUserId(10);
        admin.setAdmin(true);
        UserDetails contact = new UserDetails();
        contact.setUserId(20);

        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getUser(10)).thenReturn(admin);
            users.when(() -> UsersDB.getUser(20)).thenReturn(contact);
            importRow(importer, matches);
            users.verify(() -> UsersDB.addUserGroups(contact, importer.groupsParams));
            users.verify(() -> UsersDB.saveUser(contact));
            var adminUpdates = canEditAdmins ? times(1) : never();
            users.verify(() -> UsersDB.addUserGroups(admin, importer.groupsParams), adminUpdates);
            users.verify(() -> UsersDB.saveUser(admin), adminUpdates);
        }
    }

    private ImportUsersXLS existingUserImport(boolean overwrite) {
        request.setParameter("emailUnique", "yes");
        request.setParameter("groups", "7");
        if (overwrite) request.setParameter("emailUniqueOverwrite", "yes");
        return new ImportUsersXLS(input, request, null);
    }

    private void importRow(ImportUsersXLS importer, ResultSet matches) throws Exception {
        Sheet sheet = mock(Sheet.class);
        when(sheet.getRows()).thenReturn(2);
        when(sheet.getRow(0)).thenReturn(cells("firstName", "lastName", "email", "loginName", "password"));
        when(sheet.getRow(1)).thenReturn(cells("Test", "Contact", "contact@example.com", "contact", "test"));
        Connection connection = mock(Connection.class);
        PreparedStatement lookup = mock(PreparedStatement.class);
        when(connection.prepareStatement(contains("is_admin"))).thenReturn(lookup);
        when(lookup.executeQuery()).thenReturn(matches);
        try (var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getConnection).thenReturn(connection);
            importer.importSheet(sheet, prop);
        }
        verify(connection).prepareStatement(anyString());
        verify(lookup).setString(1, "contact@example.com");
        verify(prop).getText("users.import.email_allready_exists", "contact@example.com");
    }

    private Cell[] cells(String... values) {
        Cell[] cells = new Cell[values.length];
        for (int i = 0; i < values.length; i++) cells[i] = new Label(i, 0, values[i]);
        return cells;
    }

    private void assertImportDenied(boolean importAdmins) {
        if (importAdmins) request.setParameter("admin", "yes");
        ImportUsersXLS importer = new ImportUsersXLS(input, request, null);
        SecurityException error = assertThrows(SecurityException.class, () -> importer.doImport("Users", prop));
        assertEquals("Access denied", error.getMessage());
        workbooks.verifyNoInteractions();

        Sheet sheet = mock(Sheet.class);
        assertThrows(SecurityException.class, () -> importer.importSheet(sheet, prop));
        verifyNoInteractions(sheet);
    }

    private void login(boolean admin, boolean canEditAdmins, boolean canEditPublicUsers) {
        Identity user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(admin);
        when(user.isEnabledItem("users.edit_admins")).thenReturn(canEditAdmins);
        when(user.isEnabledItem("users.edit_public_users")).thenReturn(canEditPublicUsers);
        request.getSession().setAttribute(Constants.USER_KEY, user);
    }
}
