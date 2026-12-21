Feature('ai.catalog-import');

const github = 'https://api.github.com/repos/webjetcms/webjetcms/contents/.wj-assistants/**';
const modal = '#ai-catalog-modal';
const skillsEndpoint = '/admin/rest/settings/ai-skills';
const assistantsEndpoint = '/admin/rest/ai/assistant-definition';
let prefix;

Before(({ I, login }) => {
    login('admin');
    if (!prefix) prefix = 'catalog-autotest-' + I.getRandomText();
});

function mockCatalog(I, files) {
    I.mockRoute(github, route => {
        const request = route.request();
        const url = new URL(request.url());
        const name = decodeURIComponent(url.pathname.split('/').pop());
        const headers = { 'access-control-allow-origin': '*', 'content-type': 'text/plain; charset=utf-8' };
        if (request.headers().accept.includes('raw')) return route.fulfill({ body: files[name], headers });
        return route.fulfill({ json: Object.keys(files).map(name => ({ name, type: 'file' })), headers: { 'access-control-allow-origin': '*' } });
    });
}

function open(I, DT, kind) {
    I.amOnPage('/admin/v9/settings/ai-' + kind + '/');
    DT.waitForLoader(kind === 'skills' ? 'aiSkillsDataTable' : undefined);
    I.clickCss('button.buttons-ai-catalog');
    I.waitForVisible(modal, 10);
    I.waitForVisible(modal + ' .ai-catalog-list', 15);
}

function row(filename) { return modal + ' [data-catalog-file="' + filename + '"]'; }

function save(I, i18n, success = 1, failed = 0) {
    I.clickCss(modal + ' .ai-catalog-save');
    I.waitForText(i18n.get("Saved: {1}. Failed: {2}.").replace('{1}', success).replace('{2}', failed), 20, modal + ' .ai-catalog-status');
}

async function find(I, endpoint, name) {
    const response = await I.executeScript(async url => {
        const result = await fetch(url, { headers: { 'X-CSRF-Token': window.csrfToken } });
        return { status: result.status, data: await result.json() };
    }, endpoint + '/search/findByColumns?' + new URLSearchParams({ searchName: '^' + name + '$', size: '10' }));
    I.assertEqual(response.status, 200);
    return response.data.content;
}

function assistantFile(name, instructions, extra = {}) {
    return '---\n' + JSON.stringify({ name, provider: 'gemini', action: 'live_chat', model: 'gemini-pro-latest',
        className: 'sk.iway.iwcm.doc.DocDetails', fieldFrom: 'data', fieldTo: 'data', active: true, ...extra }) + '\n---\n\n' + instructions;
}

Scenario('selected skills are created and updated without duplicates and previews cannot execute HTML @screenshot', async ({ I, DT, DTE, Document, i18n }) => {
    const name = prefix + '-skill';
    const filename = name + '.md';
    const omitted = prefix + '-unselected.md';
    const body = '---\nname: inner-name\n---\n\n<img src=x onerror="window.catalogInjected=true">\nŽltý kôň | &amp;';
    const files = { [filename]: body, [omitted]: 'Do not import' };
    mockCatalog(I, files);
    open(I, DT, 'skills');
    I.verifyDisabled(modal + ' .ai-catalog-save');
    I.see('2', modal + ' .ai-catalog-count');
    I.see(i18n.get("Import selected") + ' (0)', modal + ' .ai-catalog-save');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    I.see('<img src=x', row(filename) + ' pre');
    I.dontSeeElementInDOM(row(filename) + ' pre img');
    I.assertFalse(await I.executeScript(() => Boolean(window.catalogInjected)));
    I.verifyDisabled(modal + ' .ai-catalog-save');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    I.dontSeeElement(row(filename) + ' pre');
    I.checkOption(modal + ' #ai-catalog-all');
    I.see(i18n.get("Import selected") + ' (2)', modal + ' .ai-catalog-save');
    I.uncheckOption(row(omitted) + ' input');
    I.see(i18n.get("Import selected") + ' (1)', modal + ' .ai-catalog-save');
    I.seeElement(modal + ' #ai-catalog-all:indeterminate');
    save(I, i18n);
    const created = await find(I, skillsEndpoint, name);
    I.assertEqual(created.length, 1);
    I.assertEqual(created[0].instructions, body);
    I.assertEqual((await find(I, skillsEndpoint, prefix + '-unselected')).length, 0);

    files[filename] = i18n.get("Help the editor create a web page.\n\n1. Ask for the destination folder.\n2. Prepare the title and content from the request.\n3. Save a draft using @tool(webpages_add).\n4. Report the page ID and save result.\n\nOther page operations: @group(sk.iway.iwcm.editor.rest.WebpagesRestController).");
    I.clickCss(modal + ' .ai-catalog-reload');
    I.waitForText(i18n.get("Update::catalog"), 15, row(filename) + ' .ai-catalog-result');
    I.checkOption(row(filename) + ' input');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/github/github-skills-update.png');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    save(I, i18n);
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/github/github-skills-result.png');
    const updated = await find(I, skillsEndpoint, name);
    I.assertEqual(updated.length, 1);
    I.assertEqual(updated[0].id, created[0].id);
    I.assertEqual(updated[0].instructions, files[filename]);
    I.resizeWindow(390, 760);
    I.dontSeeElement(modal + ' .maximize');
    I.dontSeeElement(modal + ' .minimize');
    I.seeElement(modal + ' .show-help');
    I.seeElement(modal + ' .modal-header .close');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    I.see(files[filename].split('\n')[0], row(filename) + ' pre');
    const preview = await I.grabElementBoundingRect(row(filename) + ' pre');
    const dialog = await I.grabElementBoundingRect(modal + ' .modal-content');
    I.assertTrue(preview.x >= dialog.x && preview.x + preview.width <= dialog.x + dialog.width, 'Preview must fit within the dialog width');
    I.saveScreenshot('autotest-ai-catalog-mobile.png');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    I.dontSeeElement(row(filename) + ' pre');
    I.pressKey('Escape');
    I.waitForInvisible(modal, 10);
    I.waitForFunction(() => document.activeElement.matches('.buttons-ai-catalog'), 10);
    I.wjSetDefaultWindowSize();
    I.stopMockingRoute(github);
    DT.filterContains('name', prefix, '#aiSkillsDataTable_wrapper');
    Document.screenshot('/redactor/ai/skills/skills-datatable.png', 1440, 520);
    I.click(name, '#aiSkillsDataTable tbody');
    DTE.waitForEditor('aiSkillsDataTable');
    I.clickCss('#pills-dt-aiSkillsDataTable-instructions-tab');
    I.waitForVisible('#skill-reference-drawer .reference-tool', 10);
    I.doubleClick('#aiSkillsDataTable_modal #DTE_Field_instructions');
    Document.screenshotElement('#aiSkillsDataTable_modal .modal-content', '/redactor/ai/skills/skill-instructions.png');
    DTE.cancel('aiSkillsDataTable');
});

