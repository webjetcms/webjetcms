Feature('webpages.pagebuilder');

const assert = require('assert');

Before(({ I, login }) => {
    login('admin');
});

Scenario('history version retains the Page Builder content and toolbar', async ({ I, DTE, DT, Document }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('#wjInline-docdata.pb-wrapper', 10);
    I.switchTo();

    I.clickCss('#pills-dt-datatableInit-history-tab');
    DT.waitForLoader('datatableFieldDTE_Field_editorFields-history');
    const historyRow = locate('#datatableFieldDTE_Field_editorFields-history tbody tr').at(2);
    I.waitForVisible(historyRow, 10);
    const historyId = await I.grabAttributeFrom(historyRow, 'id');
    I.click(historyRow.find('td').first());
    I.clickCss('#pills-dt-datatableInit-history .buttons-history-edit');

    // Wait for the history document, so the old iframe cannot satisfy the content assertions.
    I.waitForFunction(([id]) => {
        const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe')?.contentWindow;
        return frame && new URLSearchParams(frame.location.search).get('historyid') === id && frame.document.readyState === 'complete';
    }, [historyId], 15);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('#wjInline-docdata.pb-wrapper', 10);
    I.see('Suspendisse interdum dolor justo', '#wjInline-docdata');
    I.seeElement('#inlineEditorToolbarTop .cke_inner');
    I.switchTo();
    DTE.cancel();
});

Scenario('nested and unsupported inline hosts preserve content through Page Builder mode switching', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe')?.contentWindow.pageBuilderReady === true, [], 20);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.selectOption('.exit-inline-editor select', 'html');
    I.switchTo();
    I.waitForVisible('.CodeMirror', 10);
    const source = '<section><div class="container"><div class="row"><div class="col-12 pb-not-editable pb-always-mark">' +
        '<div id="unsupported-hosts-autotest" class="pb-editable"><h2>Mobile network autotest</h2>' +
        '<p id="nested-paragraph-autotest" class="pb-editable lead">Coverage autotest</p><ul>' +
        '<li id="unsupported-item-autotest" class="pb-editable">First item autotest</li>' +
        '<li class="pb-editable">Second item autotest</li></ul>' +
        '<table><tbody><tr><td class="pb-editable">Cell autotest</td></tr></tbody></table></div>' +
        '<p id="following-host-autotest" class="pb-editable">Following paragraph autotest</p>' +
        '</div></div></div></section>';
    await I.executeScript(html => document.querySelector('.CodeMirror').CodeMirror.setValue(html), source);

    for (let round = 0; round < 2; round++) {
        I.clickCss('#DTE_Field_data-editorTypeSelector button');
        I.click(locate('.dropdown-item').withText('Page Builder'));
        I.waitForFunction(() => {
            const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe')?.contentWindow;
            return frame?.pageBuilderReady === true && frame.document.body.inert === false &&
                frame.document.querySelector('#unsupported-hosts-autotest') !== null;
        }, [], 20);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        const state = await I.executeScript(() => ({
            unsupportedEditors: document.querySelectorAll('#unsupported-hosts-autotest li[data-ckeditor-instance], #unsupported-hosts-autotest td[data-ckeditor-instance]').length,
            nestedEditors: document.querySelectorAll('#unsupported-hosts-autotest [data-ckeditor-instance]').length,
            nestedMarkers: document.querySelectorAll('#unsupported-hosts-autotest .pb-editable, #unsupported-hosts-autotest .pb-content').length,
            parentReady: CKEDITOR.instances[document.querySelector('#unsupported-hosts-autotest').dataset.ckeditorInstance]?.status === 'ready',
            followingReady: CKEDITOR.instances[document.querySelector('#following-host-autotest').dataset.ckeditorInstance]?.status === 'ready'
        }));
        I.assertEqual(state.unsupportedEditors, 0, 'Unsupported elements must not become independent editors');
        I.assertEqual(state.nestedEditors + state.nestedMarkers, 0, 'The parent must own its content without nested editor markers');
        I.assertTrue(state.parentReady && state.followingReady, 'The containing editor and subsequent regions must be ready');
        I.see('Second item autotest', '#unsupported-hosts-autotest');
        I.see('Cell autotest', '#unsupported-hosts-autotest');
        if (round === 0) {
            I.click('#unsupported-item-autotest');
            I.pressKey('End');
            I.type(' edited');
            I.click('#nested-paragraph-autotest');
            I.pressKey('End');
            I.pressKey('Enter');
            I.type('New list item autotest');
            I.clickCss('#wjInlineCkEditorToolbarElement a.cke_button__bulletedlist');
        }
        I.see('First item autotest edited', '#unsupported-item-autotest');
        I.see('New list item autotest', '#unsupported-hosts-autotest li.lead');
        I.dontSeeElementInDOM('#unsupported-hosts-autotest .pb-editable');
        I.selectOption('.exit-inline-editor select', 'html');
        I.switchTo();
        I.waitForVisible('.CodeMirror', 10);
        const content = await I.executeScript(() => {
            const html = document.querySelector('.CodeMirror').CodeMirror.getValue();
            const doc = new DOMParser().parseFromString(html, 'text/html');
            return {
                text: doc.querySelector('#unsupported-item-autotest').textContent,
                markedItems: doc.querySelectorAll('#unsupported-hosts-autotest li.pb-editable').length,
                nestedParagraphClass: doc.querySelector('#nested-paragraph-autotest').className,
                independentEditors: doc.querySelectorAll('#unsupported-hosts-autotest.pb-editable, #following-host-autotest.pb-editable').length,
                hasEditorAttributes: /data-ckeditor-instance|contenteditable/.test(html)
            };
        });
        I.assertEqual(content.text, 'First item autotest edited', 'Edits through the parent editor must survive serialization');
        I.assertEqual(content.markedItems, 0, 'List commands must not inherit redundant editor markers');
        I.assertEqual(content.nestedParagraphClass, 'lead', 'Formatting classes must survive editor marker cleanup');
        I.assertEqual(content.independentEditors, 2, 'Independent editable regions must retain their markers');
        I.assertFalse(content.hasEditorAttributes, 'Runtime editor attributes must not enter saved HTML');
    }
    DTE.cancel();
    Document.resetPageBuilderMode();
});

for (const action of ['move', 'duplicate']) {
    Scenario(`nested column remains editable after ${action} outside its parent editor`, async ({ I, DTE, Document }) => {
        Document.resetPageBuilderMode();
        I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
        DTE.waitForEditor();
        DTE.waitForCkeditor();
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        await I.executeScript(async () => {
            const pb = $('#wjInline-docdata').data('plugin_ninjaPageBuilder');
            const section = $('<section class="nested-columns-autotest"><div class="container"><div class="row">' +
                '<div id="outer-column-autotest" class="col-12"><p>Outer content autotest</p><div class="row">' +
                '<div id="nested-column-autotest" class="col-6"><p>Nested content autotest</p></div></div></div>' +
                '<div id="destination-column-autotest" class="col-12"><p>Destination autotest</p></div>' +
                '</div></div></section>');
            pb.$wrapper.append(section);
            pb.mark_section(section[0]);
            await initPageBuilderEditors(pb.$wrapper);
        });
        I.dontSeeElementInDOM('#nested-column-autotest .pb-content, #nested-column-autotest [data-ckeditor-instance]');

        I.click('#nested-column-autotest p');
        I.click(locate('.pb-workbench-path button[data-type=column]').last());
        I.click('.pb-workbench [data-pb-action=more]');
        I.waitForVisible(`.pb-workbench [data-pb-action=${action}]`, 10);
        I.click(`.pb-workbench [data-pb-action=${action}]`);
        I.switchTo();
        I.waitForFunction(() => {
            const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe').contentWindow;
            return frame.pageBuilder.ui.insertPoints.some(point =>
                point.type === 'column' && point.previous?.id === 'destination-column-autotest');
        }, [], 10);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        await I.executeScript(() => {
            const point = window.pageBuilder.ui.insertPoints.find(point =>
                point.type === 'column' && point.previous?.id === 'destination-column-autotest');
            point.button.attr('data-autotest-column-destination', 'true');
            point.button[0].focus();
        });
        I.click('[data-autotest-column-destination]');

        const contentSelector = '#destination-column-autotest + .pb-column > .pb-column__content';
        I.switchTo();
        I.waitForFunction(([selector]) => {
            const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe').contentWindow;
            const content = frame.document.querySelector(selector);
            const editor = frame.CKEDITOR.instances[content?.dataset.ckeditorInstance];
            return editor?.status === 'ready' && editor.element.$ === content && content.isContentEditable;
        }, [contentSelector], 20);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.dontSeeElementInDOM('.nested-columns-autotest [data-ckeditor-instance] [data-ckeditor-instance]');
        I.click(`${contentSelector} p`);
        I.pressKey('End');
        I.type(' edited');
        I.see('Nested content autotest edited', contentSelector);

        const saved = await I.executeScript(() => {
            const html = window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data;
            const doc = new DOMParser().parseFromString(html, 'text/html');
            const destination = doc.querySelector('#destination-column-autotest').nextElementSibling;
            const source = doc.querySelector('#outer-column-autotest #nested-column-autotest');
            return {
                destinationText: destination.textContent.trim(),
                sourceText: source?.textContent.trim() || null,
                hasEditorAttributes: /data-ckeditor-instance|contenteditable/.test(doc.querySelector('.nested-columns-autotest').outerHTML)
            };
        });
        I.assertEqual(saved.destinationText, 'Nested content autotest edited', 'The independent editor must serialize the edited content');
        I.assertEqual(saved.sourceText, action === 'duplicate' ? 'Nested content autotest' : null, 'Duplicating must preserve the original content independently');
        I.assertFalse(saved.hasEditorAttributes, 'Runtime editor attributes must not enter saved HTML');
        I.switchTo();
        DTE.cancel();
        Document.resetPageBuilderMode();
    });
}

Scenario('failed Page Builder initialization allows HTML recovery through the parent selector', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    const routePattern = '**/*inlineEditorAdmin=true*';
    const failInitialization = async route => {
        const response = await route.fetch();
        const body = await response.text();
        assert.ok(body.includes('initializePageBuilder();'), 'The response must contain the Page Builder startup');
        // Fail during the real initialization, after it makes the iframe body inert.
        await route.fulfill({response, body: body.replace('initializePageBuilder();', 'CKEDITOR.inline = () => null; initializePageBuilder();')});
    };
    await I.mockRoute(routePattern, failInitialization, {times: 1});
    try {
        I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
        DTE.waitForEditor();
        I.waitForFunction(() => {
            const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe');
            return frame?.contentWindow.pageBuilderReady === false && frame.contentDocument.body.inert === true &&
                frame.contentDocument.querySelector('div.exit-inline-editor select') !== null;
        }, 20);
        I.waitForVisible('#DTE_Field_data-editorTypeSelector .bootstrap-select > button.dropdown-toggle', 15);
        const preservedHtml = await I.executeScript(() => webpagesDatatable.EDITOR.field('data').s.opts._input.val());
        assert.ok(preservedHtml.includes('Suspendisse interdum dolor justo'), 'The preserved HTML must contain the original page');

        // Use the visible control: calling switchEditorType directly would miss an inaccessible selector.
        I.clickCss('#DTE_Field_data-editorTypeSelector .bootstrap-select > button.dropdown-toggle');
        I.click(locate('.dropdown-item').withText('HTML editor'));
        I.waitForText('Obnoviť HTML?', 10, '.toast-title');
        I.clickCss('button[id^="confirmationNo"]');
        I.waitForInvisible('.toast-title', 10);
        I.assertEqual(await I.grabValueFrom('#DTE_Field_data-editorTypeSelector select'), 'pageBuilder');
        I.seeElement('#DTE_Field_data-pageBuilderIframe');

        I.clickCss('#DTE_Field_data-editorTypeSelector .bootstrap-select > button.dropdown-toggle');
        I.click(locate('.dropdown-item').withText('HTML editor'));
        I.waitForText('Obnoviť HTML?', 10, '.toast-title');
        I.click('Obnoviť HTML', 'button[id^="confirmationYes"]');
        I.waitForVisible('.CodeMirror', 10);
        I.waitForFunction(([html]) => document.querySelector('.CodeMirror')?.CodeMirror.getValue() === html, [preservedHtml], 10);
        I.dontSeeElement('#DTE_Field_data-pageBuilderIframe');
        DTE.cancel();
        Document.resetPageBuilderMode();
    } finally {
        await I.stopMockingRoute(routePattern, failInitialization);
    }
});

Scenario('overenie zobrazenia podla sablony', async ({I, DTE, Document}) => {

    //reset PB settings
    Document.resetPageBuilderMode();

    //stranka s PB
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();

    I.waitForElement("#DTE_Field_data-pageBuilderIframe", 10);
    I.waitForElement("div.exit-inline-editor", 10);
    I.waitForElement("#trEditor div.wysiwyg", 30);
    I.waitForInvisible("#trEditor div.wysiwyg_textarea", 30);

    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForElement("div.exit-inline-editor", 10);
    var value = await I.grabValueFrom({css: "div.exit-inline-editor select"});
    I.assertEqual(value, "pageBuilder", "Expected editor type selector to have value 'pageBuilder'");

    I.seeElement("div.cke_inner");
    I.see("Odstavec a zarovnanie");
    I.waitForElement("#wjInline-docdata.pb-wrapper", 10);

    //over moznost prepnutia editora
    I.selectOption({css: "div.exit-inline-editor select"}, "");
    I.wait(2);

    I.switchTo();

    I.waitForInvisible("#trEditor div.wysiwyg", 10);
    I.seeElement("#trEditor div.wysiwyg_textarea");

    //otvor stranku kde nie je PB
    DTE.cancel();
    I.click("Produktová stránka - B verzia");
    DTE.waitForEditor();
    I.wait(5);

    I.waitForText("Štandardný", 10, "div.exit-inline-editor button .filter-option-inner-inner");
    I.dontSee("Page Builder", "div.exit-inline-editor button .filter-option-inner-inner");
    I.clickCss("div.exit-inline-editor button");
    I.dontSee("Page Builder", "ul.dropdown-menu.inner.show li a span");
    I.pressKey(['Escape']);
    I.dontSeeElement("#trEditor div.wysiwyg");
    I.seeElement("#trEditor div.wysiwyg_textarea");

    //
    I.say("reload page and check if PB is still NOT active");
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();
    I.wait(5);
    I.dontSeeElement("#trEditor div.wysiwyg");
    I.seeElement("#trEditor div.wysiwyg_textarea");

    //reset PB settings
    Document.resetPageBuilderMode();
});

Scenario('reopened Page Builder keeps live HTML when editor styles load slowly', async ({I, DTE, Document, Apps}) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    DTE.cancel();
    I.fillField('#tree-doc-id', '57');
    I.pressKey('Enter');
    DTE.waitForEditor();
    DTE.waitForCkeditor();

    const stylesheet = '**/webjetcomponents/samples/contents.css*';
    let delayedRequests = 0;
    const slowStylesheet = async route => {
        delayedRequests++;
        // Simulate an iframe stylesheet arriving after the old 500 ms mode switch.
        await new Promise(resolve => setTimeout(resolve, 1200));
        await route.continue();
    };
    await I.mockRoute(stylesheet, slowStylesheet);
    try {
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.click(locate('[data-ckeditor-instance][contenteditable="true"]').first());
        I.type('autotest slow switch');
        const html = await I.executeScript(() => getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
        assert.ok(html.includes('autotest slow switch'));
        I.selectOption('.exit-inline-editor select', 'html');
        I.switchTo();
        I.waitForVisible('.CodeMirror-code pre.CodeMirror-line', 10);
        // Lines can overflow a zero-sized CodeMirror. Check the editor itself when the switch completes.
        const source = await I.executeScript(async () => {
            await webpagesDatatable.EDITOR.field('data').s.opts.wjeditorReadyPromise;
            const editor = document.querySelector('.CodeMirror');
            return {html: editor.CodeMirror.getValue(), visible: editor.clientWidth > 0 && editor.clientHeight > 0};
        });
        assert.ok(source.visible, 'The source editor must be visible as soon as the mode switch finishes');
        assert.ok(source.html === html, 'The complete HTML must match the live Page Builder content');

        Apps.switchEditor('standard');
        DTE.waitForCkeditor();
        Apps.switchEditor('html');
        I.waitForVisible('.CodeMirror-code pre.CodeMirror-line', 10);
        assert.ok(await I.executeScript(() => document.querySelector('.CodeMirror').CodeMirror.getValue().includes('autotest slow switch')));
        assert.ok(delayedRequests > 0, 'The WYSIWYG stylesheet must have loaded through the slow route');
        I.amAcceptingPopups();
        DTE.cancel();
    } finally {
        await I.stopMockingRoute(stylesheet, slowStylesheet);
        Document.resetPageBuilderMode();
    }
});

Scenario('bug - prepnutie editora', async ({I, DTE, Apps, Document}) => {
    //bug: nacitam do editora stranku, prepnem na Standardny editor, prepnem do HTML kodu, ulozim
    //otvorim inu stranku, prepnem editor na Standardny a vidim stary text

    //reset PB settings
    Document.resetPageBuilderMode();

    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();
    I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe')?.contentWindow.pageBuilderReady === true, [], 20);

    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('div.exit-inline-editor select', 10);
    I.selectOption({css: "div.exit-inline-editor select"}, "");
    I.switchTo();
    I.waitForVisible('.cke_wysiwyg_frame.cke_reset', 20);
    Apps.switchEditor('html');
    const html = await I.executeScript(() => document.querySelector('.CodeMirror').CodeMirror.getValue());
    assert.ok(html.includes('Suspendisse interdum dolor justo, ac venenatis massa'), 'The HTML editor must retain the complete page, including content outside its virtual viewport');

    I.switchTo();
    DTE.cancel();

    //otvor druhu stranku a over zobrazeny kod
    I.click("Produktová stránka - multi");
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.waitForVisible('.cke_wysiwyg_frame.cke_reset', 20);

    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.dontSee("This is old page");
    I.switchTo();

    Apps.switchEditor('standard');
    I.dontSee("Suspendisse interdum dolor justo, ac venenatis massa");

    //reset PB settings
    Document.resetPageBuilderMode();
});

Scenario('switching back to Page Builder resets the canvas scroll', async ({I, DTE, Document}) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe')?.contentWindow.pageBuilderReady === true, 20);

    for (const mode of ['html', '']) {
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        const previousScroll = await I.executeScript(() => {
            window.scrollTo({top: document.documentElement.scrollHeight, behavior: 'instant'});
            return window.scrollY;
        });
        I.assertAbove(previousScroll, 0, 'The page must be scrolled before switching editor modes');
        I.selectOption('#DTE_Field_data-editorTypeSelector select', mode);
        I.switchTo();
        I.waitForVisible(mode === 'html' ? '.CodeMirror' : '.cke_wysiwyg_frame', 10);
        I.clickCss('#DTE_Field_data-editorTypeSelector button');
        I.click(locate('.dropdown-item').withText('Page Builder'));
        I.waitForVisible('#DTE_Field_data-pageBuilderIframe', 10);
        I.waitForFunction(() => {
            const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe').contentWindow;
            const elements = Array.from(frame.document.querySelectorAll('#wjInline-docdata [data-ckeditor-instance]'));
            return elements.length > 0 && elements.every(element => frame.CKEDITOR.instances[element.dataset.ckeditorInstance]?.status === 'ready');
        }, 20);
        const scroll = await I.executeScript(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').contentWindow.scrollY);
        I.assertTrue(scroll <= 1, 'Returning from ' + (mode || 'standard') + ' mode must show the top of the page, actual scroll: ' + scroll);
    }

    DTE.cancel();
    Document.resetPageBuilderMode();
});

Scenario('bug - zobrazenie standardny po prepnuti a zatvoreni okna', async ({I, DTE, Document}) => {
    //bug: ked prepnem z PB na standardny, zatvorim okno, otvorim, tak sa prepinac nezobrazi
    //overit aj to, ze sa nezobrazi na stranke, kde nie je PB zapnute

    //reset PB settings
    Document.resetPageBuilderMode();
    const modeSelector = "#DTE_Field_data-editorTypeSelector .bootstrap-select > button.dropdown-toggle";

    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();

    I.waitForElement("#DTE_Field_data-pageBuilderIframe", 10);
    I.waitForElement("#DTE_Field_data-editorTypeSelector select", 10);
    // Selecting an option programmatically can bypass the inert state during Page Builder startup.
    I.waitForFunction(() => {
        const frame = document.querySelector("#DTE_Field_data-pageBuilderIframe");
        return frame?.contentWindow.pageBuilderReady === true && frame.contentDocument.body.inert !== true;
    }, [], 20);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForElement("div.exit-inline-editor", 10);
    I.selectOption({css: "div.exit-inline-editor select"}, "");
    I.switchTo();
    I.waitForInvisible("#DTE_Field_data-pageBuilderIframe", 10);
    I.waitForVisible("#trEditor div.wysiwyg_textarea", 10);
    // Closing before the asynchronous mode switch finishes prevents its preference from being saved.
    I.waitForFunction(() => window.editorTypeForced === "" && window.jQuery.active === 0, [], 20);

    DTE.cancel();

    I.click("Produktová stránka - PageBuilder");
    DTE.waitForEditor();
    I.waitForVisible(modeSelector, 10);

    DTE.cancel();

    //
    I.say("stranka bez pagebuildera");
    I.click("Produktová stránka - B verzia");
    DTE.waitForEditor();
    I.waitForVisible(modeSelector, 10);
    I.clickCss(modeSelector);
    I.dontSee("Page Builder", "ul.dropdown-menu.inner.show li a span");
    I.pressKey(['Escape']);

    DTE.cancel();

    //
    I.say("otvor znova PB a over, ze mame selector aj s moznostou PageBuilder");
    I.click("Produktová stránka - PageBuilder");
    DTE.waitForEditor();
    I.waitForVisible(modeSelector, 10);
    I.clickCss(modeSelector);
    I.see("Page Builder", "ul.dropdown-menu.inner.show li a span");
    I.pressKey(['Escape']);

    //reset PB settings
    Document.resetPageBuilderMode();
});

Scenario('bug - nova stranka sablona podla priecinka', async ({I, DT, DTE, Document}) => {
    Document.resetPageBuilderMode();
    I.amOnPage("/admin/v9/webpages/web-pages-list/?groupid=0");
    DT.waitForLoader();
    I.jstreeNavigate(["Test stavov", "Page Builder"]);
    I.click("Page Builder", "#datatableInit_wrapper");

    //tato stranka nema PB
    DTE.waitForEditor();
    I.wait(5);
    I.dontSeeElement("#DTE_Field_data-pageBuilderIframe");
    I.waitForElement("div.exit-inline-editor", 10);
    I.clickCss("div.exit-inline-editor button");
    I.dontSee("Page Builder", "ul.dropdown-menu.inner.show li a span");
    I.pressKey(['Escape']);
    DTE.cancel();

    //
    I.say("skusim novu stranku, ta musi mat PB option v selecte");
    I.click(DT.btn.add_button);
    DTE.waitForEditor();
    I.waitForElement("#pills-dt-datatableInit-basic-tab.active", 10);
    I.clickCss("#pills-dt-datatableInit-content-tab");
    I.waitForVisible("#DTE_Field_data-pageBuilderIframe", 5);

    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForElement("div.exit-inline-editor", 10);
    var value = await I.grabValueFrom({css: "div.exit-inline-editor select"});
    I.assertEqual(value, "pageBuilder", "Expected editor type selector to have value 'pageBuilder'");
    I.switchTo();

    DTE.cancel();
});

function openStyleModal(I, colSelector=".col-3") {
    I.waitForElement("#trEditor div.wysiwyg", 10);
    I.waitForInvisible("#trEditor > div.wysiwyg_textarea", 10);

    I.switchTo('#DTE_Field_data-pageBuilderIframe');

    I.waitForElement("div.cke_inner", 10);
    I.seeElement("div.cke_inner");
    I.waitForText("Odstavec a zarovnanie", 10);
    I.see("Odstavec a zarovnanie");

    //
    I.waitForElement("#wjInline-docdata.pb-wrapper", 10);
    I.say("Select a column using the shared toolbar");
    I.click({css: "section:nth-child(1) .container .row "+colSelector+":nth-child(1) :is(h1,h2,h3,h4,p):not(:has(img))"});
    I.click(locate(".pb-workbench-path button[data-type=column]").last());
    I.waitForVisible(".pb-outline[data-type=column]", 10);

    //
    I.say("Open style modal");
    I.click(".pb-workbench [data-pb-action=more]");
    I.click(".pb-workbench [data-pb-action=style]");
    I.waitForElement("#wjInline-docdata.pb-is-modal-open div.pb-modal", 10);
}

function closeStyleModal(I) {
    I.forceClick({css: "#wjInline-docdata.pb-is-modal-open div.pb-modal .pb-modal__footer .pb-modal__footer__button-close"});
    I.dontSeeElement("#wjInline-docdata div.pb-modal");
}

function saveStyleModal(I) {
    I.forceClick({css: "#wjInline-docdata.pb-is-modal-open div.pb-modal .pb-modal__footer .pb-modal__footer__button-save"});
    I.dontSeeElement("#wjInline-docdata div.pb-modal");
}

const pricingListsSelector = "section.prices .card-body ul.list-group";
const duplicableRowFixtureSelector = ".pb-row-duplicable-autotest";
const duplicableRowSelector = duplicableRowFixtureSelector+" > [data-pb-autotest='duplicable-row'].pb-duplicable-element";

function getDuplicableItem(listIndex, itemIndex) {
    return locate(pricingListsSelector)
        .at(listIndex)
        .find("li.pb-duplicable-element:nth-of-type("+itemIndex+")");
}

function openDuplicableToolbar(I, listIndex, itemIndex, action) {
    const item = getDuplicableItem(listIndex, itemIndex);
    I.click(item);
    I.click(".pb-workbench [data-pb-action=more]");
    I.waitForVisible(".pb-workbench [data-pb-action="+action+"]", 10);
}

async function getDuplicableItemTexts(I, listIndex) {
    return await I.executeScript((root, { selector, index }) => {
        const list = document.querySelectorAll(selector)[index];
        if (list == null) return [];

        return Array.from(list.children)
            .filter(item => item.matches("li.pb-duplicable-element"))
            .map(item => Array.from(item.childNodes)
                .filter(node => node.nodeType === Node.TEXT_NODE)
                .map(node => node.textContent.trim())
                .filter(Boolean)
                .join(" "));
    }, { selector: pricingListsSelector, index: listIndex - 1 });
}

async function armDuplicableToolbarMouseupProbe(I, listIndex, itemIndex, action) {
    const armed = await I.executeScript((root, args) => {
        const list = document.querySelectorAll(args.selector)[args.listIndex - 1];
        const item = list && list.querySelector(":scope > li.pb-duplicable-element:nth-of-type("+args.itemIndex+")");
        const button = document.querySelector(".pb-workbench [data-pb-action="+args.action+"]");
        const editable = item && item.closest('[contenteditable="true"]');

        if (button == null || editable == null) return false;

        const probe = {
            button: button,
            editable: editable,
            reached: false
        };
        probe.listener = function(event) {
            if (event.target === probe.button || probe.button.contains(event.target)) {
                probe.reached = true;
            }
        };

        window.pbDuplicableToolbarMouseupProbe = probe;
        editable.addEventListener("mouseup", probe.listener);
        return true;
    }, { selector: pricingListsSelector, listIndex, itemIndex, action });

    assert.strictEqual(armed, true, "The duplicable toolbar mouseup probe must be armed");
}

async function assertDuplicableToolbarMouseupStopped(I, action) {
    const reachedEditable = await I.executeScript(() => {
        const probe = window.pbDuplicableToolbarMouseupProbe;
        if (probe == null) return null;

        probe.editable.removeEventListener("mouseup", probe.listener);
        delete window.pbDuplicableToolbarMouseupProbe;
        return probe.reached;
    });

    assert.strictEqual(reachedEditable, false, action+" mouseup must not reach the CKEditor editable");
}

async function openDuplicableElementsPage(I, DTE, Document) {
    Document.resetPageBuilderMode();
    I.resizeWindow(1280, 960);
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.waitForElement("#DTE_Field_data-pageBuilderIframe", 10);
    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    I.waitForElement(pricingListsSelector, 10);

    const fixtureState = await I.executeScript((root, { selector }) => {
        const lists = Array.from(document.querySelectorAll(selector));
        lists.forEach(list => Array.from(list.children).forEach(item => item.classList.add("pb-duplicable")));
        window.pageBuilder.mark_duplicable_elements();

        return {
            listCount: lists.length,
            itemCounts: lists.map(list => list.querySelectorAll(":scope > li.pb-duplicable").length)
        };
    }, { selector: pricingListsSelector });

    assert.strictEqual(fixtureState.listCount, 3, "The pricing fixture must contain three lists");
    assert.deepStrictEqual(fixtureState.itemCounts, [3, 3, 3], "Each pricing list must contain three marked items");
    I.waitForElement(getDuplicableItem(1, 1).find("aside.pb-toolbar"), 10);
}

function getDuplicableRowController(rowIndex, controllerSelector) {
    return {css: duplicableRowSelector+":nth-of-type("+rowIndex+") > "+controllerSelector};
}

function openDuplicableRowToolbar(I, rowIndex, action) {
    I.click(getDuplicableRowController(rowIndex, ".pb-column .column-content p"));
    I.click(locate(".pb-workbench-path button[data-type=row]").last());
    I.click(".pb-workbench [data-pb-action=more]");
    I.waitForVisible(".pb-workbench [data-pb-action="+action+"]", 10);
}

/** Keeps a move/duplicate destination below the sticky editor toolbar before a real pointer click. */
async function clickDuplicableRowTarget(I, rowIndex, controllerSelector) {
    await I.executeScript((root, args) => {
        const row = document.querySelector(args.selector).parentElement;
        const point = window.pageBuilder.ui.insertPoints.find(point =>
            args.after ? point.previous === row : point.next === row);
        point.button.attr('data-autotest-row-destination', 'true');
        point.button[0].focus();
    }, {selector: getDuplicableRowController(rowIndex, controllerSelector).css, after: controllerSelector.includes('append')});
    I.click('[data-autotest-row-destination]');
}

async function getPageBuilderFrame(page) {
    const iframeElement = await page.locator("#DTE_Field_data-pageBuilderIframe").elementHandle();
    assert.ok(iframeElement, "The Page Builder iframe element must exist");

    const frame = await iframeElement.contentFrame();
    assert.ok(frame, "The Page Builder iframe must have a content frame");
    return frame;
}

