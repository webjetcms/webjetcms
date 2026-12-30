Feature('admin.2fa');

const { confirmEnrollment } = require('../../../pages/TwoFactor');

var randomLogin;
const passwordRequirementsErr_nonAdmin = 'Vaše heslo nespĺňa bezpečnostné nastavenia aplikácie';


Scenario('Testovanie dvojfaktorovej autentifikacie', async ({ I, DT, DTE, Document, i18n }) =>{
    I.say('Prihlasenie sa ako admin');
    I.relogin('admin');
    I.amOnPage('/admin/v9/users/user-list/');

    I.say('Vytvorenie noveho testovacieho pouzivatela');
    DT.filterEquals('login', 'testerga');
    I.waitForText("Záznamy 1 až 1 z 1", 10, "#datatableInit_info");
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

    Document.screenshot("/redactor/admin/2fa_part_1.png", 1280, 450, "#dropdownMenuUser");

    I.clickCss("#dropdownMenuUser");
    I.waitForVisible( locate("a.dropdown-item").withText(i18n.get("Two-Step Verification")), 10);

    let path = '/admin/2factorauth.jsp';
    Document.screenshot("/redactor/admin/2fa_part_2.png", 1280, 450, 'a[onclick*="WJ.openPopupDialog(\'' + path + '\')"]');

    I.amOnPage(path);
    I.waitForEnabled('#gauthCheckbox', 10);

    Document.screenshot("/redactor/admin/2fa_part_3.png", 1280, 450);

    I.clickCss('#gauthCheckbox');
    I.waitForVisible('#qrImage img[alt="Scan me!"]', 10);

    Document.screenshot("/redactor/admin/2fa_part_4.png", 1280, 600);

    await confirmEnrollment(I);

    I.say("Go to login for image");
    I.amOnPage('/logoff.do?forward=/admin/logon/');
    I.fillField("username", randomLogin);
    I.fillField("password", secret("123456789"));

    Document.screenshot("/redactor/admin/2fa_part_5.png", 1280, 600);


    I.say('Overenie dvojstupňového overovania');
    I.relogin(randomLogin, true, false);
    I.see('Authenticator:');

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