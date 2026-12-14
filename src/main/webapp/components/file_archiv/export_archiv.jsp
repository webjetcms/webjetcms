<%@page import="java.util.List"%>
<%@ page import="sk.iway.iwcm.sync.export.FileArchiveExport" %>
<%@ page import="sk.iway.iwcm.system.stripes.CSRF" %>
<%@ page import="sk.iway.iwcm.users.UsersDB" %>
<%@ page import="java.util.Calendar" %>
<% sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html"); %>
<%@ page pageEncoding="utf-8" import="sk.iway.iwcm.*, java.io.*, sk.iway.iwcm.components.file_archiv.*"%>
<%@ page import="java.util.ArrayList" %>
<%@ page import="java.util.Date" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%@ taglib uri="/WEB-INF/displaytag.tld" prefix="display" %>
<%@ taglib prefix="stripes" uri="http://stripes.sourceforge.net/stripes.tld"%>
<iwcm:checkLogon admin="true" perms="menuFileArchivExportFiles"/>
<%
    request.setAttribute("cmpName", "components.file_archiv.name");
    request.setAttribute("dialogTitleKey", "components.file_archiv.export_main_files");
    request.setAttribute("dialogDescKey", "components.file_archiv.export_main_files_desc");
%>
<%@ include file="/admin/layout_top_dialog.jsp" %>
<div class="padding10">
<%!
    public static String getTodayDateString()
    {
        Calendar cal = Calendar.getInstance();
        return cal.get(Calendar.YEAR)+"."+cal.get(Calendar.MONTH)+"."+cal.get(Calendar.DAY_OF_MONTH)+"_"+cal.get(Calendar.HOUR_OF_DAY)+"."+(cal.get(Calendar.MINUTE) < 10?"0"+cal.get(Calendar.MINUTE):cal.get(Calendar.MINUTE));
    }
%>
<script>
    function Ok()
    {
        let fileForm = $( "#exportArchiveFileForm" );

        if(fileForm != undefined && fileForm != null && fileForm.length > 0)
            fileForm.submit();
        else
            window.close();
    }
    function Delete()
    {
        $( "#deleteZipArchive" ).submit();
    }
