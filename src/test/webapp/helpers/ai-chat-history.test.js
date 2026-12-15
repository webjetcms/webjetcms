const test = require('node:test');
const assert = require('node:assert/strict');
const readAdminSource = require('./admin-source');
const vm = require('node:vm');

const sources = readAdminSource('src/js/ai/chat-history-api.js', 'src/js/ai/ai-token-usage.js', 'src/js/ai/ai-chat.js');

/** Restores production chat state without mounting unrelated composer controls. */
function loadChat(revision, messages) {
    const AiChat = vm.runInNewContext(sources + '\nAiChat', {
        WJ: { translate: key => `translated:${key}` }
    });
    const chat = Object.create(AiChat.prototype);
    chat.state = chat._initialState();
    chat.refresh = () => {};
    chat.restoreHistory({ thread: { id: 'thread', revision, busy: false, canContinue: true }, messages });
    return chat;
}

test('reopened chat keeps the token-limit explanation and permits a new retry after reset', () => {
    const chat = loadChat(1, [
        { id: 'question', role: 'user', text: 'Question' },
        { id: 'answer', turnId: 'question', role: 'assistant', status: 'error',
            errorCategory: 'TOKEN_LIMIT_REACHED', retryable: true }
    ]);

    const message = chat.state.messages[1];
    assert.equal(message.error, 'translated:components.ai_assistants.token_limit.reached.js');
    assert.equal(message.userPrompt, 'Question');
    assert.equal(message.confirmed, true);
    assert.equal(chat._canRetry(message), true);
    assert.equal(chat.state.serverBusy, false);
});

test('history retains attachment and generic errors while completed answers remain readable', () => {
    const chat = loadChat(3, [
        { role: 'assistant', status: 'error', errorCategory: 'ATTACHMENT_INVALID' },
        { role: 'assistant', status: 'error', errorCategory: 'PROMPT_INJECTION_BLOCKED', retryable: false },
        { role: 'assistant', status: 'error', errorCategory: 'UNKNOWN' },
        { role: 'assistant', turnId: 'retried', status: 'error', errorCategory: 'INVALID_TOOL_STEP' },
        { role: 'assistant', turnId: 'retried', status: 'complete', text: 'Saved answer' }
    ]);

    assert.equal(chat.state.messages.length, 4);
    const [attachment, blocked, failed, completed] = chat.state.messages;
    assert.equal(attachment.error, 'translated:components.ai_assistants.chat.history.attachmentUnreadable.js');
    assert.equal(attachment.retryable, false);
    assert.equal(blocked.error, 'translated:components.ai_assistants.chat.history.promptInjectionBlocked.js');
    assert.equal(chat._canRetry(blocked), false);
    assert.equal(failed.error, 'translated:components.ai_assistants.chat.history.generationFailed.js');
    assert.equal(completed.error, null);
    assert.equal(completed.text, 'Saved answer');
});
