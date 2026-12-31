<%@page import="java.util.List"%>
<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8"
import="sk.iway.iwcm.*,
sk.iway.iwcm.system.*,
sk.iway.iwcm.system.stripes.CSRF,
sk.iway.iwcm.database.SimpleQuery,
sk.iway.iwcm.update.ApplicationFileCleanup,
java.io.*,
java.nio.file.*,
java.util.*" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<iwcm:checkLogon admin="true" perms="modUpdate"/>
<%
	response.setHeader("Pragma","No-Cache");
	response.setDateHeader("Expires",0);
	response.setHeader("Cache-Control","no-Cache");
%>
<%!
private boolean beforeFileDelete(Path entry, JspWriter out, HttpServletRequest request) throws IOException
{
	String path = entry.toString();
	out.println("&nbsp;&nbsp;&nbsp;Deleting: " + Tools.escapeHtml(path) + "<br>");
	if ("iwcm.interway.sk".equals(request.getServerName()) && !path.contains("stary_pocitac") && !path.contains("c:\\temp\\"))
	{
		System.out.println("IWCM DELETE: " + path);
		return false;
	}
	return true;
}
%>
<%
boolean cleanup = "cleanup".equals(Tools.getRequestParameter(request, "doAction"));
ApplicationFileCleanup fileCleanup = null;
Path cvsDirectory = null;
if (cleanup)
{
	if (!"POST".equals(request.getMethod()))
	{
		response.setHeader("Allow", "POST");
		response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
		return;
	}
	if (!CSRF.verifyTokenAndDeleteIt(request))
	{
		response.sendError(HttpServletResponse.SC_FORBIDDEN);
		return;
	}
	String realPath = application.getRealPath("/");
	if (realPath != null)
	{
		JspWriter cleanupOutput = out;
		fileCleanup = new ApplicationFileCleanup(Paths.get(realPath), entry -> beforeFileDelete(entry, cleanupOutput, request));
	}
	if ("true".equalsIgnoreCase(Tools.getRequestParameter(request, "cvs")))
	{
		if (fileCleanup == null)
		{
			response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Application directory unavailable");
			return;
		}
		try
		{
			cvsDirectory = fileCleanup.resolveVersionDirectory(request.getParameter("cvsPath"));
		}
		catch (IllegalArgumentException | IOException ex)
		{
			response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid cleanup directory");
			return;
		}
	}
}
%>
<% System.out.println("-3"); %>
<%@ include file="/admin/layout_top.jsp" %>

<%
System.out.println("-2");

Modules modules = Modules.getInstance();
List allModules = modules.getAvailableModules();

System.out.println("-1");

if (cleanup)
{
	System.out.println("0");

	if (cvsDirectory != null)
	{
		out.println("<b>Cleaning CVS files:</b><br>");
		fileCleanup.cleanVersionFiles(cvsDirectory);
	}

	if ("true".equalsIgnoreCase(Tools.getRequestParameter(request, "cluster")))
	{
		String type = Constants.getString("clusterMyNodeType");
		out.println("<b>Cleaning cluster files "+type+":</b><br>");
		if (fileCleanup != null && "public".equals(type))
		{
			fileCleanup.cleanClusterAdmin();
		}
	}

	System.out.println("1");

	Iterator iter = allModules.iterator();
	ModuleInfo m;
	while (iter.hasNext())
	{
		m = (ModuleInfo)iter.next();
		if (m.isAvailable() && "delete".equals(Tools.getRequestParameter(request, "m_"+m.getItemKey())))
		{
			out.println("<b>Deleting module: " + m.getItemKey() + " path=" + m.getPath() + "</b><br>");

			if (fileCleanup != null)
				fileCleanup.deleteModule(Paths.get(Tools.getRealPath(m.getPath())), m.getPath().startsWith("/components/"));
		}
	}

	System.out.println("2");

	//komponenty
	String components[] = Tools.getRequestParameterValues(request, "componentsDelete");
	if (components != null && fileCleanup != null)
	{
		fileCleanup.deleteComponents(components);
	}

	System.out.println("3");

	//refreshni zoznam modulov
	modules = Modules.getInstance(null, true);
	allModules = modules.getAvailableModules();

	if ("true".equals(Tools.getRequestParameter(request, "statLog")))
	{
		List<String> commands = List.of(
			"DELETE FROM stat_browser",
			"DELETE FROM stat_country",
			"DELETE FROM stat_doc",
			"DELETE FROM stat_error",
			"DELETE FROM stat_from",
			"DELETE FROM stat_searchengine",
			"DELETE FROM stat_site_days",
			"DELETE FROM stat_site_hours",
			"DELETE FROM stat_userlogon",
			"DELETE FROM stat_views",
			"UPDATE documents SET views_total=0, views_month=0"
		);
		try
		{
			new SimpleQuery().executeInTransaction(commands, Collections.nCopies(commands.size(), null));
			out.println("Statistics data deleted<br><br>");
		}
		catch (IllegalStateException ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			out.println("Error deleting statistics data<br><br>");
		}
	}
}

request.setAttribute("modules", allModules);
%>

<h1>Vymazanie nepotrebných súborov a modulov</h1>

<form action="cleanup.jsp" method="post">
	<%=CSRF.getCsrfTokenInputFiled(session)%>

	<h2>Vymazanie súborov:</h2>
	<input type="checkbox" name="cvs" value="true"> CVS &amp; SVN &amp; .bak<br>
	<input type="checkbox" name="cluster" value="true"> Cluster node TYPE=<%=Constants.getString("clusterMyNodeType") %><br>

	<h2>Vymazanie modulov:</h2>
	<iwcm:iterate name="modules" id="m" type="sk.iway.iwcm.system.ModuleInfo">
		<input type="checkbox" name="m_<iwcm:beanWrite name="m" property="itemKey"/>" value="delete"<%=m.isAvailable() ? "" : " checked"%>> <iwcm:text key="<%=m.getNameKey()%>"/> [<iwcm:beanWrite name="m" property="itemKey"/>]<br>
	</iwcm:iterate>

	<h2>Vymazanie komponent:</h2>
<%
//prescanuj adresar /components na podadresare, ktory existuje vypis
String dirPath = sk.iway.iwcm.Tools.getRealPath("/components/");
if (dirPath!=null)
{
   String toolbarPath;
   File dir = new File(dirPath);
   File files[] = dir.listFiles();
   for (int i=0; files != null && i<files.length; i++)
   {
      dir = files[i];
      if (dir.isDirectory())
      {
         if ("CVS".equals(dir.getName()))
         {
            continue;
         }
         out.println("<input type='checkbox' name='componentsDelete' value='"+Tools.escapeHtml(dir.getName())+"'> "+Tools.escapeHtml(dir.getName())+"<br>");
      }//isDir
   }//for
}//dirPath!=null

%>

	<h2><iwcm:text key="components.data.deleting"/></h2>
	<label><input type="checkbox" name="statLog" value="true"> <iwcm:text key="components.data.deleting.stats"/></label><br>

	<input type="submit" name="bSubmit" value="Cleanup">
	<input type="hidden" name="doAction" value="cleanup">

</form>

<%@ include file="/admin/layout_bottom.jsp" %>
