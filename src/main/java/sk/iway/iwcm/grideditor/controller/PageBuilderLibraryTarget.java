package sk.iway.iwcm.grideditor.controller;

import java.util.Map;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesGroupBean;
import sk.iway.iwcm.doc.TemplatesGroupDB;
import sk.iway.iwcm.doc.ninja.Ninja;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.users.UsersDB;

/** Resolves the template in the destination's editor context, including a pending template selection. */
record PageBuilderLibraryTarget(int templateGroupId, HttpServletRequest request) {

    static PageBuilderLibraryTarget resolve(Integer groupId, Integer docId, Integer tempId, HttpServletRequest request) {
        Identity user = UsersDB.getCurrentUser(request);
        if (user == null || !user.isAdmin()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        GroupDetails folder;
        int defaultTemplateId;
        if (docId != null && docId > 0) {
            DocDetails page = DocDB.getInstance().getBasicDocDetails(docId, false);
            if (page == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            folder = GroupsDB.getInstance().getGroup(page.getGroupId());
            if (!WebpagesService.isInCurrentDomain(folder)
                    || !EditorService.hasPagePermission(user, page)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            defaultTemplateId = page.getTempId();
            if (groupId != null && groupId != page.getGroupId()) {
                folder = WebpagesService.requireEditableFolder(user, groupId);
                defaultTemplateId = folder.getTempId();
            }
        } else {
            if ((docId != null && docId != -1) || groupId == null || groupId < 1)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supply the destination groupId or the existing docId.");
            folder = WebpagesService.requireCreateFolder(user, groupId);
            defaultTemplateId = folder.getTempId();
        }

        TemplateDetails template = WebpagesService.requirePageTemplate(folder, defaultTemplateId, tempId);

        long templateGroupId = Objects.requireNonNullElse(template.getTemplatesGroupId(), 0L);
        TemplatesGroupBean templateGroup = templateGroupId <= 0 ? new TemplatesGroupBean()
                : TemplatesGroupDB.getInstance().getByIdCached(templateGroupId);
        if (templateGroup == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Template group unavailable.");

        // Ninja and custom file resolution normally read these attributes from the rendered page.
        DocDetails contextPage = new DocDetails();
        contextPage.setDocId(docId == null ? -1 : docId);
        contextPage.setGroupId(folder.getGroupId());
        contextPage.setTempId(template.getTempId());
        HttpServletRequest target = new HttpServletRequestWrapper(request) {
            @Override
            public Object getAttribute(String name) {
                return switch (name) {
                    case "docDetails" -> contextPage;
                    case "templateDetails" -> template;
                    case "templatesGroupDetails" -> templateGroup;
                    default -> super.getAttribute(name);
                };
            }

            @Override
            public String getParameter(String name) {
                // Asset locations come from the selected template's Ninja configuration.
                return switch (name) {
                    case "installName", "templateFolderName", "basePathSuffix" -> null;
                    default -> super.getParameter(name);
                };
            }
        };
        return new PageBuilderLibraryTarget((int) templateGroupId, target);
    }

    Map<String, String> templatePaths() {
        var temp = new Ninja(request).getTemp();
        return Map.of("basePath", temp.getBasePath(), "basePathAssets", temp.getBasePathAssets(),
                "basePathCss", temp.getBasePathCss(), "basePathJs", temp.getBasePathJs(),
                "basePathPlugins", temp.getBasePathPlugins(), "basePathImg", temp.getBasePathImg());
    }
}
