package sk.iway.iwcm.common;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.s3.S3Storage;
import sk.iway.iwcm.test.BaseWebjetTest;

class ImageToolsCmykTest extends BaseWebjetTest {
    @TempDir Path toolsDir;

    /** A skipped or failed conversion preserves the S3 object and its history, even after an in-place write. */
    @ParameterizedTest
    @CsvSource({
        "sRGB, 0, 0, false, false",
        "CMYK, 1, 0, false, false",
        "CMYK, 0, 1, false, false",
        "CMYK, 0, 0, true,  false",
        "CMYK, 0, 0, false, true"
    })
    void publishesOnlyCompletedConversions(String colorspace, int identifyExit, int mogrifyExit,
                                          boolean uploadFails, boolean expectedSaved) throws Exception {
        Path identify = Files.createFile(toolsDir.resolve(ImageTools.getIdentifyRuntimeFile()));
        Files.createFile(toolsDir.resolve(ImageTools.getMogrifyRuntimeFile()));
        String key = "defaulthost/images/photo.jpg";
        byte[] original = {1, 2, 3};
        byte[] converted = {4, 5};
        AtomicReference<byte[]> stored = new AtomicReference<>(original);
        S3Storage storage = mock(S3Storage.class);
        when(storage.open(key)).thenAnswer(call -> new ByteArrayInputStream(stored.get()));
        when(storage.metadata("defaulthost/images")).thenReturn(new S3Storage.Metadata("defaulthost/images", true, 0, 0, ""));
        doAnswer(call -> {
            if (uploadFails) throw new IOException("Upload failed");
            stored.set(Files.readAllBytes(call.getArgument(1)));
            return null;
        }).when(storage).upload(eq(key), any(Path.class));

        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var factory = mockStatic(S3Storage.class);
             var history = mockStatic(IwcmFsDB.class, CALLS_REAL_METHODS);
             var commands = mockConstruction(ProcessBuilder.class, (builder, context) -> {
                 String[] args = (String[]) context.arguments().get(0);
                 Process process = mock(Process.class);
                 when(builder.redirectError(ProcessBuilder.Redirect.INHERIT)).thenReturn(builder);
                 when(builder.start()).thenAnswer(call -> {
                     if (identify.toString().equals(args[0])) {
                         String description = "  Colorspace: " + colorspace + "\n  comment: CMYK sample\n";
                         when(process.getInputStream()).thenReturn(new ByteArrayInputStream(description.getBytes(StandardCharsets.UTF_8)));
                         when(process.waitFor()).thenReturn(identifyExit);
                     } else {
                         Files.write(Path.of(args[args.length - 1]), converted);
                         when(process.getInputStream()).thenReturn(InputStream.nullInputStream());
                         when(process.waitFor()).thenReturn(mogrifyExit);
                     }
                     return process;
                 });
             })) {
            config.when(() -> Constants.getBoolean("galleryConvertCmykToRgb")).thenReturn(true);
            config.when(() -> Constants.getString("imageMagickDir")).thenReturn(toolsDir.toString());
            config.when(() -> Constants.getString("galleryConvertCmykToRgbInputProfilePath")).thenReturn("cmyk.icc");
            config.when(() -> Constants.getString("galleryConvertCmykToRgbOutputProfilePath")).thenReturn("rgb.icc");
            config.when(() -> Constants.getBoolean("s3Enabled")).thenReturn(true);
            config.when(() -> Constants.getArray("s3UseForDirs")).thenReturn(new String[] {"/images"});
            config.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(false);
            config.when(() -> Constants.getString("cloudStaticFilesDir")).thenReturn("");
            factory.when(S3Storage::getInstance).thenReturn(storage);
            history.when(() -> IwcmFsDB.saveFileHistory(any(IwcmFile.class), eq(false))).thenReturn(true);

            assertEquals(expectedSaved, ImageTools.convertCmykToRgb(Tools.getRealPath("/images/photo.jpg")));
            if (expectedSaved) {
                assertArrayEquals(converted, stored.get());
                history.verify(() -> IwcmFsDB.saveFileHistory(any(IwcmFile.class), eq(false)));
            } else {
                assertArrayEquals(original, stored.get());
                history.verify(() -> IwcmFsDB.saveFileHistory(any(IwcmFile.class), eq(false)), never());
            }
            if (expectedSaved || uploadFails) {
                verify(storage).upload(eq(key), any(Path.class));
            } else {
                verify(storage, never()).upload(eq(key), any(Path.class));
            }
        }
    }
}
