package sk.iway.iwcm.stripes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.StrictBinding;
import net.sourceforge.stripes.controller.StripesFilter;
import net.sourceforge.stripes.controller.StripesRequestWrapper;
import net.sourceforge.stripes.validation.ValidationErrors;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.gallery.GalleryService;
import sk.iway.iwcm.components.appuser.UserApp;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.AuthorizeAction;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

class RegUserActionTest extends BaseWebjetTest {

    private static final String ALLOW_SAVE_OTHER_USER = "RegUserAction.ALLOW_SAVE_OTHER_USER";
    private static final String PHOTO_DIR = "/images/gallery/user";
    private static final String PHOTO_NAME_PATTERN = "profile-[a-zA-Z0-9]{32}\\.jpg";
    private static final String PREVIOUS_NAME = "profile-0123456789abcdef0123456789abcdef.jpg";
    private static final String PREVIOUS_PHOTO = PHOTO_DIR + "/" + PREVIOUS_NAME;
    private static final String PREVIOUS_ORIGINAL = PHOTO_DIR + "/o_" + PREVIOUS_NAME;
    private static final String PREVIOUS_THUMBNAIL = PHOTO_DIR + "/s_" + PREVIOUS_NAME;
    private static final String PHOTO_REFERENCES = "SELECT COUNT(*) FROM users WHERE photo IN (?, ?, ?)";
    private final MockHttpServletRequest request = new MockHttpServletRequest(Constants.getServletContext());
    private final ActionBeanContext context = new ActionBeanContext();
    private final UserGroupsDB groups = mock(UserGroupsDB.class);

    static Stream<RegUserAction> actions() {
        return Stream.of(new RegUserAction(), new RegUserAjaxAction());
    }

    static Stream<Arguments> photoCases() {
        return Stream.of(
                Arguments.of(new RegUserAction(), false),
                Arguments.of(new RegUserAjaxAction(), false),
                Arguments.of(new RegUserAction(), true),
                Arguments.of(new RegUserAjaxAction(), true));
    }

    @Test
    void bindingMatchesEditorProfileAndCustomFormFields() throws Exception {
        var options = UserApp.class.getDeclaredField("show").getAnnotation(DataTableColumn.class).editor()[0].options();
        Set<String> fields = new HashSet<>();
        for (var option : options) {
            // Password confirmation is read directly from the request.
            if ("password2".equals(option.value())) continue;
            fields.add("userImage".equals(option.value()) ? "userImage" : "usr." + option.value());
        }
        fields.add("usr.oldPassword");
        // Custom registration forms may use aliases and a separate delivery address.
        fields.addAll(Set.of(
                "usr.emailAddress", "usr.PSC",
                "usr.deliveryFirstName", "usr.deliveryLastName", "usr.deliveryCompany", "usr.deliveryAdress",
                "usr.deliveryCity", "usr.deliveryPsc", "usr.deliveryCountry", "usr.deliveryPhone"));

        var binding = RegUserAction.class.getAnnotation(StrictBinding.class);
        assertNotNull(binding);
        assertEquals(StrictBinding.Policy.DENY, binding.defaultPolicy());
        assertEquals(fields, Set.of(binding.allow()));
    }

    @ParameterizedTest
    @MethodSource("actions")
    void customFormsBindAliasesAndSeparateDeliveryAddress(RegUserAction action) throws Exception {
        request.addParameter("usr.emailAddress", "Customer@Example.ORG");
        request.addParameter("usr.adress", "10 Main Street");
        request.addParameter("usr.PSC", "01234");
        request.addParameter("usr.deliveryFirstName", "Alice");
        request.addParameter("usr.deliveryLastName", "Smith");
        request.addParameter("usr.deliveryCompany", "Example Ltd");
        request.addParameter("usr.deliveryAdress", "20 River Road");
        request.addParameter("usr.deliveryCity", "London");
        request.addParameter("usr.deliveryPsc", "SW1A 1AA");
        request.addParameter("usr.deliveryCountry", "GB");
        request.addParameter("usr.deliveryPhone", "+44123456789");

        bind(action);

        UserDetails user = action.getUsr();
        assertEquals("customer@example.org", user.getEmail());
        assertEquals(user.getEmail(), user.getEmailAddress());
        assertEquals("10 Main Street", user.getAdress());
        assertEquals("01234", user.getZip());
        assertEquals(user.getZip(), user.getPSC());
        assertEquals("Alice", user.getDeliveryFirstName());
        assertEquals("Smith", user.getDeliveryLastName());
        assertEquals("Example Ltd", user.getDeliveryCompany());
        assertEquals("20 River Road", user.getDeliveryAdress());
        assertEquals("London", user.getDeliveryCity());
        assertEquals("SW1A 1AA", user.getDeliveryPsc());
        assertEquals("GB", user.getDeliveryCountry());
        assertEquals("+44123456789", user.getDeliveryPhone());
    }

    @ParameterizedTest
    @MethodSource("photoCases")
    void registrationPhotoStaysInGalleryRegardlessOfLogin(RegUserAction action, boolean externalStorage,
            @TempDir File storage) throws Exception {
        String login = "../team\\member?tag";
        request.setAttribute("includePageParams", "groupIds=,loginNewUser=false");
        request.addParameter("usr.login", login);
        bind(action);
        FileBean image = mock(FileBean.class);
        when(image.getFileName()).thenReturn("portrait.png");
        when(image.getInputStream()).thenReturn(InputStream.nullInputStream());
        StripesFilter.getConfiguration().getActionBeanPropertyBinder().bind(action, "userImage", image);

        try (var root = useWebRoot(storage.toPath()); var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var files = mockStatic(IwcmFsDB.class); var gallery = mockStatic(GalleryDB.class);
             var welcome = mockStatic(AuthorizeAction.class)) {
            constants.when(() -> Constants.getString("cloudStaticFilesDir")).thenReturn(
                    externalStorage ? storage + File.separator : "");
            submit(action);

            var destination = ArgumentCaptor.forClass(File.class);
            files.verify(() -> IwcmFsDB.writeFiletoDest(any(InputStream.class), destination.capture(), anyInt()));
            File photo = destination.getValue();
            assertEquals(new File(Tools.getRealPath(PHOTO_DIR)), photo.getParentFile());
            assertTrue(photo.getName().matches(PHOTO_NAME_PATTERN), photo::getName);
            assertEquals(PHOTO_DIR + "/" + photo.getName(), action.getUsr().getPhoto());
            assertEquals(login, action.getUsr().getLogin());
        }
    }

