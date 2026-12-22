Feature('apps.stat');

const WebjetDteJsTree = require("../../pages/WebjetDteJsTree");

Before(({ I, login }) => {
    login('admin');
});

function navigateAndSetDates(I, DT, dateFrom, dateTo) {
    I.amOnPage("/apps/stat/admin/");

    I.seeElement("#graphsDiv");
    I.seeElement("#tableDiv");

    //pockaj na loader pre grafy
    I.waitForInvisible("#loader", 20);

    DT.setDates(dateFrom, dateTo, "#statsDataTable_extfilter");
    DT.waitForLoader();
}

async function checkDateFilterCleared(I) {
    I.dontSeeElement("#dt-filter-labels-link-dayDate");
    I.assertEqual(await I.grabValueFrom(".dt-extfilter-dayDate .dt-filter-from-dayDate"), "");
    I.assertEqual(await I.grabValueFrom(".dt-extfilter-dayDate .dt-filter-to-dayDate"), "");
}

Scenario("visits", async ({ I, DT, Document }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.amOnPage("/apps/stat/admin/");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");
    await Document.compareScreenshotElement("#stat-lineVisits", "stat/autotest-stat-lineVisits1.png", null, null, 5);
    DT.checkTableRow("statsDataTable", 1, ["31", "31.05.2022", "77", "25", "1"]);
    DT.checkTableRow("statsDataTable", 2, ["30", "30.05.2022", "2", "2", "1"]);

    //change from stat days to stat weeks
    I.clickCss("#statsDataTable_extfilter button[data-stat-type=weeks]");

    DT.checkTableRow("statsDataTable", 1, ["6", "2 022", "22", "79", "27", "1"]);
    DT.checkTableRow("statsDataTable", 2, ["5", "2 022", "21", "410", "124", "1"]);

    DT.setDates("01.05.2022", "31.07.2022", "#statsDataTable_extfilter");
    DT.waitForLoader()
    DT.checkTableRow("statsDataTable", 2, ["13", "2 022", "29", "583", "217", "1"]);
    DT.checkTableRow("statsDataTable", 3, ["12", "2 022", "28", "637", "294", "1"]);

    //change from stat weeks to stat months
    I.clickCss("#statsDataTable_extfilter button[data-stat-type=months]");

    DT.checkTableRow("statsDataTable", 1, ["3", "2 022", "7", "2 197", "944", "2"]);

    //change from stat months to hours months
    I.clickCss("#statsDataTable_extfilter button[data-stat-type=hours]");
    DT.checkTableRow("statsDataTable", 1, ["1", "0", "159", "12", "3"]);

    // Returning to Days must drop the stored sort by the now hidden Hour column.
    I.refreshPage();
    DT.checkTableCell("statsDataTable", 1, 2, "31.07.2022");
});

Scenario("Traffic keeps the date filter when clearing a column filter", async ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");
    DT.checkTableCell("statsDataTable", 1, 2, "31.05.2022");
    DT.filterContains("from-visits", "3");
    I.seeElement("#dt-filter-labels-link-dayDate");
    DT.clearFilter("visits");
    I.dontSeeElement("#dt-filter-labels-link-visits");
    I.seeElement("#dt-filter-labels-link-dayDate");
    DT.checkExtfilterDates("01.05.2022", "31.05.2022");

    // A new request must still use May, even after the local filter is removed.
    I.clickCss("#statsDataTable_extfilter button[data-stat-type=weeks]");
    DT.checkTableCell("statsDataTable", 1, 2, "2 022");
    DT.checkTableCell("statsDataTable", 1, 3, "22");
    DT.clearFilter("dayDate");
    await checkDateFilterCleared(I);
});

Scenario("top", async ({ I, DT, Document }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.amOnPage("/apps/stat/admin/top/");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");
    await Document.compareScreenshotElement("#top-pieVisits", "stat/autotest-top-pieVisits1.png", null, null, 10);

    DT.checkTableRow("topDataTable", 2, ["2", "/Jet portal 4/Úvodná stránka/Úvodná stránka", "260", "92", "1"]);
});

