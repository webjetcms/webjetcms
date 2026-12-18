Feature('apps.spring-app.common-settings');

Before(({ I, login }) => {
    login('admin');
});

Scenario('Hiding/showing CommonSetting tab in Spring based application', ({I, DTE, Document}) => {

    I.say("Check that CommonSettings tab is visible for Spring based application Demo komponenta");
    checkCommonSettingsTab(I, DTE, "Demo komponenta", "#demo-komponenta", true);

    I.say("Check that CommonSettings tab is MOT visible for Spring based application Kontakty");
    checkCommonSettingsTab(I, DTE, "Kontakty", "#apps-contact-title", false);
});

function checkCommonSettingsTab(I, DTE, searchText, appId, shouldBeVisible) {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=79733");
    DTE.waitForEditor();

    I.clickCss("#pills-dt-datatableInit-content-tab");
    I.waitForElement("a.cke_button__components", 10);
    I.clickCss("a.cke_button__components");

    //1. iframe
    I.waitForElement("div.cke_dialog_body > table.cke_dialog_contents > tbody > tr > td.cke_dialog_contents_body > div > table > tbody > tr > td > iframe", 5);
    I.switchTo("div.cke_dialog_body > table.cke_dialog_contents > tbody > tr > td.cke_dialog_contents_body > div > table > tbody > tr > td > iframe");

    //2. iframe
    I.switchTo("iframe#editorComponent");

    I.seeElement("input#search");
    I.fillField("input#search", searchText);
    I.seeElement(appId);
    I.clickCss(appId);

    I.clickCss("body > div > div.store > div.promo > div > div.content.app-info > div > div > div.app-buy > a");
    I.waitForElement("#component-datatable_modal", 10);

    if(shouldBeVisible) {
        I.seeElement("#pills-dt-component-datatable-commonSettings-tab");
        I.clickCss("#pills-dt-component-datatable-commonSettings-tab");

    } else {
        I.dontSeeElement("#pills-dt-component-datatable-commonSettings-tab");
    }

    I.switchTo();
}

Scenario('Hiding/showing spring based app based on device', ({I}) => {
    I.say("Check PC version");
    I.amOnPage("/apps/podmienene-zobrazenie/?forceBrowserDetector=pc");
    I.waitForElement(locate("h1").withText("Podmienene zobrazenie"));
    I.seeElement( locate("span").withText("Verzia pre PC") );
    I.dontSeeElement( locate("span").withText("Verzia pre Tablet a Telefon") );

    I.say("Check phone/table version as TABLET");
    I.amOnPage("/apps/podmienene-zobrazenie/?forceBrowserDetector=tablet");
    I.waitForElement(locate("h1").withText("Podmienene zobrazenie"));
    I.dontSeeElement( locate("span").withText("Verzia pre PC") );
    I.seeElement( locate("span").withText("Verzia pre Tablet a Telefon") );

    I.say("Check phone/table version as PHONE");
    I.amOnPage("/apps/podmienene-zobrazenie/?forceBrowserDetector=tablet");
    I.waitForElement(locate("h1").withText("Podmienene zobrazenie"));
    I.dontSeeElement( locate("span").withText("Verzia pre PC") );
    I.seeElement( locate("span").withText("Verzia pre Tablet a Telefon") );

    //reset back to PC version
    I.amOnPage("/apps/podmienene-zobrazenie/?forceBrowserDetector=pc");
});

