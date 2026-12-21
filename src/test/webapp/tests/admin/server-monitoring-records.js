Feature('admin.server-monitoring-records');

/**
 * Otestovanie zobrazovania grafov v monitorovani servera
 * je to zatial sproste, rata to s datami co uz mame v DB
 * pre ine projekty to bude padat
 * TODO: na backende najskor pripravit test data a az potom spustit test
 */

Before(({ I, login }) => {
    login('admin');
});

Scenario("filter podla datumu", async ({ I, DT }) => {
  I.amOnPage("/apps/server_monitoring/admin/records/");

  within("#serverMonitoringRecordsTable_extfilter", () => {
    I.fillField({css: "input.dt-filter-from-dayDate"}, "17.7.2020 13:55");
    I.fillField({css: "input.dt-filter-to-dayDate"}, "17.7.2020 14:00");
    I.click({css: "button.dt-filtrujem-dayDate"});
  });
  DT.waitForLoader();

  I.waitForVisible("#graphsDiv", 20);

  //check at least values in datatable
  DT.checkTableRow("serverMonitoringRecordsTable", 3, ["942940", "17.07.2020 14:00:00", "web25", "1", "1", "665 250 440", "1 643 642 880", "6", "1", "0", "0"]);
  DT.checkTableRow("serverMonitoringRecordsTable", 1, ["942942", "17.07.2020 14:00:00", "webjet4.dev.iwa", "1", "2", "28 087 576", "243 269 632", "9", "0", "0", "0"]);
  DT.checkTableRow("serverMonitoringRecordsTable", 6, ["942937", "17.07.2020 14:00:00", "iMacuzielaLubos", "1", "3", "887 597 752", "1 456 472 064", "6", "1", "0", "0"]);


  //zmen rozsah na iny
  within("#serverMonitoringRecordsTable_extfilter", () => {
    I.fillField({css: "input.dt-filter-from-dayDate"}, "25.7.2020 08:00");
    I.fillField({css: "input.dt-filter-to-dayDate"}, "25.7.2020 08:05");
    I.click({css: "button.dt-filtrujem-dayDate"});
  });
  DT.waitForLoader();

  I.waitForVisible("#graphsDiv", 20);

  //check at least values in datatable
  DT.checkTableRow("serverMonitoringRecordsTable", 1, ["991624", "25.07.2020 08:05:00", "webjet4.dev.iwa", "1", "3", "47 016 320", "243 269 632", "7", "0", "0", "0"]);
  DT.checkTableRow("serverMonitoringRecordsTable", 3, ["991622", "25.07.2020 08:04:30", "webjet4.dev.iwa", "1", "3", "98 023 904", "243 269 632", "6", "0", "0", "0"]);
  DT.checkTableRow("serverMonitoringRecordsTable", 5, ["991620", "25.07.2020 08:04:00", "webjet4.dev.iwa", "1", "3", "90 159 792", "243 269 632", "7", "0", "0", "0"]);
});

Scenario("Filter recorded values by ID and combine column filters", async ({ I, DT }) => {
  const table = "#serverMonitoringRecordsTable";
  I.amOnPage("/apps/server_monitoring/admin/records/");
  DT.waitForLoader();
  I.waitForVisible("#graphsDiv", 20);
  DT.setPageLength(500, "serverMonitoringRecordsTable");
  I.waitForElement(table + " tbody tr:nth-child(500)", 10);

  DT.filterId("id", "942942");
  I.waitForText("942942", 10, table + " tbody");
  I.seeNumberOfElements(table + " tbody tr", 1);

  DT.filterContains("nodeName", "web25");
  I.waitForElement(table + " td.dt-empty", 10);
  DT.clearFilter("nodeName");
  I.waitForText("942942", 10, table + " tbody");

  DT.filterContains("from-dbActive", "2");
  I.waitForElement(table + " td.dt-empty", 10);
  DT.clearFilter("dbActive");
  I.waitForText("942942", 10, table + " tbody");

  await DT.hideColumn("Dátum záznamu", "serverMonitoringRecordsTable");
  DT.filterContains("nodeName", "webjet4");
  I.waitForText("942942", 10, table + " tbody");
  I.seeNumberOfElements(table + " tbody tr", 1);
  DT.filterContains("from-dbActive", "1");
  I.waitForText("942942", 10, table + " tbody");
  I.seeNumberOfElements(table + " tbody tr", 1);
  DT.setDates("25.07.2020 08:00", "25.07.2020 08:05", table + "_extfilter");
  I.waitForElement(table + " td.dt-empty", 10);
  DT.clearFilter("dayDate");
  I.waitForText("942942", 10, table + " tbody");
  DT.checkExtfilterDates("", "");

  DT.setDates("25.07.2020 08:00", "25.07.2020 08:05", table + "_extfilter");
  I.waitForElement(table + " td.dt-empty", 10);
  DT.filterId("id", "991622");
  I.waitForText("991622", 10, table + " tbody");
  I.seeNumberOfElements(table + " tbody tr", 1);
  DT.checkExtfilterDates("25.07.2020 08:00", "25.07.2020 08:05");
  await DT.showColumn("Dátum záznamu", "serverMonitoringRecordsTable");
  I.seeInField(".dt-scroll-head input.dt-filter-from-dayDate", "25.07.2020 08:00");
  I.seeInField(".dt-scroll-head input.dt-filter-to-dayDate", "25.07.2020 08:05");
  I.seeInField(".dt-scroll-head input.dt-filter-nodeName", "webjet4");
  I.seeInField(".dt-scroll-head input.dt-filter-from-dbActive", "1");
  DT.filterId("id", "942942");
  I.waitForElement(table + " td.dt-empty", 10);
  DT.clearFilter("dayDate");
  I.waitForText("942942", 10, table + " tbody");
  DT.checkExtfilterDates("", "");
  DT.setPageLength(25, "serverMonitoringRecordsTable");
});

