Feature('webpages.appstore');

var randomNumber, stringField, cookieTitle;

Before(({ I, login }) => {
    login('admin');
    if (typeof randomNumber=="undefined") {
        randomNumber = I.getRandomText();
        stringField = "stringField-autotest-"+randomNumber+", auto, \"test\", pokus\"";
        cookieTitle = "Používanie cookies autotest-"+randomNumber;
    }
});

function testDemoComponent(I, Apps, testAllFields=false) {
    //nastav hodnotu
    I.fillField("#DTE_Field_stringField", stringField);

    if (testAllFields) {
        I.fillField("#DTE_Field_primitiveIntegerField", 20);

        I.clickCss("#pills-dt-component-datatable-advanced-tab");
        I.fillField("#DTE_Field_date", "15.2.2023 12:57:56");
        I.pressKey("Escape");
    }

    I.clickCss("#pills-dt-component-datatable-json-tab");
    I.clickCss("#editorAppDTE_Field_groupDetails button.btn-webjet-jstree-item-edit");
    I.waitForElement("div.jsTree-wrapper");
    I.click("Test stavov");

    I.switchTo();
    I.clickCss("a.cke_dialog_ui_button_ok");
    I.wait(6);

    //over zobrazenie v nahlade
    I.switchTo();
    I.wait(2);
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.wait(2);
    I.waitForElement("iframe.wj_component", 10);
    I.switchTo("iframe.wj_component");
    I.wait(2);
    I.see("stringField: "+stringField);
    I.see("groupDetails: /Test stavov, ID =");

    if (testAllFields) {
        I.see("primitiveBooleanField: false");
        I.see("primitiveIntegerField: 20");
        I.see("date: 15.02.2023 12:57:56");
    }

    Apps.openAppEditor();
    I.seeInField("#DTE_Field_stringField", stringField);
}

Scenario('Recommend the standard form once in the Discover catalog', async ({ I }) => {
    I.amOnPage('/admin/appstore/appstore.jsp');
    I.waitForVisible('.see-all');
    const configured = (await I.grabAttributeFrom('.catalog', 'data-discover-apps')).split(',');
    const suggestions = await I.grabAttributeFromAll('.menu-app', 'data-item-key');
    I.assertTrue(configured.includes('cmp_form') && !configured.includes('formsimple'));
    I.assertEqual(suggestions.length, 6);
    I.assertDeepEqual(suggestions, configured.filter(key => suggestions.includes(key)));
    const discover = await I.grabAttributeFromAll('.catalog-content .app-choice', 'aria-controls');
    I.assertEqual(new Set(discover).size, discover.length, 'Featured apps must not repeat in the suggestions');
    const simpleForm = '.menu-app[data-item-key="formsimple"]';
    I.dontSeeElement(simpleForm);

    I.fillField('#search', 'formular');
    I.seeElement(simpleForm);
    I.clickCss('.nav-choice[data-view="all"]');
    I.seeElement(simpleForm);
    // Both a featured card and a suggested row point to the same application detail.
    const form = await I.grabAttributeFrom('.menu-app[data-item-key="cmp_form"]', 'aria-controls');
    I.assertTrue(discover.includes(form), 'Discover must offer the standard form');
});

Scenario('Show a single-line description in catalog rows and keep the featured caption', async ({ I }) => {
    I.resizeWindow(720, 600);
    I.amOnPage('/admin/appstore/appstore.jsp');
    I.clickCss('.nav-choice[data-view="all"]');
    const news = '.menu-app[data-item-key="cmp_news"]';
    const summary = await I.executeScript(selector => {
        const subtitle = document.querySelector(selector + ' .subtitle');
        const style = getComputedStyle(subtitle);
        return {
            text: subtitle.textContent.trim(),
            plain: subtitle.childElementCount === 0,
            clipped: subtitle.clientWidth > 0 && subtitle.scrollWidth > subtitle.clientWidth,
            singleLine: style.whiteSpace === 'nowrap' && style.overflowX === 'hidden' && style.textOverflow === 'ellipsis'
        };
    }, news);
    I.assertTrue(summary.plain && summary.singleLine && summary.clipped, 'The long description must visibly overflow a single line with an ellipsis');
    I.clickCss(news);
    const description = await I.grabTextFrom('.app:visible .description');
    I.assertTrue(description.trim().startsWith(summary.text) && summary.text.length < description.trim().length, 'Preview just the opening sentence, leaving the full description in the detail');
    I.clickCss('.app:visible .button-back');
    I.clickCss('.nav-choice[data-view="content"]');
    const caption = await I.grabTextFrom('#promo-components-news-title .poster-caption');
    I.assertTrue(caption.trim().length > 0 && caption.trim() !== summary.text, 'The featured card keeps its own caption');
});

