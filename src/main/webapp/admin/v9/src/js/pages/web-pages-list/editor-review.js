import { node, icon, containNativeScroll } from '../../dashboard/widget-utils';
import { analyzeSeo, parseKeyphrases, phraseRange, REVIEW_MARKER, httpUrl } from './review-seo';
import { detailBaseline, updatedFinding, reviewResults, reviewText as t } from './review-results';
import { reviewRegions, signature, visualEditor, bindHtmlEditor, bindSources, liveSource, bindApplications, componentEdit } from './review-targets';
import { reviewActions, reviewField } from './review-fields';

const part = (name, tag = 'div', text) => node(tag, 'wj-editor-review__' + name, text);
const verdictText = status => t('status.' + (status === 'error' ? 'unmet' : status));
// Keep the supported WCAG levels aligned with src/test/webapp/helpers/a11yhelper.js.
export const WCAG_TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'];

/**
 * Loads Slovak or Czech axe diagnostics. Other languages use the English defaults.
 * @param {string} [language] - Defaults to the administration language or Slovak when unset.
 * @returns {Promise<Object|null>} Native axe locale, or null to retain the engine's default messages.
 */
export async function reviewAxeLocale(language = window.userLng || 'sk') {
    if (language === 'sk') return (await import(/* webpackChunkName: "editor-review-axe-sk" */ './review-locales/sk.json')).default;
    if (language === 'cs' || language === 'cz') return (await import(/* webpackChunkName: "editor-review-axe-cs" */ './review-locales/cs.json')).default;
    return null;
}

/**
 * Resolves relative assets from the page directory because srcdoc inherits the editor URL.
 * @param {string} html - Rendered preview from the server.
 * @param {string} pageUrl - Absolute public URL supplying the path on the preview server.
 * @returns {string} Preview with a fallback base in the head, preserving any explicit base URL.
 */
function previewHtml(html, pageUrl) {
    if (/<base\b[^>]*\bhref\s*=/i.test(html)) return html;
    const base = document.createElement('base');
    base.href = window.location.origin + new URL(pageUrl).pathname;
    return html.replace(/<head\b[^>]*>/i, head => head + base.outerHTML);
}

const button = (label, action, symbol, className = 'btn btn-sm btn-outline-secondary') => {
    const element = node('button', className);
    element.type = 'button';
    if (symbol) element.append(icon('ti-' + symbol));
    if (label) element.append(label);
    element.addEventListener('click', action);
    return element;
};

/**
 * Reads unsaved values, retaining configured-out fields without submitting or modifying the Editor.
 * @param {Object} editor - DataTables Editor with currentJson and live fields.
 * @returns {Object} Detached page payload with nested fields, custom multiselects and boolean checkboxes normalized.
 */
export function reviewSnapshot(editor) {
    const snapshot = JSON.parse(JSON.stringify(editor.currentJson || {}));
    // Review uses the local input. Stored assignments never belong in the HTML preview request.
    if (snapshot.editorFields) {
        delete snapshot.editorFields.seoOriginal;
        delete snapshot.editorFields.seoKeyphrases;
    }
    for (const name of editor.fields()) {
        const parts = name.split('.');
        if (parts.some(part => ['__proto__', 'constructor', 'prototype'].includes(part))) continue;
        let parent = snapshot;
        for (const part of parts.slice(0, -1)) parent = parent[part] ??= {};
        const value = editor.get(name);
        // Match DataTables' prepareCustomFieldsDataBeforeSend without triggering submission.
        parent[parts[parts.length - 1]] = /^field[A-T]$/.test(name) && Array.isArray(value) ? value.join('|') : value;
    }
    return JSON.parse(JSON.stringify(snapshot, (key, value) => {
        if (Array.isArray(value) && value.length === 1 && [true, false, 'true', 'false'].includes(value[0])) {
            return value[0] === true || value[0] === 'true';
        }
        return value;
    }));
}

/**
 * Match the browser's element tree to HTML start tags, including repeated elements.
 * The DOM alone loses line breaks in tags, comments and markup repaired by the parser.
 * Leave implicit elements and divergent subtrees without a line instead of guessing.
 */
function reviewLocations(root, html, parser, injectedBase = null) {
    const locations = new WeakMap();
    if (!parser || !html) return locations;
    const starts = new Map();
    const options = { sourceCodeLocationInfo: true, scriptingEnabled: false };
    const tree = root.documentElement ? parser.parse(html, options) : parser.parseFragment(html, options);
    function match(parent, parsed) {
        const children = parsed.childNodes.filter(child => child.tagName);
        // The sandbox may contain a fallback base that is absent from the server response.
        const elements = parent === injectedBase?.parentNode ? [...parent.children].filter(element => element !== injectedBase) : parent.children;
        if (elements.length !== children.length) return;
        children.forEach((child, index) => {
            const element = elements[index];
            if (element.localName !== child.tagName) return;
            const tag = child.sourceCodeLocation?.startTag;
            if (tag && html[tag.startOffset] === '<' && html[tag.endOffset - 1] === '>') {
                // Reconstructed formatting elements can share a single source tag.
                if (starts.has(tag.startOffset)) locations.delete(starts.get(tag.startOffset));
                else {
                    starts.set(tag.startOffset, element);
                    locations.set(element, tag);
                }
            }
            if (element.childElementCount) match(element, child);
        });
    }
    match(root, tree);
    return locations;
}

function markElements(root, locations) {
    const sources = new Map(), occurrences = new Map();
    const lines = new Map();
    root.querySelectorAll('*').forEach((element, index) => {
        const key = signature(element), occurrence = occurrences.get(key) || 0;
        occurrences.set(key, occurrence + 1);
        const id = String(index);
        const source = { tag: element.tagName.toLowerCase(), signature: key, text: element.textContent, occurrence };
        const location = locations.get(element);
        if (location) {
            const { startLine, endLine, startOffset, endOffset } = location;
            Object.assign(source, { line: startLine, endLine, startOffset, endOffset });
            const group = startLine + ':' + source.tag;
            if (!lines.has(group)) lines.set(group, []);
            lines.get(group).push(source);
        }
        sources.set(id, source);
        element.setAttribute(REVIEW_MARKER, id);
    });
    for (const group of lines.values()) {
        if (group.length < 2) continue;
        group.sort((a, b) => a.startOffset - b.startOffset);
        group.forEach((source, i) => { source.order = i + 1; });
    }
    return sources;
}

/**
 * Adds source markers to a detached preview, retaining full documents and fragment styles/scripts.
 * @param {string} html - Unsaved editor HTML, never modified in the live editor.
 * @param {Object} [parser] - HTML parser providing positions in the original editor source.
 * @returns {{html: string, sources: Map<string, Object>}} Preview and opening tag positions in the original HTML.
 */
export function markReviewSource(html, parser) {
    if (/^\s*(?:<!--[\s\S]*?-->\s*)*<(?:!doctype\s|(?:html|head|body)[\s>])/i.test(html)) {
        const doc = new DOMParser().parseFromString(html, 'text/html');
        const sources = markElements(doc.body, reviewLocations(doc, html, parser));
        const doctype = doc.doctype ? new XMLSerializer().serializeToString(doc.doctype) + '\n' : '';
        return { html: doctype + doc.documentElement.outerHTML, sources };
    }

    const fragment = document.createElement('template');
    fragment.innerHTML = html;
    const sources = markElements(fragment.content, reviewLocations(fragment.content, html, parser));
    return { html: fragment.innerHTML, sources };
}

/** Optional review sidebar for the full page editor, independent of the CKEditor distribution. */
export class EditorReview {
    /** @param {Object} datatable - WebJET page table exposing EDITOR, DATA and permission checks. */
    constructor(datatable) {
        this.table = datatable;
        this.editor = datatable.EDITOR;
        this.generation = 0;
        this.requests = new Set();
    }

    /** Attach the sidebar only when the user can preview pages and edit the current content. */
    bindEvents() {
        // The shared page editor also runs in modules whose users cannot open PreviewController.
        if (!WJ.hasPermission('menuWebpages')) return;
        window.addEventListener('WJ.DTE.opened', event => {
            if (event.detail.id === this.table.DATA.id && ['edit', 'create'].includes(event.detail.action) &&
                this.table.hasPermission(event.detail.action) && this.editor.fields().includes('data')) this.mount(event.detail.action);
        });
        this.editor.on('preSubmit.review', (event, data, action) => {
            if (!['create', 'edit'].includes(action) || !this.panel?.isConnected) return;
            const rows = Object.values(data.data);
            if (rows.length !== 1 || !rows[0].editorFields) return;
            const fields = rows[0].editorFields;
            const { names, invalid } = this.updatePhrase();
            if (invalid) {
                this.showInvalidPhrase(invalid);
                return false;
            }
            this.submittedPhrase = { input: this.phrase, value: this.phrase.value };
            if (this.phrase.value !== this.initialPhrase || (action === 'create' && names.length)) {
                fields.seoKeyphrases = names;
                fields.seoOriginal = this.original;
            }
        });
        this.editor.on('submitSuccess.review', (event, json) => {
            const saved = json.data?.[0];
            if (!this.panel?.isConnected || this.submittedPhrase?.input !== this.phrase || !saved?.editorFields?.seoKeyphrases) return;
            // A work copy keeps the dialog open. Only replace the submitted text if it is still current.
            this.loadPhrases(saved.editorFields, this.phrase.value !== this.submittedPhrase.value);
        });
        this.editor.on('close.review', () => this.dispose());
    }

