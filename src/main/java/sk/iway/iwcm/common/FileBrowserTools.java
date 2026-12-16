package sk.iway.iwcm.common;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.input.CloseShieldInputStream;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.system.metadata.MetadataCleaner;

public class FileBrowserTools {
    private static List<String> forbiddenSymbols = null; //NOSONAR
    static
    {
        //forbiddenSymbols = new Hashtable();
        forbiddenSymbols = new ArrayList<>();

        // hardcoded forbidden symbols
        forbiddenSymbols.add(":");
        forbiddenSymbols.add("..");
        forbiddenSymbols.add("^");
        forbiddenSymbols.add("~");
        forbiddenSymbols.add("`");
        forbiddenSymbols.add("'");
        forbiddenSymbols.add("&");
        forbiddenSymbols.add("%");
        forbiddenSymbols.add("$");
        forbiddenSymbols.add("!");
        forbiddenSymbols.add("|");
        forbiddenSymbols.add("\"");
        forbiddenSymbols.add(";");
        forbiddenSymbols.add(",");
        forbiddenSymbols.add("?");
        forbiddenSymbols.add("*");
        forbiddenSymbols.add(">");
        forbiddenSymbols.add("<");

        // configured forbidden symbols
        addForbidenSymbolsFromConfig();

        // hardcoded forbidden strings
        forbiddenSymbols.add(".java");
        forbiddenSymbols.add(".lib");
        forbiddenSymbols.add("cvs");
        forbiddenSymbols.add(".svn");
        forbiddenSymbols.add("lost+found");
    }

    protected FileBrowserTools() {
        //utility class
    }

    /**
     * Checks whether a file name or path contains a forbidden character or substring.
     *
     * @param name file name or path to check; may be {@code null}
     * @return {@code true} when a forbidden character or substring is found
     */
    public static boolean hasForbiddenSymbol(String name)
    {
        return getForbiddenSymbol(name) != null;
    }

    /**
     * Finds a forbidden character or substring using the same exceptions as filename validation.
     *
     * @param name file name or path to check; may be {@code null}
     * @return the first matching token in the forbidden list, or {@code null} when none is found
     */
    public static String getForbiddenSymbol(String name)
    {
        if (name == null)
        {
            return null;
        }
        //prevents to list ai-chat private paths in the file browser
        if (sk.iway.iwcm.components.ai.chat.AiChatPaths.isPrivate(name)) return "ai-chat";

        //in html folder we have valid files with name showdoc.dodocid=1234.html, allow this
        name = name.replace("showdoc.dodocid=" , "");

        name = name.toLowerCase();
        for (String fSymbol : forbiddenSymbols)
        {
            if ("$".equals(fSymbol) && name.endsWith(".class"))
            {
                // Allow JVM inner class names, but keep dollar signs forbidden in parent directories.
                int fileNameStart = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1;
                if (name.substring(0, fileNameStart).indexOf('$') == -1) continue;
            }
            if (name.indexOf(fSymbol) != -1)
            {
                return fSymbol;
            }
        }
        return null;
    }

    public enum UploadResult {
        SAVED(null),
        CLEANING_FAILED("components.elfinder.commands.upload.metadataError"),
        WRITE_FAILED("multiple_files_upload.upload_error");

        private final String errorKey;

        UploadResult(String errorKey) {
            this.errorKey = errorKey;
        }

        public String getErrorKey() {
            return errorKey;
        }
    }

    /** Closes the input and returns whether the upload was saved to its destination. */
    public static boolean saveUpload(InputStream input, File target, long size, String originalName)
    {
        return saveUploadWithResult(input, new IwcmFile(target), size, originalName) == UploadResult.SAVED;
    }

