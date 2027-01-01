import { REVIEW_MARKER } from './review-seo';

const attribute = new RegExp(`\\s${REVIEW_MARKER}="\\d+"`, 'g');
const boundary = /<!--(\/?)wj-review:([\w-]+):(doc_header|doc_footer|(?:video|social|app)-\d+)-->/g;

/** Only trust complete, unique regions emitted for this review. Offsets refer to the unmarked viewer text. */
export function reviewRegions(html, reviewId) {
    const regions = [];
    const seen = new Set();
    let pending, invalid = false, removed = 0;
    const source = html.replace(attribute, '').replace(/\r\n?/g, '\n').replace(boundary, (match, close, id, key, index) => {
        if (id !== reviewId) return match;
        const offset = index - removed;
        removed += match.length;
        if (close) {
            if (pending?.key !== key) invalid = true;
            else regions.push({ ...pending, end: offset });
            pending = null;
        } else {
            if (pending || seen.has(key)) invalid = true;
            seen.add(key);
            const [kind, number] = key.split('-');
            pending = { key, kind, number: Number(number), start: offset };
        }
        return '';
    });
    return {
        html: html.replace(boundary, (match, close, id) => id === reviewId ? '' : match),
        source, regions: invalid || pending ? [] : regions
    };
}

export function signature(element) {
    const text = element.textContent.replace(/\s+/g, ' ').trim();
    return JSON.stringify([element.tagName, ...['id', 'src', 'href', 'name', 'type'].map(name => element.getAttribute(name) || ''), text]);
}

export function visualEditor(editor) {
    if (!editor || editor.editingMode === 'html') return null;
    const pb = editor.editingMode === 'pageBuilder';
    const ck = editor.ckEditorInstance;
    const root = pb ? document.getElementById(editor.options.fieldid + '-pageBuilderIframe')?.contentDocument
        ?.querySelector('#wjInline-docdata,[data-wjappfield="doc_data"]') : ck?.editable()?.$;
    if (!root?.isConnected || (!pb && (ck.mode !== 'wysiwyg' || ck.readOnly))) return null;
    return { root, pb, ck };
}

/** Bind the CodeMirror document checked in HTML mode, even when another tab covers it. */
export function bindHtmlEditor(editor, body, html) {
    if (editor?.editingMode !== 'html') return null;
    const ck = editor.ckEditorInstance;
    if (!ck?.id || ck.mode !== 'source') return null;
    const cm = editor.myWindow?.['codemirror_' + ck.id];
    const wrapper = cm?.getWrapperElement?.();
    const doc = cm?.getDoc?.();
    if (!wrapper || !doc || !cm.getOption || !cm.getValue || !cm.setSelection || !cm.focus || !cm.scrollIntoView) return null;

    const checked = html.replace(/\r\n?/g, '\n');
    const matches = () => cm.getValue('\n') === checked;
    const available = (current, visible) => current === editor && editor.editingMode === 'html' &&
        editor.ckEditorInstance === ck && ck.mode === 'source' && !ck.readOnly &&
        editor.myWindow?.['codemirror_' + ck.id] === cm && cm.getDoc() === doc && !cm.getOption('readOnly') &&
        cm.getWrapperElement() === wrapper && wrapper.isConnected && body.contains(wrapper) && ck.container?.$?.contains(wrapper) &&
        !wrapper.closest(':disabled,[readonly],[inert]:not(.wj-review-covered),[hidden],.disabled,.noperms,[aria-disabled="true"]') &&
        (!visible || (wrapper.clientWidth > 0 && wrapper.clientHeight > 0 && window.getComputedStyle(wrapper).visibility === 'visible'));

    // parse5 offsets count UTF-16 units in the original source. Line-relative columns
    // survive CRLF normalization and include both units of a supplementary character.
    const position = (line, offset) => ({
        line: line - 1,
        ch: offset - 1 - Math.max(html.lastIndexOf('\n', offset - 1), html.lastIndexOf('\r', offset - 1))
    });
    const select = ({ line, endLine, startOffset, endOffset }) => {
        const from = position(line, startOffset), to = position(endLine, endOffset);
        cm.focus();
        cm.setSelection(from, to, { scroll: false });
        cm.scrollIntoView({ from, to }, 24);
        return true;
    };
    return available(editor, false) && matches() ? { available, matches, select } : null;
}

