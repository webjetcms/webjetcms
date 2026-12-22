const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const {JSDOM} = require("jsdom");

/**
 * Sets up a real Editor with two rows so tests can return a file preview
 * for just one page and check that the other row never inherits its cleanup choice.
 * Tests control when the mirror and file requests finish.
 *
 * @param {import("node:test").TestContext} t Registers cleanup of the simulated browser window.
 * @param {"pages"|"groups"} [itemType="pages"] Kind of deletion to preview.
 * @returns {object} Editor, modal controls, pending requests and captured submissions.
 */
function fixture(t, itemType = "pages") {
    const dom = new JSDOM('<!doctype html><table id="mirrors"><thead><tr><th>Title</th></tr></thead></table><div id="mirrors_modal"></div>', {url: "https://example.test/"});
    t.after(() => dom.window.close());
    const $ = require("jquery")(dom.window);
    require("datatables.net")(dom.window, $);
    require("datatables.net-editor")(dom.window, $);
    const modal = $("#mirrors_modal");
    $.fn.dataTable.Editor.display.autotest = {
        init() { return this; },
        open(editor, form, callback) { modal.empty().append(form); callback(); },
        close(editor, callback) { callback(); },
        node() { return modal[0]; }
    };
    $("#mirrors").DataTable({
        data: [{id: 101, title: "Autotest first page"}, {id: 102, title: "Autotest second page"}],
        columns: [{data: "title"}], rowId: "id", paging: false, searching: false, info: false
    });
    const submissions = [];
    const editor = new $.fn.dataTable.Editor({
        table: "#mirrors", idSrc: "id", fields: [{name: "title"}], display: "autotest",
        ajax(method, url, data, success) { submissions.push(data); success({data: []}); }
    });
    const requests = [];
    $.ajaxTransport("+*", options => {
        const request = {options};
        return {
            send(headers, complete) {
                request.respond = (json, status = 200) => complete(status, status === 200 ? "OK" : "Service unavailable", {
                    text: JSON.stringify(json)
                }, "Content-Type: application/json");
                requests.push(request);
            },
            abort() {}
        };
    });
    const filename = path.resolve(__dirname, "../../../main/webapp/admin/v9/src/js/pages/web-pages-list/delete-mirrors.js");
    const context = vm.createContext({$, WJ: {translate: key => key}});
    vm.runInContext(fs.readFileSync(filename, "utf8").replace(/^export /gm, ""), context, {filename});
    const endpoint = "/admin/rest/" + (itemType === "pages" ? "web-pages" : "groups") + "/deletion-preview";
    context.bindDeleteMirrors({EDITOR: editor, DATA: {id: "mirrors"}}, endpoint, itemType);
    const open = () => editor.remove([0, 1], {
        message: '<div class="col-sm-7 offset-sm-4">Confirm deletion</div>',
        buttons: [
            {text: "Cancel", className: "btn-close-editor", action() { this.close(); }},
            {text: "Delete", className: "autotest-delete", action() { this.submit(); }}
        ]
    });
    return {editor, modal, requests, submissions, open,
        submit: () => modal.find("button.autotest-delete"),
        output: () => modal.find(".delete-mirrors-info")};
}

/**
 * Checks both the button and the Editor guard because a direct submit bypasses a disabled button.
 *
 * @param {ReturnType<typeof fixture>} f Open confirmation whose preview has yet to succeed.
 */
function assertBlocked(f) {
    assert.equal(f.submit().prop("disabled"), true);
    f.editor.submit();
    assert.equal(f.submissions.length, 0);
}

