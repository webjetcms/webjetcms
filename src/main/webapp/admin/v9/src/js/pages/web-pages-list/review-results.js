import { REVIEW_MARKER, httpUrl } from './review-seo';

export const reviewText = (key, ...params) => WJ.translate('editor.review.' + key + '.js', ...params);
const t = reviewText;
const marker = new RegExp('\\s' + REVIEW_MARKER + '="\\d+"', 'g');

function excerpt(html) {
    const text = html.replace(marker, '').replace(/\s+/g, ' ').trim();
    return text.length > 180 ? text.slice(0, 179) + '…' : text;
}

function isVideo(element) {
    const url = httpUrl(element?.getAttribute('src'), element?.baseURI);
    if (!url) return false;
    return (/(^|\.)youtube(-nocookie)?\.com$/i.test(url.hostname) && url.pathname.startsWith('/embed/')) ||
        (url.hostname === 'player.vimeo.com' && url.pathname.startsWith('/video/'));
}

function symbol(id, wcag) {
    if (/^frame/.test(id)) return 'browser';
    if (/image|img|area-alt/i.test(id)) return 'photo';
    if (/^link/.test(id)) return 'link';
    if (/contrast/.test(id)) return 'contrast';
    if (/^aria/.test(id)) return 'accessible';
    if (/button|label|select|input|form|autocomplete/.test(id)) return 'forms';
    if (/lang/.test(id)) return 'language';
    if (/list/.test(id)) return 'list';
    if (/table|^t[hd]-/.test(id)) return 'table';
    if (/^headingMain/.test(id)) return 'h-1';
    if (/heading/i.test(id)) return 'heading';
    if (/title/i.test(id)) return 'letter-case';
    if (/description/i.test(id)) return 'align-left';
    if (/^phrase/.test(id)) return 'key';
    if (/^word|^long/.test(id)) return 'file-text';
    return wcag ? 'accessible' : 'seo';
}

function translatedOr(key, fallback) {
    const translated = t(key);
    return translated.startsWith('editor.review.') ? fallback : translated;
}

function checks(node) {
    return [node.any, node.all, node.none].flat().filter(Boolean);
}

function diagnostic(id, node, needsReview, description) {
    // Keep the native semantics of interactive controls. Never parse translated failure summaries.
    const naming = id === 'button-name' || id === 'frame-title';
    if (needsReview || naming) {
        const reasons = checks(node).filter(check => !naming || check.id !== 'presentational-role')
            .map(check => check.message).filter(Boolean);
        if (reasons.length) return reasons.join('\n');
        if (naming) return description || t('axe.' + id);
    }
    return node.failureSummary || description;
}

/** Snapshot a short identifying label before the preview frame is discarded. */
function targetLabel(element) {
    if (!element) return '';
    const references = element.getAttribute('aria-labelledby')?.trim().split(/\s+/)
        .map(id => element.ownerDocument.getElementById(id)?.textContent).join(' ').trim();
    const url = httpUrl(element.getAttribute('src'), element.baseURI);
    const label = references || element.getAttribute('aria-label')?.trim() || element.getAttribute('alt')?.trim() ||
        (!element.matches('html,body') && element.textContent.trim()) || element.getAttribute('title')?.trim() ||
        (element.matches('img') && url?.pathname.split('/').pop()) || url?.hostname || '';
    const text = label.replace(/\s+/g, ' ');
    return text.length > 80 ? text.slice(0, 79) + '…' : text;
}

function menuExpectation(element) {
    const controls = element.getAttribute('aria-controls').trim();
    if (/^(?:[\w-]+[-_])?search$/i.test(controls)) return t('menu.search');
    if (/^(?:[\w-]+[-_])?categories$/i.test(controls)) return t('menu.categories');
    return t('menu.expected');
}

function isMenuControlCheck(node) {
    return node.element.hasAttribute('aria-controls') &&
        checks(node).every(check => !check.data?.messageKey || check.data.messageKey === 'controlsWithinPopup');
}

