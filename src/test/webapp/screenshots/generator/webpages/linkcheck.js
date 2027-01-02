Feature('webpages.link-check');

Before(({ I, login }) => {
    login('admin');
});

let groupId = 67;

Scenario('generovanie screenov',({ I, DTE, Document }) => {
    I.amOnPage("/admin/v9/webpages/linkcheck/?groupId=" + groupId);

    Document.screenshot("/redactor/webpages/linkcheck-datatable.png");

    I.amOnPage('/admin/v9/webpages/web-pages-list/?groupid=' + groupId);
    I.clickCss("#datatableInit_wrapper button.buttons-more-actions");

    Document.screenshotElement("#datatableInit_wrapper .dt-more-actions-menu .buttons-linkcheck", "/redactor/webpages/linkcheck-href-button.png");
});