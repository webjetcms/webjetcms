Feature('ai.pagebuilder-library');

const assert = require('node:assert/strict');
const groupId = Number(process.env.CODECEPT_PAGEBUILDER_GROUPID || 34495);
const webpages = '/admin/rest/web-pages';
const assistants = '/admin/rest/ai/assistant-definition';
const library = '/admin/rest/page-builder-library';
const provider = '**/admin/rest/ai/assistant/response/';
const host = '#toast-container-ai';
const frame = '#DTE_Field_data-pageBuilderIframe';
// Existing template content outside a COLUMN must survive insertion by all three clients.
const seed = '<section class="pb-not-section"><p>Existing autotest text.</p></section>';
const heading = 'Autotest a ľudia < 3 & viac';

Before(({ login }) => login('admin'));

function request(page, url, method = 'GET', body) {
    return page.evaluate(async ({ url, method, body }) => {
        const response = await fetch(url, {
            method, headers: { 'X-CSRF-Token': window.csrfToken, 'Content-Type': 'application/json' },
            body: JSON.stringify(body)
        });
        if (!response.ok) throw new Error(method + ' ' + url + ' returned ' + response.status);
        const result = await response.json();
        if (result?.error || result?.fieldErrors?.length || result?.result === false) {
            throw new Error(method + ' ' + url + ' failed: ' + JSON.stringify(result.fieldErrors || result.error || result.result));
        }
        return result;
    }, { url, method, body });
}

function openPage(I, DTE, id) {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + id);
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    I.executeScript(async () => {
        const field = window.webpagesDatatable.EDITOR.field('data');
        await field.s.opts.wjeditorReadyPromise;
        if (field.s.opts.wjeditor.editingMode !== 'pageBuilder') await field.s.opts.wjeditor.switchEditingMode('pageBuilder', false);
    });
    return I.waitForFunction(() => document.getElementById('DTE_Field_data-pageBuilderIframe')?.contentWindow?.pageBuilderReady, [], 20);
}

// Compare stored elements, attributes and text, ignoring indentation between HTML elements.
async function checkSavedPage(I, DTE, page, id) {
    const saved = await request(page, webpages + '/' + id);
    const tree = await I.executeScript(({ html, heading }) => {
        const content = new DOMParser().parseFromString(html, 'text/html').body;
        if (content.querySelector('h2')?.textContent.replaceAll('\u00a0', ' ') !== heading) throw new Error('Stored heading differs: ' + content.querySelector('h2')?.textContent);
        if (content.querySelector('.pb-not-section p')?.textContent !== 'Existing autotest text.') throw new Error('The previous section changed.');
        if (content.querySelector('.testimonial strong')?.textContent !== 'Meno') throw new Error('The unedited author text changed.');
        if (content.querySelector('[data-ckeditor-instance], [contenteditable], .pb-toolbar')) throw new Error('Editor decorations were saved.');
        function snapshot(el) {
            return [el.localName, [...el.attributes].map(a => [a.name, a.value.trim()]).sort(), [...el.childNodes].flatMap(child => {
                if (child.nodeType === Node.ELEMENT_NODE) return [snapshot(child)];
                return child.nodeType === Node.TEXT_NODE && child.textContent.trim() ? [child.textContent.trim()] : [];
            })];
        }
        return snapshot(content);
    }, { html: saved.data, heading });
    await openPage(I, DTE, id);
    I.switchTo(frame);
    I.waitForText(heading, 10, '#wjInline-docdata .column-content h2');
    I.switchTo();
    await I.waitForFunction(() => {
        const editorFrame = document.getElementById('DTE_Field_data-pageBuilderIframe').contentWindow;
        const region = editorFrame.document.querySelector('#wjInline-docdata h2')?.closest('[data-ckeditor-instance]');
        return editorFrame.CKEDITOR?.instances[region?.dataset.ckeditorInstance]?.status === 'ready';
    }, [], 15);
    DTE.cancel();
    await I.waitForInvisible('#datatableInit_modal', 15);
    return tree;
}

