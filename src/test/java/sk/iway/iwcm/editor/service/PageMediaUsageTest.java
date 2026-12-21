package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.servlet.ServletContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.filebrowser.FileReferenceScanner;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.ConstantsV9;
import sk.iway.iwcm.test.BaseWebjetTest;

/**
 * Tests which references {@link FileReferenceScanner} preserves during page cleanup
 * and when reporting unused files. The CI schema must include each queried column
 * because a missing source stops the scan before it can classify unused files.
 */
class PageMediaUsageTest extends BaseWebjetTest {
    @TempDir Path webroot;
    private ServletContext previousContext;

    @BeforeEach
    void useTemporaryWebRoot() {
        previousContext = Constants.getServletContext();
        Constants.setServletContext(new MockServletContext() {
            @Override
            public String getRealPath(String path) {
                return webroot.resolve(path.substring(1)).toString();
            }
        });
    }

    @AfterEach
    void restoreWebRoot() {
        Constants.setServletContext(previousContext);
    }

    /**
     * Verifies that the latest draft of each page, pending approvals, scheduled versions,
     * component records and template stylesheets protect their files. A file linked only
     * from a superseded draft remains eligible for cleanup.
     */
    @Test
    void preservesFilesFromPendingHistoryAndCmsRecords() throws Exception {
        String fixture = "autotest-" + UUID.randomUUID();
        String folder = "/files/" + fixture + "/";
        String old = folder + "old.pdf";
        String latest = folder + "latest.pdf";
        String second = folder + "second.pdf";
        String approval = folder + "approval.pdf";
        String scheduled = folder + "scheduled.pdf";
        String logo = folder + "logo.svg";
        Path css = Files.createDirectories(webroot.resolve("css")).resolve("autotest.css");
        Files.writeString(css, "body {background: url(" + logo + ")}");
        try (Connection connection = DBPool.getConnection()) {
            connection.setAutoCommit(false);
            var dataSource = new SingleConnectionDataSource(connection, true);
            try (var pool = mockStatic(DBPool.class)) {
                pool.when(DBPool::getConnection).thenReturn(dataSource.getConnection());
                JdbcTemplate jdbc = new JdbcTemplate(dataSource);
                for (String title : List.of(fixture, fixture + "-second")) {
                    jdbc.update("INSERT INTO documents (title,data,data_asc,navbar) VALUES (?,?,?,?)", title, title, title, title);
                }
                String revision = "INSERT INTO documents_history (doc_id,data,data_asc,navbar,actual,approved_by,publicable,awaiting_approve) "
                    + "SELECT doc_id,?,title,title,?,-1,?,? FROM documents WHERE title=?";
                jdbc.update(revision, old, false, false, null, fixture);
                jdbc.update(revision, approval, false, false, "7", fixture);
                jdbc.update(revision, scheduled, false, true, null, fixture);
                jdbc.update(revision, latest, false, false, null, fixture);
                jdbc.update(revision, second, false, false, null, fixture + "-second");

                String groupFile = folder + "group.pdf";
                jdbc.update("INSERT INTO groups (group_name,field_a) VALUES (?,?)", fixture, groupFile);
                jdbc.update("INSERT INTO templates (temp_name,forward,css) VALUES (?,?,?)", fixture, "autotest.jsp", "/css/autotest.css");
                String photo = folder + "room.jpg";
                String preview = folder + "preview.jpg";
                String news = folder + "news.pdf";
                String next = folder + "next.svg";
                jdbc.update("INSERT INTO reservation_object (name,photo_link) VALUES (?,?)", fixture, photo);
                jdbc.update("INSERT INTO news_templates (name,image_path,template_html,paging_html) VALUES (?,?,?,?)",
                    fixture, preview, "<a href='" + news + "'>News</a>", "<img src='" + next + "'>");
                Set<String> used = new HashSet<>(Set.of(latest, second, approval, scheduled, groupFile, logo, photo, preview, news, next));
                used.addAll(insertRichTextReferences(jdbc, fixture, folder));
                used.addAll(insertCustomFieldReferences(jdbc, fixture, folder));
                Set<String> candidates = new HashSet<>(used);
                candidates.add(old);
                assertEquals(used, FileReferenceScanner.referencedElsewhere(candidates, Map.of(), Set.of()));
            } finally {
                connection.rollback();
            }
        }
    }