    mount(action = 'edit') {
        this.dispose();
        this.action = action;
        this.modal = document.getElementById(`${this.table.DATA.id}_modal`);
        this.body = this.modal?.querySelector('.DTE_Body');
        const dialogButtons = this.modal?.querySelector('.dialog-buttons');
        if (!this.body || !dialogButtons) return;
        this.controller = new AbortController();
        this.panel = node('aside', 'wj-editor-review');
        this.panel.id = `${this.table.DATA.id}-review`;
        this.panel.setAttribute('aria-label', t('title'));
        this.panel.hidden = true;
        this.filter = null;
        this.collapsed = new Set();
        this.panel.addEventListener('keydown', event => {
            if (event.key === 'Escape') {
                event.preventDefault();
                event.stopPropagation();
                if (!this.sheet.hidden) this.hideDetail();
                else this.toggle(false);
            } else if (event.key === 'Tab' && this.mobile?.matches) {
                // Both the editor header and footer are inert in the full-screen view.
                const scope = this.sheet.hidden ? this.list : this.sheet;
                const controls = [...scope.querySelectorAll('button, input, summary, a[href], [tabindex]')]
                    .filter(el => el.tabIndex >= 0 && !el.disabled && !el.closest('[inert]') && el.getClientRects().length);
                const first = controls[0], last = controls.at(-1);
                if (event.target === (event.shiftKey ? first : last)) {
                    event.preventDefault();
                    (event.shiftKey ? last : first).focus();
                }
            } else if (event.key === 'Enter' || event.key === ' ') event.stopPropagation();
        });
        const heading = part('heading');
        const title = node('h2');
        title.append(icon('ti-list-check'), t('title'));
        this.info = button('', () => this.showInfo(), 'info-circle', 'review-square');
        this.info.setAttribute('aria-label', t('info'));
        this.closeButton = button('', () => this.toggle(false), 'x', 'review-square review-close');
        const close = WJ.translate('button.close');
        this.closeButton.setAttribute('aria-label', close);
        this.closeButton.append(node('span', '', close));
        heading.append(title, this.info, this.closeButton);
        this.status = part('status', 'p', t('intro'));
        this.status.setAttribute('role', 'status');
        this.header = part('header');
        this.filters = part('filters');
        this.filters.hidden = true;
        this.filters.setAttribute('role', 'group');
        this.filters.setAttribute('aria-label', t('filters'));
        for (const [key, symbol] of [['error', 'alert-circle'], ['manual', 'eye'], ['seo', 'bulb']]) {
            const tile = button('', () => this.applyFilter(this.filter === key ? null : key), null, 'review-tile');
            tile.dataset.filter = key;
            tile.setAttribute('aria-pressed', 'false');
            const action = t('filter.' + key);
            const glyph = icon('ti-' + symbol);
            glyph.title = action;
            const total = node('span');
            total.append(glyph, node('span', 'visually-hidden', action + ' '), node('b'));
            tile.append(total, node('small'));
            this.filters.append(tile);
        }
        this.filterNote = part('filter-note');
        const hint = node('span');
        hint.id = this.panel.id + '-filter-hint';
        hint.setAttribute('aria-live', 'polite');
        this.filters.setAttribute('aria-describedby', hint.id);
        this.filterNote.hidden = true;
        this.filterNote.append(hint, button(t('all'), () => {
            this.filters.querySelector('[aria-pressed="true"]').focus();
            this.applyFilter(null);
        }, 'x', 'review-action'));
        this.header.append(heading, this.status, this.filters, this.filterNote);
        this.results = part('results');
        this.results.setAttribute('role', 'region');
        this.results.setAttribute('aria-label', t('results'));
        this.results.tabIndex = 0;
        this.results.append(part('hint', 'p', t('scope')));
        this.sheet = part('sheet');
        this.sheet.hidden = true;
        this.footer = part('footer');
        this.mountPhrase();
        this.refresh = button(t('run'), () => this.run(), 'refresh', 'btn btn-primary review-refresh');
        this.footer.append(this.refresh);
        this.list = part('list');
        this.list.append(this.header, this.results, this.footer);
        this.panel.append(this.list, this.sheet);
        containNativeScroll(this.list, this.controller.signal);
        containNativeScroll(this.results, this.controller.signal);
        containNativeScroll(this.sheet, this.controller.signal);
        this.body.after(this.panel);
        this.toggleButton = button(t('toggle'), () => this.toggle(this.panel.hidden), 'list-check', 'btn btn-outline-secondary wj-editor-review-toggle');
        this.toggleButton.setAttribute('aria-controls', this.panel.id);
        this.toggleButton.setAttribute('aria-expanded', 'false');
        dialogButtons.prepend(this.toggleButton);
        this.watchLayout();
        this.timer = window.setInterval(() => {
            if (this.panel.hidden || !this.lastSnapshot || this.busy || this.stale) return;
            if (!this.matchesSnapshot()) this.markStale();
            else if (this.snapshot?.htmlEditor) {
                const disabled = !this.canEdit() || !this.htmlAvailable();
                this.panel.querySelectorAll('.review-focus-source').forEach(button => button.disabled = disabled);
            }
        }, 2000);
    }

    isDirty() {
        return this.panel?.isConnected && this.phrase.value !== this.initialPhrase;
    }

    loadPhrases(fields, keepInput = false) {
        this.original = fields?.seoKeyphrases || [];
        this.initialPhrase = this.original.join(', ');
        if (keepInput) return;
        if (this.phrase.value !== this.initialPhrase) this.markStale();
        this.phrase.value = this.initialPhrase;
        this.updatePhrase();
    }

    showInvalidPhrase({ start, end }) {
        if (this.panel.hidden) this.toggle(true);
        if (!this.sheet.hidden) this.hideDetail();
        if (this.phrase.parentElement.hidden) this.footer.querySelector('.review-key').click();
        this.phrase.focus();
        this.phrase.setSelectionRange(start, end);
        this.phrase.parentElement.scrollIntoView?.({ block: 'nearest', behavior: 'instant' });
    }

    mountPhrase() {
        const box = part('phrase');
        box.hidden = true;
        box.id = this.panel.id + '-keyphrase';
        const label = node('label', '', t('keyphrase'));
        this.phrase = node('input', 'form-control');
        this.phrase.type = 'text';
        this.phrase.id = this.panel.id + '-phrase';
        label.htmlFor = this.phrase.id;
        const hint = part('hint', 'p', t('keyphraseHint'));
        hint.append(' ', node('span', 'd-block', t('keyphraseSave')));
        hint.id = this.phrase.id + '-hint';
        const error = part('phrase-error', 'p');
        error.id = this.phrase.id + '-error';
        error.setAttribute('aria-live', 'polite');
        error.setAttribute('aria-atomic', 'true');
        const toggle = button('', () => {
            box.hidden = !box.hidden;
            toggle.setAttribute('aria-expanded', String(!box.hidden));
            if (!box.hidden) this.phrase.focus();
        }, 'key', 'review-key');
        toggle.setAttribute('aria-controls', box.id);
        toggle.setAttribute('aria-expanded', 'false');
        const text = node('span');
        toggle.append(text);
        this.updatePhrase = () => {
            const { names, invalid } = parseKeyphrases(this.phrase.value);
            const message = invalid ? t(invalid.reason, invalid.position, invalid.length, invalid.limit) : '';
            if (error.textContent !== message) error.textContent = message;
            if (this.phrase.getAttribute('aria-invalid') !== String(!!invalid)) {
                this.phrase.setAttribute('aria-describedby', invalid ? error.id + ' ' + hint.id : hint.id);
                this.phrase.setAttribute('aria-invalid', String(!!invalid));
            }
            const labelText = t('phrase') + (names.length ? ' (' + names.length + ')' : '');
            if (text.textContent !== labelText) text.textContent = labelText;
            toggle.classList.toggle('is-used', names.length > 0);
            return { names, invalid };
        };
        this.loadPhrases(this.editor.currentJson?.editorFields);
        this.phrase.addEventListener('input', () => {
            this.updatePhrase();
            this.markStale();
        });
        this.phrase.addEventListener('keydown', event => {
            if (event.key === 'Enter') { event.preventDefault(); event.stopPropagation(); this.run(); }
        });
        box.append(label, this.phrase, error, hint);
        this.footer.append(box, toggle);
    }

    setStatus(key, symbol, ...params) {
        if (this.detail && ['stale', 'failed', 'running'].includes(key)) {
            this.detailMessage(t(key === 'stale' ? 'staleDetail' : key), key);
        }
        this.status.classList.toggle('is-resolved', key === 'resolved');
        this.status.replaceChildren(icon('ti-' + symbol), t(key, ...params));
        this.status.classList.toggle('is-warning', ['failed', 'stale', 'partial', 'unavailable'].includes(key));
    }

    detailMessage(text, state) {
        const { notice, heading } = this.detail;
        notice.textContent = text;
        heading.dataset.state = state;
        this.sheet.style.setProperty('--review-heading-height', heading.offsetHeight + 'px');
    }

    showDetail(trigger, title, content, item) {
        this.detailTrigger = trigger;
        const back = button('', () => this.hideDetail(), 'arrow-left', 'review-square');
        back.setAttribute('aria-label', t('back'));
        const heading = part('heading');
        heading.append(back, node('h3', '', title));
        if (item) {
            const notice = part('outdated', 'p');
            notice.setAttribute('role', 'status');
            notice.setAttribute('aria-atomic', 'true');
            const retry = button('', event => {
                if (!this.busy && retry.isConnected && event.detail < 2) this.run();
            }, 'refresh', 'review-recheck');
            retry.append(node('span', '', t('run')));
            retry.title = t('run');
            retry.setAttribute('aria-label', t('run'));
            retry.addEventListener('keydown', event => {
                if (event.repeat && event.key === 'Enter') event.preventDefault();
            });
            heading.append(notice, retry);
            this.detail = { baseline: detailBaseline(item), notice, retry, heading, section: trigger.closest('[data-section]')?.dataset.section };
        }
        this.sheet.replaceChildren(heading, content);
        this.sheet.hidden = false;
        this.layoutObserver.observe(heading);
        this.list.inert = this.header.inert = this.results.inert = this.footer.inert = true;
        this.sheet.scrollTop = 0;
        if (item) {
            if (this.stale) this.detailMessage(t('staleDetail'), 'stale');
            else if (this.partial) this.detailMessage(this.partialReason, 'partial');
            else this.detailMessage('', 'current');
        }
        back.focus({ preventScroll: true });
    }

