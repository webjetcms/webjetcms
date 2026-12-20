const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { test, before, after } = require("node:test");
const { chromium } = require("playwright");

const source = fs.readFileSync(path.resolve(__dirname, "../../../main/webapp/apps/form/mvc/multistep-form.js"), "utf8")
    .replace(/^export /gm, "");
const stylesheet = fs.readFileSync(path.resolve(__dirname, "../../../main/webapp/apps/form/mvc/default.css"), "utf8");
let browser;

before(async () => { browser = await chromium.launch({ headless: true }); });
after(async () => { await browser?.close(); });

/** Creates real form controllers with isolated HTTP fixtures and no jQuery dependency. */
async function createPage(t, additionalFields = () => "", visibilityConditions = {}, trimFieldIds = [], requirementConditions = {}, validateOnBlur = true) {
    const page = await browser.newPage();
    t.after(() => page.close());
    await page.route("**/*", async route => {
        const request = route.request();
        const url = new URL(request.url());
        if (url.pathname === "/") {
            return route.fulfill({ contentType: "text/html", body: `<style>${stylesheet}</style><div id="multistep-form-wrapper-first"></div><div id="multistep-form-wrapper-second"></div>` });
        }
        if (url.pathname.endsWith("/get-step")) {
            const prefix = request.headers()["x-csrf-token"] === "first" ? "f1-" : "f2-";
            return route.fulfill({ json: {
                domIdPrefix: prefix,
                lastStep: false,
                validateOnBlur,
                trimFieldIds,
                visibilityConditions,
                requirementConditions,
                html: `<form action="/rest/v1/multistep-form/save-form">
                    <div class="form-group">
                        <label for="${prefix}email">Email</label>
                        <input id="${prefix}email" name="${prefix}email" aria-describedby="${prefix}help">
                        <span id="${prefix}help">Use your work email.</span>
                        <div class="cs-error cs-error-${prefix}email"></div>
                    </div>
                    <div class="form-group">
                        <label for="${prefix}message">Message</label>
                        <textarea id="${prefix}message" name="${prefix}message"></textarea>
                        <div class="cs-error cs-error-${prefix}message"></div>
                    </div>
                    ${additionalFields(prefix)}
                    <input id="${prefix}external" aria-label="Externally validated field" aria-invalid="true">
                </form>`
            } });
        }
        if (url.pathname.endsWith("/validate-field")) {
            const values = request.postDataJSON();
            const fieldErrors = values.email && !values.email.includes("@") ? { email: "Email is invalid." } : {};
            return route.fulfill({ json: { fieldErrors } });
        }
        return route.abort();
    });
    await page.goto("https://multistep-form.test/");
    await page.addScriptTag({ content: source });
    await page.evaluate(async () => {
        window.firstForm = new MultistepForm({ csrf: "first", formName: "contact", stepId: 1 });
        window.secondForm = new MultistepForm({ csrf: "second", formName: "contact", stepId: 1 });
        await firstForm.loadStep("contact", 1);
        await secondForm.loadStep("contact", 1);
    });
    return page;
}

for (const success of [true, false]) {
    test(`submission displays the ${success ? "success" : "error"} page inline and focuses its content`, async t => {
        const page = await createPage(t);
        const html = "<h2>Submission result</h2><p>Managed page content.</p>";
        await page.route("**/save-form?*", route => route.fulfill({
            status: success ? 200 : 400,
            json: success
                ? { "form-name": "contact", "step-id": -1, thankYouHtml: html }
                : { err_msg: "Email delivery failed.", end_try: false, errorHtml: html }
        }));
        await page.evaluate(async () => {
            await firstForm.showGlobalErr({ err_msg: "Previous error." });
            await firstForm.doValidationAndSave({
                preventDefault() {},
                currentTarget: document.querySelector("#multistep-form-wrapper-first form")
            });
        });

        const wrapper = page.locator("#multistep-form-wrapper-first");
        const content = wrapper.locator(success ? ".multistep-thankyou-container" : ".multistep-error-container");
        assert.equal(page.url(), "https://multistep-form.test/");
        assert.equal(await content.innerHTML(), html);
        assert.equal(await content.evaluate(element => element === document.activeElement), true);
        assert.equal(await wrapper.locator("form").count(), 0);
        assert.equal(await wrapper.locator(".alert-danger").isVisible(), false);
        assert.equal(await wrapper.locator(".alert-success").isVisible(), false);
        assert.equal(await page.locator("#multistep-form-wrapper-second form").count(), 1);
    });
}

test("failed submission still follows the error redirect when inline content is disabled", async t => {
    const page = await createPage(t);
    await page.route("**/error.html", route => route.fulfill({ contentType: "text/html", body: "Error page" }));
    await page.route("**/save-form?*", route => route.fulfill({
        status: 400, json: { err_msg: "Email delivery failed.", err_redirect: "/error.html" }
    }));
    await Promise.all([
        page.waitForURL("**/error.html"),
        page.evaluate(() => firstForm.doValidationAndSave({
            preventDefault() {}, currentTarget: document.querySelector("#multistep-form-wrapper-first form")
        }))
    ]);
    assert.equal(page.url(), "https://multistep-form.test/error.html");
});

for (const errorHtml of [undefined, "   "]) {
    test(`failed submission with ${errorHtml === undefined ? "missing" : "blank"} inline content shows the error message`, async t => {
        const page = await createPage(t);
        await page.route("**/save-form?*", route => route.fulfill({
            status: 400, json: { err_msg: "Email delivery failed.", end_try: true, errorHtml }
        }));
        await page.evaluate(() => firstForm.doValidationAndSave({
            preventDefault() {}, currentTarget: document.querySelector("#multistep-form-wrapper-first form")
        }));
        const wrapper = page.locator("#multistep-form-wrapper-first");
        assert.equal(page.url(), "https://multistep-form.test/");
        assert.equal(await wrapper.locator(".alert-danger").isVisible(), true);
        assert.equal(await wrapper.locator(".alert-danger li").textContent(), "Email delivery failed.");
        assert.equal(await wrapper.locator(".alert-success").isVisible(), false);
        assert.equal(await wrapper.locator("form").count(), 0);
    });
}

test("blur errors have a live region, preserve help text and clear invalid state without moving focus", async t => {
    const page = await createPage(t);
    const error = page.locator(".cs-error-f1-email");
    const email = page.locator("#f1-email");
    assert.equal(await error.getAttribute("aria-live"), "polite");
    assert.equal(await error.getAttribute("aria-atomic"), "true");
    assert.equal(await error.textContent(), "");
    const errorId = await error.getAttribute("id");
    assert.ok(errorId);

    await email.fill("invalid");
    await email.press("Tab");
    await page.waitForFunction(() => document.querySelector(".cs-error-f1-email").textContent.includes("Email is invalid."));
    assert.equal(await email.getAttribute("aria-invalid"), "true");
    assert.equal(await email.getAttribute("aria-describedby"), `f1-help ${errorId}`);
    assert.equal(await page.evaluate(() => document.activeElement.id), "f1-message");
    assert.equal(await page.locator("#f2-email").getAttribute("aria-invalid"), null);

    await email.fill("visitor@example.com");
    await email.press("Tab");
    await page.waitForFunction(() => document.querySelector("#f1-email").getAttribute("aria-invalid") === "false");
    assert.equal(await error.textContent(), "");
    assert.equal(await email.getAttribute("aria-describedby"), `f1-help ${errorId}`);
    assert.equal(await page.evaluate(() => document.activeElement.id), "f1-message");
});

test("blur validation keeps prefix-like logical field IDs separate from ordinary IDs", async t => {
    const page = await createPage(t, prefix => `
        <div class="form-group">
            <label for="${prefix}team-1">Team</label>
            <input id="${prefix}team-1" name="${prefix}team-1">
            <div class="cs-error cs-error-${prefix}team-1"></div>
        </div>
        <div class="form-group">
            <label for="${prefix}f1-team-1">F1 team</label>
            <input id="${prefix}f1-team-1" name="${prefix}f1-team-1">
            <div class="cs-error cs-error-${prefix}f1-team-1"></div>
        </div>`);
    const firstWrapper = page.locator("#multistep-form-wrapper-first");
    const ordinary = firstWrapper.locator("#f1-team-1");
    const prefixed = firstWrapper.locator("#f1-f1-team-1");
    const requests = [];
    await page.route("**/validate-field?*", route => {
        const request = route.request();
        const fieldId = new URL(request.url()).searchParams.get("field-id");
        const values = request.postDataJSON();
        requests.push({ fieldId, values });
        return route.fulfill({ json: { fieldErrors: { [fieldId]: "F1 team is invalid." } } });
    });

    await prefixed.fill("invalid");
    const response = page.waitForResponse("**/validate-field?*");
    await prefixed.press("Tab");
    await response;
    await page.waitForFunction(() => firstForm._fieldValidationRequests.size === 0);

    assert.deepEqual(requests, [{ fieldId: "f1-team-1", values: { "f1-team-1": "invalid" } }]);
    assert.equal(await ordinary.getAttribute("aria-invalid"), null, "A prefix-like logical ID must not target an ordinary field");
    assert.equal(await firstWrapper.locator(".cs-error-f1-team-1").textContent(), "");
    assert.equal(await prefixed.getAttribute("aria-invalid"), "true");
    assert.equal(await firstWrapper.locator(".cs-error-f1-f1-team-1").textContent(), "F1 team is invalid.");
});

test("submission errors reset independently across form instances and after a step reload", async t => {
    const page = await createPage(t);
    await page.evaluate(async () => {
        const response = { fieldErrors: { email: "Email is invalid.", message: "Message is required." } };
        await firstForm.postSaveAction(response);
        await firstForm.postSaveAction(response);
        await secondForm.postSaveAction(response);
    });
    const errorIds = await page.locator(".cs-error").evaluateAll(elements => elements.map(element => element.id));
    assert.equal(new Set(errorIds).size, 4, "Error IDs must be unique across form instances");
    const descriptions = (await page.locator("#f1-email").getAttribute("aria-describedby")).split(" ");
    assert.equal(descriptions.length, 2, "Repeated validation must not duplicate error references");

    await page.evaluate(() => firstForm.hideErrors());
    for (const field of ["email", "message"]) {
        assert.equal(await page.locator(`#f1-${field}`).getAttribute("aria-invalid"), "false");
        assert.equal(await page.locator(`.cs-error-f1-${field}`).textContent(), "");
        assert.equal(await page.locator(`#f2-${field}`).getAttribute("aria-invalid"), "true");
    }
    assert.equal(await page.locator("#f1-external").getAttribute("aria-invalid"), "true", "Clearing form errors must preserve unrelated validation state");

    await page.evaluate(async () => {
        await firstForm.loadStep("contact", 2);
        await firstForm.postSaveAction({ fieldErrors: { email: "Email is invalid." } });
    });
    const emailErrorId = await page.locator(".cs-error-f1-email").getAttribute("id");
    assert.equal(await page.locator("#f1-email").getAttribute("aria-describedby"), `f1-help ${emailErrorId}`);
    assert.equal(await page.locator("#f1-email").getAttribute("aria-invalid"), "true");
});

