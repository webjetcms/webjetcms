Feature('apps.banner.banner-stat');

Before(({ I, login }) => {
    login('admin');
});

function checkBannerCharts(I, endpoint, dayDate) {
    for (const dataType of ["views", "clicks"]) {
        I.seeTraffic({
            name: "Banner " + dataType,
            url: "/admin/rest/banner-stat/" + endpoint,
            parameters: { dataType, dayDate }
        });
    }
}

Scenario('Banner details restore the linked period and keep a reset after refresh', async ({ I, DT }) => {
    I.amOnPage("/apps/banner/admin/banner-stat/");
    DT.setDates("01.05.2022", "", "#bannerStatDataTable_extfilter");
    DT.waitForLoader();
    I.waitForVisible("#bannerStat-lineClicks canvas", 20);

    //Values
    I.see("Obsahový banner");
    I.see("Obrázkový banner");
    I.see("HTML Banner");

    //Graphs names
    I.see("Top štatistika videní bannerov");
    I.see("Top štatistika kliknutí bannerov");

    // A failed reset keeps the previous rows and their period.
    const banners = "**/admin/rest/banner-stat/all*";
    await I.mockRoute(banners, route => route.fulfill({ json: { error: "autotest banners unavailable" } }));
    DT.clearFilter("dayDate");
    I.waitForText("autotest banners unavailable", 10, ".toast-message");
    await I.stopMockingRoute(banners);
    I.forceClick(locate("#bannerStatDataTable td div.datatable-column-width a").withText("Obsahový banner"));

    I.waitForText("Obsahový banner", 10, "#pills-banner-stat-detail");
    I.waitForText("Štatistika videní bannera", 10);
    I.see("Štatistika kliknutí na banner");

    I.waitForVisible("#bannerStatDetail-lineClicks canvas", 20);
    const filter = "#bannerDetailDataTable_extfilter";
    I.assertEqual(await I.grabValueFrom(filter + " .dt-filter-from-dayDate"), "01.05.2022");
    I.assertEqual(await I.grabValueFrom(filter + " .dt-filter-to-dayDate"), "");
    const detailsUrl = await I.grabCurrentUrl();
    const period = new URL(detailsUrl).searchParams.get("dateRange");
    I.assertTrue(/^daterange:\d+$/.test(period));

    I.startRecordingTraffic();
    DT.setDates("", "", filter);
    checkBannerCharts(I, "detailLineChartData", "");
    I.stopRecordingTraffic();
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    I.assertEqual(new URL(await I.grabCurrentUrl()).searchParams.get("dateRange"), "");

    I.refreshPage();
    I.waitForVisible("#bannerStatDetail-lineClicks canvas", 20);
    I.assertEqual(await I.grabValueFrom(filter + " .dt-filter-from-dayDate"), "");
    I.assertEqual(await I.grabValueFrom(filter + " .dt-filter-to-dayDate"), "");

    I.startRecordingTraffic();
    await I.amOnPageAsync(detailsUrl);
    I.waitForVisible("#bannerStatDetail-lineClicks canvas", 20);
    I.assertEqual(await I.grabValueFrom(filter + " .dt-filter-from-dayDate"), "01.05.2022");
    I.assertEqual(await I.grabValueFrom(filter + " .dt-filter-to-dayDate"), "");
    checkBannerCharts(I, "detailLineChartData", period);
    I.stopRecordingTraffic();
});

Scenario('Clearing the date refreshes the banner clicks chart', async ({ I, DT }) => {
    I.amOnPage("/apps/banner/admin/banner-stat/");
    I.waitForVisible("#bannerStat-lineViews canvas", 20);
    I.waitForVisible("#bannerStat-lineClicks canvas", 20);
    I.startRecordingTraffic();
    DT.setDates("01.05.2022", "31.05.2022", "#bannerStatDataTable_extfilter");
    DT.waitForLoader();
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    const table = new URL(await I.grabTrafficUrl("/admin/rest/banner-stat/search/findByColumns"));
    const period = table.searchParams.get("searchDayDate");
    I.assertTrue(/^daterange:\d+-\d+$/.test(period));
    checkBannerCharts(I, "lineChartData", period);
    I.stopRecordingTraffic();

    // The default period may have no real clicks, so give the reset a distinct result.
    const clicks = "**/admin/rest/banner-stat/lineChartData?*dataType=clicks*";
    await I.mockRoute(clicks, route => route.fulfill({ json: { autotest: [{ dayDate: Date.now(), statClicks: 42 }] } }));
    I.startRecordingTraffic();
    DT.clearFilter("dayDate");
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    await I.stopMockingRoute(clicks);

    // Both charts and the table must use the server's default calendar month.
    checkBannerCharts(I, "lineChartData", "");
    I.seeTraffic({ name: "Unfiltered banners", url: "/admin/rest/banner-stat/all" });
    I.stopRecordingTraffic();

    const count = await I.executeScript(() => {
        const root = window.am5.registry.rootElements.find(item => item.dom.id === "bannerStat-lineClicks");
        return root.container.children.getIndex(0).series.getIndex(0)?.data.values[0]?.statClicks;
    });
    I.assertEqual(count, 42);
});

Scenario('The banner report hides stale charts after a failed request and recovers on retry', async ({ I, DT }) => {
    I.amOnPage("/apps/banner/admin/banner-stat/");
    I.waitForVisible("#bannerStat-lineClicks canvas", 20);
    const clicks = "**/admin/rest/banner-stat/lineChartData?*dataType=clicks*";
    await I.mockRoute(clicks, route => route.fulfill({ status: 500 }));
    DT.setDates("01.05.2022", "31.05.2022", "#bannerStatDataTable_extfilter");
    I.waitForElement("#graphsDiv[hidden]", 20);
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    await I.stopMockingRoute(clicks);
    DT.clearFilter("dayDate");
    I.waitForVisible("#bannerStat-lineClicks canvas", 20);
});
