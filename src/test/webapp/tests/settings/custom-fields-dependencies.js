Feature('settings.custom-fields-dependencies @singlethread');

const table = 'customFieldsDataTable';
const settingsUrl = '/admin/v9/settings/custom-fields/';
const templatesUrl = '/admin/v9/templates/temps-list/';
const groupsUrl = '/admin/v9/templates/temps-groups-list/';
const pagesUrl = '/admin/v9/webpages/web-pages-list/';
const templateClass = 'sk.iway.iwcm.doc.TemplateDetails';
let marker;

Before(({ I, login }) => {
    login('admin');
    if (!marker) marker = 'autotest-deps-' + I.getRandomText();
});

Scenario('Template group and installation dependencies', async ({ I, DT, DTE }) => {
    I.amOnPage('/admin/v9/settings/configuration/');
    I.clickCss('#configuration-view-all_anchor');
    DT.waitForLoader('configurationDatatable');
    DT.filterEquals('name', 'installName');
    I.click('installName', '#configurationDatatable');
    DTE.waitForEditor('configurationDatatable');
    const installName = await I.grabValueFrom('#DTE_Field_value');
    DTE.cancel('configurationDatatable');
    I.assertTrue(installName.length > 0);

    const groupNames = [marker + '-matching', marker + '-other'];
    for (const name of groupNames) {
        I.amOnPage(groupsUrl);
        DT.waitForLoader();
        DT.clickAddButton();
        DTE.waitForEditor();
        DTE.fillField('name', name);
        DTE.save();
    }
    const templateNames = [0, 1, 2].map(index => marker + '-' + index);
    let firstTemplateId;
    for (const [index, name] of templateNames.entries()) {
        I.amOnPage(templatesUrl);
        DT.waitForLoader();
        DT.clickAddButton();
        DTE.waitForEditor();
        DTE.fillField('tempName', name);
        DTE.selectOption('templatesGroupId', groupNames[index === 2 ? 1 : 0]);
        DTE.fillField('forward', 'default/subpage.jsp');
        DTE.save();
        DT.filterEquals('tempName', name);
        if (index === 0) firstTemplateId = (await I.grabTextFrom('#datatableInit tbody td.dt-select-td')).trim();
    }

    I.amOnPage(pagesUrl + '?groupid=0');
    I.createFolderStructure(marker, false);
    const pageIds = [];
    for (const name of templateNames) {
        DT.clickAddButton();
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-basic-tab');
        DTE.fillField('title', name);
        DTE.fillField('navbar', name);
        I.uncheckOption('#DTE_Field_available_0');
        I.clickCss('#pills-dt-datatableInit-template-tab');
        DTE.selectOption('tempId', name);
        DTE.save();
        DT.filterEquals('title', name);
        pageIds.push((await I.grabTextFrom('#datatableInit tbody td.dt-select-td')).trim());
    }

    openSettings(I, DT);
    I.dontSeeElement('#customFieldsDataTable_wrapper [data-dtbtn="celledit"]');
    DT.clickAddButton(table);
    DTE.waitForEditor(table);
    DTE.fillField('className', 'sk.iway.iwcm.doc.DocDetails');
    DTE.selectOption('alphabet', 'T');
    DTE.selectOption('type', 'Text');
    DTE.fillField('label', marker);
    DTE.fillField('tooltip', marker);
    I.clickCss('#pills-dt-customFieldsDataTable-bonus-tab');
    I.dontSeeElement('.DTE_Field_Name_templatesGroupId');
    DTE.fillField('bonusClassName', templateClass);
    I.fillField('#DTE_Field_bonusEntityId', firstTemplateId);
    I.seeElementInDOM('#DTE_Field_templatesGroupId:disabled');
    I.fillField('#DTE_Field_bonusEntityId', '');
    I.seeElementInDOM('#DTE_Field_templatesGroupId:enabled');
    DTE.selectOption('templatesGroupId', groupNames[0]);
    I.seeElementInDOM('#DTE_Field_bonusEntityId:disabled');
    I.seeElementInDOM('#DTE_Field_entityId:enabled');
    DTE.fillField('bonusClassName', 'sk.iway.iwcm.doc.GroupDetails');
    I.dontSeeElement('.DTE_Field_Name_templatesGroupId');
    I.seeElementInDOM('#DTE_Field_installName:enabled');
    DTE.fillField('bonusClassName', templateClass);
    I.seeInField('#DTE_Field_templatesGroupId', '0');
    DTE.selectOption('templatesGroupId', groupNames[0]);
    DTE.fillField('installName', '  ' + installName + '  ');
    DTE.save(table, true);

    openSettings(I, DT);
    I.assertEqual(await countFixtureRows(I, table, 'tooltip'), 1);
    I.clickCss('#customFieldsDataTable tbody td.dt-select-td');
    I.clickCss('#customFieldsDataTable_wrapper button.btn-duplicate');
    DTE.waitForEditor(table);
    I.clickCss('#pills-dt-customFieldsDataTable-bonus-tab');
    DTE.fillField('installName', installName.toUpperCase());
    // Duplicate errors are attached to the entity fields on the basic tab.
    I.clickCss('#pills-dt-customFieldsDataTable-basic-tab');
    DTE.save();
    I.waitForText('Kombinácia entity, voliteľného poľa a všetkých obmedzení na karte Závislé od musí byť jedinečná.',
        10, '#customFieldsDataTable_modal .DTE_Field_Name_className');
    DTE.cancel(table);

    const download = marker + '.xlsx';
    I.clickCss('#customFieldsDataTable_wrapper button[data-dtbtn=export]');
    DTE.waitForModal('datatableExportModal');
    await I.handleDownloads(download);
    I.clickCss('#submit-export');
    I.waitForFile('../../../build/test/' + download, 30);
    DTE.waitForModalClose('datatableExportModal');
    openSettings(I, DT);
    I.assertEqual(await countFixtureRows(I, table, 'tooltip'), 1);
    DT.deleteAll(table);
    DTE.waitForLoader();
    DT.waitForLoader(table);
    I.clickCss('#customFieldsDataTable_wrapper button[data-dtbtn=import]');
    DTE.waitForModal('datatableImportModal');
    I.attachFile('#insert-file', '../../../build/test/' + download);
    I.waitForEnabled('#submit-import', 10);
    I.clickCss('#submit-import');
    DTE.waitForModalClose('datatableImportModal');
    DT.waitForLoader(table);

    await editAndRestoreMixedDependencies(I, DT, DTE);

    for (const [entityId, group, templateId, installation, matches] of [
        ['', groupNames[0], '', installName, [true, true, false]],
        [pageIds[0], groupNames[0], '', installName, [true, false, false]],
        ['', '', firstTemplateId, installName, [true, false, false]],
        [pageIds[1], '', firstTemplateId, installName, [false, false, false]],
        [pageIds[1], groupNames[0], '', installName, [false, true, false]],
        [pageIds[0], groupNames[0], '', marker, [false, false, false]],
        [pageIds[0], '', '', '', [true, false, false]]
    ]) {
        openSettings(I, DT);
        I.clickCss('#customFieldsDataTable tbody td.dt-select-td');
        DT.clickEditButton(table);
        DTE.waitForEditor(table);
        I.seeInField('#DTE_Field_label', marker + '-edited');
        I.fillField('#DTE_Field_entityId', entityId);
        I.clickCss('#pills-dt-customFieldsDataTable-bonus-tab');
        if (!entityId && group) {
            I.seeInField('#DTE_Field_installName', installName.trim().toLowerCase());
            I.see(groupNames[0], '.DTE_Field_Name_templatesGroupId');
        }
        DTE.fillField('bonusClassName', '');
        I.fillField('#DTE_Field_bonusEntityId', '');
        DTE.fillField('bonusClassName', group || templateId ? templateClass : '');
        if (group) DTE.selectOption('templatesGroupId', group);
        if (templateId) I.fillField('#DTE_Field_bonusEntityId', templateId);
        DTE.fillField('installName', installation);
        DTE.save(table, true);
        for (const [index, pageId] of pageIds.entries()) {
            I.amOnPage(pagesUrl + '?docid=' + pageId);
            DTE.waitForEditor();
            I.clickCss('#pills-dt-datatableInit-fields-tab');
            const label = await I.grabTextFrom('#datatableInit_modal .DTE_Field_Name_fieldT label');
            I.assertEqual(label.includes(marker), matches[index], templateNames[index]);
            DTE.cancel();
        }
    }
});

