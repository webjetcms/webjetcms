package sk.iway.iwcm.sync.export;

import java.beans.XMLEncoder;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.output.CloseShieldOutputStream;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.file_archiv.FileArchivatorBean;
import sk.iway.iwcm.components.file_archiv.FileArchivatorKit;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmInputStream;
import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipOutputStream;

/** Publishes File Archive ZIPs in the same private storage as page exports. */
public final class FileArchiveExport {
    static final Pattern ARCHIVE_NAME = Pattern.compile("d[0-9]+-file_archiv_export_[a-zA-Z0-9._-]+\\.zip");

    private FileArchiveExport() {}

    private static String domainPrefix(Identity user) throws AccessDeniedException {
        if (user == null || !user.isAdmin() || !user.isEnabledItem("menuFileArchivExportFiles")) {
            throw new AccessDeniedException("File Archive export");
        }
        int domainId = Constants.getBoolean("multiDomainEnabled")
                ? GroupsDB.getDomainId(CloudToolsForCore.getDomainName()) : CloudToolsForCore.getDomainId();
        if (domainId < 1) {
            throw new AccessDeniedException("Unknown File Archive domain");
        }
        return "d" + domainId + "-";
    }

    /** Returns the download UUID only after the entire archive has been written. */
    public static String create(Identity user, String downloadName, List<FileArchivatorBean> files) throws IOException {
        String storedName = domainPrefix(user) + downloadName;
        if (!ARCHIVE_NAME.matcher(storedName).matches()) {
            throw new IOException("Invalid File Archive export name");
        }
        String id = UUID.randomUUID().toString();
        Path root = Files.createDirectories(SyncExportStorage.storageRoot());
        Path directory = Files.createDirectory(root.resolve(id));
        Path pending = directory.resolve("export.part");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(pending))) {
                writeEntries(zip, files);
            }
            Files.move(pending, directory.resolve(storedName), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(pending);
            Files.delete(directory);
            throw e;
        }
        return id;
    }

    private static void writeEntries(ZipOutputStream zip, List<FileArchivatorBean> files) throws IOException {
        String archiveRoot = StringUtils.strip(FileArchivatorKit.getArchivPath(), "/");
        List<FileArchivatorBean> records = new ArrayList<>(files.size());
        for (FileArchivatorBean file : files) {
            // The import expects relative paths. Other requests may still be using the cached beans.
            FileArchivatorBean record = new FileArchivatorBean();
            BeanUtils.copyProperties(file, record);
            String path = StringUtils.removeStart(file.getFilePath(), "/");
            record.setFilePath(StringUtils.removeStart(path, archiveRoot + "/"));
            records.add(record);
        }

        zip.putNextEntry(new ZipEntry("file_archiv_export_objects.xml"));
        try (XMLEncoder encoder = new XMLEncoder(CloseShieldOutputStream.wrap(zip))) {
            encoder.setExceptionListener(e -> {
                throw new IllegalStateException("Cannot write File Archive XML", e);
            });
            encoder.writeObject(records);
        }
        zip.closeEntry();

        Set<String> entries = new HashSet<>();
        for (FileArchivatorBean record : records) {
            String entry = record.getVirtualPath();
            if (FilenameUtils.getPrefixLength(entry) != 0 || !entry.equals(FilenameUtils.normalize(entry, true))) {
                throw new IOException("Invalid File Archive entry: " + entry);
            }
            if (!entries.add(entry)) {
                continue;
            }
            IwcmFile source = IwcmFile.fromVirtualPath("/" + archiveRoot, entry);
            if (source.isFile()) {
                try (IwcmInputStream input = new IwcmInputStream(source)) {
                    zip.putNextEntry(new ZipEntry(entry));
                    input.transferTo(zip);
                    zip.closeEntry();
                }
            }
        }
    }

    static SyncExportStorage.Archive find(Identity user, String id) throws IOException {
        String prefix = domainPrefix(user);
        if (id == null || !SyncExportStorage.UUID_PATTERN.matcher(id).matches()) {
            return null;
        }
        Path directory = SyncExportStorage.storageRoot().resolve(id);
        if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            try (var files = Files.newDirectoryStream(directory, prefix + "file_archiv_export_*.zip")) {
                for (Path file : files) {
                    String name = file.getFileName().toString();
                    if (ARCHIVE_NAME.matcher(name).matches() && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                        return new SyncExportStorage.Archive(file, name.substring(prefix.length()));
                    }
                }
            } catch (NoSuchFileException ignored) {
                // The cleanup job may have removed the export during lookup.
            }
        }
        return null;
    }

    /** Deletes the authorized export and returns its display name, or null if it is unavailable. */
    public static String delete(Identity user, String id) throws IOException {
        SyncExportStorage.Archive archive = find(user, id);
        if (archive == null || !Files.deleteIfExists(archive.path())) {
            return null;
        }
        Files.deleteIfExists(archive.path().getParent());
        return archive.downloadName();
    }
}
