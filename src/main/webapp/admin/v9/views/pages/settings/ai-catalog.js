const catalogUrl = document.currentScript.dataset.catalogUrl;

const endpoints = {
    assistants: '/admin/rest/ai/assistant-definition',
    skills: '/admin/rest/settings/ai-skills'
};
const stringFields = ['name', 'description', 'icon', 'groupName', 'action', 'className', 'fieldFrom', 'fieldTo', 'provider', 'model', 'userPromptLabel'];
const booleanFields = ['active', 'keepHtml', 'useStreaming', 'useTemporal', 'userPromptEnabled'];
const assistantFields = [...stringFields, ...booleanFields];

function catalogText(key, ...values) {
    return WJ.translate('components.ai_assistants.catalog.' + key + '.js', ...values.map(String));
}

/** Reads catalog metadata without interpreting the instruction body as configuration. */
function parseCatalogMarkdown(kind, filename, markdown) {
    if (!endpoints[kind] || !/\.md$/i.test(filename) || !markdown.trim()) throw new Error(catalogText('invalidFile'));
    if (kind === 'skills') {
        const record = { name: filename.slice(0, -3), instructions: markdown };
        // Skill files keep their full Markdown. Only read a single-line description from the opening header.
        const header = /^\uFEFF?---\r?\n([\s\S]*?)\r?\n---(?:\r?\n|$)/.exec(markdown);
        const description = /^description:[ \t]*(.+)$/m.exec(header?.[1] ?? '')?.[1].trim();
        if (description && !/^[>|]/.test(description)) record.description = description;
        return record;
    }
    const header = /^\uFEFF?---\r?\n([\s\S]*?)\r?\n---\r?\n\r?\n/.exec(markdown);
    if (!header) throw new Error(catalogText('invalidHeader'));
    let metadata;
    try { metadata = JSON.parse(header[1]); } catch { throw new Error(catalogText('invalidHeader')); }
    if (!metadata || Array.isArray(metadata) || typeof metadata !== 'object') throw new Error(catalogText('invalidHeader'));
    for (const [key, value] of Object.entries(metadata)) {
        const valid = (stringFields.includes(key) && typeof value === 'string') ||
            (booleanFields.includes(key) && typeof value === 'boolean');
        if (!valid) throw new Error(catalogText('invalidField', key));
    }
    for (const key of ['name', 'provider', 'action', 'className', 'fieldTo']) {
        if (!metadata[key]?.trim()) throw new Error(catalogText('invalidField', key));
    }
    const instructions = markdown.slice(header[0].length);
    if (!instructions.trim()) throw new Error(catalogText('invalidFile'));
    return { ...metadata, instructions };
}

/** Keeps local limits and notifications while replacing only catalog-owned properties. */
function catalogPayload(kind, record, current) {
    const fields = kind === 'assistants' ? assistantFields : ['name', 'description'];
    const result = {};
    for (const key of [...fields, 'id', 'domainId', 'tokenLimit', 'notifEmail', 'useTokenLimits']) {
        if (current[key] !== undefined) result[key] = current[key];
    }
    if (kind === 'assistants' && !(current.id > 0)) {
        // Editor checkboxes submit false for unset fields on a new assistant.
        for (const key of booleanFields) result[key] ??= false;
    }
    for (const key of fields) {
        if (key === 'name' && current.id > 0) continue;
        if (kind === 'skills' && key === 'description' && current.description?.trim()) continue;
        if (Object.hasOwn(record, key)) result[key] = record[key];
    }
    result.instructions = record.instructions;
    return result;
}

function identity(kind, record) {
    return JSON.stringify([record.name.toLowerCase(), kind === 'assistants' ? record.provider.toLowerCase() : '']);
}

function githubUrl(kind, filename) {
    const url = new URL(catalogUrl);
    url.pathname += '/' + kind + (filename ? '/' + encodeURIComponent(filename) : '');
    return url.href;
}

async function githubRequest(url, signal, raw = false) {
    const response = await fetch(url, { signal, credentials: 'omit', referrerPolicy: 'no-referrer',
        headers: { Accept: raw ? 'application/vnd.github.raw+json' : 'application/vnd.github+json' } });
    if (!response.ok) throw new Error(catalogText(response.status === 404 ? 'notPublished' : 'githubError', response.status));
    return raw ? response.text() : response.json();
}

