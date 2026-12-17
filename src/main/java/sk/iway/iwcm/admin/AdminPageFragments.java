package sk.iway.iwcm.admin;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.ModelMap;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;

/** Negotiates the main content representation of an already authorized administration view. */
final class AdminPageFragments {
    static final String HEADER = "X-WebJET-Fragment";
    static final String VIEW = "admin/v9/dist/views/includes/admin-main";

    private static final Pattern APP_PAGE = Pattern.compile("/apps/[a-zA-Z0-9_-]+/admin/(?:[a-zA-Z0-9_-]+/)?");
    private final Set<String> packagedRoutes;

    AdminPageFragments(String manifest) {
        packagedRoutes = manifest.lines().filter(line -> !line.isBlank()).collect(Collectors.toUnmodifiableSet());
    }

    String selectView(String view, String pagePath, ModelMap model, HttpServletRequest request, HttpServletResponse response) {
        Set<String> routes = routes(Constants.getArray("adminFragmentRoutes"));
        boolean supported = routes.contains(pagePath) && !hasInstallationView(view);
        boolean partial = supported && "GET".equals(request.getMethod()) && "main".equals(request.getHeader(HEADER));
        model.addAttribute("adminFragmentSupported", supported);
        if (!partial) {
            model.addAttribute("adminFragmentRoutes", routes);
            return view;
        }

        model.addAttribute("adminFragmentRequest", true);
        model.addAttribute("adminFragmentView", view);
        response.setHeader(HEADER, "main");
        return VIEW;
    }

    /** Installation-specific full layouts keep their original resolver and navigation. */
    private static boolean hasInstallationView(String view) {
        String installName = Constants.getInstallName();
        if (installName == null || installName.isEmpty()) return false;
        String installView = "/admin/" + installName + view.substring("admin".length());
        return FileTools.isFile(installView + ".html") || FileTools.isFile(installView + ".jsp") || FileTools.isFile(installView + ".ftl");
    }

    Set<String> routes(String[] customPages) {
        if (customPages.length == 0) return packagedRoutes;
        Set<String> result = new LinkedHashSet<>(packagedRoutes);
        for (String route : customPages) {
            String page = route.replaceFirst("/(?:index/|index\\.html)$", "/");
            if (!APP_PAGE.matcher(page).matches()) continue;
            result.add(page);
            if (page.endsWith("/admin/")) {
                result.add(page + "index/");
                result.add(page + "index.html");
            }
        }
        return result;
    }
}
