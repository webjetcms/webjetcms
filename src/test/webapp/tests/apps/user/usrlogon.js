Feature('apps.user.usrlogon');

const customerZoneUrl = '/apps/prihlaseny-pouzivatel/zakaznicka-zona/';
const bankariFileUrl = '/files/protected/bankari/test-forward.txt';

var randomText = null;
let userName = "autotestApproveUser_";
let password;
let firstName = "firstName_";
let lastName = "lastName_";

var defaultPassword = null;

Before(({ I }) => {
    if (randomText == null) {
        randomText = I.getRandomTextShort();

        userName += randomText;
        firstName += randomText;
        lastName += randomText;

        password = "Pas!23"+randomText;

        defaultPassword = I.getDefaultPassword()
    }
});

function loginIN(I, password, correctPassword=false, checkText=true, userName="tester") {
    I.waitForVisible('input[name="username"]', 10);
    I.fillField("username", userName);
    if (correctPassword) I.fillField("password", secret(password));
    else I.fillField("password", "tralala");
    I.forceClick(".login-submit");

    if (checkText) {
        if (correctPassword) I.see("tento text sa zobrazí len prihlásenému používateľovi.");
        else I.dontSee("tento text sa zobrazí len prihlásenému používateľovi.");
    }
}

Scenario('odhlasenie @singlethread', ({ I }) => {
    //I.clickIfVisible("a.js-logout-toggler");
    I.amOnPage('/logoff.do');
});

Scenario('zle zadane heslo @singlethread', ({ I }) => {
    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');
    I.fillField("username", "tester");

    //do pola password vyplnim zle heslo
    I.fillField("password", "wrongpassword");
    //kliknem na tlacitko
    I.click(".login-submit");
    //overim, ci sa zobrazi uvedena hlaska
    I.see("Zadané meno alebo heslo je nesprávne.");
});

Scenario('prihlasenie zablokovane @singlethread', ({ I }) => {
    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');

    I.say("Waiting for logon cache expiring");
    I.wait(60);

    loginIN(I, defaultPassword, false);
    I.see("Zadané meno alebo heslo je nesprávne.");

    loginIN(I, defaultPassword, false);
    I.see("Pre nesprávne zadané prihlasovacie údaje je prihlásenie na 10+ sekúnd zablokované");
    I.say("Cakam 10 sekund na exspirovanie zablokovanej IP adresy");
    //je potrebne cakat 10 sekund na exspirovanie zleho hesla
    I.wait(10);

    loginIN(I, defaultPassword, true);
    I.click("Odhlásenie", "#menu");

    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');

    // Let the first phase's failure counter expire before counting six rejected passwords.
    I.wait(60);
    for (var i=1; i<=6; i++) {
        I.say("Failed login attempt "+i);
        loginIN(I, defaultPassword, false);
        I.see("Zadané meno alebo heslo je nesprávne.");
        // A request made during the short block does not count as another wrong password.
        I.wait(11);
    }

    // The short block has expired. The longer block must still reject the correct password.
    loginIN(I, defaultPassword, true, false);
    I.see("Pre nesprávne zadané prihlasovacie údaje je prihlásenie na 10+ sekúnd zablokované");

    I.wait(55);

    loginIN(I, defaultPassword, true);
    I.click("Odhlásenie", "#menu");
});

Scenario('odhlasenie 2 @singlethread', ({ I }) => {
    I.amOnPage('/logoff.do');
});

Scenario('uspesne prihlasenie @singlethread', ({ I }) => {
    I.amOnPage(customerZoneUrl);

    I.dontSee("Môj profil", "#menu");
    I.dontSee("Odhlásenie", "#menu");

    I.fillField("username", "tester");
    I.fillField("password", secret(defaultPassword));
    I.click(".login-submit");

    I.see("tento text sa zobrazí len prihlásenému používateľovi.");
    I.seeCurrentUrlEquals(customerZoneUrl);

    //menu polozky
    I.see("Zákaznícka zóna", "#menu");
    I.see("Môj profil", "#menu");
    I.see("Odhlásenie", "#menu");

    I.amOnPage('/apps/prihlaseny-pouzivatel/moj-profil/');

    I.see("Prihlasovacie meno:");
    I.see("Dátum narodenia");

    I.seeInField("#usrLogin", "tester");
    I.seeInField("#usrLastName", "Playwright");
    I.seeInField("#usrFirstName", "Tester");
    I.seeInField("#usrEmail", "tester@balat.sk");

    var address = "autotest-address-"+I.getRandomText();
    I.fillField("#usrAdress", address);
    I.fillField("#usrOldPassword", secret(defaultPassword));

    I.clickCss("#bSubmitIdAjax");
    I.dontSee("Prosím, opravte nasledovné chyby", "#ajaxFormResultContainer");
    I.waitForText("Profil úspešne uložený", 10, "#ajaxFormResultContainer");

    //reload profile, check changes save
    I.amOnPage('/apps/prihlaseny-pouzivatel/moj-profil/');
    I.seeInField("#usrAdress", address);

    I.click("Odhlásenie", "#menu");
    //overim, ci sa zobrazi text Prihlasenie (som korektne odhlaseny)
    I.see("Zadajte vaše prihlasovacie údaje");
    I.dontSee("Môj profil", "#menu");
    I.dontSee("Odhlásenie", "#menu");
});

