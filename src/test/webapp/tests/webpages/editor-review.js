Feature('webpages.editor-review');

const recheck = '.wj-editor-review__sheet .review-recheck';
const reviewed = '.wj-editor-review:not(.is-stale) .wj-editor-review__results:not([aria-busy])';

Before(({ login }) => {
    login('admin');
});

async function openReview(I) {
    await I.clickIfVisible('#toast-container-webjet .toast-warning .toast-close-button');
    I.clickCss('.wj-editor-review-toggle');
}

Scenario('Review checks unsaved HTML in an isolated frame and leaves the editor unchanged', async ({ I, DTE, Document }) => {
    // The test writes to CKEditor, which is hidden when the page opens in Page Builder.
    Document.setEditorMode('standard');
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 25));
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
    await openReview(I);
    I.waitForVisible('.wj-editor-review__snippet', 35);
    I.assertEqual(await I.executeScript(() => window.reviewSandbox), 'allow-same-origin');
    I.dontSeeElement('.wj-editor-review__failure');
    I.see('Obrázok nemá textovú alternatívu', '.wj-editor-review');
    const imageRule = '.wj-editor-review__sheet';
    I.click('Obrázok nemá textovú alternatívu', '.wj-editor-review__results');
    I.waitForVisible(imageRule);
    const technical = imageRule + ' details.wj-editor-review__technical';
    I.see('Technické podrobnosti', technical + ' summary');
    I.dontSeeElement(technical + ' code');
    I.dontSeeElement(technical + ' .wj-editor-review__location');
    I.see('Ukázať v obsahu', imageRule + ' .wj-editor-review__elements');
    I.clickCss(technical + ' summary');
    I.waitForVisible(technical + '[open] code');
    I.pressKey('Space');
    I.seeElement(technical + ':not([open]) summary:focus');
    I.pressKey('Enter');
    I.seeElement(technical + '[open] summary:focus');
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
    I.seeElement(technical + '[open] .wj-editor-review__location:focus');
    I.pressKey('Escape');
    I.waitForInvisible(imageRule);
    I.seeElement('[data-rule="image-alt"] .review-title:focus, button[data-rule="image-alt"]:focus');
    I.clickCss('button[data-rule="linkEmpty"]');
    const link = locate('.wj-editor-review__target').withText('Review link autotest');
    I.see('HTML obsahu · riadok ' + lineOf('<a '), link);
    I.see('href="#"', link.find('code'));
    I.see('Obsah stránky', link);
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
    I.click(link.find('.review-focus-source'));
    I.seeElement(imageRule);
    I.assertTrue(await I.executeScript(() => {
        const editor = window.ckEditorInstance;
        const anchor = editor.editable().$.querySelector('a[href="#"]');
        return anchor.getAnimations().length > 0 && editor.getSelection().getSelectedText() === anchor.textContent;
    }), 'CKEditor must highlight and select the checked link');
    I.assertEqual(await I.executeScript(() => window.ckEditorInstance.getData()), original);
    I.clickCss(imageRule + ' .review-square');
    I.clickCss('.review-key');
    I.fillField('.wj-editor-review input', 'Review autotest');
    I.seeElement('.wj-editor-review.is-stale');
    I.pressKey('Enter');
    I.waitForInvisible('.wj-editor-review.is-stale', 35);
    I.dontSeeElement('.wj-editor-review__failure');
    I.pressKey('Escape');
    I.seeElement('.wj-editor-review-toggle:focus');
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
    Document.resetPageBuilderMode();
});

