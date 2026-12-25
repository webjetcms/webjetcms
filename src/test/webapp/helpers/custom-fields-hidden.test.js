const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { JSDOM } = require('jsdom');

/** Reuse the same Editor across rows, capturing the actual request before transport. */
function fixture(t) {
    const dom = new JSDOM('<table id="pages"><thead><tr><th>ID</th></tr></thead></table><div id="pages_modal"></div>');
    const $ = require('jquery')(dom.window);
    require('datatables.net')(dom.window, $);
    require('datatables.net-editor')(dom.window, $);
    const rows = [
        { id: 1, fieldA: 'Prvý riadok\r\n"<tag>" &amp; &quot;' },
        { id: 2, fieldA: 'null' }
    ];
    $('#pages').DataTable({ data: rows, rowId: 'id', columns: [{ data: 'id' }], paging: false });
    const editor = new $.fn.dataTable.Editor({
        table: '#pages', idSrc: 'id', fields: [{ name: 'fieldA', label: 'Field A' }]
    });
    editor.TABLE = { DATA: { id: 'pages', editorId: 'id' } };
    t.after(() => {
        editor.destroy();
        dom.window.close();
    });
    const context = vm.createContext({
        $, WJ: { translate: key => key }, resetJsonEditors() {}, setTimeout: dom.window.setTimeout.bind(dom.window)
    });
    const filename = path.resolve(__dirname, '../../../main/webapp/admin/v9/npm_packages/webjetdatatables/custom-fields.js');
    const source = fs.readFileSync(filename, 'utf8')
        .replace(/^import .+;\r?$/gm, '')
        .replace(/^export \{.+\} from .+;\r?$/gm, '')
        .replace(/^export /gm, '');
    vm.runInContext(source, context, { filename });

    const field = editor.field('fieldA');
    function open(type, indexes = [0]) {
        if (indexes.length) editor.edit(indexes, false);
        else editor.create(false);
        const row = rows[indexes[0]] || {};
        editor.currentJson = { ...row, editorFields: { fieldsDefinition: [
            { key: 'a', type, label: 'Field A', value: row.fieldA }
        ] } };
        $('#pages_modal').append(field.node());
        context.update(editor, indexes.length ? 'edit' : 'create');
    }
    function submit() {
        let data;
        editor.one('preSubmit', (event, request) => {
            data = request.data;
            return false;
        });
        editor.submit();
        editor.close();
        return data;
    }
    return { $, field, rows, open, submit };
}

test('A hidden custom field preserves raw content and becomes editable on the next page', t => {
    const { $, field, rows, open, submit } = fixture(t);
    open('none');
    assert.equal(field.type(), 'hidden');
    assert.equal($(field.node()).css('display'), 'none');
    assert.equal(submit()[1].fieldA, rows[0].fieldA);
    open('text', [1]);
    assert.equal(field.type(), 'text');
    assert.notEqual($(field.node()).css('display'), 'none');
    field.val('Edited');
    assert.equal(submit()[2].fieldA, 'Edited');
    open('none', [1]);
    assert.equal(submit()[2].fieldA, 'null');
    open('none', []);
    assert.equal(submit()[0].fieldA, '');
});

test('Bulk editing keeps each hidden custom field value', t => {
    const { rows, open, submit } = fixture(t);
    open('none', [0, 1]);
    const data = submit();
    for (const row of rows) assert.equal(data[row.id].fieldA, row.fieldA);
});
