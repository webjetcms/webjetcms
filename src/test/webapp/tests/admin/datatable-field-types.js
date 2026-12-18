Feature('admin.datatable-field-types');

Before(({ I, login }) => {
     login('admin');
});

let modalLabel;

function openFormItemEditor(I, DT, DTE) {
    I.amOnPage('/apps/form/admin/form-steps/?formName=Multistepform_1');
    DT.waitForLoader('formStepsDataTable');
    I.waitForElement('#formStepsDataTable tbody tr.selected', 10);
    DT.waitForLoader('formItemsDataTable');
    I.clickCss('#formItemsDataTable_wrapper button.buttons-create');
    DTE.waitForEditor('formItemsDataTable');
    DTE.selectOption('fieldType', 'Popiska (info text)');
}

/** Verifies single-line labels across typing, pasting, source editing and reopening editor values. */
Scenario('type-quill-oneline', async ({ I, DT, DTE }) => {
    openFormItemEditor(I, DT, DTE);

    const field = '#formItemsDataTable_modal #DTE_Field_label';
    const editor = field + ' .ql-editor';
    for (const control of ['ql-header', 'ql-align', 'ql-list', 'ql-indent']) {
        I.dontSeeElement(field + ' .' + control);
    }
    I.seeAttributesOnElements(editor, { 'aria-multiline': 'false' });
    DTE.fillQuill('label', 'Single-line autotest');
    I.pressKey('Enter');
    I.pressKey(['Shift', 'Enter']);
    I.type(' continued');
    I.seeTextEquals('Single-line autotest continued', editor);
    I.assertEqual(await I.executeScript(selector => document.querySelector(selector).innerHTML, editor), '<p>Single-line autotest continued</p>');

    for (const [format, content] of [
        ['text/plain', 'First autotest\nSecond\nThird'],
        ['text/html', '<h2>First autotest</h2><p><strong>Second</strong><br>Third</p>']
    ]) {
        I.clickCss(editor);
        I.pressKey(['CommandOrControl', 'A']);
        I.executeScript(({ selector, format, content }) => {
            const clipboardData = new DataTransfer();
            clipboardData.setData(format, content);
            document.querySelector(selector).dispatchEvent(new ClipboardEvent('paste', { clipboardData, bubbles: true, cancelable: true }));
        }, { selector: editor, format, content });
        I.seeTextEquals('First autotest Second Third', editor);
        I.assertEqual(await I.grabNumberOfVisibleElements(editor + ' p'), 1);
        I.dontSeeElement(editor + ' h2');
        I.dontSeeElement(editor + ' br');
    }

    I.clickCss(field + ' button:has(.ti-code)');
    I.waitForVisible('.ql-html-textArea', 5);
    I.fillField('.ql-html-textArea', '<h1>Heading autotest</h1><ul><li><strong>Bold</strong></li><li><em>Italic</em></li></ul><p><a href="https://example.com">Link</a> <span style="color: #ff0000">Red</span><br>End</p>');
    I.clickCss('button.ql-html-buttonOk');
    I.seeTextEquals('Heading autotest Bold Italic Link Red End', editor);
    I.see('Bold', editor + ' strong');
    I.see('Italic', editor + ' em');
    I.seeAttributesOnElements(editor + ' a', { href: 'https://example.com' });
    I.assertEqual(await I.grabCssPropertyFrom(editor + ' span', 'color'), 'rgb(255, 0, 0)');
    I.assertEqual(await I.grabNumberOfVisibleElements(editor + ' p'), 1);
    for (const tag of ['h1', 'ul', 'li', 'br']) I.dontSeeElement(editor + ' ' + tag);

    const savedValue = await I.executeScript(() => formItemsDataTable.EDITOR.field('label').val());
    I.assertNotContain(savedValue, '<p>');
    I.executeScript(value => formItemsDataTable.EDITOR.field('label').val(value), savedValue);
    I.assertEqual(await I.executeScript(() => formItemsDataTable.EDITOR.field('label').val()), savedValue);
    I.saveScreenshot('quill-oneline-autotest.png');
    DTE.cancel('formItemsDataTable');
});