Scenario('HTML editor selects the exact opening tag in the current draft', async ({ I, DTE, Document }) => {
    Document.setEditorMode('html');
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 25));
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    I.waitForVisible('.DTE_Field_Name_data .CodeMirror-code pre.CodeMirror-line', 15);
    const html = '<section>\n  <h1>Kontrola V06</h1>\n  <p>Úvod článku.</p>\n  <!-- <a href="#">V06</a> -->\n' +
        '  <img\n    src="/admin/v9/dist/images/favicon-cms.ico"\n    width="24" height="24">\n' +
        '  <p>Žltý 🟠 <a href="#">V06</a> a <a href="#">V06</a></p>\n</section>';
    const setDraft = value => I.executeScript(text => window['codemirror_' + window.ckEditorInstance.id].setValue(text), value);
    const state = () => I.executeScript(() => {
        const ck = window.ckEditorInstance;
        const cm = window['codemirror_' + ck.id];
        const from = cm.getCursor('from'), to = cm.getCursor('to');
        const rect = cm.getWrapperElement().getBoundingClientRect();
        const start = cm.charCoords(from, 'window'), end = cm.charCoords(to, 'window');
        return {
            selection: [from.line, from.ch, to.line, to.ch], focused: cm.hasFocus(), scroll: cm.getScrollInfo().top,
            visible: start.top >= rect.top && end.bottom <= rect.bottom && start.left >= rect.left && end.left <= rect.right,
            draft: [cm.getValue(), cm.historySize(), ck.checkDirty(), ck.mode]
        };
    });
    const checkSelection = async (positions, draft) => {
        I.waitForVisible('.DTE_Field_Name_data .CodeMirror-focused', 5);
        const current = await state();
        I.assertDeepEqual(current.selection, positions);
        I.assertTrue(current.focused && current.visible, 'The entire tag must be visible in the focused editor');
        I.assertDeepEqual(current.draft, draft);
        I.dontSeeElement('.wj-editor-review.is-stale');
    };
    const links = 'button[data-rule="linkEmpty"]';
    const target = locate('.wj-editor-review__target').withText('V06').find('.review-focus-source');
    const refresh = () => {
        I.clickCss('.review-refresh');
        I.waitForVisible('.wj-editor-review:not(.is-stale) .wj-editor-review__results:not([aria-busy]) ' + links, 45);
    };
    await setDraft(html);
    const { draft } = await state();
    I.assertEqual(draft[0], html);
    await openReview(I);
    I.waitForVisible(links, 45);
    I.click('Obrázok nemá textovú alternatívu', '.wj-editor-review__results');
    I.seeElement('.wj-editor-review__technical:not([open])');
    I.clickCss('.wj-editor-review__element .review-focus-source');
    await checkSelection([4, 2, 6, 27], draft);
    for (const second of [true, false]) {
        I.clickCss(links);
        I.seeNumberOfElements(target, 2);
        I.click(second ? target.last() : target.first());
        await checkSelection(second ? [7, 35, 7, 47] : [7, 13, 7, 25], draft);
    }
    I.pressKey('Backspace');
    I.assertEqual((await state()).draft[0], html.replace('🟠 <a href="#">', '🟠 '));
    I.pressKey([process.platform === 'darwin' ? 'Meta' : 'Control', 'z']);
    I.assertEqual((await state()).draft[0], html);
    refresh();
    I.clickCss(links);
    await I.executeScript(() => {
        const cm = window['codemirror_' + window.ckEditorInstance.id];
        cm.focus();
        cm.setCursor(7, 0);
    });
    I.pressKey('Enter');
    I.waitForVisible('.wj-editor-review.is-stale', 5);
    I.seeNumberOfElements(locate('.wj-editor-review__target').withText('V06').find('.review-focus-source[disabled]'), 2);
    I.clickCss(recheck);
    I.waitForVisible(reviewed + ' ' + links, 45);
    I.seeElement(recheck + ':focus');
    I.see('Prejsť na riadok 9 v editore', target.first());
    I.see('Prejsť na riadok 9 v editore', target.last());
    const shifted = await state();
    I.click(target.last());
    await checkSelection([8, 35, 8, 47], shifted.draft);

    await setDraft('\n'.repeat(140) + html);
    refresh();
    const distant = await state();
    I.clickCss('#pills-dt-datatableInit-basic-tab');
    I.clickCss(links);
    I.click(target.first());
    await checkSelection([147, 13, 147, 25], distant.draft);
    I.assertAbove((await state()).scroll, distant.scroll);
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
    Document.resetPageBuilderMode();
});

Scenario('SEO page analysis counts punctuation literally and accepts an empty list', async ({ I, Apps, DTE, Document }) => {
    Document.setEditorMode('standard');
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 25));
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    await DTE.fillCkeditor('<h1>C, C# a C++</h1><p><strong>Daň (DPH)</strong> a.b axb</p>'
        + '<p><a href="/internet/">Internet</a></p><h2>Mobilný <strong>internet</strong></h2><p>Dva</p><p>odseky</p>');
    Apps.openAppPicker();
    Apps.openAppDetail('#components-seo-title', 'SEO');
    Apps.addAppToPage();
    I.waitForVisible('#fieldInputS', 15);
    I.waitForVisible('.seoData strong', 15);
    const analyze = value => {
        I.fillField('#fieldInputS', value);
        I.switchTo();
        I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_ok');
        Apps.switchToAppDialog();
    };
    analyze('C++, , Daň (DPH), a.b, internet, mobilný internet, dva odseky');
    I.waitForText('daň (dph)', 15, '.seoData');
    const counts = await I.executeScript(() => Array.from(document.querySelectorAll('.seoData table.sort_table tbody tr'),
        row => [row.cells[0].textContent.trim(), row.cells[row.cells.length - 1].textContent.trim()]));
    I.assertDeepEqual(counts.sort(), [['a.b', '1'], ['c++', '1'], ['daň (dph)', '1'],
        ['dva odseky', '0'], ['internet', '2'], ['mobilný internet', '1']]);
    analyze('');
    I.waitForInvisible('.seoData table.sort_table tbody td', 15);
    I.seeElement('.seoData strong');
    Apps.cancel();
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
    Document.resetPageBuilderMode();
});

