package sk.iway.iwcm.components.sendlink;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.SendMail;

class SendLinkAppTest {
    private static final String SERVER_ROOT = "https://example.test";
    private static final Path FORM = Path.of("src/main/webapp/components/send_link/send_link_form.jsp");

    @Test
    void keepsFormattedContentAndLinksWithoutInlineAttachments() {
        String message = """
            <h1>Article</h1><p><b>Read</b> <a href="/news">more</a></p>
            <img src="/images/photo.png"><img src="https://example.test/logo.png">
            <img src="/templates/firma/logo.png">
            <table background="/files/background.png"><tr><td>Details</td></tr></table>
            """;

        String clean = SendLinkApp.sanitizeMessage(message, SERVER_ROOT);
        Document document = Jsoup.parseBodyFragment(clean);
        assertEquals("Article", document.select("h1").text());
        assertEquals("Read", document.select("b").text());
        assertEquals(SERVER_ROOT + "/news", document.select("a").attr("href"));
        assertEquals("Details", document.select("td").text());
        assertTrue(document.select("img, [background]").isEmpty());
        assertTrue(SendMail.getInlineAttachments(clean).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<img src='/images/logo.png'>",
        "<p><img src='https://example.test/images/logo.png'></p>",
        "<div><img src='https://example.test/images/logo.png'></div>",
        "<p>&nbsp;<img src='https://example.test/images/logo.png'><br></p>",
        "<a href='https://example.test/news'><img src='/images/logo.png'></a>"
    })
    void rejectsMessagesWithoutVisibleText(String message) {
        assertEquals("", SendLinkApp.sanitizeMessage(message, SERVER_ROOT));
        assertEquals("", SendLinkApp.sanitizeMessage(message, SERVER_ROOT, "<p>Company footer</p>"));
        assertEquals("", SendLinkApp.sanitizeMessage(message, SERVER_ROOT, "<p>Company footer</p>", true));
    }

    @ParameterizedTest
    @ValueSource(strings = { "icon", "size", "color", "highlight" })
    void editorOmitsControlsRemovedBySanitization(String control) throws IOException {
        var controls = Pattern.compile("\\bcontrols\\s*:\\s*[\"']([^\"']+)[\"']").matcher(Files.readString(FORM));
        assertTrue(controls.find());
        assertFalse(List.of(controls.group(1).split("\\s+")).contains(control));
    }

