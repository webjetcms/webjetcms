package sk.iway.iwcm.system.ntlm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Arrays;

import javax.imageio.ImageIO;
import javax.naming.AuthenticationException;
import javax.naming.NamingEnumeration;
import javax.naming.directory.BasicAttributes;
import javax.naming.directory.InitialDirContext;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.gallery.ImageInfo;
import sk.iway.iwcm.io.s3.S3Storage;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.PermissionGroupDB;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupsDB;

class BasicNtlmLogonTest extends BaseWebjetTest {
    private static final String DIRECTORY = "/images/gallery/user/";
    private static final String LDAP_PHOTO = DIRECTORY + "alice.jpg";
    private static final String UPLOAD = "profile-0123456789abcdef0123456789abcdef.jpg";

    @TempDir Path webRoot;
    private String previousRoot;
    private MockedStatic<Constants> constants;
    private final UserDetails user = new UserDetails();
    private final BasicAttributes attributes = new BasicAttributes();

    @BeforeEach
    void setUp() throws IOException {
        previousRoot = System.setProperty("webjetTestBasepath", webRoot.toString());
        constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
        constants.when(() -> Constants.getString("basicNtlmLogonAttrs")).thenReturn("givenName,thumbnailPhoto");
        user.setUserId(42);
        user.setLogin("alice");
        attributes.put("givenName", "Alice");
        attributes.put("thumbnailPhoto", portrait());
    }

