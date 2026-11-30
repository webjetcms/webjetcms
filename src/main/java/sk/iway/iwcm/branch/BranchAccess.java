package sk.iway.iwcm.branch;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.users.UsersDB;

/** Server-side functional permission and domain checks for branch management. */
@Component
public class BranchAccess {
    public static final String PERMISSION = "menuBranches";

    /** Returns whether working versions are enabled with their required domain separation. */
    public static boolean isEnabled() {
        return Constants.getBoolean("branchesEnabled") && Constants.getBoolean("enableStaticFilesExternalDir");
    }

    static boolean hasPermission(Identity user) {
        return user != null && user.isAdmin() && user.isEnabledItem(PERMISSION);
    }

    public Identity requireUser(HttpServletRequest request) {
        if (!isEnabled())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Branches are disabled");
        Identity user = UsersDB.getCurrentUser(request);
        if (!hasPermission(user))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return user;
    }

    /** The domain menu and its POST use the same permissions, including folders and pages outside WORK. */
    public static List<String> permittedDomains(HttpServletRequest request, Identity user) {
        var context = BranchContexts.current(request);
        if (!context.isBranch()) return GroupsDB.getInstance().getUserRootDomainNames(user);
        try (var ignored = BranchContexts.live(request, context.domainName(), user.getUserId())) {
            return GroupsDB.getInstance().getUserRootDomainNames(user);
        }
    }

    /** Switches the administration session to LIVE in a domain available to this editor. */
    public void changeDomain(HttpServletRequest request, String target) {
        if (!"POST".equals(request.getMethod())) throw new ResponseStatusException(HttpStatus.METHOD_NOT_ALLOWED);
        Identity user = UsersDB.getCurrentUser(request);
        if (user == null || !user.isAdmin()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        requireCsrf(request);
        // The filter has verified both values, including the LIVE context of a confirmed production screen.
        String screenDomain = request.getHeader(BranchSelection.DOMAIN_HEADER);
        if (screenDomain == null || request.getHeader(BranchSelection.ID_HEADER) == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Missing screen branch context");
        if (target == null || !permittedDomains(request, user).contains(target))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No access to the target domain");
        BranchContext source = BranchProductionSection.currentSelection();
        if (source == null) source = BranchContexts.current(request);
        HttpSession session = request.getSession();
        synchronized (session) {
            if (!source.domainName().equals(session.getAttribute("preview.editorDomainName")))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Administration domain changed; reload the screen");
            Object value = session.getAttribute(BranchSelection.SESSION_KEY);
            long branchId = value instanceof BranchSelection.Selected selected && Integer.toString(selected.domainId()).equals(screenDomain)
                ? selected.branchId() : 0;
            if (source.branchId() != branchId)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Branch context changed; reload the screen");
            if (source.domainName().equals(target)) return;
            session.removeAttribute(BranchSelection.SESSION_KEY);
            session.removeAttribute(BranchProductionSection.ATTRIBUTE);
            session.setAttribute("preview.editorDomainName", target);
        }
    }

    /** Reads the selected admin domain without invoking DocDB's legacy docid/historyid side effects. */
    public String requireDomain(HttpServletRequest request, Identity user) {
        HttpSession session = request.getSession(false);
        Object selected = session == null ? null : session.getAttribute("preview.editorDomainName");
        List<String> domains = permittedDomains(request, user);
        String domain = selected instanceof String value && !value.isBlank() ? value : null;
        if (domain == null) {
            // A separate admin host has no content root; bootstrap the same permitted default as the layout.
            String host = Tools.getServerName(request);
            domain = domains.contains(host) ? host : domains.stream().filter(value -> value != null && !value.isBlank()).findFirst().orElse(null);
            if (domain != null) request.getSession().setAttribute("preview.editorDomainName", domain);
        }
        if (domain == null || !domains.contains(domain))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No access to the selected domain");
        return domain;
    }

    public void requireExpectedDomain(int actual, Integer expected) {
        if (expected == null || actual != expected)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Administration domain changed; reload the screen");
    }

    /** Uses the same non-consuming token verification and API-token exemption as PathFilter. */
    public void requireCsrf(HttpServletRequest request) {
        if (request.getAttribute("csrfDisabled") != null) return;
        HttpSession session = request.getSession(false);
        if (session == null || !CSRF.verifyTokenAjax(session, request.getHeader("X-CSRF-Token")))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid CSRF token");
    }
}