test("visibility and submitted values use the configured trimming while drafts keep spaces", async t => {
    const page = await createPage(t, prefix => `<div class="form-group">
        <input id="${prefix}region">
    </div>`, { region: { conditions: [{ fieldId: "message", value: "SK" }] } }, ["message"]);
    const region = page.locator("#f1-region");
    const message = page.locator("#f1-message");
    await region.waitFor({ state: "hidden" });
    await page.locator("#f1-email").fill(" user@example.com ");
    await message.fill(" SK ");
    await region.click();
    await region.fill("BA");
    assert.equal(await message.inputValue(), " SK ");
    assert.deepEqual(await page.evaluate(() => {
        const form = firstForm.wrapper.querySelector("form");
        const { message, email, region } = firstForm._collectStepValues(form).result;
        const draft = firstForm._collectStepValues(form, true).result.message;
        return { message, email, region, draft };
    }), { message: "SK", email: " user@example.com ", region: "BA", draft: " SK " });
    await message.fill("SK\u00a0");
    await region.waitFor({ state: "hidden" });
});

test("disabled choices are ignored on submit and in conditions but preserved in drafts", async t => {
    const empty = ["country", "city", "consent", "delivery"].map(fieldId => ({ fieldId, operator: "empty" }));
    const page = await createPage(t, prefix => `
        <select name="${prefix}country" disabled><option selected>SK</option></select>
        <select name="${prefix}city"><option disabled selected>BA</option><option>KE</option></select>
        <select multiple name="${prefix}regions">
            <option selected>SK</option><option disabled selected>CZ</option>
            <optgroup disabled><option selected>DE</option></optgroup>
        </select>
        <input type="checkbox" name="${prefix}consent" checked disabled value="yes">
        <fieldset disabled><input type="radio" name="${prefix}delivery" checked value="home"></fieldset>
        <input name="${prefix}reference" readonly value="123">
        <button type="submit">Next</button>
        <button type="button" data-multistep-back-step="1">Back</button>`,
        { email: { conditions: empty } }, [], { email: { conditions: [{ fieldId: "regions", value: "SK" }] } });
    await page.route("**/save-form?*", route => route.fulfill({ json: { "form-name": "contact", "step-id": 2 } }));
    await page.route("**/save-draft?*", route => route.fulfill({ json: { success: true } }));

    const wrapper = page.locator("#multistep-form-wrapper-first");
    const submit = page.waitForRequest("**/save-form?*");
    await wrapper.getByText("Next").click();
    assert.deepEqual((await submit).postDataJSON(), { email: "", message: "", regions: ["SK"], reference: "123", external: "" });
    await page.waitForFunction(() => firstForm.stepId === 2);
    assert.equal(await page.locator("#f1-email").isVisible(), true);
    assert.equal(await page.locator("#f1-email").getAttribute("data-requirement-required"), "true");

    const back = page.waitForRequest("**/save-draft?*");
    await wrapper.getByText("Back").click();
    const draft = (await back).postDataJSON();
    assert.equal(draft.country, "SK");
    assert.equal(draft.city, "BA");
    assert.deepEqual(draft.regions, ["SK", "CZ", "DE"]);
    assert.deepEqual(draft.consent, ["yes"]);
    assert.deepEqual(draft.delivery, ["home"]);
});

test("empty choices are ignored in conditions across steps and preserved in submissions and drafts", async t => {
    const inSlovakia = { conditions: [{ fieldId: "country", value: "SK" }] };
    const page = await createPage(t, prefix => `
        <select multiple name="${prefix}country">
            <option value=""></option><option value="&nbsp;"></option><option>SK</option>
        </select>
        <input type="checkbox" name="${prefix}channels" checked value="">
        <input type="checkbox" name="${prefix}channels" checked value=" ">
        <input type="checkbox" name="${prefix}channels" checked value=" email ">
        <button type="submit">Next</button>`,
        { email: inSlovakia }, [], { message: { conditions: [{ fieldId: "channels", value: " email " }] } });
    await page.emulateMedia({ reducedMotion: "reduce" });
    const country = page.locator('[name="f1-country"]');
    const email = page.locator("#f1-email");
    await email.waitFor({ state: "hidden" });
    await country.selectOption(["\u00a0", "SK"]);
    assert.equal(await email.isVisible(), false, "Java treats a non-breaking space as a value");
    await country.selectOption(["", "SK"]);
    assert.equal(await email.isVisible(), true);
    assert.equal(await page.locator("#f1-message").getAttribute("data-requirement-required"), "true");

    const draft = await page.evaluate(() => firstForm._collectStepValues(firstForm.wrapper.querySelector("form"), true).result);
    assert.deepEqual(draft.country, ["", "SK"]);
    assert.deepEqual(draft.channels, ["", " ", " email "]);

    await page.route("**/save-form?*", route => route.fulfill({ json: { "form-name": "contact", "step-id": 2 } }));
    await page.route("**/get-step?*", route => route.fulfill({ json: {
        domIdPrefix: "f1-", visibilityConditions: { district: inSlovakia },
        html: '<form><div class="form-group"><input id="f1-district"></div></form>'
    } }));
    await page.locator("#f1-message").fill("Hello");
    const submit = page.waitForRequest("**/save-form?*");
    await page.locator("#multistep-form-wrapper-first").getByText("Next").click();
    const submitted = (await submit).postDataJSON();
    assert.deepEqual(submitted.country, draft.country);
    assert.deepEqual(submitted.channels, draft.channels);
    await page.locator("#f1-district").waitFor({ state: "attached" });
    assert.equal(await page.locator("#f1-district").isVisible(), true);
});

for (const clear of [false, true]) {
    test(`hidden drafts preserve ${clear ? "cleared defaults" : "raw text and exact choices"} per form instance`, async t => {
        const show = { conditions: [{ fieldId: "mode", value: "show" }] };
        const fields = ["message", "team", "consent", "packages", "regions", "city", "delivery:1", "captcha"];
        const page = await createPage(t, prefix => `
            <input id="${prefix}mode" value="show">
            <div class="form-group"><select id="${prefix}team"><option></option><option selected>N</option></select></div>
            <div class="form-group"><input type="checkbox" name="${prefix}consent" value="yes" checked></div>
            <div class="form-group"><input type="checkbox" name="${prefix}packages" value="A,B" checked>
                <input type="checkbox" name="${prefix}packages" value="0" checked></div>
            <div class="form-group"><select multiple id="${prefix}regions">
                <option selected>A,B</option><option selected>Žilina</option></select></div>
            <div class="form-group"><input id="${prefix}city" class="autocomplete" value="ZA"></div>
            <div class="form-check"><input type="radio" name="${prefix}delivery" value="pickup"></div>
            <div class="form-check"><input type="radio" name="${prefix}delivery" value="courier" checked></div>
            <div class="form-group"><input id="${prefix}captcha" name="wjcaptcha" value="token"></div>
            <button type="submit">Next</button>`,
            Object.fromEntries(fields.map(id => [id, show])), ["message"]);
        await page.locator("#f1-message").fill("  Žilina, 0\n  ");
        if (clear) {
            await page.locator("#f1-message").fill("");
            await page.locator("#f1-team").selectOption("");
            await page.locator("#f1-regions").selectOption([]);
            for (const box of await page.locator('#multistep-form-wrapper-first input[type="checkbox"]').all()) await box.uncheck();
            await page.locator("#f1-city").fill("");
            await page.locator('[name="f1-delivery"][value="pickup"]').check();
        }
        await page.locator("#f1-mode").fill("hide");
        await page.route("**/save-form?*", route => route.fulfill({ json: { "form-name": "contact", "step-id": 2 } }));
        const request = page.waitForRequest("**/save-form?*");
        await page.locator("#multistep-form-wrapper-first button").click();
        const { draftValues, ...answers } = (await request).postDataJSON();
        assert.deepEqual(draftValues, clear
            ? { message: "", team: "", consent: [], packages: [], regions: [], city: "" }
            : { message: "  Žilina, 0\n  ", team: "N", consent: ["yes"], packages: ["A,B", "0"], regions: ["A,B", "Žilina"], city: "ZA", delivery: ["courier"] });
        assert.deepEqual(answers, { email: "", external: "", mode: "hide", ...(clear ? { delivery: "pickup" } : {}) });
        await page.waitForFunction(() => firstForm.stepId === 2);
        assert.deepEqual(await page.evaluate(() => firstForm.submittedValues), answers);
        assert.deepEqual(await page.evaluate(() => secondForm.submittedValues), {});
        assert.equal(await page.locator("#f2-team").inputValue(), "N");
    });
}

test("multiple selects preserve exact choices across submission, drafts and conditional visibility", async t => {
    const page = await createPage(t);
    let savedValues = { choices: "a,b" };
    let draftValues = {};
    await page.route("**/get-step?*", route => {
        if (new URL(route.request().url()).searchParams.get("step-id") !== "2") return route.fallback();
        return route.fulfill({ json: {
            domIdPrefix: "f1-", savedValues, draftValues,
            visibilityConditions: { details: { conditions: [{ fieldId: "choices", value: "a,b,Second" }] } },
            html: `<form action="/rest/v1/multistep-form/save-form">
                <select multiple name="f1-choices"><option value="a,b">First</option><option selected>Second</option></select>
                <select id="f1-country"><option>SK</option></select>
                <div class="form-group"><input id="f1-details"></div>
                <button type="button" data-multistep-back-step="1">Back</button>
                <button type="submit">Next</button>
            </form>`
        } });
    });
    await page.route("**/save-form?*", route => {
        savedValues = route.request().postDataJSON();
        return route.fulfill({ json: { "form-name": "contact", "step-id": 3 } });
    });
    await page.route("**/save-draft?*", route => {
        draftValues = route.request().postDataJSON();
        return route.fulfill({ json: { success: true } });
    });
    const openStep = () => page.evaluate(() => firstForm.loadStep("contact", 2));
    const choices = page.locator('[name="f1-choices"]');
    const selected = () => choices.evaluate(el => Array.from(el.selectedOptions, option => option.value));
    const back = async () => {
        await page.getByText("Back", { exact: true }).click();
        await page.locator("#f1-email").waitFor();
    };

    await openStep();
    assert.deepEqual(await selected(), ["a,b"]);
    await choices.selectOption(["a,b", "Second"]);
    await page.getByText("Next", { exact: true }).click();
    await page.locator("#f1-email").waitFor();
    assert.deepEqual(savedValues.choices, ["a,b", "Second"]);
    assert.equal(savedValues.country, "SK");

    await openStep();
    assert.deepEqual(await selected(), ["a,b", "Second"]);
    await page.locator("#f1-details").waitFor({ state: "visible" });
    await back();
    assert.deepEqual(draftValues.choices, ["a,b", "Second"]);
    await openStep();
    await choices.selectOption([]);
    await page.locator("#f1-details").waitFor({ state: "hidden" });
    await back();
    assert.deepEqual(draftValues.choices, []);
    await openStep();
    assert.deepEqual(await selected(), []);
});

