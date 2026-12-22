const fs = require('fs');
const path = require('path');
const fixture = fs.readFileSync(path.join(__dirname, '../../fixtures/ckeditor-toolbar-overflow.html'), 'utf8');
const helper = fs.readFileSync(path.join(__dirname, '../../../../main/webapp/admin/v9/src/js/ckeditor-toolbar-overflow.js'), 'utf8');

Feature('webpages.editor-toolbar-overflow');

Before(async ({ I, login }) => {
    login('admin');
    await I.mockRoute('**/wjtoolbar-autotest.html*', route => route.fulfill({ contentType: 'text/html', body: fixture }));
    await I.mockRoute('**/wjtoolbar-helper-autotest.js', route => route.fulfill({ contentType: 'text/javascript', body: helper }));
});

// Exercise the palette fallback supplied for skins that use a single toolbar band.
function useSingleBandSkin(I) {
    I.executeScript(() => {
        const style = document.createElement('style');
        style.textContent = '.cke_top span.cke_toolbox { --wj-cke-toolbar-wrap: nowrap !important; }';
        document.head.append(style);
        window.dispatchEvent(new Event('resize'));
    });
}

function openFixture(I, mode, extra = '') {
    I.amOnPage(`/wjtoolbar-autotest.html?mode=${mode}${extra}`);
    I.waitForFunction(() => window.autotestReady === true, [], 10);
    useSingleBandSkin(I);
    I.waitForFunction(() => autotestToolbar.top.offsetHeight > 0 && !autotestToolbar.frame, [], 5);
}

function resizeToolbar(I, width) {
    I.executeScript(async width => {
        document.getElementById('autotest-shell').style.width = `${width}px`;
        // ResizeObserver schedules the toolbar layout for a subsequent animation frame.
        await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
    }, width);
    I.waitForFunction(width => !autotestToolbar.frame && Math.abs(autotestToolbar.toolbox.getBoundingClientRect().width - width) <= 2, [width], 5);
}