Scenario("Top page details keep the date cleared after refresh", async ({ I, DT }) => {
    async function checkReportRequests(dayDate) {
        const reportUrl = "/admin/rest/stat/doc-new/search/findByColumns";
        I.waitForVisible("#topDetails-lineVariantA canvas", 20);
        const report = new URL(await I.grabTrafficUrl(reportUrl));
        I.assertEqual(report.searchParams.get("chartType"), "line");
        I.assertDeepEqual(report.searchParams.getAll("searchDayDate"), dayDate ? [dayDate] : []);
        for (const percentual of ["false", "true"]) {
            I.seeTraffic({
                name: "Top page B variant",
                url: "/admin/rest/stat/doc-new/b-variant",
                parameters: { percentual, dayDate }
            });
        }
        for (const type of ["incoming", "outgoing"]) {
            I.seeTraffic({
                name: type,
                url: "/admin/rest/stat/doc-new-in-out/search/findByColumns",
                parameters: { type, dayDate }
            });
        }
    }

    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");
    I.amOnPage("/apps/stat/admin/top/");
    I.waitForVisible("#topDataTable tbody a", 20);
    I.fillField("#topDataTable_extfilter .dt-filter-from-dayDate", "10.05.2022");
    I.pressKey("Escape");
    I.clickCss("#topDataTable tbody tr:first-child a");
    I.waitForVisible("#topDetails-lineVariantA canvas", 20);
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    DT.checkExtfilterDates("01.05.2022", "31.05.2022");
    const detailsUrl = await I.grabCurrentUrl();
    const dateRange = new URL(detailsUrl).searchParams.get("dateRange");
    I.assertTrue(/^daterange:\d+-\d+$/.test(dateRange));

    DT.clearFilter("dayDate");
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    I.assertEqual(new URL(await I.grabCurrentUrl()).searchParams.get("dateRange"), "");
    I.startRecordingTraffic();
    I.refreshPage();
    await checkReportRequests("");
    await checkDateFilterCleared(I);
    I.stopRecordingTraffic();

    // A saved link should still restore its own period after the global range was cleared.
    I.startRecordingTraffic();
    await I.amOnPageAsync(detailsUrl);
    I.waitForVisible("#dt-filter-labels-link-dayDate", 20);
    DT.checkExtfilterDates("01.05.2022", "31.05.2022");
    await checkReportRequests(dateRange);
    I.stopRecordingTraffic();
});

Scenario("Top page details align variant visits by date and restore the charts after reset", async ({ I, DT }) => {
    const report = "**/admin/rest/stat/doc-new/search/findByColumns*";
    const variants = "**/admin/rest/stat/doc-new/b-variant*";
    const content = [1, 2].map(day => ({
        order: day, year: 2022, month: 5, day, dayDate: Date.UTC(2022, 4, day),
        visits: 20, sessions: 10, uniqueUsers: 5
    }));
    await I.mockRoute(report, route => route.fulfill({ json: { content, totalElements: content.length } }));
    await I.mockRoute(variants, route => {
        const range = new URL(route.request().url()).searchParams.get("dayDate");
        // The B version only received visits on the second day.
        return route.fulfill({ json: range ? [{ ...content[1], visits: 12 }] : [] });
    });

    await I.amOnPageAsync("/apps/stat/admin/top-details/?docId=1&dateRange=");
    I.waitForVisible("#topDetails-lineVariantA canvas", 20);
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    I.dontSeeElement("#graphsDiv_2");

    DT.setDates("01.05.2022", "02.05.2022", "#docNewDataTable_extfilter");
    I.waitForVisible("#topDetails-lineVariantB canvas", 20);
    I.waitForVisible("#topDetails-linePercentual canvas", 20);
    I.seeElement("#docNewDataTable_wrapper .dt-scroll-head .dt-th-visitsVarinatB");
    const visits = await I.executeScript(() => docNewDataTable.rows().data().toArray().map(row => [row.day, row.visitsVarinatB]));
    I.assertDeepEqual(visits.sort(), [[1, 0], [2, 12]]);

    DT.clearFilter("dayDate");
    I.waitForInvisible("#graphsDiv_2", 20);
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    I.dontSeeElement("#graphsDiv_3");
    I.dontSeeElement("#docNewDataTable_wrapper .dt-scroll-head .dt-th-visitsVarinatB");

    DT.setDates("01.05.2022", "02.05.2022", "#docNewDataTable_extfilter");
    I.waitForVisible("#topDetails-lineVariantB canvas", 20);
    I.waitForVisible("#topDetails-linePercentual canvas", 20);
    await I.stopMockingRoute(variants);
    await I.stopMockingRoute(report);
});

