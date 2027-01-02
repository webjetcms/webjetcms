/** Page-level SEO guidance for a rendered, unsaved WebJET preview. No network crawling or content changes. */
export const REVIEW_MARKER = 'data-wj-review-node';

const clean = value => String(value || '').replace(/\s+/g, ' ').trim();
const normalize = value => clean(value).normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
const wordPattern = /[\p{L}\p{N}][\p{L}\p{N}\p{M}]*(?:['’\-][\p{L}\p{N}][\p{L}\p{N}\p{M}]*)*/gu;
// Keep punctuation literal (C++, C#, a.b) and each whitespace run as a single separator.
const phrasePattern = new RegExp(wordPattern.source + '|\\s+|\\S', 'gu');
const hasWord = value => /[\p{L}\p{N}]/u.test(value);
const MAX_PHRASE_LENGTH = 100;

// Templates may escape the annotation twice. Preserve word boundaries for spaced <br /> tags.
export function cleanDescription(value = '') {
    const html = value.replace(/&lt;(\/?[a-z][^<>]*?)&gt;/gi, '<$1>');
    if (!/<\/?[a-z!]/i.test(html)) return clean(html);
    return clean(WJ.htmlToText(html.replace(/<br\s*\/?>/gi, ' ')));
}

export function words(value) {
    return clean(value).match(wordPattern) || [];
}

export function httpUrl(value, base) {
    if (typeof value !== 'string' || !value.trim()) return null;
    try {
        const url = new URL(value, base);
        return ['http:', 'https:'].includes(url.protocol) ? url : null;
    } catch (error) { return null; }
}

/** Use the same identity as the server. Accent folding belongs only to content matching. */
export function parseKeyphrases(value) {
    const names = [], seen = new Set();
    let invalid;
    let offset = 0;
    for (const [index, raw] of value.split(',').entries()) {
        const start = offset;
        offset += raw.length + 1;
        const name = clean(raw).normalize('NFC');
        if (!name) continue;
        const tooLong = name.length > MAX_PHRASE_LENGTH;
        if (tooLong || !hasWord(name)) {
            // Select the original text, even when NFC or collapsed spaces change its length.
            invalid ??= {
                position: index + 1, reason: tooLong ? 'phraseTooLong' : 'phraseInvalid',
                length: name.length, limit: MAX_PHRASE_LENGTH,
                start: start + raw.search(/\S/), end: start + raw.trimEnd().length
            };
            continue;
        }
        const key = name.toLowerCase();
        if (!seen.has(key)) names.push(name);
        seen.add(key);
    }
    return { names, invalid };
}

function tokens(text) {
    return Array.from(text.matchAll(phrasePattern),
        match => ({ word: normalize(match[0]), start: match.index, end: match.index + match[0].length }));
}

function occurrences(haystack, needle) {
    if (!needle.length) return [];
    const result = [];
    haystack.forEach(({ start }, index) => {
        if (!needle.every((part, offset) => haystack[index + offset]?.word === part.word)) return;
        // A phrase ending in punctuation must still stop at a word boundary (C++ vs C++x).
        if (hasWord(haystack[index - 1]?.word || '') || hasWord(haystack[index + needle.length]?.word || '')) return;
        result.push({ start, end: haystack[index + needle.length - 1].end });
    });
    return result;
}

function skipBranch(node) {
    return node.matches('script,style,noscript,template,[hidden],[aria-hidden="true"]') ||
        node.style?.display === 'none' || node.style?.visibility === 'hidden';
}

function hasHiddenAncestor(element) {
    for (let parent = element.parentElement; parent; parent = parent.parentElement) {
        if (skipBranch(parent)) return true;
    }
    return false;
}

/** Keep original text offsets across inline formatting and separate sibling blocks. */
function readableBlocks(root, headings) {
    const blocks = [];
    const counts = new Map();
    function visit(node, block) {
        if (node.nodeType === 3) {
            if (blocks.at(-1)?.element !== block) {
                const index = counts.get(block) || 0;
                counts.set(block, index + 1);
                blocks.push({ element: block, index, text: '', nodes: [] });
            }
            const current = blocks.at(-1);
            current.nodes.push({ node, offset: current.text.length });
            current.text += node.nodeValue;
            return;
        }
        if (node.nodeType !== 1 || skipBranch(node)) return;
        // Empty headings have no text block but still need an exact repair target.
        if (headings && node.matches('h1,h2,h3,h4,h5,h6')) headings.push(node);
        if (node.matches('p,div,section,article,li,td,th,h1,h2,h3,h4,h5,h6,blockquote,figcaption,dt,dd,pre,header,footer,aside,nav')) block = node;
        if (node.matches('br') && blocks.at(-1)?.element === block) blocks.at(-1).text += ' ';
        for (const child of node.childNodes) visit(child, block);
    }
    visit(root, root);
    return blocks;
}

/** Resolve the same block again in the live iframe. Never guess after a preview transformation. */
export function phraseRange(element, { index, text, start, end }) {
    const block = readableBlocks(element).find(b => b.element === element && b.index === index);
    if (block?.text !== text) return null;
    const first = block.nodes.findLast(n => n.offset <= start);
    const last = block.nodes.findLast(n => n.offset < end);
    if (!first || !last) return null;
    const range = element.ownerDocument.createRange();
    range.setStart(first.node, start - first.offset);
    range.setEnd(last.node, end - last.offset);
    return range;
}

/** Keep the original blocks and offsets for highlighting, even when a template wraps the whole page in main. */
function phraseContent(main, blocks, h1) {
    const marker = `[${REVIEW_MARKER}]`;
    const articles = [...main.querySelectorAll('article')];
    if (main.matches('article')) articles.push(main);
    const edited = new Set(articles.filter(article => article.closest(marker) || article.querySelector(marker)));
    const inContent = element => {
        if (element.closest('nav,[role="navigation"]')) return false;
        const layout = element.closest('header,footer,[role="banner"],[role="contentinfo"]');
        // Keep the article's own lead and a page heading supplied by the template.
        if (layout && !layout.closest('article') && !element.matches('h1')) return false;
        const article = element.closest('article');
        return !article || !edited.size || edited.has(article);
    };
    const content = blocks.filter(block => inContent(block.element));
    const paragraphs = content.filter(block => block.element.matches('p') && hasWord(block.text));
    // A rendered application may supply a single article without any editor markers.
    const preferArticle = edited.size > 0 || (articles.length === 1 && !main.querySelector(marker));
    const intro = preferArticle ? paragraphs.find(block => block.element.closest('article')) : paragraphs[0];
    return { blocks: content, intro, h1: h1.filter(inContent) };
}

function checkPhrases(names, { blocks, intro, h1 }, title, titles, description, descriptions, add) {
    const groups = names.map(name => ({ name, needle: tokens(name), matches: [] }));
    for (const { element, index, text } of blocks) {
        const haystack = tokens(text);
        for (const { needle, matches } of groups) {
            for (const range of occurrences(haystack, needle)) matches.push({ element, index, text, ...range });
        }
    }
    const titleTokens = tokens(title);
    const descriptionTokens = tokens(description);
    const entries = groups.map(({ name, needle, matches }) => ({
        name, matches,
        places: {
            phraseTitle: occurrences(titleTokens, needle).length > 0,
            phraseDescription: occurrences(descriptionTokens, needle).length > 0,
            phraseHeading: matches.some(m => m.element.matches('h1')),
            phraseIntro: matches.some(m => m.element === intro?.element)
        }
    }));
    function check(id, elements, field) {
        const found = entries.filter(entry => entry.places[id]).length;
        add(id, found ? 'pass' : 'review', [found, groups.length], elements, field);
    }
    check('phraseTitle', titles, 'title');
    check('phraseDescription', descriptions, 'description');
    check('phraseHeading', h1);
    check('phraseIntro', intro ? [intro.element] : []);
    add('phraseCount', 'info', [groups.length]);
    return entries;
}

function readableText(element) {
    return clean(readableBlocks(element).map(block => block.text).join(' '));
}

// Ninja keeps HTTP overrides and prefixes root paths with the destination domain.
// Compare the actual attribute, including the query and fragment, before URL normalization.
function matchesCanonical(fieldQ, href, pageUrl) {
    if (typeof fieldQ !== 'string' || !fieldQ.includes('/')) return false;
    if (/^http/i.test(fieldQ)) return href === fieldQ;
    if (!fieldQ.startsWith('/') || fieldQ.startsWith('//')) return false;
    const page = httpUrl(pageUrl);
    return href === fieldQ || (page && href === page.origin + fieldQ);
}

/**
 * Checks rendered metadata and main content without crawling URLs or changing the document.
 * @param {Document} doc - Rendered unsaved preview.
 * @param {Object} [options={}] - Public page context; length ranges are editorial guidance.
 * @param {string} [options.pageUrl] - Public page URL used to resolve links and the search snippet.
 * @param {string} [options.fieldQ] - Canonical override from the same unsaved preview.
 * @param {string} [options.keyphrase=''] - Optional comma-separated phrases, matched by whole words.
 * @param {string} [options.robotsHeader=''] - X-Robots-Tag for the public page, not the preview route.
 * @param {boolean} [options.headersChecked=false] - Whether response-header directives were checked successfully.
 * @returns {{issues: Object[], snippet: Object, metrics: Object}} Translation keys, source elements and descriptive metrics.
 */
export function analyzeSeo(doc, { pageUrl, fieldQ, keyphrase = '', robotsHeader = '', headersChecked = false } = {}) {
    const issues = [];
    const add = (id, status, params = [], elements = [], field = null) => issues.push({ id, status, params, elements, field });
    const titles = [...doc.querySelectorAll('head > title')];
    const descriptions = [...doc.querySelectorAll('meta[name="description" i]')];
    const title = clean(doc.title);
    const description = cleanDescription(descriptions[0]?.content);
    const firstSource = doc.querySelector(`[${REVIEW_MARKER}]`);
    const contentSelector = 'article,.ly-content,#content,#doc_data,#wjInline-docdata';
    const main = doc.querySelector('main,[role="main"]') || firstSource?.closest(contentSelector) || doc.querySelector(contentSelector) || doc.body;
    const headings = [];
    const hiddenMain = hasHiddenAncestor(main);
    const blocks = readableBlocks(main, hiddenMain ? null : headings);
    const text = clean(blocks.map(block => block.text).join(' '));
    const withText = new Set(blocks.filter(block => /\S/.test(block.text)).map(block => block.element));
    const mainHeadings = headings.filter(node => node.tagName === 'H1');
    const h1 = mainHeadings.filter(node => withText.has(node));
    const images = [...main.querySelectorAll('img')];
    const links = [...main.querySelectorAll('a[href]')];
    const canonical = [...doc.querySelectorAll('link[rel~="canonical" i]')];
    const base = httpUrl(pageUrl, doc.baseURI)?.href || doc.baseURI;
    const totalWords = words(text).length;

    if (!title) add('titleMissing', 'error', [], titles, 'title');
    else if (titles.length > 1) add('titleDuplicate', 'error', [], titles, 'template');
    else add(title.length > 60 ? 'titleLong' : 'titlePresent', title.length > 60 ? 'review' : 'pass', [title.length], titles, 'title');

    if (!description) add('descriptionMissing', 'review', [], descriptions, 'description');
    else if (descriptions.length > 1) add('descriptionDuplicate', 'error', [], descriptions, 'template');
    else add(description.length < 120 || description.length > 160 ? 'descriptionLength' : 'descriptionPresent',
        description.length < 120 || description.length > 160 ? 'review' : 'pass', [description.length], descriptions, 'description');

    // When all visible H1s are empty, point to them instead of suggesting another H1.
    if (h1.length === 1) add('headingMainPresent', 'pass', [h1.length]);
    else if (!mainHeadings.length || h1.length > 1) add('headingMain', 'review', [h1.length], h1);
    for (let index = 0; index < headings.length; index++) {
        const heading = headings[index];
        if (!withText.has(heading)) add('headingEmpty', 'review', [heading.tagName], [heading]);
        else if (index && Number(heading.tagName[1]) > Number(headings[index - 1].tagName[1]) + 1) {
            add('headingOrder', 'review', [headings[index - 1].tagName, heading.tagName], [heading]);
        }
    }

    if (!canonical.length) add('canonicalMissing', 'review', [], canonical, 'template');
    else if (canonical.length > 1) add('canonicalDuplicate', 'error', [canonical.length], canonical, 'template');
    else {
        const href = canonical[0].getAttribute('href') || '';
        const raw = clean(href);
        const url = raw && httpUrl(raw, base);
        if (!url || url.hash) {
            const field = matchesCanonical(fieldQ, href, pageUrl) ? 'canonical' : 'template';
            const fragment = url?.hash ? href.slice(href.indexOf('#')) : '';
            add('canonicalInvalid', 'error', [fragment], canonical, field);
        } else add('canonicalPresent', 'pass', [url.href]);
    }

    const robots = [...doc.querySelectorAll('meta[name="robots" i],meta[name="googlebot" i]')];
    const noindex = robots.filter(node => /\b(noindex|none)\b/i.test(node.content));
    const nofollow = robots.filter(node => /\b(nofollow|none)\b/i.test(node.content));
    if (noindex.length || /\b(noindex|none)\b/i.test(robotsHeader)) add('noindex', 'review', [], noindex, 'searchable');
    else if (headersChecked) add('indexAllowed', 'pass');
    // A visible noindex directive does not verify the HTTP part of a recheck.
    if (!headersChecked) add('indexUnknown', 'info');
    if (nofollow.length || /\b(nofollow|none)\b/i.test(robotsHeader)) add('nofollow', 'review', [], nofollow, 'followLinks');

    const overview = { internal: [], external: [], imagesCount: [], longSentences: [] };
    const pageHostname = httpUrl(base)?.hostname;
    for (const link of links) {
        const href = clean(link.getAttribute('href'));
        const label = clean(link.textContent) || clean(link.getAttribute('aria-label')) || clean(link.querySelector('img[alt]')?.alt);
        if (!href || href === '#' || /^javascript:/i.test(href)) {
            add(label ? 'linkEmpty' : 'linkEmptyUnnamed', 'review', [label.slice(0, 60)], [link]);
            continue;
        }
        const url = httpUrl(href, base);
        if (!url) continue; // Telephone, email and other non-web links are not outbound pages.
        const group = url.hostname === pageHostname ? overview.internal : overview.external;
        group.push({ element: link, label, url: url.href });
        if (href.startsWith('#')) {
            let id;
            try { id = decodeURIComponent(url.hash.slice(1)); } catch (error) { id = url.hash.slice(1); }
            if (id && !doc.getElementById(id) && ![...doc.getElementsByName(id)].some(node => node.tagName === 'A')) {
                add('linkFragment', 'error', [id], [link]);
            }
        }
    }
    const internal = overview.internal.length, external = overview.external.length;
    add('linksCount', 'info', [internal, external]);
    // Load local thumbnails from the same preview host, even when the public URL uses a different domain.
    overview.imagesCount = images.map(element => ({
        element, alt: element.getAttribute('alt'), src: httpUrl(element.getAttribute('src'), doc.baseURI)?.href
    }));
    add('imagesCount', 'info', [images.length, images.filter(image => image.hasAttribute('alt')).length]);
    add('wordCount', totalWords ? 'info' : 'review', [totalWords], totalWords ? [] : [main]);

    const paragraphs = [...main.querySelectorAll('p')];
    const longParagraphs = paragraphs.filter(node => words(readableText(node)).length > 150);
    if (longParagraphs.length) add('longParagraphs', 'review', [longParagraphs.length], longParagraphs);
    for (const block of blocks) {
        for (const sentence of clean(block.text).split(/(?<=[.!?])\s+/u)) {
            const count = words(sentence).length;
            if (count > 25) overview.longSentences.push({ element: block.element, sentence, count });
        }
    }
    if (overview.longSentences.length) add('longSentences', 'info', [overview.longSentences.length]);

    const { names, invalid } = parseKeyphrases(keyphrase);
    if (names.length && !invalid) {
        const content = phraseContent(main, hiddenMain ? [] : blocks, h1);
        overview.phraseCount = checkPhrases(names, content, title, titles, description, descriptions, add);
    }

    const structured = [...doc.querySelectorAll('script[type="application/ld+json"]')];
    for (const node of structured) {
        try { JSON.parse(node.textContent); }
        catch (error) { add('structuredInvalid', 'error', [], [node], 'template'); }
    }
    return { issues, snippet: { title, description, url: base }, metrics: { words: totalWords, images: images.length, internal, external }, overview };
}