/** Adjacent links and pasted replacements must keep their own targets. */
Scenario('type-quill-oneline-link-targets', ({ I, DT, DTE }) => {
    openFormItemEditor(I, DT, DTE);
    for (const name of ['label', 'hint']) {
        const field = '#formItemsDataTable_modal #DTE_Field_' + name;
        const editor = field + ' .ql-editor';
        I.clickCss(field + ' button:has(.ti-code)');
        I.waitForVisible('.ql-html-textArea', 5);
        I.fillField('.ql-html-textArea', '<a href="/terms">Terms</a><a href="/privacy" target="_blank">Privacy</a><a href="/help">Help</a>' +
            '<a href="/more" target="_blank">More</a><a role="button" data-a11y-dialog-show="details">Details</a>');
        I.clickCss('button.ql-html-buttonOk');
        I.seeElement(editor + ' a[href="/terms"]:not([target])');
        I.seeElement(editor + ' a[href="/privacy"][target="_blank"]');
        I.seeElement(editor + ' a[href="/help"]:not([target]):not([rel])');
        I.seeElement(editor + ' a[role="button"]:not([href]):not([target]):not([rel])');

        // Replace the first link twice, changing the target in both directions.
        for (const [html, expected] of [
            ['<a href="/new" target="_blank">New</a>', 'a[href="/new"][target="_blank"][rel~="noopener"][rel~="noreferrer"]'],
            ['<a href="/local">Local</a>', 'a[href="/local"]:not([target]):not([rel])']
        ]) {
            I.executeScript(({ field, html }) => {
                const quill = Quill.find(document.querySelector(field + ' .editor'));
                quill.history.cutoff();
                quill.setSelection(0, quill.root.querySelector('a').textContent.length, 'user');
                const clipboardData = new DataTransfer();
                clipboardData.setData('text/html', html);
                quill.root.dispatchEvent(new ClipboardEvent('paste', { clipboardData, bubbles: true, cancelable: true }));
            }, { field, html });
            I.seeElement(editor + ' ' + expected);
        }
        I.executeScript(selector => Quill.find(document.querySelector(selector)).history.undo(), field + ' .editor');
        I.seeElement(editor + ' a[href="/new"][target="_blank"]');
        I.executeScript(selector => Quill.find(document.querySelector(selector)).history.redo(), field + ' .editor');
        I.seeElement(editor + ' a[href="/local"]:not([target])');
    }
    DTE.cancel('formItemsDataTable');
});