async function waitForDuplicableRowEditors(I, expectedCount) {
    await I.usePlaywrightTo("wait for independent duplicable row CKEditor instances", async ({ page }) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(args => {
            const rows = Array.from(document.querySelectorAll(args.selector));
            const editorNames = rows.map(row => {
                const editable = row.querySelector(":scope > .pb-column > .pb-column__content");
                return editable && editable.getAttribute("data-ckeditor-instance");
            });
            return rows.length === args.count && editorNames.every((editorName, index) => {
                const editable = rows[index].querySelector(":scope > .pb-column > .pb-column__content");
                const editor = editorName && CKEDITOR.instances[editorName];
                return editor && editor.status === "ready" && editor.element.$ === editable;
            }) && new Set(editorNames).size === args.count;
        }, { selector: duplicableRowSelector, count: expectedCount }, { timeout: 20000 });
    });
}

async function waitForDuplicableRowCount(I, expectedCount) {
    await I.usePlaywrightTo("wait for the duplicable row count", async ({ page }) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(args => document.querySelectorAll(args.selector).length === args.count,
            { selector: duplicableRowSelector, count: expectedCount }, { timeout: 10000 });
    });
}

async function setDuplicableRowEditorData(I, rowIndex, text) {
    await I.usePlaywrightTo("set and wait for duplicable row CKEditor data", async ({ page }) => {
        const frame = await getPageBuilderFrame(page);
        const args = { selector: duplicableRowSelector, rowIndex, text };

        await frame.evaluate(args => {
            const row = document.querySelectorAll(args.selector)[args.rowIndex - 1];
            const editable = row.querySelector(":scope > .pb-column > .pb-column__content");
            const editor = CKEDITOR.instances[editable.getAttribute("data-ckeditor-instance")];
            editor.setData("<p>"+args.text+"</p>");
        }, args);
        await frame.waitForFunction(args => {
            const row = document.querySelectorAll(args.selector)[args.rowIndex - 1];
            const editable = row && row.querySelector(":scope > .pb-column > .pb-column__content");
            const editorName = editable && editable.getAttribute("data-ckeditor-instance");
            const editor = editorName && CKEDITOR.instances[editorName];
            return editor && editor.getData().includes(args.text) && editable.textContent.includes(args.text);
        }, args, { timeout: 10000 });
    });
}

Scenario('check toolbar elements', ({I, DTE, Document}) => {
    //reset PB settings
    Document.resetPageBuilderMode();

    //stranka s PB
    I.resizeWindow(1280, 960);
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();
    I.waitForElement("#DTE_Field_data-pageBuilderIframe", 10);

    openStyleModal(I);
    closeStyleModal(I);

    //
    I.say("Check styles and semantic formats in the Page Builder editor");
    I.clickCss(".cke_button__wjstyles");
    I.waitForVisible(".wj-styles[role=dialog]", 10);
    I.see("Nadpis 1", ".wj-styles__formats");
    I.checkOption(".wj-styles__filters input");
    for (const style of ["baretest1", "Bare TEST 02 bold", "Bare TEST 03", "Bare TEST 04"]) {
        I.fillField(".wj-styles__search", style);
        I.waitForText(style, 10, ".wj-styles__list");
    }
    I.pressKey(['Escape']);
    I.waitForInvisible(".wj-styles", 10);

    I.switchTo();
});

Scenario('duplicable elements toolbar, cleanup and operations', async ({I, DTE, Document}) => {
    await openDuplicableElementsPage(I, DTE, Document);

    const controllerState = await I.executeScript((root, { selector }) => {
        const item = document.querySelectorAll(selector)[0].querySelector(":scope > li.pb-duplicable-element");
        const toolbar = item.querySelector(":scope > aside.pb-toolbar");
        const columnToolbar = item.closest(".pb-column").querySelector(":scope > aside.pb-toolbar");

        return {
            buttonCount: toolbar.querySelectorAll("button.pb-toolbar-button").length,
            hasMove: toolbar.querySelector("button.pb-toolbar-button__move") != null,
            hasDuplicate: toolbar.querySelector("button.pb-toolbar-button__duplicate") != null,
            hasRemove: toolbar.querySelector("button.pb-toolbar-button__remove") != null,
            hasStyle: toolbar.querySelector("button.pb-toolbar-button__style") != null,
            hasResize: toolbar.querySelector("button.pb-toolbar-button__resize") != null,
            hasFavorite: toolbar.querySelector("button.pb-toolbar-button__add_to_favorites") != null,
            highlighterCount: item.querySelectorAll(":scope > aside.pb-highlighter").length,
            plusButtonCount: item.querySelectorAll(":scope > aside.pb-plus-button").length,
            dimmerCount: item.querySelectorAll(":scope > aside.pb-dimmer").length,
            highlighterColor: getComputedStyle(item.querySelector(":scope > aside.pb-highlighter__top")).backgroundColor,
            prependDisplay: getComputedStyle(item.querySelector(":scope > aside.pb-prepend")).display,
            appendDisplay: getComputedStyle(item.querySelector(":scope > aside.pb-append")).display,
            controllersAreNotEditable: Array.from(item.querySelectorAll(":scope > aside"))
                .every(controller => controller.getAttribute("contenteditable") === "false"),
            columnHasStyle: columnToolbar.querySelector("button.pb-toolbar-button__style") != null,
            columnHasFavorite: columnToolbar.querySelector("button.pb-toolbar-button__add_to_favorites") != null
        };
    }, { selector: pricingListsSelector });

    assert.strictEqual(controllerState.buttonCount, 3, "A duplicable toolbar must contain exactly three actions");
    assert.strictEqual(controllerState.hasMove, true, "The move action must be available");
    assert.strictEqual(controllerState.hasDuplicate, true, "The duplicate action must be available");
    assert.strictEqual(controllerState.hasRemove, true, "The remove action must be available");
    assert.strictEqual(controllerState.hasStyle, false, "The style action must not be available");
    assert.strictEqual(controllerState.hasResize, false, "The resize action must not be available");
    assert.strictEqual(controllerState.hasFavorite, false, "The favorite action must not be available");
    assert.strictEqual(controllerState.highlighterCount, 4, "A duplicable element must have four highlighter sides");
    assert.strictEqual(controllerState.plusButtonCount, 2, "A duplicable element must have prepend and append targets");
    assert.strictEqual(controllerState.dimmerCount, 1, "A duplicable element must have one dimmer");
    assert.strictEqual(controllerState.highlighterColor, "rgb(209, 122, 0)", "A duplicable element must use the orange highlighter");
    assert.strictEqual(controllerState.prependDisplay, "none", "The prepend target must stay hidden while idle");
    assert.strictEqual(controllerState.appendDisplay, "none", "The append target must stay hidden while idle");
    assert.strictEqual(controllerState.controllersAreNotEditable, true, "Page Builder controllers must not be editable by CKEditor");
    assert.strictEqual(controllerState.columnHasStyle, true, "The existing column toolbar must keep the style action");
    assert.strictEqual(controllerState.columnHasFavorite, true, "The existing column toolbar must keep the favorite action");

    const cleanState = await I.executeScript((root, { selector }) => {
        const pageBuilder = window.pageBuilder;
        const node = pageBuilder.getClearNode();
        pageBuilder.clearEditorAttributes(node);

        return {
            markerCount: node.find(selector+" > li.pb-duplicable").length,
            runtimeClassCount: node.find(selector+" > li.pb-duplicable-element, "+selector+" > li.pb-grid-element").length,
            controllerCount: node.find(selector+" > li > aside.pb-toolbar, "+selector+" > li > aside.pb-plus-button, "+selector+" > li > aside.pb-highlighter, "+selector+" > li > aside.pb-dimmer").length
        };
    }, { selector: pricingListsSelector });

    assert.strictEqual(cleanState.markerCount, 9, "Clean HTML must preserve all source marker classes");
    assert.strictEqual(cleanState.runtimeClassCount, 0, "Clean HTML must remove Page Builder runtime classes");
    assert.strictEqual(cleanState.controllerCount, 0, "Clean HTML must remove Page Builder controllers");

    openDuplicableToolbar(I, 1, 1, "duplicate");
    await armDuplicableToolbarMouseupProbe(I, 1, 1, "duplicate");
    I.click(".pb-workbench [data-pb-action=duplicate]");
    I.waitForElement("#wjInline-docdata.pb-is-moving-child.pb-is-moving-duplicable-element.pb-is-duplicating", 10);
    await assertDuplicableToolbarMouseupStopped(I, "Duplicate");
    I.dontSeeElement(".cke_reset_all.cke_dialog_container");

    const duplicateTargets = await I.executeScript((root, { selector }) => Array.from(document.querySelectorAll(selector))
        .map(list => list.querySelectorAll(":scope > li.pb-is-duplicable-target").length), { selector: pricingListsSelector });
    assert.ok(duplicateTargets[0] > 0, "Compatible items in the same list must become duplicate targets");
    assert.deepStrictEqual(duplicateTargets.slice(1), [0, 0], "Items with another parent must not become duplicate targets");

    // A forced click verifies that JavaScript also rejects a visually hidden incompatible target.
    I.forceClick(getDuplicableItem(2, 1).find("aside.pb-append"));
    I.seeElement("#wjInline-docdata.pb-is-moving-child.pb-is-moving-duplicable-element.pb-is-duplicating");
    assert.deepStrictEqual(await getDuplicableItemTexts(I, 1), ["Nunc sed purus", "rutrum varius sollicitudin", "vulputate purus"]);
    assert.deepStrictEqual(await getDuplicableItemTexts(I, 2), ["Nunc sed purus", "rutrum varius sollicitudin", "vulputate purus"]);

    I.forceClick(getDuplicableItem(1, 2).find("aside.pb-append"));
    I.waitForElement(getDuplicableItem(1, 4), 10);
    assert.deepStrictEqual(await getDuplicableItemTexts(I, 1), ["Nunc sed purus", "rutrum varius sollicitudin", "Nunc sed purus", "vulputate purus"]);
    I.dontSeeElement("#wjInline-docdata.pb-is-moving-child");
    I.dontSeeElement("li.pb-is-duplicable-target");

    openDuplicableToolbar(I, 1, 4, "move");
    I.click(".pb-workbench [data-pb-action=move]");
    I.waitForElement("#wjInline-docdata.pb-is-moving-child.pb-is-moving-duplicable-element", 10);
    I.dontSeeElement("#wjInline-docdata.pb-is-duplicating");
    I.dontSeeElement(locate(pricingListsSelector).at(2).find("li.pb-is-duplicable-target"));
    I.forceClick(getDuplicableItem(1, 1).find("aside.pb-prepend"));
    assert.deepStrictEqual(await getDuplicableItemTexts(I, 1), ["vulputate purus", "Nunc sed purus", "rutrum varius sollicitudin", "Nunc sed purus"]);

    openDuplicableToolbar(I, 1, 2, "move");
    I.click(".pb-workbench [data-pb-action=move]");
    I.waitForElement("#wjInline-docdata.pb-is-moving-child.pb-is-moving-duplicable-element", 10);
    I.waitForVisible('.pb-workbench [data-pb-action=end-move]', 10);
    const iframeFocused = await I.executeScript(() => document.activeElement.matches('.pb-workbench [data-pb-action=end-move]'));
    assert.strictEqual(iframeFocused, true, "The Page Builder iframe must receive the Escape key");
    I.pressKey("Escape");
    I.dontSeeElement("#wjInline-docdata.pb-is-moving-child");
    I.dontSeeElement("li.pb-is-moving, li.pb-is-duplicable-target");
    assert.deepStrictEqual(await getDuplicableItemTexts(I, 1), ["vulputate purus", "Nunc sed purus", "rutrum varius sollicitudin", "Nunc sed purus"]);

    I.amAcceptingPopups();
    openDuplicableToolbar(I, 1, 4, "remove");
    await armDuplicableToolbarMouseupProbe(I, 1, 4, "remove");
    I.click(".pb-workbench [data-pb-action=remove]");
    I.acceptPopup();
    await assertDuplicableToolbarMouseupStopped(I, "Remove");
    I.dontSeeElement(".cke_reset_all.cke_dialog_container");
    assert.deepStrictEqual(await getDuplicableItemTexts(I, 1), ["vulputate purus", "Nunc sed purus", "rutrum varius sollicitudin"]);

    // Close the editor without saving the DOM-only fixture changes.
    I.switchTo();
    DTE.cancel();
    I.acceptPopup();
});

Scenario('duplicable row toolbar, CKEditor lifecycle and cleanup', async ({I, DTE, Document}) => {
    Document.resetPageBuilderMode();
    I.resizeWindow(1280, 960);
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();
    I.waitForElement("#DTE_Field_data-pageBuilderIframe", 10);
    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    I.waitForElement("#wjInline-docdata.pb-wrapper", 10);

    const fixtureInserted = await I.executeScript((root, { fixtureClass }) => {
        const section = document.querySelector("#wjInline-docdata > section.pb-section");
        if (section == null) return false;

        const fixture = document.createElement("div");
        fixture.className = "container "+fixtureClass;
        fixture.innerHTML = '<div class="row pb-duplicable" data-pb-autotest="duplicable-row">' +
            '<div class="col-12"><p>row-autotest-initial</p></div>' +
            '</div>';
        section.appendChild(fixture);
        window.markPbElements("doc_data");
        return true;
    }, { fixtureClass: duplicableRowFixtureSelector.substring(1) });

    assert.strictEqual(fixtureInserted, true, "The row fixture must be inserted into a Page Builder section");
    I.waitForElement(duplicableRowSelector, 10);
    await waitForDuplicableRowEditors(I, 1);

    const initialState = await I.executeScript((root, { selector }) => {
        const row = document.querySelector(selector);
        const toolbar = row.querySelector(":scope > aside.pb-toolbar");
        const columnToolbar = row.querySelector(":scope > .pb-column > aside.pb-toolbar");
        const leftHighlighter = row.querySelector(":scope > aside.pb-highlighter__left");
        const rightHighlighter = row.querySelector(":scope > aside.pb-highlighter__right");
        const editable = row.querySelector(":scope > .pb-column > .pb-column__content");
        const rowToolbarRect = toolbar.getBoundingClientRect();
        const columnToolbarRect = columnToolbar.getBoundingClientRect();

        return {
            hasRowRuntimeClass: row.classList.contains("pb-row"),
            buttonClasses: Array.from(toolbar.querySelectorAll("button.pb-toolbar-button"))
                .map(button => button.className),
            sourceEditorName: editable.getAttribute("data-ckeditor-instance"),
            editorNames: Object.keys(CKEDITOR.instances),
            columnToolbarCount: row.querySelectorAll(":scope > .pb-column > aside.pb-toolbar").length,
            sideHighlighterWidths: [
                leftHighlighter.getBoundingClientRect().width,
                rightHighlighter.getBoundingClientRect().width
            ],
            controllersHaveNoHorizontalPadding: Array.from(row.querySelectorAll(":scope > aside")).every(controller => {
                const style = getComputedStyle(controller);
                return parseFloat(style.paddingLeft) === 0 && parseFloat(style.paddingRight) === 0;
            }),
            toolbarHandlesOverlap:
                rowToolbarRect.left < columnToolbarRect.right &&
                rowToolbarRect.right > columnToolbarRect.left &&
                rowToolbarRect.top < columnToolbarRect.bottom &&
                rowToolbarRect.bottom > columnToolbarRect.top,
            toolbarHorizontalGap: columnToolbarRect.left - rowToolbarRect.right
        };
    }, { selector: duplicableRowSelector });

    assert.strictEqual(initialState.hasRowRuntimeClass, true, "A duplicable row must retain its Page Builder row identity");
    assert.strictEqual(initialState.buttonClasses.length, 3, "A duplicable row toolbar must contain exactly three actions");
    assert.strictEqual(initialState.buttonClasses.some(classes => classes.includes("pb-toolbar-button__move")), true, "The row move action must be available");
    assert.strictEqual(initialState.buttonClasses.some(classes => classes.includes("pb-toolbar-button__duplicate")), true, "The row duplicate action must be available");
    assert.strictEqual(initialState.buttonClasses.some(classes => classes.includes("pb-toolbar-button__remove")), true, "The row remove action must be available");
    assert.strictEqual(initialState.columnToolbarCount, 1, "The column inside a duplicable row must keep its own toolbar");
    assert.strictEqual(initialState.sideHighlighterWidths.every(width => width === 0), true, "Legacy highlighters must be hidden behind the shared outline");
    assert.strictEqual(initialState.controllersHaveNoHorizontalPadding, true, "Page Builder controllers inside a Bootstrap row must not inherit row gutter padding");
    assert.strictEqual(initialState.toolbarHandlesOverlap, false, "The row and column toolbar handles must not overlap");
    assert.strictEqual(initialState.toolbarHorizontalGap, 0, "Legacy handles must not occupy canvas space");

    openDuplicableRowToolbar(I, 1, "duplicate");
    I.click(".pb-workbench [data-pb-action=duplicate]");
    I.waitForElement("#wjInline-docdata.pb-is-moving-child.pb-is-moving-duplicable-element.pb-is-duplicating", 10);
    await clickDuplicableRowTarget(I, 1, "aside.pb-append");
    await waitForDuplicableRowEditors(I, 2);

    const duplicatedState = await I.executeScript((root, { selector }) => Array.from(document.querySelectorAll(selector)).map(row => {
        const editable = row.querySelector(":scope > .pb-column > .pb-column__content");
        const editorName = editable.getAttribute("data-ckeditor-instance");
        const editor = CKEDITOR.instances[editorName];
        return {
            editorName: editorName,
            editorOwnsElement: editor.element.$ === editable
        };
    }), { selector: duplicableRowSelector });

    assert.strictEqual(duplicatedState.length, 2, "Duplicating a row must create one new row");
    assert.strictEqual(duplicatedState[0].editorName, initialState.sourceEditorName, "The source row must keep its CKEditor instance");
    assert.notStrictEqual(duplicatedState[1].editorName, initialState.sourceEditorName, "The duplicated row must get a distinct CKEditor instance");
    assert.strictEqual(initialState.editorNames.includes(duplicatedState[1].editorName), false, "The duplicated row CKEditor instance must be newly initialized");
    assert.strictEqual(duplicatedState.every(state => state.editorOwnsElement), true, "Each CKEditor instance must own its row content element");

    await setDuplicableRowEditorData(I, 1, "row-autotest-source-edited");
    let editorData = await I.executeScript((root, { selector }) => Array.from(document.querySelectorAll(selector)).map(row => {
        const editable = row.querySelector(":scope > .pb-column > .pb-column__content");
        return CKEDITOR.instances[editable.getAttribute("data-ckeditor-instance")].getData();
    }), { selector: duplicableRowSelector });
    assert.ok(editorData[0].includes("row-autotest-source-edited"), "The source editor must contain its new content");
    assert.ok(editorData[1].includes("row-autotest-initial"), "Editing the source row must not change the duplicated row");

    await setDuplicableRowEditorData(I, 2, "row-autotest-clone-edited");
    editorData = await I.executeScript((root, { selector }) => Array.from(document.querySelectorAll(selector)).map(row => {
        const editable = row.querySelector(":scope > .pb-column > .pb-column__content");
        return CKEDITOR.instances[editable.getAttribute("data-ckeditor-instance")].getData();
    }), { selector: duplicableRowSelector });
    assert.ok(editorData[0].includes("row-autotest-source-edited") && !editorData[0].includes("row-autotest-clone-edited"), "Editing the clone must not change the source row");
    assert.ok(editorData[1].includes("row-autotest-clone-edited") && !editorData[1].includes("row-autotest-source-edited"), "The clone editor must contain only its new content");

    openDuplicableRowToolbar(I, 2, "move");
    I.click(".pb-workbench [data-pb-action=move]");
    I.waitForElement("#wjInline-docdata.pb-is-moving-child.pb-is-moving-duplicable-element", 10);
    I.dontSeeElement("#wjInline-docdata.pb-is-duplicating");
    await clickDuplicableRowTarget(I, 1, "aside.pb-prepend");
    await waitForDuplicableRowEditors(I, 2);

    const movedState = await I.executeScript((root, { selector, removedEditorName }) => {
        const rows = Array.from(document.querySelectorAll(selector));
        return {
            rows: rows.map(row => {
                const editable = row.querySelector(":scope > .pb-column > .pb-column__content");
                const editorName = editable.getAttribute("data-ckeditor-instance");
                const editor = CKEDITOR.instances[editorName];
                return {
                    editorName: editorName,
                    editorData: editor.getData(),
                    editorOwnsElement: editor.element.$ === editable
                };
            }),
            removedEditorExists: CKEDITOR.instances[removedEditorName] != null
        };
    }, { selector: duplicableRowSelector, removedEditorName: duplicatedState[1].editorName });

    assert.ok(movedState.rows[0].editorData.includes("row-autotest-clone-edited"), "The moved row must keep its own content");
    assert.ok(movedState.rows[1].editorData.includes("row-autotest-source-edited"), "The source row content must remain unchanged after moving its sibling");
    assert.notStrictEqual(movedState.rows[0].editorName, duplicatedState[1].editorName, "The moved row must get a new CKEditor instance");
    assert.strictEqual(movedState.rows[1].editorName, initialState.sourceEditorName, "Moving the clone must not replace the source CKEditor instance");
    assert.strictEqual(movedState.rows.every(state => state.editorOwnsElement), true, "Each CKEditor instance must remain bound to its own element after moving a row");
    assert.strictEqual(movedState.removedEditorExists, false, "Moving a row must destroy the CKEditor instance bound to the removed DOM element");

    const cleanState = await I.executeScript((root, { fixtureSelector }) => {
        const saveData = window.getSaveData();
        const docData = saveData.editable.find(item => item.wjAppField === "doc_data");
        const savedPage = document.createElement("div");
        savedPage.innerHTML = docData.data;
        const fixture = savedPage.querySelector(fixtureSelector);
        const rows = Array.from(fixture.querySelectorAll(":scope > .row.pb-duplicable"));

        const runtimeSelector = ".pb-container, .pb-row, .pb-column, .pb-duplicable-element, .pb-grid-element";
        return {
            rowTexts: rows.map(row => row.textContent.trim()),
            markerCount: rows.length,
            runtimeClassCount: (fixture.matches(runtimeSelector) ? 1 : 0) + fixture.querySelectorAll(runtimeSelector).length,
            controllerCount: fixture.querySelectorAll("aside[class^='pb-']").length,
            editorAttributeCount: fixture.querySelectorAll("[data-ckeditor-instance], .editableElement").length
        };
    }, { fixtureSelector: duplicableRowFixtureSelector });

    assert.deepStrictEqual(cleanState.rowTexts, ["row-autotest-clone-edited", "row-autotest-source-edited"], "Saved HTML must use data from each row's own CKEditor instance in the moved order");
    assert.strictEqual(cleanState.markerCount, 2, "Saved HTML must preserve the duplicable marker on both rows");
    assert.strictEqual(cleanState.runtimeClassCount, 0, "Saved HTML must remove Page Builder runtime classes");
    assert.strictEqual(cleanState.controllerCount, 0, "Saved HTML must remove Page Builder controllers");
    assert.strictEqual(cleanState.editorAttributeCount, 0, "Saved HTML must remove CKEditor runtime attributes and classes");

    I.amAcceptingPopups();
    openDuplicableRowToolbar(I, 2, "remove");
    I.click(".pb-workbench [data-pb-action=remove]");
    I.acceptPopup();
    await waitForDuplicableRowEditors(I, 1);
    let removedEditorsState = await I.executeScript((root, editorName) => CKEDITOR.instances[editorName] == null,
        movedState.rows[1].editorName);
    assert.strictEqual(removedEditorsState, true, "Deleting a row must destroy its CKEditor instance");

    openDuplicableRowToolbar(I, 1, "remove");
    I.click(".pb-workbench [data-pb-action=remove]");
    I.acceptPopup();
    await waitForDuplicableRowCount(I, 0);
    I.waitForElement(duplicableRowFixtureSelector+" > .row.pb-row > aside.pb-empty-placeholder", 10);
    I.dontSeeElement(duplicableRowFixtureSelector+" > .pb-duplicable-element");
    removedEditorsState = await I.executeScript((root, editorName) => CKEDITOR.instances[editorName] == null,
        movedState.rows[0].editorName);
    assert.strictEqual(removedEditorsState, true, "Deleting the last row must destroy its CKEditor instance");

    // Close the editor without saving the DOM-only fixture changes.
    I.switchTo();
    DTE.cancel();
    I.acceptPopup();
});

const workbenchFixture = 'section.pb-workbench-autotest';

/** Opens a DOM-only fixture so workbench regressions never publish changes to the demo page. */
async function openWorkbenchFixture(I, DTE, Document) {
    Document.resetPageBuilderMode();
    I.executeScript(() => localStorage.removeItem('webjet.pagebuilder.guides'));
    I.resizeWindow(1440, 1000);
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('.pb-workbench', 20);
    await I.executeScript(() => {
        const section = document.createElement('section');
        section.className = 'pb-workbench-autotest';
        section.innerHTML = '<div class="container"><div class="row">' +
            '<div class="col-12 col-md-6 col-xl-6"><div class="column-content" style="overflow:hidden">' +
            '<h2>Workbench autotest</h2><p class="pb-workbench-copy">Editable text for the workbench autotest. This paragraph must keep its exact wrapping when the structure panel is opened and when guides are hidden.</p>' +
            '<ul><li class="pb-duplicable">First autotest item</li><li class="pb-duplicable">Second autotest item</li></ul></div></div>' +
            '<div class="col-12 col-md-6 col-xl-6"><p>Second autotest column</p></div>' +
            '</div><p class="pb-editable">Standalone autotest text</p></div>';
        // Include the active template's grid classes so the fixture also works with custom selectors.
        const grid = window.pageBuilder.grid;
        const row = section.querySelector('.row');
        if (!$(row).is(grid.row)) row.classList.add(...grid.row_default_class.split(/\s+/).filter(Boolean));
        section.querySelectorAll('.col-12').forEach(column => {
            if (!$(column).is(grid.column)) column.classList.add(...grid.column_default_class.split(/\s+/).filter(Boolean));
        });
        document.querySelector('#wjInline-docdata').prepend(section);
        window.markPbElements('doc_data');
    });
    await I.usePlaywrightTo('wait for the workbench fixture editors', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(selector => Array.from(document.querySelectorAll(selector+' [data-ckeditor-instance]'))
            .length === 3 && Array.from(document.querySelectorAll(selector+' [data-ckeditor-instance]'))
            .every(element => CKEDITOR.instances[element.dataset.ckeditorInstance]?.status === 'ready'), workbenchFixture, {timeout: 20000});
    });
    I.click(workbenchFixture+' .pb-workbench-copy');
    I.waitForVisible('.pb-outline[data-type=column]', 10);
}

/** Keeps the caret far below the inline editor's start and enables customer-template smooth scrolling. */
async function openScrolledWorkbenchFixture(I, DTE, Document) {
    await openWorkbenchFixture(I, DTE, Document);
    I.executeScript(() => {
        const paragraph = document.querySelector('section.pb-workbench-autotest .pb-workbench-copy');
        const spacer = document.createElement('p');
        spacer.textContent = 'Tall content autotest';
        spacer.style.height = '1400px';
        paragraph.before(spacer);
        document.documentElement.style.scrollBehavior = 'smooth';
        window.scrollTo({top: paragraph.getBoundingClientRect().top + scrollY - innerHeight/2, behavior: 'instant'});
    });
    I.click(workbenchFixture+' .pb-workbench-copy');
    I.assertAbove(await I.executeScript(() => window.scrollY), 1000, 'The caret must be below the start of the inline editor');
}

/** Samples rendered frames after the next user action, including delayed native focus scrolling. */
function armWorkbenchScrollProbe(I, eventName = 'click') {
    I.executeScript((root, eventName) => {
        window.pbScrollProbe = {before: scrollY, samples: [], done: false};
        window.addEventListener(eventName, () => {
            const end = performance.now() + 600;
            const sample = () => {
                window.pbScrollProbe.samples.push(scrollY);
                if (performance.now() < end) requestAnimationFrame(sample);
                else window.pbScrollProbe.done = true;
            };
            requestAnimationFrame(sample);
        }, {once: true, capture: true});
    }, eventName);
}

/** Checks every observed frame, not just the scroll position after a corrective scroll. */
async function assertWorkbenchScrollPreserved(I) {
    // CodeceptJS uses a FrameLocator here, which cannot wait for JavaScript state directly.
    await I.usePlaywrightTo('wait for scroll sampling in the canvas frame', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => window.pbScrollProbe.done, null, {timeout: 5000});
    });
    const probe = await I.executeScript(() => window.pbScrollProbe);
    const min = Math.min(...probe.samples), max = Math.max(...probe.samples);
    assert.ok(probe.samples.length > 1, 'The probe must observe multiple rendered frames');
    assert.ok(Math.abs(min-probe.before) <= 1 && Math.abs(max-probe.before) <= 1,
        'Restoring focus must preserve every rendered scroll position: '+JSON.stringify({before: probe.before, min, max}));
}

for (const action of ['library', 'style']) {
    Scenario('workbench restores focus without scrolling after '+action, async ({I, DTE, Document}) => {
        await openScrolledWorkbenchFixture(I, DTE, Document);
        if (action === 'library') {
            I.clickCss('.cke_button__htmlbox');
            I.waitForVisible('.pb-library--content', 10);
            // CodeceptJS cannot poll asynchronous focus through its FrameLocator.
            await I.usePlaywrightTo('wait for the library search focus', async ({page}) => {
                const frame = await getPageBuilderFrame(page);
                await frame.waitForFunction(() => document.activeElement.matches('.pb-library--content .library-filter-input'), null, {timeout: 10000});
            });
            armWorkbenchScrollProbe(I, 'keydown');
            I.pressKey('Escape');
            I.waitForInvisible('.pb-library', 10);
        } else {
            I.click('.pb-workbench [data-pb-action=more]');
            I.click('.pb-workbench [data-pb-action=style]');
            I.waitForVisible('.pb-modal', 10);
            armWorkbenchScrollProbe(I);
            I.click('.pb-modal__header__button-close');
            I.waitForInvisible('.pb-modal', 10);
        }
        await assertWorkbenchScrollPreserved(I);
        I.switchTo();
        I.amAcceptingPopups();
        DTE.cancel();
    });
}