Scenario('assistant imports update declared settings and preserve local token limits and notifications @screenshot', async ({ I, DT, DTE, Document, i18n }) => {
    const name = prefix + '-assistant';
    const filename = name + '.md';
    const instructions = i18n.get("Help the editor manage web pages (autotest).\nDraft workflow: @skill({skill})\nAvailable tools: @tool(webpages_add)").replace('{skill}', prefix + '-skill');
    const files = { [filename]: assistantFile(name, instructions), [prefix + '-ignored.md']: assistantFile(prefix + '-ignored', 'Ignored') };
    mockCatalog(I, files);
    open(I, DT, 'assistants');
    I.checkOption(row(filename) + ' input');
    save(I, i18n);
    const created = await find(I, assistantsEndpoint, name);
    I.assertEqual(created.length, 1);
    // Set installation-specific fixture settings through the same session-protected Editor API.
    const setup = await I.executeScript(async ({ endpoint, id }) => {
        const current = await (await fetch(endpoint + '/' + id, { headers: { 'X-CSRF-Token': window.csrfToken } })).json();
        Object.assign(current, { tokenLimit: 123, useTokenLimits: true, notifEmail: 'catalog-autotest@example.com' });
        return (await fetch(endpoint + '/editor', { method: 'POST', headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': window.csrfToken },
            body: JSON.stringify({ action: 'edit', data: { [id]: current } }) })).json();
    }, { endpoint: assistantsEndpoint, id: created[0].id });
    I.assertTrue(Array.isArray(setup.data) && setup.data.length === 1);
    files[filename] = assistantFile(name, instructions + '\n' + i18n.get("After saving, report the page ID and publication status."), { model: 'gemini-flash-latest', active: false, description: i18n.get("Updated description") });
    I.clickCss(modal + ' .ai-catalog-reload');
    I.waitForText(i18n.get("Update::catalog"), 15, row(filename) + ' .ai-catalog-result');
    I.checkOption(row(filename) + ' input');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/github/github-assistants-update.png');
    I.clickCss(row(filename) + ' .ai-catalog-preview');
    save(I, i18n);
    DT.waitForLoader();
    await I.clickIfVisible('div.toast-container .toast-close-button');
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/github/github-assistants-result.png');
    const updated = await find(I, assistantsEndpoint, name);
    I.assertEqual(updated.length, 1);
    I.assertEqual(updated[0].id, created[0].id);
    I.assertEqual(updated[0].instructions, instructions + '\n' + i18n.get("After saving, report the page ID and publication status."));
    I.assertEqual(updated[0].model, 'gemini-flash-latest');
    I.assertEqual(updated[0].active, false);
    I.assertEqual(updated[0].tokenLimit, 123);
    I.assertEqual(updated[0].useTokenLimits, true);
    I.assertEqual(updated[0].notifEmail, 'catalog-autotest@example.com');
    I.assertEqual((await find(I, assistantsEndpoint, prefix + '-ignored')).length, 0);
    I.saveScreenshot('autotest-ai-catalog-assistants.png');
    I.stopMockingRoute(github);
    I.clickCss(modal + ' .modal-header .close');
    I.waitForInvisible(modal, 10);
    DT.filterEquals('name', name);
    I.click(name, '#datatableInit tbody');
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-instructions-tab');
    I.waitForVisible('#skill-reference-drawer .reference-tool', 10);
    I.doubleClick('#datatableInit_modal #DTE_Field_instructions');
    Document.screenshotElement('#datatableInit_modal .modal-content', '/redactor/ai/settings/assistant-tools.png');
    I.clickCss('#reference-tab-skills');
    I.fillField('#reference-skills input', prefix);
    I.waitForVisible('#reference-skills .reference-skill', 10);
    Document.screenshotElement('#datatableInit_modal .modal-content', '/redactor/ai/settings/assistant-skills.png');
    DTE.cancel();
});