    returnTarget() {
        const trigger = this.detailTrigger;
        if (trigger?.isConnected && !trigger.closest('[data-section][hidden], .wj-editor-review__bucket[hidden]') && !trigger.disabled) return trigger;
        const active = this.filters.querySelector('[aria-pressed="true"]');
        if (active && trigger?.closest('[data-section][hidden]')) return active;
        const section = trigger?.closest('[data-section]')?.dataset.section || this.detail?.section;
        const fold = this.results.querySelector('[data-section="' + section + '"]:not([hidden]) .review-fold');
        return fold || active || this.filters.querySelector('[data-filter="' + section + '"]') || this.results;
    }

    hideDetail(restoreFocus = true) {
        this.cancelFocus();
        if (this.busy && this.detail) {
            if (this.stale || !this.matchesSnapshot()) this.markStale();
            else if (this.partial) this.setStatus('partial', 'alert-triangle');
            else this.setStatus('updated', 'clock');
            this.cancelRun();
        }
        this.layoutObserver.unobserve?.(this.sheet.firstElementChild);
        this.sheet.hidden = true;
        this.sheet.replaceChildren();
        this.list.inert = this.header.inert = this.results.inert = this.footer.inert = false;
        if (restoreFocus) {
            const target = this.returnTarget();
            target.scrollIntoView?.({ block: 'nearest', inline: 'nearest', behavior: 'instant' });
            target.focus({ preventScroll: true });
        }
        this.detailTrigger = this.detail = null;
    }

    refreshDetail(result, axe, restore) {
        const { baseline: previous, heading, retry } = this.detail;
        const focused = this.sheet.contains(document.activeElement);
        let item, resolved = false;
        if (previous.metric) item = result.metrics.find(metric => metric.id === previous.id);
        else if (previous.id === 'snippet') item = result.snippetDetail;
        else ({ item, resolved } = updatedFinding(previous, result, axe));
        const trigger = this.openers.get(item);
        const title = previous.title;
        const choose = this.detailTrigger?.classList.contains('review-choose') &&
            trigger?.closest('.wj-editor-review__feature')?.querySelector('.review-choose');
        this.detailTrigger = choose || trigger;
        if (!trigger && this.partial) {
            // The new preview may belong to a different source. Keep only the retry controls.
            this.sheet.lastElementChild.replaceChildren();
            this.detailMessage(this.partialReason, 'partial');
            return;
        }
        if (!trigger) {
            this.hideDetail(focused);
            if (resolved) this.setStatus('resolved', 'circle-check', title);
            else if (previous.metric) this.setStatus('noOccurrences', 'info-circle', title);
            else this.setStatus('notReported', 'info-circle', title);
            return;
        }

        const content = this.detailContent(item);
        // Partial results refresh the visible detail without consuming a possible fix.
        if (!this.partial) this.detail.baseline = detailBaseline(item);
        heading.querySelector('h3').textContent = this.detailTitle(item);
        this.sheet.lastElementChild.replaceWith(content);
        if (this.partial) this.detailMessage(this.partialReason, 'partial');
        else if (resolved) this.detailMessage(t('resolved', title), 'resolved');
        else {
            let summary = item.detail ? verdictText(item.detail.status) : t('updated');
            if (['linkEmpty', 'linkFragment'].includes(item.id)) summary += ' · ' + this.countLabel('link', item.count);
            else if (item.detail?.value != null) summary += ' · ' + item.detail.label + ' ' + item.detail.value;
            else if (item.id === 'phraseCount' && item.entries.length === 1) {
                const phrase = item.entries[0];
                summary = t('phraseOccurrences') + ' · ' + phrase.matches.length;
            }
            this.detailMessage(summary, 'updated');
        }
        restore();
        if (focused && !this.sheet.contains(document.activeElement)) retry.focus({ preventScroll: true });
    }

    /** Restore disclosures by identity and keep a unique visible occurrence at its previous height. */
    detailPosition() {
        const sheet = this.sheet;
        const open = new Set([...sheet.querySelectorAll('details[open]')].map(el => el.dataset.key));
        const top = this.detail.heading.getBoundingClientRect().bottom;
        const rows = () => [...sheet.querySelectorAll('[data-occurrence]')];
        const before = rows();
        const center = (top + sheet.getBoundingClientRect().bottom) / 2;
        const index = before.findIndex(el => el.getBoundingClientRect().bottom > center);
        const anchor = before[index];
        const offset = anchor?.getBoundingClientRect().top;
        const scroll = sheet.scrollTop;
        const atEnd = scroll > 0 && sheet.scrollHeight - sheet.clientHeight - scroll <= 10;
        return () => {
            for (const el of sheet.querySelectorAll('details')) el.open = open.has(el.dataset.key);
            if (atEnd) {
                sheet.scrollTop = sheet.scrollHeight;
                return;
            }
            sheet.scrollTop = scroll;
            if (!scroll || !anchor) return;
            const after = rows();
            const same = el => el.dataset.occurrence === anchor.dataset.occurrence;
            const matches = after.filter(same);
            const target = matches.length === 1 && before.filter(same).length === 1 ? matches[0] :
                after[Math.min(index, after.length - 1)];
            if (target) sheet.scrollTop += target.getBoundingClientRect().top - offset;
        };
    }

    showInfo() {
        const content = part('detail');
        for (const key of ['scope', 'wcagScope', 'manualHint', 'seoHint', 'countsHint', 'seoCountsHint']) content.append(node('p', '', t(key)));
        this.showDetail(this.info, t('info'), content);
    }

    watchLayout() {
        this.mobile = window.matchMedia?.('(max-width: 575.98px)');
        this.mobile?.addEventListener('change', () => this.syncLayout(), { signal: this.controller.signal });
        window.visualViewport?.addEventListener('resize', () => this.fitKeyboard(), { signal: this.controller.signal });
        // Preserve the reading position when the same sheet reflows into a narrow column.
        this.sheet.addEventListener('scroll', () => {
            const range = this.sheet.scrollHeight - this.sheet.clientHeight;
            if (this.detail?.width === this.sheet.clientWidth && range > 0) this.detail.progress = this.sheet.scrollTop / range;
        });
        this.layoutObserver = new ResizeObserver(() => {
            if (this.panel.hidden) return;
            const heading = this.sheet.firstElementChild;
            if (heading) {
                this.sheet.style.setProperty('--review-heading-height', heading.offsetHeight + 'px');
                if (this.detail?.progress != null && this.detail.width !== this.sheet.clientWidth) {
                    this.sheet.scrollTop = this.detail.progress * (this.sheet.scrollHeight - this.sheet.clientHeight);
                }
                if (this.detail) this.detail.width = this.sheet.clientWidth;
            }
            const active = document.activeElement;
            if (this.panel.contains(active) && !active.closest('dialog')) {
                const target = active === this.phrase && this.footer.offsetHeight <= this.panel.clientHeight ? this.footer : active;
                target.scrollIntoView({ block: 'nearest', inline: 'nearest', behavior: 'instant' });
            }
        });
        this.layoutObserver.observe(this.panel);
    }

    // Some mobile keyboards shrink only the visual viewport, leaving the dialog full-height.
    fitKeyboard() {
        const viewport = window.visualViewport;
        const height = this.mobile?.matches && !this.panel.hidden && viewport?.scale === 1 ? viewport.height : 0;
        this.panel.style.maxHeight = height ? height + 'px' : '';
    }

    syncLayout() {
        this.fitKeyboard();
        const covered = this.mobile?.matches === true && !this.panel.hidden;
        const siblings = this.panel.parentElement.querySelectorAll(':scope > :is(.modal-header, .DTE_Body, .modal-footer)');
        const moveFocus = covered && [...siblings].some(el => el.contains(document.activeElement));
        for (const el of siblings) {
            if (el.inert && !el.classList.contains('wj-review-covered')) continue;
            el.classList.toggle('wj-review-covered', covered);
            el.inert = covered;
        }
        if (moveFocus) (this.sheet.hidden ? this.closeButton : this.sheet.querySelector('button')).focus();
    }

    toggle(open, destination = null) {
        this.panel.hidden = !open;
        this.modal.classList.toggle('wj-editor-review-open', open);
        this.toggleButton.setAttribute('aria-expanded', String(open));
        this.syncLayout();
        window.dispatchEvent(new Event('resize'));
        // Recalculate the editing height when the narrower toolbar wraps onto another row.
        const wjeditor = this.editor.field('data').s.opts.wjeditor;
        if (wjeditor?.resizeEditor) {
            wjeditor.editorHeightLatest = null;
            wjeditor.resizeEditor(wjeditor);
        }
        if (open) {
            if (this.lastSnapshot && !this.busy && !this.matchesSnapshot()) this.markStale();
            const resume = this.resume;
            this.resume = null;
            const fallback = this.sheet.hidden ? this.closeButton : this.detail?.retry || this.sheet.querySelector('button');
            const focus = resume?.isConnected && !resume.disabled ? resume : fallback;
            focus.focus({ preventScroll: true });
            focus.scrollIntoView?.({ block: 'nearest', inline: 'nearest', behavior: 'instant' });
            if (!this.lastSnapshot && !this.busy) this.run({ focusInvalid: false });
        } else if (destination) {
            // Keep the detail, its disclosures and both scroll positions for the return trip.
            this.resume = destination;
        } else {
            this.cancelFocus();
            if (!this.sheet.hidden) this.hideDetail(false);
            this.toggleButton.focus();
        }
    }

