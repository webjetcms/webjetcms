Feature('webpages.keyphrases');

const tree = require('../../pages/WebjetDteJsTree');
const xlsx = require('xlsx');
const keywords = '/apps/seo/admin/management-keywords/';
const groupUrl = '/admin/v9/webpages/web-pages-list/?groupid=';
const pages = groupUrl + (process.env.CODECEPT_PHRASE_GROUP || '67');
const field = '.wj-editor-review__phrase input';
const table = '#managementKeywordsDataTable';
const phraseDetail = 'button[data-metric="phraseCount"]';
let title, names, pageId, path;

Before(({ login, I }) => {
    login('admin');
    if (!title) {
        title = 'autotest-phrases-' + I.getRandomText();
        names = ['alpha', 'beta', 'gamma'].map(name => name + ' ' + title);
    }
});

function openPanel(I, DTE) {
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.clickCss('.wj-editor-review-toggle');
    I.waitForVisible('.wj-editor-review__snippet', 45);
    I.clickCss('.review-key');
    I.waitForVisible(field);
}

async function rows(I, DT) {
    I.amOnPage(keywords);
    DT.waitForLoader();
    DT.filterContains('name', title);
    DT.waitForLoader();
    return I.executeScript(() => managementKeywordsDataTable.rows().data().toArray());
}

async function historyIds(I) {
    return I.executeScript(async id => {
        const result = await window.$.get('/admin/rest/web-pages/history/all', { docId: id });
        return result.content.map(row => row.id).sort();
    }, pageId);
}

Scenario('Create a page with three phrases and check the same assignments in SEO', async ({ I, DT, DTE, Document }) => {
    Document.setEditorMode('standard');
    I.amOnPage(pages);
    DT.waitForLoader();
    I.click(DT.btn.add_button);
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-basic-tab');
    DTE.fillField('title', title);
    DTE.fillField('navbar', title);
    I.clickCss('#pills-dt-datatableInit-content-tab');
    await DTE.fillCkeditor('<h1>' + title + '</h1><p>' + names[0] + '</p>');
    openPanel(I, DTE);
    I.fillField(field, names.join(', ') + ', ' + 'x'.repeat(101));
    DTE.save();
    I.waitForVisible(field + '[aria-invalid=true]');
    I.see('100 znakov', '.wj-editor-review__phrase');
    I.fillField(field, names.join(', ') + ', ' + names[0].toUpperCase());
    I.pressKey('Enter');
    I.waitForVisible(phraseDetail, 45);
    I.see('3', phraseDetail);
    DTE.save();
    I.waitForInvisible('#datatableInit_modal', 15);
    const saved = await rows(I, DT);
    I.assertEqual(saved.length, 3);
    pageId = saved[0].docId;
    path = saved[0].webPage.fullPath;
    I.assertAbove(pageId, 0);
    for (const row of saved) {
        I.assertEqual(row.docId, pageId);
        I.assertFalse(row.trackPosition);
        I.assertEqual(row.searchBot, 'google.sk');
        I.assertEqual(row.webPage.title, title);
    }
    DT.filterContains('webPage', title);
    DT.waitForLoader();
    I.seeNumberOfElements(table + ' tbody tr', 3);
    I.seeElement(table + ' a[href$="docid=' + pageId + '"]');
    const linkedPage = table + ' a[href$="docid=' + pageId + '"]';
    DT.filterEquals('webPage', title.slice(0, -4));
    DT.waitForLoader();
    I.dontSeeElement(linkedPage);
    DT.filterStartsWith('webPage', title.slice(0, -4));
    DT.waitForLoader();
    I.seeNumberOfElements(linkedPage, 3);
    DT.filterEndsWith('webPage', title.slice(-8));
    DT.waitForLoader();
    I.seeNumberOfElements(linkedPage, 3);
    DT.filterEquals('webPage', title);
    DT.waitForLoader();
    I.seeNumberOfElements(linkedPage, 3);
});

