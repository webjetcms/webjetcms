const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { JSDOM } = require('jsdom');

const sourceRoot = path.resolve(__dirname, '../../../main/webapp/admin/v9/src/js');
const axeRoot = path.resolve(sourceRoot, '../../node_modules/axe-core');
const parser = require(path.resolve(sourceRoot, '../../node_modules/parse5'));
const axeLocaleTemplate = require(path.join(axeRoot, 'locales/_template.json'));
const read = file => fs.readFileSync(path.join(sourceRoot, file), 'utf8');
const webjet = read('webjet.js');
const htmlToText = vm.runInNewContext(webjet.slice(webjet.indexOf('const htmlToTextRegex'), webjet.indexOf('function hasPermission(')) + '\nhtmlToText;');
const tick = () => new Promise(resolve => setImmediate(resolve));
const previewResponse = { ok: true, reviewId: 'snapshot-id', virtualPath: '/page/', domainName: 'public.test' };
const until = async predicate => {
    const deadline = Date.now() + 1000;
    while (!predicate()) {
        assert.ok(Date.now() < deadline, 'Expected async operation did not complete');
        await new Promise(resolve => setTimeout(resolve, 1));
    }
};

/** Executes the production analyzer and sidebar against DOM fixtures, with HTTP and axe at their boundaries. */
function fixture(t, html = '<main><h1>Page</h1><p>Content</p></main>', withParser = true) {
    const dom = new JSDOM('<div id="pages_modal"><div class="dialog-buttons"></div><div class="DTE_Body"></div></div>', { url: 'https://cms.test/admin/' });
    const preview = new JSDOM(`<!doctype html><html lang="en"><head><title>Page title</title></head><body>${html}</body></html>`, { url: 'https://public.test/page/' });
    const { window } = dom;
    const $ = require('jquery')(window);
    require('datatables.net')(window, $);
    require('datatables.net-editor')(window, $);
    const editor = new $.fn.dataTable.Editor({ fields: [
        { name: 'title' }, { name: 'data' }, { name: 'searchable', type: 'checkbox', options: [{ label: 'Index', value: true }], unselectedValue: false },
        { name: 'editorFields.custom', getFormatter: JSON.parse }
    ] });
    editor.currentJson = { id: 42, docId: 42, title: 'Stored', data: html, tempId: 1, groupId: 67, virtualPath: '/page/', editorFields: { retained: 'yes' } };
    editor.set('title', 'Unsaved title'); editor.set('data', html); editor.set('searchable', true); editor.set('editorFields.custom', '{"value":"unsaved"}');
    const requests = [], intervals = new Map();
    let timerId = 0;
    window.setInterval = fn => { intervals.set(++timerId, fn); return timerId; };
    window.clearInterval = id => intervals.delete(id);
    $.ajax = options => { const deferred = $.Deferred(); deferred.abort = () => deferred.reject(new Error('abort')); requests.push({ options, deferred }); return deferred; };
    const context = vm.createContext({ window, document: window.document, DOMParser: window.DOMParser, XMLSerializer: window.XMLSerializer,
        URL, TextDecoder, Event: window.Event, AbortController: window.AbortController, $, console: { warn() {} }, setTimeout, clearTimeout,
        clearInterval: window.clearInterval, ResizeObserver: class { observe() {} disconnect() {} },
        loadParserForTest: async () => {
            if (!withParser) throw new Error('Parser unavailable');
            if (editor.field('data').s.opts.wjeditor?.editingMode !== 'html') root.innerHTML = editor.get('data');
            return parser;
        },
        loadAxeForTest: async () => ({ default: frameWindow => frameWindow.axe }),
        loadAxeLocaleForTest: async language => ({ default: require(path.join(sourceRoot, `pages/web-pages-list/review-locales/${language}.json`)) }),
        WJ: { htmlToText, hasPermission: () => true, translate: (key, ...params) => `${key} ${params.join(', ')}`.trim(), urlAddPath: (url, suffix) => url + suffix }
    });
    vm.runInContext(`{ ${read('dashboard/widget-utils.js').replace(/^export /gm, '')}; Object.assign(this, {node, icon, containNativeScroll}); }`, context);
    vm.runInContext(`{ ${read('pages/web-pages-list/review-seo.js').replace(/^export /gm, '')}; Object.assign(this, {analyzeSeo, cleanDescription, REVIEW_MARKER, httpUrl, parseKeyphrases, phraseRange}); }`, context);
    const moduleSource = name => read('pages/web-pages-list/' + name + '.js').replace(/^import .*$/gm, '').replace(/^export /gm, '');
    vm.runInContext(`{ ${moduleSource('review-results')}; Object.assign(this, {reviewResults, detailBaseline, updatedFinding, t: reviewText}); }`, context);
    vm.runInContext(`{ ${moduleSource('review-fields')}; Object.assign(this, {reviewActions, reviewField}); }`, context);
    vm.runInContext(`{ ${moduleSource('review-targets')}; Object.assign(this, {reviewRegions, signature, visualEditor, bindHtmlEditor, bindSources, liveSource, bindApplications, componentEdit}); }`, context);
    const source = moduleSource('editor-review')
        .replace(/import\(\/\* webpackChunkName: "editor-review-parser" \*\/ 'parse5'\)/, 'loadParserForTest()')
        .replace(/import\(\/\* webpackChunkName: "editor-review-axe" \*\/ 'axe-core\/axe.min.js\?review-engine'\)/, 'loadAxeForTest()')
        .replace(/import\(\/\* webpackChunkName: "editor-review-axe-(sk|cs)" \*\/ '\.\/review-locales\/\1\.json'\)/g,
            (match, language) => `loadAxeLocaleForTest('${language}')`);
    vm.runInContext(`{ ${source}; Object.assign(this, {EditorReview, previewHtml, reviewSnapshot, markReviewSource, reviewLocations, reviewAxeLocale, WCAG_TAGS}); }`, context);
    const review = new context.EditorReview({ EDITOR: editor, DATA: { id: 'pages', url: '/admin/rest/web-pages' }, hasPermission: () => true });
    review.mount();
    const root = window.document.createElement('div');
    review.body.innerHTML = '<button id="pills-dt-pages-content-tab" class="active">Content</button>';
    review.body.append(root);
    editor.field('data').s.opts.wjeditor = { editingMode: '', ckEditorInstance: { mode: 'wysiwyg', editable: () => ({ $: root }) } };
    const engine = { configure() {}, run: async () => ({ violations: [], incomplete: [], passes: [] }) };
    review.loadFrame = async () => {
        review.frame = { contentWindow: { axe: engine }, remove() {} };
        return { doc: preview.window.document, ...context.reviewRegions(preview.serialize(), previewResponse.reviewId) };
    };
    t.after(() => { review.dispose(); window.close(); preview.window.close(); });
    const analyze = options => context.analyzeSeo(preview.window.document, { pageUrl: 'https://public.test/page/', ...options });
    return { ...context, root, editor, review, requests, preview: preview.window.document, analyze, intervals, engine };
}

function openFinding(f, id) {
    const row = f.review.results.querySelector('[data-rule="' + id + '"]');
    assert.ok(row, id);
    (row.querySelector('.review-title') || row).click();
    return f.review.sheet;
}

function openRow(f, id, verdict, category) {
    const row = f.review.results.querySelector(`button[data-rule="${id}"]`);
    assert.ok(row?.classList.contains('is-' + category), id);
    assert.equal(row.hasAttribute('aria-label'), false);
    assert.equal(row.hasAttribute('aria-labelledby'), false);
    const expected = f.t('status.' + verdict);
    assert.deepEqual([...row.querySelectorAll('.visually-hidden')].map(node => node.textContent), [expected + '. '], id);
    assert.ok(row.textContent.startsWith(expected + '. ' + row.querySelector('strong').textContent));
    const sheet = openFinding(f, id);
    assert.equal(sheet.querySelector('.wj-editor-review__result strong').textContent, expected, id);
    return sheet;
}

function useReviewTranslations(f, language = '') {
    f.window.userLng = language.slice(1) || 'sk';
    const messages = new Map(Array.from(read('../../../../WEB-INF/classes/text' + language + '-webjet9.properties')
        .matchAll(/^(editor\.review\..+?\.js)=(.+)$/gm), ([, key, value]) => [key, value]));
    f.WJ.translate = (key, ...params) => (messages.get(key) || key).replace(/\{(\d+)\}/g, (_, i) => params[i - 1] ?? '');
}

test('Review resolves relative assets from the page directory and respects explicit template bases', t => {
    const f = fixture(t);
    const html = '<!doctype html><html><head lang="en"><link rel="stylesheet" href="css/page.css"></head></html>';
    const page = 'https://public.test/news/article.html';
    const result = new f.DOMParser().parseFromString(f.previewHtml(html, page), 'text/html');
    assert.equal(result.querySelector('link').href, 'https://cms.test/news/css/page.css');
    const explicit = html.replace('<link', '<base href="/site/"><link');
    assert.equal(f.previewHtml(explicit, page), explicit);
});

test('Review stays hidden in shared editors without preview permission', t => {
    const f = fixture(t);
    f.review.dispose();
    f.WJ.hasPermission = permission => permission !== 'menuWebpages';
    f.review.bindEvents();
    f.window.dispatchEvent(new f.window.CustomEvent('WJ.DTE.opened', { detail: { id: 'pages', action: 'edit' } }));
    assert.equal(f.document.querySelector('.wj-editor-review-toggle'), null);
});

test('Review translations cover every enabled rule and keep the same parameters in each language', t => {
    const f = fixture(t);
    const rules = require(axeRoot).getRules(f.WCAG_TAGS);
    let expected;
    for (const language of ['', '_cz', '_en']) {
        const properties = read('../../../../WEB-INF/classes/text' + language + '-webjet9.properties');
        const messages = new Map();
        for (const [, key, value] of properties.matchAll(/^editor\.review\.(.+?)\.js=(.+)$/gm)) {
            assert.ok(!messages.has(key), 'Duplicate translation ' + key);
            messages.set(key, value.match(/\{\d+\}/g)?.sort() || []);
        }
        for (const { ruleId } of rules) {
            for (const key of ['axe.', 'topic.', 'hint.']) {
                assert.ok(messages.has(key + ruleId), 'Missing translation ' + language + ' ' + key + ruleId);
            }
        }
        expected ??= messages;
        assert.deepEqual(messages, expected);
    }
});

test('Every WCAG detail keeps guidance, verdict and elements visible outside the closed diagnostics', t => {
    const f = fixture(t);
    useReviewTranslations(f);
    const rules = require(axeRoot).getRules(f.WCAG_TAGS).map(({ ruleId, help }) => ({
        id: ruleId, help, nodes: [{ html: '<div>One</div>' }, { html: '<div>Two</div>' }]
    }));
    for (const manual of [false, true]) {
        f.review.render(null, { violations: manual ? [] : rules, incomplete: manual ? rules : [] }, new WeakMap());
        assert.equal(f.review.counts[manual ? 'manual' : 'error'], rules.length);
        for (const { id } of rules) {
            const sheet = openFinding(f, id);
            const detail = sheet.querySelector('.wj-editor-review__detail');
            assert.equal(sheet.querySelector('h3').textContent, f.t('topic.' + id));
            assert.equal(detail.querySelector(':scope > p').textContent, f.t('hint.' + id));
            const result = detail.querySelector(':scope > .wj-editor-review__result');
            assert.ok(result.matches('.wj-editor-review__result' + (manual ? '.is-review' : '.is-error')));
            assert.equal(result.querySelector('strong').textContent, f.t(manual ? 'status.review' : 'status.unmet'));
            assert.equal(result.querySelector('span').textContent, 'WCAG 2.2 · ' + f.t(manual ? 'count.toReview' : 'count.affected'));
            assert.equal(result.querySelector('b').textContent, '2');
            const labels = [...detail.querySelectorAll(':scope > .wj-editor-review__elements strong')].map(el => el.textContent);
            assert.equal(new Set(labels).size, 2);
            const technical = detail.querySelector('details');
            assert.equal(technical.open, false);
            assert.equal(technical.querySelector('summary').textContent, 'Technické podrobnosti');
            assert.equal(detail.querySelector('code:not(details code)'), null);
            technical.querySelector('summary').click();
            assert.equal(technical.open, true);
            assert.deepEqual([...technical.querySelectorAll('strong')].map(el => el.textContent), labels);
            assert.deepEqual([...technical.querySelectorAll('code')].map(el => el.textContent), rules[0].nodes.map(n => n.html));
            f.review.hideDetail();
        }
    }
});

test('Slovak and Czech diagnostics cover every enabled WCAG check and retain measurement placeholders', async t => {
    const f = fixture(t);
    const axe = require(axeRoot);
    const rules = axe._audit.rules.filter(rule => rule.tags.some(tag => f.WCAG_TAGS.includes(tag)));
    const checks = new Set(rules.flatMap(rule => [...rule.any, ...rule.all, ...rule.none]).map(check => typeof check === 'string' ? check : check.id));
    const verify = (original, translated, path) => {
        if (typeof original === 'object') {
            for (const [key, value] of Object.entries(original)) verify(value, translated?.[key], `${path}.${key}`);
        } else {
            assert.equal(typeof translated, 'string', `Missing ${path}`);
            assert.notEqual(translated, original, `Untranslated ${path}`);
            const placeholders = value => [...new Set(value.match(/\$\{[^}]+\}/g) || [])].sort();
            assert.deepEqual(placeholders(translated), placeholders(original), `Lost data in ${path}`);
        }
    };
    for (const language of ['sk', 'cs']) {
        const locale = await f.reviewAxeLocale(language);
        for (const id of checks) {
            for (const outcome of ['fail', 'incomplete']) {
                if (axeLocaleTemplate.checks[id][outcome]) {
                    verify(axeLocaleTemplate.checks[id][outcome], locale.checks[id]?.[outcome], `${language}.${id}.${outcome}`);
                }
            }
        }
        verify(axeLocaleTemplate.failureSummaries, locale.failureSummaries, language);
        verify(axeLocaleTemplate.incompleteFallbackMessage, locale.incompleteFallbackMessage, language);
    }
});

test('Review configures the native locale for Slovak and both Czech codes, leaving English defaults untouched', async t => {
    for (const [language, expected] of [['sk', 'sk'], ['cs', 'cs'], ['cz', 'cs'], ['en', null], ['unknown', null]]) {
        const f = fixture(t);
        f.window.userLng = language;
        let configured = null;
        f.engine.configure = ({ locale }) => { configured = locale.lang; };
        f.engine.run = async () => {
            assert.equal(configured, expected);
            return { violations: [], incomplete: [], passes: [] };
        };
        const run = f.review.run(); await tick();
        f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
        f.requests[1].deferred.resolve({}); await run;
        assert.equal(configured, expected);
        assert.match(f.review.status.textContent, /checked/);
        assert.doesNotMatch(f.review.results.textContent, /wcagFailed/);
    }
});

function loadAxe(preview) {
    const loader = require(path.resolve(sourceRoot, '../dev/review-axe-loader.js'));
    const createAxe = preview.window.eval(loader(fs.readFileSync(path.join(axeRoot, 'axe.min.js'), 'utf8'))
        .replace('export default ', '') + '\ncreateAxe');
    return createAxe(preview.window);
}

test('The actual axe engine renders translated contrast data, alternative fixes and incomplete reasons', async t => {
    const f = fixture(t);
    for (const [language, contrastText, imageText, incompleteText] of [
        ['sk', 'Prvok má nedostatočný kontrast', 'Prvok nemá atribút alt.', 'obrázok na pozadí'],
        ['cs', 'Prvek má nedostatečný kontrast', 'Prvek nemá atribut alt.', 'obrázku na pozadí'],
        ['en', 'Element has insufficient color contrast', 'Element does not have an alt attribute', 'background image']
    ]) {
        const preview = new JSDOM('<!doctype html><html lang="sk"><head><title>Test</title></head><body><p>Footer</p><img src="photo.png"></body></html>', { runScripts: 'outside-only' });
        t.after(() => preview.window.close());
        const axe = loadAxe(preview);
        const locale = await f.reviewAxeLocale(language);
        if (locale) axe.configure({ locale });
        let incomplete = false;
        // JSDOM has no layout; provide measured check data but keep axe's real localization and reporter.
        axe.configure({ rules: [{ id: 'color-contrast', selector: 'p', matches: () => true }], checks: [{ id: 'color-contrast', evaluate() {
            this.data(incomplete ? { messageKey: 'bgImage' } : {
                contrastRatio: 2.87, fgColor: '#ffffff', bgColor: '#00a3e0', fontSize: '10.5pt (14px)',
                fontWeight: 'normal', expectedContrastRatio: '4.5:1'
            });
            return incomplete ? undefined : false;
        } }] });
        const options = { runOnly: { type: 'rule', values: ['color-contrast', 'image-alt'] }, elementRef: true };
        const result = await axe.run(preview.window.document, options);
        const contrast = result.violations.find(rule => rule.id === 'color-contrast').nodes[0].failureSummary;
        assert.ok(contrast.includes(contrastText), contrast);
        for (const value of ['2.87', '#ffffff', '#00a3e0', '14px', '4.5:1']) assert.ok(contrast.includes(value));
        assert.ok(result.violations.find(rule => rule.id === 'image-alt').nodes[0].failureSummary.includes(imageText));
        assert.equal(result.violations.find(rule => rule.id === 'image-alt').nodes[0].element, preview.window.document.querySelector('img'));
        f.review.render(null, result, new WeakMap());
        assert.ok(openFinding(f, 'color-contrast').querySelector('details').textContent.includes(contrast));
        f.review.hideDetail();
        if (language !== 'en') assert.doesNotMatch(contrast, /Fix any|Element has|Expected contrast/);
        incomplete = true;
        const unverified = await axe.run(preview.window.document, options);
        assert.ok(unverified.incomplete.find(rule => rule.id === 'color-contrast').nodes[0].failureSummary.includes(incompleteText));
        f.review.render(null, unverified, new WeakMap());
        const detail = openFinding(f, 'color-contrast');
        assert.ok(detail.querySelector('.wj-editor-review__result.is-review'));
        const reason = detail.querySelector('.wj-editor-review__target').textContent;
        assert.ok(reason.includes(incompleteText));
        assert.doesNotMatch(reason, /Fix all|Fix any|Opravte/);
        f.review.hideDetail();
    }
});

test('Review reads live Editor values and keeps configured-out fields without mutating or submitting the page', t => {
    const f = fixture(t);
    const original = JSON.stringify(f.editor.currentJson);
    f.editor.submit = () => assert.fail('Review must not submit');
    const snapshot = f.reviewSnapshot(f.editor);
    assert.equal(snapshot.title, 'Unsaved title');
    assert.equal(snapshot.tempId, 1);
    assert.equal(snapshot.searchable, true);
    assert.equal(snapshot.editorFields.custom.value, 'unsaved');
    assert.equal(snapshot.editorFields.retained, 'yes');
    assert.equal(JSON.stringify(f.editor.currentJson), original);
});

test('Source markers stay in the preview copy and distinguish identical repeated elements', t => {
    const f = fixture(t, '<p>Same</p><p>Same</p>');
    const marked = f.markReviewSource(f.editor.get('data'));
    assert.match(marked.html, /data-wj-review-node="1"/);
    assert.equal(marked.sources.get('1').occurrence, 1);
    assert.doesNotMatch(f.editor.get('data'), /data-wj-review-node/);
});

test('Content lines refer to the original source before normalization, including repeated links and implicit table elements', t => {
    const f = fixture(t);
    const link = '<a href="#">Same</a>';
    const body = ['<!-- <a href="#"> -->', '<table', ' class="test"><tr><td>', link, '<script>const text = "<a>";</script>', link, '</td></tr></table>'];
    for (const prefix of [[], ['<!doctype html>', '<html><head><title>Title</title></head>', '<body>']]) {
        const html = [...prefix, ...body].join('\r\n');
        const { sources } = f.markReviewSource(html, parser);
        const elements = [...sources.values()];
        assert.deepEqual(elements.filter(item => item.tag === 'a').map(item => item.line), [4 + prefix.length, 6 + prefix.length]);
        assert.equal(elements.find(item => item.tag === 'tbody').line, undefined);
        for (const item of elements.filter(item => item.tag === 'a')) {
            assert.equal(html.slice(item.startOffset, item.endOffset), '<a href="#">');
        }
        assert.equal(elements.find(item => item.tag === 'tbody').startOffset, undefined);
    }
});