    matchesSnapshot() {
        try {
            return JSON.stringify(reviewSnapshot(this.editor)) === this.lastSnapshot &&
                (!this.snapshot?.htmlEditor || this.snapshot.htmlEditor.matches());
        } catch (error) { return false; }
    }

    markStale() {
        if ((!this.lastSnapshot && !this.busy) || (this.stale && !this.busy)) return;
        this.cancelFocus();
        this.stale = true;
        if (this.empty) this.empty.hidden = true;
        this.setStatus('stale', 'alert-triangle');
        this.panel.querySelectorAll('.review-focus-source, [data-field], .review-edit-app, .wj-editor-review__match .wj-editor-review__location').forEach(button => button.disabled = true);
        this.panel.classList.add('is-stale');
    }

    /**
     * The review header keeps marked HTML separate from the user's ordinary preview window.
     * @param {string} path - Preview or header endpoint relative to the editor's REST controller.
     * @param {string} json - Serialized draft, with source markers only for the HTML preview.
     * @returns {JQuery.jqXHR} Request that the editor can abort when the dialog closes.
     */
    post(path, json) {
        const request = $.ajax({ url: WJ.urlAddPath(this.table.DATA.url, path), method: 'POST',
            headers: { 'X-WebJET-Review': 'true' }, contentType: 'application/json', data: json, timeout: 25000 });
        this.requests.add(request);
        request.always(() => this.requests.delete(request));
        return request;
    }

    /**
     * Loads the server-rendered preview in a sandbox. Same-origin access lets the bundled
     * axe engine inspect the document while the preview's own scripts remain disabled.
     * @param {string} url - Same-origin WebJET preview URL.
     * @param {number} generation - Identifies the scan so a reopened editor can reject a late response.
     * @param {string} pageUrl - Public URL used to resolve page-relative assets.
     * @param {string} reviewId - Server identifier for the checked document and its region boundaries.
     * @returns {Promise<Object>} Loaded document, display source, region offsets and any base added for the sandbox.
     */
    async loadFrame(url, generation, pageUrl, reviewId) {
        this.frame?.remove();
        // An iframe load event also fires for HTTP errors. Reject expired reviews and login redirects.
        const response = await fetch(url, { signal: AbortSignal.any([this.controller.signal, AbortSignal.timeout(25000)]), redirect: 'error' });
        if (!response.ok) throw new Error('Preview unavailable');
        const { html, source, regions } = reviewRegions(await response.text(), reviewId);
        if (!html.trim() || generation !== this.generation) throw new Error('Review cancelled');
        return new Promise((resolve, reject) => {
            const frame = node('iframe', 'wj-editor-review-frame');
            this.frame = frame;
            frame.title = t('previewTitle');
            frame.tabIndex = -1;
            frame.setAttribute('aria-hidden', 'true');
            frame.setAttribute('sandbox', 'allow-same-origin');
            const timer = setTimeout(() => reject(new Error('Preview timeout')), 25000);
            this.cancelFrame = () => { clearTimeout(timer); reject(new Error('Review cancelled')); };
            frame.addEventListener('load', () => {
                try {
                    if (generation !== this.generation) throw new Error('Review cancelled');
                    const doc = frame.contentDocument;
                    if (!doc?.body || doc.URL !== 'about:srcdoc') throw new Error('Preview unavailable');
                    clearTimeout(timer);
                    this.cancelFrame = null;
                    resolve({ doc, source, regions, injectedBase: frame.srcdoc === html ? null : doc.head.querySelector('base') });
                } catch (error) { clearTimeout(timer); reject(error); }
            }, { once: true });
            frame.srcdoc = previewHtml(html, pageUrl);
            document.body.append(frame);
        });
    }

    /** CKEditor can finish initializing before the visible Page Builder document is readable. */
    async waitForPageBuilder(editor) {
        const frame = document.getElementById(`${editor.options.fieldid}-pageBuilderIframe`);
        if (!frame || (frame.contentWindow?.pageBuilderReady && frame.contentDocument !== $(frame).data('pageBuilderPreviousDocument'))) return;
        const { signal } = this.controller;
        let finish;
        const ready = new Promise(resolve => { finish = resolve; });
        const onReady = event => { if (event.detail.document === frame.contentDocument) finish(); };
        window.addEventListener('WJ.PageBuilder.ready', onReady);
        signal.addEventListener('abort', finish);
        try { await this.withTimeout(ready, 25000); }
        finally {
            window.removeEventListener('WJ.PageBuilder.ready', onReady);
            signal.removeEventListener('abort', finish);
        }
    }

    /**
     * Checks one unsaved draft. The review ID selects its server snapshot across tabs,
     * while the local generation prevents late results from updating a reopened editor.
     * @param {Object} [options]
     * @param {boolean} [options.focusInvalid=true] Automatic checks must not interrupt typing.
     * @returns {Promise<void>} Resolves after updating the panel or discarding an obsolete scan.
     */
    async run({ focusInvalid = true } = {}) {
        const { invalid } = this.updatePhrase();
        if (invalid) {
            if (focusInvalid) this.showInvalidPhrase(invalid);
            return;
        }
        if (this.busy) {
            // Enter on a changed phrase can request the next check while the first preview loads.
            if (!this.detail && this.phrase.value !== this.pendingPhrase) this.recheck = true;
            return;
        }
        const phrase = this.phrase.value;
        this.pendingPhrase = phrase;
        this.cancelFocus();
        const generation = ++this.generation;
        const restore = this.detail && this.detailPosition();
        this.busy = true;
        if (this.detail) {
            this.detail.retry.setAttribute('aria-disabled', 'true');
            this.sheet.lastElementChild.inert = true;
            this.sheet.lastElementChild.querySelectorAll('button').forEach(button => button.disabled = true);
        }
        this.refresh.setAttribute('aria-disabled', 'true');
        this.results.setAttribute('aria-busy', 'true');
        this.setStatus('running', 'loader-2');
        this.results.inert = true;
        this.info.disabled = true;
        try {
            const options = this.editor.field('data').s.opts;
            await this.withTimeout(options.wjeditorReadyPromise, 25000);
            if (generation !== this.generation) return;
            if (options.wjeditor?.editingMode === 'pageBuilder') await this.waitForPageBuilder(options.wjeditor);
            if (generation !== this.generation) return;
            const snapshot = reviewSnapshot(this.editor);
            const checkedFields = new Map();
            for (const name of ['title', 'fieldQ', 'fieldR', 'fieldS', 'htmlData', 'searchable', 'followLinks']) {
                const field = reviewField(this.editor, this.modal, name);
                if (field) checkedFields.set(name, field);
            }
            const mode = options.wjeditor?.editingMode;
            const view = visualEditor(options.wjeditor);
            const current = this.editor.currentJson;
            if (typeof snapshot.data !== 'string') throw new Error('Editor content could not be read');
            const htmlEditor = bindHtmlEditor(options.wjeditor, this.body, snapshot.data);
            const serialized = JSON.stringify(snapshot);
            const parser = await import(/* webpackChunkName: "editor-review-parser" */ 'parse5').catch(() => null);
            if (generation !== this.generation) return;
            const marked = markReviewSource(snapshot.data, parser);
            bindSources(view, marked.sources);
            const applications = bindApplications(view, snapshot.data);
            const preview = { ...snapshot, data: marked.html };
            const response = await this.post('/preview/', JSON.stringify(preview));
            if (generation !== this.generation) return;
            if (response?.ok !== true || !response.reviewId) throw new Error('Preview was not prepared');
            // An external canonical never determines the page's origin.
            const domain = [response.domainName, snapshot.editorFields?.groupDetails?.domainName, window.adminSearchContext?.currentDomain]
                .find(value => value && value !== 'default' && value !== 'unknown');
            const publicBase = (domain && httpUrl(`//${domain}`, window.location.href)?.origin) || window.location.origin;
            // WebJET wildcard routes resolve to the public path without the matching suffix.
            const path = response.virtualPath?.replaceAll('*', '').replace(/\/{2,}/g, '/');
            const pageUrl = httpUrl(path, publicBase)?.href;
            if (!pageUrl) throw new Error('Preview URL was not resolved');
            const headersPromise = this.post('/http-headers', serialized).catch(() => null);
            const { doc, source: previewSource, regions, injectedBase } = await this.loadFrame(`/admin/webpages/preview/?docid=${encodeURIComponent(snapshot.id ?? snapshot.docId ?? -1)}&review=${encodeURIComponent(response.reviewId)}`, generation, pageUrl, response.reviewId);
            const headers = await headersPromise;
            if (generation !== this.generation) return;
            // Locate tags in the same source the viewer displays, before the sandbox is discarded.
            const locations = reviewLocations(doc, previewSource, parser, injectedBase);
            let seo = null;
            try {
                seo = analyzeSeo(doc, { pageUrl, fieldQ: snapshot.fieldQ, keyphrase: phrase, robotsHeader: headers?.['X-Robots-Tag'] || '',
                    headersChecked: !!headers && typeof headers === 'object' && !headers.error && !headers.Location });
            } catch (error) { console.warn('Editor SEO review failed', error); }
            let accessibility = null;
            try {
                const { default: createAxe } = await import(/* webpackChunkName: "editor-review-axe" */ 'axe-core/axe.min.js?review-engine');
                const axeLocale = await reviewAxeLocale();
                if (generation !== this.generation) return;
                const engine = createAxe(this.frame.contentWindow);
                if (!engine) throw new Error('Accessibility engine unavailable');
                if (axeLocale) engine.configure({ locale: axeLocale });
                // Incomplete results remain review items; they are never counted as passing checks.
                accessibility = await this.withTimeout(engine.run(doc, { runOnly: { type: 'tag', values: WCAG_TAGS },
                    resultTypes: ['violations', 'incomplete', 'passes'], elementRef: true, frameWaitTime: 3000 }), 30000);
            } catch (error) { console.warn('Editor accessibility review failed', error); }
            if (generation !== this.generation) return;
            if (!seo && !accessibility) throw new Error('Review engines unavailable');
            if (current !== this.editor.currentJson || mode !== options.wjeditor?.editingMode || this.phrase.value !== phrase ||
                JSON.stringify(reviewSnapshot(this.editor)) !== serialized || (htmlEditor && !htmlEditor.matches())) {
                this.markStale();
                return;
            }
            this.previewSource = previewSource;
            const { docId, tempId, title, fieldQ, fieldR, fieldS, htmlData } = snapshot;
            this.snapshot = { current, docId, tempId, title, fieldQ, fieldR, fieldS, htmlData, checkedFields, mode, applications, htmlEditor };
            this.snippet = seo?.snippet;
            this.lastSnapshot = serialized;
            this.stale = false;
            this.panel.classList.remove('is-stale');
            // Template expansion may duplicate a marker. Its source is then ambiguous.
            const seen = new Set();
            for (const element of doc.querySelectorAll(`[${REVIEW_MARKER}]`)) {
                const id = element.getAttribute(REVIEW_MARKER);
                if (seen.has(id)) marked.sources.delete(id);
                seen.add(id);
            }
            const result = this.render(seo, accessibility, locations, marked.sources, regions);
            this.busy = false;
            if (this.partial) this.setStatus('partial', 'alert-triangle');
            else this.setStatus('checked', 'clock', new Date().toLocaleTimeString(window.userLng === 'sk' ? 'sk' : undefined, { hour: '2-digit', minute: '2-digit' }));
            if (this.detail) this.refreshDetail(result, accessibility, restore);
        } catch (error) {
            if (generation === this.generation) {
                this.markStale();
                this.setStatus('failed', 'alert-triangle');
            }
            console.warn('Editor review failed', error);
        } finally {
            if (generation === this.generation) {
                this.finishRun();
                if (this.recheck) { this.recheck = false; this.run({ focusInvalid: false }); }
            }
        }
    }

