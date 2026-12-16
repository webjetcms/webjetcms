package sk.iway.iwcm.gallery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.test.BaseWebjetTest;

class VideoConvertTest extends BaseWebjetTest {

    @ParameterizedTest
    @CsvSource({"time=00:01:02.50 bitrate=128k, 62.5", "time=3.25, 3.25", "time=N/A, 1", "time=-577014:32:22.77, 1"})
    void readsFfmpegProgress(String line, float expected) {
        assertEquals(expected, VideoConvert.progressSeconds(line, 1));
    }

    /** Simulate FFmpeg but exercise real staging, publication and cleanup on disk. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void convertsAllowedFileNamesAndPreservesOriginalIfPreviewFails(boolean previewWorks, @TempDir Path root) throws Exception {
        var oldContext = Constants.getServletContext();
        String oldCommand = Constants.getString("ffmpegPath");
        String name = "Filmy · leto/Prednáška – 2026";
        Path source = root.resolve(name + ".mov");
        Files.createDirectories(source.getParent());
        Files.writeString(source, "original");
        List<Path> inputs = new ArrayList<>();
        Process process = mock(Process.class);
        when(process.getErrorStream()).thenAnswer(call -> InputStream.nullInputStream());
        try (var gallery = mockStatic(GalleryDB.class);
                var commands = mockConstruction(ProcessBuilder.class, (builder, context) -> {
                    Object argument = context.arguments().get(0);
                    List<?> args;
                    if (argument instanceof List<?> list) {
                        args = list;
                    } else {
                        args = List.of((String[]) argument);
                    }
                    Path input = Path.of(args.get(args.indexOf("-i") + 1).toString());
                    String output = args.get(args.size() - 1).toString();
                    when(builder.start()).thenAnswer(call -> {
                        assertEquals("original", Files.readString(input));
                        inputs.add(input);
                        if (previewWorks || !output.endsWith("%d.jpg")) {
                            Files.writeString(Path.of(output.replace("%d", "1")), "converted");
                        }
                        return process;
                    });
                })) {
            Constants.setServletContext(new MockServletContext() {
                @Override
                public String getRealPath(String path) {
                    return root.resolve(path.substring(1)).toString();
                }
            });
            Constants.setString("ffmpegPath", Files.createFile(root.resolve("ffmpeg")).toString());
            assertEquals(previewWorks, VideoConvert.convertToMp4("/" + name + ".mov", "/" + name + ".mp4",
                320, 240, 512, false, new MockHttpServletRequest()));
            assertEquals(2, inputs.size());
            assertFalse(Files.exists(inputs.get(0).getParent()));
            Path result = root.resolve(name + ".320x240.mp4");
            Path preview = root.resolve(name + ".320x240.jpg");
            if (previewWorks) {
                assertFalse(Files.exists(source));
                assertEquals("converted", Files.readString(result));
                assertEquals("converted", Files.readString(preview));
            } else {
                assertTrue(Files.exists(source));
                assertFalse(Files.exists(result));
                assertFalse(Files.exists(preview));
            }
        } finally {
            Constants.setServletContext(oldContext);
            Constants.setString("ffmpegPath", oldCommand);
        }
    }
}