Scenario('Page Builder highlights only the exact element from the checked draft', async ({ I, DTE, Document, a11y }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 57));
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForElement('#wjInline-docdata [data-ckeditor-instance]', 10);
    await I.executeScript(() => new Promise(resolve => {
        const block = document.querySelector('#wjInline-docdata [data-ckeditor-instance]');
        const editor = window.CKEDITOR.instances[block.getAttribute('data-ckeditor-instance')];
        editor.setData('<p><a href="#">Page Builder autotest</a> <a href="#">Next link autotest</a></p>' +
            '<p><a href="/overview-autotest">Overview autotest</a> <a href="/overview-autotest">Overview autotest</a></p>', resolve);
    }));
    I.switchTo();
    const size = await I.executeScript(() => [innerWidth, innerHeight]);
    const toolbarLeft = () => I.executeScript(() => {
        const doc = document.getElementById('DTE_Field_data-pageBuilderIframe').contentDocument;
        const groups = [...doc.querySelectorAll('.wj-cke-toolbar__groups')].find(el => el.getClientRects().length);
        return groups.getBoundingClientRect().left;
    });
    try {
        I.resizeWindow(1201, 1098);
        const left = await toolbarLeft();
        await openReview(I);
        I.waitForVisible('button[data-rule="linkEmpty"]', 45);
        I.assertEqual(await toolbarLeft(), left, 'Opening review must keep the Page Builder toolbar aligned left');
    } finally {
        await I.resizeWindow(...size);
    }
    await a11y.check('.wj-editor-review');
    I.clickCss('button[data-rule="linkEmpty"]');
    const target = locate('.wj-editor-review__target').withText('Page Builder autotest');
    I.click(target.find('.review-focus-source'));
    I.seeElement('.wj-editor-review__sheet');
    I.assertTrue(await I.executeScript(() => {
        const doc = document.getElementById('DTE_Field_data-pageBuilderIframe').contentDocument;
        const link = [...doc.querySelectorAll('#wjInline-docdata a')].find(a => a.textContent === 'Page Builder autotest');
        return link.getAnimations().length > 0 && !doc.querySelector('[data-wj-review-node]');
    }), 'Highlight the original link without modifying its attributes');
    I.click(locate('.wj-editor-review__target').withText('Next link autotest').find('.review-focus-source'));
    I.assertTrue(await I.executeScript(() => {
        const doc = document.getElementById('DTE_Field_data-pageBuilderIframe').contentDocument;
        const links = [...doc.querySelectorAll('#wjInline-docdata a')];
        return links.find(a => a.textContent === 'Page Builder autotest').getAnimations().length === 0 &&
            links.find(a => a.textContent === 'Next link autotest').getAnimations().length > 0;
    }), 'Selecting another occurrence in the same detail must move the highlight');
    I.pressKey('Escape');
    I.seeElement('button[data-rule="linkEmpty"]:focus');
    I.clickCss('button[data-metric="internal"]');
    const duplicates = locate('.wj-editor-review__entry').withText('Overview autotest');
    I.seeNumberOfElements(duplicates, 2);
    I.click(duplicates.last().find('.review-focus-source'));
    I.assertTrue(await I.executeScript(() => {
        const doc = document.getElementById('DTE_Field_data-pageBuilderIframe').contentDocument;
        const [first, second] = doc.querySelectorAll('#wjInline-docdata a[href="/overview-autotest"]');
        return first.getAnimations().length === 0 && second.getAnimations().length > 0;
    }), 'The second occurrence must highlight only the second matching link');
    I.seeElement('.wj-editor-review__overview');
    I.pressKey('Escape');
    I.seeElement('[data-metric="internal"]:focus');
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
});