    finishRun() {
        this.busy = false;
        this.refresh.removeAttribute('aria-disabled');
        if (this.detail) {
            this.detail.retry.removeAttribute('aria-disabled');
            this.sheet.lastElementChild.inert = false;
        }
        this.results.inert = !this.sheet.hidden;
        this.info.disabled = false;
        this.results.removeAttribute('aria-busy');
        this.frame?.remove();
        this.frame = null;
    }

    cancelRun() {
        this.generation++;
        this.cancelFrame?.(); this.cancelFrame = null;
        this.requests.forEach(request => request.abort());
        this.requests.clear();
        this.finishRun();
    }

    async withTimeout(promise, milliseconds) {
        let timer;
        try {
            return await Promise.race([promise, new Promise((resolve, reject) => {
                timer = setTimeout(() => reject(new Error('Review timeout')), milliseconds);
            })]);
        } finally { clearTimeout(timer); }
    }

    /** Display the checked snapshot as inert text, including context around the exact opening tag. */
    showPreviewSource({ startLine, startOffset, endOffset }, trigger) {
        const dialog = node('dialog', 'wj-editor-review__source');
        const header = node('div', 'wj-editor-review__heading');
        const title = node('h2', '', t('previewLine', startLine));
        title.id = `${this.panel.id}-source-title`;
        dialog.setAttribute('aria-labelledby', title.id);
        const close = button('', () => dialog.close(), 'x');
        close.setAttribute('aria-label', WJ.translate('button.close'));
        header.append(title, close);
        const code = node('pre', 'wj-editor-review__source-code');
        code.tabIndex = 0;
        const lines = this.previewSource.split('\n');
        const lineStart = this.previewSource.lastIndexOf('\n', startOffset) + 1;
        const start = startOffset - lineStart, end = endOffset - lineStart;
        let target;
        lines.forEach((text, index) => {
            const row = node('span');
            row.dataset.line = index + 1;
            if (index + 1 === startLine) {
                row.className = 'is-current';
                target = node('mark', '', text.slice(start, end));
                row.append(text.slice(0, start), target, text.slice(end));
            } else row.textContent = text;
            code.append(row);
        });
        dialog.append(header, code);
        // Keep Escape and scrolling inside the native dialog, away from the editor's shortcuts.
        dialog.addEventListener('keydown', event => event.stopPropagation());
        dialog.addEventListener('close', () => {
            dialog.remove();
            trigger.focus({ preventScroll: true });
        });
        this.panel.append(dialog);
        dialog.showModal();
        code.focus({ preventScroll: true });
        target.scrollIntoView({ block: 'center', behavior: 'instant' });
    }

    applyFilter(key, scroll = 0) {
        this.filter = key;
        for (const tile of this.filters.children) {
            tile.setAttribute('aria-pressed', String(tile.dataset.filter === key));
        }
        this.filterNote.firstChild.textContent = t(key ? 'filtered' : 'filterHint');
        this.filterNote.querySelector('button').hidden = !key;
        for (const section of this.results.querySelectorAll('[data-section]')) {
            section.hidden = !!key && section.dataset.section !== key;
        }
        this.empty.hidden = this.stale || this.partial || (key ? this.counts[key] > 0 : Object.values(this.counts).some(count => count > 0));
        this.empty.textContent = t(key ? 'empty' : 'success');
        this.results.scrollTop = scroll;
    }

    unit(key, count) {
        return t('unit.' + key + '.' + this.plurals.select(count));
    }

    countLabel(key, count) {
        return count + ' ' + this.unit(key, count);
    }

    section(key, count, symbol, side) {
        const section = part('section', 'section');
        section.dataset.section = key;
        const heading = node('h3');
        const bucket = part('bucket');
        bucket.id = this.panel.id + '-' + key;
        bucket.hidden = this.collapsed.has(key);
        const fold = button('', () => {
            bucket.hidden = !bucket.hidden;
            if (bucket.hidden) this.collapsed.add(key);
            else this.collapsed.delete(key);
            fold.setAttribute('aria-expanded', String(!bucket.hidden));
        }, 'chevron-down', 'review-fold');
        fold.setAttribute('aria-expanded', String(!bucket.hidden));
        fold.setAttribute('aria-controls', bucket.id);
        fold.append(icon('ti-' + symbol), node('span', '', t('section.' + key)));
        if (side) fold.append(node('small', '', side));
        if (count != null) fold.append(part('count', 'span', count));
        heading.append(fold);
        section.append(heading, bucket);
        this.results.append(section);
        return bucket;
    }

    render(seo, accessibility, locations, sources = new Map(), regions = []) {
        const result = reviewResults(seo, accessibility, locations, sources, field => this.primaryAction(field), regions);
        const { error, manual, tips, passed, metrics, counts, snippet, wcagFailed, seoFailed, headerWarning } = result;
        this.counts = counts;
        this.partial = wcagFailed || seoFailed || !!headerWarning;
        this.partialReason = wcagFailed ? t('wcagFailed') : seoFailed ? t('seoFailed') : headerWarning?.title;
        this.openers = new Map();
        const scroll = this.results.scrollTop;
        this.plurals = new Intl.PluralRules(window.userLng === 'cz' ? 'cs' : window.userLng || 'sk');
        for (const tile of this.filters.children) {
            const key = tile.dataset.filter;
            const unavailable = (key === 'manual' && wcagFailed) || (key === 'seo' && seoFailed);
            tile.querySelector('b').textContent = unavailable ? '–' : counts[key];
            tile.querySelector('small').textContent = unavailable ? t('status.unknown') : this.unit(key, counts[key]);
        }
        this.filters.hidden = false;
        this.filterNote.hidden = false;
        this.results.replaceChildren();
        if (wcagFailed) this.results.append(part('failure', 'p', t('wcagFailed')));
        if (seoFailed) this.results.append(part('failure', 'p', t('seoFailed')));
        if (headerWarning) this.results.append(this.row(headerWarning, 'review'));
        this.empty = part('empty', 'p');
        this.results.append(this.empty);
        if (error.length) {
            const first = error[0];
            const side = first.wcag ? (first.seo ? 'WCAG 2.2 · SEO' : 'WCAG 2.2') : t('seo');
            const bucket = this.section('error', null, 'alert-circle', side);
            bucket.append(this.feature(first));
            error.slice(1).forEach(item => bucket.append(this.row(item, 'error')));
        }
        if (manual.length) {
            const bucket = this.section('manual', this.countLabel('rule', counts.manual), 'eye');
            manual.forEach(item => bucket.append(this.row(item, 'review')));
        }
        if (snippet) {
            const bucket = this.section('seo', counts.seo, 'search');
            result.snippetDetail = { id: 'snippet', title: t('snippet'), snippet, metadata: result.metadata };
            bucket.append(this.searchPreview(result.snippetDetail, result.snippetCount));
            tips.forEach(item => bucket.append(this.row(item, 'review')));
        }
        // axe passes refer to individual nodes. A rule can also fail elsewhere on the page.
        if (passed.length || accessibility?.violations.length === 0) {
            const bucket = this.section('passed', passed.length || null, 'circle-check');
            for (const item of passed) {
                if (['canonicalPresent', 'indexAllowed'].includes(item.id)) item.title = t('short.' + item.id);
                bucket.append(this.row(item, 'pass'));
            }
            if (accessibility?.violations.length === 0) bucket.append(part('hint', 'p', t('noViolations')));
        }
        if (metrics.length) {
            const bucket = this.section('metrics', null, 'file-text');
            for (const metric of metrics) {
                const row = metric.entries.length ? button('', () => this.openDetail(row, metric), null, 'review-metric') :
                    node('div', 'review-metric');
                if (metric.entries.length) this.openers.set(metric, row);
                row.dataset.metric = metric.id;
                row.append(node('span', '', metric.title), node('b', '', metric.value));
                if (metric.entries.length) row.append(icon('ti-chevron-right'));
                bucket.append(row);
            }
        }
        const hint = part('hint', 'p', t('manualHint'));
        hint.dataset.section = 'hint';
        this.results.append(hint);
        this.applyFilter(this.filter, scroll);
        return result;
    }

