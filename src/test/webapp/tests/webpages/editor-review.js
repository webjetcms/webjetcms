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