Scenario('Content overview opens the checked HTML and highlights images and sentences in CKEditor', async ({ I, DTE, Document, a11y }) => {
    Document.setEditorMode('standard');
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 25));
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    const sentence = 'Overview autotest ' + 'word '.repeat(24) + 'end.';
    await DTE.fillCkeditor('<h1>Overview autotest</h1><p><a href="https://example.org/overview-autotest">External autotest</a></p>' +
        '<p><img src="/admin/v9/dist/images/favicon-cms.ico" alt="Image autotest"></p><p>' + sentence + '</p>');
    const original = await I.executeScript(() => window.ckEditorInstance.getData());
    await openReview(I);
    const entry = '.wj-editor-review__entry';
    const overview = '.wj-editor-review__overview';
    const external = 'button[data-metric="external"]';
    I.waitForVisible(external, 45);
    I.seeElement('div[data-metric="wordCount"]');
    I.dontSeeElement('[data-metric="wordCount"] .ti-chevron-right');
    I.clickCss(external);
    I.assertTrue(await I.executeScript(() => {
        const modal = document.querySelector('#datatableInit_modal .modal-content');
        return modal.scrollTop === 0 && modal.scrollHeight <= modal.clientHeight + 1;
    }), 'A long list must scroll inside the panel without pushing the editor header out of view');
    const link = locate(entry).withText('External autotest');
    I.see('https://example.org/overview-autotest', link);
    I.click(link.find('.wj-editor-review__location'));
    I.waitForVisible('dialog.wj-editor-review__source mark');
    I.see('https://example.org/overview-autotest', 'dialog.wj-editor-review__source mark');
    I.pressKey('Escape');
    I.waitForInvisible('dialog.wj-editor-review__source');
    I.seeElement(overview + ' .wj-editor-review__location:focus');
    I.pressKey('Escape');
    I.seeElement(external + ':focus');
    I.clickCss('button[data-metric="imagesCount"]');
    const image = locate(entry).withText('Image autotest');
    I.seeElement(image.find('img'));
    await a11y.check('.wj-editor-review');
    I.click(image.find('.review-focus-source'));
    I.assertTrue(await I.executeScript(() => {
        const editor = window.ckEditorInstance;
        const img = editor.editable().$.querySelector('img[alt="Image autotest"]');
        return img.getAnimations().length > 0 && editor.getSelection().getSelectedElement()?.$ === img;
    }), 'CKEditor must select the checked image');
    I.assertEqual(await I.executeScript(() => window.ckEditorInstance.getData()), original);
    I.clickCss('.wj-editor-review__sheet .review-square');
    I.clickCss('button[data-metric="longSentences"]');
    const long = locate(entry).withText(sentence);
    I.see('Počet slov · 27', long);
    I.click(long.find('.review-focus-source'));
    I.assertEqual(await I.executeScript(() => window.ckEditorInstance.getSelection().getSelectedText()), sentence);
    I.assertEqual(await I.executeScript(() => window.ckEditorInstance.getData()), original);
    I.seeElement(overview);
    await DTE.fillCkeditor('<h1>Updated overview autotest</h1>');
    I.waitForVisible('.wj-editor-review__outdated', 5);
    I.seeElement(overview + ' .review-focus-source:disabled');
    I.clickCss(recheck);
    I.waitForInvisible('.wj-editor-review.is-stale', 45);
    I.dontSeeElement(overview);
    I.see('Vety nad 25 slov · Počet výskytov je teraz 0.', '.wj-editor-review__status');
    I.seeElement('[data-section="metrics"] .review-fold:focus');
    I.dontSee('External autotest', '.wj-editor-review');
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
    Document.resetPageBuilderMode();
});

Scenario('Review and optional fields scroll independently', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 57));
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    await openReview(I);
    I.waitForVisible('.wj-editor-review__snippet', 35);
    I.clickCss('#pills-dt-datatableInit-fields-tab');
    I.waitForVisible('#datatableInit_modal .DTE_Field_Name_fieldT');

    const result = await I.executeScript(() => {
        const modal = document.getElementById('datatableInit_modal');
        const panel = modal.querySelector('.wj-editor-review');
        const results = panel.querySelector('.wj-editor-review__results');
        const lastField = modal.querySelector('.DTE_Field_Name_fieldT');
        const initialTop = lastField.getBoundingClientRect().top;
        lastField.scrollIntoView({ block: 'end', behavior: 'instant' });
        const fieldTop = lastField.getBoundingClientRect().top;
        const { top, bottom } = panel.getBoundingClientRect();
        const panelAtStart = results.scrollTop === 0;
        results.scrollTop = results.scrollHeight;
        return {
            formScrolled: fieldTop < initialTop,
            panelVisible: Math.abs(top - modal.querySelector('.modal-header').getBoundingClientRect().bottom) < 1 &&
                Math.abs(bottom - modal.querySelector('.modal-footer').getBoundingClientRect().top) < 1,
            panelScrolled: panelAtStart && results.scrollTop > 0,
            fieldStayed: lastField.getBoundingClientRect().top === fieldTop
        };
    });
    I.assertTrue(result.formScrolled, 'The last optional field must require scrolling');
    I.assertTrue(result.panelVisible, 'Review must stay between the modal header and footer');
    I.assertTrue(result.panelScrolled, 'Review must scroll independently from its starting position');
    I.assertTrue(result.fieldStayed, 'Scrolling review must keep the last field in place');
    DTE.cancel();
});