const dialogHelp = '.cke_dialog_help_button';

async function checkApplicationHelp(I, selector, path) {
    I.waitForVisible(selector, 10);
    I.seeAttributesOnElements(selector, { 'data-help-link': path });
    // Capture the real help window destination without contacting the documentation server.
    const opened = await I.executeScript((selector, frameSelector) => {
        const admin = window.top;
        const open = admin.open;
        let destination;
        try {
            admin.open = (...args) => { destination = args; };
            // In an iframe CodeceptJS passes the frame root before the selector.
            document.querySelector(frameSelector ?? selector).click();
            return { destination, origin: admin.adminHelpContext.documentationBaseUrl };
        } finally {
            admin.open = open;
        }
    }, selector);
    I.assertDeepEqual(opened.destination, [opened.origin + '/latest/sk' + path, '_blank', 'noopener']);
}

Scenario('Open the application guide from Page Builder without leaving the detail', async ({ I, DTE, Document, Apps }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    I.waitForVisible('#DTE_Field_data-pageBuilderIframe', 20);
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.waitForVisible('.wj-cke-toolbar', 20);
    I.click(locate('[contenteditable="true"] h3').first());
    Apps.openAppPicker();
    Apps.openAppDetail('.menu-app[data-item-key="cmp_news"]', 'Novinky');
    const help = '.app:visible .description + button[data-help-link]';
    I.see('Viac informácií', help);
    await checkApplicationHelp(I, '.app-components-news-title button[data-help-link]', '/redactor/apps/news/README');
    I.see('Novinky', '.app:visible h2');
    Apps.addAppToPage();
    DTE.waitForEditor('component-datatable');
    I.switchTo();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.seeElement(dialogHelp + ':visible + .cke_dialog_maximize_button');
    I.seeAttributesOnElements(dialogHelp, { 'aria-label': 'Pomocník' });
    await checkApplicationHelp(I, dialogHelp, '/redactor/apps/news/README');
    I.seeElement('.cke_dialog_container:visible');
    I.clickCss('.cke_dialog_container:visible .cke_dialog_ui_button_cancel');
    I.switchTo();
    DTE.cancel();
});

Scenario('Refresh the dialog guide when switching between existing, JSP and undocumented apps', async ({ I, DTE, Apps }) => {
    Apps.openAppEditor(25210);
    I.switchTo();
    await checkApplicationHelp(I, dialogHelp, '/redactor/apps/app-cookiebar/README');
    Apps.cancel();

    Apps.openAppPicker();
    Apps.openAppDetail('.menu-app[data-item-key="cmp_basket"]');
    Apps.addAppToPage();
    I.switchTo();
    await checkApplicationHelp(I, dialogHelp, '/redactor/apps/basket/README');
    Apps.cancel();

    Apps.openAppPicker();
    Apps.openAppDetail('#demo-komponenta', 'Demo komponenta');
    Apps.addAppToPage();
    DTE.waitForEditor('component-datatable');
    I.switchTo();
    I.dontSeeElement(dialogHelp);
    Apps.cancel();
    DTE.cancel();
});

Scenario('Show documentation for JSP apps and omit it for apps without a guide', ({ I }) => {
    I.amOnPage('/admin/appstore/appstore.jsp');
    I.waitForVisible('.see-all');
    I.seeElementInDOM('.app-components-basket-title button[data-help-link="/redactor/apps/basket/README"]');
    I.seeElementInDOM('.app-demo-komponenta .description');
    I.dontSeeElementInDOM('.app-demo-komponenta button[data-help-link]');
});