test('SEO and WCAG report the actual link, distinguishing content and application HTML in the same block', async t => {
    const f = fixture(t, '<main><h1>Title</h1></main>');
    const link = '<a href="#"><span>Zaplatiť faktúru</span></a>';
    const draft = '<section>\n' + link + '\n!INCLUDE(app)!\n</section>';
    f.editor.field('data').get = () => draft;
    f.engine.run = async (doc, options) => {
        assert.equal(options.elementRef, true);
        return { violations: [{ id: 'link-name', help: 'Check link', nodes: [...doc.querySelectorAll('a')].map(element => ({ element })) }], incomplete: [] };
    };
    const run = f.review.run(); await tick();
    const marked = JSON.parse(f.requests[0].options.data).data;
    f.preview.querySelector('main').innerHTML = '\n\n' + marked.replace('!INCLUDE(app)!', link);
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({}); await run;
    assert.match(f.review.status.textContent, /checked/);
    for (const rule of ['link-name', 'linkEmpty']) {
        openFinding(f, rule);
        const section = f.review.sheet;
        const targets = [...section.querySelectorAll('.wj-editor-review__target')];
        const elements = rule === 'link-name' ? section.querySelectorAll('.wj-editor-review__element') : targets;
        if (rule === 'link-name') {
            assert.equal(section.querySelector('details').open, false);
            assert.match(elements[0].textContent, /1\. Zaplatiť faktúru/);
            assert.match(elements[1].textContent, /2\. Zaplatiť faktúru/);
            assert.match(section.textContent, /askAdmin/);
            section.querySelector('summary').click();
        }
        assert.equal(targets.length, 2);
        assert.match(targets[0].textContent, /contentLine\.js 2/);
        assert.match(targets[0].querySelector('button[aria-haspopup="dialog"]').textContent, /previewLine\.js 4/);
        assert.ok(elements[0].querySelector('.review-focus-source'));
        assert.match(targets[1].textContent, /previewLine\.js 5/);
        assert.match(elements[1].textContent, /generated\.js/);
        assert.ok(targets[1].querySelector('button[aria-haspopup="dialog"]'));
        assert.equal(elements[1].querySelector('.review-focus-source'), null);
        for (const target of targets) assert.equal(target.querySelector('code').textContent, link);
        assert.equal(section.querySelector('a[href="#"]'), null);
        f.review.hideDetail();
    }
    assert.equal(f.editor.get('data'), draft);
});

test('Preview source uses the last checked document and highlights the exact tag on a shared line as inert text', async t => {
    const f = fixture(t);
    const html = ['<!doctype html>', '<html><head><title>Page</title></head><body>', '<main>',
        '<a href="#" data-wj-review-node="0">First</a> 😃 <a href="#" id="second">Second</a>',
        '</main><script>example()</script>', '</body></html>'].join('\r\n');
    const doc = new f.DOMParser().parseFromString(f.previewHtml(html, 'https://public.test/page/'), 'text/html');
    f.review.loadFrame = async () => {
        f.review.frame = { contentWindow: { axe: f.engine }, remove() {} };
        return { doc, ...f.reviewRegions(html, previewResponse.reviewId), injectedBase: doc.head.querySelector('base') };
    };
    // JSDOM lacks native dialog and scrolling support. Browser tests cover focus and visibility.
    f.window.HTMLDialogElement.prototype.showModal = function() { this.open = true; };
    f.window.HTMLDialogElement.prototype.close = function() { this.dispatchEvent(new f.window.Event('close')); };
    let scrolled;
    f.window.HTMLElement.prototype.scrollIntoView = function() { scrolled = this; };
    const run = f.review.run(); await tick();
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({}); await run;
    openFinding(f, 'linkEmpty');
    const buttons = f.review.sheet.querySelectorAll('button[aria-haspopup="dialog"]');
    assert.equal(buttons.length, 2);
    f.editor.set('data', '<p>Changed after the review</p>');
    f.review.markStale();
    buttons[1].click();
    const dialog = f.review.panel.querySelector('dialog');
    assert.equal(dialog.querySelector('mark'), scrolled);
    assert.equal(scrolled.textContent, '<a href="#" id="second">');
    assert.equal(scrolled.parentElement.dataset.line, '4');
    assert.equal(dialog.querySelector('script,a,base'), null);
    assert.equal([...dialog.querySelectorAll('pre > span')].map(row => row.textContent).join('\r\n'), html.replace(' data-wj-review-node="0"', ''));
    assert.equal(f.requests.length, 2);
    dialog.querySelector('button').click();
    assert.equal(f.document.activeElement, buttons[1]);
    assert.equal(dialog.isConnected, false);
    buttons[0].click();
    assert.equal(scrolled.textContent, '<a href="#">');
    f.review.dispose();
    assert.equal(f.document.querySelector('dialog'), null);
    assert.equal(f.review.previewSource, null);
});

test('H1 details show guidance before a separate result for zero, one and multiple headings', t => {
    const f = fixture(t);
    for (const [count, key] of [[0, 'missingH1'], [1, 'seo.headingMainPresent'], [2, 'multipleH1']]) {
        f.preview.querySelector('main').innerHTML = '<h1>Title</h1>'.repeat(count);
        f.review.render(f.analyze(), null, new WeakMap());
        const passed = count === 1;
        const id = passed ? 'headingMainPresent' : 'headingMain';
        const row = f.review.results.querySelector('[data-rule="' + id + '"]');
        assert.equal(row.querySelector('strong').textContent, passed ? f.t(key, count) : f.t(key));
        const sheet = openFinding(f, id);
        assert.equal(sheet.querySelector('h3').textContent, f.t('seo.headingMain'));
        const detail = sheet.querySelector('.wj-editor-review__detail');
        const guidance = [f.t('h1Recommendation')];
        if (!passed) guidance.push(f.t(key + 'Advice'));
        assert.deepEqual([...detail.children].slice(0, guidance.length).map(p => p.textContent), guidance);
        const result = detail.children[guidance.length];
        assert.equal(result.querySelector('strong').textContent, f.t(passed ? 'status.pass' : 'status.unmet'));
        assert.equal(result.querySelector('span').textContent, f.t('h1Count'));
        assert.equal(result.querySelector('b').textContent, String(count));
        assert.equal(detail.querySelectorAll('code').length, passed ? 0 : count);
        f.review.hideDetail();
    }
});

test('Hidden headings and their descendants never count as H1 or become phrase targets', t => {
    const f = fixture(t);
    for (const attr of ['hidden', 'aria-hidden="true"', 'style="display:none"', 'style="visibility:hidden"']) {
        for (const html of [`<h1 ${attr}>Pokus</h1>`, `<div ${attr}><h1>Pokus</h1></div>`]) {
            f.preview.querySelector('main').innerHTML = html + '<p>Text článku.</p>';
            for (const keyphrase of ['', 'pokus']) {
                const seo = f.analyze({ keyphrase });
                const headings = seo.issues.filter(i => i.id.startsWith('heading'));
                assert.deepEqual(Array.from(headings, i => i.id), ['headingMain'], html);
                assert.equal(headings[0].params[0], 0);
                assert.equal(headings[0].elements.length, 0);
                if (!keyphrase) continue;
                const phrase = seo.issues.find(i => i.id === 'phraseHeading');
                assert.equal(phrase.status, 'review');
                assert.equal(phrase.elements.length, 0);
                assert.equal(seo.overview.phraseCount[0].matches.length, 0);
                f.review.render(seo, null, new WeakMap());
                assert.equal(f.review.results.querySelector('[data-rule="headingMainPresent"]'), null);
                for (const id of ['headingMain', 'phraseHeading']) {
                    const sheet = openFinding(f, id);
                    assert.equal(sheet.querySelector('.wj-editor-review__target'), null);
                    assert.equal(sheet.querySelector('.wj-editor-review__result b').textContent, id === 'headingMain' ? '0' : f.t('of', 0, 1));
                    f.review.hideDetail();
                }
            }
        }
    }
});

test('A hidden ancestor outside main excludes headings and phrase targets without changing page metrics', t => {
    const f = fixture(t, '<div style="display:none"><main><h1>Pokus</h1><p>Text článku.</p></main></div>');
    const seo = f.analyze({ keyphrase: 'pokus' });
    assert.equal(seo.issues.find(i => i.id === 'headingMain').params[0], 0);
    assert.equal(seo.issues.find(i => i.id === 'phraseHeading').elements.length, 0);
    assert.equal(seo.overview.phraseCount[0].matches.length, 0);
    assert.equal(seo.metrics.words, 3);
});

test('An empty H1 has one actionable finding with the original preview and content lines', async t => {
    const f = fixture(t);
    for (const content of ['', '&nbsp;<br>', '<span hidden="">Pokus</span>']) {
        const marked = f.markReviewSource(`<p>Text článku.</p>\n<h1>${content}</h1>`, parser);
        f.preview.querySelector('main').innerHTML = '\n' + marked.html;
        f.editor.field('data').get = () => `<p>Text článku.</p>\n<h1>${content}</h1>`;
        for (const keyphrase of ['', 'pokus']) {
            const seo = f.analyze({ keyphrase });
            const headings = seo.issues.filter(i => i.id.startsWith('heading'));
            assert.deepEqual(Array.from(headings, i => i.id), ['headingEmpty'], content);
            assert.equal(headings[0].elements[0], f.preview.querySelector('h1'));
            if (keyphrase) {
                assert.equal(seo.issues.find(i => i.id === 'phraseHeading').status, 'review');
                assert.equal(seo.overview.phraseCount[0].matches.length, 0);
            }
            f.review.phrase.value = keyphrase;
            await check(f);
            assert.equal(f.review.results.querySelector('[data-rule^="headingMain"]'), null);
            // Missing description and canonical URL, one empty heading and optionally four phrase checks.
            assert.equal(f.review.counts.seo, keyphrase ? 7 : 3);
            const sheet = openFinding(f, 'headingEmpty');
            assert.equal(sheet.querySelector('.wj-editor-review__result b').textContent, '1');
            assert.equal(sheet.querySelector('code').textContent, `<h1>${content}</h1>`);
            assert.equal(sheet.querySelector('.wj-editor-review__location').textContent, f.t('previewLine', 3));
            assert.ok(sheet.textContent.includes(f.t('contentLine', 2)));
            assert.match(sheet.textContent, /content\.js/);
            assert.ok(sheet.querySelector('.review-focus-source'));
            f.review.hideDetail();
        }
    }
});

test('Only readable H1s contribute to the main heading count and phrase detail', t => {
    const f = fixture(t);
    const title = '<h1><strong>Pokus</strong></h1>';
    for (const extra of ['<h1 hidden>Iný</h1>', '<h1></h1>', '<h1>Iný</h1>']) {
        f.preview.querySelector('main').innerHTML = title + extra + '<p>Text článku.</p>';
        const seo = f.analyze({ keyphrase: 'pokus' });
        const multiple = extra === '<h1>Iný</h1>';
        const main = seo.issues.find(i => i.id.startsWith('headingMain'));
        assert.equal(main.id, multiple ? 'headingMain' : 'headingMainPresent');
        assert.equal(main.params[0], multiple ? 2 : 1);
        assert.equal(seo.issues.some(i => i.id === 'headingEmpty'), extra === '<h1></h1>');
        assert.equal(seo.overview.phraseCount[0].matches.length, 1);
        f.review.render(seo, null, new WeakMap());
        const codes = id => [...openFinding(f, id).querySelectorAll('code')].map(code => code.textContent);
        assert.deepEqual(codes(main.id), multiple ? [title, extra] : []);
        assert.deepEqual(codes('phraseHeading'), multiple ? [title, extra] : [title]);
        assert.equal(f.review.sheet.querySelector('.wj-editor-review__result b').textContent, f.t('of', 1, 1));
        f.review.hideDetail();
    }
});

test('A readable H1 can pass even when only a paragraph contains the visible phrase', t => {
    const f = fixture(t, '<main><h1>Úvod <span hidden>Pokus</span></h1><p>Pokus</p></main>');
    const seo = f.analyze({ keyphrase: 'pokus' });
    assert.equal(seo.issues.find(i => i.id === 'headingMainPresent').status, 'pass');
    assert.equal(seo.issues.find(i => i.id === 'phraseHeading').status, 'review');
    assert.deepEqual(Array.from(seo.overview.phraseCount[0].matches, m => m.element), [f.preview.querySelector('p')]);
});

test('Hidden levels do not bridge heading jumps and visible empty H2 to H6 retain their targets', t => {
    const f = fixture(t, '<main><h1>Title</h1><h2 hidden>Hidden</h2><h3>Jump</h3>' +
        '<h2></h2><h3>&nbsp;</h3><h4><br></h4><h5><span hidden>Hidden</span></h5><h6></h6></main>');
    const { issues } = f.analyze();
    assert.deepEqual(Array.from(issues.filter(i => i.id === 'headingOrder'), i => i.params.join()), ['H1,H3']);
    assert.deepEqual(Array.from(issues.filter(i => i.id === 'headingEmpty'), i => i.elements[0].tagName), ['H2', 'H3', 'H4', 'H5', 'H6']);
});

test('SEO findings keep individual diagnostics below the recommendation and the group total', t => {
    const f = fixture(t, '<main><h1>Title</h1><h3>Section</h3><h5>Subsection</h5><h2></h2><h3></h3>' +
        '<a href="#">First</a><a href="#"></a><a href="#missing">Link</a><p>' + 'word '.repeat(151) + '</p></main>');
    f.preview.head.insertAdjacentHTML('beforeend', '<script type="application/ld+json">broken</script>'.repeat(2));
    f.review.render(f.analyze(), null, new WeakMap());
    for (const [id, count] of Object.entries({ headingOrder: 2, headingEmpty: 2, linkEmpty: 2, linkFragment: 1,
        longParagraphs: 1, structuredInvalid: 2 })) {
        const sheet = openFinding(f, id);
        const detail = sheet.querySelector('.wj-editor-review__detail');
        assert.equal(detail.firstChild.textContent, f.t('recommend.' + id));
        const result = detail.querySelector('.wj-editor-review__result');
        assert.equal(result.querySelector('strong').textContent, f.t('status.unmet'));
        assert.equal(result.querySelector('b').textContent, String(count));
        assert.ok(result.nextElementSibling.matches('.wj-editor-review__target'));
        assert.equal(detail.querySelectorAll('code').length, count);
        if (id === 'headingOrder') {
            assert.match(detail.textContent, /H1, H3/);
            assert.match(detail.textContent, /H3, H5/);
        }
        if (id === 'linkFragment') assert.match(detail.textContent, /linkFragment.js missing/);
        f.review.hideDetail();
    }
});

test('The search preview is informational and each metadata finding opens its own detail', t => {
    const f = fixture(t);
    const { preview, review } = f;
    preview.title = 'T'.repeat(65);
    preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="' + 'D'.repeat(120) + '">');
    const check = (title, description) => {
        review.render(f.analyze(), null, new WeakMap());
        const heading = review.results.querySelector('h4.review-site');
        assert.equal(heading.textContent, f.t('snippet') + 'public.test');
        assert.equal(heading.closest('button, a'), null);
        assert.equal(heading.tabIndex, -1);
        assert.equal(heading.querySelector('.wj-editor-review__count, .ti-chevron-right'), null);
        heading.click();
        assert.ok(review.sheet.hidden);
        for (const [topic, [id, status, value]] of [['title', title], ['description', description]]) {
            const sheet = openFinding(f, id);
            assert.equal(sheet.querySelector('h3').textContent, f.t('topic.' + topic));
            assert.equal(sheet.querySelector('.wj-editor-review__detail').firstChild.textContent, f.t('recommend.' + topic));
            assert.equal(sheet.querySelectorAll('.wj-editor-review__result').length, 1);
            const result = sheet.querySelector('.wj-editor-review__result');
            assert.equal(result.querySelector('b').textContent, value);
            assert.equal(result.querySelector('strong').textContent, f.t('status.' + status));
            review.hideDetail();
        }
    };
    check(['titleLong', 'unmet', '65'], ['descriptionPresent', 'pass', '120']);
    preview.title = 'Page';
    preview.querySelector('meta').content = 'Short';
    check(['titlePresent', 'pass', '4'], ['descriptionLength', 'unmet', '5']);
    preview.head.insertAdjacentHTML('beforeend', '<title>Duplicate</title><meta name="description" content="Duplicate">');
    check(['titleDuplicate', 'unmet', '2'], ['descriptionDuplicate', 'unmet', '2']);
    assert.equal(review.counts.error, 2);
});

test('SEO length rows name the problem and show the actual and recommended lengths underneath', t => {
    const f = fixture(t);
    useReviewTranslations(f);
    f.preview.title = 'T'.repeat(61);
    f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description">');
    const row = id => f.review.results.querySelector('[data-section=seo] button[data-rule="' + id + '"]');
    for (const [length, problem] of [[119, 'krátky'], [120, null], [160, null], [161, 'dlhý']]) {
        f.preview.querySelector('meta').content = 'D'.repeat(length);
        f.review.render(f.analyze(), null, new WeakMap());
        const description = row('descriptionLength');
        if (!problem) {
            assert.equal(description, null);
            continue;
        }
        assert.equal(description.querySelector('strong').textContent, 'Meta popis je príliš ' + problem);
        assert.match(description.querySelector('small').textContent, new RegExp(length + '.*120–160 znakov'));
    }
    assert.equal(row('titleLong').querySelector('strong').textContent, 'Titulok je príliš dlhý');
    assert.match(row('titleLong').querySelector('small').textContent, /61.*60 znakov/);
});

test('SEO keyphrase results count distinct matching phrases for each location', t => {
    const f = fixture(t, '<main><h1>Title title</h1><p>Other text</p></main>');
    f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="Title, title">');
    f.review.render(f.analyze({ keyphrase: 'title, page, absent' }), null, new WeakMap());
    for (const [id, count] of Object.entries({ phraseTitle: 2, phraseDescription: 1, phraseHeading: 1, phraseIntro: 0 })) {
        const sheet = openFinding(f, id);
        const result = sheet.querySelector('.wj-editor-review__result');
        assert.equal(result.previousElementSibling.textContent, f.t('recommend.' + id));
        assert.equal(result.querySelector('b').textContent, f.t('of', count, 3));
        assert.equal(result.querySelector('strong').textContent, f.t(count ? 'status.pass' : 'status.unmet'));
        f.review.hideDetail();
    }
});

test('SEO row prefixes match localized verdicts and preserve grouped counts and hints under the SEO filter', t => {
    const f = fixture(t, '<main><p>Úvod článku.</p><p><a href="">Prvý odkaz</a> <a href="">Druhý odkaz</a></p></main>');
    const { review } = f;
    for (const language of ['', '_cz', '_en']) {
        useReviewTranslations(f, language);
        review.render(f.analyze({ keyphrase: 'pokus' }), { violations: [], incomplete: [] }, new WeakMap());
        if (!review.filter) review.filters.querySelector('[data-filter=seo]').click();
        const section = review.results.querySelector('[data-section=seo]:not([hidden])');
        for (const [id, title, hint] of [['headingMain', 'missingH1', 'h1Hint'], ['linkEmpty', 'linkEmptyGroup', 'generated'],
            ['phraseIntro', 'seo.phraseIntro', 'generated']]) {
            const row = section.querySelector(`[data-rule="${id}"]`);
            assert.equal(row.querySelector('strong').textContent, f.t(title));
            assert.equal(row.querySelector('small').textContent, f.t(hint));
            if (id === 'linkEmpty') {
                const label = language === '_en' ? '2 links' : '2 odkazy';
                assert.equal(row.querySelector('.wj-editor-review__count').textContent, label);
                assert.equal(row.textContent.split(label).length, 2);
            }
            openRow(f, id, 'unmet', 'review');
            review.hideDetail();
        }
    }
});

test('A matching introduction moves from SEO to passed with a single new verdict after rechecking', async t => {
    const f = fixture(t, '<main><p>Úvod článku.</p></main>');
    const { review } = f;
    review.phrase.value = 'pokus';
    await check(f);
    review.filters.querySelector('[data-filter=seo]').click();
    const count = review.counts.seo;
    openRow(f, 'phraseIntro', 'unmet', 'review');
    const old = review.detailTrigger;
    review.results.scrollTop = 137;
    review.collapsed.add('manual');
    f.preview.querySelector('p').textContent = 'Pokus v článku.';
    await check(f);
    assert.equal(review.sheet.hidden, false);
    assert.ok(review.header.inert && review.results.inert && review.footer.inert);
    assert.match(review.sheet.querySelector('[role=status]').textContent, /resolved.*phraseIntro/);
    assert.ok(review.sheet.querySelector('.wj-editor-review__result.is-pass'));
    assert.equal(review.results.scrollTop, 137);
    assert.ok(review.collapsed.has('manual'));
    assert.equal(old.isConnected, false);
    review.hideDetail();
    assert.equal(f.document.activeElement, review.filters.lastChild);
    assert.equal(review.counts.seo, count - 1);
    assert.equal(review.filter, 'seo');
    assert.equal(review.results.querySelectorAll('[data-rule=phraseIntro]').length, 1);
    assert.ok(review.results.querySelector('[data-section=passed][hidden] [data-rule=phraseIntro]'));
    review.filters.querySelector('[data-filter=seo]').click();
    openRow(f, 'phraseIntro', 'pass', 'pass');
});

for (const attempts of [1, 2]) {
    test(`Introduction confirms the fix once after ${attempts} partial ${attempts === 1 ? 'check' : 'checks'}`, async t => {
        const f = fixture(t, '<main><h1>Kontrola V07</h1><p>Orange opäť získal ocenenie.</p></main>');
        useReviewTranslations(f);
        const { review } = f;
        review.phrase.value = 'Orange získal';
        await check(f);
        review.filters.querySelector('[data-filter=seo]').click();
        const sheet = openRow(f, 'phraseIntro', 'unmet', 'review');
        const notice = sheet.querySelector('[role=status]');
        const result = () => sheet.querySelector('.wj-editor-review__result b').textContent;
        assert.equal(result(), '0 zo 1');
        f.preview.querySelector('p').textContent = 'Orange získal ocenenie.';
        const verify = (state, message) => {
            assert.equal(notice.parentElement.dataset.state, state);
            assert.equal(notice.textContent, message);
            assert.equal(sheet.querySelector('.wj-editor-review__result strong').textContent, 'Splnené');
            assert.equal(result(), '1 zo 1');
            assert.equal(sheet.querySelector('.wj-editor-review__checked-phrases .is-found span').textContent, 'Orange získal');
        };
        for (let i = 0; i < attempts; i++) {
            await check(f, null);
            verify('partial', 'HTTP pravidlá indexovania sa nepodarilo overiť.');
        }
        await check(f);
        verify('resolved', 'Aspoň jedna fráza v úvodnom odseku · Problém bol odstránený.');
        await check(f);
        verify('updated', 'Splnené · Nájdené kľúčové frázy 1 zo 1');
    });
}