Scenario("Clear both recorded date fields and submit via ID", ({ I, DT }) => {
  const table = "#serverMonitoringRecordsTable";
  I.amOnPage("/apps/server_monitoring/admin/records/");
  DT.waitForLoader();
  DT.setDates("25.07.2020 08:00", "25.07.2020 08:05", table + "_extfilter");
  I.waitForText("991622", 10, table + " tbody");
  I.clearField(".dt-scroll-head input.dt-filter-from-dayDate");
  I.clearField(".dt-scroll-head input.dt-filter-to-dayDate");
  DT.filterId("id", "942942");
  I.waitForText("942942", 10, table + " tbody");
  DT.checkExtfilterDates("", "");
});

Scenario("Reject an invalid recorded date and recover from an invalid ID", ({ I, DT }) => {
  const table = "#serverMonitoringRecordsTable";
  I.amOnPage("/apps/server_monitoring/admin/records/");
  DT.waitForLoader();
  DT.filterId("id", "invalid");
  I.waitForElement(table + " td.dt-empty", 10);
  DT.filterId("id", " 942942 ");
  I.waitForText("942942", 10, table + " tbody");
  I.seeNumberOfElements(table + " tbody tr", 1);
  I.fillField(".dt-scroll-head input.dt-filter-from-dayDate", "31.02.2020 08:00");
  I.pressKey("Enter");
  I.waitForText("Zlý formát dátumu", 5, "#toast-container-webjet");
  DT.checkExtfilterDates("", "");
  I.see("942942", table + " tbody");
});

Scenario("Keep recorded filters attached to their columns after reordering", async ({ I, DT }) => {
  const table = "#serverMonitoringRecordsTable";
  I.amOnPage("/apps/server_monitoring/admin/records/");
  DT.waitForLoader();
  DT.filterContains("nodeName", "web25");
  I.executeScript(() => { serverMonitoringRecordsTable.colReorder.move(2, 1); });
  DT.setDates("17.07.2020 13:55", "17.07.2020 14:00", table + "_extfilter");
  I.waitForText("942940", 10, table + " tbody");
  I.dontSee("942942", table + " tbody");
  await DT.hideColumn("Uzol", "serverMonitoringRecordsTable");
  DT.clearFilter("nodeName");
  I.waitForText("942942", 10, table + " tbody");
  DT.checkExtfilterDates("17.07.2020 13:55", "17.07.2020 14:00");
  await DT.showColumn("Uzol", "serverMonitoringRecordsTable");
  I.seeInField(".dt-scroll-head input.dt-filter-nodeName", "");
  DT.resetTable("serverMonitoringRecordsTable");
});

Scenario("A slow recorded chart response cannot replace a newer period", async ({ I, DT }) => {
  const table = "#serverMonitoringRecordsTable";
  I.amOnPage("/apps/server_monitoring/admin/records/");
  I.waitForVisible("#graphsDiv", 20);
  const chartRoute = "**/admin/rest/monitoring/search/findByColumns?*pagination=true*";
  let delayed;
  await I.mockRoute(chartRoute, route => {
    if (delayed) return route.continue();
    delayed = route;
  });
  DT.setDates("17.07.2020 13:55", "17.07.2020 14:00", table + "_extfilter");
  I.waitForText("942942", 10, table + " tbody");
  DT.setDates("25.07.2020 08:00", "25.07.2020 08:05", ".dt-scroll-head");
  I.waitForText("991622", 10, table + " tbody");
  await I.waitForVisible("#graphsDiv", 20);
  await delayed.fulfill({ json: { content: [] } });
  // Wait for the delayed AJAX callback as well as the latest chart render.
  I.waitForFunction(() => window.jQuery.active === 0, 10);
  I.assertTrue(await I.executeScript(() => {
    const root = window.am5.registry.rootElements.find(item => item.dom.id === "serverMonitoring-lineMemFree");
    const chart = root.container.children.values.find(child => child.series && child.xAxes);
    return chart.series.values.some(series => series.data.values.some(sample => sample.id === 991622));
  }), "The chart must still show the second period");
  await I.stopMockingRoute(chartRoute);
});

