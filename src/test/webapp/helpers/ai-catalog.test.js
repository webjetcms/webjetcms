const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.resolve(__dirname, '../../../main/webapp/admin/v9/views/pages/settings/ai-catalog.js'), 'utf8');
const metadata = { name: 'Catalog autotest', provider: 'gemini', action: 'live_chat', className: 'sk.iway.iwcm.doc.DocDetails', fieldTo: 'data' };
const markdown = (body = 'Instructions', settings = metadata) => '---\n' + JSON.stringify(settings) + '\n---\n\n' + body;
const response = (body, status = 200) => ({ ok: status >= 200 && status < 300, status, json: async () => body, text: async () => body });
const plain = value => JSON.parse(JSON.stringify(value));

function load(fetch = async () => { throw new Error('Unexpected request'); }) {
    return vm.runInNewContext(source + '\n({ AiCatalog, parseCatalogMarkdown, catalogPayload, GITHUB_AI_CATALOG_URL })', {
        URL, URLSearchParams, fetch, window: { csrfToken: 'local-csrf' },
        WJ: { translate: (key, ...values) => key + ' ' + values.join(' ') }
    });
}

test('assistant metadata is separate from unchanged JSON instructions and accepts CRLF headers', () => {
    const { parseCatalogMarkdown } = load();
    const body = '{\n  "name": "Instruction role", "sample": "<img onerror=alert(1)>"\n}\n';
    for (const header of [markdown(body), markdown(body).replaceAll('\n', '\r\n')]) {
        const row = parseCatalogMarkdown('assistants', 'builder.md', header);
        assert.equal(row.name, metadata.name);
        assert.equal(row.instructions, header.slice(header.indexOf('---', 4) + (header.includes('\r\n') ? 7 : 5)));
    }
});

test('skills retain their full Markdown and derive their database name from the filename', () => {
    const text = '---\nname: internal-skill-name\n---\n\nŽltý kôň | &amp;\n';
    const row = load().parseCatalogMarkdown('skills', 'PageBuilder_1.0.md', text);
    assert.equal(row.name, 'PageBuilder_1.0');
    assert.equal(row.instructions, text);
});

test('every shipped skill has an importable catalog description within the field limit', () => {
    const directory = path.resolve(__dirname, '../../../../.wj-assistants/skills');
    const { parseCatalogMarkdown } = load();
    for (const filename of fs.readdirSync(directory).filter(name => /\.md$/i.test(name))) {
        const markdown = fs.readFileSync(path.join(directory, filename), 'utf8');
        const skill = parseCatalogMarkdown('skills', filename, markdown);
        assert.ok(skill.description?.trim(), filename + ' needs a description');
        assert.ok(skill.description.length <= 512, filename + ' description exceeds 512 characters');
    }
});

test('skill imports read a header description and preserve local descriptions on update', () => {
    const { parseCatalogMarkdown, catalogPayload } = load();
    const text = '---\r\ndescription: Create quizzes\r\n---\r\n\r\nInstructions';
    const row = parseCatalogMarkdown('skills', 'Quiz.md', text);
    assert.equal(row.instructions, text);
    assert.equal(catalogPayload('skills', row, {}).description, 'Create quizzes');
    assert.equal(catalogPayload('skills', row, { id: 1, description: 'Local' }).description, 'Local');
    assert.equal(parseCatalogMarkdown('skills', 'Quiz.md', '# Quiz\ndescription: Body').description, undefined);
});

test('malformed metadata, empty instructions, invalid types, and installation properties are rejected', () => {
    const { parseCatalogMarkdown } = load();
    for (const text of ['{}', '---\nnot JSON\n---\n\ntext', markdown('', metadata), markdown('text', []),
        markdown('text', { ...metadata, active: 'true' }), markdown('text', { ...metadata, name: '' }),
        ...['id', 'domainId', 'usedTokens', 'tokenLimit', 'notifEmail', 'instructions', '__proto__'].map(key =>
            markdown('text', { ...metadata, [key]: 'forbidden' }))]) {
        assert.throws(() => parseCatalogMarkdown('assistants', 'file.md', text));
    }
});

test('the shipped Website Builder document is importable and retains its JSON body and skill references', () => {
    const file = path.resolve(__dirname, '../../../../.wj-assistants/assistants/DOC-HTML-01 Website Builder.md');
    const row = load().parseCatalogMarkdown('assistants', path.basename(file), fs.readFileSync(file, 'utf8'));
    assert.equal(row.name, 'DOC-HTML-01 Website Builder');
    assert.equal(row.provider, 'gemini');
    assert.equal(row.fieldTo, 'data');
    const body = JSON.parse(row.instructions);
    assert.match(body.skill_loading, /strictly sequentially/);
    assert.match(row.instructions, /@skill\(PageBuilder_1\.0\)/);
});