test('A partial introduction match cannot confirm a reverted fix or carry over to another detail', async t => {
    const f = fixture(t, '<main><h1>Orange</h1><p>Text</p></main>');
    const p = f.preview.querySelector('p');
    f.review.phrase.value = 'Orange';
    await check(f);
    const sheet = openFinding(f, 'phraseIntro');
    p.textContent = 'Orange';
    await check(f, null);
    p.textContent = 'Text';
    await check(f);
    assert.ok(sheet.querySelector('.is-unmet'));
    assert.doesNotMatch(sheet.textContent, /resolved/);
    p.textContent = 'Orange';
    await check(f, null);
    f.review.hideDetail();
    openRow(f, 'phraseHeading', 'pass', 'pass');
    await check(f);
    assert.match(sheet.textContent, /phraseHeading/);
    assert.doesNotMatch(sheet.textContent, /resolved|phraseIntro/);
});

test('An initially passing introduction cannot be resolved by a transient partial failure', async t => {
    const f = fixture(t, '<main><p>Orange</p></main>');
    f.review.phrase.value = 'Orange';
    await check(f);
    const sheet = openRow(f, 'phraseIntro', 'pass', 'pass');
    f.preview.querySelector('p').textContent = 'Text';
    await check(f, null);
    assert.ok(sheet.querySelector('.is-unmet'));
    f.preview.querySelector('p').textContent = 'Orange';
    await check(f);
    assert.ok(sheet.querySelector('.is-pass'));
    assert.doesNotMatch(sheet.textContent, /resolved/);
});

test('Intentional robots directives require review and unverifiable headers never receive a verdict', t => {
    const f = fixture(t);
    for (const [header, id, status] of [['noindex', 'noindex', 'review'], ['nofollow', 'nofollow', 'review'],
        ['', 'indexAllowed', 'pass'], [null, 'indexUnknown', 'unknown']]) {
        f.review.render(f.analyze({ robotsHeader: header || '', headersChecked: header !== null }), { violations: [], incomplete: [] }, new WeakMap());
        assert.equal(f.review.partial, header === null);
        // The missing description and canonical URL always count, unknown headers never do.
        assert.equal(f.review.counts.seo, header ? 3 : 2);
        const result = openRow(f, id, status, status === 'pass' ? 'pass' : 'review').querySelector('.wj-editor-review__result');
        assert.match(result.previousElementSibling.textContent, /recommend\./);
        assert.equal(result.querySelector('span').textContent, f.t('seo.' + id));
        assert.equal(result.querySelector('b'), null);
        f.review.hideDetail();
    }
});

test('Duplicate and invalid metadata have excerpts while missing tags and header-only directives have no invented location', t => {
    const f = fixture(t, '<main><p>Text</p></main>');
    f.preview.head.insertAdjacentHTML('beforeend', '\n<link rel="canonical" href="/first">\n<link rel="canonical" href="/second">\n' +
        '<script type="application/ld+json">broken' + 'x'.repeat(300) + '</script>');
    const seo = f.analyze({ robotsHeader: 'noindex' });
    const locations = f.reviewLocations(f.preview, f.preview.documentElement.outerHTML, parser);
    f.review.render(seo, null, locations);
    const row = id => openFinding(f, id);
    assert.deepEqual([...row('canonicalDuplicate').querySelectorAll('code')].map(code => code.textContent),
        ['<link rel="canonical" href="/first">', '<link rel="canonical" href="/second">']);
    const script = row('structuredInvalid').querySelector('code').textContent;
    assert.equal(script.length, 180);
    assert.match(script, /^<script type="application\/ld\+json">brokenx+…$/);
    assert.equal(f.review.panel.querySelector('script'), null);
    for (const id of ['headingMain', 'noindex']) assert.equal(row(id).querySelector('code'), null);
    openFinding(f, 'descriptionMissing');
    assert.match(f.review.sheet.textContent, /descriptionMissing/);
    assert.equal(f.review.sheet.querySelector('[data-field]'), null);
    assert.match(f.review.sheet.textContent, /unavailable/);
});

test('Review serializes custom multiselects as strings while retaining collection fields and live values', t => {
    const f = fixture(t);
    f.editor.add(['fieldA', 'fieldJ', 'fieldT', 'perexGroups'].map(name => ({ name, type: 'checkbox',
        options: ['First', 'Second', 'true'] })));
    f.editor.set('fieldA', ['First', 'Second']);
    f.editor.set('fieldJ', []);
    f.editor.set('fieldT', ['true']);
    f.editor.set('perexGroups', ['First', 'Second']);
    const snapshot = f.reviewSnapshot(f.editor);
    assert.equal(snapshot.fieldA, 'First|Second');
    assert.equal(snapshot.fieldJ, '');
    assert.equal(snapshot.fieldT, 'true');
    assert.deepEqual(Array.from(snapshot.perexGroups), ['First', 'Second']);
    assert.deepEqual(f.editor.get('fieldA'), ['First', 'Second']);
    assert.deepEqual(f.editor.get('fieldJ'), []);
});

test('Word and keyphrase checks handle diacritics, sibling blocks and hidden code without a minimum word penalty', t => {
    const f = fixture(t, '<main><h1>Žltý kôň</h1><p>Žltý kôň</p><p>beží.</p><script>hidden secret</script><div hidden>hidden text</div></main>');
    assert.equal(f.analyze().metrics.words, 5);
    assert.equal(f.analyze().issues.find(x => x.id === 'wordCount').status, 'info');
    const result = f.analyze({ keyphrase: 'zlty kon, kon bezi, hidden' });
    assert.deepEqual(Array.from(result.overview.phraseCount, group => group.matches.length), [2, 0, 0]);
});

test('Literal phrases retain punctuation and skip hidden text and parts of compound words', t => {
    const f = fixture(t, '<main><p>C, C# a C<strong>++</strong> C++x e-mail SEO-friendly a.b axb</p>' +
        '<p style="display: none !important">C++</p><p style="color:red; visibility: hidden">C#</p></main>');
    f.preview.title = 'C, axb a SEO-friendly';
    const result = f.analyze({ keyphrase: 'C++, C#, mail, SEO, a.b' });
    const groups = result.overview.phraseCount;
    assert.deepEqual(Array.from(groups, group => group.matches.length), [1, 1, 0, 0, 1]);
    const match = groups[0].matches[0];
    assert.equal(f.phraseRange(match.element, match).toString(), 'C++');
    assert.equal(result.issues.find(i => i.id === 'phraseTitle').status, 'review');
});

test('Word counts, metadata and highlights agree on decomposed accents and whole words', t => {
    const text = 'Žltý kôň'.normalize('NFD');
    const f = fixture(t, '<main><p>' + text + ' a žltý koník, website web e-mail O’Connor</p></main>');
    f.preview.title = text;
    f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="O’Connor">');
    const result = f.analyze({ keyphrase: 'absent, zlty kon, web, mail, e-mail, O’Connor' });
    assert.equal(result.metrics.words, 9);
    assert.deepEqual(Array.from(result.overview.phraseCount, group => group.matches.length), [0, 1, 1, 0, 1, 1]);
    const match = result.overview.phraseCount[1].matches[0];
    assert.equal(f.phraseRange(match.element, match).toString(), text);
    assert.equal(result.issues.find(i => i.id === 'phraseTitle').status, 'pass');
    assert.equal(result.issues.find(i => i.id === 'phraseDescription').status, 'pass');
});

test('Preview marking preserves fragment styles and scripts and complete HTML document metadata', t => {
    const f = fixture(t);
    const fragment = '<style>p { color: red }</style><script>window.example = 1;</script><p>Content</p>';
    const marked = f.markReviewSource(fragment);
    assert.match(marked.html, /<style[^>]*>p \{ color: red \}<\/style>/);
    assert.match(marked.html, /<script[^>]*>window.example = 1;<\/script>/);
    const full = f.markReviewSource('<!doctype html><html lang="sk"><head><title>Full document</title><meta name="description" content="Description"></head><body class="mail"><p>Body</p></body></html>');
    const parsed = new JSDOM(full.html).window.document;
    assert.ok(parsed.doctype);
    assert.equal(parsed.documentElement.lang, 'sk');
    assert.equal(parsed.title, 'Full document');
    assert.equal(parsed.body.className, 'mail');
    assert.equal(parsed.querySelector('meta[name=description]').content, 'Description');
    assert.ok(parsed.querySelector('p[data-wj-review-node]'));
    parsed.defaultView.close();
});

test('Duplicate page titles exclude inline SVG titles', t => {
    const f = fixture(t, '<svg><title>Logo</title></svg>');
    assert.ok(f.analyze().issues.some(x => x.id === 'titlePresent'));
    f.preview.head.insertAdjacentHTML('beforeend', '<title>Second page title</title>');
    assert.ok(f.analyze().issues.some(x => x.id === 'titleDuplicate'));
});

test('Canonical URLs reject blank, non-web and fragmented values', t => {
    const f = fixture(t);
    assert.equal(f.httpUrl(undefined, 'https://public.test'), null);
    assert.equal(f.httpUrl('javascript:alert(1)'), null);
    const canonical = f.preview.createElement('link'); canonical.rel = 'canonical'; canonical.href = '/page/#fragment'; f.preview.head.append(canonical);
    assert.ok(f.analyze().issues.some(x => x.id === 'canonicalInvalid' && x.status === 'error'));
    canonical.href = '/page/';
    assert.ok(f.analyze().issues.some(x => x.id === 'canonicalPresent'));
    f.preview.head.append(canonical.cloneNode());
    assert.ok(f.analyze().issues.some(x => x.id === 'canonicalDuplicate'));
});

test('Canonical attribution compares the entire Ninja override on the public destination domain', t => {
    const f = fixture(t);
    const link = f.preview.createElement('link');
    link.rel = 'canonical';
    f.preview.head.append(link);
    const pageUrl = 'https://moved.test:8443/new/';
    const path = '/clovek/?a=1&b=2#úvod';
    link.href = 'https://moved.test:8443' + path;
    const issue = fieldQ => f.analyze({ pageUrl, fieldQ }).issues.find(i => i.id === 'canonicalInvalid');
    for (const value of [path, link.getAttribute('href')]) {
        assert.equal(issue(value).field, 'canonical');
        assert.equal(issue(value).params[0], '#úvod');
    }
    for (const value of [undefined, '', '#úvod', 42, 'https://public.test' + path, 'https://moved.test' + path,
        'http://moved.test:8443' + path, '/other/?a=1&b=2#úvod', '/clovek/?a=1#úvod', path + '2', '/clovek/#úvod']) {
        assert.equal(issue(value).field, 'template', String(value));
    }
    link.href = '#úvod';
    assert.equal(issue('#úvod').field, 'template');
});

function canonicalFixture(t, value = 'https://public.test/clovek/#uvod') {
    const f = fixture(t);
    f.editor.add({ name: 'fieldQ' });
    const q = addField(f, 'fieldQ', 'Kanonická URL adresa', 'link');
    q.tab.textContent = 'Voliteľné polia';
    const picker = f.document.createElement('button');
    picker.type = 'button';
    q.control.after(picker);
    picker.onclick = () => assert.fail('Unexpected file picker');
    f.editor.set('fieldQ', value);
    const link = f.preview.createElement('link');
    link.rel = 'canonical';
    link.href = value.startsWith('/') ? 'https://public.test' + value : value;
    f.preview.head.append(link);
    f.window.requestAnimationFrame = callback => callback();
    q.field.scrollIntoView = () => {};
    q.control.getClientRects = () => [{}];
    q.tab.onclick = () => {
        q.pane.classList.add('active');
        f.$(q.tab).trigger('shown.bs.tab');
    };
    return { ...f, q, link };
}

