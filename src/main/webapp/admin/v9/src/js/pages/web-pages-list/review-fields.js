import { reviewText as t } from './review-results';

// An inactive Bootstrap pane is hidden, but its fields can still be available.
function available(element, modal, pane) {
    if (!element || !modal.contains(element)) return false;
    for (let current = element; current && current !== modal; current = current.parentElement) {
        if (current.matches(':disabled,[readonly],[hidden],[inert]:not(.wj-review-covered),.disabled,.noperms,[aria-disabled="true"]')) return false;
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
    if (['fieldQ', 'fieldR', 'fieldS'].includes(name)) {
        // Ninja defaults declare the semantic role in the configured label. The field key alone is arbitrary.
        const definition = editor.currentJson?.editorFields?.fieldsDefinition?.find(item =>
            (item.customPrefix || 'field') + String(item.key).toUpperCase() === name);
        if (!definition || definition.disabled || definition.label?.trim() !== label) return null;
        if (name === 'fieldQ') {
            if (definition.type !== 'link' || !/^(Kanonická URL adresa|Canonical URL)$/i.test(label)) return null;
        } else {
            const role = name === 'fieldR' ? /\bog:title\b/i : /\bog:description\b/i;
            if (!['text', 'textarea'].includes(definition.type) || !role.test(label)) return null;
        }
    }
    const input = field.querySelector('input:checked') || field.querySelector('input:not([type=hidden]),textarea,select');
    if (!input || input.matches(':disabled,[readonly],[aria-disabled="true"]')) return null;
    if (name === 'fieldQ' && !input.matches('input[type=text],input:not([type])')) return null;
    if (['fieldR', 'fieldS'].includes(name) && !input.matches('input[type=text],input:not([type]),textarea')) return null;
    const control = input.closest('.bootstrap-select')?.querySelector('button.dropdown-toggle') || input;
    if (!available(control, modal, pane)) return null;
    return { name, field, pane, tab, control, label, destination: t('destination', label, tab.textContent.trim()) };
}

// Some templates escape Ninja's ResponseUtils.filter output again. Compare both
// forms with meta.content without changing the text used for SEO checks.
const descriptionEntities = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
function matchesDescription(value, description) {
    if (typeof value !== 'string') return false;
    const text = value.replace(/\s+/g, ' ').trim();
    return text === description || text.replace(/[&<>"']/g, char => descriptionEntities[char]) === description;
}

function matchesAnnotation(value, description) {
    if (matchesDescription(value, description)) return true;
    // Ninja's getPerexPre() inserts a literal <br/> after each plain-text newline.
    return typeof value === 'string' && value.includes('\n') && !/[<>]/.test(value) &&
        matchesDescription(value.replace(/\n/g, '\n<br/>'), description);
}

/** A rendered value can include a template suffix or fall back to the template group. Never write it back. */
export function reviewActions(editor, modal, field, snapshot, snippet) {
    const get = name => {
        const live = reviewField(editor, modal, name);
        const checked = snapshot.checkedFields?.get(name);
        return live && checked && ['control', 'tab', 'pane', 'field', 'destination'].every(key => live[key] === checked[key]) ? live : null;
    };
    const filled = value => typeof value === 'string' && value.trim().length > 0;
    const actions = [];
    function add(target, label, detailOnly = false) {
        if (target) actions.push({ ...target, action: label, detailOnly });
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
        const { description } = snippet;
        const hasSeo = filled(snapshot.fieldS);
        if (!description) {
            if (!hasSeo) add(seo, t('addDescription'));
            if (!filled(snapshot.htmlData)) add(get('htmlData'), t('editPerex'));
        } else if (matchesDescription(snapshot.fieldS, description)) {
            add(seo, t('editDescription'));
        } else {
            if (matchesAnnotation(snapshot.htmlData, description)) add(get('htmlData'), t('editPerex'));
            // Creating an override is never a shortcut for editing the rendered text.
            if (!hasSeo) add(seo, t('createDescription'), true);
        }
    } else if (field === 'canonical') {
        const target = get('fieldQ');
        if (target && target.control.value === snapshot.fieldQ) {
            add(target, t('editCanonical'));
        }
    } else if (field === 'searchable' || field === 'followLinks') add(get(field), t('settings'));
    return actions;
}
