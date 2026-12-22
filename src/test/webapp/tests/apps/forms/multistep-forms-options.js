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

function openFirstStepInNewTab(I) {
    // CodeceptJS 3.6 leaves requestfinished listeners on the page after stopRecordingTraffic().
    // Keep each visit isolated so a single save is counted once even with restart: 'session'.
    I.openNewTab();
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
    openFirstStepInNewTab(I);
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
    I.closeCurrentTab();
});

const items = '#formItemsDataTable';
const submittedChoices = [['BA | Centrum', 'BA1'], ['Košice', 'KE|2'], ['Nitra, &#124;', 'NR,3'],
    ['Štart 09:30 | A', 'slot:AM|1'], ['&#58;', 'R&D'], ['Dvojbodka', ':']];
// Check literal entity values in the editor and DOM. The XSS filter rejects "&#" in submitted answers.
const choices = [...submittedChoices, ['R&D', '&#58;'], ['Zvislá čiara', '&#124;']];
const times = [['Ráno 09:30', 'AM'], ['Popoludnie', '14:00']];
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

async function checkOptions(I, selector, expected = choices) {
    I.waitForVisible(selector, 10);
    const options = await I.executeScript(selector =>
        Array.from(document.querySelector(selector).options, option => [option.text, option.value]), selector);
    I.assertDeepEqual(options, [['', ''], ...expected]);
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

async function saveAndGetPreviewId(I, DTE, label) {
    DTE.save('formItemsDataTable', true);
    I.waitForText(label, 10, 'div.stepPreview');
    return I.grabAttributeFrom(locate('div.stepPreview label').withText(label), 'for');
}

async function reopenField(I, DT, DTE, label) {
    if (await I.grabNumberOfVisibleElements(locate(items + ' tbody tr.selected').withText(label)) === 0) {
        I.click(locate(items + ' tbody td').withText(label));
    }
    I.waitForEnabled('#formItemsDataTable_wrapper button.buttons-edit', 5);
    I.click(DT.btn.formItems_edit_button);
    DTE.waitForEditor('formItemsDataTable');
}

async function reopenOptions(I, DT, DTE, label, expected) {
    await reopenField(I, DT, DTE, label);
    I.clickCss(advanced);
    I.seeCheckboxIsChecked(inputs + ' .options-empty-option-btn');
    const reopened = await I.executeScript(inputs =>
        Array.from(document.querySelectorAll(inputs + ' .options-input-row'), row =>
            Array.from(row.querySelectorAll('input'), input => input.value)), inputs);
    I.assertDeepEqual(reopened, expected);
}

Scenario('Save and reopen manual options with literal pipes twice', async ({ I, DT, DTE, login }) => {
    login('admin');
    openItems(I, DT);
    pipeLabel = 'Pipe autotest ' + I.getRandomText();
    fillOptions(I, DT, DTE, 'Výberový zoznam - select', pipeLabel, choices);
    I.checkOption(inputs + ' .options-empty-option-btn');

    for (let save = 0; save < 2; save++) {
        const id = await saveAndGetPreviewId(I, DTE, pipeLabel);
        pipeField = id.replace(/^f1-/, '');
        await checkOptions(I, 'div.stepPreview #' + id);
        await reopenOptions(I, DT, DTE, pipeLabel, choices);
    }
    DTE.cancel('formItemsDataTable');
});

Scenario('Show autocomplete only for the complete option value containing a pipe', async ({ I, DT, DTE, login }) => {
    login('admin');
    openItems(I, DT);
    autocompleteLabel = 'City autotest ' + I.getRandomText();
    fillOptions(I, DT, DTE, 'Automatické dopĺňanie - autocomplete', autocompleteLabel, [['Košice | mesto', 'KE|2']]);
    autocompleteId = await saveAndGetPreviewId(I, DTE, autocompleteLabel);
    await reopenField(I, DT, DTE, autocompleteLabel);
    await showWhenSelected(I, DT, DTE, pipeLabel, choices, 'Košice');
});

async function showWhenSelected(I, DT, DTE, label, options, selected) {
    const table = 'datatableFieldDTE_Field_visibilityConditions';
    const value = '#' + table + '_modal select#DTE_Field_value';
    I.clickCss('#pills-dt-formItemsDataTable-visibilityConditions-tab');
    DT.waitForLoader(table);
    I.clickCss('#' + table + '_wrapper button.buttons-create');
    DTE.waitForEditor(table);
    DTE.selectOption('itemFormId', '(Krok 1) ' + label);
    DTE.selectOption('operator', 'rovná sa');
    await checkOptions(I, value, options);
    I.selectOption(value, selected);
    DTE.save(table);
    DT.waitForLoader(table);
    I.waitForElement('#' + table + ' tbody tr[id]', 10);
    DTE.cancel('formItemsDataTable');
}

function goToNextStepAndBack(I) {
    I.click('button[type="submit"]', form);
    I.waitForVisible(form + ' #f1-select-1');
    // The rich text editor changes the position of the Back button when it loads.
    I.waitForVisible(form + ' .cleditorMain iframe');
    I.click('[data-multistep-back-step]', form);
}

Scenario('Validate and restore manual options with literal pipes', async ({ I }) => {
    I.assertTrue(Boolean(pipeField && autocompleteId), 'Run the editor scenarios first');
    openFirstStepInNewTab(I);
    I.checkOption('#f1-radiogroup-1-1');
    I.checkOption('#f1-pohlavie-false-muz');
    const select = form + ' #f1-' + pipeField;
    const autocomplete = form + ' #' + autocompleteId;
    await checkOptions(I, select);
    I.waitForInvisible(autocomplete);
    await rejectFragments(I, select, pipeField, autocomplete, ['BA', 'KE', '2']);
    for (const [label, value] of submittedChoices) {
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
        goToNextStepAndBack(I);
        await checkOptions(I, select);
        I.assertEqual(await I.grabValueFrom(select), value);
        if (value === 'KE|2') I.waitForValue(autocomplete, 'KE|2', 5);
    }
    I.closeCurrentTab();
});

async function rejectFragments(I, select, fieldId, dependent, fragments) {
    I.startRecordingTraffic();
    for (const fragment of fragments) {
        await I.executeScript(({ select, fragment }) => {
            const field = document.querySelector(select);
            field.add(new Option('Autotest', fragment, false, true));
            field.dispatchEvent(new Event('change', { bubbles: true }));
        }, { select, fragment });
        I.assertEqual(await I.grabValueFrom(select), fragment);
        I.dontSeeElement(dependent);
        await submitAndCheckFieldErrors(I, form, [fieldId]);
    }
    I.stopRecordingTraffic();
}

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

let timeLabel, detailsLabel;

async function checkTimesOnWebsite(I, id, details) {
    // Start a fresh visit after each configuration change. Only navigate to the next step and back.
    openFirstStepInNewTab(I);
    I.checkOption('#f1-radiogroup-1-1');
    I.checkOption('#f1-pohlavie-false-muz');
    const select = form + ' #' + id;
    await checkOptions(I, select, times);
    if (details) {
        I.waitForInvisible(details);
        await rejectFragments(I, select, id.replace(/^f1-/, ''), details, ['30:AM', '30', '14']);
    }
    for (const [label, value] of times) {
        I.selectOption(select, label);
        I.assertEqual(await I.grabValueFrom(select), value);
        if (details && value === '14:00') I.waitForVisible(details);
        if (details && value === 'AM') I.dontSeeElement(details);
        goToNextStepAndBack(I);
        await checkOptions(I, select, times);
        I.assertEqual(await I.grabValueFrom(select), value);
        I.seeTextEquals(label, select + ' option:checked');
        if (details && value === '14:00') I.waitForVisible(details);
    }
    I.closeCurrentTab();
}

Scenario('Preserve manual options with colons after creation and two unchanged saves', async ({ I, DT, DTE, login }) => {
    login('admin');
    openItems(I, DT);
    timeLabel = 'Čas autotest ' + I.getRandomText();
    fillOptions(I, DT, DTE, 'Výberový zoznam - select', timeLabel, times);
    I.checkOption(inputs + ' .options-empty-option-btn');
    for (let save = 0; save < 3; save++) {
        const id = await saveAndGetPreviewId(I, DTE, timeLabel);
        await checkOptions(I, 'div.stepPreview #' + id, times);
        // Add the dependency only after both unchanged saves, which would otherwise require confirmation.
        let details;
        if (save === 2) {
            detailsLabel = 'Detail autotest ' + I.getRandomText();
            fillOptions(I, DT, DTE, 'Automatické dopĺňanie - autocomplete', detailsLabel, [['Štart 09:30 | A', 'slot:AM|1']]);
            const detailsId = await saveAndGetPreviewId(I, DTE, detailsLabel);
            details = form + ' #' + detailsId;
            await reopenField(I, DT, DTE, detailsLabel);
            await showWhenSelected(I, DT, DTE, timeLabel, times, 'Popoludnie');
        }

        await checkTimesOnWebsite(I, id, details);
        openItems(I, DT);
        await reopenOptions(I, DT, DTE, timeLabel, times);
    }
    DTE.cancel('formItemsDataTable');
});

Scenario('Clean up manual options with colons', async ({ I, DT, login }) => {
    login('admin');
    openItems(I, DT);
    await removeField(I, DT, detailsLabel);
    await removeField(I, DT, timeLabel);
});
