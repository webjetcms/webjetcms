package sk.iway.iwcm.components.proxy;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URI;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.http.Header;
import org.apache.http.HeaderElement;
import org.apache.http.HttpEntity;
import org.apache.http.NameValuePair;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.NTCredentials;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.client.protocol.HttpClientContext;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.client.SystemDefaultCredentialsProvider;
import org.apache.http.message.BasicHeaderValueParser;
import org.apache.http.message.BasicNameValuePair;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.proxy.jpa.ProxyBean;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.system.context.ContextFilter;
import sk.iway.iwcm.tags.WriteTag;
import sk.iway.iwcm.users.UsersDB;

/**
 *  ProxyByHttpClient.java - proxy vykonane pomocou JakartaHttpClienta, vie modifikovat encoding
 *
 *@Title        webjet4
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2008
 *@author       $Author: jeeff $
 *@version      $Revision: 1.4 $
 *@created      Date: 10.11.2008 13:43:48
 *@modified     $Date: 2009/09/10 19:59:49 $
 */
@SuppressWarnings("deprecation")
public class ProxyByHttpClient4
{
	private static final int MAX_COOKIE_REDIRECTS = 10;

	protected ProxyByHttpClient4() {
		//utility class
	}

	public static void service(ProxyBean proxy, HttpServletRequest req, HttpServletResponse response) throws ServletException, IOException
	{
		Logger.debug(ProxyByHttpClient4.class, "ProxyByHttpClient - service");
		String path = null;
		String data = null;
		try (CloseableHttpClient client = HttpClients.custom().useSystemProperties().disableRedirectHandling().build())
		{
			String originalURI = req.getRequestURI();
			if (ContextFilter.isRunning(req)) originalURI = ContextFilter.removeContextPath(req.getContextPath(), originalURI);

			req.setAttribute("path_filter_orig_path", originalURI);

			ProxyTarget target;
			try {
				target = new ProxyTarget(proxy, originalURI, req.getQueryString());
			} catch (IllegalArgumentException ex) {
				response.sendError(HttpServletResponse.SC_BAD_REQUEST);
				return;
			}
			path = target.requestUri().getRawPath();
			req.setAttribute("path_filter_proxy_path", path);
			boolean includeIntoPage = Proxy.isIncludeIntoPage(proxy, path);

			HttpClientContext context = HttpClientContext.create();
			if ("ntlm".equalsIgnoreCase(proxy.getAuthMethod()) || "basic".equalsIgnoreCase(proxy.getAuthMethod()))
			{
				AuthScope authScope = new AuthScope(target.host());
				// Keep target credentials separate from the system proxy credentials.
				CredentialsProvider credsProvider = new SystemDefaultCredentialsProvider();
				if ("ntlm".equalsIgnoreCase(proxy.getAuthMethod()))
				{
					credsProvider.setCredentials(authScope, new NTCredentials(proxy.getAuthUsername(), proxy.getAuthPassword(), proxy.getAuthHost(), proxy.getAuthDomain()));
				}
				else
				{
					credsProvider.setCredentials(authScope, new UsernamePasswordCredentials(proxy.getAuthUsername(), proxy.getAuthPassword()));
				}
				context.setCredentialsProvider(credsProvider);
			}

			if (!isMethodAllowed(proxy, req.getMethod())) {
				response.setStatus(HttpServletResponse.SC_FORBIDDEN);
				return;
			}

			HttpRequestBase method = null;
			if ("GET".equalsIgnoreCase(req.getMethod()))
			{

				method = new HttpGet(target.requestUri());
			}
			else
			{
				if (req.getHeader("Content-type")!=null && req.getHeader("Content-type").indexOf("multipart/form-data")!=-1)
				{
					/*
					Logger.debug(ProxyByHttpClient4.class,"JE TO POST (multipart): " + fullPath);
					MultipartPostMethod pmethod = new MultipartPostMethod(fullPath);
					pmethod.setRequestHeader("Content-type", "multipart/form-data;");

					DiskFileUpload fu = new DiskFileUpload();
					// maximum size before a FileUploadException will be thrown
			      fu.setSizeMax(100000000);
			      // maximum size that will be stored in memory
			      fu.setSizeThreshold(0);
			      // the location for saving data that is larger than getSizeThreshold()
			      File uploadDir = new File(Tools.getRealPath("/WEB-INF/tmp/upload-"+Tools.getNow()+"/"));
			      if(uploadDir.mkdirs() == false)
			      	throw new FileUploadException("Unable to create directory "+"/WEB-INF/tmp/upload-"+Tools.getNow()+"/");
			      fu.setRepositoryPath(uploadDir.getPath());

			      List<FileItem> fileItems = fu.parseRequest(req);
			      for (FileItem file : fileItems)
			      {
			      	if (file.isFormField())
			      	{
			      		Logger.debug(ProxyByHttpClient4.class, "Adding parameter: " + file.getFieldName());
			      		String value = file.getString(SetCharacterEncodingFilter.getEncoding());
							Logger.debug(ProxyByHttpClient4.class,"param: " + file.getFieldName()+"="+value);
							//pmethod.addParameter(file.getFieldName(), value);
							StringPart sp = new StringPart(file.getFieldName(), value, proxy.getEncoding());
							//inak nam tam nastavovalo transfer encoding s cim mali ASP uploady problem
							sp.setTransferEncoding(null);
							pmethod.addPart(sp);
			      	}
			      }
			      for (FileItem file : fileItems)
			      {
			      	if (file.isFormField()==false && file instanceof DefaultFileItem)
			      	{
			      		DefaultFileItem dfi = (DefaultFileItem)file;
			      		Logger.debug(ProxyByHttpClient4.class,"Adding FILE: " + file.getFieldName()+"="+dfi.getStoreLocation().getPath());
			      		//pmethod.addParameter(file.getFieldName(), file.getName(), dfi.getStoreLocation());
			      		FilePart fp = new FilePart(file.getFieldName(), file.getName(), dfi.getStoreLocation());
			      		pmethod.addPart(fp);
			      	}
			      }

			      //vymaz subory z tmp adresara

			      method = pmethod;
			      */
				}
				else
				{
					HttpPost pmethod = new HttpPost(target.requestUri());
					pmethod.setHeader("Content-type", "application/x-www-form-urlencoded; charset="+proxy.getEncoding());

				   Enumeration<String> params = req.getParameterNames();
				   int i;
				   String[] values;
				   String name;
				   List<NameValuePair> nvps = new ArrayList<>();
					while (params.hasMoreElements())
					{
						name = params.nextElement();
						values = req.getParameterValues(name);
						for (i=0; i<values.length; i++)
						{
							Logger.debug(ProxyByHttpClient4.class,"param: " + name+"="+values[i]);
							//pmethod.getParams().setParameter(name, values[i]);
							nvps.add(new BasicNameValuePair(name, values[i]));
						}
					}
					pmethod.setEntity(new UrlEncodedFormEntity(nvps, proxy.getEncoding()));

					method = pmethod;
				}

			}

			if (method != null) {
				//preposli hlavicky
				Enumeration<String> en = req.getHeaderNames();
				while (en.hasMoreElements())
				{
					String key = en.nextElement();
					// Filter incoming headers:
					// HttpClient derives Host from the configured destination, including a non-default port.
					if ("Host".equalsIgnoreCase(key) || "Connection".equalsIgnoreCase(key) || "If-Modified-Since".equalsIgnoreCase(key) ||
								"If-None-Match".equalsIgnoreCase(key) || "Accept-Encoding".equalsIgnoreCase(key) ||
								"Cookie".equalsIgnoreCase(key) || "content-type".equalsIgnoreCase(key) || "content-length".equalsIgnoreCase(key))
					{
						//tieto preskakujem
						Logger.debug(ProxyByHttpClient4.class, "header: SKIP " + key + ": " + req.getHeader(key));
					}
					else if ("authorization".equalsIgnoreCase(key))
					{
						//nastavujeme dole
						Logger.debug(ProxyByHttpClient4.class, "header: SKIP " + key + ": " + req.getHeader(key));
					}
					else
					{
						String value = req.getHeader(key);
						method.addHeader(key, value);
						Logger.debug(ProxyByHttpClient4.class, "header: " + key + ": " + value);
					}
				}

				if (method.containsHeader("Range")) {
					// Keep the response bytes aligned with Content-Range, including after redirects.
					method.setHeader("Accept-Encoding", "identity");
					context.setRequestConfig(RequestConfig.copy(context.getRequestConfig())
							.setContentCompressionEnabled(false).build());
				}

				Principal principal = req.getUserPrincipal();
				if (principal != null && Tools.isNotEmpty(principal.getName()))
				{
					Logger.debug(ProxyByHttpClient4.class, "header: AUTH_USER_CMS: " + principal.getName());
					method.addHeader("AUTH_USER_CMS", principal.getName());
				}
				else
				{
					Identity user = UsersDB.getCurrentUser(req);
					if (user != null)
					{
						Logger.debug(ProxyByHttpClient4.class, "header: AUTH_USER_CMS: " + user.getLogin());
						method.addHeader("AUTH_USER_CMS", user.getLogin());
					}
				}
			}

			/*
			String authState = (String)req.getSession().getAttribute(AUTH_STATE_KEY);
			Logger.debug(ProxyByHttpClient.class, "authState: "+authState);
			if (authState == null)
			{

			}
			else if ("NTLM".equals(authState))
			{
				String value = "NTLM TlRMTVNTUAABAAAAB4IIogAAAAAAAAAAAAAAAAAAAAAFAs4OAAAADw==";
				Logger.debug(ProxyByHttpClient.class, "header: authorization1: " + value);
				method.addRequestHeader("authorization", value);
			}
			else if (authState.startsWith("NTLM"))
			{
				//String value = Tools.replace(req.getHeader("authorization"), "Negotiate", "NTLM");
				String value = req.getHeader("authorization");
				Logger.debug(ProxyByHttpClient.class, "header: authorization2: " + value);
				method.addRequestHeader("authorization", value);
			}
			*/


			if (method == null) {
				response.sendError(HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE);
				return;
			}

			try (CloseableHttpResponse hcResponse = executeRequest(client, context, target, method, proxy, req.getContextPath(), response)) {
				if (hcResponse == null) {
					return;
				}

				HttpEntity entity = hcResponse.getEntity();
				if (entity != null && method.containsHeader("Range") && hcResponse.containsHeader("Content-Encoding")) {
					// Some servers ignore identity. Range responses are passed through without decoding.
					List<String> encodings = new ArrayList<>();
					for (Header header : hcResponse.getHeaders("Content-Encoding")) {
						for (String value : header.getValue().split(",")) {
							String encoding = value.trim();
							if ("identity".equalsIgnoreCase(encoding)) continue;
							if (includeIntoPage || !acceptsEncoding(req, encoding)) {
								response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
								return;
							}
							encodings.add(encoding);
						}
					}
					if (!encodings.isEmpty()) response.setHeader("Content-Encoding", String.join(", ", encodings));
				}
				if (!includeIntoPage || entity == null) {
					int status = hcResponse.getStatusLine().getStatusCode();
					response.setStatus(status);
					if (status == HttpServletResponse.SC_PARTIAL_CONTENT || status == HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE) {
						Header range = hcResponse.getFirstHeader("Content-Range");
						if (range != null) response.setHeader("Content-Range", range.getValue());
					} else if (status == HttpServletResponse.SC_CREATED) {
						Header[] locations = hcResponse.getHeaders("Location");
						if (locations.length == 1 && Tools.isNotEmpty(locations[0].getValue())) {
							URI current = URI.create(context.getRequest().getRequestLine().getUri());
							URI created = target.resolveRedirect(current, locations[0].getValue());
							String local = created == null ? null : target.localRedirect(created, req.getContextPath());
							if (local != null) response.setHeader("Location", local);
						}
					}
				}
				if (entity == null) return;

				if (includeIntoPage)
				{
					//vkladam vystup do WebJETu

					StringBuilder sb = new StringBuilder();
					BufferedInputStream is = new BufferedInputStream(entity.getContent());
					InputStreamReader in = new InputStreamReader(is, proxy.getEncoding());
					char[] buffer = new char[8000];
					int n = 0;
					while (true)
					{
						n = in.read(buffer);
						if (n < 1) break;
						sb.append(buffer, 0, n);
					}
					in.close();
					data = sb.toString();

					req.setAttribute("proxyOutputDataNoCrop", data);

					//Logger.debug(ProxyByHttpClient4.class, "Proxy response:\n"+data);

					if (Tools.isNotEmpty(proxy.getCropStart()) && Tools.isNotEmpty(proxy.getCropEnd()))
					{
						try
						{
							if (proxy.isKeepCropEnd()==false) data = ProxyDB.getCleanBodyIncludeStartNoEnd(data, proxy.getCropStart(), proxy.getCropEnd());
							else data = ProxyDB.getCleanBodyIncludeStartEnd(data, proxy.getCropStart(), proxy.getCropEnd());

							if (proxy.isKeepCropStart()==false) data = data.substring(proxy.getCropStart().length());
						}
						catch (Exception ex)
						{
							sk.iway.iwcm.Logger.error(ex);
						}
					}

					req.setAttribute("proxyOutputData", data);

					//ziskaj docid
					//stranka ma nastavenu takuto virtualnu cestu
					DocDB docDB = DocDB.getInstance();

					//kvoli sharepointu kde mapujeme priecinky podla roznych parametrov #16338
					String testURL = originalURI+"?"+req.getQueryString();
					int docId = docDB.getVirtualPathDocId(testURL, DocDB.getDomain(req));
					//musime spravit toto inak sa nam vrati * URL a nikdy sa nevojde do bloku docId < 1
					DocDetails testDoc = docDB.getBasicDocDetails(docId, false);
					if (testDoc != null && testDoc.getVirtualPath().indexOf("*")!=-1) docId = -1;

					Logger.debug(ProxyByHttpClient4.class, "Tested URL "+testURL+" returned docId="+docId);

					if (docId < 1)
					{
						testURL = originalURI+"?RootFolder="+Tools.replace(Tools.URLEncode(req.getParameter("RootFolder")), "_", "%5F");
						docId = docDB.getVirtualPathDocId(testURL, DocDB.getDomain(req));

						testDoc = docDB.getBasicDocDetails(docId, false);
						if (testDoc != null && testDoc.getVirtualPath().indexOf("*")!=-1) docId = -1;

						Logger.debug(ProxyByHttpClient4.class, "Tested URL "+testURL+" returned docId="+docId);
					}
					if (docId < 1)
					{
						testURL = originalURI;
						docId = docDB.getVirtualPathDocId(testURL, DocDB.getDomain(req));
						Logger.debug(ProxyByHttpClient4.class, "Tested URL "+testURL+" returned docId="+docId);
					}

					String wjforward = req.getParameter("wjforward");
					String customForward = isAllowedWjForwardPath(wjforward) ? WriteTag.getCustomPage(wjforward, req) : null;
					if (isComponentJsp(customForward))
					{
						Logger.debug(ProxyByHttpClient4.class, "Forwarding to: " + customForward);
						req.getRequestDispatcher(customForward).forward(req, response);
					}
					else
					{
						Logger.debug(ProxyByHttpClient4.class, "Forwarding to: " + testURL + " (" + docId + ")");
						req.getRequestDispatcher("/showdoc.do?docid="+docId).forward(req, response);
					}
				}
				else
				{
					if (entity.getContentType() != null) {
						response.setContentType(entity.getContentType().getValue());
					}

					copyStream(entity.getContent(), response.getOutputStream());
				}

			} catch (IOException ioe) {
				Logger.error(ProxyByHttpClient4.class, "Unable to proxy request", ioe);
				if (!response.isCommitted()) {
					response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
				}
				return;
			} finally {
				method.releaseConnection();
			}

			req.setAttribute("proxyOutputData", data);
		}
		catch (Exception e)
		{
			sk.iway.iwcm.Logger.error(e);
			response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Socket opening: " + proxy.getRemoteServer() + ":" + proxy.getRemotePort()+path);
		}
	}

