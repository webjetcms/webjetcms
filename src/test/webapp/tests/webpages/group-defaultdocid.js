Feature('webpages.group-defaultdocid');

const WebjetDteJsTree = require("../../pages/WebjetDteJsTree");

var auto_name, auto_folder, auto_webPage, auto_todo;

Before(({ I, login }) => {
     login('admin');
     I.amOnPage('/admin/v9/webpages/web-pages-list/');

     if (typeof auto_name=="undefined") {
          var randomNumber = I.getRandomText();
          auto_name = 'name-autotest-' + randomNumber;
          auto_folder = 'folder-autotest-' + randomNumber;
          auto_webPage = 'webpage-autotest-' + randomNumber;
          auto_todo = 'TODO-autotest-' + randomNumber;
     }

});

const pageRows = '#datatableInit tbody tr';
const defaultPages = pageRows + '.is-default-page';

async function checkNewFolder(I, name) {
     I.waitForText(name, 10, '#SomStromcek');
     I.jstreeClick(name, true);
     I.waitForText(name, 10, '#datatableInit tbody');
     const ids = await I.grabAttributeFromAll(pageRows, 'id');
     I.assertEqual(ids.length, 1, `Expected one automatically created page in ${name}, found IDs: ${ids.join(', ')}`);
     I.seeElement(locate(defaultPages).withText(name));
}