Scenario("Device type checkbox save", ({I, DTE, Document}) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=80009");
    DTE.waitForEditor();

    I.waitForElement(".cke_wysiwyg_frame.cke_reset", 10);
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.waitForElement("iframe.wj_component", 10);
    I.switchTo("iframe.wj_component");
    I.waitForText("Demo component view, params", 10);
    I.dontSee("Zobrazenie na zariadeniach");

    I.switchTo();
    Document.editorComponentOpen();

    I.waitForElement("#pills-dt-component-datatable-commonSettings-tab", 10);
    I.clickCss("#pills-dt-component-datatable-commonSettings-tab");
    I.waitForElement("#pills-dt-component-datatable-commonSettings", 10);
    I.clickCss("label[for=DTE_Field_device_1]")
    I.switchTo();
    I.clickCss("table.cke_dialog table.cke_dialog_contents td.cke_dialog_footer a.cke_dialog_ui_button_ok");
    I.wait(2);

    //
    I.say("Checking device type mode");
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.waitForElement("iframe.wj_component", 10);
    I.switchTo("iframe.wj_component");
    I.waitForText("Zobrazenie na zariadeniach:", 10, ".deviceInfoTitle");
    I.waitForText("Tablet", 10, ".deviceInfoTypes");
    I.switchTo();

    //
    I.say("Unselecting device type");
    Document.editorComponentOpen();

    I.waitForElement("#pills-dt-component-datatable-commonSettings-tab", 10);
    I.clickCss("#pills-dt-component-datatable-commonSettings-tab");
    I.waitForElement("#pills-dt-component-datatable-commonSettings", 10);
    I.clickCss("label[for=DTE_Field_device_1]")
    I.switchTo();
    I.clickCss("table.cke_dialog table.cke_dialog_contents td.cke_dialog_footer a.cke_dialog_ui_button_ok");
    I.wait(2);

    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.waitForElement("iframe.wj_component", 10);
    I.switchTo("iframe.wj_component");
    I.waitForText("Demo component view, params", 10);
    I.dontSee("Zobrazenie na zariadeniach");
    I.switchTo();

    DTE.cancel();
});

Scenario("Cache", async ({I, Document}) => {
    Document.setConfigValue("serverDebugEnableIPs", "127.0.0.1,192.168.,10.,62.65.161.,85.248.107.,195.168.35.4,195.168.35.5,62.168.118.66,62.168.118.90,62.168.118.67,172.17.0.1");
    I.amOnPage("/apps/spring-app/cache-test.html?NO_WJTOOLBAR=true");
    I.waitForElement("p.currentDate", 10);
    var date = await I.grabTextFrom("p.currentDate");

    //
    I.say("Date must be changed after refresh for admin - not cached");
    I.wait(1);
    I.amOnPage("/apps/spring-app/cache-test.html?NO_WJTOOLBAR=true");
    I.waitForElement("p.currentDate", 10);
    I.dontSee(date, "p.currentDate");

    //
    I.logout();
    I.amOnPage("/apps/spring-app/cache-test.html");
    I.waitForElement("p.currentDate", 10);
    var date = await I.grabTextFrom("p.currentDate");

    //
    I.say("Date must be same after refresh - cached");
    I.wait(5);
    I.amOnPage("/apps/spring-app/cache-test.html");
    I.waitForElement("p.currentDate", 10);
    I.seeTextEquals(date, "p.currentDate");

    //
    I.say("Date must be changed after refresh with URL parameter - not cached");

    await I.amOnPageAsync("/apps/spring-app/cache-test.html?_disableCache=true");
    I.waitForElement("p.currentDate", 10);
    I.dontSee(date, "p.currentDate");
});

Scenario("Cache cleanup", async ({I, Document}) => {
    Document.setConfigValue("serverDebugEnableIPs", "");
});

