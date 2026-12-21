const savePath = '/rest/v1/multistep-form/save-form';
const invalidOption = 'Zadaná hodnota v poli nie je platná.';

async function submitAndCheckFieldErrors(I, form, fields) {
    I.flushNetworkTraffics();
    I.click('button[type="submit"]', form);
    I.seeTraffic({ name: 'Save form step', url: savePath });
    const traffic = await I.grabRecordedNetworkTraffics();
    const saves = traffic.filter(entry => entry.url.includes(savePath + '?'));
    I.assertEqual(saves.length, 1);
    const { status, body } = saves[0].response;
    I.assertEqual(status, 200);
    I.assertEqual(body.code, 'VALIDATION_FAILED');
    I.assertFalse(Object.hasOwn(body, 'step-id'));
    for (const field of fields) {
        I.assertEqual(body.fieldErrors[field], invalidOption, field);
        const error = form + ' .cs-error-f1-' + field + ':not(:empty)';
        I.waitForText(invalidOption, 10, error);
        I.seeNumberOfElements(error, 1);
        I.seeNumberOfElements(error + ' li', 1);
    }
}

module.exports = { submitAndCheckFieldErrors };
