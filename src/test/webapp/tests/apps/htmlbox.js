Feature('apps.htmlbox');

Before(({ login }) => {
    login('admin');
});

/* REMASTERED old tests */

Scenario("Bloky - test zobrazovania", ({ I }) => {
    I.amOnPage("/apps/bloky/");
    I.waitForElement(locate("h1").withText(("Bloky")));
    I.see("zmením text");
});

Scenario('Blocks - Content should include gallery component not snippet', ({ I, DT, DTE }) => {
    navigateToWebPagesList(I);
    createNewPage(I, DT, DTE);
    openContentEditor(I);
    selectContent(I, DTE, "Text s aplikáciou", "Šablóny");

    I.switchTo("#cke_1_contents > iframe");
    I.dontSee("!INCLUDE(/components/gallery/gallery.jsp");
    I.switchTo();
    I.clickCss(".btn.btn-preview");
    I.wait(2);
    I.switchToNextTab();
    I.dontSee("!INCLUDE(/components/gallery/gallery.jsp");
    I.closeCurrentTab();
});

Scenario('Blocks - Editing remote image should show a warning', ({ I, DT, DTE }) => {
    navigateToWebPagesList(I);
    createNewPage(I, DT, DTE);
    openContentEditor(I);
    selectContent(I, DTE, "content15.html ", "Predpripravený blok", "Content");

    I.say('Clicking on the inserted image');
    I.switchTo("#cke_1_contents > iframe");
    I.clickCss("#WebJETEditorBody div.image");

    I.say('Trying to edit the image');
    I.switchTo();
    I.waitForElement(".cke_button.cke_button__floatimageedit.cke_button_off", 10);
    I.clickCss(".cke_button.cke_button__floatimageedit.cke_button_off");

    I.say('Verifying that a warning appears about the remote image');
    I.switchToNextTab();
    I.seeElement(locate(".toast-title").withText("Chyba"));
    I.seeElement(locate(".toast-message").withText("Obrázok je na vzdialenom serveri, na ktorom nie je možné obrázok priamo upraviť. Pre jeho úpravu ho najskôr stiahnite a uložte na váš server."));
});

function navigateToWebPagesList(I) {
    I.say('Navigating to the web pages list in the admin panel');
    I.amOnPage('/admin/v9/webpages/web-pages-list/');
}

function createNewPage(I, DT, DTE) {
    I.say('Clicking the add button to create a new page');
    I.click(DT.btn.add_button);
    DTE.waitForEditor();
    I.wait(2);
}

function openContentEditor(I) {
    I.say('Switching to the content tab');
    I.clickCss('#pills-dt-datatableInit-content-tab');

    I.say('Opening the HTML box editor');
    I.waitForElement('.cke_button.cke_button__htmlbox.cke_button_off');
    I.clickCss('.cke_button.cke_button__htmlbox.cke_button_off');
}

function selectContent(I, DTE, contentName, blockType, blockName) {
    I.say(`Selecting content: ${contentName}`);
    I.switchTo('.cke_dialog_ui_iframe');
    I.waitForElement('#editorComponent', 10);
    I.switchTo('#editorComponent');

    DTE.selectOption("codeType", blockType);

    if (blockName) { DTE.selectOption("blockType", blockName); }

    I.switchTo('#previewIframe');

    I.clickCss(`.thumbImage[data-name="${contentName}"]`);

    I.say('Confirming content selection');
    I.switchTo();
    I.clickCss(".cke_dialog_ui_button_ok");
}

/* NEW tests */

Scenario('Test app visual and logic', ({ I, Apps }) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?groupid=64361");

    Apps.insertApp("Predpripravené bloky", '#components-htmlbox-title', null, false);
    I.switchTo('.cke_dialog_ui_iframe');
    I.switchTo('#editorComponent');

    var codeTypeOptions = ["Predpripravený blok", "Web stránka", "Šablóny"];
    I.say("Check code type options");
    checkAndSelect(I, "codeType", codeTypeOptions, "Predpripravený blok");

    var blockTypeOptions = ["Columns", "Contact", "Content", "Download", "Header"];
    I.say("Check block type options");
    checkAndSelect(I, "blockType", blockTypeOptions, "Content");

    I.say("Check and select generated blockType");
    I.switchTo('#previewIframe');
    I.forceClick(`.thumbImage[data-name="content01.html "]`);

    I.say("Save app and check inserted value");
    I.switchTo();
    I.clickCss(".cke_dialog_ui_button_ok");

    Apps.switchEditor('html');
    I.see('<section class="content1"');
    I.see('<h2 class="text-uppercase editContent"');
    I.see('url(/images/template/common/ublocks/content1.jpg);');
});

Scenario('Test app visual and logic 2', ({ I, DTE, Apps }) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?groupid=64361");

    Apps.insertApp("Predpripravené bloky", '#components-htmlbox-title', null, false);
    I.switchTo('.cke_dialog_ui_iframe');
    I.switchTo('#editorComponent');

    DTE.selectOption("codeType", "Šablóny");

    I.say("Check templates and choose one - as STATIC");
    I.switchTo('#previewIframe');
    I.forceClick(`.thumbImage[data-name="Normálna stránka"]`);

    I.say("Save app and check inserted value");
    I.switchTo();
    I.clickCss(".cke_dialog_ui_button_ok");

    Apps.switchEditor('html');
    I.see("<h1>Toto je nadpis stránky</h1>");
    I.see("<p>Lorem ipsum dolor sit amet, consectetuer");
});

