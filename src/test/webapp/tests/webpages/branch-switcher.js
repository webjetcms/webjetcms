Feature('webpages.branch-switcher');

const branchPicker = require('../../helpers/branch-picker');
const trigger = '#branch-switcher';
const picker = '#branch-picker';
const listRoute = /\/admin\/rest\/branches\/?(?:\?.*)?$/;
const loadError = 'Pracovné verzie sa nepodarilo načítať. Skúste to znova alebo kontaktujte správcu.';

Before(({ login }) => login('admin'));

// Set this to an open package on the Slovak demo site, where the first root folder has a different landing page.
const previewBranchId = process.env.WEBJET_PREVIEW_HOME_BRANCH_ID;
if (previewBranchId) {
    Scenario('Header preview and Úvod open the same demo homepage', async ({ I }) => {
        const home = `/admin/webpages/branch-preview/${previewBranchId}/`;
        const checkHomepage = async () => {
            I.waitForVisible('#branch-preview-status', 20);
            I.assertEqual(new URL(await I.grabCurrentUrl()).pathname, home);
            I.see('ZAUJÍMAVÉ NOVÉ PRODUKTY');
            I.see('NAŠI BANKÁRI');
        };
        I.amOnPage('/admin/v9/webpages/web-pages-list/');
        branchPicker.select(I, previewBranchId);
        I.waitForVisible('#branch-preview-link', 20);
        I.click('#branch-preview-link');
        I.switchToNextTab();
        await checkHomepage();
        I.click(locate('a').withText('Úvod').withAttr({ href: home }).first());
        await checkHomepage();
        I.closeCurrentTab();
    });
}

Scenario('Empty working version list opens the picker', async ({ I }) => {
    await I.mockRoute(listRoute, route => route.fulfill({json: []}));
    I.amOnPage('/admin/v9/webpages/web-pages-list/');
    I.waitForEnabled(trigger, 20);
    I.clickCss(trigger);
    I.waitForVisible(picker, 10);
    I.see('Hlavná verzia', picker);
    I.seeElement(`${picker} [data-branch-action="manage"]`);
    I.pressKey('Escape');
    I.waitForInvisible(picker, 5);
    await I.stopMockingRoute(listRoute);
});

for (const status of [200, 500]) {
    Scenario(`Failed working version list shows a localized error and can be retried (HTTP ${status})`, async ({ I }) => {
        let failed = true;
        await I.mockRoute(listRoute, route => route.fulfill({
            status: failed ? status : 200,
            json: failed ? {error: 'autotest database error'} : []
        }));
        I.amOnPage('/admin/v9/webpages/web-pages-list/');
        I.waitForEnabled(trigger, 20);
        I.clickCss(trigger);
        await I.waitForText(loadError, 10, '#toast-container-webjet');
        I.dontSee('autotest database error', '#toast-container-webjet');
        I.dontSeeElement(picker);
        I.seeElement(`${trigger}:enabled`);
        failed = false;
        I.clickCss(trigger);
        I.waitForVisible(picker, 10);
        I.see('Hlavná verzia', picker);
        I.pressKey('Escape');
        await I.stopMockingRoute(listRoute);
    });
}