test("hiding a checked contract removes the invoice option until the customer switches back", async t => {
    const hasContract = { conditions: [{ fieldId: "contract", value: "yes" }] };
    const page = await createPage(t, prefix => `
        <div class="form-group"><select id="${prefix}customer">
            <option value="person">Person</option><option value="company">Company</option>
        </select></div>
        <div class="form-group"><input type="checkbox" name="${prefix}contract" value="yes"></div>
        <div class="form-group">
            <div class="form-check"><input type="radio" name="${prefix}payment" value="card"></div>
            <div class="form-check"><input type="radio" name="${prefix}payment" value="invoice"></div>
        </div>`, {
        "payment:1": hasContract,
        contract: { conditions: [{ fieldId: "customer", value: "company" }] }
    }, [], { email: hasContract });
    const customer = page.locator("#f1-customer");
    const contract = page.locator('[name="f1-contract"]');
    const invoice = page.locator('[name="f1-payment"][value="invoice"]');
    const email = page.locator("#f1-email");
    const answers = () => page.evaluate(() => firstForm._collectStepValues(firstForm.wrapper.querySelector("form")).result);

    await customer.selectOption("company");
    await contract.check();
    await invoice.check();
    assert.equal(await email.getAttribute("data-requirement-required"), "true");

    await customer.selectOption("person");
    await contract.waitFor({ state: "hidden" });
    await invoice.waitFor({ state: "hidden" });
    assert.equal(await page.locator('[name="f1-payment"][value="card"]').isVisible(), true);
    assert.equal(await email.getAttribute("data-requirement-required"), null);
    const person = await answers();
    assert.equal(person.contract, undefined);
    assert.equal(person.payment, undefined);

    await customer.selectOption("company");
    await invoice.waitFor({ state: "visible" });
    assert.equal(await contract.isChecked(), true);
    assert.equal(await invoice.isChecked(), true);
    assert.equal((await answers()).payment, "invoice");
    assert.equal(await email.getAttribute("data-requirement-required"), "true");
});

test("an empty condition ignores a hidden company name and reacts when it returns", async t => {
    const page = await createPage(t, prefix => `
        <div class="form-group"><input type="checkbox" name="${prefix}invoice" value="yes"></div>
        <div class="form-group"><input id="${prefix}company"></div>
        <div class="form-group"><input id="${prefix}companyReason"></div>`, {
        company: { conditions: [{ fieldId: "invoice", value: "yes" }] },
        companyReason: { conditions: [{ fieldId: "company", operator: "empty" }] }
    });
    const invoice = page.locator('[name="f1-invoice"]');
    const company = page.locator("#f1-company");
    const reason = page.locator("#f1-companyReason");
    await invoice.check();
    await company.fill("Example");
    await reason.waitFor({ state: "hidden" });
    await invoice.uncheck();
    await company.waitFor({ state: "hidden" });
    await reason.fill("Private purchase");
    const answers = await page.evaluate(() => firstForm._collectStepValues(firstForm.wrapper.querySelector("form")).result);
    assert.equal(answers.company, undefined);
    assert.equal(answers.companyReason, "Private purchase");
    await invoice.check();
    await reason.waitFor({ state: "hidden" });
    assert.equal(await company.inputValue(), "Example");
});

// The heading is a separate fragment, outside each option's visibility wrapper.
function choiceHeading(name, title) {
    return `<div data-mf-heading="${name}"><div class="form-group mt-3">
        <label class="first-time"><strong>${title}</strong><span data-mf-mark><span class="text-danger requirement-mark">&nbsp;*</span></span></label>
    </div></div>`;
}

function choice(name, type, value, required = true) {
    return `<div class="form-check">
        <input class="${required ? "required " : ""}form-check-input" id="${name}-${value}" name="${name}" type="${type}" value="${value}" aria-describedby="${name}-${value}-hint">
        <label for="${name}-${value}" class="form-check-label">${value}</label>
        <div class="form-hint" id="${name}-${value}-hint">Hint</div><div class="help-block cs-error cs-error-${name}"></div>
    </div>`;
}

function requiredErrors(...ids) {
    return {
        fieldErrors: Object.fromEntries(ids.map(id => [id, "Bitte auswählen."])),
        fieldErrorDetails: Object.fromEntries(ids.map(id => [id, { type: "required" }]))
    };
}

async function assertFieldError(page, name, message, index = -1) {
    const errors = page.locator(".cs-error-" + name);
    const texts = await errors.allTextContents();
    assert.ok(texts.length > 0);
    const activeIndex = index === -1 ? texts.length - 1 : index;
    assert.deepEqual(texts, texts.map((_, i) => i === activeIndex ? message : ""), name);
    const controls = page.locator(`[name="${name}"], [id="${name}"]`);
    const invalid = await controls.evaluateAll(inputs => inputs.map(input => input.getAttribute("aria-invalid")));
    assert.ok(invalid.length > 0);
    assert.deepEqual(invalid, invalid.map(() => String(Boolean(message))), name);
    if (message || texts.length > 1) {
        const ids = await errors.evaluateAll(nodes => nodes.map(node => node.id));
        if (message) {
            assert.ok(ids[activeIndex]);
            assert.equal(await errors.nth(index).isVisible(), true);
        }
        const descriptions = await controls.evaluateAll(inputs => inputs.map(input => input.getAttribute("aria-describedby") || ""));
        for (const description of descriptions) {
            const references = description.split(/\s+/).filter(id => ids.includes(id));
            assert.deepEqual(references, message ? [ids[activeIndex]] : [], name);
        }
    }
}

test("only a change from required to optional releases missing values and their empty format errors", async t => {
    const required = { conditions: [{ fieldId: "country", value: "SK" }] };
    const page = await createPage(t, p => `
        <select id="${p}country"><option>SK</option><option>CZ</option><option>AT</option></select>
        <div class="form-group"><label>Services</label>
            <input type="checkbox" name="${p}services" value="0"><input type="checkbox" name="${p}services" value="A,B">
            <div class="cs-error cs-error-${p}services"></div></div>
        ${choiceHeading(p + "confirm", "Confirmation")}${choice(p + "confirm", "checkbox", "Yes")}`,
        {}, [], { email: required, message: required, services: required, confirm: required }, false);
    const country = page.locator("#f1-country");
    const result = requiredErrors("email", "services", "confirm");
    result.fieldErrors.email = "Missing\nFormat";
    result.fieldErrorDetails.email.remaining = "Format";
    result.fieldErrors.message = "Enter a valid address.";
    result.fieldErrorDetails.message = { type: "format" };
    await page.locator("#f1-message").fill("invalid");
    await page.evaluate(async data => {
        await firstForm.postSaveAction(data);
        await secondForm.postSaveAction(data);
    }, result);
    await country.selectOption("SK");
    await assertFieldError(page, "f1-email", "MissingFormat");
    await country.focus();
    await country.selectOption("CZ");
    for (const id of ["email", "services", "confirm"]) await assertFieldError(page, "f1-" + id, "");
    await assertFieldError(page, "f2-confirm", "Bitte auswählen.");
    await assertFieldError(page, "f1-message", "Enter a valid address.");
    assert.equal(await page.evaluate(() => document.activeElement.id), "f1-country");
    assert.equal(await page.locator("#f1-external").getAttribute("aria-invalid"), "true");
    await country.selectOption("AT");
    await assertFieldError(page, "f1-message", "Enter a valid address.");
    await country.selectOption("SK");
    await assertFieldError(page, "f1-services", "");
    assert.equal(await page.locator("#f1-confirm-Yes").getAttribute("aria-required"), "true");
    await page.evaluate(data => firstForm.postSaveAction(data), result);
    await page.locator("#f1-email").fill("bad");
    await country.selectOption("CZ");
    await assertFieldError(page, "f1-email", "Format");
});

test("releasing a requirement preserves rejected options and errors without a server reason", async t => {
    const rule = { conditions: [{ fieldId: "mode", value: "on" }] };
    const page = await createPage(t, p => `
        <select id="${p}mode"><option>on</option><option>off</option><option>other</option></select>
        <div class="form-group"><select id="${p}region"><option>Rejected</option></select>
            <div class="cs-error cs-error-${p}region"></div></div>`,
        {}, [], { region: rule, email: rule, message: rule });
    await page.evaluate(() => firstForm.postSaveAction({
        fieldErrors: { region: "Check value.", email: "Check value." },
        fieldErrorDetails: { region: { type: "invalidOption" } }
    }));
    const mode = page.locator("#f1-mode");
    await mode.selectOption("off");
    await assertFieldError(page, "f1-region", "Check value.");
    await assertFieldError(page, "f1-email", "Check value.");
    // A blur check may still enforce the static requirement on an already optional field.
    await page.evaluate(() => firstForm._showFieldError("message", "Required.", { type: "required" }));
    await mode.selectOption("other");
    await assertFieldError(page, "f1-message", "Required.");
});

test("correcting choices with blur disabled preserves unrelated errors, help, focus and form isolation", async t => {
    const page = await createPage(t, p => `
        ${choiceHeading(p + "confirm", "Confirmation")}${choice(p + "confirm", "checkbox", "Yes")}
        ${choiceHeading(p + "delivery", "Delivery")}${choice(p + "delivery", "radio", "Home")}
        ${choice(p + "delivery", "radio", "Office")}
        <input type="checkbox" id="${p}consent" value="true"><div class="cs-error cs-error-${p}consent"></div>
        <input type="radio" name="${p}client" value=""><input type="radio" name="${p}client" value="0">
        <div class="cs-error cs-error-${p}client"></div>
        <input type="checkbox" name="${p}services" value="A,B"><input type="checkbox" name="${p}services" value="0">
        <div class="cs-error cs-error-${p}services"></div>`, {}, [], {}, false);
    const result = requiredErrors("confirm", "delivery", "consent", "client", "services");
    await page.evaluate(async data => {
        await firstForm.loadStep("contact", 1);
        await firstForm.postSaveAction(data);
        await firstForm.postSaveAction(data);
        await secondForm.postSaveAction(data);
        await firstForm.showGlobalErr({ err_msg: "Keep this warning." });
    }, result);
    const home = page.locator("#f1-delivery-Home");
    const active = page.locator(".cs-error-f1-delivery:not(:empty)");
    const errorId = await active.getAttribute("id");
    assert.equal(await home.getAttribute("aria-describedby"), "mf-heading-f1-delivery f1-delivery-Home-hint " + errorId);
    assert.equal(await active.getAttribute("aria-live"), "polite");
    assert.equal(await active.getAttribute("aria-atomic"), "true");
    await page.locator('[name="f1-client"][value=""]').check();
    await assertFieldError(page, "f1-client", "Bitte auswählen.");
    for (const [id, selector] of [["services", '[name="f1-services"][value="A,B"]'], ["delivery", "#f1-delivery-Office"],
        ["client", '[name="f1-client"][value="0"]'], ["consent", "#f1-consent"], ["confirm", "#f1-confirm-Yes"]]) {
        await assertFieldError(page, "f1-" + id, "Bitte auswählen.");
        const control = page.locator(selector);
        await control.focus();
        await control.press("Space");
        await assertFieldError(page, "f1-" + id, "");
        assert.equal(await control.evaluate(el => document.activeElement === el), true);
    }
    assert.equal(await home.getAttribute("aria-describedby"), "mf-heading-f1-delivery f1-delivery-Home-hint");
    assert.equal(await page.evaluate(() => firstForm._invalidFields.size), 0);
    assert.equal(await page.locator("#multistep-form-wrapper-first .alert-danger li").textContent(), "Keep this warning.");
    await assertFieldError(page, "f2-delivery", "Bitte auswählen.");
});