test('The priority card and detail focus the unchanged canonical input, then a correction removes one error', async t => {
    const f = canonicalFixture(t);
    await check(f);
    const card = f.review.results.querySelector('.wj-editor-review__feature[data-rule=canonicalInvalid]');
    assert.equal(f.review.counts.error, 1);
    assert.match(card.textContent, /#uvod/);
    assert.doesNotMatch(card.textContent, /generated|template/);
    const edit = card.querySelector('button[data-field=fieldQ]');
    assert.equal(edit.textContent, f.t('editCanonical'));
    assert.match(edit.getAttribute('aria-label'), /editCanonical.*Kanonická URL adresa.*Voliteľné polia/);
    edit.click();
    assert.equal(f.document.activeElement, f.q.control);
    assert.ok(f.q.field.classList.contains('wj-review-highlight'));
    f.q.pane.classList.remove('active');
    const sheet = openFinding(f, 'canonicalInvalid');
    assert.equal(sheet.querySelector('code').textContent, f.link.outerHTML);
    assert.ok(sheet.querySelector('.wj-editor-review__location'));
    assert.doesNotMatch(sheet.textContent, /template|recommend.canonical.js/);
    sheet.querySelector('[data-field=fieldQ]').click();
    assert.equal(f.document.activeElement, f.q.control);
    assert.equal(f.q.control.value, 'https://public.test/clovek/#uvod');
    for (const value of ['https://public.test/clovek/', '']) {
        f.editor.set('fieldQ', value);
        f.link.href = value || previewResponse.virtualPath;
        await check(f);
        assert.equal(f.review.counts.error, 0);
        assert.ok(f.review.results.querySelector('[data-rule=canonicalPresent]'));
        assert.equal(f.review.results.querySelector('[data-field=fieldQ]'), null);
    }
});

test('A regular canonical row explains the actual fragment as text and preserves a relative override', async t => {
    const value = '/clovek/#úvod<b>text</b>$&{1}';
    const f = canonicalFixture(t, value);
    const messages = new Map(Array.from(read('../../../../WEB-INF/classes/text-webjet9.properties')
        .matchAll(/^(editor\.review\..+?\.js)=(.+)$/gm), ([, key, text]) => [key, text]));
    // WJ.translate uses replacement strings and then clears unused parameters.
    f.WJ.translate = (key, ...params) => params.reduce((text, param, index) =>
        text.replaceAll('{' + (index + 1) + '}', param), messages.get(key) || key).replace(/\{\d+\}/g, '');
    f.engine.run = async () => ({ incomplete: [], violations: [{ id: 'frame-title', impact: 'serious', nodes: [] }] });
    await check(f);
    const row = f.review.results.querySelector('button[data-rule=canonicalInvalid]');
    const sheet = openRow(f, 'canonicalInvalid', 'unmet', 'error');
    for (const element of [row, sheet]) {
        assert.match(element.textContent, /Kanonická adresa obsahuje/);
        assert.match(element.textContent, /Voliteľné polia.*Kanonická URL adresa.*odstráňte/);
        assert.ok(element.textContent.includes(value.slice(value.indexOf('#'))));
        assert.doesNotMatch(element.textContent, /šablón|vývojár/i);
        assert.equal(element.querySelector('b'), null);
    }
    sheet.querySelector('[data-field=fieldQ]').click();
    assert.equal(f.document.activeElement, f.q.control);
    assert.equal(f.q.control.value, value);
});

test('Unavailable, repurposed or unrelated Q fields keep the unknown origin fallback and preview location', async t => {
    const f = canonicalFixture(t);
    const definition = f.editor.currentJson.editorFields.fieldsDefinition[0];
    const label = f.q.field.querySelector('label');
    for (const [object, key, value] of [[f.q.control, 'readOnly', true], [f.q.control, 'disabled', true],
        [f.q.tab, 'hidden', true], [f.q.tab, 'disabled', true], [definition, 'disabled', true],
        [definition, 'type', 'image'], [f.q.field, 'hidden', true], [f.link, 'href', 'https://other.test/clovek/#uvod']]) {
        const original = object[key];
        object[key] = value;
        await check(f);
        assert.equal(f.review.results.querySelector('[data-field=fieldQ]'), null, key);
        const sheet = openFinding(f, 'canonicalInvalid');
        assert.equal(sheet.querySelector('[data-field]'), null, key);
        assert.match(sheet.textContent, /generated/);
        assert.ok(sheet.querySelector('.wj-editor-review__location'));
        f.review.hideDetail();
        object[key] = original;
    }
    definition.label = label.textContent = 'Product URL';
    await check(f);
    assert.equal(f.review.results.querySelector('[data-field=fieldQ]'), null);
    f.editor.currentJson.fieldQ = f.editor.get('fieldQ');
    f.editor.clear('fieldQ');
    await check(f);
    assert.equal(openFinding(f, 'canonicalInvalid').querySelector('[data-field]'), null);
});

test('A stale canonical detail asks for a recheck without claiming the input is inaccessible', async t => {
    const f = canonicalFixture(t);
    await check(f);
    f.editor.set('fieldQ', '/corrected/');
    f.review.markStale();
    assert.ok(f.review.results.querySelector('[data-field=fieldQ]').disabled);
    const sheet = openFinding(f, 'canonicalInvalid');
    assert.equal(sheet.querySelector('[data-field]'), null);
    assert.match(sheet.textContent, /stale/);
    assert.doesNotMatch(sheet.textContent, /unavailable/);
});

test('Old canonical actions reject changes, revoked access and replaced controls even during tab activation', async t => {
    const f = canonicalFixture(t);
    await check(f);
    const action = f.review.results.querySelector('[data-field=fieldQ]');
    const original = f.q.control.value;
    f.editor.set('fieldQ', '/other/');
    action.click();
    assert.ok(!f.q.pane.classList.contains('active'));
    f.editor.set('fieldQ', original);
    await check(f);
    const edit = openFinding(f, 'canonicalInvalid').querySelector('[data-field=fieldQ]');
    f.q.control.readOnly = true;
    edit.click();
    assert.ok(!f.q.pane.classList.contains('active'));
    f.q.control.readOnly = false;
    const activate = f.q.tab.onclick;
    f.q.tab.onclick = () => {
        const clone = f.q.control.cloneNode();
        clone.getClientRects = () => [{}];
        f.q.control.replaceWith(clone);
        activate();
    };
    f.review.results.querySelector('[data-field=fieldQ]').click();
    assert.ok(!f.q.field.classList.contains('wj-review-highlight'));
    assert.match(f.review.status.textContent, /unavailable/);
});

test('Missing, duplicate, empty and malformed canonical links keep distinct diagnostics', async t => {
    const f = canonicalFixture(t);
    f.link.remove();
    await check(f);
    assert.ok(f.review.results.querySelector('[data-section=seo] [data-rule=canonicalMissing]'));
    assert.equal(openFinding(f, 'canonicalMissing').querySelector('[data-field]'), null);
    f.review.hideDetail();
    const copy = f.link.cloneNode();
    f.preview.head.append(f.link, copy);
    await check(f);
    const duplicate = openFinding(f, 'canonicalDuplicate');
    assert.equal(f.review.counts.error, 1);
    assert.equal(duplicate.querySelectorAll('.wj-editor-review__location').length, 2);
    assert.equal(duplicate.querySelector('[data-field]'), null);
    f.review.hideDetail();
    copy.remove();
    for (const href of ['', 'mailto:team@example.org', 'https://[bad/']) {
        f.link.href = href;
        f.editor.set('fieldQ', href);
        await check(f);
        assert.equal(f.review.counts.error, 1);
        const sheet = openFinding(f, 'canonicalInvalid');
        assert.doesNotMatch(sheet.textContent, /canonicalFragment|#/);
        assert.equal(!!sheet.querySelector('[data-field=fieldQ]'), href.startsWith('https'));
        f.review.hideDetail();
    }
});

test('SEO analyzes the page article rather than navigation, footer or an empty perex-image paragraph', t => {
    const f = fixture(t, '<header><p>Navigation</p><a href="#">Menu</a></header><article><h1>Webové stránky</h1><p><img alt="" src="photo.png"></p><p data-wj-review-node="0">Webové stránky pomáhajú.</p></article><footer><h5>Footer</h5><p>Footer text</p></footer>');
    const result = f.analyze({ keyphrase: 'webové stránky' });
    assert.equal(result.issues.find(x => x.id === 'phraseIntro').status, 'pass');
    assert.equal(result.metrics.words, 5);
    assert.ok(!result.issues.some(x => ['headingOrder', 'linkEmpty'].includes(x.id)));
});

for (const [keyphrase, found, counts] of [
    ['Orange získal', 1, [1]],
    ['Kategórie', 0, [0]],
    ['Orange získal, Kategórie, Kontakt redakcie', 1, [1, 0, 0]]
]) {
    test('Phrase checks use the article inside a shared main for ' + keyphrase, t => {
        const f = fixture(t, `<main>
            <header><nav><p>Kategórie</p></nav></header>
            <article>
                <h1>Digitálna prístupnosť</h1>
                <p><img src="photo.png" alt=""></p>
                <p hidden>Skrytý odsek</p>
                <p data-wj-review-node="0">Orange <strong>získal</strong> ocenenie.</p>
                <p>Ďalší text článku.</p>
            </article>
            <footer><p>Kontakt redakcie</p></footer>
        </main>`);
        const result = f.analyze({ keyphrase });
        const intro = result.issues.find(issue => issue.id === 'phraseIntro');
        assert.equal(intro.status, found ? 'pass' : 'review');
        assert.deepEqual(Array.from(intro.params), [found, counts.length]);
        assert.equal(intro.elements[0], f.preview.querySelector('[data-wj-review-node]'));
        assert.deepEqual(Array.from(result.overview.phraseCount, group => group.matches.length), counts);
        if (found) {
            const match = result.overview.phraseCount[0].matches[0];
            assert.equal(match.element, intro.elements[0]);
            assert.equal(f.phraseRange(match.element, match).toString(), 'Orange získal');
        }
    });
}

test('A page without a readable paragraph has no introduction or navigation target', t => {
    const f = fixture(t, '<main><nav><p>Menu</p></nav><article><p><br></p><p hidden>Menu</p></article><footer><p>Menu</p></footer></main>');
    const result = f.analyze({ keyphrase: 'Menu' });
    const intro = result.issues.find(issue => issue.id === 'phraseIntro');
    assert.equal(intro.status, 'review');
    assert.equal(intro.elements.length, 0);
    assert.equal(result.overview.phraseCount[0].matches.length, 0);
});

test('An unmarked lead and a template H1 remain readable without an article', t => {
    const f = fixture(t, `<div role="main">
        <header><p>Brand</p><h1>Headline</h1></header>
        <div role="navigation"><p>Menu</p></div>
        <section><p>Lead</p><p data-wj-review-node="0">Body</p></section>
        <footer><p>Contact</p></footer>
    </div>`);
    const result = f.analyze({ keyphrase: 'Lead, Headline, Body, Brand, Menu, Contact' });
    assert.equal(result.issues.find(i => i.id === 'phraseIntro').elements[0], f.preview.querySelector('section p'));
    assert.equal(result.issues.find(i => i.id === 'phraseHeading').status, 'pass');
    assert.deepEqual(Array.from(result.overview.phraseCount, group => group.matches.length), [1, 1, 1, 0, 0, 0]);
});

test('Editor markers identify the article while preserving its header, other content and page metrics', t => {
    const f = fixture(t, `<main>
        <article><h1>Teaser</h1><p>Teaser</p><a href="#missing"><img src="photo.png"></a></article>
        <h1>Headline</h1>
        <article><header><nav><p>Menu</p></nav><p>Lead</p></header><p data-wj-review-node="0">Body</p></article>
        <section id="more"><p>More</p><a href="#more">Link</a></section>
    </main>`);
    const result = f.analyze({ keyphrase: 'Lead, Body, More, Teaser, Menu, Headline' });
    assert.equal(result.issues.find(i => i.id === 'phraseIntro').elements[0], f.preview.querySelector('header > p'));
    const heading = result.issues.find(i => i.id === 'phraseHeading');
    assert.equal(heading.status, 'pass');
    assert.deepEqual(Array.from(heading.elements), [f.preview.querySelector('main > h1')]);
    assert.deepEqual(Array.from(result.overview.phraseCount, group => group.matches.length), [1, 1, 1, 0, 0, 1]);
    assert.equal(result.metrics.images, 1);
    assert.equal(result.metrics.internal, 2);
    assert.deepEqual(Array.from(result.issues.filter(i => i.id === 'linkFragment'), i => i.params[0]), ['missing']);
});

test('A rendered article without editor markers still includes its lead and later sections', t => {
    const f = fixture(t, '<main><header><p>Brand</p></header><aside><p>Notice</p></aside><article><header><p>Lead</p></header>' +
        '<section><p>Body</p></section></article><footer><p>Contact</p></footer></main>');
    const result = f.analyze({ keyphrase: 'Lead, Body, Brand, Contact' });
    assert.equal(result.issues.find(i => i.id === 'phraseIntro').elements[0], f.preview.querySelector('article p'));
    assert.deepEqual(Array.from(result.overview.phraseCount, group => group.matches.length), [1, 1, 0, 0]);
});

test('Noindex from response headers is reported; unavailable headers cannot produce an indexing pass', t => {
    const f = fixture(t);
    assert.ok(f.analyze({ robotsHeader: 'googlebot: noindex', headersChecked: true }).issues.some(x => x.id === 'noindex'));
    assert.ok(f.analyze().issues.some(x => x.id === 'indexUnknown'));
    assert.ok(!f.analyze().issues.some(x => x.id === 'indexAllowed'));
});

test('Links distinguish internal/external URLs and validate local fragments without crawling mail or telephone links', t => {
    const f = fixture(t, '<main><h1>Title</h1><a href="/other">Local</a><a href="https://else.test">External</a><a href="mailto:a@b.test">Mail</a><a href="tel:123">Phone</a><a href="#missing">Missing</a><a href="#there">There</a><p id="there">Target</p></main>');
    const result = f.analyze();
    assert.equal(result.metrics.internal, 3); assert.equal(result.metrics.external, 1);
    assert.equal(result.issues.filter(x => x.id === 'linkFragment').length, 1);
    assert.equal(result.issues.find(x => x.id === 'linkFragment').params[0], 'missing');
});

test('Overview compares the public hostname regardless of HTTP scheme and port', t => {
    const f = fixture(t, '<main><a href="/contact">Relative</a>' +
        '<a href="https://WWW.example.test/shop">HTTPS</a><a href="//www.example.test:9080/news">Other port</a>' +
        '<a href="https://shop.example.test/">Subdomain</a><a href="http://www.example.test.other.test/">Other domain</a></main>');
    const { metrics, overview } = f.analyze({ pageUrl: 'http://www.example.test/article' });
    assert.equal(metrics.internal, 3);
    assert.equal(metrics.external, 2);
    assert.deepEqual(Array.from(overview.internal, link => link.url), [
        'http://www.example.test/contact', 'https://www.example.test/shop', 'http://www.example.test:9080/news'
    ]);
    assert.deepEqual(Array.from(overview.external, link => link.label), ['Subdomain', 'Other domain']);
});

test('Icon links on the same line use their labels and image alternatives to distinguish findings', t => {
    const f = fixture(t, '<main><a href="#" aria-label="App Store"><img alt=""></a><a href="#"><img alt="Google Play"></a><a href="#"></a></main>');
    const issues = f.analyze().issues.filter(issue => issue.id.startsWith('linkEmpty'));
    assert.deepEqual(Array.from(issues, issue => issue.params[0]), ['App Store', 'Google Play', '']);
    assert.equal(issues[2].id, 'linkEmptyUnnamed');
});

test('Decorative images count as having alt; invalid JSON-LD and heading jumps are separate findings', t => {
    const f = fixture(t, '<main><h1>Title</h1><h3>Jump</h3><img alt="" src="decorative.png"><img src="photo.png"></main><script type="application/ld+json">broken</script>');
    const result = f.analyze();
    assert.equal(result.issues.find(x => x.id === 'imagesCount').params.join(','), '2,1');
    assert.ok(result.issues.some(x => x.id === 'headingOrder'));
    assert.ok(result.issues.some(x => x.id === 'structuredInvalid'));
});

test('Overview separates link destinations and retains each source occurrence without retaining preview nodes', async t => {
    const f = fixture(t, '<main><p><a href="relative.html">Local</a><a href="relative.html">Local</a></p>' +
        '<a href="//other.test/path" aria-label="External"></a><a href="mailto:test@example.org">Mail</a>' +
        '<a href="tel:123">Phone</a><a href="#">Empty</a><a href="javascript:void(0)">Empty</a>' +
        '<a href="/icons"><img alt="Alt label"></a><a href="/unlabelled"></a></main>');
    const marked = f.markReviewSource(f.editor.get('data'), parser);
    f.preview.body.innerHTML = marked.html;
    f.preview.querySelector('a[aria-label]').removeAttribute(f.REVIEW_MARKER);
    const result = f.reviewResults(f.analyze(), null, new WeakMap(), marked.sources, () => false);
    const local = result.metrics.find(metric => metric.id === 'internal');
    assert.equal(local.value, 4);
    assert.equal(local.entries.length, 4);
    assert.equal(local.entries[0].url, 'https://public.test/page/relative.html');
    assert.deepEqual(Array.from(local.entries.slice(0, 2), e => e.source.occurrence), [0, 1]);
    assert.equal(local.entries[2].label, 'Alt label');
    assert.ok(result.metrics.every(metric => metric.entries.every(entry => !('element' in entry))));
    await check(f);
    const { results, sheet } = f.review;
    results.querySelector('[data-metric="external"]').click();
    assert.equal(sheet.querySelectorAll('li').length, 1);
    const summary = sheet.querySelector('.wj-editor-review__result');
    assert.equal(summary.previousElementSibling.textContent, f.t('recommend.links'));
    assert.equal(summary.querySelector('strong').textContent, f.t('status.info'));
    assert.equal(summary.querySelector('b').textContent, '1');
    assert.equal(sheet.querySelector('li strong').textContent, 'External');
    assert.equal(sheet.querySelector('.wj-editor-review__address').textContent, 'https://other.test/path');
    assert.ok(sheet.querySelector('.wj-editor-review__location'));
    assert.equal(sheet.querySelector('.review-focus-source'), null);
    f.review.hideDetail();
    results.querySelector('[data-metric="internal"]').click();
    assert.equal(sheet.querySelectorAll('li').length, 4);
    assert.match(sheet.textContent, /metric.noLabel/);
    assert.equal(sheet.querySelectorAll('.review-focus-source').length, 4);
    assert.equal(f.requests.length, 2);
    f.review.markStale();
    assert.equal(sheet.querySelectorAll('.review-focus-source:enabled').length, 0);
    assert.ok(sheet.querySelector('[role=status]'));
});

test('Overview displays actual image alternatives and gracefully handles missing, unsafe and unavailable thumbnails', async t => {
    const f = fixture(t, '<main><img src="local.jpg" alt="&lt;em&gt;Tree&lt;/em&gt;"><img src="/icon.svg" alt="">' +
        '<img src="javascript:invalid"><img alt="No source"></main>');
    await check(f);
    const row = f.review.results.querySelector('[data-metric=imagesCount]');
    assert.match(row.textContent, /of.js 3, 4/);
    row.click();
    const items = f.review.sheet.querySelectorAll('li');
    assert.equal(items.length, 4);
    const image = items[0].querySelector('img');
    assert.equal(image.src, 'https://public.test/page/local.jpg');
    assert.equal(items[0].querySelector('em'), null);
    assert.match(items[0].textContent, /<em>Tree<\/em>/);
    assert.match(items[1].textContent, /metric.altEmpty/);
    assert.match(items[2].textContent, /metric.altMissing/);
    assert.equal(items[2].querySelector('img'), null);
    assert.equal(items[3].querySelector('img'), null);
    image.dispatchEvent(new f.window.Event('error'));
    assert.equal(items[0].querySelector('img'), null);
    assert.match(items[0].textContent, /metric.noPreview/);
});

test('Long sentences include inline text, keep punctuation and never join separate blocks or hidden content', async t => {
    const f = fixture(t, '<main><h1>Heading</h1><p>' + 'word '.repeat(24) + 'end</p><p>Short.</p>' +
        '<p><strong>Start</strong> ' + 'word '.repeat(24) + 'end! Another ' + 'word '.repeat(25) + 'end?</p>' +
        '<p aria-hidden="true">' + 'hidden '.repeat(27) + '</p><p>' + 'word '.repeat(25) + '</p></main>');
    f.preview.body.innerHTML = f.markReviewSource(f.editor.get('data'), parser).html;
    const seo = f.analyze();
    assert.deepEqual(Array.from(seo.overview.longSentences, entry => entry.count), [26, 27]);
    assert.equal(seo.overview.longSentences[0].element, f.preview.querySelector('strong').parentElement);
    await check(f);
    const row = f.review.results.querySelector('button[data-metric=longSentences]');
    assert.equal(row.querySelector('b').textContent, '2');
    row.click();
    const items = f.review.sheet.querySelectorAll('li');
    assert.equal(items.length, 2);
    assert.match(items[0].textContent, /metric.words.js 26Start .*end!/);
    assert.match(items[1].textContent, /metric.words.js 27Another .*end\?/);
    assert.equal(f.review.sheet.querySelectorAll('.review-focus-source').length, 2);
});

test('Counts without occurrences have no button, chevron or empty sheet, including after a recheck', async t => {
    const f = fixture(t, '<main><p>Review <a href="/one">one</a></p></main>');
    f.review.phrase.value = 'Review';
    await check(f);
    const metrics = f.review.results.querySelector('[data-section=metrics]');
    for (const id of ['wordCount', 'external', 'imagesCount']) {
        const row = metrics.querySelector('[data-metric="' + id + '"]');
        assert.equal(row.tagName, 'DIV');
        assert.equal(row.querySelector('i'), null);
    }
    assert.equal(metrics.querySelectorAll('button.review-metric').length, 2);
    metrics.querySelector('button[data-metric=internal]').click();
    f.review.phrase.value = '';
    f.preview.querySelector('a').remove();
    await check(f);
    assert.match(f.review.status.textContent, /noOccurrences.*internal/);
    assert.equal(f.document.activeElement, f.review.results.querySelector('[data-section=metrics] .review-fold'));
    assert.equal(f.review.results.querySelector('button.review-metric'), null);
    assert.equal(f.review.sheet.hidden, true);
});

test('A complete review posts only preview/header requests and does not change editor HTML', async t => {
    const f = fixture(t);
    const html = f.editor.get('data');
    const run = f.review.run(); await tick();
    assert.equal(f.requests[0].options.url, '/admin/rest/web-pages/preview/');
    assert.equal(f.requests[0].options.headers['X-WebJET-Review'], 'true');
    assert.match(JSON.parse(f.requests[0].options.data).data, /data-wj-review-node/);
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    assert.equal(f.requests[1].options.url, '/admin/rest/web-pages/http-headers');
    assert.equal(JSON.parse(f.requests[1].options.data).data, html);
    f.requests[1].deferred.resolve({}); await run;
    assert.equal(f.requests.length, 2);
    assert.equal(f.editor.get('data'), html);
    assert.match(f.review.status.textContent, /checked/);
    assert.equal(f.review.refresh.disabled, false);
    assert.equal(f.review.frame, null);
});

test('A failed content read stops the review before previewing', async t => {
    const f = fixture(t);
    f.editor.field('data').get = () => undefined;
    await f.review.run();
    assert.equal(f.requests.length, 0);
    assert.match(f.review.status.textContent, /failed/);
});

test('An early review waits for its own Page Builder document and stops waiting when the editor closes', async t => {
    const f = fixture(t);
    const frame = f.document.createElement('iframe');
    frame.id = 'data-pageBuilderIframe';
    f.document.body.append(frame);
    f.editor.field('data').s.opts.wjeditor = { editingMode: 'pageBuilder', options: { fieldid: 'data' } };
    const ready = document => f.window.dispatchEvent(new f.window.CustomEvent('WJ.PageBuilder.ready', { detail: { document } }));
    const closing = f.review.run(); await tick();
    f.review.dispose(); await closing;
    f.review.mount();
    const run = f.review.run(); await tick();
    ready(f.document); await tick();
    assert.equal(f.requests.length, 0);
    frame.contentWindow.pageBuilderReady = true;
    ready(frame.contentDocument); await tick();
    assert.equal(f.requests.length, 1);
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({}); await run;
    assert.match(f.review.status.textContent, /checked/);
});

test('Closing while the preview is pending aborts work and prevents stale results attaching to a reopened editor', async t => {
    const f = fixture(t, '');
    const run = f.review.run(); await tick();
    assert.equal(JSON.parse(f.requests[0].options.data).data, '');
    f.review.dispose(); f.review.mount();
    f.requests[0].deferred.resolve(previewResponse); await run;
    assert.equal(f.requests.length, 1);
    assert.equal(f.review.lastSnapshot, null);
    assert.match(f.review.status.textContent, /intro/);
    assert.equal(f.intervals.size, 1);
});

test('SEO and WCAG inspect rendered app output from the preview rather than the include stored in the editor', async t => {
    const include = '!INCLUDE(/components/news/news-velocity.jsp, groupIds=24)!';
    const f = fixture(t, include);
    f.preview.body.innerHTML = '<main><h1>Rendered news</h1><p>Article from application</p><img src="news.jpg"><a href="/article/">Read article</a></main>';
    f.review.phrase.value = 'Rendered news';
    let inspected;
    f.engine.run = async doc => {
        inspected = doc;
        return { violations: [{ id: 'image-alt', help: 'App image needs alternate text',
            nodes: [{ html: doc.querySelector('img').outerHTML, target: ['main img'] }] }], incomplete: [], passes: [] };
    };
    const run = f.review.run(); await tick();
    assert.equal(JSON.parse(f.requests[0].options.data).data, include);
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({}); await run;
    assert.equal(inspected, f.preview);
    assert.match(f.review.results.textContent, /metric\.wordCount\.js7/);
    assert.match(f.review.results.textContent, /metric\.imagesCount\.jseditor\.review\.of\.js 0, 1/);
    assert.match(f.review.results.textContent, /App image needs alternate text/);
    assert.equal(f.editor.get('data'), include);
});

test('Accessibility engine failure keeps SEO results but never reports passing accessibility checks', async t => {
    const f = fixture(t);
    f.engine.run = async () => { throw new Error('Engine failed'); };
    const run = f.review.run(); await tick();
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({}); await run;
    assert.match(f.review.results.textContent, /wcagFailed/);
    assert.doesNotMatch(f.review.results.textContent, /noViolations/);
    assert.match(f.review.results.textContent, /seo.titlePresent/);
});

test('Edits invalidate results; SEO uses the resolved URL and domain instead of stored values or an external canonical', async t => {
    const f = fixture(t);
    f.window.adminSearchContext = { currentDomain: 'old.test' };
    f.editor.currentJson.editorFields.groupDetails = { groupId: 88, domainName: 'old.test' };
    f.preview.head.insertAdjacentHTML('beforeend', '<link rel="canonical" href="https://syndicator.test/article/">');
    const run = f.review.run(); await tick();
    f.requests[0].deferred.resolve({ ...previewResponse, virtualPath: '/moved/renamed.html', domainName: 'moved.test' });
    await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({}); await run;
    openFinding(f, 'titlePresent');
    assert.equal(f.review.sheet.querySelector('.wj-editor-review__url').textContent, 'https://moved.test/moved/renamed.html');
});

test('Review displays the public path for a wildcard route without exposing domain placeholders', async t => {
    const f = fixture(t);
    f.window.adminSearchContext = { currentDomain: 'public.test' };
    f.editor.currentJson.editorFields.groupDetails = { domainName: 'unknown' };
    const run = f.review.run(); await tick();
    f.requests[0].deferred.resolve({ ...previewResponse, virtualPath: '/news//archive/*', domainName: 'default' });
    await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({}); await run;
    openFinding(f, 'titlePresent');
    assert.equal(f.review.sheet.querySelector('.wj-editor-review__url').textContent, 'https://public.test/news/archive/');
});

test('Changes invalidate results; a failed refresh cannot leave previous findings marked current', async t => {
    const f = fixture(t);
    f.review.lastSnapshot = JSON.stringify(f.reviewSnapshot(f.editor));
    f.review.panel.hidden = false;
    f.editor.set('title', 'Changed again');
    [...f.intervals.values()][0]();
    assert.equal(f.review.stale, true);
    const run = f.review.run(); await tick();
    f.requests[0].deferred.reject(new Error('server error')); await run;
    assert.match(f.review.status.textContent, /failed/);
    assert.equal(f.review.refresh.disabled, false);
    assert.equal(f.review.stale, true);
});

test('Finding content is escaped and incomplete WCAG checks remain explicitly unverified', t => {
    const f = fixture(t);
    const html = '<img src=x onerror=alert(1)>';
    f.review.render(f.analyze(), { violations: [], incomplete: [{ id: 'image-alt', help: html, nodes: [{ html, target: ['img'], failureSummary: html }] }] }, new WeakMap());
    assert.equal(f.review.panel.querySelectorAll('img').length, 0);
    const detail = openFinding(f, 'image-alt');
    assert.equal(detail.querySelector('code').textContent, html);
    assert.equal(detail.querySelector('img'), null);
    assert.equal(f.review.results.querySelector('.wj-editor-review__location'), null);
    assert.match(f.review.results.textContent, /manual/);
    assert.ok(f.review.results.querySelector('.is-review'));
});

test('Enter in the keyphrase runs review without reaching Editor submit handlers, and Escape closes only review', t => {
    const f = fixture(t);
    let runs = 0;
    f.review.run = () => runs++;
    f.review.toggle(true);
    runs = 0;
    f.document.body.addEventListener('keydown', () => assert.fail('Review keys must not reach the page editor'));
    const enter = new f.window.KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true });
    f.review.phrase.dispatchEvent(enter);
    assert.equal(runs, 1);
    assert.equal(enter.defaultPrevented, true);
    f.review.phrase.dispatchEvent(new f.window.KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true }));
    assert.equal(f.review.panel.hidden, true);
    assert.ok(f.review.modal.isConnected);
    assert.equal(f.document.activeElement, f.review.toggleButton);
});

