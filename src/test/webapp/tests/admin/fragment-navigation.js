const { mockDashboardDesignSettings, showWidget } = require('../../helpers/dashboard-browser');

Feature('admin.fragment-navigation');

const audit = '/admin/v9/apps/audit-search/';
const logLevels = '/admin/v9/apps/audit-log-levels/';
const notifications = '/admin/v9/apps/audit-notifications/';
const tooltip = '/apps/tooltip/admin/';
const tab = path => `.ly-submenu .nav-link[href="${path}"]`;

Before(({ login }) => { login('admin'); });

function rememberShell(I) {
    I.executeScript(() => {
        window.autotestShell = {
            header: document.querySelector('.ly-header'),
            sidebar: document.querySelector('.ly-sidebar')
        };
    });
}

async function checkShell(I) {
    I.assertTrue(await I.executeScript(() => {
        const shell = window.autotestShell;
        return shell?.header === document.querySelector('.ly-header') && shell.sidebar === document.querySelector('.ly-sidebar');
    }), 'The original header and sidebar must stay mounted.');
    I.assertEqual(await I.grabNumberOfVisibleElements('main#main-content'), 1);
}

Scenario('Header tabs and history restore the requested URL and initialize a DataTable once', async ({ I, DT, DTE }) => {
    const original = audit + '?groupid=0';
    const headers = [];
    I.amOnPage(original);
    I.waitForVisible(tab(logLevels), 10);
    rememberShell(I);
    await I.mockRoute('**' + logLevels, route => {
        headers.push(route.request().headers()['x-webjet-fragment']);
        return route.continue();
    });
    I.clickCss(tab(logLevels));
    I.waitForText('Hlavná úroveň logovania', 10, 'main table tbody');
    I.seeElement(tab(logLevels) + '.active');
    await checkShell(I);
    I.assertDeepEqual(headers, ['main'], 'The tab must make one fragment GET.');

    I.executeScript(() => history.back());
    I.waitUrlEquals(original, 10);
    I.waitForVisible(tab(audit) + '.active', 10);
    I.executeScript(() => history.forward());
    I.waitUrlEquals(logLevels, 10);
    I.waitForText('Hlavná úroveň logovania', 10, 'main table tbody');
    await checkShell(I);
    I.assertEqual(await I.grabNumberOfVisibleElements('#datatableInit_wrapper'), 1);
    DT.waitForLoader();
    const saves = [];
    const name = 'fragment-autotest-' + I.getRandomTextShort();
    const editor = '**/admin/rest/audit/log-levels/editor*';
    // Keep global logging configuration untouched while exercising the real Editor submission.
    await I.mockRoute(editor, route => {
        const request = route.request();
        const row = Object.values(request.postDataJSON().data)[0];
        saves.push({ method: request.method(), name: row.packageName });
        return route.fulfill({ json: { data: [{ ...row, id: 987654 }] } });
    });
    I.clickCss('#datatableInit_wrapper button.buttons-create');
    DTE.waitForEditor();
    I.fillField('#DTE_Field_packageName', name);
    const modifier = await I.executeScript(() => /Mac/.test(navigator.platform) ? 'Meta' : 'Control');
    I.pressKey([modifier, 's']);
    await I.waitForVisible('.toast-success', 10);
    I.assertDeepEqual(saves, [{ method: 'POST', name }], 'One save shortcut must send one Editor submission.');
    I.stopMockingRoute(editor);
    I.stopMockingRoute('**' + logLevels);
});

Scenario('Back and Forward restore both the Mirroring tab and its table', ({ I }) => {
    I.amOnPage('/admin/v9/webpages/mirroring/');
    I.waitForVisible('#groupsMirroringTable_wrapper', 10);
    I.clickCss('#pills-docs-tab');
    I.waitForVisible('#docsMirroringTable_wrapper', 10);
    I.clickCss('#pills-settings-tab');
    I.waitForVisible('#mirroringConfDataTable_wrapper', 10);

    I.executeScript(() => history.back());
    I.waitForVisible('#docsMirroringTable_wrapper', 10);
    I.seeElement('#pills-docs-tab.active');
    I.dontSeeElement('#mirroringConfDataTable_wrapper');
    I.executeScript(() => history.back());
    I.waitForVisible('#groupsMirroringTable_wrapper', 10);
    I.executeScript(() => history.forward());
    I.waitForVisible('#docsMirroringTable_wrapper', 10);
});