function canonicalHint(edit, fragment) {
    const labels = edit ? [edit.tab.textContent.trim(), edit.label] : [];
    if (!fragment) return t(edit ? 'hint.canonicalField' : 'hint.canonicalInvalid', ...labels);
    // Insert the literal URL after translation so that e.g. $& or {1} cannot be interpreted as placeholders.
    return t(edit ? 'hint.canonicalFieldFragment' : 'hint.canonicalFragment', ...labels, '#…')
        .replace('#…', () => fragment);
}

/** Keep the guidance separate from the measured value, including for checks shared with the search preview. */
function seoDetail(id, status, message, params, elementCount) {
    // Robots directives can be intentional. Only the editor can confirm the desired setting.
    if (status === 'review' && id !== 'noindex' && id !== 'nofollow') status = 'unmet';
    const detail = (topic, label = message, value, advice) => ({
        title: t('topic.' + topic), recommendation: t('recommend.' + topic), advice, status, label, value
    });
    switch (id) {
        case 'titleMissing': return detail('title');
        case 'titleDuplicate': return detail('title', t('count.titles'), elementCount, t('hint.titleDuplicate'));
        case 'titlePresent':
        case 'titleLong': return detail('title', t('count.titleCharacters'), params[0]);
        case 'descriptionMissing': return detail('description');
        case 'descriptionDuplicate': return detail('description', t('count.descriptions'), elementCount, t('hint.descriptionDuplicate'));
        case 'descriptionPresent':
        case 'descriptionLength': return detail('description', t('count.descriptionCharacters'), params[0]);
        case 'headingMain':
        case 'headingMainPresent': {
            const result = { title: t('seo.headingMain'), recommendation: t('h1Recommendation'), status, label: t('h1Count'), value: params[0] };
            if (status !== 'pass') result.advice = t(params[0] === 0 ? 'missingH1Advice' : 'multipleH1Advice');
            return result;
        }
        case 'canonicalDuplicate': return detail('canonical', t('count.canonical'), params[0]);
        case 'canonicalPresent': return detail('canonical', params[0]);
        case 'canonicalMissing':
        case 'canonicalInvalid': return detail('canonical');
        case 'indexUnknown': return detail('indexUnknown');
        case 'indexAllowed':
        case 'noindex': return detail('index');
        case 'nofollow': return detail('follow');
        case 'phraseTitle':
        case 'phraseDescription':
        case 'phraseHeading':
        case 'phraseIntro': return detail(id, t('count.phrases'), t('of', ...params));
        case 'wordCount': return detail(id, t('metric.wordCount'), params[0]);
        case 'longParagraphs': return detail(id, t('count.longParagraphs'), params[0]);
        case 'linkEmpty':
        case 'linkFragment': return detail(id, t(id + 'Group'), elementCount);
        case 'headingEmpty':
        case 'headingOrder':
        case 'structuredInvalid': return detail(id, t('count.' + id), elementCount);
    }
}

