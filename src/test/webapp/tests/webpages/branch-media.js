Feature('webpages.branch-media').tag('@singlethread');

const branchPicker = require('../../helpers/branch-picker');
const fixturePath = process.env.WEBJET_R2_FIXTURE;

if (fixturePath) {
    const fixture = JSON.parse(require('fs').readFileSync(fixturePath, 'utf8'));
    const pages = '/admin/v9/webpages/web-pages-list/';
    const table = 'datatableFieldDTE_Field_editorFields-media';
    const tableSelector = '#' + table;
    const summer = 'Letný cenník';
    const terms = 'Reklamačný poriadok';
    const extra = 'Príloha cez kópiu';

    Before(({ login }) => login('admin'));

    async function selectVersion(I, Document, branchId) {
        I.amOnPage(pages);
        if (await I.grabValueFrom('select.domain-toggler-select') !== fixture.domain) {
            Document.switchDomain(fixture.domain);
            I.waitForElement(`select.domain-toggler-select option[value="${fixture.domain}"]:checked`, 20);
        }
        branchPicker.select(I, branchId);
        if (branchId) I.waitForVisible('#branch-active-label', 20);
        else I.waitForVisible('#branch-switcher[aria-label*="Hlavná verzia"]', 20);
    }

    function openMedia(I, DT, DTE, pageId) {
        I.amOnPage(pages + '?docid=' + pageId);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-media-tab');
        I.waitForVisible(tableSelector + '_wrapper', 20);
        DT.waitForLoader(table);
    }

    function edit(I, DTE, from, to) {
        I.click(locate(tableSelector + " td.dt-row-edit a").withText(from));
        DTE.waitForEditor(table);
        I.fillField('#DTE_Field_mediaTitleSk', to);
        DTE.save(table);
        I.waitForText(to, 20, tableSelector);
    }

    function add(I, DTE, title, order) {
        I.clickCss(tableSelector + '_wrapper button.buttons-create');
        DTE.waitForEditor(table);
        I.fillField('#DTE_Field_mediaTitleSk', title);
        I.fillField('#DTE_Field_mediaLink', 'https://example.invalid/autotest-r2-' + order + '.pdf');
        I.fillField('#DTE_Field_mediaSortOrder', String(order));
        I.checkOption(`${tableSelector}_modal input[type=checkbox][value="${fixture.category}"]`);
        DTE.save(table);
        I.waitForText(title, 20, tableSelector);
    }

    function checkBothPages(I, prefix) {
        for (const path of [fixture.originalPath, fixture.copyPath]) {
            I.amOnPage(prefix + path);
            I.seeInCurrentUrl(path);
            for (const title of [summer, terms, extra]) I.waitForVisible(locate('li a').withText(title), 15);
            I.dontSeeElement(locate('li a').withTextEquals('Cenník'));
        }
    }

    Scenario('Independent changes on a multigroup page appear in preview and after publication', async ({ I, DT, DTE, Document }) => {
        await selectVersion(I, Document, fixture.publishBranch);
        openMedia(I, DT, DTE, fixture.copy);
        edit(I, DTE, 'Cenník', summer);
        add(I, DTE, 'autotest R2 dočasná príloha', 20);
        const temporary = locate(tableSelector + ' tbody tr').withText('autotest R2 dočasná príloha');
        I.click(temporary.find('td.dt-select-td'));
        I.clickCss(tableSelector + '_wrapper button.buttons-remove');
        DTE.waitForEditor(table);
        DTE.save(table);
        I.waitForInvisible(temporary, 20);
        add(I, DTE, extra, 25);
        DTE.cancel();

        openMedia(I, DT, DTE, fixture.original);
        I.click(extra, tableSelector);
        DTE.waitForEditor(table);
        I.seeInField('#DTE_Field_mediaSortOrder', '25');
        I.seeCheckboxIsChecked(`${tableSelector}_modal input[type=checkbox][value="${fixture.category}"]`);
        DTE.cancel(table, true);
        DTE.cancel();

        await selectVersion(I, Document, 0);
        openMedia(I, DT, DTE, fixture.original);
        I.waitForText('Cenník', 20, tableSelector);
        I.dontSee(summer, tableSelector);
        add(I, DTE, terms, 30);
        DTE.save();
        checkBothPages(I, '/admin/webpages/branch-preview/' + fixture.publishBranch);

        I.amOnPage(pages + '#branchCompare=' + fixture.publishBranch);
        I.waitForEnabled('#branch-merge-publish', 20);
        I.click('#branch-merge-publish');
        I.waitForVisible('#branch-merge-confirmation', 10);
        I.see('2 polož', '#branch-merge-confirmation-note');
        I.click('#branch-merge-confirm');
        I.waitForText('Publikovaná', 90, '#branch-merge-title');
        checkBothPages(I, '');
    });

    Scenario('Conflicting changes to the same media require a publication decision', async ({ I, DT, DTE, Document }) => {
        await selectVersion(I, Document, fixture.conflictBranch);
        openMedia(I, DT, DTE, fixture.copy);
        const titleLink = `${tableSelector} tbody tr[id="${fixture.media}"] td.dt-row-edit a`;
        I.waitForVisible(titleLink, 20);
        const originalTitle = (await I.grabTextFrom(titleLink)).trim();
        edit(I, DTE, originalTitle, 'Cenník WORK');
        DTE.cancel();
        await selectVersion(I, Document, 0);
        openMedia(I, DT, DTE, fixture.original);
        edit(I, DTE, originalTitle, 'Cenník MAIN');
        DTE.save();

        I.amOnPage(pages + '#branchCompare=' + fixture.conflictBranch);
        const compare = `#branchesDataTable_modal [data-branch-compare="${fixture.media}"]`;
        I.waitForVisible(compare, 20);
        I.seeElement('#branch-merge-publish:disabled');
        I.click(compare);
        I.waitForText(originalTitle, 10, '[data-branch-version="BASE"]');
        I.see('Cenník MAIN', '[data-branch-version="LIVE"]');
        I.see('Cenník WORK', '[data-branch-version="WORK"]');
    });
}
