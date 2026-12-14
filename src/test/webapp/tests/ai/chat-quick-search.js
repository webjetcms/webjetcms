Feature('ai.chat-quick-search');

const modal = '#admin-quick-search';
const chat = `${modal} #admin-quick-search-chat`;
const question = 'Quick search history autotest';
const answer = 'Saved answer autotest';

Before(({ login }) => login('admin'));

function openChat(I) {
    I.waitForElement('button.js-search-toggler[aria-expanded]', 15);
    I.clickCss('button.js-search-toggler');
    I.waitForVisible(`${modal} [data-scope="aiChat"]`, 10);
    I.clickCss(`${modal} [data-scope="aiChat"]`);
    I.waitForVisible(`${chat} .ai-chat-input`, 10);
}

Scenario('A standalone chat can be reopened from history after a page reload', async ({ I }) => {
    const assistant = { assistantId: 7, description: 'History autotest', provider: 'gemini', action: 'live_chat', persistentChat: true };
    let thread;
    // Keep the simulated assistant and sidebar preferences local to this scenario.
    I.mockRoute('**/admin/rest/admin-settings/', route => route.fulfill({ json: {} }));
    I.mockRoute('**/admin/rest/ai/assistant/chat-assistants/', route => route.fulfill({ json: [assistant] }));
    I.mockRoute('**/admin/rest/ai/assistant/runtime/?*', route => route.fulfill({ json: assistant }));
    I.mockRoute('**/admin/rest/ai/chat/threads?*', route => route.fulfill({ json: { items: thread ? [thread] : [], hasMore: false } }));
    I.mockRoute('**/admin/rest/ai/chat/messages', route => {
        const { requestId, userPrompt, assistantId } = route.request().postDataJSON();
        thread = { id: requestId, title: userPrompt, assistantId, revision: 1, canContinue: true };
        return route.fulfill({ json: { threadId: requestId, revision: 1, userMessageId: 'question', messageId: 'answer', response: answer, totalTokens: 7 } });
    });
    I.mockRoute('**/admin/rest/ai/chat/threads/*', route => route.fulfill({ json: {
        thread, messages: [
            { id: 'question', role: 'user', text: thread.title, status: 'complete' },
            { id: 'answer', turnId: 'question', role: 'assistant', text: answer, status: 'complete', totalTokens: 7 }
        ]
    } }));

    I.amOnPage('/admin/v9/');
    openChat(I);
    I.see(await I.executeScript(() => WJ.translate('components.ai_assistants.chat.sourceNone.js')), `${chat} .ai-chat-composer`);
    I.fillField(`${chat} .ai-chat-input`, question);
    I.clickCss(`${chat} .btn-ai-chat-send`);
    I.waitForText(answer, 10, `${chat} .ai-chat-assistant`);

    I.refreshPage();
    openChat(I);
    I.dontSeeElement(`${chat} .ai-chat-assistant`);
    if (!await I.grabNumberOfVisibleElements(`${chat} .ai-chat-host__history`)) {
        I.clickCss(`${chat} button[aria-controls$="-history"]`);
    }
    I.click(locate(`${chat} .ai-chat-host__history-select`).withText(question));
    I.waitForText(question, 10, `${chat} .ai-chat-user`);
    I.waitForText(answer, 10, `${chat} .ai-chat-assistant`);
    I.see('Použité tokeny: 7', `${chat} .ai-chat-assistant .ai-chat-usage`);
});


