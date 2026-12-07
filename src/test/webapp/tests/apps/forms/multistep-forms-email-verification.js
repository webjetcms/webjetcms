Feature('apps.forms.multistep-forms-email-verification');

/**
 * Test email verification using FormEmailVerificationProcessor.java in multistep forms.
 */

const maxAttempts = 3;
const verifyEmail = "baseMultistepForm_verify";
const submitButton = ".multistep-form-app button[type='submit']";
let lastSubmissionAt = 0;

Scenario('Check email verification', async ({ I, TempMail }) => {
    I.say("Go on page and submit forst page");

    I.amOnPage("/apps/multistep-formular/email-verification.html");

    I.fillField("#f1-meno-1", "Jozko");
    I.fillField("#f1-priezvisko-1", "Mrkva");
    I.fillField("#f1-email-1", verifyEmail + TempMail.getTempMailDomain());
    I.clickCss("button[type='submit']");

    I.say("Get verify code from email - BUT beware, it must be in new tab");
        I.executeScript(() => {
        window.open('https://example.com', '_blank');
    });
    I.waitForNumberOfTabs(2);
    I.switchToNextTab();

    await TempMail.login(verifyEmail);
    await TempMail.openLatestEmail();

    var contentSelector = TempMail.getContentSelector();

    const verifyCode = await I.executeScript((contentSelector) => {
        const info = document.querySelector(contentSelector);
        const html = info.innerHTML;

        const match = html.match(/\b\d{5}\b/);
        return match ? match[0] : null;
    }, contentSelector);
    I.assertTrue(verifyCode !== null, 'The verification email must contain a five-digit code.');
    I.closeCurrentTab();

    I.say("Try set bad code and test it");
    I.fillField("#f1-verify_code-1", verifyCode === "11111" ? "22222" : "11111");
    I.clickCss("button[type='submit']");
    I.waitForText('Zadaný overovací kód je neplatný.', 10);

    I.say("Now enter correct code");
    I.fillField("#f1-verify_code-1", verifyCode);
    I.clickCss("button[type='submit']");
    await I.waitForText('Formulár bol úspešne odoslaný', 10, '.multistep-form-app .alert-success');
    lastSubmissionAt = Date.now();
});

Scenario('Check email verification - max attempts', async ({ I, TempMail }) => {
    I.amOnPage("/apps/multistep-formular/email-verification.html");

    I.fillField("#f1-email-1", verifyEmail + TempMail.getTempMailDomain());
    I.clickCss("button[type='submit']");

    I.say("Clear email inbox");
    I.executeScript(() => {
        window.open('https://example.com', '_blank');
    });
    I.waitForNumberOfTabs(2);
    I.switchToNextTab();

    await TempMail.login(verifyEmail);
    await TempMail.destroyInbox();
    I.closeCurrentTab();

    I.say("Try now max attempts");
    // A successful submission from the previous scenario starts the 30-second form cooldown.
    if (lastSubmissionAt) await I.waitForTime(lastSubmissionAt + 30000);
    for(let i = 1; i <= maxAttempts; i++) {
        I.fillField("#f1-verify_code-1", "11111");
        I.clickCss(submitButton);

        if(i < maxAttempts) {
            I.waitForEnabled(submitButton, 10);
            I.waitForText('Zadaný overovací kód je neplatný.', 10, '.multistep-form-app .cs-error');
        }
    }

    I.waitForText("Dosiahli ste maximálny počet pokusov na zadanie overovacieho kódu.");
    I.dontSeeElement("form");
});