/** Keep only display data and exact locations. No event handler should retain the preview document. */
export function reviewResults(seo, axe, locations, sources, primaryAction, regions = []) {
    const error = [], manual = [], tips = [], passed = [], metrics = [];
    let headerWarning;
    function position(element) {
        const source = sources.get(element?.getAttribute(REVIEW_MARKER));
        const location = locations.get(element);
        const region = location && regions.find(r => location.startOffset >= r.start && location.endOffset <= r.end);
        if (region) return { region, location, href: region.kind === 'social' ? element.getAttribute('href') : undefined };
        return { source: source?.tag === element?.localName ? source : undefined, location };
    }

    function target(element, html, failure) {
        return { ...position(element), code: excerpt(element?.outerHTML || html || ''), failure };
    }

    function metric(id, value) {
        const rows = seo.overview?.[id] || [];
        const entries = id === 'phraseCount' ? rows.map(({ name, places, matches }) => ({
            name, places, matches: matches.map(({ element, ...range }) => {
                const { source, location } = position(element);
                // Do not offer a jump to text inserted by a component inside an original element.
                const exact = source && source.text === element.textContent;
                return { range, location, source: exact ? { ...source, range } : null };
            })
        })) : rows.map(({ element, ...data }) => ({ ...data, ...position(element) }));
        const title = t('metric.' + id);
        const links = id === 'internal' || id === 'external';
        metrics.push({ id, title, value, entries, status: 'info', label: title,
            recommendation: t('recommend.' + (links ? 'links' : id)) });
    }

    function wcagFinding({ id, nodes, impact, description, helpUrl, help }, status) {
        const needsReview = status === 'review';
        const targets = nodes.map(n => {
            const entry = target(n.element, n.html, diagnostic(id, n, needsReview, description));
            entry.label = targetLabel(n.element);
            entry.checkKey = checkKey(n.element);
            // A long opening tag can push the relevant attributes past the HTML excerpt.
            entry.aria = Array.from(n.element?.attributes || []).filter(attr => attr.name.startsWith('aria-'))
                .map(attr => attr.name + '="' + attr.value + '"').filter(attr => !entry.code.includes(attr)).join(' ');
            return entry;
        });
        // Previously passing duplicates must not stand in for a now absent target.
        const passed = axe.passes?.find(rule => rule.id === id)?.nodes || [];
        const existing = new Set(passed.map(node => checkKey(node.element)));
        for (const target of targets) {
            if (existing.has(target.checkKey)) target.checkKey = null;
        }
        const name = translatedOr('axe.' + id, help);
        const topic = translatedOr('topic.' + id, name);
        const detail = {
            title: topic, status, recommendation: translatedOr('hint.' + id, t('wcagFallback')),
            label: 'WCAG 2.2 · ' + t(needsReview ? 'count.toReview' : 'count.affected'), value: nodes.length
        };
        const item = { id, impact, wcag: true, helpUrl, title: needsReview ? topic : name, detail, targets, icon: symbol(id, true), count: 1 };
        if (id === 'frame-title') {
            const video = nodes.length && nodes.every(n => isVideo(n.element));
            if (video) {
                detail.title = t('topic.video');
                detail.recommendation = t('hint.video');
                item.title = needsReview ? detail.title : t('videoTitle');
                item.icon = 'player-play';
            }
            const frame = video ? 'video' : 'frame';
            detail.steps = [t(frame + '.properties'), t(frame + '.example'), t('frame.recheck')];
            item.hint = t(video ? 'videoHint' : 'frameHint');
            if (targets.some(entry => entry.region?.kind === 'video')) {
                detail.steps = [t(frame + '.example'), t('frame.recheck')];
                item.hint = t('frameHint');
            }
            if (targets.length && targets.every(entry => entry.region?.kind === 'video')) {
                item.hint = t('video.admin');
                detail.steps = [t('video.example'), t('video.send')];
            }
        } else if (id === 'button-name') {
            detail.steps = [t('button.action'), t('button.icon'), t('button.recheck')];
        } else if (id.startsWith('aria-') && nodes.length && nodes.every(n => n.element?.matches('button') &&
            n.element.closest('nav,[role="navigation"],[role="menu"],[class*="megamenu"]'))) {
            const labels = targets.map(entry => entry.label);
            const controls = needsReview && id === 'aria-valid-attr-value' && nodes.every(isMenuControlCheck);
            if (nodes.length > 1 || controls) {
                item.menuButtons = true;
                item.title = t('menuButtons');
            }
            if (controls) {
                detail.title = item.title;
                detail.recommendation = t('hint.menuControls');
                detail.steps = [t('menu.preview'), t('menu.keyboard')];
                detail.followUp = t('menu.report');
                targets.forEach((entry, index) => entry.expected = menuExpectation(nodes[index].element));
            }
            if (labels.length === 2 && labels.every(Boolean)) item.hint = t('ariaPair', ...labels);
        }
        return item;
    }

    if (axe) {
        error.push(...axe.violations.map(rule => wcagFinding(rule, 'error')));
        manual.push(...axe.incomplete.map(rule => wcagFinding(rule, 'review')));
    }
    const grouped = new Map();
    for (const { id, status, params, elements, field } of seo?.issues || []) {
        if (status === 'info') {
            if (id === 'linksCount') {
                metric('internal', params[0]);
                metric('external', params[1]);
            } else if (id === 'indexUnknown') {
                const title = t('seo.indexUnknown');
                headerWarning = { id, title, icon: 'alert-triangle', targets: [], count: 1, detail: seoDetail(id, 'unknown', title) };
            } else {
                metric(id, id === 'imagesCount' ? t('of', params[1], params[0]) : params[0]);
            }
            continue;
        }
        const key = id === 'linkEmptyUnnamed' ? 'linkEmpty' : id;
        const fragment = id === 'canonicalInvalid' && params[0];
        const message = fragment ? t('seo.canonicalFragment') : t('seo.' + id, ...params);
        const targets = elements.map(element => target(element));
        if (id === 'headingEmpty') targets[0].heading = params[0];
        let item = grouped.get(key);
        if (!item) {
            // A missing document title is a single task, even when both engines found it.
            if (id === 'titleMissing') item = error.find(entry => entry.id === 'document-title');
            if (!item) {
                item = { id: key, icon: symbol(key, false), title: message, targets: [], count: 1 };
                if (status === 'error') error.push(item);
                else if (status === 'pass') passed.push(item);
                else tips.push(item);
            }
            grouped.set(key, item);
            item.field = field;
            item.seo = true;
            item.detail = seoDetail(key, status, message, params, elements.length);
            if (id.startsWith('phrase')) {
                item.detail.phrases = seo.overview.phraseCount.map(({ name, places }) => ({ name, found: places[id] }));
            }
            if (id === 'canonicalInvalid') {
                const edit = field === 'canonical' && primaryAction(field);
                item.canonicalHint = target => canonicalHint(target, fragment);
                item.detail.recommendation = item.canonicalHint(edit);
                if (edit) item.hint = item.detail.recommendation;
                else item.field = 'template';
            }
            if (item.wcag) {
                item.detail.label = 'WCAG 2.2 · SEO · ' + message;
                for (const entry of item.targets) entry.label = 'WCAG · ' + item.detail.title;
                for (const entry of targets) entry.label = 'SEO · ' + item.detail.title;
            }
            if (id.startsWith('title') || id.startsWith('description')) item.previewUrl = seo.snippet.url;
            if (id === 'titleLong' || id === 'descriptionLength') {
                const problem = id === 'titleLong' ? id : (params[0] < 120 ? 'descriptionShort' : 'descriptionLong');
                item.title = t('short.' + problem);
                item.hint = message;
            }
            if (id === 'headingMain') {
                const missing = params[0] === 0;
                item.title = t(missing ? 'missingH1' : 'multipleH1');
                if (missing) item.hint = t('h1Hint');
            }
        } else {
            // Per-element checks share one result but retain each occurrence below it.
            item.count++;
            item.detail.value = item.count;
        }
        if (key === 'linkEmpty' || key === 'linkFragment') {
            item.title = t(key + 'Group');
            item.hint = item.count === 1 ? (key === 'linkFragment' ? message : params[0]) : undefined;
        }
        for (const entry of targets) {
            entry.message = message;
            item.targets.push(entry);
        }
    }

    const rank = item => {
        if (item.impact === 'critical') return 0;
        if (item.impact === 'serious') return 1;
        return item.seo ? 2 : 3;
    };
    for (const item of error) {
        item.editable = item.targets.some(n => n.source) || item.field === 'canonical' || (item.field === 'title' && !!primaryAction('title'));
        item.offset = item.targets.reduce((first, n) => Math.min(first, n.location?.startOffset ?? Infinity), Infinity);
    }
    error.sort((a, b) => rank(a) - rank(b) || Number(b.editable) - Number(a.editable) || a.offset - b.offset);
    const first = error[0];
    if (first && !first.hint) {
        const id = first.id === 'titleMissing' ? 'document-title' : first.id;
        if (first.wcag || id === 'canonicalInvalid') first.hint = first.detail.steps?.[0] || first.detail.recommendation;
        else first.hint = translatedOr('hint.' + id, t('findingHint'));
    }
    const count = items => items.reduce((total, item) => total + item.count, 0);
    return {
        error, manual, tips, passed, metrics,
        counts: { error: count(error), manual: count(manual), seo: count(tips) },
        snippet: seo?.snippet,
        wcagFailed: !axe, seoFailed: !seo, headerWarning
    };
}

