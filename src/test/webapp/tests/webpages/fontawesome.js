Feature('webpages.fontawesome').tag('@singlethread');

Before(({ login }) => {
    login('admin');
});

const defaultEditorFontAwesomeCustomIcons = 'fa-wand-magic-sparkles:Super Magic Wand\nfa-wheelchair-move:Wheelchair Move';
const defaultEditorFontAwesomeCssPath = '/templates/aceintegration/jet/assets/fontawesome/css/fontawesome.css\n/templates/aceintegration/jet/assets/fontawesome/css/solid.css';

function configureFontAwesome(Document, { cssPath = defaultEditorFontAwesomeCssPath, customIcons = defaultEditorFontAwesomeCustomIcons } = {}) {
    // The SVG picker takes the same toolbar slot as Font Awesome.
    Document.setConfigValue('ckeditor_svgIcon_path', '', true);
    Document.setConfigValue('editorFontAwesomeCssPath', cssPath, true);
    Document.setConfigValue('editorFontAwesomeCustomIcons', customIcons, true);
}

function navigateToEditor(I, DTE) {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=21');
    DTE.waitForCkeditor();
    I.waitForElement(".cke_wysiwyg_frame.cke_reset");
    I.waitForElement(".cke_button__image");
}

function openFontAwesomeDialog(I) {
    I.clickCss('.cke_button.cke_button__fontawesome');
    I.waitForVisible('.cke_fontawesome_dialog', 10);
    return I.executeScript(() => '#' + CKEDITOR.dialog.getCurrent().getContentElement('insertFontawesome', 'fontawesomeSearch').getInputElement().getId());
}

Scenario('Verify absence of FontAwesome button when no editorFontAwesomeCssPath is set', ({ I, DTE, Document }) => {
    configureFontAwesome(Document, { cssPath: '' });
    navigateToEditor(I, DTE);
    I.dontSeeElement('.cke_button.cke_button__fontawesome');
});

Scenario('Validate FontAwesome dialog and screenshot comparison for taxi icon', async ({ I, DTE, Document }) => {
    configureFontAwesome(Document, { customIcons: '' });
    navigateToEditor(I, DTE);
    const searchInput = await openFontAwesomeDialog(I);
    I.fillField(searchInput, 'Super Magic Wand');
    I.dontSeeElement('.fontawesomeIconsSelector button:not([hidden]) > .fa-wand-magic-sparkles');
    I.fillField(searchInput, 'taxi');
    const taxiIcon = '.fontawesomeIconsSelector button:not([hidden]) > .fa-taxi';
    I.waitForVisible(taxiIcon, 10);
    await Document.compareScreenshotElement(taxiIcon, 'fontawesome-taxi.png', null, null, 12);
});

Scenario('Verify FontAwesome dialog and icon presence when defaultEditorFontAwesomeCustomIcons is set', async ({ I, DTE, Document }) => {
    configureFontAwesome(Document);
    navigateToEditor(I, DTE);
    const searchInput = await openFontAwesomeDialog(I);
    I.fillField(searchInput, 'Super Magic Wand');
    I.seeElement('.fontawesomeIconsSelector button:not([hidden]) > .fa-wand-magic-sparkles');
});

Scenario('Replacing a short icon name preserves the family and page styles', async ({ I, DTE, Document }) => {
    configureFontAwesome(Document);
    navigateToEditor(I, DTE);
    const original = await I.executeScript(() => ckEditorInstance.getData());
    await DTE.fillCkeditor('<p><i class="fas fa-car fa-fw autotest" style="font-size:1.5em;margin-left:4px"></i></p>');
    I.executeScript(() => {
        const editor = window.ckEditorInstance;
        editor.widgets.getByElement(editor.document.findOne('i.autotest')).edit();
    });
    I.waitForVisible('.cke_fontawesome_dialog', 10);
    I.click('.fontawesomeIconsSelector button[title="taxi"]');
    I.click('.cke_fontawesome_dialog .cke_dialog_ui_button_ok');
    I.waitForInvisible('.cke_fontawesome_dialog');
    I.assertDeepEqual(await I.executeScript(() => {
        const icon = new DOMParser().parseFromString(ckEditorInstance.getData(), 'text/html').querySelector('i.autotest');
        return [icon.className.split(/\s+/).sort(), icon.style.fontSize, icon.style.marginLeft];
    }), [['autotest', 'fa-fw', 'fa-taxi', 'fas'], '1.5em', '4px']);
    await DTE.fillCkeditor(original);
    DTE.cancel();
});

Scenario('Restore FontAwesome test defaults', ({ Document }) => {
    configureFontAwesome(Document);
});
