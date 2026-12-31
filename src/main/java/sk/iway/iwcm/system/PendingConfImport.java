package sk.iway.iwcm.system;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.LinkOption;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;

import sk.iway.iwcm.Logger;

/** Keeps a configuration preview tied to its upload until confirmation or session expiry. */
public final class PendingConfImport implements HttpSessionBindingListener, Serializable
{
    private static final long serialVersionUID = 1L;
    private static final String PREFIX = PendingConfImport.class.getName() + ".";

    private final File file;

    private PendingConfImport(File file)
    {
        this.file = file;
    }

    static void register(HttpSession session, File file)
    {
        session.setAttribute(PREFIX + file.getName(), new PendingConfImport(file));
    }

    public static PendingConfImport find(HttpSession session, String name)
    {
        Object pending = session.getAttribute(PREFIX + name);
        if (pending instanceof PendingConfImport upload && Files.isRegularFile(upload.file.toPath(), LinkOption.NOFOLLOW_LINKS))
            return upload;
        return null;
    }

    public String getName()
    {
        return file.getName();
    }

    public InputStream openStream() throws IOException
    {
        return Files.newInputStream(file.toPath(), LinkOption.NOFOLLOW_LINKS);
    }

    public void delete(HttpSession session) throws IOException
    {
        Files.deleteIfExists(file.toPath());
        session.removeAttribute(PREFIX + file.getName());
    }

    @Override
    public void valueBound(HttpSessionBindingEvent event)
    {
        // Servlet 3.1 requires this callback. Only unbinding needs cleanup.
    }

    @Override
    public void valueUnbound(HttpSessionBindingEvent event)
    {
        try
        {
            Files.deleteIfExists(file.toPath());
        }
        catch (IOException ex)
        {
            Logger.error(ex);
        }
    }
}