for (const multiple of [false, true]) {
    test(`only available nonempty select options resolve required errors (multiple=${multiple})`, async t => {
        const page = await createPage(t, p => `
            <select id="${p}region" ${multiple ? "multiple" : ""}>
                <option value=""></option><option disabled>X</option><option hidden>Y</option>
                <option>0</option><option>A,B</option>
            </select><div class="cs-error cs-error-${p}region"></div>`);
        const select = page.locator("#f1-region");
        await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("region"));
        for (const value of ["", "X", "Y"]) {
            await select.evaluate((el, value) => {
                el.value = value;
                el.dispatchEvent(new Event("change", { bubbles: true }));
            }, value);
            await assertFieldError(page, "f1-region", "Bitte auswählen.");
        }
        await select.selectOption(multiple ? ["0", "A,B"] : "0");
        await assertFieldError(page, "f1-region", "");
        for (const type of ["invalidOption", undefined]) {
            await page.evaluate(type => firstForm.postSaveAction({
                fieldErrors: { region: "Server rule." }, fieldErrorDetails: type ? { region: { type } } : undefined
            }), type);
            await select.selectOption("A,B");
            await assertFieldError(page, "f1-region", "Server rule.");
        }
    });
}

test("hiding the last option clears the shared radio error and showing it again retains the draft", async t => {
    const visible = { conditions: [{ fieldId: "mode", value: "both" }] };
    const page = await createPage(t, p => `
        <select id="${p}mode"><option>both</option><option>one</option><option>none</option></select>
        ${choiceHeading(p + "delivery", "Delivery")}${choice(p + "delivery", "radio", "Home")}
        ${choice(p + "delivery", "radio", "Office")}`, {
        "delivery:0": visible, "delivery:1": { conditions: [{ fieldId: "mode", operator: "not_equals", value: "none" }] }
    });
    const mode = page.locator("#f1-mode");
    const home = page.locator("#f1-delivery-Home");
    await home.check();
    await mode.selectOption("one");
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("delivery"));
    await home.dispatchEvent("change");
    await assertFieldError(page, "f1-delivery", "Bitte auswählen.");
    await mode.selectOption("none");
    await mode.selectOption("both");
    await assertFieldError(page, "f1-delivery", "");
    assert.equal(await home.isChecked(), true);
});

async function createConditionalRadioPage(t) {
    const page = await createPage(t, p => `
        <select id="${p}mode"><option>both</option><option>one</option></select>
        ${choiceHeading(p + "delivery", "Delivery")}${choice(p + "delivery", "radio", "Home")}
        ${choice(p + "delivery", "radio", "Office")}`, {
        "delivery:0": { conditions: [{ fieldId: "mode", value: "both" }] }
    });
    return {
        page,
        mode: page.locator("#f1-mode"),
        home: page.locator("#f1-delivery-Home"),
        office: page.locator("#f1-delivery-Office")
    };
}

test("restoring a checked radio clears the required error while its sibling stays visible", async t => {
    const { page, mode, home, office } = await createConditionalRadioPage(t);
    await home.check();
    for (let attempt = 0; attempt < 2; attempt++) {
        await mode.selectOption("one");
        await home.waitFor({ state: "hidden" });
        assert.equal(await home.isChecked(), true);
        assert.equal(await office.isVisible(), true);
        assert.equal(await office.isChecked(), false);
        await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("delivery", "email"));
        await assertFieldError(page, "f1-delivery", "Bitte auswählen.", 1);

        await mode.focus();
        await mode.selectOption("both");
        await assertFieldError(page, "f1-delivery", "");
        assert.equal(await home.isVisible(), true);
        assert.equal(await home.isChecked(), true);
        assert.equal(await office.isVisible(), true);
        assert.equal(await office.isChecked(), false);
        assert.equal(await home.getAttribute("aria-describedby"), "mf-heading-f1-delivery f1-delivery-Home-hint");
        assert.equal(await office.getAttribute("aria-describedby"), "mf-heading-f1-delivery f1-delivery-Office-hint");
        assert.equal(await page.evaluate(() => document.activeElement.id), "f1-mode");
        await assertFieldError(page, "f1-email", "Bitte auswählen.");
    }
});

test("the required error stays when the restored radio is unchecked, unavailable or blank", async t => {
    const { page, mode, home } = await createConditionalRadioPage(t);
    for (const state of [{ checked: false }, { disabled: true }, { hidden: true }, { value: "" }, { value: " " }]) {
        await mode.selectOption("one");
        await home.evaluate((input, state) => {
            Object.assign(input, { checked: true, disabled: false, hidden: false, value: "Home" }, state);
        }, state);
        await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("delivery"));
        await mode.selectOption("both");
        await assertFieldError(page, "f1-delivery", "Bitte auswählen.", 1);
    }
});

test("restoring a checked radio preserves independent server errors on the group", async t => {
    const { page, mode, home } = await createConditionalRadioPage(t);
    await home.check();
    for (const detail of [{ type: "required", remaining: "Server rule." }, { type: "invalidOption" }, { type: "format" }, undefined]) {
        await mode.selectOption("one");
        await page.evaluate(response => firstForm.postSaveAction(response), {
            fieldErrors: { delivery: detail?.remaining ? "Select delivery.\nServer rule." : "Server rule." },
            fieldErrorDetails: detail ? { delivery: detail } : {}
        });
        await mode.selectOption("both");
        await assertFieldError(page, "f1-delivery", "Server rule.", 1);
    }
});

test("one live error follows the last visible radio without losing descriptions, focus or server reasons", async t => {
    const values = ["A", "B", "C"];
    const page = await createPage(t, p => choiceHeading(p + "delivery", "Delivery")
        + values.map(value => choice(p + "delivery", "radio", value)).join(""),
        Object.fromEntries(values.map((value, i) => ["delivery:" + i, {
            conditions: [{ fieldId: "message", operator: "contains", value }]
        }])));
    const message = page.locator("#f1-message");
    const errors = page.locator(".cs-error-f1-delivery");
    const result = requiredErrors("delivery");
    result.fieldErrors.delivery = "Select delivery.\nCheck region.";
    result.fieldErrorDetails.delivery.remaining = "Check region.";
    await message.fill("ABC");
    await page.evaluate(data => firstForm.postSaveAction(data), result);
    await message.focus();
    const list = await errors.last().locator("ul").elementHandle();
    for (const visible of ["ABC", "BC", "AC", "AB", "A", "C", "ABC"]) {
        await message.fill(visible);
        const index = values.indexOf(visible.at(-1));
        await assertFieldError(page, "f1-delivery", "Select delivery.Check region.", index);
        const active = errors.nth(index);
        assert.deepEqual(await active.locator("li").allTextContents(), ["Select delivery.", "Check region."]);
        assert.equal(await active.evaluate((el, original) => el.firstElementChild === original, list), true);
        const id = await active.getAttribute("id");
        for (const value of values) {
            const radio = page.locator("#f1-delivery-" + value);
            assert.equal(await radio.getAttribute("aria-describedby"), `mf-heading-f1-delivery f1-delivery-${value}-hint ${id}`);
        }
        assert.equal(await page.evaluate(() => document.activeElement.id), "f1-message");
    }
    await message.fill("A");
    await page.locator("#f1-delivery-A").check();
    await assertFieldError(page, "f1-delivery", "Check region.", 0);
    await message.fill("");
    await page.locator("#f1-delivery-A").waitFor({ state: "hidden" });
    await assertFieldError(page, "f1-delivery", "");
    await message.fill("ABC");
    await assertFieldError(page, "f1-delivery", "");
});

test("separated radios and a second group each have one error in document order on repeated submissions", async t => {
    const page = await createPage(t, p => `
        ${choiceHeading(p + "delivery", "Delivery")}${choice(p + "delivery", "radio", "Home")}
        <input id="${p}note"><div class="cs-error cs-error-${p}note"></div>
        ${choice(p + "delivery", "radio", "Office")}
        ${choiceHeading(p + "payment", "Payment")}${choice(p + "payment", "radio", "Card")}
        ${choice(p + "payment", "radio", "Cash")}
        <button type="button" data-multistep-back-step="1">Back</button>`);
    await page.setViewportSize({ width: 320, height: 480 });
    await page.emulateMedia({ reducedMotion: "reduce" });
    const data = requiredErrors("payment", "delivery");
    data.fieldErrors.delivery = "Choose delivery.";
    await page.evaluate(() => firstForm.loadStep("contact", 2));
    await page.evaluate(response => firstForm.postSaveAction(response), {
        ...data, fieldErrors: { ...data.fieldErrors, note: "Note required." }
    });
    assert.equal(await page.locator(".cs-error-f1-note:focus").count(), 1);
    await page.locator("#f1-delivery-Home").check();
    await assertFieldError(page, "f1-note", "Note required.");
    await page.evaluate(() => firstForm.loadStep("contact", 2));
    for (let attempt = 0; attempt < 2; attempt++) {
        await page.evaluate(response => firstForm.postSaveAction(response), data);
        await assertFieldError(page, "f1-delivery", "Choose delivery.");
        await assertFieldError(page, "f1-payment", "Bitte auswählen.");
        assert.equal(await page.locator(".cs-error:not(:empty)").count(), 2);
        assert.equal(await page.locator(".cs-error-f1-delivery:focus[tabindex='-1']").count(), 1);
    }
    const ids = await page.locator(".cs-error").evaluateAll(nodes => nodes.map(node => node.id));
    assert.equal(new Set(ids).size, ids.length);
    await page.locator("#f1-delivery-Office").check();
    await assertFieldError(page, "f1-delivery", "");
    await assertFieldError(page, "f1-payment", "Bitte auswählen.");
    await page.route("**/save-draft?*", route => route.fulfill({ json: { success: true } }));
    await page.locator("#multistep-form-wrapper-first button").click();
    await page.waitForFunction(() => String(firstForm.stepId) === "1");
    assert.equal(await page.locator(".cs-error:not(:empty)").count(), 0);
    await page.evaluate(response => firstForm.postSaveAction(response), data);
    await assertFieldError(page, "f1-payment", "Bitte auswählen.");
});