Scenario('workbench keeps inserted section below the toolbar with smooth scrolling', async ({I, DTE, Document}) => {
    await openScrolledWorkbenchFixture(I, DTE, Document);
    I.executeScript(() => {
        const pb = window.pageBuilder, grid = pb.grid;
        const column = '<div class="'+grid.column_default_class+'" style="padding-top:1200px"><p>Inserted block autotest</p></div>';
        const container = '<div class="'+grid.container_default_class+'"><div class="'+grid.row_default_class+'">'+column+'</div></div>';
        const content = '<section class="'+grid.section_default_class+'">'+container+'</section>';
        let library = pb.template.library.find(item => item.textKey === 'section');
        if (!library) {
            library = {textKey: 'section', groups: []};
            pb.template.library.push(library);
        }
        library.groups.push({id: 'autotest-scroll-insert', textKey: 'Scroll insertion autotest', content});
        pb.$wrapper.find('.library-tab-item--library').html(pb.create_library_content_template('library'));
    });
    I.click('.pb-workbench [data-pb-action=insert]');
    await chooseWorkbenchInsertion(I, 'section', '#wjInline-docdata', 1);
    I.fillField('.pb-library .library-filter-input:visible', 'Scroll insertion autotest');
    I.clickCss('.pb-library [data-library-item-id=autotest-scroll-insert]');
    I.waitForInvisible('.pb-library', 10);
    // CodeceptJS cannot poll asynchronous editor readiness through its FrameLocator.
    await I.usePlaywrightTo('wait for the inserted block editor', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => {
            const selected = window.pageBuilder.ui.selected;
            const field = selected?.querySelector('[data-ckeditor-instance]');
            const editor = field && CKEDITOR.instances[field.dataset.ckeditorInstance];
            return selected?.dataset.pbId === 'autotest-scroll-insert' && editor?.status === 'ready' && editor.focusManager.hasFocus;
        }, null, {timeout: 10000});
    });
    const offset = await I.executeScript(() => window.pageBuilder.ui.selected.getBoundingClientRect().top - document.querySelector('.pb-workbench').getBoundingClientRect().bottom);
    I.assertTrue(Math.abs(offset-20) <= 1, 'The inserted section must stay below the toolbar, without jumping to its first editor: '+offset);
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

/** Captures layout relative to the content root, independent of selection-induced scrolling. */
async function workbenchGeometry(I) {
    return I.executeScript((root, selector) => {
        const wrapper = document.querySelector('#wjInline-docdata').getBoundingClientRect();
        return Array.from(document.querySelectorAll(selector+' .col-12, '+selector+' p')).map(element => {
            const rect = element.getBoundingClientRect();
            const range = document.createRange();
            range.selectNodeContents(element);
            return { left: rect.left - wrapper.left, top: rect.top - wrapper.top, width: rect.width, height: rect.height, lines: range.getClientRects().length };
        });
    }, workbenchFixture);
}

/** Verifies that side insertion guides span their target columns with centered buttons. */
async function assertWorkbenchColumnInsertion(I) {
    await I.usePlaywrightTo('check column insertion guide geometry', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => window.pageBuilder.ui.frame === null && window.pageBuilder.ui.insertAnimations.every(animation => animation.playState === 'finished'));
        const points = await frame.evaluate(selector => window.pageBuilder.ui.insertPoints
            .filter(point => point.type === 'column' && point.parent.closest(selector))
            .map(point => {
                const column = (point.next || point.previous).getBoundingClientRect();
                const guide = point.element[0].getBoundingClientRect();
                const button = point.button[0].getBoundingClientRect();
                return {
                    top: guide.top - column.top,
                    bottom: guide.bottom - column.bottom,
                    lineHeight: parseFloat(getComputedStyle(point.element[0], '::before').height) - column.height,
                    center: (button.top + button.bottom - column.top - column.bottom) / 2
                };
            }), workbenchFixture);
        assert.equal(points.length, 3, 'Two columns must have three side insertion guides');
        points.forEach(point => Object.values(point).forEach(offset =>
            assert.ok(Math.abs(offset) < 1, 'Each guide must span its column with the button at its vertical center')));
    });
}

Scenario('workbench selection, structure and unchanged canvas geometry', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const before = await workbenchGeometry(I);
    const state = await I.executeScript(() => {
        const selected = window.pageBuilder.ui.selected;
        const block = selected.getBoundingClientRect();
        const frame = document.querySelector('.pb-outline').getBoundingClientRect();
        const content = selected.querySelector('.pb-workbench-copy');
        const text = content.getBoundingClientRect();
        return {
            outside: [block.left - frame.left, block.top - frame.top, frame.right - block.right, frame.bottom - block.bottom],
            pointerEvents: getComputedStyle(document.querySelector('.pb-outline')).pointerEvents,
            legacyVisible: Array.from(document.querySelectorAll('.pb-toolbar, .pb-highlighter')).filter(node => node.getClientRects().length).length,
            chromeInContent: selected.closest('#wjInline-docdata').querySelectorAll('.pb-workbench, .pb-outline-layer, .pb-structure').length,
            textReachable: content.contains(document.elementFromPoint(text.left + 2, text.top + 5))
        };
    });
    assert.deepStrictEqual(state.outside, [4, 4, 4, 4], 'The outline must remain four pixels outside the selected box');
    assert.strictEqual(state.pointerEvents, 'none', 'The outline must not capture content clicks');
    assert.strictEqual(state.legacyVisible, 0, 'Ancestor outlines and local palettes must remain hidden');
    assert.strictEqual(state.chromeInContent, 0, 'New chrome must live outside serialized content');
    assert.strictEqual(state.textReachable, true, 'The first text character must remain clickable');
    const cleanLayout = await I.executeScript((root, selector) => {
        const wrapper = document.querySelector('#wjInline-docdata');
        const original = document.querySelector(selector);
        const clone = wrapper.cloneNode(false);
        clone.append(original.cloneNode(true));
        window.pageBuilder.getClearNode($(clone));
        window.pageBuilder.clearEditorAttributes($(clone));
        Object.assign(clone.style, {position: 'fixed', left: '-20000px', top: '0', width: wrapper.getBoundingClientRect().width+'px'});
        document.body.append(clone);
        const geometry = section => Array.from(section.querySelectorAll('.col-12, p')).map(element => {
            const rect = element.getBoundingClientRect();
            return {left: rect.left - section.getBoundingClientRect().left, width: rect.width, height: rect.height};
        });
        const result = {editing: geometry(original), clean: geometry(clone.querySelector(selector))};
        clone.remove();
        return result;
    }, workbenchFixture);
    assert.deepStrictEqual(cleanLayout.editing, cleanLayout.clean, 'Editor chrome must preserve the same box sizes and text wrapping as cleaned HTML');

    I.click('.pb-workbench [data-pb-action=structure]');
    I.waitForVisible('.pb-structure [role=treeitem]', 10);
    I.saveScreenshot('pagebuilder-workbench-structure.png');
    assert.deepStrictEqual(await workbenchGeometry(I), before, 'Opening the tree must not shrink or reflow the canvas');
    await I.usePlaywrightTo('expand a selected branch through its label while preserving arrow toggling', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const branch = frame.locator('.pb-structure > ul > li').first();
        const arrow = branch.locator(':scope > div > [data-pb-expand]');
        const label = branch.locator(':scope > div > span').last();
        await arrow.click();
        assert.equal(await branch.getAttribute('aria-expanded'), 'false');
        await label.click();
        assert.equal(await branch.getAttribute('aria-expanded'), 'true', 'Clicking the label must expand a collapsed branch');
        await frame.waitForFunction(() => document.querySelector('.pb-structure > ul > li').getAttribute('aria-selected') === 'true', null, {timeout: 10000});
        assert.equal(await branch.getAttribute('aria-selected'), 'true', 'Expanding through the label must also select the block');
        assert.ok(await branch.locator(':scope > ul').isVisible(), 'The subtree must become visible');
        await label.click();
        assert.equal(await branch.getAttribute('aria-expanded'), 'true', 'Clicking an expanded label must keep its subtree open');
        await arrow.click();
        assert.equal(await branch.getAttribute('aria-expanded'), 'false', 'The arrow must still collapse the branch');
        await branch.press('Enter');
        assert.equal(await branch.getAttribute('aria-expanded'), 'true', 'Keyboard activation must also expand the branch');
    });
    I.fillField('.pb-structure input[type=search]', 'Second autotest column');
    I.waitForText('Second autotest column', 10, '.pb-structure');
    I.click(locate('.pb-structure [role=treeitem] > div').withText('Second autotest column').last());
    const selectedText = await I.executeScript(() => window.pageBuilder.ui.selected.textContent);
    assert.ok(selectedText.includes('Second autotest column'), 'Selecting a search result must select its actual column');
    I.fillField('.pb-structure input[type=search]', 'no-such-autotest-block');
    I.waitForVisible('.pb-structure > p', 10);
    I.click('.pb-structure [data-pb-action=close-structure]');
    I.click('.pb-workbench [data-pb-action=guides]');
    I.waitForInvisible('.pb-outline', 10);
    assert.deepStrictEqual(await workbenchGeometry(I), before, 'Hiding guides must preserve the complete canvas geometry');
    I.click('.pb-workbench [data-pb-action=guides]');
    I.click('.pb-workbench [data-pb-action=guides]');
    I.waitForVisible('.pb-outline:not([hidden])', 10);
    I.saveScreenshot('pagebuilder-workbench.png');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('structure panel follows configured width and fits narrow viewports', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const canvasWidth = await I.executeScript(() => document.querySelector('#wjInline-docdata').getBoundingClientRect().width);
    const configuredWidth = await I.executeScript(() => getComputedStyle(document.documentElement).getPropertyValue('--pb-structure-width').trim());
    I.assertTrue(/^\d+px$/.test(configuredWidth), 'The inline editor must expose the configured structure width');
    I.click('.pb-workbench [data-pb-action=structure]');
    I.waitForVisible('.pb-structure [role=treeitem]', 10);
    for (const width of ['initial', '280px', '560px']) {
        I.executeScript((root, width) => document.documentElement.style.setProperty('--pb-structure-width', width), width);
        const geometry = await I.executeScript(() => ({
            panel: document.querySelector('.pb-structure').getBoundingClientRect().width,
            canvas: document.querySelector('#wjInline-docdata').getBoundingClientRect().width
        }));
        I.assertEqual(geometry.panel, width === '560px' ? 560 : 280, 'The structure panel must honor custom width and preserve the default width');
        I.assertEqual(geometry.canvas, canvasWidth, 'Changing the structure panel width must not reflow the page canvas');
    }
    I.saveScreenshot('pagebuilder-structure-width-560.png');
    I.switchTo();
    const iframeStyle = await I.grabAttributeFrom('#DTE_Field_data-pageBuilderIframe', 'style');
    I.executeScript(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').style.maxWidth = '320px');
    I.waitForFunction(() => {
        const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe').contentWindow;
        const rect = frame.document.querySelector('.pb-structure').getBoundingClientRect();
        return frame.innerWidth <= 320 && rect.left >= 0 && rect.right <= frame.innerWidth && rect.width === frame.innerWidth - 16;
    }, 10);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.seeElement('.pb-structure input[type=search]');
    I.seeElement('.pb-structure [data-pb-action=close-structure]');
    I.click('.pb-structure [data-pb-action=close-structure]');
    I.waitForInvisible('.pb-structure', 10);
    I.switchTo();
    I.executeScript(style => {
        const iframe = document.querySelector('#DTE_Field_data-pageBuilderIframe');
        if (style === null) iframe.removeAttribute('style');
        else iframe.setAttribute('style', style);
    }, iframeStyle);
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('structure typography is isolated from customer list styles', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    I.click('.pb-workbench [data-pb-action=structure]');
    I.waitForVisible('.pb-structure [role=treeitem]', 10);
    const typography = await I.executeScript(() => {
        const read = () => Array.from(document.querySelectorAll('.pb-structure li > div > span > span, .pb-structure li small')).map(element => {
            const style = getComputedStyle(element);
            return {tag: element.tagName, size: style.fontSize, lineHeight: style.lineHeight, weight: style.fontWeight};
        });
        const before = read();
        const customerStyles = document.createElement('style');
        customerStyles.textContent = 'ul, ol { font-size: 18px; line-height: 26px; } small { font-size: 16px; line-height: 24px; }';
        document.head.append(customerStyles);
        const after = read();
        const pageListSize = getComputedStyle(document.querySelector('.pb-workbench-autotest ul')).fontSize;
        customerStyles.remove();
        return {before, after, pageListSize};
    });
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();

    assert.ok(typography.before.some(item => item.tag === 'SPAN' && item.size === '14px'), 'The structure must contain standard 14px block titles');
    assert.ok(typography.before.some(item => item.tag === 'SMALL' && item.size === '11px'), 'The structure must contain standard 11px block types');
    assert.equal(typography.pageListSize, '18px', 'Customer styles must still apply to lists in the authored page');
    assert.deepStrictEqual(typography.after, typography.before, 'Customer list and small styles must not change structure titles or block types at any nesting depth');
});

Scenario('workbench structure stays stable until reopened and follows selection in place', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await I.executeScript((root, selector) => {
        const list = document.querySelector(selector+' ul');
        for (let index = 0; index < 24; index++) {
            const item = document.createElement('li');
            item.className = 'pb-duplicable';
            item.textContent = 'Scroll autotest item '+index;
            list.append(item);
        }
        window.markPbElements('doc_data');
    }, workbenchFixture);
    I.click(workbenchFixture+' li.pb-duplicable:last-child');
    I.click('.pb-workbench [data-pb-action=structure]');
    I.waitForVisible('.pb-structure [aria-selected=true]', 10);

    await I.usePlaywrightTo('verify a stable structure snapshot during page mutations', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const tree = frame.locator('.pb-structure > ul');
        const selectedRow = tree.locator('[aria-selected=true] > div');
        const assertSelectionVisible = async () => {
            const bounds = await tree.boundingBox();
            const row = await selectedRow.boundingBox();
            assert.ok(row && row.y >= bounds.y - 1 && row.y + row.height <= bounds.y + bounds.height + 1,
                'The selected row must be fully visible within the structure panel');
        };
        await assertSelectionVisible();
        assert.ok(await tree.evaluate(element => element.scrollTop) > 0, 'Opening the panel must reveal a selected block near the bottom');

        const firstItem = await tree.locator('[role=treeitem]').first().elementHandle();
        const originalTree = await tree.innerHTML();
        // Allow MutationObserver callbacks and the scheduled workbench frame to finish.
        const flushLayout = () => frame.evaluate(() => new Promise(resolve => {
            requestAnimationFrame(() => requestAnimationFrame(() => resolve()));
        }));
        // Simulate page scripts updating tabs, accordions and text while the drawer is open.
        const scrollTop = await tree.evaluate(element => {
            element.scrollTop = 240;
            return element.scrollTop;
        });
        for (let index = 0; index < 3; index++) {
            const title = 'Refresh autotest '+index;
            await frame.locator(workbenchFixture+' h2').evaluate((element, text) => {
                element.textContent = text;
                element.firstChild.textContent += ' updated';
                element.classList.toggle('autotest-active');
                element.style.color = 'red';
                element.dispatchEvent(new Event('input', {bubbles: true}));
            }, title);
            await flushLayout();
            assert.equal(await firstItem.evaluate(element => element.isConnected), true, 'Page mutations must not replace tree rows');
            assert.equal(await tree.innerHTML(), originalTree, 'Page mutations must not update the open structure snapshot');
            assert.equal(await tree.evaluate(element => element.scrollTop), scrollTop, 'Page mutations must preserve manual tree scrolling');
        }

        await page.setViewportSize({width: 1320, height: 1000});
        await flushLayout();
        assert.equal(await firstItem.evaluate(element => element.isConnected), true, 'Resizing the viewport must not rebuild tree rows');

        await frame.locator(workbenchFixture+' li.pb-duplicable:last-child').click();
        await flushLayout();
        assert.equal(await tree.evaluate(element => element.scrollTop), scrollTop, 'Clicking the same block must preserve manual tree scrolling');

        // Select visible siblings through the page, including both scroll directions.
        for (const itemIndex of [1, 25]) {
            await frame.locator(workbenchFixture+' li.pb-duplicable').nth(itemIndex).click();
            await frame.waitForFunction(() => !window.pageBuilder.ui.treeRevealSelection);
            await assertSelectionVisible();
            assert.equal(await firstItem.evaluate(element => element.isConnected), true, 'Selection changes must update existing rows in place');
        }

        await selectedRow.click();
        await frame.waitForFunction(() => document.activeElement?.getAttribute('aria-selected') === 'true');
        assert.equal(await tree.locator('[aria-selected=true]').getAttribute('tabindex'), '0', 'The focused row must remain in the keyboard tab order');
        const focusedScroll = await tree.evaluate(element => element.scrollTop);
        const focusedItem = await selectedRow.elementHandle();
        await frame.locator(workbenchFixture+' h2').evaluate(element => { element.textContent = 'Focused refresh autotest'; });
        await flushLayout();
        assert.equal(await focusedItem.evaluate(element => element.isConnected && document.activeElement === element.parentElement), true, 'Page mutations must preserve the focused row');
        assert.equal(await tree.evaluate(element => element.scrollTop), focusedScroll, 'Page mutations must preserve scrolling while the tree is focused');

        // New content is picked up when the user closes and reopens the structure.
        await frame.locator('.pb-structure [data-pb-action=close-structure]').click();
        await frame.locator('.pb-workbench [data-pb-action=structure]').click();
        await frame.waitForFunction(() => !window.pageBuilder.ui.treeDirty && window.pageBuilder.ui.tree.text().includes('Focused refresh autotest'));
        assert.equal(await firstItem.evaluate(element => element.isConnected), false, 'Reopening the structure must rebuild its snapshot');
        await assertSelectionVisible();
        await frame.locator('.pb-structure input[type=search]').fill('Focused refresh autotest');
        await frame.waitForFunction(() => !window.pageBuilder.ui.treeDirty);
        assert.ok((await tree.innerText()).includes('Focused refresh autotest'), 'Searching must filter the refreshed structure');
    });

    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

/** Focuses a real insertion button, allowing its keyboard handler to reveal off-screen destinations. */
async function chooseWorkbenchInsertion(I, type, parent, index, opensLibrary = true) {
    await I.executeScript((root, args) => {
        document.querySelectorAll('[data-autotest-insert]').forEach(button => button.removeAttribute('data-autotest-insert'));
        const point = window.pageBuilder.ui.insertPoints.filter(point => point.type === args.type && point.parent.matches(args.parent))[args.index];
        point.button.attr('data-autotest-insert', 'true');
        point.button[0].focus();
    }, {type, parent, index});
    I.click('[data-autotest-insert]');
    if (opensLibrary) I.waitForVisible('.pb-library--'+type, 10);
}

Scenario('workbench CSS tooltips on toolbar and insertion buttons', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await I.usePlaywrightTo('verify styled tooltip placement and keyboard focus', async ({page}) => {
        const frame=await getPageBuilderFrame(page);
        const selector='.pb-workbench [data-pb-action=guides]';
        await frame.locator(selector).hover();
        await frame.waitForFunction(selector=>getComputedStyle(document.querySelector(selector),'::before').opacity==='1',selector);
        const tooltip=await frame.locator(selector).evaluate(button=>{
            const style=getComputedStyle(button,'::before');
            const rect=button.getBoundingClientRect();
            return {title:button.getAttribute('title'),text:button.dataset.title,content:style.content,color:style.color,background:style.backgroundColor,left:rect.right-parseFloat(style.width),right:rect.right,width:innerWidth};
        });
        assert.equal(tooltip.title,null,'A styled tooltip must not also show the browser title');
        assert.ok(tooltip.content.includes(tooltip.text),'The tooltip must show the current button label');
        assert.equal(tooltip.color,'rgb(255, 255, 255)');
        assert.notEqual(tooltip.background,'rgba(0, 0, 0, 0)');
        assert.ok(tooltip.left>=0 && tooltip.right<=tooltip.width,'The last toolbar tooltip must fit the viewport');
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path:'../../../build/test/pagebuilder-tooltip-toolbar.png'});
        await frame.locator(selector).click();
        const changed=await frame.locator(selector).getAttribute('data-title');
        assert.notEqual(changed,tooltip.text,'Guide mode changes must update the styled tooltip');
        await page.keyboard.press('Tab');
        await page.keyboard.press('Shift+Tab');
        await frame.waitForFunction(selector=>document.activeElement.matches(selector) && getComputedStyle(document.activeElement,'::before').opacity==='1',selector);
        for (const action of ['structure', 'insert', 'resize', 'duplicate-adjacent', 'more', 'guides']) {
            const button = frame.locator('.pb-workbench [data-pb-action='+action+']');
            await button.hover();
            const placement = await button.evaluate(element => {
                const rect = element.getBoundingClientRect(), style = getComputedStyle(element, '::before');
                const toolbar = element.closest('.pb-workbench').getBoundingClientRect();
                return {top: rect.top + element.clientTop + parseFloat(style.top), toolbarBottom: toolbar.bottom};
            });
            assert.ok(placement.top >= placement.toolbarBottom, 'Toolbar tooltips must appear below the bar, clear of CKEditor');
        }
        await frame.locator('.cke_button__wjstyles:visible').click();
        await frame.locator('.wj-styles[role=dialog]').waitFor({state: 'visible'});
        const panelAboveToolbar = await frame.locator('.wj-styles[role=dialog]').evaluate(panel => {
            const panelRect = panel.getBoundingClientRect(), barRect = document.querySelector('.pb-workbench').getBoundingClientRect();
            const left = Math.max(panelRect.left, barRect.left), right = Math.min(panelRect.right, barRect.right);
            const top = Math.max(panelRect.top, barRect.top), bottom = Math.min(panelRect.bottom, barRect.bottom);
            return right > left && bottom > top && panel.contains(document.elementFromPoint((left + right) / 2, (top + bottom) / 2));
        });
        assert.equal(panelAboveToolbar, true, 'CKEditor dropdowns must remain clickable above the workbench');
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path:'../../../build/test/pagebuilder-tooltip-ckeditor-panel.png'});
        await page.keyboard.press('Escape');
        await frame.locator('.wj-styles[role=dialog]').waitFor({state: 'hidden'});
        await frame.locator('.pb-workbench [data-pb-action=insert]').click();
        await frame.waitForFunction(()=>window.pageBuilder.ui.insertAnimations.every(animation=>animation.playState==='finished'));
        await frame.evaluate(()=>{
            const point=window.pageBuilder.ui.insertPoints.find(point=>point.type==='column' && !point.previous && point.parent.closest('section.pb-workbench-autotest'));
            point.button.attr('data-autotest-tooltip','true');
            point.button[0].focus();
        });
        await frame.locator('[data-autotest-tooltip]').hover();
        await frame.waitForFunction(()=>getComputedStyle(document.querySelector('[data-autotest-tooltip]'),'::before').opacity==='1');
        assert.equal(await frame.locator('[data-autotest-tooltip]').getAttribute('data-tooltip-align'),'left');
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path:'../../../build/test/pagebuilder-tooltip-insert.png'});
        await page.keyboard.press('Escape');
        await frame.waitForFunction(()=>!window.pageBuilder.ui.inserting);
    });
    I.switchTo();
    DTE.cancel();
});

Scenario('workbench insertion expands without scrolling away from the first section', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    for (const reducedMotion of ['no-preference', 'reduce']) {
        await I.usePlaywrightTo('set the motion preference', async ({page}) => page.emulateMedia({reducedMotion}));
        I.executeScript(() => {
            window.scrollTo(0,0);
            document.querySelector('.pb-workbench [data-pb-action=insert]').addEventListener('click', () => {
                window.pbInsertionSamples=[];
                function sample() {
                    const ui=window.pageBuilder.ui;
                    const point=ui.insertPoints.find(point=>point.type==='section');
                    window.pbInsertionSamples.push({scroll:window.scrollY,height:point.space[0].getBoundingClientRect().height});
                    if (ui.insertAnimations.some(animation=>animation.playState==='running')) requestAnimationFrame(sample);
                }
                requestAnimationFrame(sample);
            }, {once:true});
        });
        I.click('.pb-workbench [data-pb-action=insert]');
        await I.usePlaywrightTo('wait for insertion expansion', async ({page}) => {
            const frame=await getPageBuilderFrame(page);
            await frame.waitForFunction(() => window.pbInsertionSamples?.length>0 && window.pageBuilder.ui.insertAnimations.every(animation=>animation.playState==='finished'));
        });
        const state=await I.executeScript(() => {
            const ui=window.pageBuilder.ui, point=ui.insertPoints.find(point=>point.type==='section');
            return {samples:window.pbInsertionSamples, firstTop:point.button[0].getBoundingClientRect().top, toolbarBottom:ui.bar[0].getBoundingClientRect().bottom};
        });
        assert.ok(state.samples.every(sample=>sample.scroll<=1),'Opening insertion mode at the top must never scroll the first destination out of view');
        assert.ok(state.firstTop>=state.toolbarBottom,'The first section destination must be visible without scrolling back up');
        if (reducedMotion==='no-preference') assert.ok(state.samples.some(sample=>sample.height>0 && sample.height<48),'Visible gaps must expand gradually');
        else assert.ok(state.samples.every(sample=>sample.height===48),'Reduced motion must show the completed layout immediately');
        I.click('.pb-workbench [data-pb-action=end-insert]');
        I.waitForInvisible('.pb-insert-space', 10);
    }
    await I.usePlaywrightTo('restore the motion preference', async ({page}) => page.emulateMedia({reducedMotion:'no-preference'}));
    const scrolled = await I.executeScript(() => {
        window.scrollTo({top:window.innerHeight,behavior:'instant'});
        const ui=window.pageBuilder.ui, top=ui.bar[0].getBoundingClientRect().bottom;
        window.pbScrollAnchor=window.pageBuilder.$wrapper.find('.pb-column:visible').get().find(element=>element.getBoundingClientRect().bottom>top);
        return window.pbScrollAnchor.getBoundingClientRect().top-top;
    });
    I.click('.pb-workbench [data-pb-action=insert]');
    await I.usePlaywrightTo('wait for expansion after scrolling without changing selection', async ({page}) => {
        const frame=await getPageBuilderFrame(page);
        await frame.waitForFunction(() => window.pageBuilder.ui.insertAnimations.every(animation=>animation.playState==='finished'));
    });
    const afterScroll=await I.executeScript(() => window.pbScrollAnchor.getBoundingClientRect().top-window.pageBuilder.ui.bar[0].getBoundingClientRect().bottom);
    assert.ok(Math.abs(afterScroll-scrolled)<2,'Offscreen gaps must preserve the visible content even when the selected column is elsewhere: '+scrolled+' -> '+afterScroll);
    I.pressKey('Escape');
    I.switchTo();
    DTE.cancel();
});

/** Checks that insertion keeps structure navigation beside its single hint row. */
async function assertWorkbenchInsertionRow(frame, inserting) {
    const bar = frame.locator('.pb-workbench');
    await frame.waitForFunction(inserting => document.querySelector('.pb-workbench').classList.contains('is-inserting') === inserting, inserting);
    assert.equal(await bar.locator('.pb-insert-hint').isVisible(), inserting, 'The insertion hint must only appear while choosing a destination');
    assert.equal(await bar.locator('.pb-resize-hint').isVisible(), false, 'Insertion must not show a second resize hint');
    if (inserting) {
        assert.deepStrictEqual(await bar.locator('button:visible').evaluateAll(buttons => buttons.map(button => button.dataset.pbAction)), ['structure', 'end-insert'], 'Insertion must expose structure navigation and Exit');
        const children = await bar.evaluate(element => Array.from(element.children).filter(child => child.getBoundingClientRect().height > 0 && getComputedStyle(child).display !== 'none').map(child => child.classList.contains('pb-insert-hint')));
        assert.deepStrictEqual(children, [false, true], 'Structure and the hint must share the toolbar without leaving a second row');
    } else {
        for (const selector of ['.pb-workbench-path', '.pb-workbench-actions', '[data-pb-action=structure]', '[data-pb-action=insert]', '[data-pb-action=guides]']) {
            assert.equal(await bar.locator(selector).isVisible(), true, 'Leaving insertion must restore the normal toolbar controls');
        }
    }
}

/** Verifies the shared high-contrast hover appearance of a mode's Exit action. */
async function assertWorkbenchExitHover(page, frame, action, screenshot) {
    const button = frame.locator('.pb-workbench [data-pb-action='+action+']');
    await button.hover();
    const appearance = await button.evaluate(element => ({background: getComputedStyle(element).backgroundColor, color: getComputedStyle(element).color}));
    assert.deepStrictEqual(appearance, {background: 'rgb(0, 99, 251)', color: 'rgb(255, 255, 255)'}, 'Hovering Exit must show white text on the primary blue background');
    await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/'+screenshot});
}

Scenario('workbench insertion cancellation collapses smoothly and restores focus', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const before=await workbenchGeometry(I);
    for (const action of ['Escape','end-insert']) {
        I.executeScript(() => window.scrollTo({top:0,behavior:'instant'}));
        I.click('.pb-workbench [data-pb-action=insert]');
        await I.usePlaywrightTo('sample the collapsing insertion gaps', async ({page}) => {
            const frame=await getPageBuilderFrame(page);
            await frame.waitForFunction(() => window.pageBuilder.ui.insertAnimations.every(animation=>animation.playState==='finished'));
            await assertWorkbenchInsertionRow(frame, true);
            assert.equal(await frame.evaluate(() => document.activeElement.matches('.pb-workbench [data-pb-action=end-insert]')), true, 'Starting insertion must focus the visible Exit action');
            if (action === 'Escape') {
                await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/pagebuilder-insertion-toolbar.png'});
                await assertWorkbenchExitHover(page, frame, 'end-insert', 'pagebuilder-insertion-exit-hover.png');
            }
            await frame.evaluate(() => {
                window.pbCollapseSamples=[];
                const point=window.pageBuilder.ui.insertPoints.find(point=>point.type==='section');
                function sample() {
                    const ui=window.pageBuilder.ui;
                    window.pbCollapseSamples.push({height:point.space[0].getBoundingClientRect().height,scroll:window.scrollY});
                    if (ui.inserting) requestAnimationFrame(sample);
                }
                requestAnimationFrame(sample);
            });
            if (action==='Escape') await page.keyboard.press('Escape');
            else await frame.locator('.pb-workbench [data-pb-action='+action+']').click();
            await frame.waitForFunction(() => !window.pageBuilder.ui.inserting);
            await assertWorkbenchInsertionRow(frame, false);
        });
        const state=await I.executeScript(() => ({samples:window.pbCollapseSamples,focused:document.activeElement.matches('[data-pb-action=insert]'),animations:window.pageBuilder.ui.insertAnimations.length}));
        assert.ok(state.samples.some(sample=>sample.height>0 && sample.height<48),'Cancellation must animate the gap instead of removing it immediately');
        assert.ok(state.samples.every(sample=>sample.scroll<=1),'Collapsing at the top must not scroll the page');
        assert.equal(state.focused,true,'Focus must return to the rebuilt insertion toggle');
        assert.equal(state.animations,0,'Completed collapse animations must be cleaned up');
        I.dontSeeElement('.pb-insert-space');
        assert.deepStrictEqual(await workbenchGeometry(I),before,'Cancellation must restore the authored geometry');
    }
    await I.usePlaywrightTo('cancel while the insertion gaps are still opening', async ({page}) => {
        const frame=await getPageBuilderFrame(page);
        await frame.locator('.pb-workbench [data-pb-action=insert]').click();
        await page.keyboard.press('Escape');
        await page.keyboard.press('Escape');
        await frame.waitForFunction(() => !window.pageBuilder.ui.inserting && !document.querySelector('.pb-insert-space'));
        await assertWorkbenchInsertionRow(frame, false);
    });
    assert.deepStrictEqual(await workbenchGeometry(I),before,'Interrupted expansion must also restore the authored geometry');
    I.switchTo();
    DTE.cancel();
});

