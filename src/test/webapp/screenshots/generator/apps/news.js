Feature('apps.news');

Before(({ login }) => {
    login('admin');
});

Scenario('novinky', ({ I, DT, DTE, Document }) => {
    I.amOnPage("/apps/news/admin/");
    DT.waitForLoader("newsDataTable");

    I.waitForElement("#SomStromcek .jstree-anchor");
    I.clickCss('#SomStromcek a[title="/English/News"]');
    DT.waitForLoader("newsDataTable");

    Document.screenshot("/redactor/apps/news/admin-dt.png");

    I.click("Trhy sú naďalej vydesené");
    DTE.waitForEditor("newsDataTable");
    I.wait(10);
    Document.screenshot("/redactor/apps/news/admin-edit.png");

    //editor
    Document.screenshotAppEditor(10, "/redactor/apps/news/editor-dialog.png", function(Document, I, DT, DTE) {
        I.clickCss("#pills-dt-component-datatable-perex-tab");
        Document.screenshot("/redactor/apps/news/editor-dialog-perex.png");

        I.clickCss("#pills-dt-component-datatable-templates-tab");
        I.scrollTo(locate("label.custom-template").withChild(locate("span").withText("novinky")));
        I.click( locate("label.custom-template").withChild(locate("span").withText("novinky")) );
        Document.screenshot("/redactor/apps/news/editor-dialog-templates.png");

        I.clickCss("#pills-dt-component-datatable-news-tab");
        Document.screenshot("/redactor/apps/news/editor-dialog-newslist.png");

        I.clickCss("#pills-dt-component-datatable-basic-tab");
    }, 1280, 800);

    I.amOnPage("/zo-sveta-financii/?NO_WJTOOLBAR");
    Document.screenshot("/redactor/apps/news/news.png");
});

Scenario('News filter', ({ I, Apps, Document }) => {
    Apps.openAppEditor(10);
    I.clickCss("#pills-dt-component-datatable-filter-tab");
    addFilter(I, "DOC_ID", "IN", "12, 34, 56");
    addFilter(I, "AUTHOR_ID", "<=", "123");
    addFilter(I, "DATE_CREATED", ">=", "01.10.2025");
    addFilter(I, "AVAILABLE", "=", "true");
    I.clickCss("#filtersTable .integer-list");
    Document.screenshot("/redactor/apps/news/editor-dialog-filter.png", 1280, 800);
    Apps.cancel();
});

function addFilter(I, docField, operator, value) {
    I.say("Adding filter");
    I.clickCss("button.btn-success");
    I.selectOption( locate("#filtersTable > tbody > tr:last-child").find("select.fieldSelect") , docField);
    I.selectOption( locate("#filtersTable > tbody > tr:last-child").find("td.operatorTd > select") , operator);
    if(value != null) {
        if ("true" === value || "false" === value) {
            I.selectOption( locate("#filtersTable > tbody > tr:last-child").find("td.valueTd > select") , value);
        } else {
            I.fillField( locate("#filtersTable > tbody > tr:last-child").find("td.valueTd > input") , value);
        }
    }
}