for (const mode of ['classic', 'inline']) {
    Scenario(`${mode}: layered client hidden rule must not make the overflow flicker`, async ({ I }) => {
        openFixture(I, mode);
        const original = await I.executeScript(() => autotestEditor.getData());
        I.executeScript(() => {
            const style = document.createElement('style');
            // Important declarations in a client cascade layer outrank unlayered editor CSS.
            style.textContent = '@layer client { [hidden] { display: none !important; } }';
            document.head.append(style);
        });

        for (const width of [576, 320, 576]) {
            I.executeScript(width => { document.getElementById('autotest-shell').style.width = `${width}px`; }, width);
            const states = await I.usePlaywrightTo('sample toolbar placement across rendered frames', async ({ page }) => page.evaluate(async () => {
                const frame = () => new Promise(resolve => requestAnimationFrame(resolve));
                // Allow the resize observer and its scheduled layout to run before sampling.
                await frame();
                await frame();
                const states = [];
                for (let index = 0; index < 30; index++) {
                    await frame();
                    const toolbar = autotestToolbar;
                    states.push({
                        groups: toolbar.groups.map(group => group.element.parentElement === toolbar.body),
                        hidden: toolbar.palette.hidden,
                        display: getComputedStyle(toolbar.palette).display,
                        more: !toolbar.button.hidden
                    });
                }
                return states;
            }));
            I.assertEqual(new Set(states.map(state => JSON.stringify(state.groups))).size, 1, 'Groups must stay in the same host at a fixed preview width');
            I.assertTrue(states.every(state => state.hidden && state.display === 'none' && state.more), 'Measuring a closed palette must keep it hidden between frames');
            I.click('.wj-cke-toolbar__more');
            I.waitForVisible('.wj-cke-overflow');
            I.assertTrue(await I.executeScript(() => autotestToolbar.groups.every(group => group.element.getBoundingClientRect().width > 0)), 'Opening the palette must expose every original toolbar group');
            I.pressKey('Escape');
            I.dontSeeElement('.wj-cke-overflow');
        }

        resizeToolbar(I, 1200);
        I.dontSeeElement('.wj-cke-toolbar__more');
        I.assertTrue(await I.executeScript(() => autotestOriginalGroups.every((node, index) => autotestToolbar.row.children[index] === node)), 'Widening must restore the original controls');
        I.assertEqual(await I.executeScript(() => autotestEditor.getData()), original, 'Responsive layout must preserve the edited content');
        I.assertDeepEqual(await I.executeScript(() => autotestErrors), []);
    });

    Scenario(`${mode}: groups fit one band, reserve the selector and restore their original nodes`, async ({ I }) => {
        openFixture(I, mode);
        const initial = await I.executeScript(() => ({ height: autotestToolbar.top.offsetHeight, data: autotestEditor.getData() }));
        for (const width of [576, 464, 320, 991, 1200]) {
            resizeToolbar(I, width);
            I.assertTrue(await I.executeScript(() => {
                const controller = autotestToolbar;
                const right = document.querySelector('.exit-inline-editor').getBoundingClientRect().left;
                const visible = controller.groups.filter(group => group.element.parentElement === controller.row);
                const tops = visible.map(group => group.element.getBoundingClientRect().top);
                return visible.every(group => group.element.getBoundingClientRect().right <= right) &&
                    (!tops.length || Math.max(...tops) - Math.min(...tops) < 1) &&
                    (controller.button.hidden || controller.button.getBoundingClientRect().right <= right);
            }), 'Visible groups and the overflow trigger must fit before the mode selector');
            I.assertEqual(await I.executeScript(() => autotestToolbar.top.offsetHeight), initial.height, 'Resizing must not add a second ribbon band');
        }
        I.dontSeeElement('.wj-cke-toolbar__more');
        I.assertTrue(await I.executeScript(() => autotestOriginalGroups.every((node, index) => autotestToolbar.row.children[index] === node)), 'Widening must restore the original controls in their original order');
        I.assertEqual(await I.executeScript(() => autotestEditor.getData()), initial.data, 'Layout changes must not change page HTML');
        I.assertDeepEqual(await I.executeScript(() => autotestErrors), []);
    });

    Scenario(`${mode}: formatting in overflow preserves selection, state and undo`, async ({ I }) => {
        openFixture(I, mode);
        resizeToolbar(I, 320);
        I.executeScript(() => autotestSelect());
        I.click('.wj-cke-toolbar__more');
        I.click('.wj-cke-overflow .cke_button__bold');
        I.waitForVisible('.wj-cke-overflow');
        I.assertEqual(await I.executeScript(() => autotestEditor.document.$.querySelector('strong').textContent), 'Autotest');
        I.seeElement('.wj-cke-overflow .cke_button__bold.cke_button_on');
        I.click('.wj-cke-overflow .cke_button__italic');
        I.assertEqual(await I.executeScript(() => autotestEditor.document.$.querySelector('em').textContent), 'Autotest');
        I.seeElement('.wj-cke-overflow .cke_button__italic.cke_button_on');
        I.executeScript(() => { autotestEditor.execCommand('undo'); autotestEditor.execCommand('undo'); });
        I.assertEqual(await I.executeScript(() => autotestEditor.document.getById('one').getText()), 'Autotest selected text.');
        I.assertFalse(await I.executeScript(() => /wj-cke|<strong>|<em>/.test(autotestEditor.getData())), 'Undo must restore text without serializing toolbar markup');
        I.click('#autotest-outside');
        I.dontSeeElement('.wj-cke-overflow');
        I.assertDeepEqual(await I.executeScript(() => autotestErrors), []);
    });

    Scenario(`${mode}: custom color preview preserves the chosen color until confirmed`, async ({ I }) => {
        openFixture(I, mode);
        I.executeScript(() => autotestSelect());
        I.click('.cke_button__textcolor');
        I.switchTo('.cke_panel:visible iframe');
        I.click('.cke_colormore');
        I.switchTo();

        const input = '.cke_colordialog_field input';
        const black = '.cke_colordialog_colorcell[data-color="#000000"]';
        I.waitForVisible(black);
        I.click(black);
        I.pressKey('ArrowUp');
        I.waitForFunction(() => document.activeElement.matches('.cke_colordialog_colorcell') && document.activeElement.dataset.color !== '#000000');
        I.seeInField(input, '#000000');
        I.seeElement(black + '[aria-selected="true"]');
        I.pressKey('Space');
        I.assertEqual(await I.grabValueFrom(input), await I.grabAttributeFrom('.cke_colordialog_colorcell:focus', 'data-color'));

        I.fillField(input, '36c');
        I.seeElement('.cke_colordialog_colorcell[data-color="#3366cc"][aria-selected="true"]');
        I.click('.cke_dialog_ui_button_ok');
        I.waitForInvisible('.cke_dialog');
        I.assertEqual(await I.executeScript(() => autotestEditor.getSelection().getStartElement().getComputedStyle('color')), 'rgb(51, 102, 204)');
        I.assertDeepEqual(await I.executeScript(() => autotestErrors), []);
    });

    Scenario(`${mode}: keyboard skips hidden groups and nested color panels retain the overflow`, async ({ I }) => {
        openFixture(I, mode);
        resizeToolbar(I, 576);
        I.executeScript(() => autotestEditor.execCommand('toolbarFocus'));
        const stops = await I.executeScript(() => autotestToolbar.row.children.length + 1);
        for (let step = 0; step < stops; step++) {
            I.assertTrue(await I.executeScript(() => document.activeElement.getClientRects().length > 0 && !document.activeElement.closest('.wj-cke-overflow')), 'Tab must never focus a control in the closed palette');
            I.pressKey('Tab');
        }
        resizeToolbar(I, 320);
        I.executeScript(() => { autotestSelect(); autotestEditor.execCommand('toolbarFocus'); });
        I.assertTrue(await I.executeScript(() => document.activeElement === autotestToolbar.button));
        I.pressKey('Enter');
        I.waitForVisible('.wj-cke-overflow');
        I.click('.wj-cke-overflow .cke_button__textcolor');
        I.waitForVisible('.cke_panel');
        I.assertTrue(await I.executeScript(() => {
            const panel = [...autotestToolbar.panels.keys()][0];
            return panel && Number(panel.element.$.style.zIndex) > Number(autotestToolbar.palette.style.zIndex);
        }), 'Native color panels must appear above the overflow');
        I.switchTo('.cke_panel iframe');
        I.pressKey('Escape');
        I.switchTo();
        I.seeElement('.wj-cke-overflow');
        I.pressKey('Escape');
        I.dontSeeElement('.wj-cke-overflow');
        I.assertTrue(await I.executeScript(() => document.activeElement === autotestToolbar.button));
        I.pressKey('Escape');
        I.assertTrue(await I.executeScript(() => autotestEditor.focusManager.hasFocus && document.activeElement !== autotestToolbar.button), 'Escape from the closed trigger must return to the editable content');
        I.assertDeepEqual(await I.executeScript(() => autotestErrors), []);
    });

    Scenario(`${mode}: style picker remains usable after moving between overflow and ribbon`, async ({ I }) => {
        openFixture(I, mode, '&wjstyles=true');
        const original = await I.executeScript(() => autotestEditor.getData());

        for (const [width, format] of [[320, 'h2'], [1200, 'h3'], [320, 'p']]) {
            resizeToolbar(I, width);
            I.executeScript(() => autotestSelect());
            if (width === 320) I.click('.wj-cke-toolbar__more');
            I.click('.cke_button__wjstyles:visible');
            I.waitForVisible('.wj-styles', 5);
            I.click(`.wj-styles__format[data-format="${format}"]`);
            I.assertEqual(await I.executeScript(() => autotestEditor.document.getById('one').getName()), format);
            I.pressKey('Escape');
            I.dontSeeElement('.wj-styles');
            I.assertTrue(await I.executeScript(() => document.activeElement === autotestEditor.wjstylescombo.button()), 'Closing Styles must return focus to its visible toolbar button');
            if (width === 320) {
                I.seeElement('.wj-cke-overflow');
                I.pressKey('Escape');
                I.dontSeeElement('.wj-cke-overflow');
            }
        }

        I.assertEqual(await I.executeScript(() => autotestEditor.getData()), original, 'Restoring paragraph format must preserve the original page content');
        I.assertDeepEqual(await I.executeScript(() => autotestErrors), []);
    });

    Scenario(`${mode}: style picker, dialogs and editor destruction clean up the palette`, async ({ I }) => {
        openFixture(I, mode, '&wjstyles=true');
        resizeToolbar(I, 320);
        I.executeScript(() => autotestSelect());
        I.click('.wj-cke-toolbar__more');
        I.seeElement('.wj-cke-overflow .cke_button__wjstyles_label');
        I.click('.wj-cke-overflow .cke_button__wjstyles');
        I.waitForVisible('.wj-styles');
        I.seeElement('.wj-cke-overflow');
        I.click('.wj-styles__format[data-format="h2"]');
        I.assertEqual(await I.executeScript(() => autotestEditor.document.getById('one').getName()), 'h2');
        I.pressKey('Escape');
        I.dontSeeElement('.wj-styles');
        I.seeElement('.wj-cke-overflow');
        I.click('.wj-cke-overflow .cke_button__link');
        I.waitForVisible('.cke_dialog');
        I.dontSeeElement('.wj-cke-overflow');
        I.click('.cke_dialog_ui_button_cancel');
        I.waitForInvisible('.cke_dialog');
        I.click('.wj-cke-toolbar__more');
        I.executeScript(() => autotestEditor.destroy());
        I.dontSeeElementInDOM('.wj-cke-overflow');
        I.dontSeeElementInDOM('.wj-cke-toolbar__more');
        I.assertDeepEqual(await I.executeScript(() => autotestErrors), []);
    });
}