	private static boolean acceptsEncoding(HttpServletRequest request, String encoding) {
		Enumeration<String> headers = request.getHeaders("Accept-Encoding");
		if (!headers.hasMoreElements()) return true;

		boolean wildcard = false;
		while (headers.hasMoreElements()) {
			for (HeaderElement element : BasicHeaderValueParser.parseElements(headers.nextElement(), null)) {
				NameValuePair quality = element.getParameterByName("q");
				boolean accepted = quality == null || Tools.getDoubleValue(quality.getValue(), 0) > 0;
				if (encoding.equalsIgnoreCase(element.getName())) return accepted;
				if ("*".equals(element.getName())) wildcard = accepted;
			}
		}
		return wildcard;
	}

	private static boolean isMethodAllowed(ProxyBean proxy, String method) {
		return Tools.isEmpty(proxy.getAllowedMethods()) || proxy.getAllowedMethods().toLowerCase(Locale.ROOT).contains(method.toLowerCase(Locale.ROOT));
	}

	/** Keeps upstream cookies within this request while following redirects on the configured host. */
	private static CloseableHttpResponse executeRequest(CloseableHttpClient client, HttpClientContext context, ProxyTarget target,
			HttpRequestBase method, ProxyBean proxy, String contextPath, HttpServletResponse response) throws IOException {
		for (int redirects = 0; ; redirects++) {
			CloseableHttpResponse upstream = client.execute(target.host(), method, context);
			int status = upstream.getStatusLine().getStatusCode();
			if (status != 301 && status != 302 && status != 303 && status != 307 && status != 308) {
				return upstream;
			}
			try (upstream) {
				Header[] locations = upstream.getHeaders("Location");
				URI next = null;
				if (locations.length == 1 && Tools.isNotEmpty(locations[0].getValue())) {
					next = target.resolveRedirect(method.getURI(), locations[0].getValue());
				}
				if (next == null || redirects == MAX_COOKIE_REDIRECTS) {
					response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
					return null;
				}
				if (redirects == 0 && context.getCookieStore().getCookies().isEmpty()) {
					String local = target.localRedirect(next, contextPath);
					if (local == null) {
						response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
						return null;
					}
					response.setStatus(status);
					response.setHeader("Location", local);
					return null;
				}
				if (method instanceof HttpPost && status != 307 && status != 308) {
					if (!isMethodAllowed(proxy, "GET")) {
						response.sendError(HttpServletResponse.SC_FORBIDDEN);
						return null;
					}
					HttpGet get = new HttpGet();
					get.setHeaders(method.getAllHeaders());
					get.removeHeaders("Content-Type");
					method = get;
				}
				// Pass only the path and query to the fixed HttpHost, including on subsequent hops.
				String path = next.getRawPath();
				if (next.getRawQuery() != null) {
					path += "?" + next.getRawQuery();
				}
				method.setURI(URI.create(path));
			}
		}
	}