/** Preserves inline element metadata through source editing, persistence and reopening. */
Scenario('type-quill-oneline-modal-link', async ({ I, DT, DTE }) => {
    modalLabel = 'autotest-quill-modal-' + I.getRandomText();
    openFormItemEditor(I, DT, DTE);

    const field = '#formItemsDataTable_modal #DTE_Field_label';
    const link = field + ' .ql-editor a.autotest-modal-link';
    const attributes = {
        href: 'www.google.com', class: 'autotest-modal-link',
        'data-a11y-dialog-show': 'text', 'aria-controls': 'text', role: 'button'
    };
    const inlineElements = [
        ['span', '<span data-a11y-dialog-show="span" aria-controls="text" role="button" tabindex="0">Span</span>'],
        ['strong', '<strong data-a11y-dialog-show="strong">Bold</strong>'],
        ['em', '<em data-a11y-dialog-show="em">Italic</em>'],
        ['u', '<u data-a11y-dialog-show="u">Underline</u>'],
        ['s', '<s data-a11y-dialog-show="s">Strike</s>'],
        ['sub', '<sub data-a11y-dialog-show="sub">Subscript</sub>'],
        ['sup', '<sup data-a11y-dialog-show="sup">Superscript</sup>']
    ];
    const extraHtml = inlineElements.map(([, html]) => html).join(' ') +
        ' <strong data-a11y-dialog-hide="" aria-label="Close"><em data-custom="nested">Nested</em></strong>' +
        ' <span data-a11y-dialog-show="styled" style="font-weight:bold">Styled</span>' +
        ' <a data-a11y-dialog-show="nohref" role="button" tabindex="0">Without URL</a>' +
        ' <a href="#terms" target="_self">Terms</a>' +
        ' <span lang="en">Please <a href="/terms" id="autotest-quill-anchor" data-a11y-dialog-show="terms">Open <span class="highlight"><span class="inner-highlight">terms</span></span> now</a> to continue.</span>' +
        ' <span id="autotest-quill-nested" data-a11y-dialog-show="consent" role="button" tabindex="0">Open <span class="highlight"><span class="inner-highlight" style="color: #ff0000">modal</span></span></span>' +
        ' <span id="autotest-quill-paste" data-a11y-dialog-show="consent" role="button" tabindex="0">Open modal</span>';
    const checkAttributes = selector => {
        for (const [tag] of inlineElements) {
            I.seeAttributesOnElements(selector + ' ' + tag + '[data-a11y-dialog-show="' + tag + '"]', { 'data-a11y-dialog-show': tag });
        }
        I.seeAttributesOnElements(selector + ' span[data-a11y-dialog-show="span"]', { 'aria-controls': 'text', role: 'button', tabindex: '0' });
        // The helper treats empty attribute values as missing, so match the exact empty value in CSS.
        I.seeAttributesOnElements(selector + ' strong[data-a11y-dialog-hide=""]', { 'aria-label': 'Close' });
        I.seeAttributesOnElements(selector + ' strong[data-a11y-dialog-hide] em', { 'data-custom': 'nested' });
        I.seeAttributesOnElements(selector + ' strong[data-a11y-dialog-show="styled"]', { 'data-a11y-dialog-show': 'styled' });
        I.seeElement(selector + ' a[data-a11y-dialog-show="nohref"]:not([href]):not([target])');
        I.seeElement(selector + ' a[href="#terms"]:not([target])');
        I.seeElement(selector + ' #autotest-quill-anchor[href="/terms"]:not([target])');
        I.seeNumberOfElements(selector + ' [data-a11y-dialog-show="terms"]', 1);
        I.seeTextEquals('Open terms now', selector + ' span[lang="en"] a#autotest-quill-anchor');
        I.seeElement(selector + ' #autotest-quill-anchor .highlight .inner-highlight');
        for (const id of ['autotest-quill-nested', 'autotest-quill-paste']) {
            I.seeNumberOfElements(selector + ' #' + id, 1);
            I.seeAttributesOnElements(selector + ' #' + id, { 'data-a11y-dialog-show': 'consent', role: 'button', tabindex: '0' });
        }
        I.seeElement(selector + ' #autotest-quill-nested span.highlight span.inner-highlight');
    };
    I.clickCss(field + ' button:has(.ti-code)');
    I.waitForVisible('.ql-html-textArea', 5);
    I.fillField('.ql-html-textArea', '<p>' + modalLabel + ' Odoslaním formulára súhlasím. <a href="www.google.com" rel="noopener noreferrer" target="_blank" class="autotest-modal-link" data-a11y-dialog-show="text" aria-controls="text" role="button">Potvrdzujem, že som používateľom uvedeného telefónneho čísla a mnou poskytnuté údaje nie sú údajmi tretích osôb</a> ' + extraHtml + '</p>');
    I.clickCss('button.ql-html-buttonOk');
    I.seeAttributesOnElements(link, attributes);
    checkAttributes(field + ' .ql-editor');
    I.assertEqual(await I.grabCssPropertyFrom(field + ' #autotest-quill-nested .inner-highlight', 'color'), 'rgb(255, 0, 0)');

    I.executeScript(selector => {
        const container = document.querySelector(selector);
        const quill = Quill.find(container.querySelector('.editor'));
        const anchor = Quill.find(container.querySelector('#autotest-quill-anchor'));
        quill.setSelection(quill.getIndex(anchor) + 5, 'terms'.length, 'user');
    }, field);
    I.clickCss(field + ' button.ql-bold');
    I.seeTextEquals('terms', field + ' #autotest-quill-anchor strong');

    // Check the value submitted by the field before reopening can normalize fragmented triggers.
    I.executeScript(selector => {
        const container = document.querySelector(selector);
        const quill = Quill.find(container.querySelector('.editor'));
        quill.history.clear();
        quill.setSelection(quill.getIndex(Quill.find(container.querySelector('#autotest-quill-paste'))) + 5, 0, 'user');
        const clipboardData = new DataTransfer();
        clipboardData.setData('text/plain', 'new ');
        quill.root.dispatchEvent(new ClipboardEvent('paste', { clipboardData, bubbles: true, cancelable: true }));
    }, field);
    I.seeTextEquals('Open new modal', field + ' #autotest-quill-paste');
    checkAttributes(field + ' .ql-editor');
    const submitted = await I.executeScript(() => {
        const html = formItemsDataTable.EDITOR.field('label').val();
        const doc = new DOMParser().parseFromString(html, 'text/html');
        return {
            anchorCount: doc.querySelectorAll('#autotest-quill-anchor').length,
            anchorText: doc.querySelector('#autotest-quill-anchor')?.textContent,
            boldText: doc.querySelector('#autotest-quill-anchor strong')?.textContent,
            triggers: doc.querySelectorAll('[data-a11y-dialog-show="consent"]').length,
            ids: doc.querySelectorAll('#autotest-quill-paste').length,
            nested: doc.querySelectorAll('#autotest-quill-nested span.highlight span.inner-highlight').length,
            editorMarkers: html.includes('ql-wj-html-span-')
        };
    });
    I.assertDeepEqual(submitted, { anchorCount: 1, anchorText: 'Open terms now', boldText: 'terms', triggers: 2, ids: 1, nested: 1, editorMarkers: false });
    I.executeScript(selector => Quill.find(document.querySelector(selector + ' .editor')).history.undo(), field);
    I.seeTextEquals('Open modal', field + ' #autotest-quill-paste');
    checkAttributes(field + ' .ql-editor');
    I.executeScript(selector => Quill.find(document.querySelector(selector + ' .editor')).history.redo(), field);
    I.seeTextEquals('Open new modal', field + ' #autotest-quill-paste');
    checkAttributes(field + ' .ql-editor');

    // Select a formatted text range to exercise the toolbar's native script values.
    I.executeScript(selector => {
        const container = document.querySelector(selector);
        const quill = Quill.find(container.querySelector('.editor'));
        const element = container.querySelector('sub');
        quill.setSelection(quill.getIndex(Quill.find(element)), element.textContent.length, 'user');
    }, field);
    I.seeAttributesOnElements(field + ' button.ql-script[value="sub"]', { 'aria-pressed': 'true' });
    I.clickCss(field + ' button.ql-script[value="super"]');
    I.seeElement(field + ' .ql-editor sup[data-a11y-dialog-show="sub"]');
    I.clickCss(field + ' button.ql-script[value="sub"]');
    checkAttributes(field + ' .ql-editor');

    const hint = '#formItemsDataTable_modal #DTE_Field_hint';
    I.executeScript(selector => {
        const quill = Quill.find(document.querySelector(selector + ' .editor'));
        quill.setSelection(0, 0, 'user');
        const clipboardData = new DataTransfer();
        clipboardData.setData('text/html', '<span class="d-none">Visible</span> <a class="d-none" href="/terms"><strong>terms</strong></a>');
        quill.root.dispatchEvent(new ClipboardEvent('paste', { clipboardData, bubbles: true, cancelable: true }));
    }, hint);
    I.see('Visible terms', hint + ' .ql-editor');
    I.seeNumberOfElements(hint + ' .ql-editor .d-none', 0);
    I.seeTextEquals('terms', hint + ' a[href="/terms"]:not([target]) strong');

    I.clickCss(hint + ' button:has(.ti-code)');
    I.waitForVisible('.ql-html-textArea', 5);
    I.fillField('.ql-html-textArea', '<div data-a11y-dialog="hint"><p data-custom="paragraph"><span data-a11y-dialog-hide="">Hint autotest</span></p>' +
        '<p><a href="https://example.com/old" class="autotest-styled-link" target="_self" rel="nofollow">Edit link</a> ' +
        '<a href="/privacy" target="_blank">Privacy</a></p></div>');
    I.clickCss('button.ql-html-buttonOk');
    I.seeElement(hint + ' .ql-editor div[data-a11y-dialog="hint"] p[data-custom="paragraph"] span[data-a11y-dialog-hide=""]');

    I.executeScript(selector => {
        const container = document.querySelector(selector);
        const quill = Quill.find(container.querySelector('.editor'));
        const link = container.querySelector('a.autotest-styled-link');
        quill.history.clear();
        quill.setSelection(quill.getIndex(Quill.find(link)) + 2, 0, 'user');
    }, hint);
    I.clickCss(hint + ' .ql-tooltip .ql-action');
    I.fillField(hint + ' .ql-tooltip input[data-link]', 'https://example.com/new');
    I.clickCss(hint + ' .ql-tooltip .ql-action');
    I.seeAttributesOnElements(hint + ' a.autotest-styled-link', { href: 'https://example.com/new', target: '_self', rel: 'nofollow' });
    I.executeScript(selector => Quill.find(document.querySelector(selector + ' .editor')).history.undo(), hint);
    I.seeAttributesOnElements(hint + ' a.autotest-styled-link', { href: 'https://example.com/old', target: '_self', rel: 'nofollow' });
    I.executeScript(selector => Quill.find(document.querySelector(selector + ' .editor')).history.redo(), hint);
    I.seeAttributesOnElements(hint + ' a.autotest-styled-link', { href: 'https://example.com/new', target: '_self', rel: 'nofollow' });
    DTE.save();

    I.amOnPage('/apps/form/admin/form-steps/?formName=Multistepform_1');
    DT.waitForLoader('formStepsDataTable');
    I.waitForElement('#formStepsDataTable tbody tr.selected', 10);
    DT.waitForLoader('formItemsDataTable');
    // Check the server-rendered links before reopening the editor.
    I.waitForElement('.stepPreview a.autotest-modal-link[target="_blank"][rel~="noopener"][rel~="noreferrer"]', 10);
    I.seeElement('.stepPreview .form-hint a[href="/privacy"][target="_blank"][rel~="noopener"][rel~="noreferrer"]');
    I.seeElement('.stepPreview .form-hint a.autotest-styled-link:not([target])');
    I.seeAttributesOnElements('.stepPreview a.autotest-modal-link', attributes);
    checkAttributes('.stepPreview');
    I.seeTextEquals('Open new modal', '.stepPreview #autotest-quill-paste');
    I.seeElement('.stepPreview .form-hint div[data-a11y-dialog="hint"] p[data-custom="paragraph"] span[data-a11y-dialog-hide=""]');
    I.click(locate('#formItemsDataTable tbody tr').withText(modalLabel).find('td:last-child'));
    I.clickCss('#formItemsDataTable_wrapper button.buttons-edit');
    DTE.waitForEditor('formItemsDataTable');
    I.seeAttributesOnElements(link, attributes);
    checkAttributes(field + ' .ql-editor');
    I.seeElement(hint + ' .ql-editor div[data-a11y-dialog="hint"] p[data-custom="paragraph"] span[data-a11y-dialog-hide=""]');
    I.clickCss(field + ' button:has(.ti-code)');
    I.waitForVisible('.ql-html-textArea', 5);
    I.assertContain(await I.grabValueFrom('.ql-html-textArea'), 'data-a11y-dialog-show="text"');
    I.clickCss('button.ql-html-buttonOk');
    I.seeAttributesOnElements(link, attributes);
    checkAttributes(field + ' .ql-editor');
    DTE.save();
});

