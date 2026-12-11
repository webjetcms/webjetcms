const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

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
