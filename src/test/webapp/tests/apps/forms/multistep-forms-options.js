Feature('apps.forms.multistep-forms-options');

const { submitAndCheckFieldErrors } = require('../../../helpers/multistep-form-options');
const form = 'form[name="formMailForm-Multistepform_screens"]';

Scenario('Release the conditional email error while keeping the required note', ({ I }) => {
    const step = 'form[name="formMailForm-multistep_condition_test"]';
    const email = step + ' input[id$="-email-1"]';
    const note = step + ' textarea[id$="-poznamka-1"]';
    I.amOnPage('/apps/multistep-formular/items-conditions-tests.html');
    I.waitForVisible(step + ' input[id$="-priezvisko-1"]');
    I.fillField(step + ' input[id$="-priezvisko-1"]', 'Autotest');
    I.checkOption(step + ' input[value="lietadlo"]');
    I.checkOption(step + ' input[value="ine"]');
    I.waitForVisible(email + '[data-requirement-required="true"]');
    I.click('button[type="submit"]', step);
    I.waitForText('Email - povinné pole', 10, step);
    I.seeAttributesOnElements(email, { 'aria-invalid': 'true' });
    I.checkOption(step + ' input[value="MUZ"]');
    I.waitForVisible(email + '[aria-invalid="false"]');
    I.dontSee('Email - povinné pole', step);
    I.see('Poznamka - povinné pole', step);
    I.seeAttributesOnElements(note, { 'aria-invalid': 'true' });
});

Scenario('Reject HTML-inserted options and accept either individual radio in the Pohlavie group @current', async ({ I }) => {
    I.amOnPage('/apps/multistep-formular/for-screenshots.html');
    I.waitForVisible(form + ' #f1-meno-1');
    I.fillField('#f1-meno-1', 'AutotestForOptions');
    I.fillField('#f1-priezvisko-1', 'OptionsTest');
    // Selecting Hyundai reveals the conditional email field.
    I.checkOption('#f1-checkboxgroup-1-1');
    I.waitForVisible('#f1-email-1');
    I.fillField('#f1-email-1', 'options-autotest@example.com');
    I.checkOption('#f1-checkboxgroup-1-0');
    const fields = ['checkboxgroup-1', 'radiogroup-1', 'pohlavie-false'];
    await I.executeScript(({ form, fields }) => {
        for (const field of fields) {
            const original = document.querySelector(form + ' input[name="f1-' + field + '"]');
            const extra = original.cloneNode(false);
            extra.id = original.id + '-autotest';
            extra.value = 'unlisted-autotest';
            original.after(extra);
            extra.checked = true;
        }
    }, { form, fields });
    I.startRecordingTraffic();
    await submitAndCheckFieldErrors(I, form, fields);
    I.dontSeeElement('#f1-select-1');
    const errorId = await I.grabAttributeFrom(form + ' .cs-error-f1-pohlavie-false:not(:empty)', 'id');
    I.assertTrue(Boolean(errorId));
    for (const id of ['muz', 'zena']) {
        I.seeElement(form + ' #f1-pohlavie-false-' + id + '[aria-invalid="true"][aria-describedby~="' + errorId + '"]');
    }

    await I.executeScript(form => document.querySelectorAll(form + ' input[id$="-autotest"]').forEach(input => input.remove()), form);
    I.checkOption('#f1-radiogroup-1-1');
    I.checkOption('#f1-pohlavie-false-muz');
    I.click('button[type="submit"]', form);
    I.waitForVisible('#f1-select-1');
    I.click('[data-multistep-back-step]', form);
    I.waitForVisible('#f1-pohlavie-false-zena');
    I.seeCheckboxIsChecked('#f1-pohlavie-false-muz');
    I.checkOption('#f1-pohlavie-false-zena');
    I.click('button[type="submit"]', form);
    I.waitForVisible('#f1-select-1');

    await I.executeScript(() => document.querySelector('#f1-select-1').add(new Option('Autotest', 'unlisted-autotest')));
    I.selectOption('#f1-select-1', 'Autotest');
    await submitAndCheckFieldErrors(I, form, ['select-1']);
    I.stopRecordingTraffic();
});