async function checkWrapperSettings(I, DTE, Document, docId, text) {
    I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=" + docId);
    DTE.waitForEditor();

    // Verify no wrapper info initially in preview
    I.waitForElement(".cke_wysiwyg_frame.cke_reset", 10);
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.waitForElement("iframe.wj_component", 10);
    I.switchTo("iframe.wj_component");
    I.waitForText(text, 10);

    I.switchTo();

    //
    I.say("Setting wrapper fields");
    Document.editorComponentOpen();

    I.waitForElement("#pills-dt-component-datatable-commonSettings-tab", 10);
    I.clickCss("#pills-dt-component-datatable-commonSettings-tab");
    I.waitForElement("#pills-dt-component-datatable-commonSettings", 10);

    // Select first wrapperClass checkbox (container)
    await DTE.selectOptionMulti("wrapperClass", ["Odsadenie zhora 3 (mt-3)","Odsadenie zdola 3 (mb-3)"]);
    // Fill wrapper text fields
    I.fillField("#DTE_Field_wrapperId", "autotest-wrapper-id");
    I.fillField("#DTE_Field_wrapperTitle", "autotest-wrapper-title");
    I.fillField("#DTE_Field_wrapperAriaLabel", "autotest-wrapper-aria");

    I.switchTo();
    I.clickCss("table.cke_dialog table.cke_dialog_contents td.cke_dialog_footer a.cke_dialog_ui_button_ok");
    I.wait(2);

    //
    I.say("Checking wrapper CSS class and attributes on iframe element in preview");
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.waitForElement("iframe.wj_component", 10);
    I.seeElement('iframe.wj_component[data-wrapper-id="autotest-wrapper-id"]');
    I.seeElement('iframe.wj_component[title="autotest-wrapper-title"]');
    I.seeElement('iframe.wj_component[aria-label="autotest-wrapper-aria"]');

    //
    I.say("Checking wrapper info block inside preview iframe");
    I.switchTo("iframe.wj_component");
    I.waitForText("Wrapper:", 10);
    I.see("mt-3 mb-3", ".deviceInfoTypes");
    I.see("autotest-wrapper-id", ".deviceInfoTypes");
    I.see("autotest-wrapper-title", ".deviceInfoTypes");
    I.see("autotest-wrapper-aria", ".deviceInfoTypes");
    I.switchTo();

    //
    I.say("previewing page and checking wrapper info there");
    I.switchTo();

    I.clickCss("button.btn-preview");
    I.wait(3);
    I.switchToNextTab();

    I.waitForText(text, 10);
    I.waitForElement("#autotest-wrapper-id", 10);
    I.seeElement("#autotest-wrapper-id.mt-3.mb-3");
    I.seeElement("div[title='autotest-wrapper-title']");
    I.seeElement("div[aria-label='autotest-wrapper-aria']");

    I.switchToPreviousTab();
    I.closeOtherTabs();

    //
    I.say("Verifying wrapper fields persist after editor reopen");
    Document.editorComponentOpen();

    I.waitForElement("#pills-dt-component-datatable-commonSettings-tab", 10);
    I.clickCss("#pills-dt-component-datatable-commonSettings-tab");
    I.waitForElement("#pills-dt-component-datatable-commonSettings", 10);

    I.seeInField("#DTE_Field_wrapperId", "autotest-wrapper-id");
    I.seeInField("#DTE_Field_wrapperTitle", "autotest-wrapper-title");
    I.seeInField("#DTE_Field_wrapperAriaLabel", "autotest-wrapper-aria");

    //
    I.say("Clearing wrapper fields");
    await DTE.selectOptionMulti("wrapperClass", []);
    I.fillField("#DTE_Field_wrapperId", "");
    I.fillField("#DTE_Field_wrapperTitle", "");
    I.fillField("#DTE_Field_wrapperAriaLabel", "");

    I.switchTo();
    I.clickCss("table.cke_dialog table.cke_dialog_contents td.cke_dialog_footer a.cke_dialog_ui_button_ok");
    I.wait(2);

    // Verify wrapper info is gone
    I.switchTo('.cke_wysiwyg_frame.cke_reset');
    I.waitForElement("iframe.wj_component", 10);
    I.switchTo("iframe.wj_component");
    I.waitForText(text, 10);
    I.dontSee("Wrapper:");
    I.switchTo();

    DTE.cancel();
}

Scenario("Wrapper container settings save", async ({I, DTE, Document}) => {
    I.say("Checking wrapper settings for JSP app - gallery");
    await checkWrapperSettings(I, DTE, Document, 45926, "Tesla Supercharger");

    I.say("Checking wrapper settings for Spring app - DemoComponent");
    await checkWrapperSettings(I, DTE, Document, 80009, "Demo component view, params");

    I.say("Checking wrapper settings for Thymeleaf app - TimeBookApp");
    await checkWrapperSettings(I, DTE, Document, 95273, "Dátum rezervácie");
});