Scenario('odhlasenie 3 @singlethread', ({ I }) => {
    //I.clickIfVisible("a.js-logout-toggler");
    I.amOnPage('/logoff.do');
});

Scenario('redirect after login by user group @singlethread', ({ I }) => {
    I.amOnPage(`${customerZoneUrl}?afterLogonRedirectGroup_4=${encodeURIComponent(bankariFileUrl)}`);
    I.seeInField('form[name="logonForm"] input[name="afterLogonRedirectGroup_4"]', bankariFileUrl);
    loginIN(I, defaultPassword, true, false);

    I.waitForText("This is test file for fileforward after logon", 10);
    I.seeCurrentUrlEquals(bankariFileUrl);
});

Scenario('redirect after login without a matching group @singlethread', ({ I }) => {
    I.amOnPage('/logoff.do');
    const profileUrl = '/apps/prihlaseny-pouzivatel/moj-profil/';
    I.amOnPage(`${customerZoneUrl}?successUrl=${encodeURIComponent(profileUrl)}&afterLogonRedirectGroup_999999=${encodeURIComponent(bankariFileUrl)}`);
    loginIN(I, defaultPassword, true, false);

    I.waitForVisible('#usrLogin', 10);
    I.seeCurrentUrlEquals(profileUrl);
});

Scenario('redirect after login to the current page with its query @singlethread', ({ I }) => {
    I.amOnPage('/logoff.do');
    const pageUrl = `${customerZoneUrl}?view=summary`;
    I.amOnPage(pageUrl);
    loginIN(I, defaultPassword, true);

    I.seeCurrentUrlEquals(pageUrl);
});

Scenario('redirect after login to the original protected file @singlethread', ({ I }) => {
    I.amOnPage('/logoff.do');
    const fileWithQuery = `${bankariFileUrl}?view=receipt`;
    I.amOnPage(fileWithQuery);

    I.see("Zadajte vaše prihlasovacie údaje");
    loginIN(I, defaultPassword, true, false);

    I.waitForText("This is test file for fileforward after logon", 20);
    I.seeInCurrentUrl(fileWithQuery);
});

Scenario('protected file @singlethread', ({ I }) => {
    // Start anonymously even if the previous scenario failed after logging in.
    I.amOnPage('/logoff.do');
    I.amOnPage(bankariFileUrl);
    I.see("Zadajte vaše prihlasovacie údaje");
    loginIN(I, defaultPassword, false, false);
    I.see("Zadané meno alebo heslo je nesprávne.");
    loginIN(I, defaultPassword, false, false);
    I.see("Pre nesprávne zadané prihlasovacie údaje je prihlásenie na 10+ sekúnd zablokované");

    I.wait(13);

    loginIN(I, defaultPassword, true, false);
    I.waitForText("This is test file for fileforward after logon", 20);
});

Scenario('odhlasenie 4 @singlethread', ({ I }) => {
    //I.clickIfVisible("a.js-logout-toggler");
    I.amOnPage('/logoff.do');
});

function setPassword(userId, newPassword, I, DTE) {
    I.say("setPassword, userId="+userId);
    I.relogin("tester");
    I.amOnPage("/admin/v9/users/user-list/?id="+userId);
    DTE.waitForEditor();
    DTE.fillField("password", secret(newPassword));
    I.checkOption("#DTE_Field_editorFields-allowWeakPassword_0");
    DTE.save();
    I.dontSee("Chyba: niektoré polia neobsahujú správne hodnoty", "div.DTE_Form_Error");
    I.dontSeeElement("#datatableInit_modal");
    I.logout();
}

