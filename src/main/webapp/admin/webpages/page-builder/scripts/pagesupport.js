//Pomocne funkcie pre PB
//autogenerovanie tabov a accordionov

$(document).ready(function () {
    //console.log("pagesupport.js loaded, window=", window.location.href);

    pbAutotabs();
    pbAutoAcoordion();
    pbAutoMenu();

    var events = ["WJ.PageBuilder.loaded", "WJ.PageBuilder.gridChanged", "WJ.PageBuilder.newElementAdded", "WJ.PageBuilder.elementDuplicated", "WJ.PageBuilder.elementMoved", "WJ.PageBuilder.elementRemoved", "WJ.PageBuilder.styleChange"];
    events.forEach(function (event) {
        window.addEventListener(event, function (e) {
            //console.log(event);
            pbAutotabs();
            pbAutoAcoordion();
            pbAutoMenu();
        });
    });

    window.setInterval(function () {
        pbAutotabs();
        pbAutoMenu();
    }, 5000);
});

function pbAutotabs() {
    if ($("body").hasClass("is-view-mode")) return;
    var linkIds = new Set();
    $("ul.pb-autotabs").each(function () {
        pbGenerateTabs($(this), linkIds);
    });
}

function pbGenerateTabs(tabNav, linkIds) {
    if (!(linkIds instanceof Set)) linkIds = new Set();
    var previousLinks = tabNav.find('li > a').map(function () {
        var oldId = this.id;
        return { oldId, id: oldId && pbSetWidgetId(this, oldId, linkIds), target: this.getAttribute('href') };
    }).get();
    tabNav.empty();
    var tabPanes = tabNav.parent().find(".tab-pane");
    if (tabPanes.length == 0) tabPanes = tabNav.parent().parent().find(".tab-pane");
    tabPanes.filter(".active").slice(1).removeClass("active show");
    tabPanes.each(function (index) {
        var pane = $(this);
        var oldPaneId = this.id;
        var title = pane.attr("title") || pane.find("div.pb-tab-title h3,div.pb-tab-title p").text() || "Tab " + index;
        var preferredId = window.parent.WJ.fixFileName(pane.attr("data-title") || title);
        var id = pbSetWidgetId(this, preferredId);
        if (id !== preferredId) pane.attr("data-title", id);

        var item = $("<li>").addClass("nav-item");
        var link = $("<a>").addClass("nav-link").attr({
            "data-toggle": "tab", "data-bs-toggle": "tab", role: "tab", href: "#" + id
        }).text(title).appendTo(item);
        var labels = (pane.attr('aria-labelledby') || '').split(/\s+/);
        var previous = previousLinks.find(anchor => oldPaneId && anchor.target === '#' + oldPaneId)
            || previousLinks.find(anchor => anchor.oldId && labels.includes(anchor.oldId));
        if (!previous && (!oldPaneId || previousLinks[index]?.target === '#')) previous = previousLinks[index];
        if (previous?.id) {
            // Duplicating only a pane leaves its original navigation link outside the copy.
            var linkId = previous.id;
            if (oldPaneId && previous.target?.startsWith('#') && previous.target.length > 1 && previous.target !== '#' + oldPaneId) {
                linkId = pbSetWidgetId(link[0], linkId, linkIds);
            }
            link.attr('id', linkId);
            if (previous.oldId !== linkId && labels.includes(previous.oldId)) {
                pane.attr('aria-labelledby', labels.map(label => label === previous.oldId ? linkId : label).join(' '));
            }
        }

        if (pane.hasClass("active")) {
            item.addClass("active");
            link.addClass("active show");
        }
        tabNav.append(item);
    });
}

// A previously saved copy can have the same IDs as the original widget.
function pbSetWidgetId(element, preferred, reserved) {
    var id = preferred;
    var suffix = 1;
    var owner = document.getElementById(id);
    while ((owner && owner !== element) || reserved?.has(id)) {
        id = preferred + "-" + suffix++;
        owner = document.getElementById(id);
    }
    if (element && element.id !== id) element.id = id;
    reserved?.add(id);
    return id;
}

function pbAutoAcoordion() {
    $("div.pb-autoaccordion").each(function (index) {
        var oldId = this.id;
        var id = pbSetWidgetId(this, oldId || "autoaccordion-" + index);
        pbGenerateAccordion(id, oldId);
    });
}