async function check(f, headers = {}) {
    const index = f.requests.length;
    const run = f.review.run();
    await until(() => f.requests.length === index + 1);
    f.requests[index].deferred.resolve(previewResponse);
    await until(() => f.requests.length === index + 2);
    f.requests[index + 1].deferred.resolve(headers);
    await run;
}

test('Video frames and menu buttons have specific guidance and keep the count for each rule', t => {
    const f = fixture(t, '<nav><button aria-controls="search">Search</button><button aria-controls="menu">Menu</button></nav>' +
        '<iframe src="https://www.youtube.com/embed/example"></iframe>');
    const buttons = [...f.preview.querySelectorAll('button')].map(element => ({ element }));
    f.review.render(null, {
        violations: [{ id: 'frame-title', nodes: [{ element: f.preview.querySelector('iframe') }] }],
        incomplete: [{ id: 'aria-valid-attr-value', nodes: buttons }]
    }, new WeakMap());
    const video = openFinding(f, 'frame-title').querySelector('.wj-editor-review__result.is-error');
    assert.ok(f.review.sheet.textContent.includes(f.t('hint.video')));
    assert.ok(f.review.sheet.querySelector('ol').textContent.includes(f.t('video.example')));
    assert.equal(video.querySelector('b').textContent, '1');
    f.review.hideDetail();
    const menu = openRow(f, 'aria-valid-attr-value', 'review', 'review').querySelector('.wj-editor-review__result.is-review');
    assert.ok(f.review.sheet.textContent.includes(f.t('hint.menuControls')));
    assert.equal(f.review.sheet.querySelector('h3').textContent, f.t('menuButtons'));
    assert.equal(menu.querySelector('b').textContent, '2');
    assert.equal(f.review.counts.manual, 1);
});

test('Ordinary and mixed frames use general guidance, even with a video first', t => {
    const f = fixture(t, '<iframe src="https://player.vimeo.com/video/1"></iframe><iframe src="/map"></iframe>');
    useReviewTranslations(f);
    const nodes = [...f.preview.querySelectorAll('iframe')].map(element => ({ element }));
    for (const frames of [nodes.slice(1), nodes]) {
        f.review.render(null, { violations: [{ id: 'frame-title', nodes: frames }], incomplete: [] }, new WeakMap());
        const sheet = openFinding(f, 'frame-title');
        assert.equal(sheet.querySelector('h3').textContent, f.t('topic.frame-title'));
        assert.match(sheet.querySelector('ol').textContent, /Mapa pobočiek/);
        assert.doesNotMatch(f.review.results.querySelector('.wj-editor-review__feature').textContent, /video/i);
        assert.equal(sheet.querySelectorAll('.wj-editor-review__element').length, frames.length);
        f.review.hideDetail();
    }
});

test('Menu expectations and literal names survive preview removal, including unnamed and unrelated buttons', t => {
    const f = fixture(t, '<nav><button class="' + 'x'.repeat(200) + '" aria-controls="nav-search" aria-label="Vyhľadávanie"></button>' +
        '<button aria-controls="nav-categories" aria-labelledby="label"></button><span id="label">Kategórie</span>' +
        '<button aria-controls="tools">&lt;img src=x&gt; Tools</button><button aria-controls="other"></button></nav>');
    useReviewTranslations(f);
    const nodes = [...f.preview.querySelectorAll('button')].map(element => ({ element,
        all: [{ message: 'Check ID', data: { messageKey: 'controlsWithinPopup' } }] }));
    const id = 'aria-valid-attr-value';
    const render = nodes => f.review.render(null, { violations: [], incomplete: [{ id, nodes }] }, new WeakMap());
    render(nodes.slice(2, 3));
    const single = openRow(f, id, 'review', 'review');
    assert.match(single.textContent, /očakávaná časť menu/);
    assert.doesNotMatch(single.textContent, /vyhľadávacie pole|ponuka kategórií/);
    f.review.hideDetail();
    render(nodes);
    f.preview.body.replaceChildren();
    const sheet = openRow(f, id, 'review', 'review');
    assert.equal(sheet.querySelector('h3').textContent, 'Tlačidlá v menu');
    assert.match(sheet.querySelector('ol').textContent, /Náhľad.*Tab.*Enter.*medzerník/);
    const elements = [...sheet.querySelectorAll('.wj-editor-review__element')].map(el => el.textContent);
    assert.match(elements[0], /Vyhľadávanie.*vyhľadávacie pole/);
    assert.match(elements[1], /Kategórie.*ponuka kategórií/);
    assert.match(elements[2], /<img src=x> Tools.*očakávaná časť/);
    assert.match(elements[3], /4\. Tlačidlo bez názvu/);
    assert.equal(sheet.querySelector('img'), null);
    assert.equal(f.review.counts.manual, 1);
    assert.equal(sheet.querySelector('.wj-editor-review__result b').textContent, '4');
    assert.match(sheet.querySelector('details').textContent, /aria-controls="nav-search".*Check ID/);
});

test('A real button keeps its semantics and only naming diagnostics in all three languages', async t => {
    const f = fixture(t, '<p>Hľadanie v článkoch</p><button type="button"></button>');
    const preview = new JSDOM(f.preview.documentElement.outerHTML, { runScripts: 'outside-only' });
    t.after(() => preview.window.close());
    const doc = preview.window.document;
    const options = { runOnly: { type: 'rule', values: ['button-name'] }, elementRef: true };
    for (const [language, example] of [['', 'Vyhľadať'], ['_cz', 'Vyhledat'], ['_en', 'Search']]) {
        useReviewTranslations(f, language);
        const axe = loadAxe(preview);
        const locale = await f.reviewAxeLocale(f.window.userLng);
        if (locale) axe.configure({ locale });
        const result = await axe.run(doc, options);
        const reasons = result.violations[0].nodes[0].any;
        const role = reasons.find(check => check.id === 'presentational-role');
        assert.ok(role);
        f.review.render(null, result, new WeakMap());
        const sheet = openFinding(f, 'button-name');
        assert.ok(sheet.querySelector('ol').textContent.includes(example));
        assert.ok(f.review.results.querySelector('.wj-editor-review__feature').textContent.includes(example));
        assert.ok(!sheet.textContent.includes(role.message));
        assert.ok(sheet.querySelector('details').textContent.includes(reasons.find(check => check.id !== role.id).message));
        f.review.hideDetail();
        doc.querySelector('button').textContent = example;
        assert.equal((await axe.run(doc, options)).violations.length, 0);
        doc.querySelector('button').textContent = '';
    }
});

test('Priority counts include each metadata recommendation once and count individual SEO links without extra requests', async t => {
    const f = fixture(t, '<main><nav><button aria-label="Search"></button><button aria-label="Menu"></button></nav>' +
        '<iframe src="https://www.youtube.com/embed/example"></iframe>' + '<a href="#">Link</a>'.repeat(7) + '<a href="#"></a></main>');
    f.preview.title = 'A'.repeat(88);
    f.preview.head.insertAdjacentHTML('beforeend', '<link rel="canonical" href="/page/">');
    f.engine.run = async doc => ({
        violations: [{ id: 'frame-title', impact: 'serious', help: 'Frame', nodes: [{ element: doc.querySelector('iframe') }] }],
        passes: [{ id: 'frame-title', help: 'Frame' }],
        incomplete: [{ id: 'aria-valid-attr-value', help: 'Check buttons', nodes: [...doc.querySelectorAll('button')].map(element => ({ element })) }]
    });
    await check(f);
    const { filters, results } = f.review;
    const counts = () => [...filters.querySelectorAll('b')].map(b => Number(b.textContent));
    assert.deepEqual(counts(), [1, 1, 11]);
    assert.equal(results.querySelector('[data-section=passed] .wj-editor-review__count').textContent, '2');
    assert.ok(results.querySelector('.wj-editor-review__art[aria-hidden=true] .ti-player-play'));
    assert.equal(results.querySelectorAll('[data-rule="linkEmpty"]').length, 1);
    const badge = selector => results.querySelector(selector + ' .wj-editor-review__count').textContent;
    assert.equal(badge('[data-rule="linkEmpty"]'), '8 ' + f.t('unit.link.other'));
    assert.equal(badge('[data-section=seo] .review-fold'), '11');
    assert.equal(badge('[data-section=manual] .review-fold'), '1 ' + f.t('unit.rule.one'));
    assert.equal(badge('[data-rule="aria-valid-attr-value"]'), '2 ' + f.t('unit.button.few'));
    assert.equal(f.document.getElementById(filters.getAttribute('aria-describedby')).textContent, f.t('filterHint'));
    assert.match(results.textContent, /ariaPair.js Search, Menu/);
    const seo = results.querySelector('[data-section=seo] .wj-editor-review__bucket');
    assert.equal(seo.children[0].dataset.rule, 'titleLong');
    assert.equal(seo.children[1].dataset.rule, 'descriptionMissing');
    assert.ok(seo.lastChild.matches('.wj-editor-review__snippet'));
    assert.equal(results.querySelector('.wj-editor-review__snippet-title').textContent, f.preview.title);
    assert.match(results.querySelector('.review-meter').textContent, /characters.js 88/);
    const fold = results.querySelector('[data-section=manual] button');
    assert.equal(fold.getAttribute('aria-expanded'), 'true');
    fold.click();
    assert.equal(f.document.getElementById(fold.getAttribute('aria-controls')).hidden, true);
    for (const tile of filters.children) {
        tile.click();
        assert.equal(tile.getAttribute('aria-pressed'), 'true');
        assert.equal(f.review.filterNote.firstChild.textContent, f.t('filtered'));
        assert.equal(f.review.filterNote.querySelector('button').hidden, false);
        assert.deepEqual(counts(), [1, 1, 11]);
        assert.deepEqual([...results.querySelectorAll('section:not([hidden])')].map(s => s.dataset.section), [tile.dataset.filter]);
        tile.click();
        assert.equal(tile.getAttribute('aria-pressed'), 'false');
        assert.equal(f.review.filterNote.querySelector('button').hidden, true);
        assert.equal(results.querySelectorAll('section[hidden]').length, 0);
        assert.equal(fold.getAttribute('aria-expanded'), 'false');
    }
    assert.equal(openFinding(f, 'linkEmpty').querySelectorAll('code').length, 8);
    assert.equal(f.requests.length, 2);
    f.review.hideDetail();
    filters.lastChild.click();
    f.preview.querySelector('a').href = '/fixed';
    await check(f);
    assert.deepEqual(counts(), [1, 1, 10]);
    assert.equal(badge('[data-rule="linkEmpty"]'), '7 ' + f.t('unit.link.other'));
    assert.equal(openFinding(f, 'linkEmpty').querySelectorAll('code').length, 7);
    assert.equal(filters.lastChild.getAttribute('aria-pressed'), 'true');
    assert.equal(results.querySelector('[data-section=manual] .review-fold').getAttribute('aria-expanded'), 'false');
});

test('Tiles and grouped links use localized units for the whole page, including zero and numbers ending in one', t => {
    const f = fixture(t);
    f.preview.head.insertAdjacentHTML('beforeend', '<link rel="canonical" href="/page/"><meta name="description" content="' + 'D'.repeat(120) + '">');
    const { review } = f;
    for (const [language, forms] of [
        ['', [['chyba', 'ručná kontrola', 'SEO odporúčanie', 'odkaz'], ['chyby', 'ručné kontroly', 'SEO odporúčania', 'odkazy'],
            ['chýb', 'ručných kontrol', 'SEO odporúčaní', 'odkazov']]],
        ['_cz', [['chyba', 'ruční kontrola', 'SEO doporučení', 'odkaz'], ['chyby', 'ruční kontroly', 'SEO doporučení', 'odkazy'],
            ['chyb', 'ručních kontrol', 'SEO doporučení', 'odkazů']]],
        ['_en', [['error', 'manual check', 'SEO tip', 'link'], ['errors', 'manual checks', 'SEO tips', 'links']]]
    ]) {
        useReviewTranslations(f, language);
        review.mount();
        for (const count of [0, 1, 2, 4, 5, 8, 14, 21]) {
            const [one, few, other = few] = forms;
            const units = count === 1 ? one : count >= 2 && count <= 4 ? few : other;
            const rules = Array.from({ length: count }, (_, i) => ({ id: 'check-' + i, help: 'Check', nodes: [{}] }));
            f.preview.querySelector('main').innerHTML = '<h1>Page</h1>' + '<a href="#">Link</a>'.repeat(count);
            review.render(f.analyze(), { violations: rules, incomplete: rules }, new WeakMap());
            for (const [i, tile] of [...review.filters.children].entries()) {
                assert.equal(tile.hasAttribute('aria-label'), false);
                const action = f.t('filter.' + tile.dataset.filter);
                assert.equal(tile.querySelector('.ti[aria-hidden=true]').title, action);
                assert.equal(tile.querySelector('.visually-hidden').textContent.trim(), action);
                assert.equal(tile.textContent, action + ' ' + count + units[i]);
            }
            const links = review.results.querySelector('[data-rule=linkEmpty] .wj-editor-review__count');
            assert.equal(links?.textContent, count ? count + ' ' + units[3] : undefined);
        }
    }
});

test('One SEO recommendation can cover multiple targets and keyphrases count once per location', t => {
    const f = fixture(t, '<main><h1>First</h1><h1>Second</h1>' + ('<p>' + 'word '.repeat(151) + '</p>').repeat(3) + '</main>');
    f.preview.head.insertAdjacentHTML('beforeend', '<link rel="canonical" href="/page/"><meta name="description" content="' + 'D'.repeat(120) + '">');
    const { review } = f;
    useReviewTranslations(f);
    review.render(f.analyze({ keyphrase: 'absent, missing' }), { violations: [], incomplete: [] }, new WeakMap());
    assert.equal(review.counts.seo, 6);
    assert.equal(review.results.querySelectorAll('[data-section=seo] [data-rule]').length, 6);
    for (const [id, targets] of [['headingMain', 2], ['longParagraphs', 3]]) {
        assert.equal(review.results.querySelector('[data-rule=' + id + '] .wj-editor-review__count'), null);
        assert.equal(openRow(f, id, 'unmet', 'review').querySelectorAll('code').length, targets);
        review.hideDetail();
    }
    review.info.click();
    assert.ok(review.sheet.textContent.includes(f.t('countsHint')));
    assert.ok(review.sheet.textContent.includes(f.t('seoCountsHint')));
});

test('Rechecking updates the active filter, units and visible SEO recommendations together', async t => {
    const f = fixture(t);
    useReviewTranslations(f);
    f.preview.head.insertAdjacentHTML('beforeend', '<link rel="canonical" href="/page/">');
    const { review } = f;
    const tile = review.filters.lastChild;
    f.preview.title = 'T'.repeat(61);
    await check(f);
    tile.click();
    for (const [count, unit] of [[2, 'odporúčania'], [1, 'odporúčanie'], [0, 'odporúčaní']]) {
        if (count === 1) f.preview.title = 'Short title';
        if (count === 0) f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="' + 'D'.repeat(120) + '">');
        if (count !== 2) await check(f);
        assert.equal(tile.getAttribute('aria-pressed'), 'true');
        assert.equal(tile.querySelector('b').textContent, String(count));
        assert.equal(tile.querySelector('small').textContent, 'SEO ' + unit);
        assert.equal(review.results.querySelectorAll('[data-section=seo] [data-rule]').length, count);
        assert.equal(review.empty.hidden, count > 0);
    }
    review.markStale();
    assert.equal(review.empty.hidden, true);
});

test('Priority ranks severity, direct access and document order, and chooses one new feature on each check', async t => {
    const f = fixture(t, '<main><iframe></iframe><img><a href="#missing">Link</a><button></button><button></button></main>');
    f.preview.querySelector('button').setAttribute('data-wj-review-node', '4');
    const rule = (id, impact, selector) => ({ id, impact, help: id, nodes: [...f.preview.querySelectorAll(selector)].map(element => ({ element })) });
    const violations = [
        rule('custom-check', 'moderate', 'main'), rule('image-alt', 'serious', 'img'), rule('frame-title', 'serious', 'iframe'),
        rule('button-name', 'serious', 'button'), rule('color-contrast', 'critical', 'main')
    ];
    f.engine.run = async () => ({ violations, incomplete: [] });
    await check(f);
    const rules = () => [...f.review.results.querySelectorAll('[data-section=error] [data-rule]')].map(row => row.dataset.rule);
    assert.deepEqual(rules(), ['color-contrast', 'button-name', 'frame-title', 'image-alt', 'linkFragment', 'custom-check']);
    assert.equal(f.review.results.querySelectorAll('.wj-editor-review__feature').length, 1);
    assert.ok(f.review.results.querySelector('.wj-editor-review__art .ti-contrast'));
    assert.ok(f.review.results.querySelector('[data-rule="frame-title"] .ti-browser'));
    openRow(f, 'button-name', 'unmet', 'error');
    f.review.hideDetail();
    f.review.filters.firstChild.click();
    f.review.results.querySelector('[data-section=error] .review-fold').click();
    violations.pop();
    await check(f);
    assert.equal(rules()[0], 'button-name');
    const card = f.review.results.querySelector('.wj-editor-review__feature[data-rule="button-name"]');
    const title = card.querySelector('.review-title');
    assert.equal(title.querySelector('.visually-hidden'), null);
    assert.equal(title.querySelector('strong').textContent, 'button-name');
    assert.equal(title.querySelector('.wj-editor-review__count').textContent, '2 ' + f.t('unit.element.few'));
    assert.ok(card.querySelector('.wj-editor-review__actions button'));
    assert.ok(f.review.results.querySelector('.wj-editor-review__art .ti-forms'));
    assert.equal(f.review.results.querySelector('[data-section=error] .review-fold').getAttribute('aria-expanded'), 'false');
    assert.equal(f.review.filters.firstChild.getAttribute('aria-pressed'), 'true');
    violations.length = 0;
    f.preview.querySelector('a').href = '/target';
    await check(f);
    assert.equal(rules().length, 0);
    assert.equal(f.review.filters.firstChild.getAttribute('aria-pressed'), 'true');
    assert.equal(f.review.empty.hidden, false);
    f.review.filterNote.querySelector('button').click();
    assert.equal(f.review.filter, null);
    assert.equal(f.document.activeElement, f.review.filters.firstChild);
    assert.equal(f.review.results.querySelector('[data-section=seo]').hidden, false);
});

function addField(f, name, label, type = 'text') {
    const tab = f.document.createElement('button');
    tab.textContent = 'Tab ' + name;
    tab.setAttribute('aria-controls', 'pane-' + name);
    const pane = f.document.createElement('div');
    pane.id = 'pane-' + name;
    pane.className = 'tab-pane';
    pane.style.display = 'none';
    const field = f.editor.field(name).node();
    field.querySelector('label').textContent = label;
    if (['fieldQ', 'fieldR', 'fieldS'].includes(name)) {
        (f.editor.currentJson.editorFields.fieldsDefinition ??= []).push({ key: name.at(-1), label, type });
    }
    pane.append(field);
    f.review.body.append(tab, pane);
    return { field, tab, pane, control: field.querySelector('input,textarea') };
}

test('A missing title is one task with both diagnostics, help link and edit action under the error filter', async t => {
    const f = fixture(t);
    addField(f, 'title', 'Page name');
    f.preview.querySelector('title').remove();
    f.engine.run = async () => ({ incomplete: [], violations: [{ id: 'document-title', impact: 'serious', help: 'Title',
        nodes: [{ element: f.preview.documentElement, failureSummary: 'Missing title' }], helpUrl: 'https://dequeuniversity.com/rules/axe/document-title' }] });
    await check(f);
    f.review.filters.firstChild.click();
    assert.equal(f.review.counts.error, 1);
    assert.ok(f.review.results.querySelector('[data-section=seo] [data-rule=descriptionMissing]'));
    const feature = f.review.results.querySelector('.wj-editor-review__feature');
    assert.ok(feature.querySelector('.ti-letter-case'));
    assert.ok(feature.querySelector('[data-field=title]'));
    const detail = openFinding(f, 'document-title');
    assert.equal(detail.querySelectorAll('.wj-editor-review__result').length, 1);
    const result = detail.querySelector('.wj-editor-review__result.is-error');
    assert.equal(result.previousElementSibling.textContent, f.t('recommend.title'));
    assert.match(result.textContent, /WCAG 2.2 · SEO/);
    assert.match(detail.querySelector('details:not([open])').textContent, /Missing title/);
    assert.ok(detail.querySelector('[data-field=title]:not(details button)'));
    assert.match(detail.textContent, /seo.titleMissing/);
    assert.ok(detail.querySelector('details a[rel="noopener noreferrer"]'));
    f.review.hideDetail();
    f.preview.title = '';
    await check(f);
    openFinding(f, 'document-title');
    const sheet = f.review.sheet;
    assert.equal(f.review.counts.error, 1);
    assert.equal(sheet.querySelectorAll('details').length, 1);
    assert.match(sheet.querySelector('details').textContent, /Missing title.*seo.titleMissing/);
    assert.equal(sheet.querySelectorAll('.wj-editor-review__element').length, 2);
    assert.ok(sheet.querySelector('[data-field=title]:not(details button)'));
});

function descriptionFixture(t) {
    const f = fixture(t);
    f.editor.add([{ name: 'fieldS' }, { name: 'htmlData', type: 'textarea' }]);
    const seo = addField(f, 'fieldS', 'SEO description (og:description)');
    const perex = addField(f, 'htmlData', 'Annotation');
    const meta = f.preview.createElement('meta');
    meta.name = 'description';
    f.preview.head.append(meta);
    return { ...f, seo, perex, meta };
}

