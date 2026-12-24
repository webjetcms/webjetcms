Feature('admin.elfinder-upload-types').tag('@singlethread');

let folderName;
let originalAllowAllFiles;
const allowAllFilesKey = 'editorImageDialogAllowAllFiles';
const pdfName = 'archive_replace.pdf';
const imageName = 'mxjfiles-watermelon-23023.png';
const { fileSelector } = require('../../helpers/elfinder');

Before(({ login }) => {
    login('admin');
});

function openLinkDialog(I, DTE) {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=16');
    DTE.waitForEditor();
    I.clickCss('#trEditor');
    I.clickCss('.cke_button_icon.cke_button__link_icon');
    I.waitForText('Informácie o odkaze', 10);
    I.switchTo('#wjLinkIframe');
    I.waitForElement('#finder .elfinder-navbar', 20);
    I.waitForText('Médiá tejto stránky/Súbory', 20, '.elfinder-path');
}

function attachUpload(I, fixture, accept) {
    I.clickCss('.elfinder-button-icon-upload');
    I.waitForElement('.elfinder-dialog input[type=file]:not([directory])', 10);
    if (accept !== undefined) I.seeElementInDOM(`.elfinder-dialog input[type=file]:not([directory])[accept="${accept}"]`);
    I.attachFile('.elfinder-dialog input[type=file]:not([directory])', fixture);
}

function openImageDialogFiles(I, DTE) {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=16');
    DTE.waitForEditor();
    I.clickCss('#trEditor');
    I.clickCss('.cke_button_icon.cke_button__image_icon');
    I.waitForText('Vlastnosti obrázka', 10);
    I.switchTo('#wjImageIframeElement');
    I.waitForElement('#finder .elfinder-navbar', 20);
    I.waitForText('Médiá tejto stránky/Obrázky', 20, '.elfinder-path');
    // The picker finishes opening the default folder asynchronously after showing its path.
    I.waitForURL('**/webpages/web-pages-list/**', { waitUntil: 'networkidle' });
    I.seeNumberOfElements('#finder .elfinder-navbar-wrapper-root', 2);
    I.click(locate('.elfinder-navbar-dir').withText('Súbory').first().find('.elfinder-navbar-icon'));
    I.waitForText('Médiá tejto stránky/Súbory', 15, '.elfinder-path');
}

Scenario('image dialog rejects documents and accepts images in Files', async ({ I, DTE, Document }) => {
    folderName = 'autotest-upload-types-' + I.getRandomTextShort();
    I.amOnPage('/admin/v9/settings/configuration/');
    originalAllowAllFiles = await I.executeScript(async name => {
        const response = await fetch('/admin/rest/settings/configuration/autocomplete/detail?name=' + name, {
            headers: { 'X-CSRF-Token': window.csrfToken }
        });
        if (!response.ok) throw new Error('Cannot read image dialog configuration: ' + response.status);
        return (await response.json()).displayValue;
    }, allowAllFilesKey);
    if (originalAllowAllFiles === 'true') Document.setConfigValue(allowAllFilesKey, 'false', true);

    openImageDialogFiles(I, DTE);
    I.clickCss('.elfinder-button-icon-mkdir');
    const nameInput = '.elfinder-cwd-filename :is(textarea, input)';
    I.waitForElement(nameInput, 10);
    I.fillField(nameInput, folderName);
    I.pressKey('Enter');
    // The temporary node already shows the name while mkdir is still pending.
    I.waitForDetached(nameInput, 15);
    I.waitForElement(fileSelector(folderName), 15);
    I.doubleClick(fileSelector(folderName));
    I.waitForText(folderName, 15, '.elfinder-path');

    I.startRecordingTraffic();
    attachUpload(I, 'tests/apps/file-archive/docs/archive_replace.pdf', 'image/*,video/*,audio/*,application/ogg');
    I.waitForText('Nepovolený typ súboru', 20, '.elfinder-dialog-error');
    I.see(pdfName, '.elfinder-dialog-error');
    I.dontSeeElement(fileSelector(pdfName));
    I.clickCss('.elfinder-dialog-error .ui-dialog-titlebar-close');

    // Dropping a document must also fail before any file data is sent.
    await I.executeScript(name => {
        const dataTransfer = new DataTransfer();
        dataTransfer.items.add(new File(['%PDF-1.4'], name, { type: 'application/pdf' }));
        document.querySelector('.elfinder-cwd-wrapper').dispatchEvent(new DragEvent('drop', { bubbles: true, dataTransfer }));
    }, pdfName);
    I.waitForText('Nepovolený typ súboru', 10, '.elfinder-dialog-error');
    I.clickCss('.elfinder-dialog-error .ui-dialog-titlebar-close');
    const traffic = await I.grabRecordedNetworkTraffics();
    I.stopRecordingTraffic();
    I.assertEqual(traffic.filter(request => String(request.requestPostData).includes('name="upload[]"')).length, 0,
        'Rejected documents must not send file data to the server');

    attachUpload(I, 'tests/webpages/mxjfiles-watermelon-23023.png');
    I.waitForElement(fileSelector(imageName), 30);
    I.waitForInvisible('.elfinder-notify-upload', 30);
    I.doubleClick(fileSelector(imageName));
    I.switchTo();
    I.waitForInvisible('.cke_dialog', 10);
});