Scenario('type-quill-oneline-modal-link cleanup', async ({ I, DT }) => {
    if (!modalLabel) return;
    I.amOnPage('/apps/form/admin/form-steps/?formName=Multistepform_1');
    DT.waitForLoader('formStepsDataTable');
    I.waitForElement('#formStepsDataTable tbody tr.selected', 10);
    DT.waitForLoader('formItemsDataTable');
    const row = locate('#formItemsDataTable tbody tr').withText(modalLabel);
    if (await I.grabNumberOfVisibleElements(row) === 0) return;
    I.click(row.find('td:last-child'));
    I.clickCss('#formItemsDataTable_wrapper button.buttons-remove');
    I.waitForVisible('div.DTE_Action_Remove', 10);
    I.click('Zmazať', 'div.DTE_Action_Remove');
    I.waitToHide('div.DTE_Action_Remove', 10);
    DT.waitForLoader('formItemsDataTable');
    I.dontSee(modalLabel, '#formItemsDataTable');
});

/** Verifies that toolbar menus remain clickable beyond a short modal body and in a short viewport. */
Scenario('type-quill-pickers-in-short-modal', async ({ I, DT, DTE }) => {
    I.amOnPage('/apps/form/admin/form-steps/?formName=Multistepform_1');
    DT.waitForLoader('formStepsDataTable');
    I.waitForElement('#formStepsDataTable tbody tr.selected', 10);
    DT.waitForLoader('formItemsDataTable');

    const field = '#formStepsDataTable_modal #DTE_Field_header';
    const heading = field + ' .ql-header';
    for (const [width, height, toolbarOffset] of [[1440, 900, 0], [1024, 768, 0], [600, 650, 0], [600, 400, 40], [600, 400, 80]]) {
        I.resizeWindow(width, height);
        I.clickCss('#formStepsDataTable_wrapper button.buttons-create');
        DTE.waitForEditor('formStepsDataTable');
        DTE.fillQuill('header', 'Quill picker autotest');

        // Place the toolbar where neither side has room for the full menu in a short viewport.
        I.executeScript(({ selector, offset }) => {
            document.querySelector(selector).closest('.DTE_Field').style.marginTop = offset + 'px';
        }, { selector: field, offset: toolbarOffset });

        for (const level of [1, 2, 3, 4, 5, 6]) {
            I.clickCss(heading + ' .ql-picker-label');
            // Hit testing also catches the picker label covering a vertically shifted menu.
            I.waitForFunction((selector) => {
                const items = [...document.querySelectorAll(selector + ' .ql-picker-item')];
                return items.length === 7 && items.every(item => {
                    const rect = item.getBoundingClientRect();
                    return item.contains(document.elementFromPoint(rect.left + rect.width / 2, rect.top + rect.height / 2));
                });
            }, [heading], 10);
            I.clickCss(heading + ' .ql-picker-item[data-value="' + level + '"]');
            I.see('Quill picker autotest', field + ' .ql-editor h' + level);
        }

        I.clickCss(heading + ' .ql-picker-label');
        I.pressKey('Escape');
        I.dontSeeElement(heading + ' .ql-picker-options');
        I.pressKey('Enter');
        I.waitForVisible(heading + ' .ql-picker-options', 5);
        I.clickCss(heading + ' .ql-picker-item:not([data-value])');
        I.see('Quill picker autotest', field + ' .ql-editor p');

        I.clickCss(field + ' .ql-color .ql-picker-label');
        I.clickCss(field + ' .ql-color .ql-picker-item:last-child');
        I.dontSeeElement(field + ' .ql-color .ql-picker-options');
        I.executeScript(selector => {
            document.querySelector(selector).closest('.DTE_Field').style.removeProperty('margin-top');
        }, field);
        DTE.cancel('formStepsDataTable');
    }
    I.wjSetDefaultWindowSize();
});

