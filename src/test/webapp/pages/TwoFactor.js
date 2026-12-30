const crypto = require('crypto');

function base32tohex(base32) {
	let base32chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
	let bits = '';
	let hex = '';
	for (let i = 0; i < base32.length; i++) {
		let val = base32chars.indexOf(base32.charAt(i).toUpperCase());
		bits += (Array(5).fill(0).join('') + val.toString(2)).slice(-5);
	}
	for (let i = 0; i < bits.length - 3; i += 4) {
		let chunk = bits.substr(i, 4);
		hex = hex + parseInt(chunk, 2).toString(16);
	}
	return hex;
}

function getOTP(secretValue) {
	var mssg = Buffer.from((Array(16).fill(0).join('') + (Math.floor(Date.now() / 30000)).toString(16)).slice(-16), 'hex');
	var key = Buffer.from(base32tohex(secretValue), 'hex');
	var hmac = crypto.createHmac('sha1', key);
	hmac.setEncoding('hex');
	hmac.update(mssg);
	hmac.end();
	hmac = hmac.read();
	return ((parseInt((hmac.substr(parseInt(hmac.slice(-1), 16) * 2, 8)), 16) & 2147483647) + '').slice(-6).padStart(6, '0');
}

// Keep the test account's enrollment data local to the test process.
async function confirmEnrollment(I) {
    I.waitForVisible('#qrImage img[alt="Scan me!"]', 10);
    const matches = await I.executeScript(() => {
        const uri = new URL(document.querySelector('#qrImage').title);
        return uri.protocol === 'otpauth:' && uri.searchParams.get('secret') === document.querySelector('#secret').textContent;
    });
    I.assertTrue(matches, 'The QR payload must match the displayed setup key');
    const key = await I.grabTextFrom('#secret');
    if (await I.grabNumberOfVisibleElements('#currentPassword') > 0) {
        I.fillField('#currentPassword', secret(I.getDefaultPassword()));
    }
    I.fillField('#newCode', secret(getOTP(key)));
    const saved = await I.usePlaywrightTo('confirm setup and wait for the server', async ({ page }) => {
        // Defer the popup's own close request until Playwright has read the response body.
        const popup = await page.opener();
        if (popup) await page.evaluate(() => {
            const close = window.close.bind(window);
            const checked = new Promise(resolve => { window.enrollmentChecked = resolve; });
            window.close = () => checked.then(close);
        });
        const [response] = await Promise.all([
            page.waitForResponse(response => response.url().endsWith('/admin/users/2factorauth') && response.request().method() === 'POST'),
            page.locator('#btnOk').click()
        ]);
        const success = response.ok() && await response.text() === '';
        if (popup) await page.evaluate(() => window.enrollmentChecked());
        return success;
    });
    if (!saved) throw new Error('Two-factor setup failed');
    return key;
}

module.exports = { confirmEnrollment, getOTP };
