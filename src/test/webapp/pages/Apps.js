const { I } = inject();
const DTE = require("./DTE");
const DT = require("./DT");
const dialog = '.cke_dialog_container:visible';
const insertLink = '.store .app:visible .app-buy a.buy';
/**
 * Functions for interacting with the application
 */
module.exports = {

    /**
     * Switches to a specified editor type.
     * @param {string} editorType - The type of editor to switch to ('html' or 'standard').
     */
    switchEditor(editorType) {
        I.say(`Switching editor to ${editorType}`);
        I.clickCss('.form-control.form-select');

        const editorSelector = editorType === 'html'
            ? locate('.dropdown-item').withText('HTML editor')
            : locate('.dropdown-item').withText('Štandardný');

        I.click(editorSelector);
        I.wait(1);

    },

    /**
     * Asserts that the parameters in the page match the expected ones.
     * @param {Object} expectedParams - An object of key-value pairs representing expected parameters.
     * @param {String} expectedPath - Optional expected path to by used in INCLUDE
     */
    async assertParams(expectedParams, expectedPath = null) {
        I.say('Parameters testing');
        this.switchEditor('html');
        const inputString = await I.grabTextFrom('.CodeMirror-code');
        this.switchEditor('standard');
        const cleanedString = inputString
            .replace(/&quot;/g, '"')
            .replace(/&nbsp;/g, ' ')
            .replace(/<\/?[^>]+(>|$)/g, '');
        const regex = /(\w+)=(".*?"|[^,)\s]+)/g;
        let match;
        const params = {};
        while ((match = regex.exec(cleanedString)) !== null) {
            params[match[1]] = match[2].replace(/"/g, '');
        }
        I.say('Params:'+ JSON.stringify(params));
        for (const [key, value] of Object.entries(expectedParams)) {
            const actualValue = params[key] !== undefined ? params[key] : '';
            I.assertEqual(actualValue, value, `Assertion failed for ${key}: expected '${value}', got '${actualValue}'`);
        }

        if(expectedPath != null && expectedPath !== '') {
            I.say("Test expected path " + expectedPath);
            const match = inputString.match(/\!INCLUDE\(([^,]+),/);
            I.say(match);

            if (match) {
                I.assertEqual(match[1], expectedPath, `Assertion failed for expectedPath: expected '${expectedPath}', got '${match[1]}'`);
            } else {
                I.assertEqual(null, expectedPath, `Assertion failed for expectedPath: expected '${expectedPath}', got 'null'`);
            }
        }

        return true;
    },

    /**
     * Switches to a tab based on its index.
     * @param {number} index - The index of the tab to switch to (0-based).
     */
    switchToTabByIndex(index) {
        const tabLinks = '#pills-dt-editor-component-datatable .nav-link';
        I.waitForElement(tabLinks, 5);
        I.seeElement(tabLinks);
        I.click(locate(tabLinks).at(index + 1));
        I.wait(1);
    },

    /**
     * Clears the content of the current page.
     * @param {string|null} docId - Optional document ID for the page to clear.
     */
    clearPageContent(docId = null) {
        I.say('Clearing page content');
        if (docId) {
            I.amOnPage("/admin/v9/webpages/web-pages-list/?docid=" + docId);
        }
        DTE.waitForEditor();
        DTE.waitForCkeditor();

        this.switchEditor('html');
        I.click('.CodeMirror-code');

        I.pressKey(['CommandOrControl', 'A']);
        I.pressKey('Delete');

        this.switchEditor('standard');
    },

    /**
     * Opens the application editor.
     * @param {string|null} docId - Optional document ID for the page to edit.
     */
    openAppEditor(docId = null, modalId = "component-datatable_modal", editIcon = false){
        I.say('Opening app editor');
        I.switchTo();
        if(docId){
            I.amOnPage("/admin/v9/webpages/web-pages-list/?docid="+docId);
        }
        DTE.waitForEditor();

        this.openCurrentAppEditor(modalId, editIcon);
    },

    /** Opens the first app preview. Pass null for a legacy JSP editor without a DataTable modal. */
    openCurrentAppEditor(modalId = "component-datatable_modal", editIcon = false) {
        DTE.waitForCkeditor();
        // Preview controls appear before bodyLoadedImpl binds their owning iframe.
        // Wait in the parent document: CodeceptJS 3.6 cannot waitForFunction on a nested FrameLocator.
        I.waitForFunction(() => {
            const editor = document.querySelector('.cke_wysiwyg_frame.cke_reset');
            const preview = editor?.contentDocument?.querySelector('iframe.wj_component');
            return preview != null && preview.contentWindow.parentNode === preview;
        }, [], 30);
        I.switchTo(".cke_wysiwyg_frame.cke_reset");
        I.switchTo(locate("iframe.wj_component").first());
        I.waitForVisible(".inlineComponentEdit", 30);
        if (editIcon)
            I.clickCss('.inlineComponentEdit .inlineComponentButton:not(.inlineComponentButtonDelete)');
        else
            I.click(locate('.inlineComponentEdit').first());
        I.switchTo();
        this.switchToAppDialog();
        if (modalId) DTE.waitForModal(modalId);
        else I.waitForVisible('body > :visible', 20);
    },

    /**
     * Inserts an application into the page.
     * @param {string|null} applicationName - Localized search text, or null to select from the full catalog.
     * @param {string} applicationSelector - The selector for the application in the app menu.
     * @param {string|null} docId - Optional document ID for the page to insert the app into.
     * @param {boolean} shouldClickOkButton - Confirm the insertion, or leave settings open with the test in the top frame.
     */
    insertApp(applicationName, applicationSelector, docId = null, shouldClickOkButton = true){
        I.say('Inserting an app');
        I.closeOtherTabs();
        if (docId){
            I.amOnPage("/admin/v9/webpages/web-pages-list/?docid="+docId);
        } else{
            I.amOnPage('/admin/v9/webpages/web-pages-list/');
            I.waitForVisible(DT.btn.add_button, 20);
            DT.waitForLoader();
            // Default focus can be ready before WJ.DTE.opened selects the new page's initial tab.
            I.executeScript(() => {
                const opened = event => {
                    if (event.detail.id !== 'datatableInit') return;
                    document.getElementById('datatableInit_modal').dataset.autotestOpened = 'true';
                    window.removeEventListener('WJ.DTE.opened', opened);
                };
                window.addEventListener('WJ.DTE.opened', opened);
            });
            I.click(DT.btn.add_button);
        }
        DTE.waitForEditor();
        if (!docId) I.waitForElement('#datatableInit_modal[data-autotest-opened="true"]', 20);
        DTE.waitForCkeditor();

        this.openAppForInsert(applicationName, applicationSelector);

        if (shouldClickOkButton) this.confirm();
        else I.switchTo();
    },

    /** Opens the chosen app's settings in the current page editor and stays inside its settings frame. */
    openAppForInsert(applicationName, applicationSelector) {
        I.clickCss('#pills-dt-datatableInit-content-tab');
        this.openAppPicker();
        this.openAppDetail(applicationSelector, applicationName);
        this.addAppToPage();
        DTE.waitForEditor("component-datatable");
    },

    /** Enters the visible app dialog from the document containing CKEditor. */
    switchToAppDialog() {
        const frame = dialog + ' iframe.cke_dialog_ui_iframe:visible';
        I.waitForVisible(frame, 30);
        I.switchTo(frame);
        I.waitForVisible('#editorComponent', 10);
        I.switchTo('#editorComponent');
    },

    openAppPicker() {
        const button = 'a.cke_button__components.cke_button_off:visible';
        I.waitForVisible(button, 10);
        I.clickCss(button);
        this.switchToAppDialog();
        // The catalog sets aria-current on All after its search and navigation handlers are bound.
        I.waitForElement('.nav-choice[data-view="all"][aria-current]', 10);
    },

    /** Opens the matching card from search results, or from Show all for language-independent selection. */
    openAppDetail(applicationSelector, searchText) {
        if (searchText) I.fillField('#search', searchText);
        else I.clickCss('.catalog .see-all');
        I.waitForVisible(applicationSelector, 10);
        I.clickCss(applicationSelector);
        I.waitForVisible(insertLink, 10);
    },

    addAppToPage() {
        I.clickCss(insertLink);
    },

    /**
     * Click on the OK button in the Editor App dialog to confirm app settings changes
     */
    confirm() {
        I.switchTo();
        I.clickCss(dialog + " .cke_dialog_ui_button_ok");
        I.waitForInvisible(dialog, 10);
    },

    /**
     * Click on the Cancel button in the Editor App dialog to discard app settings changes
     */
    cancel() {
        I.switchTo();
        I.clickCss(dialog + " .cke_dialog_ui_button_cancel");
        I.waitForInvisible(dialog, 10);
    },

    /**
     * Save DT editor without closing it
     */
    save() {
        I.pressKey(['CommandOrControl', 's']);
        DTE.waitForLoader();
        I.switchTo();
        I.switchTo();
        //I.waitForElement("div.toast.toast-success", 20);
        I.waitForText("bol uložený", 10, "div.toast-success");
        //I.toastrClose();
    }
}