Scenario('workbench insertion destinations, cancellation and clean geometry', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const before = await workbenchGeometry(I);
    const html = await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
    I.click('.pb-workbench [data-pb-action=insert]');
    I.waitForVisible('.pb-insert-hint', 10);
    I.dontSeeElement('.pb-outline:not([hidden])');
    await assertWorkbenchColumnInsertion(I);
    const state = await I.executeScript(() => {
        const pb = window.pageBuilder, points = pb.ui.insertPoints;
        return {
            sections: points.filter(point => point.type === 'section').length,
            expectedSections: pb.$wrapper.children('.pb-section:visible').length+1,
            containers: points.filter(point => point.type === 'container' && point.parent.matches('section.pb-workbench-autotest')).length,
            columns: points.filter(point => point.type === 'column' && point.parent.closest('section.pb-workbench-autotest')).length,
            editorSpacers: document.querySelectorAll('[data-ckeditor-instance] .pb-insert-space').length,
            html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data
        };
    });
    assert.equal(state.sections, state.expectedSections, 'Every section boundary must have exactly one destination');
    assert.equal(state.containers, 2, 'A single container must have two destinations');
    assert.equal(state.columns, 3, 'Two columns must have three destinations');
    assert.equal(state.editorSpacers, 0, 'Insertion helpers must stay outside CKEditor regions');
    assert.equal(state.html, html, 'Saving in insertion mode must not persist any helpers or labels');
    const during = await workbenchGeometry(I);
    assert.deepStrictEqual(during.map(item => [item.left,item.width,item.height,item.lines]), before.map(item => [item.left,item.width,item.height,item.lines]), 'Insertion mode must preserve column widths and text wrapping');
    await chooseWorkbenchInsertion(I, 'column', workbenchFixture+' .row', 1);
    I.seeElement('.pb-insert-context');
    I.pressKey('Escape');
    I.waitForInvisible('.pb-library', 10);
    I.seeElement('.pb-insert-layer:not([hidden])');
    const returned = await I.executeScript(() => document.activeElement.matches('[data-autotest-insert]'));
    assert.equal(returned, true, 'Cancelling the library must return focus to the chosen destination');
    I.pressKey('Escape');
    I.waitForInvisible('.pb-insert-layer', 10);
    I.dontSeeElement('.pb-insert-space');
    assert.deepStrictEqual(await workbenchGeometry(I), before, 'Leaving insertion mode must restore the original geometry');
    I.switchTo();
    DTE.cancel();
});

Scenario('workbench inserts sections containers and columns through the library', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    for (const target of [
        {type:'column', parent:workbenchFixture+' .row', index:1},
        {type:'container', parent:workbenchFixture, index:0},
        {type:'section', parent:'#wjInline-docdata', index:1}
    ]) {
        I.click('.pb-workbench [data-pb-action=insert]');
        await chooseWorkbenchInsertion(I, target.type, target.parent, target.index);
        const position = await I.executeScript(() => {
            const point = window.pageBuilder.ui.insertPending;
            window.pbAutotestInsertPoint = point;
            return Array.from(point.parent.children).filter(node=>node.matches('.pb-'+point.type)).length;
        });
        I.click('.pb-library .library-tab-link[data-library-type=basic]');
        I.click(locate('.pb-library .library-tab-item--basic .library-template-block--'+target.type+' .library-tab-item-button').first());
        I.waitForInvisible('.pb-library', 10);
        I.waitForInvisible('.pb-insert-layer', 10);
        await I.usePlaywrightTo('wait for the inserted block editor and shared toolbar', async ({page}) => {
            const frame = await getPageBuilderFrame(page);
            await frame.waitForFunction(() => {
                const selected=window.pageBuilder.ui.selected;
                const field=selected?.querySelector('[data-ckeditor-instance]');
                const editor=field && CKEDITOR.instances[field.dataset.ckeditorInstance];
                return editor?.status==='ready' && editor.focusManager.hasFocus && document.querySelector('#wjInlineCkEditorToolbarOffsetElement').getBoundingClientRect().height>0;
            });
            await assertWorkbenchInsertionRow(frame, false);
        });
        const result = await I.executeScript(() => {
            const pb=window.pageBuilder, point=window.pbAutotestInsertPoint;
            const siblings=Array.from(point.parent.children).filter(node=>node.matches('.pb-'+point.type));
            const selected=pb.ui.selected;
            const at=siblings.indexOf(selected);
            return {count:siblings.length, correctPosition:point.next ? siblings[at+1]===point.next : siblings[at-1]===point.previous,
                html:window.getSaveData().editable.find(item=>item.wjAppField==='doc_data').data};
        });
        assert.equal(result.count, position+1, 'The library must insert exactly one block of the requested type');
        assert.equal(result.correctPosition, true, 'The new block must appear at the chosen sibling boundary');
        assert.ok(!/pb-insert-(space|point|context)|pb-is-inserting/.test(result.html), 'Inserted HTML must contain no transient UI');
    }
    I.switchTo();
    DTE.cancel();
});

Scenario('workbench insertion in narrow gutters and wrapped columns', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await I.executeScript(() => {
        document.querySelectorAll('section.pb-workbench-autotest .pb-column').forEach(column => column.style.padding='0');
    });
    I.click('.pb-workbench [data-pb-action=insert]');
    await I.usePlaywrightTo('wait for insertion geometry after removing column padding', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => window.pageBuilder.ui.frame === null && window.pageBuilder.ui.insertAnimations.every(animation => animation.playState === 'finished'));
    });
    await assertWorkbenchColumnInsertion(I);
    I.executeScript(() => window.scrollTo(0,0));
    await I.usePlaywrightTo('capture desktop insertion destinations', async ({page}) => {
        const frame=await getPageBuilderFrame(page);
        await frame.waitForFunction(() => {
            const pb=window.pageBuilder;
            const first=pb.ui.insertPoints.find(point=>point.type==='section');
            return first.button[0].getBoundingClientRect().top>=pb.ui.bar[0].getBoundingClientRect().bottom;
        });
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path:'../../../build/test/pagebuilder-insertion-desktop.png'});
    });
    const edges = await I.executeScript(() => window.pageBuilder.ui.insertPoints
        .filter(point=>point.type==='column' && point.parent.closest('section.pb-workbench-autotest') && (!point.next || !point.previous))
        .every(point=>point.next ? point.button[0].getBoundingClientRect().right<=point.next.getBoundingClientRect().left :
            point.button[0].getBoundingClientRect().left>=point.previous.getBoundingClientRect().right));
    assert.equal(edges,true,'Edge destinations must not cover text in columns without padding');
    I.switchTo();
    I.executeScript(() => window.pbSetWindowSize('phone'));
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    await I.usePlaywrightTo('wait for wrapped insertion destinations', async ({page}) => {
        const frame=await getPageBuilderFrame(page);
        await frame.waitForFunction(() => window.innerWidth<768 && window.pageBuilder.ui.insertPoints.some(point=>
            point.type==='column' && point.next && point.previous && point.parent.closest('section.pb-workbench-autotest') && point.space));
    });
    const wrapped = await I.executeScript(() => {
        const points=window.pageBuilder.ui.insertPoints.filter(point=>point.type==='column' && point.parent.closest('section.pb-workbench-autotest'));
        const middle=points.find(point=>point.next&&point.previous);
        const rect=middle.button[0].getBoundingClientRect();
        return {count:points.length, before:middle.previous.getBoundingClientRect().bottom, after:middle.next.getBoundingClientRect().top, top:rect.top,bottom:rect.bottom};
    });
    assert.equal(wrapped.count,3,'Wrapping must not duplicate sibling boundaries');
    assert.ok(wrapped.top>=wrapped.before && wrapped.bottom<=wrapped.after,'A wrapped boundary must sit in the gap between the columns');
    await I.usePlaywrightTo('capture mobile insertion destinations', async ({page}) => {
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path:'../../../build/test/pagebuilder-insertion-mobile.png'});
    });
    await chooseWorkbenchInsertion(I,'column',workbenchFixture+' .row',1);
    I.click('.pb-library__close');
    I.waitForInvisible('.pb-library',10);
    I.click(workbenchFixture+' .pb-workbench-copy');
    I.waitForInvisible('.pb-insert-layer',10);
    I.dontSeeElement('.pb-insert-space');
    I.switchTo();
    DTE.cancel();
});

Scenario('workbench hover outlines preserve selection and match click geometry', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const before = await workbenchGeometry(I);
    await I.usePlaywrightTo('verify independent hover guides and outline modes', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const second = frame.locator(workbenchFixture+' .col-12').nth(1).locator('p');
        const guides = frame.locator('.pb-workbench [data-pb-action=guides]');
        const hoverSelector = '.pb-outline.is-hover:not([hidden])';
        const selectedSelector = '.pb-outline:not(.is-hover):not([hidden])';
        const geometry = selector => frame.locator(selector).evaluateAll(nodes => nodes.map(node => {
            const rect = node.getBoundingClientRect();
            return {type: node.dataset.type, x: rect.x, y: rect.y, width: rect.width, height: rect.height};
        }));
        const initial = await frame.evaluate(() => ({
            path: document.querySelector('.pb-workbench-path').textContent,
            html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data
        }));
        const selected = await geometry(selectedSelector);
        await second.hover();
        await frame.waitForFunction(selector => {
            const node = document.querySelector(selector);
            return node && getComputedStyle(node).opacity === '0.6';
        }, hoverSelector, {timeout: 10000});
        assert.equal(await frame.locator(hoverSelector).count(), 1, 'Default mode must show only the hovered block');
        assert.deepStrictEqual(await geometry(selectedSelector), selected, 'Hover must keep the selected outline in place');
        assert.equal(await frame.locator('.pb-workbench-path').textContent(), initial.path, 'Hover must not change toolbar selection');
        const style = await frame.locator(hoverSelector).evaluate(node => {
            const css = getComputedStyle(node);
            return {style: css.borderStyle, width: css.borderWidth, pointerEvents: css.pointerEvents};
        });
        assert.deepStrictEqual(style, {style: 'solid', width: '1px', pointerEvents: 'none'});
        const hoverGeometry = await geometry(hoverSelector);
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/pagebuilder-hover-selected.png'});
        await second.click();
        await frame.waitForFunction(selector => !document.querySelector(selector), hoverSelector, {timeout: 10000});
        assert.deepStrictEqual(await geometry(selectedSelector), hoverGeometry, 'Click must use exactly the same bounds as hover');
        await second.hover({position: {x: 10, y: 5}});
        assert.equal(await frame.locator(hoverSelector).count(), 0, 'The selected block must not receive a duplicate hover outline');

        await guides.click();
        await frame.locator(workbenchFixture+' .pb-workbench-copy').hover();
        await frame.waitForFunction(() => !document.querySelector('.pb-outline:not([hidden])'), null, {timeout: 10000});
        await guides.click();
        await frame.evaluate(() => window.pageBuilder.select_workbench_element(null));
        await second.hover();
        await frame.waitForFunction(selector => document.querySelectorAll(selector).length === 4, hoverSelector, {timeout: 10000});
        const hierarchy = await geometry(hoverSelector);
        assert.deepStrictEqual(hierarchy.map(node => node.type), ['column', 'row', 'container', 'section']);
        await second.click();
        await frame.waitForFunction(selector => document.querySelectorAll(selector).length === 4, selectedSelector, {timeout: 10000});
        assert.deepStrictEqual(await geometry(selectedSelector), hierarchy, 'All hover ancestors must match the clicked hierarchy');
        await frame.locator(workbenchFixture+' .pb-workbench-copy').hover();
        await frame.waitForFunction(selector => document.querySelectorAll(selector).length === 1, hoverSelector, {timeout: 10000});
        assert.equal(await frame.locator(hoverSelector).getAttribute('data-type'), 'column', 'Shared ancestors must not receive duplicate outlines');
        await page.keyboard.type('a');
        await frame.waitForFunction(selector => !document.querySelector(selector), hoverSelector, {timeout: 10000});
        await page.keyboard.press('Backspace');
        await frame.locator(workbenchFixture+' .pb-workbench-copy').hover({position: {x: 20, y: 5}});
        await frame.waitForFunction(selector => !!document.querySelector(selector), hoverSelector, {timeout: 10000});
        await guides.hover();
        await frame.waitForFunction(() => Array.from(document.querySelectorAll('.pb-outline.is-hover')).every(node => getComputedStyle(node).visibility === 'hidden'), null, {timeout: 10000});
        await frame.locator('.pb-workbench [data-pb-action=insert]').click();
        await frame.locator(workbenchFixture+' .pb-workbench-copy').hover();
        await frame.waitForFunction(() => !document.querySelector('.pb-outline:not([hidden])'), null, {timeout: 10000});
        await page.keyboard.press('Escape');
        await frame.waitForFunction(() => !window.pageBuilder.ui.inserting, null, {timeout: 10000});
        await page.emulateMedia({reducedMotion: 'reduce'});
        const duration = await frame.locator('.pb-outline.is-hover').first().evaluate(node => parseFloat(getComputedStyle(node).transitionDuration));
        assert.ok(duration < 0.001, 'Reduced motion must make the transition effectively immediate');
        await page.emulateMedia({reducedMotion: 'no-preference'});
        assert.equal(await frame.evaluate(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data), initial.html, 'Hover chrome must stay outside saved content');
    });
    assert.deepStrictEqual(await workbenchGeometry(I), before, 'Hover guides must preserve layout and text wrapping');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('workbench column sizing outlines, toolbar exit and responsive values', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const before = await workbenchGeometry(I);
    const resize = '.pb-workbench [data-pb-action=resize]';
    const hint = '.pb-resize-hint';
    const originalButton = await I.executeScript((root, selector) => {
        const button = document.querySelector(selector);
        return {text: button.textContent, icon: button.querySelector('svg').outerHTML, label: button.getAttribute('aria-label')};
    }, resize);
    I.click('.pb-workbench [data-pb-action=guides]');
    const initialHtml = await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
    I.click(resize);
    I.waitForVisible(hint, 10);
    I.waitForVisible(hint+' [data-pb-action=end-resize]:enabled', 10);
    I.dontSeeElement('.pb-insert-hint');
    assert.deepStrictEqual(await I.executeScript((root, selector) => {
        const button = document.querySelector(selector);
        return {text: button.textContent, icon: button.querySelector('svg').outerHTML, label: button.getAttribute('aria-label')};
    }, resize), originalButton, 'Entering sizing mode must preserve the width button value, icon and label');
    I.waitForVisible('.pb-outline-layer.is-resizing .pb-outline:not([hidden])', 10);
    await I.usePlaywrightTo('verify the single sizing toolbar row and contrasting Exit hover', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        assert.equal(await frame.evaluate(() => document.activeElement.matches('.pb-workbench [data-pb-action=end-resize]')), true, 'Starting sizing must focus its visible Exit action');
        const children = await frame.locator('.pb-workbench').evaluate(element => Array.from(element.children).filter(child => child.getBoundingClientRect().height > 0 && getComputedStyle(child).display !== 'none').map(child => child.classList.contains('pb-resize-hint')));
        assert.deepStrictEqual(children, [true], 'Sizing must replace every normal toolbar child with the resize hint');
        await assertWorkbenchExitHover(page, frame, 'end-resize', 'pagebuilder-resize-exit-hover.png');
    });
    const widths = entries => entries.map(({left, width}) => ({left, width}));
    assert.deepStrictEqual(widths(await workbenchGeometry(I)), widths(before), 'The internal control strip must preserve column and text widths');
    I.click(hint+' [data-pb-action=end-resize]');
    I.waitForInvisible('.pb-is-resize-columns', 10);
    I.waitForInvisible(hint, 10);
    I.waitForVisible(resize, 10);
    assert.equal(await I.executeScript(() => document.activeElement?.dataset.pbAction), 'resize', 'Leaving sizing must restore focus to the normal width control');
    assert.deepStrictEqual(await workbenchGeometry(I), before, 'Leaving sizing mode without edits must restore the original geometry and text wrapping');
    I.click(resize);
    I.waitForVisible('.pb-outline-layer.is-resizing .pb-outline:not([hidden])', 10);
    await I.usePlaywrightTo('verify all sizing outlines, responsive edits and keyboard exit', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const checkHint = async (marker, range) => {
            const text = await frame.locator(hint+' strong').textContent();
            assert.ok(text.includes(marker) && text.includes(range), 'The hint must explain the active breakpoint');
            assert.ok(!(await frame.locator(hint).textContent()).includes('pagebuilder.ui.'), 'Hint translations must be available');
            const appearance = await frame.evaluate(hint => ({
                hint: getComputedStyle(document.querySelector(hint)).backgroundColor,
                insertion: getComputedStyle(document.querySelector('.pb-insert-hint')).backgroundColor
            }), hint);
            assert.equal(appearance.hint, appearance.insertion, 'Both mode hints must use the same appearance');
            assert.deepStrictEqual(await frame.locator('.pb-workbench button:visible').evaluateAll(buttons => buttons.map(button => button.dataset.pbAction)), ['end-resize'], 'Sizing must expose only its Exit button in the toolbar at every breakpoint');
        };
        await checkHint('XL', '1200');
        const checkControls = async () => {
            const controls = await frame.locator('.pb-is-resize-columns .pb-size-changer').evaluateAll(nodes => nodes.filter(node => node.getClientRects().length).map(node => {
                const column = node.parentElement.getBoundingClientRect();
                const rect = node.getBoundingClientRect();
                const content = Array.from(node.parentElement.children).find(child => !child.matches('aside'));
                const css = getComputedStyle(node);
                const [down, number, up] = Array.from(node.children).map(child => child.getBoundingClientRect());
                const singleRow = down.top === number.top && up.top === number.top;
                const label = node.querySelector('.pb-size-changer__number');
                const labelCss = getComputedStyle(label);
                const range = document.createRange();
                range.selectNodeContents(label.firstChild);
                const suffix = label.querySelector('small').getBoundingClientRect();
                const textWidth = range.getBoundingClientRect().width + suffix.width + (suffix.width ? parseFloat(labelCss.gap) : 0);
                const naturalWidth = 48 + textWidth + parseFloat(labelCss.paddingLeft) + parseFloat(labelCss.paddingRight);
                return {
                    inside: [node, ...node.children].every(child => {
                        const bounds = child.getBoundingClientRect();
                        return bounds.left >= column.left - 0.5 && bounds.right <= column.right + 0.5 && bounds.top >= column.top - 0.5 && bounds.bottom <= column.bottom + 0.5;
                    }),
                    aboveContent: !content || rect.bottom <= content.getBoundingClientRect().top + 0.5,
                    targets: [down, up].every(button => button.width >= 24 && button.height >= 24),
                    layout: singleRow || number.bottom <= down.top && (rect.width >= 48 ? down.top === up.top : down.bottom <= up.top),
                    compact: !singleRow || Math.abs(rect.width - naturalWidth) <= 1.5,
                    border: css.borderTopWidth,
                    shadow: css.boxShadow
                };
            }));
            assert.ok(controls.length > 0, 'Sizing controls must be visible');
            controls.forEach(control => {
                assert.ok(control.inside, 'Every width control and button must stay inside its own column');
                assert.ok(control.aboveContent, 'The internal control strip must not cover authored content');
                assert.ok(control.targets, 'Both size buttons must retain 24 by 24 pixel targets');
                assert.ok(control.layout, 'Size controls must use complete rows, never wrap only one arrow');
                assert.ok(control.compact, 'A single-row control must fit its text without a fixed-width reserve');
                assert.equal(control.border, '0px', 'Width controls must not add another frame');
                assert.equal(control.shadow, 'none');
            });
            return controls.length;
        };
        await checkControls();
        const state = await frame.evaluate(selector => {
            const pb = window.pageBuilder;
            const columns = Array.from(document.querySelectorAll(selector+' .pb-column'));
            const outlines = Array.from(document.querySelectorAll('.pb-outline:not([hidden])'));
            return {
                count: outlines.length,
                geometry: outlines.map((node, index) => {
                    const outline = node.getBoundingClientRect(), column = columns[index].getBoundingClientRect();
                    return [column.left-outline.left, column.top-outline.top, outline.right-column.right, outline.bottom-column.bottom];
                }),
                types: outlines.map(node => node.dataset.type),
                notifyVisible: document.querySelector('.pb-notify').getClientRects().length > 0,
                selected: pb.ui.selected === columns[0],
                preference: pb.ui.guideMode,
                labels: columns.map(node => node.querySelector('.pb-size-changer__number').textContent),
                html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data
            };
        }, workbenchFixture);
        assert.equal(state.count, 2, 'Every resizable column must have its own outline, even with guides hidden');
        assert.deepStrictEqual(state.types, ['column', 'column']);
        state.geometry.forEach(offsets => offsets.forEach(offset => assert.ok(Math.abs(offset-4) < 0.5, 'Sizing outlines must follow each column independently')));
        assert.equal(state.notifyVisible, false, 'Sizing must use the toolbar exit instead of the floating notice');
        assert.equal(state.selected, true);
        assert.equal(state.preference, 'hidden');
        assert.equal(state.html, initialHtml, 'Entering sizing mode must not change saved content');
        assert.ok(state.labels.every(label => label === '6 / 12XL'));

        const checkActive = async column => {
            const index = column ? await column.evaluate(node => Array.from(document.querySelectorAll('.pb-is-resize-columns .pb-column')).indexOf(node)) : -1;
            await frame.waitForFunction(index => {
                const columns = document.querySelectorAll('.pb-is-resize-columns .pb-column');
                const controls = document.querySelectorAll('.pb-size-changer.is-resize-active');
                const outlines = document.querySelectorAll('.pb-outline.is-resize-active:not([hidden])');
                return index < 0 ? controls.length === 0 && outlines.length === 0 :
                    controls.length === 1 && outlines.length === 1 && controls[0].parentElement === columns[index] &&
                    Math.abs(outlines[0].getBoundingClientRect().left - columns[index].getBoundingClientRect().left + 4) < 0.5;
            }, index);
            if (!column) return;
            const appearance = await column.evaluate(node => {
                const control = node.querySelector(':scope > .pb-size-changer');
                const outline = getComputedStyle(document.querySelector('.pb-outline.is-resize-active'));
                const background = getComputedStyle(control).backgroundColor;
                const luminance = color => color.match(/[\d.]+/g).slice(0, 3).map(value => {
                    const channel = Number(value) / 255;
                    return channel <= 0.04045 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4;
                }).reduce((sum, channel, index) => sum + channel * [0.2126, 0.7152, 0.0722][index], 0);
                const contrasts = ['.pb-size-changer__number', 'small'].map(selector => {
                    const foreground = luminance(getComputedStyle(control.querySelector(selector)).color);
                    const surface = luminance(background);
                    return (Math.max(foreground, surface) + 0.05) / (Math.min(foreground, surface) + 0.05);
                });
                return {border: outline.borderWidth, shadow: outline.boxShadow, zIndex: outline.zIndex, background, contrasts};
            });
            assert.equal(appearance.border, '3px', 'The active column must have a thicker outline');
            assert.ok(appearance.shadow.includes('rgb(255, 255, 255)'), 'The active outline must have a white separating edge');
            assert.equal(appearance.zIndex, '1', 'The active outline must appear above adjacent outlines');
            assert.equal(appearance.background, 'rgb(0, 161, 134)');
            assert.ok(appearance.contrasts.every(ratio => ratio >= 4.5), 'Both the value and breakpoint must meet text contrast requirements');
        };
        const first = frame.locator(workbenchFixture+' .pb-column').first();
        const second = frame.locator(workbenchFixture+' .pb-column').nth(1);
        const up = second.locator('.pb-size-changer__up');
        const sizingGeometry = () => frame.locator(workbenchFixture+' .pb-column, '+workbenchFixture+' p').evaluateAll(nodes => {
            const root = document.querySelector('#wjInline-docdata').getBoundingClientRect();
            return nodes.map(node => {
                const rect = node.getBoundingClientRect();
                return [rect.left - root.left, rect.top - root.top, rect.width, rect.height];
            });
        });
        const geometry = await sizingGeometry();
        await second.locator('p').hover();
        await checkActive(second);
        await up.hover();
        await checkActive(second);
        await first.locator('h2').hover();
        await checkActive(first);
        await frame.locator(hint).hover();
        await checkActive(null);
        assert.deepStrictEqual(await sizingGeometry(), geometry, 'Highlighting columns and controls must not change layout');
        await up.focus();
        await checkActive(second);
        await page.keyboard.press('Shift+Tab');
        assert.equal(await second.locator('.pb-size-changer__down').evaluate(node => node === document.activeElement), true);
        await checkActive(second);
        await page.keyboard.press('Tab');
        await checkActive(second);
        assert.equal(await up.evaluate(node => getComputedStyle(node).outlineWidth), '2px', 'The focused arrow must retain its own focus indicator');
        await first.locator('h2').hover();
        await checkActive(first);
        await frame.locator(hint).hover();
        await checkActive(second);
        assert.equal(await frame.evaluate(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data), initialHtml, 'Active sizing chrome must not enter saved content');

        // Exercise nested columns without publishing or changing the surrounding fixture.
        await second.evaluate(node => {
            const row = document.createElement('div');
            row.className = 'row pb-row pb-resize-nested-autotest';
            row.innerHTML = '<div class="col-12 pb-column pb-grid-element"><p>Nested sizing autotest</p></div>';
            node.append(row);
            window.pageBuilder.create_column_size_changer(row.firstElementChild);
            window.pageBuilder.update_column_size_label(row.firstElementChild);
            row.firstElementChild.prepend(row.querySelector('.pb-size-changer'));
        });
        const nested = second.locator('.pb-resize-nested-autotest .pb-column');
        await nested.locator('p').hover();
        await checkActive(nested);
        await nested.locator('.pb-size-changer__up').focus();
        await checkActive(nested);
        await second.locator('p').first().hover();
        await checkActive(second);
        await second.locator('.pb-resize-nested-autotest').evaluate(node => node.remove());

        const widths = [];
        for (const size of [6, 12, 'auto']) {
            await second.evaluate((node, size) => {
                const pb = window.pageBuilder;
                node.setAttribute(pb.column.attr_prefix + pb.get_actual_screen_size(), size);
                pb.update_column_size_label($(node));
            }, size);
            await checkControls();
            widths.push(await second.locator(':scope > .pb-size-changer').evaluate(node => node.getBoundingClientRect().width));
        }
        assert.ok(widths[0] < widths[1] && widths[1] < widths[2], 'The control must grow with two-digit values and auto');
        assert.ok(widths[0] < 120 && widths[2] < 128, 'Standard labels must remain compact');
        const sizePrefix = await frame.evaluateHandle(() => window.pbScreenSizePrefix);
        await second.evaluate(node => {
            window.pbScreenSizePrefix = () => 'col-wwww-';
            const pb = window.pageBuilder;
            node.setAttribute(pb.column.attr_prefix + pb.get_actual_screen_size(), 'auto');
            pb.update_column_size_label($(node));
        });
        await checkControls();
        assert.equal(await second.locator(':scope > .pb-size-changer').textContent(), 'auto / 12WWWW');
        assert.ok(await second.locator(':scope > .pb-size-changer').evaluate(node => node.getBoundingClientRect().width > 144), 'Long custom labels must be allowed to grow beyond the former fixed width');
        await second.evaluate(node => node.removeAttribute(window.pageBuilder.column.attr_prefix + 'col-wwww-'));
        await frame.evaluate(prefix => { window.pbScreenSizePrefix = prefix; }, sizePrefix);
        await sizePrefix.dispose();
        await second.evaluate(node => {
            const pb = window.pageBuilder;
            node.setAttribute(pb.column.attr_prefix + pb.get_actual_screen_size(), 6);
            pb.update_column_size_label($(node));
        });
        const originalStyle = await second.getAttribute('style');
        for (const width of [120, 80, 32]) {
            await second.evaluate((node, width) => {
                const css = getComputedStyle(node);
                const size = width + parseFloat(css.paddingLeft) + parseFloat(css.paddingRight) + 'px';
                Object.assign(node.style, {width: size, flexBasis: size, maxWidth: 'none'});
            }, width);
            await frame.waitForFunction(() => window.pageBuilder.ui.frame === null);
            await checkControls();
        }
        await second.evaluate((node, style) => style === null ? node.removeAttribute('style') : node.setAttribute('style', style), originalStyle);
        assert.ok(await up.getAttribute('aria-label'), 'Size buttons must have accessible names');
        await up.focus();
        await page.keyboard.press('Space');
        await frame.waitForFunction(selector => document.querySelectorAll(selector+' .pb-column')[1].classList.contains('col-xl-7'), workbenchFixture);
        assert.equal(await up.evaluate(node => node === document.activeElement), true, 'Changing width must preserve focus');
        await checkActive(second);
        await frame.waitForFunction(selector => {
            const columns = document.querySelectorAll(selector+' .pb-column');
            const outline = document.querySelectorAll('.pb-outline:not([hidden])')[1].getBoundingClientRect();
            const rect = columns[1].getBoundingClientRect();
            return rect.top > columns[0].getBoundingClientRect().top && Math.abs(rect.top-outline.top-4) < 0.5;
        }, workbenchFixture);
        await checkControls();
        await frame.locator('.exit-inline-editor a[href*="pbSetWindowSize(\'tablet\')"]').click();
        await frame.waitForFunction(selector => document.querySelectorAll(selector+' .pb-size-changer__number')[1].textContent === '6 / 12MD', workbenchFixture);
        await checkHint('MD', '768–1199');
        await up.click();
        assert.ok(await second.evaluate(node => node.classList.contains('col-md-7') && node.classList.contains('col-xl-7')), 'Device edits must preserve the other breakpoint');
        await checkControls();
        await second.locator('.pb-size-changer__down').focus();
        await page.keyboard.press('Enter');
        await frame.waitForFunction(selector => document.querySelectorAll(selector+' .pb-column')[1].classList.contains('col-md-6'), workbenchFixture);
        await checkActive(second);
        await frame.locator(hint+' [data-pb-action=end-resize]').click();
        await frame.waitForFunction(() => !document.querySelector('.pb-is-resize-columns') && !document.querySelector('.pb-outline:not([hidden])'));
        assert.equal(await frame.locator(hint).isVisible(), false, 'The hint exit must close sizing mode');
        await checkActive(null);
        await assertWorkbenchInsertionRow(frame, false);
        assert.equal(await frame.evaluate(() => localStorage.getItem('webjet.pagebuilder.guides')), 'hidden');
        assert.equal(await frame.evaluate(() => document.activeElement?.dataset.pbAction), 'resize');
        await frame.locator(resize).click();
        await frame.waitForFunction(() => !!document.querySelector('.pb-outline-layer.is-resizing .pb-outline:not([hidden])'));
        await page.keyboard.press('Escape');
        await frame.waitForFunction(() => !document.querySelector('.pb-is-resize-columns') && !document.querySelector('.pb-outline:not([hidden])'));
        assert.equal(await frame.locator(resize).getAttribute('aria-pressed'), 'false');
        assert.equal(await frame.locator(hint).isVisible(), false, 'Escape must also hide the sizing hint');
        await assertWorkbenchInsertionRow(frame, false);
        assert.equal(await frame.evaluate(() => document.activeElement?.dataset.pbAction), 'resize', 'Escape must restore focus to the normal width control');
        await frame.locator('.exit-inline-editor a[href*="pbSetWindowSize(\'desktop\')"]').click();
        // The real page includes a short heading row directly above a multi-column row.
        await frame.locator('.pb-column.col-3.text-center h3').first().click();
        await frame.locator(resize).click();
        await frame.waitForFunction(() => !!document.querySelector('.pb-outline-layer.is-resizing'));
        await frame.locator(hint).hover();
        assert.ok(await checkControls() >= 4, 'The fixture must include the short heading and content columns');
        await frame.locator('.exit-inline-editor a[href*="pbSetWindowSize(\'tablet\')"]').click();
        await frame.waitForFunction(() => document.querySelector('.pb-resize-hint strong').textContent.startsWith('MD'));
        await checkControls();
        const realColumn = frame.locator('.pb-column.col-3.text-center').nth(1);
        await realColumn.locator('h3').hover();
        await checkActive(realColumn);
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/pagebuilder-resize-active.png'});
        await frame.locator('.exit-inline-editor a[href*="pbSetWindowSize(\'phone\')"]').click();
        await frame.waitForFunction(() => innerWidth < 768);
        await frame.waitForFunction(() => Array.from(document.querySelectorAll('.pb-is-resize-columns .pb-size-changer__number small')).every(node => node.textContent === ''));
        await checkHint('', '768');
        const viewport = await frame.evaluate(() => innerWidth);
        const exit = await frame.locator(hint+' [data-pb-action=end-resize]').evaluate(node => ({left: node.getBoundingClientRect().left, right: node.getBoundingClientRect().right}));
        assert.ok(exit.left >= 0 && exit.right <= viewport, 'The hint exit must remain reachable beside wrapped text on mobile');
        await checkControls();
        const originalPrefix = await frame.evaluateHandle(() => window.pbScreenSizePrefix);
        await frame.evaluate(() => {
            window.pbScreenSizePrefix = () => 'col-sm-';
            window.dispatchEvent(new Event('resize'));
        });
        await frame.waitForFunction(() => document.querySelector('.pb-resize-hint strong').textContent.startsWith('SM'));
        assert.equal(await frame.locator(hint+' strong').textContent(), await frame.evaluate(() => 'SM — '+window.pageBuilder.ui.labels.resizeCustom), 'Custom breakpoints must not inherit guessed device ranges');
        await frame.evaluate(original => {
            window.pbScreenSizePrefix = original;
            window.dispatchEvent(new Event('resize'));
        }, originalPrefix);
        await originalPrefix.dispose();
        await page.keyboard.press('Escape');
        await frame.waitForFunction(() => !document.querySelector('.pb-is-resize-columns'));
        await frame.locator('.exit-inline-editor a[href*="pbSetWindowSize(\'desktop\')"]').click();
    });
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('workbench outline modes, offsets and remembered preference', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const button = '.pb-workbench [data-pb-action=guides]';
    const before = await workbenchGeometry(I);
    const initial = await I.executeScript(() => ({
        icon: document.querySelector('[data-pb-action=guides] path:not([stroke=none])').getAttribute('d'),
        html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data
    }));
    I.seeElement(button+'[data-pb-guides=selected]');
    I.click('.pb-workbench [data-pb-action=structure]');
    I.click(button);
    I.seeElement(button+'[data-pb-guides=hidden]');
    I.waitForInvisible('.pb-outline:not([hidden])', 10);
    I.seeElement('.pb-structure');
    I.seeElement('.pb-workbench [data-pb-action=resize]');
    const hiddenIcon = await I.grabAttributeFrom(button+' path:not([stroke=none])', 'd');
    assert.notStrictEqual(hiddenIcon, initial.icon, 'Hidden outlines must have their own crossed-out eye icon');
    I.click(button);
    I.seeElement(button+'[data-pb-guides=all]');
    I.waitForVisible('.pb-outline[data-type=section]:not([hidden])', 10);
    const all = await I.executeScript(() => ({
        icon: document.querySelector('[data-pb-action=guides] path:not([stroke=none])').getAttribute('d'),
        stored: localStorage.getItem('webjet.pagebuilder.guides'),
        outlines: Array.from(document.querySelectorAll('.pb-outline:not([hidden])')).map(node => {
            const rect = node.getBoundingClientRect();
            return {type: node.dataset.type, left: rect.left, top: rect.top, right: rect.right, bottom: rect.bottom,
                color: getComputedStyle(node).borderColor, pointerEvents: getComputedStyle(node).pointerEvents};
        }),
        html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data
    }));
    assert.deepStrictEqual(all.outlines.map(outline => outline.type), ['column', 'row', 'container', 'section']);
    assert.strictEqual(new Set(all.outlines.map(outline => outline.color)).size, 4, 'Each structural level must keep its distinct color');
    assert.ok(all.outlines.every(outline => outline.pointerEvents === 'none'), 'All outlines must let clicks reach the content');
    for (let index = 1; index < all.outlines.length; index++) {
        const inner = all.outlines[index - 1], outer = all.outlines[index];
        assert.ok(outer.left <= inner.left - 4 && outer.top <= inner.top - 4 &&
            outer.right >= inner.right + 4 && outer.bottom >= inner.bottom + 4,
        'Ancestor borders must be separated even where the underlying block edges coincide');
    }
    assert.notStrictEqual(all.icon, initial.icon, 'The hierarchy mode must have a distinct layers icon');
    assert.notStrictEqual(all.icon, hiddenIcon);
    assert.strictEqual(all.stored, 'all');
    assert.strictEqual(all.html, initial.html, 'Outline preferences and helper elements must never enter saved HTML');
    assert.deepStrictEqual(await workbenchGeometry(I), before, 'All outline modes must preserve box sizes and text wrapping');
    I.click('.pb-structure [data-pb-action=close-structure]');
    I.saveScreenshot('pagebuilder-outline-hierarchy.png');
    I.click(workbenchFixture+' > .container > p.pb-editable');
    I.waitForVisible('.pb-outline[data-type=text]:not([hidden])', 10);
    I.seeNumberOfVisibleElements('.pb-outline', 3);
    I.click(button);
    I.seeElement(button+'[data-pb-guides=selected]');
    I.seeNumberOfVisibleElements('.pb-outline', 1);
    I.click(button);
    I.seeElement(button+'[data-pb-guides=hidden]');
    I.click(button);
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible(button+'[data-pb-guides=all]', 20);

    const fallback = await I.executeScript(() => {
        const builder = window.pageBuilder;
        localStorage.setItem('webjet.pagebuilder.guides', 'invalid-autotest');
        builder.destroy_workbench();
        builder.create_workbench();
        const invalid = builder.ui.guideMode;
        const descriptor = Object.getOwnPropertyDescriptor(window, 'localStorage');
        try {
            Object.defineProperty(window, 'localStorage', {configurable: true, get() { throw new Error('autotest blocked storage'); }});
            builder.destroy_workbench();
            builder.create_workbench();
            builder.workbench_action('guides');
            return {invalid, blocked: builder.ui.guideMode};
        } finally {
            Object.defineProperty(window, 'localStorage', descriptor);
            localStorage.removeItem('webjet.pagebuilder.guides');
        }
    });
    assert.deepStrictEqual(fallback, {invalid: 'selected', blocked: 'hidden'}, 'Invalid or unavailable storage must not prevent outline switching');
    I.switchTo();
    DTE.cancel();
});

