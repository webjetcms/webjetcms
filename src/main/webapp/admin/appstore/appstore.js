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
    const picks = new Set(catalog.dataset.discoverApps.split(",").map(key => key.trim()).filter(Boolean));
    const suggestions = [...picks].flatMap(key => cards.filter(card => card.dataset.itemKey === key));
    let view = "discover";
    let opener;
    let scrollTop = 0;

    const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)");
    const canAnimate = () => !reducedMotion.matches && typeof catalog.animate === "function";
    const animations = new Set();
    const glide = "cubic-bezier(.32,.04,.14,1)";

    function stopMotion() {
        catalog.classList.remove("switching-category");
        for (const animation of animations) animation.cancel();
        animations.clear();
        document.querySelector(".app-flight")?.remove();
    }

    function animate(element, frames, duration, delay = 0, easing = "cubic-bezier(.2,.82,.22,1)") {
        const animation = element.animate(frames, { duration, delay, easing, fill: "backwards" });
        animations.add(animation);
        animation.onfinish = () => animations.delete(animation);
        return animation;
    }

    function enter(element, x, y, duration, delay, scale = 1) {
        if (!element) return;
        animate(element, [
            { opacity: 0, transform: `translate(${x}px, ${y}px) scale(${scale})` },
            { opacity: 1, transform: "none" }
        ], duration, delay);
    }

    function showCategory(previous, selected) {
        const direction = choices.indexOf(selected) > choices.indexOf(previous) ? 1 : -1;
        if (previous && selected.offsetWidth) {
            const distance = previous.offsetTop - selected.offsetTop;
            catalog.classList.add("switching-category");
            selected.style.setProperty("--indicator-offset", distance + "px");
            selected.style.setProperty("--indicator-stretch", 1 + Math.min(.38, Math.abs(distance) / 300));
            animate(selected.querySelector(".ti"), [{ scale: ".86" }, { scale: "1.17" }, { scale: "1" }], 260, 0, glide);
        }

        // Measure the visible rows before starting any transforms. Bound the total stagger
        // even in the full catalog, so the last row is usable as quickly as the first.
        const items = [...content.querySelectorAll(".promoApp, .list-header, .menu-app")].filter(item => {
            const box = item.getBoundingClientRect();
            return box.width && box.top < window.innerHeight && box.left < window.innerWidth;
        });
        enter(content.querySelector("h1"), 0, direction * 17, 212, 0);
        animate(content.querySelector(".result-count"), [{ scale: ".6" }, { scale: "1.1" }, { scale: "1" }], 206, 80);
        items.forEach((item, index) => {
            const delay = 25 + Math.min(index * 13, 78);
            if (item.matches(".promoApp")) {
                enter(item, 0, direction * 23, 265, delay, .965);
                const cover = item.querySelector(".cover-art");
                if (cover) animate(cover, [{ scale: "1.11" }, { scale: "1" }], 306, delay);
                enter(item.querySelector(".poster-copy"), 0, 12, 208, delay + 64);
            } else {
                enter(item, 14, direction * 8, 200, delay, .99);
            }
        });
    }

    // Measure both endpoints while their respective view is visible. The floating
    // element is purely visual; focus and all actions belong to the destination.
    function cardGeometry() {
        const tile = opener.querySelector(".icon-tile");
        const image = opener.querySelector(".cover-art:not(.block-photo) img");
        const bounds = (tile || opener).getBoundingClientRect();
        if (!image?.naturalWidth || opener.closest(".framed-preview, .copper")) return { bounds };

        // Reconstruct the object-fit: cover crop, including the zoom on gallery and video.
        const box = image.getBoundingClientRect();
        const scale = Math.max(box.width / image.naturalWidth, box.height / image.naturalHeight);
        const width = image.naturalWidth * scale;
        const height = image.naturalHeight * scale;
        const [left, top] = getComputedStyle(image).objectPosition.split(" ").map(parseFloat);
        return {
            bounds, image, width, height,
            x: box.x + (box.width - width) * left / 100,
            y: box.y + (box.height - height) * top / 100
        };
    }

    function detailGeometry() {
        const image = activeDetail.querySelector(".gallery li:first-child img");
        const preview = image?.getBoundingClientRect();
        const bottom = image?.closest("ul").getBoundingClientRect().bottom;
        return { image, preview, bottom };
    }

    function moveArtwork(card, detail, returning) {
        const { bounds, image } = card;
        const { preview } = detail;
        // Only a full-size cover shared with the gallery travels between views.
        if (!image || !preview?.width || !preview.height || !bounds.width || image.src !== detail.image.src) {
            if (!returning) enter(activeDetail.querySelector(".gallery"), 0, 24, 225, 96);
            return;
        }

        const flight = document.createElement("span");
        flight.className = "app-flight";
        flight.setAttribute("aria-hidden", "true");
        flight.style.width = preview.width + "px";
        flight.style.height = preview.height + "px";
        flight.append(image.cloneNode());

        // Animate the crop separately from the scale to avoid stretching the photo.
        const ratio = card.width / preview.width;
        const inset = [
            bounds.top - card.y, card.x + card.width - bounds.right,
            card.y + card.height - bounds.bottom, bounds.left - card.x
        ].map(px => Math.max(0, px / ratio) + "px").join(" ");
        const small = { transform: `translate(${card.x}px, ${card.y}px) scale(${ratio})`, clipPath: `inset(${inset} round 10px)` };
        const clipped = Math.max(0, preview.bottom - detail.bottom);
        const large = { transform: `translate(${preview.x}px, ${preview.y}px) scale(1)`, clipPath: `inset(0px 0px ${clipped}px 0px round 0px)` };
        const destination = returning ? opener.closest(".promoApp") : detail.image.closest(".gallery");

        // Keep the final position while the last few frames fade out.
        Object.assign(flight.style, returning ? small : large);
        flight.style.opacity = "0";
        document.body.append(flight);
        animate(flight, returning ? [large, small] : [small, large], 325, 0, glide);
        animate(flight, [{ opacity: 1 }, { opacity: 0 }], 72, 270).addEventListener("finish", () => flight.remove());
        if (destination) animate(destination, [{ opacity: 0 }, { opacity: 1 }], 75, 265);
    }

    window.addEventListener("resize", stopMotion);
    reducedMotion.addEventListener("change", stopMotion);

    function normalize(value) {
        return value.trim().normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
    }

    /**
     * Search temporarily replaces the selected category. The mobile placeholder uses an
     * empty value so installations can still define a category named "search".
     */
    function render() {
        stopMotion();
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
        content.querySelector(".list-header").hidden = !discover && (!shelf || !visible.length);
        content.querySelector(".list-header h2").hidden = !visible.length;
        content.querySelector(".see-all").hidden = !discover;
        content.querySelector(".empty-results").hidden = discover || matching.length > 0;
        clear.hidden = !search.value;
        content.scrollTop = 0;
        return selected;
    }

    function navigate(id) {
        const previous = catalog.querySelector('.nav-choice[aria-current="true"]');
        view = id;
        search.value = "";
        const selected = render();
        if (canAnimate() && selected !== previous) showCategory(previous, selected);
    }

    for (const button of choices) button.addEventListener("click", () => navigate(button.dataset.view));
    select.addEventListener("change", () => navigate(select.value));
    content.querySelector(".see-all").addEventListener("click", () => {
        navigate("all");
        grid.querySelector("button")?.focus();
    });
    search.addEventListener("input", render);
    clear.addEventListener("click", () => {
        navigate(view);
        search.focus();
    });

    catalog.addEventListener("click", event => {
        const choice = event.target.closest(".app-choice");
        if (!choice) return;
        stopMotion();
        opener = choice;
        const card = canAnimate() && cardGeometry();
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
        if (card) {
            moveArtwork(card, detailGeometry(), false);
            enter(activeDetail.querySelector(".button-back"), -24, 0, 225, 0);
            enter(activeDetail.querySelector(".app-name"), 0, 16, 225, 45);
            enter(activeDetail.querySelector(".app-buy"), 18, 0, 225, 68);
            enter(activeDetail.querySelector(".description").parentElement, 0, 18, 225, 105);
        }
    });

    $(".store").on("click", "button[data-help-link]", function () {
        const path = this.dataset.helpLink;
        if (window.top.WJ?.showHelpWindow) {
            window.top.WJ.showHelpWindow(path);
        } else {
            // The standalone catalog does not load the administration shell.
            const base = this.closest(".store").dataset.helpBase;
            window.open(base + path.trim().replace(/^\/+/, ""), "_blank", "noopener");
        }
    });

    $(".button-back").on("click", () => {
        stopMotion();
        const detail = canAnimate() && detailGeometry();
        $(activeDetail).hide();
        activeDetail = null;
        catalog.hidden = false;
        content.scrollTop = scrollTop;
        opener.focus({ preventScroll: true });
        if (detail) {
            const card = cardGeometry();
            moveArtwork(card, detail, true);
            const { x, y, width, height } = card.bounds;
            const transformOrigin = `${x + width / 2}px ${y + height / 2}px`;
            animate(catalog, [
                { opacity: 0, transform: "scale(.955)", transformOrigin },
                { opacity: 1, transform: "scale(1)", transformOrigin }
            ], 315);
            animate(opener, [{ boxShadow: "inset 0 0 0 2px #0063fb48" }, { boxShadow: "inset 0 0 0 2px transparent" }], 165, 185);
        }
    });
    render();
});
