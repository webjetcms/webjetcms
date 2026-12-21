Feature('ai.ai-stats');

Before(({ login }) => {
    login('admin');
});

Scenario('ai-stats screenshots', async ({ I, DT, Document, i18n }) => {
    I.amOnPage("/admin/v9/settings/ai-stats/");

    // This period contains the sample assistant usage shown in the manual.

    I.fillField("input.datetimepicker.min", i18n.getDate("08/01/2025") + " 00:00");
    I.fillField("input.datetimepicker.max", i18n.getDate("10/31/2025") + " 23:59");
    I.clickCss("button.dt-filtrujem-created");
    DT.waitForLoader();

    I.waitForElement("#ai-pieChartMostUsed canvas", 15);
    I.dontSeeElement(".toast-error");
    I.resizeWindow(1920, 1080);
    Document.screenshot("/redactor/ai/stat/all.png");

    I.resizeWindow(1920, 3500);
    Document.screenshotElement(locate("#graphsDiv > div.row:nth-child(1)"), "/redactor/ai/stat/graph-1.png");

    I.scrollTo("#ai-lineChartDaysUsage");
    Document.screenshotElement(locate("#graphsDiv > div.row:nth-child(2)"), "/redactor/ai/stat/graph-2.png");

    I.scrollTo("#ai-lineChartDaysTokens");
    Document.screenshotElement(locate("#graphsDiv > div.row:nth-child(3)"), "/redactor/ai/stat/graph-3.png");

    I.scrollTo("#tableDiv");
    await I.executeScript(() => {
        $("#tableDiv").css("padding", "5px");
        $("#tableDiv_2").css("padding", "5px");
    });
    Document.screenshotElement("#tableDiv", "/redactor/ai/stat/datatable.png");

    I.scrollTo("#tableDiv_2");
    Document.screenshotElement("#tableDiv_2", "/redactor/ai/stat/datatable_2.png");

    I.fillField("input.datetimepicker.min", i18n.getDate("10/10/2025") + " 00:00");
    I.fillField("input.datetimepicker.max", i18n.getDate("10/15/2025") + " 23:59");
    I.clickCss("button.dt-filtrujem-created");
    DT.waitForLoader();

    I.scrollTo("div#graphsDiv_2");
    Document.screenshotElement(locate("div#graphsDiv_2 > div"), "/redactor/ai/stat/graph-4.png");
});