for (const action of ['duplicate', 'move', 'insert', 'paste']) {
    Scenario('structure navigation preserves the '+action+' operation', async ({I, DTE, Document}) => {
        await openWorkbenchFixture(I, DTE, Document);
        const original = await I.executeScript(() => {
            const destination = document.querySelector('#wjInline-docdata > section:last-of-type .pb-column');
            destination.classList.add('pb-navigation-destination-autotest');
            destination.parentElement.classList.add('pb-navigation-row-autotest');
            destination.querySelector('h3').textContent = 'Destination autotest';
            return {
                html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data,
                height: document.querySelector('.pb-workbench').getBoundingClientRect().height
            };
        });
        const toolbar = '.pb-workbench';
        if (action === 'paste') {
            I.click(toolbar+' [data-pb-action=more]');
            I.click(toolbar+' [data-pb-action=copy]');
        }
        if (action !== 'insert') I.click(toolbar+' [data-pb-action=more]');
        I.click(toolbar+' [data-pb-action='+action+']');
        const mode = action === 'insert' || action === 'paste' ? 'inserting' : 'moving';
        I.waitForVisible(toolbar+'.is-'+mode, 10);
        I.seeElement(toolbar+' [data-pb-action=structure]:enabled');
        const state = await I.executeScript(() => ({
            height: document.querySelector('.pb-workbench').getBoundingClientRect().height,
            paste: window.pageBuilder.ui.pasting
        }));
        I.assertEqual(state.height, original.height, 'The mode toolbar must keep its original height');
        I.click(toolbar+' [data-pb-action=structure]');
        I.waitForVisible('.pb-structure [role=treeitem]', 10);
        const branch = '.pb-structure > ul > li:first-child';
        I.click(branch+' > div [data-pb-expand]');
        I.seeElement(branch+'[aria-expanded=false]');
        I.pressKey('ArrowRight');
        I.seeElement(branch+'[aria-expanded=true]');
        I.fillField('.pb-structure input[type=search]', 'Destination autotest');
        const destination = locate('.pb-structure [role=treeitem][data-type=column] > div').withText('Destination autotest');
        I.waitForVisible(destination, 10);
        if (action === 'move' || action === 'paste') {
            I.pressKey('Tab');
            I.pressKey('End');
            I.pressKey('Enter');
        } else I.click(destination);
        I.waitForInvisible('.pb-structure', 10);
        I.seeElement(toolbar+'.is-'+mode);
        const navigation = await I.executeScript(() => {
            const pb = window.pageBuilder, target = document.querySelector('.pb-navigation-destination-autotest');
            const top = document.querySelector('.pb-workbench').getBoundingClientRect().bottom;
            return {
                selectedSource: pb.ui.selected === document.querySelector('.pb-workbench-copy').closest('.pb-column'),
                treeTarget: pb.ui.treeTarget === target,
                offset: target.getBoundingClientRect().top - top,
                visible: target.getBoundingClientRect().top < innerHeight,
                atBottom: Math.abs(scrollY + innerHeight - document.scrollingElement.scrollHeight) < 2,
                paste: pb.ui.pasting,
                html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data,
                focus: document.activeElement.dataset.pbAction
            };
        });
        I.assertTrue(navigation.selectedSource, 'Tree navigation must preserve the source block');
        I.assertTrue(navigation.treeTarget, 'Tree navigation must remember the destination independently');
        I.assertTrue(navigation.visible && navigation.offset >= 19 && (navigation.offset <= 21 || navigation.atBottom), 'The destination must be revealed below the toolbar, allowing the document bottom to limit scrolling');
        I.assertEqual(navigation.focus, 'structure', 'Closing the tree must restore keyboard focus without scrolling back');
        I.assertDeepEqual(navigation.paste, state.paste, 'Navigation must preserve the active clipboard snapshot');
        I.assertEqual(navigation.html, original.html, 'Navigation must not edit content or complete the operation');
        I.click(toolbar+' [data-pb-action=structure]');
        I.waitForVisible('.pb-structure', 10);
        I.seeInField('.pb-structure input[type=search]', 'Destination autotest');
        I.seeElement('.pb-structure [role=treeitem][data-type=column][aria-selected=true]');
        I.saveScreenshot('pagebuilder-structure-'+action+'.png');
        I.pressKey('Escape');
        I.waitForInvisible('.pb-structure', 10);
        I.seeElement(toolbar+'.is-'+mode);
        I.pressKey('Escape');
        I.waitForInvisible(toolbar+'.is-'+mode, 10);
        I.assertEqual(await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data), original.html, 'A second Escape must cancel without changing content');

        if (action === 'duplicate' || action === 'move') {
            I.click(toolbar+' [data-pb-action=more]');
            I.click(toolbar+' [data-pb-action='+action+']');
            I.click(toolbar+' [data-pb-action=structure]');
            I.waitForVisible(destination, 10);
            I.click(destination);
            I.waitForInvisible('.pb-structure', 10);
            await chooseWorkbenchInsertion(I, 'column', '.pb-navigation-row-autotest', 1, false);
            I.waitForElement('.pb-navigation-destination-autotest + .pb-column .pb-workbench-copy', 10);
            I.assertEqual(await I.grabNumberOfVisibleElements('.pb-workbench-copy'), action === 'duplicate' ? 2 : 1, 'Completing the operation must use the original source at the navigated destination');
        }
        if (action === 'paste') I.executeScript(() => localStorage.removeItem('webjet.pagebuilder.clipboard'));
        I.switchTo();
        I.amAcceptingPopups();
        DTE.cancel();
    });
}

Scenario('workbench move and duplicate hints share the toolbar with structure and restore focus', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const before = await workbenchGeometry(I);
    await I.usePlaywrightTo('verify destination hints, cancellation and completed duplication', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const bar = frame.locator('.pb-workbench');
        const initialHtml = await frame.evaluate(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
        for (const width of [1440, 1057, 720]) {
            await page.setViewportSize({width, height: 1052});
            for (const action of ['duplicate', 'move']) {
                const normalHeight = await bar.evaluate(element => element.getBoundingClientRect().height);
                await bar.locator('[data-pb-action=more]').click();
                await bar.locator('[data-pb-action='+action+']').click();
                await bar.locator('.pb-move-hint').waitFor({state: 'visible'});
                assert.deepStrictEqual(await bar.locator('button:visible').evaluateAll(buttons => buttons.map(button => button.dataset.pbAction)), ['structure', 'end-move'], 'The destination hint must retain structure navigation');
                assert.equal(await bar.evaluate(element => element.getBoundingClientRect().height), normalHeight, 'Starting an operation must preserve the toolbar height');
                assert.equal(await frame.locator('.pb-notify').isVisible(), false, 'Choosing a destination must not show the old notification popup');
                assert.equal(await bar.locator('.pb-move-hint [role=status]').textContent(), action === 'duplicate' ? 'Vyberte miesto, kam chcete blok duplikovať.' : 'Vyberte miesto, kam chcete blok presunúť.', 'Each operation must explain which destination to choose');
                assert.ok((await bar.locator('[data-pb-action=end-move]').textContent()).includes('Esc'), 'The Exit action must advertise the Escape shortcut');
                assert.equal(await frame.evaluate(() => document.activeElement.dataset.pbAction), 'end-move', 'The destination hint must focus its Exit action');
                const layout = await bar.evaluate(element => {
                    const hint = element.querySelector('.pb-move-hint'), button = hint.querySelector('button');
                    const barRect = element.getBoundingClientRect(), hintRect = hint.getBoundingClientRect(), buttonRect = button.getBoundingClientRect();
                    const structureRect = element.querySelector('[data-pb-action=structure]').getBoundingClientRect();
                    return {singleRow: Math.abs(structureRect.top - hintRect.top) <= 1 && hintRect.left >= structureRect.right, fits: hint.scrollWidth <= hint.clientWidth, exitRight: buttonRect.right <= barRect.right && buttonRect.right >= barRect.right - 12};
                });
                assert.deepStrictEqual(layout, {singleRow: true, fits: true, exitRight: true}, 'The hint must fit one toolbar row with Exit aligned to the right');
                if (width === 1057 && action === 'duplicate') await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path:'../../../build/test/pagebuilder-duplicate-hint.png'});
                if (action === 'duplicate') await bar.locator('[data-pb-action=end-move]').click();
                else await page.keyboard.press('Escape');
                await bar.locator('.pb-move-hint').waitFor({state: 'hidden'});
                await bar.locator('[data-pb-action=more]:enabled').waitFor({state: 'visible'});
                assert.equal(await frame.locator('#wjInline-docdata.pb-is-moving-child, .pb-is-moving, .pb-is-duplicable-target').count(), 0, 'Cancelling must clear every destination and source marker');
                assert.equal(await frame.evaluate(() => document.activeElement.dataset.pbAction), 'more', 'Cancelling must return focus to the action menu button');
                assert.equal(await frame.evaluate(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data), initialHtml, 'Cancelling must preserve the authored content');
            }
        }
        await page.setViewportSize({width: 1440, height: 1000});
    });
    // CKEditor can split text nodes on focus without changing their rendered geometry.
    const bounds = items => items.map(({left, top, width, height}) => ({left, top, width, height}));
    assert.deepStrictEqual(bounds(await workbenchGeometry(I)), bounds(before), 'Cancelling must restore the original canvas geometry');
    I.click(locate(workbenchFixture+' li.pb-duplicable-element').first());
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=duplicate]');
    I.waitForVisible('.pb-move-hint', 10);
    await chooseWorkbenchInsertion(I, 'item', workbenchFixture+' ul', 2, false);
    I.waitForElement(workbenchFixture+' li.pb-duplicable-element:nth-child(3)', 10);
    I.waitForInvisible('.pb-move-hint', 10);
    I.waitForVisible('.pb-workbench [data-pb-action=duplicate-adjacent]:enabled', 10);
    I.dontSeeElement('.pb-notify');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('workbench move and duplicate reuse typed insertion destinations', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await I.executeScript(() => {
        const pb = window.pageBuilder, section = document.createElement('section');
        section.className = 'pb-destination-autotest';
        section.innerHTML = '<h2>Destination autotest</h2><div class="'+pb.grid.container_default_class+'"><div class="'+pb.grid.row_default_class+'"></div></div>';
        pb.$wrapper.append(section);
        window.markPbElements('doc_data');
        pb.create_empty_placeholder(section.querySelector('.pb-row'));
    });
    const html = await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
    for (const type of ['column', 'container', 'section']) {
        for (const action of ['duplicate', 'move']) {
            I.click(workbenchFixture+' .pb-workbench-copy');
            I.click(locate('.pb-workbench-path button[data-type='+type+']').last());
            I.click('.pb-workbench [data-pb-action=more]');
            I.click('.pb-workbench [data-pb-action='+action+']');
            I.waitForVisible('.pb-move-hint', 10);
            I.waitForVisible('.pb-insert-layer:not([hidden]) button', 10);
            I.dontSeeElement('.pb-plus-button');
            const state = await I.executeScript(() => {
                const pb = window.pageBuilder, points = pb.ui.insertPoints;
                const source = pb.$wrapper.find('.pb-is-moving')[0];
                return {
                    types: [...new Set(points.map(point => point.type))],
                    insideSource: points.some(point => point.parent === source || source.contains(point.parent)),
                    noOp: points.some(point => point.next === source || point.previous === source),
                    unique: points.every((point, index) => !points.slice(0, index).some(other => other.parent === point.parent && other.next === point.next && other.previous === point.previous)),
                    html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data
                };
            });
            assert.deepStrictEqual(state.types, [type], 'Only destinations matching the source type must be offered');
            assert.equal(state.insideSource, false, 'The source must never contain its own destination');
            assert.equal(state.noOp, action === 'duplicate', 'Only duplication may target a boundary next to the source');
            assert.equal(state.unique, true, 'Each sibling boundary must have one destination');
            assert.equal(state.html, html, 'Choosing destinations must not change serialized content');
            I.pressKey('Escape');
            I.waitForInvisible('.pb-insert-layer', 10);
            I.dontSeeElement('.pb-insert-space');
        }
    }
    I.click(workbenchFixture+' .pb-workbench-copy');
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=duplicate]');
    I.waitForVisible('.pb-insert-layer:not([hidden]) button', 10);
    await assertWorkbenchColumnInsertion(I);
    I.saveScreenshot('pagebuilder-duplicate-insertion.png');
    I.switchTo();
    I.executeScript(() => window.pbSetWindowSize('phone'));
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    // CodeceptJS waitForFunction does not support its FrameLocator context.
    await I.usePlaywrightTo('wait for wrapped duplication destinations', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => {
            const pb = window.pageBuilder, points = pb.ui.insertPoints.filter(point => point.parent.closest('.pb-workbench-autotest'));
            return innerWidth < 768 && pb.ui.insertWidth === innerWidth && points.length === 3 && points.every(point => point.space);
        });
    });
    I.switchTo();
    I.executeScript(() => window.pbSetWindowSize('desktop'));
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    await I.usePlaywrightTo('wait for desktop duplication destinations', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => innerWidth >= 768 && window.pageBuilder.ui.insertWidth === innerWidth);
    });
    await assertWorkbenchColumnInsertion(I);
    await chooseWorkbenchInsertion(I, 'column', workbenchFixture+' .row', 2, false);
    I.waitForInvisible('.pb-insert-layer', 10);
    I.waitForVisible('.pb-workbench [data-pb-action=more]:enabled', 10);
    assert.equal(await I.grabNumberOfVisibleElements(workbenchFixture+' .pb-column'), 3, 'Duplication must add exactly one column');
    I.dontSeeElement('.pb-library');
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=move]');
    I.waitForVisible('.pb-insert-layer:not([hidden]) button', 10);
    I.click('.pb-workbench [data-pb-action=structure]');
    I.fillField('.pb-structure input[type=search]', 'Destination autotest');
    I.click('.pb-structure [role=treeitem][data-type=section] > div');
    I.waitForInvisible('.pb-structure', 10);
    await chooseWorkbenchInsertion(I, 'column', '.pb-destination-autotest .pb-row', 0, false);
    I.waitForInvisible('.pb-insert-layer', 10);
    I.waitForElement('.pb-destination-autotest .pb-workbench-copy', 10);
    assert.equal(await I.grabNumberOfVisibleElements(workbenchFixture+' .pb-column'), 2, 'Moving must remove the source from its previous row');
    assert.equal(await I.grabNumberOfVisibleElements('.pb-destination-autotest .pb-column'), 1, 'An empty row must accept the moved column');
    I.dontSeeElement('.pb-insert-space');
    const saved = await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
    assert.ok(!/pb-insert-(space|point)|pb-is-moving|pb-is-inserting/.test(saved), 'Completed operations must leave no insertion helpers in saved content');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('workbench quick actions, source markers and clean serialization', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    I.click(locate(workbenchFixture+' li.pb-duplicable-element').first());
    I.waitForVisible('.pb-outline[data-type=item]', 10);
    I.dontSeeElement('.pb-workbench [data-pb-action=style]');
    I.dontSeeElement('.pb-workbench [data-pb-action=resize]');
    I.click('.pb-workbench [data-pb-action=duplicate-adjacent]');
    I.waitForElement(workbenchFixture+' li.pb-duplicable-element:nth-child(3)', 10);
    let texts = await I.executeScript((root, selector) => Array.from(document.querySelectorAll(selector+' li')).map(element => Array.from(element.childNodes).filter(node => node.nodeType === Node.TEXT_NODE).map(node => node.textContent.trim()).join('')), workbenchFixture);
    assert.deepStrictEqual(texts, ['First autotest item', 'First autotest item', 'Second autotest item']);
    I.dontSeeElement('#wjInline-docdata.pb-is-moving-child');
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=next]');
    const moved = await I.executeScript((root, selector) => ({
        selectedLast: window.pageBuilder.ui.selected === document.querySelector(selector+' li:last-child'),
        html: window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data
    }), workbenchFixture);
    assert.strictEqual(moved.selectedLast, true, 'Quick move must select the moved clone');
    assert.ok(moved.html.includes('pb-duplicable'), 'Authored duplicable markers must survive serialization');
    assert.ok(moved.html.includes('overflow:hidden') || moved.html.includes('overflow: hidden'), 'Authored style must survive serialization');
    for (const token of ['pb-workbench-path', 'pb-structure', 'pb-outline-layer', 'pb-has-workbench', 'pb-hide-guides', 'data-pb-action', 'data-ckeditor-instance', 'pb-duplicable-element', 'pb-toolbar']) {
        assert.ok(!moved.html.includes(token), 'Serialized HTML must not contain runtime chrome: '+token);
    }
    I.click('.pb-workbench [data-pb-action=more]');
    I.seeElement('.pb-workbench [data-pb-action=next]:disabled');
    I.pressKey('Escape');
    I.click(workbenchFixture+' > .container > p.pb-editable');
    I.waitForVisible('.pb-outline[data-type=text]', 10);
    I.dontSeeElement('.pb-workbench [data-pb-action=duplicate-adjacent]');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

/** Waits for real editing focus, including asynchronously recreated inline editors. */
async function assertWorkbenchEditorFocused(I, selector) {
    await I.usePlaywrightTo('wait for CKEditor focus and its shared toolbar', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(selector => {
            const element = document.querySelector(selector)?.closest('[data-ckeditor-instance]');
            const editor = element && CKEDITOR.instances[element.dataset.ckeditorInstance];
            return editor?.status === 'ready' && editor.focusManager.hasFocus &&
                element.contains(document.activeElement) &&
                document.querySelector('#wjInlineCkEditorToolbarElement').getBoundingClientRect().height > 50;
        }, selector, {timeout: 10000});
    });
}

Scenario('workbench keeps CKEditor toolbar after deleting the active column', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    I.executeScript((root, selector) => document.querySelector(selector).closest('[data-ckeditor-instance]').focus(), workbenchFixture+' .pb-workbench-copy');
    await assertWorkbenchEditorFocused(I, workbenchFixture+' .pb-workbench-copy');
    const initial = await I.executeScript((root, selector) => ({
        editor: document.querySelector(selector+' .pb-workbench-copy').closest('[data-ckeditor-instance]').dataset.ckeditorInstance,
        height: document.querySelector('#inlineEditorToolbarTop').getBoundingClientRect().height
    }), workbenchFixture);
    I.amAcceptingPopups();
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=remove]');
    I.acceptPopup();
    I.waitForDetached(workbenchFixture+' .pb-workbench-copy', 10);
    await assertWorkbenchEditorFocused(I, workbenchFixture+' .pb-column p');
    const state = await I.executeScript((root, initial) => ({
        destroyed: CKEDITOR.instances[initial.editor] === undefined,
        height: document.querySelector('#inlineEditorToolbarTop').getBoundingClientRect().height
    }), initial);
    assert.strictEqual(state.destroyed, true, 'Deleting a column must destroy its CKEditor instance');
    assert.strictEqual(state.height, initial.height, 'Deleting the active column must not collapse the toolbar header');
    I.type(' focused-autotest');
    I.see('focused-autotest', workbenchFixture+' .pb-column');

    // Delete a whole section at the end of the page to exercise the previous-editor fallback.
    const previousEditor = await I.executeScript((root, selector) => {
        const section = document.querySelector(selector);
        section.parentElement.append(section);
        return Array.from(document.querySelectorAll('#wjInline-docdata [data-ckeditor-instance]'))
            .filter(element => !section.contains(element)).pop().dataset.ckeditorInstance;
    }, workbenchFixture);
    I.click(workbenchFixture+' .pb-column p');
    I.click('.pb-workbench-path [data-type=section]');
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=remove]');
    I.acceptPopup();
    I.waitForDetached(workbenchFixture, 10);
    await assertWorkbenchEditorFocused(I, '[data-ckeditor-instance="'+previousEditor+'"]');
    I.switchTo();
    DTE.cancel();
});

for (const width of [1440, 1100, 740]) {
    Scenario('workbench preserves empty CKEditor toolbar space at '+width+'px', async ({I, DT, DTE, Document}) => {
        Document.resetPageBuilderMode();
        checkNewPageTemplate(34495, false, I, DT, DTE);
        I.switchTo();
        I.resizeWindow(width, 1000);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.click('#wjInline-docdata .column-content p');
        I.waitForVisible('#wjInlineCkEditorToolbarElement .cke_top', 10);

        // Let layout observers finish before comparing the rendered toolbar geometry.
        const geometry = () => I.executeScript(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(() => {
            const rect = selector => document.querySelector(selector).getBoundingClientRect();
            resolve({
                contentHeight: rect('#wjInlineCkEditorToolbarOffsetElement').height,
                hostHeight: rect('#inlineEditorToolbarTop').height,
                placeholderHeight: rect('#inlineEditorToolbarTopPlaceHolder').height,
                barTop: rect('.pb-workbench').top,
                selectorBottom: rect('#DTE_Field_data-editorTypeSelector').bottom,
                background: getComputedStyle(document.querySelector('#wjInlineCkEditorToolbarOffsetElement')).backgroundColor
            });
        }))));
        const initial = await geometry();
        I.assertAbove(initial.contentHeight, 50, 'The CKEditor toolbar must be visible before deletion');
        if (await I.grabNumberOfVisibleElements('.pb-workbench [data-pb-action=ancestors]')) I.click('.pb-workbench [data-pb-action=ancestors]');
        I.click('.pb-workbench-path [data-type=section]');
        I.amAcceptingPopups();
        I.click('.pb-workbench [data-pb-action=more]');
        I.click('.pb-workbench [data-pb-action=remove]');
        I.acceptPopup();
        I.waitForDetached('#wjInline-docdata [data-ckeditor-instance]', 10);
        I.dontSeeElement('#wjInlineCkEditorToolbarElement .cke_top');
        const empty = await geometry();
        I.assertDeepEqual(empty, initial, 'Deleting the last section must preserve the toolbar surface and canvas offset');
        I.assertTrue(empty.barTop >= empty.selectorBottom, 'The PageBuilder toolbar must stay below the editor selector');
        I.assertEqual(empty.background, 'rgb(243, 243, 246)', 'The empty toolbar must retain the existing grey surface');
        I.saveScreenshot('pagebuilder-empty-toolbar-'+width+'.png');

        I.click('.pb-empty-placeholder-wrapper .pb-empty-placeholder__button');
        I.waitForVisible('.pb-library--section', 10);
        I.click('.pb-library--section .library-tab-link:nth-child(1)');
        I.click('.pb-library--section .library-tab-item-button[data-library-item-id="pb-basic-2.4"]');
        I.waitForVisible('#wjInline-docdata [data-ckeditor-instance]', 10);
        I.click(locate('#wjInline-docdata .column-content p').first());
        I.waitForVisible('#wjInlineCkEditorToolbarElement .cke_top', 10);
        I.assertDeepEqual(await geometry(), initial, 'Inserting an editable section must restore the toolbar without moving the canvas');

        const restoredStyle = await I.executeScript(() => {
            const builder = window.pageBuilder;
            const original = builder.ui.oldToolbarContentStyle;
            builder.destroy_workbench();
            const restored = $('#wjInlineCkEditorToolbarOffsetElement').attr('style');
            builder.create_workbench();
            return {original: original || '', restored: restored || ''};
        });
        I.assertEqual(restoredStyle.restored, restoredStyle.original, 'Destroying PageBuilder chrome must restore the original toolbar content style');
        I.switchTo();
        DTE.cancel();
        I.wjSetDefaultWindowSize();
    });
}