async function importPhrases(I, DT, DTE, file, update = false) {
    I.clickCss('button[data-dtbtn=import]');
    DTE.waitForModal('datatableImportModal');
    I.attachFile('#insert-file', file);
    I.waitForEnabled('#submit-import', 5);
    if (update) {
        I.click('Aktualizovať existujúce záznamy');
        I.waitForVisible('#dt-import-update-by-column');
        I.assertEqual(await I.grabValueFrom('#dt-settings-update-by-column'), 'id');
        I.dontSeeElementInDOM('#dt-settings-update-by-column option[value="webPage"]');
    }
    I.clickCss('#submit-import');
    DTE.waitForModalClose('datatableImportModal');
    DT.waitForLoader();
}

Scenario('Excel restores page paths without a domain column and updates only tracking by ID', async ({ I, DT, DTE }) => {
    const original = await rows(I, DT);
    I.assertDeepEqual(original.map(row => row.name).sort(), names);
    I.assertTrue(original.every(row => row.docId === pageId));
    const versions = await historyIds(I);
    const exported = '../../../build/test/downloads/' + title + '.xlsx';
    I.clickCss(table + '_wrapper button.buttons-select-all');
    I.clickCss('button[data-dtbtn=export]');
    DTE.waitForModal('datatableExportModal');
    await I.usePlaywrightTo('save the exported phrases before reimporting them', async ({ page }) => {
        const [download] = await Promise.all([page.waitForEvent('download'), page.locator('#submit-export').click()]);
        await download.saveAs(exported);
    });
    DTE.waitForModalClose('datatableExportModal');

    I.clickCss(table + '_wrapper button.buttons-remove');
    I.waitForVisible('div.DTE_Action_Remove');
    I.click('Zmazať', 'div.DTE_Action_Remove');
    DT.waitForLoader();
    I.assertEqual((await rows(I, DT)).length, 0);
    const withoutDomain = '../../../build/test/downloads/' + title + '-pages.xlsx';
    const file = xlsx.readFile(exported);
    const sheet = file.SheetNames[0];
    const records = xlsx.utils.sheet_to_json(file.Sheets[sheet], { header: 1 });
    const domainColumn = records[0].findIndex(header => header.endsWith('|domain'));
    I.assertAbove(domainColumn, -1);
    file.Sheets[sheet] = xlsx.utils.aoa_to_sheet(records.map(row => row.filter((_, index) => index !== domainColumn)));
    xlsx.writeFile(file, withoutDomain);
    await importPhrases(I, DT, DTE, withoutDomain);
    I.waitForText(names[2], 15, table);
    const restored = await rows(I, DT);
    I.assertDeepEqual(restored.map(row => row.name).sort(), names);
    I.assertTrue(restored.every(row => row.docId === pageId && row.webPage.fullPath === path && !row.trackPosition));

    I.assertTrue(restored.every(row => row.domain && row.domain === original[0].domain));

    const partial = '../../../build/test/downloads/' + title + '-tracking.xlsx';
    const book = xlsx.utils.book_new();
    const data = restored.map(row => ({ id: row.id, trackPosition: 'Áno' }));
    xlsx.utils.book_append_sheet(book, xlsx.utils.json_to_sheet(data), 'SEO');
    xlsx.writeFile(book, partial);
    await importPhrases(I, DT, DTE, partial, true);
    const updated = await rows(I, DT);
    I.assertEqual(updated.length, restored.length);
    for (const before of restored) {
        const after = updated.find(row => row.id === before.id);
        I.assertTrue(after.trackPosition);
        for (const key of ['name', 'domain', 'searchBot', 'docId']) I.assertEqual(after[key], before[key]);
    }
    I.assertDeepEqual(await historyIds(I), versions);
});

Scenario('The chart reuses the table response and leaves row links in their original order', async ({ I, DT }) => {
    I.amOnPage('/apps/seo/admin/number-keywords/');
    DT.waitForLoader();
    I.waitForVisible('#numberKeywords-barKeywords canvas', 20);
    const report = await I.executeScript(() => {
        const requests = performance.getEntriesByType('resource').map(e => new URL(e.name).pathname)
            .filter(path => path.startsWith('/admin/rest/seo/number-keywords'));
        const rows = numberKeywordsDataTable.DATA.json.data;
        return {
            requests,
            ordered: rows.every((row, i) => row.order === i + 1),
            expected: [...rows].sort((a, b) => b.numberOfKeywords - a.numberOfKeywords).map(row => row.name),
            chart: barChartKeywordsNumber.chartData.map(row => row.name)
        };
    });
    I.assertEqual(report.requests.length, 1);
    I.assertFalse(report.requests[0].includes('barChartData'));
    I.assertTrue(report.ordered);
    I.assertTrue(report.chart.includes(names[0].toLowerCase()));
    I.assertDeepEqual(report.chart, report.expected);
});