Scenario('missing skills and malformed assistant metadata are visible and cannot be selected @screenshot', async ({ I, DT, Document, i18n }) => {
    const missing = prefix + '-missing.md';
    const malformed = prefix + '-malformed.md';
    mockCatalog(I, { [missing]: assistantFile(prefix + '-missing', '@skill(' + prefix + '-absent)'), [malformed]: '{"instructions":"no header"}' });
    open(I, DT, 'assistants');
    I.see(i18n.get("First import the missing skills"), row(missing));
    I.verifyDisabled(row(missing) + ' input');
    I.verifyDisabled(row(malformed) + ' input');
    I.verifyDisabled(modal + ' .ai-catalog-save');
    Document.screenshotElement(modal + ' .modal-content', '/redactor/ai/github/github-missing-skills.png');
    I.stopMockingRoute(github);
});

Scenario('partial saves report HTTP 200 validation failures and keep successful rows from being resubmitted', async ({ I, DT, i18n }) => {
    const good = prefix + '-partial-good.md';
    const bad = prefix + '-partial-bad.md';
    mockCatalog(I, { [good]: 'Good skill', [bad]: 'Bad skill' });
    const saveLabels = [];
    I.mockRoute('**/admin/rest/settings/ai-skills/editor', async route => {
        const name = Object.values(route.request().postDataJSON().data)[0].name;
        saveLabels.push(await route.request().frame().locator(modal + ' .ai-catalog-save span').innerText());
        if (name.endsWith('-bad')) return route.fulfill({ json: { fieldErrors: [{ name: 'name', status: 'Validation autotest' }] } });
        return route.continue();
    });
    open(I, DT, 'skills');
    I.checkOption(modal + ' #ai-catalog-all');
    save(I, i18n, 1, 1);
    I.see('Validation autotest', row(bad));
    I.verifyDisabled(row(good) + ' input');
    await I.dontSeeCheckboxIsChecked(row(bad) + ' input');
    I.assertDeepEqual(saveLabels, [i18n.get("Import selected") + ' (2)', i18n.get("Import selected") + ' (1)']);
    I.see(i18n.get("Import selected") + ' (0)', modal + ' .ai-catalog-save');
    I.stopMockingRoute('**/admin/rest/settings/ai-skills/editor');
    I.stopMockingRoute(github);
});

Scenario('unpublished GitHub files show an actionable error and can be reloaded', ({ I, DT }) => {
    I.mockRoute(github, route => route.fulfill({ status: 404, json: { message: 'Not Found' }, headers: { 'access-control-allow-origin': '*' } }));
    I.amOnPage('/admin/v9/settings/ai-skills/');
    DT.waitForLoader('aiSkillsDataTable');
    I.clickCss('button.buttons-ai-catalog');
    I.waitForText('Priečinok alebo súbor nie je na GitHube dostupný.', 10, modal);
    I.verifyDisabled(modal + ' .ai-catalog-save');
    I.waitForEnabled(modal + ' .ai-catalog-reload');
    I.stopMockingRoute(github);
});

Scenario('assistant catalog requires AI tools permission', ({ I, DT }) => {
    DT.checkPerms('cmp_ai_tools', '/admin/v9/settings/ai-assistants/', null, () => {
        I.clickIfVisible('#toast-container-webjet .toast-info .toast-close-button');
        I.clickCss('button.buttons-refresh');
    });
});

Scenario('skill catalog requires AI tools permission', ({ DT }) => {
    DT.checkPerms('cmp_ai_tools', '/admin/v9/settings/ai-skills/', 'aiSkillsDataTable');
});

Scenario('remove catalog import fixtures @screenshot', async ({ I, DT }) => {
    I.amOnPage('/admin/v9/settings/ai-assistants/');
    DT.filterContains('name', prefix);
    if (await I.grabNumberOfVisibleElements(locate('#datatableInit tbody td.dt-row-edit').withText(prefix)) > 0) DT.deleteAll();
    I.amOnPage('/admin/v9/settings/ai-skills/');
    DT.filterContains('name', prefix, '#aiSkillsDataTable_wrapper');
    if (await I.grabNumberOfVisibleElements(locate('#aiSkillsDataTable tbody td.dt-row-edit').withText(prefix)) > 0) DT.deleteAll('aiSkillsDataTable');
});