function quotationBlock(catalog) {
    const block = catalog.blocks.find(b => b.preview?.includes('/citat.'));
    assert.ok(block, 'The destination must use the tracked OSK-case1 quotation fixture.');
    return block;
}

function headingSlot(description) {
    const slot = description[0].slots.find(s => s.element === 'h2');
    assert.ok(slot, 'The fixture section must have an editable h2.');
    return slot.id;
}

Scenario('picker, Website Builder chat and REST preserve the same editable section after save and reopen', async ({ I, DT, DTE, Document }) => {
    const name = 'pb-library-autotest-' + I.getRandomText();
    const tool = 'page_builder_library_';
    let page, pageId, assistantId;
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?groupid=' + groupId);
    DT.waitForLoader();
    await I.usePlaywrightTo('get the signed-in page for REST fixture setup and cleanup', async ({ page: current }) => { page = current; });

    try {
        const defaults = await request(page, webpages + '/-1?groupId=' + groupId);
        const created = await request(page, webpages + '/add?groupId=' + groupId, 'POST', {
            ...defaults, title: name, navbar: name, data: seed
        });
        pageId = created.id;
        assert.ok(pageId > 0, 'Create a disposable page for the three round trips.');
        const context = '?docId=' + pageId;
        // The tracked quotation block has one leaf column with a heading and a bold author name.
        const catalog = await request(page, library + '/list' + context + '&search=OSK');
        const block = quotationBlock(catalog);
        const descriptions = await request(page, library + '/describe' + context + '&ids=' + encodeURIComponent(block.id));
        const slot = headingSlot(descriptions);

        await openPage(I, DTE, pageId);
        I.switchTo(frame);
        I.click('.pb-empty-placeholder-wrapper .pb-empty-placeholder__button');
        const picker = '.pb-library--section .library-tab-item--library';
        I.waitForVisible(picker + ' .library-filter-input', 10);
        I.fillField(picker + ' .library-filter-input', block.title);
        const button = locate(picker + ' .library-full-width-item').withAttr({ 'data-library-label': block.title });
        I.waitForVisible(button, 10);
        I.click(button);
        I.waitForVisible('#wjInline-docdata .column-content h2', 10);
        await I.doubleClick('#wjInline-docdata .column-content h2');
        await page.keyboard.insertText(heading);
        I.switchTo();
        DTE.save();
        await I.waitForInvisible('#datatableInit_modal', 15);
        const expected = await checkSavedPage(I, DTE, page, pageId);

        const empty = { ...(await request(page, webpages + '/' + pageId)), data: seed };
        await request(page, webpages + '/edit/' + pageId, 'POST', {
            ...empty, data: seed.replace('Existing autotest text.', 'Previously saved text.')
        });
        await openPage(I, DTE, pageId);
        // The chat must compose against the open editor, including this unsaved change.
        await I.executeScript(html => window.webpagesDatatable.EDITOR.field('data').s.opts.wjeditor
            .pbInsertContent(html, 'replace', true), seed);
        const assistant = await request(page, assistants + '/add', 'POST', {
            name, description: name, action: 'live_chat', active: true, className: 'sk.iway.iwcm.doc.DocDetails',
            fieldFrom: 'data', fieldTo: 'data', provider: 'gemini', keepHtml: true, userPromptEnabled: true,
            useStreaming: false, useTemporal: false, useTokenLimits: false,
            instructions: ['list', 'describe', 'prepare'].map(method => '@tool(' + tool + method + ')').join(' ')
        });
        assistantId = assistant.id;
        assert.ok(assistantId > 0);
        // Only the provider's decisions are scripted. The chat issues all three real assigned tool calls.
        let decisions = 0;
        await I.mockRoute(provider, async route => {
            const input = route.request().postDataJSON();
            const results = input.toolResults || [];
            let json;
            const target = { docId: input.webpageEditor?.docId, tempId: input.webpageEditor?.tempId };
            const last = results.at(-1);
            const call = (op, args) => ({ toolCall: { name: tool + op, arguments: { ...target, ...args }, write: false } });
            if (last && (last.status !== 200 || last.result?.error)) {
                json = { error: 'Autotest library call failed: ' + JSON.stringify(last) };
            } else if (results.length === 0) {
                json = call('list', { search: 'OSK' });
            } else if (results.length === 1) {
                json = call('describe', { ids: [quotationBlock(last.result).id] });
            } else if (results.length === 2) {
                json = call('prepare', { body: { blocks: [{ id: last.result[0].id, texts: { [headingSlot(last.result)]: heading } }] } });
            } else {
                json = { response: ['```html', last.result.html + input.inputValue, '```', 'Use Replace content.'].join('\n'), totalTokens: 0 };
            }
            decisions++;
            await route.fulfill({ json });
        });
        await I.executeScript(({ assistantId, name }) => {
            const editor = window.webpagesDatatable.EDITOR;
            const launcher = editor.TABLE.DATA.fields.find(field => field.name === 'htmlData');
            launcher.ai = [{ assistantId, action: 'live_chat', provider: 'gemini', description: name, from: 'data', to: 'data', persistentChat: false }];
            editor.editorAi.bindEditorButtons();
        }, { assistantId, name });
        I.clickCss('#pills-dt-datatableInit-perex-tab');
        I.clickCss('.DTE_Field_Name_htmlData .btn-ai');
        I.click(locate(host + ' .btn-ai-action').withText(name));
        I.fillField(host + ' .ai-chat-input', 'Add a quotation section before the current content.');
        I.clickCss(host + ' .btn-ai-chat-send');
        I.waitForVisible(host + ' .ai-chat-html-preview iframe', 20);
        I.switchTo(host + ' .ai-chat-html-preview iframe');
        I.waitForText(heading, 10, 'h2');
        I.switchTo();
        I.waitForText('Use Replace content.', 10, host + ' .ai-chat-markdown');
        I.clickCss(host + ' button[data-ai-action="replace"]');
        I.waitForEnabled(host + ' button[data-ai-action="undo"]', 15);
        I.clickCss(host + ' .toast-close-button');
        DTE.save();
        await I.waitForInvisible('#datatableInit_modal', 15);
        assert.equal(decisions, 4);
        assert.deepEqual(await checkSavedPage(I, DTE, page, pageId), expected);

        await request(page, webpages + '/edit/' + pageId, 'POST', empty);
        const prepared = await request(page, library + '/prepare' + context, 'POST', {
            blocks: [{ id: block.id, texts: { [slot]: heading } }]
        });
        const current = await request(page, webpages + '/' + pageId);
        await request(page, webpages + '/edit/' + pageId, 'POST', { ...current, data: prepared.html + current.data });
        assert.deepEqual(await checkSavedPage(I, DTE, page, pageId), expected);
    } finally {
        await page.context().unroute(provider);
        try {
            if (assistantId) {
                const ownedAssistant = await request(page, assistants + '/' + assistantId);
                assert.equal(ownedAssistant.name, name);
                await request(page, assistants + '/' + assistantId, 'DELETE', ownedAssistant);
            }
        } finally {
            if (pageId) {
                const ownedPage = await request(page, webpages + '/' + pageId);
                assert.equal(ownedPage.title, name);
                await request(page, webpages + '/' + pageId, 'DELETE', ownedPage);
            }
        }
    }
});