Scenario('Small review keeps phrases, keyboard focus and the selected occurrence across layout changes', async ({ I, DTE, Document }) => {
    const size = await I.executeScript(() => [innerWidth, innerHeight]);
    const toggle = '.wj-editor-review-toggle';
    const input = '.wj-editor-review__phrase input';
    const seo = '.review-tile[data-filter="seo"]';
    const links = 'button[data-rule="linkEmpty"]';
    const sheet = '.wj-editor-review__sheet';
    const phrases = 'nevidiaci človek a internet, internet, človek, nevidiaci';
    const draft = Array.from({ length: 10 }, (_, i) => '<p><a href="#">Review autotest ' + i + '</a></p>').join('\n');
    const visible = selector => I.executeScript(css => {
        const element = document.querySelector(css);
        const box = element.getBoundingClientRect();
        return [box.top + 1, box.bottom - 1].every(y => element.contains(document.elementFromPoint(box.x + box.width / 2, y)));
    }, selector);
    try {
        Document.setEditorMode('html');
        I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 25));
        DTE.waitForEditor();
        I.waitForVisible('.DTE_Field_Name_data .CodeMirror-code pre.CodeMirror-line', 15);
        I.executeScript(html => window['codemirror_' + window.ckEditorInstance.id].setValue(html), draft);
        I.resizeWindow(390, 844);
        await openReview(I);
        I.waitForVisible(reviewed + ' ' + links, 45);
        I.clickCss(seo);
        I.clickCss('.review-key');
        I.fillField(input, phrases);
        I.pressKey('Enter');
        I.waitForVisible(reviewed + ' ' + links, 45);
        for (const [width, height] of [[390, 844], [375, 667]]) {
            I.resizeWindow(width, height);
            I.seeElementInDOM('#datatableInit_modal .DTE_Body[inert]');
            I.scrollTo('.wj-editor-review__snippet');
            for (const selector of ['.wj-editor-review__snippet', '.review-key', '.review-refresh']) {
                I.assertTrue(await visible(selector), selector + ' must fit at ' + width);
            }
        }
        I.pressKey('Tab');
        I.pressKey('Tab');
        I.seeElement('.review-refresh:focus');
        I.pressKey('Tab');
        I.seeElement('.wj-editor-review__header .review-square:focus');
        I.pressKey(['Shift', 'Tab']);
        I.seeElement('.review-refresh:focus');
        const invalid = length => 'prvá, ' + 'a'.repeat(length) + ', ďalšia';
        I.fillField(input, invalid(101));
        I.pressKey('Enter');
        I.see('Fráza č. 2 má 101 znakov', '.wj-editor-review__phrase-error');
        I.seeElement(input + ':focus[aria-invalid=true]');
        I.resizeWindow(375, 350);
        // Wait for the resize observer to bring both the error and the input into view.
        I.waitForFunction(() => {
            const box = document.querySelector('.wj-editor-review__phrase').getBoundingClientRect();
            return box.top >= 0 && box.bottom <= innerHeight;
        }, [], 5);
        I.pressKey('Tab');
        I.seeElement('.review-key:focus');
        I.pressKey(['Shift', 'Tab']);
        I.fillField(input, invalid(100));
        I.seeElement(input + '[aria-invalid=false]');
        I.seeTextEquals('', '.wj-editor-review__phrase-error');
        I.resizeWindow(375, 667);
        I.fillField(input, phrases);
        I.pressKey('Enter');
        I.waitForVisible(reviewed + ' ' + links, 45);
        I.clickCss(links);
        I.pressKey('Tab');
        I.seeElement(recheck + ':focus');
        // Let the browser deliver the user scroll before changing the viewport.
        await I.executeScript(() => new Promise(resolve => {
            const detail = document.querySelector('.wj-editor-review__sheet');
            detail.scrollTop = detail.scrollHeight;
            requestAnimationFrame(() => requestAnimationFrame(() => resolve()));
        }));
        for (const width of [575, 576, 575, 375]) {
            I.resizeWindow(width, 667);
            // The same occurrence must remain at the bottom after the text reflows.
            I.waitForFunction(() => {
                const detail = document.querySelector('.wj-editor-review__sheet');
                return detail.scrollTop > 0 && detail.scrollHeight - detail.scrollTop - detail.clientHeight <= 2;
            }, [], 5);
            I.assertTrue(await visible(recheck + ':focus'), 'The focused recheck button must stay visible');
        }
        I.seeNumberOfElements('.wj-editor-review', 1);
        I.pressKey('Space');
        I.waitForVisible(sheet + ' [data-state="updated"]', 45);
        const jump = locate('.wj-editor-review__target').withText('Review autotest 9').find('.review-focus-source');
        I.click(jump);
        I.waitForInvisible('.wj-editor-review');
        I.waitForVisible('.DTE_Field_Name_data .CodeMirror-focused');
        const selection = await I.executeScript(() => {
            const cm = window['codemirror_' + window.ckEditorInstance.id];
            return [cm.getCursor('from').line, cm.getSelection(), cm.getValue()];
        });
        I.assertDeepEqual(selection, [9, '<a href="#">', draft]);
        I.clickCss(toggle);
        I.seeElement(sheet + ' .review-focus-source:focus');
        I.pressKey('Escape');
        I.seeElement(links + ':focus');
        I.assertTrue(await visible(links), 'Return to the visible finding');
        I.seeElement(seo + '[aria-pressed=true]');
        I.seeInField(input, phrases);
        I.pressKey('Escape');
        I.seeElement(toggle + ':focus');
        I.dontSeeElementInDOM('#datatableInit_modal .DTE_Body[inert]');
        I.amAcceptingPopups();
        DTE.cancel();
        I.acceptPopup();
    } finally {
        await I.resizeWindow(...size);
        Document.resetPageBuilderMode();
    }
});

