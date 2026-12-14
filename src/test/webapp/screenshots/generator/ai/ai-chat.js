const { openHistory } = require('../../../pages/ai-chat-history');

Feature('ai.ai-chat');

const modal = '#admin-quick-search';
const filesButton = `${modal} button[aria-controls="admin-ai-chat-files"]`;

Before(({ login }) => login('admin'));

Scenario('AI Chat documentation screenshots', async ({ I, Document, i18n }) => {
    const title = i18n.get('WebJET CMS training – autotest');
    const prompt = title + ' – ' + i18n.get('Make a timetable from the attached file.');
    const filename = i18n.get('training-agenda-autotest.csv');
    const rows = require('fs').readFileSync(require('path').join(__dirname, filename), 'utf8').trim().split(/\r?\n/);
    const table = rows.map(row => '| ' + row.split(',').join(' | ') + ' |');
    table.splice(1, 0, '| --- | --- | --- |');
    const response = table.join('\n');
    const assistant = { assistantId: 7, description: title, provider: 'gemini', action: 'live_chat', persistentChat: true };
    const thread = { id: '00000000-0000-4000-8000-000000000001', title, assistantId: 7, revision: 1, canContinue: true };
    let sent = false;
    I.mockRoute('**/admin/rest/admin-settings/', route => route.fulfill({ json: {} }));
    I.mockRoute('**/admin/rest/ai/assistant/chat-assistants/', route => route.fulfill({ json: [assistant] }));
    I.mockRoute('**/admin/rest/ai/assistant/runtime/?*', route => route.fulfill({ json: assistant }));
    I.mockRoute('**/admin/rest/ai/chat/threads?*', route => route.fulfill({ json: { items: sent ? [thread] : [], hasMore: false } }));
    I.mockRoute('**/admin/rest/ai/chat/messages', route => {
        sent = true;
        return route.fulfill({ json: { threadId: thread.id, revision: 1, userMessageId: 'question', messageId: 'answer', response, totalTokens: 85 } });
    });
    I.mockRoute('**/admin/rest/ai/chat/threads/' + thread.id, route => route.fulfill({ json: {
        thread, messages: [
            { id: 'question', role: 'user', text: prompt, status: 'complete', attachments: [
                { name: filename, mediaType: 'text/csv', url: '/admin/rest/ai/chat/threads/' + thread.id + '/attachments/1.csv' }
            ] },
            { id: 'answer', turnId: 'question', role: 'assistant', text: response, status: 'complete', totalTokens: 85 }
        ]
    } }));
    I.amOnPage('/admin/v9/');
    I.resizeWindow(1440, 1000);
    I.clickCss('button.js-search-toggler');
    I.waitForVisible(modal, 10);
    I.clickCss(`${modal} [data-scope="aiChat"]`);
    I.waitForVisible('#admin-quick-search-chat-assistant', 20);
    I.waitForEnabled(`${modal} .btn-ai-chat-attach`, 10);

    I.fillField(`${modal} .ai-chat-input`, prompt);
    I.attachFile(`${modal} input[type="file"]`, 'screenshots/generator/ai/' + filename);
    I.waitForVisible(`${modal} .ai-chat-composer .ai-chat-attachment`, 10);
    I.moveCursorTo(`${modal} .md-quick-search__input-row`);
    Document.screenshotElement(`${modal} .ai-chat-composer`, '/redactor/ai/chat/chat-attachment.png');

    I.clickCss(`${modal} .btn-ai-chat-send`);
    I.waitForVisible(`${modal} .ai-chat-assistant table`, 120);
    I.waitForInvisible(`${modal} .btn-ai-chat-stop`, 120);
    I.waitForVisible(`${modal} .ai-chat-assistant .ai-chat-message-actions button`, 10);

    await openHistory(I, modal);
    I.fillField('#admin-ai-chat-history-search', title);
    I.waitForText(title, 20, '.ai-chat-host__history-item');
    I.clickCss(`${modal} .md-quick-search__input-row`);
    Document.screenshotElement(`${modal} .modal-content`, '/redactor/ai/chat/chat-history.png');

    I.clickCss('#admin-ai-chat-history .ai-chat-host__history-heading button');
    I.clickCss(filesButton);
    I.waitForVisible('.ai-chat-host__file-download', 10);
    I.clickCss(`${modal} .md-quick-search__input-row`);
    Document.screenshotElement(`${modal} .modal-content`, '/redactor/ai/chat/chat-files.png');
    I.pressKey('Escape');
    I.wjSetDefaultWindowSize();
});
