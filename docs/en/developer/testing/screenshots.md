# Generating documentation screenshots

Screenshots (```screenshot```) for the manual/documentation need to be generated automatically so that they can be regenerated at any time (e.g. after a design change). The CodeceptJS framework used for automated testing is used to generate them. The scripts are therefore very similar to those for testing.

There are special functions for documentation purposes:

- ```Document.screenshot(screenshotFilePath, width, height)``` - ​​takes a screenshot of the entire screen, the parameters ```width``` and ```height``` are optional.
- ```Document.screenshotElement(selector, screenshotFilePath, width, height)``` - ​​creates a snapshot of the element according to the specified ```selector``` parameter.
- ```Document.screenshotAppEditor(docId, path, callback, width, height)``` - ​​creates a snapshot of the application settings in the editor (e.g. gallery).

For example, with `CODECEPT_LNG=en`, the screenshot path `/redactor/webpages/domain-select.png` writes to `docs/en/redactor/webpages/domain-select.png`.

[Example](../../../../src/test/webapp/screenshots/generator/manual-redactor.js) script for creating screenshots:

```javascript
Feature('manual-redactor');

Before(({ I, login }) => {
    login('admin');
});

Scenario('web-pages-list', ({ I, DT, Document }) => {
    I.amOnPage("/admin/v9/webpages/web-pages-list/");

    // Domain selector
    I.click("div.js-domain-toggler div.bootstrap-select button");
    Document.screenshot("/redactor/webpages/domain-select.png", 1280, 220);
    I.click("div.js-domain-toggler div.bootstrap-select button");

    // System folder
    I.clickCss("#pills-system-tab");
    DT.waitForLoader();
    Document.screenshotElement("div.tree-col", "/redactor/webpages/system-folder.png", 1280, 300);

    // Gallery application settings
    Document.screenshotAppEditor(45926, "/redactor/apps/gallery/editor-dialog.png", function(Document, I, DT, DTE) {
        // Open the first tab
        I.clickCss("#tabLink1");
    }, 1280, 800);
});
```

To generate screenshots, use the following command:

```shell
cd src/test/webapp
# Generate all screenshots
npm run scr
# Run a single file
npm run scr screenshots/generator/manual-sysadmin.js
# Run scenarios tagged @current
npm run scr:current
```

## Screenshots from existing E2E tests

Add `Document.screenshot()` or `Document.screenshotElement()` to an existing E2E scenario and tag its name with `@screenshot`. The tag selects scenarios. Documentation images are written only when `CODECEPT_SCREENSHOTS=true` is set.

Run the following commands against a local WebJET instance to capture the AI tools, skills, GitHub import, chat (including chat in the editor), settings and statistics screens in all three languages.

```shell
cd src/test/webapp
export CODECEPT_URL='http://iwcm.interway.sk' CODECEPT_SHOW=false CODECEPT_SCREENSHOTS=true
for lang in sk cs en; do
    export CODECEPT_LNG="$lang"
    for test in ai-tools catalog-import chat-quick-search chat-window; do
        npx codeceptjs run "tests/ai/$test.js" --grep '@screenshot' || exit 1
    done
    npx codeceptjs run --override '{"tests":"./screenshots/generator/ai/*.js"}' --grep 'AI Chat documentation screenshots|ai-stats screenshots|ai-assistants (table screenshots|token limits screenshot)' || exit 1
done
```

The scenarios use the usual test login. Each run sets the language of the administration and the examples with `CODECEPT_LNG` and writes the images under `docs/<language>/redactor/ai/`. The default language is `sk`.

The catalog test substitutes sample files for GitHub responses and creates records with a unique `catalog-autotest-` prefix. Its final scenario removes them and also carries the `@screenshot` tag. Include it when filtering. Chat uses sample assistant and tool responses, so taking the screenshots neither calls an AI provider nor creates a page. The tool catalog comes from the running application.

## Editing CSS styles

In some cases, when creating a screenshot of an element, it is appropriate to have a larger part (the edges) displayed, or to set the appropriate CSS class to the element (e.g. to frame the element). From an automated test, it is possible to execute JavaScript code in the context of the page. An example is in the test [manual-redactor.js](../../../../src/test/webapp/screenshots/generator/manual-redactor.js):

```javascript
Scenario('custom-fields', async({ I, Document }) => {

    I.executeScript(function() {
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldA').css("padding-top", "10px");
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldA').css("padding-bottom", "10px");
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldB').css("padding-top", "10px");
        $('div.DTE_Action_Edit div.DTE_Field_Name_fieldB').css("padding-bottom", "175px");
    });

    Document.screenshotElement("div.DTE_Action_Edit div.DTE_Field_Name_fieldA", "/frontend/webpages/customfields/webpages-text.png");

    I.click("div.DTE_Action_Edit div.DTE_Field_Name_fieldB button.dropdown-toggle")
    Document.screenshotElement("div.DTE_Action_Edit div.DTE_Field_Name_fieldB", "/frontend/webpages/customfields/webpages-select.png");
    I.pressKey('Escape');
});
```

where the top and bottom indents are set for both field A and field B in the editor. A larger bottom indent is set for field B, since we want the selection field and its values ​​to be displayed on the screen.

## Image comparison

Often GIT marks an image as changed even though it looks the same. You can run the script [rm-same-images.sh](../../../../src/test/webapp/rm-same-images.sh), which uses ImageMagick to compare the new and original images. If the difference is less than 1%, it reverts the image to its original state. Images with changes highlighted are created in the `/build/images-diff` folder.