    /**
     * Cleans matching uploads before replacing the destination or recording its file history.
     * The gallery can rename a .jpeg upload to .jpg, so check both names.
     * Closes the input stream and distinguishes cleaning failures from storage write failures.
     */
    public static UploadResult saveUploadWithResult(InputStream input, IwcmFile target, long size, String originalName)
    {
        String filename = target.getName();
        if (!filename.equals(originalName) && requiresCleaning(originalName.trim(), size))
        {
            filename = originalName.trim();
        }
        if (!requiresCleaning(filename, size))
        {
            return writeUpload(input, target);
        }

        Path directory = null;
        try
        {
            Path staged;
            try (input)
            {
                directory = Files.createTempDirectory("webjet-metadata-");
                staged = stageUpload(input, directory, filename, size, true);
            }
            return writeUpload(Files.newInputStream(staged), target);
        }
        catch (IOException | UncheckedIOException ex)
        {
            Logger.error(ex);
            return UploadResult.CLEANING_FAILED;
        }
        finally
        {
            // Some cleaners leave a backup next to the processed file.
            if (directory != null)
            {
                FileUtils.deleteQuietly(directory.toFile());
            }
        }
    }

    private static UploadResult writeUpload(InputStream input, IwcmFile target)
    {
        if (FileTools.copyFile(input, target)) {
            return UploadResult.SAVED;
        }
        return UploadResult.WRITE_FAILED;
    }

    private static boolean requiresCleaning(String filename, long size)
    {
        return Tools.isNotEmpty(Constants.getString("metadataRemoverCommand"))
                && size >= Constants.getLong("metadataRemoveMinFileSize") && MetadataCleaner.matchesExtension(filename);
    }

    /** Keep only the format extension in the temporary path passed to the external command. */
    private static Path stageUpload(InputStream input, Path directory, String filename, long size, boolean clean) throws IOException
    {
        String extension = FileTools.getFileExtension(filename);
        if (!extension.matches("[a-z0-9]+"))
        {
            if (clean)
            {
                throw new IOException("Invalid metadata cleaner file extension");
            }
            extension = "tmp";
        }
        Path staged = Files.createTempFile(directory, "upload-", "." + extension);
        try (var output = Files.newOutputStream(staged))
        {
            long copied = input.transferTo(output);
            if (size > 0 && copied != size)
            {
                throw new IOException("Incomplete upload for metadata cleaning");
            }
        }
        if (clean && (!MetadataCleaner.removeMetadata(new IwcmFile(staged.toFile())) || !Files.isRegularFile(staged)
                || (size > 0 && Files.size(staged) == 0)))
        {
            throw new IOException("Metadata cleaning failed");
        }
        return staged;
    }

    /** Returns a temporary copy owned by the caller, or null when cleaning is disabled or fails. */
    public static IwcmFile cleanMetadata(InputStream is, int length, String filename, boolean closeIs)
    {
        if (Tools.isEmpty(Constants.getString("metadataRemoverCommand")))
        {
            return null;
        }
        Path directory = null;
        try
        {
            Path staged;
            try (InputStream input = closeIs ? is : CloseShieldInputStream.wrap(is))
            {
                directory = Files.createTempDirectory("webjet-metadata-");
                staged = stageUpload(input, directory, filename.trim(), length, requiresCleaning(filename.trim(), length));
            }
            // The caller only owns the result, not the cleaner's backup files.
            return new IwcmFile(Files.move(staged, directory.resolveSibling(staged.getFileName())).toFile());
        }
        catch (IOException | UncheckedIOException ex)
        {
            Logger.error(ex);
            return null;
        }
        finally
        {
            if (directory != null)
            {
                FileUtils.deleteQuietly(directory.toFile());
            }
        }
    }

    /**
     * Prida zakazane znaky z konfiguracie do zoznamu zakazanych znakov
     * Znaky cita z konfiguracnej premennje FileBrowserTools.forbiddenSymbols, ktora je zoznam oddeleny ciarkou
     */
    private static void addForbidenSymbolsFromConfig() {
        String[] configuredForbiddenSymbols = Constants.getArray("FileBrowserTools.forbiddenSymbols");
        if(configuredForbiddenSymbols != null && configuredForbiddenSymbols.length > 0) {
            for (String configuredForbiddenSymbol : configuredForbiddenSymbols)
            {
                forbiddenSymbols.add(configuredForbiddenSymbol);
            }
        }
    }

}
