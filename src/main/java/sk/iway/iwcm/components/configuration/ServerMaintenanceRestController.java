package sk.iway.iwcm.components.configuration;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.components.ai.tools.AiTool;
import sk.iway.iwcm.components.ai.tools.AiToolDescription;
import sk.iway.iwcm.users.UsersDB;

/** Handles administrative server maintenance independently of configuration access. */
@RestController
@PreAuthorize("@WebjetSecurityService.hasPermission('modRestart')")
@AiTool(description = "admin.conf_editor.restart", include = "restart")
public class ServerMaintenanceRestController {

    @PostMapping("/admin/rest/settings/configuration/restart")
    @AiToolDescription("admin.conf_editor.restart")
    public void restart(HttpServletRequest request) {
        if (UsersDB.getCurrentUser(request) != null) InitServlet.restart();
    }
}