Scenario('Classic integration: color dialogs opt out of maximize controls', ({ I, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=21');
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    const picker = '.cke_colordialog_dialog.wj-dialog-no-maximize';
    for (const command of ['textcolor', 'bgcolor']) {
        I.click(`.wj-cke-toolbar:visible .cke_button__${command}`);
        I.waitForVisible('.cke_panel:visible iframe');
        I.switchTo('.cke_panel:visible iframe');
        I.click('.cke_colormore:visible');
        I.switchTo();
        I.waitForVisible(`${picker} .cke_dialog_close_button`);
        I.dontSeeElementInDOM(`${picker} .cke_dialog_maximize_button`);
        I.dontSeeElementInDOM(`${picker} .cke_dialog_minimize_button`);
        I.click(`${picker} .cke_dialog_close_button`);
        I.waitForInvisible(picker);
    }

    I.click('.wj-cke-toolbar:visible .cke_button__pastetext');
    I.waitForVisible('.cke_paste_dialog .cke_dialog_maximize_button');
    I.click('.cke_paste_dialog .cke_dialog_ui_button_cancel');
    DTE.cancel();
});

Scenario('PageBuilder integration: table and form submenus stay above the overflow palette', async ({ I, Document, DTE }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    I.waitForVisible('#DTE_Field_data-pageBuilderIframe', 20);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('.wj-cke-toolbar', 20);
    I.click("a[href*=\"pbSetWindowSize('phone')\"]");

    // This scenario exercises the single-band skin's palette stacking.
    useSingleBandSkin(I);

    // Repeat to exercise CKEditor's cached panels as well as their first opening.
    for (const command of ['table', 'wjforms', 'table', 'wjforms']) {
        I.click('.wj-cke-toolbar__more:visible');
        I.waitForVisible('.wj-cke-overflow');
        I.executeScript(() => {
            delete window.autotestPanelStyle;
            CKEDITOR.currentInstance.once('panelShow', event => {
                const element = event.data.element.$;
                window.autotestPanelStyle = {
                    element,
                    value: element.style.getPropertyValue('z-index'),
                    priority: element.style.getPropertyPriority('z-index')
                };
            }, null, null, 1);
        });
        I.click(`.wj-cke-overflow .cke_button__${command}`);
        I.waitForVisible('.cke_panel:visible', 5);
        await I.usePlaywrightTo('wait for the submenu panel lifecycle event', async ({ page }) => {
            const frame = page.frames().find(frame => frame.url().includes('inlineEditorAdmin=true'));
            await frame.waitForFunction(() => window.autotestPanelStyle != null);
        });
        const overlap = await I.executeScript(() => {
            const palette = document.querySelector('.wj-cke-overflow:not([hidden])');
            const panel = window.autotestPanelStyle.element;
            const a = palette.getBoundingClientRect(), b = panel.getBoundingClientRect();
            const left = Math.max(a.left, b.left), right = Math.min(a.right, b.right);
            const top = Math.max(a.top, b.top), bottom = Math.min(a.bottom, b.bottom);
            return {
                intersects: right > left && bottom > top,
                above: Number(getComputedStyle(panel).zIndex) > Number(getComputedStyle(palette).zIndex),
                reachable: panel.contains(document.elementFromPoint((left + right) / 2, (top + bottom) / 2)),
                panelLayer: getComputedStyle(panel).zIndex,
                paletteLayer: getComputedStyle(palette).zIndex,
                priority: panel.style.getPropertyPriority('z-index')
            };
        });
        I.assertTrue(overlap.intersects, 'The scenario must exercise overlapping panels');
        I.assertTrue(overlap.above && overlap.reachable, `${command} submenu must receive pointer input above the overflow palette: ${JSON.stringify(overlap)}`);
        I.saveScreenshot(`wj-pb-${command}-submenu.png`);
        I.switchTo('.cke_panel:visible iframe');
        I.pressKey('Escape');
        I.switchTo();
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.waitForInvisible('.cke_panel:visible', 5);
        I.seeElement('.wj-cke-overflow');
        I.assertTrue(await I.executeScript(() => {
            const { element, value, priority } = window.autotestPanelStyle;
            return element.style.getPropertyValue('z-index') === value && element.style.getPropertyPriority('z-index') === priority;
        }), 'Closing a submenu must restore its original z-index value and priority');
        I.pressKey('Escape');
        I.dontSeeElement('.wj-cke-overflow');
    }
    I.switchTo();
    DTE.cancel();
});

Scenario('PageBuilder releases toolbar tooltips and keeps frame events local', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    const frame = '#DTE_Field_data-pageBuilderIframe';
    I.waitForVisible(frame, 20);
    // Wait for all inline editors, including toolbars on inactive blocks.
    I.waitForFunction(selector => document.querySelector(selector)?.contentWindow?.pageBuilderReady === true, [frame], 30);
    I.switchTo(frame);
    I.moveCursorTo('.wj-cke-toolbar .cke_button__paste:visible');
    I.waitForVisible('.wj-cke-toolbar-tooltip.show', 5);
    I.assertTrue(await I.executeScript(() => {
        const button = [...document.querySelectorAll('.cke_button__paste')].find(node => node.getClientRects().length);
        const tooltip = document.getElementById(button.getAttribute('aria-describedby'));
        return tooltip?.querySelector('.tooltip-inner')?.textContent === button.dataset.bsTitle && !button.hasAttribute('title');
    }), 'The command tooltip must show its localized shortcut inside the Page Builder frame');
    I.switchTo();
    const before = await I.executeScript(selector => {
        const builder = document.querySelector(selector).contentWindow;
        const buttons = Array.from(builder.document.querySelectorAll('.wj-cke-toolbar__more, .cke_button__paste[data-bs-title], .wj-editor-controls__devices a'));
        window.autotestPageBuilderButtons = buttons;
        let received = false;
        builder.addEventListener('autotest-toolbar', () => { received = true; }, { once: true });
        builder.WJ.fireEvent('autotest-toolbar');
        return {
            tooltips: buttons.length > 0 && buttons.every(button => bootstrap.Tooltip.getInstance(button) != null),
            localEvent: received && builder.WJ.fireEvent !== window.WJ.fireEvent
        };
    }, frame);
    try {
        I.assertTrue(before.tooltips, 'The admin Bootstrap registry must contain the open toolbar tooltips');
        DTE.cancel();
        const released = await I.executeScript(() => window.autotestPageBuilderButtons.every(button => bootstrap.Tooltip.getInstance(button) === null));
        I.assertTrue(released, 'Closing the editor must release every toolbar tooltip from the admin registry');
        I.assertTrue(before.localEvent, 'Page Builder must dispatch local events without publishing its callback on the admin window');
    } finally {
        await I.executeScript(() => { delete window.autotestPageBuilderButtons; });
    }
});

