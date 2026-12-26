import { node, icon, containNativeScroll } from '../../dashboard/widget-utils';
import { analyzeSeo, REVIEW_MARKER, httpUrl } from './review-seo';

const t = (key, ...params) => WJ.translate(`editor.review.${key}.js`, ...params);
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

const normalize = value => String(value || '').replace(/\s+/g, ' ').trim();
const reviewMarkerAttribute = new RegExp(`\\s${REVIEW_MARKER}="\\d+"`, 'g');

function codeExcerpt(html) {
    const text = normalize(html.replace(reviewMarkerAttribute, ''));
    return text.length > 180 ? text.slice(0, 179) + '…' : text;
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
    element.append(icon(`ti-${symbol}`), document.createTextNode(label));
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

function signature(element) {
    return JSON.stringify([element.tagName, ...['id', 'src', 'href', 'name', 'type'].map(name => element.getAttribute(name) || ''),
        normalize(element.textContent).slice(0, 160)]);
}

/**
 * Match the browser's element tree to HTML start tags, including repeated elements.
 * The DOM alone loses line breaks in tags, comments and markup repaired by the parser.
 * Leave implicit elements and divergent subtrees without a line instead of guessing.
 */
function reviewLocations(root, html, parser, injectedBase = null) {
    const locations = new WeakMap();
    if (!parser || !html) return locations;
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
            if (tag) locations.set(element, tag);
            if (element.childElementCount) match(element, child);
        });
    }
    match(root, tree);
    return locations;
}

function markElements(root, locations) {
    const sources = new Map(), occurrences = new Map();
    root.querySelectorAll('*').forEach((element, index) => {
        const key = signature(element), occurrence = occurrences.get(key) || 0;
        occurrences.set(key, occurrence + 1);
        const id = String(index);
        sources.set(id, { tag: element.tagName.toLowerCase(), signature: key, occurrence, line: locations.get(element)?.startLine });
        element.setAttribute(REVIEW_MARKER, id);
    });
    return sources;
}