</script>
<%
    if(request.getParameter("deleteExportId") != null)
    {
        String deletedName = null;
        if ("POST".equals(request.getMethod()) && CSRF.verifyTokenAndDeleteIt(request)) {
            deletedName = FileArchiveExport.delete(UsersDB.getCurrentUser(request), request.getParameter("deleteExportId"));
        }
        if(deletedName != null)
            out.print("<p><span style=\"color: green;\"><strong>"+prop2.getText("components.file_archiv.export_main_files_delete_ok", deletedName)+"</strong></span></p>");
        else
            out.print("<p><span style=\"color: red;\"><strong>"+prop2.getText("components.file_archiv.export_main_files_delete_fail", "")+"</strong></span></p>");
    }
    else if(request.getParameter("exportBtn") != null)
    {
        out.print("<p style=\"color: green;\"><b>" + prop2.getText("components.file_archiv.export_in_progress") + "</b></p>");

        boolean includeHistoryFiles = Tools.getBooleanValue(request.getParameter("includeHistoryFiles"), false);
        boolean includeAwaitingFiles = Tools.getBooleanValue(request.getParameter("includeAwaitingFiles"), false);

        List<FileArchivatorBean> filesToExportList;
        if(includeHistoryFiles == false) {
            filesToExportList = new ArrayList<>(FileArchivatorDB.getMainFileList(true, includeAwaitingFiles));
        } else {
            filesToExportList = new ArrayList<>(FileArchivatorDB.getMainAndHistoryFiles(true, includeAwaitingFiles));
        }

        out.print("<h2>" + prop2.getText("components.file_archiv.files_to_export") + "</h2>");
        String mainStr = prop2.getText("components.file_archiv.main_file");
        String mainStrAwaiting = prop2.getText("components.file_archiv.main_file_awaiting_file");
        String waitingStr = prop2.getText("components.file_archiv.awaiting_file");
        String historyStr = prop2.getText("components.file_archiv.history_file");
        String patternStr = " (" + prop2.getText("components.file_archiv.pattern") + ")";
        boolean first = true;
        for (FileArchivatorBean fBean : filesToExportList)
        {

            if(fBean.getReferenceId() == -1) {
                if(fBean.getUploaded() == -1) {
                    //UPLOADED
                    if(Tools.isNotEmpty(fBean.getReferenceToMain())) out.print("<span> <b>" + mainStr + patternStr + "</b> : " + fBean.getVirtualPath() +"</span>");
                    else out.print("<span> <b>" + mainStr + "</b> : " + fBean.getVirtualPath() +"</span>");
                } else {
                    // AWAITING UPLOAD
                    if(Tools.isNotEmpty(fBean.getReferenceToMain())) out.print("<span style='color: #E00028 !important;'> <b>" + mainStrAwaiting + patternStr + "</b> : " + fBean.getVirtualPath() +"</span>");
                    else out.print("<span style='color: #E00028 !important;'> <b>" + mainStrAwaiting + "</b> : " + fBean.getVirtualPath() +"</span>");
                }
            } else {
                if(fBean.getDateUploadLater() != null && fBean.getDateUploadLater().after(new Date(Tools.getNow())))
                    out.print("<span style='color: #E00028 !important;'> - " + waitingStr + " : " + fBean.getVirtualPath() +"</span>");
                else
                    out.print("<span> - " + historyStr + " : " + fBean.getVirtualPath() +"</span>");
            }
            out.print("<br/>");

        }

        String zipName = "file_archiv_export_" + Constants.getInstallName().replaceAll("[^a-zA-Z0-9._-]", "_") + "_" + getTodayDateString() + ".zip";
        String exportId;
        try
        {
            exportId = FileArchiveExport.create(UsersDB.getCurrentUser(request), zipName, filesToExportList);
        } catch (Exception e)
        {
        	out.println("<span style='color: red;'>"+prop2.getText("components.file_archiv.add_file_to_zip_error")+"</span>");
            out.flush();
            sk.iway.iwcm.Logger.error(e);
        	return;
        }
        String downloadUrl = request.getContextPath() + "/export.sync?fileArchiveId=" + exportId;
        out.println("<p>&nbsp;</p><p style='margin-bottom: 100px;'><span style=\"color: green;\"><strong>"+prop2.getText("components.file_archiv.export_main_files_download")+
                    "</strong></span>&nbsp;<a class=\"download-archive-link\" href=\""+downloadUrl+"\">"+zipName+"</a>");
        out.println("<br/><br/><input class=\"button100\" type=\"button\" value=\""+prop2.getText("components.file_archiv.export_main_files_delete_btn")+"\" onclick=\"Delete();\" /> </p>");
        %>
        <form id="deleteZipArchive" action="<%=PathFilter.getOrigPath(request) %>" method="POST">
            <input type="hidden" name="deleteExportId" value="<%=exportId%>"/>
            <% CSRF.writeCsrfTokenInputFiled(session, out); %>
        </form>
        <%
    }
    else
    {
    	%>

        <form id="exportArchiveFileForm" action="<%=PathFilter.getOrigPath(request) %>" method="POST">
            <p><label><input type="checkbox" name="includeHistoryFiles" value="true" /> <iwcm:text key="components.file_archiv.export.add_historyFiles"/></label></p>
            <p><label><input type="checkbox" name="includeAwaitingFiles" value="true" /> <iwcm:text key="components.file_archiv.export.add_awaitingFiles"/></label></p>
            <input type="hidden" name="exportBtn" value="true"/>
        </form>

        <%
    }
%>
</div>
<%@ include file="/admin/layout_bottom_dialog.jsp" %>
<%
if(request.getParameter("deleteExportId") != null)
{
%>
<script>
    $("#btnCancel").hide();
</script>
<%
}
%>