    @Test
    void formChecksTheSanitizedMessageBeforeAddingTheDisclaimer() throws IOException {
        // The JSP controls the order of validation and disclaimer handling.
        String form = Files.readString(FORM);
        assertThat(form, stringContainsInOrder(
            "SendLinkApp.sanitizeMessage(",
            "\"antispamServerName\"",
            "\"sendLinkDisclaimer-\"",
            "SendMail.sendLater("));
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void excludesImageAndDisclaimerDomainsFromTheVisitorMessage(boolean plainText) {
        String message = "<p>Article</p><img src='https://example.test/logo.png'>";
        String disclaimer = "<p>Company at example.test</p>";

        String visitorMessage = SendLinkApp.sanitizeMessage(message, SERVER_ROOT, "", plainText);
        assertEquals(plainText ? "Article" : "<p>Article</p>", visitorMessage);
        assertTrue(SendLinkApp.sanitizeMessage(message, SERVER_ROOT, disclaimer, plainText).contains("example.test"));
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void keepsVisiblePageLinkBeforeAndAfterAddingTheDisclaimer(boolean plainText) {
        String message = "<p><a href='/news'>https://example.test/news</a></p>";
        String disclaimer = "<p>Company footer</p>";

        String visitorMessage = SendLinkApp.sanitizeMessage(message, SERVER_ROOT, "", plainText);
        String withDisclaimer = SendLinkApp.sanitizeMessage(message, SERVER_ROOT, disclaimer, plainText);
        assertTrue(visitorMessage.contains(SERVER_ROOT + "/news"));
        assertTrue(withDisclaimer.startsWith(visitorMessage));
        assertTrue(withDisclaimer.contains("Company footer"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<p>A &amp; B</p><p><a href='/?a=1&amp;b=2'>https://example.test/?a=1&amp;b=2</a></p>",
        "A &amp; B<br><br>https://example.test/?a=1&amp;b=2",
        "A & B\n\nhttps://example.test/?a=1&b=2"
    })
    void preservesLineBreaksAndQueryParametersInPlainText(String message) {
        String result = SendLinkApp.sanitizeMessage(message, SERVER_ROOT, "", true);
        assertEquals("A & B\n\nhttps://example.test/?a=1&b=2", result);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "A & B\n\nhttps://example.test/?a=1&b=2",
        "A &amp; B\n\nhttps://example.test/?a=1&amp;b=2"
    })
    void preservesPlainTextWithoutForcingPlainTextMode(String message) {
        String result = SendLinkApp.sanitizeMessage(message, SERVER_ROOT);
        assertEquals("A & B\n\nhttps://example.test/?a=1&b=2", result);
        assertFalse(SendMail.isHtmlContent(result));
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void preservesQueryParametersNamedLikeHtmlEntities(boolean plainText) {
        String url = SERVER_ROOT + "/?id=1&copy=2&reg=3&not=4";
        assertEquals("© ® " + url, SendLinkApp.sanitizeMessage("&copy; &reg; " + url, SERVER_ROOT, "", plainText));
        assertEquals(url, SendLinkApp.sanitizeMessage(url.replace("&", "&amp;"), SERVER_ROOT, "", plainText));
    }

    @ParameterizedTest
    @ValueSource(strings = { "/?id=1&copy=2&reg=3", "/?id=1&amp;copy=2&amp;reg=3" })
    void preservesQueryParametersInLinkTargetAndText(String path) {
        String message = "<a href='" + path + "'>" + SERVER_ROOT + path + "</a>";
        String url = SERVER_ROOT + "/?id=1&copy=2&reg=3";
        Document document = Jsoup.parseBodyFragment(SendLinkApp.sanitizeMessage(message, SERVER_ROOT));
        assertEquals(url, document.select("a").attr("href"));
        assertEquals(url, document.select("a").text());
        assertEquals(url, SendLinkApp.sanitizeMessage(message, SERVER_ROOT, "", true));
    }

    @ParameterizedTest
    @ValueSource(strings = { "<i>A &amp; B</i>", "<u>A &amp; B</u>", "&lt;b&gt;Text&lt;/b&gt;" })
    void preservesFormattingAndEscapedTagsAsHtml(String message) {
        String result = SendLinkApp.sanitizeMessage(message, SERVER_ROOT);
        assertTrue(SendMail.isHtmlContent(result));
        assertTrue(result.contains(message));
    }

    @Test
    void convertsSanitizedDisclaimerToPlainText() {
        String footer = "<p>Company &amp; Co</p><img src='/images/logo.png'>";
        String result = SendLinkApp.sanitizeMessage("<p>Read more</p>", SERVER_ROOT, footer, true);
        assertEquals("Read more\n\nCompany & Co", result);
        assertFalse(SendMail.isHtmlContent(result));
    }

    @Test
    void preservesSpaceBetweenMessageAndDisclaimer() {
        String message = "Read " + SERVER_ROOT + "/news";
        assertEquals(message + " - Company footer", SendLinkApp.sanitizeMessage(message, SERVER_ROOT, " - Company footer"));
    }

    @Test
    void appendsSanitizedDisclaimerAfterVisibleMessage() {
        String message = "<p><a href='https://example.test/news'>Read more</a><img src='/images/news.png'></p>";
        String disclaimer = "<p><a href='/about'>About us</a><img src='/images/logo.png'></p>";

        String clean = SendLinkApp.sanitizeMessage(message, SERVER_ROOT, disclaimer);
        Document document = Jsoup.parseBodyFragment(clean);
        assertEquals("Read more About us", document.body().text());
        assertEquals(SERVER_ROOT + "/news", document.select("a").first().attr("href"));
        assertEquals(SERVER_ROOT + "/about", document.select("a").last().attr("href"));
        assertTrue(SendMail.getInlineAttachments(clean).isEmpty());
    }
}