    /**
     * A unique link in each application's last text custom field exposes missing columns.
     * The user has no photo because a profile link alone must protect the file.
     */
    private static Set<String> insertCustomFieldReferences(JdbcTemplate jdbc, String fixture, String folder) {
        String event = folder + "event.pdf";
        String question = folder + "question.pdf";
        String profile = folder + "profile.pdf";
        String archive = folder + "archive.pdf";
        String invoice = folder + "invoice.pdf";
        String tag = folder + "tag.png";
        String option = folder + "option.png";

        jdbc.update("INSERT INTO calendar (title,info_5) VALUES (?,?)", fixture, event);
        jdbc.update("INSERT INTO questions_answers (group_name,from_name,field_d) VALUES (?,?,?)", fixture, fixture, question);
        jdbc.update("INSERT INTO users (login,field_e) VALUES (?,?)", fixture, profile);
        jdbc.update("INSERT INTO file_archiv (file_archiv_id,show_file,field_e) VALUES (-1,0,?)", archive);
        jdbc.update("INSERT INTO basket_invoice (basket_invoice_id,logged_user_id,create_date,field_f) "
            + "SELECT COALESCE(MAX(basket_invoice_id),0)+1,-1,CURRENT_TIMESTAMP,? FROM basket_invoice", invoice);
        jdbc.update("INSERT INTO perex_groups (perex_group_name,field_f) VALUES (?,?)", fixture, tag);
        jdbc.update("INSERT INTO enumeration_type (enumeration_type_id,name,string12_name) VALUES (-1,?,?)", fixture, "Icon");
        jdbc.update("INSERT INTO enumeration_data (enumeration_data_id,enumeration_type_id,string12) VALUES (-1,-1,?)", option);
        return Set.of(event, question, profile, archive, invoice, tag, option);
    }

    /** Each rich text field links to a different file so another field cannot mask a missed reference. */
    private static Set<String> insertRichTextReferences(JdbcTemplate jdbc, String fixture, String folder) {
        String caption = folder + "caption.pdf";
        String author = folder + "author.pdf";
        String album = folder + "album.pdf";
        String answer = folder + "answer.pdf";
        String definition = folder + "definition.pdf";
        String header = folder + "header.pdf";
        String extra = folder + "extra.png";
        String terms = folder + "terms.pdf";
        String hint = folder + "hint.pdf";
        String tooltip = folder + "tooltip.pdf";
        String script = folder + "script.png";

        jdbc.update("INSERT INTO insert_script (insert_script_id,name,script_body) VALUES (?,?,?)",
            -1, fixture, "<img src='" + script + "'>");
        jdbc.update("INSERT INTO gallery (image_path,image_name,l_description_en,author) VALUES (?,?,?,?)",
            "/images/gallery/" + fixture, "sample.jpg", link(caption), link(author));
        jdbc.update("INSERT INTO gallery_dimension (image_path,gallery_perex) VALUES (?,?)", "/images/gallery/" + fixture, link(album));
        jdbc.update("INSERT INTO questions_answers (group_name,from_name,question,answer) VALUES (?,?,?,?)",
            fixture, fixture, "Where can I download it?", link(answer));
        jdbc.update("INSERT INTO dictionary (dictionary_id,name,name_orig,dictionary_group,value) VALUES (?,?,?,?,?)",
            -1, fixture, fixture, fixture, link(definition));
        jdbc.update("INSERT INTO form_steps (form_name,header,step_bonus_html,sort_priority,current_position,max_position) VALUES (?,?,?,1,1,1)",
            fixture, link(header), "<img src='" + extra + "'>");
        jdbc.update("INSERT INTO form_items (form_name,field_type,label,hint,tooltip,value,placeholder,item_form_id,step_id,sort_priority) "
            + "SELECT form_name,'checkbox',?,?,?,'1','test','terms',id,1 FROM form_steps WHERE form_name=?",
            link(terms), link(hint), link(tooltip), fixture);
        return Set.of(caption, author, album, answer, definition, header, extra, terms, hint, tooltip, script);
    }

    private static String link(String path) {
        return "<a href='" + path + "'>Download</a>";
    }