function pbGenerateAccordion(accordionId, oldAccordionId) {
    var accordion = $(document.getElementById(accordionId));
    //console.log("accordion=", accordion);

    var cards = accordion.find("div.card, div.md-accordion-item, div.accordion-item");
    //console.log("cards=", cards);
    cards.each(function (index) {
        var card = $(this);
        //console.log("card=", card);
        var header = card.find("div.card-header, div.md-accordion-header, div.accordion-header").first();
        var collapse = card.find("div.collapse").first();
        var oldHeaderId = header.attr("id");
        var id = pbSetWidgetId(header[0], oldHeaderId || accordionId + "-" + index);
        var collapseId = pbSetWidgetId(collapse[0], collapse.attr("id") || "collapse-" + id);
        header.find(".accordion-button, .accordionLink").attr({
            "data-target": "#" + collapseId,
            "data-bs-target": "#" + collapseId,
            "aria-controls": collapseId
        });

        collapse.attr("data-parent", "#" + accordionId);
        if (oldAccordionId && oldAccordionId !== accordionId && collapse.attr("data-bs-parent") === "#" + oldAccordionId) {
            collapse.attr("data-bs-parent", "#" + accordionId);
        }
        if (oldHeaderId && oldHeaderId !== id && collapse.attr("aria-labelledby")) {
            var labels = collapse.attr("aria-labelledby").split(/\s+/);
            collapse.attr("aria-labelledby", labels.map(label => label === oldHeaderId ? id : label).join(" "));
        }
    });
}

/**
 * Niektore bloky musia mat nastaveny active, ak sa zmaze, pokazi sa vizual
 */
function pbSetActiveOnRemove(detail) {
    //console.log("pbSetActiveOnRemove, detail=", detail);
    $("div.carousel div.carousel-inner").each(function (index) {
        var carrousel = $(this);
        var items = carrousel.find("div.carousel-item.active");
        //console.log("items=", items);
        if (items.length == 0) {
            items = carrousel.find("div.carousel-item");
            //console.log("items2=", items);
            if (items.length > 0) {
                $(items[0]).addClass("active");
            }
        }
    });
    $("ul.pb-autotabs").each(function (index) {
        var tabs = $(this);
        var items = tabs.find(".nav-item.active");
        if (items.length == 0) {
            items = tabs.find(".nav-item");
            if (items.length > 0) {
                $("#" + tabs.attr("id") + "-0").addClass("active").addClass("show");
            } else if (items.length == 0) {
                //pridaj tlacidlo na pridanie tabu
                var pb = window.pageBuilder;
                var tabContent = tabs.parents(".container").find(".tab-content");
                if (tabContent.find("." + pb.tag.empty_placeholder).length == 0) {
                    tabContent.append(pb.build_aside(pb.tag.empty_placeholder, pb.build_button(pb.tag.empty_placeholder_button)));
                }
            }
        }
    });
    $("div.pb-autoaccordion").each(function (index) {
        var accordion = $(this);
        var items = accordion.find("div.card, div.md-accordion-item, div.accordion-item");
        if (items.length == 0) {
            //pridaj tlacidlo na pridanie tabu
            var pb = window.pageBuilder;
            if (accordion.find("." + pb.tag.empty_placeholder).length == 0) {
                accordion.append(pb.build_aside(pb.tag.empty_placeholder, pb.build_button(pb.tag.empty_placeholder_button)));
            }
        }
    });
}

/**
 * update bootstrap menu ul.pb-automenu from section h1/.section-title/section.title
 */
function pbAutoMenu() {
    var menu = $("ul.pb-automenu");
    //console.log("menu=", menu);
    if (menu.length == 0) return;
    var sections = $("section");
    if (sections.length == 0) return;
    menu.html("");
    sections.each(function (index) {
        var section = $(this);
        if (section.hasClass("pb-not-automenu")) return;

        var title = section.find(".section-title").first().text() || section.find("h1").first().text() || section.attr("title");
        if (!title) return;
        var id = section.attr("id");
        if (!id) {
            id = "section-" + index;
            section.attr("id", id);
        }
        var li = $("<li>").addClass("nav-item").append(
            $("<a>").addClass("nav-link").attr("href", "#" + id).text(title)
        );
        menu.append(li);
    });
}
