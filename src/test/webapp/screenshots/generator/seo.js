Feature('apps.seo');

Before(({ login }) => {
    login('admin');
});

Scenario("seo - screenshots", ({ I, Document, DT, i18n }) => {
    I.amOnPage("/apps/seo/admin/");
    I.waitForInvisible("#loader", 20);
    DT.setDates(i18n.getDate("07/01/2021"), i18n.getDate("07/30/2021"), "#botsDataTable_extfilter");
    DT.waitForLoader();
    I.waitForInvisible("#webjetAnimatedLoader");
    Document.screenshot("/redactor/apps/seo/seo-admin-page.png", 1500, 800);

    DT.filterContains("name", "Googlebot 2.1");
    I.click("Googlebot 2.1");
    DT.waitForLoader();
    I.waitForInvisible(".webjetAnimatedLoader");
    Document.screenshot("/redactor/apps/seo/seo-admin-details-page.png", 1500, 800);

    I.amOnPage("/apps/seo/admin/management-keywords/");
    Document.screenshot("/redactor/apps/seo/seo-management-keywords-page.png", 1500, 800);
    DT.filterContains("name", "Redakčný systém WebJET");
    DT.filterContains("domain", "www.webjetcms.sk");
    I.click("Redakčný systém WebJET");
    DT.waitForLoader();
    I.waitForInvisible(".webjetAnimatedLoader");
    Document.screenshotElement("#managementKeywordsDataTable_modal > div > div", "/redactor/apps/seo/seo-management-keywords-editor.png");

    I.amOnPage("/apps/seo/admin/stat-keywords/");
    Document.screenshot("/redactor/apps/seo/seo-stat-keywords-page.png", 1500, 800);
    DT.filterContains("queryName", "archiv");
    I.click("archiv");
    DT.waitForLoader();
    I.waitForInvisible(".webjetAnimatedLoader");
    Document.screenshot("/redactor/apps/seo/seo-stat-keywords-detail-page.png", 1500, 800);

    I.amOnPage("/apps/seo/admin/positions/");
    Document.screenshot("/redactor/apps/seo/seo-positions-page.png", 1500, 800);
    DT.filterContains("name", "Redakčný systém WebJET");
    DT.filterContains("domain", "www.webjetcms.sk");
    I.click("Redakčný systém WebJET");
    DT.waitForLoader();
    I.waitForInvisible(".webjetAnimatedLoader");
    DT.setDates(i18n.getDate("08/01/2023"), i18n.getDate("08/01/2024"), "#googlePoitionDataTable_extfilter");
    Document.screenshot("/redactor/apps/seo/seo-positions-details-page.png", 1500, 800);

    I.amOnPage("/apps/seo/admin/number-keywords/");
    Document.screenshot("/redactor/apps/seo/seo-number-keywords-page.png", 1500, 800);
});

Scenario("seo - screenshots webpage", ({ I, Document, DTE, Apps }) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();
    I.wait(8);

    I.switchTo("#DTE_Field_data-pageBuilderIframe");

    Apps.openAppPicker();
    Apps.openAppDetail("#components-seo-title", "SEO");
    Apps.addAppToPage();
    I.waitForVisible("#fieldInputS", 10);

    Document.screenshot("/redactor/apps/seo/seo-app.png");
});

