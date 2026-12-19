const { JSDOM } = require('jsdom');
const readAdminSource = require('./admin-source');

const scripts = '../webpages/page-builder/scripts/';
const plugin = readAdminSource(scripts + 'ninja-page-builder.js.jsp')
    .replace(/<%=[\s\S]*?%>/g, 'null')
    .replace('$.fn[ pluginName ] = function', 'window.PageBuilderPlugin = Plugin;\n    $.fn[ pluginName ] = function');

/** Load the real Page Builder with its normal grid and cleanup settings, without opening the editor UI. */
function fixture(t, html) {
    const { window } = new JSDOM('<!doctype html><div id="page">' + html + '</div>', { runScripts: 'outside-only' });
    t.after(() => window.close());
    const $ = window.$ = window.jQuery = require('jquery')(window);
    window.CKEDITOR = { instances: {} };
    window.eval(plugin);
    const builder = Object.create(window.PageBuilderPlugin.prototype);
    builder.options = builder.get_defaults();
    builder.options.grid = { section: 'section', container: '.container', row: '.row', column: '.col-12', column_content: '.column-content' };
    builder.set_settings();
    builder.set_settings_after();
    builder.$wrapper = $('#page');
    return { window, $, builder };
}

/** Clipboard tests exercise the period before jQuery ready. Save tests wait for initialization. */
function withWidgets(t, html) {
    const view = fixture(t, html);
    const { window } = view;
    window.WJ = {
        fixFileName: value => value.toLowerCase().replace(/ /g, '-'),
        fireEvent: type => window.dispatchEvent(new window.Event(type))
    };
    window.eval(readAdminSource(scripts + 'pagesupport.js'));
    return view;
}

module.exports = { fixture, withWidgets };
