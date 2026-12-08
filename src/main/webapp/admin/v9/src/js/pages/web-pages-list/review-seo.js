/** Page-level SEO guidance for a rendered, unsaved WebJET preview. No network crawling or content changes. */
export const REVIEW_MARKER = 'data-wj-review-node';

const clean = value => String(value || '').replace(/\s+/g, ' ').trim();
const normalize = value => clean(value).normalize('NFD').replace(/\p{M}/gu, '').toLocaleLowerCase();

export function words(value) {
    return clean(value).match(/[\p{L}\p{N}]+(?:['’\-][\p{L}\p{N}]+)*/gu) || [];
}

export function httpUrl(value, base) {
    if (typeof value !== 'string' || !value.trim()) return null;
    try {
        const url = new URL(value, base);
        return ['http:', 'https:'].includes(url.protocol) ? url : null;
    } catch (error) { return null; }
}

/** Counts whole words/phrases, avoiding substring matches such as "web" in "website". */
export function phraseCount(text, phrase) {
    const haystack = words(normalize(text));
    const needle = words(normalize(phrase));
    if (!needle.length) return 0;
    return haystack.reduce((count, word, index) => count + Number(needle.every((part, offset) => haystack[index + offset] === part)), 0);
}

function readableText(element) {
    if (!element) return '';
    const copy = element.cloneNode(true);
    copy.querySelectorAll('script,style,noscript,template,[hidden],[aria-hidden="true"]').forEach(node => node.remove());
    copy.querySelectorAll('p,div,section,article,li,td,th,h1,h2,h3,h4,h5,h6,br').forEach(node => node.append(' '));
    return clean(copy.textContent);
}

/**
 * Checks rendered metadata and main content without crawling URLs or changing the document.
 * @param {Document} doc - Rendered unsaved preview.
 * @param {Object} [options={}] - Public page context; length ranges are editorial guidance.
 * @param {string} [options.pageUrl] - Public page URL used to resolve links and the search snippet.
 * @param {string} [options.keyphrase=''] - Optional focus phrase, matched by whole words.
 * @param {string} [options.robotsHeader=''] - X-Robots-Tag for the public page, not the preview route.
 * @param {boolean} [options.headersChecked=false] - Whether response-header directives were checked successfully.
 * @returns {{issues: Object[], snippet: Object, metrics: Object}} Translation keys, source elements and descriptive metrics.
 */
export function analyzeSeo(doc, { pageUrl, keyphrase = '', robotsHeader = '', headersChecked = false } = {}) {
    const issues = [];
    const add = (id, status, params = [], element = null, field = null) => issues.push({ id, status, params, element, field });
    const title = clean(doc.title);
    const description = clean(doc.querySelector('meta[name="description" i]')?.content);
    const firstSource = doc.querySelector(`[${REVIEW_MARKER}]`);
    const contentSelector = 'article,.ly-content,#content,#doc_data,#wjInline-docdata';
    const main = doc.querySelector('main,[role="main"]') || firstSource?.closest(contentSelector) || doc.querySelector(contentSelector) || doc.body;
    const text = readableText(main);
    const headings = [...main.querySelectorAll('h1,h2,h3,h4,h5,h6')];
    const h1 = headings.filter(node => node.tagName === 'H1');
    const images = [...main.querySelectorAll('img')];
    const links = [...main.querySelectorAll('a[href]')];
    const canonical = [...doc.querySelectorAll('link[rel~="canonical" i]')];
    const base = httpUrl(pageUrl, doc.baseURI)?.href || doc.baseURI;
    const totalWords = words(text).length;

    if (!title) add('titleMissing', 'error', [], null, 'title');
    else if (doc.querySelectorAll('head > title').length > 1) add('titleDuplicate', 'error', [], null, 'template');
    else add(title.length > 60 ? 'titleLong' : 'titlePresent', title.length > 60 ? 'review' : 'pass', [title.length], null, 'title');

    if (!description) add('descriptionMissing', 'review', [], null, 'description');
    else if (doc.querySelectorAll('meta[name="description" i]').length > 1) add('descriptionDuplicate', 'error', [], null, 'template');
    else add(description.length < 120 || description.length > 160 ? 'descriptionLength' : 'descriptionPresent',
        description.length < 120 || description.length > 160 ? 'review' : 'pass', [description.length], null, 'description');

    if (h1.length !== 1) add('headingMain', 'review', [h1.length], h1.find(node => node.hasAttribute(REVIEW_MARKER)) || firstSource || h1[0] || main);
    else add('headingMainPresent', 'pass');
    for (let index = 0; index < headings.length; index++) {
        const heading = headings[index];
        if (!clean(heading.textContent)) add('headingEmpty', 'review', [heading.tagName], heading);
        else if (index && Number(heading.tagName[1]) > Number(headings[index - 1].tagName[1]) + 1) {
            add('headingOrder', 'review', [headings[index - 1].tagName, heading.tagName], heading);
        }
    }

    if (!canonical.length) add('canonicalMissing', 'review', [], null, 'template');
    else if (canonical.length > 1) add('canonicalDuplicate', 'error', [canonical.length], null, 'template');
    else {
        const raw = clean(canonical[0].getAttribute('href'));
        const url = raw && httpUrl(raw, base);
        if (!url || url.hash) add('canonicalInvalid', 'error', [], null, 'template');
        else add('canonicalPresent', 'pass', [url.href]);
    }

    const robots = [robotsHeader, ...[...doc.querySelectorAll('meta[name="robots" i],meta[name="googlebot" i]')].map(node => node.content)].join(',');
    if (/\b(noindex|none)\b/i.test(robots)) add('noindex', 'review', [], null, 'searchable');
    else if (headersChecked) add('indexAllowed', 'pass');
    else add('indexUnknown', 'info');
    if (/\b(nofollow|none)\b/i.test(robots)) add('nofollow', 'review', [], null, 'followLinks');

    let internal = 0, external = 0;
    const origin = httpUrl(base)?.origin;
    for (const link of links) {
        const href = clean(link.getAttribute('href'));
        if (!href || href === '#' || /^javascript:/i.test(href)) {
            add('linkEmpty', 'review', [clean(link.textContent).slice(0, 60)], link);
            continue;
        }
        const url = httpUrl(href, base);
        if (!url) continue; // Telephone, email and other non-web links are not outbound pages.
        if (url.origin === origin) internal++; else external++;
        if (href.startsWith('#')) {
            let id;
            try { id = decodeURIComponent(url.hash.slice(1)); } catch (error) { id = url.hash.slice(1); }
            if (id && !doc.getElementById(id) && ![...doc.getElementsByName(id)].some(node => node.tagName === 'A')) {
                add('linkFragment', 'error', [id], link);
            }
        }
    }
    add('linksCount', 'info', [internal, external]);
    add('imagesCount', 'info', [images.length, images.filter(image => image.hasAttribute('alt')).length]);
    add('wordCount', totalWords ? 'info' : 'review', [totalWords], totalWords ? null : main);

    const paragraphs = [...main.querySelectorAll('p')];
    const longParagraphs = paragraphs.filter(node => words(readableText(node)).length > 150);
    if (longParagraphs.length) add('longParagraphs', 'review', [longParagraphs.length], longParagraphs[0]);
    const sentences = text.split(/[.!?]+(?:\s|$)/u).filter(value => words(value).length);
    const longSentences = sentences.filter(value => words(value).length > 25).length;
    if (longSentences) add('longSentences', 'info', [longSentences]);

    if (clean(keyphrase)) {
        const occurrences = phraseCount(text, keyphrase);
        const intro = paragraphs.find(node => readableText(node));
        const phraseChecks = [
            ['phraseTitle', title, null, 'title'],
            ['phraseDescription', description, null, 'description'],
            ['phraseHeading', h1.map(node => node.textContent).join(' '), h1[0] || main, null],
            ['phraseIntro', intro?.textContent || '', intro || firstSource || main, null]
        ];
        phraseChecks.forEach(([id, value, element, field]) => add(id, phraseCount(value, keyphrase) ? 'pass' : 'review', [], element, field));
        add('phraseCount', 'info', [occurrences]);
    }

    const structured = [...doc.querySelectorAll('script[type="application/ld+json"]')];
    for (const node of structured) {
        try { JSON.parse(node.textContent); }
        catch (error) { add('structuredInvalid', 'error', [], null, 'template'); }
    }
    return { issues, snippet: { title, description, url: base }, metrics: { words: totalWords, images: images.length, internal, external } };
}
