Feature('admin.2fa');

const { PNG } = require('pngjs');
const jsQR = require('jsqr');
const { confirmEnrollment, getOTP } = require('../../pages/TwoFactor');

var randomLogin;
const passwordRequirementsErr_nonAdmin = 'Vaše heslo nespĺňa bezpečnostné nastavenia aplikácie';

Scenario('Enrollment dialog follows the configured password requirement', async ({ I }) => {
    I.relogin('admin');
    I.amOnPage('/admin/2factorauth.jsp');
    const allowWithoutPassword = await I.executeScript(async () => {
        // The dialog configures the CSRF header for jQuery requests.
        const { value } = await window.$.getJSON('rest/settings/configuration/autocomplete/detail?name=2factorAuthAllowEnrollmentWithoutPassword');
        if (typeof value !== 'string') throw new Error('Missing enrollment configuration');
        return value === 'true' || value === 'yes';
    });
    if (allowWithoutPassword) I.dontSeeElementInDOM('#currentPassword');
    else I.seeElementInDOM('#currentPassword[required]');
    I.seeElementInDOM('#gauthForm #newCode[required]');
});

Scenario('Testovanie dvojfaktorovej autentifikacie', async ({ I, DT, DTE, Document }) =>{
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
    DTE.save(undefined, true);

    I.say('Prihlasenie sa do nového účtu');
    I.relogin(randomLogin, true, false);
    I.dontSee(passwordRequirementsErr_nonAdmin);

    I.say('Zapnutie dvojstupňového overovania');
    I.amOnPage("/admin/v9/");
    I.clickCss("#dropdownMenuUser");
    const tabs = await I.grabNumberOfOpenTabs();
    I.click(locate("li").withText("Dvojstupňové overovanie"));
    await Document.waitForTab(tabs + 1);
    I.switchToNextTab();
    I.waitForEnabled('#gauthCheckbox', 10);
    I.clickCss('#gauthCheckbox');

    I.waitForVisible('#newCode', 10);
    I.dontSeeElement('#currentCode');
    I.waitForVisible('#qrImage img[alt="Scan me!"]', 10);
    const qrCodeImageData = await I.grabAttributeFrom('#qrImage img[alt="Scan me!"]', 'src');
    // Decode locally so the test does not depend on a public service or disclose the OTP secret.
    const png = PNG.sync.read(Buffer.from(qrCodeImageData.split(',')[1], 'base64'));
    const qrCode = jsQR(new Uint8ClampedArray(png.data), png.width, png.height);
    I.assertTrue(qrCode !== null, 'The displayed QR code must be readable');
    const otpUrl = qrCode && new URL(qrCode.data);
    I.assertTrue(otpUrl?.protocol === 'otpauth:' && otpUrl.hostname === 'totp', 'The QR code must configure TOTP');

    const secretValue = await confirmEnrollment(I);
    await Document.waitForTab(tabs);
    I.assertTrue(otpUrl?.searchParams.get('secret') === secretValue, 'The QR code must contain the displayed secret');

    //
    I.say('Overenie dvojstupňového overovania');
    I.relogin(randomLogin, true, false);
    I.see('Pre váš účet je zapnuté dvojstupňové overovanie. Zadajte kód z aplikácie Authenticator:');

    //
    I.say('Prihlasujem sa s nesprávnym kódom');
    I.fillField('token', "1");
    I.clickCss('#login-submit');
    I.seeElement(locate('li').withText('Zadaný kód nie je správny.'));

    I.say('Prihlasujem sa s nesprávnym kódom');
    I.fillField('token', "5");
    I.clickCss('#login-submit');
    I.seeElement(locate('li').withText('Pre nesprávne zadané prihlasovacie údaje je prihlásenie na 10+ sekúnd zablokované'));

    //wait for block to expire, because we need to test correct code login
    I.wait(10);

    //
    I.say('Prihlasujem so správnym kódom');
    I.fillField('token', secret(getOTP(secretValue)));
    I.clickCss('#login-submit');

    //
    I.say("Maybe OTP is timeouted, so we need to put it again");
    let errorShown = await I.grabNumberOfVisibleElements("#login div.alert-danger");
    let failsafeCounter = 0;
    while (errorShown > 0 && failsafeCounter < 5) {
      I.say("Re-entering OTP, attempt " + (failsafeCounter + 1));
      I.wait(10);
      I.fillField('token', secret(getOTP(secretValue)));
      I.clickCss('#login-submit');
      failsafeCounter++;
      errorShown = await I.grabNumberOfVisibleElements("#login div.alert-danger");
    }

    I.dontSee("Zadaný kód nie je správny.");
    I.waitForElement(locate('h1.md-dashboard__greeting').withText('Vitajte späť, Tester Google Authenticate'), 10);

    I.logout();
});

