/**
 * Test of request multipart processing in various scenarious:
 * - forms
 * - spring
 * - stripes
 * - JSP upload forms
 * - admin upload listeners
 */
Feature('admin.multipart');

const fileName = 'ľščťú žýáíéô.png';
const fileNameSanitized = 'lsctu-zyaieo.png';
const filePath = 'tests/admin/'+fileName;
const fileSize = 51918;
let randomNumber;
let nextFormSubmitAt = 0;

Before(({ I, login }) => {
    login('admin');
    if (typeof randomNumber == "undefined") {
        randomNumber = I.getRandomText();
    }
});

function verifyForm(formName, text, I, DT, DTE) {
    I.amOnPage("/apps/form/admin/detail/?formName="+formName);
    DT.waitForLoader();
    DT.filterContains("col_meno-a-priezvisko", text);
    I.see("Záznamy 1 až 1", ".dt-info");
    I.see(fileNameSanitized, "#formDetailDataTable td.cell-not-editable a");

    DT.addContext("form", "#formDetailDataTable_wrapper");
    I.click(DT.btn.form_select_all_button);
    I.click(DT.btn.form_delete_button);
    DTE.waitForEditor("formDetailDataTable");
    DTE.save("formDetailDataTable");
    DTE.waitForModalClose("formDetailDataTable_modal");
}

Scenario('form upload', async ({ I, DT, DTE }) => {
    let text = "Single file test "+randomNumber;
    I.amOnPage("/apps/formular/formular-upload.html");
    I.attachFile('input[accept=".gif,.png,.jpg,.jpeg,.svg"]', filePath);
    I.fillField("input[name=meno-a-priezvisko]", text);
    I.fillField("input[name=email]", "**");
    I.fillField("input[name=email]", "tester@balat.sk");
    I.fillField("textarea[name=otazka]", "Otázka ľščťžýáíéôň");

    I.wait(5);
    await I.click("Odoslať", "form[name=formMailForm] .btn-primary");
    nextFormSubmitAt = Date.now() + 30000;

    verifyForm("Formular-upload", text, I, DT, DTE);
});

Scenario('form multiupload', ({ I, DT, DTE }) => {
    let text = "Multipart test "+randomNumber;
    I.amOnPage("/apps/formular-lahko/multiupload.html");
    I.dontSee("Odstrániť súbor");
    I.attachFile('input[accept=".gif,.png,.jpg,.jpeg,.svg"]', filePath);
    I.waitForText("Odstrániť súbor", 5, "a.dz-remove");
    I.waitForElement("#nahrat-obrazky-dropzone .dz-preview.dz-success", 30);

    I.fillField("#meno-a-priezvisko", text);

    // Both forms share the demo's 30-second posting interval. Also allow the form's client-side checks to initialize.
    I.wait(Math.max(5, (nextFormSubmitAt - Date.now()) / 1000));
    I.click("Odoslať", "#formMailForm-multiupload .btn-primary");
    I.waitForText("Formulár bol úspešne odoslaný", 30, "#ajaxFormResultContainer");
    verifyForm("multiupload", text, I, DT, DTE);
});

Scenario('spring upload', ({ I }) => {
    I.amOnPage("/apps/spring-app/kontakty/");
    I.click("Upraviť", ".table-responsive table tbody tr:nth-child(4) .btn-secondary");
    let text = "Spring upload test "+randomNumber;

    I.seeInField("#name", "Tretia firma a. s.");
    I.fillField("#street", text);
    I.attachFile('input[type="file"]', filePath);

    I.click("Potvrdiť", ".container form .btn-primary");

    I.waitForText("Formulár bol úspešne odoslaný", 5, ".alert-success");
    I.see("Uploaded file: "+fileName+" ("+fileSize+" bytes)", ".alert-info");

    //
    I.say("Verify data");
    I.amOnPage("/apps/spring-app/kontakty/");
    I.click("Upraviť", ".table-responsive table tbody tr:nth-child(4) .btn-secondary");
    I.seeInField("#street", text);
});

Scenario("spring upload admin listener", ({ I }) => {
    I.amOnPage("/apps/contact/admin/upload/");

    I.see("P1");
    I.see("Dokument");
    I.click("Potvrdiť");

    I.see("Pole P1 nemôže byť prázdne");
    I.see("Pole P2 musí byť medzi 10 a 20 znakmi");
    I.see("Dokument nemôže byť prázdny");

    I.amOnPage("/apps/contact/admin/upload/");

    I.fillField("P1", "test1");
    I.fillField("P2", "test1test1test1");
    I.attachFile("Dokument", 'tests/components/insert-script.xlsx');
    I.click("Potvrdiť");

    I.waitForText("File successfully uploaded, fileName: insert-script.xlsx, size: 9503 bytes.", 20, ".alert-success");
});

