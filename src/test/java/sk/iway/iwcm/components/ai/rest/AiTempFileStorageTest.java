package sk.iway.iwcm.components.ai.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.UploadFileTools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.FileHistoryBean;
import sk.iway.iwcm.io.FileHistoryDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.test.BaseWebjetTest;

class AiTempFileStorageTest extends BaseWebjetTest {

    /** Generating a PNG preview and saving it as JPEG creates one revision for the published file. */
    @Test
    void versionsOnlyPublishedJpeg(@TempDir Path webroot) throws Exception {
        ServletContext context = mock(ServletContext.class);
        when(context.getRealPath("/")).thenReturn(webroot.toString());
        MockHttpServletRequest request = new MockHttpServletRequest(context);
        Identity user = new Identity();
        user.setAdmin(true);
        user.setWritableFolders("/images/");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        List<FileHistoryBean> revisions = new ArrayList<>();

        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var translations = mockStatic(Prop.class);
             var gallery = mockStatic(UploadFileTools.class);
             var history = mockConstruction(FileHistoryDB.class, (db, ignored) ->
                 when(db.save(any(FileHistoryBean.class))).thenAnswer(call -> {
                     FileHistoryBean revision = call.getArgument(0);
                     revision.setId(revisions.size() + 1);
                     revisions.add(revision);
                     return true;
                 }))) {
            config.when(Constants::getServletContext).thenReturn(context);
            config.when(() -> Constants.getBoolean("s3Enabled")).thenReturn(false);
            config.when(() -> Constants.getBoolean("iwfs_useVersioning")).thenReturn(true);
            translations.when(() -> Prop.getInstance(request)).thenReturn(mock(Prop.class));
            gallery.when(() -> UploadFileTools.isAllowedDestinationFolder("/images")).thenCallRealMethod();

            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", png);
            String preview = AiTempFileStorage.addImage(png.toByteArray(), AiTempFileStorage.newImageBatchPrefix(),
                    "png", AiTempFileStorage.getFileFolder());
            String published = AiTempFileStorage.saveTempFile(preview, "published.jpg", "/images", request);

            assertEquals("/images/published.jpg", published);
            assertEquals(List.of(published), revisions.stream().map(FileHistoryBean::getFileUrl).toList());
            FileHistoryBean revision = revisions.get(0);
            Path copy = Path.of(IwcmFile.fromVirtualPath(revision.getHistoryPath() + revision.getId()).getPath());
            assertArrayEquals(Files.readAllBytes(webroot.resolve("images/published.jpg")), Files.readAllBytes(copy));
        }
    }
}