Scenario('link dialog still accepts documents in the same folder', ({ I, DTE }) => {
    openLinkDialog(I, DTE);
    I.waitForElement(fileSelector(folderName), 15);
    I.doubleClick(fileSelector(folderName));
    I.waitForText(folderName, 15, '.elfinder-path');
    // The unfiltered link picker confirms that the rejected document was never saved.
    I.seeElement(fileSelector(imageName));
    I.dontSeeElement(fileSelector(pdfName));

    attachUpload(I, 'tests/apps/file-archive/docs/archive_replace.pdf', '');
    I.waitForElement(fileSelector(pdfName), 30);
    I.waitForInvisible('.elfinder-notify-upload', 30);
    I.dontSeeElement('.elfinder-dialog-error');
    I.switchTo();
});

Scenario('image dialog manages documents but inserts only supported files when all files are enabled', async ({ I, DTE, Document }) => {
    Document.setConfigValue(allowAllFilesKey, 'true', true);
    openImageDialogFiles(I, DTE);
    I.doubleClick(fileSelector(folderName));
    I.waitForElement(fileSelector(pdfName), 15);
    attachUpload(I, 'tests/apps/file-archive/docs/archive_file_test.pdf', '');
    I.waitForElement(fileSelector('archive_file_test.pdf'), 30);
    I.waitForInvisible('.elfinder-notify-upload', 30);
    I.switchTo();

    openImageDialogFiles(I, DTE);
    I.doubleClick(fileSelector(folderName));
    I.waitForElement(fileSelector('archive_file_test.pdf'), 15);
    I.click(fileSelector(pdfName));
    I.switchTo();
    const contentBefore = await I.executeScript(() => window.getCkEditorInstance().getData());
    const useLinkMessage = 'Na vloženie dokumentu použite dialóg Odkaz.';
    I.amAcceptingPopups();
    I.clickCss('.cke_dialog_ui_button_ok');
    I.seeInPopup(useLinkMessage);
    I.acceptPopup();
    I.seeElement('.cke_dialog');

    I.switchTo('#wjImageIframeElement');
    I.amAcceptingPopups();
    I.doubleClick(fileSelector('archive_file_test.pdf'));
    I.seeInPopup(useLinkMessage);
    I.acceptPopup();
    I.switchTo();
    I.seeElement('.cke_dialog');
    I.assertEqual(await I.executeScript(() => window.getCkEditorInstance().getData()), contentBefore,
        'Confirming a PDF must leave the editor content untouched');

    I.switchTo('#wjImageIframeElement');
    I.click(fileSelector(imageName));
    I.switchTo();
    I.clickCss('.cke_dialog_ui_button_ok');
    I.waitForInvisible('.cke_dialog', 10);
    const sources = await I.executeScript(() => {
        const content = new DOMParser().parseFromString(window.getCkEditorInstance().getData(), 'text/html');
        return Array.from(content.images, image => image.getAttribute('src').split('?')[0]);
    });
    I.assertTrue(sources.some(src => src.endsWith('/' + folderName + '/' + imageName)),
        'Choosing the PNG after a rejected PDF must insert the selected image');
});

Scenario('cleanup media picker upload fixtures', async ({ I, DTE, Document }) => {
    if (originalAllowAllFiles !== undefined) Document.setConfigValue(allowAllFilesKey, originalAllowAllFiles, true);
    openLinkDialog(I, DTE);
    const folders = await I.grabNumberOfVisibleElements(fileSelector(folderName));
    if (folders > 0) {
        I.click(fileSelector(folderName));
        I.pressKey('Delete');
        I.waitForVisible('.elfinder-confirm-accept', 10);
        I.clickCss('.elfinder-confirm-accept');
        I.waitForInvisible(fileSelector(folderName), 20);
    }
    I.switchTo();
});
