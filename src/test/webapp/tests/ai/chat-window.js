Feature('ai.chat-window');

const container = '#toast-container-ai';
const dialog = `${container} .toast.toast-info`;
const input = `${container} .ai-chat-input`;
const minimize = `${container} .ai-chat-minimize`;
const maximize = `${container} .ai-chat-maximize`;
const restore = `${container} .ai-chat-restore`;
const field = '#DTE_Field_htmlData';

Before(({ login }) => login('admin'));

/** Uses page-local assistant metadata and mocked responses without changing server configuration. */
function openChat(I, DTE, description = 'Chat window autotest') {
    I.mockRoute('**/admin/rest/ai/chat/threads?*', route => route.fulfill({
        status: 200, contentType: 'application/json', body: JSON.stringify({ items: [], hasMore: false })
    }));
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=16');
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-perex-tab');
    I.executeScript(description => {
        const editor = window.webpagesDatatable.EDITOR;
        const column = editor.TABLE.DATA.fields.find(item => item.name === 'htmlData');
        column.ai = [{ assistantId: -100, action: 'live_chat', provider: 'gemini', providerTitle: 'Gemini',
            description, icon: 'sparkles', from: 'htmlData', to: 'htmlData', persistentChat: false }];
        editor.editorAi.bindEditorButtons();
    }, description);
    I.clickCss('.DTE_Field_Name_htmlData .btn-ai');
    I.click(locate(`${container} .btn-ai-action`).withText(description));
    I.waitForVisible(input, 10);
}

Scenario('Preview the editor source before sending a message @screenshot', ({ I, DTE, Document, i18n }) => {
    openChat(I, DTE, i18n.get('Web page creation – autotest'));
    I.resizeWindow(1440, 1000);
    I.mockRoute('**/admin/rest/ai/assistant/runtime/?assistantId=-100', route => route.fulfill({ json: { provider: 'gemini', action: 'live_chat' } }));
    I.mockRoute('**/admin/rest/ai/assistant/response/', route => route.fulfill({ json: {
        response: i18n.get('Join us at 9:00 to practice editing pages, working with images and using AI assistants in WebJET CMS.'), totalTokens: 35
    } }));
    I.fillField(field, i18n.get("Training invitation for editors."));
    I.fillField(input, i18n.get("Add the 9:00 start time to the invitation."));
    I.clickCss(`${container} .ai-chat-source summary`);
    I.waitForText(i18n.get("Training invitation for editors."), 5, `${container} .ai-chat-source pre`);
    Document.screenshotElement(dialog, '/redactor/ai/chat/chat-source.png');
    I.clickCss(`${container} .ai-chat-source summary`);
    I.clickCss(`${container} .btn-ai-chat-send`);
    I.waitForVisible(`${container} .ai-chat-assistant .ai-chat-message-actions button`, 15);
    Document.screenshot('/redactor/ai/chat/chat-editor.png');
    I.clickCss(`${container} .toast-close-button`);
    DTE.cancel();
});

Scenario('Moving and resizing the chat keeps the draft and the editor usable', async ({ I, DTE }) => {
    openChat(I, DTE);
    I.resizeWindow(1440, 1000);
    I.fillField(input, 'Draft autotest');
    I.attachFile(`${container} input[type="file"]`, 'screenshots/generator/ai/program-skolenia-autotest.csv');
    I.waitForText('program-skolenia-autotest.csv', 5, `${container} .ai-chat-composer`);

    const left = () => document.querySelector('#toast-container-ai .toast').getBoundingClientRect().left;
    const original = await I.executeScript(left);
    // CodeceptJS drags to another element; here the title moves by a small offset.
    await I.usePlaywrightTo('drag the chat title', async ({ page }) => {
        const { x, y, width, height } = await page.locator(`${dialog} .toast-title`).boundingBox();
        await page.mouse.move(x + width / 2, y + height / 2);
        await page.mouse.down();
        await page.mouse.move(x + width / 2 - 60, y + height / 2);
        await page.mouse.up();
    });
    const moved = await I.executeScript(left);
    I.assertBelow(moved, original);

    I.clickCss(maximize);
    I.clickCss(minimize);
    I.waitForInvisible(dialog, 5);
    I.fillField(field, 'Editor remains editable autotest');
    I.clickCss('.DTE_Field_Name_htmlData .btn-ai');
    I.waitForVisible(dialog, 5);
    I.assertEqual(await I.grabAttributeFrom(maximize, 'aria-pressed'), 'true');
    I.clickCss(maximize);
    I.assertEqual(await I.executeScript(left), moved);
    const sourceLabel = await I.executeScript(() => {
        const field = window.webpagesDatatable.EDITOR.TABLE.DATA.fields.find(item => item.name === 'htmlData');
        return WJ.htmlToText(field.label);
    });
    I.see(sourceLabel, `${container} .ai-chat-source summary`);
    I.clickCss(`${container} .ai-chat-source summary`);
    I.waitForText('Editor remains editable autotest', 5, `${container} .ai-chat-source pre`);
    I.fillField(field, 'Updated source autotest');
    I.dontSeeElement(`${container} .ai-chat-source[open]`);
    I.clickCss(`${container} .ai-chat-source summary`);
    I.waitForText('Updated source autotest', 5, `${container} .ai-chat-source pre`);

    I.resizeWindow(600, 700);
    I.clickCss(minimize);
    I.clickCss(restore);
    I.seeInField(input, 'Draft autotest');
    I.see('program-skolenia-autotest.csv', `${container} .ai-chat-composer`);
    I.clickCss(`${container} .toast-close-button`);
    I.seeInField(field, 'Updated source autotest');
    DTE.cancel();
    I.wjSetDefaultWindowSize();
});

Scenario('A pending answer completes while minimized and closing the chat removes the launcher', async ({ I, DTE }) => {
    openChat(I, DTE);
    // Hold the mocked response until the UI proves the chat is minimized; no request reaches an AI provider.
    I.mockRoute('**/admin/rest/ai/assistant/runtime/?assistantId=-100', route => route.fulfill({
        json: { provider: 'gemini', action: 'live_chat' }
    }));
    I.executeScript(() => { window.autotestChatMinimized = false; });
    I.mockRoute('**/admin/rest/ai/assistant/response/', async route => {
        await route.request().frame().page().waitForFunction(() => window.autotestChatMinimized === true);
        await route.fulfill({ status: 200, contentType: 'application/json',
            body: JSON.stringify({ response: 'Completed while minimized autotest', totalTokens: 7 }) });
    });
    I.fillField(input, 'Question autotest');
    I.clickCss(`${container} .btn-ai-chat-send`);
    I.waitForVisible(`${container} .btn-ai-chat-stop`, 5);
    I.clickCss(minimize);
    I.waitForInvisible(dialog, 5);
    I.executeScript(() => { window.autotestChatMinimized = true; });
    // This state is intentionally hidden, so visible-element assertions cannot observe completion.
    I.waitForFunction(() => document.querySelector('#toast-container-ai .ai-chat-assistant .ai-chat-message-text')
        ?.textContent.includes('Completed while minimized autotest'), 10);
    I.clickCss(restore);
    I.see('Completed while minimized autotest', `${container} .ai-chat-history`);
    I.dontSeeElement(`${container} .btn-ai-chat-stop`);
    I.clickCss(`${container} .toast-close-button`);
    I.waitForInvisible(container, 5);
    I.dontSeeElement(restore);
    DTE.cancel();
});