Scenario('Hlavna stranka priecinka @singlethread', async ({ I, DT, DTE }) => {
     I.amOnPage('/admin/v9/webpages/web-pages-list/?groupid=0');
     I.waitForText('Webové stránky', 10);
     DT.resetTable();

     // 1. pridanie noveho priecinka folder-autotest
     I.say('1. Pridanie noveho priecinka folder-autotest');
     I.click(DT.btn.tree_add_button);
     DTE.waitForEditor("groups-datatable");
     I.fillField('#DTE_Field_groupName', auto_folder);
     I.groupSetRootParent();
     DTE.save();
     await checkNewFolder(I, auto_folder);

     // 2. pridanie noveho priecinka name-autotest
     I.say('2. Pridanie noveho priecinka name-autotest');
     I.refreshPage();
     I.waitForText('Webové stránky', 10);
     I.click(DT.btn.tree_add_button);
     DTE.waitForEditor("groups-datatable");
     I.fillField('#DTE_Field_groupName', auto_name);
     I.groupSetRootParent();
     DTE.save();

     // 3. kontrola nastavenia hlavnej stranky priecinka name-autotest = rovnaka ako nazov
     I.say('3. kontrola nastavenia hlavnej stranky priecinka name-autotest');
     await checkNewFolder(I, auto_name);

     // 4. pridanie novej stranky
     I.say('4. Priradenie novej stranky priecinku name-autotestu');
     I.click(DT.btn.add_button);
     DTE.waitForEditor();
     I.wait(2);
     // pridanie obsahu
     I.clickCss("#pills-dt-datatableInit-content-tab");
     await DTE.fillCkeditor('<p>This is an autotest</p>');
     // pridanie nazvu web stranky a polozky v menu
     I.click(locate('#pills-dt-datatableInit-basic-tab').withText('Základné'));
     I.fillField('#DTE_Field_title', auto_webPage);
     I.forceClick('#DTE_Field_navbar');
     I.fillField('#DTE_Field_navbar', auto_webPage);
     I.forceClick('Pridať', '#datatableInit_modal');

     DTE.waitForLoader();
     DT.resetTable();

     I.waitForText(auto_webPage, 10, '#datatableInit tbody');
     I.seeNumberOfElements(pageRows, 2);

     // 5. zmena hlavnej stranky z daneho priecinka
     I.say('5. Zmena hlavnej stranky priecinka name-autotest z tohoto priecinka');
     I.click('.btn.btn-sm.buttons-selected.buttons-edit.btn-warning');
     I.waitForText(auto_name, 10);
     I.click(locate('#editorAppDTE_Field_editorFields-defaultDocDetails').find('.btn.btn-outline-secondary.btn-webjet-jstree-item-edit'));
     // nejde vybrat priecinok, len webstranku
     const rootInPicker = locate(WebjetDteJsTree.tree + ' li.jstree-closed').withChild(locate('a.jstree-anchor').withTextEquals(auto_name));
     I.waitForVisible(rootInPicker, 10);
     I.click(rootInPicker.find('a.jstree-anchor'));
     I.waitForText('Vyberte web stránku', 10);
     I.click('.toast-close-button');
     // vyberie web stranku z priecinka name-autotest
     I.click(rootInPicker.find('.jstree-ocl'));
     const pageInPicker = locate(WebjetDteJsTree.tree + ' li.jstree-leaf > a.jstree-anchor').withTextEquals(auto_webPage);
     I.waitForVisible(pageInPicker, 10);
     I.click(pageInPicker);
     I.waitForInvisible(WebjetDteJsTree.tree, 10);
     DTE.save();
     I.wait(1);
     I.amOnPage('/admin/v9/webpages/web-pages-list/?groupid=0'); // musim refreshnut stranku, pretoze v tomto kroku WJ prestane reagovat
     I.waitForText('Webové stránky', 10);
     DT.waitForLoader();
     I.jstreeClick(auto_name, true);
     I.waitForText(auto_webPage, 10, defaultPages);
     I.seeNumberOfElements(defaultPages, 1);

     // 6. zmena hlavnej stranky z ineho priecinka
     I.say('6. Zmena hlavnej stranky name-autotest z priecinka folder-autotest');
     I.click('.btn.btn-sm.buttons-selected.buttons-edit.btn-warning');
     I.waitForText(auto_folder, 10);
     // vyber web stranku z priecinka folder-autotest
     I.click(locate('#editorAppDTE_Field_editorFields-defaultDocDetails').find('.btn.btn-outline-secondary.btn-webjet-jstree-item-edit'));
     I.waitForElement(WebjetDteJsTree.tree);
     I.click(locate(WebjetDteJsTree.tree + ' li.jstree-closed').withChild(locate('a.jstree-anchor').withTextEquals(auto_folder)).find('.jstree-ocl'));
     const otherPageInPicker = locate(WebjetDteJsTree.tree + ' li.jstree-leaf > a.jstree-anchor').withTextEquals(auto_folder);
     I.waitForVisible(otherPageInPicker, 10);
     I.click(otherPageInPicker);
     I.waitForInvisible(WebjetDteJsTree.tree, 10);
     I.waitForText(auto_folder, 10);
     DTE.save();
     I.waitForText('Webové stránky', 10);
     I.waitForText(auto_webPage, 10, '#datatableInit tbody');
     I.waitForInvisible(defaultPages, 10);

     // 7.vymazanie vytvorenych priecinkov // TODO vymazanie priecinkov zatial nefunguje
     I.say('7. Vymazanie vytvorenych priecinkov');
     // zmazanie folder-autotest
     I.refreshPage();
     I.waitForText('Webové stránky', 10);
     I.wait(4);
     I.click(locate('.jstree-anchor').withText(auto_folder));
     I.wait(2);
     I.clickCss('div.tree-col .btn.btn-sm.buttons-selected.buttons-remove.btn-danger.buttons-divider');
     I.wait(1);
     I.click('Zmazať', "#groups-datatable_modal");
     DTE.waitForLoader();
     DTE.waitForModalClose("groups-datatable_modal");
     I.dontSee('Chyba: niektoré polia neobsahujú správne hodnoty. Skontrolujte všetky polia na chybové hodnoty (aj v jednotlivých kartách).');
     I.waitForText('Webové stránky', 10);
     DT.waitForLoader();
     I.waitForInvisible(locate('#SomStromcek a.jstree-anchor').withText(auto_folder), 20);
     I.dontSee(auto_folder);
     I.wait(1);
     // zmazanie name-autotest
     I.click(locate('.jstree-anchor').withText(auto_name));
     DT.waitForLoader();
     I.clickCss('div.tree-col .btn.btn-sm.buttons-selected.buttons-remove.btn-danger.buttons-divider');
     I.wait(1);
     I.click('Zmazať', "#groups-datatable_modal");
     DTE.waitForModalClose("groups-datatable_modal");
     DT.waitForLoader();
     I.dontSee('Chyba: niektoré polia neobsahujú správne hodnoty. Skontrolujte všetky polia na chybové hodnoty (aj v jednotlivých kartách).');
     I.waitForText('Webové stránky', 10);
     I.waitForInvisible(locate('#SomStromcek a.jstree-anchor').withText(auto_name), 20);
     I.dontSee(auto_name);
});

