package sk.iway.iwcm.io;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import jakarta.activation.FileDataSource;

/** Read-only mail attachment that reopens the CMS file each time its content is requested. */
public class IwcmFileDataSource extends FileDataSource {
    private final IwcmFile file;

    public IwcmFileDataSource(IwcmFile file) {
        super(file.getAbsolutePath());
        this.file = file;
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return new IwcmInputStream(file);
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        throw new IOException("Mail attachment is read-only");
    }
}