Scenario('Priority filters, keyboard folding and SEO field navigation preserve the unsaved draft', async ({ I, DTE, Document }) => {
    Document.setEditorMode('standard');
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 57));
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.clickCss('#pills-dt-datatableInit-fields-tab');
    DTE.fillField('fieldR', '');
    DTE.fillField('fieldS', '');
    I.clickCss('#pills-dt-datatableInit-perex-tab');
    DTE.fillField('htmlData', '');
    I.clickCss('#pills-dt-datatableInit-content-tab');
    await DTE.fillCkeditor('<h1>Review autotest</h1><p><a href="#">First autotest</a><a href="#">Second autotest</a></p>');
    await openReview(I);
    const snippet = '.wj-editor-review__snippet';
    I.waitForVisible(snippet, 45);
    const seo = '.review-tile[data-filter="seo"]';
    const fold = '[data-section="seo"] .review-fold';
    const counts = await I.grabTextFromAll('.review-tile b');
    I.clickCss(seo);
    I.seeElement(seo + '[aria-pressed="true"]');
    I.dontSeeElement('[data-section="passed"]');
    I.assertDeepEqual(await I.grabTextFromAll('.review-tile b'), counts);
    I.clickCss(fold);
    I.dontSeeElement(snippet);
    I.pressKey('Enter');
    I.waitForVisible(snippet);
    I.seeElement(fold + '[aria-expanded="true"]:focus');
    I.clickCss('button[data-rule="linkEmpty"]');
    I.see('First autotest', '.wj-editor-review__sheet');
    I.see('Second autotest', '.wj-editor-review__sheet');
    I.pressKey('Escape');
    I.seeElement('[data-rule="linkEmpty"]:focus');
    I.clickCss(snippet + ' h4.review-site');
    I.dontSeeElement('.wj-editor-review__sheet');
    const description = '[data-section="seo"] button[data-rule="descriptionMissing"]';
    I.see('Chýba meta popis stránky', description);
    I.clickCss(description);
    I.see('Meta popis', '.wj-editor-review__sheet h3');
    I.seeElement('.wj-editor-review__sheet [data-field="fieldS"]');
    I.pressKey('Tab');
    I.seeElement(recheck + ':focus');
    I.pressKey('Space');
    I.waitForVisible('.wj-editor-review__sheet [data-state="updated"]', 45);
    I.pressKey('Escape');
    I.seeElement(description + ':focus');
    I.seeElement(seo + '[aria-pressed="true"]');
    I.clickCss(snippet + ' .review-pencil[data-field="title"]');
    I.waitForVisible('.wj-review-highlight #DTE_Field_title:focus', 5);
    I.seeElement('#pills-dt-datatableInit-basic-tab.active');
    I.seeElement('.wj-editor-review');
    I.waitForInvisible('.wj-review-highlight', 5);
    I.see('Doplniť meta popis', snippet + ' .review-add[data-field="fieldS"]');
    I.clickCss(snippet + ' .review-add[data-field="fieldS"]');
    I.waitForVisible('.wj-review-highlight #DTE_Field_fieldS:focus', 5);
    I.seeInField('#DTE_Field_fieldS', '');
    DTE.fillField('fieldS', 'Review description autotest');
    I.waitForVisible('.wj-editor-review.is-stale', 5);
    I.clickCss('.review-refresh');
    I.waitForInvisible('.wj-editor-review.is-stale', 45);
    I.seeElement('.review-refresh:focus');
    I.see('Review description autotest', snippet);
    I.dontSeeElement(description);
    const lengthRow = '[data-section="seo"] button[data-rule="descriptionLength"]';
    I.see('Meta popis je príliš krátky', lengthRow + ' strong');
    I.see('120–160 znakov', lengthRow + ' small');
    I.seeElement(snippet + ' .review-pencil[data-field="fieldS"]');
    I.clickCss(lengthRow);
    I.clickCss('.wj-editor-review__sheet [data-field="fieldS"]');
    I.waitForVisible('.wj-review-highlight #DTE_Field_fieldS:focus', 5);
    I.see('Meta popis', '.wj-editor-review__sheet h3');
    I.clickCss('.wj-editor-review__sheet .review-square');
    I.seeElement(lengthRow + ':focus');
    I.seeElement(seo + '[aria-pressed="true"]');
    I.clickCss(seo);
    I.seeElement('[data-section="passed"]');
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
    Document.resetPageBuilderMode();
});