Scenario("country", ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.amOnPage("/apps/stat/admin/country/");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");

    DT.checkTableRow("countryDataTable", 2, ["2", "Slovensko", "7", "0,34"]);
});

Scenario("browser", ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");
    I.amOnPage("/apps/stat/admin/browser/");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");

    DT.checkTableRow("browserDataTable", 2, ["2", "Chrome", "macOS", "7", "0,33"]);
});

Scenario("search-engines", async ({ I, DT, Document }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.amOnPage("/apps/stat/admin/search-engines/");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");

    DT.checkTableRow("searchEnginesQueryDataTable", 1, ["1", "kontakt", "8", "32,00"]);
    DT.checkTableRow("searchEnginesQueryDataTable", 2, ["2", "interway", "3", "12,00"]);

    DT.checkTableRow("searchEnginesDataTable", 1, ["1", "WebJET", "25"]);
    await Document.compareScreenshotElement("#searchEngines-barQueries", "stat/autotest-barQueries.png", null, null, 5);
    I.forceClick("interway", "#searchEnginesQueryDataTable tbody");
    DT.waitForLoader();
    DT.checkExtfilterDates("01.05.2022 00:00", "31.05.2022 00:00");
    I.seeInField("#searchQuery", "interway");
    DT.checkTableRow("searchEnginesDetailsDataTable", 2, ["2", "25.05.2022 08:33:12", "WebJET", "/Jet portal 4/Jet portal 4 - testovacia stranka", "109-230-50-58.dynamic.orange.sk"]);
});

Scenario("Changing the search engine applies the edited dates to both tables and the detail link", async ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");
    I.amOnPage("/apps/stat/admin/search-engines/");
    DT.checkTableCell("searchEnginesQueryDataTable", 1, 2, "kontakt");
    I.fillField("#searchEnginesQueryDataTable_extfilter .dt-filter-from-dayDate", "20.05.2022");
    I.pressKey("Escape");
    const dayDate = await I.executeScript(() => ChartTools.getDateRange(null));
    I.startRecordingTraffic();
    I.clickCss("button[data-id=searchEngineSelect]");
    I.click(locate("ul.dropdown-menu.show .dropdown-item").withText("WebJET"));
    DT.waitForLoader();
    const url = "/admin/rest/stat/search-engines/search/findByColumns";
    I.seeTraffic({ name: "Queries", url, parameters: { searchDayDate: dayDate, searchEngine: "WebJET" } });
    I.seeTraffic({ name: "Totals", url, parameters: { searchDayDate: dayDate, chartType: "pie_donut" } });
    I.stopRecordingTraffic();
    I.forceClick("interway", "#searchEnginesQueryDataTable tbody");
    DT.waitForLoader();
    DT.checkExtfilterDates("20.05.2022 00:00", "31.05.2022 00:00");
});

Scenario("referer", async ({ I, DT, Document }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.amOnPage("/apps/stat/admin/referer/");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");
    await Document.compareScreenshotElement("#referer-pieReferer", "stat/autotest-pieReferer.png", null, null, 5);
    DT.checkTableRow("refererDataTable", 1, ["1", "iwcm.interway.sk", "7", "87,50"]);
    DT.checkTableRow("refererDataTable", 2, ["2", "www.netcraft.com", "1", "12,50"]);

});