async function createDeliveryPage(t, requirements, visibility = {}) {
    const page = await createPage(t, p => `
        <select id="${p}city"><option>BA</option><option>KE</option><option>NR</option></select>
        ${choiceHeading(p + "delivery", "Delivery")}${choice(p + "delivery", "radio", "Home")}
        ${choice(p + "delivery", "radio", "Office")}`, visibility, [], requirements);
    return {
        page,
        city: page.locator("#f1-city"),
        mark: page.locator('[data-mf-heading="f1-delivery"] .requirement-mark:visible')
    };
}

for (const index of [0, 1]) {
    test(`radio ${index} becoming optional keeps the error until its required sibling is hidden`, async t => {
        const { page, city, mark } = await createDeliveryPage(t,
            { ["delivery:" + index]: { conditions: [{ fieldId: "city", value: "BA" }] } },
            { ["delivery:" + (1 - index)]: { conditions: [{ fieldId: "message", operator: "empty" }] } });
        await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("delivery"));
        await city.selectOption("KE");
        assert.equal(await mark.count(), 1);
        await assertFieldError(page, "f1-delivery", "Bitte auswählen.");

        await page.locator("#f1-message").fill("hide");
        assert.equal(await mark.count(), 0);
        await assertFieldError(page, "f1-delivery", "");
        await page.locator("#f1-message").fill("");
        assert.equal(await mark.count(), 1);
        await assertFieldError(page, "f1-delivery", "");
    });
}

test("switching which radio requires a choice preserves the shared error", async t => {
    const { page, city, mark } = await createDeliveryPage(t, {
        "delivery:0": { conditions: [{ fieldId: "city", value: "BA" }] },
        "delivery:1": { conditions: [{ fieldId: "city", value: "KE" }] }
    });
    assert.equal(await mark.count(), 1);
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("delivery"));
    for (const value of ["KE", "BA", "NR"]) {
        await city.selectOption(value);
        assert.equal(await mark.count(), value === "NR" ? 0 : 1);
        await assertFieldError(page, "f1-delivery", value === "NR" ? "" : "Bitte auswählen.");
    }
});

test("visibility and radio requirements apply the preceding AND/OR operator in order", async t => {
    const rule = { conditions: [
        { fieldId: "city", value: "BA", joinOperator: "OR" },
        { fieldId: "city", value: "KE", joinOperator: "AND" },
        { fieldId: "email", operator: "not_empty" }
    ] };
    const { page, city, mark } = await createDeliveryPage(t, { "delivery:0": rule, "delivery:1": rule }, { message: rule });
    const message = page.locator("#f1-message");
    await message.waitFor({ state: "hidden" });
    assert.equal(await mark.count(), 0);
    await page.locator("#f1-email").fill("user@example.com");
    for (const value of ["BA", "KE", "NR"]) {
        await city.selectOption(value);
        await message.waitFor({ state: value === "NR" ? "hidden" : "visible" });
        assert.equal(await mark.count(), value === "NR" ? 0 : 1);
    }
});

test("standalone radios with a shared error slot clear it when the group becomes optional", async t => {
    const required = { conditions: [{ fieldId: "email", operator: "empty" }] };
    const page = await createPage(t, p => `
        ${choiceHeading(p + "delivery", "Delivery")}
        <div class="form-check"><input type="radio" name="${p}delivery" value="Home"></div>
        <div class="form-check"><input type="radio" name="${p}delivery" value="Office"></div>
        <div class="cs-error cs-error-${p}delivery"></div>`,
        { "delivery:0": { conditions: [{ fieldId: "message", operator: "empty" }] } }, [],
        { "delivery:0": required, "delivery:1": required });
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("delivery"));
    await page.locator("#f1-message").fill("hide");
    await assertFieldError(page, "f1-delivery", "Bitte auswählen.");
    await page.locator("#f1-email").fill("user@example.com");
    await assertFieldError(page, "f1-delivery", "");
});

for (const type of ["invalidOption", undefined]) {
    test(`headingless radios preserve ${type || "processor"} errors when the only visible option changes`, async t => {
        const page = await createPage(t, p => `
            <template data-mf-heading="${p}delivery"><span data-mf-mark>*</span></template>
            ${choice(p + "delivery", "radio", "Home")}${choice(p + "delivery", "radio", "Office")}`, {
            "delivery:0": { conditions: [{ fieldId: "message", operator: "empty" }] },
            "delivery:1": { conditions: [{ fieldId: "message", operator: "not_empty" }] }
        });
        const data = { fieldErrors: { delivery: "Check delivery." }, fieldErrorDetails: type ? { delivery: { type } } : {} };
        const mode = page.locator("#f1-message");
        await page.evaluate(response => firstForm.postSaveAction(response), data);
        for (const value of ["office", ""]) {
            await mode.fill(value);
            const index = value ? 1 : 0;
            await assertFieldError(page, "f1-delivery", "Check delivery.", index);
            await page.evaluate(response => firstForm.postSaveAction(response), data);
            await assertFieldError(page, "f1-delivery", "Check delivery.", index);
            assert.equal(await page.locator(".cs-error-f1-delivery").nth(index).evaluate(el => el === document.activeElement), true);
        }
        await page.locator("#f1-delivery-Home").check();
        await assertFieldError(page, "f1-delivery", "Check delivery.", 0);
    });
}

test("autocomplete clears an error only on selection of the suggested value, not typing the label", async t => {
    const outsideCity = { conditions: [{ fieldId: "city", operator: "not_equals", value: "ZA" }] };
    const page = await createPage(t, p => `
        <input id="${p}city" class="form-control" data-ac-url="/cities">
        <div class="cs-error cs-error-${p}city"></div>`, { message: outsideCity }, [], { email: outsideCity }, false);
    for (const script of ["jquery.min.js", "jqui/jquery-ui-core.min.js"]) {
        await page.addScriptTag({ path: path.resolve(__dirname, "../../../main/webapp/components/_common/javascript", script) });
    }
    await page.route("**/cities?*", route => route.fulfill({ json: [{ label: "Žilina", value: "ZA" }] }));
    await page.evaluate(async result => {
        await firstForm._initAutocompleteFields();
        result.fieldErrors.city = "Select a city.";
        result.fieldErrorDetails.city = { type: "invalidOption" };
        await firstForm.postSaveAction(result);
    }, requiredErrors("email", "message"));
    const city = page.locator("#f1-city");
    await city.fill("Žilina");
    await assertFieldError(page, "f1-city", "Select a city.");
    await assertFieldError(page, "f1-email", "Bitte auswählen.");
    await page.locator(".ui-autocomplete").getByText("Žilina").click({ timeout: 4000 });
    assert.equal(await city.inputValue(), "ZA");
    await assertFieldError(page, "f1-city", "");
    await assertFieldError(page, "f1-email", "");
    await assertFieldError(page, "f1-message", "");
});

test("one blur sends one request after repeatedly loading the same step", async t => {
    const page = await createPage(t);
    const requests = await page.evaluate(async () => {
        await firstForm.loadStep("contact", 1);
        await firstForm.loadStep("contact", 1);
        const fetch = window.fetch;
        let count = 0;
        window.fetch = (...args) => {
            count++;
            return fetch(...args);
        };
        const email = document.querySelector("#f1-email");
        email.value = "bad";
        email.focus();
        email.blur();
        window.fetch = fetch;
        return count;
    });
    assert.equal(requests, 1);
    await page.waitForSelector('#f1-email[aria-invalid="true"]');
    await assertFieldError(page, "f1-email", "Email is invalid.");
});

test("a filled email still shows its pending format error after becoming optional", async t => {
    const rule = { conditions: [{ fieldId: "notify", value: "yes" }] };
    const page = await createPage(t, p => `<input type="checkbox" id="${p}notify" name="${p}notify" value="yes" checked>`,
        {}, [], { email: rule });
    const email = page.locator("#f1-email");
    assert.equal(await email.getAttribute("data-requirement-required"), "true");

    // The same click blurs the email and releases its requirement before the format check returns.
    let sendResponse;
    const delay = new Promise(resolve => { sendResponse = resolve; });
    await page.route("**/validate-field?*", async route => {
        await delay;
        await route.fulfill({ json: {
            fieldErrors: { email: "Email is invalid." },
            fieldErrorDetails: { email: { type: "format" } }
        } });
    });
    await email.fill("invalid");
    await page.locator("#f1-notify").uncheck();
    assert.equal(await email.getAttribute("data-requirement-required"), null);
    sendResponse();

    await page.waitForSelector('#f1-email[aria-invalid="true"]', { timeout: 5000 });
    await assertFieldError(page, "f1-email", "Email is invalid.");
});

for (const action of ["optional", "hide", "edit", "reload", "next", "back"]) {
    test(`a late blur response is ignored after ${action}`, async t => {
        const rule = { conditions: [{ fieldId: "mode", value: "on" }] };
        const page = await createPage(t, p => `<select id="${p}mode"><option>on</option><option>off</option></select>`,
            action === "hide" ? { email: rule } : {}, [], { email: rule });
        const state = await page.evaluate(async action => {
            if (action === "back") await firstForm.loadStep("contact", 2);
            const email = document.querySelector("#f1-email");
            const mode = document.querySelector("#f1-mode");
            const fetch = window.fetch;
            let finish;
            // Deliver the response even if the request was cancelled.
            window.fetch = () => new Promise(resolve => { finish = resolve; });
            const pending = firstForm._validateFieldOnBlur(email.form, email);
            window.fetch = fetch;
            const controller = firstForm._fieldValidationRequests.get("email");
            if (action === "edit") {
                email.value = "new";
                email.dispatchEvent(new Event("input", { bubbles: true }));
            } else if (action === "optional" || action === "hide") {
                for (const value of ["off", "on", "off"]) {
                    mode.value = value;
                    mode.dispatchEvent(new Event("change", { bubbles: true }));
                }
            } else {
                await firstForm.loadStep("contact", { reload: 1, next: 2, back: 1 }[action]);
            }
            finish({ ok: true, json: () => ({ fieldErrors: { email: "Outdated." } }) });
            await pending;
            return [controller.signal.aborted, firstForm._fieldValidationRequests.size, firstForm._invalidFields.size];
        }, action);
        assert.deepEqual(state, [true, 0, 0]);
        assert.equal(await page.locator(".cs-error-f1-email").textContent(), "");
    });
}

test("unconditional radio options retain one heading and distinct accessible names", async t => {
    const page = await createPage(t, prefix => choiceHeading(prefix + "delivery", "Delivery")
        + choice(prefix + "delivery", "radio", "Home") + choice(prefix + "delivery", "radio", "Office"));
    const form = page.locator("#multistep-form-wrapper-first");
    const home = form.getByRole("radio", { name: "Home", exact: true });
    const office = form.getByRole("radio", { name: "Office", exact: true });
    await home.check();
    await home.press("ArrowDown");
    assert.equal(await office.isChecked(), true);
    assert.equal(await form.locator(".requirement-mark:visible").count(), 1);
    assert.equal(await home.getAttribute("aria-describedby"), "mf-heading-f1-delivery f1-delivery-Home-hint");
    assert.equal(await office.getAttribute("aria-describedby"), "mf-heading-f1-delivery f1-delivery-Office-hint");
});

