package sk.iway.iwcm.admin.upload;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores the temporary part paths and request metadata for a chunked upload in the HTTP session.
 */
public class PartialUploadHolder implements Serializable {
    private static final long serialVersionUID = 1L;
    private int chunks;
    private String name;

    private List<String> partPaths;
    // Server-counted bytes from fully stored Parts, carried across chunk requests in the session.
    // A long prevents the cumulative count from wrapping at the int-sized configured upload limit.
    private long receivedBytes;
    private FileArchiveBulkUploadOptions fileArchiveBulkUploadOptions;

    public PartialUploadHolder(int chunks, String name)
    {
        this.chunks = chunks;
        this.name = name;
        // Grow only as chunks arrive; the client-provided total must not trigger a large upfront allocation.
        partPaths = new ArrayList<>();
    }

    public int getChunks()
    {
        return chunks;
    }

    public void setChunks(int chunks)
    {
        this.chunks = chunks;
    }

    public String getName()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public List<String> getPartPaths()
    {
        return partPaths;
    }

    public void setPartPaths(List<String> partPaths)
    {
        this.partPaths = partPaths;
    }

    long getReceivedBytes() {
        return receivedBytes;
    }

    void setReceivedBytes(long receivedBytes) {
        this.receivedBytes = receivedBytes;
    }

    FileArchiveBulkUploadOptions getFileArchiveBulkUploadOptions()
    {
        return fileArchiveBulkUploadOptions;
    }

    void setFileArchiveBulkUploadOptions(FileArchiveBulkUploadOptions fileArchiveBulkUploadOptions)
    {
        this.fileArchiveBulkUploadOptions = fileArchiveBulkUploadOptions;
    }
}