Scenario('Test app visual and logic 3', async ({ I, DTE, Apps }) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?groupid=64361");

    Apps.insertApp("Predpripravené bloky", '#components-htmlbox-title', null, false);
    I.switchTo('.cke_dialog_ui_iframe');
    I.switchTo('#editorComponent');

    DTE.selectOption("codeType", "Šablóny");

    I.say("Check templates and choose one - as DYNAMIC link");
    I.clickCss("#DTE_Field_docStyle_1");
    I.switchTo('#previewIframe');
    I.forceClick(`.thumbImage[data-name="Normálna stránka"]`);

    I.say("Save app and check inserted value");
    I.switchTo();
    I.clickCss(".cke_dialog_ui_button_ok");

    Apps.switchEditor('html');
    I.see("!INCLUDE(/components/htmlbox/showdoc.jsp, docid=317)!");
    Apps.switchEditor('standard');

    I.say("Reopen app and test that DOC type of block is set, and page is pre-set too");
    Apps.openAppEditor();

    I.seeInField("#editorAppDTE_Field_docDetails input.form-control", '/System/Šablóny/Normálna stránka');
    I.switchTo("#previewIframe");
    I.seeElement("#WebJETEditor3Body");
    I.see("Toto je nadpis stránky");
    I.executeScript(() => document.getElementById("WebJETEditor3Body").setAttribute("data-autotest-preview", ""));

    const switchToBlockEditor = (pageEditorOpen = false) => {
        I.switchTo();
        I.waitForVisible(pageEditorOpen ? ".cke_dialog_footer[inert]:visible" : ".cke_dialog_footer:not([inert]):visible");
        I.switchTo('.cke_dialog_ui_iframe:visible');
        I.switchTo('#editorComponent');
    };
    const editPage = "#editorAppDTE_Field_docDetails .btn-webjet-jstree-item-edit-page";
    const tabCount = await I.grabNumberOfOpenTabs();
    const saveRoute = "**/admin/rest/web-pages/editor*";
    const notice = { type: "info", title: "Schvaľovanie", text: "Žiadosť o schválenie web stránky dostal: Tester Playwright", timeout: 60000 };
    let selectedPage, submitted;
    // Return the loaded page on save so the shared template stays untouched.
    await I.mockRoute(saveRoute, route => {
        if (route.request().method() !== "POST") return route.continue();
        submitted = route.request().postDataJSON();
        return route.fulfill({ json: { data: [selectedPage], notify: [notice] } });
    });
    try {
        for (const action of ["cancel", "save"]) {
            switchToBlockEditor();
            I.clickCss(editPage);
            I.waitForVisible("#modalIframe iframe#modalIframeIframeElement");
            I.switchTo("#modalIframeIframeElement");
            DTE.waitForEditor();
            selectedPage = await I.executeScript(() => window.webpagesDatatable.EDITOR.currentJson);
            I.assertEqual(selectedPage.docId, 317);
            I.seeInField("#DTE_Field_title", "Normálna stránka");
            I.assertEqual(await I.grabNumberOfOpenTabs(), tabCount);

            switchToBlockEditor(true);
            I.clickCss(action === "save" ? "#modalIframe .modal-footer-default-buttons .btn-primary" : "#modalIframe button.btn-close");
            await I.waitForInvisible("#modalIframe");
            I.seeNumberOfVisibleElements(locate(".toast-info .toast-message").withText(notice.text), action === "save" ? 1 : 0);
            I.seeInField("#editorAppDTE_Field_docDetails input.form-control", '/System/Šablóny/Normálna stránka');
            I.seeCheckboxIsChecked("#DTE_Field_docStyle_1");
            I.switchTo("#previewIframe");
            I.waitForElement(action === "save" ? "#WebJETEditor3Body:not([data-autotest-preview])" : "#WebJETEditor3Body[data-autotest-preview]");
            I.see("Toto je nadpis stránky");
        }
        I.assertEqual(submitted.action, "edit");
        I.assertDeepEqual(Object.keys(submitted.data), ["317"]);
    } finally {
        await I.stopMockingRoute(saveRoute);
    }

    switchToBlockEditor();
    I.clickCss("button.btn-webjet-jstree-item-remove");
    I.dontSeeElement(editPage);
    I.switchTo("#previewIframe");
    I.dontSeeElement("#WebJETEditor3Body");
    I.dontSee("Toto je nadpis stránky");
});

function checkAndSelect(I, selector, seeOptions, selectOption) {
    I.click(".DTE_Field_Name_" + selector + " button.dropdown-toggle");
    I.waitForVisible("div.dropdown-menu.show");
    seeOptions.forEach(option => {
        I.seeElement( locate("div.dropdown-menu.show").find( locate("a.dropdown-item > span").withText(option) ) );
    });
    if (selectOption) { I.click( locate("div.dropdown-menu.show").find( locate("a.dropdown-item > span").withText(selectOption) ) ); }
    I.waitForInvisible("div.dropdown-menu.show");
}