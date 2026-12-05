const test = require('node:test');
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

const previousCodeceptjs = global.codeceptjs;
global.codeceptjs = require('codeceptjs');
const CustomWebjetHelper = require('./custom_helper');
if (previousCodeceptjs === undefined) delete global.codeceptjs;
else global.codeceptjs = previousCodeceptjs;

/** Captures real browser failure events without requesting a CMS or exposing request credentials. */
test('Failure diagnostics retain HTTP, network and script errors without query strings or duplicate listeners', async t => {
    const browser = await chromium.launch({ headless: true });
    t.after(() => browser.close());
    const context = await browser.newContext();
    const page = await context.newPage();
    const helper = Object.create(CustomWebjetHelper.prototype);
    Object.defineProperty(helper, 'helpers', { value: { Playwright: { page, browserContext: context } } });
    await context.route('**/*', route => {
        const url = new URL(route.request().url());
        if (url.pathname === '/translations') return route.fulfill({ status: 503, body: 'Unavailable' });
        if (url.pathname === '/broken') return route.abort('failed');
        return route.fulfill({ contentType: 'text/html', body: `<script>
            Promise.allSettled([fetch('/translations?token=private'), fetch('/broken?token=private')])
                .then(() => window.finished = true);
            setTimeout(() => { throw new Error('Missing initialization data at https://autotest.example/app.js?token=private'); }, 0);
        </script>` });
    });

    for (let attempt = 0; attempt < 2; attempt++) {
        helper._before();
        await page.goto('https://autotest.example/');
        await page.waitForFunction(() => window.finished === true);
        assert.equal(helper._diagnostics.filter(item => item.status === 503).length, 1);
        assert.ok(helper._diagnostics.some(item => item.failure === 'net::ERR_FAILED'));
        assert.ok(helper._diagnostics.some(item => item.error?.includes('Missing initialization data')));
        assert.ok(!JSON.stringify(helper._diagnostics).includes('private'));
        assert.ok(!JSON.stringify(helper._diagnostics).includes('?'));
    }
});

test('Opening an admin table reloads once only for a failed admin bundle', async t => {
    const browser = await chromium.launch({ headless: true });
    t.after(() => browser.close());
    const page = await browser.newPage();
    const origin = 'https://autotest.example';
    const path = '/admin/test-table/';
    const bundlePath = '/admin/v9/dist/js/main.autotest.js';
    const ready = '#testTable_wrapper button';
    const helper = Object.create(CustomWebjetHelper.prototype);
    Object.defineProperty(helper, 'helpers', { value: { Playwright: {
        page,
        options: { url: origin },
        amOnPage: path => page.goto(origin + path),
        waitForVisible: (selector, seconds) => page.locator(selector).waitFor({ state: 'visible', timeout: seconds * 1000 })
    } } });

    let navigations = 0;
    let bundleFailures = 1;
    let initialize = true;
    await page.route('**/*', route => {
        const { pathname } = new URL(route.request().url());
        if (pathname === bundlePath) {
            if (bundleFailures === 1 && navigations === 1) return route.abort('failed');
            if (navigations <= bundleFailures) return route.fulfill({ status: 503, body: 'Unavailable' });
            return route.fulfill({ contentType: 'text/javascript', body: initialize
                ? `document.body.innerHTML = '<div id="testTable_wrapper"><button>Create</button></div>'`
                : '' });
        }
        if (pathname !== path) return route.fulfill({ status: 404 });
        navigations++;
        return route.fulfill({ contentType: 'text/html', body: `<body><script src="${bundlePath}?token=private"></script></body>` });
    });

    await helper.openAdminTable(path, ready, 0.3);
    assert.equal(navigations, 2);

    navigations = 0;
    bundleFailures = 0;
    initialize = false;
    await assert.rejects(helper.openAdminTable(path, ready, 0.3), /testTable_wrapper/);
    assert.equal(navigations, 1);

    navigations = 0;
    bundleFailures = 2;
    await assert.rejects(helper.openAdminTable(path, ready, 0.3), error => {
        assert.match(error.message, /Failed admin bundles: \/admin\/v9\/dist\/js\/main\.autotest\.js \(HTTP 503\)/);
        assert.doesNotMatch(error.message, /token=private/);
        return true;
    });
    assert.equal(navigations, 2);
});
