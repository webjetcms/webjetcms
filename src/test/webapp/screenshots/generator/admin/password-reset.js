Feature('password-recovery');

var basePath = "/redactor/admin/password-recovery/"

Scenario('admin-password-recovery', async ({ I, Document, TempMail }) => {
    I.logout();
    await doScreens(I, Document, TempMail, true);
});

Scenario('delete cache objects to prevent logon form wrong password counting, 4 @singlethread', ({ I, Document }) => {
    Document.deleteAllCacheObjects();
});

Scenario('user-password-recovery', async ({ I, Document, TempMail }) => {
    I.wait(11);
    await doScreens(I, Document, TempMail, false);
});

Scenario('password-recovery remove emails', async ({ TempMail }) => {
    await TempMail.login("sameMail");
    await TempMail.destroyInbox();
});

async function openEmailLink(I, TempMail, text) {
    const tabs = await I.grabNumberOfOpenTabs();
    await TempMail.withinContent(content => I.click(locate(content + ' a').withText(text)));
    I.waitForNumberOfTabs(tabs + 1, 10);
    I.switchToNextTab();
}

async function doScreens(I, Document, TempMail, isAdmin) {

    let screensPrefix;
    let lostPasswordBtn;
    let retypeInput;
    let logonLink;
    let submitBtn;

    const confLng = I.getConfLng();
    const links = {
        sk: {
            change: 'Ak si chcete zmeniť heslo, kliknite sem do 30 minút',
            cancel: 'Ak ste nepožiadali o zmenu hesla môžete túto akciu zrušiť kliknutím sem'
        },
        cs: {
            change: 'Pokud si chcete heslo změnit, klikněte do 30 minut sem',
            cancel: 'Pokud jste nepožádali o změnu hesla můžete tuto akci zrušit kliknutím sem'
        },
        en: {
            change: 'To change your password, click here to 30 minutes',
            cancel: 'If you have not requested a password change, you can cancel this action by clicking here'
        }
    }[confLng];

    if(isAdmin === true) {
        screensPrefix = "admin";
        lostPasswordBtn = "button.lost-password";
        retypeInput = 'input[type="password"][name="retypeNewPassword"]';
        logonLink = "/admin/logon/#/";
        submitBtn = 'button#login-submit';
    } else {
        screensPrefix = "user";
        lostPasswordBtn = 'a[href="#sendPassword"]';
        retypeInput = 'input[type="password"][name="retypePassword"]';
        logonLink = "/apps/prihlaseny-pouzivatel/zakaznicka-zona/?language=" + confLng;
        submitBtn = 'input[type="submit"]';
    }

    I.say("Ask for password change");
    I.amOnPage(logonLink);
    I.waitForVisible(lostPasswordBtn);

    if(isAdmin === true) {
        I.waitForVisible("#language");
        switch (confLng) {
            case "sk": break;
            case "cs": I.selectOption("#language", "Česky"); break;
            case "en": I.selectOption("#language", "English"); break;
            default:
                throw new Error("Unknown language: " + confLng);
        }
    }

    Document.screenshotElement(lostPasswordBtn, basePath + screensPrefix + "-recover-password-btn.png");

    I.clickCss(lostPasswordBtn);
    I.wait(1);

    Document.screenshot(basePath + screensPrefix + "-recovery-page.png", 1080, 685);
    Document.screenshotElement("#register-submit-btn", basePath + screensPrefix + "-send-btn.png");

    I.fillField('input[name="loginName"]', "sameMail"+TempMail.getTempMailDomain());
    I.clickCss('button#register-submit-btn');

    switch (confLng) {
        case "sk": I.see('Ak Vaše konto existuje heslo Vám bolo zaslané na e-mailovú adresu.'); break;
        case "cs": I.see("Pokud Vaše konto existuje heslo Vám bylo zasláno na e-mailovou adresu."); break;
        case "en": I.see("If your account exists password has been sent to your email address."); break;
        default:
            throw new Error("Unknown language: " + confLng);
    }

    Document.screenshot(basePath + screensPrefix + "-recovery-page-notif.png", 1080, 685);

    await TempMail.login("sameMail");
    TempMail.openLatestEmail();

    Document.screenshotElement("#info", basePath + "email.png");

    I.say("Go change password");
    await openEmailLink(I, TempMail, links.change);

    I.fillField('input[type="password"][name="newPassword"]', "asd");
    I.fillField(retypeInput, "asddd");
    Document.screenshotElement(".container", basePath + screensPrefix + "-recovery-form-1.png");

    I.clickCss(submitBtn);
    Document.screenshotElement(".container", basePath + screensPrefix + "-recovery-form-2.png");

    I.fillField('input[type="password"][name="newPassword"]', "asd");
    I.fillField(retypeInput, "asd");
    I.clickCss(submitBtn);
    Document.screenshotElement(".container", basePath + screensPrefix + "-recovery-form-3.png");

    const randomPassword = 'password_P' + I.getRandomText();
    I.fillField('input[type="password"][name="newPassword"]', randomPassword);
    I.fillField(retypeInput, randomPassword);
    I.clickCss(submitBtn);

    Document.screenshotElement(".container", basePath + screensPrefix + "-recovery-form-4.png");

    I.closeCurrentTab();

    await openEmailLink(I, TempMail, links.change);
    Document.screenshot(basePath + screensPrefix + "-recovery-form-notWorking.png", 700, 400);

    I.say("Ask for change again and cancel it");
    I.wait(11);
    I.say("Ask for password change");
    I.amOnPage(logonLink);
    I.waitForVisible(lostPasswordBtn);

    if(isAdmin === true) {
        I.waitForVisible("#language");
        switch (confLng) {
            case "sk": break;
            case "cs": I.selectOption("#language", "Česky"); break;
            case "en": I.selectOption("#language", "English"); break;
            default:
                throw new Error("Unknown language: " + confLng);
        }
    }

    I.clickCss(lostPasswordBtn);
    I.waitForVisible("#sendPasswd");
    I.fillField('input[name="loginName"]', "sameMail"+TempMail.getTempMailDomain());
    I.clickCss('button#register-submit-btn');

    switch (confLng) {
        case "sk": I.see('Ak Vaše konto existuje heslo Vám bolo zaslané na e-mailovú adresu.'); break;
        case "cs": I.see("Pokud Vaše konto existuje heslo Vám bylo zasláno na e-mailovou adresu."); break;
        case "en": I.see("If your account exists password has been sent to your email address."); break;
        default:
            throw new Error("Unknown language: " + confLng);
    }

    I.closeCurrentTab();

    await TempMail.login("sameMail");
    TempMail.openLatestEmail();

    await openEmailLink(I, TempMail, links.cancel);

    Document.screenshot(basePath + screensPrefix + "-recovery-form-cancel.png", 700, 400);
}