// A pass elsewhere on the page is not evidence that the affected element was checked.
function checkKey(element) {
    if (!element) return null;
    return JSON.stringify([element.localName, element.id, element.getAttribute('src'), element.getAttribute('href'),
        element.matches('html,body') ? '' : element.textContent.trim()]);
}

const relatedRules = [
    ['titleMissing', 'titleDuplicate', 'titleLong', 'titlePresent'],
    ['descriptionMissing', 'descriptionDuplicate', 'descriptionLength', 'descriptionPresent'],
    ['canonicalMissing', 'canonicalInvalid', 'canonicalDuplicate', 'canonicalPresent'],
    ['noindex', 'indexUnknown', 'indexAllowed']
];

/** Keep only the comparison data, never actions or elements from the previous preview. */
export function detailBaseline(item) {
    return {
        id: item.id, title: item.title, metric: !!item.entries, status: item.detail?.status,
        mainHeading: ['headingMain', 'headingMainPresent'].includes(item.id) ||
            (item.id === 'headingEmpty' && item.targets.every(target => target.heading === 'H1')),
        checkKeys: item.wcag ? item.targets.map(target => target.checkKey) : null
    };
}

/** Match the whole rule before filtering. Absence, a lower count and a manual check are not passes. */
export function updatedFinding(previous, result, axe) {
    const findings = [...result.error, ...result.manual, ...result.tips, ...result.passed];
    if (result.headerWarning) findings.push(result.headerWarning);
    const failed = ['error', 'unmet'].includes(previous.status);
    const title = previous.id === 'document-title' || previous.id === 'titleMissing';
    if (previous.checkKeys || title) {
        const id = title ? 'document-title' : previous.id;
        const remaining = findings.filter(item => item.wcag && item.id === id);
        if (remaining.length) {
            return { item: remaining.find(item => item.detail.status === previous.status) || remaining[0] };
        }
        const passes = axe?.passes?.find(rule => rule.id === id)?.nodes || [];
        const keys = passes.map(node => checkKey(node.element));
        const verified = title ? passes.length > 0 : previous.checkKeys.length > 0 && previous.checkKeys.every(key => {
            const index = keys.indexOf(key);
            if (!key || index < 0) return false;
            keys.splice(index, 1);
            return true;
        });
        if (!title) return { resolved: failed && verified };
        const item = findings.find(entry => entry.seo && entry.id.startsWith('title'));
        return { item, resolved: failed && verified && item?.detail.status === 'pass' };
    }

    const family = relatedRules.find(ids => ids.includes(previous.id));
    const seo = findings.filter(item => item.seo || item === result.headerWarning);
    let item = seo.find(entry => entry.id === previous.id);
    if (previous.mainHeading) {
        const empty = seo.find(entry => entry.id === 'headingEmpty' && entry.targets.some(target => target.heading === 'H1'));
        item = empty || seo.find(entry => entry.id.startsWith('headingMain'));
    } else if (family) {
        item = seo.find(entry => family.includes(entry.id) || (entry.id === 'document-title' && family.includes('titleMissing')));
    }
    return { item, resolved: failed && item?.detail.status === 'pass' };
}