test('Description pencil, meter and detail follow the checked annotation, SEO override and removal', async t => {
    const f = descriptionFixture(t);
    const annotation = 'Krátka anotácia.';
    f.editor.set('htmlData', annotation);
    const panel = f.review.results;
    // Simulate Bootstrap showing the requested tab and the browser laying out its control.
    f.window.requestAnimationFrame = callback => callback();
    for (const target of [f.seo, f.perex]) {
        target.field.scrollIntoView = () => {};
        target.control.getClientRects = () => [{}];
        target.tab.onclick = () => {
            for (const other of [f.seo, f.perex]) other.pane.classList.toggle('active', other === target);
            f.$(target.tab).trigger('shown.bs.tab');
        };
    }
    for (const override of ['', 'Samostatný opis stránky.', '']) {
        f.editor.set('fieldS', override);
        f.meta.content = override || annotation;
        await check(f);
        const name = override ? 'fieldS' : 'htmlData';
        const action = override ? 'editDescription' : 'editPerex';
        for (const selector of ['.review-pencil', 'button.review-meter']) {
            const button = panel.querySelector(selector);
            assert.equal(button.dataset.field, name);
            assert.ok(button.title.startsWith(f.t(action)));
            assert.ok(button.getAttribute('aria-label').endsWith(button.title));
            button.click();
            assert.equal(f.document.activeElement, (override ? f.seo : f.perex).control);
        }
        openFinding(f, 'descriptionLength');
        const buttons = [...f.review.sheet.querySelectorAll('button[data-field]')];
        assert.deepEqual(buttons.map(b => b.dataset.field), override ? ['fieldS'] : ['htmlData', 'fieldS']);
        assert.equal(buttons[0].textContent, f.t(action));
        buttons[0].click();
        assert.equal(f.document.activeElement, (override ? f.seo : f.perex).control);
        assert.equal(f.review.sheet.hidden, false);
        if (!override) {
            assert.equal(buttons[1].textContent, f.t('createDescription'));
            buttons[1].click();
            assert.equal(f.document.activeElement, f.seo.control);
            assert.equal(f.review.sheet.hidden, false);
        }
        f.review.hideDetail();
        assert.equal(f.editor.get('htmlData'), annotation);
        assert.equal(f.editor.get('fieldS'), override);
    }
});

test('A missing description offers both inputs but an inherited or unrelated value has no edit shortcut', async t => {
    const f = descriptionFixture(t);
    const panel = f.review.results;
    await check(f);
    assert.equal(panel.querySelector('.review-add[data-field=fieldS]').textContent, f.t('addDescription'));
    assert.deepEqual(Array.from(f.review.actions('description'), a => a.name), ['fieldS', 'htmlData']);
    f.meta.content = 'Template group description';
    for (const annotation of ['', 'Unrelated annotation']) {
        f.editor.set('htmlData', annotation);
        await check(f);
        assert.equal(panel.querySelector('.review-pencil,button.review-meter,.review-add'), null);
        assert.equal(panel.querySelector('.wj-editor-review__snippet-description').textContent, f.meta.content);
        openFinding(f, 'descriptionLength');
        const create = f.review.sheet.querySelector('[data-field=fieldS]');
        assert.equal(create.textContent, f.t('createDescription'));
        assert.equal(f.review.sheet.querySelector('[data-field=htmlData]'), null);
        f.review.hideDetail();
    }
    f.editor.set('fieldS', 'Unrelated SEO value');
    await check(f);
    assert.deepEqual(Array.from(f.review.actions('description')), []);
});

test('Meta description breaks count as one space in the preview, length check and keyphrases', t => {
    const f = descriptionFixture(t);
    const start = 'a'.repeat(106) + ' first';
    const expected = start + ' second';
    assert.equal(expected.length, 119);
    for (const br of ['<br>', '<br/>', '<br />', ' <BR>\n<br /> ', '&lt;br /&gt;']) {
        const source = start + br + 'second';
        f.meta.content = source;
        const seo = f.analyze({ keyphrase: 'first second' });
        assert.equal(seo.snippet.description, expected);
        assert.equal(seo.issues.find(issue => issue.id === 'descriptionLength').params[0], expected.length);
        assert.equal(seo.issues.find(issue => issue.id === 'phraseDescription').status, 'pass');
        assert.equal(f.meta.content, source);
    }
    f.meta.content = ' <br/> <BR> ';
    assert.ok(f.analyze().issues.some(issue => issue.id === 'descriptionMissing'));
});

test('Meta description formatting leaves only text for the preview, SEO checks and field matching', async t => {
    const f = descriptionFixture(t);
    const source = '<p>Produktová <strong>stránka</strong>, <em>ktorá</em> je</p><p>ako<br />microsite.</p>';
    const expected = 'Produktová stránka, ktorá je ako microsite.';
    f.editor.set('htmlData', source);
    for (const html of [source, source.replaceAll('<', '&lt;').replaceAll('>', '&gt;')]) {
        f.meta.content = html;
        await check(f);
        const label = f.review.results.querySelector('.review-pencil[data-field=htmlData] .wj-editor-review__snippet-description');
        assert.equal(label.textContent, expected);
        const seo = f.analyze({ keyphrase: 'produktová stránka' });
        assert.equal(seo.issues.find(issue => issue.id === 'phraseDescription').status, 'pass');
        assert.equal(seo.issues.find(issue => issue.id === 'descriptionLength').params[0], expected.length);
        assert.equal(f.editor.get('htmlData'), source);
    }
    f.meta.content = '<strong></strong><br /><img src="example.jpg">';
    assert.ok(f.analyze().issues.some(issue => issue.id === 'descriptionMissing'));
    f.meta.content = 'Cena < 50 a počet > 10';
    assert.equal(f.analyze().snippet.description, f.meta.content);
});

test('Description matching respects decoded attributes, whitespace and Ninja plain-text line breaks', async t => {
    const f = descriptionFixture(t);
    f.editor.set('htmlData', '  A   "quote" &\nnext line  ');
    f.meta.outerHTML = '<meta name="description" content="A &quot;quote&quot; &amp;\n&lt;br/&gt;next line">';
    await check(f);
    assert.equal(f.review.snippet.description, 'A "quote" & next line');
    assert.ok(f.review.results.querySelector('.review-pencil[data-field=htmlData]'));
    // Some templates escape Ninja's already escaped attribute a second time.
    const meta = f.preview.querySelector('meta[name=description]');
    meta.content = 'A &quot;quote&quot; &amp; &lt;br/&gt;next line';
    await check(f);
    assert.equal(f.review.snippet.description, 'A &quot;quote&quot; &amp; next line');
    assert.ok(f.review.results.querySelector('.review-pencil[data-field=htmlData]'));
    f.editor.set('fieldS', ' A  "quote" & <br/>next line ');
    await check(f);
    assert.ok(f.review.results.querySelector('.review-pencil[data-field=fieldS]'));
    assert.equal(f.editor.get('fieldS'), ' A  "quote" & <br/>next line ');
});

test('Inaccessible sources and repurposed S fields cannot receive a description shortcut', async t => {
    const f = descriptionFixture(t);
    f.editor.set('htmlData', 'Annotation');
    f.meta.content = 'Annotation';
    f.perex.tab.hidden = true;
    await check(f);
    assert.equal(f.review.results.querySelector('.review-pencil,button.review-meter'), null);
    assert.equal(f.review.actions('description')[0].action, f.t('createDescription'));
    f.perex.tab.hidden = false;
    f.editor.set('fieldS', 'Product code');
    f.seo.control.readOnly = true;
    f.meta.content = 'Product code';
    await check(f);
    assert.equal(f.review.results.querySelector('.review-pencil,button.review-meter'), null);
    f.seo.control.readOnly = false;
    f.editor.currentJson.editorFields.fieldsDefinition[0].label = 'Product code';
    f.seo.field.querySelector('label').textContent = 'Product code';
    await check(f);
    assert.equal(f.review.results.querySelector('[data-field=fieldS]'), null);
    f.meta.content = 'Annotation';
    await check(f);
    assert.ok(f.review.results.querySelector('.review-pencil[data-field=htmlData]'));
    assert.equal(f.review.actions('description').length, 1);
});

test('SEO navigation checks the live definition, field, tab and control before offering or focusing an action', async t => {
    const f = fixture(t);
    f.editor.add([{ name: 'fieldR' }, { name: 'fieldS' }, { name: 'htmlData' }]);
    const title = addField(f, 'title', 'Page name');
    const r = addField(f, 'fieldR', 'SEO title (og:title)');
    const s = addField(f, 'fieldS', 'SEO description (og:description)');
    addField(f, 'htmlData', 'Introduction');
    f.preview.title = 'Unsaved title | Site';
    await check(f);
    const names = key => Array.from(f.review.actions(key), a => a.name);
    assert.deepEqual(names('title'), ['title', 'fieldR']);
    assert.deepEqual(names('description'), ['fieldS', 'htmlData']);
    const pencil = f.review.results.querySelector('.review-pencil');
    assert.match(pencil.getAttribute('aria-label'), /Page name, Tab title/);
    assert.equal(f.editor.get('title'), 'Unsaved title');
    title.control.readOnly = true;
    assert.deepEqual(names('title'), ['fieldR']);
    pencil.click();
    assert.match(f.review.status.textContent, /unavailable/);
    r.tab.hidden = true;
    assert.deepEqual(names('title'), []);
    s.control.disabled = true;
    assert.deepEqual(names('description'), ['htmlData']);
    s.control.disabled = false;
    s.field.style.display = 'none';
    assert.deepEqual(names('description'), ['htmlData']);
    s.field.style.display = '';
    f.editor.currentJson.editorFields.fieldsDefinition[1].label = 'Product code';
    s.field.querySelector('label').textContent = 'Product code';
    assert.deepEqual(names('description'), ['htmlData']);
    r.tab.hidden = false;
    f.editor.currentJson.editorFields.fieldsDefinition[0].type = 'number';
    assert.deepEqual(names('title'), []);
});

test('Non-text custom fields cannot break the review or receive an SEO pencil', async t => {
    const f = fixture(t);
    f.editor.add([{ name: 'fieldR', getFormatter: Number }, { name: 'fieldS', getFormatter: Boolean }]);
    addField(f, 'title', 'Page name');
    addField(f, 'fieldR', 'Price', 'number');
    const s = addField(f, 'fieldS', 'Description (og:description)');
    s.control.type = 'checkbox';
    f.editor.set('fieldR', '22');
    f.editor.set('fieldS', '1');
    await check(f);
    assert.match(f.review.status.textContent, /checked/);
    assert.ok(f.review.results.querySelector('.review-pencil[data-field=title]'));
    assert.equal(f.review.results.querySelector('[data-field=fieldR],[data-field=fieldS]'), null);
});

test('Filled custom values keep their original fields, and a delayed tab activation cannot focus after close', async t => {
    const f = fixture(t);
    f.editor.add([{ name: 'fieldR' }, { name: 'fieldS' }, { name: 'htmlData' }]);
    const r = addField(f, 'fieldR', 'SEO title (og:title)');
    addField(f, 'fieldS', 'SEO description (og:description)');
    addField(f, 'htmlData', 'Intro');
    f.editor.set('fieldR', 'Custom'); f.editor.set('fieldS', 'Description'); f.editor.set('htmlData', '<b>Intro</b>');
    f.preview.title = 'Custom | Site';
    f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="Description">');
    await check(f);
    const panel = f.review.results;
    assert.equal(panel.querySelectorAll('.review-meter').length, 2);
    assert.ok(panel.querySelector('.review-pencil[data-field=fieldS]'));
    panel.querySelector('.review-pencil[data-field=fieldR]').click();
    assert.equal(f.editor.get('fieldR'), 'Custom');
    assert.equal(f.editor.get('htmlData'), '<b>Intro</b>');
    f.window.requestAnimationFrame = () => assert.fail('Late callback');
    f.review.dispose();
    f.$(r.tab).trigger('shown.bs.tab');
});

test('Failed SEO preserves WCAG results and unavailable HTTP headers cannot show an all-clear', async t => {
    const f = fixture(t);
    f.engine.run = async () => ({ violations: [], incomplete: [{ id: 'unknown', help: 'Manual check', nodes: [] }] });
    const query = f.preview.querySelectorAll.bind(f.preview);
    f.preview.querySelectorAll = selector => {
        if (selector === 'head > title') throw new Error('SEO failed');
        return query(selector);
    };
    await check(f);
    assert.match(f.review.results.textContent, /seoFailed/);
    assert.match(f.review.results.textContent, /Manual check/);
    assert.equal(f.review.counts.manual, 1);
    assert.equal(f.review.results.querySelector('.wj-editor-review__snippet'), null);
    const seoTile = f.review.filters.querySelector('[data-filter=seo]');
    assert.equal(seoTile.querySelector('small').textContent, f.t('status.unknown'));
    seoTile.click();
    assert.equal(f.review.empty.hidden, true);
    assert.match(f.review.status.textContent, /partial/);
    f.preview.querySelectorAll = query;
    f.engine.run = async () => ({ violations: [], incomplete: [] });
    f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="' + 'A'.repeat(125) + '"><link rel="canonical" href="/page/">');
    await check(f, null);
    assert.match(f.review.status.textContent, /partial/);
    assert.equal(f.review.empty.hidden, true);
    assert.equal(seoTile.querySelector('small').textContent, f.t('unit.seo.other'));
    assert.equal(seoTile.querySelector('b').textContent, '0');
    seoTile.click();
    await check(f);
    assert.equal(f.review.empty.hidden, false);
    assert.match(f.review.empty.textContent, /success/);
    assert.equal(f.review.counts.seo, 0);
    assert.ok(f.review.results.querySelector('.wj-editor-review__snippet'));
    f.review.markStale();
    assert.equal(f.review.empty.hidden, true);
    f.review.filters.firstChild.click();
    assert.equal(f.review.empty.hidden, true);
});

test('Independent keyphrases match whole words in one readable block and one of four locations each', t => {
    const f = fixture(t, '<main><h1>Ako čítajú nevidiaci</h1><p><br></p><div hidden><p>nevidiaci</p></div>' +
        '<p>Internet pre <strong>nevidiacich</strong> uľahčuje prácu.</p>' +
        '<p>Nevidiaci používajú čítačky. Nevidiaci pracujú aj s telefónom.</p></main>');
    f.preview.title = 'Digitálna prístupnosť';
    f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="Internet pre nevidiacich">');
    const keyphrase = ' nevidiaci, Internet  pre nevidiacich, digitalna pristupnost, , NEVIDIACI';
    const analyze = () => f.analyze({keyphrase});
    const checks = seo => Array.from(seo.issues.filter(i => i.id.startsWith('phrase') && i.status !== 'info'), i => i.status);
    const counts = seo => Array.from(seo.overview.phraseCount, group => group.matches.length);
    assert.deepEqual(checks(analyze()), ['pass', 'pass', 'pass', 'pass']);
    assert.deepEqual(counts(analyze()), [3, 1, 0]);
    const [first, second] = analyze().overview.phraseCount;
    const ranges = first.matches.map(m => f.phraseRange(m.element, m));
    assert.ok(ranges[1].startOffset !== ranges[2].startOffset);
    assert.equal(f.phraseRange(second.matches[0].element, second.matches[0]).toString(), 'Internet pre nevidiacich');
    f.preview.querySelectorAll('p')[2].textContent = 'Internet vhodný pre nevidiacich.';
    assert.deepEqual(checks(analyze()), ['pass', 'pass', 'pass', 'review']);
    assert.deepEqual(counts(analyze()), [3, 0, 0]);
    f.preview.body.innerHTML = '<main><h1>Internet</h1><h1>pre nevidiacich</h1><p>internet</p><p>pre nevidiacich</p><p>nevidiacich pre internet</p></main>';
    assert.deepEqual(counts(analyze()), [0, 0, 0]);
    assert.deepEqual(checks(analyze()), ['pass', 'pass', 'review', 'review']);
    assert.deepEqual(checks(f.analyze({keyphrase: ', ,'})), []);
});

test('Normalize NFC and spaces, keep accents, reject invalid items without truncating the list', t => {
    const f = fixture(t);
    const long = 'a'.repeat(100);
    assert.deepEqual(Array.from(f.parseKeyphrases('Žltý  kôň, žltý kôň, zlty kon, Žltý kôň'.normalize('NFD') + ', ' + long).names),
        ['Žltý kôň', 'zlty kon', long]);
    assert.equal(f.parseKeyphrases('valid, ' + long + 'b').invalid.position, 2);
    assert.equal(f.parseKeyphrases(',,, !!!').invalid.position, 4);
    assert.equal(f.parseKeyphrases('2026, C++, \u0301').invalid.position, 3);
    for (const empty of ['', '   ', ', ,']) {
        assert.equal(f.parseKeyphrases(empty).invalid, undefined);
        assert.equal(f.parseKeyphrases(empty).names.length, 0);
    }
    const raw = 'a\u0301'.repeat(99) + '  \u00a0 😀';
    const value = 'prva\u0301, , PRVÁ,  ' + raw + '   , C++, ???';
    const { names, invalid } = f.parseKeyphrases(value);
    assert.deepEqual(Array.from(names), ['prvá', 'C++']);
    assert.equal(invalid.position, 4);
    assert.equal(invalid.length, 102);
    assert.equal(value.slice(invalid.start, invalid.end), raw);
    assert.equal(f.parseKeyphrases('a\u0301'.repeat(100)).names[0], 'á'.repeat(100));
});

test('Phrase overview and SEO details share distinct matches from the same preview', t => {
    const f = fixture(t, '<main><nav><p>e-mail</p></nav><article><h1>Nevidiaci</h1><p><br></p>' +
        '<p>Hlasový <strong>výstup</strong>. Hlasový výstup.</p><p>Nevidiaci.</p></article></main>');
    f.preview.title = 'Digitálna prístupnosť | Nevidiaci';
    f.preview.head.insertAdjacentHTML('beforeend', '<meta name="description" content="Čítačka obrazovky. Čítačka obrazovky.">');
    const { review } = f;
    const names = ['digitalna pristupnost', 'citacka obrazovky', 'nevidiaci', 'hlasovy vystup', 'e-mail'];
    const analyze = () => f.analyze({ keyphrase: names.join(', ') });
    const seo = analyze();
    const ids = ['phraseTitle', 'phraseDescription', 'phraseHeading', 'phraseIntro'];
    const expected = [[0, 2], [1], [2], [3]];
    const checkPhrases = (sheet, found) => {
        const entries = [...sheet.querySelectorAll('.wj-editor-review__checked-phrases li')];
        assert.deepEqual(entries.map(entry => entry.querySelector('span').textContent), names);
        for (const [index, entry] of entries.entries()) {
            const matched = found.includes(index);
            assert.equal(!!entry.querySelector('.ti-check'), matched);
            assert.ok(entry.querySelector('.visually-hidden').textContent.includes(f.t(matched ? 'phraseFound' : 'phraseNotFound')));
        }
    };
    review.render(seo, null, new WeakMap());
    const initial = review.counts.seo;
    // Changing the preview must not change the completed review.
    f.preview.querySelector('article p:nth-of-type(2)').textContent = 'Hlasový nový výstup.';
    for (const [index, id] of ids.entries()) {
        const found = expected[index];
        const sheet = openRow(f, id, 'pass', 'pass');
        assert.equal(sheet.querySelector('.wj-editor-review__result b').textContent, f.t('of', found.length, names.length));
        checkPhrases(sheet, found);
        review.hideDetail();
    }
    review.results.querySelector('button[data-metric=phraseCount]').click();
    const rows = [...review.sheet.querySelectorAll('.wj-editor-review__phrase-title')];
    assert.deepEqual(rows.map(row => row.querySelector('strong').textContent), names);
    for (const [i, row] of rows.entries()) {
        const places = [...row.querySelectorAll('.wj-editor-review__places > span')];
        assert.deepEqual(places.map(place => place.textContent),
            ids.map((id, j) => f.t('place.' + id) + f.t(expected[j].includes(i) ? 'phraseYes' : 'phraseNo')));
        assert.equal(Number(row.querySelector('.wj-editor-review__occurrences b').textContent), [0, 0, 2, 2, 0][i]);
    }
    review.hideDetail();
    const changed = analyze();
    review.render(changed, null, new WeakMap());
    assert.equal(review.counts.seo, initial + 1);
    assert.deepEqual(Array.from(changed.overview.phraseCount, row => row.matches.length), [0, 0, 2, 0, 0]);
    assert.deepEqual(Array.from(changed.issues.filter(issue => ids.includes(issue.id)), issue => issue.params[0]), [2, 1, 1, 0]);
    checkPhrases(openRow(f, 'phraseIntro', 'unmet', 'review'), []);
});

