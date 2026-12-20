const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { JSDOM } = require('jsdom');
const jquery = require('jquery');

/** Loads the production options field with its real inputs and serialization methods. */
function fixture(t, className = 'allowEmptyOption', simple = false) {
    const dom = new JSDOM('<!doctype html><body></body>');
    t.after(() => dom.window.close());
    const $ = jquery(dom.window);
    $.fn.dataTable = { Editor: { safeId: id => id } };
    const context = vm.createContext({ $, WJ: { translate: key => key } });
    for (const filename of ['field-type-options-base.js', simple ? 'field-type-options-simple.js' : 'field-type-options.js']) {
        const source = fs.readFileSync(path.resolve(__dirname,
            '../../../main/webapp/admin/v9/npm_packages/webjetdatatables', filename), 'utf8')
            .replace(/^import .*;\r?\n/gm, '').replace(/^export /gm, '');
        vm.runInContext(source, context);
    }
    const field = simple ? context.typeOptionsSimple() : context.typeOptions();
    const conf = { id: 'autotest-options', className };
    const wrapper = $(field.create(conf));
    return { field, conf, wrapper };
}

for (const [label, value] of [['I agree', 'yes'], ['Sales, Europe', 'sales'], ['Consent', 'yes please'], ['Region', 'Europe, West']]) {
    test(`Removing the empty option preserves a single choice across saves: ${label} / ${value}`, t => {
        const { field, conf, wrapper } = fixture(t);
        const option = `${label}:${value}`;
        field.set(conf, `:|${option}`);
        wrapper.find('.options-empty-option-btn').prop('checked', false).trigger('change');

        for (let save = 0; save < 2; save++) {
            const serialized = field.get(conf);
            assert.equal(serialized, `${option}|`);
            field.set(conf, serialized);
            assert.equal(wrapper.find('.options-input-row').length, 1);
            assert.equal(wrapper.find('.options-value-1').val(), label);
            assert.equal(wrapper.find('.options-value-2').val(), value);
            assert.equal(wrapper.find('.options-empty-option-btn').prop('checked'), false);
        }

        // The server retains the separator when it removes a stored empty-option sentinel.
        field.set(conf, `|${option}`);
        assert.equal(wrapper.find('.options-input-row').length, 1);
        assert.equal(field.get(conf), `${option}|`);
        wrapper.find('.options-empty-option-btn').prop('checked', true).trigger('change');
        assert.equal(field.get(conf), `:|${option}`);
    });
}

for (const options of [
    [['Ráno 09:30', 'AM'], ['Popoludnie', '14:00']],
    [['Ráno 09:30', 'AM']],
    [['Popoludnie', '14:00']],
    [['Štart 09:30 | A', 'slot:AM|1'], ['Čas 10:00:15', 'slot:10:00']],
    [['Dvojbodka', ':']],
    [['&#58;', '&#124;'], ['R&D', '&#58;'], ['&#124;', 'R&D']],
    [['BA | Centrum', 'BA1'], ['Košice', 'KE|2']],
    [['BA | Centrum', 'BA1']],
    [['Košice', 'KE|2']],
    [['A|B', 'C|D']],
    [['|', '|'], ['||A|', 'A|B']],
    [['R&D', 'X&#124;Y'], ['A&amp;B', 'X&Y']],
    [['A&B, |', 'X&#124;Y'], ['&#124; &amp;', '|A,||B|']]
]) {
    test(`Manual choices survive repeated saves: ${JSON.stringify(options)}`, t => {
        const { field, conf, wrapper } = fixture(t);
        options.forEach(([label, value], index) => {
            if (index > 0) wrapper.find('.options-add-btn').trigger('click');
            const row = wrapper.find('.options-input-row').eq(index);
            row.find('.options-value-1').val(label);
            row.find('.options-value-2').val(value);
        });
        for (const empty of [true, false]) {
            wrapper.find('.options-empty-option-btn').prop('checked', empty).trigger('change');
            for (let save = 0; save < 3; save++) {
                const serialized = field.get(conf);
                field.set(conf, serialized);
                const rows = wrapper.find('.options-input-row').toArray();
                assert.deepEqual(rows.map(row => Array.from(row.querySelectorAll('input'), input => input.value)), options);
                assert.equal(wrapper.find('.options-empty-option-btn').prop('checked'), empty);
                assert.equal(field.get(conf), serialized);
            }
        }
    });
}

test('Only the separator between the two inputs is stored as a raw colon', t => {
    const { field, conf, wrapper } = fixture(t);
    wrapper.find('.options-value-1').val('Štart 09:30 | A');
    wrapper.find('.options-value-2').val('slot:AM|1');
    assert.equal(field.get(conf), 'Štart 09&#58;30 &#124; A:slot&#58;AM&#124;1|');

    for (const column of [1, 2]) {
        wrapper.find('.options-input-row input').val('');
        wrapper.find('.options-value-' + column).val('14:00');
        assert.equal(field.get(conf), '14&#58;00:14&#58;00|');
        field.set(conf, field.get(conf));
        assert.equal(wrapper.find('.options-value-1').val(), '14:00');
        assert.equal(wrapper.find('.options-value-2').val(), '14:00');
    }
});