    @ParameterizedTest
    @CsvSource({"S, 128, 64", "S, 48, 48", "S, 12, 12", "C, 12, 12", "N, 128, 128"})
    void acceptsProcessedPhoto(String mode, int width, int expectedWidth, @TempDir Path webRoot) throws Exception {
        RegUserAction action = new RegUserAction();
        try (var root = useWebRoot(webRoot); var gallery = photoGallery(null); var pool = mockStatic(DBPool.class);
             var service = mockStatic(GalleryService.class); var queries = mockConstruction(SimpleQuery.class)) {
            photoGallerySettings(pool, PHOTO_DIR, mode, null);
            Path folder = preparePhotoUpload(action, webRoot, width, width);
            submit(action);

            assertNull(request.getAttribute("errorText"));
            String name = Path.of(action.getUsr().getPhoto()).getFileName().toString();
            assertTrue(name.matches(PHOTO_NAME_PATTERN), name);
            assertEquals(expectedWidth, ImageIO.read(folder.resolve(name).toFile()).getWidth());
            for (String prefix : new String[]{"", "o_", "s_"}) {
                assertFalse(Files.exists(folder.resolve(prefix + PREVIOUS_NAME)));
            }
            if ("N".equals(mode)) {
                assertFalse(Files.exists(folder.resolve("o_" + name)));
                assertFalse(Files.exists(folder.resolve("s_" + name)));
            } else {
                assertEquals(width, ImageIO.read(folder.resolve("o_" + name).toFile()).getWidth());
                assertEquals(Math.min(32, width), ImageIO.read(folder.resolve("s_" + name).toFile()).getWidth());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {PHOTO_DIR, "/images/gallery"})
    void profilePhotoUsesSquareThumbnailAndPreservesLargeImageAspectRatio(String settingsDir, @TempDir Path webRoot) throws Exception {
        RegUserAction action = new RegUserAction();
        try (var root = useWebRoot(webRoot); var gallery = photoGallery(null); var pool = mockStatic(DBPool.class);
             var service = mockStatic(GalleryService.class); var queries = mockConstruction(SimpleQuery.class)) {
            photoGallerySettings(pool, settingsDir, "C", "W");
            Path folder = preparePhotoUpload(action, webRoot, 128, 96);

            submit(action);

            assertNull(request.getAttribute("errorText"));
            String name = Path.of(action.getUsr().getPhoto()).getFileName().toString();
            BufferedImage thumbnail = ImageIO.read(folder.resolve("s_" + name).toFile());
            assertEquals(32, thumbnail.getWidth());
            assertEquals(32, thumbnail.getHeight());
            BufferedImage large = ImageIO.read(folder.resolve(name).toFile());
            assertEquals(64, large.getWidth());
            assertEquals(48, large.getHeight());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "S, unreadable, false", "N, unreadable, false", "N, unreadable, true",
            "S, original, false", "S, normal, false", "S, thumbnail, false", "C, thumbnail, false"
    })
    void failedPhotoUploadKeepsPreviousPhotoAndRemovesNewFiles(String mode, String failure, boolean inherited,
            @TempDir Path webRoot) throws Exception {
        RegUserAction action = new RegUserAjaxAction();
        try (var root = useWebRoot(webRoot); var gallery = photoGallery(failure); var service = mockStatic(GalleryService.class);
             var props = mockMessages(); var users = mockStatic(UsersDB.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var queries = mockConstruction(SimpleQuery.class); var pool = mockStatic(DBPool.class)) {
            photoGallerySettings(pool, inherited ? "/images/gallery" : PHOTO_DIR, mode, null);
            Path folder = preparePhotoUpload(action, webRoot, "unreadable".equals(failure) ? 0 : 12, 12);
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);

            action.bSubmit();

            users.verify(() -> UsersDB.saveUser(any()), times(0));
            assertTrue(queries.constructed().isEmpty());
            assertEquals("multiple_files_upload.upload_error", request.getAttribute("errorText"));
            assertTrue(context.getValidationErrors().containsKey(ValidationErrors.GLOBAL_ERROR));
            assertNull(request.getAttribute("RegUserActionsaveOK"));
            assertEquals(PREVIOUS_PHOTO, action.getUsr().getPhoto());
            try (var files = Files.list(folder)) {
                assertEquals(3, files.count());
            }
            for (String prefix : new String[]{"", "o_", "s_"}) {
                assertEquals("old", Files.readString(folder.resolve(prefix + PREVIOUS_NAME)));
            }
        }
    }

    @ParameterizedTest
    @MethodSource("photoCases")
    void profileWithoutUploadKeepsPhoto(RegUserAction action, boolean saved) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,loginNewUser=false");
        bind(action);
        action.getUsr().setUserId(42);
        action.getUsr().setPhoto(PREVIOUS_PHOTO);
        try (var gallery = mockStatic(GalleryDB.class)) {
            submit(action, saved);
            assertEquals(PREVIOUS_PHOTO, action.getUsr().getPhoto());
            gallery.verifyNoInteractions();
        }
    }

    private static AutoCloseable useWebRoot(Path webRoot) {
        String oldBasePath = System.setProperty("webjetTestBasepath", webRoot.toString());
        return () -> {
            if (oldBasePath == null) System.clearProperty("webjetTestBasepath");
            else System.setProperty("webjetTestBasepath", oldBasePath);
        };
    }

    private Path preparePhotoUpload(RegUserAction action, Path webRoot, int width, int height) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,loginNewUser=false");
        bind(action);
        action.getUsr().setUserId(42);
        action.getUsr().setPhoto(PREVIOUS_PHOTO);
        Path folder = Files.createDirectories(Path.of(Tools.getRealPath(PHOTO_DIR)));
        for (String prefix : new String[]{"", "o_", "s_"}) Files.writeString(folder.resolve(prefix + PREVIOUS_NAME), "old");
        Path upload = webRoot.resolve("portrait.jpg");
        if (width == 0) Files.writeString(upload, "unreadable");
        else ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpg", upload.toFile());
        action.setUserImage(new FileBean(upload.toFile(), "image/jpeg", "portrait.jpg"));
        return folder;
    }

    private static Connection photoGallerySettings(MockedStatic<DBPool> pool, String directory, String mode, String normalMode)
            throws Exception {
        // Only the configured directory has a row. GalleryDB resolves inherited settings itself.
        Connection db = mock(Connection.class);
        pool.when(DBPool::getConnection).thenReturn(db);
        PreparedStatement lookup = mock(PreparedStatement.class);
        when(db.prepareStatement(contains("FROM gallery_dimension"))).thenReturn(lookup);
        var path = ArgumentCaptor.forClass(String.class);
        doNothing().when(lookup).setString(eq(1), path.capture());
        ResultSet row = mock(ResultSet.class);
        when(lookup.executeQuery()).thenReturn(row);
        when(row.next()).thenAnswer(call -> directory.equals(path.getValue()));
        when(row.getInt("image_width")).thenReturn(32);
        when(row.getInt("image_height")).thenReturn(32);
        when(row.getInt("normal_width")).thenReturn(64);
        when(row.getInt("normal_height")).thenReturn(64);
        when(row.getString("resize_mode")).thenReturn(mode);
        when(row.getString("resize_mode_normal")).thenReturn(normalMode);
        return db;
    }

    private static MockedStatic<GalleryDB> photoGallery(String failedCopy) {
        // Keep the actual file operations and both resizing passes independent of ImageMagick.
        return mockStatic(GalleryDB.class, call -> switch (call.getMethod().getName()) {
            case "getImageMagicDir" -> "";
            case "setImage", "getImageId" -> 0;
            case "copyFile" -> {
                // Simulate a failure after writing the destination so cleanup must remove it.
                String name = Path.of((String) call.getArgument(1)).getFileName().toString();
                String variant = "normal";
                if (name.startsWith("o_")) variant = "original";
                if (name.startsWith("s_")) variant = "thumbnail";
                yield (boolean) call.callRealMethod() && !variant.equals(failedCopy);
            }
            default -> call.callRealMethod();
        });
    }

