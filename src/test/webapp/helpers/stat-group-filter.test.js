const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { JSDOM } = require('jsdom');
const moment = require('moment');
const vm = require('node:vm');

const webapp = path.resolve(__dirname, '../../../main/webapp');
const read = file => fs.readFileSync(path.join(webapp, file), 'utf8');
const storageKey = 'webjet.apps.stat.filter';

for (const [report, table] of [['stat/admin/search-engines', 'searchEnginesQueryDataTable'], ['seo/admin/stat-keywords', 'statKeywordsDataTable']]) {
    test(report + ' keeps the selected folder, page, engine and time when opening visits', t => {
        const dom = new JSDOM('<div class="md-breadcrumb"><input class="dt-filter-from-dayDate"><input class="dt-filter-to-dayDate"></div>' +
            '<input id="rootDir" value="351"><input id="webPageSelect" value="687"><input id="searchEngineSelect" value="QA &amp; Find">' +
            '<input id="searchQuery">', {url: 'https://example.invalid/', runScripts: 'outside-only'});
        t.after(() => dom.window.close());
        const w = dom.window;
        const $ = w.$ = require('jquery')(w);
        w.moment = moment;
        $('.dt-filter-from-dayDate').val(moment('2026-12-21T13:00').format('L HH:mm'));
        $('.dt-filter-to-dayDate').val(moment('2026-12-21T14:00').format('L HH:mm'));
        const charts = read('admin/v9/src/js/libs/chart/chart-tools.js').replace(/^import .*;/m, '').replace(/^export /gm, '');
        w.eval(charts + '\nwindow.ChartTools = {getDateRange, getSearchEngineFilters, getSearchEngineDetailFilters};');

        // Capture navigation without loading a second page or initializing the charts.
        const window = {location: {}, domReady: {add() {}}};
        const script = read('apps/' + report + '.html').match(/<script>([\s\S]*?)<\/script>/)[1];
        const queryName = 'C++ & internet';
        vm.runInNewContext(script, {window, URLSearchParams, WJ: {breadcrumb() {}}, ChartTools: w.ChartTools,
            [table]: {DATA: {json: {data: [{queryName}]}}}});
        window.getSearchEnginesDetails(1);
        w.history.replaceState(null, '', window.location.href);
        const {defaultSearch, applyFilters} = w.ChartTools.getSearchEngineDetailFilters();
        assert.equal(defaultSearch['.dt-filter-from-dayDate'], $('.dt-filter-from-dayDate').val());
        assert.equal(defaultSearch['.dt-filter-to-dayDate'], $('.dt-filter-to-dayDate').val());
        const request = {};
        applyFilters(null, null, null, request);
        assert.deepEqual(request, {fixed_searchUrl: queryName, fixed_searchDayDate: w.ChartTools.getDateRange(null),
            fixed_searchRootDir: '351', fixed_searchWebPage: '687', fixed_searchEngine: 'QA & Find'});
        $('#searchQuery').val('another query');
        applyFilters(null, null, null, request);
        assert.equal(request.fixed_searchUrl, 'another query');
        assert.equal(request.fixed_searchEngine, 'QA & Find');
    });
}

