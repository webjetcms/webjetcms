const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

for (const [file, prefix, widgetId] of [
    ['webapp/components/form/re_captcha.jsp', 'form2_', 2],
    ['java/sk/iway/iwcm/system/captcha/Captcha.java', '', 0]
]) {
    test(`${file} checks for a response without sending it for verification`, () => {
        const source = fs.readFileSync(path.resolve(__dirname, '../../../main', file), 'utf8')
            .replaceAll('<%=functionPrefix%>', prefix);
        const script = source.slice(source.indexOf('function isReCaptchaValid()'), source.indexOf(`var ${prefix}verifyCallback`));
        let response;
        const $ = selector => {
            assert.equal(selector, widgetId ? '#g-recaptcha-response-2' : '#g-recaptcha-response');
            return { val: () => response };
        };
        $.ajax = () => assert.fail('Only the final form submission should verify the response');
        const check = vm.runInNewContext(script + '\nisReCaptchaValid', { $, [prefix + 'reCaptchaWidgetId']: widgetId });

        assert.equal(check(), false);
        response = '';
        assert.equal(check(), false);
        response = '  ';
        assert.equal(check(), false);
        response = 'form-response';
        assert.equal(check(), true);
        assert.equal(check(), true);
    });
}
