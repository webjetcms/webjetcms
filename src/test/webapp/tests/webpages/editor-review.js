Feature('webpages.editor-review');

Before(({ login }) => {
    login('admin');
});

Scenario('Review checks unsaved HTML in an isolated frame and leaves the editor unchanged', async ({ I, DTE, Document }) => {
    // The test writes to CKEditor, which is hidden when the page opens in Page Builder.
    Document.setEditorMode('standard');
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=25');
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    await DTE.fillCkeditor('<h1>Review autotest</h1>\n<p><img src="/admin/v9/dist/images/favicon-cms.ico"></p>\n<p><a href="#">Review link autotest</a></p>');
    const original = await I.executeScript(() => window.ckEditorInstance.getData());
    const lineOf = tag => original.split(/\r\n?|\n/).findIndex(line => line.includes(tag)) + 1;
    // The frame is discarded immediately after the scan, so record its sandbox while it is attached.
    I.executeScript(() => {
        const observer = new MutationObserver(() => {
            const frame = document.querySelector('.wj-editor-review-frame');
            if (!frame) return;
            window.reviewSandbox = frame.getAttribute('sandbox');
            observer.disconnect();
        });
        observer.observe(document.body, { childList: true });
    });
    I.clickCss('.wj-editor-review-toggle');
    I.waitForVisible('.wj-editor-review__snippet', 35);
    I.assertEqual(await I.executeScript(() => window.reviewSandbox), 'allow-same-origin');
    I.dontSeeElement('.wj-editor-review__failure');
    I.see('Obrázok nemá textovú alternatívu', '.wj-editor-review');
    const imageRule = locate('.wj-editor-review__finding').withText('Obrázok nemá textovú alternatívu');
    I.click(imageRule.find('summary'));
    const image = locate('.wj-editor-review__target').withText('favicon-cms.ico').inside(imageRule);
    I.see('HTML obsahu · riadok ' + lineOf('<img '), image);
    I.see('<img ', image.find('code'));
    const viewer = 'dialog.wj-editor-review__source';
    I.click(image.find('.wj-editor-review__location'));
    I.waitForVisible(viewer + ' mark', 5);
    I.see('favicon-cms.ico', viewer + ' mark');
    I.see('Review link autotest', viewer);
    I.dontSee('data-wj-review-node', viewer);
    I.pressKey('Escape');
    I.waitForInvisible(viewer, 5);
    I.seeElement('.wj-editor-review__location:focus');
    const link = locate('.wj-editor-review__target').withText('Review link autotest');
    I.see('HTML obsahu · riadok ' + lineOf('<a '), link);
    I.see('href="#"', link.find('code'));
    I.see('Ukázať v obsahu', link);
    I.click(link.find('.wj-editor-review__location'));
    I.waitForVisible(viewer + ' mark', 5);
    I.see('href="#"', viewer + ' mark');
    const position = await I.executeScript(() => {
        const code = document.querySelector('.wj-editor-review__source-code');
        const mark = code.querySelector('mark');
        const bounds = mark.getBoundingClientRect();
        const panel = code.getBoundingClientRect();
        return { visible: bounds.top >= panel.top && bounds.bottom <= panel.bottom, line: mark.parentElement.dataset.line };
    });
    I.assertTrue(position.visible, 'The opening tag must be scrolled into view');
    I.see('HTML náhľadu · riadok ' + position.line, viewer + ' h2');
    I.clickCss(viewer + ' button');
    I.waitForInvisible(viewer, 5);
    I.seeElement('.wj-editor-review__location:focus');
    I.dontSee('data-wj-review-node', '.wj-editor-review');
    I.dontSeeElementInDOM('.wj-editor-review-frame');
    I.assertEqual(await I.executeScript(() => window.ckEditorInstance.getData()), original);
    I.fillField('.wj-editor-review input', 'Review autotest');
    I.seeElement('.wj-editor-review.is-stale');
    I.pressKey('Enter');
    I.waitForInvisible('.wj-editor-review.is-stale', 35);
    I.dontSeeElement('.wj-editor-review__failure');
    I.pressKey('Escape');
    I.seeElement('.wj-editor-review-toggle:focus');
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('Review and optional fields scroll independently', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.clickCss('.wj-editor-review-toggle');
    I.waitForVisible('.wj-editor-review__snippet', 35);
    I.clickCss('#pills-dt-datatableInit-fields-tab');
    I.waitForVisible('#datatableInit_modal .DTE_Field_Name_fieldT');

    const result = await I.executeScript(() => {
        const modal = document.getElementById('datatableInit_modal');
        const panel = modal.querySelector('.wj-editor-review');
        const lastField = modal.querySelector('.DTE_Field_Name_fieldT');
        const initialTop = lastField.getBoundingClientRect().top;
        lastField.scrollIntoView({ block: 'end', behavior: 'instant' });
        const fieldTop = lastField.getBoundingClientRect().top;
        const { top, bottom } = panel.getBoundingClientRect();
        const panelAtStart = panel.scrollTop === 0;
        panel.scrollTop = panel.scrollHeight;
        return {
            formScrolled: fieldTop < initialTop,
            panelVisible: Math.abs(top - modal.querySelector('.modal-header').getBoundingClientRect().bottom) < 1 &&
                Math.abs(bottom - modal.querySelector('.modal-footer').getBoundingClientRect().top) < 1,
            panelScrolled: panelAtStart && panel.scrollTop > 0,
            fieldStayed: lastField.getBoundingClientRect().top === fieldTop
        };
    });
    I.assertTrue(result.formScrolled, 'The last optional field must require scrolling');
    I.assertTrue(result.panelVisible, 'Review must stay between the modal header and footer');
    I.assertTrue(result.panelScrolled, 'Review must scroll independently from its starting position');
    I.assertTrue(result.fieldStayed, 'Scrolling review must keep the last field in place');
    DTE.cancel();
});
