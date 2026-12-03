<%@ page pageEncoding="utf-8" import="java.io.File,java.util.StringTokenizer" %><%@
page import="sk.iway.iwcm.Constants,sk.iway.iwcm.FileTools,sk.iway.iwcm.SetCharacterEncodingFilter,sk.iway.iwcm.Tools" %><%@
page import="sk.iway.iwcm.common.WriteTagToolsForCore,sk.iway.iwcm.filebrowser.BrowseAction,sk.iway.iwcm.i18n.Prop,sk.iway.iwcm.tags.CombineTag" %><%

String files = CombineTag.getNamedSetFiles(Tools.getRequestParameter(request, "set"));
if (Tools.isEmpty(files))
{
	response.setStatus(HttpServletResponse.SC_NOT_FOUND);
	return;
}

String type = "js";
if ("css".equals(Tools.getRequestParameter(request, "t"))) type = "css";

if ("css".equals(type)) sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/css");
else {type="js"; sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/javascript"); }

sk.iway.iwcm.PathFilter.setStaticContentHeaders("/cache/forceCache/admin-combine."+type, null, request, response);

String lng = Tools.getRequestParameter(request, "lng");
if (lng == null || lng.length() != 2) lng = CombineTag.getLng(pageContext, request);
if (!lng.matches("[a-zA-Z]{2,3}")) lng = Constants.getString("defaultLanguage");
files = Tools.replace(files, "USERLANG", Prop.getLngForJavascript(lng));

StringTokenizer st = new StringTokenizer(files, ",");

while (st.hasMoreTokens())
{
	String fileUrl = st.nextToken();

    if (fileUrl.indexOf("WEB-INF")!=-1 || fileUrl.indexOf("combine.jsp")!=-1) continue;
	if (BrowseAction.hasForbiddenSymbol(fileUrl)) continue;

	if (fileUrl.endsWith(".js") && (new File(sk.iway.iwcm.Tools.getRealPath(fileUrl+".jsp"))).exists())
	{
		pageContext.include(fileUrl+".jsp");
		out.println();
	}
	else
	{
		String noCustomFileUrl = fileUrl;
        fileUrl = WriteTagToolsForCore.getCustomPage(fileUrl, request);
		if (FileTools.isFile(fileUrl))
		{
			out.println("/* =========================================================================== */");
			out.println("/* "+noCustomFileUrl+" */");
			out.println("/* =========================================================================== */");

			if (fileUrl.toLowerCase().endsWith(".jsp"))
			{
				pageContext.include(fileUrl);
				out.println();
			}
			else if (fileUrl.toLowerCase().endsWith(".js") || fileUrl.toLowerCase().endsWith(".css"))
			{
				//Logger.println(this,"sending custom page:
				// "+f.getAbsolutePath());
				//je to nejaky obrazok, alebo subor, posli na vystup
				String fileContent = FileTools.readFileContent(fileUrl, SetCharacterEncodingFilter.getEncoding());
				fileContent = Tools.replace(fileContent, "url(../", "url(/");
				fileContent = Tools.replace(fileContent, "url('../", "url('/");
				fileContent = Tools.replace(fileContent, "url(\"../", "url(\"/");
				out.println(fileContent);
				out.println();
			}
		}
	}
}
%>