Scenario('workbench keeps CKEditor toolbar when moving a column in both directions', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const selector = workbenchFixture+' .pb-workbench-copy';
    I.executeScript((root, selector) => document.querySelector(selector).closest('[data-ckeditor-instance]').focus(), selector);
    await assertWorkbenchEditorFocused(I, selector);
    await I.executeScript(() => {
        const toolbar = document.querySelector('#wjInlineCkEditorToolbarElement');
        window.pbAutotestToolbarHeights = [];
        window.pbAutotestToolbarObserver = new ResizeObserver(() => {
            window.pbAutotestToolbarHeights.push(toolbar.getBoundingClientRect().height);
        });
        window.pbAutotestToolbarObserver.observe(toolbar);
    });
    for (const action of ['next', 'previous']) {
        const initial = await I.executeScript((root, selector) => ({
            editor: document.querySelector(selector).closest('[data-ckeditor-instance]').dataset.ckeditorInstance,
            height: document.querySelector('#inlineEditorToolbarTop').getBoundingClientRect().height
        }), selector);
        I.click('.pb-workbench [data-pb-action=more]');
        I.click('.pb-workbench [data-pb-action='+action+']');
        await assertWorkbenchEditorFocused(I, selector);
        const state = await I.executeScript((root, params) => ({
            destroyed: CKEDITOR.instances[params.initial.editor] === undefined,
            selected: window.pageBuilder.ui.selected === document.querySelector(params.selector).closest('.pb-column'),
            height: document.querySelector('#inlineEditorToolbarTop').getBoundingClientRect().height
        }), {selector, initial});
        assert.strictEqual(state.destroyed, true, 'Moving a column must dispose of the original CKEditor instance');
        assert.strictEqual(state.selected, true, 'Editor focus must retain the moved column selection');
        assert.strictEqual(state.height, initial.height, 'Moving a column must preserve the toolbar header height');
    }
    const heights = await I.executeScript(() => {
        window.pbAutotestToolbarObserver.disconnect();
        return window.pbAutotestToolbarHeights;
    });
    assert.ok(heights.length > 0 && heights.every(height => height > 50), 'The shared toolbar must remain visible while CKEditor instances are recreated');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('workbench keyboard, responsive toolbar and lifecycle', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    I.click('.pb-workbench [data-pb-action=structure]');
    I.pressKey('Tab');
    I.pressKey('Home');
    I.pressKey('ArrowRight');
    I.pressKey('ArrowDown');
    I.pressKey('Enter');
    const treeFocus = await I.executeScript(() => ({ role: document.activeElement.getAttribute('role'), selected: document.activeElement.getAttribute('aria-selected') }));
    assert.deepStrictEqual(treeFocus, {role: 'treeitem', selected: 'true'}, 'Tree navigation must retain focus and select the requested block');
    I.pressKey('Escape');
    I.waitForInvisible('.pb-structure', 10);
    I.click(workbenchFixture+' .pb-workbench-copy');
    I.pressKey('End');
    I.type(' keyboard-autotest');
    I.waitForVisible('.pb-outline.is-quiet', 10);
    I.dontSeeElement('.pb-workbench [data-pb-action=style]');
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=style]');
    I.waitForVisible('.pb-modal', 10);
    I.pressKey('Escape');
    I.waitForInvisible('.pb-modal', 10);
    I.dontSeeElement('.pb-workbench-menu:not([hidden])');
    const editorText = await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
    assert.ok(editorText.includes('keyboard-autotest'), 'Opening and closing properties must preserve typed content');
    I.switchTo();
    I.executeScript(() => window.pbSetWindowSize('phone'));
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    await I.usePlaywrightTo('wait for responsive workbench sizing', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => window.innerWidth <= 576);
    });
    I.click('.pb-workbench [data-pb-action=ancestors]');
    I.waitForVisible('.pb-workbench-path.is-expanded', 10);
    I.pressKey('Escape');
    I.dontSeeElement('.pb-workbench-path.is-expanded');
    const responsive = await I.executeScript(() => {
        const toolbar = document.querySelector('.pb-workbench').getBoundingClientRect();
        return {fits: toolbar.width <= window.innerWidth, controlsFit: Array.from(document.querySelectorAll('.pb-workbench-actions button')).every(button => button.getBoundingClientRect().right <= window.innerWidth)};
    });
    assert.deepStrictEqual(responsive, {fits: true, controlsFit: true}, 'The mobile toolbar must keep all primary actions reachable');
    const destroyed = await I.executeScript(() => {
        const builder = window.pageBuilder;
        builder.destroy_workbench();
        const remaining = document.querySelectorAll('.pb-workbench, .pb-outline-layer, .pb-structure').length;
        builder.create_workbench();
        return {remaining, count: document.querySelectorAll('.pb-workbench').length};
    });
    assert.deepStrictEqual(destroyed, {remaining: 0, count: 1}, 'Recreating chrome must not retain old UI or duplicate its toolbar');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('reset PB settings', ({Document}) => {
    //reset PB settings
    Document.resetPageBuilderMode();
});

Scenario('bug - open window for file selection', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();

    const links = [
        { elementText: "Etiam orci", link: "/zo-sveta-financii/konsolidacia-napriec-trhmi.html" },
        { elementText: "archiv", link: "/zo-sveta-financii/trhy-su-nadalej-vydesene.html" }
    ];

    I.waitForElement("#DTE_Field_data-pageBuilderIframe");
    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    links.forEach(({ elementText, link }) => {
         I.waitForElement(locate("h3").withText(elementText), 10);
         I.click(locate("h3").withText(elementText));
         I.pressKey("Enter");
         insertLink(I, link);
         I.waitForVisible(locate(`a[href="${link}"]`).withText(link), 10);
    });

    I.switchTo();
    I.closeOtherTabs();
    I.clickCss('#datatableInit_modal button.btn.btn-warning.btn-preview');
    await Document.waitForTab();
    I.switchToNextTab();
    links.forEach(({ link }) => {
        I.waitForVisible(locate(`a[href="${link}"]`).withText(link), 20);
    });
    I.closeCurrentTab();
});

Scenario('clicking a switched preview image edits only that image', async ({ I, DTE, Document }) => {
    await openWorkbenchFixture(I, DTE, Document);
    const preview = workbenchFixture+' .autotest-preview';
    const first = '/admin/images/logo.gif';
    const second = '/templates/aceintegration/jet/assets/images/logo-jet.png';
    const replacement = '/admin/skins/webjet8/ckeditor/dist/plugins/image/images/noimage.png';
    await I.executeScript((root, [first, second]) => {
        const section = document.querySelector('section.pb-workbench-autotest');
        const preview = section.querySelector('.pb-column:last-child [data-ckeditor-instance]');
        preview.innerHTML = '<div class="autotest-preview"><img class="autoimg" src="'+first+'" style="display:block"> '+
            '<img class="autoimg" src="'+second+'" style="display:none"></div>';
        // Switch from the other editable column without invoking the CKEditor button dialog.
        section.querySelector('h2').addEventListener('click', () => {
            const images = preview.querySelectorAll('img');
            images[0].style.display = 'none';
            images[1].style.display = 'block';
        });
    }, [first, second]);
    I.click(preview+' img:first-child');
    I.waitForVisible('.cke_dialog_container', 10);
    I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_cancel');
    I.waitForInvisible('.cke_dialog_container', 10);
    I.click(workbenchFixture+' h2');
    I.click(preview+' img:nth-of-type(2)');
    I.waitForVisible('.cke_dialog_container', 10);
    I.switchTo('#wjImageIframeElement');
    I.waitForVisible('#txtUrl', 10);
    I.retry({retries: 8, minTimeout: 250, maxTimeout: 500}).seeInField('#txtUrl', second);
    I.fillField('#txtUrl', replacement);
    I.switchTo();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_ok');
    I.waitForInvisible('.cke_dialog_container', 10);

    I.seeNumberOfElements(preview+' img', 2);
    assert.equal(await I.grabAttributeFrom(preview+' img:first-child', 'src'), first);
    assert.equal(await I.grabAttributeFrom(preview+' img:last-child', 'src'), replacement);
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('clicking a switched preview image edits only that image', async ({ I, DTE, Document }) => {
    await openWorkbenchFixture(I, DTE, Document);
    const preview = workbenchFixture+' .autotest-preview';
    const first = '/admin/images/logo.gif';
    const second = '/templates/aceintegration/jet/assets/images/logo-jet.png';
    const replacement = '/admin/skins/webjet8/ckeditor/dist/plugins/image/images/noimage.png';
    await I.executeScript((root, [first, second]) => {
        const section = document.querySelector('section.pb-workbench-autotest');
        const preview = section.querySelector('.pb-column:last-child [data-ckeditor-instance]');
        preview.innerHTML = '<div class="autotest-preview"><img class="autoimg" src="'+first+'" style="display:block"> '+
            '<img class="autoimg" src="'+second+'" style="display:none"></div>';
        // Switch from the other editable column without invoking the CKEditor button dialog.
        section.querySelector('h2').addEventListener('click', () => {
            const images = preview.querySelectorAll('img');
            images[0].style.display = 'none';
            images[1].style.display = 'block';
        });
    }, [first, second]);
    I.click(preview+' img:first-child');
    I.waitForVisible('.cke_dialog_container', 10);
    I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_cancel');
    I.waitForInvisible('.cke_dialog_container', 10);
    I.click(workbenchFixture+' h2');
    I.click(preview+' img:nth-of-type(2)');
    I.waitForVisible('.cke_dialog_container', 10);
    I.switchTo('#wjImageIframeElement');
    I.waitForVisible('#txtUrl', 10);
    I.retry({retries: 8, minTimeout: 250, maxTimeout: 500}).seeInField('#txtUrl', second);
    I.fillField('#txtUrl', replacement);
    I.switchTo();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_ok');
    I.waitForInvisible('.cke_dialog_container', 10);

    I.seeNumberOfElements(preview+' img', 2);
    assert.equal(await I.grabAttributeFrom(preview+' img:first-child', 'src'), first);
    assert.equal(await I.grabAttributeFrom(preview+' img:last-child', 'src'), replacement);
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('bug - /thumb prefix and parameters in image url', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();

    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();

    var setData = { width: 300, height: 300 };
    await validateThumb(I, "Etiam orci", { width: 160, height: 160 }, setData);
    var setData2 = { width: 400, height: 300, ipMode: 3, bgColor: "ff0000" };
    await validateThumb(I, "Etiam orci", setData, setData2);
    var setData3 = { width: 500, height: 500, ipMode: 4, bgColor: "00ff00", noIp: true };
    await validateThumb(I, "Etiam orci", setData2, setData3);
    var setData4 = { width: 150, height: 0, ipMode: 1 };
    await validateThumb(I, "Etiam orci", setData3, setData4);
    await validateThumb(I, "Etiam orci", setData4, null);

    setData = { width: 200, height: 200 };
    await validateThumb(I, "intranetové riešenie", { width: 160, height: 160 }, setData);
    await validateThumb(I, "intranetové riešenie", setData, null);
});

async function validateThumb(I, elementText, checkData, setData = null) {
    I.say("---> validateThumb, element: "+elementText+", checkData: "+JSON.stringify(checkData)+", setData: "+JSON.stringify(setData));

    I.switchTo("#DTE_Field_data-pageBuilderIframe");

    var fixedSizeClass = "fixedSize-"+checkData.width+"-"+checkData.height;
    if (checkData.ipMode) fixedSizeClass += "-"+checkData.ipMode;
    else fixedSizeClass += "-5"; //default ip mode is 5
    if (checkData.bgColor) fixedSizeClass += "-"+checkData.bgColor;
    if (checkData.noIp) fixedSizeClass += "-true";

    var imgLocator = locate("div").withChild(locate("h3").withText(elementText)).find(locate("img."+fixedSizeClass));
    I.waitForElement(imgLocator, 10);
    I.click(imgLocator);
    I.switchTo(locate(".cke_dialog_container").withAttr({style: "display: flex; z-index: 10010;"}).find("table.cke_dialog #wjImageIframeElement"));

    I.waitForElement('#txtUrl', 10);
    I.wait(3); //wait to populate URL between ckeditor / elfinder
    const url = await I.grabValueFrom("#txtUrl");

    //
    I.say('Checking if the URL contains "/thumb/" only once.');
    const regex = /^(?!.*\bthumb\b.*\bthumb\b).*thumb.*/;
    assert.match(url, regex, 'URL does not contain "/thumb/" only once');

    if (checkData.height === 0) checkData.height = ""; //if height is 0, it should not be present in URL, so we check empty value
    //
    I.say('Checking if the URL contains the correct parameters: w='+checkData.width+', h='+checkData.height+', ip=5.');
    assert.match(url, new RegExp('w=' + checkData.width + "&"));
    assert.match(url, new RegExp('h=' + checkData.height + "&"));
    assert.match(url, new RegExp('ip=' + (checkData.ipMode || 5)));

    //
    I.say('Checking if the parameters are not duplicated in the URL.');
    assert.doesNotMatch(url, new RegExp('w=' + checkData.width + '.*w=' + checkData.width), "Parameter 'w' is duplicated in the URL");
    assert.doesNotMatch(url, new RegExp('h=' + checkData.height + '.*h=' + checkData.height), "Parameter 'h' is duplicated in the URL");
    assert.doesNotMatch(url, new RegExp('ip=' + (checkData.ipMode || 5) + '.*ip=' + (checkData.ipMode || 5)), "Parameter 'ip' is duplicated in the URL");

    //
    I.switchTo();
    I.switchTo("#DTE_Field_data-pageBuilderIframe");


    if (checkData.height === "") checkData.height = 0; //switch back to 0 for checking in field, if it was empty in URL

    //check values in thumbs dialog
    I.click(locate("a.cke_dialog_tab").withText("Miniatúra"));
    var widthLocator = locate(".cke_dialog_container").withAttr({style: "display: flex; z-index: 10010;"}).find(".cke_dialog_ui_vbox.cke_dialog_page_contents").withText("Režim").find(".cke_dialog_ui_text").withText("Šírka").find("input.cke_dialog_ui_input_text");
    var heightLocator = locate(".cke_dialog_container").withAttr({style: "display: flex; z-index: 10010;"}).find(".cke_dialog_ui_vbox.cke_dialog_page_contents").withText("Režim").find(".cke_dialog_ui_text").withText("Výška").find("input.cke_dialog_ui_input_text");
    var ipLocator = locate(".cke_dialog_container").withAttr({style: "display: flex; z-index: 10010;"}).find(".cke_dialog_ui_vbox.cke_dialog_page_contents").withText("Režim").find(".cke_dialog_ui_select").withText("Režim").find("select.cke_dialog_ui_input_select");
    var colorLocator = locate(".cke_dialog_container").withAttr({style: "display: flex; z-index: 10010;"}).find(".cke_dialog_ui_vbox.cke_dialog_page_contents").withText("Režim").find(".cke_dialog_ui_text").withText("Farba pozadia").find("input.cke_dialog_ui_input_text");
    var noIpLocator = locate(".cke_dialog_container").withAttr({style: "display: flex; z-index: 10010;"}).find(".cke_dialog_ui_vbox.cke_dialog_page_contents").withText("Režim").find(".cke_dialog_ui_checkbox").withText("Vypnúť bod záujmu").find("input.cke_dialog_ui_checkbox_input");
    const sizeLocator = locate('.cke_dialog_container').withAttr({style: "display: flex; z-index: 10010;"}).find('.cke_dialog_ui_select').withText('Rozmer miniatúry').find('select');
    if (await I.grabNumberOfVisibleElements(sizeLocator)) {
        I.selectOption(sizeLocator, 'Zadať vlastný rozmer…');
    }
    I.waitForVisible(ipLocator, 10);
    if (checkData.width) I.seeInField(widthLocator, checkData.width);
    if (checkData.height) I.seeInField(heightLocator, checkData.height);
    if (checkData.ipMode) I.seeInField(ipLocator, checkData.ipMode);
    if (checkData.bgColor) I.seeInField(colorLocator, checkData.bgColor);
    if (checkData.noIp === true) I.seeCheckboxIsChecked(noIpLocator);
    else  I.dontSeeCheckboxIsChecked(noIpLocator);

    if (setData !== null) {
        if (setData.width !== null) I.fillField(widthLocator, setData.width);
        if (setData.height !== null) I.fillField(heightLocator, setData.height);
        if (setData.ipMode) I.selectOption(ipLocator, setData.ipMode);
        if (setData.bgColor) I.fillField(colorLocator, setData.bgColor);
        if (setData.noIp === true) I.checkOption(noIpLocator);
        else I.uncheckOption(noIpLocator);
    }

    I.clickCss(".cke_dialog_ui_button_ok");

    await I.executeScript(() => {
        const element = document.querySelector('#cke_692_uiElement #wjImageIframeElement');
            if (element) {
              element.remove();
            }
    });

    I.switchTo();
}

function insertLink(I, link) {
    I.clickCss(".cke_button.cke_button__link.cke_button_off");
    I.waitForVisible(".cke_dialog_container:visible #wjLinkIframe", 10);
    I.switchTo(".cke_dialog_container:visible #wjLinkIframe");
    I.waitForVisible("#finder .elfinder-cwd-wrapper", 30);
    I.waitForVisible('#txtUrl', 10);
    I.fillField("#txtUrl", link);
    I.pressKey("Tab");
    I.switchTo();
    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_ok');
    I.waitForInvisible('.cke_dialog_container:visible', 10);
}

Scenario('BUG: when you open PB doc and then empty NON PB it has PB content', ({I, DTE, Document}) => {

    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=57");
    DTE.waitForEditor();
    DTE.waitForCkeditor();

    I.waitForElement("#DTE_Field_data-pageBuilderIframe");
    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    I.waitForElement(locate("h3").withText("Etiam orci"), 10);

    I.switchTo();
    DTE.cancel();

    I.clickCss("#datatableInit_wrapper .dt-buttons .buttons-create");
    DTE.waitForEditor();
    DTE.waitForCkeditor();

    I.waitForElement("#pills-dt-datatableInit-basic-tab.active", 10);
    I.clickCss("#pills-dt-datatableInit-content-tab");

    I.dontSeeElement("#DTE_Field_data-pageBuilderIframe");
    I.waitForElement(".cke_wysiwyg_frame.cke_reset", 10);

    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.dontSee("Etiam orci");
    I.switchTo();

    DTE.cancel();

});

async function checkStyleModal(docId, colSelector, isCustom, I, DTE, Apps) {

    //to force codemirror render all items
    I.resizeWindow(1280, 1800);

    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid="+docId);
    I.closeOtherTabs();
    DTE.waitForEditor();
    DTE.waitForCkeditor();

    openStyleModal(I, colSelector);
    I.click('.pb-style-accordion[data-input-group-id="01"] > .pb-style-accordion__toggle');

    var color = "0, 116, 217";
    var columnSelector = "column-content";
    //
    if (isCustom) {
        color = "255, 0, 0";
        columnSelector = "osk-content";
        I.say("Check CUSTOM color swatches");
        I.seeElement({css: '.pb-modal span.minicolors-swatch-color[style="background-color: rgb('+color+');"]'});
        I.dontSeeElement({css: '.pb-modal div.minicolors .minicolors-slider'});
        I.dontSeeElement({css: '.pb-modal div.minicolors .minicolors-grid'});
    } else {
        I.say("Check DEFAULT color picker");
        I.seeElement({css: '.pb-modal div.minicolors .minicolors-slider'});
        I.seeElement({css: '.pb-modal div.minicolors .minicolors-grid'});
    }
    await I.usePlaywrightTo('choose a palette color using the keyboard', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const background = frame.locator('.pb-style-accordion[data-input-group-id="01"]');
        const swatch = background.locator('.minicolors-swatches li.minicolors-swatch[role=button]').filter({has: frame.locator('span.minicolors-swatch-color[style="background-color: rgb('+color+');"]')});
        await swatch.focus();
        await page.keyboard.press('Enter');
        const input = background.locator('[name=background-color]');
        assert.equal(await input.inputValue(), 'rgba('+color+', 1)', 'Keyboard palette activation must set the chosen color');
        assert.equal(await input.isVisible(), !isCustom, 'Free color entry must only be available with the full picker');
        if (!isCustom) {
            await input.focus();
            assert.equal(await input.evaluate(element => element === document.activeElement), true, 'The full color picker input must be keyboard reachable');
            color = '17, 85, 136';
            await input.fill('rgba('+color+', 1)');
            await input.press('Tab');
            assert.equal(await input.inputValue(), 'rgba('+color+', 1)', 'The full picker must accept a manually entered color');
        }
    });

    var textToCheck = "div."+columnSelector+"{background-color:rgba("+color+", 1);}";

    saveStyleModal(I);

    //
    I.say("Check HTML code for applied style");
    I.switchTo();
    I.clickCss('button.btn.btn-warning.btn-preview');
    I.switchToNextTab();
    I.seeInSource(textToCheck);
    I.switchToPreviousTab();
    I.closeOtherTabs();

    //
    I.say("Check mode switching");
    I.switchTo();
    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    I.selectOption({css: "div.exit-inline-editor select"}, "html");
    I.switchTo();

    I.waitForVisible('.CodeMirror', 10);
    const html = await I.executeScript(() => document.querySelector('.CodeMirror').CodeMirror.getValue());
    assert.ok(html.includes(textToCheck), 'Switching editor mode must preserve the applied custom selector and exact color');
    DTE.cancel();
}

Scenario("custom PB settings", async ({I, DTE, Apps, Document}) => {
    Document.resetPageBuilderMode();

    await checkStyleModal(150095, ".col-md-12", true, I, DTE, Apps);
    await checkStyleModal(147174, ".col-md-3", false, I, DTE, Apps);
});

/** Opens properties through the shared toolbar and waits for the default ID field focus. */
async function openWorkbenchStyle(I, type = 'column') {
    I.click(workbenchFixture+' .pb-workbench-copy');
    I.click(locate('.pb-workbench-path button[data-type='+type+']').last());
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=style]');
    I.waitForVisible('.pb-modal', 10);
    await I.usePlaywrightTo('wait for style panel initial focus', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => document.activeElement.matches('.pb-modal [name=selector-id]'));
    });
}

Scenario('style panel without edits preserves serialized HTML', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const before = await I.executeScript(() => getSaveData());
    for (const close of ['.pb-modal__header__button-close', '.pb-modal__footer__button-close', '.pb-modal__footer__button-save', 'Escape']) {
        await openWorkbenchStyle(I);
        await I.usePlaywrightTo('verify unchanged HTML while opening and closing style properties', async ({page}) => {
            const frame = await getPageBuilderFrame(page);
            const panel = frame.locator('.pb-modal');
            assert.deepStrictEqual(await frame.evaluate(() => getSaveData()), before, 'Opening style properties must not change serialized HTML, even while a dirty baseline is captured');
            assert.ok((await panel.locator('.style-connections-list').textContent()).trim(), 'An unstyled element must display the empty connections message');
            if (close === 'Escape') await page.keyboard.press('Escape');
            else await panel.locator(close).click();
            await panel.waitFor({state: 'hidden'});
            assert.deepStrictEqual(await frame.evaluate(() => getSaveData()), before, 'Closing or saving unchanged style properties must preserve serialized HTML');
        });
    }
    I.switchTo();
    DTE.cancel();
});

Scenario('style linking creates an ID for unstyled elements', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await openWorkbenchStyle(I);
    await I.usePlaywrightTo('link unstyled columns and apply a shared style', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const panel = frame.locator('.pb-modal');
        const columns = frame.locator(workbenchFixture+' .pb-column');
        assert.equal(await columns.nth(0).getAttribute('data-pb-user-style-id'), null, 'Opening properties must leave an unstyled column without a style ID');
        assert.equal(await columns.nth(1).getAttribute('data-pb-user-style-id'), null, 'The other column must initially have no style ID');
        await columns.nth(1).hover();
        await columns.nth(1).locator(':scope > .pb-connection-button').click();
        const styleId = await columns.nth(0).getAttribute('data-pb-user-style-id');
        assert.ok(styleId?.startsWith('pb-user-style-'), 'Linking must create a valid style ID for the current element');
        assert.equal(await columns.nth(1).getAttribute('data-pb-user-style-id'), styleId, 'Both linked columns must share the newly created ID');
        assert.equal(await panel.locator('.pb-connection-reference').count(), 1, 'The linked column must appear in the connections list');
        await panel.locator('.pb-style-accordion[data-input-group-id="07"] > button').click();
        await panel.locator('[name=width]').fill('180px');
        await panel.locator('[name=width]').press('Tab');
        const rule = frame.locator('style[style-id="'+styleId+'"]');
        assert.ok((await rule.textContent()).includes('width:180px'), 'A style change must create a CSS rule for the shared ID');
        await columns.nth(1).hover();
        await columns.nth(1).locator(':scope > .pb-connection-button').click();
        const detachedId = await columns.nth(1).getAttribute('data-pb-user-style-id');
        assert.ok(detachedId && detachedId !== styleId, 'Unlinking must give the detached column an independent ID');
        assert.ok((await frame.locator('style[style-id="'+detachedId+'"]').textContent()).includes('width:180px'), 'Unlinking must preserve the detached column style');
        await panel.locator('.pb-modal__footer__button-save').click();
        await panel.waitFor({state: 'hidden'});
    });
    I.switchTo();
    DTE.cancel();
});

Scenario('style panel accordions preserve values and save cancel reset behavior', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await openWorkbenchStyle(I);
    await I.usePlaywrightTo('verify simultaneous sections and linked side inputs', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const panel = frame.locator('.pb-modal');
        const group = id => panel.locator('.pb-style-accordion[data-input-group-id="'+id+'"]');
        assert.deepStrictEqual(await panel.locator('.pb-style-accordion').evaluateAll(groups => groups.map(group => group.dataset.inputGroupId)), ['10','01','08','03','02','07','05','04','06','11','12'], 'Style groups must follow the approved order and omit empty animation controls');
        assert.equal(await panel.locator('.pb-style-accordion__toggle[aria-expanded=true]').count(), 1, 'Only ID and classes must initially be open');
        assert.equal(await group('10').locator('.pb-style-accordion__toggle').getAttribute('aria-expanded'), 'true');
        await page.keyboard.press('Tab');
        await page.keyboard.press('Shift+Tab');
        const focusStyle = await panel.locator('[name=selector-id]').evaluate(element => {
            const style = getComputedStyle(element);
            return {focused: element === document.activeElement, outlineWidth: style.outlineWidth, shadow: style.boxShadow};
        });
        assert.equal(focusStyle.focused, true, 'The ID input must remain reachable through keyboard navigation');
        assert.equal(focusStyle.outlineWidth, '0px', 'Focused style inputs must not have the old black outline');
        assert.ok(focusStyle.shadow.includes('rgba(0, 99, 251, 0.25)'), 'Focused style inputs must use the Bootstrap blue focus glow');
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/pagebuilder-style-redesign.png'});
        await group('01').locator('.pb-style-accordion__toggle').click();
        const imageInput = group('01').locator('[name=background-image]');
        const imageButton = group('01').locator('button[data-image-property=background-image]');
        const inputBox = await imageInput.boundingBox();
        const buttonBox = await imageButton.boundingBox();
        assert.ok(Math.abs(inputBox.x+inputBox.width-buttonBox.x-1) <= 0.5, 'The image field and picker button must share one overlapping border without a gap');
        assert.equal(inputBox.y, buttonBox.y, 'The joined image controls must align vertically');
        assert.equal(inputBox.height, buttonBox.height, 'The joined image controls must have the same height');
        await imageInput.focus();
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/pagebuilder-style-background.png'});
        await frame.evaluate(() => {
            window.pbAutotestImageDialog = window.openImageDialogWindow;
            window.openImageDialogWindow = (...args) => { window.pbAutotestImageDialogArgs = args; };
        });
        try {
            await group('01').locator('button[data-image-property=background-image]').focus();
            await page.keyboard.press('Enter');
            assert.deepStrictEqual(await frame.evaluate(() => window.pbAutotestImageDialogArgs), ['pb-form', 'background-image', ''], 'Keyboard image selection must call the existing dialog with the original form and property arguments');
        } finally {
            await frame.evaluate(() => {
                window.openImageDialogWindow = window.pbAutotestImageDialog;
                delete window.pbAutotestImageDialog;
                delete window.pbAutotestImageDialogArgs;
            });
        }
        for (const id of ['03', '08']) await group(id).locator('.pb-style-accordion__toggle').click();
        assert.equal(await panel.locator('.pb-style-accordion__toggle[aria-expanded=true]').count(), 4, 'Opening another style group must preserve already open groups');
        await panel.locator('[name=selector-id]').fill('autotest-style-panel');
        await panel.locator('[name=selector-id]').press('Tab');
        const padding = group('03').locator('.pb-style-input-group-four-in-row').filter({has: frame.locator('[name=padding-top]')});
        await padding.locator('[name=padding-top]').fill('18');
        await padding.locator('[name=padding-top]').press('Tab');
        for (const side of ['bottom','left','right']) {
            assert.equal(await padding.locator('[name=padding-'+side+']').inputValue(), '18', 'Linked padding must update every side');
            assert.equal(await padding.locator('[name=padding-'+side+']').isDisabled(), true, 'Linked secondary inputs must remain disabled');
        }
        await group('03').locator('.pb-style-accordion__toggle').focus();
        await page.keyboard.press('Enter');
        assert.equal(await group('03').locator('[name=padding-top]').isVisible(), false, 'Enter must collapse the focused accordion');
        await page.keyboard.press('Enter');
        assert.equal(await padding.locator('[name=padding-top]').inputValue(), '18', 'Collapsing a group must preserve unsaved values');
        assert.equal(await panel.locator('[name=selector-id]').inputValue(), 'autotest-style-panel', 'Other open groups must retain their unsaved values');
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/pagebuilder-style-multi-open.png'});
        await frame.evaluate(() => {
            const pb = window.pageBuilder;
            const target = Array.from(document.querySelectorAll('.pb-workbench-autotest .pb-column')).find(element => element !== pb.user_style.current_element[0]);
            window.pbAutotestStyleConnection = {target, attribute: pb.user_style.attr_name, value: target.getAttribute(pb.user_style.attr_name), className: target.className};
            target.setAttribute(pb.user_style.attr_name, pb.get_current_element_style_id());
            pb.set_style_connections();
        });
        try {
            await group('11').locator('.pb-style-accordion__toggle').click();
            const reference = group('11').locator('button.pb-connection-reference');
            assert.equal(await reference.count(), 1, 'The temporary shared style must expose one keyboard accessible reference');
            await reference.focus();
            await page.keyboard.press('Enter');
            await frame.waitForFunction(() => window.pbAutotestStyleConnection.target.classList.contains(window.pageBuilder.state.is_blinking));
            await group('11').locator('.pb-style-accordion__toggle').click();
        } finally {
            await frame.evaluate(() => {
                const original = window.pbAutotestStyleConnection;
                if (original.value === null) original.target.removeAttribute(original.attribute);
                else original.target.setAttribute(original.attribute, original.value);
                original.target.className = original.className;
                window.pageBuilder.set_style_connections();
                delete window.pbAutotestStyleConnection;
            });
        }
        await panel.locator('.pb-modal__footer__button-save').click();
        await panel.waitFor({state: 'hidden'});
    });
    await openWorkbenchStyle(I);
    await I.usePlaywrightTo('verify saved values and cancel reverting the live preview', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const panel = frame.locator('.pb-modal');
        assert.equal(await panel.locator('[name=selector-id]').inputValue(), 'autotest-style-panel', 'Save must retain the entered ID');
        assert.equal(await panel.locator('[name=padding-top]').inputValue(), '18', 'Save must retain padding');
        assert.equal(await panel.locator('.pb-style-accordion__toggle[aria-expanded=true]').count(), 1, 'Each opening must restore the default expanded group');
        await panel.locator('.pb-style-accordion[data-input-group-id="03"] > button').click();
        await panel.locator('[name=padding-top]').fill('31');
        await panel.locator('[name=padding-top]').press('Tab');
        await panel.locator('.pb-modal__footer__button-close').click();
        await panel.waitFor({state: 'hidden'});
    });
    await openWorkbenchStyle(I);
    await I.usePlaywrightTo('verify reset removes the saved style rule', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const panel = frame.locator('.pb-modal');
        assert.equal(await panel.locator('[name=padding-top]').inputValue(), '18', 'Cancel must restore the previously saved padding');
        const styleId = await frame.evaluate(() => window.pageBuilder.get_current_element_style_id());
        await panel.locator('.pb-modal__footer__button-reset').click();
        await panel.waitFor({state: 'hidden'});
        assert.equal(await frame.locator('style[style-id="'+styleId+'"]').count(), 0, 'Reset must remove the current generated style rule');
    });
    I.switchTo();
    DTE.cancel();
});

