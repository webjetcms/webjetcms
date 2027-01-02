package sk.iway.iwcm.editor.rest;

import java.io.Serializable;
import java.util.UUID;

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
import sk.iway.iwcm.tags.WriteTag;
import sk.iway.iwcm.users.UsersDB;

/**
 * Renders the editor's regular page preview and its separate review snapshot.
 */
@Controller
@PreAuthorize(value = "@WebjetSecurityService.hasPermission('menuWebpages')")
public class PreviewController {

    private static final String REVIEW_ATTRIBUTE = PreviewController.class.getName() + ".review";

    private record Review(String id, DocDetails document) implements Serializable {}

    /**
     * Replaces the session's last review snapshot while keeping the regular preview reloadable.
     * A new ID prevents an older tab from rendering another tab's marked content.
     *
     * @param request request that owns the editor session
     * @param document unsaved page with review markers
     * @return ID for the preview URL's {@code review} parameter
     */
    static String storeReview(HttpServletRequest request, DocDetails document) {
        Review review = new Review(UUID.randomUUID().toString(), document);
        request.getSession().setAttribute(REVIEW_ATTRIBUTE, review);
        return review.id();
    }

    /**
     * Prepares the requested snapshot for rendering. The page's domain determines which
     * planned media settings apply when restoring editor fields after session deserialization.
     *
     * @param request preview request with an optional review ID
     * @param response receives cache and script restrictions or an error status
     * @return forward to the page renderer or missing-preview page, or {@code null} after a 404
     */
    @GetMapping("/admin/webpages/preview/")
    public String preview(HttpServletRequest request, HttpServletResponse response) {

        DocDetails doc;
        String reviewId = request.getParameter("review");
        if (reviewId != null) {
            if (!(request.getSession().getAttribute(REVIEW_ATTRIBUTE) instanceof Review review) || !review.id().equals(reviewId)) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return null;
            }
            response.addHeader("Content-Security-Policy", "script-src 'none'; object-src 'none'; form-action 'none'");
            doc = review.document();
        } else {
            doc = (DocDetails)request.getSession().getAttribute("ShowdocAction.showDocData");
        }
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

        request.setAttribute(WriteTag.REVIEW_ID, reviewId);
        request.setAttribute("isPreview", Boolean.TRUE);
        request.setAttribute("xssTestDisabled", "true");
        request.setAttribute("ShowdocAction.showDocData", doc);
        request.setAttribute("path_filter_orig_path", doc.getVirtualPath());

        return "forward:/showdoc.do";
    }

}
