package sk.iway.iwcm.grideditor.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.apache.commons.codec.digest.DigestUtils;
import org.json.JSONException;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Comment;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.Selector;

import sk.iway.iwcm.Constants;

/** Prepares library sections for insertion and exposes only the editable copy inside PageBuilder columns. */
public final class PageBuilderBlockRenderer {
    public record TextSlot(String id, int section, int column, String element, String text) {}
    public record Block(String id, String html, Map<String, String> texts) {}
    private record EditableText(int section, int column, TextNode node) {
        TextSlot describe(String id) {
            return new TextSlot(id, section, column, node.parentNode().nodeName(), node.getWholeText().strip());
        }

        void replace(String value) {
            if (value == null || DIRECTIVE.matcher(value).find())
                throw new IllegalArgumentException("A text slot requires plain text without template directives.");
            String original = node.getWholeText();
            // Preserve spacing between inline elements while replacing their visible copy.
            if (!original.replace('\u00a0', ' ').isBlank()) {
                int start = original.length() - original.stripLeading().length();
                int end = original.stripTrailing().length();
                value = original.substring(0, start) + value.strip() + original.substring(end);
            }
            if (!value.isEmpty() && original.isEmpty() && node.nextSibling() instanceof Element caret && caret.is("br"))
                caret.remove();
            node.text(value);
        }
    }

    private static final Pattern DIRECTIVE = Pattern.compile("![a-zA-Z_][a-zA-Z_0-9]*(?:\\(|!)|\\$\\{|#\\{");
    private static final Pattern TEMPLATE_TEXT = Pattern.compile(
        "![a-zA-Z_][a-zA-Z_0-9]*(?:\\(.*?(?:\\)!|\\z)|!)|[$#]\\{[^}]*?(?:}|\\z)", Pattern.DOTALL);
    private static final Pattern INSTANCE_ID = Pattern.compile("__ID__", Pattern.CASE_INSENSITIVE);
    private static final Pattern WIDTH = Pattern.compile("(?:col-(?:(?:sm|md|lg|xl)-)?|pb-col-)([1-9][0-9]*)");
    private static final String PROTECTED = "script, style, template, noscript, textarea, pre, code, svg, math, ul.pb-autotabs, ul.pb-automenu, [data-iwcm-write], [contenteditable=false], [inert], [hidden], [aria-hidden=true]";

    private final String prefix = Constants.getString("pageBuilderPrefix", "pb");
    private final int maxWidth = Constants.getInt("bootstrapColumns", 12);
    private final Grid grid = Grid.configured();
    private final Map<String, EditableText> slots = new LinkedHashMap<>();
    private final Element body;
    private final String instance = "_" + UUID.randomUUID().toString().replace("-", "");

    private PageBuilderBlockRenderer(String id, String html, Map<String, String> templatePaths) {
        if (html == null || html.isBlank()) throw new IllegalArgumentException("The selected block is empty.");
        var doc = Jsoup.parseBodyFragment(INSTANCE_ID.matcher(html).replaceAll(instance));
        doc.outputSettings().prettyPrint(false);
        body = doc.body();
        if (body.childrenSize() == 0) throw new IllegalArgumentException("The block contains no sections.");
        String revision = DigestUtils.sha256Hex(id + "\n" + grid + "\n" + prefix + maxWidth + "\n" + html).substring(0, 12);
        int sectionIndex = 0;
        for (Node node : body.childNodes()) {
            if (node instanceof Comment || node instanceof TextNode text && text.isBlank()) continue;
            if (!(node instanceof Element section) || !section.is(grid.section()) || section.hasClass("pb-not-section"))
                throw new IllegalArgumentException("This block cannot be inserted at the page root.");
            sectionIndex++;
            int columnIndex = 0;
            for (Element column : section.select(grid.column())) {
                if (isEditableColumn(column, section)) collectColumn(column, sectionIndex, ++columnIndex, revision);
            }
            // Template-generated content stays opaque even when its markup contains text or columns.
            materialize(section, templatePaths);
            section.attr("data-pb-id", id);
        }
        if (body.selectFirst("ul.pb-automenu") != null)
            throw new IllegalArgumentException("Insert this automatic menu in the editor. Its links require all sections of the destination page.");
        removeDirectiveSlots();
    }

