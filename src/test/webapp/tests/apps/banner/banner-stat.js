Feature('apps.banner-stat');

Before(({ I, login }) => {
    login('admin');
});

Scenario('kontrola banner-stat a banner-detail', ({I, DT}) => {
    I.amOnPage("/apps/banner/admin/banner-stat/");

    I.click("div.md-breadcrumb input.dt-filter-from-dayDate");
    I.fillField("div.md-breadcrumb input.dt-filter-from-dayDate", "01.05.2022");
    I.fillField("div.md-breadcrumb input.dt-filter-to-dayDate", "");
    I.clickCss("#bannerStatDataTable_extfilter > div > div.col-auto.dt-extfilter.dt-extfilter-dayDate > form > div > button");
    DT.waitForLoader();

    //Values
    I.see("Obsahový banner");
    I.see("Obrázkový banner");
    I.see("HTML Banner");

    //Graphs names
    I.see("Top štatistika videní bannerov");
    I.see("Top štatistika kliknutí bannerov");

    //Check link to another page
    I.forceClick(locate("#bannerStatDataTable td div.datatable-column-width a").withText("Obsahový banner"));

    I.waitForText("Obsahový banner", 10, "#pills-banner-stat-detail");
    I.waitForText("Štatistika videní bannera", 10);
    I.see("Štatistika kliknutí na banner");
});

Scenario('Clearing the date refreshes the banner clicks chart', async ({ I, DT }) => {
    I.amOnPage("/apps/banner/admin/banner-stat/");
    I.waitForVisible("#bannerStat-lineViews canvas", 20);
    I.waitForVisible("#bannerStat-lineClicks canvas", 20);
    DT.setDates("01.05.2022", "31.05.2022", "#bannerStatDataTable_extfilter");
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);

    // The default period may have no real clicks, so give the reset a distinct result.
    const clicks = "**/admin/rest/banner-stat/lineChartData?*dataType=clicks*";
    await I.mockRoute(clicks, route => route.fulfill({ json: { autotest: [{ dayDate: Date.now(), statClicks: 42 }] } }));
    DT.clearFilter("dayDate");
    I.waitForInvisible(".webjetAnimatedLoader:visible", 20);
    await I.stopMockingRoute(clicks);
    const count = await I.executeScript(() => {
        const root = window.am5.registry.rootElements.find(item => item.dom.id === "bannerStat-lineClicks");
        return root.container.children.getIndex(0).series.getIndex(0)?.data.values[0]?.statClicks;
    });
    I.assertEqual(count, 42);
});
