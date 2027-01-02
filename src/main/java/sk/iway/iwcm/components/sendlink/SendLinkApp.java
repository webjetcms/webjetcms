package sk.iway.iwcm.components.sendlink;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.common.SearchTools;
import sk.iway.iwcm.components.WebjetComponentAbstract;
import sk.iway.iwcm.system.annotations.WebjetAppStore;
import sk.iway.iwcm.system.annotations.WebjetComponent;
import sk.iway.iwcm.system.datatable.DataTableColumnType;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditor;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditorAttr;

@WebjetComponent("sk.iway.iwcm.components.sendlink.SendLinkApp")
@WebjetAppStore(
    nameKey = "components.send_link.title",
    descKey = "components.send_link.desc",
    helpLink = "/redactor/apps/send_link/README",
    itemKey = "cmp_send_link",
    imagePath = "/components/send_link/editoricon.png",
    galleryImages = "/components/send_link/",
    componentPath = "/components/send_link/send_link.jsp")
@Getter
@Setter
public class SendLinkApp extends WebjetComponentAbstract {

    @DataTableColumn(
        inputType = DataTableColumnType.RADIO,
        title = "&nbsp;",
        tab = "basic",
        editor = {
            @DataTableColumnEditor(
                options = {
                    @DataTableColumnEditorAttr(key = "components.send_link.send_page", value = "page"),
                    @DataTableColumnEditorAttr(key = "components.send_link.send_link", value = "link")
                }
            )
        }
    )
    private String sendType = "link";

    /** Keep formatted text and links without letting visitors specify inline attachments. */
    public static String sanitizeMessage(String message, String serverRoot) {
        return sanitizeMessage(message, serverRoot, "");
    }

    public static String sanitizeMessage(String message, String serverRoot, String disclaimer) {
        return sanitizeMessage(message, serverRoot, disclaimer, false);
    }

    /** Return an empty string if the visitor's message has no visible text before the disclaimer. */
    public static String sanitizeMessage(String message, String serverRoot, String disclaimer, boolean plainText) {
        Cleaner cleaner = new Cleaner(Safelist.relaxed().removeTags("img"));
        message = message.replaceAll("&(?=[A-Za-z][A-Za-z0-9]*=)", "&amp;");
        Element body = cleaner.clean(Jsoup.parseBodyFragment(message, serverRoot)).body();
        if (body.text().isBlank()) return "";

        if (disclaimer != null && !disclaimer.isBlank()) {
            Element footer = cleaner.clean(Jsoup.parseBodyFragment(disclaimer, serverRoot)).body();
            body.appendChildren(footer.childNodes());
        }
        if (plainText) {
            body.ownerDocument().outputSettings().prettyPrint(false);
            return SearchTools.htmlToPlain(body.html());
        }
        if (body.childrenSize() == 0) {
            String text = body.wholeText();
            if (!SendMail.isHtmlContent(text)) return text;
        }

        String html = body.html();
        return SendMail.isHtmlContent(html) ? html : "<div>" + html + "</div>";
    }
}