    @ParameterizedTest
    @MethodSource("actions")
    void replacesPreviousPhotoAfterUserSave(RegUserAction action, @TempDir Path webRoot) throws Exception {
        try (var queries = mockConstruction(SimpleQuery.class)) {
            checkPhotoReplacement(action, webRoot, PREVIOUS_PHOTO, true, true);
            assertEquals(1, queries.constructed().size());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            PHOTO_DIR + "/admin.jpg", PHOTO_DIR + "/s_arnoldschwarzenegger.jpg",
            PHOTO_DIR + "/0123456789abcdef0123456789abcdef.jpg", PHOTO_DIR + "/profile-custom.jpg",
            PHOTO_DIR + "/profile-0123456789abcdef0123456789abcdef.png",
            PHOTO_DIR + "/nested/" + PREVIOUS_NAME, "/images/gallery/other/" + PREVIOUS_NAME
    })
    void keepsUnmanagedPhotoAndItsVariantsAfterReplacement(String previousPhoto, @TempDir Path webRoot) throws Exception {
        try (var queries = mockConstruction(SimpleQuery.class)) {
            checkPhotoReplacement(new RegUserAction(), webRoot, previousPhoto, true, false);
            assertTrue(queries.constructed().isEmpty());
        }
    }

    @ParameterizedTest
    @MethodSource("photoCases")
    void failedUserSaveRemovesOnlyUnreferencedUpload(RegUserAction action, boolean registration,
            @TempDir Path webRoot) throws Exception {
        try (var root = useWebRoot(webRoot); var gallery = photoGallery(null);
             var service = mockStatic(GalleryService.class); var queries = mockConstruction(SimpleQuery.class);
             var pool = mockStatic(DBPool.class)) {
            Path folder = preparePhotoUpload(action, webRoot, 128, 128);
            if (registration) {
                action.getUsr().setUserId(-1);
                action.getUsr().setPhoto("");
            }
            String previous = action.getUsr().getPhoto();
            gallery.when(() -> GalleryDB.getImageId(eq(PHOTO_DIR), anyString())).thenReturn(456);
            Connection db = photoGallerySettings(pool, PHOTO_DIR, "S", null);
            PreparedStatement delete = mock(PreparedStatement.class);
            when(db.prepareStatement(contains("DELETE FROM gallery WHERE image_id=?"))).thenReturn(delete);

            submit(action, false);

            assertEquals("components.user.newuser.errorSavingUser", request.getAttribute("errorText"));
            assertEquals(previous, action.getUsr().getPhoto());
            var name = ArgumentCaptor.forClass(String.class);
            gallery.verify(() -> GalleryDB.getImageId(eq(PHOTO_DIR), name.capture()));
            String uploaded = name.getValue();
            assertTrue(uploaded.matches(PHOTO_NAME_PATTERN), uploaded);
            gallery.verify(() -> GalleryDB.setImage(PHOTO_DIR, uploaded), atLeastOnce());
            assertEquals(1, queries.constructed().size());
            verify(queries.constructed().get(0)).forInt(PHOTO_REFERENCES, PHOTO_DIR + "/" + uploaded,
                    PHOTO_DIR + "/o_" + uploaded, PHOTO_DIR + "/s_" + uploaded);
            verify(delete).setInt(1, 456);
            verify(delete).execute();
            for (String prefix : new String[]{"", "o_", "s_"}) {
                assertFalse(Files.exists(folder.resolve(prefix + uploaded)));
                assertEquals("old", Files.readString(folder.resolve(prefix + PREVIOUS_NAME)));
            }
        }
    }

    @ParameterizedTest
    @MethodSource("actions")
    void failedUserSaveKeepsPhotoAlreadyReferencedByProfile(RegUserAction action, @TempDir Path webRoot) throws Exception {
        // A password change can fail after the profile update has already persisted the new photo.
        try (var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                when(query.forInt(eq(PHOTO_REFERENCES), anyString(), anyString(), anyString())).thenReturn(1))) {
            checkPhotoReplacement(action, webRoot, PREVIOUS_PHOTO, false, false);
            String uploaded = action.getUsr().getPhoto();
            assertEquals(1, queries.constructed().size());
            verify(queries.constructed().get(0)).forInt(PHOTO_REFERENCES, uploaded,
                    GalleryDB.getImagePathPrefix("o_", uploaded), GalleryDB.getImagePathPrefix("s_", uploaded));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {PREVIOUS_THUMBNAIL, PREVIOUS_ORIGINAL})
    void removesUnusedPhotoWhenProfileStoredAVariant(String previousPhoto, @TempDir Path webRoot) throws Exception {
        try (var queries = mockConstruction(SimpleQuery.class)) {
            checkPhotoReplacement(new RegUserAction(), webRoot, previousPhoto, true, true);
            verify(queries.constructed().get(0)).forInt(PHOTO_REFERENCES, PREVIOUS_PHOTO, PREVIOUS_ORIGINAL, PREVIOUS_THUMBNAIL);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {PREVIOUS_PHOTO, PREVIOUS_THUMBNAIL, PREVIOUS_ORIGINAL})
    void keepsAllPhotoVariantsWhileAnyAccountReferencesOne(String previousPhoto, @TempDir Path webRoot) throws Exception {
        try (var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                when(query.forInt(PHOTO_REFERENCES, PREVIOUS_PHOTO, PREVIOUS_ORIGINAL, PREVIOUS_THUMBNAIL)).thenReturn(1))) {
            checkPhotoReplacement(new RegUserAction(), webRoot, previousPhoto, true, false);
            assertEquals(1, queries.constructed().size());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {PREVIOUS_PHOTO, PREVIOUS_THUMBNAIL, PREVIOUS_ORIGINAL})
    void keepsAllVariantsOfDefaultPhoto(String defaultPhoto, @TempDir Path webRoot) throws Exception {
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var queries = mockConstruction(SimpleQuery.class)) {
            constants.when(() -> Constants.getString("ntlmDefaultUserPhoto")).thenReturn(defaultPhoto);
            checkPhotoReplacement(new RegUserAction(), webRoot, PREVIOUS_PHOTO, true, false);
            assertTrue(queries.constructed().isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void keepsBothPhotosWhenReferenceCheckFails(boolean saved, @TempDir Path webRoot) throws Exception {
        try (var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                when(query.forInt(eq(PHOTO_REFERENCES), anyString(), anyString(), anyString()))
                        .thenThrow(new IllegalStateException("Photo lookup failed")))) {
            checkPhotoReplacement(new RegUserAjaxAction(), webRoot, PREVIOUS_PHOTO, saved, false);
            assertEquals(1, queries.constructed().size());
        }
    }

    private void checkPhotoReplacement(RegUserAction action, Path webRoot, String previousPhoto, boolean saved,
            boolean expectDeleted) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,loginNewUser=false");
        bind(action);
        UserDetails user = new UserDetails();
        user.setUserId(42);
        user.setLogin("alice");
        user.setPhoto(previousPhoto);
        action.setUser(user);
        FileBean image = mock(FileBean.class);
        when(image.getFileName()).thenReturn("portrait.jpg");
        when(image.getInputStream()).thenReturn(InputStream.nullInputStream());
        StripesFilter.getConfiguration().getActionBeanPropertyBinder().bind(action, "userImage", image);

        try (var root = useWebRoot(webRoot); var files = mockStatic(IwcmFsDB.class);
             var gallery = mockStatic(GalleryDB.class); var pool = mockStatic(DBPool.class)) {
            gallery.when(() -> GalleryDB.getImagePathPrefix(any(), anyString())).thenCallRealMethod();
            gallery.when(() -> GalleryDB.getImageId(PHOTO_DIR, PREVIOUS_NAME)).thenReturn(123);
            gallery.when(() -> GalleryDB.removeImage(anyInt(), anyString(), anyString(), any(), any())).thenCallRealMethod();
            Connection db = mock(Connection.class);
            PreparedStatement delete = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement(contains("DELETE FROM gallery WHERE image_id=?"))).thenReturn(delete);

            Files.createDirectories(Path.of(Tools.getRealPath(PHOTO_DIR)));
            Path previous = Path.of(Tools.getRealPath(GalleryDB.getImagePathPrefix(null, previousPhoto)));
            Files.createDirectories(previous.getParent());
            for (String prefix : new String[]{"", "s_", "o_"}) {
                Files.writeString(previous.resolveSibling(prefix + previous.getFileName()), "old");
            }
            files.when(() -> IwcmFsDB.writeFiletoDest(any(InputStream.class), any(File.class), anyInt()))
                    .thenAnswer(invocation -> {
                        Files.write(((File) invocation.getArgument(1)).toPath(), new byte[]{1});
                        return null;
                    });

            submit(action, saved);

            assertEquals(saved, "true".equals(request.getAttribute("RegUserActionsaveOK")));
            gallery.verify(() -> GalleryDB.removeImage(anyInt(), anyString(), anyString(), any(), any()), times(expectDeleted ? 1 : 0));
            verify(delete, times(expectDeleted ? 1 : 0)).setInt(1, 123);
            verify(delete, times(expectDeleted ? 1 : 0)).execute();
            for (String prefix : new String[]{"", "s_", "o_"}) {
                Path variant = previous.resolveSibling(prefix + previous.getFileName());
                if (expectDeleted) assertTrue(Files.notExists(variant), variant::toString);
                else assertEquals("old", Files.readString(variant), variant::toString);
            }
            assertTrue(action.getUsr().getPhoto().matches(PHOTO_DIR + "/" + PHOTO_NAME_PATTERN));
            assertTrue(Files.exists(Path.of(Tools.getRealPath(action.getUsr().getPhoto()))));
        }
    }

