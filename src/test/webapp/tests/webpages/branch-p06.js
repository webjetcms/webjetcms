Feature('webpages.branch-p06').tag('@singlethread');

if (process.env.WEBJET_P06_BROWSER === 'true') {
    const branchPicker = require('../../helpers/branch-picker');
    const fs = require('fs');
    const path = require('path');
    const crypto = require('crypto');
    const fixtures = process.env.WEBJET_P06_FIXTURES || '/tmp';
    const read = file => Object.fromEntries(fs.readFileSync(file, 'utf8').trim().split('\n').filter(line => line && !line.startsWith('#')).map(line => {
        const separator = line.indexOf('=');
        return [line.slice(0, separator), line.slice(separator + 1)];
    }));
    const credentials = read(path.join(fixtures, 'webjet-p05-login.properties'));
    const evidence = path.resolve(process.env.WEBJET_P06_EVIDENCE || '../../../build/test-results/p06');
    const digest = bytes => crypto.createHash('sha256').update(Buffer.from(bytes)).digest('hex');
    const dialog = '#branchesDataTable_modal';
    const detail = dialog+' .pg-branch-merge__detail';
    const comparisonDialog = dialog+' dialog.pg-branch-merge';
    const busy = dialog+' [aria-busy=true]';
    const itemButton = id => `${dialog} [data-branch-compare="${id}"]`;
    const retain = () => read(path.join(fixtures, 'webjet-p06-manual.properties'));
    const disposable = () => read(path.join(fixtures, 'webjet-p06-publish.properties'));

    if (!/^http:\/\/(iwcm\.interway\.sk|127\.0\.0\.1|localhost):8086\/?$/.test(process.env.CODECEPT_URL || '')) {
        throw new Error('P06 browser publishing requires the isolated local POC on port 8086.');
    }

    function save(name, value) {
        fs.mkdirSync(evidence, {recursive: true});
        fs.writeFileSync(path.join(evidence, name+'.json'), JSON.stringify(value, null, 2));
    }

    async function report(I, fixture) {
        return I.executeScript(async id => {
            const response = await fetch(`/admin/rest/branches/${id}/progress`, {cache: 'no-store'});
            if (!response.ok) throw new Error('P06 report: '+response.status+' '+await response.text());
            return response.json();
        }, fixture.branchId);
    }

    function pageItem(current, fixture) {
        return current.items.find(item => item.type === 'DOCUMENT' && item.objectKey === String(fixture.pageId));
    }

    async function openComparison(I, fixture, management = false) {
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${fixture.groupId}${management ? '' : '#branchCompare='+fixture.branchId}`);
        if (management) {
            branchPicker.action(I, 'manage');
            I.waitForVisible('#branchesDataTable tbody tr td.dt-select-td', 20);
            const current = await report(I, fixture);
            I.fillField('.dt-scroll-head input.dt-filter-name', current.name);
            I.click('.dt-scroll-head button.dt-filtrujem-name');
            I.waitForText(current.name, 20, '#branchesDataTable');
            I.click(locate('#branchesDataTable tbody tr').withText(current.name).find('td.dt-select-td'));
            I.clickCss('.buttons-branch-compare');
        }
        I.waitForVisible(dialog, 30);
        I.waitForElement(itemButton(fixture.pageId), 30);
        I.waitForInvisible(busy, 30);
        I.click(itemButton(fixture.pageId));
        I.waitForVisible(detail, 10);
        I.seeElement(`${detail} [data-branch-version="BASE"]`);
        I.seeElement(`${detail} [data-branch-version="LIVE"]`);
        I.seeElement(`${detail} [data-branch-version="WORK"]`);
    }

    function closeComparison(I) {
        I.clickCss(`${comparisonDialog} header button.close`);
        I.waitForInvisible(comparisonDialog, 10);
    }

    async function choose(I, choice, ready = true) {
        const radio = `${comparisonDialog} input[name="branch-merge-choice"][value="${choice}"]`;
        I.checkOption(radio);
        I.seeCheckboxIsChecked(radio);
        I.click('#branch-merge-save-choice');
        I.waitForInvisible(comparisonDialog, 30);
        I.waitForInvisible(busy, 30);
        if (ready) I.waitForEnabled('#branch-merge-publish', 30);
    }

    async function render(I, fixture, preview) {
        return I.executeScript(async ({fixture: f, preview: isPreview}) => {
            const prefix = isPreview ? `/admin/webpages/branch-preview/${f.branchId}` : '';
            const response = await fetch(prefix+f.url, {cache: 'no-store'});
            if (!response.ok) throw new Error('P06 render: '+response.status+' '+await response.text());
            const source = await response.text();
            const doc = new DOMParser().parseFromString(source, 'text/html');
            const news = doc.querySelector('ol.p06-news');
            const menu = doc.querySelector('#p06-menu');
            if (!news || !menu) throw new Error('The actual P06 News and Menu render is missing.');
            const normalize = value => String(value || '').replaceAll(location.origin, '').replace(/\/admin\/webpages\/branch-preview\/\d+/g, '');
            return {
                url: normalize(response.url),
                news: {
                    markup: normalize(news.innerHTML),
                    ids: [...news.querySelectorAll('li[data-id]')].map(item => Number(item.dataset.id)),
                    items: [...news.querySelectorAll('li[data-id]')].map(item => ({
                        id: Number(item.dataset.id), author: item.dataset.author, saveDate: item.dataset.date,
                        title: item.querySelector('a')?.textContent.trim(), perex: item.querySelector('span')?.textContent.trim(),
                        links: [...item.querySelectorAll('a')].map(link => ({text: link.textContent.trim(), href: normalize(link.getAttribute('href'))})),
                        media: [...item.querySelectorAll('.p06-media')].map(media => ({id: Number(media.dataset.media), title: media.textContent.trim(), href: normalize(media.getAttribute('href'))}))
                    }))
                },
                menu: {
                    markup: normalize(menu.innerHTML),
                    links: [...menu.querySelectorAll('a')].map(link => ({text: link.textContent.trim(), href: normalize(link.getAttribute('href')), classes: link.className, itemClasses: link.closest('li')?.className || ''}))
                }
            };
        }, {fixture, preview});
    }

    async function binaries(I, fixture) {
        return I.executeScript(async f => {
            const output = {};
            for (const version of ['BASE', 'LIVE', 'WORK']) {
                const response = await fetch(`/admin/rest/branches/${f.branchId}/file-version?path=${encodeURIComponent(f.file)}&version=${version}`, {cache: 'no-store'});
                output[version] = {status: response.status, cache: response.headers.get('cache-control'), bytes: Array.from(new Uint8Array(await response.arrayBuffer()))};
            }
            return output;
        }, fixture);
    }

    async function homeIdentity(I, fixture) {
        return I.executeScript(async id => {
            const response = await fetch(`/admin/rest/web-pages/${id}`, {cache: 'no-store'});
            if (!response.ok) throw new Error('P06 owner page: '+response.status);
            const page = await response.json();
            return {docId: page.docId, authorId: page.authorId, dateCreated: page.dateCreated, perexGroup: page.perexGroup};
        }, fixture.homeId);
    }

    async function pageDetails(I, id) {
        return I.executeScript(async id => {
            const response = await fetch(`/admin/rest/web-pages/${id}`, {cache: 'no-store'});
            if (!response.ok) throw new Error('P06 page repository: '+response.status);
            const page = await response.json();
            return {docId: page.docId, title: page.title, navbar: page.navbar, htmlData: page.htmlData, data: page.data, groupId: page.groupId, available: page.available, authorId: page.authorId, dateCreated: page.dateCreated, perexGroup: page.perexGroup, virtualPath: page.virtualPath};
        }, id);
    }

    function renameMain(I, DTE, id, title) {
        I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + id);
        I.seeElementInDOM('#branch-switcher[aria-label*="Hlavná verzia"]');
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-basic-tab');
        I.fillField('#DTE_Field_title', title);
        I.fillField('#DTE_Field_navbar', title);
        DTE.save('datatableInit', true);
        DTE.waitForModalClose();
    }

    async function trashDetails(I, fixture) {
        const folders = await I.executeScript(async f => {
            const read = async id => {
                const response = await fetch(`/admin/rest/groups/${id}`, {cache: 'no-store'});
                if (!response.ok) throw new Error('P06 folder repository: '+response.status);
                const group = await response.json();
                return {groupId: group.groupId, parentGroupId: group.parentGroupId, groupName: group.groupName};
            };
            return {section: await read(f.section), nested: await read(f.nested)};
        }, fixture);
        return {...folders, page: await pageDetails(I, fixture.page)};
    }

    Before(async ({ I }) => {
        I.switchTo();
        I.amOnPage('/logoff.do?forward=/admin/logon/');
        I.wjSetDefaultWindowSize();
        I.fillField('username', credentials.login);
        I.fillField('password', secret(credentials.password));
        I.click('Prihlásiť sa');
        I.waitForEnabled('#branch-switcher', 30);
        // Loading the fixture root selects its logical domain; the initial dashboard can use another domain.
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${retain().groupId}`);
        I.waitForEnabled('#branch-switcher', 30);
        const translations = await I.executeScript(() => Object.fromEntries(['contentWrittenError', 'contentWrittenNote', 'trashWaitNote', 'fileStateNote', 'liveMoveNote'].map(name => [name, WJ.translate(`branches.merge.${name}.js`)])));
        for (const [name, value] of Object.entries(translations)) I.assertNotEqual(value, `branches.merge.${name}.js`, 'P06 completion and recovery messages must be loaded before changing any fixture.');
    });

    Scenario('P06 retained conflict offers real three-way content and authenticated files without publishing the demo', async ({ I }) => {
        const fixture = retain();
        const before = await report(I, fixture);
        I.assertEqual(before.state, 'DRAFT');
        I.assertTrue(pageItem(before, fixture).conflict);
        I.assertEqual(pageItem(before, fixture).choice, null);
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${fixture.groupId}`);
        I.waitForElement('#datatableInit_wrapper', 30);
        const editorLabels = await I.executeScript(() => Object.fromEntries(
            ['htmlHead', 'fieldA'].map(name => {
                const column = window.webpagesDatatable.settings()[0].aoColumns.find(column => column.mData === name);
                return [name, new DOMParser().parseFromString(column.sTitle, 'text/html').body.textContent.trim()];
            })
        ));
        await openComparison(I, fixture, true);
        const item = pageItem(before, fixture);
        for (const version of ['BASE', 'LIVE', 'WORK']) I.see(item[version.toLowerCase()].fields.title, `${detail} [data-branch-version="${version}"]`);
        I.click('#branch-merge-all-fields');
        I.seeCheckboxIsChecked('#branch-merge-all-fields');
        I.assertEqual(before.fieldLabels.DOCUMENT.html_head, editorLabels.htmlHead);
        I.assertEqual(before.fieldLabels.DOCUMENT.field_a, editorLabels.fieldA);
        I.see(editorLabels.htmlHead, `${detail} [data-branch-version="BASE"] dt`);
        I.see(editorLabels.fieldA, `${detail} [data-branch-version="BASE"] dt`);
        I.seeElement('#branch-merge-publish:disabled');
        const files = await binaries(I, fixture);
        for (const version of Object.values(files)) {
            I.assertEqual(version.status, 200);
            I.assertContain(version.cache, 'no-store');
        }
        I.assertEqual(digest(files.BASE.bytes), digest(files.LIVE.bytes));
        I.assertNotEqual(digest(files.BASE.bytes), digest(files.WORK.bytes));
        I.resizeWindow(700, 900);
        const mobile = await I.executeScript(() => {
            const comparison = document.querySelector('#branchesDataTable_modal dialog.pg-branch-merge');
            const box = comparison.getBoundingClientRect();
            const base = document.querySelector('[data-branch-version="BASE"]').getBoundingClientRect();
            const live = document.querySelector('[data-branch-version="LIVE"]').getBoundingClientRect();
            const close = comparison.querySelector('header button.close');
            return {fits: box.left >= 0 && box.right <= innerWidth, stacked: live.top >= base.bottom, closeLabel: close.getAttribute('aria-label'), expectedCloseLabel: WJ.translate('datatables.modal.close.js')};
        });
        I.assertTrue(mobile.fits); I.assertTrue(mobile.stacked); I.assertEqual(mobile.closeLabel, mobile.expectedCloseLabel);
        I.saveScreenshot('branch-p06-mobile.png');
        I.pressKey('Escape');
        I.waitForInvisible(comparisonDialog, 10);
        I.seeElement(dialog);
        I.wjSetDefaultWindowSize();
        const after = await report(I, fixture);
        I.assertEqual(after.state, 'DRAFT');
        I.assertEqual(after.revision, before.revision);
        I.assertTrue(pageItem(after, fixture).conflict);
        I.assertEqual(pageItem(after, fixture).choice, null);
        save('browser-retained-demo', {before, editorLabels, files, mobile, after});
    });

    Scenario('P06 discarded page follows later MAIN edits in the editor, preview, News, Menu and publication', async ({ I, DTE }) => {
        const fixture = disposable();
        const before = await report(I, fixture);
        I.assertEqual(before.state, 'DRAFT', 'Use a fresh P06 disposable publishing fixture for each run.');
        I.assertTrue(pageItem(before, fixture).conflict);
        I.assertTrue(Boolean(fixture.livePageId), 'The disposable fixture must include a second conflict retained as LIVE.');
        const keepLive = before.items.find(item => item.type === 'DOCUMENT' && item.objectKey === String(fixture.livePageId));
        I.assertTrue(keepLive.conflict);
        I.assertEqual(before.items.filter(item => item.type === 'DOCUMENT').length, 20);
        const ownerBefore = await homeIdentity(I, fixture);
        // This real administration detail warms the production DocDetails repository before JDBC publication.
        const pageBefore = await pageDetails(I, fixture.pageId);
        I.assertEqual(keepLive.work.fields.title, 'Letná ponuka');
        I.assertEqual(keepLive.live.fields.title, 'Katalóg');
        I.assertEqual(pageBefore.title, pageItem(before, fixture).live.fields.title);
        I.assertEqual(ownerBefore.docId, Number(fixture.homeId));
        I.assertTrue(Boolean(ownerBefore.dateCreated));
        I.assertFalse(before.items.some(item => item.type === 'DOCUMENT' && item.objectKey === String(fixture.homeId)), 'The old owner page must have no WORK row during the media-only change.');
        const publicBefore = await render(I, fixture, false);
        I.assertEqual(publicBefore.news.ids.length, 19);
        await openComparison(I, fixture);
        await choose(I, 'WORK', false);
        I.click(itemButton(fixture.livePageId));
        I.waitForVisible(detail, 10);
        I.see('Katalóg', `${detail} [data-branch-version="LIVE"]`);
        await choose(I, 'LIVE');

        const editorUrl = '/admin/v9/webpages/web-pages-list/?docid=' + fixture.livePageId;
        renameMain(I, DTE, fixture.livePageId, 'Sortiment');
        const latestPage = await pageDetails(I, fixture.livePageId);
        I.assertEqual(latestPage.title, 'Sortiment');
        branchPicker.select(I, fixture.branchId);
        I.waitForVisible('#branch-active-label', 20);
        I.amOnPage(editorUrl);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-basic-tab');
        I.seeInField('#DTE_Field_title', 'Sortiment');
        I.amOnPage('/admin/webpages/branch-preview/' + fixture.branchId + latestPage.virtualPath);
        I.seeInTitle('Sortiment');
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${fixture.groupId}`);
        branchPicker.select(I, 0);
        I.waitForVisible('#branch-switcher[aria-label*="Hlavná verzia"]', 20);
        const selected = await report(I, fixture);
        I.assertEqual(pageItem(selected, fixture).choice, 'WORK');
        const inherited = selected.items.find(item => item.type === 'DOCUMENT' && item.objectKey === String(fixture.livePageId));
        I.assertEqual(inherited.work.fields.title, 'Sortiment');
        I.assertFalse(inherited.resolvable);
        const workPreview = await render(I, fixture, true);
        const workNews = workPreview.news.items.find(item => item.id === Number(fixture.pageId));
        I.assertEqual(workNews.title, pageItem(before, fixture).work.fields.title);
        I.assertEqual(workPreview.news.ids.length, 21);
        I.assertTrue(workPreview.menu.links.some(link => link.href === pageItem(before, fixture).work.fields.virtual_path), 'MenuULLI must use the selected WORK URL of the folder default page.');
        const liveNewsRetained = workPreview.news.items.find(item => item.id === Number(fixture.livePageId));
        I.assertEqual(liveNewsRetained.title, latestPage.title);
        I.assertEqual(liveNewsRetained.perex, latestPage.htmlData);
        I.assertTrue(liveNewsRetained.links.some(link => link.href === latestPage.virtualPath));
        I.assertTrue(workPreview.menu.links.some(link => link.text === latestPage.navbar && link.href === latestPage.virtualPath), 'The moved tree must retain the second page\'s chosen LIVE navigation and URL.');
        const oldOwner = workPreview.news.items.find(item => item.id === Number(fixture.homeId));
        I.assertTrue(oldOwner.media.some(media => media.id === Number(fixture.mediaId) && media.title === 'autotest P06 WORK media'));
        I.assertTrue(workPreview.news.items.some(item => item.media.some(media => media.id === Number(fixture.newMediaId))));
        const files = await binaries(I, fixture);
        I.assertEqual(files.WORK.status, 200);
        save('browser-before-publish', {fixture, before, selected, ownerBefore, pageBefore, latestPage, publicBefore, workPreview, files});
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${fixture.groupId}#branchCompare=${fixture.branchId}`);
        I.waitForEnabled('#branch-merge-publish', 30);
        I.saveScreenshot('branch-p06-comparison.png');
        I.click('#branch-merge-publish');
        I.waitForVisible('#branch-merge-confirmation', 10);
        I.see('Do hlavnej verzie sa prenesie 25 položiek.', '#branch-merge-confirmation-note');
        I.click('#branch-merge-confirm');
        I.waitForText('Publikovaná', 90, '#branch-merge-title');
        I.waitForText('Publikovanie je dokončené.', 30, '#branch-merge-progress');
        const published = await report(I, fixture);
        I.assertEqual(published.state, 'MERGED');
        I.assertTrue(published.items.every(item => item.applyState === 'DONE'));
        I.assertEqual(published.lastError, null);
        const publicAfter = await render(I, fixture, false);
        I.assertDeepEqual(publicAfter.news, workPreview.news, 'N10/N11: real NewsApp/NewsActionBean IDs, order, count, content, author, dates and media must equal the preview.');
        I.assertDeepEqual(publicAfter.menu, workPreview.menu, 'M09/M11: real menu_ul_li.jsp/MenuULLI markup, active classes, order and links must equal the preview.');
        const ownerAfter = await homeIdentity(I, fixture);
        const pageAfter = await pageDetails(I, fixture.pageId);
        const livePageAfter = await pageDetails(I, fixture.livePageId);
        I.assertDeepEqual(ownerAfter, ownerBefore, 'Publishing only media on the old page must preserve its SAVE_DATE, author and perex groups.');
        I.assertEqual(pageAfter.docId, pageBefore.docId);
        I.assertEqual(pageAfter.title, pageItem(before, fixture).work.fields.title, 'The warmed DocDetails repository must return published WORK content.');
        I.assertEqual(pageAfter.data, pageItem(before, fixture).work.fields.data);
        I.assertEqual(pageAfter.authorId, pageBefore.authorId);
        I.assertEqual(pageAfter.dateCreated, pageBefore.dateCreated);
        I.assertDeepEqual(livePageAfter, latestPage, 'A page retained as LIVE keeps its production content, URL, author and SAVE_DATE even when its folder moves.');
        for (const item of published.items.filter(item => item.type === 'DOCUMENT')) {
            const reviewed = selected.items.find(candidate => candidate.type === 'DOCUMENT' && candidate.objectKey === item.objectKey);
            const target = reviewed.choice === 'LIVE' ? reviewed.live : reviewed.work;
            I.assertEqual(item.live.fields.date_created, target.fields.date_created);
            I.assertEqual(item.live.fields.author_id, target.fields.author_id);
            I.assertDeepEqual(item.live.fields.perex_group, target.fields.perex_group);
        }
        const publicFile = await I.executeScript(async file => {
            const response = await fetch(file, {cache: 'no-store'});
            return {status: response.status, bytes: Array.from(new Uint8Array(await response.arrayBuffer()))};
        }, fixture.file);
        I.assertEqual(publicFile.status, 200);
        I.assertEqual(digest(publicFile.bytes), digest(files.WORK.bytes));
        save('browser-after-publish', {published, publicAfter, ownerAfter, pageAfter, livePageAfter, publicFile});
        I.scrollTo('#branch-merge-progress');
        I.saveScreenshot('branch-p06-published.png');
        const retained = await report(I, retain());
        I.assertEqual(retained.state, 'DRAFT');
        I.assertTrue(pageItem(retained, retain()).conflict);
        I.assertEqual(pageItem(retained, retain()).choice, null);
        I.amOnPage(fixture.url);
        I.waitForVisible('ol.p06-news', 30);
        I.see('autotest P06 WORK media', '.p06-news');
        I.seeElement(`.p06-media[data-media="${fixture.newMediaId}"]`);
        I.dontSeeElement('#branch-preview-status');
        I.saveScreenshot('branch-p06-public.png');
    });

    Scenario('P06 scheduled WORK waits for another decision after a later MAIN edit', async ({ I, DTE }) => {
        const fixture = read(path.join(fixtures, 'webjet-p06-scheduled.properties'));
        await openComparison(I, fixture);
        await choose(I, 'WORK');
        I.clickCss('#pills-dt-branchesDataTable-publishing-tab');
        I.waitForEnabled('#DTE_Field_publishAt', 30);
        const term = Math.ceil(Date.now() / 60000) * 60000 + 60000;
        I.fillField('#DTE_Field_publishAt', I.formatDateTime(term));
        DTE.save('branchesDataTable', true);
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${fixture.groupId}#branchCompare=${fixture.branchId}`);
        I.waitForEnabled('#branch-merge-publish', 30);
        I.click('#branch-merge-publish');
        I.waitForVisible('#branch-merge-confirm', 10);
        I.click('#branch-merge-confirm');
        I.waitForInvisible('#branch-merge-confirmation', 30);
        const scheduled = await report(I, fixture);
        I.assertEqual(scheduled.state, 'SCHEDULED');
        I.assertEqual(scheduled.publishAt, term);
        renameMain(I, DTE, fixture.pageId, 'Sortiment');
        const conflict = await report(I, fixture);
        I.assertTrue(pageItem(conflict, fixture).conflict);
        await I.usePlaywrightTo('wait for the scheduled publication check', async ({ page }) => {
            const { expect } = require('playwright/test');
            await expect.poll(() => page.evaluate(async id => {
                const response = await fetch('/admin/rest/branches/' + id + '/status', {cache: 'no-store'});
                if (!response.ok) throw new Error('Package status: ' + response.status);
                return (await response.json()).state;
            }, fixture.branchId), {intervals: [3000], timeout: 450000}).not.toBe('SCHEDULED');
        });
        const stopped = await report(I, fixture);
        I.assertEqual(stopped.state, 'NEEDS_ATTENTION');
        I.assertContain(stopped.lastError, fixture.pageId);
        I.assertTrue(stopped.items.every(item => item.applyState === 'PENDING'));
        I.assertEqual(pageItem(stopped, fixture).work.fields.title, 'Letná ponuka');
        I.assertEqual((await pageDetails(I, fixture.pageId)).title, 'Sortiment');
    });

    Scenario('P06 the existing trash recovery restores the deleted subtree with its original nesting, IDs and full page', async ({ I, DT, Document }) => {
        const fixture = read(path.join(fixtures, 'webjet-p06-trash.properties'));
        Document.setConfigValue('editorDisableHistory', 'true', true);
        const before = await trashDetails(I, fixture);
        I.assertNotEqual(before.section.parentGroupId, Number(fixture.root), 'The prepared subtree must start under the existing trash.');
        I.assertEqual(before.nested.parentGroupId, Number(fixture.section));
        I.assertEqual(before.page.groupId, Number(fixture.nested));
        I.assertFalse(before.page.available);
        I.assertTrue(Boolean(before.page.title)); I.assertTrue(Boolean(before.page.data));
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${fixture.section}`);
        I.waitForEnabled('#branch-switcher', 30);
        I.seeElementInDOM('#branch-switcher[aria-label*="Hlavná verzia"]');
        DT.waitForLoader();
        I.waitForElement('#pills-trash-tab.active', 20);
        I.waitForVisible('.tree-col .dt-header-row .buttons-recover', 20);
        I.click('.tree-col .dt-header-row .buttons-recover');
        I.waitForVisible('button[id^="confirmationYes"]', 10);
        I.see('Obnovenie priečinka sa týka aj všetkých pod-priečinkov');
        I.click('button[id^="confirmationYes"]');
        I.waitForText('Priečinok bol úspešne obnovený', 30);
        I.waitForInvisible('.tree-col .buttons-recover.processing', 30);
        DT.waitForLoader();
        const after = await trashDetails(I, fixture);
        I.assertEqual(after.section.groupId, Number(fixture.section));
        I.assertEqual(after.section.parentGroupId, Number(fixture.root));
        I.assertEqual(after.nested.groupId, Number(fixture.nested));
        I.assertEqual(after.nested.parentGroupId, Number(fixture.section));
        I.assertEqual(after.page.docId, Number(fixture.page));
        I.assertEqual(after.page.groupId, Number(fixture.nested));
        I.assertTrue(after.page.available);
        I.assertEqual(after.page.title, before.page.title);
        I.assertEqual(after.page.data, before.page.data);
        I.assertEqual(after.page.authorId, before.page.authorId);
        I.assertEqual(after.page.dateCreated, before.page.dateCreated);
        save('browser-subtree-recovery', {fixture, before, after, historyDisabledDuringRecovery: true});
        I.amOnPage(`/showdoc.do?docid=${fixture.page}`);
        I.waitForText(before.page.title, 30, 'h1');
        I.saveScreenshot('branch-p06-subtree-restored.png');
        Document.setConfigValue('editorDisableHistory', 'false', true);
    });

    Scenario('P06 a persisted partial failure shows completed and pending items and resumes without rewriting a completed page', async ({ I }) => {
        const fixture = read(path.join(fixtures, 'webjet-p06-partial.properties'));
        if (!fixture.groupId) fixture.groupId = fixture.root;
        const before = await report(I, fixture);
        I.assertEqual(before.state, 'MERGE_FAILED', 'Prepare a fresh retained partial fixture before this scenario.');
        const completed = before.items.filter(item => item.applyState === 'DONE');
        const errors = before.items.filter(item => item.applyState === 'ERROR' || item.error);
        const pending = before.items.length - completed.length - errors.length;
        I.assertTrue(completed.length > 0);
        I.assertTrue(pending > 0);
        const first = completed.find(item => item.type === 'DOCUMENT');
        I.assertTrue(Boolean(first), 'The persisted failure must follow at least one completed document write.');
        const firstBefore = await pageDetails(I, first.objectKey);
        const compareFixture = {...fixture, pageId: first.objectKey};
        await openComparison(I, compareFixture);
        I.see('Publikovanie zlyhalo', '#branch-merge-title');
        I.see(`Dokončené: ${completed.length} z ${before.items.length} · chyby: ${errors.length} · zostáva: ${pending}`, '#branch-merge-progress');
        I.see('Už dokončené zmeny sú verejné.', '#branch-merge-progress');
        I.dontSeeElement(`${detail} [data-branch-edit]`);
        const writtenError = errors.find(item => ['DATA', 'REFERENCES', 'TRASH_WAIT', 'TRASH_ROOT', 'EFFECTS', 'SQL_SEARCH'].includes(item.applyPhase));
        I.assertTrue(Boolean(writtenError), 'The prepared failure must identify its already-written content phase.');
        const errorRow = `${dialog} tr[data-branch-type="${writtenError.type}"][data-branch-key="${writtenError.objectKey}"]`;
        closeComparison(I);
        I.clickCss('label[for="branch-merge-problems"]');
        I.see('Obsah zapísaný, chyba dokončenia', errorRow);
        I.click(locate(errorRow).find('button'));
        I.waitForVisible(detail, 10);
        I.see(writtenError.applyPhase === 'TRASH_WAIT' ? 'Stránka je už nedostupná.' : 'Obsah tejto položky už môže byť verejný.', detail);
        I.scrollTo('#branch-merge-progress');
        I.saveScreenshot('branch-p06-partial-failure.png');
        closeComparison(I);
        I.clickCss('#datatableFieldDTE_Field_changes_wrapper [data-dtbtn="reload"]');
        I.waitForInvisible(busy, 30);
        I.waitForEnabled('#branch-merge-publish', 30);
        I.click('#branch-merge-publish');
        I.waitForVisible('#branch-merge-confirmation', 10);
        I.see('Znova overiť a pokračovať', '#branch-merge-confirmation');
        I.click('#branch-merge-confirm');
        I.waitForText('Publikovaná', 90, '#branch-merge-title');
        I.waitForText('Publikovanie je dokončené.', 30, '#branch-merge-progress');
        const after = await report(I, fixture);
        I.assertEqual(after.state, 'MERGED');
        I.assertTrue(after.items.every(item => item.applyState === 'DONE'));
        const firstAfter = await pageDetails(I, first.objectKey);
        I.assertDeepEqual(firstAfter, firstBefore, 'Resume must preserve the already-published document, author and SAVE_DATE.');
        for (const old of completed) {
            const current = after.items.find(item => item.type === old.type && item.objectKey === old.objectKey);
            I.assertEqual(current.applyState, 'DONE');
            const expectedPhase = old.type === 'DOCUMENT' && old.applyPhase === 'EFFECTS' ? 'INDEXED' : old.applyPhase;
            I.assertEqual(current.applyPhase, expectedPhase);
        }
        save('browser-partial-resume', {fixture, before, firstBefore, after, firstAfter});
        I.scrollTo('#branch-merge-progress');
        I.saveScreenshot('branch-p06-resumed.png');
    });

    Scenario('P06 comparison, original binaries and publishing require an authenticated administrator', async ({ I }) => {
        const fixture = retain();
        I.amOnPage('/logoff.do?forward=/admin/logon/');
        const denied = await I.executeScript(async f => {
            const detail = await fetch(`/admin/rest/branches/${f.branchId}/progress`);
            const file = await fetch(`/admin/rest/branches/${f.branchId}/file-version?path=${encodeURIComponent(f.file)}&version=BASE`);
            const publish = await fetch(`/admin/rest/branches/${f.branchId}/merge`, {method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify({expectedRevision: 0, preparationHash: 'unauthorized-autotest'})});
            return {detail: detail.status, file: file.status, publish: publish.status};
        }, fixture);
        I.assertEqual(denied.detail, 403);
        I.assertEqual(denied.file, 403);
        I.assertEqual(denied.publish, 403);
        save('browser-auth-boundary', denied);
    });
}

if (process.env.WEBJET_R9_FIXTURES) {
    const assert = require('node:assert/strict');
    const fs = require('node:fs');
    const path = require('node:path');
    const picker = require('../../helpers/branch-picker');
    const dir = process.env.WEBJET_R9_FIXTURES;
    const f = JSON.parse(fs.readFileSync(path.join(dir, 'section.json'), 'utf8'));
    const credentials = Object.fromEntries(fs.readFileSync(path.join(dir, 'login.properties'), 'utf8').trim()
        .split(/\r?\n/).map(line => [line.slice(0, line.indexOf('=')), line.slice(line.indexOf('=') + 1)]));
    if (process.env.CODECEPT_URL !== 'http://iwcm.interway.sk:8086') throw new Error('R9 requires the isolated local CMS.');
    const pages = '/admin/v9/webpages/web-pages-list/';
    const title = 'Autotest aktualita';
    const body = 'Autotest R9 obsah pripravovanej stránky';
    const target = f.home + 'podpora/servis/autotest-aktualita.html';
    const preview = '/admin/webpages/branch-preview/' + f.branch;

    function login(I) {
        I.amOnPage('/logoff.do?forward=/admin/logon/');
        I.wjSetDefaultWindowSize();
        I.fillField('username', credentials.login);
        I.fillField('password', secret(credentials.password));
        I.click('Prihlásiť sa');
        I.waitForVisible('button.js-profile-toggler', 30);
    }

    async function preparePage(I, DT, DTE) {
        I.amOnPage(pages + '?groupid=' + f.section);
        picker.select(I, f.branch);
        I.waitForVisible('#branch-active-label', 20);
        I.amOnPage(pages + '?groupid=' + f.section);
        I.waitForText('Reklamácie', 20, '#datatableInit tbody');
        DT.waitForLoader();
        I.click(DT.btn.tree_edit_button);
        DTE.waitForEditor('groups-datatable');
        I.click('#editorAppDTE_Field_editorFields-parentGroupDetails .btn-webjet-jstree-item-edit');
        const tree = 'webjet-dte-jstree .open-custom-modal';
        const destination = tree + ' [id="' + f.support + '"] > .jstree-anchor';
        if (!await I.grabNumberOfVisibleElements(destination)) I.click(tree + ' [id="' + f.root + '"] > .jstree-ocl');
        I.click(destination);
        DTE.save('groups-datatable', true);

        I.amOnPage(pages + '?groupid=' + f.section);
        DT.waitForLoader();
        DT.clickAddButton();
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-content-tab');
        await DTE.fillCkeditor('<p id="r9-content">' + body + '</p>');
        I.clickCss('#pills-dt-datatableInit-perex-tab');
        I.fillField('#DTE_Field_htmlData', 'Autotest R9 perex');
        I.checkOption('.DTE_Field_Name_perexGroups input[value="' + f.perex + '"]');
        I.clickCss('#pills-dt-datatableInit-basic-tab');
        I.fillField('#DTE_Field_title', title);
        I.fillField('#DTE_Field_navbar', title);
        I.checkOption('#DTE_Field_available_0');
        I.clickCss('#pills-dt-datatableInit-menu-tab');
        I.dtEditorSelectOption('showInMenu', 'Zobraziť');
        DTE.save('datatableInit', true);
        I.waitForText(title, 20, '#datatableInit tbody');
    }

    async function openFromHome(I, prefix) {
        const links = {};
        for (const selector of ['#r7-menu', '#r9-news']) {
            I.amOnPage(prefix + f.home);
            const link = locate(selector + ' a').withText(title);
            I.waitForVisible(link, 20);
            const href = await I.grabAttributeFrom(link, 'href');
            assert.equal(new URL(href, process.env.CODECEPT_URL).pathname, prefix + target);
            if (selector === '#r7-menu') {
                const subtree = locate('#r7-menu li').withDescendant(locate('a').withText('Podpora'))
                    .find('li').withDescendant(locate('a').withText('Servis')).find('li a').withText(title);
                I.seeElement(subtree);
            } else {
                assert.equal(await I.grabNumberOfVisibleElements('#r9-news li'), 1);
                assert.equal(await I.grabAttributeFrom('#r9-pages', 'data-count'), '2');
            }
            I.click(link);
            I.seeCurrentUrlEquals(prefix + target);
            I.seeTextEquals(body, '#r9-content');
            links[selector] = await I.grabHTMLFrom('#r9-content');
        }
        assert.equal(links['#r7-menu'], links['#r9-news']);
        I.amOnPage(prefix + f.home);
        const menu = await I.grabAttributeFromAll('#r7-menu a', 'href');
        const menuLabels = await I.grabTextFromAll('#r7-menu a');
        I.click(locate('#r9-pages a').withText('2'));
        I.seeInCurrentUrl('page=2');
        I.seeTextEquals('Reklamácie', '#r9-news');
        assert.equal(await I.grabNumberOfVisibleElements('#r9-news li'), 1);
        const second = await I.grabAttributeFrom('#r9-news a', 'href');
        assert.equal(new URL(second, process.env.CODECEPT_URL).pathname, prefix + f.home + 'podpora/servis/reklamacie.html');
        return {content: links['#r9-news'], menuLabels, menu: menu.map(url => url.replace(prefix + f.home, f.home))};
    }

    Scenario('R9 opens the same new page from Menu and filtered News before and after publishing', async ({ I, DT, DTE, Document }) => {
        login(I);
        await preparePage(I, DT, DTE);
        I.amOnPage('/logoff.do?forward=' + f.home);
        I.amOnPage(f.home);
        I.seeTextEquals('Reklamácie', '#r9-news');
        I.dontSee(title, '#r7-menu');
        assert.equal(await I.grabAttributeFrom('#r9-pages', 'data-count'), '1');
        for (const selector of ['#r7-menu', '#r9-news']) {
            I.click(locate(selector + ' a').withText('Reklamácie'));
            I.seeCurrentUrlEquals(f.home + 'sluzby/servis/reklamacie.html');
            I.see('Telefón pre reklamácie');
            I.amOnPage(f.home);
        }
        assert.equal(await I.executeScript(async url => (await fetch(url)).status, target), 404);

        login(I);
        const before = await openFromHome(I, preview);
        I.amOnPage(pages + '?groupid=' + f.section + '#branchCompare=' + f.branch);
        I.waitForEnabled('#branch-merge-publish', 30);
        I.click('#branch-merge-publish');
        I.click('#branch-merge-confirm');
        I.waitForText('Publikovaná', 90, '#branch-merge-title');
        I.amOnPage('/logoff.do?forward=' + f.home);
        assert.deepEqual(await openFromHome(I, ''), before);

        login(I);
        Document.setConfigValue('branchesEnabled', 'false', true);
        try {
            I.amOnPage(pages);
            I.waitForVisible('button.js-profile-toggler', 30);
            I.dontSeeElement('#branch-switcher');
            assert.equal(await I.executeScript(async url => (await fetch(url)).status, preview + f.home), 404);
            I.amOnPage('/logoff.do?forward=' + f.home);
            assert.deepEqual(await openFromHome(I, ''), before);
        } finally {
            login(I);
            Document.setConfigValue('branchesEnabled', 'true', true);
        }
    });
}
