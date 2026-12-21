import { node } from './dashboard/widget-utils';

const formattingTags = new Set(['A', 'B', 'I', 'BR', 'H1', 'H2', 'H3', 'BLOCKQUOTE', 'UL', 'LI',
    'TABLE', 'THEAD', 'TBODY', 'TR', 'TH', 'TD']);

/** Rebuilds WebJET Markdown as inert formatting, using the caller's link policy and table presentation. */
export function inertMarkdown(value, { linkUrl, emphasisTags = {}, formatCell }) {
    const template = document.createElement('template');
    template.innerHTML = WJ.parseMarkdown(`\n${typeof value === 'string' ? value : ''}\n\n`, { imgSrcPrefix: null, removeLastBr: true });

    function append(parent, source) {
        if (source.nodeType === 3) { parent.append(source.textContent); return; }
        if (source.nodeType !== 1 || source.namespaceURI !== 'http://www.w3.org/1999/xhtml') return;
        const tag = source.tagName;
        if (tag === 'IMG') { parent.append(source.getAttribute('alt') || ''); return; }
        if ((tag === 'DIV' || tag === 'SPAN') && (source.classList.contains('code') || source.classList.contains('code-inline'))) {
            source.querySelectorAll('br').forEach(lineBreak => lineBreak.replaceWith('\n'));
            const code = node('code', '', source.textContent);
            if (tag === 'DIV') {
                const pre = node('pre');
                pre.append(code);
                parent.append(pre);
            } else parent.append(code);
            return;
        }
        if (!formattingTags.has(tag)) return;
        const target = node(emphasisTags[tag] || tag.toLowerCase());
        if (tag === 'A') {
            const href = linkUrl(source.getAttribute('href'));
            if (!href) {
                source.childNodes.forEach(child => append(parent, child));
                return;
            }
            target.href = href;
            target.target = '_blank';
            target.rel = 'noopener noreferrer';
        }
        source.childNodes.forEach(child => append(target, child));
        if (tag === 'TH' || tag === 'TD') formatCell?.(target, source);
        parent.append(target);
    }

    const fragment = document.createDocumentFragment();
    template.content.childNodes.forEach(child => append(fragment, child));
    while (fragment.firstChild?.nodeName === 'BR') fragment.firstChild.remove();
    while (fragment.lastChild?.nodeName === 'BR') fragment.lastChild.remove();
    return fragment;
}
