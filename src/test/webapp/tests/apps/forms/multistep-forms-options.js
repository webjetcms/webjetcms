Feature('apps.forms.multistep-forms-options').tag('@singlethread');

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

function openFirstStep(I) {
    I.amOnPage('/apps/multistep-formular/for-screenshots.html');
    I.waitForVisible(form + ' #f1-meno-1');
    I.fillField('#f1-meno-1', 'AutotestForOptions');
    I.fillField('#f1-priezvisko-1', 'OptionsTest');
    // Selecting Hyundai reveals the conditional email field.
    I.checkOption('#f1-checkboxgroup-1-1');
    I.waitForVisible('#f1-email-1');
    I.fillField('#f1-email-1', 'options-autotest@example.com');
    I.checkOption('#f1-checkboxgroup-1-0');
}

Scenario('Reject HTML-inserted options and accept either individual radio in the Pohlavie group @current', async ({ I }) => {
    openFirstStep(I);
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

const items = '#formItemsDataTable';
const choices = [['BA | Centrum', 'BA1'], ['Košice', 'KE|2'], ['Nitra, &#124;', 'NR,3']];
const inputs = '#DTE_Field_valueAsOptions';
const row = index => inputs + ' .options-input-row:nth-child(' + (index + 1) + ')';
const advanced = '#pills-dt-formItemsDataTable-advanced-tab';
let pipeLabel, pipeField, autocompleteLabel, autocompleteId;

function openItems(I, DT) {
    DT.addContext('formItems', '#formItemsDataTable_wrapper');
    I.amOnPage('/apps/form/admin/form-steps/?formName=Multistepform_screens');
    I.waitForElement('div.stepPreview #f1-meno-1', 15);
    DT.waitForLoader('formItemsDataTable');
}

async function checkOptions(I, selector) {
    I.waitForVisible(selector, 10);
    const options = await I.executeScript(selector =>
        Array.from(document.querySelector(selector).options, option => [option.text, option.value]), selector);
    I.assertDeepEqual(options, [['', ''], ...choices]);
}

function fillOptions(I, DT, DTE, type, name, options) {
    I.click(DT.btn.formItems_add_button);
    DTE.waitForEditor('formItemsDataTable');
    DTE.selectOption('fieldType', type);
    I.fillField('#DTE_Field_label .ql-editor', name);
    I.clickCss(advanced);
    options.forEach(([label, value], index) => {
        if (index > 0) I.clickCss(inputs + ' .options-add-btn');
        I.fillField(row(index) + ' .options-value-1', label);
        I.fillField(row(index) + ' .options-value-2', value);
    });
}

async function reopenField(I, DT, DTE, label) {
    if (await I.grabNumberOfVisibleElements(locate(items + ' tbody tr.selected').withText(label)) === 0) {
        I.click(locate(items + ' tbody td').withText(label));
    }
    I.waitForEnabled('#formItemsDataTable_wrapper button.buttons-edit', 5);
    I.click(DT.btn.formItems_edit_button);
    DTE.waitForEditor('formItemsDataTable');
}

Scenario('Save and reopen manual options with literal pipes twice', async ({ I, DT, DTE, login }) => {
    login('admin');
    openItems(I, DT);
    pipeLabel = 'Pipe autotest ' + I.getRandomText();
    fillOptions(I, DT, DTE, 'Výberový zoznam - select', pipeLabel, choices);
    I.checkOption(inputs + ' .options-empty-option-btn');

    for (let save = 0; save < 2; save++) {
        DTE.save('formItemsDataTable', true);
        I.waitForText(pipeLabel, 10, 'div.stepPreview');
        const id = await I.grabAttributeFrom(locate('div.stepPreview label').withText(pipeLabel), 'for');
        pipeField = id.replace(/^f1-/, '');
        await checkOptions(I, 'div.stepPreview #' + id);
        await reopenField(I, DT, DTE, pipeLabel);
        I.clickCss(advanced);
        I.seeCheckboxIsChecked(inputs + ' .options-empty-option-btn');
        const reopened = await I.executeScript(inputs =>
            Array.from(document.querySelectorAll(inputs + ' .options-input-row'), row =>
                Array.from(row.querySelectorAll('input'), input => input.value)), inputs);
        I.assertDeepEqual(reopened, choices);
    }
    DTE.cancel('formItemsDataTable');
});

Scenario('Show autocomplete only for the complete option value containing a pipe', async ({ I, DT, DTE, login }) => {
    login('admin');
    openItems(I, DT);
    autocompleteLabel = 'City autotest ' + I.getRandomText();
    fillOptions(I, DT, DTE, 'Automatické dopĺňanie - autocomplete', autocompleteLabel, [['Košice | mesto', 'KE|2']]);
    DTE.save('formItemsDataTable', true);
    I.waitForText(autocompleteLabel, 10, 'div.stepPreview');
    autocompleteId = await I.grabAttributeFrom(locate('div.stepPreview label').withText(autocompleteLabel), 'for');
    await reopenField(I, DT, DTE, autocompleteLabel);
    const table = 'datatableFieldDTE_Field_visibilityConditions';
    const value = '#' + table + '_modal select#DTE_Field_value';
    I.clickCss('#pills-dt-formItemsDataTable-visibilityConditions-tab');
    DT.waitForLoader(table);
    I.clickCss('#' + table + '_wrapper button.buttons-create');
    DTE.waitForEditor(table);
    DTE.selectOption('itemFormId', '(Krok 1) ' + pipeLabel);
    DTE.selectOption('operator', 'rovná sa');
    await checkOptions(I, value);
    I.selectOption(value, 'Košice');
    DTE.save(table);
    DT.waitForLoader(table);
    I.waitForElement('#' + table + ' tbody tr[id]', 10);
    DTE.cancel('formItemsDataTable');
});

Scenario('Validate and restore manual options with literal pipes', async ({ I }) => {
    I.assertTrue(Boolean(pipeField && autocompleteId), 'Run the editor scenarios first');
    openFirstStep(I);
    I.checkOption('#f1-radiogroup-1-1');
    I.checkOption('#f1-pohlavie-false-muz');
    const select = form + ' #f1-' + pipeField;
    const autocomplete = form + ' #' + autocompleteId;
    await checkOptions(I, select);
    I.waitForInvisible(autocomplete);
    I.startRecordingTraffic();
    for (const fragment of ['BA', 'KE', '2']) {
        await I.executeScript(({ select, fragment }) => {
            const field = document.querySelector(select);
            field.add(new Option('Autotest', fragment, false, true));
            field.dispatchEvent(new Event('change', { bubbles: true }));
        }, { select, fragment });
        I.assertEqual(await I.grabValueFrom(select), fragment);
        I.dontSeeElement(autocomplete);
        await submitAndCheckFieldErrors(I, form, [pipeField]);
    }
    I.stopRecordingTraffic();
    for (const [label, value] of choices) {
        I.selectOption(select, label);
        if (value === 'KE|2') {
            I.waitForVisible(autocomplete + '[data-ac-initialized="true"]', 10);
            I.fillField(autocomplete, 'kos');
            I.waitForText('Košice | mesto', 10, 'ul.ui-autocomplete');
            I.click(locate('ul.ui-autocomplete li').withText('Košice | mesto'));
            I.waitForValue(autocomplete, 'KE|2', 5);
        } else {
            I.waitForInvisible(autocomplete);
        }
        I.click('button[type="submit"]', form);
        I.waitForVisible('#f1-select-1');
        I.click('[data-multistep-back-step]', form);
        await checkOptions(I, select);
        I.assertEqual(await I.grabValueFrom(select), value);
        if (value === 'KE|2') I.waitForValue(autocomplete, 'KE|2', 5);
    }
});

async function removeField(I, DT, label) {
    if (!label) return;
    const field = locate(items + ' tbody tr').withText(label);
    if (await I.grabNumberOfVisibleElements(field) === 0) return;
    I.click(field.find('td:last-child'));
    I.seeNumberOfElements(items + ' tbody tr.selected', 1);
    I.see(label, items + ' tbody tr.selected');
    I.click(DT.btn.formItems_delete_button);
    I.waitForVisible('div.DTE_Action_Remove');
    I.click('Zmazať', 'div.DTE_Action_Remove');
    I.waitForInvisible('div.DTE_Action_Remove');
    DT.waitForLoader('formItemsDataTable');
    I.dontSee(label, items);
    I.dontSee(label, 'div.stepPreview');
}

Scenario('Clean up manual options with literal pipes', async ({ I, DT, login }) => {
    login('admin');
    openItems(I, DT);
    await removeField(I, DT, autocompleteLabel);
    await removeField(I, DT, pipeLabel);
});