Scenario('Cancel, edit from SEO, reload, remove one phrase, then clear the field', async ({ I, DT, DTE }) => {
    const original = (await rows(I, DT)).sort((a, b) => a.id - b.id);
    I.assertEqual(original.length, 3);
    const ordered = original.map(row => row.name);
    const url = '/admin/v9/webpages/web-pages-list/?docid=' + pageId;
    I.clickCss(table + ' a[href$="docid=' + pageId + '"]');
    openPanel(I, DTE);
    I.seeInField(field, ordered.join(', '));
    I.fillField(field, title);
    I.pressKey('Enter');
    I.waitForVisible(phraseDetail, 45);
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
    I.assertEqual((await rows(I, DT)).length, 3);
    const versions = await historyIds(I);
    I.assertAbove(versions.length, 0);
    I.click(ordered[2], table);
    DTE.waitForEditor('managementKeywordsDataTable');
    const changed = 'delta ' + title;
    DTE.fillField('name', 'delta, ' + title);
    DTE.save();
    I.waitForText('Zadajte jednu frázu', 15, '#managementKeywordsDataTable_modal .DTE_Form_Error');
    DTE.fillField('name', 'delta   ' + title);
    DTE.save();
    I.waitForText(changed, 15, table);
    I.assertDeepEqual(await historyIds(I), versions);
    I.amOnPage(url);
    openPanel(I, DTE);
    I.seeInField(field, [ordered[0], ordered[1], changed].join(', '));
    I.fillField(field, [ordered[1], ordered[0]].join(', '));
    DTE.save();
    const remaining = await rows(I, DT);
    I.assertDeepEqual(remaining.map(row => row.id).sort((a, b) => a - b), original.slice(0, 2).map(row => row.id));
    I.amOnPage(url);
    openPanel(I, DTE);
    I.seeInField(field, ordered.slice(0, 2).join(', '));
    I.fillField(field, '');
    DTE.save();
    I.assertEqual((await rows(I, DT)).length, 0);
});

Scenario('Create a standalone phrase and assign it to a page', async ({ I, DT, DTE }) => {
    const name = 'standalone ' + title;
    await rows(I, DT);
    const versions = await historyIds(I);
    I.clickCss('button.buttons-create');
    DTE.waitForEditor('managementKeywordsDataTable');
    DTE.fillField('name', name);
    const address = 'https://www.autotest.invalid/';
    DTE.fillField('searchBot', 'bing.com');
    DTE.fillField('domain', '');
    DTE.save();
    I.waitForText('Skontrolujte názov, vyhľadávač', 15, '#managementKeywordsDataTable_modal .DTE_Form_Error');
    DTE.fillField('domain', address);
    const tracking = '.DTE_Field_Name_trackPosition input[type="checkbox"]';
    I.seeCheckboxIsChecked(tracking);
    I.clickCss(tracking);
    DTE.save();
    I.waitForText(name, 15, table);
    I.see('Nepriradená', table);
    I.see('–', table + ' tbody tr td:last-child');
    const [standalone] = await rows(I, DT);
    I.assertEqual(standalone.domain, address);
    I.assertFalse(standalone.trackPosition);
    I.assertEqual(standalone.searchBot, 'bing.com');
    I.click(name, table);
    DTE.waitForEditor('managementKeywordsDataTable');
    I.clickCss('webjet-dte-jstree .btn-webjet-jstree-item-edit');
    for (const folder of path.split('/').filter(Boolean).slice(0, -1)) {
        const expand = locate(tree.tree + ' li.jstree-closed').withText(folder).first().find('i.jstree-ocl').first();
        I.waitForVisible(expand, 10);
        I.click(expand);
    }
    const target = locate(tree.anchors).withText(title);
    I.waitForVisible(target);
    I.click(target);
    I.waitForInvisible(tree.modal);
    DTE.save();
    I.waitForVisible(table + ' a[href$="docid=' + pageId + '"]');
    const [linked] = await rows(I, DT);
    I.assertEqual(linked.id, standalone.id);
    I.assertEqual(linked.docId, pageId);
    I.assertEqual(linked.searchBot, 'bing.com');
    I.assertDeepEqual(await historyIds(I), versions);
});