Scenario('Cleanup dependency fixtures', async ({ I, DT, DTE }) => {
    await deleteRows(I, DT, DTE, settingsUrl, 'tooltip', table);
    I.amOnPage(pagesUrl + '?groupid=0');
    DT.waitForLoader();
    const folder = locate('#SomStromcek a.jstree-anchor').withText('name-autotest-' + marker);
    if (await I.grabNumberOfVisibleElements(folder) > 0) {
        I.deleteFolderStructure(marker);
    }
    await deleteRows(I, DT, DTE, templatesUrl, 'tempName');
    await deleteRows(I, DT, DTE, groupsUrl, 'name');
});

function openSettings(I, DT) {
    I.amOnPage(settingsUrl);
    DT.waitForLoader(table);
    DT.filterEquals('tooltip', marker);
}

async function editAndRestoreMixedDependencies(I, DT, DTE) {
    openSettings(I, DT);
    I.assertEqual(await countFixtureRows(I, table, 'tooltip'), 1);
    DT.clickAddButton(table);
    DTE.waitForEditor(table);
    DTE.fillField('className', 'sk.iway.iwcm.doc.DocDetails');
    DTE.selectOption('alphabet', 'S');
    DTE.selectOption('type', 'Text');
    DTE.fillField('label', marker);
    DTE.fillField('tooltip', marker + '-second');
    I.clickCss('#pills-dt-customFieldsDataTable-bonus-tab');
    DTE.fillField('installName', marker);
    DTE.save(table, true);

    DT.filterContainsForce('tooltip', marker);
    I.assertEqual(await countFixtureRows(I, table, 'tooltip'), 2);
    I.clickCss('#customFieldsDataTable_wrapper div.dt-scroll-headInner button.buttons-select-all');
    DT.clickEditButton(table);
    DTE.waitForEditor(table);
    I.clickCss('#pills-dt-customFieldsDataTable-bonus-tab');
    I.clickCss('.DTE_Field_Name_bonusClassName .multi-value');
    I.fillField('#DTE_Field_bonusClassName', 'sk.iway.iwcm.doc.GroupDetails');
    I.clickCss('.DTE_Field_Name_bonusClassName .multi-restore');
    I.waitForVisible('.DTE_Field_Name_bonusClassName .multi-value', 5);
    I.clickCss('#pills-dt-customFieldsDataTable-basic-tab');
    DTE.fillField('label', marker + '-edited');
    DTE.save(table, true);
}

// Check every row before using select-all for bulk edit or deletion.
async function countFixtureRows(I, tableId, field) {
    const values = await I.executeScript(({ tableId, field }) => {
        return $('#' + tableId).DataTable().rows({ search: 'applied' }).data().toArray().map(row => row[field]);
    }, { tableId, field });
    I.assertTrue(values.every(value => value === marker || value?.startsWith(marker + '-')), 'Only test fixtures can be selected');
    return values.length;
}

async function deleteRows(I, DT, DTE, url, field, tableId = 'datatableInit') {
    I.amOnPage(url);
    DT.waitForLoader(tableId);
    DT.filterContainsForce(field, marker);
    if (await countFixtureRows(I, tableId, field) > 0) {
        DT.deleteAll(tableId);
        DTE.waitForLoader();
        DT.waitForLoader(tableId);
    }
    I.dontSee(marker, '#' + tableId + ' tbody');
}
