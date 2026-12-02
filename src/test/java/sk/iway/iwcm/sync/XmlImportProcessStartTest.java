package sk.iway.iwcm.sync;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.beans.XMLDecoder;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import sk.iway.iwcm.sync.export.Content;

/** Observes calls to ProcessBuilder.start() without starting an operating-system process. */
class XmlImportProcessStartTest {
    // This document can reach only an owner supplied by the test. It contains no executable or command.
    private static final String OWNER_REFERENCE = """
            <java class="java.beans.XMLDecoder">
              <object property="owner"><void method="start"/></object>
            </java>
            """;

    @Test
    void legacyDecoderCallsStartOnceOnTheInjectedOwner(@TempDir Path directory) throws IOException {
        var marker = directory.resolve("import.txt");
        var owner = mock(ProcessBuilder.class);
        markStart(owner, marker);

        try (var decoder = new XMLDecoder(input(OWNER_REFERENCE), owner, error -> { throw new AssertionError(error); })) {
            assertSame(owner, decoder.readObject());
        }
        verify(owner, times(1)).start();
        assertTrue(Files.isRegularFile(marker));
    }

    @Test
    void typedReaderRejectsInputBeforeConstructingAProcessBuilder(@TempDir Path directory) throws IOException {
        var marker = directory.resolve("import.txt");
        try (var builders = mockConstruction(ProcessBuilder.class, (builder, context) -> markStart(builder, marker));
             var decoders = mockConstruction(XMLDecoder.class)) {
            assertRejected(input(OWNER_REFERENCE));
            assertRejected(input("""
                    <java class="java.beans.XMLDecoder"><object class = "java.lang.ProcessBuilder"/></java>
                    """));
            // External samples are read exclusively by the typed reader, with both constructors intercepted.
            String sample = System.getenv("WEBJET_TEST_CONTENT_XML");
            if (sample != null) {
                try (var xml = Files.newInputStream(Path.of(sample))) {
                    assertRejected(xml);
                }
            }
            for (var builder : builders.constructed()) verify(builder, never()).start();
            assertTrue(builders.constructed().isEmpty(), "Import constructed a ProcessBuilder");
            assertTrue(decoders.constructed().isEmpty(), "Import constructed an XMLDecoder");
            assertFalse(Files.exists(marker), "ProcessBuilder.start() created the marker");
        }
    }

    private static void assertRejected(InputStream xml) {
        IOException rejection = assertThrows(IOException.class, () -> ExportXmlReader.read(xml, Content.class));
        assertEquals("Unsupported WebJET export XML", rejection.getMessage());
    }

    private static void markStart(ProcessBuilder builder, Path marker) throws IOException {
        doAnswer(call -> {
            Files.createFile(marker);
            return null;
        }).when(builder).start();
    }

    private static ByteArrayInputStream input(String xml) {
        return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
    }
}
