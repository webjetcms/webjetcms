const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const jquery = require('jquery');
const { JSDOM } = require('jsdom');

function picker(t) {
    const { window } = new JSDOM(`<div id="toast-container-ai-content"></div>
        <div id="toast-ai-name-selection" style="display:none">
        <button id="rewrite"></button><button id="rename"></button><button id="back"></button></div>`, { runScripts: 'outside-only' });
    t.after(() => window.close());
    const $ = window.$ = jquery(window);
    window.CSS = { escape: $.escapeSelector };
    window.WJ = { translate: key => key };
    const source = file => fs.readFileSync(path.resolve(__dirname, '../../../main/webapp/admin/v9', file), 'utf8')
        .replace(/^import .*;\r?\n/gm, '').replace(/^export /gm, '');
    const Ui = window.eval(source('src/js/web-components/webjet-dte-jstree.js') + '\n' +
        source('npm_packages/webjetdatatables/ai/ai-ui.js') + '\nAiUserInterface');
    const ui = new Ui({ get: () => '/images/original.png' }, {});
    Ui.activeInstance = ui;
    ui.activeAssistant = {};
    const statuses = [], saves = [];
    ui.setCurrentStatus = (...args) => statuses.push(args);
    $.ajax = options => { saves.push(options.data); };
    return { ui, $, statuses, saves };
}

test('reopening a filename conflict uses only the last choice, folder and filename', async t => {
    const { ui, $, saves } = picker(t);
    await ui.renderImageSelection(null, ui.activeAssistant, ['temp.png'], 'alternative.png', 'image', 'status');
    assert.equal($('#editorAppimageLocation input').val(), '/images/');
    $.getJSON = async (url, data) => ({ response: JSON.stringify([{ name: data.currentName, doExist: true }]) });
    const check = () => ui._chooseNameAndSaveImage('alternative.png', null, 'image');

    await check();
    $('#back').trigger('click');
    assert.equal(saves.length, 0);
    $('#editorAppimageLocation input').val('/images/new/');
    $('#generated-image-name').val('updated.png');
    await check();
    $('#rewrite').trigger('click');
    assert.deepEqual({ ...saves[0] }, { tempFileName: 'temp.png', imageName: 'updated.png', imageLocation: '/images/new/' });
    await check();
    $('#rename').trigger('click');
    assert.equal(saves.length, 2);
    assert.equal(saves[1].imageName, 'alternative.png');
});

test('failed filename checks restore the image picker with the error and do not save', async t => {
    const { ui, $, statuses, saves } = picker(t);
    await ui.renderImageSelection(null, ui.activeAssistant, ['temp.png'], 'alternative.png', 'image', 'status');
    for (const getJSON of [
        async () => ({ error: 'Folder unavailable' }),
        async () => { throw { status: 403, responseJSON: { error: 'Folder unavailable' } }; }
    ]) {
        $.getJSON = getJSON;
        await ui._chooseNameAndSaveImage('alternative.png', null, 'image');
        assert.equal($('#toast-container-ai-content')[0].style.display, '');
        assert.deepEqual(statuses.at(-1), ['components.ai_assistants.saveFile.unknownError.js', false, 'Folder unavailable']);
        assert.equal(saves.length, 0);
    }
});