Scenario('unsaved template selection resolves the current library and repeated accordions operate independently', async ({ I, DT, DTE }) => {
    let templateChange;
    I.amOnPage('/admin/v9/webpages/web-pages-list/?groupid=' + groupId);
    DT.waitForLoader();
    I.clickCss('#datatableInit_wrapper button.buttons-create');
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-template-tab');
    await I.usePlaywrightTo('switch the template and exercise the prepared accordions without saving', async ({ page }) => {
        const editorContext = () => page.evaluate(() => window.webpagesDatatable.EDITOR.editorAi._getWebpageEditor('data'));
        const list = (tempId) => request(page, library + '/list?groupId=' + groupId + '&tempId=' + tempId);
        const choice = page.locator('#DTE_Field_tempId');
        const initial = await editorContext();
        assert.equal(initial.groupId, groupId);
        assert.equal(initial.docId, null);
        const original = await list(initial.tempId);
        const alternatives = await choice.locator('option').evaluateAll(options =>
            options.filter(option => !option.disabled && !option.selected && Number(option.value) > 0).map(option => Number(option.value)));
        assert.ok(alternatives.length, 'The fixture folder needs a second selectable webpage template.');
        let next;
        for (const id of alternatives) {
            const candidate = await list(id);
            if (!next || candidate.templateGroupId !== original.templateGroupId) next = { id, catalog: candidate };
            if (candidate.templateGroupId !== original.templateGroupId) break;
        }
        await choice.selectOption(String(next.id), { force: true });
        const pending = await editorContext();
        assert.equal(pending.tempId, next.id);
        assert.equal(pending.groupId, initial.groupId);
        const current = await list(pending.tempId);
        assert.deepEqual(current, next.catalog);
        templateChange = `Template ${initial.tempId} (library ${original.templateGroupId}) to template ${pending.tempId} (library ${current.templateGroupId}).`;

        // The tracked jet library supplies this two-panel Bootstrap accordion.
        const accordion = (catalog) => catalog.blocks.find(block => block.preview?.includes('/accordion/accordion.'));
        let block = accordion(current);
        if (!block) {
            await choice.selectOption(String(initial.tempId), { force: true });
            block = accordion(original);
        }
        assert.ok(block, 'The fixture library must offer its accordion section.');
        const context = await editorContext();
        const url = library + '/prepare?groupId=' + context.groupId + '&tempId=' + context.tempId;
        const prepared = await request(page, url, 'POST', { blocks: [{ id: block.id }, { id: block.id }] });
        const fixture = page.locator('#autotest-pb-preview');
        try {
            await page.evaluate(html => {
                const el = document.createElement('div');
                el.id = 'autotest-pb-preview';
                el.innerHTML = html;
                document.body.append(el);
            }, prepared.html);
            const panels = await fixture.locator('.pb-autoaccordion').evaluateAll(accordions => accordions.map(accordion =>
                [...accordion.querySelectorAll('button[data-bs-toggle="collapse"]')].map(button => {
                    const target = button.getAttribute('data-bs-target');
                    const panel = accordion.querySelector(target);
                    return { target, local: panel?.getAttribute('data-parent') === '#' + accordion.id,
                        controls: button.getAttribute('aria-controls'), panelId: panel?.id, opened: panel?.classList.contains('show') };
                })));
            for (const panel of panels.flat()) assert.equal(panel.controls, panel.panelId);
            assert.deepEqual(panels.map(group => group.map(panel => [panel.local, panel.opened])),
                [[[true, true], [true, false]], [[true, true], [true, false]]]);
            assert.equal(new Set(panels.flat().map(panel => panel.target)).size, 4);
            for (const [index, group] of panels.entries()) {
                const button = fixture.locator('.pb-autoaccordion').nth(index).locator('button[data-bs-toggle="collapse"]').nth(1);
                await button.evaluate(element => element.click());
                await fixture.locator(group[1].target + '.show').waitFor({ state: 'attached' });
                if (index === 0) assert.equal(await fixture.locator(panels[1][1].target + '.show').count(), 0);
                else assert.equal(await fixture.locator(panels[0][1].target + '.show').count(), 1);
            }
        } finally {
            await fixture.evaluateAll(elements => elements.forEach(element => element.remove()));
        }
    });
    I.say(templateChange);
    DTE.cancel();
});
