Feature('webpages.html-editor');

Before(({ I, login }) => {
    login('admin');
});

function testHtmlEditor(I) {
    I.say("Testing HTML editor");
    I.waitForElement("div.CodeMirror-code", 10);
    I.waitForText("<!DOCTYPE html>", 10, "div.CodeMirror-code pre.CodeMirror-line span span");
    I.see("head", "div.CodeMirror-code pre.CodeMirror-line span span.cm-tag");
    I.see("title", "div.CodeMirror-code pre.CodeMirror-line span span.cm-tag");
    I.see("body", "div.CodeMirror-code pre.CodeMirror-line span span.cm-tag");
    I.see("Welcome to Your Website", "div.CodeMirror-code pre.CodeMirror-line span");
    I.see("</", "div.CodeMirror-code pre.CodeMirror-line span span.cm-tag.cm-bracket");
}

Scenario('Switching from Page Builder to HTML keeps line numbers inside the gutter', async ({ I, DTE, Document }) => {
    Document.resetPageBuilderMode();
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=57');
    DTE.waitForEditor();
    DTE.waitForCkeditor();
    I.switchTo('#DTE_Field_data-pageBuilderIframe');
    I.selectOption('.exit-inline-editor select', 'html');
    I.switchTo();
    I.waitForVisible('.CodeMirror-code pre.CodeMirror-line', 10);

    const bounds = await I.executeScript(async () => {
        await webpagesDatatable.EDITOR.field('data').s.opts.wjeditorReadyPromise;
        const editor = document.querySelector('#trEditor .CodeMirror');
        const gutter = editor.querySelector('.CodeMirror-gutters').getBoundingClientRect();
        const number = editor.querySelector('.CodeMirror-code .CodeMirror-linenumber').getBoundingClientRect();
        const line = editor.querySelector('.CodeMirror-code pre.CodeMirror-line > span').getBoundingClientRect();
        return { gutterLeft: gutter.left, gutterRight: gutter.right, numberLeft: number.left, numberRight: number.right, lineLeft: line.left };
    });
    I.assertTrue(bounds.numberLeft >= bounds.gutterLeft && bounds.numberRight <= bounds.gutterRight, 'The gutter must contain the line number');
    I.assertTrue(bounds.lineLeft >= bounds.gutterRight, 'HTML lines must start after the gutter');
    DTE.cancel();
    Document.resetPageBuilderMode();
});

Scenario('Edit webpage in html mode', ({ I, DT, DTE }) => {
    I.amOnPage('/admin/v9/webpages/web-pages-list/?docid=79020');
    DTE.waitForEditor();
    testHtmlEditor(I);

    I.say("Saving editor and realoading");
    DTE.save();
    DT.waitForLoader();
    I.click("Testovaci newsletter - HTML");
    DTE.waitForEditor();
    testHtmlEditor(I);
});
