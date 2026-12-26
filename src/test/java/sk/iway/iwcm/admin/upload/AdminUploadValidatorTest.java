package sk.iway.iwcm.admin.upload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.test.BaseWebjetTest;

class AdminUploadValidatorTest extends BaseWebjetTest {

    private Identity user;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.getWritableFolders()).thenReturn("*");
        when(user.isFolderWritable(anyString())).thenCallRealMethod();
        when(user.isEnabledItem("editor_unlimited_upload")).thenReturn(true);

        MockHttpServletRequest mockRequest = new MockHttpServletRequest();
        mockRequest.setRequestURI("/admin/upload/overwrite");
        request = mockRequest;
    }

    @ParameterizedTest
    @ValueSource(strings = { "/images/", "/images/gallery/", "/files/docs/", "/shared/" })
    void allowsWritableUploadFolders(String folder) {
        assertNull(validate(folder, "photo.jpg"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/templates/", "/imagesX/", "/files-backup/", "/sharedX/",
        "/images/../templates/", "/images\\..\\templates\\"
    })
    void rejectsFoldersOutsideAllowedRoots(String folder) {
        assertEquals(AdminUploadValidator.ERROR_INVALID_FOLDER, validate(folder, "photo.jpg"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "shell.jsp", "shell.jspx", "shell.php7", "payload.jar" })
    void rejectsForbiddenFileTypes(String fileName) {
        assertEquals(AdminUploadValidator.ERROR_INVALID_FILE, validate("/images/", fileName));
    }

    @Test
    void rejectsFolderWithoutWritePermission() {
        when(user.getWritableFolders()).thenReturn("/images/other/");

        assertEquals(AdminUploadValidator.ERROR_INVALID_FOLDER,
            validate("/images/gallery/", "photo.jpg"));
    }

    @Test
    void protectedFolderExceptionAppliesOnlyToChunkUpload() {
        when(user.getWritableFolders()).thenReturn("/images/other/");

        assertNull(AdminUploadValidator.validateChunk(
            "/files/protected/upload/", "photo.jpg", "file", 0, false, user, request));
        assertEquals(AdminUploadValidator.ERROR_INVALID_FOLDER,
            AdminUploadValidator.validateChunk(
                "/files/protected/upload/", "photo.jpg", "file", 0, true, user, request));
        assertEquals(AdminUploadValidator.ERROR_INVALID_FOLDER,
            AdminUploadValidator.validateConflict(
                "/files/protected/upload/", "photo.jpg", "file", 0, user, request));
    }

    /** Planned uploads share ordinary folder and file checks without page edit permissions. */
    @Test
    void validatesPlannedUploadsThroughCommonChecks() {
        String folder = "/files/protected/planned-changes/42/images/gallery/";
        when(user.getWritableFolders()).thenReturn("/images/gallery/");
        when(user.isEnabledItem("pageSave")).thenReturn(false);
        assertNull(validate(folder, "photo.jpg"));
        assertNull(validate(folder.substring(0, folder.length() - 1), "photo.jpg"));
        assertEquals(AdminUploadValidator.ERROR_INVALID_FILE, validate(folder, "shell.php7"));
        when(user.getWritableFolders()).thenReturn("/images/other/");
        assertEquals(AdminUploadValidator.ERROR_INVALID_FOLDER, validate(folder, "photo.jpg"));
    }

    @Test
    void archiveChunkUsesOnlyDestinationIndependentValidation() {
        MockHttpServletRequest chunkRequest = new MockHttpServletRequest();
        chunkRequest.setRequestURI("/admin/upload/chunk");

        assertNull(AdminUploadValidator.validateUserAndFile(
            "document.pdf", "fileArchive", 0, user, chunkRequest));
        assertEquals(AdminUploadValidator.ERROR_INVALID_FOLDER,
            AdminUploadValidator.validateChunk(
                "files/archiv/", "document.pdf", "fileArchive", 0, true, user, chunkRequest));
        assertEquals(AdminUploadValidator.ERROR_INVALID_FILE,
            AdminUploadValidator.validateUserAndFile(
                "shell.jspx", "fileArchive", 0, user, chunkRequest));

        Identity nonAdmin = mock(Identity.class);
        assertEquals("admin.logon.timeoutTitle", AdminUploadValidator.validateUserAndFile(
            "document.pdf", "fileArchive", 0, nonAdmin, chunkRequest));
    }

    @Test
    void normalizesFolderAndFileName() {
        assertEquals("/images/gallery/",
            AdminUploadValidator.normalizeDestinationFolder("/images/gallery"));
        assertEquals("photo.jpg", AdminUploadValidator.normalizeFileName("Photo.JPG"));
    }

    private String validate(String folder, String fileName) {
        return AdminUploadValidator.validateConflict(folder, fileName, "file", 0, user, request);
    }
}
