Feature('webpages.editor-form-dialogs');

Before(({ login }) => {
    login('admin');
});

Scenario('Editing a print button keeps one button and restores the correct option', async ({ I, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=25');
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    async function checkButton(action, isPrint) {
        I.executeScript(() => {
            const editor = window.ckEditorInstance;
            editor.getSelection().selectElement(editor.document.findOne('input.autotest'));
            editor.openDialog('button');
        });
        I.waitForVisible('.cke_forms_dialog .bootstrap-select button', 10);
        I.assertEqual(await I.executeScript(() => CKEDITOR.dialog.getCurrent().getContentElement('info', 'type').getInputElement().$.selectedIndex === 3), isPrint);
        I.clickCss('.cke_forms_dialog .cke_dialog_ui_button_ok');
        I.waitForInvisible('.cke_forms_dialog');
        I.assertDeepEqual(await I.executeScript(() => {
            const doc = new DOMParser().parseFromString(ckEditorInstance.getData(), 'text/html');
            return [doc.querySelectorAll('input').length, doc.querySelector('input.autotest')?.getAttribute('onclick')];
        }), [1, action]);
    }
    await DTE.fillCkeditor('<p><input type="button" class="autotest" value="Print" onclick="window.print();" /></p>');
    await checkButton('window.print();', true);
    await checkButton('window.print();', true);
    await DTE.fillCkeditor('<p><input type="button" class="autotest" value="Custom" onclick="window.print();window.close();" /></p>');
    await checkButton('window.print();window.close();', false);
    I.amAcceptingPopups();
    DTE.cancel();
    if (await I.grabPopupText()) I.acceptPopup();
});

Scenario('Page Builder loads and submits both settings tabs for the active form', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    const saved = [];
    await I.mockRoute('**/components/form/admin_gdpr_check-ajax.jsp*', route => route.fulfill({ contentType: 'text/plain', body: 'true' }));
    await I.mockRoute('**/components/form/_save_form_attributes.jsp*', route => {
        saved.push(new URLSearchParams(route.request().postData()));
        return route.fulfill({ status: 200, body: '' });
    });
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    I.waitForVisible('#DTE_Field_data-pageBuilderIframe', 20);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('.wj-cke-toolbar', 20);
    I.click(locate('[contenteditable="true"] h3').first());
    I.executeScript(() => { CKEDITOR.currentInstance.openDialog('form'); });
    I.waitForVisible('.cke_forms_dialog', 10);
    I.waitForElement('#attributesContent .formAttributes', 10);
    I.waitForElement('#restrictionsContent .formFileAttributes', 10);
    I.executeScript(() => { CKEDITOR.dialog.getCurrent().getContentElement('info', 'wjFormName').setValue('   '); });
    I.clickCss('.cke_forms_dialog .cke_dialog_ui_button_ok');
    await I.waitForVisible('.cke_forms_dialog', 5);
    I.assertEqual(saved.length, 0);
    I.executeScript(() => { CKEDITOR.dialog.getCurrent().getContentElement('info', 'wjFormName').setValue('autotest-dialog'); });
    I.executeScript(() => { CKEDITOR.dialog.getCurrent().selectPage('wjFormAttributes'); });
    I.waitForVisible('#attributesContent input[name="attribute_recipients"]');
    I.fillField('#attributesContent input[name="attribute_subject"]', 'Request for "Guide"');
    I.executeScript(() => { CKEDITOR.dialog.getCurrent().selectPage('wjFormRestrictions'); });
    I.waitForVisible('#restrictionsContent input[name="attribute_allowedExtensions"]');
    I.fillField('#restrictionsContent input[name="attribute_allowedExtensions"]', 'pdf');
    I.clickCss('.cke_forms_dialog .cke_dialog_ui_button_ok');
    await I.waitForInvisible('.cke_forms_dialog', 10);
    I.assertEqual(saved.length, 1);
    I.assertEqual(saved[0].get('form_name'), 'autotest-dialog');
    I.assertEqual(saved[0].get('attribute_subject'), 'Request for "Guide"');
    I.assertEqual(saved[0].get('attribute_allowedExtensions'), 'pdf');
    I.seeElementInDOM('form[action="/formmail.do?savedb=autotest-dialog"]');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
    if (await I.grabPopupText()) I.acceptPopup();
});
