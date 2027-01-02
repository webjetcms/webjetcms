import { initSelectPicker } from "./select-picker";

/**
 * Binds pickers and keyboard handlers to the dialog's document for each opening.
 * @param {Object} dialog - CKEditor dialog in the administration window or a Page Builder frame.
 * @returns {function(): void} Initializes newly loaded selects while the dialog is visible.
 */
export function bindDialogSelects(dialog) {
    const pickers = [];
    let openPicker;

    function closeMenu() {
        openPicker?.dropdown.hide();
    }

    function outsidePointer(event) {
        if (openPicker && !openPicker.$newElement[0].contains(event.target) && !openPicker.$menu[0].contains(event.target)) {
            closeMenu();
        }
    }

    // Bootstrap listens on document capture. Route only this dialog's picker keys
    // before they reach Bootstrap or CKEditor's own dialog keyboard shortcuts.
    function pickerKeydown(event) {
        const picker = pickers.find(item => item.$button[0].contains(event.target) || item.$menuInner[0].contains(event.target));
        if (!picker || event.altKey || event.ctrlKey || event.metaKey) return;
        const open = picker === openPicker;
        if (!open && ['Tab', 'Escape'].includes(event.key)) return;
        event.stopPropagation();
        if (event.key === 'Tab') {
            event.preventDefault();
            closeMenu();
            dialog.changeFocus(event.shiftKey ? -1 : 1);
        } else if (!open && ['Enter', ' '].includes(event.key)) {
            event.preventDefault();
            picker.$button.trigger('click.bs.dropdown.data-api');
        } else {
            const target = picker.$menuInner[0].contains(event.target) ? picker.$menuInner[0] : picker.$button[0];
            picker.keydown.call(target, window.jQuery.Event(event));
        }
    }

    function initializePickers() {
        const root = dialog.getElement().$;
        root.ownerDocument.addEventListener('pointerdown', outsidePointer);
        root.ownerDocument.defaultView.addEventListener('keydown', pickerKeydown, true);
        const fields = new Map();
        dialog.foreach(field => {
            if (field.type === 'select' && !field.notAllowed) fields.set(field.getInputElement().$, field);
        });
        root.querySelectorAll('select').forEach(select => {
            // Editable option lists must keep their visible rows and selection API.
            if (select.multiple || select.size > 1) return;
            const field = fields.get(select);
            const $select = window.jQuery(select);
            if ($select.data('selectpicker')) return;
            initSelectPicker(select, { container: root, liveSearch: false, width: '100%', style: 'btn-outline-secondary', placeholder: null });
            const picker = $select.data('selectpicker');
            if (!picker) return;
            pickers.push(picker);
            picker.$newElement.removeClass('cke_dialog_ui_input_select');

            const label = select.labels[0] || select.closest('tr')?.querySelector('td');
            if (label) picker.$button.attr('aria-label', label.textContent.trim());

            // Page Builder's iframe cannot use the admin document's delegated click handler.
            picker.$button.removeAttr('data-bs-toggle').on('click.bs.dropdown.data-api', event => {
                event.stopPropagation();
                picker.dropdown.toggle();
            }).on('focus', () => field?.fire('focus'));
            picker.$menuInner.on('click', '[role=option]', () => picker.dropdown.hide());
            $select.on('shown.bs.select', () => { openPicker = picker; })
                .on('hidden.bs.select', () => { if (openPicker === picker) openPicker = null; });
        });
    }

    dialog.on('show', initializePickers, null, null, 20);

    dialog.on('selectPage', closeMenu);
    dialog.on('hide', () => {
        const doc = dialog.getElement().$.ownerDocument;
        doc.removeEventListener('pointerdown', outsidePointer);
        doc.defaultView.removeEventListener('keydown', pickerKeydown, true);
        closeMenu();
        for (const picker of pickers) {
            picker.dropdown.dispose();
            picker.destroy();
        }
        pickers.length = 0;
    });
    return () => {
        if (dialog.getElement().isVisible()) initializePickers();
    };
}