Scenario("error", ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.amOnPage("/apps/stat/admin/error/");
    DT.resetTable("errorDataTable");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");

    DT.checkTableRow("errorDataTable", 2, ["2", "2 022", "22", "/templates/aceintegration/jet/assets/fonts/geomanist/geomanist", "/components/_common/combine", "14"]);
    DT.checkTableCell("errorDataTable", 2, 6, "14");

    DT.filterContains("url", "/wp-login.php");
    // Week 22 spans May and June. Its total includes requests from both monthly tables.
    DT.checkTableRow("errorDataTable", 1, ["1", "2 022", "22", "/wp-login.php", "", "6"]);
    DT.checkTableCell("errorDataTable", 1, 6, "6");

    DT.filterContains("from-count", "2");
    DT.filterContains("to-count", "10");

    I.waitForText("Záznamy 1 až 6 z 6", 10, ".dt-footer-row");
    DT.checkTableCell("errorDataTable", 6, 3, "17");

    //
    I.say("BUG: Verify that we will load more than 1000 rows");
    DT.setDates("01.10.2023", "31.10.2023", "#errorDataTable_extfilter");
    I.amOnPage("/apps/stat/admin/error/");
    I.waitForText("Záznamy 1 až 9 z 1,825", 10, ".dt-footer-row");

    DT.checkTableRow("errorDataTable", 1, ["1", "2 023", "44", "/", "", "53"]);
    DT.checkTableCell("errorDataTable", 1, 6, "53");

    //
    I.say("goto page 2");
    I.click(locate("li.page-item .page-link").withText("2"));
    DT.waitForLoader();
    DT.checkTableRow("errorDataTable", 6, ["15", "2 023", "44", "/css/page.css", "/ntlm/logon.do", "5"]);
    DT.checkTableCell("errorDataTable", 6, 6, "5");
});

Data([{ dateTo: "" }, { dateTo: "31.05.2022" }]).Scenario("Clear the date filter on error pages", async ({ I, DT, current }) => {
    const filter = "#errorDataTable_extfilter";
    I.amOnPage("/apps/stat/admin/error/");
    DT.waitForLoader();
    DT.setDates("01.05.2022", current.dateTo, filter);
    DT.waitForLoader();
    DT.filterContains("url", "/wp-login.php");

    I.startRecordingTraffic();
    DT.clearFilter("dayDate");
    await checkDateFilterCleared(I);
    const request = new URL(await I.grabTrafficUrl("/admin/rest/stat/error/search/findByColumns"));
    I.assertFalse(request.searchParams.has("searchDayDate"));
    I.assertEqual(request.searchParams.get("searchUrl"), "/wp-login.php");
    I.stopRecordingTraffic();

    I.refreshPage();
    DT.waitForLoader();
    await checkDateFilterCleared(I);
});

Scenario("Filter error pages by year and week", async ({ I, DT }) => {
    I.amOnPage("/apps/stat/admin/error/");
    DT.waitForLoader();
    DT.setDates("01.05.2022", "31.05.2022", "#errorDataTable_extfilter");
    DT.waitForLoader();
    DT.checkTableCell("errorDataTable", 1, 3, "22");

    // Compare totals across all pages because earlier weeks may be off the first page.
    DT.filterContains("to-week", "20");
    const earlierWeeks = await I.getTotalRows();
    I.assertAbove(earlierWeeks, 0);
    DT.filterContains("to-week", "21");
    DT.checkTableCell("errorDataTable", 1, 3, "21");
    const throughWeek21 = await I.getTotalRows();
    DT.filterContains("from-week", "21");
    I.assertEqual(await I.getTotalRows(), throughWeek21 - earlierWeeks);

    DT.filterContains("to-year", "2021");
    I.waitForVisible("#errorDataTable tbody td.dt-empty", 10);
    DT.filterContains("to-year", "2022");
    DT.filterContains("from-year", "2022");
    DT.checkTableCell("errorDataTable", 1, 2, "2 022");
    DT.clearFilter("year");
    DT.filterContains("from-year", "2023");
    I.waitForVisible("#errorDataTable tbody td.dt-empty", 10);

    DT.clearFilter("year");
    DT.checkTableCell("errorDataTable", 1, 2, "2 022");
    DT.checkTableCell("errorDataTable", 1, 3, "21");
    DT.clearFilter("week");
    DT.checkTableCell("errorDataTable", 1, 3, "22");
});

Scenario("error-filter-bots", ({ I, DT }) => {
    I.amOnPage("/apps/stat/admin/error/");

    navigateAndSetDates(I, DT, "01.10.2025", "19.10.2025");

    I.amOnPage("/apps/stat/admin/error/");
    DT.resetTable("errorDataTable");

    DT.filterContains("url", "castle");

    I.waitForText("Záznamy 1 až 2 z 2", 10, ".dt-footer-row");
    I.waitForText("7", 10, ".dt-scroll-footInner .datatableInit td b div.datatable-column-width");

    I.checkOption("#botFilterOut");
    DT.waitForLoader();

    I.waitForText("Záznamy 1 až 1 z 1", 10, ".dt-footer-row");
    I.waitForText("4", 10, ".dt-scroll-footInner .datatableInit td b div.datatable-column-width");
    I.uncheckOption("#botFilterOut");
});