    /** Build the list only on demand. Entries refer to the same snapshot as the counters. */
    metricContent(metric) {
        const content = part('overview');
        const list = node('ol');
        for (const entry of metric.entries) {
            const item = part('entry', 'li');
            if (metric.id === 'phraseCount') {
                item.append(this.phraseGroup(entry));
                list.append(item);
                continue;
            }
            item.dataset.occurrence = entry.sentence || entry.source?.signature || entry.src || entry.url;
            if (metric.id === 'imagesCount') {
                item.append(this.imageSummary(entry));
            } else if (metric.id === 'longSentences') {
                item.append(part('count', 'span', t('metric.words', entry.count)), node('p', '', entry.sentence));
            } else {
                item.append(node('strong', '', entry.label || t('metric.noLabel')), part('address', 'p', entry.url));
            }
            item.append(this.entryActions(entry));
            list.append(item);
        }
        if (metric.id === 'phraseCount') {
            content.append(node('p', '', metric.recommendation));
            content.classList.add('is-phrases');
        } else this.appendResult(content, metric);
        content.append(list);
        return content;
    }

    entryActions(entry) {
        const actions = part('actions');
        if (entry.location) actions.append(this.locationButton(entry, true));
        const action = this.targetAction(null, entry, true);
        actions.append(action || node('span', '', entry.source && this.snapshot.mode === 'html' ? t('visualMode') : this.place(entry)));
        return actions;
    }

    phraseGroup({ name, places, matches }) {
        const heading = part('phrase-title', matches.length ? 'summary' : 'div');
        heading.dataset.occurrence = name;
        heading.append(node('strong', '', name));
        if (matches.length) heading.append(icon('ti-chevron-down'));
        const locations = part('places', 'span');
        for (const [id, found] of Object.entries(places)) {
            const place = node('span', '', t('place.' + id));
            place.append(node('span', found ? 'is-found' : '', t(found ? 'phraseYes' : 'phraseNo')));
            locations.append(place);
        }
        const total = part('occurrences', 'span', t('phraseOccurrences'));
        total.append(node('b', '', matches.length));
        heading.append(locations, total);
        if (!matches.length) return heading;
        const details = node('details');
        details.dataset.key = name;
        details.append(heading);
        for (const [index, match] of matches.entries()) {
            const { text, start, end } = match.range;
            const row = part('match');
            row.dataset.occurrence = JSON.stringify([name, text, start]);
            const context = node('p');
            context.append((start > 55 ? '…' : '') + text.slice(Math.max(0, start - 55), start),
                node('mark', '', text.slice(start, end)), text.slice(end, end + 55) + (text.length > end + 55 ? '…' : ''));
            row.append(context, this.entryActions(match));
            // Two occurrences can have identical excerpts and even the same HTML line.
            for (const action of row.querySelectorAll('button')) {
                action.setAttribute('aria-label', action.textContent + ' · ' + name + ' · ' + t('of', index + 1, matches.length));
                if (this.stale) action.disabled = true;
            }
            details.append(row);
        }
        return details;
    }

    imageSummary({ src, alt }) {
        const summary = part('image');
        const thumb = part('thumbnail', 'span');
        thumb.append(icon('ti-photo-off'));
        const description = node('div');
        const name = src && new URL(src).pathname.split('/').pop();
        const title = node('strong', '', name || t('metric.image'));
        if (src) title.title = src;
        const caption = node('p', '', alt?.trim() || t(alt == null ? 'metric.altMissing' : 'metric.altEmpty'));
        if (alt == null) caption.classList.add('is-missing');
        description.append(title, caption);
        const unavailable = () => description.append(part('hint', 'p', t('metric.noPreview')));
        if (src) {
            const image = node('img');
            image.alt = '';
            image.loading = 'lazy';
            image.referrerPolicy = 'no-referrer';
            image.addEventListener('error', () => { image.remove(); unavailable(); }, { once: true });
            image.src = src;
            thumb.append(image);
        } else unavailable();
        summary.append(thumb, description);
        return summary;
    }

    // WCAG counts one rule even for multiple elements. SEO counts grouped findings, not targets.
    appendGroupCount(container, item) {
        const link = item.id === 'linkEmpty' || item.id === 'linkFragment';
        const count = item.wcag && !item.seo ? item.targets.length : item.count;
        if (count < 2 && !link) return;
        const unit = item.wcag ? (item.menuButtons ? 'button' : 'element') : (link ? 'link' : 'finding');
        container.append(part('count', 'span', this.countLabel(unit, count)));
    }

    row(item, category) {
        const row = button('', () => this.openDetail(row, item), category === 'pass' ? 'circle-check' : item.icon,
            'wj-editor-review__finding is-' + category);
        this.openers.set(item, row);
        row.dataset.rule = item.id;
        const copy = part('copy', 'span');
        copy.append(node('span', 'visually-hidden', verdictText(item.detail.status) + '. '), node('strong', '', item.title));
        if (item.menuButtons) copy.lastChild.append(part('compact', 'span', ' · ARIA'));
        const hint = item.hint || this.origin(item);
        if (hint && category !== 'pass') copy.append(node('small', '', hint));
        row.append(copy);
        this.appendGroupCount(row, item);
        row.append(icon('ti-chevron-right'));
        return row;
    }

    origin(item) {
        if (item.field && item.field !== 'template') {
            const field = this.primaryAction(item.field);
            return field ? field.tab.textContent.trim() + ' → ' + field.label : '';
        }
        if (!item.targets.length) return '';
        const labels = new Set(item.targets.map(entry => this.place(entry)));
        return labels.size === 1 ? [...labels][0] : t('mixed');
    }

    place({ source, region }) {
        if (source) return t('content');
        if (!region) return t('generated');
        return t(region.kind.startsWith('doc_') ? 'template' : region.kind);
    }

    canEdit() {
        return !!this.snapshot && !this.stale && this.panel.isConnected && this.table.hasPermission(this.action) &&
            WJ.hasPermission('menuWebpages') && this.snapshot.current === this.editor.currentJson && this.editor.fields().includes('data') &&
            this.snapshot.docId === this.editor.currentJson?.docId &&
            (!this.editor.fields().includes('tempId') || this.snapshot.tempId === this.editor.get('tempId')) &&
            this.snapshot.mode === this.editor.field('data').s.opts.wjeditor?.editingMode;
    }

    checkCurrent() {
        if (this.lastSnapshot && !this.matchesSnapshot()) this.markStale();
        return !this.busy && this.canEdit();
    }

    visualEditor() {
        return visualEditor(this.editor.field('data').s.opts.wjeditor);
    }

    contentTab() {
        const tab = this.modal.querySelector(`[id$="-${this.table.DATA.id}-content-tab"]`);
        if (!tab || tab.closest(':disabled,[hidden],.disabled,.noperms,[aria-disabled="true"]')) return null;
        const style = window.getComputedStyle(tab);
        return style.display === 'none' || style.visibility === 'hidden' ? null : tab;
    }

    htmlAvailable() {
        const tab = this.contentTab();
        return tab && this.snapshot.htmlEditor.available(this.editor.field('data').s.opts.wjeditor, tab.classList.contains('active'));
    }

    tagLabel(source) {
        return source.order ? t('tagOrder', source.tag, source.order) : '<' + source.tag + '>';
    }

    targetAction(item, entry, keepDetail = false) {
        if (!entry.source && entry.region?.kind !== 'social') return null;
        if (!this.canEdit() || !this.contentTab()) return null;
        if (this.snapshot.mode === 'html') {
            const { htmlEditor } = this.snapshot;
            const { source } = entry;
            if (!source?.line || !htmlEditor) return null;
            const valid = () => this.snapshot.htmlEditor === htmlEditor && this.htmlAvailable();
            if (!valid()) return null;
            const label = t(entry.range || entry.sentence ? 'blockLine' : 'editorLine', source.line);
            const jump = button(label + ' · ' + this.tagLabel(source),
                () => this.goToContent(jump, valid, () => htmlEditor.select(source), keepDetail),
                'focus-2', 'review-action review-focus-source');
            return jump;
        }
        const view = this.visualEditor();
        if (entry.source && liveSource(view, entry.source)) return this.sourceButton(entry.source, keepDetail);
        if (entry.region?.kind !== 'social' || !['linkEmpty', 'linkFragment'].includes(item?.id)) return null;
        const binding = this.snapshot.applications[entry.region.number - 1];
        const control = componentEdit(view, binding, entry.href);
        if (!control) return null;
        const valid = () => componentEdit(this.visualEditor(), binding, entry.href) === control;
        const edit = button(t('editApp'), () => this.goToContent(edit, valid, () => {
            control.click();
            return true;
        }), 'pencil', 'review-action review-edit-app');
        return edit;
    }