/** Runs the Top pages filter and picker with deferred HTTP responses and records the first table and chart loads. */
function openReport(t, savedCriteria) {
    const page = read('apps/stat/admin/top.html');
    const dom = new JSDOM('<div id="pills-dateRange-tab"></div>' + page, {url: 'https://example.invalid/', runScripts: 'outside-only'});
    t.after(() => dom.window.close());
    const w = dom.window;
    const $ = w.$ = require('jquery')(w);
    w.CSS = {escape: value => value};
    w.columns = [];
    w.url = '/admin/rest/stat/top';
    $('#rootDir').attr({'data-text-empty': 'All', 'data-text': 'All'});
    if (savedCriteria) w.sessionStorage.setItem(storageKey, JSON.stringify(savedCriteria));

    let reply, started, onPause;
    const paused = new Promise(resolve => { onPause = resolve; });
    const requests = [];
    const treeRequests = [];
    const tables = [];
    $.ajaxTransport('+*', options => ({
        send(headers, complete) {
            const url = new URL(options.url, w.location.href);
            if (url.pathname === '/admin/rest/groups/tree/stat/defaultValue') {
                assert.equal(url.searchParams.get('groupId'), String(savedCriteria?.['#rootDir'] ?? -1));
                reply = (status, body, contentType) => complete(status, 'Fixture', {text: body}, contentType ? 'Content-Type: ' + contentType : '');
            } else if (url.pathname === '/admin/rest/groups/tree/stat/tree') {
                treeRequests.push({url, method: options.type, body: options.data});
                complete(200, 'Fixture', {text: JSON.stringify({result: true, items: [{
                    id: '11', text: 'Assigned', icon: 'ti ti-folder-filled',
                    groupDetails: {groupId: 11, fullPath: '/Assigned'}
                }]})}, 'Content-Type: application/json');
            } else {
                requests.push(url);
            }
        },
        abort() {}
    }));
    w.WJ = {
        breadcrumb() {}, showLoader() {}, hideLoader: onPause, translate: key => key,
        dispatchEvent(name, detail) { w.dispatchEvent(new w.CustomEvent(name, {detail})); },
        notifyError(message) { assert.fail(message); },
        DataTable(options) {
            const data = {};
            options.onPreXhr(null, null, null, data);
            tables.push(data.fixed_searchRootDir);
            assert.equal(options.defaultSearch?.['#rootDir'], undefined, 'DataTables must not restore a stale root');
            return {DATA: {id: options.id}, hideButton() {}};
        }
    };
    w.initAmcharts = () => Promise.resolve();
    w.domReady = {add(callback) { started = callback(); }};
    const js = 'admin/v9/src/js/';
    // Keep the tree widget inert while executing its real AJAX adapter and selection event path.
    $.fn.tooltip = function() { return this; };
    $.fn.jstree = function(options) {
        if (typeof options === 'object') {
            const element = this;
            options.core.data({id: '#'}, items => element.data('fixtureItems', items));
        } else assert.equal(options, 'destroy');
        return this;
    };
    w.eval(read(js + 'webjet-jstree.js').replace(/^export /gm, '') + '\nwindow.WebjetJsTree = WebjetJsTree;');
    w.eval(read(js + 'web-components/webjet-dte-jstree.js').replace(/^export /gm, ''));
    const charts = read(js + 'libs/chart/chart-tools.js').replace(/^import .*;/m, '').replace(/^export /gm, '');
    w.eval(charts + '\nwindow.ChartTools = {initReportingFilter, getDateRange, ChartType, saveSearchCriteria, bindFilter};');
    w.eval(w.document.querySelector('script:not([data-th-inline])').textContent);
    return {w, $, paused, started, reply, requests, treeRequests, tables};
}

function assertReport(f, id) {
    assert.deepEqual(f.tables, [id]);
    assert.deepEqual(f.requests.map(url => [url.pathname, url.searchParams.get('searchRootDir') ?? url.searchParams.get('rootDir')]), [
        ['/admin/rest/stat/top/search/findByColumns', id], ['/admin/rest/stat/top/lineChartData', id]
    ]);
}

for (const [label, status, body, contentType] of [
    ['204', 204, '', ''], ['JSON null', 200, 'null', 'application/json'],
    ['empty 200', 200, '', ''], ['invalid JSON', 200, '{', 'application/json'],
    ['invalid ID', 200, '{"groupId":0}', 'application/json'], ['failed lookup', 500, '', '']
]) {
    test(label + ' keeps the report empty until a valid selection', async t => {
        const f = openReport(t, {'#rootDir': '30', '#rootDir-text': 'Saved folder'});
        assert.deepEqual(f.tables, []);
        assert.deepEqual(f.requests, []);
        f.reply(status, body, contentType);
        await f.paused;

        const input = f.$('#rootDir');
        const visible = f.$('webjet-dte-jstree input');
        assert.equal(input.val(), '');
        assert.equal(visible.val(), '');
        assert.ok(visible.attr('placeholder'));
        const saved = JSON.parse(f.w.sessionStorage.getItem(storageKey));
        assert.equal(saved['#rootDir'], '');
        assert.equal(saved['#rootDir-text'], undefined);
        f.$('#botFilterOut').trigger('change');
        f.$('#topDataTable_extfilter').append('<button class="filtrujem"></button>').find('.filtrujem').trigger('click');
        input.trigger('change');
        assert.deepEqual(f.tables, []);
        assert.deepEqual(f.requests, []);

        input.val('11').trigger('change');
        await f.started;
        assertReport(f, '11');
    });
}

