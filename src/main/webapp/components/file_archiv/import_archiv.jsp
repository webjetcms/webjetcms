<%@page import="java.util.Map"%><%@page import="java.util.List"%><% sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html"); %>
<%@ page pageEncoding="utf-8" import="sk.iway.iwcm.components.file_archiv.FileArchivatorBean"%>
<%@ page import="sk.iway.iwcm.components.file_archiv.FileArchivatorDB" %>
<%@ page import="sk.iway.iwcm.components.file_archiv.FileArchivatorKit" %>
<%@ page import="sk.iway.iwcm.io.IwcmFile" %>
<%@ page import="sk.iway.iwcm.sync.ExportXmlReader" %>
<%@ page import="sk.iway.iwcm.system.ConfDB" %>
<%@ page import="sk.iway.iwcm.sync.export.SyncImportStorage" %>
<%@ page import="java.nio.file.Files,java.nio.file.Path" %>
<%@ page import="org.springframework.util.FileSystemUtils" %>
<%@ page import="sk.iway.iwcm.tags.support.ResponseUtils" %>
<%@ page import="sk.iway.iwcm.users.UsersDB" %>
<%@ page import="java.util.*" %>
<%@ page import="sk.iway.iwcm.i18n.Prop" %>
<%@ page import="sk.iway.iwcm.*" %>
<%@ page import="sk.iway.iwcm.common.CloudToolsForCore" %>
<%@ page import="sk.iway.iwcm.utils.Pair" %>

<%@ page import="sk.iway.iwcm.components.file_archiv.FileArchiveService"%>
<%@ page import="sk.iway.iwcm.components.file_archiv.FileArchiveRepository"%>
<%@ page import="sk.iway.iwcm.Tools"%>

<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%@ taglib uri="/WEB-INF/displaytag.tld" prefix="display" %>
<%@ taglib prefix="stripes" uri="http://stripes.sourceforge.net/stripes.tld"%>
<iwcm:checkLogon admin="true" perms="menuFileArchivImportFiles"/>
<%
    request.setAttribute("cmpName", "components.file_archiv.name");
    request.setAttribute("dialogTitleKey", "components.file_archiv.import_main_files");
    request.setAttribute("dialogDescKey", "components.file_archiv.import_main_files_desc");