// Use an editable test page that also exists in MAIN and an open package on the same domain.
const r3Branch = process.env.WEBJET_R3_BRANCH_ID;
const r3Page = process.env.WEBJET_R3_DOC_ID;
if (r3Branch && r3Page) {
    Scenario('R3 switching to Templates preserves a stale draft and the main page', async ({ I, DT, DTE, Document }) => {
        const pages = '/admin/v9/webpages/web-pages-list/';
        const templates = '/admin/v9/templates/temps-list/';
        const mainHeader = '#branch-switcher[aria-label*="Hlavná verzia"]';
        const templateLink = `nav.menu-wrapper a[href="${templates}"].md-main-menu__item__link`;
        const proceed = 'Prepnúť do hlavnej verzie a pokračovať';
        const sessionId = () => I.executeScript(async () => (await (await fetch('/admin/rest/branches/context')).json()).branchId);
        const savedContent = () => I.executeScript(async id => {
            const response = await fetch('/admin/rest/web-pages/' + id);
            if (!response.ok) throw new Error('Could not read the MAIN page');
            const page = await response.json();
            return {id: page.docId, html: page.data};
        }, r3Page);

        I.amOnPage(pages);
        const domain = process.env.WEBJET_R3_DOMAIN;
        if (domain && await I.grabValueFrom('select.domain-toggler-select') !== domain) {
            Document.switchDomain(domain);
            I.waitForElement(`select.domain-toggler-select option[value="${domain}"]:checked`, 20);
        }
        const access = await I.executeScript(() => ({
            files: WJ.hasPermission('menuFbrowser'),
            media: WJ.hasPermission('editor_edit_media_all')
        }));
        branchPicker.select(I, r3Branch);
        I.waitForVisible('#branch-active-label', 20);
        const name = await I.grabTextFrom('#branch-active-label');
        const denied = 'Na túto aplikáciu/funkciu nemáte prístupové práva';
        I.amOnPage('/admin/v9/files/index/');
        if (access.files) {
            I.waitForVisible('#finder .elfinder-cwd', 20);
            I.see(name, '#branch-active-label');
        } else {
            I.waitForText(denied, 10);
        }
        I.amOnPage(pages + '?docid=' + r3Page);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-media-tab');
        I.waitForVisible('#datatableFieldDTE_Field_editorFields-media_wrapper', 20);
        DT.waitForLoader('datatableFieldDTE_Field_editorFields-media');
        I.clickCss('#pills-dt-datatableInit-content-tab');
        const draft = 'autotest R3 ' + I.getRandomText();
        await DTE.fillCkeditor(`<p>${draft}</p>`);

        I.openNewTab();
        I.amOnPage(pages);
        I.see(name, '#branch-active-label');
        I.clickCss('.md-large-menu__item__link[data-menu-id="templates"]');
        I.click(templateLink);
        I.waitForText(name, 10, '.toastr-message');
        I.click('Späť do pracovnej verzie', '.toastr-buttons');
        I.waitForInvisible('.toastr-buttons', 10);
        I.seeInCurrentUrl(pages);
        I.assertEqual(await sessionId(), Number(r3Branch));
        I.see(name, '#branch-active-label');

        I.click(templateLink);
        I.click(proceed, '.toastr-buttons');
        I.waitInUrl(templates, 20);
        I.waitForVisible(mainHeader, 20);
        I.waitForVisible('#datatableInit_wrapper', 20);
        DT.waitForLoader();
        I.clickCss('.md-large-menu__item__link[data-menu-id="website"]');
        I.click(`nav.menu-wrapper a.md-main-menu__item__link[href="${pages}"]`);
        I.waitInUrl(pages, 20);
        I.waitForVisible(mainHeader, 20);
        I.assertEqual(await sessionId(), 0);
        const before = await savedContent();
        I.assertEqual(before.id, Number(r3Page));
        I.assertTrue(typeof before.html === 'string' && before.html.length > 0);

        I.switchToPreviousTab();
        I.switchTo();
        I.startRecordingTraffic();
        I.clickCss('#datatableInit_modal .DTE_Footer .btn-primary');
        DTE.waitForLoader();
        DT.waitForLoader();
        I.waitForText('Kontext alebo obsah sa zmenil', 10, '#datatableInit_modal');
        const traffic = await I.grabRecordedNetworkTraffics();
        I.stopRecordingTraffic();
        const save = traffic.find(entry => entry.url && new URL(entry.url).pathname === '/admin/rest/web-pages/editor');
        I.assertEqual(save?.response.status, 409);
        I.assertContain(await DTE.getCkeditor(), draft);
        I.switchToNextTab();
        I.assertDeepEqual(await savedContent(), before);

        branchPicker.select(I, r3Branch);
        I.waitForText(name, 20, '#branch-active-label');
        const media = '/admin/v9/webpages/media/?view=list#overview';
        I.amOnPage(media);
        I.waitForText(name, 10, '#branch-section-dialog');
        I.click(proceed, '#branch-section-dialog');
        if (access.media) {
            I.waitForVisible('#mediaTable_wrapper', 20);
            I.seeInCurrentUrl(media);
        } else {
            I.waitForText(denied, 10);
            I.amOnPage(pages);
        }
        I.seeElement(mainHeader);
        I.assertEqual(await sessionId(), 0);
    });
}
