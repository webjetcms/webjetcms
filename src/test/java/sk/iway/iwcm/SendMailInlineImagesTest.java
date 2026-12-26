package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.imageio.ImageIO;
import jakarta.mail.internet.MimeMultipart;
import jakarta.servlet.ServletContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockServletContext;

import com.sun.net.httpserver.HttpServer;

import sk.iway.iwcm.system.multidomain.MultiDomainFilter;
import sk.iway.iwcm.test.BaseWebjetTest;

class SendMailInlineImagesTest extends BaseWebjetTest {
    private static final String BASE = "https://example.test";

    @TempDir
    Path root;
    private ServletContext previousContext;

    @BeforeEach
    void setWebRoot() {
        previousContext = Constants.getServletContext();
        Constants.setServletContext(new MockServletContext(root.toUri().toString()));
    }

    @AfterEach
    void restoreWebRoot() {
        Constants.setServletContext(previousContext);
    }

    @Test
    void attachesImagesAndBackgroundsFromAllowedFolders() throws Exception {
        Path logo = writePng("images/news/logo.png");
        writePng("files/header image.PNG");
        String html = """
            <img src="/images/news/logo.png?v=2">
            <table background="/files/header%20image.PNG"><tr><td>News</td></tr></table>
            """;
        MimeMultipart parts = new MimeMultipart();
        String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, html, BASE);