/** Bind the original DOM objects at scan time. A replacement with identical HTML is a different target. */
export function bindSources(view, sources) {
    if (!view) return;
    const groups = new Map();
    for (const source of sources.values()) {
        if (!groups.has(source.signature)) groups.set(source.signature, []);
        groups.get(source.signature).push(source);
    }
    const matches = new Map();
    for (const element of view.root.querySelectorAll('*')) {
        const key = signature(element);
        if (!groups.has(key)) continue;
        if (!matches.has(key)) matches.set(key, []);
        matches.get(key).push(element);
    }
    for (const [key, elements] of matches) {
        const group = groups.get(key);
        if (elements.length === group.length) group.forEach((source, i) => { source.live = elements[i]; });
    }
}

export function liveSource(view, source) {
    const element = source.live;
    if (!view || !element || !view.root.contains(element) || signature(element) !== source.signature) return null;
    if (element.closest('[inert],[hidden],.noperms,[aria-disabled="true"],[contenteditable="false"]')) return null;
    if (view.pb && !element.isContentEditable) return null;
    return element;
}

const componentSelector = 'iframe.wj_component[data-cke-realelement]';
const componentPreview = '/admin/skins/webjet8/ckeditor/dist/plugins/webjetcomponents/component_preview.jsp';
const socialPath = '/components/app-social_icon/social_icon.jsp';

/** Match all draft includes to their CKEditor placeholders, never to the order of rendered links. */
export function bindApplications(view, html) {
    if (!view || !html.includes(socialPath)) return [];
    const includes = html.replaceAll('&quot;', '"').match(/!INCLUDE\([\s\S]*?\)!/g) || [];
    const frames = [...view.root.querySelectorAll(componentSelector)];
    if (frames.length !== includes.length) return [];
    try {
        return frames.map((frame, i) => {
            const encoded = frame.dataset.ckeRealelement;
            if (decodeURIComponent(encoded) !== '<article>' + includes[i] + '</article>' ||
                !includes[i].startsWith('!INCLUDE(' + socialPath + ',')) return null;
            // SocialIconApp exposes these URL parameters. Other links (including legacy Google+) have no field.
            const urls = new Set();
            for (const match of includes[i].matchAll(/,\s*(?:blog|facebook|flickr|instagram|linkedin|mail|rss|twitter|youtube)_url="?([A-Za-z0-9+/=]+)"?(?=\s*[,)]|$)/g)) {
                const bytes = Uint8Array.from(window.atob(match[1]), char => char.charCodeAt(0));
                urls.add(new TextDecoder().decode(bytes));
            }
            return { frame, encoded, index: i, preview: frame.contentDocument, urls };
        });
    } catch { return []; }
}

/** Use the existing component edit button only when it belongs to the exact checked editor and instance. */
export function componentEdit(view, binding, href) {
    if (!view || !binding?.urls.has(href) || !WJ.hasPermission('cmp_app-social_icon')) return null;
    const { frame, encoded, preview } = binding;
    const doc = view.root.ownerDocument;
    if (view.root.querySelectorAll(componentSelector)[binding.index] !== frame || frame.src !== window.location.origin + componentPreview ||
        frame.id || frame.dataset.ckeRealelement !== encoded || !preview ||
        frame.contentDocument !== preview || frame.contentWindow.parentNode !== frame ||
        frame.closest('[inert],[hidden],.noperms,[aria-disabled="true"]') || doc.getElementById('actuallyEditedComponent')) return null;
    if (view.pb && !doc.defaultView.location.href.includes('inlineEditorAdmin=true')) return null;
    const host = view.pb ? doc.defaultView : window;
    const block = frame.closest('[data-ckeditor-instance]');
    const owner = view.pb ? host.CKEDITOR?.instances[block?.dataset.ckeditorInstance] : view.ck;
    if (!owner || owner.readOnly || owner.mode !== 'wysiwyg' || owner.document.$ !== doc ||
        owner.editable().$ !== (view.pb ? block : view.root) || (!view.pb && host.getCkEditorInstance?.() !== owner)) return null;
    const command = owner.getCommand?.('webjetcomponentsDialog');
    if (!command || !host.CKEDITOR || command.state === host.CKEDITOR.TRISTATE_DISABLED) return null;
    const button = preview.querySelector('.inlineComponentEdit a.inlineComponentButton:not(.inlineComponentButtonDelete)');
    if (!button || button.closest('[inert],[hidden],.disabled,.noperms,[aria-disabled="true"]')) return null;
    return button;
}