    /** Lists stable text-node identifiers for the current version of this library block. */
    public static List<TextSlot> describe(String id, String html, Map<String, String> templatePaths) {
        var block = new PageBuilderBlockRenderer(id, html, templatePaths);
        return block.slots.entrySet().stream().map(entry -> entry.getValue().describe(entry.getKey())).toList();
    }

    /** Creates an independent block instance. Replacement values are serialized as text by jsoup. */
    public static String render(String id, String html, Map<String, String> templatePaths, Map<String, String> texts) {
        return render(List.of(new Block(id, html, texts)), templatePaths);
    }

    /** Renders blocks in page order so each generated widget controls its own panels. */
    public static String render(List<Block> selections, Map<String, String> templatePaths) {
        var widgets = new PageBuilderWidgets();
        List<PageBuilderBlockRenderer> blocks = new ArrayList<>();
        for (Block selection : selections) {
            var block = new PageBuilderBlockRenderer(selection.id(), selection.html(), templatePaths);
            block.replaceTexts(selection.texts());
            widgets.reserveAuthoredIds(block.body);
            blocks.add(block);
        }
        StringBuilder html = new StringBuilder();
        for (var block : blocks) {
            widgets.prepare(block.body, block.instance, block.prefix);
            html.append(block.body.html());
        }
        return html.toString();
    }

    private void replaceTexts(Map<String, String> texts) {
        if (texts != null) texts.forEach((key, value) -> {
            EditableText slot = slots.get(key);
            if (slot == null) throw new IllegalArgumentException("Unknown text slot. Read the current block details again.");
            slot.replace(value);
        });
    }

    /** Mirrors the library picker's insertion-time transformations on trusted template attributes. */
    private void materialize(Element section, Map<String, String> templatePaths) {
        for (Element el : section.select("[data-iwcm-write]")) {
            if (el == section) continue;
            String value = el.attr("data-iwcm-write");
            String remove = el.attr("data-iwcm-remove");
            el.removeAttr("data-iwcm-write").removeAttr("data-iwcm-remove");
            el.html(value);
            if ("true".equals(remove) || "tag".equals(remove)) {
                el.unwrap();
            }
        }
        for (String attr : List.of("src", "href")) {
            String source = "data-th-" + attr;
            for (Element el : section.select("[" + source + "]")) {
                if (el == section) continue;
                String value = el.attr(source);
                for (var path : templatePaths.entrySet())
                    value = value.replace("${ninja.temp." + path.getKey() + "}", path.getValue());
                if (value.contains("${")) throw new IllegalArgumentException("The block requires an unsupported template path.");
                el.attr(attr, value).removeAttr(source);
            }
        }
        String toggle = "data-" + prefix + "-toggle";
        if (!"data-bs-toggle".equals(toggle))
            for (Element el : section.select("[" + toggle + "]")) el.attr("data-bs-toggle", el.attr(toggle)).removeAttr(toggle);
    }

    private boolean isEditableColumn(Element column, Element section) {
        if (!hasColumnWidth(column) || column.is(PROTECTED) || column.hasClass("pb-not-column") || column.hasClass(prefix + "-not-editable")) return false;
        Element row = column.parent().closest(grid.row());
        if (row == null || row == section) return false;
        Element container = row.parent().closest(grid.container());
        if (container == null || container == section || container.hasClass("pb-not-container")) return false;
        // A structural column may host recognized nested editable columns (tabs and accordions).
        for (Element el = column.parent(); el != null && el != body; el = el.parent()) {
            if (el.is(PROTECTED)) return false;
            if (el.hasClass(prefix + "-not-editable")) {
                if (!el.is(grid.column()) || !hasColumnWidth(el) || el.hasClass("pb-not-column")) return false;
                boolean nestedGrid = el.hasClass("pb-always-mark") && container.parents().contains(el);
                if (!nestedGrid && !column.hasClass(prefix + "-editable")) return false;
            }
            if (el == section) break;
        }
        return true;
    }

    private boolean hasColumnWidth(Element column) {
        for (String cls : column.classNames()) {
            if (cls.equals(prefix + "-col") || cls.equals(prefix + "-col-auto")) return true;
            var width = WIDTH.matcher(cls);
            if (width.matches() && width.group(1).length() < 10 && Integer.parseInt(width.group(1)) <= maxWidth) return true;
        }
        return false;
    }

