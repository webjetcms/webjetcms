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

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void directMp4UploadRequiresFreshFrame(boolean firstFrameAvailable, @TempDir Path root) throws Exception {
        Path video = Files.writeString(root.resolve("clip.mp4"), "short clip");
        Path preview = Files.writeString(root.resolve("clip.jpg"), "old preview");
        Process process = mock(Process.class);
        when(process.getErrorStream()).thenAnswer(call -> InputStream.nullInputStream());
        // Some FFmpeg versions exit with an error when the seek is past the end.
        when(process.waitFor()).thenReturn(1, 0);
        List<String> seeks = new ArrayList<>();
        try (var commands = mockConstruction(ProcessBuilder.class, (builder, context) -> {
            List<?> args = (List<?>) context.arguments().get(0);
            assertFalse(args.contains("-s"));
            String seek = args.get(args.indexOf("-ss") + 1).toString();
            seeks.add(seek);
            when(builder.start()).thenAnswer(call -> {
                Path frame = Path.of(args.get(args.size() - 1).toString());
                if ("00:00:03".equals(seek)) Files.writeString(frame, "incomplete");
                else if (firstFrameAvailable) Files.writeString(frame, "first frame");
                return process;
            });
        })) {
            assertEquals(firstFrameAvailable ? preview.toString() : null, VideoConvert.makeScreenshot(video.toString(), null));
            assertEquals(List.of("00:00:03", "00:00:00"), seeks);
            assertEquals(firstFrameAvailable ? "first frame" : "old preview", Files.readString(preview));
        }
    }

    /** Simulate FFmpeg but exercise real staging, publication and cleanup on disk. */
    @ParameterizedTest
    @CsvSource({"true, 00:00:03", "true, 00:00:00", "false, 00:00:00", "true, none", "false, none"})
    void publishesOnlyWithFreshPreview(boolean staged, String availableTimestamp, @TempDir Path root) throws Exception {
        var oldContext = Constants.getServletContext();
        String oldCommand = Constants.getString("ffmpegPath");
        String name = staged ? "Filmy · leto/Prednáška – 2026" : "films/summer";
        Path source = root.resolve(name + ".mov");
        Files.createDirectories(source.getParent());
        Files.writeString(source, "original");
        Path preview = root.resolve(name + ".320x240.jpg");
        Files.writeString(preview, "previous preview");
        List<Path> inputs = new ArrayList<>();
        List<String> seeks = new ArrayList<>();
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
                        if (args.contains("-ss")) {
                            String seek = args.get(args.indexOf("-ss") + 1).toString();
                            seeks.add(seek);
                            if (seek.equals(availableTimestamp)) Files.writeString(Path.of(output), "new preview");
                        } else {
                            Files.writeString(Path.of(output), "converted");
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
            boolean previewAvailable = !"none".equals(availableTimestamp);
            assertEquals(previewAvailable, VideoConvert.convertToMp4("/" + name + ".mov", "/" + name + ".mp4",
                320, 240, 512, false, new MockHttpServletRequest()));
            assertEquals("00:00:03".equals(availableTimestamp) ? List.of("00:00:03") : List.of("00:00:03", "00:00:00"), seeks);
            if (staged) assertFalse(Files.exists(inputs.get(0).getParent()));
            Path result = root.resolve(name + ".320x240.mp4");
            if (previewAvailable) {
                assertFalse(Files.exists(source));
                assertEquals("converted", Files.readString(result));
                assertEquals("new preview", Files.readString(preview));
            } else {
                assertTrue(Files.exists(source));
                if (staged) assertFalse(Files.exists(result));
                assertEquals("previous preview", Files.readString(preview));
            }
        } finally {
            Constants.setServletContext(oldContext);
            Constants.setString("ffmpegPath", oldCommand);
        }
    }
}
