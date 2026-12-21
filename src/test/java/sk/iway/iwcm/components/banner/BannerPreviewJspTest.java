package sk.iway.iwcm.components.banner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.jsp.JspFactory;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Renders the real banner and click JSPs with isolated banner data and statistics writes. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BannerPreviewJspTest extends BaseWebjetTest {
    private static final String BANNER = "/components/banner/banner.jsp";
    private static final String PARAMS = "group=demo,status=enabled,displayMode=1";
    private final MockServletContext web = new MockServletContext(
            Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
        @Override public JspConfigDescriptor getJspConfigDescriptor() { return null; }
    };
    private final JspServlet jsp = new JspServlet();
    private JspFactory previousFactory;
    private MockHttpSession session;
    private MockedStatic<BannerDB> banners;

    @BeforeAll
    void startJasper(@TempDir Path scratch) throws Exception {
        previousFactory = JspFactory.getDefaultFactory();
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        web.setAttribute(ServletContext.TEMPDIR, scratch.toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        StandardJarScanner scanner = new StandardJarScanner();
        scanner.setScanClassPath(false);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        new JasperInitializer().onStartup(Set.of(), web);
        jsp.init(new MockServletConfig(web, "jsp"));
    }

    @AfterAll
    void stopJasper() {
        jsp.destroy();
        JspFactory.setDefaultFactory(previousFactory);
    }

    @BeforeEach
    void prepareBanners() {
        session = new MockHttpSession(web);
        Identity admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.isValid()).thenReturn(true);
        session.setAttribute(Constants.USER_KEY, admin);
        List<BannerBean> available = List.of(banner(1), banner(2));
        banners = mockStatic(BannerDB.class, call -> switch (call.getMethod().getName()) {
            case "getNextBanner" -> call.callRealMethod();
            case "getBanners", "getOnlyAvailable" -> available;
            case "getBanner" -> available.get((int) call.getArgument(0) - 1);
            case "statAddView", "statAddClick" -> true;
            default -> throw new AssertionError(call.getMethod());
        });
    }

    @AfterEach
    void closeBanners() {
        banners.close();
    }

    private BannerBean banner(int id) {
        BannerBean banner = new BannerBean();
        banner.setBannerId(id);
        banner.setBannerGroup("demo");
        banner.setBannerType(1);
        banner.setName("Banner " + id);
        banner.setBannerLocation("/images/banner-" + id + ".jpg");
        banner.setBannerRedirect("/target-" + id);
        return banner;
    }

    private MockHttpServletRequest request(String url) {
        URI uri = URI.create(url);
        var request = new MockHttpServletRequest(web, "GET", uri.getPath());
        request.setServletPath(uri.getPath());
        request.setSession(session);
        if (uri.getRawQuery() != null) {
            for (String pair : uri.getRawQuery().split("&")) {
                String[] parts = pair.split("=", 2);
                request.setParameter(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        return request;
    }

    private MockHttpServletResponse render(MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        jsp.service(request, response);
        return response;
    }

    private void checkBanner(MockHttpServletRequest request, int id, boolean counted) throws Exception {
        var link = Jsoup.parse(render(request).getContentAsString()).selectFirst("a:has(img)");
        assertNotNull(link);
        var click = request(link.attr("href"));
        assertEquals("/target-" + id, render(click).getRedirectedUrl());
        banners.verify(() -> BannerDB.statAddView(id), times(counted ? 1 : 0));
        banners.verify(() -> BannerDB.statAddClick(id, click), times(counted ? 1 : 0));
    }

    /** Both editor and HeatMap previews rotate the banners without recording impressions or clicks. */
    @Test
    void rotatesAcrossPreviewsAndNormalVisits() throws Exception {
        var editor = request(BANNER);
        editor.setAttribute("includePageParams", PARAMS);
        editor.setAttribute("isPreview", true);
        checkBanner(editor, 1, false);

        var heatMap = request(BANNER);
        heatMap.setAttribute("includePageParams", PARAMS);
        heatMap.setAttribute("isPreview", true);
        heatMap.setAttribute("heatMapPreview", true);
        checkBanner(heatMap, 2, false);

        var normal = request(BANNER);
        normal.setAttribute("includePageParams", PARAMS);
        checkBanner(normal, 1, true);
    }

    /** Follow the URL emitted by the JSP in a separate request sharing only the browser session. */
    @ParameterizedTest
    @CsvSource({"showInIframe,editor", "showInIframe,public", "showInIframe,heatMap",
            "useAjax,editor", "useAjax,public", "useAjax,heatMap"})
    void loadsEmbeddedBanner(String mode, String context) throws Exception {
        var parent = request(BANNER);
        parent.setAttribute("includePageParams", PARAMS + "," + mode + "=true");
        boolean preview = !"public".equals(context);
        if (preview) parent.setAttribute("isPreview", true);
        if ("heatMap".equals(context)) parent.setAttribute("heatMapPreview", true);
        String html = render(parent).getContentAsString();
        String url;
        if ("showInIframe".equals(mode)) {
            url = Jsoup.parse(html).selectFirst("iframe.bannerIframe").attr("src");
        } else {
            var ajax = Pattern.compile("url:\\s*\"([^\"]+)\"").matcher(html);
            assertTrue(ajax.find());
            url = ajax.group(1);
        }
        checkBanner(request(url), 1, !preview);
    }

    /** A public visitor cannot disable statistics by reusing the URL of an administrator's preview. */
    @Test
    void ignoresPreviewParameterOutsideAdminSession() throws Exception {
        var parent = request(BANNER);
        parent.setAttribute("includePageParams", PARAMS + ",showInIframe=true");
        parent.setAttribute("isPreview", true);
        String html = render(parent).getContentAsString();
        String url = Jsoup.parse(html).selectFirst("iframe.bannerIframe").attr("src");
        session = new MockHttpSession(web);
        checkBanner(request(url), 1, true);
    }

    /** Search engine requests retain their existing click and impression exclusions. */
    @Test
    void skipsRobotStatistics() throws Exception {
        var robot = request(BANNER);
        robot.setAttribute("includePageParams", PARAMS);
        robot.setAttribute("StatDB.isSearchEngine", "true");
        checkBanner(robot, 1, false);
    }
}