/**
 * Adds source markers to a detached preview, retaining full documents and fragment styles/scripts.
 * @param {string} html - Unsaved editor HTML, never modified in the live editor.
 * @param {Object} [parser] - HTML parser providing positions in the original editor source.
 * @returns {{html: string, sources: Map<string, {tag: string, signature: string, occurrence: number, line?: number}>}} Preview HTML and source lookup.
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
        this.keyphrases = new Map();
    }

    /** Attach the sidebar only when the user can preview pages and edit the current content. */
    bindEvents() {
        // The shared page editor also runs in modules whose users cannot open PreviewController.
        if (!WJ.hasPermission('menuWebpages')) return;
        window.addEventListener('WJ.DTE.opened', event => {
            if (event.detail.id === this.table.DATA.id && ['edit', 'create'].includes(event.detail.action) &&
                this.table.hasPermission(event.detail.action) && this.editor.fields().includes('data')) this.mount();
        });
        this.editor.on('close.review', () => this.dispose());
    }

    mount() {
        this.dispose();
        this.modal = document.getElementById(`${this.table.DATA.id}_modal`);
        this.body = this.modal?.querySelector('.DTE_Body');
        const dialogButtons = this.modal?.querySelector('.dialog-buttons');
        if (!this.body || !dialogButtons) return;
        this.pageKey = `${this.editor.currentJson?.groupId}:${this.editor.currentJson?.docId}`;
        this.controller = new AbortController();
        this.panel = node('aside', 'wj-editor-review');
        this.panel.id = `${this.table.DATA.id}-review`;
        this.panel.setAttribute('aria-label', t('title'));
        this.panel.hidden = true;
        this.panel.addEventListener('keydown', event => {
            if (event.key === 'Escape') { event.preventDefault(); event.stopPropagation(); this.toggle(false); }
        });
        const heading = node('div', 'wj-editor-review__heading');
        const close = button('', () => this.toggle(false), 'x');
        close.setAttribute('aria-label', WJ.translate('button.close'));
        heading.append(node('h2', '', t('title')), close);
        this.status = node('p', 'wj-editor-review__status', t('intro'));
        this.status.setAttribute('role', 'status');
        this.status.setAttribute('aria-live', 'polite');
        this.refresh = button(t('run'), () => this.run(), 'refresh');
        const controls = node('div', 'wj-editor-review__controls');
        controls.append(this.status, this.refresh);
        const label = node('label', 'form-label', t('keyphrase'));
        this.phrase = node('input', 'form-control');
        this.phrase.type = 'text';
        this.phrase.maxLength = 100;
        this.phrase.id = `${this.panel.id}-phrase`;
        label.htmlFor = this.phrase.id;
        this.phrase.value = this.keyphrases.get(this.pageKey) || '';
        this.phrase.addEventListener('input', () => {
            this.keyphrases.set(this.pageKey, this.phrase.value);
            this.markStale();
        });
        this.phrase.addEventListener('keydown', event => {
            if (event.key === 'Enter') { event.preventDefault(); event.stopPropagation(); this.run(); }
        });
        controls.append(label, this.phrase, node('p', 'wj-editor-review__hint', t('keyphraseHint')));
        this.results = node('div', 'wj-editor-review__results');
        this.results.append(node('p', 'wj-editor-review__hint', t('scope')));
        this.panel.append(heading, controls, this.results);
        containNativeScroll(this.panel, this.controller.signal);
        this.body.after(this.panel);
        this.toggleButton = button(t('toggle'), () => this.toggle(this.panel.hidden), 'list-check', 'btn btn-outline-secondary wj-editor-review-toggle');
        this.toggleButton.setAttribute('aria-controls', this.panel.id);
        this.toggleButton.setAttribute('aria-expanded', 'false');
        dialogButtons.prepend(this.toggleButton);
        this.timer = window.setInterval(() => {
            if (!this.panel.hidden && this.lastSnapshot && !this.busy) {
                try { if (JSON.stringify(reviewSnapshot(this.editor)) !== this.lastSnapshot) this.markStale(); }
                catch (error) { this.markStale(); }
            }
        }, 2000);
    }

    toggle(open) {
        this.panel.hidden = !open;
        this.modal.classList.toggle('wj-editor-review-open', open);
        this.toggleButton.setAttribute('aria-expanded', String(open));
        window.dispatchEvent(new Event('resize'));
        // Recalculate the editing height when the narrower toolbar wraps onto another row.
        const wjeditor = this.editor.field('data').s.opts.wjeditor;
        if (wjeditor?.resizeEditor) {
            wjeditor.editorHeightLatest = null;
            wjeditor.resizeEditor(wjeditor);
        }
        if (open) {
            this.refresh.focus();
            if (!this.lastSnapshot && !this.busy) this.run();
        } else this.toggleButton.focus();
    }

    markStale() {
        if (!this.lastSnapshot || this.stale) return;
        this.stale = true;
        this.status.textContent = t('stale');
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
     * @returns {Promise<Object>} Loaded document, original response and any base added for the sandbox.
     */
    async loadFrame(url, generation, pageUrl) {
        this.frame?.remove();
        // An iframe load event also fires for HTTP errors. Reject expired reviews and login redirects.
        const response = await fetch(url, { signal: AbortSignal.any([this.controller.signal, AbortSignal.timeout(25000)]), redirect: 'error' });
        if (!response.ok) throw new Error('Preview unavailable');
        const html = await response.text();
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
                    resolve({ doc, html, injectedBase: frame.srcdoc === html ? null : doc.head.querySelector('base') });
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
     * @returns {Promise<void>} Resolves after updating the panel or discarding an obsolete scan.
     */
    async run() {
        if (this.busy) return;
        const generation = ++this.generation;
        this.busy = true;
        this.refresh.disabled = true;
        this.results.setAttribute('aria-busy', 'true');
        this.status.textContent = t('running');
        try {
            const options = this.editor.field('data').s.opts;
            await this.withTimeout(options.wjeditorReadyPromise, 25000);
            if (generation !== this.generation) return;
            if (options.wjeditor?.editingMode === 'pageBuilder') await this.waitForPageBuilder(options.wjeditor);
            if (generation !== this.generation) return;
            const snapshot = reviewSnapshot(this.editor);
            if (typeof snapshot.data !== 'string') throw new Error('Editor content could not be read');
            const serialized = JSON.stringify(snapshot);
            const phrase = this.phrase.value;
            const parser = await import(/* webpackChunkName: "editor-review-parser" */ 'parse5').catch(() => null);
            if (generation !== this.generation) return;
            const marked = markReviewSource(snapshot.data, parser);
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
            const { doc, html, injectedBase } = await this.loadFrame(`/admin/webpages/preview/?docid=${encodeURIComponent(snapshot.id ?? snapshot.docId ?? -1)}&review=${encodeURIComponent(response.reviewId)}`, generation, pageUrl);
            const headers = await headersPromise;
            if (generation !== this.generation) return;
            // Locate tags in the same source the viewer displays, before the sandbox is discarded.
            const previewSource = html.replace(reviewMarkerAttribute, '').replace(/\r\n?/g, '\n');
            const locations = reviewLocations(doc, previewSource, parser, injectedBase);
            const seo = analyzeSeo(doc, { pageUrl, keyphrase: phrase, robotsHeader: headers?.['X-Robots-Tag'] || '',
                headersChecked: !!headers && typeof headers === 'object' && !headers.error && !headers.Location });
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
            this.sources = marked.sources;
            this.previewSource = previewSource;
            this.snapshot = snapshot;
            this.lastSnapshot = serialized;
            this.stale = false;
            this.panel.classList.remove('is-stale');
            this.render(seo, accessibility, locations);
            this.status.textContent = t('checked', new Date().toLocaleTimeString(window.userLng === 'sk' ? 'sk' : undefined, { hour: '2-digit', minute: '2-digit' }));
            if (JSON.stringify(reviewSnapshot(this.editor)) !== serialized || this.phrase.value !== phrase) this.markStale();
        } catch (error) {
            if (generation === this.generation) {
                this.markStale();
                this.status.textContent = t('failed');
            }
            console.warn('Editor review failed', error);
        } finally {
            if (generation === this.generation) {
                this.busy = false;
                this.refresh.disabled = false;
                this.results.removeAttribute('aria-busy');
                this.frame?.remove();
                this.frame = null;
            }
        }
    }

    async withTimeout(promise, milliseconds) {
        let timer;
        try {
            return await Promise.race([promise, new Promise((resolve, reject) => {
                timer = setTimeout(() => reject(new Error('Review timeout')), milliseconds);
            })]);
        } finally { clearTimeout(timer); }
    }

    section(title, count, symbol) {
        const section = node('section', 'wj-editor-review__section');
        const heading = node('h3');
        heading.append(icon(`ti-${symbol}`), document.createTextNode(title));
        if (count != null) heading.append(node('span', 'wj-editor-review__count', count));
        section.append(heading);
        this.results.append(section);
        return section;
    }

    row(title, status) {
        const row = node('div', `wj-editor-review__finding is-${status}`);
        const heading = node('div', 'wj-editor-review__finding-title');
        heading.append(icon(`ti-${({ error: 'alert-circle', review: 'help-circle', pass: 'circle-check', info: 'info-circle' })[status]}`),
            node('span', 'visually-hidden', t(`status.${status}`) + ': '), node('strong', '', title));
        row.append(heading);
        return row;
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

    renderTarget(element, locations, { html, field }) {
        // A generated application element may sit inside a marked, editable container.
        // Only the marker on the actual finding identifies a line in the editor.
        const source = this.sources.get(element?.getAttribute(REVIEW_MARKER));
        const item = node('div', 'wj-editor-review__target');
        const location = locations.get(element);
        const setting = field && field !== 'template';
        if (location) {
            const open = button(t('previewLine', location.startLine), () => this.showPreviewSource(location, open), 'code', 'wj-editor-review__location');
            open.setAttribute('aria-haspopup', 'dialog');
            if (source?.line) open.append(node('span', '', t('contentLine', source.line)));
            item.append(open);
        } else if (source) {
            item.append(node('span', 'wj-editor-review__hint', source.line ? t('contentLine', source.line) : t('content')));
        }
        const markup = element?.outerHTML || html;
        if (markup) item.append(node('code', '', codeExcerpt(markup)));
        if (source) {
            item.append(button(t('showElement'), () => this.focusSource(source), 'focus-2'));
        } else if (!setting) item.append(node('p', 'wj-editor-review__hint', t('template')));
        return item;
    }

    renderWcagRule(rule, status, locations) {
        const translated = t(`axe.${rule.id}`);
        const title = translated.startsWith('editor.review.') ? rule.help : translated;
        const row = this.row(`${title} (${rule.nodes.length})`, status);
        const details = node('details');
        details.append(node('summary', '', t('details')));
        rule.nodes.forEach(finding => {
            const item = this.renderTarget(finding.element, locations, finding);
            item.append(node('p', 'wj-editor-review__hint', finding.failureSummary || rule.description));
            details.append(item);
        });
        const helpUrl = httpUrl(rule.helpUrl);
        if (helpUrl?.hostname === 'dequeuniversity.com') {
            const help = node('a', 'wj-editor-review__help', t('help'));
            help.href = helpUrl.href; help.target = '_blank'; help.rel = 'noopener noreferrer';
            details.append(help);
        }
        row.append(details);
        return row;
    }

    render(seo, accessibility, locations) {
        this.results.replaceChildren();
        const wcag = this.section(t('wcag'), accessibility?.violations.length, 'accessible');
        wcag.append(node('p', 'wj-editor-review__hint', t('wcagScope')));
        if (!accessibility) wcag.append(node('p', 'wj-editor-review__failure', t('wcagFailed')));
        else {
            if (!accessibility.violations.length) wcag.append(this.row(t('noViolations'), 'pass'));
            accessibility.violations.forEach(rule => wcag.append(this.renderWcagRule(rule, 'error', locations)));
            if (accessibility.incomplete.length) {
                const incomplete = node('details', 'wj-editor-review__secondary');
                incomplete.append(node('summary', '', t('manual', accessibility.incomplete.length)));
                accessibility.incomplete.forEach(rule => incomplete.append(this.renderWcagRule(rule, 'review', locations)));
                wcag.append(incomplete);
            }
        }
        wcag.append(node('p', 'wj-editor-review__hint', t('manualHint')));

        const seoSection = this.section(t('seo'), seo.issues.filter(issue => ['error', 'review'].includes(issue.status)).length, 'seo');
        const snippet = node('div', 'wj-editor-review__snippet');
        snippet.append(node('h4', '', t('snippet')), node('p', 'wj-editor-review__url', seo.snippet.url),
            node('p', 'wj-editor-review__snippet-title', seo.snippet.title || t('seo.titleMissing')),
            node('p', '', seo.snippet.description || t('seo.descriptionMissing')));
        seoSection.append(snippet, node('p', 'wj-editor-review__hint', t('seoHint')));
        const additional = node('details', 'wj-editor-review__secondary');
        additional.append(node('summary', '', t('passedAndMetrics')));
        const priority = { error: 0, review: 1, info: 2, pass: 3 };
        [...seo.issues].sort((a, b) => priority[a.status] - priority[b.status]).forEach(issue => {
            const row = this.row(t(`seo.${issue.id}`, ...issue.params), issue.status);
            const problem = ['error', 'review'].includes(issue.status);
            if (problem || !issue.field) {
                for (const element of issue.elements) row.append(this.renderTarget(element, locations, issue));
            }
            if (issue.field && issue.field !== 'template') row.append(button(WJ.translate('button.edit'), () => this.focusField(issue.field), 'pencil'));
            else if (issue.field === 'template' && !issue.elements.length) row.append(node('p', 'wj-editor-review__hint', t('template')));
            (problem ? seoSection : additional).append(row);
        });
        seoSection.append(additional);
    }

    focusField(field) {
        const fields = this.editor.fields();
        if (field === 'description') field = this.snapshot.fieldS && fields.includes('fieldS') ? 'fieldS' : 'htmlData';
        if (field === 'title' && this.snapshot.fieldR && fields.includes('fieldR')) field = 'fieldR';
        if (!fields.includes(field)) return;
        const fieldNode = this.editor.field(field).node();
        const pane = fieldNode.closest('.tab-pane');
        if (pane) this.modal.querySelector(`[aria-controls="${pane.id}"]`)?.click();
        fieldNode.scrollIntoView({ block: 'center' });
        fieldNode.querySelector('input:not([type=hidden]),textarea,button,select')?.focus();
    }

    /**
     * Finds the corresponding live element without copying preview markers into saved content.
     * @param {{tag: string, signature: string, occurrence: number}} source - The occurrence distinguishes identical elements.
     */
    focusSource(source) {
        try {
            if (this.stale || JSON.stringify(reviewSnapshot(this.editor)) !== this.lastSnapshot) {
                this.markStale(); this.refresh.focus(); return;
            }
            this.modal.querySelector(`[id$="-${this.table.DATA.id}-content-tab"]`)?.click();
            const wjeditor = this.editor.field('data').s.opts.wjeditor;
            const pb = wjeditor.editingMode === 'pageBuilder';
            const frame = document.getElementById(`${wjeditor.options.fieldid}-pageBuilderIframe`);
            const doc = pb ? frame?.contentDocument : wjeditor.ckEditorInstance?.document?.$;
            const root = pb ? doc?.querySelector('#wjInline-docdata,[data-wjappfield="doc_data"]') : wjeditor.ckEditorInstance?.editable()?.$;
            if (!root || (!pb && wjeditor.ckEditorInstance.mode !== 'wysiwyg')) {
                this.status.textContent = t('visualMode'); return;
            }
            const matches = [...root.querySelectorAll(source.tag)].filter(element => signature(element) === source.signature);
            const element = matches[source.occurrence];
            if (!element) { this.status.textContent = t('elementUnavailable'); return; }
            element.scrollIntoView({ block: 'center' });
            if (!pb) {
                const ck = wjeditor.ckEditorInstance;
                ck.focus();
                const target = new window.CKEDITOR.dom.element(element);
                if (element.matches('img,table,input,select,textarea,button,iframe,video,audio')) ck.getSelection().selectElement(target);
                else {
                    const range = ck.createRange();
                    range.selectNodeContents(target);
                    ck.getSelection().selectRanges([range]);
                }
            }
            // Web Animations highlight is visual only: no attributes enter the document or undo history.
            const highlight = { outline: '3px solid #FABD00', outlineOffset: '3px' };
            element.animate?.([highlight, window.matchMedia('(prefers-reduced-motion: reduce)').matches ? highlight :
                { outline: '3px solid transparent', outlineOffset: '3px' }], { duration: 1800 });
        } catch (error) { this.status.textContent = t('elementUnavailable'); }
    }

    /** Cancel pending requests and invalidate results from checks that cannot be interrupted. */
    dispose() {
        this.generation++;
        this.cancelFrame?.(); this.cancelFrame = null;
        this.requests.forEach(request => request.abort()); this.requests.clear();
        this.frame?.remove(); this.frame = null;
        clearInterval(this.timer);
        this.controller?.abort();
        this.panel?.remove(); this.toggleButton?.remove();
        this.modal?.classList.remove('wj-editor-review-open');
        this.lastSnapshot = null; this.sources = null; this.previewSource = null; this.busy = false; this.stale = false;
    }
}
