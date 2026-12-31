package sk.iway.iwcm.common;

import java.io.File;
import java.io.IOException;

import org.apache.commons.io.function.IORunnable;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.form.FormMailAction;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.system.multidomain.DomainRequestBeanScope;

/**
 *  FilePathTools.java - trieda pre preklad ciest k statickym suborom Cloudu
 *
 *@Title        webjet7
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2013
 *@author       $Author: jeeff jeeff $
 *@version      $Revision: 1.3 $
 *@created      Date: 14.2.2013 15:34:12
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class FilePathTools
{
	public static final String DEFAULT_DOMAIN_FOLDER = "defaulthost";
	public static final String DEFAULT_FILE_HISTORY_DIR = "/WEB-INF/libfilehistory";

    private static String[] CLIENT_ABORT_MESSAGES = null;

	private static String normalizeVirtualPath(String virtualPath)
	{
		if (Tools.isEmpty(virtualPath)) return "/";

		if (virtualPath.indexOf("//")!=-1) virtualPath = Tools.replace(virtualPath, "//", "/");
		if (virtualPath.indexOf("\\")!=-1) virtualPath = Tools.replace(virtualPath, "\\", "/");
		if (virtualPath.length()==0 || virtualPath.charAt(0)!='/') virtualPath ='/' + virtualPath;

		return virtualPath;
	}

	/**
	 * Checks whether a virtual path uses external storage, including temporary uploads and default file history.
	 * @param virtualPath path relative to the web application
	 * @return true if the path is mapped to external storage
	 */
	public static boolean isExternalDir(String virtualPath)
	{
		if (isExternalDirs())
		{
			virtualPath = normalizeVirtualPath(virtualPath);
			String virtualPathLC = virtualPath.toLowerCase();
			//jeeff: toto som zrusil aby sme nemuseli pri uprave CSS menit X webov || virtualPathLC.startsWith("/css") || virtualPathLC.startsWith("/jscripts")
			if (virtualPathLC.startsWith("/images") ||
					virtualPathLC.startsWith("/files") ||
					virtualPathLC.startsWith("/shared") ||
					virtualPath.startsWith(Constants.getString("thumbServletCacheDir")) ||
					virtualPath.startsWith(FormMailAction.FORM_FILE_DIR) ||
					virtualPathLC.startsWith("/web-inf/tmp/") ||
					isDefaultFileHistoryPath(virtualPath)
				) return true;
		}
		return false;
	}

	private static boolean isDefaultFileHistoryPath(String path) {
		if (!path.equals(DEFAULT_FILE_HISTORY_DIR) && !path.startsWith(DEFAULT_FILE_HISTORY_DIR + "/")) return false;
		String history = Constants.getString("fileHistoryPath");
		return DEFAULT_FILE_HISTORY_DIR.equals(history) || (DEFAULT_FILE_HISTORY_DIR + "/").equals(history);
	}

	/**
	 * Returns true if external folders are enabled (cloudStaticFilesDir is set), false otherwise
	 * @return
	 */
	public static boolean isExternalDirs() {
		return Tools.isNotEmpty(Constants.getString("cloudStaticFilesDir"));
	}

	/**
	 * Runs scheduled cleanup once for shared temporary storage or in each domain's request context
	 * when /WEB-INF/tmp/ is stored separately. A failure in one domain does not skip the others.
	 * @param cleanup operation that resolves its temporary files via Tools.getRealPath
	 * @throws IOException if cleanup of the shared directory fails
	 */
	public static void runTempFileCleanup(IORunnable cleanup) throws IOException {
		if (!isExternalDirs() || !Constants.getBoolean("multiDomainEnabled")) {
			cleanup.run();
			return;
		}

		for (String domain : GroupsDB.getInstance().getAllDomainsList()) {
			try (DomainRequestBeanScope ignored = DomainRequestBeanScope.open(domain)) {
				cleanup.run();
			} catch (IOException | RuntimeException e) {
				Logger.error(FilePathTools.class, "Temporary file cleanup failed for domain " + domain, e);
			}
		}
	}

	/**
	 * Hellper pre ziskanie virtual path z realnej cesty, nepouzivat napriamo, len cez IwcmFsDB.getVirtualPath
	 * @param realPath
	 * @return
	 */
	public static String getVirtualPathHellper(String realPath)
	{
		String domainBaseFolder = getDomainBaseFolder();
		if (realPath.equals(domainBaseFolder))
		{
			return "/";
		}
		if (realPath.startsWith(domainBaseFolder)==false && realPath.contains(File.separatorChar+"shared"))
		{
			//ak realPath obsahuje shared, tak skusme pouzit shared folder
			domainBaseFolder = getDomainBaseFolder("shared");
			//its shared domain base folder, e.g. .../static-files/shared/ (not .../static-files/sharer/shared) so virtualPath is root
			if (domainBaseFolder.equals(realPath)) return "/";
		}
		if (realPath.startsWith(domainBaseFolder))
		{
			String virtualPath = realPath.substring(domainBaseFolder.length());
			virtualPath = virtualPath.replace('\\', '/');
			if (isExternalDir(virtualPath))
			{
				return virtualPath;
			}
		}

		return null;
	}

	/**
	 * Builds the relative storage folder for a domain without adding the storage root.
	 * Multidomain mode lowercases the name and removes {@code www.}; cloud installations also
	 * prepend a three-level prefix derived from the first three characters.
	 *
	 * @param domain domain name; must be non-null when multidomain mode is enabled
	 * @return relative domain folder, or {@code defaulthost} when multidomain mode is disabled
	 */
	public static String getDomainFolderName(String domain)
	{
		if (Constants.getBoolean("multiDomainEnabled")==false)
		{
			return DEFAULT_DOMAIN_FOLDER;
		}

		domain = domain.toLowerCase();

		if (domain.startsWith("www.")) domain = domain.substring(4);

		if (domain.length() > 3 && "cloud".equals(Constants.getInstallName()))
		{
			domain = domain.charAt(0)+File.separator+domain.charAt(1)+File.separator+domain.charAt(2)+File.separator+domain;
		}

		return domain;
	}

	/**
	 * Vrati cestu k adresaru pre aktualnu domenu
	 * @return
	 */
	public static String getDomainBaseFolder()
	{
		return getDomainBaseFolder(CloudToolsForCore.getDomainName());
	}

	/**
	 * Vrati cestu k adresaru pre zadanu domenu
	 * @param domain
	 * @return
	 */
	public static String getDomainBaseFolder(String domain)
	{
		return expandStaticFilesDir(Constants.getString("cloudStaticFilesDir")) + getDomainFolderName(domain);
	}

	/**
	 * Expands the leading {FILE_ROOT} macro without appending a domain name.
	 * @param cloudStaticFilesDir global or domain-specific static files directory
	 * @return the configured directory with the application root substituted
	 */
	public static String expandStaticFilesDir(String cloudStaticFilesDir)
	{
		final String FILE_ROOT_MACRO = "{FILE_ROOT}";
		if (cloudStaticFilesDir.startsWith(FILE_ROOT_MACRO)) {
			String root = Tools.getRealPath("/");
			if (root.endsWith(""+File.separatorChar)==false) root = root+File.separatorChar;

			cloudStaticFilesDir = root + cloudStaticFilesDir.substring(FILE_ROOT_MACRO.length());

			if (cloudStaticFilesDir.endsWith(""+File.separatorChar)==false) cloudStaticFilesDir = cloudStaticFilesDir+File.separatorChar;
		}
		return cloudStaticFilesDir;
	}

	public static boolean writeFileOut(String path, HttpServletRequest req, HttpServletResponse res)
	{
		//pre cloud WebJET posielame inu cestu k suborom
		IwcmFile f = new IwcmFile(Tools.getRealPath(path));
		return writeFileOut(f, req, res);
	}

	/**
	 * Serves a file with content type, conditional-request and byte-range handling.
	 * JSP and class files are excluded. Client disconnects count as handled; S3 serving failures
	 * produce a 503 response when the response has not yet been committed.
	 *
	 * @param f source file in its selected storage backend
	 * @param req HTTP request containing method and conditional or range headers
	 * @param res HTTP response receiving headers and file content
	 * @return true if the request was handled, including client aborts and S3 serving errors;
	 *         false for an unsuitable file or another unhandled serving failure
	 */
	public static boolean writeFileOut(IwcmFile f, HttpServletRequest req, HttpServletResponse res)
	{
		if (f.exists() && f.isFile())
		{
			if (f.getName().toLowerCase().endsWith(".jsp") || f.getName().toLowerCase().endsWith(".class"))
			{
				//toto nevieme, nerob nic
			}
			else
			{
					try
					{
						MultipartFileSender.fromFile(f)
						.with(req)
						.with(res)
						.serveResource();

						return true;
					}
					catch (Exception ex)
					{
                        if ((!f.isS3() && ex instanceof IOException) || isClientAbortException(ex)) {
                            Logger.debug(FilePathTools.class, "Client aborted connection: " + ex.getMessage());
                            return true;
                        }
                        Logger.error(FilePathTools.class, "Error while sending file to client: " + ex.getMessage());
                        if (f.isS3()) {
                            if (!res.isCommitted()) {
                                res.reset();
                                res.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                            }
                            return true;
                        }
					}
			}
		}
		return false;
	}

    /**
     * checks whether the given exception or any of its causes is a client abort exception
     * @return true if it is a client abort exception, false otherwise
     */
    private static boolean isClientAbortException(Exception ex)
    {
		if (CLIENT_ABORT_MESSAGES == null) CLIENT_ABORT_MESSAGES = Constants.getArray("clientAbortMessages");

        Throwable current = ex;
        while (current != null)
        {
            String msg = current.getMessage();
            if (msg != null)
            {
                String lower = msg.toLowerCase();
                for (String pattern : CLIENT_ABORT_MESSAGES)
                {
                    if (lower.contains(pattern)) {
                        return true;
                    }
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
