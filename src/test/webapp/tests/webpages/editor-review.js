Feature('webpages.editor-review');

Before(({ login }) => {
    login('admin');
});

Scenario('Review checks unsaved HTML in an isolated frame and leaves the editor unchanged', async ({ I, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=25');
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    await DTE.fillCkeditor('<h1>Review autotest</h1><p><img src="/admin/v9/dist/images/favicon-cms.ico"></p>');
    const original = await I.executeScript(() => window.ckEditorInstance.getData());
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

Scenario('Review and optional fields scroll independently', async ({ I, DTE }) => {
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