Scenario('Ulozenie prazdnej stranky', async ({ I, DT, DTE }) => {
     I.waitForText('Webové stránky', 10);
     I.jstreeClick("Test stavov");
     I.jstreeClick("Tento nie je interný");
     I.click(DT.btn.add_button);
     DTE.waitForEditor();
     DTE.waitForCkeditor();
     I.executeScript(() => window.webpagesDatatable.EDITOR.one('submitSuccess', (event, json) => {
          window.emptyPageAutotestId = json.data[0].docId;
     }));
     DTE.save('datatableInit', true);
     I.dontSee('Target object must not be null');
     const docId = await I.executeScript(() => window.emptyPageAutotestId);
     I.assertTrue(Number.isInteger(docId) && docId > 0, 'Saving the empty page must return its document ID.');

     DT.filterId('id', String(docId), '#datatableInit_wrapper');
     const row = `#datatableInit tbody tr[id='${docId}']`;
     I.waitForText('Nová web stránka', 10, row);
     if (await I.grabNumberOfVisibleElements(row + '.selected') === 0) I.clickCss(row + ' td.dt-select-td');
     I.assertDeepEqual(await I.executeScript(() => window.webpagesDatatable.rows({ selected: true }).ids().toArray()), [String(docId)]);
     // Capture the preview triggered by opening the dialog, including errors returned with HTTP 200.
     await I.retry(0).usePlaywrightTo('check the deletion preview for the new page', async ({ page }) => {
          const [response] = await Promise.all([
               page.waitForResponse(r => r.request().method() === 'POST' && new URL(r.url()).pathname === '/admin/rest/web-pages/deletion-preview'),
               page.locator('#datatableInit_wrapper button.buttons-remove').click()
          ]);
          if (!response.ok()) throw new Error(`Deletion preview for page ${docId} returned HTTP ${response.status()}`);
          const preview = await response.json();
          if (preview.error || !Array.isArray(preview.items) || typeof preview.hiddenMirrors !== 'boolean') {
               throw new Error(`Deletion preview for page ${docId}: ${preview.error || 'invalid preview response'}`);
          }
     });
     const confirm = '#datatableInit_modal .DTE_Form_Buttons button.btn-danger';
     I.waitForVisible(confirm + ':enabled', 10);
     I.clickCss(confirm);
     DTE.waitForModalClose();
     I.waitForInvisible(row, 15);
});

Scenario('Chybne texty', ({ I, DTE, DT }) => {
     // Zalozka SABLONA - title pre 'Volne objekty' je v anglictine 'Nothing selected'
     I.waitForText('Webové stránky', 10);
     I.jstreeClick("Test stavov");
     I.jstreeClick("Tento nie je interný");
     I.wait(1);
     I.click(DT.btn.add_button);
     DTE.waitForEditor();
     I.waitForElement(locate('#pills-dt-datatableInit-basic-tab.active'), 10);

     I.clickCss('#pills-dt-datatableInit-template-tab');
     I.dontSee('Nothing selected');

     // Zalozka PEREX - chybajuca diakritika v 'Znacky' => dalsia perex skupina
     I.clickCss('#pills-dt-datatableInit-perex-tab');
     I.waitForElement("label[for=DTE_Field_perexGroups]", 10);
     I.scrollTo("label[for=DTE_Field_perexGroups]");
     I.see('ďalšia perex skupina');
     I.dontSee('dalsia perex skupina');

     // Zalozka VOLITELNE POLIA - polka nazvu labela v anglictine 'Alternatívny title'
     I.clickCss('#pills-dt-datatableInit-fields-tab');
     I.see('SEO titulok');
     I.dontSee('Alternatívny title');
     I.forceClick('Zrušiť', '#datatableInit_modal');

     // v modalnom okne pre upravu web stranky nefunguje tlacidlo otaznika "?" - po kliknuti nan sa nic nestane
     // WJ prestava reagovat po ulozeni hlavnej webstranky z ineho priecinka - po kroku 6. v 1. scenari => cela obrazovka stmavne a na nic sa neda kliknut -> pomaha len refresh stranky
});