Scenario('change passowrd by user @singlethread', ({ I, DT, DTE }) => {

    //password set by admin, used to edit profile
    var password1 = "Pas!23.1."+randomText;
    //password set by user, used to login
    var password2 = "Pas!23.2."+randomText;

    //
    setPassword(4, password1, I, DTE);

    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');

    I.fillField("username", "arnoldschwarzenegger");
    I.fillField("password", secret(password1));
    I.click(".login-submit");

    I.see("tento text sa zobrazí len prihlásenému používateľovi.");

    //
    I.say("change password");

    I.amOnPage("/apps/prihlaseny-pouzivatel/moj-profil/");
    I.see("Úprava údajov používateľa");
    I.fillField("#usrPassword", password2);
    I.clickCss("#bSubmitIdAjax");
    I.waitForElement("#ajaxFormResultContainer", 10);
    I.waitForText("Zle zadané staré heslo", 10, "#ajaxFormResultContainer");
    //spam protection
    I.wait("30");

    I.fillField("#usrOldPassword", secret(password1));
    I.clickCss("#bSubmitIdAjax");

    I.waitForElement("#ajaxFormResultContainer", 10);
    I.waitForText("Profil úspešne uložený", 10, "#ajaxFormResultContainer");

    I.logout();

    //
    I.say("login with old password");
    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');
    I.fillField("username", "arnoldschwarzenegger");
    I.fillField("password", secret(password1));
    I.click(".login-submit");
    I.waitForText("Zadané meno alebo heslo je nesprávne.", 10);

    I.wait(10);

    //
    I.say("login with new password");
    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');
    I.fillField("username", "arnoldschwarzenegger");
    I.fillField("password", secret(password2));
    I.click(".login-submit");

    I.waitForText("tento text sa zobrazí len prihlásenému používateľovi.", 10);

});

Scenario('odhlasenie 5 @singlethread', ({ I }) => {
    //I.clickIfVisible("a.js-logout-toggler");
    I.amOnPage('/logoff.do');
});

Scenario('user with no access to this user group @singlethread', ({ I }) => {
    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');
    I.fillField("username", "tester2");
    I.fillField("password", secret(defaultPassword));
    I.click(".login-submit");
    I.waitForText("Nemáte dostatočné práva pre prístup do tejto sekcie.", 10);
    I.dontSee("nespĺňa bezpečnostné nastavenia aplikácie");
});

Scenario('user with weak password @singlethread', ({ I, DTE }) => {
    var weakPassword = "heslo";
    var password = "Pas!23.3."+randomText;
    //set weak password for user user_slabeheslo
    setPassword(1158, weakPassword, I, DTE);
    I.amOnPage('/apps/prihlaseny-pouzivatel/zakaznicka-zona/');
    I.fillField("username", "user_slabeheslo");
    I.fillField("password", secret(weakPassword));
    I.click(".login-submit");

    I.waitForText("Vaše heslo nespĺňa bezpečnostné nastavenia aplikácie, alebo mu vypršala platnosť", 10);
    I.fillField("#oldpass", weakPassword);
    I.fillField("#newpass", password);
    I.fillField("#retypepass", password);
    I.click(".buttonLogon");
    I.waitForText("tento text sa zobrazí len prihlásenému používateľovi", 10);
});

function checkLogoffPage(I) {
    I.waitForText("Investičný vklad", 10);
    I.dontSeeElement("a.logout");
    I.dontSee("Dobrý deň Tester Playwright");
}

Scenario('logoff forward parameters', ({ I, DT, DTE }) => {
    I.amOnPage("/logoff.do?forward=/apps/prihlaseny-pouzivatel/zakaznicka-zona/");
    I.see("Zadajte vaše prihlasovacie údaje");

    I.amOnPage("/logoff.do?forward=https://www.google.com/");
    I.waitForText("Investičný vklad", 10);
    I.dontSeeElement("a.logout");
    I.dontSee("Dobrý deň Tester Playwright");

    var forward = "/www.google.com";
    for (var i=1; i<10; i++) {
        I.amOnPage("/logoff.do?forward="+forward);

        if (i<=2) I.waitForText("Chyba 404", 10);
        else checkLogoffPage(I);

        forward = "/"+forward;
    }
});