Scenario('style panel geometry types and keyboard dismissal', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    for (const type of ['column', 'container', 'section']) {
        await openWorkbenchStyle(I, type);
        await I.usePlaywrightTo('verify compact '+type+' properties and keyboard closing', async ({page}) => {
            const frame = await getPageBuilderFrame(page);
            const panel = frame.locator('.pb-modal');
            const content = panel.locator('.pb-modal__content');
            const size = await panel.boundingBox();
            assert.equal(Math.round(size.width), 360, 'Style properties must stay 360 pixels wide');
            assert.ok(size.height <= 760, 'Style properties must stay within the approved maximum height');
            assert.equal(await frame.evaluate(type => window.pageBuilder.user_style.current_element.hasClass('pb-'+type), type), true, 'Properties must edit the chosen structural element');
            const title = (await panel.locator('.header-title').textContent()).trim();
            assert.equal(title.includes('pagebuilder.'), false, 'The style title must render a translation rather than its key');
            assert.equal(title, {section: 'Štýl sekcie', container: 'Štýl kontajnera', column: 'Štýl stĺpca'}[type], 'The Slovak title must identify the selected structural type');
            assert.ok((await panel.locator('.pb-modal__context').textContent()).trim(), 'The header must identify the edited content');
            const footer = await panel.locator('.pb-modal__footer').evaluate(element => {
                const save = element.querySelector('.pb-modal__footer__button-save');
                return {rightGap: element.getBoundingClientRect().right-save.getBoundingClientRect().right, paddingRight: parseFloat(getComputedStyle(element).paddingRight), saveColor: getComputedStyle(save).color};
            });
            assert.ok(Math.abs(footer.rightGap-footer.paddingRight) <= 1, 'Save must align with the right footer padding');
            assert.equal(footer.saveColor, 'rgb(255, 255, 255)', 'The primary Save action must retain white text');
            await panel.locator('.pb-style-accordion[data-input-group-id="01"] > button').click();
            await panel.locator('.pb-style-accordion[data-input-group-id="03"] > button').click();
            const fixed = panel.locator('.pb-modal__header, .pb-modal__footer');
            const before = await fixed.evaluateAll(elements => elements.map(element => element.getBoundingClientRect().top));
            assert.ok(await content.evaluate(element => { element.scrollTop = element.scrollHeight; return element.scrollTop; }) > 0, 'Expanded controls must exercise content scrolling');
            assert.deepStrictEqual(await fixed.evaluateAll(elements => elements.map(element => element.getBoundingClientRect().top)), before, 'The header and footer must stay fixed while properties scroll');
            if (type === 'column') {
                const handle = await panel.locator('.pb-modal__header-row .header-title').boundingBox();
                const initialLeft = (await panel.boundingBox()).x;
                await page.mouse.move(handle.x+handle.width/2, handle.y+handle.height/2);
                await page.mouse.down();
                await page.mouse.move(page.viewportSize().width-5, handle.y+handle.height/2, {steps: 10});
                await page.mouse.up();
                assert.ok((await panel.boundingBox()).x > initialLeft, 'Dragging the header must move the properties panel');
                const iframe = page.locator('#DTE_Field_data-pageBuilderIframe');
                const originalStyle = await iframe.getAttribute('style');
                await iframe.evaluate(element => {
                    element.style.maxWidth = '320px';
                    element.style.setProperty('height', '420px', 'important');
                    element.style.setProperty('min-height', '0', 'important');
                });
                await frame.waitForFunction(() => {
                    const rect = document.querySelector('.pb-modal').getBoundingClientRect();
                    return innerWidth <= 320 && innerHeight <= 420 && rect.left >= 0 && rect.right <= innerWidth && rect.top >= 0 && rect.bottom <= innerHeight;
                });
                assert.ok((await content.boundingBox()).height > 0, 'Compact viewports must retain a scrollable controls area');
                for (const selector of ['.pb-modal__header', '.pb-modal__header__button-close', '.pb-modal__footer']) assert.equal(await panel.locator(selector).isVisible(), true, 'Compact viewports must keep closing and footer actions available');
                await iframe.screenshot({path: '../../../build/test/pagebuilder-style-compact.png'});
                await iframe.evaluate((element, value) => value === null ? element.removeAttribute('style') : element.setAttribute('style', value), originalStyle);
                await frame.waitForFunction(() => document.querySelector('.pb-modal').getBoundingClientRect().width === 360);
            }
            if (type === 'container') {
                await panel.locator('.pb-style-accordion[data-input-group-id="10"] [name=selector-id]').focus();
                await page.keyboard.press('Escape');
            } else {
                await panel.locator('.pb-modal__header__button-close').focus();
                await page.keyboard.press('Enter');
            }
            await panel.waitFor({state: 'hidden'});
            assert.equal(await frame.evaluate(() => document.activeElement.matches('.pb-workbench [data-pb-action=more]')), true, 'Closing properties must return focus to the shared toolbar');
        });
    }
    I.switchTo();
    DTE.cancel();
});

Scenario('style panel preserves legacy menu customization', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await openWorkbenchStyle(I);
    await I.usePlaywrightTo('verify hidden groups renamed headers and custom order', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.evaluate(() => {
            const pb = window.pageBuilder;
            window.pbAutotestStyleGroups = pb.$wrapper.find('.pb-modal form .pb-style-input-group').clone();
            window.pbBuildTabMenu = function(builder, config) {
                config.tabs[0].items.find(item => item.id === '01').visible = false;
                config.tabs[1].items.find(item => item.id === '10').name = 'autotest renamed identifiers';
                return config;
            };
            pb.$wrapper.find('.pb-modal form').html(pb.build_style_accordion(window.pbAutotestStyleGroups.clone()));
            pb.set_modal_default_state();
        });
        const panel = frame.locator('.pb-modal');
        assert.deepStrictEqual(await panel.locator('.pb-style-accordion').evaluateAll(groups => groups.map(group => group.dataset.inputGroupId)), ['10','08','03','02','07','05','04','06','11','12'], 'Hiding one legacy item must preserve the default presentation order');
        assert.equal((await panel.locator('.pb-style-accordion[data-input-group-id="10"] > button').textContent()).trim(), 'autotest renamed identifiers', 'Legacy item names must label the new accordion');
        assert.equal(await panel.locator('[name=background-color]').count(), 1, 'Hidden groups must retain their controls for existing style serialization');
        assert.equal(await panel.locator('[name=background-color]').isVisible(), false, 'Hidden legacy groups must not expose controls');
        await frame.evaluate(() => {
            const pb = window.pageBuilder;
            window.pbBuildTabMenu = function(builder, config) {
                const items = config.tabs.flatMap(tab => tab.items);
                config.tabs = [{id: 'autotest', items: ['07','10','01'].map(id => items.find(item => item.id === id))}];
                return config;
            };
            pb.$wrapper.find('.pb-modal form').html(pb.build_style_accordion(window.pbAutotestStyleGroups.clone()));
            pb.set_modal_default_state();
        });
        assert.deepStrictEqual(await panel.locator('.pb-style-accordion').evaluateAll(groups => groups.map(group => group.dataset.inputGroupId)), ['07','10','01'], 'An explicit legacy custom order must be preserved');
        assert.equal(await panel.locator('.pb-style-accordion[data-input-group-id="10"] > button').getAttribute('aria-expanded'), 'true', 'ID must remain the default open group when reordered');
        await frame.evaluate(() => {
            const pb = window.pageBuilder;
            window.pbBuildTabMenu = function(builder, config) { config.tabs[1].visible = false; return config; };
            pb.$wrapper.find('.pb-modal form').html(pb.build_style_accordion(window.pbAutotestStyleGroups.clone()));
            pb.set_modal_default_state();
        });
        assert.deepStrictEqual(await panel.locator('.pb-style-accordion').evaluateAll(groups => groups.map(group => group.dataset.inputGroupId)), ['01','03','02','05','04','06'], 'Hiding a legacy tab must hide all of its groups');
        assert.equal(await panel.locator('.pb-style-accordion[data-input-group-id="01"] > button').getAttribute('aria-expanded'), 'true', 'The first available group must open when ID is hidden');
        await panel.locator('.pb-modal__header__button-close').click();
    });
    I.switchTo();
    DTE.cancel();
});

/** Opens the existing empty-page fixture without saving any library interactions. */
async function openBlockLibrary(I, DTE, Document) {
    Document.resetPageBuilderMode();
    I.resizeWindow(1057, 1052);
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=152046");
    DTE.waitForEditor();
    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    I.waitForVisible(".pb-empty-placeholder-wrapper .pb-empty-placeholder__button", 20);
    I.click(".pb-empty-placeholder-wrapper .pb-empty-placeholder__button");
    I.waitForVisible(".pb-library--section .library-tab-item--library .library-template-block--section", 10);
    await I.usePlaywrightTo('wait for library opening to focus the search field', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => document.activeElement.matches('.pb-library--section .library-tab-item--library .library-template-block--section .library-filter-input'));
    });
}

Scenario("filtering and tags", async ({I, DTE, Document}) => {
    await openBlockLibrary(I, DTE, Document);
    await I.usePlaywrightTo('verify combined filters, counts and one expanded category', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const library = frame.locator('.pb-library--section .library-tab-item--library .library-template-block--section');
        const groups = library.locator('.library-tab-item-button__toggler');
        const category = name => groups.filter({has: frame.locator('.library-group-label', {hasText: name})});
        const accordion = category('Harmonika');
        const contact = category('Kontakt');
        const search = library.locator('input.library-filter-input');
        const tags = library.locator('button.library-tag-item-btn');
        const all = library.locator('button.library-tag-item-btn[data-library-tag=""]');
        const source = await frame.evaluate(() => window.pageBuilder.template.library.find(item => item.textKey === 'section').groups);
        const blocks = source.flatMap(group => group.blocks || []);
        const secondarySource = source.find(group => group.textKey !== 'Kontakt' && (group.blocks || []).some(block => (block.tags || []).includes('Formulár')));
        assert.ok(secondarySource, 'The fixture must supply another category matching the form tag');
        const secondaryCategory = category(secondarySource.textKey);
        const secondaryQuery = secondarySource.blocks.find(block => (block.tags || []).includes('Formulár')).textKey;
        assert.ok(blocks.length > 0, 'The fixture must supply section blocks');
        for (const group of source.filter(group => group.blocks)) {
            assert.equal(await library.locator('.library-tab-item-button__toggler[data-library-item-id="'+group.id+'"] .library-group-toggle .library-count').textContent(), String(group.blocks.length), 'Category counts must reflect the loaded blocks in '+group.textKey);
        }
        const tagCounts = await tags.evaluateAll(elements => elements.map(element => ({tag: element.dataset.libraryTag, count: Number(element.querySelector('.library-count').textContent)})));
        for (const tag of tagCounts) {
            const expected = tag.tag ? blocks.filter(block => (block.tags || []).some(value => value.trim() === tag.tag)).length : blocks.length + source.filter(group => group.blocks == null).length;
            assert.equal(tag.count, expected, 'Tag counts must reflect all matching section blocks');
        }
        assert.equal(await library.locator('.library-group-toggle[aria-expanded=true]').count(), 0, 'Categories must start collapsed');
        await accordion.locator('.library-group-toggle').focus();
        await page.keyboard.press('Enter');
        assert.equal(await accordion.locator('.library-group-toggle').getAttribute('aria-expanded'), 'true', 'Enter must expand a category');
        await contact.locator('.library-group-toggle').click();
        assert.equal(await accordion.locator('.library-group-toggle').getAttribute('aria-expanded'), 'false', 'Opening another category must close the previous one');
        await contact.locator('.library-group-toggle').click();
        assert.equal(await library.locator('.library-group-toggle[aria-expanded=true]').count(), 0, 'The open category must also be collapsible');
        await accordion.locator('.library-group-toggle').click();

        await library.locator('button.library-tag-item-btn[data-library-tag="Formulár"]').click();
        await contact.locator('.library-full-width-item', {hasText: 'Kontaktný formulár'}).waitFor({state: 'visible'});
        assert.equal(await accordion.isVisible(), false, 'Unmatched categories must be hidden');
        assert.equal(await library.locator('.library-group-toggle[aria-expanded=true]').count(), 1, 'Filtering must open only the first matching category');
        assert.ok(await library.locator('.library-tab-item-button__toggler:visible .library-group-toggle[aria-expanded=false]').count() > 0, 'Other matching categories must remain collapsed');

        await search.fill('form');
        assert.equal(await contact.locator('.library-group-toggle').getAttribute('aria-expanded'), 'true', 'A matching open category must stay open when search changes');
        assert.equal(await contact.locator('.library-group-toggle .library-count').textContent(), '1', 'Category counts must reflect the combined filter');
        await library.locator('button.library-tag-item-btn[data-library-tag="Kontakt"]').click();
        assert.equal(await contact.isVisible(), false, 'Search and tag selection must both apply');
        assert.equal(await library.locator('.library-empty').isVisible(), true, 'An incompatible search and tag must produce empty results');
        assert.equal(await library.locator('button.library-tag-item-btn[aria-pressed=true]').count(), 1, 'Exactly one tag must be selected');
        await search.fill(secondaryQuery);
        await library.locator('button.library-tag-item-btn[data-library-tag="Formulár"]').click();
        assert.equal(await secondaryCategory.locator('.library-group-toggle').getAttribute('aria-expanded'), 'true', 'An unmatched open category must give way to the first matching category');
        await all.click();
        assert.equal(await secondaryCategory.locator('.library-group-toggle').getAttribute('aria-expanded'), 'true', 'The current category must survive a matching tag reset');
        assert.equal(await search.inputValue(), secondaryQuery, 'Resetting the tag must preserve the search query');
        assert.deepStrictEqual(await tags.evaluateAll(elements => elements.map(element => ({tag: element.dataset.libraryTag, count: Number(element.querySelector('.library-count').textContent)}))), tagCounts, 'Search must not change total tag counts');

        await search.fill('autotest-no-matching-block');
        await library.locator('.library-empty').waitFor({state: 'visible'});
        assert.equal(await library.locator('.library-tab-item-button__toggler:visible').count(), 0, 'Empty search must hide every category');
        assert.equal(await library.locator('.library-full-width-item:visible').count(), 0, 'Empty search must hide every card');
        await library.locator('button.library-clear-filters').click();
        assert.equal(await search.inputValue(), '', 'Clearing empty results must reset search');
        assert.equal(await all.getAttribute('aria-pressed'), 'true', 'Clearing empty results must select All');
        assert.equal(await library.locator('.library-group-toggle[aria-expanded=true]').count(), 0, 'Clearing both filters must collapse categories');

        await search.fill('harmon');
        await accordion.locator('.library-full-width-item:visible').first().waitFor({state: 'visible'});
        await library.locator('button.library-tag-item-btn[data-library-tag="Formulár"]').click();
        await library.locator('.library-empty').waitFor({state: 'visible'});
        await all.click();
        assert.equal(await search.inputValue(), 'harmon', 'All must reset the tag while preserving search');
        assert.equal(await accordion.locator('.library-group-toggle').getAttribute('aria-expanded'), 'true', 'All must reveal the first category matching search');
        await search.fill('');
        assert.equal(await library.locator('.library-group-toggle[aria-expanded=true]').count(), 0, 'Clearing the final filter must collapse categories');
    });
    I.switchTo();
    DTE.cancel();
    I.wjSetDefaultWindowSize();
});

Data([310, 610]).Scenario('library panel geometry, previews and keyboard dismissal', async ({I, DTE, Document, current}) => {
    await openBlockLibrary(I, DTE, Document);
    I.executeScript((root, width) => document.documentElement.style.setProperty('--pb-image-width', width+'px'), current);
    let favoriteRemovalChecked = false;
    I.amCancellingPopups();
    await I.usePlaywrightTo('verify compact geometry, natural previews, dragging and keyboard controls', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const panel = frame.locator('.pb-library--section');
        const library = panel.locator('.library-tab-item--library .library-template-block--section');
        const contact = library.locator('.library-tab-item-button__toggler').filter({has: frame.locator('.library-group-label', {hasText: 'Kontakt'})});
        const results = library.locator('.library-results');
        assert.equal(Math.round((await panel.boundingBox()).width), current+50, 'The desktop library must follow the configured preview width and preserve the default 360px panel');
        assert.equal(await panel.locator('.pb-library__footer').count(), 0, 'The library must not render a footer');
        await contact.locator('.library-group-toggle').click();
        await frame.waitForFunction(() => {
            const images = Array.from(document.querySelectorAll('.pb-library--section .library-tab-item--library .library-template-block--section .library-tab-item-button__toggler.active img')).filter(image => image.getClientRects().length);
            return images.length >= 2 && images.every(image => image.complete && image.naturalWidth > 0);
        });
        const previews = await contact.locator('.library-full-width-item img').evaluateAll(images => images.map(image => ({width: image.getBoundingClientRect().width, height: image.getBoundingClientRect().height, ratio: image.naturalWidth / image.naturalHeight})));
        assert.ok(new Set(previews.map(image => Math.round(image.height))).size > 1, 'Different preview ratios must retain different heights');
        for (const image of previews) {
            assert.ok(image.width >= current, 'Preview images must grow with the configured library width');
            assert.ok(Math.abs(image.height - image.width / image.ratio) < 1, 'Preview images must keep their natural aspect ratio');
        }
        await page.locator('#DTE_Field_data-pageBuilderIframe').screenshot({path: '../../../build/test/pagebuilder-library-redesign-'+current+'.png'});
        for (const gutter of ['auto', 'stable']) {
            await results.evaluate((element, value) => element.style.scrollbarGutter = value, gutter);
            const margins = await contact.locator('.library-full-width-item').evaluateAll(cards => cards.map(card => {
                const wrapper = card.parentElement.getBoundingClientRect();
                const rect = card.getBoundingClientRect();
                return {left: rect.left - wrapper.left, right: wrapper.right - rect.right};
            }));
            assert.ok(margins.every(margin => Math.abs(margin.left - margin.right) < 1), 'Card gutters must remain symmetric with automatic and reserved scrollbar space');
        }
        const fixedSelectors = '.pb-library__header, .library-tab-item--library .library-template-block--section .library-filters';
        const before = await panel.locator(fixedSelectors).evaluateAll(elements => elements.map(element => ({top: element.getBoundingClientRect().top, height: element.getBoundingClientRect().height})));
        const scrolled = await results.evaluate(element => {element.scrollTop = element.scrollHeight; return element.scrollTop;});
        assert.ok(scrolled > 0, 'The fixture must exercise a scrolling results list');
        assert.deepStrictEqual(await panel.locator(fixedSelectors).evaluateAll(elements => elements.map(element => ({top: element.getBoundingClientRect().top, height: element.getBoundingClientRect().height}))), before, 'Header and filters must stay still when results scroll');
        await results.evaluate(element => element.scrollTop = 0);

        const start = await panel.locator('.pb-library__header__title').boundingBox();
        const originalLeft = (await panel.boundingBox()).x;
        await page.mouse.move(start.x + start.width / 2, start.y + start.height / 2);
        await page.mouse.down();
        await page.mouse.move(page.viewportSize().width - 5, start.y + start.height / 2, {steps: 10});
        await page.mouse.up();
        assert.ok((await panel.boundingBox()).x > originalLeft, 'Dragging the header must move the library');
        const iframe = page.locator('#DTE_Field_data-pageBuilderIframe');
        const originalStyle = await iframe.getAttribute('style');
        await iframe.evaluate(element => {
            element.style.maxWidth = '320px';
            element.style.setProperty('height', '420px', 'important');
            element.style.setProperty('min-height', '0', 'important');
        });
        await frame.waitForFunction(() => {
            const rect = document.querySelector('.pb-library').getBoundingClientRect();
            return innerWidth <= 320 && innerHeight <= 420 && rect.left >= 0 && rect.right <= innerWidth && rect.top >= 0 && rect.bottom <= innerHeight;
        });
        assert.ok((await panel.boundingBox()).width <= 320, 'A narrow viewport must constrain the entire library');
        for (const selector of ['.pb-library__header', '.library-tab-item--library .library-template-block--section .library-filter-input', '.pb-library__close']) {
            assert.equal(await panel.locator(selector).isVisible(), true, 'The compact viewport must retain access to the header, search and close button');
        }
        assert.ok((await results.boundingBox()).height > 0, 'The compact viewport must retain a usable results area');
        await iframe.evaluate((element, value) => value === null ? element.removeAttribute('style') : element.setAttribute('style', value), originalStyle);
        await frame.waitForFunction(width => document.querySelector('.pb-library').getBoundingClientRect().width === width+50, current);

        for (const type of ['basic', 'favorite', 'library']) {
            const tab = panel.locator('button.library-tab-link[data-library-type='+type+']');
            await tab.focus();
            await page.keyboard.press('Enter');
            assert.equal(await tab.getAttribute('aria-selected'), 'true', 'Keyboard activation must expose the selected tab');
            assert.equal(await panel.locator('.library-tab-link[aria-selected=true]').count(), 1, 'Exactly one tab must be selected');
            if (type === 'favorite') {
                const removals = panel.locator('.library-tab-item--favorite .library-template-block--section button.library-tab-item-delete-favorite');
                const existingFavorites = await removals.count();
                console.log('Existing section favorites available for keyboard removal: '+existingFavorites);
                if (!existingFavorites) {
                    await frame.evaluate(() => {
                        const pb = window.pageBuilder;
                        pb.template.favorite.find(item => item.textKey === 'section').groups.push({id: 'autotest-library-favorite', textKey: 'autotest library favorite', content: '<section>autotest library favorite</section>', filePath: '/autotest-library-favorite.html'});
                        pb.update_library_content();
                    });
                }
                const count = await removals.count();
                await removals.first().focus();
                const popup = page.waitForEvent('dialog');
                await page.keyboard.press('Enter');
                assert.equal((await popup).type(), 'confirm', 'Removing a favorite must request confirmation');
                favoriteRemovalChecked = true;
                assert.equal(await removals.count(), count, 'Cancelling removal must preserve favorite blocks');
                assert.equal(await panel.isVisible(), true, 'The removal button must not insert its favorite block');
            }
        }
        for (const close of ['.pb-library__close', 'Escape']) {
            if (close === 'Escape') {
                await library.locator('input.library-filter-input').focus();
                await page.keyboard.press('Escape');
            } else {
                await panel.locator(close).focus();
                await page.keyboard.press('Enter');
            }
            await panel.waitFor({state: 'hidden'});
            assert.equal(await frame.evaluate(() => document.activeElement.matches('.pb-empty-placeholder__button')), true, 'Closing the library must restore focus to its insertion trigger');
            if (close !== 'Escape') {
                await frame.locator('.pb-empty-placeholder-wrapper .pb-empty-placeholder__button').click();
                await panel.waitFor({state: 'visible'});
            }
        }
    });
    if (favoriteRemovalChecked) I.cancelPopup();
    I.amAcceptingPopups();
    I.switchTo();
    DTE.cancel();
    I.wjSetDefaultWindowSize();
});

Scenario('library direct leaf blocks remain searchable and insertable', async ({I, DTE, Document}) => {
    await openBlockLibrary(I, DTE, Document);
    await I.usePlaywrightTo('verify a browser-only direct leaf template without changing server fixtures', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const panel = frame.locator('.pb-library--section');
        const library = panel.locator('.library-tab-item--library .library-template-block--section');
        const all = library.locator('.library-tag-item-btn[data-library-tag=""]');
        const initialCount = Number(await all.locator('.library-count').textContent());
        await frame.evaluate(() => {
            const pb = window.pageBuilder;
            const content = document.createElement('template');
            content.innerHTML = pb.template.basic.find(item => item.textKey === 'section').groups[0].content;
            const marker = document.createElement('p');
            marker.className = 'autotest-library-leaf';
            marker.textContent = 'autotest direct library leaf';
            content.content.querySelector(pb.grid.column).append(marker);
            pb.template.library.find(item => item.textKey === 'section').groups.push({id: 'autotest-library-leaf', textKey: 'autotest direct library leaf', content: content.innerHTML, blocks: null});
            pb.$wrapper.find('.library-tab-item--library').html(pb.create_library_content_template('library'));
            pb.filter_library();
        });
        assert.equal(Number(await all.locator('.library-count').textContent()), initialCount+1, 'All must count direct leaf templates as blocks');
        const search = library.locator('.library-filter-input');
        const leaf = library.locator('button.library-tab-item-button[data-library-item-id=autotest-library-leaf]');
        await search.fill('autotest direct library leaf');
        assert.equal(await leaf.isVisible(), true, 'Search must retain matching direct leaf templates');
        assert.equal(await library.locator('.library-empty').isVisible(), false, 'A matching leaf must prevent the empty state');
        assert.equal(await library.locator('.library-tab-item-button__toggler:visible').count(), 0, 'Unmatched categories must be hidden while a leaf matches');
        await library.locator('.library-tag-item-btn[data-library-tag="Formulár"]').click();
        assert.equal(await leaf.isVisible(), false, 'An untagged leaf must not match a selected tag');
        assert.equal(await library.locator('.library-empty').isVisible(), true, 'Search and tag must both apply to direct leaf templates');
        await all.click();
        await leaf.click();
        await panel.waitFor({state: 'hidden'});
        assert.equal(await frame.locator('section.pb-section p.autotest-library-leaf').count(), 1, 'One click must insert the direct leaf exactly once');
    });
    I.switchTo();
    DTE.cancel();
    I.wjSetDefaultWindowSize();
});

Scenario('library content initializes duplicable elements immediately', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    const paragraph = workbenchFixture+' .pb-workbench-copy';
    const editorName = await I.executeScript((root, selector) => {
        const pb = window.pageBuilder;
        const groups = pb.template.library.find(item => item.textKey === 'content').groups;
        for (const type of ['leaf', 'grouped']) {
            const block = {id: 'autotest-duplicable-'+type, textKey: 'autotest duplicable '+type,
                content: '<ul class="autotest-duplicable-'+type+'"><li class="pb-duplicable">First inserted autotest item</li><li class="pb-duplicable">Second inserted autotest item</li></ul>'};
            groups.push(type === 'leaf' ? block : {id: 'autotest-duplicable-group', textKey: 'autotest duplicable group', blocks: [block]});
        }
        pb.$wrapper.find('.library-tab-item--library').html(pb.create_library_content_template('library'));
        return document.querySelector(selector).closest('[data-ckeditor-instance]').dataset.ckeditorInstance;
    }, paragraph);

    for (const type of ['leaf', 'grouped']) {
        I.click(paragraph);
        await assertWorkbenchEditorFocused(I, paragraph);
        I.executeScript((root, name) => {
            const editor = CKEDITOR.instances[name];
            const range = editor.createRange();
            range.moveToElementEditEnd(new CKEDITOR.dom.element(editor.element.$.querySelector('.pb-workbench-copy')));
            editor.getSelection().selectRanges([range]);
        }, editorName);
        I.clickCss('.cke_button__htmlbox');
        I.waitForVisible('.pb-library--content', 10);
        I.clickCss('.pb-library--content [data-library-type=library]');
        I.fillField('.pb-library--content .library-template-block--content .library-filter-input', 'autotest duplicable '+type);
        I.clickCss('.pb-library--content button[data-library-item-id=autotest-duplicable-'+type+']');
        I.waitForInvisible('.pb-library', 10);
        const list = workbenchFixture+' ul.autotest-duplicable-'+type;
        I.waitForElement(list+' > li.pb-duplicable', 10);
        I.seeNumberOfElements(list+' > li.pb-duplicable-element', 2);
        const state = await I.executeScript((root, selector) => {
            const list = document.querySelector(selector);
            return {
                editorName: list.closest('[data-ckeditor-instance]').dataset.ckeditorInstance,
                followsCaret: list.previousElementSibling.matches('.pb-workbench-copy'),
                oneToolbarPerItem: Array.from(list.closest('.pb-column__content').querySelectorAll('li.pb-duplicable'))
                    .every(item => item.querySelectorAll(':scope > .pb-toolbar').length === 1)
            };
        }, list);
        I.assertEqual(state.editorName, editorName, 'Insertion must retain the existing CKEditor instance');
        I.assertTrue(state.followsCaret, 'The list must be inserted after the original caret');
        I.assertTrue(state.oneToolbarPerItem, 'Repeated insertion must initialize new items without duplicating existing controls');
        I.click(list+' > li:first-child');
        I.waitForVisible('.pb-outline[data-type=item]:not([hidden])', 10);
        I.click('.pb-workbench [data-pb-action=more]');
        I.click('.pb-workbench [data-pb-action=duplicate]');
        I.waitForVisible('.pb-move-hint', 10);
        await chooseWorkbenchInsertion(I, 'item', list, 2, false);
        I.waitForInvisible('.pb-move-hint', 10);
        I.seeNumberOfElements(list+' > li.pb-duplicable-element', 3);
    }
    const saved = await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
    I.assertNotContain(saved, 'pb-duplicable-element', 'Saving must remove runtime markers from newly inserted items');
    I.assertNotContain(saved, 'pb-toolbar', 'Saving must remove inserted controls');
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('library image insertion keeps the scrolled destination visible', async ({I, DTE, Document}) => {
    await openScrolledWorkbenchFixture(I, DTE, Document);
    I.executeScript(() => {
        const pb = window.pageBuilder;
        pb.template.library.find(item => item.textKey === 'content').groups.push({
            id: 'autotest-blog-image', textKey: 'Blog image autotest',
            content: '<div class="autotest-blog-image"><img alt="Image autotest" src="/templates/aceintegration/jet/assets/images/logo-jet.png"></div>'
        });
        pb.$wrapper.find('.library-tab-item--library').html(pb.create_library_content_template('library'));
    });
    const paragraph = workbenchFixture+' .pb-workbench-copy';
    // Magicline needs a pointer position relative to the paragraph inside the scaled iframe.
    I.usePlaywrightTo('hover the content insertion destination', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const box = await frame.locator(paragraph).boundingBox();
        await page.mouse.move(box.x+20, box.y+2);
    });
    I.waitForVisible('#pb-wjmagiclinePlus', 10);
    // The animated handle listens to mouseup and cannot satisfy locator stability checks.
    I.executeScript(() => document.querySelector('#pb-wjmagiclinePlus').dispatchEvent(new MouseEvent('mouseup', {bubbles: true})));
    I.waitForVisible('.pb-library--content', 10);
    I.clickCss('.pb-library--content [data-library-type=library]');
    I.fillField('.pb-library--content .library-template-block--content .library-filter-input', 'Blog image autotest');
    armWorkbenchScrollProbe(I);
    I.clickCss('.pb-library--content [data-library-item-id=autotest-blog-image]');
    I.waitForInvisible('.pb-library--content', 10);
    I.waitForElement(workbenchFixture+' .autotest-blog-image img', 10);
    await assertWorkbenchScrollPreserved(I);
    I.seeNumberOfElements(workbenchFixture+' .autotest-blog-image img', 1);
    I.switchTo();
    I.amAcceptingPopups();
    DTE.cancel();
});