Scenario('PageBuilder integration: mobile overflow preserves the mode selector and closes on block change', async ({ I, Document }) => {
    Document.resetPageBuilderMode();
    I.resizeWindow(1216, 958);
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57&userlngr=true');
    I.waitForVisible('#DTE_Field_data-pageBuilderIframe', 20);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('.wj-cke-toolbar', 20);
    useSingleBandSkin(I);
    I.click('a[href*="pbSetWindowSize(\'phone\')"]');
    I.waitForVisible('.wj-cke-toolbar__more', 10);
    I.assertTrue(await I.executeScript(() => {
        const box = [...document.querySelectorAll('.wj-cke-toolbar')].find(node => node.getClientRects().length);
        const more = box.querySelector('.wj-cke-toolbar__more');
        const top = box.closest('.cke_top');
        const host = document.querySelector('#wjInlineCkEditorToolbarOffsetElement');
        return more.getBoundingClientRect().right <= document.querySelector('.exit-inline-editor').getBoundingClientRect().left &&
            Math.abs(host.offsetHeight - top.offsetHeight) < 2 && more.getAttribute('aria-label') === 'Ďalšie nástroje';
    }), 'PB must reserve the selector, translate the trigger and avoid a stale empty toolbar band');
    I.moveCursorTo('.wj-cke-toolbar__more:visible');
    I.waitForVisible('.wj-cke-toolbar-tooltip.show', 5);
    I.see('Ďalšie nástroje', '.wj-cke-toolbar-tooltip');
    I.assertTrue(await I.executeScript(() => {
        const more = document.querySelector('.wj-cke-toolbar__more:not([hidden])');
        const tooltip = document.getElementById(more.getAttribute('aria-describedby'));
        const lastGroup = more.previousElementSibling.lastElementChild;
        const gap = more.getBoundingClientRect().left - lastGroup.getBoundingClientRect().right;
        return !more.hasAttribute('title') && tooltip.ownerDocument === more.ownerDocument &&
            tooltip.getBoundingClientRect().top >= more.getBoundingClientRect().bottom && gap >= 0 && gap <= 8;
    }), 'The WJ tooltip must appear below the trigger in the PB frame, next to the last group');
    I.saveScreenshot('wj-pb-toolbar-tooltip.png');
    const tooltipId = await I.grabAttributeFrom('.wj-cke-toolbar__more:visible', 'aria-describedby');
    I.moveCursorTo(`#${tooltipId}`);
    // An immediate assertion can pass before Bootstrap's 150 ms hide delay expires.
    I.assertTrue(await I.executeScript(async () => {
        const tooltip = document.querySelector('.wj-cke-toolbar-tooltip.show');
        const until = performance.now() + 300;
        do {
            await new Promise(requestAnimationFrame);
            if (!tooltip?.isConnected || !tooltip.classList.contains('show')) return false;
        } while (performance.now() < until);
        return true;
    }), 'The same tooltip must stay open while the pointer is over it');
    I.seeElement(`#${tooltipId}.show`);
    I.moveCursorTo('.exit-inline-editor');
    I.waitForInvisible('.wj-cke-toolbar-tooltip.show', 5);
    I.saveScreenshot('wj-pb-toolbar-after-closed.png');
    I.executeScript(() => document.querySelector('.wj-cke-toolbar__more:not([hidden])').focus());
    I.waitForVisible('.wj-cke-toolbar-tooltip.show', 5);
    I.click('.wj-cke-toolbar__more:visible');
    I.waitForVisible('.wj-cke-overflow');
    I.dontSeeElement('.wj-cke-toolbar-tooltip.show');
    I.assertTrue(await I.executeScript(() => {
        const palette = [...document.querySelectorAll('.wj-cke-overflow')].find(node => !node.hidden);
        const rect = palette.getBoundingClientRect();
        return rect.left >= 0 && rect.right <= innerWidth && rect.bottom <= innerHeight;
    }), 'The palette must stay inside the mobile preview');
    I.saveScreenshot('wj-pb-toolbar-after-open.png');
    I.pressKey('Escape');
    I.dontSeeElement('.wj-cke-overflow');
    I.dontSeeElement('.wj-cke-toolbar-tooltip.show');
    I.pressKey('Tab');
    I.pressKey('Shift+Tab');
    I.waitForVisible('.wj-cke-toolbar-tooltip.show', 5);
    I.pressKey('Enter');
    I.waitForVisible('.wj-cke-overflow');
    I.executeScript(() => {
        const previous = CKEDITOR.currentInstance;
        Object.values(CKEDITOR.instances).find(editor => editor !== previous).focus();
    });
    I.dontSeeElement('.wj-cke-overflow');
    I.click('a[href*="pbSetWindowSize(\'desktop\')"]');
    I.waitForInvisible('.wj-cke-toolbar__more', 10);
    I.switchTo();
});