Scenario('SEO without pageSave can read positions and unlink a phrase but cannot save it with a page', async ({ I, DT, DTE }) => {
    const name = 'standalone ' + title;
    I.amOnPage('/apps/seo/admin/positions/?removePerm=pageSave');
    DT.waitForLoader();
    DT.filterContains('name', name);
    I.waitForText(name, 15, '#positionsDataTable');
    I.see('–', '#positionsDataTable tbody tr td:last-child');
    I.click(name, '#positionsDataTable');
    I.waitForText(name, 15, 'span.seoPageTitle');

    const [linked] = await rows(I, DT);
    I.assertEqual(linked.docId, pageId);
    DT.filterContains('webPage', title);
    I.waitForText(name, 15, table);
    I.click(name, table);
    DTE.waitForEditor('managementKeywordsDataTable');
    DTE.fillField('name', 'denied ' + title);
    DTE.save();
    I.waitForText('Nemáte právo na editáciu web stránky', 15, '#managementKeywordsDataTable_modal .DTE_Form_Error');
    I.openNewTab();
    const [unchanged] = await rows(I, DT);
    I.assertEqual(unchanged.name, name);
    I.assertEqual(unchanged.docId, pageId);
    I.closeCurrentTab();
    DTE.fillField('name', name);
    I.clickCss('webjet-dte-jstree .btn-webjet-jstree-item-remove');
    DTE.save('managementKeywordsDataTable', true);
    const [unlinked] = await rows(I, DT);
    I.see('Nepriradená', table);
    I.assertEqual(unlinked.id, linked.id);
    I.assertFalse(!!unlinked.docId);
    I.assertFalse(unlinked.trackPosition);
    I.logout();
});

Scenario('A work copy updates SEO immediately and publishing it preserves a later SEO edit', async ({ I, DT, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + pageId);
    openPanel(I, DTE);
    const submitted = 'draft ' + title;
    I.fillField(field, submitted);
    I.checkOption('#webpagesSaveCheckbox');
    // Type after the panel has prepared the outgoing list, before the draft response arrives.
    const draft = submitted + ' edited';
    I.executeScript(({ selector, value }) => {
        const editor = window.webpagesDatatable.EDITOR;
        const input = document.querySelector(selector);
        editor.one('preSubmit', () => {
            input.value = value;
            input.dispatchEvent(new Event('input', { bubbles: true }));
        });
        editor.one('submitSuccess', (event, json) => {
            input.dataset.savedPhrase = json.data[0].editorFields.seoKeyphrases.join(', ');
        });
    }, { selector: field, value: draft });
    DTE.save();
    I.waitForVisible(field + '[data-saved-phrase]');
    I.assertEqual(await I.grabAttributeFrom(field, 'data-saved-phrase'), submitted);
    I.seeInField(field, draft);
    I.checkOption('#webpagesSaveCheckbox');
    DTE.save();
    DTE.waitForLoader();
    I.openNewTab();
    const before = await rows(I, DT);
    I.assertFalse(before.some(row => row.docId === pageId && row.name === submitted));
    const linked = before.find(row => row.docId === pageId && row.name === draft);
    I.assertTrue(!!linked);
    const versions = await historyIds(I);
    I.click(draft, table);
    DTE.waitForEditor('managementKeywordsDataTable');
    const changed = 'current ' + title;
    DTE.fillField('name', changed);
    DTE.save();
    I.waitForText(changed, 15, table);
    I.assertDeepEqual(await historyIds(I), versions);
    // Opening the original page revision must also show the latest assignment.
    const older = await I.executeScript(async ({ id, historyId }) => {
        const page = await window.$.get('/admin/rest/web-pages/' + id, { historyId });
        return page.editorFields.seoKeyphrases;
    }, { id: pageId, historyId: Math.min(...versions) });
    I.assertDeepEqual(older, [changed]);
    I.closeCurrentTab();
    I.waitForVisible(field);
    I.uncheckOption('#webpagesSaveCheckbox');
    DTE.save();
    I.waitForInvisible('#datatableInit_modal', 15);
    const current = await rows(I, DT);
    I.assertTrue(current.some(row => row.docId === pageId && row.id === linked.id && row.name === changed));
    I.assertFalse(current.some(row => row.name === draft));
});

