/* global $ */
let activeDetail = null;

// The parent editor calls Ok() when its dialog is confirmed.
function Ok() {
    if (activeDetail) activeDetail.querySelector(".buy").click();
    return false;
}

$(() => {
    const catalog = document.querySelector(".catalog");
    const content = catalog.querySelector(".catalog-content");
    const search = catalog.querySelector("#search");
    const clear = catalog.querySelector(".clear-search");
    const select = catalog.querySelector(".mobile-view");
    const choices = [...catalog.querySelectorAll(".nav-choice")];
    const grid = content.querySelector(".card-grid");
    const cards = [...grid.children];
    const featuredSlot = content.querySelector(".featured-views");
    const featuredViews = new Map(Array.from(featuredSlot.querySelectorAll("template"), template =>
        [template.dataset.view, template.content.firstElementChild]));
    featuredSlot.replaceChildren();
    const picks = ["menuGallery", "cmp_video", "cmp_news", "app-map", "formsimple", "cmp_calendar"];
    const suggestions = [...new Set([...picks.map(key => cards.find(card => card.dataset.itemKey === key)).filter(Boolean), ...cards])];
    let view = "discover";
    let opener;
    let scrollTop = 0;

    function normalize(value) {
        return value.trim().normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
    }

    /**
     * Search temporarily replaces the selected category. The mobile placeholder uses an
     * empty value so installations can still define a category named "search".
     */
    function render() {
        const query = normalize(search.value);
        const discover = view === "discover" && !query;
        const selected = choices.find(button => button.dataset.view === view);
        const shelf = query ? null : featuredViews.get(view);
        const featured = new Set(Array.from(shelf?.querySelectorAll(".app-choice") || [], button => button.getAttribute("aria-controls")));
        const matching = discover ? suggestions : cards.filter(card => {
            if (query) return normalize(card.querySelector(".title").textContent).includes(query);
            return view === "all" || card.dataset.categories.split(" ").includes(view);
        });
        const remaining = matching.filter(card => !featured.has(card.getAttribute("aria-controls")));
        const visible = discover ? remaining.slice(0, 6) : remaining;

        // Keep keyboard and screen-reader order identical to the visible order.
        featuredSlot.replaceChildren(...(shelf ? [shelf] : []));
        grid.replaceChildren(...visible);
        for (const button of choices) button.setAttribute("aria-current", String(!query && button === selected));
        select.value = query ? "" : view;
        content.querySelector(".view-title").textContent = query ? catalog.dataset.resultsLabel : selected.textContent.trim();
        const count = content.querySelector(".result-count");
        count.hidden = discover;
        count.textContent = matching.length;
        content.querySelector(".catalog-kicker").hidden = !discover && !shelf;
        content.querySelector(".list-header").hidden = (!discover && !shelf) || !visible.length;
        content.querySelector(".see-all").hidden = !discover;
        content.querySelector(".empty-results").hidden = matching.length > 0;
        clear.hidden = !search.value;
        content.scrollTop = 0;
    }

    function navigate(id) {
        view = id;
        search.value = "";
        render();
    }

    for (const button of choices) button.addEventListener("click", () => navigate(button.dataset.view));
    select.addEventListener("change", () => navigate(select.value));
    content.querySelector(".see-all").addEventListener("click", () => {
        navigate("all");
        grid.querySelector("button")?.focus();
    });
    search.addEventListener("input", render);
    clear.addEventListener("click", () => {
        search.value = "";
        render();
        search.focus();
    });

    catalog.addEventListener("click", event => {
        const choice = event.target.closest(".app-choice");
        if (!choice) return;
        opener = choice;
        scrollTop = content.scrollTop;
        activeDetail = document.getElementById(choice.getAttribute("aria-controls"));
        catalog.hidden = true;
        $(activeDetail).show();
        const gallery = $(activeDetail).find(".gallery ul");
        if (gallery.children().length > 1 && !gallery.data("cycle.opts")) {
            const pager = $("<div>", { class: "cycle-pager" }).insertAfter(gallery);
            gallery.cycle({ pager, cleartypeNoBg: true, timeout: 0 });
        }
        activeDetail.querySelector(".button-back").focus();
    });

    $(".button-back").on("click", () => {
        $(activeDetail).hide();
        activeDetail = null;
        catalog.hidden = false;
        content.scrollTop = scrollTop;
        opener.focus({ preventScroll: true });
    });
    render();
});