    @ParameterizedTest
    @MethodSource("actions")
    void registrationOnlyBindsProfileFields(RegUserAction action) throws Exception {
        request.addParameter("usr.firstName", "Alice");
        request.addParameter("usr.email", "Alice@Example.ORG");
        request.addParameter("usr.zip", "01234");
        request.addParameter("usr.fieldE", "Profile value");
        request.addParameter("usr.admin", "true");
        request.addParameter("usr.authorized", "true");
        request.addParameter("usr.userId", "87");
        request.addParameter("usr.userGroupsIds", "12");
        request.addParameter("usr.editableGroups", "13");
        request.addParameter("usr.editablePages", "14");
        request.addParameter("usr.writableFolders", "/files/example/");
        request.addParameter("usr.fax", "21");
        request.addParameter("usr.position", "22");
        request.addParameter("usr.parentId", "23");
        request.addParameter("usr.photo", "/images/example.jpg");

        bind(action);

        UserDetails user = action.getUsr();
        assertEquals("Alice", user.getFirstName());
        assertEquals("alice@example.org", user.getEmail());
        assertEquals("01234", user.getPSC());
        assertEquals("Profile value", user.getFieldE());
        assertFalse(user.isAdmin());
        assertFalse(user.isAuthorized());
        assertEquals(-1, user.getUserId());
        assertEquals("", user.getUserGroupsIds());
        assertNull(user.getEditableGroups());
        assertNull(user.getEditablePages());
        assertNull(user.getWritableFolders());
        assertEquals("", user.getFaxId());
        assertEquals("", user.getPositionId());
        assertEquals(0, user.getParentId());
        assertEquals("", user.getPhoto());
    }

    @ParameterizedTest
    @MethodSource("actions")
    void profileKeepsStoredIdentityAndPermissions(RegUserAction action) throws Exception {
        UserDetails stored = new UserDetails();
        stored.setUserId(42);
        stored.setAdmin(true);
        stored.setUserGroupsIds("5,6");
        stored.setEditableGroups("7");
        stored.setEditablePages("8");
        stored.setWritableFolders("/files/profile/");

        request.addParameter("usr.oldPassword", "current");
        request.addParameter("usr.adress", "New address");
        request.addParameter(ALLOW_SAVE_OTHER_USER, "true");
        request.addParameter("usr.userId", "87");
        request.addParameter("usr.admin", "false");
        request.addParameter("usr.userGroupsIds", "12");
        request.addParameter("usr.editableGroups", "13");
        request.addParameter("usr.editablePages", "14");
        request.addParameter("usr.writableFolders", "/files/other/");

        bindProfile(action, stored);

        assertNull(request.getAttribute(ALLOW_SAVE_OTHER_USER));
        UserDetails user = action.getUsr();
        assertEquals("current", user.getOldPassword());
        assertEquals("New address", user.getAdress());
        assertEquals(42, user.getUserId());
        assertTrue(user.isAdmin());
        assertEquals("5,6", user.getUserGroupsIds());
        assertEquals("7", user.getEditableGroups());
        assertEquals("8", user.getEditablePages());
        assertEquals("/files/profile/", user.getWritableFolders());
    }

    @ParameterizedTest
    @MethodSource("actions")
    void teacherCanEditStudentWithSessionPermission(RegUserAction action) throws Exception {
        Identity teacher = mock(Identity.class);
        UserDetails student = new UserDetails();
        student.setUserId(87);
        request.addParameter("usr.firstName", "Alice");
        request.addParameter("usr.admin", "true");

        bindDelegatedEdit(action, teacher, student);

        assertSame(student, action.getUsr());
        assertEquals("true", request.getAttribute(ALLOW_SAVE_OTHER_USER));
        assertEquals("Alice", student.getFirstName());
        assertFalse(student.isAdmin());
        ValidationErrors errors = validateProfile(action);
        assertTrue(errors.isEmpty(), errors::toString);
        submit(action);
    }