Scenario("logon-user", ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");
    I.uncheckOption("#botFilterOut");

    I.amOnPage("/apps/stat/admin/logon-user/");

    DT.checkExtfilterDates("01.05.2022", "31.05.2022");

    DT.checkTableRow("logonUserDataTable", 2, ["2", "Áno", "WebJET Administrátor", "InterWay, a. s.", "", "3", "4"]);
    I.click("WebJET Administrátor");
    DT.waitForLoader();
    DT.checkExtfilterDates("01.05.2022", "31.05.2022");
    I.see("WebJET Administrátor", "span.statUserName");
    DT.checkTableRow("logonUserDetailsDataTable", 2, ["2", "02.05.2022 09:56:06", "0", "localhost"]);
});

Scenario("logon-current", ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.amOnPage("/apps/stat/admin/logon-current/");

    //tu nevieme overist aktualne prihlaseneho pouzivatela
    I.see("Tester Playwright", "#actualLogonUserDataTable tbody");
    I.click("Tester Playwright", "#actualLogonUserDataTable tbody");
    DT.waitForLoader();
    DT.checkExtfilterDates("01.05.2022", "31.05.2022");
    I.see("Tester Playwright", "span.statUserName");
    DT.checkTableRow("logonUserDetailsDataTable", 2, ["2", "26.05.2022 10:32:40", "0", "localhost"]);
});

Scenario("ext-filter behavior", async ({ I, DT }) => {
    navigateAndSetDates(I, DT, "01.05.2022", "31.05.2022");

    I.checkOption("#botFilterOut");
    DT.waitForLoader();

    DT.checkTableRow("statsDataTable", 1, ["31", "31.05.2022", "0", "0", "0"]);
    DT.checkTableRow("statsDataTable", 2, ["30", "30.05.2022", "0", "0", "0"]);

    I.amOnPage("/apps/stat/admin/search-engines/");
    DT.checkExtfilterDates("01.05.2022", "31.05.2022");

    DT.setDates("", "18.05.2022");
    DT.waitForLoader();

    I.amOnPage("/apps/stat/admin/");

    DT.checkExtfilterDates("", "18.05.2022");
    DT.checkTableRow("statsDataTable", 1, ["31", "18.05.2022", "3", "2", "2"]);
    DT.checkTableRow("statsDataTable", 2, ["30", "17.05.2022", "4", "1", "1"]);

    DT.clearFilter("dayDate");
    I.amOnPage("/apps/stat/admin/search-engines/");
    DT.waitForLoader();
    I.assertEqual(await I.grabValueFrom(".dt-extfilter-dayDate .dt-filter-to-dayDate"), "");
});

