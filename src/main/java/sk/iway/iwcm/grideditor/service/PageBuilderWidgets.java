package sk.iway.iwcm.grideditor.service;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

/** Performs the block-local widget setup that pagesupport.js normally runs after picker insertion. */
final class PageBuilderWidgets {
    private final Set<String> usedIds = new HashSet<>();
    private final Set<String> authoredIds = new HashSet<>();
    private final Map<String, String> renamed = new HashMap<>();
    private String selectorIdAttribute;

    /** A collision suffix must leave room for authored anchors in every selected block. */
    void reserveAuthoredIds(Element body) {
        authoredIds.addAll(body.select("[id]").eachAttr("id"));
        for (String title : body.select(".tab-pane[data-title]").eachAttr("data-title")) authoredIds.add(tabId(title));
    }

    void prepare(Element body, String instance, String prefix) {
        selectorIdAttribute = "data-" + prefix + "-selector-id";
        for (Element element : body.select("[id]")) {
            String original = element.id();
            if (original.isEmpty()) continue;
            String id = assignId(element, original, true);
            if (!id.equals(original) && element.hasClass("tab-pane") && original.equals(tabId(element.attr("data-title"))))
                element.attr("data-title", id);
        }
        updateReferences(body);
        int index = 0;
        for (Element accordion : body.select("div.pb-autoaccordion")) {
            prepareAccordion(accordion, "pb-accordion" + instance + "-" + ++index);
        }
        for (Element nav : body.select("ul.pb-autotabs")) prepareTabs(nav, "pb-tab" + instance + "-" + ++index);
        updateReferences(body);
    }

    private void prepareAccordion(Element accordion, String fallbackId) {
        String id = existingOrGeneratedId(accordion, fallbackId);
        int index = 0;
        for (Element card : accordion.select("div.card, div.md-accordion-item, div.accordion-item")) {
            if (card.closest("div.pb-autoaccordion") != accordion) continue;
            Element header = card.selectFirst("div.card-header, div.md-accordion-header, div.accordion-header");
            Element collapse = card.selectFirst("div.collapse");
            if (header == null || collapse == null) continue;
            String headerId = existingOrGeneratedId(header, id + "-" + index);
            String panelId = existingOrGeneratedId(collapse, "collapse-" + headerId);
            header.select(".accordion-button, .accordionLink").attr("data-target", "#" + panelId)
                .attr("data-bs-target", "#" + panelId).attr("aria-controls", panelId);
            collapse.attr("data-parent", "#" + id);
            index++;
        }
    }

    private void prepareTabs(Element nav, String groupId) {
        Element parent = nav.parent();
        Elements panes = parent.select(".tab-pane");
        if (panes.isEmpty() && parent.parent() != null && !parent.parent().is("body"))
            panes = parent.parent().select(".tab-pane");
        if (panes.isEmpty()) throw new IllegalArgumentException("The tab panes must be part of the selected library block.");
        Elements previousLinks = nav.select("li > a");
        nav.empty();
        boolean hasActive = false;
        int paneIndex = 0;
        for (Element pane : panes) {
            String title = pane.attr("title");
            if (title.isEmpty()) title = pane.select("div.pb-tab-title h3, div.pb-tab-title p")
                .stream().map(Element::wholeText).collect(Collectors.joining());
            if (title.isEmpty()) title = "Tab " + paneIndex;
            String anchor = pane.attr("data-title");
            if (anchor.isEmpty()) anchor = pane.id().isEmpty() ? groupId + "-" + paneIndex : pane.id();
            String preferred = tabId(anchor);
            if (preferred.isEmpty()) throw new IllegalArgumentException("A tab pane has no usable anchor.");
            String id = preferred.equals(pane.id()) ? preferred : assignId(pane, preferred, !pane.attr("data-title").isEmpty());
            renamed.putIfAbsent(preferred, id);
            if (pane.attr("data-title").isEmpty() || !preferred.equals(id)) pane.attr("data-title", id);
            Element item = nav.appendElement("li").addClass("nav-item");
            Element link = item.appendElement("a").addClass("nav-link").attr("data-toggle", "tab")
                .attr("data-bs-toggle", "tab").attr("role", "tab").attr("href", "#" + id).text(title);
            if (paneIndex < previousLinks.size() && !previousLinks.get(paneIndex).id().isEmpty())
                link.attr("id", previousLinks.get(paneIndex).id());
            if (pane.hasClass("active")) {
                if (hasActive) pane.removeClass("active").removeClass("show");
                else {
                    item.addClass("active");
                    link.addClass("active").addClass("show");
                    hasActive = true;
                }
            }
            paneIndex++;
        }
    }

    private String existingOrGeneratedId(Element element, String fallbackId) {
        return element.id().isEmpty() ? assignId(element, fallbackId, false) : element.id();
    }

    private String assignId(Element element, String preferred, boolean authored) {
        String id = preferred;
        if (usedIds.contains(id) || (!authored && authoredIds.contains(id))) {
            int suffix = 1;
            do {
                id = preferred + "-" + suffix++;
            } while (authoredIds.contains(id) || usedIds.contains(id));
        }
        usedIds.add(id);
        if (!element.id().isEmpty()) renamed.putIfAbsent(element.id(), id);
        if (!element.id().equals(id) && element.hasAttr(selectorIdAttribute)) element.attr(selectorIdAttribute, id);
        element.attr("id", id);
        return id;
    }

    /** Keep this block's fragment links and accessible names attached to its own widget. */
    private void updateReferences(Element body) {
        renamed.entrySet().removeIf(entry -> entry.getKey().equals(entry.getValue()));
        if (renamed.isEmpty()) return;
        for (Element el : body.getAllElements()) {
            for (String attr : List.of("href", "xlink:href", "data-target", "data-bs-target", "data-parent", "data-bs-parent")) {
                String value = el.attr(attr);
                if (value.startsWith("#") && renamed.containsKey(value.substring(1)))
                    el.attr(attr, "#" + renamed.get(value.substring(1)));
            }
            for (String attr : List.of("for", "aria-labelledby", "aria-describedby", "aria-controls", "aria-owns", "headers")) {
                if (!el.hasAttr(attr)) continue;
                String[] ids = el.attr(attr).split("\\s+");
                boolean changed = false;
                for (int i = 0; i < ids.length; i++) {
                    if (renamed.containsKey(ids[i])) {
                        ids[i] = renamed.get(ids[i]);
                        changed = true;
                    }
                }
                if (changed) el.attr(attr, String.join(" ", ids));
            }
        }
        renamed.clear();
    }

    /** Matches WJ.fixFileName, which the editor uses to regenerate links from data-title. */
    private static String tabId(String title) {
        String id = Normalizer.normalize(title.replace("&", ""), Normalizer.Form.NFD)
            .replaceAll("[\\u0300-\\u036f]", "").replaceAll("[^a-zA-Z0-9._-]+", "-")
            .replaceAll("(_-_)+|(-_-)+|(-_)+|(_-)+", "-").replaceAll("-+", "-").replaceAll("_+", "_");
        if (id.length() > 1 && (id.endsWith("-") || id.endsWith("_"))) id = id.substring(0, id.length() - 1);
        return id.toLowerCase(Locale.ROOT);
    }
}