for (const mode of ['standard', 'pageBuilder']) {
    Scenario('Key phrases highlight the second exact occurrence in ' + mode, async ({ I, DTE, Document, a11y }) => {
        const builder = mode === 'pageBuilder';
        const id = process.env.CODECEPT_REVIEW_DOC || (builder ? 57 : 25);
        const html = '<p>Autotest fráza C, autotest fráza C#, autotest fráza C++ a druhá autotest <strong>fráza C++</strong>.</p>';
        const metric = 'button[data-metric="phraseCount"]';
        const input = '.wj-editor-review__phrase input';
        const match = '.wj-editor-review__match';
        Document.setEditorMode(mode);
        I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + id);
        DTE.waitForEditor();
        DTE.waitForCkeditor();
        if (builder) {
            I.switchTo('#DTE_Field_data-pageBuilderIframe');
            I.waitForElement('#wjInline-docdata [data-ckeditor-instance]', 15);
            await I.executeScript((root, content) => new Promise(resolve => {
                const block = document.querySelector('#wjInline-docdata [data-ckeditor-instance]');
                window.CKEDITOR.instances[block.dataset.ckeditorInstance].setData(content, resolve);
            }), html);
            I.switchTo();
        } else await DTE.fillCkeditor(html);
        const content = () => I.executeScript(useBuilder => {
            if (!useBuilder) return window.ckEditorInstance.getData();
            const frame = document.getElementById('DTE_Field_data-pageBuilderIframe').contentWindow;
            const block = frame.document.querySelector('#wjInline-docdata [data-ckeditor-instance]');
            return frame.CKEDITOR.instances[block.dataset.ckeditorInstance].getData();
        }, builder);
        const original = await content();
        await openReview(I);
        I.waitForVisible('.wj-editor-review__snippet', 45);
        I.clickCss('.review-key');
        I.seeElement(input + ':focus');
        I.see('čítačka obrazovky', '.wj-editor-review__phrase');
        I.fillField(input, 'autotest fraza C++, AUTOTEST fraza C++');
        I.seeTextEquals('Kľúčové frázy (1)', '.review-key');
        I.fillField(input, 'autotest fraza C++, bez výskytu autotest');
        I.seeTextEquals('Kľúčové frázy (2)', '.review-key');
        I.pressKey('Tab');
        I.seeElement('.review-key:focus');
        I.pressKey(['Shift', 'Tab']);
        I.seeElement(input + ':focus');
        I.pressKey('Enter');
        I.waitForVisible('.wj-editor-review:not(.is-stale) .wj-editor-review__results:not([aria-busy]) ' + metric, 45);
        I.clickCss(metric);
        const title = '.wj-editor-review__phrase-title';
        I.seeTextEquals('0', 'div' + title + ' .wj-editor-review__occurrences b');
        I.seeTextEquals('2', 'summary' + title + ' .wj-editor-review__occurrences b');
        I.seeNumberOfElements(title + ' .wj-editor-review__places > span', 8);
        I.see('áno', 'summary' + title + ' .wj-editor-review__places > span:last-child');
        I.pressKey('Tab');
        I.seeElement(recheck + ':focus');
        I.pressKey('Tab');
        I.seeElement('summary.wj-editor-review__phrase-title:focus');
        I.pressKey('Enter');
        I.waitForVisible(match + ' mark');
        I.seeNumberOfElements(match + ' mark', 2);
        I.seeElement(match + ' .review-focus-source[aria-label="Ukázať v obsahu · autotest fraza C++ · 2 zo 2"]');
        I.pressKey(['Shift', 'Tab']);
        I.seeElement(recheck + ':focus');
        I.pressKey('Enter');
        I.waitForVisible('.wj-editor-review__sheet [data-state="updated"]', 45);
        I.seeElement(recheck + ':focus');
        I.seeNumberOfElements(match + ' mark', 2);
        await a11y.check('.wj-editor-review');
        I.click(locate(match).last().find('.review-focus-source'));
        I.waitForFunction(([useBuilder]) => {
            const frame = useBuilder ? document.getElementById('DTE_Field_data-pageBuilderIframe').contentWindow
                : window.ckEditorInstance.editable().$.ownerDocument.defaultView;
            const range = frame.CSS.highlights.get('wj-phrase')?.values().next().value;
            return range?.toString() === 'autotest fráza C++' && range.endContainer.parentElement.tagName === 'STRONG';
        }, [builder], 5);
        I.assertEqual(await content(), original);
        I.pressKey('Escape');
        I.seeElement(metric + ':focus');
        I.amAcceptingPopups();
        DTE.cancel();
        I.acceptPopup();
        Document.resetPageBuilderMode();
    });
}