Scenario('Quick search opens an application and the same URL can be loaded directly', async ({ I }) => {
    I.amOnPage(audit);
    I.waitForVisible('button.js-search-toggler', 10);
    rememberShell(I);
    I.clickCss('button.js-search-toggler');
    I.clickCss('#admin-quick-search [data-scope="admin"]');
    I.fillField('#admin-quick-search-input', 'Nápovedy');
    const result = `#admin-quick-search .md-quick-search__result[href="${tooltip}"]`;
    I.waitForVisible(result, 10);
    I.clickCss(result);
    I.waitForVisible('#tooltipDataTable_wrapper', 10);
    I.waitForInvisible('#admin-quick-search.show', 10);
    I.waitForElement('main#main-content:focus', 10);
    I.seeInCurrentUrl(tooltip);
    await checkShell(I);
    I.refreshPage();
    I.waitForVisible('#tooltipDataTable_wrapper', 10);
    I.seeElement('.ly-header');
    I.seeElement('.ly-sidebar');
});

Scenario('The SQL monitoring tab initializes its application module on every visit', async ({ I, DT }) => {
    const monitoring = '/apps/server_monitoring/admin/';
    const sql = monitoring + 'sql/';
    I.amOnPage(monitoring);
    I.waitForVisible(tab(sql), 10);
    const filterCount = await I.executeScript(() => $.fn.dataTable.ext.search.length);
    rememberShell(I);
    for (let visit = 0; visit < 2; visit++) {
        I.clickCss(tab(sql));
        I.waitForVisible('#monitoringSqlDataTable_wrapper', 15);
        I.waitForElement('main#main-content:not([aria-busy]) #nodesFilterSelect option:checked', 15);
        DT.waitForLoader('monitoringSqlDataTable');
        await checkShell(I);
        I.executeScript(() => history.back());
        I.waitForVisible(tab(monitoring) + '.active', 10);
        I.assertEqual(await I.executeScript(() => $.fn.dataTable.ext.search.length), filterCount);
    }
});

Scenario('Web pages and Gallery load their own bundles and work after a second visit', async ({ I, DT }) => {
    const webpages = '/admin/v9/webpages/web-pages-list/';
    const gallery = '/admin/v9/apps/gallery/';
    const menuLink = path => `.md-main-menu--open .md-main-menu__item__link[href="${path}"]`;
    I.amOnPage(audit);
    I.waitForVisible(tab(logLevels), 10);
    rememberShell(I);
    await I.grabBrowserLogs();
    I.executeScript(() => {
        window.autotestPageErrors = [];
        window.addEventListener('error', event => { window.autotestPageErrors.push(event.message); });
        window.addEventListener('unhandledrejection', event => { window.autotestPageErrors.push(String(event.reason)); });
    });
    for (let visit = 0; visit < 2; visit++) {
        I.clickCss('.md-large-menu__item__link[data-menu-id="website"]');
        I.clickCss(menuLink(webpages));
        I.waitForVisible('#datatableInit_wrapper', 15);
        I.waitForVisible('#SomStromcek .jstree-anchor', 15);
        DT.waitForLoader();
        await checkShell(I);
        I.clickCss('.md-large-menu__item__link[data-menu-id="files"]');
        I.clickCss(menuLink(gallery));
        I.waitForVisible('#galleryTable_wrapper', 15);
        I.waitForVisible('button.btn-gallery-size-table', 15);
        I.waitForText('test', 15, '#SomStromcek');
        I.jstreeClick('test');
        DT.waitForLoader('galleryTable');
        I.waitForElement('#SomStromcek .jstree-clicked', 10);
        await checkShell(I);
    }
    const errors = (await I.grabBrowserLogs()).filter(log => log.type() === 'error').map(log => log.text());
    I.assertDeepEqual(errors, [], 'Both page bundles must initialize without browser console errors.');
    I.assertDeepEqual(await I.executeScript(() => window.autotestPageErrors), [], 'Page scripts must finish without uncaught errors.');
});

Scenario('A failed fragment keeps the current table and a second navigation can succeed', async ({ I }) => {
    I.amOnPage(audit);
    I.waitForVisible(tab(logLevels), 10);
    rememberShell(I);
    await I.mockRoute('**' + logLevels, route => route.abort('failed'));
    I.clickCss(tab(logLevels));
    I.waitForVisible('.toast-error', 10);
    I.seeInCurrentUrl(audit);
    I.seeElement(tab(audit) + '.active');
    I.seeElement('#datatableInit_wrapper');
    await checkShell(I);
    await I.stopMockingRoute('**' + logLevels);
    I.clickCss(tab(logLevels));
    I.waitForText('Hlavná úroveň logovania', 10, 'main table tbody');
    await checkShell(I);
});