test('Phrase input keeps a stable label, instructions and separate validation while editing long lists', t => {
    const f = fixture(t);
    const { review, window } = f;
    review.dispose();
    useReviewTranslations(f);
    review.mount();
    const toggle = review.footer.querySelector('.review-key');
    const type = (text, suffix) => {
        review.phrase.value = text;
        review.phrase.dispatchEvent(new window.Event('input'));
        assert.equal(toggle.textContent, 'Kľúčové frázy' + suffix);
        assert.equal(review.phrase.value, text);
        return review.phrase.getAttribute('aria-describedby').split(' ').map(id => f.document.getElementById(id).textContent);
    };
    const hint = f.t('keyphraseHint') + ' ' + f.t('keyphraseSave');
    assert.match(hint, /Aj uložením pracovnej verzie zmeníte frázy pre všetky verzie stránky/);
    assert.deepEqual(type(' , ', ''), [hint]);
    type('a'.repeat(100), ' (1)');
    type('Žltý kôň, ŽLTÝ  KÔŇ, zlty kon', ' (2)');
    const missing = i => 'Fráza č. ' + i + ' musí obsahovať aspoň jedno písmeno alebo číslicu.';
    assert.deepEqual(type('prvá, !!!, ďalšia, ???', ' (2)'), [missing(2), hint]);
    assert.equal(review.phrase.getAttribute('aria-invalid'), 'true');
    const error = review.footer.querySelector('.wj-editor-review__phrase-error[aria-live="polite"]');
    const first = error.firstChild;
    type('prvá, !!!!, ďalšia, ???', ' (2)');
    assert.equal(error.firstChild, first);
    assert.deepEqual(type('prvá, 2026, ďalšia, ???', ' (3)'), [missing(4), hint]);
    assert.deepEqual(type('prvá, , PRVÁ, !!!', ' (1)'), [missing(4), hint]);
    assert.deepEqual(type('prvá, 2026, ďalšia', ' (3)'), [hint]);
    assert.equal(error.textContent, '');
    assert.deepEqual(type('C++', ' (1)'), [hint]);
    for (const length of [100, 101, 102, 100]) {
        const message = 'Fráza č. 2 má ' + length + ' znakov. Skráťte ju najviac na 100 znakov.';
        assert.deepEqual(type('prvá, ' + 'a'.repeat(length) + ', ďalšia', length > 100 ? ' (2)' : ' (3)'),
            length > 100 ? [message, hint] : [hint]);
    }
    assert.deepEqual(type(Array.from({ length: 120 }, (_, i) => 'term ' + i).join(', '), ' (120)'), [hint]);
    assert.equal(review.phrase.getAttribute('aria-invalid'), 'false');
});

test('Phrase errors use the translated position, length and limit even for overlong punctuation', t => {
    const f = fixture(t);
    for (const [language, missing, long] of [
        ['_cz', 'Fráze č. 2 musí obsahovat alespoň jedno písmeno nebo číslici.', 'Fráze č. 4 má 101 znaků. Zkraťte ji nejvýše na 100 znaků.'],
        ['_en', 'Phrase 2 must contain at least one letter or digit.', 'Phrase 4 is 101 characters long. Shorten it to at most 100 characters.']
    ]) {
        useReviewTranslations(f, language);
        for (const [value, expected] of [['one, !!!', missing], ['one, , ONE, ' + '!'.repeat(101), long]]) {
            f.review.phrase.value = value;
            f.review.updatePhrase();
            assert.equal(f.review.footer.querySelector('.wj-editor-review__phrase-error').textContent, expected);
        }
    }
});

test('Empty phrases omit only phrase checks, and literal punctuation remains distinct in the overview', t => {
    const f = fixture(t, '<main><h1 hidden>mail</h1><p>C# C++ e-mail</p><p>C</p><p>mailbox</p></main>');
    const { review } = f;
    review.render(f.analyze({ keyphrase: ' , ' }), { violations: [], incomplete: [] }, new WeakMap());
    assert.equal(review.results.querySelector('[data-metric=phraseCount], [data-rule^=phrase]'), null);
    assert.ok(review.results.querySelector('[data-rule=headingMain]'));
    const seo = f.analyze({ keyphrase: 'C, C#, C++, mail, e-mail, e-mail C, <b>mail</b>' });
    const groups = seo.overview.phraseCount;
    // Punctuation delimits a bare word, while an explicitly supplied suffix must match literally.
    assert.deepEqual(Array.from(groups, g => g.matches.length), [3, 1, 1, 0, 1, 0, 0]);
    assert.deepEqual(Array.from(groups, g => g.places.phraseIntro), [true, true, true, false, true, false, false]);
    assert.ok(groups.every(g => !g.places.phraseHeading));
    review.render(seo, null, new WeakMap());
    review.results.querySelector('button[data-metric=phraseCount]').click();
    assert.equal(review.sheet.querySelector('li:last-child strong').textContent, '<b>mail</b>');
});

test('Zero matches still open a list and only matching phrases expand into highlighted context', async t => {
    const f = fixture(t, '<main><p>Word <strong>word</strong> word</p></main>');
    f.review.phrase.value = 'word, absent';
    await check(f);
    f.review.results.querySelector('button[data-metric=phraseCount]').click();
    assert.equal(f.review.sheet.querySelectorAll('summary').length, 1);
    f.review.sheet.querySelector('summary').click();
    assert.equal(f.review.sheet.querySelectorAll('mark').length, 3);
    assert.equal(f.review.sheet.querySelector('div.wj-editor-review__phrase-title .wj-editor-review__occurrences b').textContent, '0');
    await check(f);
    assert.equal(f.review.sheet.querySelectorAll('details[open] mark').length, 3);
    f.preview.querySelector('p').textContent = 'Replacement';
    await check(f);
    assert.equal(f.review.sheet.querySelectorAll('.wj-editor-review__places > span').length, 8);
    assert.equal(f.review.sheet.querySelector('mark,summary,.wj-editor-review__location'), null);
    assert.doesNotMatch(f.review.sheet.textContent, /resolved/);
    f.review.hideDetail();
    assert.equal(f.document.activeElement, f.review.results.querySelector('button[data-metric=phraseCount]'));
    f.review.phrase.value = 'absent';
    await check(f);
    f.review.results.querySelector('button[data-metric=phraseCount]').click();
    assert.equal(f.review.sheet.querySelector('summary'), null);
    assert.equal(f.review.sheet.querySelectorAll('.wj-editor-review__places > span').length, 4);
});

test('A late scan cannot replace the last result after a phrase edit', async t => {
    const f = fixture(t);
    const run = f.review.run(); await tick();
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    f.review.phrase.value = 'Changed during scan';
    f.review.phrase.dispatchEvent(new f.window.Event('input'));
    f.requests[1].deferred.resolve({}); await run;
    assert.equal(f.review.stale, true);
    assert.match(f.review.status.textContent, /stale/);
    assert.equal(f.review.lastSnapshot, null);
});

test('A queued check does not select text that became invalid while waiting', async t => {
    const f = fixture(t);
    const { review, window } = f;
    const run = review.run();
    await until(() => f.requests.length === 1);
    await review.run();
    review.phrase.value = 'first, !!!';
    review.phrase.setSelectionRange(8, 8);
    review.phrase.dispatchEvent(new window.Event('input'));
    f.requests[0].deferred.resolve(previewResponse);
    await until(() => f.requests.length === 2);
    f.requests[1].deferred.resolve({});
    await run;
    assert.deepEqual([review.phrase.selectionStart, review.phrase.selectionEnd], [8, 8]);
    assert.equal(review.panel.hidden, true);
    assert.equal(review.stale, true);
    assert.equal(f.requests.length, 2);
});