// Older editors omitted the trailing pipe for one option. The colon separates its
// label and value, so spaces in either input must survive opening and saving it.
for (const [stored, options, saved] of [
    ['Osobný odber:pickup', [['Osobný odber', 'pickup']], 'Osobný odber:pickup|'],
    ['Odber:store pickup', [['Odber', 'store pickup']], 'Odber:store pickup|'],
    ['A:one B:two', [['A', 'one'], ['B', 'two']], 'A:one|B:two']
]) {
    test(`Reads and saves legacy manual options: ${stored}`, t => {
        const { field, conf, wrapper } = fixture(t);
        field.set(conf, stored);
        const rows = wrapper.find('.options-input-row').toArray();
        assert.deepEqual(rows.map(row => Array.from(row.querySelectorAll('input'), input => input.value)), options);
        assert.equal(field.get(conf), saved);
    });
}

test('Legacy options use the first colon as the separator and retain the whole value', t => {
    const { field, conf, wrapper } = fixture(t);
    field.set(conf, 'Morning:09:00');
    assert.equal(wrapper.find('.options-value-1').val(), 'Morning');
    assert.equal(wrapper.find('.options-value-2').val(), '09:00');
    assert.equal(field.get(conf), 'Morning:09&#58;00|');

    // The original column boundary cannot be inferred from a previously damaged label.
    field.set(conf, 'Ráno 09:30:AM|');
    assert.equal(wrapper.find('.options-value-1').val(), 'Ráno 09');
    assert.equal(wrapper.find('.options-value-2').val(), '30:AM');
    assert.equal(field.get(conf), 'Ráno 09:30&#58;AM|');
});

test('Manual options escape row contents and keep the original separators', t => {
    const { field, conf, wrapper } = fixture(t);
    assert.equal(conf.entityDecode, false);
    const saved = ':|BA &#124; Centrum:BA1|Košice:KE&#124;2';
    field.set(conf, saved);
    assert.equal(wrapper.find('.options-value-1').first().val(), 'BA | Centrum');
    assert.equal(wrapper.find('.options-value-2').last().val(), 'KE|2');
    assert.equal(field.get(conf), saved);
    field.set(conf, 'A&amp;B:one&amp;#124;two|');
    assert.equal(wrapper.find('.options-value-1').val(), 'A&B');
    assert.equal(wrapper.find('.options-value-2').val(), 'one&#124;two');
    assert.equal(field.get(conf), 'A&amp;B:one&amp;#124;two|');
    field.set(conf, '&quot;A&quot;:&#39;B&#39;|');
    assert.equal(wrapper.find('.options-value-1').val(), '"A"');
    assert.equal(wrapper.find('.options-value-2').val(), "'B'");
    field.set(conf, '|BA, &#124; Centrum:BA,SK&#124;1');
    assert.equal(wrapper.find('.options-input-row').length, 1);
    assert.equal(wrapper.find('.options-empty-option-btn').prop('checked'), false);
    assert.equal(field.get(conf), 'BA, &#124; Centrum:BA,SK&#124;1|');
});

test('Multiple choices and legacy separators preserve order and empty-option state', t => {
    const { field, conf, wrapper } = fixture(t);
    for (const options of [':|First:one|Second:two', ':,First:one,Second:two', ': First:one Second:two']) {
        field.set(conf, options);
        assert.equal(wrapper.find('.options-input-row').length, 2);
        assert.equal(wrapper.find('.options-empty-option-btn').prop('checked'), true);
        assert.equal(field.get(conf), ':|First:one|Second:two');
    }
    field.set(conf, 'A : B');
    assert.equal(wrapper.find('.options-empty-option-btn').prop('checked'), true);
    assert.equal(field.get(conf), ':|A:A|B:B');
});

test('Empty fields retain one editable row without inventing a choice', t => {
    const { field, conf, wrapper } = fixture(t);
    for (const options of ['', '|']) {
        field.set(conf, options);
        assert.equal(wrapper.find('.options-input-row').length, 1);
        assert.equal(wrapper.find('.options-empty-option-btn').prop('checked'), false);
        assert.equal(field.get(conf), '');
    }
    field.set(conf, ':');
    field.set(conf, field.get(conf));
    assert.equal(wrapper.find('.options-input-row').length, 1);
    assert.equal(wrapper.find('.options-empty-option-btn').prop('checked'), true);
    assert.equal(field.get(conf), ':|');
});

test('Options fields without allowEmptyOption keep their existing serialization', t => {
    const { field, conf, wrapper } = fixture(t, '');
    assert.equal(conf.entityDecode, undefined);
    field.set(conf, 'First:one');
    assert.equal(wrapper.find('.options-empty-option-btn').length, 0);
    assert.equal(field.get(conf), 'First:one');
    field.set(conf, 'First option:one&#124;two');
    assert.equal(field.get(conf), 'First option:one&#124;two');
    wrapper.find('.options-value-1').val('A|B');
    assert.equal(field.get(conf), 'A|B:one&#124;two');
});

test('Simple custom fields keep their own list format', t => {
    const { field, conf, wrapper } = fixture(t, 'specific-field', true);
    field.set(conf, 'First option|A&#124;B|Morning:09:00|&#58;');
    assert.equal(wrapper.find('.options-simple-input-row').length, 4);
    assert.equal(field.get(conf), 'First option|A&#124;B|Morning:09:00|&#58;');
});