Scenario("Export all recorded values ignores the selected period", async ({ I, DT, DTE }) => {
  I.amOnPage("/apps/server_monitoring/admin/records/");
  DT.waitForLoader();
  DT.setDates("17.07.2020 13:55", "17.07.2020 14:00", "#serverMonitoringRecordsTable_extfilter");
  DT.checkTableCell("serverMonitoringRecordsTable", 1, 1, "942942");

  I.clickCss("button.btn-export-dialog");
  DTE.waitForModal("datatableExportModal");
  I.clickCss("#pills-export-advanced-tab");
  I.checkOption("#dt-settings-page2"); // Limit the download to the first page.
  I.checkOption("#dt-settings-search1");
  const file = "autotest-monitoring-" + I.getRandomText() + ".xlsx";
  I.handleDownloads(file);
  I.clickCss("#submit-export");
  await I.waitForFile("../../../build/test/" + file, 30);
  const workbook = require("xlsx").readFile("../../../build/test/" + file);
  I.assertTrue(workbook.Sheets[workbook.SheetNames[0]].A2.v >= 991624, "The export must include records from July 25 or later");
});

Scenario("aktualne hodnoty", async ({ I }) => {
  I.amOnPage("/apps/server_monitoring/admin/");

  const configureType = await I.executeScript(() => typeof document.querySelector("webjet-server-monitoring")?.configure);
  I.assertEqual(configureType, "function", "The administration bundle must register the monitoring component");
  I.waitForElement("webjet-server-monitoring[data-ready='true']", 10);
  I.waitForElement(".monitoring-table", 10);
  I.waitForFunction(() => {
    const charts = document.querySelector("webjet-server-monitoring").charts;
    return [charts.memoryAmchart, charts.cpuAmchart].every(chart => chart?.series.values[0]?.data.length > 0);
  }, 20);

  //over fungovanie prekladov
  I.see("Dátum a čas spustenia servera");
  I.see("Správca jazyka JAVA");
  I.seeNumberOfElements(".server-monitoring-tables > .col-md-6", 2);
  I.see("Kódovanie znakov", ".server-monitoring-tables > .col-md-6:first-child");

  const tableSemantics = await I.executeScript(() => {
    const tables = [...document.querySelectorAll(".server-monitoring-tables .monitoring-table")];
    const rows = tables.flatMap(table => [...table.rows]);
    const headingIds = tables.map(table => table.getAttribute("aria-labelledby"));
    return {
      tableCount: tables.length,
      uniqueHeadings: new Set(headingIds).size === tables.length,
      tablesAreLabelled: tables.every(table => {
        const id = table.getAttribute("aria-labelledby");
        const heading = id ? document.getElementById(id) : null;
        return heading?.matches(".server-monitoring-table-header")
          && heading.parentElement === table.parentElement
          && heading.textContent.trim().length > 0;
      }),
      iconsAreHidden: tables.every(table => {
        const id = table.getAttribute("aria-labelledby");
        const icons = [...(document.getElementById(id)?.querySelectorAll("i.ti") || [])];
        return icons.length === 1 && icons[0].getAttribute("aria-hidden") === "true";
      }),
      rowsHaveHeaders: rows.length > 0 && rows.every(row =>
        row.cells[0]?.tagName === "TH"
        && row.cells[0]?.scope === "row"
        && row.cells[1]?.tagName === "TD"
      )
    };
  });
  I.assertEqual(tableSemantics.tableCount, 5, "All monitoring tables must be rendered");
  I.assertTrue(tableSemantics.uniqueHeadings, "Each monitoring table must have its own heading");
  I.assertTrue(tableSemantics.tablesAreLabelled, "Each monitoring table must reference a non-empty heading");
  I.assertTrue(tableSemantics.iconsAreHidden, "Decorative monitoring heading icons must be hidden from assistive technologies");
  I.assertTrue(tableSemantics.rowsHaveHeaders, "Each monitoring row must start with a scoped row header");
  I.see("file.encoding");
  I.see("sun.jnu.encoding");
  I.see("0 dní");
  I.see("hodín");
  I.see("minút");

  I.click("#secondsDropdown button");
  I.click("#secondsDropdown [data-seconds='10']");
  I.see("10s", "#seconds-display");
  const refreshInterval = await I.executeScript(() => document.querySelector("webjet-server-monitoring").refreshInterval);
  I.assertEqual(refreshInterval, 10000, "The selected interval must update live monitoring polling");
});

