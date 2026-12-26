package sk.iway.iwcm.admin.upload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.test.BaseWebjetTest;

/**
 * Verifies validation performed by the administrative upload conflict endpoints.
 */
class AdminUploadControllerTest extends BaseWebjetTest {

    /**
     * Verifies that overwrite and keep-both operations reject destinations outside approved upload roots.
     */
    @Test
    void overwriteAndKeepBothRejectDestinationOutsideUploadRoots() {
        Identity user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/admin/upload/overwrite");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        AdminUploadController controller = new AdminUploadController();

        assertInvalidFolder(controller.overwrite(
            "key", "/templates/", "shell.jsp", "file", request));
        request.setRequestURI("/admin/upload/keepboth");
        assertInvalidFolder(controller.keepboth(
            "key", "/templates/", "shell.jsp", "file", request));
    }

    /**
     * Verifies that a delayed archive upload cannot be used for an immediate replacement operation.
     */
    @Test
    void scheduledArchiveUploadRejectsImmediateReplacement() {
        String originalArchiveRoot = Constants.getString("fileArchivDefaultDirPath");
        try (var uploads = mockStatic(AdminUploadServlet.class)) {
            uploads.when(() -> AdminUploadServlet.getTempFileSize("key")).thenReturn(128L);
            Constants.setString("fileArchivDefaultDirPath", "/custom/archive/");

            Identity user = mock(Identity.class);
            when(user.isAdmin()).thenReturn(true);
            when(user.isEnabledItem("cmp_file_archiv")).thenReturn(true);
            when(user.isFolderWritable("/custom/archive/reports/")).thenReturn(true);

            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setRequestURI("/admin/upload/overwrite");
            request.addHeader("referer", "https://example.test/apps/file-archive/admin/");
            request.getSession().setAttribute(Constants.USER_KEY, user);
            request.addParameter(FileArchiveBulkUploadOptions.PARAM_SAVE_LATER, "true");
            request.addParameter(FileArchiveBulkUploadOptions.PARAM_DATE_UPLOAD_LATER,
                Long.toString(System.currentTimeMillis() + 3_600_000L));
            request.addParameter(FileArchiveBulkUploadOptions.PARAM_EMAILS, "admin@example.com");

            JSONObject response = new JSONObject(new AdminUploadController().overwrite(
                "key", "/custom/archive/reports/", "document.pdf", "fileArchive", request));

            assertFalse(response.getBoolean("success"));
            assertEquals(Prop.getInstance(request).getText(FileArchiveBulkUploadOptions.ERROR_SAVE_LATER_REPLACE),
                response.getString("error"));
        } finally {
            Constants.setString("fileArchivDefaultDirPath", originalArchiveRoot);
        }
    }

    /** A staged file can disappear between conflict validation and the move. */
    @Test
    void overwriteReportsMissingStagedFile() throws Exception {
        Identity user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.isFolderWritable("/files/")).thenReturn(true);
        when(user.isEnabledItem("editor_unlimited_upload")).thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/upload/overwrite");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        try (var uploads = mockStatic(AdminUploadServlet.class)) {
            uploads.when(() -> AdminUploadServlet.getTempFileSize("key")).thenReturn(1L);
            uploads.when(() -> AdminUploadServlet.moveAndReplaceFile("key", "/files/", "test.txt")).thenReturn(null);

            JSONObject response = new JSONObject(new AdminUploadController().overwrite("key", "/files/",
                    "test.txt", "file", request));
            uploads.verify(() -> AdminUploadServlet.moveAndReplaceFile("key", "/files/", "test.txt"));
            assertFalse(response.getBoolean("success"));
            assertEquals("multiple_files_upload.upload_error", response.getString("error"));
        }
    }

    private void assertInvalidFolder(String json) {
        JSONObject response = new JSONObject(json);
        assertFalse(response.getBoolean("success"));
        assertEquals(AdminUploadValidator.ERROR_INVALID_FOLDER,
            response.getString("error"));
    }
}