async function cmsRequest(url, options = {}) {
    const response = await fetch(url, { credentials: 'same-origin', redirect: 'error', cache: 'no-store', ...options,
        headers: { 'X-CSRF-Token': window.csrfToken, ...options.headers } });
    if (!response.ok) throw new Error(catalogText('cmsError', response.status));
    return response.json();
}

/** Loads public GitHub files and uses the existing domain-aware Editor endpoints for writes. */
class AiCatalog {
    constructor(kind) {
        if (!endpoints[kind]) throw new Error('Unknown catalog type');
        this.kind = kind;
        this.endpoint = endpoints[kind];
    }

    async load(signal) {
        const files = await githubRequest(githubUrl(this.kind), signal);
        if (!Array.isArray(files) || files.length >= 1000) throw new Error(catalogText('incompleteCatalog'));
        const entries = await Promise.all(files.filter(file => file.type === 'file' && /\.md$/i.test(file.name))
            .sort((a, b) => a.name.localeCompare(b.name)).map(async file => {
                const entry = { filename: file.name };
                try {
                    entry.markdown = await githubRequest(githubUrl(this.kind, file.name), signal, true);
                    entry.record = parseCatalogMarkdown(this.kind, file.name, entry.markdown);
                } catch (error) { entry.error = error.message; }
                return entry;
            }));
        const records = entries.filter(entry => entry.record);
        const counts = new Map();
        for (const entry of records) {
            const key = identity(this.kind, entry.record);
            counts.set(key, (counts.get(key) || 0) + 1);
        }
        for (const entry of records) {
            if (counts.get(identity(this.kind, entry.record)) > 1) entry.error = catalogText('ambiguous');
            if (entry.error) continue;
            try { entry.current = await this.prepare(entry.record, signal); }
            catch (error) { entry.error = error.message; }
        }
        return entries;
    }

    async find(kind, record, signal) {
        const query = new URLSearchParams({ name: record.name });
        if (kind === 'assistants') query.set('provider', record.provider);
        const matches = await cmsRequest(endpoints[kind] + '/catalog-match?' + query, { signal });
        if (!Array.isArray(matches)) throw new Error(catalogText('invalidResponse'));
        if (matches.length > 1) throw new Error(catalogText('ambiguous'));
        const row = matches[0];
        if (row && identity(kind, row) !== identity(kind, record)) throw new Error(catalogText('ambiguous'));
        return row || null;
    }

    async prepare(record, signal) {
        if (this.kind === 'assistants') {
            const names = new Set([...record.instructions.matchAll(/@skill\(([^()]*)\)/g)]
                .map(match => match[1].replace(/%([0-9a-f]{2})/gi, (_, hex) => String.fromCharCode(parseInt(hex, 16)))));
            const missing = [];
            for (const name of names) {
                const skill = await this.find('skills', { name }, signal);
                if (!skill) missing.push(name);
            }
            if (missing.length) throw new Error(catalogText('missingSkills', missing.join(', ')));
        }
        return this.find(this.kind, record, signal);
    }

    /** Reject a stale preview before writing, including changes between the lookup and the detail request. */
    async save(entry) {
        const checkPreview = row => {
            if (entry.current?.id !== row?.id || entry.current?.instructions !== row?.instructions) {
                entry.error = catalogText('recordChanged');
                throw new Error(entry.error);
            }
        };
        const match = await this.prepare(entry.record);
        checkPreview(match);
        const current = await cmsRequest(this.endpoint + '/' + (match?.id || -1));
        if (match) checkPreview(current);
        if (!current || (match && identity(this.kind, current) !== identity(this.kind, entry.record))) {
            throw new Error(catalogText('invalidResponse'));
        }
        const payload = catalogPayload(this.kind, entry.record, current);
        const action = match ? 'edit' : 'create';
        let response;
        try {
            response = await cmsRequest(this.endpoint + '/editor', {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ action, data: { [match?.id || -1]: payload } })
            });
        } catch { throw new Error(catalogText('uncertain')); }
        if (!response || typeof response !== 'object') throw new Error(catalogText('uncertain'));
        const errors = [response.error, ...(response.fieldErrors || []).map(field => field.status),
            ...(response.notify || []).filter(note => note.type === 'error').map(note => note.text || note.title)].filter(Boolean);
        if (errors.length) throw new Error(errors.join('\n'));
        const saved = response.data?.[0];
        if (!saved?.id || identity(this.kind, saved) !== identity(this.kind, entry.record)) throw new Error(catalogText('uncertain'));
        return { action, saved };
    }
}