function checkboxWithHeading(name, value, label, html = label, required = false) {
    return `<div class="col"><div data-mf-heading="${name}" data-mf-checkbox-label="${label}">
        <h3>${html}<span data-mf-mark${required ? "" : " hidden"}><b class="requirement-mark">*</b></span></h3></div>
        ${choice(name, "checkbox", value, required)}</div>`;
}

test("checkboxes with different links keep their own headings when visibility and requirements change", async t => {
    const page = await createPage(t, p =>
        checkboxWithHeading(p + "mail", "Mail", "Podmienky", '<a href="/mail">Podmienky</a>') +
        checkboxWithHeading(p + "sms", "SMS", "Podmienky", '<a href="/sms">Podmienky</a>'), {
        mail: { conditions: [{ fieldId: "message", operator: "empty" }] },
        sms: { conditions: [{ fieldId: "message", operator: "not_equals", value: "none" }] }
    }, [], {
        mail: { conditions: [{ fieldId: "email", operator: "empty" }] },
        sms: { conditions: [{ fieldId: "email", operator: "not_empty" }] }
    });
    const form = page.locator("#multistep-form-wrapper-first");
    const email = form.locator("#f1-email");
    const message = form.locator("#f1-message");
    const check = async (visible, required) => {
        for (const [id, value] of [["mail", "Mail"], ["sms", "SMS"]]) {
            const box = form.locator(`#f1-${id}-${value}`);
            const heading = form.locator(`[data-mf-heading="f1-${id}"]`);
            const state = visible.includes(id) ? "visible" : "hidden";
            await box.waitFor({ state, timeout: 2000 });
            await heading.locator(`a[href="/${id}"]`).waitFor({ state, timeout: 2000 });
            const descriptions = (await box.getAttribute("aria-describedby")).split(/\s+/);
            assert.deepEqual(descriptions.filter(ref => ref.startsWith("mf-heading-")), [`mf-heading-f1-${id}`]);
            assert.ok(descriptions.includes(`f1-${id}-${value}-hint`));
            assert.equal(await box.getAttribute("aria-required"), String(required === id));
            assert.equal(await heading.locator(".requirement-mark:visible").count(), Number(required === id));
        }
    };

    await check(["mail", "sms"], "mail");
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("mail"));
    await assertFieldError(page, "f1-mail", "Bitte auswählen.");
    await message.fill("hide mail");
    await check(["sms"], null);
    await assertFieldError(page, "f1-mail", "");
    await email.fill("user@example.com");
    await check(["sms"], "sms");
    await message.fill("none");
    await check([], null);
    await message.fill("");
    await check(["mail", "sms"], "sms");
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("sms"));
    await assertFieldError(page, "f1-sms", "Bitte auswählen.");
    await email.fill("");
    await check(["mail", "sms"], "mail");
    await assertFieldError(page, "f1-sms", "");
});

test("checkbox headings share only matching links and follow the first visible matching option", async t => {
    const label = "Podmienky a cenník";
    const terms = '<a href="/terms">Podmienky</a>';
    const basic = `${terms} a <a href="/basic" title="Cenník">cenník</a>`;
    const page = await createPage(t, p =>
        checkboxWithHeading(p + "plain", "Plain", label) +
        checkboxWithHeading(p + "bold", "Bold", label, "<strong>Podmienky</strong> a cenník") +
        checkboxWithHeading(p + "basic", "Basic", label, basic) +
        checkboxWithHeading(p + "plus", "Plus", label, `${terms} a <a href="/plus" title="Cenník">cenník</a>`) +
        checkboxWithHeading(p + "copy", "Copy", label, `${terms} a <a title="Cenník" href="/basic"><strong>cenník</strong></a>`) +
        checkboxWithHeading(p + "tab", "Tab", label, `${terms} a <a href="/basic" title="Cenník" target="_blank">cenník</a>`),
        { basic: { conditions: [{ fieldId: "message", operator: "empty" }] } }, [],
        { copy: { conditions: [{ fieldId: "email", operator: "not_empty" }] } });
    const form = page.locator("#multistep-form-wrapper-first");
    const headings = () => form.locator("[data-mf-heading]:visible").evaluateAll(nodes => nodes.map(node => node.dataset.mfHeading));
    const copy = form.locator("#f1-copy-Copy");
    const mark = form.locator('label[for="f1-copy-Copy"] .requirement-mark:visible');

    assert.deepEqual(await headings(), ["f1-plain", "f1-basic", "f1-plus", "f1-tab"]);
    assert.match(await copy.getAttribute("aria-describedby"), /mf-heading-f1-basic/);
    await form.locator("#f1-email").fill("user@example.com");
    assert.equal(await mark.count(), 1);
    await form.locator("#f1-message").fill("hide basic");
    await form.locator("#f1-basic-Basic").waitFor({ state: "hidden" });
    assert.deepEqual(await headings(), ["f1-plain", "f1-plus", "f1-copy", "f1-tab"]);
    assert.match(await copy.getAttribute("aria-describedby"), /mf-heading-f1-copy/);
    assert.equal(await mark.count(), 1);
});

test("same-label checkboxes share the first visible heading and keep individual required marks", async t => {
    const whenEmpty = fieldId => ({ conditions: [{ fieldId, operator: "empty" }] });
    const visibility = {
        contactMail: whenEmpty("message"),
        contactSMS: { conditions: [{ fieldId: "message", operator: "not_equals", value: "hide all" }] }
    };
    const requirement = { conditions: [{ fieldId: "email", value: "sms" }] };
    const page = await createPage(t, p =>
        checkboxWithHeading(p + "contactMail", "E-mail", "Spôsob kontaktu") +
        checkboxWithHeading(p + "contactSMS", "SMS", "Spôsob kontaktu"), visibility, [], { contactSMS: requirement });
    const form = page.locator("#multistep-form-wrapper-first");
    const headings = form.getByRole("heading", { name: /Spôsob kontaktu/ });
    const mail = form.getByRole("checkbox", { name: "E-mail", exact: true });
    const sms = form.locator("#f1-contactSMS-SMS");
    const smsMark = form.locator('label[for="f1-contactSMS-SMS"] .requirement-mark:visible');

    assert.equal(await headings.count(), 1);
    assert.equal(await form.locator('[data-mf-heading="f1-contactMail"] h3').isVisible(), true);
    assert.match(await sms.getAttribute("aria-describedby"), /mf-heading-f1-contactMail/);
    assert.equal(await form.locator(".requirement-mark:visible").count(), 0);

    await form.locator("#f1-email").fill("sms");
    assert.equal(await mail.getAttribute("aria-required"), "false");
    assert.equal(await sms.getAttribute("aria-required"), "true");
    assert.equal(await smsMark.count(), 1);
    assert.equal(await form.locator(".requirement-mark:visible").count(), 1);

    const message = form.locator("#f1-message");
    await message.fill("hide mail");
    await mail.waitFor({ state: "hidden" });
    assert.equal(await headings.count(), 1);
    assert.equal(await form.locator('[data-mf-heading="f1-contactSMS"] h3').isVisible(), true);
    assert.match(await sms.getAttribute("aria-describedby"), /mf-heading-f1-contactSMS/);
    assert.equal(await smsMark.count(), 1);

    await form.locator("#f1-email").fill("");
    assert.equal(await sms.getAttribute("aria-required"), "false");
    assert.equal(await smsMark.count(), 0);
    await message.fill("hide all");
    await sms.waitFor({ state: "hidden" });
    assert.equal(await headings.count(), 0);
    await message.fill("");
    assert.equal(await headings.count(), 1);
    assert.equal(await form.locator('[data-mf-heading="f1-contactMail"] h3').isVisible(), true);
});

test("a standalone checkbox uses one conditional mark on its heading and keeps its hidden draft", async t => {
    const page = await createPage(t, prefix =>
        choiceHeading(prefix + "confirm", "Confirmation") + choice(prefix + "confirm", "checkbox", "Yes"),
        { confirm: { conditions: [{ fieldId: "message", operator: "empty" }] } }, [],
        { confirm: { conditions: [{ fieldId: "email", operator: "not_empty" }] } });
    const checkbox = page.locator("#f1-confirm-Yes");
    const heading = page.locator('[data-mf-heading="f1-confirm"]');
    const email = page.locator("#f1-email");
    const message = page.locator("#f1-message");
    const marks = heading.locator(".requirement-mark:visible");
    assert.equal(await marks.count(), 0);
    for (const required of [true, false, true]) {
        await email.fill(required ? "user@example.com" : "");
        assert.equal(await marks.count(), Number(required));
        assert.equal(await page.locator('label[for="f1-confirm-Yes"] .requirement-mark').count(), 0);
        assert.equal(await checkbox.getAttribute("aria-required"), String(required));
    }
    assert.equal(await heading.locator("strong").innerText(), "Confirmation");
    assert.equal(await heading.locator(".text-danger.requirement-mark").count(), 1);
    assert.equal(await page.locator('[data-mf-heading="f2-confirm"] .requirement-mark:visible').count(), 0);
    await page.locator('label[for="f1-confirm-Yes"]').click();
    assert.equal(await checkbox.isChecked(), true);
    await message.fill("hide");
    await checkbox.waitFor({ state: "hidden" });
    assert.equal(await heading.isVisible(), false);
    assert.equal(await page.locator("#f1-confirm-Yes-hint").isVisible(), false);
    assert.equal(await page.locator("#f2-confirm-Yes").isVisible(), true);
    const values = () => page.evaluate(() => firstForm._collectStepValues(firstForm.wrapper.querySelector("form")));
    const hidden = await values();
    assert.equal(hidden.result.confirm, undefined);
    assert.deepEqual(hidden.draftValues.confirm, ["Yes"]);
    await email.fill("");
    await message.fill("");
    assert.equal(await heading.isVisible(), true);
    assert.equal(await marks.count(), 0);
    assert.equal((await values()).result.confirm, "Yes");
    assert.equal(await page.getByRole("checkbox", { name: "Yes", exact: true }).count(), 2);
    assert.match(await checkbox.getAttribute("aria-describedby"), /f1-confirm-Yes-hint/);
    await checkbox.press("Space");
    assert.equal(await checkbox.isChecked(), false);
});