test('a null default opens the reporting modal and a real selection releases the report', async t => {
    const f = openReport(t, {'#rootDir': '30', '#rootDir-text': 'Saved hidden folder'});
    f.reply(200, 'null', 'application/json');
    await f.paused;
    const input = f.$('#rootDir');
    const component = f.w.document.querySelector('webjet-dte-jstree');
    assert.equal(input.val(), '');
    assert.equal(input.attr('data-text'), '');
    assert.equal(component.querySelector('input').value, '');
    assert.equal(component.value.length, 1);
    assert.equal(component.value[0].groupId, null);
    assert.equal(input[0].validity.customError, true);
    assert.deepEqual(f.requests, []);

    component.querySelector('.btn-webjet-jstree-item-edit').click();
    assert.equal(f.treeRequests.length, 1);
    const treeRequest = f.treeRequests[0];
    assert.equal(treeRequest.url.pathname, '/admin/rest/groups/tree/stat/tree');
    assert.equal(treeRequest.url.searchParams.get('click'), 'dt-tree-groupid-alldomains-all');
    assert.equal(treeRequest.method, 'POST');
    assert.deepEqual(JSON.parse(treeRequest.body), {id: -1});
    assert.deepEqual(f.requests, []);
    assert.equal(input.val(), '', 'Opening the modal must not choose All');

    const tree = f.$('.jsTree-wrapper [data-rest-url]');
    const selected = tree.data('fixtureItems')[0];
    tree.trigger('select_node.jstree', {
        node: {id: selected.id, icon: selected.icon, original: selected},
        instance: {get_parent() { return '#'; }, get_node() { return null; }}
    });
    await f.started;
    assert.equal(input.val(), '11');
    assert.equal(input.attr('data-text'), '/Assigned');
    assert.equal(component.querySelector('input').value, '/Assigned');
    assert.equal(input[0].validity.customError, false);
    assert.equal(component.querySelector('.custom-modal'), null);
    assertReport(f, '11');
});

test('an explicit authorized All starts the table and charts once', async t => {
    const f = openReport(t);
    assert.deepEqual(f.tables, []);
    assert.deepEqual(f.requests, []);
    f.reply(200, '{"groupId":-1}', 'application/json');
    await f.started;
    assert.equal(f.$('webjet-dte-jstree input').val(), 'All');
    assertReport(f, '-1');
});

test('a previously cleared selection still waits after reopening the report', async t => {
    const f = openReport(t, {'#rootDir': ''});
    await f.paused;
    assert.equal(f.reply, undefined);
    assert.deepEqual(f.tables, []);
    assert.deepEqual(f.requests, []);
    f.$('#rootDir').val('-1').trigger('change');
    await f.started;
    assertReport(f, '-1');
});

test('a permitted fallback replaces the saved folder and label across report visits', async t => {
    const f = openReport(t, {'#rootDir': '30', '#rootDir-text': 'Saved folder'});
    const response = '{"groupId":11,"groupName":"Assigned","fullPath":"/Editorial/Assigned"}';
    f.reply(200, response, 'application/json');
    await f.started;
    assert.equal(f.$('webjet-dte-jstree input').val(), 'Assigned');
    assertReport(f, '11');

    const saved = JSON.parse(f.w.sessionStorage.getItem(storageKey));
    assert.equal(saved['#rootDir'], '11');
    assert.equal(saved['#rootDir-text'], 'Assigned');
    const reopened = openReport(t, saved);
    reopened.reply(200, response, 'application/json');
    await reopened.started;
    assert.equal(reopened.$('webjet-dte-jstree input').val(), 'Assigned');
    assertReport(reopened, '11');
});

for (const [scenario, savedText, expectedText] of [
    ['legacy All label', 'All', 'News'],
    ['missing label', undefined, 'News'],
    ['renamed folder', 'Press', 'News'],
    ['moved folder', '/Archive/News', 'News'],
    ['current full path from the picker', '/Editorial/News', '/Editorial/News']
]) {
    test('reopening a filter with a ' + scenario + ' uses the current folder label', async t => {
        const f = openReport(t, {'#rootDir': '11', '#rootDir-text': savedText});
        f.reply(200, '{"groupId":11,"groupName":"News","fullPath":"/Editorial/News"}', 'application/json');
        await f.started;

        assertReport(f, '11');
        assert.equal(f.$('webjet-dte-jstree input').val(), expectedText);
        assert.equal(f.$('#rootDir').attr('data-text'), expectedText);
        const saved = JSON.parse(f.w.sessionStorage.getItem(storageKey));
        assert.equal(saved['#rootDir'], '11');
        assert.equal(saved['#rootDir-text'], expectedText);
    });
}