	static boolean isAllowedWjForwardPath(String path)
	{
		return isComponentJsp(path) && Tools.containsOneItem(Constants.getArray("proxyAllowedForwardPaths"), path);
	}

	private static boolean isComponentJsp(String path)
	{
		if (path == null || !path.startsWith("/components/") || !path.endsWith(".jsp")
				|| path.contains("..") || path.contains("//") || path.contains("/./")) return false;

		return path.chars().allMatch(c -> Character.isLetterOrDigit(c)
				|| c == '/' || c == '.' || c == '-' || c == '_');
	}

	private static void copyStream(InputStream in, OutputStream out) throws IOException
	{
		BufferedInputStream bin = new BufferedInputStream(in);
		Logger.debug(ProxyByHttpClient4.class, "REQUEST: ------------------------------");
		StringBuilder sb = new StringBuilder();
		byte[] buff = new byte[8000];
		int len;
		while ((len = bin.read(buff)) != -1)
		{
			Logger.debug(ProxyByHttpClient4.class, "Writing "+len+" bytes");
			out.write(buff, 0, len);
			sb.append(new String(buff, 0, len));
		}
		Logger.debug(ProxyByHttpClient4.class, sb.toString());
		Logger.debug(ProxyByHttpClient4.class, "REQUEST KONIEC-------------------------");
	}
}