    appendPlace(container, item, entry, label) {
        if (item.field && item.field !== 'template' && !entry.source && !entry.region) return;
        const action = this.targetAction(item, entry);
        container.append(part('place', 'span', this.place(entry)));
        if (action) {
            if (item.targets.length > 1 && this.snapshot.mode !== 'html') action.append(node('span', 'visually-hidden', ' · ' + label));
            container.append(action);
            return action;
        }
        let hint;
        if (entry.region?.kind === 'video' && item.id === 'frame-title') hint = t('video.admin');
        else if (entry.source && this.snapshot?.mode === 'html') hint = t('visualMode');
        else if (!item.detail.followUp) {
            const unavailable = entry.source || (entry.region && !entry.region.kind.startsWith('doc_'));
            hint = (unavailable ? t('noEdit') + ' ' : '') + t('askAdmin');
        }
        if (hint) container.append(part('hint', 'span', hint));
    }

    feature(item) {
        const card = part('feature');
        card.dataset.rule = item.id;
        const title = button('', () => this.openDetail(title, item), null, 'review-title');
        this.openers.set(item, title);
        title.append(node('strong', '', item.title), icon('ti-chevron-right'));
        this.appendGroupCount(title, item);
        const art = part('art', 'span');
        art.setAttribute('aria-hidden', 'true');
        art.append(icon('ti-' + item.icon), node('b', '', '!'));
        const advice = node('p');
        advice.append(art, item.hint);
        card.append(title, advice);
        const actions = part('actions');
        const edit = this.primaryAction(item.field);
        if (item.targets.length > 1) {
            const choose = button(t('choose'), () => this.openDetail(choose, item), 'list', 'review-action review-choose');
            actions.append(choose);
        } else {
            const target = item.targets[0];
            if (target?.location) actions.append(this.locationButton(target, true));
            if (edit) actions.append(this.editButton(item.field, edit));
            else if (target) {
                actions.append(node('span', '', this.place(target)));
                const action = this.targetAction(item, target);
                if (action) actions.append(action);
            }
        }
        card.append(actions);
        return card;
    }

    openDetail(trigger, item) {
        if (this.busy || !this.results.contains(trigger)) return;
        this.checkCurrent();
        this.showDetail(trigger, this.detailTitle(item), this.detailContent(item), item);
    }

    detailTitle(item) {
        if (item.id === 'phraseCount') return item.title + ' (' + item.value + ')';
        return item.detail?.title || item.title;
    }

    detailContent(item) {
        if (item.entries) return this.metricContent(item);
        const content = part('detail');
        if (item.id === 'snippet') {
            for (const field of item.metadata) {
                content.append(part('topic', 'h4', field.detail.title));
                this.appendFinding(content, field);
            }
            content.append(part('url', 'p', item.snippet.url), part('hint', 'p', t('seoHint')), part('hint', 'p', t('sourceHint')));
        } else this.appendFinding(content, item);
        return content;
    }

    appendResult(content, { recommendation, steps, advice, status, label, value }) {
        content.append(node('p', '', recommendation));
        if (steps) {
            const list = part('steps', 'ol');
            for (const step of steps) list.append(node('li', '', step));
            content.append(list);
        }
        if (advice) content.append(node('p', '', advice));
        const result = part('result');
        result.classList.add('is-' + status);
        const symbols = { pass: 'circle-check', error: 'alert-circle', review: 'eye', info: 'info-circle' };
        const state = node('strong');
        state.append(icon('ti-' + (symbols[status] || 'alert-triangle')), verdictText(status));
        result.append(state, node('span', '', label));
        if (value != null) result.append(node('b', '', value));
        content.append(result);
    }

    appendFinding(content, item) {
        const field = item.field && item.field !== 'template';
        const actions = field ? this.actions(item.field) : [];
        const detail = item.canonicalHint ? { ...item.detail, recommendation: item.canonicalHint(actions[0]) } : item.detail;
        this.appendResult(content, detail);
        if (detail.phrases?.length) content.append(part('found-phrases', 'p', detail.phrases.join(', ')));
        if (field && !this.stale) {
            if (!actions.some(action => !action.detailOnly)) {
                content.append(part('hint', 'p', t('unavailable') + ' ' + t('askAdmin')));
            }
            for (const action of actions) {
                const destination = part('destination');
                destination.append(part('place', 'span', action.tab.textContent.trim() + ' → ' + action.label),
                    this.editButton(item.field, action));
                content.append(destination);
            }
        }
        if (item.wcag) this.appendWcagTargets(content, item);
        else this.appendSeoTargets(content, item);
    }

    appendSeoTargets(content, item) {
        if (item.field === 'template' && !item.targets.length) content.append(part('hint', 'p', t('generated') + '. ' + t('askAdmin')));
        for (const [index, entry] of item.targets.entries()) {
            const target = part('target');
            target.dataset.occurrence = 'target:' + (entry.source?.signature || entry.code);
            if (entry.message && ['headingEmpty', 'headingOrder', 'linkEmpty', 'linkFragment'].includes(item.id)) {
                target.append(node('p', '', entry.message));
            }
            const action = this.appendPlace(target, item, entry, (index + 1) + '. ' + entry.message);
            if (entry.location) target.append(this.locationButton(entry));
            if (entry.code) target.append(node('code', '', entry.code));
            if (entry.source?.line && !(action && this.snapshot.mode === 'html')) target.append(part('hint', 'p', t('contentLine', entry.source.line)));
            content.append(target);
        }
    }

    appendWcagTargets(content, item) {
        const elements = part('elements');
        const details = part('technical', 'details');
        details.dataset.key = item.id;
        const summary = node('summary');
        summary.append(icon('ti-chevron-down'), t('technical'));
        details.append(summary);
        const multiple = item.targets.length > 1;
        for (const [index, entry] of item.targets.entries()) {
            const fallback = item.menuButtons || item.id === 'button-name' ? 'unnamedButton' : 'element';
            const label = (multiple ? (index + 1) + '. ' : '') + (entry.label || t(fallback));
            const element = part('element');
            element.dataset.occurrence = 'element:' + (entry.source?.signature || entry.code);
            element.append(node('strong', '', label));
            const action = this.appendPlace(element, item, entry, label);
            if (entry.expected) element.append(part('expected', 'span', entry.expected));
            elements.append(element);

            const target = part('target');
            target.dataset.occurrence = 'target:' + (entry.source?.signature || entry.code);
            if (multiple) target.append(node('strong', '', label));
            if (entry.location) {
                const open = this.locationButton(entry);
                if (multiple) open.append(node('span', 'visually-hidden', ' · ' + label));
                target.append(open);
            }
            if (entry.code) target.append(node('code', '', entry.code));
            if (entry.aria) target.append(node('code', '', entry.aria));
            if (entry.source?.line && !(action && this.snapshot.mode === 'html')) target.append(part('hint', 'p', t('contentLine', entry.source.line)));
            if (entry.message) target.append(node('p', '', entry.message));
            if (entry.failure) target.append(node('p', '', entry.failure));
            details.append(target);
        }
        if (elements.childElementCount) content.append(elements);
        if (item.detail.followUp) content.append(node('p', '', item.detail.followUp));
        const url = httpUrl(item.helpUrl);
        if (url?.hostname === 'dequeuniversity.com') {
            const help = part('help', 'a', t('help'));
            help.href = url.href; help.target = '_blank'; help.rel = 'noopener noreferrer';
            details.append(help);
        }
        content.append(details);
    }

    locationButton({ location, source }, compact = false) {
        const short = compact && this.snapshot?.mode !== 'html';
        const label = t('previewLine', location.startLine);
        const open = button(short ? t('line', location.startLine) : label,
            () => {
                if (!this.busy && this.panel.contains(open)) this.showPreviewSource(location, open);
            }, 'code', 'wj-editor-review__location');
        if (short) open.title = label;
        if (this.snapshot?.mode === 'html' && source?.order) {
            open.append(node('span', 'visually-hidden', ' · ' + this.tagLabel(source)));
        }
        open.setAttribute('aria-haspopup', 'dialog');
        return open;
    }

    sourceButton(source, keepDetail = false) {
        const valid = () => liveSource(this.visualEditor(), source);
        const show = button(t('showElement'), () => this.goToContent(show, valid, () => this.focusSource(source), keepDetail),
            'focus-2', 'review-action review-focus-source');
        return show;
    }

    unavailableTarget(trigger, key) {
        if (this.resume === trigger) this.toggle(true);
        if (this.stale || !trigger.isConnected) return;
        this.setStatus(key, 'alert-triangle');
        if (this.sheet.contains(trigger)) {
            const message = part('hint', 'p', t(key) + ' ' + t('askAdmin'));
            message.setAttribute('role', 'status');
            message.tabIndex = -1;
            trigger.replaceWith(message);
            message.focus();
        } else trigger.focus({ preventScroll: true });
    }

    goToContent(trigger, available, activate, keepDetail = false) {
        this.cancelFocus();
        const tab = this.contentTab();
        const valid = () => trigger.isConnected && this.checkCurrent() && tab && tab === this.contentTab() && available();
        const unavailable = () => this.unavailableTarget(trigger, 'elementUnavailable');
        if (!valid()) return unavailable();
        if (this.mobile?.matches) this.toggle(false, trigger);
        this.onTab(tab, () => {
            if (!trigger.isConnected) return;
            if (!valid() || !tab.classList.contains('active')) {
                // A cancelled HTML jump must not redirect focus to a fallback message.
                if (this.snapshot?.mode !== 'html') return unavailable();
                trigger.disabled = true;
                return;
            }
            if (!activate()) return unavailable();
            if (this.resume !== trigger && !keepDetail && !this.sheet.hidden) this.hideDetail(false);
        });
    }