/** Verifies that open picker menus hide while their toolbar is clipped by the modal body. */
Scenario('type-quill-pickers-in-scrolled-modal', ({ I, DTE }) => {
    I.resizeWindow(1024, 650);
    I.amOnPage('/apps/banner/admin/?id=7053');
    DTE.waitForEditor('bannerDataTable');
    I.clickCss('#pills-dt-bannerDataTable-advanced-tab');

    const field = '#bannerDataTable_modal #DTE_Field_descriptionText';
    for (const pickerType of ['ql-header', 'ql-color']) {
        const picker = field + ' .' + pickerType + '.ql-picker';
        const options = picker + ' .ql-picker-options';
        I.clickCss(picker + ' .ql-picker-label');
        I.waitForVisible(options, 10);

        // Scroll without clicking outside the picker, which would close it through Quill.
        I.executeScript(selector => {
            const label = document.querySelector(selector + ' .ql-picker-label');
            const body = label.closest('.modal-body');
            body.scrollTop += label.getBoundingClientRect().bottom - body.getBoundingClientRect().top + 10;
        }, picker);
        I.waitForFunction(selector => {
            const label = document.querySelector(selector + ' .ql-picker-label');
            return label.getBoundingClientRect().bottom <= label.closest('.modal-body').getBoundingClientRect().top;
        }, [picker], 10);
        I.waitForInvisible(options, 10);

        // Returning to the toolbar restores the same open menu and its clickable options.
        I.executeScript(selector => {
            document.querySelector(selector).closest('.modal-body').scrollTop = 0;
        }, picker);
        I.waitForVisible(options, 10);
        I.waitForFunction(selector => {
            const items = [...document.querySelectorAll(selector + ' .ql-picker-item')];
            return items.length > 0 && items.every(item => {
                const rect = item.getBoundingClientRect();
                return item.contains(document.elementFromPoint(rect.left + rect.width / 2, rect.top + rect.height / 2));
            });
        }, [picker], 10);
        I.pressKey('Escape');
        I.dontSeeElement(options);
    }

    DTE.cancel('bannerDataTable');
    I.wjSetDefaultWindowSize();
});


