package sk.iway.iwcm.components.forum;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.Path;
import java.util.Set;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.jsp.JspFactory;
import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanFilter;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.*;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.StaticWebApplicationContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.forum.jpa.DocForumEntity;
import sk.iway.iwcm.components.forum.jpa.ForumGroupEntity;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.forum.ForumDB;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

/** Checks contact visibility in the rendered legacy post form and forum profile. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ForumContactAccessTest extends BaseWebjetTest {
    private static final String EMAIL = "author@example.invalid";
    private final MockServletContext web = new MockServletContext(
            Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
        @Override public JspConfigDescriptor getJspConfigDescriptor() { return null; }
    };
    private final JspServlet jsp = new JspServlet();
    private final StaticWebApplicationContext spring = new StaticWebApplicationContext();
    private JspFactory previousFactory;

    @BeforeAll
    void startJasper(@TempDir Path scratch) throws Exception {
        previousFactory = JspFactory.getDefaultFactory();
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        spring.setServletContext(web);
        spring.refresh();
        web.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, spring);
        web.setAttribute(ServletContext.TEMPDIR, scratch.toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        var scanner = new StandardJarScanner();
        var filter = new StandardJarScanFilter();
        filter.setDefaultTldScan(false);
        filter.setTldScan("jakarta.servlet.jsp.jstl-*.jar,spring-webmvc-*.jar");
        scanner.setJarScanFilter(filter);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        new JasperInitializer().onStartup(Set.of(), web);
        jsp.init(new MockServletConfig(web, "jsp"));
    }

    @AfterAll
    void stopJasper() {
        jsp.destroy();
        spring.close();
        JspFactory.setDefaultFactory(previousFactory);
    }

    @Test
    void editorWithoutDiscussionPermissionSeesAFormWithoutPostData() throws Exception {
        var request = request("new.jsp", viewer(5, true, false));
        request.setParameter("forumid", "7");
        try (var forum = mockStatic(ForumDB.class)) {
            forum.when(() -> ForumDB.getForum(1)).thenReturn(new ForumGroupEntity());
            var html = Jsoup.parse(render(request).getContentAsString());
            assertEquals("", html.expectFirst("#authorEmail").val());
            assertEquals("", html.expectFirst("input[name=id]").val());
            forum.verify(() -> ForumDB.getForumBean(request, 7), never());
        }
    }

    @Test
    void discussionAdministratorCanReadThePostContact() throws Exception {
        var request = request("new.jsp", viewer(5, true, true));
        request.setParameter("forumid", "7");
        var post = new DocForumEntity();
        post.setAuthorEmail(EMAIL);
        try (var forum = mockStatic(ForumDB.class)) {
            forum.when(() -> ForumDB.getForumBean(request, 7)).thenReturn(post);
            forum.when(() -> ForumDB.getForum(1)).thenReturn(new ForumGroupEntity());
            assertEquals(EMAIL, Jsoup.parse(render(request).getContentAsString()).expectFirst("#authorEmail").val());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 7})
    void guestCanOpenNewPostAndReplyForms(int parentId) throws Exception {
        var request = request("new.jsp", null);
        request.setParameter("parent", Integer.toString(parentId));
        var parent = new DocForumEntity();
        parent.setSubject("Forum topic");
        parent.setParentId(0);
        parent.setAuthorEmail(EMAIL);
        try (var forum = mockStatic(ForumDB.class)) {
            forum.when(() -> ForumDB.getForumBean(request, 7)).thenReturn(parent);
            var html = Jsoup.parse(render(request).getContentAsString());
            assertEquals("", html.expectFirst("#authorEmail").val());
            assertEquals(Integer.toString(parentId), html.expectFirst("input[name=parentId]").val());
            if (parentId > 0) assertEquals("Re: Forum topic", html.expectFirst("input[name=subject]").val());
        }
    }

    @ParameterizedTest
    @CsvSource({"5,true,false,false", "5,true,true,true", "5,false,false,false", "7,false,false,true"})
    void profileContactIsVisibleToTheOwnerOrDiscussionAdministrator(
            int viewerId, boolean admin, boolean discussionPermission, boolean visible) throws Exception {
        Identity user = viewer(viewerId, admin, discussionPermission);
        var request = request("forum_mb_view_user_profile.jsp", user);
        request.setParameter("uId", "7");
        request.setAttribute("docDetails", new DocDetails());
        request.setAttribute("doc_title", "Forum");
        request.setAttribute("allowedUserGroup", "-1");
        var profile = new UserDetails();
        profile.setUserId(7);
        profile.setLastName("ForumAuthor");
        profile.setForumRank(1);
        profile.setEmail(EMAIL);
        profile.setCity("ForumCity");
        profile.setCountry("ForumCountry");
        try (var users = mockStatic(UsersDB.class); var pages = mockStatic(DocDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            users.when(() -> UsersDB.getUser(7)).thenReturn(profile);
            pages.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            String html = render(request).getContentAsString();
            assertTrue(html.contains("ForumAuthor"));
            for (String contact : new String[]{EMAIL, "ForumCity", "ForumCountry"}) {
                assertEquals(visible, html.contains(contact), contact);
            }
        }
    }

    private Identity viewer(int id, boolean admin, boolean discussionPermission) {
        var user = mock(Identity.class);
        when(user.getUserId()).thenReturn(id);
        when(user.isValid()).thenReturn(true);
        when(user.isAdmin()).thenReturn(admin);
        when(user.isEnabledItem("cmp_diskusia")).thenReturn(discussionPermission);
        return user;
    }

    private MockHttpServletRequest request(String file, Identity user) {
        String path = "/components/forum/" + file;
        var request = new MockHttpServletRequest(web, "GET", path);
        request.setServletPath(path);
        request.setParameter("docid", "1");
        request.getSession().setAttribute("forum-shown", true);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        return request;
    }

    private MockHttpServletResponse render(MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        jsp.service(request, response);
        return response;
    }
}