async function trashUrl(I) {
    const trash = await I.executeScript(async () => (await window.$.get('/admin/rest/groups/tree/trash')).groupId);
    I.assertAbove(trash, 0);
    return groupUrl + trash + '#pills-trash';
}

async function deletePagesByTitle(I, DT, DTE, url) {
    I.amOnPage(url);
    DT.waitForLoader();
    if (url !== pages) I.waitForVisible('#pills-trash-tab.active', 20);
    DT.filterEquals('title', title);
    DT.waitForLoader();
    const own = locate('#datatableInit tbody tr').withText(title);
    if (!await I.grabNumberOfVisibleElements(own)) return;
    // A mirrored folder may have produced more than one disposable page in Trash.
    const listed = await I.executeScript(() => window.jQuery('#datatableInit').DataTable().rows().data().toArray().map(row => row.title));
    I.assertTrue(listed.length > 0 && listed.every(name => name === title));
    I.clickCss('#datatableInit_wrapper button.buttons-select-all');
    I.click(DT.btn.delete_button);
    I.waitForVisible('div.DTE_Action_Remove');
    I.waitForEnabled('div.DTE_Action_Remove button.btn-primary', 20);
    DTE.save();
    DT.waitForLoader();
    I.waitForInvisible(own, 20);
}

Scenario('Restoring a page from Trash keeps the original keyword and its tracking settings', async ({ I, DT, DTE }) => {
    const before = (await rows(I, DT)).find(row => row.docId === pageId);
    I.assertTrue(!!before);
    const trash = await trashUrl(I);
    await deletePagesByTitle(I, DT, DTE, pages);
    I.amOnPage(trash);
    DT.waitForLoader();
    I.waitForVisible('#pills-trash-tab.active', 20);
    DT.filterId('id', String(pageId), '#datatableInit_wrapper');
    DT.waitForLoader();
    I.waitForText(title, 15, '#datatableInit tbody');
    I.click(locate('#datatableInit tbody tr').withText(title).find('td.dt-select-td'));
    I.click(DT.btn.recovery_button);
    I.waitForText('Stránka bola úspešne obnovená', 15, 'div.toast-title');
    DT.waitForLoader();
    const after = (await rows(I, DT)).find(row => row.docId === pageId);
    I.assertEqual(after.id, before.id);
    I.assertEqual(after.name, before.name);
    I.assertEqual(after.trackPosition, before.trackPosition);
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + pageId);
    openPanel(I, DTE);
    I.seeInField(field, before.name);
    DTE.cancel();
});

Scenario('Remove the disposable page', async ({ I, DT, DTE, Document }) => {
    const ownRows = await rows(I, DT);
    const standalone = ownRows.find(row => !row.docId && row.name === 'standalone ' + title);
    if (standalone) {
        I.click(locate(table + ' tbody tr').withText(standalone.name).find('td.dt-select-td'));
        I.clickCss('button.buttons-remove');
        I.waitForVisible('div.DTE_Action_Remove');
        I.click('Zmazať', 'div.DTE_Action_Remove');
        DT.waitForLoader();
        I.waitForInvisible(locate(table + ' tbody tr').withText(standalone.name));
    }
    Document.resetPageBuilderMode();
    await deletePagesByTitle(I, DT, DTE, pages);
    await deletePagesByTitle(I, DT, DTE, await trashUrl(I));
    I.assertEqual((await rows(I, DT)).length, 0);
});

Scenario('SEO management checks the module permission', ({ DT }) => {
    DT.checkPerms('cmp_seo', keywords, 'managementKeywordsDataTable');
});
