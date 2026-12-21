package sk.iway.iwcm.editor.rest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.PlannedAccess;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

/**
 * Nastavi objekty potrebne pre nahlad stranky, DocDetails objekt pre nahlad ocakava v
 * session.getAttribute("ShowdocAction.showDocData");
 */
@Controller
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
public class PreviewController {

    @GetMapping("/admin/webpages/preview/")
    public String preview(HttpServletRequest request, HttpServletResponse response) {

        DocDetails doc = (DocDetails)request.getSession().getAttribute("ShowdocAction.showDocData");
        if (doc == null) {
            return "forward:/404.jsp";
        }

        // The last editor opened in this session may belong to a different domain.
        RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
        if (rb != null) {
            String domain = GroupsDB.getInstance().getDomain(doc.getGroupId());
            if (Tools.isNotEmpty(domain)) rb.setDomain(domain);
            rb.setDocId(doc.getDocId());
            rb.setUrl(doc.getVirtualPath());
        }

        // Session serialization omits the transient editor fields, in redis it's null
        if (doc.getEditorFields() == null) {
            DocEditorFields editorFields = new DocEditorFields();
            editorFields.fromDocDetails(doc, false, false);
            if (PlannedAccess.enabled()) {
                editorFields.setPlannedMedia(doc.isPublicable());
            }
            doc.setEditorFields(editorFields);
        }

        PathFilter.setNoCacheHeaders(response);
        if (doc.getDocId() > 0 && (doc.isPublishAfterStart() || doc.getEditorFields().isPlannedMedia())) {
            if (EditorDB.isPageEditable(UsersDB.getCurrentUser(request), doc.getDocId())==false) {
                response.setStatus(404);
                return null;
            }
            request.setAttribute(PlannedAccess.PREVIEW_DOC, PlannedAccess.masterId(doc.getDocId()));
        }
        //set DocDetails @transient columns
        doc.setPublishStart(doc.getPublishStart());
        doc.setPublishEnd(doc.getPublishEnd());
        doc.setEventDate(doc.getEventDate());

        TemplateDetails temp = TemplatesDB.getInstance().getTemplate(doc.getTempId());
        if (temp != null) {
            doc.setTempName(temp.getTempName());
        }

        UserDetails user = UsersDB.getUser(doc.getAuthorId());
        if (user != null) {
            doc.setAuthorName(user.getFullName());
            doc.setAuthorEmail(user.getEmail());
            doc.setAuthorPhoto(user.getPhoto());
        }

        request.setAttribute("isPreview", Boolean.TRUE);
        request.setAttribute("xssTestDisabled", "true");
        request.setAttribute("ShowdocAction.showDocData", doc);
        request.setAttribute("path_filter_orig_path", doc.getVirtualPath());

        return "forward:/showdoc.do";
    }

}