test("separated radio options share a heading while either option is visible", async t => {
    const page = await createPage(t, prefix => `<div class="row">
        <div class="col">${choiceHeading(prefix + "delivery", "Delivery")}${choice(prefix + "delivery", "radio", "Home")}</div>
        <div class="col"><div class="form-group"><input id="${prefix}other"></div></div>
        <div class="col">${choice(prefix + "delivery", "radio", "Office")}</div>
    </div>`, {
        "delivery:0": { conditions: [{ fieldId: "message", operator: "contains", value: "home" }] },
        "delivery:1": { conditions: [{ fieldId: "message", operator: "contains", value: "office" }] }
    }, [], { delivery: { conditions: [{ fieldId: "email", operator: "empty" }] } });
    const heading = page.locator('[data-mf-heading="f1-delivery"]');
    const home = page.locator("#f1-delivery-Home");
    const office = page.locator("#f1-delivery-Office");
    const message = page.locator("#f1-message");
    await office.waitFor({ state: "hidden" });
    assert.equal(await heading.isVisible(), false);
    for (const value of ["office", "home office", "home", "", "office"]) {
        await message.fill(value);
        for (const [input, option] of [[home, "home"], [office, "office"]]) {
            await input.waitFor({ state: value.includes(option) ? "visible" : "hidden", timeout: 2000 });
        }
        assert.equal(await heading.isVisible(), Boolean(value));
        assert.equal(await heading.locator(".requirement-mark:visible").count(), Number(Boolean(value)));
        assert.equal(await page.locator(".form-check-label .requirement-mark").count(), 0);
        assert.equal(await page.locator("#f1-other").isVisible(), true);
    }
    await page.locator('label[for="f1-delivery-Office"]').click();
    assert.equal(await office.isChecked(), true);
    await page.locator("#f1-email").fill("user@example.com");
    assert.equal(await heading.locator(".requirement-mark:visible").count(), 0);
    assert.equal(await office.getAttribute("data-requirement-required"), null);
    assert.equal(await page.locator('[data-mf-heading="f2-delivery"]').isVisible(), false);
});

test("a custom optional checkbox retains its hint and marker across rapid visibility changes", async t => {
    const page = await createPage(t, prefix => `
        <div data-mf-heading="${prefix}confirm"><h3>Confirmation<span data-mf-mark hidden><em>Required</em></span>:</h3></div>
        <div class="form-check"><input id="${prefix}confirm-yes" name="${prefix}confirm" type="checkbox" value="Yes" aria-describedby="${prefix}hint">
            <label for="${prefix}confirm-yes">Yes</label><p id="${prefix}hint">Details</p></div>`,
        { confirm: { conditions: [{ fieldId: "message", operator: "empty" }] } }, [],
        { confirm: { conditions: [{ fieldId: "email", operator: "not_empty" }] } });
    const checkbox = page.locator("#f1-confirm-yes");
    const mark = page.locator('[data-mf-heading="f1-confirm"] em');
    assert.equal(await mark.isVisible(), false);
    await page.locator("#f1-email").fill("user@example.com");
    assert.equal(await mark.isVisible(), true);
    await page.locator("#f1-message").evaluate(message => {
        for (const value of ["hide", "", "hide"]) {
            message.value = value;
            message.dispatchEvent(new Event("input"));
        }
    });
    await checkbox.waitFor({ state: "hidden" });
    assert.equal(await mark.isVisible(), false);
    await page.emulateMedia({ reducedMotion: "reduce" });
    await page.locator("#f1-message").fill("");
    assert.equal(await mark.isVisible(), true);
    assert.equal(await checkbox.getAttribute("aria-describedby"), "mf-heading-f1-confirm f1-hint");
    assert.equal(await page.locator("#mf-heading-f1-confirm h3").innerText(), "ConfirmationRequired:");
});

test("a required radio group without a heading marks the first visible option", async t => {
    const page = await createPage(t, prefix => `<template data-mf-heading="${prefix}delivery"><span data-mf-mark><span class="requirement-mark"><b>*</b></span></span></template>
        ${choice(prefix + "delivery", "radio", "Home")}${choice(prefix + "delivery", "radio", "Office")}`,
        { "delivery:0": { conditions: [{ fieldId: "message", operator: "empty" }] } });
    const mark = page.locator('#multistep-form-wrapper-first .form-check-label .requirement-mark b');
    assert.equal(await mark.count(), 1);
    await page.locator("#f1-message").fill("hide");
    await page.locator("#f1-delivery-Home").waitFor({ state: "hidden" });
    assert.equal(await mark.count(), 1);
    assert.equal(await page.locator('label[for="f1-delivery-Office"] .requirement-mark').isVisible(), true);
});

async function createStepPreview(t, html) {
    const page = await browser.newPage();
    t.after(() => page.close());
    const formDir = path.resolve(__dirname, "../../../main/webapp/apps/form");
    await page.route("**/*", route => {
        switch (new URL(route.request().url()).pathname) {
            case "/": return route.fulfill({ path: path.join(formDir, "admin/form-steps.html"), contentType: "text/html" });
            case "/apps/form/mvc/multistep-form.js": return route.fulfill({ path: path.join(formDir, "mvc/multistep-form.js"), contentType: "text/javascript" });
            case "/admin/rest/form-steps/get-step": return route.fulfill({ body: html, contentType: "text/html" });
            default: return route.abort();
        }
    });
    // Isolate the preview from the administration shell and its DataTables startup.
    await page.addInitScript(() => { window.WJ = { breadcrumb() {}, translate(key) { return key; } }; window.domReady = { add() {} }; });
    await page.goto("https://multistep-form.test/?formName=contact");
    await page.addScriptTag({ path: require.resolve("jquery") });
    await page.evaluate(async () => {
        const row = document.querySelector("#formStepsDataTable").createTBody().insertRow();
        row.id = "1";
        row.className = "selected";
        await loadStepPreview();
    });
    const preview = page.locator(".stepPreview");
    assert.equal(await preview.locator("form").count(), 1);
    return preview;
}

for (const [scenario, mailRequired, smsRequired] of [
    ["both optional", false, false],
    ["both required", true, true],
    ["only Mail required", true, false],
    ["only SMS required", false, true]
]) {
    test(`the step preview and public form share one checkbox heading and mark each option separately (${scenario})`, async t => {
        const fields = prefix =>
            checkboxWithHeading(prefix + "mail", "Mail", "Kontakt", "Kontakt", mailRequired) +
            checkboxWithHeading(prefix + "sms", "SMS", "Kontakt", "Kontakt", smsRequired);
        const preview = await createStepPreview(t, `<form>${fields("f1-")}</form>`);
        const page = await createPage(t, fields);
        const form = page.locator("#multistep-form-wrapper-first");
        for (const root of [preview, form]) {
            assert.deepEqual(await root.locator("[data-mf-heading]:visible").allInnerTexts(), ["Kontakt"]);
            assert.equal(await root.locator('label[for="f1-mail-Mail"] [data-mf-mark]:visible').count(), Number(mailRequired));
            assert.equal(await root.locator('label[for="f1-sms-SMS"] [data-mf-mark]:visible').count(), Number(smsRequired));
            assert.equal(await root.getByRole("checkbox").count(), 2);
        }
        assert.equal(await form.locator("#f1-mail-Mail").getAttribute("aria-required"), String(mailRequired));
        assert.equal(await form.locator("#f1-sms-SMS").getAttribute("aria-required"), String(smsRequired));
    });
}

test("the step preview keeps distinct links and shares the first visible matching checkbox heading", async t => {
    const terms = '<a href="/terms">Podmienky</a>';
    const preview = await createStepPreview(t, `<form>
        <div hidden>${checkboxWithHeading("hidden", "Hidden", "Podmienky", terms)}</div>
        ${checkboxWithHeading("mail", "Mail", "Podmienky", terms)}
        ${checkboxWithHeading("other", "Other", "Podmienky", '<a href="/other">Podmienky</a>', true)}
        ${checkboxWithHeading("sms", "SMS", "Podmienky", terms, true)}
    </form>`);
    const links = preview.getByRole("link", { name: "Podmienky" });
    assert.deepEqual(await links.evaluateAll(nodes => nodes.map(a => a.getAttribute("href"))), ["/terms", "/other"]);
    assert.equal(await preview.locator('[data-mf-heading="mail"]').isVisible(), true);
    assert.equal(await preview.locator('[data-mf-heading="other"] [data-mf-mark]').isVisible(), true);
    assert.equal(await preview.locator('label[for="sms-SMS"] [data-mf-mark]').isVisible(), true);
});

function customChoice(id, type, attributes = "") {
    return `<template data-mf-heading="${id}"><span data-mf-mark><b>*</b></span></template>
        <div class="form-check">
            <input id="${id}" type="${type}" value="Yes" ${attributes}>
            <label for="${id}">Consent</label>
            <div class="cs-error cs-error-${id}"></div>
        </div>`;
}

test("the step preview and public form mark checkboxes with a missing or empty name", async t => {
    const fields = p => customChoice(p + "agree", "checkbox") + customChoice(p + "terms", "checkbox", 'name=""');
    const preview = await createStepPreview(t, `<form>${fields("f1-")}</form>`);
    const page = await createPage(t, fields);
    const form = page.locator("#multistep-form-wrapper-first");
    for (const id of ["f1-agree", "f1-terms"]) {
        for (const root of [preview, form]) {
            assert.deepEqual(await root.locator(`label[for="${id}"] [data-mf-mark] b:visible`).allTextContents(), ["*"]);
        }
        assert.equal(await form.locator("#" + id).getAttribute("aria-required"), "true");
    }
});

test("an unnamed checkbox keeps its custom mark when visibility and requirement change", async t => {
    const page = await createPage(t, p => customChoice(p + "agree", "checkbox"),
        { agree: { conditions: [{ fieldId: "message", operator: "empty" }] } }, [],
        { agree: { conditions: [{ fieldId: "email", operator: "not_empty" }] } });
    const checkbox = page.locator("#f1-agree");
    const mark = page.locator('label[for="f1-agree"] [data-mf-mark] b');
    const check = async (visible, required) => {
        await checkbox.waitFor({ state: visible ? "visible" : "hidden", timeout: 2000 });
        assert.equal(await mark.isVisible(), required);
        assert.equal(await checkbox.getAttribute("aria-required"), String(required));
    };

    await check(true, false);
    await page.locator("#f1-email").fill("user@example.com");
    await check(true, true);
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("agree"));
    await assertFieldError(page, "f1-agree", "Bitte auswählen.");
    await page.locator("#f1-message").fill("hide");
    await check(false, false);
    await assertFieldError(page, "f1-agree", "");
    await page.locator("#f1-message").fill("");
    await check(true, true);
    await page.locator("#f1-email").fill("");
    await check(true, false);
    assert.equal(await mark.count(), 1);
});

test("an unnamed checkbox controls visibility and requirement only while checked", async t => {
    const checked = { conditions: [{ fieldId: "agree", value: "Yes" }] };
    const page = await createPage(t, p => customChoice(p + "agree", "checkbox"), { message: checked }, [], { email: checked });
    const checkbox = page.locator("#f1-agree");
    for (const selected of [false, true, false]) {
        await checkbox.setChecked(selected);
        await page.locator("#f1-message").waitFor({ state: selected ? "visible" : "hidden", timeout: 2000 });
        assert.equal(await page.locator("#f1-email").getAttribute("data-requirement-required"), selected ? "true" : null);
        const answer = await page.evaluate(() => firstForm._collectStepValues(firstForm.wrapper.querySelector("form")).result.agree);
        assert.equal(answer, selected ? "Yes" : undefined);
    }
});