/**
 * Phase 1, check we see delet button, then to web pages and open "Jet portal 4 - testovacia stranka", close current tab
 * This is importatnt so we can see chnages in out stat's
 */
function phase1(I, DT, recordFilter = "") {
  I.waitForElement("button.buttons-remove", 10);
  if (recordFilter) DT.filterContains("whatWasExecuted", recordFilter);
  I.click("button.buttons-remove")
  DT.waitForLoader();
  I.see("Nenašli sa žiadne vyhovujúce záznamy");

  I.amOnPage("/admin/v9/webpages/web-pages-list/");

  for (var i=1; i<=3; i++) {
    I.amOnPage("/apps/bannerovy-system/?v="+i);
    I.wait(0.3);
  }
}

/**
 * Check that remove button (remove current records) works
 */
function phase2(I, DT, recordFilter = "") {
  DT.filterContains("whatWasExecuted", recordFilter);
  I.click("button.buttons-remove")
  DT.waitForLoader();
  I.waitForText("Nenašli sa žiadne vyhovujúce záznamy", 5);
}

/**
 * Check that after changing NODe delete button will be hidden.
 * Then call refresh of data and check "no records", "loader" and "notification".
 */
function phase3(I, DT) {
  I.seeElement("button.buttons-remove");
  I.click(locate("button.dropdown-toggle.bootstrap-select").withText('(Aktuálny uzol)'));
  I.click(locate("a.dropdown-item").withText("node3"));
  I.wait(1);
  I.dontSeeElement("button.buttons-remove");
  I.click({css: "button.buttons-refresh"});
  DT.waitForLoader();
  I.waitForText("Nenašli sa žiadne vyhovujúce záznamy", 5);
  I.waitForElement(".webjetAnimatedLoader", 5);
  I.seeElement("#toast-container-webjet");
  I.see("Získavanie dát");
}

Scenario("Monitoring server components", ({I, DT}) => {
  I.amOnPage("/apps/server_monitoring/admin/components/");

  phase1(I, DT);

  //Check values
  I.amOnPage("/apps/server_monitoring/admin/components/");
  DT.filterContains("whatWasExecuted", "/components/banner/banner.jsp");
  I.see("/components/banner/banner.jsp");
  I.dontSee("/components/menu/menu_ul_li.jsp");

  DT.filterContains("whatWasExecuted", "/components/menu/menu_ul_li.jsp");
  I.see("/components/menu/menu_ul_li.jsp");
  I.dontSee("/components/banner/banner.jsp");

  phase2(I, DT);

  phase3(I, DT);
});

Scenario("Monitoring server documents @singlethread", ({I, DT}) => {
  I.amOnPage("/apps/server_monitoring/admin/documents/");

  phase1(I, DT);

  //Check values
  I.amOnPage("/apps/server_monitoring/admin/documents/");
  DT.filterContains("whatWasExecuted", "/admin/v9/webpages/web-pages-list/");
  I.see("/admin/v9/webpages/web-pages-list/");
  I.dontSee("/apps/server_monitoring/admin/documents/");

  DT.filterContains("whatWasExecuted", "/apps/server_monitoring/admin/documents/");
  I.see("/apps/server_monitoring/admin/documents/");
  I.dontSee("/admin/v9/webpages/web-pages-list/");

  phase2(I, DT);

  phase3(I, DT);
});

Scenario("Monitoring server sql @singlethread", ({I, DT}) => {
  // Background jobs can record unrelated queries immediately after a reset.
  const bannerQueries = "FROM banner_";
  I.amOnPage("/apps/server_monitoring/admin/sql/");

  phase1(I, DT, bannerQueries);

  //Check values
  I.amOnPage("/apps/server_monitoring/admin/sql/");
  DT.waitForLoader();
  DT.filterContains("whatWasExecuted", "SELECT id, doc_id, banner_id FROM banner_doc WHERE (banner_id = ?)");
  I.see("SELECT id, doc_id, banner_id FROM banner_doc WHERE (banner_id = ?)");
  I.dontSee("SELECT id, group_id, banner_id FROM banner_gr WHERE (banner_id = ?)");

  DT.filterContains("whatWasExecuted", "SELECT id, group_id, banner_id FROM banner_gr WHERE (banner_id = ?)");
  I.see("SELECT id, group_id, banner_id FROM banner_gr WHERE (banner_id = ?)");
  I.dontSee("SELECT id, doc_id, banner_id FROM banner_doc WHERE (banner_id = ?)");

  phase2(I, DT, bannerQueries);
  DT.filterContains("whatWasExecuted", "");

  phase3(I, DT);
});
