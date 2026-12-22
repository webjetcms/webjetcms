import { node } from './dashboard/widget-utils';
import { inertMarkdown } from './inert-markdown';

/** Resolves links on the configured HTTP(S) origin and upgrades legacy versioned documentation routes. */
export function documentationUrl(value, base) {
    if (typeof value !== 'string' || !value.trim()) return null;
    try {
        const url = new URL(value, base);
        if (!['http:', 'https:'].includes(url.protocol) || url.origin !== new URL(base).origin || url.username || url.password) return null;
        const version = url.pathname.match(/^(\/(?:latest|v[0-9]+))\/(?:index\.(?:html|jsp))?$/);
        if (version && /^#\/(sk|cs|en)(?:\/|$)/.test(url.hash)) {
            return new URL(`${version[1]}${url.hash.slice(1)}`, url.origin).href;
        }
        return url.href;
    } catch (error) { return null; }
}

/** Links to Markdown source files open the corresponding rendered documentation page. */
function documentationMarkdownUrl(value, base) {
    const href = documentationUrl(value, base);
    if (!href) return null;
    const url = new URL(href);
    const source = url.pathname.match(/^(.*?)\/(sk|cs|en)\/(.*)\.md$/i);
    if (!source) return href;
    let anchor = url.hash.slice(1);
    try { anchor = decodeURIComponent(anchor); } catch (error) { /* Keep literal percent signs in incomplete fragment escapes. */ }
    if (anchor) url.searchParams.set('id', anchor);
    const section = url.search;
    url.search = '';
    url.hash = `/${source[2]}/${source[3].replace(/(^|\/)README$/i, '$1')}${section}`;
    url.pathname = `${source[1]}/`;
    return documentationUrl(url.href, base);
}

/** Renders a documentation excerpt and resolves links against the configured manual. */
export function documentationMarkdown(value, base) {
    const content = node('div', 'md-quick-search__markdown');
    content.append(inertMarkdown(value, { linkUrl: href => documentationMarkdownUrl(href, base), emphasisTags: { B: 'strong', I: 'em' } }));
    return content;
}
