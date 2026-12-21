Feature('ai.ai-tools');

const table = 'aiToolsDataTable';
const modal = '#' + table + '_modal';
const inputTree = modal + ' .DTE_Field_Name_inputSchema .ai-tool-schema';
const outputTree = modal + ' .DTE_Field_Name_response .ai-tool-schema';

Before(({ I, login, DT }) => {
    login('admin');
    I.amOnPage('/admin/v9/settings/ai-tools/');
    I.uncheckOption('#ai-tool-group-by-controller');
    I.waitForVisible('#' + table, 10);
    DT.waitForLoader(table);
});

/** Verifies the folder-based creation example and the saved page schema without calling a write tool. */
Scenario('web page tool preview shows folder defaults are loaded by WebJET @screenshot', async ({ I, DT, DTE, Document }) => {
    Document.screenshot('/redactor/ai/tools/tools-datatable.png', 1440, 780);
    DT.filterEquals('name', 'webpages_add', '#' + table + '_wrapper');
    I.click('webpages_add', '#' + table + ' tbody');
    DTE.waitForEditor(table);
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/tools/tool-detail.png');
    I.clickCss('#pills-dt-' + table + '-input-tab');
    I.seeInField(modal + ' #DTE_Field_required', 'body, body.title, groupId');

    const example = JSON.parse(await I.grabValueFrom(modal + ' #DTE_Field_inputSchema'));
    I.assertDeepEqual(example, { body: { title: 'string' }, groupId: 1 });
    I.dontSeeElement(inputTree);
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/tools/tool-input-example.png');

    I.clickCss('label[for="ai-tool-input-view-schema"]');
    I.waitForVisible(inputTree, 10);
    I.seeElement(inputTree + ' details[data-property="body"][open]');
    I.seeElement(inputTree + ' [data-property="groupId"] .ai-tool-schema-required');
    I.seeElement(inputTree + ' [data-property="body.title"] .ai-tool-schema-required');
    I.see('string', inputTree + ' [data-property="body.data"] .ai-tool-schema-type');
    I.see('boolean', inputTree + ' [data-property="body.publish"] .ai-tool-schema-type');
    I.dontSeeElement(inputTree + ' [data-property="body.navbar"] .ai-tool-schema-required');
    I.dontSeeElement(inputTree + ' [data-property="body.editorFields"]');
    I.dontSee('$defs', inputTree);
    I.dontSee('$ref', inputTree);
    I.dontSee('doc_details_', inputTree);
    I.saveScreenshot('autotest-ai-tools-schema.png');
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/tools/tool-input-schema.png');
    I.resizeWindow(700, 760);
    I.seeElement(inputTree + ' [data-property="body.title"] .ai-tool-schema-required');
    I.saveScreenshot('autotest-ai-tools-schema-mobile.png');
    I.wjSetDefaultWindowSize();

    I.clickCss('label[for="ai-tool-input-view-json"]');
    I.dontSeeElement(inputTree);
    const schema = JSON.parse(await I.grabValueFrom(modal + ' #DTE_Field_inputSchema'));
    I.assertDeepEqual(schema.required, ['body', 'groupId']);
    I.assertDeepEqual(schema.properties.body.required, ['title']);
    I.assertDeepEqual(Object.keys(schema.properties.body.properties).sort(), ['data', 'navbar', 'publish', 'tempId', 'title']);

    I.clickCss('label[for="ai-tool-input-view-example"]');
    I.assertDeepEqual(JSON.parse(await I.grabValueFrom(modal + ' #DTE_Field_inputSchema')), example);
    I.dontSeeElement(inputTree);

    I.clickCss('#pills-dt-' + table + '-output-tab');
    I.clickCss('label[for="ai-tool-output-view-schema"]');
    I.waitForVisible(outputTree, 10);
    I.see('integer', outputTree + ' [data-property="id"] .ai-tool-schema-type');
    I.see('integer', outputTree + ' [data-property="historyId"] .ai-tool-schema-type');
    I.see('string', outputTree + ' [data-property="publicationStatus"] .ai-tool-schema-type');
    I.dontSeeElement(outputTree + ' [data-property="data"]');
    I.dontSeeElement(outputTree + ' [data-property="editorFields"]');
    I.dontSee('$defs', outputTree);
    I.dontSee('$ref', outputTree);
    I.dontSee('doc_details_', outputTree);
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/tools/tool-output-schema.png');
    DTE.cancel(table);

    I.click('webpages_add', '#' + table + ' tbody');
    DTE.waitForEditor(table);
    I.clickCss('#pills-dt-' + table + '-input-tab');
    I.seeCheckboxIsChecked('#ai-tool-input-view-example');
    I.assertDeepEqual(JSON.parse(await I.grabValueFrom(modal + ' #DTE_Field_inputSchema')), example);
    DTE.cancel(table);

    DT.filterEquals('name', 'webpages_get_one', '#' + table + '_wrapper');
    I.click('webpages_get_one', '#' + table + ' tbody');
    DTE.waitForEditor(table);
    I.clickCss('#pills-dt-' + table + '-output-tab');
    I.clickCss('label[for="ai-tool-output-view-schema"]');
    I.waitForVisible(outputTree, 10);
    I.see('string', outputTree + ' [data-property="title"] .ai-tool-schema-type');
    const nested = outputTree + ' details[data-property="editorFields.groupDetails"]';
    I.clickCss(nested + ':not([open]) > summary');
    I.waitForVisible(outputTree + ' [data-property="editorFields.groupDetails.groupName"]', 10);
    I.see('string', outputTree + ' [data-property="editorFields.groupDetails.groupName"] .ai-tool-schema-type');
    I.clickCss(nested + ' > summary');
    I.dontSeeElement(outputTree + ' [data-property="editorFields.groupDetails.groupName"]');
    DTE.cancel(table);
});

Scenario('tool previews require the AI tools permission', ({ DT }) => {
    DT.checkPerms('cmp_ai_tools', '/admin/v9/settings/ai-tools/', table);
});