Scenario("stat-groupTree-perms", async ({ I }) => {
    I.say("Overenie prednastaveneho ROOT priečinka keď uživateľ nema obmedzene priečinky.");
    I.relogin("tester");
    I.amOnPage("/apps/stat/admin/");
    I.see("Prihlásenia", "div.md-main-menu");
    I.see("Aktuálni návštevníci", "div.md-main-menu");
    const caseA = await I.grabValueFrom("#editorApprootDir > webjet-dte-jstree > section > div > div > div > input");
    I.assertEqual("Všetky (zo všetkých domén)", caseA);
    I.clickCss("#editorApprootDir > webjet-dte-jstree > section > div > div > div > button.btn-webjet-jstree-item-edit");
    I.say("Over zobraznie ROOT priečinka pri výbere.");
    I.seeElement( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul li.jstree-node > a.jstree-anchor").withText("Všetky (zo všetkých domén)") );
    I.seeElement( locate('//*[@id="0"]/a').withChild("i.jstree-icon.ti-world") );

    I.say("Overenie že sa nenaství ROOT priečinok keď uživateľ má obmedzené priečinky.");
    I.relogin("tester2");
    I.amOnPage("/apps/stat/admin/?removePerm=cmp_stat_seeallgroups");
    I.dontSee("Prihlásenia", "div.md-main-menu");
    I.dontSee("Aktuálni návštevníci", "div.md-main-menu");
    const caseB = await I.grabValueFrom("#editorApprootDir > webjet-dte-jstree > section > div > div > div > input");
    I.say(caseB);
    I.assertEqual("Test podadresar", caseB);
    I.clickCss("#editorApprootDir > webjet-dte-jstree > section > div > div > div > button.btn-webjet-jstree-item-edit");
    I.say("Over NEzobrazenie ROOT priečinka pri výbere.");
    I.waitForElement( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul > li.jstree-node.jstree-closed > a.jstree-anchor").withText("demo.webjetcms.sk"), 10 );
    I.dontSeeElement( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul > li.jstree-node > a.jstree-anchor").withText("test23.tau27.iway.sk") );
    I.dontSeeElement( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul > li.jstree-node > a.jstree-anchor").withText("Koreňový priečinok") );

    I.say("Check the icons");
    I.seeElement( locate('//*[@id="domain:demo.webjetcms.sk"]/a').withChild("i.jstree-icon.ti-home") );
    //I.click("i.jstree-icon.jstree-ocl");
    I.click(locate('//*[@id="domain:demo.webjetcms.sk"]/i[contains(@class,"jstree-ocl")]'));
    I.seeElement( locate('//*[@id="1"]/a').withChild("i.jstree-icon.ti-folder-x") );
    I.seeElement( locate('//*[@id="67"]/a').withChild("i.jstree-icon.ti-folder-filled") );

    I.say("Check that folder without permision (the one with X icon) can't be selected");
    //Nothing should happen
    I.click( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul li.jstree-node > a.jstree-anchor").withText("Jet portal 4") );
    I.seeElement(WebjetDteJsTree.tree);

    I.say("Overenie prednastaveneho ROOT priečinka keď uživateľ ma obmedzene priečinky ale MA pravo vidieť všetky v stat");
    I.relogin("tester2");
    I.amOnPage("/apps/stat/admin/");
    I.dontSee("Prihlásenia", "div.md-main-menu");
    I.dontSee("Aktuálni návštevníci", "div.md-main-menu");
    const caseC = await I.grabValueFrom("#editorApprootDir > webjet-dte-jstree > section > div > div > div > input");
    I.assertEqual("Všetky (zo všetkých domén)", caseC);
    I.clickCss("#editorApprootDir > webjet-dte-jstree > section > div > div > div > button.btn-webjet-jstree-item-edit");
    I.say("Over zobraznie ROOT priečinka pri výbere.");
    I.waitForElement( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul > li.jstree-node.jstree-closed > a.jstree-anchor").withText("demo.webjetcms.sk"), 10 );
    I.waitForElement( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul > li.jstree-node.jstree-closed > a.jstree-anchor").withText("test23.tau27.iway.sk"), 10 );
    I.waitForElement( locate(WebjetDteJsTree.tree + " > ul.jstree-container-ul > li.jstree-node.jstree-closed > a.jstree-anchor").withText("mirroring.tau27.iway.sk"), 10 );

    I.say("Admin search uses the ordinary folder picker for the same user.");
    I.amOnPage("/admin/v9/search/index/");
    I.waitForValue("#editorApprootDir webjet-dte-jstree input.form-control", caseB, 10);
    I.clickCss("#editorApprootDir .btn-webjet-jstree-item-edit");
    I.waitForElement('#editorApprootDir [data-rest-url^="/admin/rest/groups/tree?"] .jstree-node:not(.jstree-loading) > .jstree-anchor', 10);

    I.say("Check, that cmp_stat_seeallgroups permission wont work in another section than STAT. Check it using webpages tree");
    I.amOnPage("/admin/v9/webpages/web-pages-list/");
    I.dontSeeElement( locate("div#SomStromcek > ul.jstree-container-ul > li.jstree-node > a.jstree-anchor").withText("Koreňový priečinok") );
});

Scenario('testovanie app - Monitoring kliknutí', async ({ I, DTE, Apps }) => {
    Apps.insertApp('Monitoring kliknutí', '#components-stat-title');

    const defaultParams = {
        container: 'div.mainContainer'
    };

    await Apps.assertParams(defaultParams);

    Apps.openAppEditor();

    const changedParams = {
        container: 'body'
    };

    DTE.fillField('container', changedParams.container);

    I.switchTo();
    I.clickCss('.cke_dialog_ui_button_ok')

    await Apps.assertParams(changedParams);
});

Scenario("logoff", ({ I }) => {
    I.logout();
});