    onTab(tab, focus) {
        if (tab.classList.contains('active')) return focus();
        this.pendingTab = tab;
        $(tab).one('shown.bs.tab.editorReview', () => {
            this.focusFrame = window.requestAnimationFrame(focus);
        });
        tab.click();
    }

    searchPreview(item, snippetCount) {
        const { snippet } = item;
        const preview = part('snippet');
        const site = button('', () => this.openDetail(site, item), 'world', 'review-site');
        this.openers.set(item, site);
        const label = node('span', '', t('snippet'));
        label.append(node('small', '', httpUrl(snippet.url)?.host || snippet.url));
        site.append(label, part('count', 'span', this.countLabel('recommendation', snippetCount)), icon('ti-chevron-right'));
        site.title = t('details');
        preview.append(site);

        const title = this.primaryAction('title');
        const description = this.primaryAction('description');
        for (const [field, edit] of [['title', title], ['description', description]]) {
            const value = snippet[field];
            if (!value && edit && (edit.name === 'fieldS' || edit.name === 'fieldR')) {
                preview.append(this.editButton(field, edit, 'review-add', 'plus'));
                continue;
            }
            const text = part('snippet-' + field, 'span', value || t('seo.' + field + 'Missing'));
            if (edit) {
                const pencil = this.editButton(field, edit, 'review-pencil', 'pencil', value);
                pencil.prepend(text);
                preview.append(pencil);
            } else preview.append(text);
        }
        if (snippet.title) preview.append(this.meter('title', snippet.title.length, title));
        const length = snippet.description.length;
        if (length && (length < 120 || length > 160)) preview.append(this.meter('description', length, description));
        return preview;
    }

    meter(field, length, edit) {
        const title = field === 'title';
        const goal = title ? 60 : 160;
        const limit = Math.max(goal * 1.65, length * 1.07);
        const label = t(title ? (length > goal ? 'shorten' : 'titleLength') : 'descriptionLength');
        const size = t('characters', length);
        const meter = edit ? this.editButton(field, edit, 'review-meter', null, label + ' · ' + size) : node('div', 'review-meter');
        const track = node('span', 'review-track');
        track.setAttribute('aria-hidden', 'true');
        track.style.setProperty('--goal', (100 * goal / limit) + '%');
        track.style.setProperty('--length', (100 * length / limit) + '%');
        meter.classList.toggle('is-ok', length >= (title ? 1 : 120) && length <= goal);
        const legend = node('span');
        legend.append(node('span', '', label), node('b', '', size));
        meter.append(track, legend);
        return meter;
    }

    actions(field) {
        if (!field || field === 'template' || !this.canEdit()) return [];
        return reviewActions(this.editor, this.modal, field, this.snapshot, this.snippet || {});
    }

    primaryAction(field) {
        return this.actions(field).find(action => !action.detailOnly);
    }

    editButton(field, { name, action, destination }, className = 'review-action', symbol = 'pencil', text) {
        const edit = button(text ? '' : action, () => this.focusField(field, name, edit), symbol, className);
        edit.dataset.field = name;
        edit.title = action + ' · ' + destination;
        edit.setAttribute('aria-label', text ? text + ' · ' + edit.title : edit.title);
        return edit;
    }

    focusField(field, name, trigger) {
        this.cancelFocus();
        const resolve = () => {
            if (!trigger.isConnected || !this.checkCurrent()) return null;
            return this.actions(field).find(target => target.name === name);
        };
        const unavailable = () => this.unavailableTarget(trigger, 'unavailable');
        const target = resolve();
        if (!target) return unavailable();
        if (this.mobile?.matches) this.toggle(false, trigger);
        const focus = () => {
            const live = resolve();
            if (!live || !live.pane.classList.contains('active') || !live.control.getClientRects().length) return unavailable();
            if (this.resume !== trigger && !this.sheet.hidden) this.hideDetail();
            live.field.scrollIntoView({ block: 'center', inline: 'nearest', behavior: 'instant' });
            live.control.focus({ preventScroll: true });
            live.field.classList.add('wj-review-highlight');
            this.highlight = live.field;
            this.highlightTimer = setTimeout(() => this.cancelFocus(), 2000);
        };
        if (target.pane.classList.contains('active')) return focus();
        this.onTab(target.tab, focus);
    }

    highlightPhrase(element, source, root) {
        const range = phraseRange(element, source.range);
        const doc = element.ownerDocument;
        const view = doc.defaultView;
        if (!range || !range.getClientRects().length) {
            this.status.textContent = t('elementUnavailable');
            return false;
        }
        this.clearPhraseHighlight?.();
        element.scrollIntoView({ block: 'center', behavior: 'instant' });
        const top = range.getBoundingClientRect().top;
        const scroller = root.closest('.cke_editable')?.parentElement;
        if (scroller?.scrollHeight > scroller?.clientHeight && view.getComputedStyle(scroller).overflowY === 'auto') {
            scroller.scrollTop += top - scroller.getBoundingClientRect().top - scroller.clientHeight / 2;
        } else view.scrollBy({ top: top - view.innerHeight / 2, behavior: 'instant' });
        if (!view.CSS?.highlights) {
            view.getSelection().removeAllRanges();
            view.getSelection().addRange(range);
            return true;
        }
        // A constructed sheet and a CSS Highlight leave content, selection and undo untouched.
        const sheet = new view.CSSStyleSheet();
        sheet.replaceSync('::highlight(wj-phrase) { background: #ffda66; color: #161b27; }');
        doc.adoptedStyleSheets.push(sheet);
        view.CSS.highlights.set('wj-phrase', new view.Highlight(range));
        this.clearPhraseHighlight = () => {
            clearTimeout(this.phraseTimer);
            view.CSS.highlights.delete('wj-phrase');
            doc.adoptedStyleSheets = doc.adoptedStyleSheets.filter(item => item !== sheet);
            this.clearPhraseHighlight = null;
        };
        this.phraseTimer = setTimeout(this.clearPhraseHighlight, 2400);
        return true;
    }

    cancelFocus() {
        this.clearPhraseHighlight?.();
        if (this.pendingTab) $(this.pendingTab).off('.editorReview');
        if (this.focusFrame) window.cancelAnimationFrame(this.focusFrame);
        clearTimeout(this.highlightTimer);
        this.highlight?.classList.remove('wj-review-highlight');
        this.pendingTab = this.highlight = this.focusFrame = null;
    }

    /**
     * Finds the corresponding live element without copying preview markers into saved content.
     * @param {{tag: string, signature: string, occurrence: number}} source - The occurrence distinguishes identical elements.
     */
    focusSource(source) {
        try {
            const view = this.visualEditor();
            const element = liveSource(view, source);
            if (!element) return false;
            const { root, pb, ck } = view;
            if (source.range) return this.highlightPhrase(element, source, root);
            element.scrollIntoView({ block: 'center', behavior: 'instant' });
            if (!pb) {
                ck.focus();
                const target = new window.CKEDITOR.dom.element(element);
                if (element.matches('img')) {
                    // Dragresize injects handles into the HTML both on selection and after undo snapshots.
                    // Suppress only these synchronous notifications for this programmatic image selection.
                    const skipResize = event => {
                        if (ck.getSelection()?.getStartElement()?.$ === element) event.stop();
                    };
                    ck.on('selectionChange', skipResize, null, null, 1);
                    ck.on('afterUndoImage', skipResize, null, null, 1);
                    try {
                        ck.getSelection().selectElement(target);
                        ck.selectionChange(true);
                    } finally {
                        ck.removeListener('selectionChange', skipResize);
                        ck.removeListener('afterUndoImage', skipResize);
                    }
                } else if (element.matches('table,input,select,textarea,button,iframe,video,audio')) ck.getSelection().selectElement(target);
                else {
                    const range = ck.createRange();
                    range.selectNodeContents(target);
                    ck.getSelection().selectRanges([range]);
                }
            }
            // Web Animations highlight is visual only: no attributes enter the document or undo history.
            // A broken image with alt="" can have a zero-sized box in both editors.
            const placeholder = element.matches('img') && !element.offsetWidth ?
                { minWidth: '48px', minHeight: '32px', backgroundColor: '#fff5df' } : {};
            const highlight = { ...placeholder, outline: '3px solid #FABD00', outlineOffset: '3px' };
            const end = window.matchMedia('(prefers-reduced-motion: reduce)').matches ? highlight :
                { ...highlight, outline: '3px solid transparent' };
            element.animate?.([highlight, end], { duration: 1800 });
            return true;
        } catch (error) { this.status.textContent = t('elementUnavailable'); }
    }

    /** Cancel pending requests and invalidate results from checks that cannot be interrupted. */
    dispose() {
        if (this.busy) this.cancelRun();
        else this.generation++;
        clearInterval(this.timer);
        this.controller?.abort();
        this.cancelFocus();
        this.detailTrigger = this.snapshot = this.snippet = null;
        this.layoutObserver?.disconnect();
        if (this.panel?.parentElement) {
            this.panel.hidden = true;
            this.syncLayout();
        }
        this.resume = null;
        this.panel?.remove(); this.toggleButton?.remove();
        this.modal?.classList.remove('wj-editor-review-open');
        this.recheck = false;
        this.pendingPhrase = null;
        this.detail = this.openers = null;
        this.partial = false;
        this.submittedPhrase = null;
        this.lastSnapshot = null; this.previewSource = null; this.busy = false; this.stale = false;
    }
}