/**
 * Verify that the HTML source preserves ordered and unordered lists,
 * inline formatting, and intentional empty paragraphs after saving.
 */
Scenario('type-quill-htmlview', async ({ I, DTE }) => {

    const htmlCode = `<p><strong>Specs:</strong></p><p></p><ol><li>0-100 km/h in ~2.1 s</li><li>Up to <strong>652</strong> km range</li><li>Tri-motor all-wheel drive</li></ol><p><em>Features:</em></p><ul class="features"><li>Autopilot &amp; FSD Capability</li><li>17-inch <span style="color:rgb( 161 , 0 , 0 )">Cinematic</span> Touchscreen</li><li>Premium Interior</li></ul>`;

    I.amOnPage("/apps/banner/admin/?id=7053");
    DTE.waitForEditor("bannerDataTable");
    I.clickCss("#pills-dt-bannerDataTable-advanced-tab");

    I.click(locate("button").withChild(".ti-code"));

    I.waitForElement(".ql-html-textContainer", 5);
    I.fillField(".ql-html-textArea", htmlCode);
    I.clickCss("button.ql-html-buttonOk");

    DTE.save();

    // Reopen the saved content and check the HTML source.
    I.amOnPage("/apps/banner/admin/?id=7053");
    DTE.waitForEditor("bannerDataTable");
    I.clickCss("#pills-dt-bannerDataTable-advanced-tab");

    I.click(locate("button").withChild(".ti-code"));

    I.waitForElement(".ql-html-textContainer", 5);
    let htmlFromEditor = await I.grabValueFrom(".ql-html-textArea");

    // Normalize the whitespace added by the source formatter.
    htmlFromEditor = htmlFromEditor.replace(/\s+/g, ' ').trim();
    htmlFromEditor = htmlFromEditor.replace(/> </g, '><');

    I.assertEqual(htmlFromEditor, htmlCode, "Lists, inline formatting, and the internal empty paragraph must survive saving.");

    // Verify the persisted HTML on the public page.
    I.amOnPage("/apps/bannerovy-system/banner-system.html");
    I.seeInSource(htmlCode);
});