    private void collectColumn(Element column, int sectionIndex, int columnIndex, String revision) {
        var wrappers = column.children().stream().filter(el -> el.is(grid.content())).toList();
        if (wrappers.isEmpty()) {
            // A composite column is layout. Only its inner columns get editors.
            if (column.select(grid.column()).stream().anyMatch(el -> el != column && hasColumnWidth(el))) return;
            wrappers = List.of(wrapChildren(column, "div").attr("class", grid.contentClasses()));
        }
        for (Element wrapper : wrappers) {
            if (wrapper.is(PROTECTED) || wrapper.hasClass(prefix + "-not-editable")) continue;
            if (wrapper.childNodes().stream().allMatch(TextNode.class::isInstance)) {
                wrapChildren(wrapper, "p");
            }
            for (Element placeholder : wrapper.select("p, h1, h2, h3, h4, h5, h6, li, a, figcaption, td, th")) {
                boolean caret = placeholder.childNodeSize() == 1 && placeholder.childNode(0) instanceof Element child && child.is("br");
                if ((placeholder.childNodeSize() == 0 || caret) && editableDescendant(placeholder, wrapper))
                    placeholder.prependChild(new TextNode(""));
            }
            // Keep the order seen by an editor, including runs on either side of an inline link.
            for (TextNode text : wrapper.nodeStream(TextNode.class).toList()) {
                Element el = (Element) text.parentNode();
                if (!editableDescendant(el, wrapper)) continue;
                if (!text.getWholeText().isEmpty() && text.isBlank() && el.childNodeSize() != 1) continue;
                slots.put(revision + "-" + (slots.size() + 1), new EditableText(sectionIndex, columnIndex, text));
            }
        }
    }

    private static Element wrapChildren(Element parent, String tag) {
        List<Node> children = parent.childNodes();
        return parent.appendElement(tag).appendChildren(children);
    }

    /** Match directives as serialized, including adjacent text nodes left by data-iwcm-remove="tag". */
    private void removeDirectiveSlots() {
        List<TextNode> nodes = body.nodeStream(TextNode.class).toList();
        StringBuilder text = new StringBuilder();
        for (TextNode node : nodes) {
            // Markup breaks a directive name, but can occur inside its arguments.
            if (!(node.previousSibling() instanceof TextNode)) text.append('\0');
            text.append(node.getWholeText());
        }
        var matches = TEMPLATE_TEXT.matcher(text);
        boolean hasMatch = matches.find();
        int offset = 0;
        Set<TextNode> directiveText = new HashSet<>();
        for (TextNode node : nodes) {
            if (!(node.previousSibling() instanceof TextNode)) offset++;
            String value = node.getWholeText();
            int end = offset + value.length();
            while (hasMatch && matches.end() <= offset) hasMatch = matches.find();
            if (hasMatch && matches.start() < end || value.contains(instance)) directiveText.add(node);
            offset = end;
        }
        slots.values().removeIf(slot -> directiveText.contains(slot.node()));
    }

    private boolean editableDescendant(Element element, Element wrapper) {
        for (Element el = element; el != null; el = el.parent()) {
            if (el.is(PROTECTED) || el.hasClass(prefix + "-not-editable")) return false;
            if (el == wrapper) return true;
            if (el.is(grid.column()) || el.is(grid.row()) || el.is(grid.container()) || el.is(grid.section())) return false;
        }
        return false;
    }

    private record Grid(String section, String container, String row, String column, String content) {
        static Grid configured() {
            try {
                var legacy = new JSONObject("{" + Constants.getString("pageBuilderGrid", "") + "}");
                return new Grid(selector(legacy, "section", "Section"), selector(legacy, "container", "Container"),
                    selector(legacy, "row", "Row"), selector(legacy, "column", "Column"),
                    legacy.optString("column_content", "div.column-content"));
            } catch (JSONException | Selector.SelectorParseException ex) {
                throw new IllegalArgumentException("The configured PageBuilder grid requires browser-only settings.", ex);
            }
        }

        private static String selector(JSONObject legacy, String key, String config) {
            String value = legacy.optString(key, Constants.getString("pageBuilderGrid" + config + "Selector"));
            Selector.evaluatorOf(value);
            return value;
        }

        String contentClasses() {
            if (!content.matches("(?:div)?(?:\\.[\\w-]+)+"))
                throw new IllegalArgumentException("The column-content wrapper cannot be constructed from its selector.");
            return content.substring(content.indexOf('.') + 1).replace('.', ' ');
        }
    }
}