    @ParameterizedTest
    @MethodSource("actions")
    void delegatedEditRejectsAdministratorEvenForAdminEditor(RegUserAction action) throws Exception {
        Identity editor = mock(Identity.class);
        when(editor.isAdmin()).thenReturn(true);
        when(editor.isEnabledItem("users.edit_admins")).thenReturn(true);
        UserDetails target = new UserDetails();
        target.setUserId(87);
        target.setAdmin(true);
        target.setFirstName("Original");
        request.addParameter("usr.firstName", "Changed");
        request.addParameter("usr.admin", "false");

        bindDelegatedEdit(action, editor, target);

        assertEquals("Original", target.getFirstName());
        assertTrue(target.isAdmin());
        assertInvalidTarget(action);
    }

    @Test
    void delegatedEditRejectsUnavailableUser() throws Exception {
        RegUserAction action = new RegUserAction();
        bindDelegatedEdit(action, mock(Identity.class), null);
        assertInvalidTarget(action);
    }

    @Test
    void ownAdminProfileStillRequiresOldPasswordWithSessionPermission() throws Exception {
        RegUserAction action = new RegUserAction();
        UserDetails admin = new UserDetails();
        admin.setUserId(42);
        admin.setAdmin(true);
        admin.setFirstName("Alice");
        request.getSession().setAttribute(ALLOW_SAVE_OTHER_USER, true);
        request.addParameter("usr.userId", "42");

        bindProfile(action, admin);

        assertNull(request.getAttribute(ALLOW_SAVE_OTHER_USER));
        assertTrue(action.getUsr().isAdmin());
        assertTrue(validateProfile(action).containsKey("user.oldPassword"));
    }