Scenario('An owner can finish a stuck deletion from saved chat history', async ({ I }) => {
    const assistant = { assistantId: 7, description: 'Deletion autotest', provider: 'openai', action: 'live_chat', persistentChat: true };
    const thread = { id: 'interrupted-autotest', title: 'Interrupted request autotest', status: 'DELETE_PENDING', deletionError: 'cleanupUnknown' };
    let deleted = false;
    I.mockRoute('**/admin/rest/admin-settings/', route => route.fulfill({ json: {} }));
    I.mockRoute('**/admin/rest/ai/assistant/chat-assistants/', route => route.fulfill({ json: [assistant] }));
    I.mockRoute('**/admin/rest/ai/chat/threads?*', route => route.fulfill({ json: { items: deleted ? [] : [thread], hasMore: false } }));
    I.mockRoute('**/admin/rest/ai/chat/threads/' + thread.id + '/local', route => {
        deleted = route.request().method() === 'DELETE';
        return route.fulfill({ json: { deleted } });
    });

    I.amOnPage('/admin/v9/');
    openChat(I);
    if (!await I.grabNumberOfVisibleElements(`${chat} .ai-chat-host__history`)) I.clickCss(`${chat} button[aria-controls$="-history"]`);
    I.amAcceptingPopups();
    I.click(locate(`${chat} button`).withAttr({ 'aria-label': 'Vymazať z WebJETu: ' + thread.title }));
    I.seeInPopup('U poskytovateľa môžu zostať uložené odpovede.');
    I.acceptPopup();
    await I.waitForInvisible(locate(`${chat} .ai-chat-host__history-select`).withText(thread.title), 5);
    I.assertTrue(deleted);
});

Scenario('Saved results open the selected folder and the exact page revision', async ({ I, DTE }) => {
    const assistant = { assistantId: 7, description: 'History autotest', provider: 'gemini', action: 'live_chat', persistentChat: true };
    const thread = { id: 'created-entities', title: 'Created entities autotest', assistantId: 7, canContinue: true, revision: 1 };
    const folder = { id: 67, href: '/admin/v9/webpages/web-pages-list/?groupid=67', permission: 'menuWebpages' };
    // The page link points to the same revision fixture used by webpage-history.js.
    const page = { id: 143, href: '/admin/v9/webpages/web-pages-list/?docid=143&historyid=687',
        permission: 'menuWebpages', labelKey: 'components.ai_assistants.chat.createdPage.DRAFT.js' };
    const savedFolder = { name: 'groups_add', status: 201, ids: [67], uncertain: false, rejected: false, createdEntities: [folder] };
    const savedPage = { name: 'webpages_add', status: 201, ids: [143], uncertain: false, rejected: false, createdEntities: [page] };
    const writeOutcomes = [savedFolder, savedPage, { ...savedFolder, uncertain: true },
        { ...savedFolder, rejected: true }, { ...savedFolder, createdEntities: [{ ...folder, href: 'https://example.com/' }] },
        { name: 'custom_add', status: 201, ids: [41], uncertain: false, rejected: false }];
    I.mockRoute('**/admin/rest/admin-settings/', route => route.fulfill({ json: {} }));
    I.mockRoute('**/admin/rest/ai/assistant/chat-assistants/', route => route.fulfill({ json: [assistant] }));
    I.mockRoute('**/admin/rest/ai/chat/threads?*', route => route.fulfill({ json: { items: [thread], hasMore: false } }));
    I.mockRoute('**/admin/rest/ai/chat/threads/created-entities', route => route.fulfill({ json: {
        thread, messages: [{ id: 'answer', turnId: 'question', role: 'assistant', status: 'complete',
            text: thread.title, writeOutcomes }]
    } }));
    I.amOnPage('/admin/v9/');
    openChat(I);
    if (!await I.grabNumberOfVisibleElements(`${chat} .ai-chat-host__history`)) I.clickCss(`${chat} button[aria-controls$="-history"]`);
    I.click(locate(`${chat} .ai-chat-host__history-select`).withText(thread.title));
    const links = `${chat} .ai-chat-message-status a`;
    const folderLink = `${links}[href="${folder.href}"]`;
    const pageLink = `${links}[href="${page.href}"]`;
    I.waitForVisible(folderLink, 10);
    I.seeNumberOfVisibleElements(links, 2);
    I.see(await I.executeScript(() => WJ.translate('components.ai_assistants.chat.createdEntity.js', 67)), `${chat} .ai-chat-message-status`);
    I.clickCss(folderLink);
    I.switchToNextTab();
    I.waitForVisible("#SomStromcek li[id='67'] > a.jstree-clicked", 15);
    I.closeCurrentTab();
    I.clickCss(pageLink);
    I.switchToNextTab();
    DTE.waitForEditor();
    I.switchTo('.cke_wysiwyg_frame');
    I.waitForText('Toto je testovacia stranka', 10);
    I.dontSee('Druhy odstavec');
    I.switchTo();
    DTE.cancel();
    I.closeCurrentTab();
    I.seeElement(folderLink);
    I.seeElement(pageLink);
});

