import { reviewText as t } from './review-results';

// An inactive Bootstrap pane is hidden, but its fields can still be available.
function available(element, modal, pane) {
    if (!element || !modal.contains(element)) return false;
    for (let current = element; current && current !== modal; current = current.parentElement) {
        if (current.matches(':disabled,[readonly],[hidden],[inert],.disabled,.noperms,[aria-disabled="true"]')) return false;
        const style = window.getComputedStyle(current);
        if (current !== pane && (style.display === 'none' || style.visibility === 'hidden')) return false;
    }
    return true;
}

/** Resolve the live input, including custom fields replaced by WebJET after opening the editor. */
export function reviewField(editor, modal, name) {
    if (!editor.fields().includes(name)) return null;
    const field = editor.field(name).node();
    const pane = field?.closest('.tab-pane');
    const tab = pane && modal.querySelector('[aria-controls="' + pane.id + '"]');
    if (!available(tab, modal)) return null;
    const label = field.querySelector('label')?.firstChild?.textContent.trim();
    if (!label) return null;
    if (name === 'fieldR' || name === 'fieldS') {
        // Ninja defaults declare the semantic role in the configured label. R/S alone are arbitrary.
        const definition = editor.currentJson?.editorFields?.fieldsDefinition?.find(item =>
            (item.customPrefix || 'field') + String(item.key).toUpperCase() === name);
        const role = name === 'fieldR' ? /\bog:title\b/i : /\bog:description\b/i;
        if (!definition || definition.disabled || !['text', 'textarea'].includes(definition.type) ||
            definition.label?.trim() !== label || !role.test(label)) return null;
    }
    const input = field.querySelector('input:checked') || field.querySelector('input:not([type=hidden]),textarea,select');
    if (!input || input.matches(':disabled,[readonly],[aria-disabled="true"]')) return null;
    if (['fieldR', 'fieldS'].includes(name) && !input.matches('input[type=text],input:not([type]),textarea')) return null;
    const control = input.closest('.bootstrap-select')?.querySelector('button.dropdown-toggle') || input;
    if (!available(control, modal, pane)) return null;
    return { name, field, pane, tab, control, label, destination: t('destination', label, tab.textContent.trim()) };
}

/** A rendered value can include a template suffix or fall back to the template group. Never write it back. */
export function reviewActions(editor, modal, field, snapshot, snippet) {
    const get = name => reviewField(editor, modal, name);
    const filled = value => typeof value === 'string' && value.trim().length > 0;
    const actions = [];
    function add(target, label) {
        if (target) actions.push({ ...target, action: label });
    }
    if (field === 'title') {
        const seo = get('fieldR');
        if (filled(snapshot.fieldR)) {
            if (seo) add(seo, t('editSeoTitle'));
            else if (snapshot.title && snippet.title?.includes(snapshot.title)) add(get('title'), t('editTitle'));
        } else {
            add(get('title'), t('editTitle'));
            add(seo, t('addTitle'));
        }
    } else if (field === 'description') {
        const seo = get('fieldS');
        if (filled(snapshot.fieldS)) add(seo, t('editDescription'));
        else {
            add(seo, t('addDescription'));
            if (!snippet.description || filled(snapshot.htmlData)) add(get('htmlData'), t('editPerex'));
        }
    } else if (field === 'searchable' || field === 'followLinks') add(get(field), t('settings'));
    return actions;
}
