const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const { chromium } = require("playwright");
const { PNG } = require("pngjs");

const adminPath = path.resolve(__dirname, "../../../main/webapp/apps/stat/admin");

test("container groups restore their offset at the representative viewport and hide mismatched maps", {timeout: 60000}, async t => {
    const browser = await chromium.launch({headless: true, ignoreDefaultArgs: ["--hide-scrollbars"]});
    t.after(() => browser.close());
    const page = await browser.newPage({locale: "en-US", viewport: {width: 1024, height: 1000}});
    await page.addInitScript(() => { window.userLng = "sk"; });
    page.setDefaultTimeout(10000);
    const markup = fs.readFileSync(path.join(adminPath, "heat-map-details.html"), "utf8").split('<section id="heatMapViewer"')[1];
    const texts = {loading: "Loading", error: "Error", previewError: "Preview error", clicks: "Clicks",
        areaLoading: "Counting", areaResult: "Area: {clicks} of {total} clicks · {percent}%", version: "Version", versionA: "Version A", versionB: "Version B",
        container: "Container", window: "Window", containerMissing: "Missing container {width} px",
        empty: "No clicks", emptyWidth: "No clicks at this width", hotspot: "Hotspot {rank}", hotspotsLoading: "Loading hotspots",
        hotspotsError: "Hotspot error", hotspotsTop: "Top {count}: {clicks} clicks · {percent}%",
        hotspotsOther: "Other: {clicks} clicks · {percent}%", hotspotResult: "{name}: {clicks} of {total} clicks · {percent}%"};
    let versions = [];
    let matching = true;
    let templateSelector = "";
    let sizing = "max-width:1140px;width:100%";
    const tiles = [];
    const hotspotRequests = [];
    const externalScripts = [];
    const previewPolicy = "sandbox allow-same-origin allow-scripts; script-src 'self' 'unsafe-inline'";
    let requireNonce = false;
    let hotspotFailure = false;
    let emptyReport = false;
    await page.route("**/*", async route => {
        const url = new URL(route.request().url());
        if (url.pathname === "/jquery.js") return route.fulfill({contentType: "text/javascript", body: fs.readFileSync(require.resolve("jquery/dist/jquery.min.js"), "utf8")});
        if (url.pathname === "/components/stat/heat-map-layout.js") return route.fulfill({contentType: "text/javascript",
            body: fs.readFileSync(path.join(adminPath, "../../../components/stat/heat-map-layout.js"), "utf8")});
        if (/\/heat-map-(viewer|area|hotspots)\.js$/.test(url.pathname)) return route.fulfill({contentType: "text/javascript", body: fs.readFileSync(path.join(adminPath, path.basename(url.pathname)), "utf8")});
        if (url.pathname.endsWith("heat-map.css")) return route.fulfill({contentType: "text/css", body: fs.readFileSync(path.join(adminPath, "heat-map.css"), "utf8")});
        if (url.pathname.endsWith("/widths")) return route.fulfill({json: emptyReport ? [] : [
            {width: 1140, mode: "CONTAINER", clicks: 32, previewWidth: 1369},
            {width: 1140, mode: "DOCUMENT", clicks: 2, previewWidth: 1140}]});
        if (url.pathname.endsWith("/metadata")) return route.fulfill({json: {title: "Preview", source: "current", tileSize: 1024, clicks: 32, versions,
            previewWidth: url.searchParams.get("mode") === "CONTAINER" ? 1369 : 1140, containerSelector: ".container"}});
        if (url.pathname.endsWith("/area")) return route.fulfill({json: {clicks: 4, totalClicks: 32}});
        if (url.pathname.endsWith("/hotspots")) {
            hotspotRequests.push(url);
            if (hotspotFailure) return route.fulfill({status: 500, body: "autotest error"});
            return route.fulfill({json: {totalClicks: 32, hotspots: [
                {x1: 980, y1: 280, x2: 1100, y2: 400, x: 1040, y: 350, clicks: 20},
                {x1: 440, y1: 2240, x2: 560, y2: 2360, x: 487, y: 2300, clicks: 8}
            ]}});
        }
        if (url.hostname === "cdn.example") {
            externalScripts.push(url.href);
            return route.fulfill({contentType: "text/javascript", body: 'document.getElementById("article").textContent = "External script ran";'});
        }
        if (url.pathname === "/templates/page.js") return route.fulfill({contentType: "text/javascript",
            body: 'document.querySelector("header").classList.add("aos-animate");'});
        if (url.pathname.endsWith("/html/preview")) return route.fulfill({contentType: "text/html",
            headers: {"Content-Security-Policy": requireNonce ? "script-src 'nonce-site', " + previewPolicy : previewPolicy},
            body:
            '<!doctype html><meta name="webjet-heatmap-preview" content="11" data-container-selector="' + templateSelector + '"><style>html{scrollbar-width:none}body{margin:0;background:white}header,nav{top:0;height:64px;background:white}'
            + 'header:not(.aos-animate){opacity:0}header{position:fixed;left:20%;width:20%}nav{position:sticky;margin-left:60%;width:20%}#article{' + sizing + ';margin:auto;height:3000px}</style>'
            + '<header></header><nav></nav><div id="article" class="' + (matching ? "container" : "changed") + '">Content</div>'
            + '<script nonce="site" src="/templates/page.js"></script><script nonce="site" src="https://cdn.example/third-party.js"></script>'
            + '<script>document.getElementById("article").textContent = "Inline script ran";</script>'});
        if (url.pathname.endsWith("/binary/tile")) {
            tiles.push(url);
            return route.fulfill({contentType: "image/svg+xml", body: '<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024"><rect width="100%" height="100%" fill="red"/></svg>'});
        }
        return route.fulfill({contentType: "text/html", body: '<!doctype html><meta charset="UTF-8"><style>.d-none{display:none!important}</style><link rel="stylesheet" href="/apps/stat/admin/heat-map.css"><section id="heatMapViewer"'
            + markup + '<script src="/jquery.js"></script><script>$.fn.tooltip=function(){return this;};window.WJ={initTooltip(){},formatDateTimeSeconds(value){return String(value);}};</script>'
            + '<script type="module">import {HeatMapViewer} from "/apps/stat/admin/heat-map-viewer.js";new HeatMapViewer(document.getElementById("heatMapViewer"),'
            + JSON.stringify(texts) + ').init();</script>'});
    });
    await page.goto("https://heatmap.test/view?docId=11");
    await page.locator("#heatMapTiles img").first().waitFor();
    assert.deepEqual(await page.locator("#heatMapWidth option").allTextContents(), [
        "Container 1140 px · Clicks: 32", "Window 1140 px · Clicks: 2"]);
    const frame = page.frames().find(item => item.url().includes("/html/preview"));
    const previewUrl = frame.url();
    async function checkPreviewScripts(context) {
        assert.equal(await context.locator("header").evaluate(el => getComputedStyle(el).opacity), "1",
            "The local template script reveals the header");
        assert.deepEqual(externalScripts, [], "Third-party scripts must not be fetched");
        assert.equal(await context.locator("#article").textContent(), requireNonce ? "Content" : "Inline script ran",
            "Inline scripts run unless the site's own policy requires a nonce");
    }
    await checkPreviewScripts(frame);
    assert.equal(await page.locator("#heatMapVersion").isVisible(), false);
    assert.equal(await frame.evaluate(() => innerWidth), 1369);
    assert.equal(await page.locator("#heatMapTiles").evaluate(el => el.style.transform), "translate(114.5px, 0px)");
    assert.ok(tiles.every(url => url.searchParams.get("mode") === "CONTAINER" && url.searchParams.get("width") === "1140"));
    await t.test("hotspot shares follow the administration language even in an English browser", async () => {
        await page.locator("#heatMapHotspotTop").waitFor();
        assert.equal(await page.locator("#heatMapHotspotTop").textContent(), "Top 2: 28 clicks · 87,5%");
        assert.equal(await page.locator("#heatMapHotspotOther").textContent(), "Other: 4 clicks · 12,5%");
    });
    await t.test("ranked rows select and scroll to recorded regions without changing the source width", async () => {
        const rows = page.locator("#heatMapHotspotList button");
        await rows.nth(1).waitFor();
        await rows.nth(1).focus();
        await page.keyboard.press("Enter");
        await page.waitForFunction(() => document.getElementById("heatMapFrame").contentWindow.scrollY > 1000);
        assert.equal(await rows.nth(1).getAttribute("aria-pressed"), "true");
        assert.equal(await page.locator("#heatMapHotspotResult").textContent(), "Hotspot 2: 8 of 32 clicks · 25%");
        assert.equal(await page.locator("#heatMapHotspotBox").evaluate(el => el.style.left), "554.5px");
        await page.selectOption("#heatMapScale", "0.5");
        await page.waitForFunction(() => document.querySelector('#heatMapHotspotMarkers button[aria-pressed="true"]').style.width === "56px");
        const marker = page.locator('#heatMapHotspotMarkers button[aria-pressed="true"]');
        assert.equal(Math.round((await marker.boundingBox()).width), 28);
        assert.equal(await frame.evaluate(() => innerWidth), 1369);
        await page.selectOption("#heatMapScale", "1");
        await page.locator("#heatMapSelectArea").click();
        assert.equal(await page.locator("#heatMapHotspotLayer").isVisible(), false);
        const layer = page.locator("#heatMapAreaLayer");
        await layer.dragTo(layer, {sourcePosition: {x: 150, y: 80}, targetPosition: {x: 250, y: 150}});
        await page.locator('#heatMapAreaResult[aria-busy="false"]').waitFor();
        assert.equal(await page.locator("#heatMapAreaCount").textContent(), "Area: 4 of 32 clicks · 12,5%");
        await rows.first().click();
        const viewport = await page.locator("#heatMapViewport").boundingBox();
        const box = await page.locator("#heatMapHotspotBox").boundingBox();
        assert.ok(box.x >= viewport.x && box.x + box.width <= viewport.x + viewport.width,
            "The rightmost region must be visible at 100% scale");
        assert.equal(await page.locator("#heatMapSelectArea").getAttribute("aria-pressed"), "false");
        await page.locator("#heatMapHotspots").click();
        assert.equal(await page.locator("#heatMapHotspotLayer").isVisible(), false);
        await page.locator("#heatMapHotspots").click();
        assert.equal(hotspotRequests.length, 1, "The current report is reused when toggling the panel");
        await page.selectOption("#heatMapScale", "fit");
    });
    await frame.evaluate(() => scrollTo(0, 1400));
    await page.waitForFunction(() => document.getElementById("heatMapTiles").style.transform === "translate(114.5px, -1400px)");
    await t.test("scrolled marks disappear behind pinned headers and remain visible beside and below them", async () => {
        await page.locator('#heatMapTiles img[data-tile="0:1"]').evaluate(tile => tile.decode());
        const preview = page.locator("#heatMapFrame");
        const screenshot = PNG.sync.read(await preview.screenshot());
        // Sample the red tile against the white page in the scaled preview.
        function hasMark(image, xFraction, y) {
            const row = Math.round(y * image.width / 1369);
            const pixel = (row * image.width + Math.round(image.width * xFraction)) * 4;
            return image.data[pixel + 1] < 200;
        }
        assert.equal(hasMark(screenshot, 0.3, 32), false, "Fixed header");
        assert.equal(hasMark(screenshot, 0.7, 32), false, "Sticky navigation");
        assert.equal(hasMark(screenshot, 0.5, 32), true, "Gap between headers");
        assert.equal(hasMark(screenshot, 0.3, 80), true, "Content below the header");

        await frame.evaluate(() => scrollTo(0, 0));
        await page.locator('#heatMapTiles img[data-tile="0:0"]').evaluate(tile => tile.decode());
        assert.equal(hasMark(PNG.sync.read(await preview.screenshot()), 0.3, 32), true, "Original header position");
    });
    sizing = "width:1140px;max-width:100%";
    await page.locator("#heatMapReload").click();
    await page.locator("#heatMapTiles img").first().waitFor();
    assert.equal(await page.locator("#heatMapTiles").evaluate(el => el.style.transform), "translate(114.5px, 0px)",
        "Fixed CSS width restores the same container origin without a pixel max-width");
    sizing = "width:calc(100vw - 229px)";
    await page.locator("#heatMapReload").click();
    await page.getByText("Missing container 1140 px", {exact: true}).waitFor();
    assert.equal(await page.locator("#heatMapOverlay").isVisible(), false,
        "A fluid container must not match merely because its current width is 1140 pixels");
    matching = false;
    sizing = "max-width:1140px;width:100%";
    await page.locator("#heatMapReload").click();
    await page.getByText("Missing container 1140 px", {exact: true}).waitFor();
    assert.equal(await page.locator("#heatMapViewport").isVisible(), true);
    assert.equal(await page.locator("#heatMapOverlay").isVisible(), false);
    assert.equal(await page.locator("#heatMapTiles img").count(), 0);
    assert.equal(await page.locator("#heatMapHotspotLayer").isVisible(), false);
    assert.equal(await page.locator("#heatMapHotspotList button").first().isDisabled(), true);
    templateSelector = "#article";
    await page.locator("#heatMapReload").click();
    await page.locator("#heatMapTiles img").first().waitFor();
    assert.equal(await page.locator("#heatMapTiles").evaluate(el => el.style.transform), "translate(114.5px, 0px)",
        "The preview template can select a container that the domain selector does not match");
    await page.selectOption("#heatMapWidth", "1140");
    await page.locator("#heatMapTiles img").first().waitFor();
    assert.equal(await page.locator("#heatMapOverlay").isVisible(), true, "Exact-coordinate fallback remains usable without a container");
    assert.equal(await frame.evaluate(() => innerWidth), 1140);
    await page.locator("#heatMapHotspotList button").first().waitFor();
    assert.equal(hotspotRequests.at(-1).searchParams.get("mode"), "DOCUMENT");
    hotspotFailure = true;
    await page.locator("#heatMapReload").click();
    await page.getByText("Hotspot error", {exact: true}).waitFor();
    assert.equal(await page.locator("#heatMapHotspotList button").count(), 0, "Failed requests cannot leave an earlier ranking visible");
    assert.equal(await page.locator("#heatMapViewport").isVisible(), true, "Ranking failures do not hide the map");
    emptyReport = true;
    await page.locator("#heatMapReload").click();
    await page.locator("#heatMapHotspotStatus").getByText("No clicks", {exact: true}).waitFor();
    assert.equal(await page.locator("#heatMapHotspotList button").count(), 0, "An empty report clears the ranking and loading status");
    await page.goto(previewUrl);
    await checkPreviewScripts(page);
    requireNonce = true;
    await page.reload();
    await checkPreviewScripts(page);
});

