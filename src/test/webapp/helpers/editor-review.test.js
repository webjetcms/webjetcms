const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { JSDOM } = require('jsdom');

const sourceRoot = path.resolve(__dirname, '../../../main/webapp/admin/v9/src/js');
const read = file => fs.readFileSync(path.join(sourceRoot, file), 'utf8');
const tick = () => new Promise(resolve => setImmediate(resolve));
const previewResponse = { ok: true, virtualPath: '/page/', domainName: 'public.test' };
const until = async predicate => {
    const deadline = Date.now() + 1000;
    while (!predicate()) {
        assert.ok(Date.now() < deadline, 'Expected async operation did not complete');
        await new Promise(resolve => setTimeout(resolve, 1));
    }
};

/** Executes the production analyzer and sidebar against DOM fixtures, with HTTP and axe at their boundaries. */
function fixture(t, html = '<main><h1>Page</h1><p>Content</p></main>') {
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
        URL, Event: window.Event, AbortController: window.AbortController, $, console: { warn() {} }, setTimeout, clearTimeout,
        clearInterval: window.clearInterval, ResizeObserver: class { observe() {} disconnect() {} },
        loadAxeForTest: async () => ({ default: '/* engine boundary */' }),
        WJ: { translate: (key, ...params) => `${key} ${params.join(', ')}`.trim(), urlAddPath: (url, suffix) => url + suffix }
    });
    vm.runInContext(`{ ${read('dashboard/widget-utils.js').replace(/^export /gm, '')}; Object.assign(this, {node, icon, containNativeScroll}); }`, context);
    vm.runInContext(`{ ${read('pages/web-pages-list/review-seo.js').replace(/^export /gm, '')}; Object.assign(this, {analyzeSeo, REVIEW_MARKER, httpUrl, words, phraseCount}); }`, context);
    const source = read('pages/web-pages-list/editor-review.js').replace(/^import .*$/gm, '').replace(/^export /gm, '')
        .replace(/import\(\/\* webpackChunkName: "editor-review-axe" \*\/ 'axe-core\/axe.min.js\?review-source'\)/, 'loadAxeForTest()');
    vm.runInContext(`{ ${source}; Object.assign(this, {EditorReview, reviewSnapshot, markReviewSource, WCAG_TAGS}); }`, context);
    const review = new context.EditorReview({ EDITOR: editor, DATA: { id: 'pages', url: '/admin/rest/web-pages' }, hasPermission: () => true });
    review.mount();
    const engine = { run: async () => ({ violations: [], incomplete: [], passes: [] }) };
    review.loadFrame = async () => {
        review.frame = { contentWindow: { axe: engine }, remove() {} };
        return preview.window.document;
    };
    t.after(() => { review.dispose(); window.close(); preview.window.close(); });
    const analyze = options => context.analyzeSeo(preview.window.document, { pageUrl: 'https://public.test/page/', ...options });
    return { ...context, editor, review, requests, preview: preview.window.document, analyze, intervals, engine };
}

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
    assert.equal(f.phraseCount('Žltý kôň a žltý koník', 'zlty kon'), 1);
    assert.equal(f.phraseCount('website web', 'web'), 1);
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

test('SEO analyzes the page article rather than navigation, footer or an empty perex-image paragraph', t => {
    const f = fixture(t, '<header><p>Navigation</p><a href="#">Menu</a></header><article><h1>Webové stránky</h1><p><img alt="" src="photo.png"></p><p data-wj-review-node="0">Webové stránky pomáhajú.</p></article><footer><h5>Footer</h5><p>Footer text</p></footer>');
    const result = f.analyze({ keyphrase: 'webové stránky' });
    assert.equal(result.issues.find(x => x.id === 'phraseIntro').status, 'pass');
    assert.equal(result.metrics.words, 5);
    assert.ok(!result.issues.some(x => ['headingOrder', 'linkEmpty'].includes(x.id)));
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

test('Decorative images count as having alt; invalid JSON-LD and heading jumps are separate findings', t => {
    const f = fixture(t, '<main><h1>Title</h1><h3>Jump</h3><img alt="" src="decorative.png"><img src="photo.png"></main><script type="application/ld+json">broken</script>');
    const result = f.analyze();
    assert.equal(result.issues.find(x => x.id === 'imagesCount').params.join(','), '2,1');
    assert.ok(result.issues.some(x => x.id === 'headingOrder'));
    assert.ok(result.issues.some(x => x.id === 'structuredInvalid'));
});

test('A complete review posts only preview/header requests and does not change editor HTML', async t => {
    const f = fixture(t);
    const html = f.editor.get('data');
    const run = f.review.run(); await tick();
    assert.equal(f.requests[0].options.url, '/admin/rest/web-pages/preview/');
    assert.match(JSON.parse(f.requests[0].options.data).data, /data-wj-review-node/);
    f.requests[0].deferred.resolve(previewResponse); await until(() => f.requests.length === 2);
    assert.equal(f.requests[1].options.url, '/admin/rest/web-pages/http-headers');
    f.requests[1].deferred.resolve({}); await run;
    assert.equal(f.requests.length, 2);
    assert.equal(f.editor.get('data'), html);
    assert.match(f.review.status.textContent, /checked/);
    assert.equal(f.review.refresh.disabled, false);
    assert.equal(f.review.frame, null);
});

test('Closing while the preview is pending aborts work and prevents stale results attaching to a reopened editor', async t => {
    const f = fixture(t);
    const run = f.review.run(); await tick();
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
    assert.match(f.review.results.textContent, /seo\.wordCount\.js 7/);
    assert.match(f.review.results.textContent, /seo\.imagesCount\.js 1, 0/);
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
    f.requests[0].deferred.resolve({ ok: true, virtualPath: '/moved/renamed.html', domainName: 'moved.test' });
    await until(() => f.requests.length === 2);
    f.editor.set('title', 'Changed during scan');
    f.requests[1].deferred.resolve({}); await run;
    assert.equal(f.review.stale, true);
    assert.match(f.review.status.textContent, /stale/);
    assert.equal(f.review.results.querySelector('.wj-editor-review__url').textContent, 'https://moved.test/moved/renamed.html');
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
    f.review.sources = new Map();
    const html = '<img src=x onerror=alert(1)>';
    f.review.render(f.analyze(), { violations: [], incomplete: [{ id: 'image-alt', help: html, nodes: [{ html, target: ['img'], failureSummary: html }] }] }, f.preview);
    assert.equal(f.review.panel.querySelectorAll('img').length, 0);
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