Scenario('Search the application catalog and return from details with the keyboard', ({ I }) => {
    I.amOnPage('/admin/appstore/appstore.jsp');
    I.fillField('#search', 'FOTOGALERIA');
    I.see('Fotogaléria', '.menu-app:not([hidden])');
    I.dontSee('Demo komponenta', '.menuBox');
    I.dontSeeElement('.promoBox');

    I.pressKey('Tab');
    I.seeElement('.clear-search:focus');
    I.pressKey('Tab');
    I.seeElement('.menu-app:focus');
    I.pressKey('Enter');
    I.seeElement('.button-back:focus');
    I.pressKey('Enter');
    I.seeElement('.menu-app:focus');
    I.seeInField('#search', 'FOTOGALERIA');

    I.fillField('#search', '[autotest]');
    I.seeElement('.empty-results');
    I.see('0', '.result-count');
    I.dontSeeElement('.menu-app');
    I.clickCss('.clear-search');
    I.seeElement('#search:focus');
    I.seeElement('.promoBox');
    I.seeElement('.nav-choice[data-view="discover"][aria-current="true"]');
});

async function checkFeaturedDetail(I, card) {
    const href = await I.grabAttributeFrom(card + ' .buy', 'href');
    I.clickCss(card + ' .app-choice');
    I.seeAttributesOnElements('.app:visible .app-buy .buy', { href });
    I.clickCss('.app:visible .button-back');
    I.seeElement(card + ' .app-choice:focus');
}

Scenario('Browse overlapping categories and search the whole catalog', async ({ I }) => {
    I.amOnPage('/admin/appstore/appstore.jsp');
    I.clickCss('.nav-choice[data-view="media"]');
    I.seeNumberOfElements('.promoApp', 2);
    I.see('Fotogaléria', '.promoApp:first-child .title');
    I.see('Video', '.promoApp:last-child .title');
    I.see('OBRÁZKY A VIDEO', '.promoApp:first-child .poster-tag');
    await checkFeaturedDetail(I, '#promo-components-gallery-title');
    I.dontSeeElement('#components-map-title');
    I.fillField('#search', 'a');
    I.dontSeeElement('.promoBox');
    I.seeElement('#components-gallery-title');
    I.seeElement('#components-map-title');
    I.clickCss('.clear-search');
    I.seeElement('.nav-choice[data-view="media"][aria-current="true"]');
    I.seeElement('#promo-components-gallery-title');
    I.dontSeeElement('#components-gallery-title');
    I.dontSeeElement('#components-map-title');

    I.clickCss('.nav-choice[data-view="content"]');
    I.clickCss('#components-gallery-title');
    I.see('Fotogaléria', '.app:visible h2');
    I.clickCss('.app:visible .button-back');
    I.seeElement('#components-gallery-title:focus');
    I.clickCss('.nav-choice[data-view="contact"]');
    I.seeNumberOfElements('.promoApp', 1);
    I.see('Mapa', '.promoApp .title');
    I.clickCss('.nav-choice[data-view="all"]');
    I.dontSeeElement('.promoBox');
    I.seeNumberOfElements('#components-gallery-title', 1);
    I.seeElement('#components-map-title');
    I.seeElement('.menu-app[data-item-key="menuBanner"][data-categories~="marketing"]');
    I.seeElement('.menu-app[data-item-key="cmp_calendar:news"][data-categories~="content"]');
    I.dontSeeElement('.menu-app[data-item-key="cmp_calendar"][data-categories~="content"]');
});