function deleteCacheObjects(I) {
  I.relogin("admin");
  I.amOnPage("/admin/v9/settings/cache-objects/");
  I.clickCss("button.btn-delete-all");
  I.waitForElement("div.toast-message");
  I.clickCss("div.toast-message button.btn-primary");
  I.closeOtherTabs();
}

Scenario("Delete 2fa test user", ({ I, DT, DTE }) => {
    //
    I.relogin('admin')
    I.amOnPage('/admin/v9/users/user-list/');

    //
    I.say('Zmazanie testovacieho pouzivatela');
    DT.filterContains('login', randomLogin);
    I.clickCss("td.dt-select-td");
    I.click("button.buttons-remove");
    DTE.waitForEditor();
    I.click("Zmazať", "div.DTE_Action_Remove");
    DTE.waitForLoader();
    DTE.waitForModalClose('datatableInit_modal');

    //delete cache keys
    deleteCacheObjects(I);

    I.logout();
});

Scenario('overenie dropdown menu', ({ I }) => {
    I.relogin("admin");

    I.amOnPage("/admin/v9/");
    I.clickCss("#dropdownMenuUser");
    I.see("Profil", "ul.dropdown-menu.show");
    I.see("Dvojstupňové overovanie", "ul.dropdown-menu.show");
    I.see("Správa šifrovacích kľúčov");
    I.see("Odhlásenie", "ul.dropdown-menu.show");
});

Scenario('overenie vyzvy pre zadanie kodu', ({ I }) => {
    I.relogin("testerga", true, false);

    I.see("Pre váš účet je zapnuté dvojstupňové overovanie.");
    I.click("Odhlásiť sa");

    I.see("Prihlásiť sa");
});

Scenario('odhlasenie', ({ I }) => {
    I.logout();
});

Scenario('overenie nezobrazenie spravy sifrovacich klucov', ({ I }) => {
    I.relogin("tester2");
    I.amOnPage("/admin/v9/?removePerm=cmp_form");
    I.clickCss("#dropdownMenuUser");
    I.see("Profil", "ul.dropdown-menu.show");
    I.see("Dvojstupňové overovanie", "ul.dropdown-menu.show");
    I.dontSee("Správa šifrovacích kľúčov");
    I.see("Odhlásenie", "ul.dropdown-menu.show");
});

Scenario('odhlasenie2', ({ I }) => {
    I.logout();
});

Scenario('forced 2fa QR code scan at logon', ({ I }) => {
    //it's faked by mobile_device set to aaa value - faking isGoogleAuthRequiredForAdmin=true
    I.relogin("testerga2", true, false);

    I.waitForText("Pre využívanie dvojstupňového overenia si na váš telefón nainštalujte aplikáciu", 10);
    I.see("overenie zadaním kľúča: ");
    I.see("Zadajte zobrazený kód v aplikácii");
    I.seeElement("#qrImage img[alt='Scan me!']");

    I.click("Odhlásiť sa");

    I.see("Prihlásiť sa");
});