Scenario('Classic integration: maximized editor keeps content below the toolbar', async ({ I, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=100605');
    DTE.waitForEditor();
    I.waitForVisible('.wj-cke-toolbar', 10);
    const original = await I.executeScript(() => CKEDITOR.instances.data.getData());

    for (const [width, height] of [[1303, 752], [1303, 600], [1100, 958], [760, 958], [600, 600], [400, 600], [1280, 958]]) {
        I.resizeWindow(width, height);
        I.waitForFunction(() => !CKEDITOR.instances.data.wjToolbarOverflow.frame, [], 5);
        const layout = await I.executeScript(() => {
            const controller = CKEDITOR.instances.data.wjToolbarOverflow;
            const controls = [...controller.row.children, controller.selector, controller.button]
                .filter(element => element.getClientRects().length);
            return {
                contentTop: document.querySelector('#cke_data .cke_wysiwyg_frame').getBoundingClientRect().top,
                toolbarBottom: controller.top.getBoundingClientRect().bottom,
                controlsBottom: Math.max(...controls.map(element => element.getBoundingClientRect().bottom))
            };
        });
        I.assertTrue(layout.toolbarBottom >= layout.controlsBottom, `Toolbar background must contain its controls at ${width}x${height}`);
        I.assertTrue(layout.contentTop >= layout.toolbarBottom, `Page content must start below the toolbar at ${width}x${height}`);
        if (width === 1303 && height === 752) I.saveScreenshot('editor-toolbar-overlap-after.png');
    }

    I.assertEqual(await I.executeScript(() => CKEDITOR.instances.data.getData()), original, 'Responsive layout must leave page HTML unchanged');
    DTE.cancel();
});

Scenario('Classic toolbar: keyboard tooltips preserve command shortcuts and the Styles summary', async ({ I, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=21');
    DTE.waitForEditor();
    const bold = '.wj-cke-toolbar .cke_button__bold';
    I.waitForVisible(bold);
    const title = await I.grabAttributeFrom(bold, 'title');
    const description = await I.grabAttributeFrom(bold, 'aria-describedby');
    I.executeScript(selector => document.querySelector(selector).focus(), bold);
    I.waitForText(title, 5, '.wj-cke-toolbar-tooltip.show .tooltip-inner');
    I.pressKey('Escape');
    I.waitForFunction(([selector, id]) => document.querySelector(selector).getAttribute('aria-describedby') === id, [bold, description], 5);

    const styles = '.wj-cke-toolbar .cke_button__wjstyles';
    I.executeScript(selector => document.querySelector(selector).focus(), styles);
    const summary = await I.grabTextFrom('.cke_button__wjstyles_label');
    I.waitForText(summary, 5, '.wj-cke-toolbar-tooltip.show .tooltip-inner');
    I.dontSeeElement('.wj-styles-summary');
    I.click(styles);
    I.waitForVisible('.wj-styles');
    I.pressKey('Escape');
    I.waitForInvisible('.wj-styles');
    I.waitForInvisible('.wj-cke-toolbar-tooltip.show');
    I.assertTrue(await I.executeScript(selector => document.activeElement === document.querySelector(selector), styles), 'Closing Styles must return focus to its button');
    DTE.cancel();
});

Scenario('Classic integration: administration resizing keeps all commands reachable', async ({ I, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=21');
    DTE.waitForLoader();
    I.waitForVisible('.cke_wysiwyg_frame', 20);
    I.waitForVisible('.wj-cke-toolbar', 10);
    I.assertTrue(await I.executeScript(() => Array.from(document.scripts).some(script => {
        if (!script.src) return false;
        const url = new URL(script.src);
        return url.pathname.endsWith('/ckeditor/dist/ckeditor.js') && url.searchParams.has('time');
    })), 'The editor must request the installed CKEditor bundle with its file timestamp');
    // CKEditor may append its serializer's final newline after the first focus.
    const original = await I.executeScript(() => CKEDITOR.instances.data.getData().replace(/\r?\n$/, ''));
    for (const width of [760, 600, 400]) {
        I.resizeWindow(width, 958);
        I.waitForVisible('.wj-cke-toolbar--wrap', 10);
        I.dontSeeElement('.wj-cke-toolbar__more');
        I.assertTrue(await I.executeScript(() => {
            const { toolbox, row, groups, selector } = CKEDITOR.instances.data.wjToolbarOverflow;
            const bounds = toolbox.getBoundingClientRect();
            const corner = selector.getBoundingClientRect();
            return groups.every(({ element }, index) => {
                const box = element.getBoundingClientRect();
                return row.children[index] === element && box.width > 0 &&
                    box.left >= bounds.left && box.right <= bounds.right + 1 &&
                    box.bottom <= bounds.bottom && (box.right <= corner.left || box.top >= corner.bottom);
            });
        }), 'All groups must stay directly accessible around the mode selector');
    }
    I.click('.wj-cke-toolbar .cke_button__wjstyles:visible');
    I.waitForVisible('.wj-styles');
    I.pressKey('Escape');
    I.waitForInvisible('.wj-styles');
    I.resizeWindow(1280, 958);
    I.waitForInvisible('.wj-cke-toolbar__more', 10);
    I.assertEqual(await I.executeScript(() => CKEDITOR.instances.data.getData().replace(/\r?\n$/, '')), original, 'Resizing and opening Styles must preserve the page HTML');
    DTE.cancel();
    I.dontSeeElement('.wj-cke-overflow');
});

for (const restore of ['close', 'minimize']) {
    Scenario(`PageBuilder preview: desktop width recovers after dialog ${restore}`, async ({ I, DTE }) => {
        I.resizeWindow(1303, 958);
        I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
        DTE.waitForEditor();
        DTE.waitForCkeditor();
        I.waitForVisible('#DTE_Field_data-pageBuilderIframe', 20);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.waitForVisible('.wj-cke-toolbar', 20);
        I.click("a[href*=\"pbSetWindowSize('tablet')\"]");
        I.switchTo();
        I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').clientWidth === 991, [], 5);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.click(locate('[contenteditable="true"] h3').first());
        I.click('.cke_button__link:visible');
        I.waitForVisible('.cke_dialog');
        I.dontSeeElement('.cke_dialog_maximized');
        I.click('.cke_dialog_maximize_button');
        I.switchTo();
        I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').clientWidth === window.innerWidth, [], 5);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        if (restore === 'minimize') I.click('.cke_dialog_minimize_button');
        I.click('.cke_dialog_ui_button_cancel');
        I.waitForInvisible('.cke_dialog');
        I.switchTo();
        I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').clientWidth === 991, [], 5);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.click("a[href*=\"pbSetWindowSize('phone')\"]");
        I.switchTo();
        I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').clientWidth === 576, [], 5);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.click("a[href*=\"pbSetWindowSize('desktop')\"]");
        I.switchTo();
        I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').clientWidth > 1000, [], 5);
        I.saveScreenshot(`wj-pb-width-after-dialog-${restore}.png`);
    });
}

for (const [command, close] of [['image', 'cancel'], ['link', 'close'], ['components', 'Escape'], ['link', 'ok']]) {
    Scenario(`PageBuilder preview: oversized ${command} dialog restores mobile preview after ${close}`, async ({ I, DTE }) => {
        I.resizeWindow(1303, 958);
        I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
        DTE.waitForEditor();
        DTE.waitForCkeditor();
        I.waitForVisible('#DTE_Field_data-pageBuilderIframe', 20);
        I.switchTo('#DTE_Field_data-pageBuilderIframe');
        I.waitForVisible('.wj-cke-toolbar', 20);
        I.click("a[href*=\"pbSetWindowSize('phone')\"]");
        I.click(locate('[contenteditable="true"] h3').withText('intranetové riešenie'));
        const original = await I.executeScript(() => {
            const editor = CKEDITOR.currentInstance;
            const range = editor.createRange();
            range.selectNodeContents(editor.editable().findOne('h3'));
            editor.getSelection().selectRanges([range]);
            window.scrollTo({top: 200, behavior: 'instant'});
            return {html: editor.getData(), text: editor.getSelection().getSelectedText(), scroll: window.scrollY};
        });
        for (let attempt = 0; attempt < 2; attempt++) {
            I.click(`.wj-cke-toolbar__groups .cke_button__${command}:visible`);
            I.waitForVisible('.cke_dialog_maximized', 10);
            if (command === 'image') I.waitForVisible('.cke_dialog_tabs a[title="Informácie o obrázku"]', 5);
            I.dontSeeElement('.cke_dialog_minimize_button');
            I.dontSeeElement('.wj-cke-overflow');
            I.assertTrue(await I.executeScript(() => {
                const dialog = document.querySelector('.cke_dialog_maximized').getBoundingClientRect();
                return window.frameElement.clientWidth === window.top.innerWidth && dialog.left >= 0 &&
                    dialog.right <= innerWidth && dialog.top >= 0 && dialog.bottom <= innerHeight;
            }), 'The complete dialog, including its actions, must fit the expanded preview');
            if (attempt === 0) I.saveScreenshot(`wj-pb-dialog-auto-${command}-${close}.png`);
            if (close === 'ok') {
                I.switchTo('#wjLinkIframe');
                I.waitForVisible('#txtUrl', 10);
                I.fillField('#txtUrl', '/autotest-dialog-width');
                I.switchTo();
                I.switchTo('#DTE_Field_data-pageBuilderIframe');
                I.click('.cke_dialog_ui_button_ok');
            } else if (close === 'Escape') {
                I.pressKey('Escape');
            } else {
                I.click(close === 'cancel' ? '.cke_dialog_ui_button_cancel' : '.cke_dialog_close_button');
            }
            I.waitForInvisible('.cke_dialog', 10);
            I.switchTo();
            I.waitForFunction(scroll => {
                const frame = document.querySelector('#DTE_Field_data-pageBuilderIframe');
                return frame.clientWidth === 576 && Math.abs(frame.contentWindow.scrollY - scroll) <= 1;
            }, [original.scroll], 5);
            I.switchTo('#DTE_Field_data-pageBuilderIframe');
            if (close === 'ok') {
                I.assertEqual(await I.executeScript(() => CKEDITOR.currentInstance.editable().findOne('a[href="/autotest-dialog-width"]').getText()), original.text, 'The link must wrap the original selection');
                I.executeScript(() => CKEDITOR.currentInstance.execCommand('undo'));
            }
            I.assertEqual(await I.executeScript(() => CKEDITOR.currentInstance.getData()), original.html, 'Opening and closing a dialog must preserve page content');
        }
        I.click("a[href*=\"pbSetWindowSize('desktop')\"]");
        I.switchTo();
        I.waitForFunction(() => document.querySelector('#DTE_Field_data-pageBuilderIframe').clientWidth > 1000, [], 5);
        if (command === 'image') {
            I.switchTo('#DTE_Field_data-pageBuilderIframe');
            I.click('.cke_button__image:visible');
            I.waitForVisible('.cke_dialog');
            I.dontSeeElement('.cke_dialog_maximized');
            I.saveScreenshot('wj-pb-dialog-desktop-image.png');
            I.click('.cke_dialog_ui_button_cancel');
            I.switchTo();
        }
        DTE.cancel();
    });
}