for (const itemType of ["pages", "groups"]) {
    test(`The ${itemType} preview blocks deletion until mirror warnings are loaded`, t => {
        const f = fixture(t, itemType);
        f.open();
        assertBlocked(f);
        assert.equal(f.modal.find("button.btn-close-editor").prop("disabled"), false);
        assert.equal(new URLSearchParams(f.requests[0].options.data).get("ids"), "101,102");
        const fullPath = '/Autotest/<b>Mirror</b>';
        f.requests[0].respond({items: [{fullPath, domainName: "autotest.example"}], hiddenMirrors: true});
        assert.equal(f.output().hasClass("alert-warning"), true);
        assert.equal(f.output().find("p").first().text(), `editor.delete_mirrors.${itemType}.js`);
        assert.equal(f.output().find("li").text(), fullPath + " (autotest.example)");
        assert.equal(f.output().find("b").length, 0);
        assert.equal(f.output().find("p").last().text(), "editor.delete_mirrors.hidden.js");
        assert.equal(f.submit().prop("disabled"), false);
        f.editor.submit();
        assert.equal(f.submissions.length, 1);
        assert.equal(f.submissions[0].action, "remove");
    });
}

test("An empty preview removes the warning and permits deletion", t => {
    const f = fixture(t);
    f.open();
    f.requests[0].respond({items: [], hiddenMirrors: false});
    assert.equal(f.output().length, 0);
    assert.equal(f.submit().prop("disabled"), false);
    f.editor.submit();
    assert.equal(f.submissions.length, 1);
});

for (const checked of [true, false]) {
    test(`A pending file preview submits cleanup only when selected (${checked})`, t => {
        const f = fixture(t);
        f.open();
        f.requests[0].respond({items: [], hiddenMirrors: false, pageFileCleanupAvailable: true, pageFileCleanupDefaultChecked: true});
        assertBlocked(f);
        if (checked) {
            f.requests[1].respond([{docId: 101, fullPath: "/News", files: ["/files/story.pdf"]}]);
        } else {
            f.modal.find(".delete-page-files input").prop("checked", false).trigger("change");
        }
        f.editor.submit();
        const rows = f.submissions[0].data;
        assert.deepEqual(Object.keys(rows), ["101", "102"]);
        assert.equal(rows[101].editorFields?.deleteUnusedPageFiles, checked ? true : undefined);
        assert.deepEqual(rows[101].editorFields?.previewedPageFiles, checked ? ["/files/story.pdf"] : undefined);
        assert.equal(rows[102].editorFields?.deleteUnusedPageFiles, undefined);
    });
}

test("An unchecked cleanup default stays unchecked after the file preview loads", t => {
    const f = fixture(t);
    f.open();
    f.requests[0].respond({items: [], hiddenMirrors: false, pageFileCleanupAvailable: true, pageFileCleanupDefaultChecked: false});
    const input = f.modal.find(".delete-page-files input");
    assert.equal(input.prop("checked"), false);
    f.requests[1].respond([{docId: 101, fullPath: "/News", files: ["/files/story.pdf"]}]);
    assert.equal(input.prop("disabled"), false);
    assert.equal(input.prop("checked"), false);

    f.editor.submit();
    const rows = f.submissions[0].data;
    assert.deepEqual(Object.keys(rows), ["101", "102"]);
    for (const row of Object.values(rows)) assert.equal(row.editorFields?.deleteUnusedPageFiles, undefined);
});

for (const [result, message] of [[{error: "Scan failed"}, "error"], [[], "empty"]]) {
    test(`The ${message} file preview clears the default and permits ordinary deletion`, t => {
        const f = fixture(t);
        f.open();
        f.requests[0].respond({items: [], hiddenMirrors: false, pageFileCleanupAvailable: true, pageFileCleanupDefaultChecked: true});
        f.requests[1].respond(result);
        const choice = f.modal.find(".delete-page-files");
        assert.equal(choice.find("[role=status]").text(), `editor.delete_files.${message}.js`);
        assert.equal(choice.find("input").prop("disabled"), true);
        assert.equal(choice.find("input").prop("checked"), false);
        assert.equal(f.submit().prop("disabled"), false);
    });
}

// DataTable endpoints can report permission errors with HTTP 200.
for (const [response, status] of [[{}, 503], [{error: "Access denied"}, 200]]) {
    test(`A failed preview (HTTP ${status}) keeps deletion blocked`, t => {
        const f = fixture(t);
        f.open();
        f.requests[0].respond(response, status);
        assert.equal(f.output().hasClass("alert-danger"), true);
        assert.equal(f.output().text(), "editor.delete_mirrors.error.js");
        assertBlocked(f);
    });
}