test('updates retain local limits and undeclared settings but exclude usage counters and response-only fields', () => {
    const current = { ...metadata, id: 8, domainId: 1, model: 'local-model', active: false, tokenLimit: 100,
        useTokenLimits: true, notifEmail: 'admin@example.com', usedTokens: 72, notifLevel: 90, lastUpdate: 1,
        editorFields: { statusIcons: 'warning' }, userPromptLabel: 'old' };
    const row = load().catalogPayload('assistants', { ...metadata, active: true, userPromptLabel: '', instructions: 'new' }, current);
    assert.deepEqual(plain(row), { ...metadata, model: 'local-model', active: true, userPromptLabel: '', id: 8, domainId: 1,
        tokenLimit: 100, notifEmail: 'admin@example.com', useTokenLimits: true, instructions: 'new' });
});

test('new assistants submit unchecked booleans while retaining server defaults and explicit catalog settings', () => {
    const row = load().catalogPayload('assistants', { ...metadata, keepHtml: true, instructions: 'body' },
        { id: -1, active: true, useTemporal: null, useTokenLimits: false });
    assert.equal(row.active, true);
    assert.equal(row.keepHtml, true);
    assert.equal(row.useTemporal, false);
    assert.equal(row.useStreaming, false);
    assert.equal(row.userPromptEnabled, false);
    assert.equal(row.useTokenLimits, false);
});

test('updates preserve stored skill and assistant names when catalog capitalization differs', () => {
    for (const kind of ['skills', 'assistants']) {
        const current = { ...metadata, id: 8, name: 'Stored Name', instructions: 'Old' };
        const row = load().catalogPayload(kind, { ...metadata, name: 'STORED NAME', instructions: 'New' }, current);
        assert.equal(row.id, 8);
        assert.equal(row.name, 'Stored Name');
        assert.equal(row.instructions, 'New');
    }
});

test('mixed-case linked skills are accepted and repeated imports keep the same record and spelling', async () => {
    let stored = { ...metadata, id: 9, name: 'Catalog AUTOTEST', instructions: 'Old' };
    const writes = [];
    const { AiCatalog } = load(async (url, options) => {
        if (url.startsWith('/admin/rest/settings/ai-skills/catalog-match?')) {
            return response([{ id: 3, name: 'PageBuilder_1.0' }]);
        }
        if (url.includes('catalog-match')) return response([stored]);
        if (!options.method) return response(stored);
        const request = JSON.parse(options.body);
        writes.push(request);
        stored = Object.values(request.data)[0];
        return response({ data: [stored] });
    });
    const catalog = new AiCatalog('assistants');
    const entry = { record: { ...metadata, instructions: '@skill(pagebuilder_1.0)' } };
    await catalog.save(entry);
    await catalog.save(entry);
    assert.deepEqual(writes.map(request => request.action), ['edit', 'edit']);
    assert.equal(stored.id, 9);
    assert.equal(stored.name, 'Catalog AUTOTEST');
    assert.equal(stored.instructions, entry.record.instructions);
});

test('GitHub requests use the configured branch, omit credentials, and ignore supplied download URLs', async () => {
    const calls = [];
    const { AiCatalog } = load(async (url, options) => {
        calls.push({ url, options });
        if (url.startsWith('https:')) {
            if (options.headers.Accept.includes('raw')) return response('Skill body');
            return response([{ type: 'file', name: 'Skill name.md', download_url: 'https://unrelated.invalid/file' },
                { type: 'file', name: '.gitkeep' }, { type: 'dir', name: 'nested.md' }]);
        }
        return response([]);
    });
    const entries = await new AiCatalog('skills').load();
    assert.equal(entries.length, 1);
    assert.equal(entries[0].record.name, 'Skill name');
    assert.equal(entries[0].current, null);
    for (const call of calls.filter(call => call.url.startsWith('https:'))) {
        assert.equal(new URL(call.url).searchParams.get('ref'), 'feature/58870-ai_chat-pridat-podporu-pre-nastroje');
        assert.equal(call.options.credentials, 'omit');
        assert.equal(call.options.headers['X-CSRF-Token'], undefined);
        assert.equal(new URL(call.url).host, 'api.github.com');
    }
    assert.match(calls[1].url, /Skill%20name.md/);
});

test('unpublished and rate-limited catalogs fail without any CMS request', async () => {
    for (const status of [404, 403, 429]) {
        let calls = 0;
        const { AiCatalog } = load(async () => { calls++; return response({}, status); });
        await assert.rejects(() => new AiCatalog('skills').load());
        assert.equal(calls, 1);
    }
});

