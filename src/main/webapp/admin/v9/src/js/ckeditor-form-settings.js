import WJ from "./webjet";

/**
 * Loads settings in the dialog's own frame and keeps OK disabled until both tabs are ready.
 * @param {Object} definition - CKEditor form dialog definition whose original OK handler commits the form.
 * @param {function(): void} refreshSelects - Initializes pickers after the settings markup arrives.
 */
export function bindFormSettings(definition, refreshSelects) {
    const dialog = definition.dialog;
    const originalOk = definition.onOk;
    const approvalUrl = '/components/form/admin_gdpr_check-ajax.jsp';
    const normalizeName = name => WJ.removeChars(WJ.internationalToEnglish((name || '').trim()));
    let active;

    /**
     * Checks consent for the current form name, which the editor can change before saving.
     * @param {string} name - Normalized form name used for the consent record.
     * @param {Object} opening - Identifies one use of the shared dialog.
     * @returns {Promise<boolean>} True only if consent applies and the same form is still open.
     */
    async function approved(name, opening) {
        const status = await $.post(approvalUrl, { hasUserApproved: true, formName: name });
        if (active !== opening) return false;
        if (status.trim() === 'true') return true;
        if (!confirm(WJ.translate('components.forms.alert.gdpr'))) return false;
        const result = await $.post(approvalUrl, { addUserApprove: true, formName: name });
        return active === opening && result.trim() === 'true';
    }

    dialog.on('hide', () => { active = null; });
    dialog.on('show', async function() {
        const root = $(this.getElement().$);
        const attributes = root.find('#attributesContent');
        const restrictions = root.find('#restrictionsContent');
        const field = id => this.getContentElement('info', id);
        const action = field('action').getValue() || '/formmail.do';
        field('txtName').getElement().hide();
        field('action').getElement().hide();
        field('action').setValue(action);
        if (!field('txtName').getValue()) field('txtName').setValue('formMailForm');
        if (!this.getModel(this.getParentEditor()) || !field('method').getValue()) field('method').setValue('post');

        const editor = this.getParentEditor().element.$;
        const host = editor.ownerDocument.defaultView.frameElement || editor;
        const title = host.closest('.modal')?.querySelector('#DTE_Field_title')?.value;
        const savedName = action.includes('formmail.do?') && new URLSearchParams(action.split('?')[1]).get('savedb');
        const name = normalizeName(savedName || title);
        field('wjFormName').setValue(name);
        const opening = { ready: false };
        active = opening;
        field('wjFormName').enable();
        this.disableButton('ok');
        attributes.add(restrictions).empty();
        try {
            if (!await approved(name, opening)) {
                if (active === opening) this.hide();
                return;
            }
            const [settings, limits] = await Promise.all([
                $.get('/components/form/admin_form_attributes.jsp', { formname: name }),
                $.get('/components/form/admin_file_restriction_form.jsp', { formname: name })
            ]);
            // CKEditor reuses a dialog. A response for an earlier form must not replace its new settings.
            if (active !== opening) return;
            attributes.html(settings);
            restrictions.html(limits);
            if (!attributes.find('.formAttributes').length || !restrictions.find('.formFileAttributes').length) {
                throw new Error('Form settings unavailable');
            }
            refreshSelects();
            opening.ready = true;
            this.enableButton('ok');
        } catch (error) {
            if (active === opening) WJ.notifyError(WJ.translate('datatables.error.system.js'));
        }
    }, null, null, 15);

    /**
     * Commits the form to CKEditor only after the server accepts its settings.
     * @param {Object} opening - Identifies the dialog that started the save.
     * @returns {Promise<void>} Resolves after the save attempt, leaving the dialog open on failure.
     */
    async function save(opening) {
        const field = id => dialog.getContentElement('info', id);
        const name = normalizeName(field('wjFormName').getValue());
        field('wjFormName').setValue(name);
        if (!name) {
            dialog.selectPage('info');
            field('wjFormName').focus();
            WJ.notifyError(WJ.translate('datatables.field.required.error.js'));
            return;
        }
        opening.ready = false;
        field('wjFormName').disable();
        dialog.disableButton('ok');
        try {
            if (!await approved(name, opening)) return;
            const owner = dialog.getElement().$.ownerDocument.defaultView;
            await owner.saveAttributes(dialog, $);
            if (active !== opening) return;
            if (field('action').getValue().includes('/formmail.do')) {
                field('action').setValue('/formmail.do?savedb=' + name);
            }
            originalOk.call(dialog);
            dialog.hide();
        } catch (error) {
            if (active === opening) WJ.notifyError(WJ.translate('datatables.error.system.js'));
        } finally {
            if (active === opening) {
                opening.ready = true;
                field('wjFormName').enable();
                dialog.enableButton('ok');
            }
        }
    }

    definition.onOk = function() {
        if (active?.ready) save(active);
        return false;
    };
}
