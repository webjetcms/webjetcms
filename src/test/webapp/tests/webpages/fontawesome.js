Feature('webpages.fontawesome');

Before(({ login }) => {
    login('admin');
});

const defaultEditorFontAwesomeCustomIcons = 'fa-wand-magic-sparkles:Super Magic Wand\nfa-wheelchair-move:Wheelchair Move';
const defaultEditorFontAwesomeCssPath = '/templates/aceintegration/jet/assets/fontawesome/css/fontawesome.css\n/templates/aceintegration/jet/assets/fontawesome/css/solid.css';

function navigateToEditor(I, DTE) {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=21');
    DTE.waitForLoader();
    I.waitForElement(".cke_wysiwyg_frame.cke_reset");
    I.waitForElement(".cke_button__image");
    I.wait(0.3);
}

function openFontAwesomeDialog(I) {
    I.clickCss('.cke_button.cke_button__fontawesome');
    I.waitForVisible('.cke_fontawesome_dialog', 10);
    return I.executeScript(() => '#' + CKEDITOR.dialog.getCurrent().getContentElement('insertFontawesome', 'fontawesomeSearch').getInputElement().getId());
}

Scenario('Verify absence of FontAwesome button when no editorFontAwesomeCssPath is set', ({ I, DTE, Document }) => {
    Document.setConfigValue('editorFontAwesomeCssPath', '');
    navigateToEditor(I, DTE);
    I.dontSeeElement('.cke_button.cke_button__fontawesome');
});

Scenario('Validate FontAwesome dialog and screenshot comparison for taxi icon', async ({ I, DTE, Document }) => {
    Document.setConfigValue('editorFontAwesomeCssPath', defaultEditorFontAwesomeCssPath);
    Document.setConfigValue('editorFontAwesomeCustomIcons', '');
    navigateToEditor(I, DTE);
    const searchInput = await openFontAwesomeDialog(I);
    I.fillField(searchInput, 'Super Magic Wand');
    I.dontSeeElement('.fontawesomeIconsSelector button:not([hidden]) > .fa-wand-magic-sparkles');
    I.fillField(searchInput, 'taxi');
    await Document.compareScreenshotElement('.fontawesomeIconsSelector button:not([hidden]) > .fa-taxi', 'fontawesome-taxi.png', null, null, 12);
});

Scenario('Verify FontAwesome dialog and icon presence when defaultEditorFontAwesomeCustomIcons is set', async ({ I, DTE, Document }) => {
    Document.setConfigValue('editorFontAwesomeCustomIcons', defaultEditorFontAwesomeCustomIcons);
    navigateToEditor(I, DTE);
    const searchInput = await openFontAwesomeDialog(I);
    I.fillField(searchInput, 'Super Magic Wand');
    I.seeElement('.fontawesomeIconsSelector button:not([hidden]) > .fa-wand-magic-sparkles');
});