        assertEquals(2, parts.getCount());
        assertEquals("inline", parts.getBodyPart(0).getDisposition());
        assertTrue(result.contains("src=\"cid:WebJET."));
        assertTrue(result.contains("background=\"cid:WebJET."));
        try (InputStream stream = parts.getBodyPart(0).getInputStream()) {
            assertArrayEquals(Files.readAllBytes(logo), stream.readAllBytes());
        }
    }

    @Test
    void skipsRemoteMissingAndInvalidImagesWithoutDroppingValidParts() throws Exception {
        writePng("images-extra/logo.png");
        writePng("templates-extra/logo.png");
        writePng("files/photo.txt");
        writePng("files/mismatch.jpg");
        Files.writeString(root.resolve("files/invalid.png"), "Not an image");
        writePng("images/ok.png");
        String remote = """
            <img src="https://example.test/images/remote.png">
            <img src="//example.test/images/remote.png">
            """;
        String skipped = """
            <img src="/files/missing.png">
            <img src="/images-extra/logo.png">
            <img src="/templates-extra/logo.png">
            <img src="/images/../images-extra/logo.png">
            <img src="/images/%2e%2e/images-extra/logo.png">
            <img src="/files/photo.txt">
            <img src="/files/mismatch.jpg">
            <table background="/files/invalid.png"><tr><td>News</td></tr></table>
            """;
        MimeMultipart parts = new MimeMultipart();
        String result = SendMail.putInlineAttachments(new MimeMultipart(), parts,
            remote + skipped + "<img src='/images/ok.png'>", BASE);

        assertEquals(1, parts.getCount());
        assertEquals("ok.png", parts.getBodyPart(0).getFileName());
        assertTrue(result.startsWith(remote + skipped.replace("=\"/", "=\"" + BASE + "/")));
    }

    @ParameterizedTest
    @ValueSource(strings = { "jpg", "jpeg", "gif" })
    void acceptsOtherCommonImageFormats(String format) throws Exception {
        Path image = root.resolve("images/photo." + format);
        Files.createDirectories(image.getParent());
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), format, image.toFile());
        MimeMultipart parts = new MimeMultipart();
        SendMail.putInlineAttachments(new MimeMultipart(), parts, "<img src='/images/photo." + format + "'>", BASE);
        assertEquals(1, parts.getCount());
    }

    @Test
    void onlyRewritesTheMatchingImageAttribute() throws Exception {
        writePng("images/logo.png");
        String otherLinks = """
            <img src="https://example.test/images/logo.png">
            <a href="/images/logo.png">Download</a>
            """;
        MimeMultipart parts = new MimeMultipart();
        String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, otherLinks + "<img SRC = '/images/logo.png'>", BASE);

        assertEquals(1, parts.getCount());
        assertTrue(result.startsWith(otherLinks));
        assertTrue(result.contains("SRC = 'cid:WebJET."));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "style=\"background-image:url('/images/banner.png')\"",
        "style='background: url(\"/images/banner.png\")'",
        "STYLE = \"background: URL( /images/banner.png ), url(/images/other.png)\""
    })
    void sharesOneInlinePartBetweenBackgroundAndStyle(String style) throws Exception {
        writePng("images/banner.png");
        String unchanged = """
            <a href="/images/banner.png">Download</a>
            <style>td { background: url(/images/banner.png) }</style>
            <img srcset="/images/banner.png 1x, /images/other.png 2x">
            """;
        String table = "<table background='/images/banner.png' " + style + "><tr><td>News</td></tr></table>";
        MimeMultipart parts = new MimeMultipart();
        String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, unchanged + table, BASE);

        assertEquals(1, parts.getCount());
        String id = parts.getBodyPart(0).getHeader("Content-ID")[0];
        String cid = "cid:" + id.substring(1, id.length() - 1);
        assertEquals(unchanged + table.replace("/images/banner.png", cid), result);
    }

    @ParameterizedTest
    @ValueSource(strings = { "&", "&#38;" })
    void sharesOneInlinePartAcrossImageUrlEncodings(String separator) throws Exception {
        writePng("images/logo.png");
        String url = "/images/logo.png?v=2" + separator + "t=1";
        String link = "<a href='" + url + "'>Download</a>";
        String html = link + "<img src='/images/logo.png?v=2&amp;t=1'>"
            + "<table background=\"" + url + "\"><tr><td>News</td></tr></table>";
        MimeMultipart parts = new MimeMultipart();
        String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, html, BASE);

        assertEquals(1, parts.getCount());
        String id = parts.getBodyPart(0).getHeader("Content-ID")[0];
        String cid = "cid:" + id.substring(1, id.length() - 1);
        assertEquals(link + "<img src='" + cid + "'><table background=\"" + cid + "\"><tr><td>News</td></tr></table>", result);
    }

    @Test
    void extractsDistinctImageUrlsInDocumentOrder() {
        String html = """
            <img src="/images/logo.png?v=2&lang=en">
            <table background="/files/editor&apos;s.png"><tr><td>News</td></tr></table>
            <img src="/images/logo.png?v=2&amp;lang=en">
            <img src="/images/logo.png?v=2&#38;lang=en">
            """;

        assertEquals(List.of("/images/logo.png?v=2&lang=en", "/files/editor's.png"), SendMail.getInlineAttachments(html));
    }

    @Test
    void preservesEachThumbnailQueryWhenAddingTheDomain() throws Exception {
        String html = """
            <img src="/thumb/news.jpg?w=250&h=150">
            <img src="/thumb/news.jpg?w=250&amp;h=150">
            <img src="/thumb/news.jpg?w=250&#38;h=150">
            <img src="/thumb/news.jpg?w=250&amp;h=150&ip=5">
            <img src="/thumb/news.jpg?w=250&lang=en">
            <img src="/thumb/news.jpg?w=250&amp;h=150&lang=en">
            <img src="/thumb/news.jpg?title=Editor&apos;s">
            """;
        MimeMultipart parts = new MimeMultipart();
        String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, html, BASE);

        assertEquals(html.replace("/thumb/", BASE + "/thumb/"), result);
        assertEquals(0, parts.getCount());
    }

    @ParameterizedTest
    @CsvSource({
        "templates/footer.png?at=12:45, true",
        "templates/footer.png?next=https://example.test/a, true",
        "templates/footer.png#left:top, true",
        "https://cdn.example.test:8443/footer.png, false",
        "cid:WebJET.123, false",
        "'data:image/png;base64,AAAA', false",
        "//cdn.example.test/footer.png, false"
    })
    void addsDomainOnlyToRelativeImageUrls(String url, boolean addDomain) throws Exception {
        MimeMultipart parts = new MimeMultipart();
        String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, "<img src='" + url + "'>", BASE);
        String expected = addDomain ? BASE + "/" + url : url;
        assertEquals("<img src='" + expected + "'>", result);
        assertEquals(0, parts.getCount());
    }

    @ParameterizedTest
    @ValueSource(strings = { "images", "templates" })
    void skipsSymlinkOutsideTheImageFolder(String folder) throws Exception {
        Path other = writePng("images-extra/other.png");
        Path directory = Files.createDirectory(root.resolve(folder));
        try {
            Files.createSymbolicLink(directory.resolve("link.png"), other);
        } catch (IOException | UnsupportedOperationException ex) {
            Assumptions.assumeTrue(false, "Symbolic links are unavailable: " + ex.getMessage());
        }
        String html = "<img src='/" + folder + "/link.png'>";
        MimeMultipart parts = new MimeMultipart();

        assertEquals("<img src='" + BASE + "/" + folder + "/link.png'>",
            SendMail.putInlineAttachments(new MimeMultipart(), parts, html, BASE));
        assertEquals(0, parts.getCount());
    }

    @ParameterizedTest
    @CsvSource({ BASE + ", false", BASE + ":8443, true" })
    void inlinesLogoFromDomainAlias(String baseHref, boolean sharedLogoExists) throws Exception {
        String key = "multiDomainAlias:example.test";
        String previous = Constants.containsKey(key) ? Constants.getString(key) : null;
        try {
            Constants.setString(key, "firma");
            MultiDomainFilter.clearDomainAlias();
            Path logo = writePng("images/firma/logo.png");
            if (sharedLogoExists) {
                ImageIO.write(new BufferedImage(2, 1, BufferedImage.TYPE_INT_RGB), "png", root.resolve("images/logo.png").toFile());
            }
            MimeMultipart parts = new MimeMultipart();
            String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, "<img src='/images/logo.png'>", baseHref);

            assertEquals(1, parts.getCount());
            assertTrue(result.contains("src='cid:WebJET."));
            try (InputStream stream = parts.getBodyPart(0).getInputStream()) {
                assertArrayEquals(Files.readAllBytes(logo), stream.readAllBytes());
            }
        } finally {
            if (previous == null) Constants.deleteConstant(key);
            else Constants.setString(key, previous);
            MultiDomainFilter.clearDomainAlias();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void newsletterInlinesTemplateLogoAndBannerUnlessDisabled(boolean disabled) throws Exception {
        boolean previous = Constants.getBoolean("dmailDisableInlineImages");
        try {
            Constants.setBoolean("dmailDisableInlineImages", disabled);
            Path logo = writePng("templates/firma/logo.png");
            writePng("images/banner.png");
            String html = """
                <img src="/templates/firma/logo.png">
                <img src="/images/banner.png?v=2&amp;t=1" style="background:url(/images/banner.png?v=2&#38;t=1)">
                <img src="templates/footer.png">
                <img src="/thumb/news.jpg?w=250&amp;h=150">
                <img src="/components/dmail/trackopen.gif?emailId=7" style="display:none;">
                """;
            MimeMultipart parts = new MimeMultipart();
            String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, html, BASE);

            assertEquals(disabled ? 0 : 2, parts.getCount());
            if (disabled) {
                assertTrue(result.contains(BASE + "/templates/firma/logo.png"));
                assertTrue(result.contains("src=\"" + BASE + "/images/banner.png?v=2&amp;t=1\""));
                assertTrue(result.contains("background:url(" + BASE + "/images/banner.png?v=2&#38;t=1)"));
            } else {
                assertEquals("logo.png", parts.getBodyPart(0).getFileName());
                assertEquals("banner.png", parts.getBodyPart(1).getFileName());
                String cid = parts.getBodyPart(0).getHeader("Content-ID")[0];
                assertTrue(result.contains("src=\"cid:" + cid.substring(1, cid.length() - 1) + "\""));
                try (InputStream stream = parts.getBodyPart(0).getInputStream()) {
                    assertArrayEquals(Files.readAllBytes(logo), stream.readAllBytes());
                }
            }
            assertTrue(result.contains(BASE + "/templates/footer.png"));
            assertTrue(result.contains(BASE + "/thumb/news.jpg?w=250&amp;h=150"));
            assertTrue(result.contains(BASE + "/components/dmail/trackopen.gif?emailId=7"));
        } finally {
            Constants.setBoolean("dmailDisableInlineImages", previous);
        }
    }

    @Nested
    class ImageDownloads {
        private final String allowed = Constants.getString("dmailAllowedImageDownloadDomains");
        private final String nat = Constants.getString("natUrlTranslate");
        private final boolean disabled = Constants.getBoolean("dmailDisableInlineImages");
        private final long limit = Constants.getLong("maxSizeOfAttachments");
        private final List<String> requests = new CopyOnWriteArrayList<>();
        private HttpServer server;
        private byte[] image;

        @BeforeEach
        void startServer() throws IOException {
            image = Files.readAllBytes(writePng("images/logo.png"));
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                try (exchange) {
                    requests.add(exchange.getRequestURI().toString());
                    String path = exchange.getRequestURI().getPath();
                    if (path.equals("/redirect.png")) {
                        exchange.getResponseHeaders().set("Location", "/logo.png");
                        exchange.sendResponseHeaders(302, -1);
                    } else if (path.equals("/missing.png")) {
                        exchange.sendResponseHeaders(404, -1);
                    } else {
                        byte[] body = path.equals("/invalid.png") ? new byte[8] : image;
                        exchange.getResponseHeaders().set("Content-Type", "image/png");
                        exchange.sendResponseHeaders(200, 0);
                        exchange.getResponseBody().write(body);
                    }
                }
            });
            server.start();
            String local = "|http://127.0.0.1:" + server.getAddress().getPort() + "/";
            Constants.setString("natUrlTranslate", BASE + "/" + local + "\nhttp://cdn.test/" + local
                + "\nhttps://sub.example.test/" + local + "\nhttps://track.adform.net/" + local);
            Constants.setString("dmailAllowedImageDownloadDomains", "EXAMPLE.test, cdn.test, track.adform.net");
        }

        @AfterEach
        void stopServer() {
            if (server != null) server.stop(0);
            Constants.setString("natUrlTranslate", nat);
            Constants.setString("dmailAllowedImageDownloadDomains", allowed);
            Constants.setBoolean("dmailDisableInlineImages", disabled);
            Constants.setLong("maxSizeOfAttachments", limit);
        }

        @Test
        void downloadsAllowedHttpAndTranslatedHttpsThumbnails() throws Exception {
            String html = "<img src='/thumb/images/logo.png?w=250&amp;h=150'><img src='http://cdn.test/logo.png'>";
            MimeMultipart parts = new MimeMultipart();
            String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, html, BASE);

            assertEquals(List.of("/thumb/images/logo.png?w=250&h=150", "/logo.png"), requests);
            assertEquals(2, parts.getCount());
            assertTrue(result.matches("<img src='cid:WebJET\\.[^']+'><img src='cid:WebJET\\.[^']+'>"));
            try (InputStream stream = parts.getBodyPart(0).getInputStream()) {
                assertArrayEquals(image, stream.readAllBytes());
            }
        }

        @Test
        void neverRequestsExcludedDomainsTrackingPixelsOrDisabledImages() throws Exception {
            String external = "<img src='https://sub.example.test/logo.png'><img src='https://track.adform.net/pixel.png'>";
            String tracking = "/components/dmail/trackopen.gif?emailId=7";
            MimeMultipart parts = new MimeMultipart();
            assertEquals(external + "<img src='" + BASE + tracking + "'>", SendMail.putInlineAttachments(
                new MimeMultipart(), parts, external + "<img src='" + tracking + "'>", BASE));

            String cdn = "<img src='http://cdn.test/logo.png'>";
            Constants.setBoolean("dmailDisableInlineImages", true);
            assertEquals(cdn, SendMail.putInlineAttachments(new MimeMultipart(), parts, cdn, BASE));
            Constants.setBoolean("dmailDisableInlineImages", false);
            Constants.setString("dmailAllowedImageDownloadDomains", "");
            assertEquals(cdn, SendMail.putInlineAttachments(new MimeMultipart(), parts, cdn, BASE));
            assertTrue(requests.isEmpty());
            assertEquals(0, parts.getCount());
        }

        @Test
        void keepsPublicUrlsOnFailureAndDoesNotFollowRedirects() throws Exception {
            String external = "<img src='http://cdn.test/redirect.png'><img src='http://cdn.test/invalid.png'>"
                + "<img src='http://cdn.test/missing.png'>";
            Constants.setLong("maxSizeOfAttachments", image.length);
            MimeMultipart parts = new MimeMultipart();
            String result = SendMail.putInlineAttachments(new MimeMultipart(), parts,
                external + "<img src='http://cdn.test/logo.png'>", BASE);

            assertEquals(List.of("/redirect.png", "/invalid.png", "/missing.png", "/logo.png"), requests);
            assertTrue(result.startsWith(external + "<img src='cid:WebJET."));
            assertEquals(1, parts.getCount());
        }

        @Test
        void keepsPublicThumbnailUrlWhenChunkedResponseExceedsLimit() throws Exception {
            String thumb = "<img src='/thumb/images/logo.png?w=250&amp;h=150'>";
            Constants.setLong("maxSizeOfAttachments", image.length - 1);
            MimeMultipart parts = new MimeMultipart();
            String result = SendMail.putInlineAttachments(new MimeMultipart(), parts, thumb, BASE);

            assertEquals(List.of("/thumb/images/logo.png?w=250&h=150"), requests);
            assertEquals(thumb.replace("/thumb/", BASE + "/thumb/"), result);
            assertEquals(0, parts.getCount());
        }
    }

    private Path writePng(String path) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        return file;
    }
}