Scenario('Interrupt catalog motion and return to the same scrolled row', async ({ I }) => {
    I.resizeWindow(960, 560);
    // CodeceptJS has no built-in command for the reduced motion media preference.
    const setMotion = reducedMotion => I.usePlaywrightTo('set the motion preference', async ({ page }) => page.emulateMedia({ reducedMotion }));
    try {
        for (const preference of ['no-preference', 'reduce']) {
            await setMotion(preference);
            I.amOnPage('/admin/appstore/appstore.jsp');
            I.waitForVisible('.promoBox');
            // Dispatch the whole sequence in one task so each click interrupts the previous transition.
            const state = await I.executeScript(() => {
                const content = document.querySelector('.catalog-content');
                for (const view of ['media', 'contact', 'all']) {
                    document.querySelector(`.nav-choice[data-view="${view}"]`).click();
                }
                const categoryMotion = content.getAnimations({ subtree: true }).length > 0;
                const row = document.querySelector('#components-map-title');
                row.scrollIntoView({ block: 'center', behavior: 'instant' });
                const scrollTop = content.scrollTop;
                row.click();
                const flightOnOpen = document.querySelector('.app-flight') !== null;
                const detail = document.getElementById(row.getAttribute('aria-controls'));
                const detailMotion = detail.getAnimations({ subtree: true }).length > 0;
                const back = detail.querySelector('.button-back');
                const focused = document.activeElement === back;
                back.click();
                const flightOnReturn = document.querySelector('.app-flight') !== null;
                return { categoryMotion, detailMotion, flightOnOpen, flightOnReturn, focused, scrollTop };
            });
            I.assertEqual(state.categoryMotion, preference === 'no-preference');
            I.assertEqual(state.detailMotion, preference === 'no-preference');
            I.assertEqual(state.flightOnOpen, false, 'Opening a list row must leave its icon in place');
            I.assertEqual(state.flightOnReturn, false, 'Returning to a list row must leave its icon in place');
            I.assertTrue(state.focused);
            I.assertTrue(state.scrollTop > 0);
            I.seeElement('.nav-choice[data-view="all"][aria-current="true"]');
            I.seeElement('#components-map-title:focus');
            I.assertEqual(await I.executeScript(() => document.querySelector('.catalog-content').scrollTop), state.scrollTop);
        }
    } finally {
        await setMotion(null);
    }
});

Scenario('Choose a category in a narrow app insert dialog', ({ I }) => {
    I.resizeWindow(425, 700);
    I.amOnPage('/admin/appstore/appstore.jsp');
    I.seeElement('.mobile-view');
    I.dontSeeElement('.rail');
    I.selectOption('.mobile-view', 'Podujatia');
    I.seeElement('#promo-components-calendar-title');
    I.clickCss('#components-map-title');
    I.clickCss('.app:visible .button-back');
    I.seeElementInDOM('.mobile-view option[value="events"]:checked');
    I.seeElement('#components-map-title:focus');
    I.fillField('#search', 'Video');
    I.seeElementInDOM('.mobile-view option[disabled]:checked');
    I.selectOption('.mobile-view', 'Podujatia');
    I.seeElementInDOM('.mobile-view option[value="events"]:checked');
    I.seeElement('#promo-components-calendar-title');
});

Scenario('Open gallery settings directly from a featured card', ({ I, DT, DTE, Apps }) => {
    openAppstore(I, DT, DTE, Apps);
    I.clickCss('.nav-choice[data-view="media"]');
    I.clickCss('#promo-components-gallery-title a.buy');
    DTE.waitForEditor('component-datatable');
    I.seeElement('#editorAppDTE_Field_dir input');
    Apps.cancel();
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.dontSeeElement('iframe.wj_component');
    I.switchTo();
    DTE.cancel();
});

Scenario('spring - zoznam aplikacii', async ({ I, DT, DTE, Apps }) => {

    I.amOnPage("/admin/v9/webpages/web-pages-list/?groupid=15257");
    I.click(DT.btn.add_button);
    DTE.waitForEditor();
    I.waitForElement("#pills-dt-datatableInit-basic-tab.active", 10);
    I.clickCss("#pills-dt-datatableInit-content-tab");

    I.wait(6);

    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.forceClick("#WebJETEditorBody p");
    I.switchTo();

    Apps.openAppPicker();

    await checkFeaturedDetail(I, '.promoApp:first-child');
    I.clickCss('.nav-choice[data-view="all"]');
    I.see("Demo komponenta", ".menu-app");

    // The demo component supplies its short description directly in @WebjetAppStore.
    const [demoDescription] = await I.grabTextFromAll("#demo-komponenta .subtitle");
    I.assertTrue(demoDescription.trim().length > 0);
    I.clickCss("#demo-komponenta");
    I.waitForText(demoDescription, 5, ".app:visible .description");

    Apps.addAppToPage();
    DTE.waitForEditor("component-datatable");
    testDemoComponent(I, Apps, true);
});

