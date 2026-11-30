Feature('webpages.branch-folder-path').tag('@singlethread');

const branchPicker = require('../../helpers/branch-picker');

if (process.env.WEBJET_R4_FIXTURE) {
    const fixture = JSON.parse(require('fs').readFileSync(process.env.WEBJET_R4_FIXTURE, 'utf8'));
    const pages = '/admin/v9/webpages/web-pages-list/';
    const folder = pages + '?groupid=' + fixture.group;
    const priceUrl = '/akcia/cennik.html';
    const title = 'autotest R4 Letný cenník';
    const marker = 'autotest R4 ponukacennik';

    Before(({ login }) => login('admin'));

    async function selectBranch(I, Document, id) {
        I.amOnPage(pages);
        if (await I.grabValueFrom('select.domain-toggler-select') !== fixture.domain) {
            Document.switchDomain(fixture.domain);
        }
        branchPicker.select(I, id);
        if (id) I.waitForVisible('#branch-active-label', 20);
        else I.waitForVisible('#branch-switcher[aria-label*="Hlavná verzia"]', 20);
    }

    function publish(I, id) {
        I.amOnPage(pages + '#branchCompare=' + id);
        I.waitForEnabled('#branch-merge-publish', 30);
        I.click('#branch-merge-publish');
        I.waitForVisible('#branch-merge-confirmation', 10);
        I.click('#branch-merge-confirm');
        I.waitForText('Publikovaná', 90, '#branch-merge-title');
    }

    function findPriceList(I) {
        I.amOnPage(fixture.search + '?words=ponukacennik');
        I.waitForVisible(locate('.search a').withText(title), 20);
        I.click(locate('.search a').withText(title));
        I.seeInCurrentUrl(priceUrl);
        I.waitForText(marker, 15);
    }

    function checkPaths(I, prefix, folderName, inheritedUrl) {
        I.amOnPage(prefix + priceUrl);
        I.waitForText(marker, 15);
        I.seeTextEquals('/Produkty/' + folderName, '#folder-path');
        I.amOnPage(prefix + inheritedUrl);
        I.waitForText('autotest R4 zdedená adresa', 15);
        I.seeTextEquals('/Produkty/' + folderName, '#folder-path');
    }

    Scenario('A folder-scoped search keeps the price list after a title edit and a folder rename', async ({ I, DT, DTE, Document }) => {
        await selectBranch(I, Document, 0);
        I.amOnPage(folder);
        DT.waitForLoader();
        DT.clickAddButton();
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-content-tab');
        await DTE.fillCkeditor('<p>' + marker + '</p>');
        I.clickCss('#pills-dt-datatableInit-basic-tab');
        I.fillField('#DTE_Field_title', 'autotest R4 Cenník');
        I.clickCss('#DTE_Field_navbar');
        I.fillField('#DTE_Field_navbar', 'Cenník');
        I.uncheckOption('#DTE_Field_generateUrlFromTitle_0');
        I.uncheckOption('#DTE_Field_urlInheritGroup_0');
        DTE.fillField('virtualPath', priceUrl);
        I.checkOption('#DTE_Field_available_0');
        I.checkOption('#DTE_Field_searchable_0');
        DTE.save('datatableInit', true);
        I.waitForText('autotest R4 Cenník', 20, '#datatableInit tbody');

        await selectBranch(I, Document, fixture.titleBranch);
        I.amOnPage(folder);
        I.click('autotest R4 Cenník', '#datatableInit tbody');
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-basic-tab');
        I.fillField('#DTE_Field_title', title);
        DTE.save('datatableInit', true);
        I.amOnPage('/admin/webpages/branch-preview/' + fixture.titleBranch + priceUrl);
        I.waitForText(marker, 15);
        I.seeTextEquals('/Produkty/Letná ponuka', '#folder-path');
        publish(I, fixture.titleBranch);
        findPriceList(I);

        await selectBranch(I, Document, fixture.folderBranch);
        I.amOnPage(folder);
        DT.waitForLoader();
        I.click(DT.btn.tree_edit_button);
        DTE.waitForEditor('groups-datatable');
        I.fillField('#DTE_Field_groupName', 'Jesenná ponuka');
        I.fillField('#DTE_Field_urlDirName', 'jesen');
        DTE.save('groups-datatable', true);
        checkPaths(I, '/admin/webpages/branch-preview/' + fixture.folderBranch, 'Jesenná ponuka', '/produkty/jesen/podmienky.html');
        checkPaths(I, '', 'Letná ponuka', '/produkty/leto/podmienky.html');
        publish(I, fixture.folderBranch);
        checkPaths(I, '', 'Jesenná ponuka', '/produkty/jesen/podmienky.html');
        findPriceList(I);
    });
}
