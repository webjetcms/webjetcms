const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { JSDOM } = require('jsdom');

const scripts = path.resolve(__dirname, '../../../main/webapp/admin/webpages/page-builder/scripts');

/** Loads the actual Page Builder serializer with its normal cleanup configuration. */
function fixture(t, html) {
    const dom = new JSDOM('<!doctype html><div id="page">' + html + '</div>', { runScripts: 'outside-only' });
    const window = dom.window;
    t.after(() => window.close());
    const $ = window.$ = window.jQuery = require('jquery')(window);
    window.CKEDITOR = { instances: {} };
    window.eval(fs.readFileSync(path.join(scripts, 'ninja-page-builder.js.jsp'), 'utf8')
        .replace(/<%=[\s\S]*?%>/g, 'null')
        .replace('$.fn[ pluginName ] = function', 'window.PageBuilderPlugin = Plugin;\n    $.fn[ pluginName ] = function'));
    const builder = Object.create(window.PageBuilderPlugin.prototype);
    builder.options = builder.get_defaults();
    builder.options.grid = { section: 'section', container: '.container', row: '.row', column: '.col-12', column_content: '.column-content' };
    builder.set_settings();
    builder.set_settings_after();
    builder.$wrapper = $('#page');
    return { window, $, builder };
}

test('Page Builder saves malformed sections and strips stale editor attributes from the copy', t => {
    const intro = '<section data-pb-id="heading"><div class="container"><h1 class="display-3">Nastavenia podľa operačného systému</h1>' +
        '<p>Hlasové a&nbsp;dátové služby.</p></div></section>';
    const body = '<h3>Hľadám pomoc</h3><a href="/apple">iOS</a><img alt="Android" src="/android.webp">';
    const attributes = ' data-ckeditor-instance="editor5" role="textbox" spellcheck="true" tabindex="0" aria-readonly="false" aria-multiline="true"';
    const html = intro + `<section><div class="container"><div class="row"><div class="col-12">
        <div class="column-content"><div${attributes}>${body}</div></div></div></div></div></section>`;
    const { builder } = fixture(t, html);
    assert.equal(builder.getSaveNode().html(), html.replace(attributes, ''));
    assert.equal(builder.$wrapper.html(), html, 'Saving must leave the live editor unchanged');
});

test('Page Builder preserves a section without rows or columns', t => {
    const html = '<section><div class="container"><h1>Heading</h1><p>Text</p></div></section>';
    assert.equal(fixture(t, html).builder.getSaveNode().html(), html);
});

test('A stale editor marker alone must not prevent serialization', t => {
    const { builder } = fixture(t, '<div data-ckeditor-instance="missing"><p>Text</p></div>');
    assert.equal(builder.getSaveNode().html(), '<div><p>Text</p></div>');
});

test('A stale editor name must not replace its content with another live editor', t => {
    const { window, $, builder } = fixture(t, '<div id="live"><p>Live</p></div>' +
        '<div id="stale" data-ckeditor-instance="editor1"><p>Original content</p></div>');
    window.CKEDITOR.instances.editor1 = {
        _: { pageBuilderOutputFilter: true },
        element: { $: $('#live')[0] },
        getData() { assert.fail('The editor belongs to a different element'); }
    };
    const saved = builder.getSaveNode();
    assert.equal(saved.find('#stale').html(), '<p>Original content</p>');
    assert.equal(saved.find('[data-ckeditor-instance]').length, 0);
});

for (const blockOnly of [false, true]) {
    test(`Page Builder exports current editor data and cleans stale nested markers (${blockOnly ? 'block' : 'page'})`, t => {
        const { window, $, builder } = fixture(t, '<div id="live" class="column-content editableElement" data-ckeditor-instance="editor1"><p>Old</p></div>');
        const host = $('#live')[0];
        window.CKEDITOR.instances.editor1 = {
            _: { pageBuilderOutputFilter: true },
            element: { $: host },
            getData: () => '<p>Edited</p><div class="lead cke_editable" data-ckeditor-instance="missing" role="textbox">Preserved</div>'
        };
        const saved = builder.getSaveNode(blockOnly ? host : undefined);
        assert.equal(saved.find('#live').html(), '<p>Edited</p><div class="lead">Preserved</div>');
        assert.equal($('#live').html(), '<p>Old</p>', 'Export must not change the live host');
        assert.equal($('#live').attr('data-ckeditor-instance'), 'editor1');
    });
}

test('An unexpected error in a live editor still stops the save', t => {
    const { window, $, builder } = fixture(t, '<div id="live" data-ckeditor-instance="editor1"><p>Original</p></div>');
    window.CKEDITOR.instances.editor1 = {
        _: { pageBuilderOutputFilter: true },
        element: { $: $('#live')[0] },
        getData() { throw new Error('Editor read failure'); }
    };
    assert.throws(() => builder.getSaveNode(), /Editor read failure/);
});