test('Only explicit checks and saves select the invalid phrase, preserving the raw draft', async t => {
    const f = fixture(t);
    const { review, editor, window } = f;
    review.bindEvents();
    const input = review.phrase;
    const value = 'prva\u0301, , PRVÁ,  !!! \u00a0, ďalšia';
    input.value = value;
    input.setSelectionRange(3, 3);
    input.dispatchEvent(new window.Event('input'));
    assert.deepEqual([input.selectionStart, input.selectionEnd], [3, 3]);
    const assertSelected = () => {
        assert.equal(f.document.activeElement, input);
        assert.equal(input.value, value);
        assert.equal(value.slice(input.selectionStart, input.selectionEnd), '!!!');
        assert.equal(review.panel.hidden || input.parentElement.hidden || !review.sheet.hidden, false);
        assert.equal(editor.get('title'), 'Unsaved title');
        assert.equal(f.requests.length, 0);
    };
    const submit = () => f.$(editor).triggerHandler('preSubmit', [{ data: { 42: { editorFields: {} } } }, 'edit']);
    assert.equal(submit(), false);
    assertSelected();
    review.footer.querySelector('.review-key').click();
    review.info.click();
    assert.equal(review.sheet.hidden, false);
    assert.equal(submit(), false);
    assertSelected();
    input.setSelectionRange(0, 0);
    input.dispatchEvent(new window.KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
    assertSelected();
    input.setSelectionRange(0, 0);
    await review.run();
    assertSelected();
});

test('Submitting an untouched panel omits assignments, clearing it sends an explicit empty list', t => {
    const f = fixture(t);
    f.WJ.hasPermission = () => true;
    f.review.bindEvents();
    const open = action => f.window.dispatchEvent(new f.window.CustomEvent('WJ.DTE.opened', { detail: { id: 'pages', action } }));
    const submit = () => {
        const row = { editorFields: {} };
        f.$(f.editor).triggerHandler('preSubmit', [{ data: { 42: row } }, 'edit']);
        return row.editorFields;
    };
    f.editor.currentJson.editorFields = { seoKeyphrases: ['one'] };
    open('edit');
    assert.equal(f.review.phrase.value, 'one');
    assert.deepEqual(submit(), {});
    assert.equal(f.reviewSnapshot(f.editor).editorFields.seoKeyphrases, undefined);
    f.review.phrase.value = '';
    assert.equal(f.review.isDirty(), true);
    assert.deepEqual(JSON.parse(JSON.stringify(submit())), { seoKeyphrases: [], seoOriginal: ['one'] });
    f.editor.currentJson = { id: -1, docId: -1, editorFields: {} };
    open('create');
    f.review.phrase.value = 'unsubmitted page';
    open('create');
    assert.equal(f.review.phrase.value, '');
});

test('A successful draft save refreshes the comparison list without changing the open revision', t => {
    const f = fixture(t);
    useReviewTranslations(f);
    f.WJ.hasPermission = () => true;
    f.editor.add({ name: 'historyId' });
    f.editor.set('historyId', '7');
    f.review.bindEvents();
    f.window.dispatchEvent(new f.window.CustomEvent('WJ.DTE.opened', { detail: { id: 'pages', action: 'edit' } }));
    const submit = () => {
        const row = { editorFields: {} };
        f.$(f.editor).triggerHandler('preSubmit', [{ data: { 42: row } }, 'edit']);
        return JSON.parse(JSON.stringify(row.editorFields));
    };
    f.review.phrase.value = 'first, FIRST';
    assert.deepEqual(submit(), { seoKeyphrases: ['first'], seoOriginal: [] });
    f.$(f.editor).triggerHandler('submitSuccess', [{ data: [{ historyId: 8, editorFields: { seoKeyphrases: ['first'] } }] }]);
    assert.equal(f.editor.get('historyId'), '7');
    assert.equal(f.review.phrase.value, 'first');
    assert.equal(f.review.isDirty(), false);
    assert.deepEqual(submit(), {});
    f.review.phrase.value = 'second';
    assert.deepEqual(submit(), { seoKeyphrases: ['second'], seoOriginal: ['first'] });
    f.review.phrase.value = 'second, third';
    f.review.phrase.dispatchEvent(new f.window.Event('input'));
    f.$(f.editor).triggerHandler('submitSuccess', [{ data: [{ historyId: 9, editorFields: { seoKeyphrases: ['second'] } }] }]);
    assert.equal(f.review.phrase.value, 'second, third');
    assert.equal(f.review.isDirty(), true);
    assert.deepEqual(submit(), { seoKeyphrases: ['second', 'third'], seoOriginal: ['second'] });
    const pending = 'second, third, ,  !!!  ';
    f.review.phrase.value = pending;
    f.review.phrase.dispatchEvent(new f.window.Event('input'));
    f.$(f.editor).triggerHandler('submitSuccess', [{ data: [{ editorFields: { seoKeyphrases: ['second', 'third'] } }] }]);
    assert.equal(f.review.phrase.value, pending);
    assert.equal(f.review.phrase.getAttribute('aria-invalid'), 'true');
    assert.equal(f.review.footer.querySelector('.wj-editor-review__phrase-error').textContent,
        'Fráza č. 4 musí obsahovať aspoň jedno písmeno alebo číslicu.');
    assert.deepEqual(submit(), {});
    assert.equal(f.review.phrase.value, pending);
});

test('Generated phrase matches keep their context without a misleading jump', async t => {
    const f = fixture(t, '<main><p>Generated text</p></main>');
    f.editor.set('data', '<main><p>Source placeholder</p></main>');
    f.preview.querySelector('p').setAttribute(f.REVIEW_MARKER, '1');
    f.review.phrase.value = 'generated';
    await check(f);
    f.review.results.querySelector('button[data-metric=phraseCount]').click();
    assert.equal(f.review.sheet.querySelector('mark').textContent, 'Generated');
    assert.equal(f.review.sheet.querySelector('.review-focus-source'), null);
});

function region(key, body) {
    const marker = 'wj-review:' + previewResponse.reviewId + ':' + key;
    return '<!--' + marker + '-->' + body + '<!--/' + marker + '-->';
}

test('Review regions preserve offsets and reject missing, duplicated, crossed and foreign boundaries', t => {
    const f = fixture(t);
    const parse = html => f.reviewRegions(html, previewResponse.reviewId);
    const article = '<p data-wj-review-node="0">Article</p>\r\n';
    const video = region('video-1', '<iframe></iframe>');
    const header = region('doc_header', '<button></button>');
    const result = parse(header + article + video);
    assert.equal(result.html, '<button></button>' + article + '<iframe></iframe>');
    assert.equal(result.source, '<button></button><p>Article</p>\n<iframe></iframe>');
    assert.equal(result.regions.length, 2);
    const { start, end } = result.regions[1];
    assert.equal(result.source.slice(start, end), '<iframe></iframe>');
    for (const html of [video + video, video.slice(1), video.slice(0, -1), region('doc_footer', video),
        video.replaceAll(previewResponse.reviewId, 'another-review')]) assert.equal(parse(html).regions.length, 0);
});

test('Two identical embeds, a hand-written frame and template controls keep separate WCAG instructions', async t => {
    const iframe = '<iframe src="https://www.youtube.com/embed/example"></iframe>';
    const include = '!INCLUDE(/components/video/video_player.jsp, file="example")!';
    const f = fixture(t, include + iframe + include);
    const button = '<button aria-controls="search">Search</button>';
    f.preview.body.innerHTML = region('doc_header', '<nav>' + button.repeat(2) + '</nav>') +
        region('video-1', iframe) + f.markReviewSource(iframe).html + region('video-2', iframe) + iframe;
    const nodes = selector => [...f.preview.querySelectorAll(selector)].map(element => ({ element }));
    f.engine.run = async () => ({ violations: [{ id: 'frame-title', nodes: nodes('iframe') }],
        incomplete: [{ id: 'aria-valid-attr-value', nodes: nodes('button') }] });
    await check(f);
    const card = f.review.results.querySelector('.wj-editor-review__feature');
    assert.equal(card.querySelector('.review-focus-source,.wj-editor-review__location'), null);
    const choose = card.querySelector('.wj-editor-review__actions button');
    choose.click();
    const sheet = f.review.sheet;
    const rows = [...sheet.querySelectorAll('.wj-editor-review__element')];
    assert.deepEqual(rows.map(row => row.querySelector('.wj-editor-review__place').textContent),
        ['video', 'content', 'video', 'generated'].map(key => f.t(key)));
    for (const row of [rows[0], rows[2]]) {
        assert.match(row.textContent, /video.admin/);
        assert.equal(row.querySelector('button'), null);
    }
    assert.ok(rows[1].querySelector('.review-focus-source'));
    assert.equal(sheet.querySelector('details').open, false);
    assert.doesNotMatch(f.review.previewSource, /wj-review/);
    f.review.hideDetail();
    assert.equal(f.document.activeElement, choose);
    choose.click();
    await check(f);
    f.review.hideDetail();
    const updated = f.review.results.querySelector('.wj-editor-review__feature .wj-editor-review__actions button');
    assert.notEqual(updated, choose);
    assert.equal(f.document.activeElement, updated);
    const menu = openFinding(f, 'aria-valid-attr-value');
    assert.equal(menu.querySelectorAll('.wj-editor-review__element .wj-editor-review__place').length, 2);
    assert.match(menu.textContent, /template.*menu.search.*template.*menu.search/);
    assert.match(menu.textContent, /status.review/);
    assert.equal(menu.querySelector('.review-focus-source'), null);
});

test('Showing consecutive contrast findings preserves the detail, scroll position and technical disclosure', async t => {
    const html = '<p>First</p><p>Second</p>';
    const f = fixture(t, html);
    f.preview.body.innerHTML = f.markReviewSource(html).html;
    const nodes = [...f.preview.querySelectorAll('p')].map(element => ({ element }));
    f.engine.run = async () => ({ violations: [{ id: 'color-contrast', nodes }], incomplete: [] });
    await check(f);
    const sheet = openFinding(f, 'color-contrast');
    const [first, second] = sheet.querySelectorAll('.wj-editor-review__element .review-focus-source');
    const selected = [];
    f.review.focusSource = source => { selected.push(source.live); return true; };
    sheet.querySelector('details').open = true;
    sheet.scrollTop = 90;
    first.click();
    second.click();
    assert.deepEqual(selected, [...f.root.querySelectorAll('p')]);
    assert.equal(sheet.hidden, false);
    assert.equal(sheet.scrollTop, 90);
    assert.ok(sheet.querySelector('details').open);
});

test('Repeated links bind only their original live elements and reject replacement during tab activation', async t => {
    const link = '<a href="#">Identical</a>';
    const f = fixture(t, link.repeat(2));
    f.preview.body.innerHTML = f.markReviewSource(link.repeat(2)).html + region('app-1', link) + link;
    await check(f);
    const sheet = openFinding(f, 'linkEmpty');
    const rows = [...sheet.querySelectorAll('.wj-editor-review__target')];
    assert.deepEqual(rows.map(row => row.querySelector('.wj-editor-review__place').textContent),
        ['content', 'content', 'app', 'generated'].map(key => f.t(key)));
    const [first, second] = sheet.querySelectorAll('.review-focus-source');
    assert.notEqual(first.textContent, second.textContent);
    let selected;
    f.review.focusSource = source => { selected = source.live; return true; };
    second.click();
    assert.equal(selected, f.root.lastElementChild);
    selected = null;
    const tab = f.document.querySelector('#pills-dt-pages-content-tab');
    tab.classList.remove('active');
    f.window.requestAnimationFrame = callback => callback();
    tab.onclick = () => {
        tab.classList.add('active');
        f.root.lastElementChild.replaceWith(f.root.lastElementChild.cloneNode(true));
        f.$(tab).trigger('shown.bs.tab');
    };
    second.click();
    assert.equal(selected, null);
    assert.match(f.review.status.textContent, /elementUnavailable/);
    assert.ok(sheet.querySelector('code'));
    f.review.hideDetail();
    assert.equal(openFinding(f, 'linkEmpty').querySelectorAll('.review-focus-source').length, 1);
    f.review.hideDetail();
    f.review.table.hasPermission = () => false;
    assert.equal(openFinding(f, 'linkEmpty').querySelector('.review-focus-source'), null);
    assert.ok(sheet.querySelector('.wj-editor-review__location'));
});

const htmlSample = [
    '<section>', '  <h1>Kontrola V06</h1>', '  <p>Úvod článku.</p>', '  <!-- <a href="#">V06</a> -->',
    '  <img', '    src="/admin/v9/dist/images/favicon-cms.ico"', '    width="24" height="24">',
    '  <p>Žltý 🟠 <a href="#">V06</a> a <a href="#">V06</a></p>', '</section>'
];

function htmlFixture(t, html = htmlSample.join('\n'), withParser = true) {
    const f = fixture(t, html, withParser);
    const field = f.editor.field('data');
    field.get = () => html;
    const owner = field.s.opts.wjeditor;
    const ck = { id: 'article', mode: 'source', container: { $: f.root } };
    Object.assign(owner, { editingMode: 'html', myWindow: f.window, ckEditorInstance: ck });
    const wrapper = f.document.createElement('div');
    wrapper.tabIndex = 0;
    Object.defineProperties(wrapper, { clientWidth: { value: 500 }, clientHeight: { value: 250, configurable: true } });
    f.root.append(wrapper);
    const cm = {
        doc: {}, text: html.replace(/\r\n?/g, '\n'), getValue() { return this.text; },
        getWrapperElement: () => wrapper, getDoc() { return this.doc; }, getOption: key => cm[key],
        focus: () => wrapper.focus(),
        setSelection(from, to) { this.positions = [from.line, from.ch, to.line, to.ch]; },
        scrollIntoView(range) { this.scrolled = [range.from.line, range.from.ch, range.to.line, range.to.ch]; }
    };
    f.window.codemirror_article = cm;
    f.preview.body.innerHTML = f.markReviewSource(html).html;
    return { ...f, owner, ck, wrapper, cm };
}

for (const newline of ['\n', '\r\n']) {
    test('HTML navigation selects original UTF-16 ranges with ' + (newline.length === 2 ? 'CRLF' : 'LF'), async t => {
        const f = htmlFixture(t, htmlSample.join(newline));
        const image = f.preview.querySelector('img');
        f.engine.run = async () => ({ violations: [{ id: 'image-alt', nodes: [{ element: image }] }], incomplete: [] });
        await check(f);
        const select = (button, positions) => {
            button.click();
            assert.deepEqual(f.cm.positions, positions);
            assert.deepEqual(f.cm.scrolled, positions);
            assert.equal(f.document.activeElement, f.wrapper);
            assert.equal(f.review.matchesSnapshot(), true);
            assert.equal(f.cm.text, htmlSample.join('\n'));
            assert.equal(f.requests.length, 2);
        };
        for (const index of [1, 0]) {
            const sheet = openFinding(f, 'linkEmpty');
            const actions = sheet.querySelectorAll('.review-focus-source');
            assert.equal(actions.length, 2);
            assert.notEqual(actions[0].textContent, actions[1].textContent);
            assert.match(actions[index].textContent, /editorLine\.js 8/);
            assert.doesNotMatch(sheet.textContent, /contentLine|visualMode/);
            assert.match(sheet.querySelector('.wj-editor-review__location').textContent, /previewLine/);
            select(actions[index], index ? [7, 35, 7, 47] : [7, 13, 7, 25]);
            assert.ok(sheet.hidden);
        }
        const sheet = openFinding(f, 'image-alt');
        assert.equal(sheet.querySelector('details').open, false);
        select(sheet.querySelector('.wj-editor-review__element .review-focus-source'), [4, 2, 6, 27]);
        select(f.review.results.querySelector('.wj-editor-review__feature .review-focus-source'), [4, 2, 6, 27]);
        f.review.results.querySelector('[data-metric="imagesCount"]').click();
        select(sheet.querySelector('.review-focus-source'), [4, 2, 6, 27]);
        assert.equal(sheet.hidden, false);
    });
}

test('Preview and editor buttons distinguish identical links in all three languages and use separate positions', async t => {
    for (const language of ['', '_cz', '_en']) {
        const f = htmlFixture(t);
        useReviewTranslations(f, language);
        f.window.HTMLDialogElement.prototype.showModal = function() { this.open = true; };
        f.window.HTMLDialogElement.prototype.close = function() { this.dispatchEvent(new f.window.Event('close')); };
        f.window.HTMLElement.prototype.scrollIntoView = () => {};
        // The serialized preview flattens the three-line image tag to a single line.
        f.preview.body.prepend(f.preview.createTextNode('\n'.repeat(4)));
        await check(f);
        const sheet = openFinding(f, 'linkEmpty');
        const [first, second] = sheet.querySelectorAll('.wj-editor-review__location');
        const [a, b] = sheet.querySelectorAll('.review-focus-source');
        assert.equal(new Set([first, second, a, b].map(button => button.textContent)).size, 4);
        assert.doesNotMatch(sheet.textContent, /editor\.review\./);
        assert.ok(b.textContent.startsWith(f.t('editorLine', 8)));
        assert.ok(second.textContent.startsWith(f.t('previewLine', 10)));
        second.click();
        const mark = f.review.panel.querySelector('dialog mark');
        assert.equal(mark.parentElement.dataset.line, '10');
        assert.equal(mark.previousSibling.textContent, htmlSample[7].slice(0, 35));
        assert.equal(f.cm.positions, undefined);
        f.review.panel.querySelector('dialog button').click();
        assert.equal(f.document.activeElement, second);
        b.click();
        assert.deepEqual(f.cm.positions, [7, 35, 7, 47]);
    }
});

test('HTML jumps distinguish an empty H1 from an absent, generated or duplicated heading', async t => {
    const f = htmlFixture(t, '<h1></h1>');
    const marked = f.preview.body.innerHTML;
    await check(f);
    openFinding(f, 'headingEmpty').querySelector('.review-focus-source').click();
    assert.deepEqual(f.cm.positions, [0, 0, 0, 4]);
    for (const body of [marked.repeat(2), region('app-1', marked), region('doc_header', marked), '<p>Missing</p>']) {
        f.preview.body.innerHTML = body;
        await check(f);
        const sheet = openFinding(f, body.includes('<h1') ? 'headingEmpty' : 'headingMain');
        assert.equal(sheet.querySelector('.review-focus-source'), null);
        f.review.hideDetail();
    }
});

test('Unavailable parser, read-only or inaccessible HTML editor leaves only diagnostics', async t => {
    const noParser = htmlFixture(t, '<h1></h1>', false);
    await check(noParser);
    assert.equal(openFinding(noParser, 'headingEmpty').querySelector('.review-focus-source'), null);
    assert.ok(noParser.review.sheet.querySelector('code'));
    const f = htmlFixture(t);
    await check(f);
    for (const invalidate of [() => f.ck.readOnly = true, () => f.cm.readOnly = true, () => f.owner.editingMode = 'pageBuilder',
        () => f.wrapper.hidden = true, () => f.ck.mode = 'wysiwyg', () => f.wrapper.remove()]) {
        invalidate();
        const sheet = openFinding(f, 'linkEmpty');
        assert.equal(sheet.querySelector('.review-focus-source'), null);
        assert.ok(sheet.querySelector('.wj-editor-review__location'));
        f.review.hideDetail();
        f.ck.readOnly = f.cm.readOnly = f.wrapper.hidden = false;
        f.owner.editingMode = 'html';
        f.ck.mode = 'source';
    }
});

test('A changed CodeMirror value blocks the old action before the snapshot timer runs', async t => {
    const f = htmlFixture(t);
    await check(f);
    const jump = openFinding(f, 'linkEmpty').querySelector('.review-focus-source');
    f.cm.text = '\n' + f.cm.text;
    jump.click();
    assert.equal(f.cm.positions, undefined);
    assert.ok(jump.disabled && f.review.stale);
});

test('A delayed content tab cannot redirect a jump to a new editor, document or disallowed target', async t => {
    for (const change of [
        f => f.window.codemirror_article = { ...f.cm },
        f => f.cm.doc = {},
        f => f.owner.ckEditorInstance = { ...f.ck },
        f => f.editor.currentJson = { ...f.editor.currentJson },
        f => f.owner.editingMode = 'pageBuilder',
        f => f.WJ.hasPermission = () => false,
        f => f.review.table.hasPermission = () => false,
        f => f.cm.text += ' ',
        f => Object.defineProperty(f.wrapper, 'clientHeight', { value: 0 }),
        f => f.review.hideDetail(),
        f => f.review.dispose()
    ]) {
        const f = htmlFixture(t);
        await check(f);
        const tab = f.review.contentTab();
        tab.classList.remove('active');
        let frame;
        f.window.requestAnimationFrame = callback => { frame = callback; return 1; };
        f.window.cancelAnimationFrame = () => { frame = null; };
        openFinding(f, 'linkEmpty').querySelector('.review-focus-source').click();
        tab.classList.add('active');
        f.$(tab).trigger('shown.bs.tab');
        assert.ok(frame);
        change(f);
        const focus = f.document.activeElement;
        frame?.();
        assert.equal(f.cm.positions, undefined, String(change));
        assert.equal(f.document.activeElement, focus, String(change));
    }
});

test('HTML phrases and long sentences label the block tag and never use plain text offsets', async t => {
    const f = htmlFixture(t, '<p class="intro">Žltý &amp; <strong>oranžový</strong> ' + 'word '.repeat(27) + 'end.</p>');
    f.review.phrase.value = 'oranžový';
    await check(f);
    for (const id of ['longSentences', 'phraseCount']) {
        f.review.results.querySelector('[data-metric="' + id + '"]').click();
        const action = f.review.sheet.querySelector('.review-focus-source');
        assert.match(action.textContent, /blockLine/);
        action.click();
        assert.deepEqual(f.cm.positions, [0, 0, 0, 17]);
        f.review.hideDetail();
    }
});

test('HTML mode explains the visual editor before activation and duplicated content markers lose their targets', async t => {
    const f = fixture(t, '<h1></h1>');
    f.editor.field('data').s.opts.wjeditor.editingMode = 'html';
    const marked = f.markReviewSource('<h1></h1>').html;
    f.preview.body.innerHTML = marked;
    await check(f);
    const sheet = openFinding(f, 'headingEmpty');
    assert.match(sheet.textContent, /content\.js.*visualMode/);
    assert.equal(sheet.querySelector('.review-focus-source'), null);
    f.review.hideDetail();
    f.preview.body.innerHTML = marked.repeat(2);
    await check(f);
    assert.doesNotMatch(openFinding(f, 'headingEmpty').textContent, /visualMode|contentLine/);
    f.review.hideDetail();
    f.preview.body.innerHTML = '<p>No heading</p>';
    await check(f);
    assert.equal(openFinding(f, 'headingMain').querySelector('.wj-editor-review__place,.review-focus-source'), null);
});

test('Field paths and source actions expire together for changed documents, replaced controls and revoked permissions', async t => {
    const f = descriptionFixture(t);
    f.editor.set('htmlData', 'Annotation text');
    f.meta.content = 'Annotation text';
    await check(f);
    const detail = () => openFinding(f, 'descriptionLength');
    assert.match(detail().textContent, /Tab htmlData → Annotation.*editPerex.*Tab fieldS → SEO description.*createDescription/);
    f.review.hideDetail();
    f.perex.control.replaceWith(f.perex.control.cloneNode());
    assert.equal(detail().querySelector('[data-field=htmlData]'), null);
    assert.ok(f.review.sheet.querySelector('[data-field=fieldS]'));
    f.review.hideDetail();
    f.WJ.hasPermission = () => false;
    assert.equal(detail().querySelector('[data-field]'), null);
    f.review.hideDetail();
    f.WJ.hasPermission = () => true;
    f.editor.currentJson = { ...f.editor.currentJson };
    assert.equal(detail().querySelector('[data-field]'), null);
    assert.ok(f.review.sheet.querySelector('code'));
});

test('An inaccessible canonical field loses both its action and the field-specific recommendation', async t => {
    const f = canonicalFixture(t);
    await check(f);
    f.q.control.readOnly = true;
    const sheet = openFinding(f, 'canonicalInvalid');
    assert.doesNotMatch(sheet.textContent, /canonicalFieldFragment|editCanonical/);
    assert.match(sheet.textContent, /canonicalFragment.*#uvod.*unavailable.*askAdmin/);
    assert.ok(sheet.querySelector('.wj-editor-review__location'));
});

test('Only an existing, permitted social link editor with the matching URL setting can be opened', t => {
    const f = fixture(t);
    const ck = f.editor.field('data').s.opts.wjeditor.ckEditorInstance;
    f.window.getCkEditorInstance = () => ck;
    f.window.CKEDITOR = { TRISTATE_DISABLED: 0 };
    ck.document = { $: f.document };
    ck.getCommand = () => ({ state: 2 });
    const view = { root: f.root, ck };
    const include = '!INCLUDE(/components/app-social_icon/social_icon.jsp, facebook_url="Iw==")!';
    const buttons = [];
    for (let i = 0; i < 2; i++) {
        const frame = f.document.createElement('iframe');
        frame.className = 'wj_component';
        frame.dataset.ckeRealelement = encodeURIComponent('<article>' + include + '</article>');
        frame.src = '/admin/skins/webjet8/ckeditor/dist/plugins/webjetcomponents/component_preview.jsp';
        f.root.append(frame);
        frame.contentWindow.parentNode = frame;
        const button = frame.contentDocument.createElement('a');
        button.className = 'inlineComponentButton';
        const wrapper = frame.contentDocument.createElement('div');
        wrapper.className = 'inlineComponentEdit';
        wrapper.append(button);
        frame.contentDocument.append(wrapper);
        buttons.push(button);
    }
    const bindings = f.bindApplications(view, include.repeat(2).replaceAll('"', '&quot;'));
    const resolve = () => f.componentEdit(view, bindings[1], '#');
    assert.equal(f.componentEdit(view, bindings[0], '#'), buttons[0]);
    assert.equal(resolve(), buttons[1]);
    assert.equal(f.componentEdit(view, bindings[1], '#missing'), null);
    assert.equal(f.bindApplications(view, include).length, 0);
    f.WJ.hasPermission = () => false;
    assert.equal(resolve(), null);
    f.WJ.hasPermission = () => true;
    ck.readOnly = true;
    assert.equal(resolve(), null);
    ck.readOnly = false;
    f.window.getCkEditorInstance = () => ({});
    assert.equal(resolve(), null);
    f.window.getCkEditorInstance = () => ck;
    bindings[1].frame.replaceWith(bindings[1].frame.cloneNode());
    assert.equal(resolve(), null);
});

test('Detail rechecks prevent duplicate requests and stale navigation, then retry after failure', async t => {
    const f = htmlFixture(t, '<a href="#">First</a> <a href="#">Second</a>');
    const { review, requests, cm } = f;
    await check(f);
    const sheet = openFinding(f, 'linkEmpty');
    const retry = sheet.querySelector('.review-recheck');
    const oldJump = sheet.querySelector('.review-focus-source');
    const oldPreview = sheet.querySelector('.wj-editor-review__location');
    retry.focus();
    retry.click();
    retry.click();
    const enter = new f.window.KeyboardEvent('keydown', { key: 'Enter', repeat: true, cancelable: true });
    retry.dispatchEvent(enter);
    assert.ok(enter.defaultPrevented);
    assert.match(sheet.querySelector('[role=status]').textContent, /running/);
    assert.ok(oldJump.disabled && oldPreview.disabled);
    await until(() => requests.length === 3);
    requests[2].deferred.reject(new Error('Preview unavailable'));
    await until(() => !review.busy);
    assert.equal(requests.length, 3);
    assert.match(sheet.querySelector('[role=status]').textContent, /failed/);
    assert.equal(f.document.activeElement, retry);
    assert.ok(review.stale && review.results.inert);
    cm.text = '\n\n\n\n<a href="/fixed">First</a> <a href="#">Second</a>';
    f.editor.field('data').get = () => cm.text;
    f.preview.body.innerHTML = f.markReviewSource(cm.text).html;
    retry.click();
    await until(() => requests.length === 4);
    requests[3].deferred.resolve(previewResponse);
    await until(() => requests.length === 5);
    requests[4].deferred.resolve({});
    await until(() => !review.busy);
    assert.equal(requests.length, 5);
    assert.equal(f.document.activeElement, retry);
    assert.equal(sheet.querySelectorAll('code').length, 1);
    assert.doesNotMatch(sheet.textContent, /First|resolved/);
    assert.match(sheet.textContent, /Second/);
    oldPreview.disabled = oldJump.disabled = false;
    oldJump.click();
    oldPreview.click();
    assert.equal(cm.positions, undefined);
    assert.equal(review.panel.querySelector('dialog'), null);
    sheet.querySelector('.review-focus-source').click();
    assert.deepEqual(cm.positions, [4, 27, 4, 39]);
});

for (const action of ['back', 'escape', 'panel', 'editor', 'typing']) {
    test('A delayed detail response cannot steal focus after ' + action, async t => {
        const f = fixture(t);
        const { review, requests, document, editor } = f;
        review.panel.hidden = false;
        await check(f);
        const sheet = openFinding(f, 'canonicalMissing');
        const trigger = review.detailTrigger;
        const run = review.run();
        await until(() => requests.length === 3);
        if (action === 'back') sheet.querySelector('.review-square').click();
        if (action === 'escape') sheet.dispatchEvent(new f.window.KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
        if (action === 'panel') review.toggle(false);
        if (action === 'editor') { review.dispose(); review.mount(); }
        if (action === 'typing') {
            editor.set('title', 'Still typing');
            review.body.querySelector('button').focus();
            requests[2].deferred.resolve(previewResponse);
            await until(() => requests.length === 4);
            requests[3].deferred.resolve({});
        } else requests[2].deferred.resolve(previewResponse);
        await run;
        assert.equal(review.busy, false);
        assert.equal(review.sheet.hidden, action !== 'typing');
        assert.equal(review.results.inert === true, action === 'typing');
        if (action === 'typing') {
            assert.equal(document.activeElement, review.body.querySelector('button'));
            assert.match(sheet.querySelector('[role=status]').textContent, /stale/);
        } else if (action === 'panel') assert.equal(document.activeElement, review.toggleButton);
        else if (action !== 'editor') assert.equal(document.activeElement, trigger);
        assert.doesNotMatch(review.panel.textContent, /resolved/);
    });
}

test('Invalid phrases leave detail for the exact invalid input without starting a review', async t => {
    const f = fixture(t);
    await check(f);
    f.review.panel.hidden = false;
    openFinding(f, 'canonicalMissing');
    f.review.phrase.value = 'word, !!!';
    f.review.sheet.querySelector('.review-recheck').click();
    assert.equal(f.document.activeElement, f.review.phrase);
    assert.equal(f.review.sheet.hidden, true);
    assert.deepEqual([f.review.phrase.selectionStart, f.review.phrase.selectionEnd], [6, 9]);
    assert.equal(f.requests.length, 2);
    f.review.info.click();
    assert.equal(f.review.sheet.querySelector('.review-recheck'), null);
});

test('A WCAG pass must cover the old finding and coexist with no failures or manual checks', async t => {
    const f = fixture(t, '<img src="a"><img src="b">');
    const { review, engine, preview } = f;
    const [a, b] = preview.querySelectorAll('img');
    const rule = element => ({ id: 'image-alt', help: 'Alternative', nodes: [{ element }] });
    const checkImage = async (violations, incomplete, passes) => {
        engine.run = async () => ({ violations, incomplete, passes });
        await check(f);
    };
    await checkImage([rule(a)], [], [rule(b)]);
    const sheet = openFinding(f, 'image-alt');
    sheet.querySelector('summary').click();
    await checkImage([rule(a)], [], [rule(b)]);
    assert.ok(sheet.querySelector('details[open]'));
    await checkImage([], [rule(a)], [rule(b)]);
    assert.ok(sheet.querySelector('.is-review'));
    assert.doesNotMatch(sheet.textContent, /resolved/);
    await checkImage([rule(a)], [], [rule(b)]);
    await checkImage([], [], [rule(b)]);
    assert.ok(sheet.hidden);
    assert.match(review.status.textContent, /notReported/);
    await checkImage([rule(a)], [], [rule(b)]);
    openFinding(f, 'image-alt');
    engine.run = async () => { throw new Error('Unavailable'); };
    await check(f);
    assert.match(sheet.textContent, /wcagFailed/);
    assert.ok(review.results.querySelector('.review-site'));
    assert.equal(sheet.querySelector('code,.review-focus-source,.wj-editor-review__location'), null);
    assert.ok(sheet.querySelector('.review-recheck'));
    a.alt = 'Icon';
    await checkImage([], [], [rule(a)]);
    assert.ok(sheet.hidden);
    assert.match(review.status.textContent, /resolved/);
    assert.equal(f.document.activeElement, review.filters.firstChild);
});

test('A partial WCAG result shows the current target but a pass must cover the last complete finding', async t => {
    const f = fixture(t, '<img src="first.png"><img src="second.png">');
    const [first, second] = f.preview.querySelectorAll('img');
    const rule = element => ({ id: 'image-alt', nodes: [{ element }] });
    f.engine.run = async () => ({ violations: [rule(first)], incomplete: [] });
    await check(f);
    const sheet = openFinding(f, 'image-alt');
    f.engine.run = async () => ({ violations: [rule(second)], incomplete: [] });
    await check(f, null);
    assert.match(sheet.textContent, /second\.png/);
    assert.doesNotMatch(sheet.textContent, /first\.png|resolved/);
    f.engine.run = async () => ({ violations: [], incomplete: [], passes: [rule(second)] });
    await check(f);
    assert.ok(sheet.hidden);
    assert.match(f.review.status.textContent, /notReported/);
});

test('H1 variants, metadata and partial headers update the same detail without premature confirmation', async t => {
    const f = fixture(t, '<main><p>Text</p></main>');
    const { review, preview } = f;
    await check(f);
    const sheet = openFinding(f, 'headingMain');
    const main = preview.querySelector('main');
    main.insertAdjacentHTML('afterbegin', '<h1></h1>');
    await check(f);
    assert.match(sheet.textContent, /headingEmpty/);
    assert.doesNotMatch(sheet.textContent, /resolved/);
    main.querySelector('h1').textContent = 'Title';
    preview.head.insertAdjacentHTML('beforeend', '<meta name="robots" content="noindex">');
    await check(f, null);
    assert.ok(review.results.querySelector('[data-rule=noindex]'));
    assert.match(sheet.textContent, /indexUnknown/);
    assert.doesNotMatch(sheet.textContent, /resolved/);
    await check(f);
    assert.match(sheet.querySelector('[role=status]').textContent, /resolved.*headingEmpty/);
    review.hideDetail();
    preview.querySelector('title').remove();
    const titleRule = { id: 'document-title', help: 'Title', nodes: [{ element: preview.documentElement }] };
    f.engine.run = async () => ({ violations: [titleRule], incomplete: [] });
    await check(f);
    openFinding(f, 'document-title');
    preview.title = 'New title';
    f.engine.run = async () => ({ violations: [], incomplete: [], passes: [titleRule] });
    await check(f);
    assert.match(sheet.textContent, /resolved/);
    assert.ok(sheet.querySelector('.is-pass'));
    review.hideDetail();
    assert.equal(f.document.activeElement, review.results.querySelector('[data-rule=titlePresent]'));
    openFinding(f, 'titlePresent');
    preview.title = 'x'.repeat(65);
    await check(f);
    assert.equal(sheet.querySelector('.wj-editor-review__result b').textContent, '65');
    assert.doesNotMatch(sheet.textContent, /resolved/);
});