test("an unnamed radio retains its error while required and follows its indexed visibility rule", async t => {
    const page = await createPage(t, p => customChoice(p + "agree", "radio"),
        { "agree:0": { conditions: [{ fieldId: "message", operator: "empty" }] } }, [],
        { "agree:0": { conditions: [{ fieldId: "email", operator: "not_empty" }] } });
    const email = page.locator("#f1-email");
    const mark = page.locator('label[for="f1-agree"] [data-mf-mark] b');
    await email.fill("user@example.com");
    assert.equal(await mark.isVisible(), true);
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("agree"));
    await assertFieldError(page, "f1-agree", "Bitte auswählen.");
    await email.fill("other@example.com");
    await assertFieldError(page, "f1-agree", "Bitte auswählen.");
    await page.locator("#f1-message").fill("hide");
    await page.locator("#f1-agree").waitFor({ state: "hidden", timeout: 2000 });
    await assertFieldError(page, "f1-agree", "");
    await page.locator("#f1-message").fill("");
    assert.equal(await mark.isVisible(), true);
});

test("a named checkbox stays in its own group when another field uses its option ID as a name", async t => {
    const page = await createPage(t, p =>
        checkboxWithHeading(p + "contact", "Mail", "Kontakt") +
        checkboxWithHeading(p + "contact-Mail", "SMS", "Kontakt"),
        { "contact-Mail": { conditions: [{ fieldId: "message", operator: "empty" }] } }, [],
        { "contact-Mail": { conditions: [{ fieldId: "email", operator: "empty" }] } });
    const form = page.locator("#multistep-form-wrapper-first");
    assert.equal(await form.locator("[data-mf-heading]:visible").count(), 1);
    assert.equal(await form.locator("#f1-contact-Mail").getAttribute("aria-required"), "false");
    assert.equal(await form.locator("#f1-contact-Mail-SMS").getAttribute("aria-required"), "true");
    assert.equal(await form.locator('label[for="f1-contact-Mail-SMS"] [data-mf-mark]').isVisible(), true);
    await page.evaluate(data => firstForm.postSaveAction(data), requiredErrors("contact-Mail"));
    assert.equal(await form.locator("#f1-contact-Mail").getAttribute("aria-invalid"), null);
    assert.equal(await form.locator("#f1-contact-Mail-SMS").getAttribute("aria-invalid"), "true");
    await form.locator("#f1-message").fill("hide SMS");
    await form.locator("#f1-contact-Mail-SMS").waitFor({ state: "hidden", timeout: 2000 });
    assert.equal(await form.locator("#f1-contact-Mail").isVisible(), true);
    assert.equal(await form.locator("[data-mf-heading]:visible").count(), 1);
});

test("the step preview shows custom required marks on headingless checkboxes and radios", async t => {
    const mark = (name, optional = false) => `<template data-mf-heading="${name}">
        <span data-mf-mark${optional ? " hidden" : ""}><b>*</b></span></template>`;
    const preview = await createStepPreview(t, `<form>${mark("agree")}${choice("agree", "checkbox", "Yes")}
        ${mark("delivery")}<div hidden>${choice("delivery", "radio", "Home")}</div>
        ${choice("delivery", "radio", "Office")}${choice("delivery", "radio", "Shop")}
        ${mark("newsletter", true)}${choice("newsletter", "checkbox", "Subscribe", false)}</form>`);
    for (const id of ["agree-Yes", "delivery-Office"]) {
        assert.equal(await preview.locator(`label[for="${id}"] [data-mf-mark] b:visible`).textContent({ timeout: 2000 }), "*");
    }
    assert.equal(await preview.locator("[data-mf-mark]:visible").count(), 2);
});

test("visibility follows the individual radio while submission uses the group name", async t => {
    const whenEmpty = { conditions: [{ fieldId: "delivery", operator: "empty" }] };
    const page = await createPage(t, prefix => `<div class="form-group">
        <div class="form-check"><input type="radio" name="${prefix}delivery" value="home"></div>
        <div class="form-check"><input type="radio" name="${prefix}delivery" value="office"></div>
    </div>`, {
        "delivery:1": { conditions: [{ fieldId: "message", value: "staff" }] },
        email: whenEmpty
    }, [], { email: whenEmpty });
    const email = page.locator("#f1-email");
    const home = page.locator('[name="f1-delivery"][value="home"]');
    const office = page.locator('[name="f1-delivery"][value="office"]');
    const answers = () => page.evaluate(() => firstForm._collectStepValues(firstForm.wrapper.querySelector("form")).result);

    await office.waitFor({ state: "hidden" });
    await home.check();
    assert.equal((await answers()).delivery, "home");
    await page.locator("#f1-message").fill("staff");
    await office.check();
    assert.equal((await answers()).delivery, "office");
    await email.waitFor({ state: "hidden" });
    await page.locator("#f1-message").fill("visitor");
    await office.waitFor({ state: "hidden" });
    assert.equal((await answers()).delivery, undefined);
    assert.equal(await home.isVisible(), true);
    assert.equal(await email.isVisible(), true);
    assert.equal(await email.getAttribute("data-requirement-required"), "true");

    await page.locator("#f1-message").fill("staff");
    await email.waitFor({ state: "hidden" });
    assert.equal(await office.isChecked(), true);
    assert.equal((await answers()).delivery, "office");
    assert.equal(await email.getAttribute("data-requirement-required"), null);
});

for (const [status, response, errorSelector] of [
    [200, { code: "VALIDATION_FAILED", fieldErrors: { email: "Choose an available address." } }, ".cs-error-f1-email"],
    [400, { code: "FORM_STEP_UNCONFIRMED", err_msg: "Check this step again." }, ".alert-danger"]
]) {
    test(`${response.code} with errorStepId opens the original step and preserves the current draft`, async t => {
        const page = await createPage(t);
        await page.evaluate(() => firstForm.loadStep("contact", 2));
        await page.locator("#f1-message").fill("My final answer");
        let draft;
        await page.route("**/save-draft?*", route => {
            draft = route.request().postDataJSON();
            return route.fulfill({ json: { success: true } });
        });
        await page.route("**/save-form?*", route => route.fulfill({ status, json: { ...response, errorStepId: 1 } }));
        await page.locator("#f1-message").evaluate(element => element.form.requestSubmit());
        const error = page.locator("#multistep-form-wrapper-first " + errorSelector);
        await error.getByText(response.err_msg || response.fieldErrors.email).waitFor();
        assert.equal(draft.message, "My final answer");
        assert.equal(await page.evaluate(() => firstForm.stepId), 1);
        assert.equal(await error.evaluate(element => element === document.activeElement), true);
    });
}

test("file errors display escaped filenames as text without creating HTML or running event handlers", async t => {
    const page = await createPage(t, prefix => `
        <div class="form-group">
            <input id="${prefix}upload" name="${prefix}upload" aria-label="Upload">
            <div class="cs-error cs-error-${prefix}upload"></div>
        </div>`);
    const messages = [
        {
            encoded: "File Draft B · 08 · System notifications &lt;b&gt;B11a–c.png contains a forbidden character or string in its name: &gt;.",
            text: "File Draft B · 08 · System notifications <b>B11a–c.png contains a forbidden character or string in its name: >."
        },
        {
            encoded: "File report&lt;img src=x onerror=window.injected=true&gt;.pdf contains a forbidden character or string in its name: &gt;.",
            text: "File report<img src=x onerror=window.injected=true>.pdf contains a forbidden character or string in its name: >."
        }
    ];
    const error = page.locator(".cs-error-f1-upload");

    for (const message of messages) {
        await page.evaluate(encoded => firstForm.postSaveAction({ fieldErrors: { upload: encoded } }), message.encoded);
        assert.equal(await error.textContent(), message.text);
        assert.equal(await error.locator("b, img").count(), 0);
        assert.equal(await page.evaluate(() => window.injected), undefined);
    }
});

for (const [buttonName, instance, width, motion] of [
    ["Next", "first", 600, "no-preference"],
    ["Submit", "second", 375, "reduce"]
]) {
    test(`${buttonName} reveals the first visible field error on every failed attempt in a small viewport`, async t => {
        const page = await createPage(t, prefix => `
            <div hidden class="form-group"><input id="${prefix}hidden"><div class="cs-error cs-error-${prefix}hidden"></div></div>
            <div class="submission-spacer"></div>
            <button type="submit">${buttonName}</button>`);
        await page.setViewportSize({ width, height: 400 });
        await page.emulateMedia({ reducedMotion: motion });
        await page.addStyleTag({ content: `
            body { padding-top: 250px; }
            body::before { content: "Fixed header"; position: fixed; top: 0; left: 0; width: 100%; height: 80px; background: white; z-index: 1; }
            .submission-spacer { height: 1200px; }` });
        const wrapper = page.locator(`#multistep-form-wrapper-${instance}`);
        const error = wrapper.locator(`.cs-error-${instance === "first" ? "f1" : "f2"}-email`);
        if (instance === "second") {
            await page.evaluate(() => firstForm.postSaveAction({ fieldErrors: { email: "Other form error." } }));
        }
        let submissions = 0;
        await page.route("**/save-form?*", route => {
            submissions++;
            return route.fulfill({ json: { fieldErrors: {
                hidden: "Hidden field error.", message: "Message is required.", email: "Email is invalid."
            } } });
        });

        for (let attempt = 1; attempt <= 2; attempt++) {
            await wrapper.getByRole("button", { name: buttonName }).click();
            await page.waitForFunction(name => !window[`${name}Form`]._isNavigating, instance);
            assert.equal(submissions, attempt);
            // Wait until the smooth scroll has settled before the next submission can scroll away.
            const scrollState = await page.evaluateHandle(() => ({ top: null, bottom: null, stableFrames: 0 }));
            await page.waitForFunction(({ selector, state }) => {
                const rect = document.querySelector(selector).getBoundingClientRect();
                state.stableFrames = rect.top === state.top && rect.bottom === state.bottom ? state.stableFrames + 1 : 0;
                state.top = rect.top;
                state.bottom = rect.bottom;
                return state.stableFrames >= 3 && rect.top >= 80 && rect.bottom <= innerHeight;
            }, {
                selector: `#multistep-form-wrapper-${instance} .cs-error-${instance === "first" ? "f1" : "f2"}-email`,
                state: scrollState
            }, { timeout: 5000, polling: "raf" });
            await scrollState.dispose();
            assert.equal(await error.evaluate(element => element === document.activeElement), true);
        }
    });
}

test("global errors are focused and revealed again after scrolling away", async t => {
    const page = await createPage(t, () => '<div style="height: 1600px"></div>');
    await page.setViewportSize({ width: 600, height: 400 });
    await page.emulateMedia({ reducedMotion: "reduce" });
    await page.addStyleTag({ content: "body { padding-top: 250px; }" });
    const alert = page.locator("#multistep-form-wrapper-first .alert-danger");

    for (let attempt = 0; attempt < 2; attempt++) {
        await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));
        await page.evaluate(() => firstForm.showGlobalErr({ err_msg: "The upload failed." }));
        const rect = await alert.boundingBox();
        assert.ok(rect.y >= 0 && rect.y + rect.height <= 400);
        assert.equal(await alert.evaluate(element => element === document.activeElement), true);
    }
});