%>
<%!
    public static class SortByName implements Comparator<FileArchivatorBean> {
        public int compare(FileArchivatorBean fab1, FileArchivatorBean fab2) {
            return (fab1.getFilePath()+fab1.getFileName()).compareTo(fab2.getFilePath()+fab2.getFileName());
        }
    }
    private static void writeXmlReadError(JspWriter out, Prop prop, String xmlFilename, IOException error) throws IOException {
        Logger.error(error);
        if (error instanceof ExportXmlReader.SizeLimitExceededException) {
            ExportXmlReader.SizeLimitExceededException limitError = (ExportXmlReader.SizeLimitExceededException) error;
            out.print(prop.getText("components.sync.xmlImportSizeLimitExceeded", ResponseUtils.filter(xmlFilename),
                    Integer.toString(limitError.getLimitMiB())));
            return;
        }
        out.print(prop.getText("components.sync.errorReadingZipFile", ""));
    }

    public static Long prepareAndSaveBean(FileArchivatorBean farchBean, Path workspace, String fileArchivAllowExt, StringBuilder suffixes, List<String> writtenFiles, List<String> overwrittenFiles, Identity user, HttpServletRequest request, FileArchiveRepository far, JspWriter out, Pair<Long, Integer> mainFile) throws IOException {
        farchBean.setUserId((int) user.getUserId());
        //nastvime univerzalne aby bolo mozne editovat z lubovolnej domeny

        farchBean.setDomainId(CloudToolsForCore.getDomainId());
        farchBean.setDateInsert(new Date());
        farchBean.setGlobalId(FileArchivatorKit.generateNextGlobalId());

        //ak sa nejaka pripona zo zipu nenachadza v archive, pridame ju
        if(Tools.isNotEmpty(fileArchivAllowExt) &&
                !fileArchivAllowExt.contains(FileArchivatorKit.getFileExtension(farchBean.getFileName())))
        {
            if(Constants.getString("fileArchivAllowExt").endsWith(","))
            {
                ConfDB.setName("fileArchivAllowExt", Constants.getString("fileArchivAllowExt") + FileArchivatorKit.getFileExtension(farchBean.getFileName()));
                suffixes.append(FileArchivatorKit.getFileExtension(farchBean.getFileName()));
            }
            else if(Tools.isNotEmpty(Constants.getString("fileArchivAllowExt")))
            {
                ConfDB.setName("fileArchivAllowExt", Constants.getString("fileArchivAllowExt") +","+ FileArchivatorKit.getFileExtension(farchBean.getFileName()));
                suffixes.append(FileArchivatorKit.getFileExtension(farchBean.getFileName()));
            }
            else if(Tools.isEmpty(Constants.getString("fileArchivAllowExt")))
            {
                ConfDB.setName("fileArchivAllowExt", FileArchivatorKit.getFileExtension(farchBean.getFileName()));
                suffixes.append(FileArchivatorKit.getFileExtension(farchBean.getFileName()));
            }
        }

        String fabParameter = "fab_"+farchBean.getFileArchiveId();
        //az tu musime nastavit id, pretoze v predoslom forme sa pouziva ID na odoslanie
        farchBean.setFileArchiveId(-1);
        String entry = farchBean.getVirtualPath();
        Path src = workspace.resolve(entry);
        //pri vytvarani archivu sme satry prefix archivu odstranili, teraz musime pridat novy prefix
        String archiveRoot = FileArchivatorKit.getArchivPath();
        farchBean.setFilePath(archiveRoot + farchBean.getFilePath());
        IwcmFile dest = new IwcmFile(Path.of(Tools.getRealPath(archiveRoot)).resolve(entry));

        //Get id of same file from DB, if exist, use this id
        Long toId = (long)-1;
        if(far != null) {
            try {
                toId = FileArchiveService.getId(farchBean.getFilePath(), farchBean.getFileName(), far);
            } catch (org.springframework.dao.IncorrectResultSizeDataAccessException e) {
                Logger.error(null, "Duplicate file in DB: "+farchBean.getFilePath()+farchBean.getFileName());
                out.println("<br/>Duplicate file in DB: "+farchBean.getFilePath()+farchBean.getFileName()+", skipping<br/>");
                return null;
            }

            if(toId.longValue() > 0) {
                farchBean.setId(toId);
            }
        }
        boolean exists = dest.isFile();
        if (exists && Tools.isEmpty(Tools.getRequestParameter(request, fabParameter))) {
            return -1L;
        }
        if (!Files.isRegularFile(src) || !FileTools.copyFile(Files.newInputStream(src), dest)) {
            throw new IOException("Could not copy archive file: " + entry);
        }
        if (mainFile != null) {
            farchBean.setReferenceId(mainFile.getFirst());
            farchBean.setGlobalId(mainFile.getSecond());
        }
        if (!farchBean.save()) {
            throw new IOException("Could not save archive record: " + entry);
        }
        if (exists) {
            overwrittenFiles.add(dest.getVirtualPath());
        } else {
            writtenFiles.add(dest.getVirtualPath());
        }
        return farchBean.getId();
    }