Scenario('Leaving Files releases elFinder and returning opens one working instance', async ({ I }) => {
    const files = '/admin/v9/files/index/';
    I.amOnPage(audit);
    I.waitForVisible(tab(logLevels), 10);
    rememberShell(I);
    I.executeScript(() => { window.autotestHtmlPrefilter = jQuery.htmlPrefilter; });
    I.clickCss('.md-large-menu__item__link[data-menu-id="files"]');
    I.clickCss(`.md-main-menu--open .md-main-menu__item__link[href="${files}"]`);
    I.waitForVisible('#finder .elfinder-navbar-dir', 15);
    I.assertTrue(await I.executeScript(() => {
        window.autotestFinder = document.querySelector('#finder');
        return Boolean(window.autotestFinder.elfinder);
    }));
    I.clickCss('button.js-search-toggler');
    I.clickCss('#admin-quick-search [data-scope="admin"]');
    I.fillField('#admin-quick-search-input', 'Audit Vyhľadávanie');
    const auditResult = `#admin-quick-search .md-quick-search__result[href="${audit}"]`;
    I.waitForVisible(auditResult, 10);
    I.clickCss(auditResult);
    I.waitForVisible(tab(audit) + '.active', 10);
    I.assertTrue(await I.executeScript(() => !window.autotestFinder.elfinder && jQuery.htmlPrefilter === window.autotestHtmlPrefilter),
        'The old Finder must release its DOM instance and the shell HTML filter must be restored.');
    I.executeScript(() => history.back());
    I.waitForVisible('#finder .elfinder-navbar-dir', 15);
    I.assertEqual(await I.grabNumberOfVisibleElements('#finder.elfinder'), 1);
    I.assertTrue(await I.executeScript(() => Boolean(document.querySelector('#finder').elfinder)));
    I.executeScript(() => history.back());
    I.waitForVisible(tab(audit) + '.active', 10);
    await checkShell(I);
});

Scenario('The last of two rapid tab clicks wins without an extra history entry', async ({ I }) => {
    I.amOnPage(audit);
    I.waitForVisible(tab(logLevels), 10);
    rememberShell(I);
    // Hold the first request while the next navigation commits.
    let held;
    await I.mockRoute('**' + logLevels, route => {
        if (route.request().isNavigationRequest()) return route.continue();
        held = route;
    });
    I.clickCss(tab(logLevels));
    I.waitForElement('main[aria-busy="true"]', 10);
    I.clickCss(tab(notifications));
    I.waitUrlEquals(notifications, 10);
    await I.waitForVisible(tab(notifications) + '.active', 10);
    I.assertTrue(Boolean(held), 'The first destination must have requested its fragment.');
    await held.abort();
    I.executeScript(() => history.back());
    I.waitUrlEquals(audit, 10);
    I.waitForVisible(tab(audit) + '.active', 10);
    await checkShell(I);
    I.stopMockingRoute('**' + logLevels);
});

Scenario('Leaving a dashboard draft can be cancelled', async ({ I }) => {
    const settings = '**/admin/rest/dashboard/settings';
    await mockDashboardDesignSettings(I, settings);
    I.amOnPage(audit);
    I.waitForVisible(tab(logLevels), 10);
    rememberShell(I);
    I.clickCss('.ly-sidebar .navbar-brand a[href="/admin/v9/"] img');
    I.waitForVisible('.md-dashboard[data-loaded="true"]', 20);
    I.clickCss('.md-dashboard__toolbar-actions > button[aria-pressed="false"]');
    const id = 'design-autotest-pages';
    const card = `[data-instance-id="${id}"]`;
    await showWidget(I, id);
    I.clickCss(`${card} .dropdown > button`);
    I.clickCss(`${card} [data-dashboard-action="remove"]`);
    I.dontSeeElementInDOM(card);
    I.amCancellingPopups();
    I.executeScript(() => {
        window.autotestHistoryVisits = [];
        function recordVisit() {
            window.autotestHistoryVisits.push(location.pathname);
            if (window.autotestHistoryVisits.length === 2) window.removeEventListener('popstate', recordVisit);
        }
        window.addEventListener('popstate', recordVisit);
        history.back();
    });
    // Both history events must finish before testing the restored URL and draft.
    await I.waitForFunction(() => window.autotestHistoryVisits?.length === 2, 10);
    I.cancelPopup();
    I.assertDeepEqual(await I.executeScript(() => window.autotestHistoryVisits), [audit, '/admin/v9/']);
    I.seeElement('.md-dashboard.is-editing');
    I.dontSeeElementInDOM(card);
    I.amCancellingPopups();
    I.clickCss('.md-large-menu__item__link[data-menu-id="website"]');
    const pages = '.md-main-menu--open .md-main-menu__item__link[href="/admin/v9/webpages/web-pages-list/"]';
    I.clickCss(pages);
    I.cancelPopup();
    I.seeElement('.md-dashboard.is-editing');
    I.dontSeeElementInDOM(card);
    I.amAcceptingPopups();
    I.clickCss(pages);
    I.waitInUrl('/admin/v9/webpages/web-pages-list/', 15);
    I.waitForVisible('div.tree-col', 15);
    await checkShell(I);
    I.stopMockingRoute(settings);
});