test('a failed file remains visible while other files are importable', async () => {
    const { AiCatalog } = load(async (url, options) => {
        if (url.startsWith('https:')) {
            if (!options.headers.Accept.includes('raw')) return response(['A.md', 'B.md'].map(name => ({ name, type: 'file' })));
            return url.includes('/A.md') ? response({}, 404) : response('Good');
        }
        return response([]);
    });
    const entries = await new AiCatalog('skills').load();
    assert.match(entries[0].error, /notPublished/);
    assert.equal(entries[1].record.instructions, 'Good');
});

test('duplicate catalog identities and ambiguous database matches cannot be imported', async () => {
    const { AiCatalog } = load(async (url, options) => {
        if (!url.startsWith('https:')) return response([{ name: 'Skill' }, { name: 'skill' }]);
        return options.headers.Accept.includes('raw') ? response('body') : response([
            { name: 'Skill.md', type: 'file' }, { name: 'skill.md', type: 'file' }]);
    });
    const catalog = new AiCatalog('skills');
    assert.ok((await catalog.load()).every(entry => entry.error.includes('ambiguous')));
    await assert.rejects(() => catalog.find('skills', { name: 'Skill' }), /ambiguous/);
});

test('assistant matching includes provider and uses narrow escaped query parameters', async () => {
    let query;
    const { AiCatalog } = load(async url => { query = new URL(url, 'http://localhost').searchParams; return response([]); });
    await new AiCatalog('assistants').find('assistants', { name: 'A & B', provider: 'gemini' });
    assert.equal(query.get('name'), 'A & B');
    assert.equal(query.get('provider'), 'gemini');
    assert.equal(query.has('size'), false);
});

test('missing referenced skills block an assistant before any write, including encoded skill names', async () => {
    const calls = [];
    const { AiCatalog } = load(async (url, options) => { calls.push({ url, options }); return response([]); });
    await assert.rejects(() => new AiCatalog('assistants').save({ record: { ...metadata,
        instructions: '@skill(Missing %28SK%29) @skill(Missing %28SK%29)' } }), /missingSkills.*Missing \(SK\)/);
    assert.equal(calls.length, 1);
    assert.equal(calls[0].options.method, undefined);
});

test('save reloads current data and posts one Editor edit with local CSRF protection', async () => {
    const calls = [];
    const { AiCatalog } = load(async (url, options) => {
        calls.push({ url, options });
        if (url.includes('catalog-match')) return response([{ ...metadata, id: 7 }]);
        if (url.endsWith('/7')) return response({ ...metadata, id: 7, tokenLimit: 123, useTokenLimits: true, model: 'existing' });
        return response({ data: [{ ...metadata, id: 7 }] });
    });
    const result = await new AiCatalog('assistants').save({ record: { ...metadata, instructions: 'Updated', model: 'new' } });
    assert.equal(result.action, 'edit');
    assert.equal(calls.length, 3);
    for (const call of calls) assert.equal(call.options.headers['X-CSRF-Token'], 'local-csrf');
    const request = calls[2];
    assert.ok(request.url.endsWith('/editor?catalogImport=true'));
    assert.equal(request.options.headers['X-CSRF-Token'], 'local-csrf');
    const body = JSON.parse(request.options.body);
    assert.equal(body.action, 'edit');
    assert.equal(body.data['7'].tokenLimit, 123);
    assert.equal(body.data['7'].model, 'new');
});

test('create uses server defaults, and a repeated import finds the created skill instead of duplicating it', async () => {
    let stored;
    const actions = [];
    const { AiCatalog } = load(async (url, options) => {
        if (url.includes('catalog-match')) return response(stored ? [stored] : []);
        if (!options.method) return response(stored || {});
        const request = JSON.parse(options.body); actions.push(request.action);
        stored = { ...Object.values(request.data)[0], id: 10 };
        return response({ data: [stored] });
    });
    const catalog = new AiCatalog('skills');
    const entry = { record: { name: 'Skill', instructions: 'body' } };
    await catalog.save(entry);
    await catalog.save(entry);
    assert.deepEqual(actions, ['create', 'edit']);
});

test('HTTP 200 validation failures and uncertain writes are reported without automatic retries', async () => {
    for (const failure of [{ fieldErrors: [{ status: 'Invalid field' }] }, { notify: [{ type: 'error', text: 'Not allowed' }] }, null]) {
        let posts = 0;
        const { AiCatalog } = load(async (url, options) => {
            if (url.includes('catalog-match')) return response([]);
            if (!options.method) return response({});
            posts++;
            if (!failure) throw new Error('Lost connection');
            return response(failure);
        });
        await assert.rejects(() => new AiCatalog('skills').save({ record: { name: 'Skill', instructions: 'body' } }));
        assert.equal(posts, 1);
    }
});