%>
<%@ include file="/admin/layout_top_dialog.jsp" %>
    <div class="padding10">
    <%

    Prop prop = Prop.getInstance(request);
    Identity user = UsersDB.getCurrentUser(request);
    boolean confirmImport = Tools.getRequestParameter(request, "send") != null;
    boolean upload = Tools.getRequestParameter(request, "saveFile") != null;
    if (upload && !confirmImport) {
        request.setAttribute("fileArchiveImport", Boolean.TRUE);
        pageContext.include("/sk/iway/iwcm/system/ConfImport.action");
    }

    String importId = confirmImport ? Tools.getRequestParameter(request, "importId") : (String) request.getAttribute("file_name");
    Path workspace = null;
    List<FileArchivatorBean> fileArchivBeans = null;
    if (upload || confirmImport) {
        try {
            workspace = SyncImportStorage.findFileArchive(user, importId);
            if (workspace == null) {
                out.print(prop.getText("components.sync.errorReadingZipFile", ""));
                return;
            }
            fileArchivBeans = SyncImportStorage.readFileArchive(workspace);
        } catch (IOException ex) {
            writeXmlReadError(out, prop, SyncImportStorage.FILE_ARCHIVE_XML, ex);
            return;
        }
    }

    if (confirmImport)
    {
        String fileArchivAllowExt = Constants.getString("fileArchivAllowExt");
        StringBuilder suffixes = new StringBuilder();
        Logger.debug(null,"import_archiv.jsp Začínam import");
        List<String> writtenFiles = new ArrayList<>();
        List<String> overwrittenFiles = new ArrayList<>();

        Map<Long, Pair<Long, Integer>> replacedIds = new Hashtable<>();

        FileArchiveRepository far = Tools.getSpringBean("fileArchiveRepository", FileArchiveRepository.class);

        String currentFile = null;
        boolean importCompleted = false;
        try {
            //First only main files
            for(FileArchivatorBean farchBean : fileArchivBeans) {
                if(farchBean.getReferenceId() < 1) {
                    currentFile = farchBean.getVirtualPath();
                    Long oldId = farchBean.getId();
                    Long newId = prepareAndSaveBean(farchBean, workspace, fileArchivAllowExt, suffixes, writtenFiles, overwrittenFiles, user, request, far, out, null);
                    if(newId != null && newId > 0) {
                        replacedIds.put(oldId, new Pair<Long, Integer>(newId, farchBean.getGlobalId()));
                    }
                }
            }

            //Now only history files
            for(FileArchivatorBean farchBean : fileArchivBeans) {
                if(farchBean.getReferenceId() > 0) {
                    currentFile = farchBean.getVirtualPath();
                    Pair<Long, Integer> mainFile = replacedIds.get(farchBean.getReferenceId());
                    prepareAndSaveBean(farchBean, workspace, fileArchivAllowExt, suffixes, writtenFiles, overwrittenFiles, user, request, far, out, mainFile);
                }
            }
            importCompleted = true;
        } catch (IOException | RuntimeException ex) {
            Logger.error(ex);
            out.println(prop.getText("components.file_archiv.import_archiv.failed_file", ResponseUtils.filter(currentFile)));
        }

        if(!Tools.isEmpty(writtenFiles))
        {
            out.println("<h2>Zapísné súbory:</h2>");
            for (String filenaName : writtenFiles)
            {
                out.println(filenaName+"<br>");
            }
        }

        if(!Tools.isEmpty(overwrittenFiles))
        {
            out.println("<h2>Prepísané súbory:</h2>");
            for (String filenaName : overwrittenFiles)
            {
                out.println(filenaName+"<br>");
            }
        }

        if (importCompleted) {
            %><br><iwcm:text key="components.file_archiv.import_archiv.import_ukonceny"/><%
            Logger.debug(null,"import_archiv.jsp ImportImpl ukončený zapísaných "+(overwrittenFiles.size()+writtenFiles.size())+" súborov.");
            FileSystemUtils.deleteRecursively(workspace);
        }

        if(Tools.isNotEmpty(suffixes.toString()))
            out.println(prop.getText("components.file_archiv.import_archiv.do_archivu_suborov_boli_pridane_nasledujuce_pripony") + suffixes);

        %>
        <script type="text/javascript">
            function Ok()
            {
                window.close();
            }
        </script>

        <%@ include file="/admin/layout_bottom_dialog.jsp" %><%
        return;
    }

    if (workspace == null)
    {
        %>
        <script type="text/javascript">
            function Ok() {
                $('#saveFileForm').click();
            }

            function showLoadingMsg() {
                $("#loadingMsg").show();
            }
        </script>
        <div class="padding10">
            <h2>
                <%-- 	<iwcm:text key="admin.conf_import.import_konfigurácie"/> --%>
                <iwcm:text key="components.file_archiv.import_archiv.vlozte_vyexportovany_zip_subor_z_exportu_archivu_suborov_"/>
            </h2>

            <h2 id="loadingMsg" style="color: green; display: none;"><iwcm:text key="components.file_archiv.import_in_progress"/></h2>

            <iwcm:stripForm name="saveFileForm" id="saveFileForm_ID" action="<%=PathFilter.getOrigPathUpload(request)%>" method="post" beanclass="sk.iway.iwcm.system.ConfImportAction">
                <div style="width: 400px; height: 400px;">

                    <input type="submit" style="float: right;" class="button" id="saveFileForm" name="saveFile" value="<iwcm:text key='groupslist.load_tree'/>" onclick="showLoadingMsg()">
                    <div style="overflow: hidden; padding-right: .5em;">
                        <stripes:file name="xmlFile"  id="xmlFile"  />
                    </div>
                </div>
            </iwcm:stripForm>

        </div>
        <%
    }
    else
    {
        Map<Long, FileArchivatorBean> destinationDuplicates = new Hashtable<>();//duplikaty na novom prostredi

        fileArchivBeans.sort(new SortByName());
        for(FileArchivatorBean fab:fileArchivBeans)
        {
            FileArchivatorBean fabDuplicate =  FileArchivatorDB.getByPath(FileArchivatorKit.getArchivPath() + fab.getFilePath(),fab.getFileName());
            if(fabDuplicate != null)
            {
                destinationDuplicates.put(fab.getId(),fab);
            }
        }
        Map<Long, FileArchivatorBean> uploadDuplicates = new Hashtable<>(destinationDuplicates);//duplikaty na novom prostredi
        Logger.debug(null,"import_archiv.jsp Nasli sme "+uploadDuplicates.size()+" duplikátov z "+fileArchivBeans.size()+" súborov");
        request.setAttribute("uploadDuplicates",uploadDuplicates);
        %>
        <iwcm:empty name="uploadDuplicates">
            <script type="text/javascript">
                $(document).ready(function(){
                    $('#btnPokracovatImport').click();
                });

            </script>
        </iwcm:empty>
        <form name="archiv_import" method="post">
            <input type="hidden" name="importId" value="<%=ResponseUtils.filter(importId)%>">
            <h2><iwcm:text key="components.file_archiv.import_archiv.niektore_z_importovanych_suborov_sa_uz_v_archive_nachadzaju_vyberte_ci_sa_maju_nahradit_"/></h2>
            <display:table name="uploadDuplicates" id="fab" class="sort_table table table-hover table-wj dataTable no-footer">
                <%FileArchivatorBean faBean = (FileArchivatorBean)pageContext.getAttribute("fab");%>
                <display:column titleKey="components.file_archiv.import_archiv.cesta_a_nazov_suboru">
                <%
                out.print(faBean.getFilePath()+faBean.getFileName());
                %>
                </display:column>
                <%pageContext.setAttribute("recordDate1",prop.getText("components.file_archiv.import_archiv.datum_nahratia_zip_upload__domain1"));
                    pageContext.setAttribute("recordDate2",prop.getText("components.file_archiv.import_archiv.datum_nahratia_zip_upload__domain2",Tools.getServerName(request)));
                    pageContext.setAttribute("fileSize1",prop.getText("components.file_archiv.import_archiv.velkost_suboru_kb_zip_upload__domain1"));
                    pageContext.setAttribute("fileSize2",prop.getText("components.file_archiv.import_archiv.velkost_suboru_kb_zip_upload__domain2",Tools.getServerName(request)));
                %>
                <display:column title="${recordDate1}<br>${recordDate2}">
                    <%=Tools.formatDate(faBean.getDateInsert())%> / <%=Tools.formatDate(destinationDuplicates.get(faBean.getId()).getDateInsert())%>
                </display:column>

                <display:column title="${fileSize1}<br>${fileSize2}">
                    <%=faBean.getFileSize()/1024%> / <%=destinationDuplicates.get(faBean.getId()).getFileSize()/1024%>
                </display:column>

                <display:column titleKey="components.file_archiv.import_archiv.nahradit_aktualny_subor_suborom_zo_zip_archivu">
                    <input type="checkbox" checked="checked" name="fab_<%=faBean.getFileArchiveId()%>"/> <iwcm:text key="editor.search.replace_with"/>
                </display:column>
            </display:table>
            <input type="submit" style="display: none" id="btnPokracovatImport" name="send" value="<%=prop.getText("button.continue")%>">
            <script type="text/javascript">
                function Ok()
                {
                    $('#btnPokracovatImport').click();
                }
            </script>
        </form>
        <%
    }
%>
    </div>
    <%@ include file="/admin/layout_bottom_dialog.jsp" %>