async function widgetFixture(t, html) {
    const { window, $, builder } = fixture(t, html);
    window.WJ = { fixFileName: value => value.toLowerCase(), fireEvent: type => window.dispatchEvent(new window.Event(type)) };
    window.eval(fs.readFileSync(path.join(scripts, 'pagesupport.js'), 'utf8'));
    await new Promise(resolve => $(resolve));
    return { window, $, builder };
}

test('Prepared tabs retain their anchors and navigation labels stay plain text', async t => {
    const { $ } = await widgetFixture(t, `<section><h1>News &amp; &lt;events&gt;</h1><ul class="pb-automenu"></ul>
        <div><ul class="pb-autotabs"></ul><div class="tab-pane active" title="Cats &amp; &lt;dogs&gt;" data-title="tab-example"></div></div></section>`);
    assert.equal($('.pb-autotabs a').text(), 'Cats & <dogs>');
    assert.equal($('.pb-autotabs a').attr('href'), '#tab-example');
    assert.equal($('.tab-pane').attr('id'), 'tab-example');
    assert.equal($('.pb-automenu a').text(), 'News & <events>');
    assert.equal($('events, dogs').length, 0);
});

test('duplicating one pane before the original preserves the label of each tab', async t => {
    const { window, $, builder } = await widgetFixture(t, `<section><ul class="pb-autotabs">
        <li><a id="label" href="#pane">First</a></li></ul>
        <div class="tab-pane active" id="pane" data-title="pane" title="First" aria-labelledby="label"></div></section>`);
    const original = $('.tab-pane');
    const copy = original.clone();
    builder.prepare_workbench_paste_ids(copy);
    copy.insertBefore(original);
    window.pbAutotabs();
    assert.equal($('#label').attr('href'), '#pane');
    const copyLabel = copy.attr('aria-labelledby');
    assert.notEqual(copyLabel, 'label');
    assert.equal($('#' + copyLabel).attr('href'), '#' + copy.attr('id'));
});

for (const [action, accordionId] of [
    ['duplicate', 'pb-accordion_18a25911c37f4de4a856741eaa1266c5-1'], ['duplicate', 'my-autoaccordion-help'], ['reopen', 'pb-accordion_123-1']
]) {
    test(`${action} keeps the original anchors and gives each ${accordionId} its own controls`, async t => {
        const section = `<section><div class="pb-autoaccordion" id="${accordionId}" data-pb-selector-id="${accordionId}"><div class="accordion-item">
            <div class="accordion-header" id="heading"><button class="accordion-button" aria-controls="#panel"></button></div>
            <div class="collapse" id="panel" aria-labelledby="heading" data-bs-parent="#${accordionId}"></div></div></div>
            <div><ul class="pb-autotabs"><li><a id="tab-link" href="#pb-tab_123">Tab</a></li></ul>
            <div class="tab-pane active" title="Tab" data-title="pb-tab_123" aria-labelledby="tab-link"></div></div></section>`;
        const { $, builder } = await widgetFixture(t, action === 'reopen' ? section + section : section);
        const original = $('section').first();
        if (action === 'duplicate') {
            builder.duplicate = true;
            original.addClass(builder.tag._grid_element).addClass(builder.state.is_moving);
            builder.move_grid_element_here($('<aside>').addClass(builder.tag.prepend).prependTo(original));
            assert.equal($('section')[1], original[0]);
            const copy = $('section').first().find('.pb-autoaccordion');
            assert.equal(copy.attr('data-pb-selector-id'), copy.attr('id'), 'The style dialog should show the copied anchor');
            assert.equal(original.find('.pb-autoaccordion').attr('data-pb-selector-id'), accordionId);
        }
        const ids = elements => elements.find('[id]').get().map(element => element.id);
        assert.deepEqual(ids(original), [accordionId, 'heading', 'panel', 'tab-link', 'pb-tab_123']);
        assert.equal($('section').length, 2);
        const allIds = ids($('section'));
        assert.equal(new Set(allIds).size, allIds.length);
        for (const element of $('section').get()) {
            const widget = $(element);
            const button = widget.find('.accordion-button'), panel = widget.find('.collapse');
            assert.equal(button.attr('aria-controls'), panel.attr('id'));
            for (const attr of ['data-target', 'data-bs-target']) assert.equal(button.attr(attr), '#' + panel.attr('id'));
            for (const attr of ['data-parent', 'data-bs-parent']) assert.equal(panel.attr(attr), '#' + widget.find('.pb-autoaccordion').attr('id'));
            assert.equal(panel.attr('aria-labelledby'), widget.find('.accordion-header').attr('id'));
            assert.equal(widget.find('.pb-autotabs a').attr('href'), '#' + widget.find('.tab-pane').attr('id'));
            assert.equal(widget.find('.tab-pane').attr('aria-labelledby'), widget.find('.pb-autotabs a').attr('id'));
        }
    });
}