Scenario('library content insertion preserves the CKEditor selection', async ({I, DTE, Document}) => {
    await openWorkbenchFixture(I, DTE, Document);
    await assertWorkbenchEditorFocused(I, workbenchFixture+' .pb-workbench-copy');
    await I.usePlaywrightTo('open content blocks through CKEditor and preserve the insertion caret', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const selector = workbenchFixture+' .pb-workbench-copy';
        const caret = await frame.locator(selector).evaluate(element => {
            const range = document.createRange();
            range.selectNodeContents(element);
            range.collapse(false);
            const selection = window.getSelection();
            selection.removeAllRanges();
            selection.addRange(range);
            return {offset: selection.anchorOffset, collapsed: selection.isCollapsed};
        });
        const editor = frame.locator(workbenchFixture+' .pb-column').first();
        const headingCount = await editor.locator('h1').count();
        const blocks = frame.getByRole('button', {name: 'Bloky', exact: true});
        await blocks.click();
        const panel = frame.locator('.pb-library--content');
        await panel.waitFor({state: 'visible'});
        await frame.waitForFunction(() => document.activeElement.matches('.pb-library--content .library-filter-input'));
        assert.equal(await panel.locator('.pb-library__header__title').textContent(), 'Vložiť blok', 'CKEditor must open the content picker');
        assert.equal(await panel.locator('[data-library-type=favorite]').isVisible(), false, 'Content insertion must hide the unsupported favorites tab');
        await page.keyboard.press('Escape');
        await panel.waitFor({state: 'hidden'});
        const restored = await frame.locator(selector).evaluate(element => {
            const selection = window.getSelection();
            return {inside: element === selection.anchorNode || element.contains(selection.anchorNode), offset: selection.anchorOffset, collapsed: selection.isCollapsed};
        });
        assert.deepStrictEqual(restored, {inside: true, ...caret}, 'Escape must restore the original CKEditor caret');
        await blocks.click();
        await panel.waitFor({state: 'visible'});
        await frame.waitForFunction(() => document.activeElement.matches('.pb-library--content .library-filter-input'));
        await panel.locator('[data-library-type=basic]').click();
        await panel.locator('.library-template-block--content button.library-tab-item-button').first().click();
        await panel.waitFor({state: 'hidden'});
        await editor.locator('h1').last().waitFor({state: 'visible'});
        assert.equal(await editor.locator('h1').count(), headingCount+1, 'One card click must insert exactly one content block into the original column');
        assert.equal(await editor.locator('.pb-workbench-copy + h1').count(), 1, 'Content insertion must preserve the caret position after the original paragraph');
        assert.equal(await editor.locator('h1').last().textContent(), 'Nadpis 1', 'The inserted content must match the selected basic block');
    });
    I.switchTo();
    DTE.cancel();
});

for (const action of [
    {name: 'image', id: 'pb-basic-4.13', command: 'image'},
    {name: 'application', id: 'pb-basic-4.14', command: 'webjetcomponentsDialog'}
]) {
    Scenario('library inserts '+action.name+' through the CKEditor dialog', async ({I, DTE, Document}) => {
        await openWorkbenchFixture(I, DTE, Document);
        const paragraph = workbenchFixture+' .pb-workbench-copy';
        const imageUrl = '/templates/aceintegration/jet/assets/images/logo-jet.png';
        if (action.name === 'application') {
            // Use viewport coordinates because the Page Builder iframe can scale the editable content.
            await I.usePlaywrightTo('hover the insertion point before the first heading', async ({page}) => {
                const frame = await getPageBuilderFrame(page);
                const box = await frame.locator(workbenchFixture+' h2').boundingBox();
                await page.mouse.move(box.x+20, box.y+2);
            });
            I.waitForVisible('#pb-wjmagiclinePlus', 10);
            // Magicline listens to mouseup and its animated handle cannot satisfy the locator stability check.
            I.executeScript(() => document.querySelector('#pb-wjmagiclinePlus').dispatchEvent(new MouseEvent('mouseup', {bubbles: true})));
        } else {
            await assertWorkbenchEditorFocused(I, paragraph);
            I.executeScript((root, selector) => {
                const element = document.querySelector(selector);
                const editor = CKEDITOR.instances[element.closest('[data-ckeditor-instance]').dataset.ckeditorInstance];
                const range = editor.createRange();
                range.moveToElementEditEnd(new CKEDITOR.dom.element(element));
                editor.getSelection().selectRanges([range]);
            }, paragraph);
            I.clickCss('.cke_button__htmlbox');
        }
        I.waitForVisible('.pb-library--content', 10);
        if (action.name === 'application') I.seeElement(workbenchFixture+' .column-content > p:first-child + h2');
        const before = await I.executeScript(() => window.pageBuilder.library_editor_bookmark.editor.getData());
        for (const cancel of [true, false]) {
            I.clickCss('.pb-library--content [data-library-type=basic]');
            I.see('Obrázok', '.pb-library--content');
            I.see('Aplikácia', '.pb-library--content');
            if (!cancel) I.saveScreenshot('autotest-pagebuilder-insert-'+action.name+'.png');
            I.focus('.pb-library--content [data-library-item-id="'+action.id+'"]');
            I.pressKey('Enter');
            I.waitForInvisible('.pb-library--content', 10);
            I.waitForVisible('.cke_dialog_container', 10);
            I.assertEqual(await I.executeScript(() => CKEDITOR.dialog.getCurrent().getName()), action.command, 'The library must open the standard CKEditor dialog');
            if (cancel) {
                I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_cancel');
                I.waitForInvisible('.cke_dialog_container', 10);
                const after = await I.executeScript(() => window.getCkEditorInstance().getData());
                I.assertTrue(after === before, 'Cancelling the dialog must preserve the content at the insertion point');
                I.clickCss('.cke_button__htmlbox');
                I.waitForVisible('.pb-library--content', 10);
                continue;
            }
            if (action.name === 'image') {
                I.switchTo('#wjImageIframeElement');
                I.waitForVisible('#txtUrl', 10);
                I.fillField('#txtUrl', imageUrl);
                I.pressKey('Tab');
                I.seeInField('#txtUrl', imageUrl);
            } else {
                I.switchTo('.cke_dialog_container:visible .cke_dialog_ui_iframe');
                I.waitForElement('#editorComponent', 10);
                I.switchTo('#editorComponent');
                I.waitForVisible('#search', 10);
                I.fillField('#search', 'Dátum a meniny');
                I.waitForVisible('#components-app-date-title', 10);
                I.clickCss('#components-app-date-title');
                I.waitForVisible('a.buy:visible', 10);
                I.clickCss('a.buy:visible');
                DTE.waitForEditor('component-datatable');
            }
            I.switchTo();
            I.switchTo('#DTE_Field_data-pageBuilderIframe');
            if (action.name === 'image') {
                await I.usePlaywrightTo('wait for the image URL and preview in the CKEditor dialog', async ({page}) => {
                    const frame = await getPageBuilderFrame(page);
                    await frame.waitForFunction(url => {
                        const dialog = CKEDITOR.dialog.getCurrent();
                        const image = dialog.originalElement?.$;
                        return dialog.getValueOf('info', 'txtUrl') === url && image?.getAttribute('src') === url && image.naturalWidth > 0;
                    }, imageUrl, {timeout: 10000});
                });
            }
            I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_ok');
            I.waitForInvisible('.cke_dialog_container', 10);
        }
        if (action.name === 'image') {
            I.waitForVisible(paragraph+` img[src="${imageUrl}"]`, 10);
        } else {
            I.seeElement(workbenchFixture+' .column-content > iframe.wj_component:first-child + h2');
            I.seeElement(workbenchFixture+' h2 + .pb-workbench-copy');
        }
        I.switchTo();
        DTE.cancel();
        I.wjSetDefaultWindowSize();
    });
}

Scenario("insert blocks into page", async ({I, DTE, Document}) => {
    await openBlockLibrary(I, DTE, Document);

    //
    I.say("Inserting contact form block");
    I.click(locate("button.library-tag-item-btn").withText("Formulár"));
    I.click(locate(".library-full-width-item").withText("Kontaktný formulár"));

    I.waitForElement(locate("section.pb-section h2.text-center").withText("Contact us"), 10);
    //check data-pb-id attribute
    I.seeElement(locate('section[data-pb-id="c2VjdGlvbi9Db250YWN0L2NvbnRhY3RfMDY="]'));

    //
    I.say("Inserting standard section block");
    I.click(".pb-empty-placeholder-wrapper .pb-empty-placeholder__button");
    I.waitForElement(".library-template-block--section", 10);
    I.click(".pb-library--section .library-tab-link:nth-child(1)"); //first tab
    I.click('.library-template-block--section .library-tab-item-button[data-library-item-id="pb-basic-2.4"]');

    I.waitForElement(locate("section.pb-section div.col-2.pb-column").withText("Text"), 10);

    I.switchTo();
    I.resizeWindow(1280, 1200);

    I.switchTo("#DTE_Field_data-pageBuilderIframe");
    I.selectOption({css: "div.exit-inline-editor select"}, "html");
    I.switchTo();

    I.waitForVisible('.CodeMirror', 10);
    const html = await I.executeScript(() => document.querySelector('.CodeMirror').CodeMirror.getValue());
    assert.ok(html.includes('!INCLUDE(/components/formsimple/form.jsp'), 'The serialized page must preserve the inserted contact form application');
    assert.ok(html.includes('Text'), 'The serialized page must preserve the basic section text');
    assert.ok(html.includes('col-2'), 'The serialized page must preserve the chosen column widths');
    assert.ok(html.includes('c2VjdGlvbi9Db250YWN0L2NvbnRhY3RfMDY'), 'The serialized page must preserve the inserted block identifier');

    DTE.cancel();
    I.wjSetDefaultWindowSize();
});

function checkNewPageTemplate(groupId, hasTemplate, I, DT, DTE) {
    I.switchTo();
    I.amOnPage("/admin/v9/webpages/web-pages-list/?groupid=" + groupId);
    DT.waitForLoader();

    I.click(DT.btn.add_button);
    DTE.waitForEditor();

    I.waitForElement("#pills-dt-datatableInit-basic-tab.active", 10);

    //verify title and navbar
    DTE.seeInField("navbar", "Nová web stránka");

    I.clickCss("#pills-dt-datatableInit-content-tab");
    DTE.waitForCkeditor();
    I.switchTo("#DTE_Field_data-pageBuilderIframe");

    if (hasTemplate === true) {
        I.waitForText("Toto je stlpec 1", 10, "div.column-content p");
        I.see("Toto je nadpis stránky", "div.column-content h1");
        I.dontSee("Nová web stránka", "div.column-content p");
    } else {
        I.waitForText("Nová web stránka", 10, "div.column-content p");
        I.dontSee("Toto je stlpec 1", "div.column-content");
        I.dontSee("Toto je nadpis stránky", "div.column-content");
    }
}

Scenario("NewPageDocIdTemplate is used for new page", ({I, DT, DTE}) => {

    //negative scenario - blank page
    checkNewPageTemplate(34495, false, I, DT, DTE);

    //positive scenario - template with 2 columns
    checkNewPageTemplate(112952, true, I, DT, DTE);

});

const rawPbInclude = '!INCLUDE(/components/app-htmlembed/embed.jsp, html="' + Buffer.from('<div id="raw-preview-autotest">Application autotest</div>').toString('base64') + '")!';
const rawPbFixed = '<div id="raw-fixed-autotest" class="pb-section" data-plugin-type="roaming" data-plugin-customer="b2c">Fixed autotest content</div>';
const rawPbApplication = '<div id="raw-app-autotest" class="pb-section" data-plugin-customer="b2c">' + rawPbInclude + '</div>';
const rawPbMixed = '<div id="raw-mixed-autotest" class="pb-section"><strong>Fixed autotest content</strong><div class="pb-editable"><p>Editable autotest content</p></div></div>';
let rawPbSavedTitle;

/** Waits for the authored sections and their existing or temporary editable regions. */
function waitForRawPbSections(I) {
    I.waitForVisible('.pb-workbench', 20);
    I.waitForElement('#raw-app-autotest > .pb-temp-wrapper.pb-editable iframe.wj_component', 20);
    // CodeceptJS 3.6 passes a FrameLocator to waitForFunction, so this check needs the actual frame.
    return I.usePlaywrightTo('wait for the div section editors to own their content', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        await frame.waitForFunction(() => Array.from(document.querySelectorAll('#wjInline-docdata [data-ckeditor-instance]')).every(element => {
            const editor = CKEDITOR.instances[element.dataset.ckeditorInstance];
            return editor?.status === 'ready' && editor.element.$ === element;
        }), null, {timeout: 20000});
    });
}

/** Creates an isolated unsaved page and loads the supplied PageBuilder markup. */
async function openRawPbSections(I, DT, DTE, Document, source = rawPbFixed + rawPbApplication + rawPbMixed) {
    const title = 'pb-section-autotest-' + I.getRandomText();
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?groupid=34495');
    DT.waitForLoader();
    I.click(DT.btn.add_button);
    DTE.waitForEditor();
    DTE.fillField('title', title);
    DTE.fillField('navbar', title);
    I.clickCss('#pills-dt-datatableInit-content-tab');
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('.pb-workbench', 20);
    I.selectOption('.exit-inline-editor select', 'html');
    I.switchTo();
    I.waitForVisible('.CodeMirror', 20);
    await I.executeScript(source => {
        document.querySelector('.CodeMirror').CodeMirror.setValue(source);
        window.switchEditorType({value: 'pageBuilder'});
    }, source);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    await waitForRawPbSections(I);
    return title;
}

/** Reads serialized content, normalizing only quote entities in application parameters. */
async function rawPbSource(I) {
    const html = await I.executeScript(() => window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data);
    return html.replace(/!INCLUDE\([\s\S]*?\)!/gi, macro => macro.replace(/&quot;/g, '"'));
}

Scenario('application settings keep the canvas scroll with multiple editors', async ({I, DT, DTE, Document}) => {
    const source = rawPbApplication + '<section class="pb-section" style="min-height:1800px"><div class="pb-editable"><p>Scroll spacer autotest</p></div></section>' + rawPbApplication.replace('raw-app-autotest', 'raw-app-bottom-autotest');
    await openRawPbSections(I, DT, DTE, Document, source);
    for (const id of ['raw-app-autotest', 'raw-app-bottom-autotest']) {
        I.switchTo('#' + id + ' iframe.wj_component');
        I.waitForText('Application autotest', 20, '#raw-preview-autotest');
        I.switchTo();
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
    }

    I.executeScript(() => {
        const top = document.querySelector('#raw-app-autotest [data-ckeditor-instance]');
        CKEDITOR.instances[top.dataset.ckeditorInstance].focus();
        document.querySelector('#raw-app-bottom-autotest').scrollIntoView({block: 'center', behavior: 'instant'});
    });
    I.switchTo('#raw-app-bottom-autotest iframe.wj_component');
    I.executeScript(() => {
        const canvas = window.parent;
        const probe = {scroll: canvas.scrollY, samples: [], commands: [], done: false};
        canvas.pbAppScrollProbe = probe;
        for (const editor of new Set([...Object.values(canvas.CKEDITOR.instances), ...Object.values(canvas.parent.CKEDITOR.instances)])) {
            editor.on('beforeCommandExec', event => {
                if (event.data.name === 'webjetcomponentsDialog') probe.commands.push(editor.name);
            });
        }
        document.addEventListener('click', () => {
            // Observe beyond the former delayed scroll restoration, starting with the actual click.
            const start = performance.now();
            const sample = () => {
                probe.samples.push(canvas.scrollY);
                if (performance.now() - start < 2500) requestAnimationFrame(sample);
                else probe.done = true;
            };
            requestAnimationFrame(sample);
        }, {capture: true, once: true});
    });
    I.clickCss('.inlineComponentButton:not(.inlineComponentButtonDelete)');
    I.switchTo();
    I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').contentWindow.pbAppScrollProbe.done, 10);
    const result = await I.executeScript(() => {
        const canvas = document.querySelector('#DTE_Field_data-pageBuilderIframe').contentWindow;
        return {
            ...canvas.pbAppScrollProbe,
            expectedEditor: canvas.document.querySelector('#raw-app-bottom-autotest [data-ckeditor-instance]').dataset.ckeditorInstance,
            dialogEditor: canvas.CKEDITOR.dialog.getCurrent().getParentEditor().name
        };
    });
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_cancel');
    I.switchTo();
    DTE.cancel();
    Document.resetPageBuilderMode();

    assert.ok(result.scroll > 1000, 'The lower application must start below the first editor');
    assert.deepStrictEqual(result.commands, [result.expectedEditor], 'Only the editor owning the clicked application may open its settings');
    assert.equal(result.dialogEditor, result.expectedEditor, 'The application dialog must belong to the clicked editor');
    assert.ok(result.samples.every(scroll => Math.abs(scroll - result.scroll) <= 1), 'Opening settings must not jump to another editor, even temporarily: ' + JSON.stringify(result));
});

Scenario('pb-section preview edges select the section without opening application settings', async ({I, DT, DTE, Document}) => {
    await openRawPbSections(I, DT, DTE, Document);
    I.switchTo('#raw-app-autotest iframe.wj_component');
    I.waitForText('Application autotest', 20, '#raw-preview-autotest');
    I.switchTo();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    for (const edge of ['top', 'bottom']) {
        I.click('#raw-fixed-autotest');
        // Standard clicks target the center; use the actual border coordinates outside the preview iframe.
        await I.usePlaywrightTo('select the application section using its ' + edge + ' edge', async ({page}) => {
            const frame = await getPageBuilderFrame(page);
            const wrapper = frame.locator('#raw-app-autotest > .pb-temp-wrapper');
            await wrapper.scrollIntoViewIfNeeded();
            const box = await wrapper.boundingBox();
            await page.mouse.click(box.x + box.width / 2, edge === 'top' ? box.y + 8 : box.y + box.height - 8);
        });
        I.assertEqual(await I.executeScript(() => window.pageBuilder.ui.selected?.id), 'raw-app-autotest', 'Clicking the preview edge must select the section');
        I.dontSeeElement('.cke_dialog');
    }
    I.assertContain(await rawPbSource(I), rawPbApplication, 'Selecting preview edges must preserve the authored INCLUDE without editor decorations');
    I.switchTo();
    DTE.cancel();
});

Scenario('application directly in a container keeps its structure and container controls', async ({I, DT, DTE, Document}) => {
    const container = '<div id="raw-app-autotest" class="container raw-container-autotest" data-plugin-customer="b2c">' + rawPbInclude + '</div>';
    await openRawPbSections(I, DT, DTE, Document, rawPbFixed + '<section>' + container + '<div id="raw-empty-container-autotest" class="container">  </div></section>');
    I.switchTo('#raw-app-autotest iframe.wj_component');
    I.waitForText('Application autotest', 20, '#raw-preview-autotest');
    I.switchTo();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    const state = await I.executeScript(() => {
        const element = document.querySelector('#raw-app-autotest');
        const editorName = element.querySelector('[data-ckeditor-instance]').dataset.ckeditorInstance;
        window.markPbElements('doc_data');
        window.markPbElements('doc_data');
        return {rows: element.querySelectorAll('.row').length, wrappers: element.querySelectorAll('.pb-temp-wrapper').length,
            sameEditor: element.querySelector('[data-ckeditor-instance]').dataset.ckeditorInstance === editorName,
            emptyRows: document.querySelectorAll('#raw-empty-container-autotest > .row').length};
    });
    I.assertDeepEqual(state, {rows: 0, wrappers: 1, sameEditor: true, emptyRows: 1}, 'An application is content; only a genuinely empty container needs a new row');
    // The application fills the center, so click the selectable border using actual page coordinates.
    await I.usePlaywrightTo('select the container through the application edge', async ({page}) => {
        const frame = await getPageBuilderFrame(page);
        const wrapper = frame.locator('#raw-app-autotest > .pb-temp-wrapper');
        await wrapper.scrollIntoViewIfNeeded();
        const box = await wrapper.boundingBox();
        await page.mouse.click(box.x + box.width / 2, box.y + 8);
    });
    I.assertEqual(await I.executeScript(() => window.pageBuilder.ui.selected?.id), 'raw-app-autotest', 'The application edge must select the nearest container');
    I.waitForVisible('.pb-outline[data-type=container]:not(.is-hover)', 10);
    I.dontSeeElement('.cke_dialog');
    I.assertContain(await rawPbSource(I), container, 'Serialization must preserve the container and INCLUDE without an empty row or temporary wrapper');
    I.click('.pb-workbench [data-pb-action=duplicate-adjacent]');
    I.waitForElement('.raw-container-autotest + .raw-container-autotest iframe.wj_component', 20);
    I.assertEqual(await I.grabNumberOfVisibleElements('.raw-container-autotest'), 2, 'Standard duplication must duplicate the container');
    I.dontSeeElement('.raw-container-autotest .row');
    I.switchTo();
    DTE.cancel();
});

Scenario('pb-section div variants preserve authored markup through mode switching and save/reopen', async ({I, DT, DTE, Document}) => {
    const title = await openRawPbSections(I, DT, DTE, Document);
    const state = await I.executeScript(() => {
        const editors = Array.from(document.querySelectorAll('#wjInline-docdata [data-ckeditor-instance]')).map(element => element.dataset.ckeditorInstance);
        window.markPbElements('doc_data');
        window.markPbElements('doc_data');
        return {
            types: Array.from(document.querySelectorAll('#wjInline-docdata > div.pb-section')).map(element => window.pageBuilder.workbench_type(element)),
            wrappers: document.querySelectorAll('#wjInline-docdata .pb-temp-wrapper').length,
            fixedEditors: document.querySelectorAll('#raw-fixed-autotest [data-ckeditor-instance]').length,
            nestedEditors: document.querySelectorAll('[data-ckeditor-instance] [data-ckeditor-instance]').length,
            editors, after: Array.from(document.querySelectorAll('#wjInline-docdata [data-ckeditor-instance]')).map(element => element.dataset.ckeditorInstance)
        };
    });
    I.assertDeepEqual(state.types, ['section', 'section', 'section'], 'All authored div variants must use normal section controls');
    I.assertEqual(state.wrappers, 1, 'Only the naked INCLUDE needs one temporary editable wrapper');
    I.assertEqual(state.editors.length, 2, 'The authored pb-editable region and the INCLUDE must each initialize an editor');
    I.assertEqual(state.fixedEditors + state.nestedEditors, 0, 'Fixed content must remain outside CKEditor and editors must not be nested');
    I.assertDeepEqual(state.after, state.editors, 'Repeated marking must preserve existing editor instances');
    I.switchTo('#raw-app-autotest iframe.wj_component');
    I.waitForText('Application autotest', 20, '#raw-preview-autotest');
    I.switchTo();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.selectOption('.exit-inline-editor select', 'html');
    I.switchTo();
    I.waitForVisible('.CodeMirror', 20);
    await I.executeScript(() => window.switchEditorType({value: 'pageBuilder'}));
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    await waitForRawPbSections(I);
    const beforeSave = await rawPbSource(I);
    I.assertContain(beforeSave, rawPbFixed, 'The fixed div must preserve its exact tag, class and plugin attributes');
    I.assertContain(beforeSave, rawPbApplication, 'The INCLUDE div must preserve its exact parent without paragraph wrappers');
    I.assertFalse(/pb-temp-wrapper|pb-application|data-ckeditor-instance|iframe|pb-grid-element/.test(beforeSave), 'Editor helpers and previews must not enter saved source');
    I.switchTo();
    DTE.save();
    rawPbSavedTitle = title;
    DT.filterEquals('title', title);
    I.click(locate('#datatableInit a').withText(title));
    DTE.waitForEditor();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    await waitForRawPbSections(I);
    const reopened = await rawPbSource(I);
    I.assertContain(reopened, rawPbFixed, 'The persisted pb-section class and plugin attributes must survive reopening');
    I.assertContain(reopened, rawPbApplication, 'The persisted INCLUDE must reopen in its original div');
    I.seeElementInDOM('#raw-mixed-autotest.pb-section > strong + .pb-editable:not(.pb-temp-wrapper) > p');
    I.see('Fixed autotest content', '#raw-mixed-autotest > strong');
    I.see('Editable autotest content', '#raw-mixed-autotest .pb-editable');
    I.switchTo();
    DTE.cancel();
});

Scenario('pb-section div library blocks use standard style move duplicate and delete actions', async ({I, DT, DTE, Document}) => {
    await openRawPbSections(I, DT, DTE, Document);
    I.click('.pb-empty-placeholder-wrapper .pb-empty-placeholder__button');
    I.waitForVisible('.pb-library', 10);
    await I.executeScript((root, include) => {
        const item = {id: 'pb-autotest-library', textKey: 'Raw section autotest', content: '<div class="pb-section raw-library-autotest" data-plugin-type="roaming">' + include + '</div>'};
        window.pageBuilder.template.basic.find(category => category.textKey === 'section').groups.push(item);
        $('.library-tab-item--basic .library-template-block--section .library-results').append($('<button>', {class: 'library-tab-item-button', 'data-library-item-id': item.id}).text(item.textKey));
    }, rawPbInclude);
    I.click('.pb-library .library-tab-link[data-library-type=basic]');
    I.click('.pb-library [data-library-item-id="pb-autotest-library"]');
    I.waitForInvisible('.pb-library', 10);
    I.waitForElement('#raw-mixed-autotest + .raw-library-autotest iframe.wj_component', 20);
    await waitForRawPbSections(I);
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=style]');
    I.waitForVisible('.pb-modal', 10);
    closeStyleModal(I);
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=previous]');
    I.waitForElement('#raw-app-autotest + .raw-library-autotest + #raw-mixed-autotest', 10);
    I.click('.pb-workbench [data-pb-action=duplicate-adjacent]');
    I.waitForElement('.raw-library-autotest + .raw-library-autotest [data-ckeditor-instance]', 20);
    await waitForRawPbSections(I);
    const editors = await I.executeScript(() => Array.from(document.querySelectorAll('.raw-library-autotest [data-ckeditor-instance]')).map(element => element.dataset.ckeditorInstance));
    I.assertEqual(new Set(editors).size, 2, 'Duplicated sections must own separate application editors');
    const beforeCancel = await rawPbSource(I);
    I.click('.pb-workbench [data-pb-action=more]');
    I.click('.pb-workbench [data-pb-action=move]');
    I.pressKey('Escape');
    I.assertEqual(await rawPbSource(I), beforeCancel, 'Cancelling a standard section move must not change saved content');
    I.click('.pb-workbench [data-pb-action=more]');
    I.amAcceptingPopups();
    I.click('.pb-workbench [data-pb-action=remove]');
    I.waitForInvisible('.raw-library-autotest + .raw-library-autotest', 10);
    const clean = await I.executeScript(() => {
        const saved = document.createElement('div');
        saved.innerHTML = window.getSaveData().editable.find(item => item.wjAppField === 'doc_data').data;
        const block = saved.querySelector('.raw-library-autotest');
        return {tag: block.tagName, section: block.classList.contains('pb-section'), plugin: block.dataset.pluginType, children: block.children.length,
            helpers: saved.querySelectorAll('.pb-temp-wrapper, .pb-grid-element, iframe, [data-ckeditor-instance], aside[class^="pb-"]').length};
    });
    I.assertDeepEqual(clean, {tag: 'DIV', section: true, plugin: 'roaming', children: 0, helpers: 0}, 'The library section must save its authored div and attributes with only the INCLUDE as content');
    I.switchTo();
    DTE.cancel();
});

Scenario('pb-section div cleanup of the saved autotest page', async ({I, DT}) => {
    if (!rawPbSavedTitle) return;
    I.amOnPage('/admin/v9/webpages/web-pages-list/?groupid=34495');
    DT.waitForLoader();
    DT.filterEquals('title', rawPbSavedTitle);
    const count = await I.grabNumberOfVisibleElements(locate('#datatableInit tbody tr').withText(rawPbSavedTitle));
    if (count === 0) return;
    I.assertEqual(count, 1, 'Cleanup must match only the page created by this test');
    DT.deleteAll();
    DT.waitForLoader();
});