Scenario('Recheck updates the introduction, phrase matches and image rule without saving HTML', async ({ I, DTE, Document }) => {
    Document.setEditorMode('html');
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=' + (process.env.CODECEPT_REVIEW_DOC || 25));
    DTE.waitForEditor();
    I.clickCss('#pills-dt-datatableInit-content-tab');
    I.waitForVisible('.DTE_Field_Name_data .CodeMirror-code pre.CodeMirror-line', 15);
    const html = '<h1>Review autotest</h1>\n<p>Orange získal ocenenie.</p>\n<p><img src="/admin/v9/dist/images/favicon-cms.ico"></p>';
    const draft = value => I.executeScript(text => window['codemirror_' + window.ckEditorInstance.id].setValue(text), value);
    const sheet = '.wj-editor-review__sheet';
    const seo = '.review-tile[data-filter="seo"]';
    const metric = 'button[data-metric="phraseCount"]';
    const introduction = 'button[data-rule="phraseIntro"]';
    const repeat = async (state = 'stale') => {
        I.waitForVisible(sheet + ' [data-state="' + state + '"]', 5);
        I.clickCss(recheck);
        await I.waitForVisible(reviewed + ' .wj-editor-review__snippet', 45);
    };
    await draft(html);
    await openReview(I);
    I.waitForVisible(reviewed + ' .wj-editor-review__snippet', 45);
    I.clickCss('.review-key');
    I.fillField('.wj-editor-review__phrase input', 'Orange získal');
    I.pressKey('Enter');
    I.waitForVisible(reviewed + ' ' + metric, 45);
    const count = await I.grabTextFrom(seo + ' b');
    I.clickCss(metric);
    I.clickCss('summary.wj-editor-review__phrase-title');
    I.see('Orange získal', sheet + ' mark');
    await draft(html.replace('Orange získal', 'Orange opäť získal'));
    await repeat();
    I.seeTextEquals('0', sheet + ' .wj-editor-review__occurrences b');
    I.seeNumberOfElements(sheet + ' .wj-editor-review__places > span', 4);
    I.dontSeeElementInDOM(sheet + ' .wj-editor-review__match');
    I.dontSee('Problém bol odstránený.', sheet);
    I.pressKey('Escape');
    I.seeElement(metric + ':focus');
    I.seeTextEquals(String(Number(count) + 1), seo + ' b');
    I.clickCss(seo);
    I.clickCss(introduction);
    const phrases = sheet + ' .wj-editor-review__checked-phrases';
    I.see('Orange získal', phrases);
    I.dontSeeElement(phrases + ' .is-found');
    await draft(html);
    await repeat();
    I.see('Problém bol odstránený.', sheet + ' [role=status]');
    I.see('Splnené', sheet + ' .wj-editor-review__result');
    I.see('Orange získal', phrases + ' .is-found');
    await draft(html.replace('Orange získal', 'Orange opäť získal'));
    await repeat();
    const result = sheet + ' .wj-editor-review__result';
    const notice = sheet + ' [role=status]';
    I.seeTextEquals('Nesplnené', result + ' strong');
    I.seeTextEquals('0 zo 1', result + ' b');
    await draft(html);
    const headers = /\/admin\/rest\/web-pages\/http-headers(?:\?|$)/;
    let requests = 0;
    await I.mockRoute(headers, route => {
        const request = route.request();
        if (request.method() !== 'POST' || request.headers()['x-webjet-review'] !== 'true') return route.continue();
        requests++;
        return requests === 1 ? route.abort() : route.continue();
    });
    try {
        await repeat();
    } finally {
        await I.stopMockingRoute(headers);
    }
    I.assertEqual(requests, 1);
    I.seeTextEquals('HTTP pravidlá indexovania sa nepodarilo overiť.', notice);
    I.seeTextEquals('Splnené', result + ' strong');
    I.seeTextEquals('1 zo 1', result + ' b');
    await repeat('partial');
    I.seeTextEquals('Aspoň jedna fráza v úvodnom odseku · Problém bol odstránený.', notice);
    I.seeTextEquals('Splnené', result + ' strong');
    I.seeTextEquals('1 zo 1', result + ' b');
    await repeat('resolved');
    I.seeTextEquals('Splnené · Nájdené kľúčové frázy 1 zo 1', notice);
    I.pressKey('Escape');
    I.seeElement(seo + '[aria-pressed="true"]:focus');
    I.dontSeeElement(introduction);
    I.seeTextEquals(count, seo + ' b');
    I.clickCss(seo);
    I.click('Obrázok nemá textovú alternatívu', '.wj-editor-review__results');
    const fixed = html.replace('<img ', '<img alt="Ikona WebJET CMS" ');
    await draft(fixed);
    await repeat();
    I.dontSeeElement(sheet);
    I.see('Obrázok nemá textovú alternatívu · Problém bol odstránený.', '.wj-editor-review__status');
    I.assertEqual(await I.executeScript(() => window['codemirror_' + window.ckEditorInstance.id].getValue()), fixed);
    I.amAcceptingPopups();
    DTE.cancel();
    I.acceptPopup();
    Document.resetPageBuilderMode();
});