Scenario('Folder confirmation continues the locked chat and the gauge shows recorded usage @screenshot', async ({ I, Document, i18n }) => {
    const folder = i18n.get("Training – autotest");
    const assistant = { assistantId: 7, description: i18n.get("Web page creation – autotest"), provider: 'gemini', action: 'live_chat', toolsEnabled: true };
    const second = { ...assistant, assistantId: 8, description: 'Second autotest' };
    const prompts = [];
    I.mockRoute('**/admin/rest/admin-settings/', route => route.fulfill({ json: {} }));
    I.mockRoute('**/admin/rest/ai/assistant/chat-assistants/', route => route.fulfill({ json: [assistant, second] }));
    I.mockRoute('**/admin/rest/ai/assistant/runtime/?*', route => route.fulfill({ json: assistant }));
    I.mockRoute('**/admin/rest/ai/chat/threads?*', route => route.fulfill({ json: { items: [], hasMore: false } }));
    // Sample tool responses keep documentation repeatable without creating a real web page or calling an AI provider.
    I.mockRoute('**/admin/rest/ai/tools/ai_tools_load_skill/call', route => route.fulfill({ json: { instructions: i18n.get("Create a draft in the selected folder.") } }));
    I.mockRoute('**/admin/rest/ai/tools/webpages_add/call', route => route.fulfill({
        status: 201,
        headers: { 'X-WebJET-AI-Created-Entities': JSON.stringify([{ id: 12345,
            href: '/admin/v9/webpages/web-pages-list/?docid=12345&historyid=67890', permission: 'menuWebpages',
            labelKey: 'components.ai_assistants.chat.createdPage.DRAFT.js' }]) },
        json: { id: 12345, historyId: 67890, publicationStatus: 'draft' }
    }));
    I.mockRoute('**/admin/rest/ai/assistant/response/', route => {
        const { userPrompt, toolResults = [] } = route.request().postDataJSON();
        if (!toolResults.length) prompts.push(userPrompt);
        const first = prompts.length === 1;
        if (!first && toolResults.length < 2) {
            const toolCall = toolResults.length === 0
                ? { name: 'ai_tools_load_skill', arguments: { name: 'Webpages_Management_1.0' }, write: false }
                : { name: 'webpages_add', arguments: { groupId: 42, body: { title: i18n.get("WebJET CMS training – autotest"), data: '<p>' + i18n.get("Training invitation for editors.") + '</p>' } }, write: true };
            return route.fulfill({ json: { toolCall, totalTokens: 0, tokenBreakdown: { inputTokens: 0, outputTokens: 0 }, conversationId: 'folder-autotest' } });
        }
        return route.fulfill({ json: { response: first ? i18n.get("Select the folder where I should save the draft.") : i18n.get("The draft **WebJET CMS training – autotest** is ready in **/Training – autotest**."), folderRequested: first,
            plan: first ? undefined : { steps: [
                { title: i18n.get("Prepare the invitation"), status: 'completed' },
                { title: i18n.get("Save the draft"), status: 'completed' }
            ] },
            totalTokens: first ? 17 : 25, tokenBreakdown: { inputTokens: first ? 10 : 20, outputTokens: first ? 7 : 5 }, conversationId: 'folder-autotest' } });
    });
    I.mockRoute('**/admin/rest/groups/tree/tree?*', route => route.fulfill({ json: { result: true, items: [
        { id: '42', text: '<span class="jstree-text-icon ti ti-lock-filled"></span> ' + folder, icon: 'ti ti-folder-filled', children: false,
            groupDetails: { groupId: 42, fullPath: '/' + folder } }
    ] } }));
    I.amOnPage('/admin/v9/');
    I.resizeWindow(1440, 1000);
    openChat(I);
    if (Document.isScreenshotsEnabled()) {
        I.mockRoute('**/admin/rest/ai/assistant/references/?*', route => route.fulfill({ json: {
            skills: [{ name: 'Webpages_Management_1.0', description: assistant.description }],
            groups: [{ name: 'webpages', description: assistant.description, toolCount: 2 }],
            tools: [{ name: 'webpages_add', httpMethod: 'POST' }, { name: 'webpages_get_one', httpMethod: 'GET' }]
        } }));
        I.fillField(`${chat} .ai-chat-input`, '$');
        I.waitForVisible(`${chat} .ai-chat-references [role="option"]`, 10);
        Document.screenshotElement(`${modal} .modal-content`, '/redactor/ai/chat/chat-references.png');
        I.pressKey('Escape');
    }
    I.fillField(`${chat} .ai-chat-input`, i18n.get("Draft a page called WebJET CMS training – autotest inviting editors to a training session. Ask me for the destination folder before saving."));
    Document.screenshotElement(`${modal} .modal-content`, '/redactor/ai/chat/chat-tools-start.png');
    I.clickCss(`${chat} .btn-ai-chat-send`);
    I.waitForVisible(`${chat} .ai-chat-host__locked-assistant`, 10);
    I.dontSeeElement(`${chat} .ai-chat-host__assistant .dropdown-toggle`);
    const tree = `${chat} .ai-chat-folder-picker`;
    I.waitForVisible(`${tree} .jstree-anchor`, 10);
    I.seeElement(`${tree} .jstree-anchor .ti-lock-filled`);
    I.click(locate(`${tree} .jstree-anchor`).withText(folder));
    I.waitForText('/' + folder, 5, `${tree} .ai-chat-folder-path`);
    Document.screenshotElement(`${modal} .modal-content`, '/redactor/ai/chat/chat-folder.png');
    I.fillField(`${chat} .ai-chat-input`, 'Keep this unsent draft');
    I.clickCss(`${tree} .btn-primary`);
    await I.waitForText(i18n.get("The draft"), 10, chat);
    I.see(await I.executeScript(() => WJ.translate('components.ai_assistants.chat.tokens.js', 17)), locate(`${chat} .ai-chat-assistant`).withText(i18n.get("Select the folder")));
    I.see(await I.executeScript(() => WJ.translate('components.ai_assistants.chat.tokens.js', 25)), locate(`${chat} .ai-chat-assistant`).withText(i18n.get("The draft")));
    I.clickCss(`${chat} .ai-chat-tool-activity summary`);
    I.see('ai_tools_load_skill', `${chat} .ai-chat-tool-activity`);
    const pageLink = `${chat} .ai-chat-message-status a`;
    I.see(await I.executeScript(() => WJ.translate('components.ai_assistants.chat.createdPage.DRAFT.js', 12345)), `${chat} .ai-chat-message-status`);
    I.see(await I.executeScript(() => WJ.translate('components.ai_assistants.chat.openResult.js')), pageLink);
    I.assertEqual(await I.grabAttributeFrom(pageLink, 'href'), '/admin/v9/webpages/web-pages-list/?docid=12345&historyid=67890');
    I.assertEqual(prompts.length, 2);
    I.assertContain(prompts[1], '42');
    I.seeInField(`${chat} .ai-chat-input`, 'Keep this unsent draft');
    I.dontSeeElement(tree);
    I.moveCursorTo(`${chat} button.ai-chat-token-usage`);
    I.waitForText('30', 5, '.tooltip.show dd');
    I.see('12', '.tooltip.show dd');
    I.see('42', '.tooltip.show dd');
    if (Document.isScreenshotsEnabled()) {
        I.fillField(`${chat} .ai-chat-input`, i18n.get("Add the 9:00 start time to the invitation."));
        I.moveCursorTo(`${modal} .md-quick-search__input-row`);
        I.waitForInvisible('.tooltip.show', 5);
        I.clickCss(`${chat} .ai-chat-plan summary`);
        Document.screenshotElement(`${chat} .ai-chat-plan`, '/redactor/ai/chat/chat-plan.png');
        I.clickCss(`${chat} .ai-chat-plan summary`);
        I.scrollTo(locate(`${chat} .ai-chat-assistant .ai-chat-message-actions`).last());
        Document.screenshotElement(`${modal} .modal-content`, '/redactor/ai/chat/chat-tool-calls.png');
    }
    if (await I.grabNumberOfVisibleElements(`${chat} .ai-chat-host__new`)) I.clickCss(`${chat} .ai-chat-host__new`);
    else I.clickCss(`${chat} [data-ai-action="new"]`);
    I.waitForVisible(`${chat} .ai-chat-host__assistant .dropdown-toggle`, 5);
});
