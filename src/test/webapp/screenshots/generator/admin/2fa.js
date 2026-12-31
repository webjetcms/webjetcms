Feature('admin.2fa');

const { confirmEnrollment } = require('../../../pages/TwoFactor');

var randomLogin;
const passwordRequirementsErr_nonAdmin = 'Vaše heslo nespĺňa bezpečnostné nastavenia aplikácie';

Scenario('2fa_part_4 - enrollment form', async ({ I, Document }) => {
    I.relogin('admin');
    I.amOnPage('/admin/2factorauth.jsp');
    I.waitForEnabled('#gauthCheckbox', 10);

    // Keep the published QR code independent of any account or enrollment key.
    await I.usePlaywrightTo('show a documentation example', async ({ page }) => {
        await page.route('**/admin/users/2factorauthNew*', route => route.fulfill({
            json: { secret: 'DEMO-DEMO-DEMO-DEMO', url: 'https://docs.webjetcms.sk/' }
        }), { times: 1 });
    });
    I.clickCss('#gauthCheckbox');
    I.waitForText('DEMO-DEMO-DEMO-DEMO', 10, '#secret');
    I.waitForVisible('#qrImage img[alt="Scan me!"]', 10);
    I.waitForVisible('#newCode', 10);
    Document.screenshot("/redactor/admin/2fa_part_4.png", 1280, 660);
    I.logout();
});

Scenario('Testovanie dvojfaktorovej autentifikacie', async ({ I, DT, DTE, Document }) =>{
    I.say('Prihlasenie sa ako admin');
    I.relogin('admin');
    I.amOnPage('/admin/v9/users/user-list/');

    I.say('Vytvorenie noveho testovacieho pouzivatela');
    DT.filterEquals('login', 'testerga');
    I.waitForVisible('#datatableInit tbody tr:only-child td.dt-select-td', 10);
    I.see("Google Authenticate", "div.dt-scroll-body td.required");
    I.clickCss("td.dt-select-td:first-child");
    I.clickCss('button.btn-duplicate');
    DTE.waitForEditor();
    randomLogin = 'autotest-2fa-' + I.getRandomText();
    I.fillField('#DTE_Field_editorFields-login', randomLogin);
    I.fillField('#DTE_Field_password', secret(I.getDefaultPassword()));
    DTE.save();

    I.say('Prihlasenie sa do nového účtu');
    I.relogin(randomLogin, true, false);
    I.dontSee(passwordRequirementsErr_nonAdmin);

    I.waitForElement('#dropdownMenuUser[data-user-initialized="true"]', 15);
    Document.screenshot("/redactor/admin/2fa_part_1.png", 1280, 660, "#dropdownMenuUser");

    I.clickCss("#dropdownMenuUser");
    const twoFactor = "#admin-user-menu .md-user-menu__two-factor";
    I.waitForVisible(twoFactor, 10);
    I.waitForElement('#admin-user-menu[aria-busy="false"] .md-user-menu__two-factor-badge[data-enabled]', 10);
    I.moveCursorTo('.md-user-menu__avatar');
    Document.screenshot("/redactor/admin/2fa_part_2.png", 1280, 660, twoFactor);

    I.amOnPage('/admin/2factorauth.jsp');
    I.waitForEnabled('#gauthCheckbox', 10);

    Document.screenshot("/redactor/admin/2fa_part_3.png", 1280, 450);

    I.clickCss('#gauthCheckbox');
    await confirmEnrollment(I);

    I.say("Go to login for image");
    I.amOnPage('/logoff.do?forward=/admin/logon/');
    I.fillField("username", randomLogin);
    I.fillField("password", secret("123456789"));

    Document.screenshot("/redactor/admin/2fa_part_5.png", 1280, 600);


    I.say('Overenie dvojstupňového overovania');
    I.relogin(randomLogin, true, false);
    I.waitForVisible('input[name="token"]', 10);

    I.fillField('token', secret("548376"));

    Document.screenshot("/redactor/admin/2fa_part_6.png", 1280, 600);

    I.clickCss('#login-submit');

    Document.screenshot("/redactor/admin/2fa_part_7.png", 1280, 600);
});

Scenario("Delete 2fa test user", ({ I, DT, DTE, i18n }) => {
    //
    I.relogin('admin')
    I.amOnPage('/admin/v9/users/user-list/');

    //
    I.say('Zmazanie testovacieho pouzivatela');
    DT.filterContains('login', randomLogin);
    I.clickCss("td.dt-select-td");
    I.click("button.buttons-remove");
    DTE.waitForEditor();
    I.click(i18n.get("Delete::2"), "div.DTE_Action_Remove");
    DTE.waitForLoader();
    DTE.waitForModalClose('datatableInit_modal');

    I.logout();
});