test("returning from a preview restores open and empty date ranges without saved endpoints", () => {
    const script = fs.readFileSync(path.join(adminPath, "heat-map.html"), "utf8").match(/<script>([\s\S]*?)<\/script>/)[1];
    const start = "1788213600000";
    const end = "1789423200000";
    for (const [range, expectedFrom, expectedTo] of [[start, start, ""], ["-" + end, "", end], ["", "", ""]]) {
        let configuration;
        const jquery = {empty() {}, appendTo() {}, on() {}};
        vm.runInNewContext(script, {
            heatMapColumns: [{data: "name"}, {data: "clicks"}], URLSearchParams,
            window: {location: {search: "?dateRange=" + encodeURIComponent(range ? "daterange:" + range : "")}, domReady: {add: callback => callback()}},
            WJ: {breadcrumb() {}, formatDate: value => String(value), DataTable: options => { configuration = options; return {}; }},
            ChartTools: {getSearchCriteria: () => ({".dt-filter-from-dayDate": "old from", ".dt-filter-to-dayDate": "old to"})},
            $: () => jquery
        });
        assert.equal(configuration.defaultSearch[".dt-filter-from-dayDate"], expectedFrom);
        assert.equal(configuration.defaultSearch[".dt-filter-to-dayDate"], expectedTo);
        assert.equal(configuration.order.length, 1);
        assert.equal(configuration.order[0][0], 1);
        assert.equal(configuration.order[0][1], "desc");
    }
});
