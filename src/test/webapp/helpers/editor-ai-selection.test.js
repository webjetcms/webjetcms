const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { JSDOM } = require('jsdom');

const admin = path.resolve(__dirname, '../../../main/webapp/admin');
const source = file => fs.readFileSync(path.join(admin, 'v9', file), 'utf8')
    .replace(/^import .*;\r?\n/gm, '').replace(/^export /gm, '');
const EditorAi = vm.runInNewContext(source('npm_packages/webjetdatatables/editor-ai.js') + '\nEditorAi', {
    URL, window: { location: { href: 'https://localhost/admin/' } }
});

function pageEditor() {
    const ai = Object.create(EditorAi.prototype);
    const values = { tempId: '23', 'editorFields.groupDetails': { groupId: 7 } };
    ai.EDITOR = {
        TABLE: { DATA: { url: '/admin/rest/web-pages' } }, currentJson: { groupId: 2, tempId: 4 },
        mode: () => 'create', ids: () => ['42'], fields: () => Object.keys(values), get: key => values[key],
        field: () => ({ s: { opts: { wjeditor: { editingMode: 'pageBuilder' } } } })
    };
    return { ai, values };
}

test('PageBuilder reads the live fields and falls back to saved page values', () => {
    const { ai, values } = pageEditor();
    const context = () => ({ ...ai._getWebpageEditor('data') });
    const created = { groupId: 7, docId: null, tempId: 23, pageBuilder: true, selectedInColumn: null };
    assert.deepEqual(context(), created);
    ai.EDITOR.mode = () => 'edit';
    values.tempId = '9';
    assert.deepEqual(context(), { ...created, docId: 42, tempId: 9 });
    delete ai.EDITOR.fields;
    assert.deepEqual(context(), { ...created, docId: 42, groupId: 2, tempId: 4 });
    assert.equal(ai._getWebpageEditor('title'), undefined);
});

test('PageBuilder accepts a selection only within one editable column of a tab pane', t => {
    const { ai } = pageEditor();
    const { window } = new JSDOM(`<div class="pb-not-editable"><div class="tab-pane">
        <div class="column"><h3>Heading</h3><span class="pb-not-editable">Protected</span><p>Body</p></div>
        <div class="column"><h4>Another column</h4></div><b>Outside</b></div></div>`, { url: 'https://localhost/', runScripts: 'outside-only' });
    t.after(() => window.close());
    window.CKEDITOR_BASEPATH = '/ckeditor/';
    window.eval(fs.readFileSync(path.join(admin, 'skins/webjet8/ckeditor/dist/ckeditor.js'), 'utf8'));
    window.pageBuilder = { tagc: { column_content: '.column', not_editable_element: '.pb-not-editable' } };
    const ck = window.CKEDITOR;
    const editor = { editable: () => ck.document.findOne('.tab-pane') };
    function range(from, to = from) {
        const selection = new ck.dom.range(editor.editable());
        selection.setStartAt(ck.document.findOne(from), ck.POSITION_AFTER_START);
        selection.setEndAt(ck.document.findOne(to), ck.POSITION_BEFORE_END);
        return selection;
    }
    const inColumn = (...ranges) => ai._getWebpageEditor('data', { editor, ranges }).selectedInColumn;
    assert.equal(inColumn(range('h3')), true);
    assert.equal(inColumn(range('span')), false, 'protected text');
    assert.equal(inColumn(range('h3', 'p')), false, 'protected content between endpoints');
    assert.equal(inColumn(range('b')), false, 'outside a column');
    assert.equal(inColumn(range('p', 'h4')), false, 'across columns');
    assert.equal(inColumn(range('p'), range('h4')), false, 'ranges in separate columns');
});

for (const persistent of [false, true]) {
    test(`sending and retrying an HTML selection preserves its mode and original prompt (saved=${persistent})`, async () => {
        const sent = [];
        const chatSource = ['src/js/ai/ai-token-usage.js', 'src/js/ai/ai-chat.js'].map(source).join('\n');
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
        let selection = { inputIsSelectedTextInEditor: true, webpageEditor: { docId: 42, tempId: 4 } };
        chat.options = { persistent, getInputData: () => ({ inputValue: 'Selected text', ...selection }),
            context: { entityType: '/admin/rest/web-pages', entityId: '42', fieldName: 'data' } };
        chat._changed = () => {};
        const prompt = 'Daj na hlavné výrazy tučné písmo.';
        await chat.send(prompt);
        selection = { inputIsSelectedTextInEditor: false, webpageEditor: { docId: 42, tempId: 8 } };
        await chat.send(prompt, chat.state.messages.at(-1));
        await chat.send('Create a page');
        assert.deepEqual(sent.map(input => [input.userPrompt, input.inputIsSelectedTextInEditor, input.webpageEditor.tempId]),
            [[prompt, true, 4], [prompt, true, 4], ['Create a page', false, 8]]);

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