Scenario("stripes app in webpage", ({ I }) => {
    I.amOnPage("/apps/prihlaseny-pouzivatel/moj-profil/moj-profil-file.html");
    let text = "Stripes upload test "+randomNumber;
    I.fillField("#usrSignature", text);
    I.attachFile('#userImageId', filePath);

    I.click("Uložiť", "#regUserFormDiv .btn-primary");

    I.waitForElement(".stripesErrors");

    I.waitForText("Zle zadané staré heslo", 10, ".stripesErrors");
    I.see("Obrázok "+fileName+" (veľkosť "+fileSize+" B) je potrebné znova nastaviť do formuláru po neúspešnom odoslaní formuláru.", ".stripesErrors");
    I.seeInField("#usrSignature", text);
});

const configurationFile = "autotest-configuration.XML";

function openConfigurationPreview(I) {
    I.amOnPage("/admin/conf_import.jsp");
    I.attachFile("#xmlFile", "tests/admin/" + configurationFile);
    I.clickCss("#btnOk");
    I.waitForVisible("form[name=konf_var]", 10);
}

Scenario('configuration import keeps same-name uploads independent across tabs', async ({ I }) => {
    async function openPreview() {
        openConfigurationPreview(I);
        I.seeInField("input[name=new_autotestConfigImport]", "autotest preview value");
        const upload = await I.grabValueFrom("form[name=konf_var] input[name=file_name]");
        I.assertNotEqual(upload, configurationFile);
        return upload;
    }

    async function confirmWithoutChanges() {
        I.uncheckOption("input[name=ch_autotestConfigImport]");
        I.dontSeeElementInDOM("form[name=konf_var] input:checked");
        I.clickCss("#btnOk");
        const summary = "#dialogCentralRow .padding10 > p";
        I.waitForVisible(summary, 10);
        I.assertStartsWith(await I.grabTextFrom(summary), "0 ");
    }

    const firstUpload = await openPreview();
    I.openNewTab();
    const secondUpload = await openPreview();
    I.assertNotEqual(firstUpload, secondUpload);
    await confirmWithoutChanges();
    I.closeCurrentTab();
    await confirmWithoutChanges();
});

Scenario('configuration import checks key permissions at preview and confirmation', async ({ I }) => {
    openConfigurationPreview(I);
    I.checkOption("input[name=ch_autotestConfigImport]");
    I.dontSeeElementInDOM("form[name=konf_var] input:checked:not([name=ch_autotestConfigImport])");

    I.openNewTab();
    I.amOnPage("/admin/v9/settings/configuration/?removePerm=conf.show_all_variables");
    openConfigurationPreview(I);
    I.dontSeeElementInDOM("input[name=new_autotestConfigImport]");
    I.dontSeeElementInDOM("input[name=act_structureMirroringConfig]");
    I.closeCurrentTab();

    I.clickCss("#btnOk");
    const summary = "#dialogCentralRow .padding10 > p";
    I.waitForVisible(summary, 10);
    I.assertStartsWith(await I.grabTextFrom(summary), "0 ");
    I.logout();
});

Scenario('configuration and archive import require their respective permissions', ({ I }) => {
    I.amOnPage("/admin/v9/settings/configuration/?removePerm=menuFileArchivImportFiles");
    I.amOnPage("/components/file_archiv/import_archiv.jsp");
    I.waitUrlEquals("/admin/403.jsp", 10);
    I.amOnPage("/admin/conf_import.jsp");
    I.waitForVisible("#xmlFile", 10);

    // Restore the archive permission before testing the configuration permission.
    I.relogin("admin");
    I.amOnPage("/admin/v9/settings/configuration/?removePerm=menuConfig");
    I.amOnPage("/admin/conf_import.jsp");
    I.waitUrlEquals("/admin/403.jsp", 10);
    I.logout();
});

Scenario('ckeditor image paste @manual', ({ I, DT, DTE }) => {
    I.say("MANUAL: This test requires manual verification of the pasted image in CKEditor. Just drag and drop the image into the CKEditor area when the editor is loaded and verify the file is uploaded to the server and inserted into page content.");
});