Scenario('spring - nastavenie parametra', ({ I, DTE, Apps }) => {
    Apps.openAppEditor(27030);
    testDemoComponent(I, Apps);

    //zrus okno a uloz stranku
    I.switchTo();
    I.clickCss("a.cke_dialog_ui_button_cancel");
    I.wait(2);

    //check params inside editor
    I.switchTo();
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.switchTo('iframe.wj_component');

    I.see("Demo component view, params:");
    I.see("stringField: " + stringField);

    I.switchTo();

    //check param in HTML view
    Apps.switchEditor('html');
    I.see('stringField=&quot;' + stringField.replace(/"/g, '\\\&quot;') + '&quot;,');
    Apps.switchEditor();

    DTE.save();

    I.amOnPage("/apps/spring-app/");
    I.see("stringField: "+stringField);
});

function testCookieComponent(I, DTE, Apps) {

    //nastav hodnotu
    I.wait(2);
    DTE.fillField("cookie_title", cookieTitle);

    I.switchTo();
    I.clickCss("a.cke_dialog_ui_button_ok");
    I.wait(6);

    //over zobrazenie v nahlade
    I.switchTo();
    I.wait(2);
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.wait(2);
    I.switchTo("iframe.wj_component");
    I.wait(2);
    I.see(cookieTitle);

    Apps.openAppEditor();
    DTE.seeInField("cookie_title", cookieTitle);

}

Scenario('jsp - zoznam aplikacii', ({ I, DTE, Apps }) => {

    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=17321");
    DTE.waitForEditor();
    I.wait(6);

    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.forceClick("#WebJETEditorBody p");
    I.switchTo();

    Apps.openAppPicker();
    I.seeElement(".promoApp .buy");
    I.fillField("#search", "Cookie");
    I.dontSeeElement(".promoApp");
    I.clickCss("#components-app-cookiebar-title");
    I.see("panel súhlasu s cookies");
    I.see("Vložiť do stránky", ".app:visible .buy");

    Apps.addAppToPage();
    DTE.waitForEditor("component-datatable");
    testCookieComponent(I, DTE, Apps);
});

Scenario('jsp - cookies lista nastavenie parametra', ({ I, DTE, Apps }) => {
    Apps.openAppEditor(25210);
    testCookieComponent(I, DTE, Apps);

    //zrus okno a uloz stranku
    I.switchTo();
    I.clickCss("a.cke_dialog_ui_button_cancel");
    I.wait(2);

    DTE.save();

    I.amOnPage("/apps/cookies-lista/");
    I.see(cookieTitle);

    //vrat do povodneho stavu

});

Scenario('reset text', ({ I, DTE, Document }) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=25210");
    DTE.waitForEditor();
    I.wait(3);

    Document.editorComponentOpen();
    I.fillField("#DTE_Field_cookie_title", "Používanie cookies");
    I.fillField("#DTE_Field_cookie_text", "");
    Document.editorComponentOk();

    //zrus okno a uloz stranku
    I.switchTo();
    DTE.save();
});

Scenario('Should not cache SK gallery images after logout and language switch to CZ for annotated applications', ({ I, DT, DTE, Apps }) => {
    openAppstore(I, DT, DTE, Apps);

    I.seeElementInDOM('.app-components-app-cookiebar-title img[src="/components/app-cookiebar/screenshot-1.jpg"]');
    I.seeElementInDOM('.app-components-app-cookiebar-title img[src="/components/app-cookiebar/screenshot-2.jpg"]');
    I.seeElementInDOM('.app-demo-komponenta img[src="/components/app-cookiebar/screenshot-2.jpg"]');

    I.switchTo();
    I.clickCss('.cke_dialog_ui_button_cancel');
    DTE.cancel("datatableInit");
    I.relogin("admin", true, true, "cs");

    openAppstore(I, DT, DTE, Apps);

    I.seeElementInDOM('.app-components-app-cookiebar-title img[src="/components/app-cookiebar/screenshot-1-cs.jpg"]');
    I.seeElementInDOM('.app-components-app-cookiebar-title img[src="/components/app-cookiebar/screenshot-2-cs.jpg"]');
    I.seeElementInDOM('.app-demo-komponenta img[src="/components/app-cookiebar/screenshot-2-cs.jpg"]');
});

Scenario('logout cs language', ({ I }) => {
    I.switchTo();
    //logout to switch back to SK language
    I.logout();
});

function openAppstore(I, DT, DTE, Apps){
    I.amOnPage('/admin/v9/webpages/web-pages-list/');
    I.click(DT.btn.add_button);
    DTE.waitForEditor();
    DTE.waitForCkeditor();

    I.clickCss('#pills-dt-datatableInit-content-tab');
    Apps.openAppPicker();
}