    @AfterEach
    void tearDown() {
        constants.close();
        if (previousRoot == null) System.clearProperty("webjetTestBasepath");
        else System.setProperty("webjetTestBasepath", previousRoot);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "o_", "s_"})
    void importsLdapPhotoIntoNewGalleryOrReplacesStaleVariant(String stalePrefix) throws Exception {
        Path folder = Path.of(Tools.getRealPath(DIRECTORY));
        if (!stalePrefix.isEmpty()) writePhoto(DIRECTORY + stalePrefix + "alice.jpg");

        try (var pool = mockStatic(DBPool.class)) {
            configureGallery(pool, "C");
            synchronize();
        }

        assertEquals(LDAP_PHOTO, user.getPhoto());
        BufferedImage normal = ImageIO.read(folder.resolve("alice.jpg").toFile());
        assertEquals(64, normal.getWidth());
        assertEquals(48, normal.getHeight());
        assertEquals(128, ImageIO.read(folder.resolve("o_alice.jpg").toFile()).getWidth());
        assertEquals(32, ImageIO.read(folder.resolve("s_alice.jpg").toFile()).getHeight());
    }

    @Test
    void keepsPreviouslyAssignedLdapFileWithGalleryPrefix() throws Exception {
        user.setLogin("s_alice");
        String cached = DIRECTORY + "s_alice.jpg";
        user.setPhoto(cached);
        writePhoto(cached);

        synchronize();

        assertEquals(cached, user.getPhoto());
        assertTrue(Files.isRegularFile(Path.of(Tools.getRealPath(cached))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"s_alice", "o_alice"})
    void importsLdapPhotoWhenLoginStartsWithGalleryPrefix(String login) throws Exception {
        user.setLogin(login);
        try (var pool = mockStatic(DBPool.class)) {
            configureGallery(pool, "C");
            synchronize();
        }

        assertTrue(user.getPhoto().startsWith(DIRECTORY));
        Path normal = Path.of(Tools.getRealPath(user.getPhoto()));
        assertEquals(64, ImageIO.read(normal.toFile()).getWidth());
        assertEquals(32, ImageIO.read(normal.resolveSibling("s_" + normal.getFileName()).toFile()).getWidth());
    }

    @Test
    void failedResizeKeepsPreviousPhotoAndAllowsRetry() throws Exception {
        Path folder = Files.createDirectories(Path.of(Tools.getRealPath(DIRECTORY)));
        user.setPhoto("/images/previous.jpg");
        attributes.put("thumbnailPhoto", new byte[128]);

        try (var pool = mockStatic(DBPool.class)) {
            configureGallery(pool, "C");
            synchronize();

            assertEquals("/images/previous.jpg", user.getPhoto());
            for (String prefix : new String[]{"", "o_", "s_"}) {
                assertFalse(Files.exists(folder.resolve(prefix + "alice.jpg")));
            }

            attributes.put("thumbnailPhoto", portrait());
            synchronize();
            assertEquals(LDAP_PHOTO, user.getPhoto());
            assertEquals(64, ImageIO.read(folder.resolve("alice.jpg").toFile()).getWidth());
        }
    }

    @Test
    void noResizeRejectsInvalidBytesAndImportsCorrectedPhotoOnNextLogin() throws Exception {
        constants.when(() -> Constants.getString("ntlmDefaultUserPhoto")).thenReturn("/images/default.jpg");
        Path file = Path.of(Tools.getRealPath(LDAP_PHOTO));
        attributes.put("thumbnailPhoto", new byte[128]);

        try (var pool = mockStatic(DBPool.class); var gallery = mockGalleryRegistration()) {
            configureGallery(pool, "N");
            synchronize();

            assertEquals("/images/default.jpg", user.getPhoto());
            assertEquals("Alice", user.getFirstName());
            assertFalse(Files.exists(file));

            byte[] corrected = portrait();
            attributes.put("thumbnailPhoto", corrected);
            synchronize();

            assertEquals(LDAP_PHOTO, user.getPhoto());
            assertArrayEquals(corrected, Files.readAllBytes(file));
            assertFalse(Files.exists(file.resolveSibling("o_alice.jpg")));
            assertFalse(Files.exists(file.resolveSibling("s_alice.jpg")));
        }
    }

    @Test
    void noResizeKeepsPreviousPhotoWhenTruncatedJpegHasReadableDimensions() throws Exception {
        byte[] jpeg = portrait();
        byte[] truncated = Arrays.copyOf(jpeg, jpeg.length / 2);
        ImageInfo header = new ImageInfo(new ByteArrayInputStream(truncated));
        assertEquals(128, header.getWidth());
        assertEquals(96, header.getHeight());
        attributes.put("thumbnailPhoto", truncated);
        user.setPhoto("/images/previous.jpg");
        writePhoto(DIRECTORY + "o_alice.jpg");

        try (var pool = mockStatic(DBPool.class); var gallery = mockGalleryRegistration()) {
            configureGallery(pool, "N");
            synchronize();
        }

        assertEquals("/images/previous.jpg", user.getPhoto());
        assertFalse(Files.exists(Path.of(Tools.getRealPath(LDAP_PHOTO))));
        assertEquals("photo", Files.readString(Path.of(Tools.getRealPath(DIRECTORY + "o_alice.jpg"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "s_", "o_"})
    void nextLoginKeepsUploadedPhotoAndUpdatesOtherAttributes(String prefix) throws Exception {
        writePhoto(LDAP_PHOTO);
        synchronize();
        assertEquals(LDAP_PHOTO, user.getPhoto());

        String upload = DIRECTORY + prefix + UPLOAD;
        writePhoto(upload);
        user.setPhoto(upload);
        attributes.put("givenName", "Alicia");
        synchronize();

        assertEquals(upload, user.getPhoto());
        assertEquals("Alicia", user.getFirstName());
    }

    @Test
    void keepsUploadInConfiguredGallery() throws Exception {
        constants.when(() -> Constants.getString("imagesRootDir")).thenReturn("/media");
        constants.when(() -> Constants.getString("galleryDirName")).thenReturn("portraits");
        String upload = "/media/portraits/user/" + UPLOAD;
        writePhoto(upload);
        user.setPhoto(upload);

        synchronize();

        assertEquals(upload, user.getPhoto());
    }

    @ParameterizedTest
    @ValueSource(strings = {LDAP_PHOTO, DIRECTORY + UPLOAD, DIRECTORY + "s_" + UPLOAD, DIRECTORY + "o_" + UPLOAD})
    void usesLdapPhotoForLegacyPathOrMissingUpload(String photo) throws Exception {
        writePhoto(LDAP_PHOTO);
        user.setPhoto(photo);
        synchronize();
        assertEquals(LDAP_PHOTO, user.getPhoto());
    }

    @Test
    void ldapPhotoReplacesDefaultEvenWhenDefaultIsAnUploadVariant() throws Exception {
        writePhoto(LDAP_PHOTO);
        constants.when(() -> Constants.getString("ntlmDefaultUserPhoto")).thenReturn(DIRECTORY + "s_" + UPLOAD);
        writePhoto(DIRECTORY + UPLOAD);
        user.setPhoto(DIRECTORY + UPLOAD);

        synchronize();

        assertEquals(LDAP_PHOTO, user.getPhoto());
    }

    @Test
    void fallsBackToDefaultWhenNeitherSourceHasAPhoto() throws Exception {
        constants.when(() -> Constants.getString("ntlmDefaultUserPhoto")).thenReturn("/images/default.jpg");
        attributes.remove("thumbnailPhoto");
        synchronize();
        assertEquals("/images/default.jpg", user.getPhoto());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void keepsS3UploadWhenPresentOrTemporarilyUnavailable(boolean unavailable) throws Exception {
        String photo = DIRECTORY + UPLOAD;
        user.setPhoto(photo);
        try (var storageFactory = mockStatic(S3Storage.class)) {
            S3Storage storage = configureS3(storageFactory);
            String key = "defaulthost" + photo;
            if (unavailable) when(storage.metadata(key)).thenThrow(new UncheckedIOException(new IOException("S3 unavailable")));
            else when(storage.metadata(key)).thenReturn(new S3Storage.Metadata(key, false, 128, 0, ""));

            synchronize();

            assertEquals(photo, user.getPhoto());
            assertEquals("Alice", user.getFirstName());
        }
    }

    @Test
    void s3LookupFailureDuringLdapImportKeepsLoginAndPreviousPhoto() throws Exception {
        user.setPhoto("/images/previous.jpg");
        constants.when(() -> Constants.getString("passwordProtectedAutoId")).thenReturn("28");
        try (var storageFactory = mockStatic(S3Storage.class)) {
            S3Storage storage = configureS3(storageFactory);
            String key = "defaulthost" + LDAP_PHOTO;
            when(storage.metadata(key)).thenThrow(new UncheckedIOException(new IOException("S3 unavailable")));

            synchronize();

            verify(storage).metadata(key);
            assertEquals("/images/previous.jpg", user.getPhoto());
            assertEquals("Alice", user.getFirstName());
            assertEquals("28", user.getUserGroupsIds());
        }
    }

    @Test
    void noResizeDoesNotUploadUnreadablePhotoToS3() throws Exception {
        attributes.put("thumbnailPhoto", new byte[128]);
        user.setPhoto("/images/previous.jpg");
        try (var storageFactory = mockStatic(S3Storage.class); var pool = mockStatic(DBPool.class)) {
            S3Storage storage = configureS3(storageFactory);
            configureGallery(pool, "N");

            synchronize();

            verify(storage, never()).upload(anyString(), any(Path.class));
            assertEquals("/images/previous.jpg", user.getPhoto());
        }
    }

    @Test
    void cachedLdapPhotoIsUsedEvenWhenIncomingBytesAreUnreadable() throws Exception {
        byte[] cached = portrait();
        Path file = Path.of(Tools.getRealPath(LDAP_PHOTO));
        Files.createDirectories(file.getParent());
        Files.write(file, cached);
        attributes.put("thumbnailPhoto", new byte[128]);

        try (var pool = mockStatic(DBPool.class)) {
            configureGallery(pool, "N");
            synchronize();
        }

        assertEquals(LDAP_PHOTO, user.getPhoto());
        assertArrayEquals(cached, Files.readAllBytes(file));
    }

    @Test
    void s3UploadFailureDuringLdapImportKeepsLoginAndUsesDefaultPhoto() throws Exception {
        constants.when(() -> Constants.getString("ntlmDefaultUserPhoto")).thenReturn("/images/default.jpg");
        try (var storageFactory = mockStatic(S3Storage.class); var pool = mockStatic(DBPool.class)) {
            configureGallery(pool, "N");
            S3Storage storage = configureS3(storageFactory);
            String key = "defaulthost" + LDAP_PHOTO;
            String original = "defaulthost" + DIRECTORY + "o_alice.jpg";
            when(storage.metadata(original)).thenReturn(new S3Storage.Metadata(original, false, 128, 0, ""));
            when(storage.delete(original)).thenReturn(true);
            doThrow(new IOException("S3 unavailable")).when(storage).upload(eq(key), any(Path.class));

            synchronize();

            verify(storage).upload(eq(key), any(Path.class));
            verify(storage, never()).delete(original);
            assertEquals("/images/default.jpg", user.getPhoto());
            assertEquals("Alice", user.getFirstName());
        }
    }

    @Test
    void ldapAuthenticationFailureStillRejectsLogin() {
        try (var ldap = mockConstruction(InitialDirContext.class, (context, invocation) ->
                when(context.search(eq(""), anyString(), any(SearchControls.class))).thenThrow(new AuthenticationException()))) {
            BasicNtlmLogon.doLdapQuery(user, "ldap://directory.invalid", "alice", "unused");
            assertNull(user.getLogin());
        }
    }

    private S3Storage configureS3(MockedStatic<S3Storage> storageFactory) {
        constants.when(() -> Constants.getBoolean("s3Enabled")).thenReturn(true);
        constants.when(() -> Constants.getArray("s3UseForDirs")).thenReturn(new String[]{"/images"});
        S3Storage storage = mock(S3Storage.class);
        storageFactory.when(S3Storage::getInstance).thenReturn(storage);
        return storage;
    }

    private static byte[] portrait() throws IOException {
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(128, 96, BufferedImage.TYPE_INT_RGB), "jpg", jpeg));
        return jpeg.toByteArray();
    }

    private static MockedStatic<GalleryDB> mockGalleryRegistration() {
        // Mode N always registers the image in the database. Keep real gallery processing.
        return mockStatic(GalleryDB.class, call -> "setImage".equals(call.getMethod().getName()) ? 1 : call.callRealMethod());
    }

    private void configureGallery(MockedStatic<DBPool> pool, String resizeMode) throws Exception {
        constants.when(() -> Constants.getString("imageMagickDir")).thenReturn(webRoot.resolve("missing-imagemagick").toString());
        constants.when(() -> Constants.getBoolean("galleryEnableWatermarking")).thenReturn(false);
        constants.when(() -> Constants.getString("thumbServletCacheDir")).thenReturn(webRoot.toString());
        Connection db = mock(Connection.class);
        pool.when(DBPool::getConnection).thenReturn(db);
        PreparedStatement lookup = mock(PreparedStatement.class);
        when(db.prepareStatement(contains("FROM gallery_dimension"))).thenReturn(lookup);
        ResultSet row = mock(ResultSet.class);
        when(lookup.executeQuery()).thenReturn(row);
        when(row.next()).thenReturn(true);
        when(row.getInt("image_width")).thenReturn(32);
        when(row.getInt("image_height")).thenReturn(32);
        when(row.getInt("normal_width")).thenReturn(64);
        when(row.getInt("normal_height")).thenReturn(64);
        when(row.getString("resize_mode")).thenReturn(resizeMode);
        when(row.getString("resize_mode_normal")).thenReturn("W");
    }

    private static void writePhoto(String photo) throws IOException {
        Path file = Path.of(Tools.getRealPath(photo));
        Files.createDirectories(file.getParent());
        Files.writeString(file, "photo");
    }

    @SuppressWarnings("unchecked")
    private void synchronize() throws Exception {
        String login = user.getLogin();
        NamingEnumeration<SearchResult> results = mock(NamingEnumeration.class);
        when(results.hasMore()).thenReturn(true, false);
        when(results.next()).thenReturn(new SearchResult(login, null, attributes));
        try (var ldap = mockConstruction(InitialDirContext.class, (context, invocation) ->
                    when(context.search(eq(""), anyString(), any(SearchControls.class))).thenReturn(results));
             var permissions = mockConstruction(PermissionGroupDB.class);
             var groups = mockStatic(UserGroupsDB.class)) {
            UserGroupsDB groupDb = mock(UserGroupsDB.class);
            groups.when(UserGroupsDB::getInstance).thenReturn(groupDb);
            BasicNtlmLogon.doLdapQuery(user, "ldap://directory.invalid", login, "unused");
            assertEquals(login, user.getLogin());
        }
    }
}