    /**
     * Verifies that encoded carousel links, a testimonial portrait and a relative HTML link
     * survive the scan even when a legacy testimonial style contains an unmatched quote.
     */
    @Test
    void preservesEncodedSliderItemsAndRelativeHtmlLinks() throws Exception {
        String image = "/images/slider/photo.jpg";
        String target = "/files/event/guide.pdf";
        String relative = "/files/event/other.pdf";
        String portrait = "/images/team/portrait.jpg";
        String json = "[{\"image\":\"" + image + "\",\"redirectUrl\":\"" + target + "\"}]";
        String data = Tools.base64Encode(URLEncoder.encode(json, StandardCharsets.UTF_8));
        String testimonial = Tools.base64Encode(URLEncoder.encode("[{\"image\":\"" + portrait + "\"}]", StandardCharsets.UTF_8));
        Path page = Files.createDirectories(webroot.resolve("files/event")).resolve("index.html");
        Files.writeString(page, "!INCLUDE(/components/carousel_slider/carousel_slider.jsp, editorData=&quot;" + data + "&quot;)!"
            + "!INCLUDE(/components/app-testimonials/news.jsp, style=03, editorData=" + testimonial + ", customStyleMeno=\"\"color:red;\")!"
            + "<a href='./other.pdf'>Other</a>");
        try (var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getConnection).thenReturn(mock(Connection.class, RETURNS_DEEP_STUBS));
            assertEquals(Set.of(image, target, relative, portrait), FileReferenceScanner.referencedElsewhere(
                Set.of(image, target, relative, portrait, "/files/event/unused.pdf"), Map.of(), Set.of()));
        }
    }

    /** A link through a directory symlink protects the target file while its unused sibling remains eligible. */
    @Test
    @EnabledOnOs({ OS.MAC, OS.LINUX })
    void keepsFilesLinkedThroughADirectoryAlias() throws Exception {
        String folder = "/files/autotest-" + UUID.randomUUID();
        Path directory = Files.createDirectories(webroot.resolve(folder.substring(1)));
        Files.createFile(directory.resolve("guide.pdf"));
        Files.createSymbolicLink(directory.resolveSibling("autotest-link"), directory);
        Path template = Files.createDirectories(webroot.resolve("templates")).resolve("link.html");
        Files.writeString(template, "<a href='/files/autotest-link/guide.pdf'>Guide</a>");
        assertEquals(Set.of(folder + "/guide.pdf"),
            FileReferenceScanner.referencedElsewhere(Set.of(folder + "/guide.pdf", folder + "/unused.pdf"), Map.of(), Set.of()));
    }

    /** The directory report resolves public URLs from embeds, galleries and stylesheets against aliased storage. */
    @Test
    void findsReferencesInSiteSources() throws Exception {
        String url = "/files/autotest-" + UUID.randomUUID();
        String storage = url.replace("/files/", "/files/autotest-tenant/");
        Path directory = Files.createDirectories(webroot.resolve(storage.substring(1)));
        String background = "čaj.jpg";
        String legacyName = new String(background.getBytes(StandardCharsets.UTF_8), Charset.forName(Constants.FILE_ENCODING));
        for (String name : List.of("map.jpg", "legacy.jpg", "guide.pdf", background, legacyName, "unused.txt")) {
            Files.createFile(directory.resolve(name));
        }
        Path album = Files.createDirectories(directory.resolve("gallery/album"));
        Files.createFile(album.resolve("photo.jpg"));
        Files.createFile(album.resolve("unused.pdf"));
        Path sources = Files.createDirectories(webroot.resolve("templates"));
        Files.writeString(sources.resolve("page.css"), "body { background-image: url(" + url + "/" + background + "); }");
        String legacyEmbed = "utf8:" + Tools.URLEncode("<img src='" + url + "/legacy.jpg'>");
        // The encoded Document Embed URL crosses the scanner's read boundary.
        Files.writeString(sources.resolve("embed.html"), " ".repeat(22000) + "!INCLUDE(/components/app-docsembed/embed.jsp,"
            + " ".repeat(12000) + "url=" + Tools.base64Encode(url + "/guide.pdf") + ")!"
            + "!INCLUDE(/components/app-htmlembed/embed.jsp, html=" + Tools.base64Encode("<img src='" + url + "/map.jpg'>") + ")!"
            + "!INCLUDE(/components/app-htmlembed/embed.jsp, html=" + Tools.base64Encode(legacyEmbed) + ")!"
            + "!INCLUDE(/components/gallery/gallery.jsp, dir=" + url + "/gallery, recursive=true)!"
            + "<a href='" + url + "/unused.txt.bak'>Backup</a>");

        boolean previous = Constants.getBoolean("multiDomainEnabled");
        ConfDetails alias = new ConfDetails();
        alias.setValue("autotest-tenant");
        try (var settings = mockStatic(ConstantsV9.class)) {
            Constants.setBoolean("multiDomainEnabled", true);
            settings.when(() -> ConstantsV9.getValuesStartsWith("multiDomainAlias:")).thenReturn(List.of(alias));
            assertEquals(List.of(storage + "/gallery/album/unused.pdf", storage + "/unused.txt"),
                FileTools.getDirFileUsage(storage, null).stream().map(file -> file.getVirtualParent() + "/" + file.getName()).toList());
        } finally {
            Constants.setBoolean("multiDomainEnabled", previous);
        }
    }

    /** A gallery without a directory uses images directly under /images/gallery. */
    @Test
    void protectsImagesInTheDefaultGalleryDirectory() throws Exception {
        Path template = Files.createDirectories(webroot.resolve("templates")).resolve("gallery.html");
        Files.writeString(template, "!INCLUDE(/components/gallery/gallery.jsp)!");
        String photo = "/images/gallery/team.jpg";
        var candidates = Set.of(photo, "/images/gallery/team.pdf", "/images/gallery/album/team.jpg");
        try (var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getConnection).thenReturn(mock(Connection.class, RETURNS_DEEP_STUBS));
            assertEquals(Set.of(photo), FileReferenceScanner.referencedElsewhere(candidates, Map.of(), Set.of()));
        }
    }

    /** A failed scan cannot produce a list of files offered for deletion. */
    @Test
    void rejectsIncompleteDirectoryScans() throws Exception {
        Files.createFile(Files.createDirectories(webroot.resolve("files")).resolve("autotest.pdf"));
        Connection broken = mock(Connection.class);
        when(broken.prepareStatement(anyString())).thenThrow(new SQLException("Simulated scan failure"));
        try (var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getConnection).thenReturn(broken);
            assertThrows(IllegalStateException.class, () -> FileTools.getDirFileUsage("/files", null));
        }
    }
}
