import { checkAiResponse } from './chat-history-api';
import { setChatTooltip, disposeChatTooltips } from './chat-tooltips';

let nextPickerId = 0;
const icons = { skill: 'ti-book', group: 'ti-stack-2', tool: 'ti-tool' };
const normalize = text => text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/** Suggest references in the draft. Selecting one never submits a message or executes a tool. */
export function initChatReferences(input, highlights, panel, assistantId, translate) {
    const menu = document.createElement('div');
    menu.className = 'ai-chat-references';
    menu.id = 'ai-chat-references-' + ++nextPickerId;
    menu.hidden = true;
    const filters = document.createElement('div');
    filters.className = 'ai-chat-reference-filters';
    filters.setAttribute('role', 'toolbar');
    filters.setAttribute('aria-label', translate('references_filter'));
    const results = document.createElement('div');
    results.id = menu.id + '-results';
    results.setAttribute('role', 'listbox');
    results.setAttribute('aria-label', translate('references'));
    menu.append(filters, results);
    panel.prepend(menu);
    input.setAttribute('aria-autocomplete', 'list');
    input.setAttribute('aria-controls', results.id);

    let filter = 'all';
    const buttons = ['all', ...Object.keys(icons)].map(kind => {
        const button = document.createElement('button');
        button.type = 'button';
        button.dataset.filter = kind;
        button.setAttribute('aria-controls', results.id);
        if (icons[kind]) button.innerHTML = '<i aria-hidden="true" class="ti ' + icons[kind] + '"></i>';
        button.append(translate(kind === 'all' ? 'references_all' : kind + 's'), document.createElement('span'));
        button.onclick = () => {
            filter = kind;
            render();
            input.focus({ preventScroll: true });
        };
        filters.append(button);
        return button;
    });

    let request, catalog, methods, start, end, active;
    const resize = new ResizeObserver(() => {
        if (menu.hidden) return;
        const available = panel.getBoundingClientRect().top - panel.closest('.ai-chat').getBoundingClientRect().top;
        menu.style.maxHeight = Math.min(380, Math.max(80, available - 16)) + 'px';
    });

    function close() {
        if (menu.hidden) return;
        // A pasted tool can still need the pending catalog after the picker closes.
        if (request && !highlights.querySelector('[data-reference="tool"]')) {
            request.abort();
            request = null;
        }
        catalog = active = null;
        resize.disconnect();
        disposeChatTooltips(menu);
        menu.hidden = true;
        filter = 'all';
        results.replaceChildren();
        input.removeAttribute('aria-activedescendant');
    }

    function highlight() {
        // Mirror only the backgrounds. The native textarea owns the text, selection and caret.
        const fragment = document.createDocumentFragment();
        let end = 0;
        for (const match of input.value.matchAll(/@(tool|group)\([A-Za-z0-9_.$-]+\)|@(skill)\((?:[^()\r\n]|\([^()\r\n]*\))+\)/g)) {
            const span = document.createElement('span');
            span.dataset.reference = match[1] || match[2];
            span.textContent = match[0];
            if (match[1] === 'tool') {
                const method = methods?.get(match[0]);
                if (method) span.dataset.method = method;
                if (!methods && !request) loadCatalog();
            }
            fragment.append(input.value.slice(end, match.index), span);
            end = match.index + match[0].length;
        }
        if (end) fragment.append(input.value.slice(end));
        highlights.replaceChildren(fragment);
        highlights.scrollTop = input.scrollTop;
    }

    function select(row) {
        active?.setAttribute('aria-selected', 'false');
        active = row;
        active.setAttribute('aria-selected', 'true');
        input.setAttribute('aria-activedescendant', row.id);
    }

    function insert(row) {
        input.setRangeText(row.dataset.token, start, end, 'end');
        close();
        input.focus();
        input.dispatchEvent(new window.Event('input', { bubbles: true }));
    }

    function render() {
        const query = normalize(input.value.slice(start + 1, end)).trimEnd();
        disposeChatTooltips(results);
        results.replaceChildren();
        active = null;
        input.removeAttribute('aria-activedescendant');
        const matches = {};
        let total = 0;
        for (const kind of Object.keys(icons)) {
            matches[kind] = (catalog[kind + 's'] || []).filter(({ name, description, httpMethod }) =>
                normalize([name, description, httpMethod].join(' ')).includes(query));
            total += matches[kind].length;
        }
        if (!total && input.value.slice(start, end).includes(' ')) return close();
        filters.hidden = false;
        for (const button of buttons) {
            const kind = button.dataset.filter;
            button.lastElementChild.textContent = kind === 'all' ? total : matches[kind].length;
            button.setAttribute('aria-pressed', String(kind === filter));
            button.tabIndex = kind === filter ? 0 : -1;
        }

        let index = 0;
        for (const [kind, entries] of Object.entries(matches)) {
            if (!entries.length || (filter !== 'all' && filter !== kind)) continue;
            const group = document.createElement('div');
            const title = translate(kind + 's');
            group.setAttribute('role', 'group');
            group.setAttribute('aria-label', title);
            // Preview each category on opening. Searching or choosing a filter shows all matches.
            const visible = filter === 'all' && !query ? entries.slice(0, 2) : entries;
            if (filter === 'all') {
                const heading = document.createElement('div');
                heading.className = 'ai-chat-reference-heading';
                heading.textContent = visible.length < entries.length ? title + ' · ' + visible.length + '/' + entries.length : title;
                group.append(heading);
            }
            for (const { name, description, httpMethod, toolCount } of visible) {
                const row = document.createElement('div');
                row.id = menu.id + '-' + index++;
                row.setAttribute('role', 'option');
                row.setAttribute('aria-selected', 'false');
                row.dataset.token = '@' + kind + '(' + name + ')';
                // Initialize only hovered rows, before Bootstrap handles the same mouseover.
                row.addEventListener('mouseover', () => setChatTooltip(row, [name, description].filter(Boolean).join('\n')),
                    { capture: true, once: true });
                row.innerHTML = '<i aria-hidden="true"></i><strong class="text-truncate"></strong><small class="text-truncate"></small>';
                row.firstChild.className = 'ti ' + icons[kind];
                const labeledGroup = kind === 'group' && description;
                row.children[1].textContent = labeledGroup ? description : name;
                row.children[2].textContent = labeledGroup ? name : description || '';
                if (httpMethod || kind === 'group') {
                    const badge = document.createElement('span');
                    badge.className = 'badge';
                    if (httpMethod) {
                        row.firstChild.dataset.method = httpMethod;
                        badge.dataset.method = httpMethod;
                    }
                    badge.textContent = httpMethod || translate('group_count', toolCount);
                    row.append(badge);
                }
                group.append(row);
                if (!active) select(row);
            }
            results.append(group);
        }
        if (!active) results.textContent = translate('references_empty');
        results.scrollTop = 0;
    }

    input.addEventListener('input', () => {
        end = input.selectionStart;
        const prefix = input.value.slice(0, end);
        const trigger = prefix.lastIndexOf('$');
        if (trigger < 0 || end !== input.selectionEnd || (trigger && !/[\s([{]/.test(prefix[trigger - 1]))) return close();
        const query = prefix.slice(trigger + 1);
        // Continue a multiword search only while its picker is open. Leave currency amounts alone.
        if (/^[\s\d]|[\r\n]/.test(query) || (query.includes(' ') && (menu.hidden || trigger !== start))) return close();
        start = trigger;
        if (catalog) return render();
        if (!menu.hidden) return;

        menu.hidden = false;
        filters.hidden = true;
        results.textContent = '…';
        resize.observe(panel.closest('.ai-chat'));
        resize.observe(panel);
        if (!request) loadCatalog();
    });

    async function loadCatalog() {
        request = new AbortController();
        const { signal } = request;
        try {
            const response = await fetch('/admin/rest/ai/assistant/references/?assistantId=' + encodeURIComponent(assistantId), {
                signal, cache: 'no-store', redirect: 'error',
                headers: { Accept: 'application/json', 'X-CSRF-Token': window.csrfToken }
            });
            checkAiResponse(response, 'HTTP ' + response.status);
            const data = await response.json();
            if (signal.aborted) return;
            methods = new Map(data.tools.map(tool => ['@tool(' + tool.name + ')', tool.httpMethod]));
            highlight();
            if (!menu.hidden) {
                catalog = data;
                render();
            }
        } catch {
            if (!signal.aborted) {
                methods = new Map();
                results.textContent = translate('references_error');
            }
        } finally {
            if (!signal.aborted) request = null;
        }
    }

    menu.addEventListener('mousedown', event => event.preventDefault());
    menu.addEventListener('click', event => {
        const row = event.target.closest('[role="option"]');
        if (row) insert(row);
    });
    // Shift+Tab reaches the selected filter. Arrow keys move between filters without losing the draft.
    filters.addEventListener('keydown', event => {
        if (event.key === 'Escape') {
            event.preventDefault();
            event.stopPropagation();
            input.focus();
            close();
        } else if (['ArrowLeft', 'ArrowRight'].includes(event.key)) {
            event.preventDefault();
            const offset = event.key === 'ArrowRight' ? 1 : -1;
            buttons[(buttons.indexOf(event.target) + offset + buttons.length) % buttons.length].focus();
        }
    });
    input.addEventListener('blur', event => {
        if (!menu.contains(event.relatedTarget)) close();
    });
    menu.addEventListener('focusout', event => {
        if (event.relatedTarget !== input && !menu.contains(event.relatedTarget)) close();
    });
    input.addEventListener('selectionchange', () => {
        if (input.selectionStart !== end || input.selectionEnd !== end) close();
    });
    input.addEventListener('keydown', event => {
        if (menu.hidden || event.isComposing || event.keyCode === 229) return;
        const key = event.key;
        if (event.shiftKey) {
            if (key === 'Tab' && !filters.hidden) {
                event.preventDefault();
                filters.querySelector('[aria-pressed="true"]').focus();
            }
            return;
        }
        if (!['Escape', 'Enter', 'Tab', 'ArrowDown', 'ArrowUp'].includes(key)) return;
        if (!active && key !== 'Escape' && key !== 'Enter') return;
        event.preventDefault();
        event.stopImmediatePropagation();
        if (key === 'Escape') return close();
        if (!active) return;
        if (key === 'Enter' || key === 'Tab') return insert(active);
        const rows = [...menu.querySelectorAll('[role="option"]')];
        const offset = key === 'ArrowDown' ? 1 : -1;
        select(rows[(rows.indexOf(active) + offset + rows.length) % rows.length]);
        active.scrollIntoView({ block: 'nearest' });
    });
    return {
        highlight,
        unmount() {
            close();
            request?.abort();
            request = methods = null;
        }
    };
}
