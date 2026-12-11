const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.resolve(__dirname,
    '../../../main/webapp/admin/v9/npm_packages/webjetdatatables/editor-ai.js'), 'utf8')
    .replace(/^import .*;\r?\n/gm, '').replace(/^export /gm, '');

for (const persistent of [false, true]) {
    test(`sending and retrying an HTML selection preserves its mode and original prompt (saved=${persistent})`, async () => {
        const sent = [];
        const chatSource = ['ai-token-usage.js', 'ai-chat.js'].map(file => fs.readFileSync(path.resolve(__dirname,
            '../../../main/webapp/admin/v9/src/js/ai', file), 'utf8')
            .replace(/^import .*;\r?\n/gm, '').replace(/^export /gm, '')).join('\n');
        const AiChat = vm.runInNewContext(chatSource + '\nAiChat', {
            chatRequestId: () => 'request-id',
            AiChatTransport: class {
                async execute(assistant, input) {
                    sent.push(input);
                    return { success: false, retryable: true, errorText: 'Temporary failure' };
                }
                dispose() {}
            }
        });
        const chat = Object.create(AiChat.prototype);
        chat.state = chat._initialState();
        chat.assistant = { assistantId: 1 };
        let inputIsSelectedTextInEditor = true;
        chat.options = { persistent,
            context: { entityType: '/admin/rest/web-pages', entityId: '42', fieldName: 'data' },
            getInputData: () => ({ inputIsSelectedTextInEditor, inputValue: 'Selected text' }) };
        chat._changed = () => {};
        const prompt = 'Daj na hlavné výrazy tučné písmo.';
        await chat.send(prompt);
        assert.equal(sent[0].inputIsSelectedTextInEditor, true);
        assert.equal(sent[0].userPrompt, prompt);
        inputIsSelectedTextInEditor = false;
        await chat.send(prompt, chat.state.messages.at(-1));
        assert.equal(sent[1].inputIsSelectedTextInEditor, true, 'Retry must use the original selection mode');
        await chat.send('Create a page');
        assert.equal(sent[2].inputIsSelectedTextInEditor, false, 'A new turn must use the current selection mode');

        chat.options.getInputData = () => { throw new Error('Reselect text'); };
        chat.state.draft = 'Shorten the paragraph';
        await chat.send(chat.state.draft);
        assert.equal(sent.length, 3);
        assert.equal(chat.state.draft, 'Shorten the paragraph');
        assert.equal(chat.state.notice, 'Reselect text');

        if (persistent) {
            chat.restoreHistory({
                thread: { id: 'thread', revision: 1, canContinue: true },
                messages: [
                    { id: 'question', role: 'user', text: prompt },
                    { id: 'answer', turnId: 'question', role: 'assistant', status: 'stopped' }
                ]
            });
            await chat.send(prompt, chat.state.messages.at(-1));
            assert.equal(sent.length, 4, 'Retrying a saved message must not read the current editor selection');
            assert.equal(sent[3].retryMessageId, 'answer');
            assert.equal(chat.state.draft, 'Shorten the paragraph');
        }
    });
}

test('editor chat uses the selected fragment and rejects a stale selection before reading the source field', () => {
    const EditorAi = vm.runInNewContext(source + '\nEditorAi', {
        WJ: { translate: (key, params = []) => [key, ...params].join(' '), htmlToText: label => label },
        AiChat: class { constructor(options) { this.options = options; } }
    });
    const integration = Object.create(EditorAi.prototype);
    integration.chatConversations = new Map();
    const wholePage = '<article class="custom-layout">Whole page</article>';
    let fieldReads = 0;
    integration.EDITOR = {
        TABLE: { DATA: { fields: [{ name: 'data', label: 'Page body' }] } },
        get() { fieldReads++; return wholePage; }
    };
    integration._getChatContext = () => null;
    integration._getColumnType = () => 'text';
    const selection = { inputValue: 'Intenzívny šesťhodinový kurz v&nbsp;marketingu.' };
    integration._captureChatSelection = () => selection;
    let valid = true;
    integration._isChatSelectionValid = value => value === selection && valid;
    const column = { name: 'data', type: 'wysiwyg' };
    const assistant = { assistantId: 1, action: 'live_chat', from: 'data', to: 'data' };
    const chat = integration.getChatConversation(null, column, assistant).chat;

    assert.equal(chat.options.getInputLabel(), 'components.ai_assistants.chat.sourceSelection.js');
    assert.equal(chat.options.getInputData().inputValue, selection.inputValue);
    assert.equal(chat.options.getInputData().inputIsSelectedTextInEditor, true);
    valid = false;
    assert.throws(() => chat.options.getInputData(), /components\.ai_assistants\.chat\.selectionStale\.js/);
    assert.equal(fieldReads, 0);

    const browser = integration.getChatConversation(null, column, { ...assistant, assistantId: 3, provider: 'browser' });
    assert.equal(browser.selection, selection, 'The selection remains available for explicit insertion');
    assert.equal(browser.chat.options.getInputLabel, undefined);
    assert.equal(browser.chat.options.getInputData, undefined, 'Browser chat sends only the typed prompt');

    integration._captureChatSelection = () => null;
    integration.getChatConversation(null, column, assistant);
    assert.equal(chat.options.getInputLabel(), 'components.ai_assistants.chat.sourceField.js Page body');
    assert.equal(chat.options.getInputData().inputIsSelectedTextInEditor, false);
    assert.equal(chat.options.getInputData().inputValue, wholePage);
    const noSource = integration.getChatConversation(null, column, { ...assistant, assistantId: 2, from: null }).chat;
    assert.equal(noSource.options.getInputLabel(), '');
    assert.equal(noSource.options.getInputData().inputValue, '');
});
