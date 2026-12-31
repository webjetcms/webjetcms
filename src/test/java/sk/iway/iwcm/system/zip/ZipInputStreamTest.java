package sk.iway.iwcm.system.zip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.Deflater;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZipInputStreamTest {
    @Test
    void readsNextEntryAfterDataDescriptorWithoutSignature() throws IOException {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(archiveWithoutFirstDescriptorSignature()))) {
            ZipEntry first = zip.getNextEntryForExtraction();
            assertEquals("first.bin", first.getName());
            assertEquals(-1L, first.getSize());
            assertEquals(17, zip.read());
            assertEquals(-1, zip.read());
            assertEquals(1L, first.getSize());

            ZipEntry second = zip.getNextEntryForExtraction();
            assertNotNull(second, "The next local header must survive reading the first descriptor");
            assertEquals("second.bin", second.getName());
            assertEquals(42, zip.read());
            assertEquals(-1, zip.read());
            assertNull(zip.getNextEntryForExtraction());
        }
    }

    private static byte[] archiveWithoutFirstDescriptorSignature() throws IOException {
        var data = new ByteArrayOutputStream();
        int descriptor;
        int directory;
        try (var zip = new java.util.zip.ZipOutputStream(data)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("first.bin"));
            zip.write(17);
            zip.closeEntry();
            descriptor = data.size() - ZipConstants.EXTHDR;
            zip.putNextEntry(new java.util.zip.ZipEntry("second.bin"));
            zip.write(42);
            zip.closeEntry();
            directory = data.size();
        }

        // The JDK always writes the optional signature. Remove it and adjust both affected offsets.
        byte[] bytes = data.toByteArray();
        ByteBuffer archive = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(ZipConstants.EXTSIG, archive.getInt(descriptor));
        int secondHeader = directory + ZipConstants.CENHDR + archive.getShort(directory + ZipConstants.CENNAM);
        archive.putInt(secondHeader + ZipConstants.CENOFF, descriptor + ZipConstants.EXTHDR - Integer.BYTES);
        archive.putInt(bytes.length - ZipConstants.ENDHDR + ZipConstants.ENDOFF, directory - Integer.BYTES);
        data.reset();
        data.write(bytes, 0, descriptor);
        data.write(bytes, descriptor + Integer.BYTES, bytes.length - descriptor - Integer.BYTES);
        return data.toByteArray();
    }

    @Test
    void extractsDeflatedEntryLargerThanTwoGiBAndReadsNextEntry(@TempDir Path directory) throws IOException {
        Path archive = directory.resolve("large.zip");
        long expectedSize = 2L * 1024 * 1024 * 1024 + 1;
        // Use the JDK writer and reuse a compressible block to keep the archive small.
        try (var zip = new java.util.zip.ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(archive)))) {
            zip.setLevel(Deflater.BEST_SPEED);
            zip.putNextEntry(new java.util.zip.ZipEntry("large.bin"));
            byte[] block = new byte[1024 * 1024];
            for (int i = 0; i < 2048; i++) zip.write(block);
            zip.write(1);
            zip.putNextEntry(new java.util.zip.ZipEntry("next.bin"));
            zip.write(42);
        }

        try (var zip = new ZipInputStream(new BufferedInputStream(Files.newInputStream(archive)))) {
            ZipEntry entry = zip.getNextEntryForExtraction();
            assertEquals(-1L, entry.getSize());
            assertEquals(expectedSize, zip.transferTo(OutputStream.nullOutputStream()));
            assertEquals(expectedSize, entry.getSize());
            assertEquals("next.bin", zip.getNextEntryForExtraction().getName());
            assertEquals(42, zip.read());
            assertNull(zip.getNextEntryForExtraction());
        }
    }
}