/**
 * Verify that nested and sibling DIV wrappers keep their classes across source
 * editing and saving, while only trailing empty paragraphs are removed.
 */
Scenario('type-quill-htmlview-div-wrappers', async ({ I, DTE }) => {
    const htmlCode = `
        <div class="autotest-wrapper">
            <div class="autotest-first">
                <p>autotest First</p>
                <p><br></p>
                <p><strong>autotest Second</strong></p>
            </div>
            <div class="autotest-second">
                autotest Direct <em>inline</em>
                <p><br></p>
            </div>
            <p><br></p>
        </div>
        <p><br></p>
    `;
    const expectedHtml = '<div class="autotest-wrapper"><div class="autotest-first"><p>autotest First</p><p></p><p><strong>autotest Second</strong></p></div><div class="autotest-second"><p>autotest Direct <em>inline</em></p></div></div>';

    I.amOnPage("/apps/banner/admin/?id=7053");
    DTE.waitForEditor("bannerDataTable");
    I.clickCss("#pills-dt-bannerDataTable-advanced-tab");
    I.click(locate("button").withChild(".ti-code"));
    I.waitForElement(".ql-html-textContainer", 5);
    I.fillField(".ql-html-textArea", htmlCode);
    I.clickCss("button.ql-html-buttonOk");
    DTE.save();

    I.amOnPage("/apps/banner/admin/?id=7053");
    DTE.waitForEditor("bannerDataTable");
    I.clickCss("#pills-dt-bannerDataTable-advanced-tab");
    I.click(locate("button").withChild(".ti-code"));
    I.waitForElement(".ql-html-textContainer", 5);
    let htmlFromEditor = await I.grabValueFrom(".ql-html-textArea");
    htmlFromEditor = htmlFromEditor.replace(/\s+/g, ' ').trim().replace(/> </g, '><');
    I.assertEqual(htmlFromEditor, expectedHtml, "DIV nesting, sibling classes, and the internal empty paragraph must survive saving without trailing empty paragraphs.");

    // Confirming the source again must preserve the same stored structure.
    I.clickCss("button.ql-html-buttonOk");
    DTE.save();
    I.amOnPage("/apps/bannerovy-system/banner-system.html");
    I.seeInSource(expectedHtml);
});
