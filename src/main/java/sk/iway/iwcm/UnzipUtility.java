package sk.iway.iwcm;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;

import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipInputStream;

/**
 * This utility extracts files and directories of a standard zip file to
 * a destination directory.
 * @author www.codejava.net
 *
 */
public class UnzipUtility {
    /** Extracts a ZIP archive into the given directory, including empty directories. */
    public static void unzip(File zipFile, File destDir) throws IOException {
        Files.createDirectories(destDir.toPath());
        try (ZipInputStream zipIn = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zipIn.getNextEntryForExtraction()) != null) {
                File target = FileTools.resolveArchiveEntry(destDir, entry.getNameForExtraction());
                if (entry.isDirectory()) {
                    Files.createDirectories(target.toPath());
                } else {
                    Files.createDirectories(target.getParentFile().toPath());
                    try (FileOutputStream out = new FileOutputStream(target)) {
                        zipIn.transferTo(out);
                    }
                }
            }
        }
    }
}