    @Test
    void missingProfileCannotTurnIntoRegistration() throws Exception {
        Identity editor = mock(Identity.class);
        when(editor.getUserId()).thenReturn(42);
        RegUserAction action = new RegUserAction();
        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(context)).thenReturn(editor);
            bind(action);
        }
        assertInvalidTarget(action);
    }

    @Test
    void profileOnlyChangesGroupsOfferedForSelfService() throws Exception {
        request.setAttribute("includePageParams", "groupIds=2,groupIdsEditable=3+4+5+6");
        request.addParameter("user_group_id", "3", "5", "7");
        request.addParameter("usr.admin", "true");
        request.addParameter("usr.authorized", "true");
        request.addParameter("usr.userGroupsIds", "7");
        group(2, true);
        group(3, true);
        group(4, true);
        group(5, false);
        group(6, false);
        group(7, true);
        RegUserAction action = new RegUserAction();
        UserDetails user = new UserDetails();
        user.setUserId(42);
        user.setUserGroupsIds("4,6,8");
        user.setAuthorized(false);
        bindProfile(action, user);

        submit(action);

        assertEquals(Set.of("2", "3", "6", "8"), Set.of(user.getUserGroupsIds().split(",")));
        assertFalse(user.isAdmin());
        assertFalse(user.isAuthorized());
    }

    @ParameterizedTest
    @CsvSource({
        "false, false, true,  saveSuccess_notlogged",
        "true,  false, false, auth_email_sent",
        "false, true,  false, user_auth_email_sent",
        "true,  true,  false, auth_email_sent"
    })
    void registrationAppliesApprovalRulesOnlyToConfiguredGroups(boolean approve, boolean verifyEmail,
            boolean authorized, String message) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,groupIdsEditable=3,loginNewUser=false");
        request.addParameter("user_group_id", "3", "7");
        group(1, true);
        UserGroupDetails selected = group(3, true);
        selected.setRequireApprove(approve);
        selected.setRequireEmailVerification(verifyEmail);
        group(7, true).setRequireApprove(true);
        RegUserAction action = new RegUserAction();
        bind(action);

        try (var constants = trustedRegistrationSite(); var mail = mockStatic(RegUserAction.class); var welcome = mockStatic(AuthorizeAction.class)) {
            mail.when(() -> RegUserAction.sendNotAuthorizedInfoEmail(anyInt(), anyString(), any(DocDetails.class), any(), eq(RegUserAction.Verification.EMAIL_ONLY), eq("https://portal.example")))
                    .thenReturn(true);
            submit(action);
            if (approve) mail.verifyNoInteractions();
        }

        assertEquals("3", action.getUsr().getUserGroupsIds());
        assertEquals(authorized, action.getUsr().isAuthorized());
        assertEquals("components.user.newuser." + message, request.getAttribute("regUserMessageKey"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "requireEmailVerification=true",
        "requireEmailVerification=true,notAuthorizedEmailDocId=123",
        "requireAuthorizationAfterVerification=true,infoemail=approvals@example.org",
        "groupIdsEditable=3,notAuthorizedEmailDocId=123"
    })
    void registrationWithoutTrustedHostStopsBeforeSaving(String options) throws Exception {
        request.setAttribute("includePageParams", "groupIds=," + options);
        request.setServerName("unknown.example");
        request.addParameter("usr.email", "alice@example.org");
        request.addParameter("user_group_id", "3");
        group(3, true).setRequireEmailVerification(true);
        RegUserAction action = new RegUserAction();
        bind(action);

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var props = mockMessages(); var users = mockStatic(UsersDB.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var mail = mockStatic(SendMail.class)) {
            constants.when(() -> Constants.getString("httpServerName")).thenReturn("");
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("portal.example");
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);

            action.bSubmit();

            assertEquals("components.user.newuser.verificationUnavailable", request.getAttribute("errorText"));
            assertNull(request.getAttribute("RegUserActionsaveOK"));
            users.verify(() -> UsersDB.saveUser(any()), times(0));
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(anyInt()), times(0));
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(anyInt(), eq(true)), times(0));
            audit.verifyNoInteractions();
            mail.verifyNoInteractions();
        }
    }

    @Test
    void defaultVerificationEmailUsesConfiguredPublicUrl() throws Exception {
        request.setAttribute("includePageParams", "groupIds=,requireEmailVerification=true");
        request.setServerName("internal.example");
        request.setServerPort(8080);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getString("httpServerName")).thenReturn("https://portal.example/app");
            constants.when(() -> Constants.getInt("httpServerPort")).thenReturn(-1);
            String body = submitRegistrationEmail(null, true, true);
            assertEquals("Verify https://portal.example/app/components/user/authorize.jsp?userId=42&hash=verification-token", body);
        }
    }

    @Test
    void relativeVerificationLinkInTemplateUsesTrustedPortalUrl() throws Exception {
        request.setAttribute("includePageParams", "groupIds=,requireEmailVerification=true,notAuthorizedEmailDocId=123");
        request.setServerName("portal.example");
        request.setContextPath("/app");
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getString("httpServerName")).thenReturn("");
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("portal.example");
            constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("admin.example");
            String body = submitRegistrationEmail("<a href='/activate?hash=!AUTHORIZE_HASH!'>Verify</a>", true, true);
            assertEquals("<a href='https://portal.example/app/activate?hash=verification-token'>Verify</a>", body);
        }
    }

    @ParameterizedTest
    @CsvSource({"true, ''", "false, verification-token"})
    void customRegistrationEmailRespectsAdminApproval(boolean requireApprove, String expectedHash) throws Exception {
        request.setAttribute("includePageParams", "groupIds=3,requireEmailVerification=true,notAuthorizedEmailDocId=123");
        group(3, true).setRequireApprove(requireApprove);

        try (var constants = trustedRegistrationSite()) {
            String body = submitRegistrationEmail("Registration !LOGGED_USER_ID! hash=!AUTHORIZE_HASH!", true, !requireApprove);
            assertEquals("Registration 42 hash=" + expectedHash, body);
        }
        assertEquals(requireApprove ? "components.user.newuser.auth_email_sent" : "components.user.newuser.user_auth_email_sent",
                request.getAttribute("regUserMessageKey"));
    }

    @Test
    void adminApprovalReplacesOnlyActivationLinks() throws Exception {
        request.setAttribute("includePageParams", "groupIds=3,notAuthorizedEmailDocId=123");
        group(3, true).setRequireApprove(true);
        String url = "/components/user/authorize.jsp?userId=!LOGGED_USER_ID!&hash=!AUTHORIZE_HASH!";
        String help = "<a href='/help'>Help</a>";

        String body = submitRegistrationEmail(help + " <a href='" + url + "'>" + url + "</a>", true, false);

        assertEquals(help + " components.user.newuser.auth_email_sent", body);
    }

    @ParameterizedTest
    @CsvSource({
        "false, true,  user_auth_email_sent",
        "false, false, user_auth_email_NOTsent",
        "true,  true,  auth_email_sent"
    })
    void customTemplateWithoutLinkRespectsSelectedGroup(boolean requireApprove, boolean sent, String message) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,groupIdsEditable=3,notAuthorizedEmailDocId=123");
        request.addParameter("user_group_id", "3");
        UserGroupDetails selected = group(3, true);
        selected.setRequireEmailVerification(true);
        selected.setRequireApprove(requireApprove);

        try (var constants = trustedRegistrationSite()) {
            String body = submitRegistrationEmail("Registration received", sent, !requireApprove);
            String expected = "Registration received";
            if (!requireApprove) {
                expected += "<br/><br/>Verify https://portal.example/components/user/authorize.jsp?userId=42&hash=verification-token";
            }
            assertEquals(expected, body);
        }
        assertEquals("components.user.newuser." + message, request.getAttribute("regUserMessageKey"));
    }

    private static MockedStatic<Constants> trustedRegistrationSite() {
        var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
        constants.when(() -> Constants.getString("httpServerName")).thenReturn("https://portal.example");
        return constants;
    }

    private String submitRegistrationEmail(String templateBody, boolean sent, boolean expectHash) throws Exception {
        request.addParameter("usr.email", "alice@example.org");
        RegUserAction action = new RegUserAction();
        bind(action);
        DocDetails template = new DocDetails();
        template.setData(templateBody);
        DocDB docDb = mock(DocDB.class);
        when(docDb.getDoc(123)).thenReturn(template);

        try (var props = mockMessages(); var users = mockStatic(UsersDB.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var docs = mockStatic(DocDB.class); var mail = mockStatic(SendMail.class)) {
            var prop = Prop.getInstance("sk");
            props.when(() -> Prop.getInstance(context.getRequest())).thenReturn(prop);
            when(prop.getText(eq("components.user.requireEmailVerification.body"), anyString(), anyString()))
                    .thenAnswer(invocation -> "Verify " + invocation.getArgument(2));
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenAnswer(invocation -> {
                assertFalse(action.getUsr().isAuthorized());
                action.getUsr().setUserId(42);
                return true;
            });
            users.when(() -> UsersDB.getUser(42)).thenReturn(action.getUsr());
            users.when(() -> UsersDB.getGenerateAuthorizeHash(42)).thenReturn("verification-token");
            docs.when(DocDB::getInstance).thenReturn(docDb);
            mail.when(() -> SendMail.createAbsolutePath(anyString(), eq(context.getRequest())))
                    .thenAnswer(invocation -> invocation.getArgument(0));
            mail.when(() -> SendMail.createAbsolutePath(anyString(), anyString())).thenCallRealMethod();
            mail.when(() -> SendMail.send(any(), any(), eq("alice@example.org"), any(), any(), any(),
                    any(), anyString(), any(), any())).thenReturn(sent);

            action.bSubmit();

            assertFalse(action.getUsr().isAuthorized());
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(anyInt()), times(expectHash ? 1 : 0));
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(anyInt(), eq(true)), times(0));
            var body = ArgumentCaptor.forClass(String.class);
            var base = ArgumentCaptor.forClass(String.class);
            mail.verify(() -> SendMail.send(any(), any(), eq("alice@example.org"), any(), any(), any(),
                    any(), body.capture(), base.capture(), any()));
            if (expectHash) assertNotNull(base.getValue());
            if (templateBody == null) {
                verify(prop).getText("components.user.requireEmailVerification.subject", base.getValue());
            }
            return body.getValue();
        }
    }

    @ParameterizedTest
    @CsvSource({"true, false", "false, false", "true, true", "false, true"})
    void publicMailOverloadsOnlyReplaceExistingPlaceholders(boolean byId, boolean withLink) {
        UserDetails user = new UserDetails();
        user.setUserId(42);
        user.setEmail("alice@example.org");
        DocDetails template = new DocDetails();
        template.setData("Registration !LOGGED_USER_ID!" + (withLink ? " hash=!AUTHORIZE_HASH!" : ""));
        String expected = "Registration 42" + (withLink ? " hash=verification-token" : "");
        DocDB docDb = mock(DocDB.class);
        when(docDb.getDoc(123)).thenReturn(template);
        try (var constants = trustedRegistrationSite(); var users = mockStatic(UsersDB.class);
             var docs = mockStatic(DocDB.class); var mail = mockStatic(SendMail.class)) {
            users.when(() -> UsersDB.getUser(42)).thenReturn(user);
            users.when(() -> UsersDB.getGenerateAuthorizeHash(42)).thenReturn("verification-token");
            docs.when(DocDB::getInstance).thenReturn(docDb);
            mail.when(() -> SendMail.createAbsolutePath(anyString(), eq(request))).thenAnswer(invocation -> invocation.getArgument(0));
            mail.when(() -> SendMail.createAbsolutePath(anyString(), anyString())).thenCallRealMethod();
            String expectedBase = withLink ? "https://portal.example" : null;
            mail.when(() -> SendMail.send(any(), any(), eq(user.getEmail()), any(), any(), any(),
                    any(), eq(expected), eq(expectedBase), any())).thenReturn(true);

            if (byId) assertTrue(RegUserAction.sendNotAuthorizedInfoEmail(42, null, 123, request));
            else assertTrue(RegUserAction.sendNotAuthorizedInfoEmail(42, null, template, request));
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(42), times(withLink ? 1 : 0));
        }
    }

    @Test
    void publicVerificationTemplateRequiresTrustedHostBeforeIssuingHash() {
        request.setServerName("unknown.example");
        UserDetails user = new UserDetails();
        user.setEmail("alice@example.org");
        DocDetails template = new DocDetails();
        template.setData("<a href='/activate?hash=!AUTHORIZE_HASH!'>Verify</a>");
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var users = mockStatic(UsersDB.class); var mail = mockStatic(SendMail.class)) {
            constants.when(() -> Constants.getString("httpServerName")).thenReturn("");
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("portal.example");
            users.when(() -> UsersDB.getUser(42)).thenReturn(user);

            assertFalse(RegUserAction.sendNotAuthorizedInfoEmail(42, null, template, request));
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(42), times(0));
            mail.verifyNoInteractions();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"default", "custom with link", "custom without link"})
    void twoStepRegistrationNotifiesApproverOnlyOnFirstConfirmation(String templateType) throws Exception {
        boolean customTemplate = templateType.startsWith("custom");
        String adminEmail = "approvals@example.org";
        String userEmail = "eva@example.org";
        request.setAttribute("includePageParams", "groupIds=3,requireAuthorizationAfterVerification=true,infoemail="
                + adminEmail + (customTemplate ? ",notAuthorizedEmailDocId=123" : ""));
        request.addParameter("usr.email", userEmail);
        request.addParameter("usr.fieldE", "custom form value");
        group(3, true).setRequireApprove(true);
        RegUserAction action = new RegUserAction();
        bind(action);

        var confirmation = new MockHttpServletRequest(request.getServletContext());
        try (var constants = trustedRegistrationSite(); var pool = mockStatic(DBPool.class); var users = mockStatic(UsersDB.class);
             var props = mockMessages(); var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var docs = mockStatic(DocDB.class); var mail = mockStatic(SendMail.class); var welcome = mockStatic(AuthorizeAction.class)) {
            Connection db = mock(Connection.class);
            PreparedStatement issueLink = mock(PreparedStatement.class);
            PreparedStatement findApprover = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement(contains("UPDATE users SET authorize_hash=?"))).thenReturn(issueLink);
            when(issueLink.executeUpdate()).thenReturn(1);
            when(db.prepareStatement(contains("SELECT user_id FROM users WHERE email=?"))).thenReturn(findApprover);
            when(findApprover.executeQuery()).thenReturn(mock(ResultSet.class));
            users.when(() -> UsersDB.getDomainIdSqlWhere(true)).thenReturn(" AND domain_id=7");
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenAnswer(invocation -> {
                assertFalse(action.getUsr().isAuthorized());
                action.getUsr().setUserId(42);
                return true;
            });
            users.when(() -> UsersDB.getUser(42)).thenReturn(action.getUsr());
            users.when(() -> UsersDB.getGenerateAuthorizeHash(42, true)).thenCallRealMethod();
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            groupDb.when(UserGroupsDB::getInstance).thenReturn(groups);

            var prop = Prop.getInstance("sk");
            props.when(() -> Prop.getInstance(confirmation)).thenReturn(prop);
            props.when(() -> Prop.getInstance(context.getRequest())).thenReturn(prop);
            when(prop.getText(eq("components.user.requireEmailVerification.bodyBeforeApproval"), anyString(), anyString()))
                    .thenAnswer(invocation -> invocation.getArgument(2));
            if (customTemplate) {
                DocDetails template = new DocDetails();
                template.setData("custom with link".equals(templateType) ? "hash=!AUTHORIZE_HASH!" : "Registration received");
                DocDB docDb = mock(DocDB.class);
                when(docDb.getDoc(123)).thenReturn(template);
                docs.when(DocDB::getInstance).thenReturn(docDb);
            }
            mail.when(() -> SendMail.createAbsolutePath(anyString(), anyString())).thenCallRealMethod();
            mail.when(() -> SendMail.send(any(), any(), eq(userEmail), any(), any(), any(),
                    any(), anyString(), eq("https://portal.example"), any())).thenReturn(true);
            action.bSubmit();

            assertEquals("components.user.newuser.user_auth_email_sent", request.getAttribute("regUserMessageKey"));
            var body = ArgumentCaptor.forClass(String.class);
            mail.verify(() -> SendMail.send(any(), any(), eq(userEmail), any(), any(), any(),
                    any(), body.capture(), eq("https://portal.example"), any()));
            mail.verify(() -> SendMail.send(any(), any(), eq(adminEmail), any(), any()), times(0));
            String hash = body.getValue().split("hash=", 2)[1];
            assertTrue(hash.startsWith(UsersDB.ADMIN_APPROVAL_HASH_PREFIX));
            verify(issueLink).setString(1, hash);
            verify(issueLink).setInt(2, 42);
            String approvalField = RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-" + adminEmail;
            users.when(() -> UsersDB.consumeAdminApprovalHash(42, hash, approvalField)).thenReturn(true, false);
            assertEquals("user.authorize.fail", RegUserAction.confirmRegistrationEmail(42, "unused", confirmation));
            assertEquals("user.authorize.success.waitingForAdmin", RegUserAction.confirmRegistrationEmail(42, hash, confirmation));
            assertEquals("user.authorize.fail", RegUserAction.confirmRegistrationEmail(42, hash, confirmation));
            mail.verify(() -> SendMail.send(any(), any(), eq(adminEmail), any(), contains("reguser.need_approve")));
            mail.verify(() -> SendMail.send(any(), any(), eq(adminEmail), any(), any()), times(1));
            welcome.verifyNoInteractions();
            assertFalse(action.getUsr().isAuthorized());
        }
    }

    @Test
    void profileEditPreservesPendingApprover() throws Exception {
        String approvalField = RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-admin@example.org";
        UserDetails pending = new UserDetails();
        pending.setUserId(87);
        pending.setFieldE(approvalField);
        request.addParameter("usr.fieldE", "ordinary profile value");
        RegUserAction action = new RegUserAction();
        bindDelegatedEdit(action, mock(Identity.class), pending);

        submit(action);

        assertEquals(approvalField, pending.getFieldE());
    }

    @Test
    void twoStepRegistrationRequiresAConfiguredOrLocalApprovalMailbox() throws Exception {
        request.setAttribute("includePageParams", "groupIds=,requireAuthorizationAfterVerification=true");
        RegUserAction action = new RegUserAction();
        bind(action);
        try (var props = mockMessages(); var users = mockStatic(UsersDB.class); var pool = mockStatic(DBPool.class);
             var mail = mockStatic(SendMail.class)) {
            Connection db = mock(Connection.class);
            PreparedStatement lookup = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement(anyString())).thenReturn(lookup);
            when(lookup.executeQuery()).thenReturn(mock(ResultSet.class));
            action.bSubmit();

            assertNotNull(request.getAttribute("errorText"));
            users.verify(() -> UsersDB.saveUser(any()), times(0));
            mail.verifyNoInteractions();
        }
    }

    @ParameterizedTest
    @CsvSource({
        "requireAuthorizationAfterVerification=true, 0",
        "'requireAuthorizationAfterVerification=true,infoemail=invalid', 0",
        "'', 1"
    })
    void ajaxReportsMissingApprovalMailboxOrFailedSave(String options, int expectedSaveCalls) throws Exception {
        String body = submitAjaxRegistration(options, "alice@example.org", false, expectedSaveCalls);

        assertTrue(body.contains("ok:false"));
        assertTrue(body.contains("errorResult:\"stripes.ajax.errors.header"));
        assertTrue(body.contains("components.user.newuser.errorSavingUser"));
        assertTrue(context.getValidationErrors().containsKey(ValidationErrors.GLOBAL_ERROR));
        assertNull(request.getAttribute("RegUserActionsaveOK"));
    }

    @Test
    void ajaxReportsUnavailableVerificationWithoutCreatingAnAccount() throws Exception {
        request.setServerName("unknown.example");
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getString("httpServerName")).thenReturn("");
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("");
            String body = submitAjaxRegistration("requireEmailVerification=true", "alice@example.org", false, 0);

            assertTrue(body.contains("ok:false"));
            assertTrue(body.contains("components.user.newuser.verificationUnavailable"));
            assertNull(request.getAttribute("RegUserActionsaveOK"));
        }
    }

    @Test
    void ajaxPreservesFieldValidationErrors() throws Exception {
        String body = submitAjaxRegistration("", "invalid", false, 0);

        assertTrue(body.contains("ok:false"));
        assertTrue(body.contains("userForm.err.email"));
        assertTrue(context.getValidationErrors().containsKey("user.email"));
        assertFalse(context.getValidationErrors().containsKey(ValidationErrors.GLOBAL_ERROR));
    }

    @Test
    void ajaxReportsSuccessfulRegistration() throws Exception {
        String body = submitAjaxRegistration("", "alice@example.org", true, 1);

        assertTrue(body.contains("ok:true"));
        assertTrue(body.contains("userId:42"));
        assertTrue(body.contains("errorResult:null"));
        assertTrue(body.contains("components.user.newuser.saveSuccess_notlogged"));
    }

    private String submitAjaxRegistration(String options, String email, boolean saveSucceeds, int expectedSaveCalls) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,required=login+email,loginNewUser=false,useAjax=true," + options);
        request.addParameter("usr.login", "alice");
        request.addParameter("usr.email", email);
        RegUserAjaxAction action = new RegUserAjaxAction();
        bind(action);

        try (var props = mockMessages(); var users = mockStatic(UsersDB.class); var pool = mockStatic(DBPool.class);
             var spam = mockStatic(SpamProtection.class); var captcha = mockStatic(Captcha.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var welcome = mockStatic(AuthorizeAction.class); var mail = mockStatic(SendMail.class);
             var csrf = mockStatic(CSRF.class)) {
            spam.when(() -> SpamProtection.canPost("userform", null, context.getRequest())).thenReturn(true);
            captcha.when(() -> Captcha.validateResponse(context.getRequest(), null, "userform")).thenReturn(true);
            Connection db = mock(Connection.class);
            PreparedStatement lookup = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement(anyString())).thenReturn(lookup);
            when(lookup.executeQuery()).thenReturn(mock(ResultSet.class));
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenAnswer(invocation -> {
                if (saveSucceeds) action.getUsr().setUserId(42);
                return saveSucceeds;
            });

            var errors = context.getValidationErrors();
            action.validation(errors);
            var resolution = errors.isEmpty() ? action.bSubmit() : action.handleValidationErrors(errors);
            var response = new MockHttpServletResponse();
            resolution.execute(context.getRequest(), response);

            users.verify(() -> UsersDB.saveUser(any()), times(expectedSaveCalls));
            if (!saveSucceeds) {
                welcome.verifyNoInteractions();
                mail.verifyNoInteractions();
            }
            return response.getContentAsString();
        }
    }

    private void bindDelegatedEdit(RegUserAction action, Identity editor, UserDetails target) throws Exception {
        when(editor.getUserId()).thenReturn(42);
        request.getSession().setAttribute(ALLOW_SAVE_OTHER_USER, true);
        request.addParameter("usr.userId", "87");
        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(context)).thenReturn(editor);
            users.when(() -> UsersDB.getUser(87)).thenReturn(target);
            bind(action);
            users.verify(() -> UsersDB.getUser(87));
        }
    }

    private static MockedStatic<Prop> mockMessages() {
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(prop.getText(anyString(), eq(false))).thenAnswer(invocation -> invocation.getArgument(0));
        var props = mockStatic(Prop.class);
        props.when(() -> Prop.getInstance(anyString())).thenReturn(prop);
        return props;
    }

    private ValidationErrors validateProfile(RegUserAction action) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,required=firstName");
        try (var props = mockMessages(); var spam = mockStatic(SpamProtection.class);
             var captcha = mockStatic(Captcha.class); var pool = mockStatic(DBPool.class);
             var queries = mockConstruction(SimpleQuery.class)) {
            spam.when(() -> SpamProtection.canPost("userform", null, context.getRequest())).thenReturn(true);
            captcha.when(() -> Captcha.validateResponse(context.getRequest(), null, "userform")).thenReturn(true);
            Connection connection = mock(Connection.class);
            PreparedStatement statement = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(connection);
            when(connection.prepareStatement(anyString())).thenReturn(statement);
            when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
            ValidationErrors errors = new ValidationErrors();
            action.validation(errors);
            return errors;
        }
    }

    private void assertInvalidTarget(RegUserAction action) {
        assertNull(request.getAttribute(ALLOW_SAVE_OTHER_USER));
        try (var props = mockMessages(); var users = mockStatic(UsersDB.class)) {
            ValidationErrors errors = new ValidationErrors();
            action.validation(errors);
            assertTrue(errors.containsKey(ValidationErrors.GLOBAL_ERROR));
            action.bSubmit();
            users.verifyNoInteractions();
        }
    }

    private UserGroupDetails group(int id, boolean editable) {
        UserGroupDetails group = new UserGroupDetails();
        group.setUserGroupId(id);
        group.setAllowUserEdit(editable);
        group.setRequireApprove(false);
        when(groups.getUserGroup(id)).thenReturn(group);
        return group;
    }

    private void submit(RegUserAction action) {
        submit(action, true);
    }

    private void submit(RegUserAction action, boolean saved) {
        try (var props = mockMessages(); var users = mockStatic(UsersDB.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class)) {
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenReturn(saved);
            action.bSubmit();
            users.verify(() -> UsersDB.saveUser(action.getUsr()));
        }
    }

    private void bindProfile(RegUserAction action, UserDetails stored) throws Exception {
        Identity loggedUser = mock(Identity.class);
        when(loggedUser.getUserId()).thenReturn(stored.getUserId());
        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(context)).thenReturn(loggedUser);
            users.when(() -> UsersDB.getUser(stored.getUserId())).thenReturn(stored);
            bind(action);
        }
        assertSame(stored, action.getUsr());
    }

    private void bind(RegUserAction action) throws Exception {
        request.setAttribute("path_filter_orig_path", "/profile/");
        context.setServletContext(request.getServletContext());
        context.setRequest(new StripesRequestWrapper(request) {
            @Override
            public Locale getLocale() {
                return request.getLocale();
            }
        });
        context.setEventName("bSubmit");
        action.setContext(context);
        var errors = StripesFilter.getConfiguration().getActionBeanPropertyBinder().bind(action, context, true);
        assertTrue(errors.isEmpty(), errors::toString);
    }
}
