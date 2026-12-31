Feature('apps.dmail.unsubscribed');

const unsubscribedUrl = '/apps/dmail/admin/unsubscribed/';
const unsubscribedTable = 'unsubscribedDataTable';

Before(({ I, login }) => {
    login('admin');
});

function openUnsubscribed(I, DT) {
    I.retry(0).openAdminTable(unsubscribedUrl, `#${unsubscribedTable}_wrapper .dt-scroll-headInner input.dt-filter-email`);
    DT.waitForLoader(unsubscribedTable);
}

Scenario('unsubscribed-zakladne testy @baseTest', async ({I, DT, DataTables}) => {
    openUnsubscribed(I, DT);
    await DataTables.baseTest({
        dataTable: unsubscribedTable,
        perms: 'menuEmail',
        createSteps: function(I, options) {
        },
        editSteps: function(I, options) {
        },
        editSearchSteps: function(I, options) {
        },
        beforeDeleteSteps: function(I, options) {
            //I.wait(20);
        },
    });
});

async function unsubscribeEmail(I, TempMail, url, email) {
    I.amOnPage(url);
    I.fillField("div.unsubscribeForm input.emailField", email);
    I.amAcceptingPopups();
    I.click("div.unsubscribeForm .bSubmit");

    I.waitForText("Bol Vám zaslaný e-mail, v ktorom prosím potvrďte Vašu voľbu.");

    await handleTempMailSubmission(I, TempMail, email);
}

function verifyUnsubscribed(I, DT, emailCorrect, emailNotFound) {
    openUnsubscribed(I, DT);
    DT.filterContains("email", emailCorrect);
    DT.checkTableRow("unsubscribedDataTable", 1, [null, emailCorrect]);

    DT.filterContains("email", emailNotFound);
    I.see("Nenašli sa žiadne vyhovujúce záznamy", "#unsubscribedDataTable_wrapper");
}

function deleteUnsubscribed(I, DT, DTE, email) {
    openUnsubscribed(I, DT);
    DT.filterContains("email", email);
    I.click("button.dt-filter-id");
    I.click("button.btn.btn-sm.buttons-selected.buttons-remove");
    DTE.waitForEditor(unsubscribedTable);
    I.click("Zmazať", "div.DTE_Action_Remove");
    DTE.waitForModalClose(`${unsubscribedTable}_modal`);
    DT.waitForLoader(unsubscribedTable);
}

async function handleTempMailSubmission(I, TempMail, email) {
    await TempMail.login(email);
    TempMail.openLatestEmail();
    const url = await TempMail.withinContent(async content => {
        const link = content + ' a[href*=".html"]';
        await I.waitForElement(link, 10);
        return I.grabAttributeFrom(link, 'href');
    });
    TempMail.deleteCurrentEmail();
    I.amOnPage(url.replace("https", "http"));
    I.waitForText("Email úspešne odhlásený.", 10);
}

Scenario("Unsubscibed emails", async ({I, DT, DTE, Document, TempMail}) => {
    var random = I.getRandomTextShort();
    // Replace '-' with '.' because some temporary email providers
    // do not accept local-parts containing hyphens; this ensures generated test addresses are valid.
    random = random.replace(/-/g, '.');
    var email1 = "autotest.demo."+random+TempMail.getTempMailDomain();
    var email2 = "autotest.test23."+random+TempMail.getTempMailDomain();

    await unsubscribeEmail(I, TempMail, "/newsletter/odhlasenie-z-newsletra.html", email1);
    openUnsubscribed(I, DT);
    Document.switchDomain("test23.tau27.iway.sk");
    await unsubscribeEmail(I, TempMail, "/test23-newsletter/email-unsubscribe.html", email2);
    openUnsubscribed(I, DT);
    Document.switchDomain(I.getDefaultDomainName());

    openUnsubscribed(I, DT);
    DT.filterContains("email", "test_domain_filter");
    DT.checkTableRow("unsubscribedDataTable", 1, ["81", "test_domain_filter_webjet9@test.sk"]);
    I.dontSee("test_domain_filter_test23@test.sk");

    verifyUnsubscribed(I, DT, email1, email2);

    //
    I.say("Change domain");
    Document.switchDomain("test23.tau27.iway.sk");
    openUnsubscribed(I, DT);
    DT.filterContains("email", "test_domain_filter");
    DT.checkTableRow("unsubscribedDataTable", 1, ["82", "test_domain_filter_test23@test.sk"]);
    I.dontSee("test_domain_filter_webjet9@test.sk");

    verifyUnsubscribed(I, DT, email2, email1);

    //
    I.say("Deleting emails");
    deleteUnsubscribed(I, DT, DTE, email2);
    Document.switchDomain(I.getDefaultDomainName());
    deleteUnsubscribed(I, DT, DTE, email1);
});

Scenario('logout', async ({I}) => {
    I.logout();
});

Scenario("BUG - unsubscribe multiple - set domainId", ({I, DT, DTE}) => {
    openUnsubscribed(I, DT);
    I.click("button.buttons-create");
    DTE.waitForEditor("unsubscribedDataTable");

    var randomText = I.getRandomText();
    var email = "autotest-unsub1-"+randomText+"@balat.sk, autotest-unsub2-"+randomText+"@balat.sk";
    DTE.fillField("email", email);
    DTE.save();
    I.dontSeeElement("div.DTE_Form_Error");
    I.dontSee("SQLIntegrityConstraintViolationException");
    I.dontSeeElement("#unsubscribedDataTable_modal");

    //
    I.say("Check emails");
    DT.filterContains("email", randomText+"@balat.sk");
    I.waitForText("Záznamy 1 až 2 z 2", 10, "div.dt-info");
    for (var e of email.split(", ")) {
        I.see(e, "#unsubscribedDataTable_wrapper");
    };

    //
    I.say("Deleting emails");
    I.click("button.buttons-select-all");
    I.waitForText("2 riadky označené", 10, "div.dt-info");
    I.click("button.buttons-remove");
    DTE.waitForEditor("unsubscribedDataTable");
    DTE.save();
});
