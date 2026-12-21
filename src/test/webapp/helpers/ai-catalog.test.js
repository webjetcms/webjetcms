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
    return vm.runInNewContext(source + '\n({ AiCatalog, parseCatalogMarkdown, catalogPayload })', {
        URL, URLSearchParams, fetch, window: { csrfToken: 'local-csrf' },
        document: { currentScript: { dataset: { catalogUrl: 'https://api.github.com/repos/example/catalog/contents/shared?ref=release%2Fstable' } } },
        WJ: { translate: (key, ...values) => key + ' ' + values.join(' ') }
    });
}

const { parseCatalogMarkdown, catalogPayload } = load();
const catalogRoot = path.resolve(__dirname, '../../../../.wj-assistants');

function readEntry(kind, filename) {
    return parseCatalogMarkdown(kind, filename, fs.readFileSync(path.join(catalogRoot, kind, filename), 'utf8'));
}

test('assistant metadata is separate from unchanged JSON instructions and accepts CRLF headers', () => {
    const body = '{\n  "name": "Instruction role", "sample": "<img onerror=alert(1)>"\n}\n';
    for (const header of [markdown(body), markdown(body).replaceAll('\n', '\r\n')]) {
        const row = parseCatalogMarkdown('assistants', 'builder.md', header);
        assert.equal(row.name, metadata.name);
        assert.equal(row.instructions, header.slice(header.indexOf('---', 4) + (header.includes('\r\n') ? 7 : 5)));
    }
});

test('skills retain their full Markdown and derive their database name from the filename', () => {
    const text = '---\nname: internal-skill-name\n---\n\nŽltý kôň | &amp;\n';
    const row = parseCatalogMarkdown('skills', 'PageBuilder_1.0.md', text);
    assert.equal(row.name, 'PageBuilder_1.0');
    assert.equal(row.instructions, text);
});

test('every shipped skill has an importable catalog description within the field limit', () => {
    for (const filename of fs.readdirSync(path.join(catalogRoot, 'skills')).filter(name => /\.md$/i.test(name))) {
        const skill = readEntry('skills', filename);
        assert.equal(skill.name, path.parse(filename).name);
        assert.ok(skill.description?.trim(), filename + ' needs a description');
        assert.ok(skill.description.length <= 512, filename + ' description exceeds 512 characters');
    }
});

test('skill imports read a header description and preserve local descriptions on update', () => {
    const text = '---\r\ndescription: Create quizzes\r\n---\r\n\r\nInstructions';
    const row = parseCatalogMarkdown('skills', 'Quiz.md', text);
    assert.equal(row.instructions, text);
    assert.equal(catalogPayload('skills', row, {}).description, 'Create quizzes');
    assert.equal(catalogPayload('skills', row, { id: 1, description: 'Local' }).description, 'Local');
    assert.equal(parseCatalogMarkdown('skills', 'Quiz.md', '# Quiz\ndescription: Body').description, undefined);
});

test('malformed metadata, empty instructions, invalid types, and installation properties are rejected', () => {
    for (const text of ['{}', '---\nnot JSON\n---\n\ntext', markdown('', metadata), markdown('text', []),
        markdown('text', { ...metadata, active: 'true' }), markdown('text', { ...metadata, name: '' }),
        ...['id', 'domainId', 'usedTokens', 'tokenLimit', 'notifEmail', 'instructions', '__proto__'].map(key =>
            markdown('text', { ...metadata, [key]: 'forbidden' }))]) {
        assert.throws(() => parseCatalogMarkdown('assistants', 'file.md', text));
    }
});

test('the shipped Website Builder imports with the skills and tools for the template block library', () => {
    const row = readEntry('assistants', 'DOC-HTML-01 Website Builder.md');
    assert.deepEqual([row.name, row.provider, row.fieldTo], ['DOC-HTML-01 Website Builder', 'gemini', 'data']);
    assert.match(JSON.parse(row.instructions).skill_loading, /strictly sequentially/);
    const skills = Array.from(row.instructions.matchAll(/@skill\(([^)]+)\)/g), match => match[1]).sort();
    assert.deepEqual(skills, ['PageBuilder_1.0', 'Webpages_Management_1.0']);
    const instructions = skills.map(name => readEntry('skills', name + '.md').instructions).join('\n');
    for (const action of ['list', 'describe', 'prepare']) assert.ok(instructions.includes(`@tool(page_builder_library_${action})`), action);
    assert.doesNotMatch(row.instructions, /section_blueprints_optional|<section\b/i);
});

test('the webpage skill distinguishes routine edits from draft requests when history is disabled', () => {
    const { instructions } = readEntry('skills', 'Webpages_Management_1.0.md');
    assert.match(instructions, /editorFields\.historyDisabled=false.*editorFields\.requestPublish=false.*working version/);
    const disabled = instructions.split('\n').find(line => line.includes('editorFields.historyDisabled=true'));
    assert.match(disabled, /editorFields\.requestPublish=false.*HTTP 400/);
    assert.match(disabled, /routine edits.*editorFields\.requestPublish=true.*without asking for confirmation.*preserve available/);
    assert.match(disabled, /requests a draft or asks not to publish.*explicit confirmation before saving directly/);
});

function webpagePolicies() {
    const skill = readEntry('skills', 'Webpages_Management_1.0.md');
    const builder = readEntry('assistants', 'DOC-HTML-01 Website Builder.md');
    const policy = JSON.parse(builder.instructions).cms_operations.action_and_publication_policy.join('\n');
    return [skill.instructions, policy];
}

test('Website Builder and the webpage skill keep a draft request separate from a scheduled revision', () => {
    for (const instructions of webpagePolicies()) {
        assert.match(instructions, /plannedPublishingEnabled=true.*publishAfterStart=true.*requestPublish=false.*HTTP 409/);
        assert.match(instructions, /never retry.*requestPublish=true/i);
        assert.match(instructions, /ask.*separate draft.*live page/i);
    }
});

test('Website Builder and the webpage skill distinguish immediate attribute and copy changes from draft content', () => {
    for (const instructions of webpagePolicies()) {
        assert.match(instructions, /editorFields\.attrs.*editorFields\.groupCopyDetails.*immediately.*draft.*approval.*scheduled/i);
        assert.match(instructions, /preserve.*attributes.*linked copies.*unless/i);
        assert.match(instructions, /content-only edits, omit|omit both optional fields for content-only edits/i);
        assert.match(instructions, /keep every existing folder in editorFields\.groupCopyDetails.*Removing linked copies.*blocked for AI tools/);
        assert.match(instructions, /live site.*unchanged.*explain.*wait for explicit confirmation before saving/i);
    }
});

test('Website Builder and the webpage skill allow only moves to Trash and skip previously deleted mirrors', () => {
    for (const instructions of webpagePolicies()) {
        assert.match(instructions, /webpages_get_deletion_preview.*groups_get_deletion_preview/);
        assert.match(instructions, /groups_handle_editor.*action=remove/);
        assert.match(instructions, /preview fails.*flag is missing.*stop/);
        assert.match(instructions, /AI tools cannot permanently delete pages or folders, even with confirmation/);
        assert.match(instructions, /historyDisabled=true.*already in Trash.*Trash is unavailable.*stop/);
        assert.match(instructions, /historyDisabled=false.*active items.*Trash/);
        assert.match(instructions, /skip items already moved to Trash by a mirror or parent.*HTTP 409.*do not retry/);
        assert.doesNotMatch(instructions, /separate explicit confirmation.*delet|confirmation of permanent deletion/i);
    }
});

test('Website Builder and the webpage skill check deletion notices before reporting completion', () => {
    for (const instructions of webpagePolicies()) {
        assert.match(instructions, /webpages_delete.*groups_delete.*notify.*result=true/);
        assert.match(instructions, /awaiting approval.*remain visible/i);
        assert.match(instructions, /groups_handle_editor.*notify.*each ID/);
    }
});

test('localized deletion tools limit deletion to Trash and describe approval notices', () => {
    for (const [locale, trashOnly, stop, approval] of [
        ['', /iba presun(?:úť)? do koša/, /historyDisabled=true.*v koši.*nepokračujte/, /notify.*čaká na schválenie/],
        ['_cz', /pouze přesun(?:out)? do koše/, /historyDisabled=true.*v koši.*nepokračujte/, /notify.*čeká na schválení/],
        ['_en', /only move .* to Trash/i, /Stop if historyDisabled=true.*already in Trash/, /notify.*awaiting approval/]
    ]) {
        const file = path.resolve(__dirname, '../../../main/webapp/WEB-INF/classes/text' + locale + '-webjet9.properties');
        const lines = fs.readFileSync(file, 'utf8').split('\n');
        assert.match(lines.find(line => line.startsWith('editor.aiTrashOnly=')), trashOnly, file);
        for (const name of ['webpages_get_deletion_preview', 'groups_get_deletion_preview', 'webpages_delete', 'groups_delete', 'groups_handle_editor']) {
            const key = 'components.ai.tools.' + name + '.description=';
            const description = lines.find(line => line.startsWith(key))?.slice(key.length);
            assert.ok(description, file + ' ' + name);
            assert.match(description.slice(0, 160), /historyDisabled=true/, file + ' ' + name);
            assert.match(description, trashOnly, file + ' ' + name);
            assert.match(description, stop, file + ' ' + name);
            assert.doesNotMatch(description, /výslovné potvrdenie|výslovné potvrzení|explicit confirmation/i);
            if (!name.endsWith('_preview')) {
                assert.match(description, /HTTP 409.*(?:neopakujte|do not retry)/, file + ' ' + name);
                assert.match(description, approval, file + ' ' + name);
            }
            if (name.endsWith('_delete')) assert.match(description, /result=true/, file + ' ' + name);
        }
    }
});

test('localized webpage edit tools preserve visibility and distinguish immediate changes from draft content', () => {
    const key = 'components.ai.tools.webpages_edit.description=';
    for (const [locale, ...rules] of [
        ['',
            /budúcnosti.*publishStart .*milisekundách/,
            /bežnej úprave.*editorFields\.requestPublish=true.*bez ďalšieho potvrdenia.*zachovajte.*available/,
            /pracovnú verziu alebo zakazuje publikovanie.*výslovný súhlas/,
            /okamžite.*pracovnej verzii.*schvaľovaní.*plánovan/,
            /samotného obsahu obe polia vynechajte/,
            /zachovajte v editorFields\.groupCopyDetails všetky existujúce priečinky.*odstrániť iba používateľ/,
            /verejný web.*bez zmeny.*výslovný súhlas/],
        ['_cz',
            /budoucnosti.*publishStart .*milisekundách/,
            /běžné úpravě.*editorFields\.requestPublish=true.*bez dalšího potvrzení.*zachovejte.*available/,
            /pracovní verzi nebo zakazuje publikování.*výslovný souhlas/,
            /okamžitě.*pracovní verzi.*schvalování.*plánovan/,
            /samotného obsahu obě pole vynechte/,
            /zachovejte v editorFields\.groupCopyDetails všechny stávající složky.*odstranit pouze uživatel/,
            /veřejný web.*beze změny.*výslovný souhlas/],
        ['_en',
            /publishStart .*future.*milliseconds/,
            /routine edits.*editorFields\.requestPublish=true.*without asking for confirmation.*preserve available/,
            /requests a draft or asks not to publish.*explicit confirmation/,
            /immediately.*draft.*approval.*scheduled/,
            /Omit both fields for content-only edits/,
            /keep all existing folders in editorFields\.groupCopyDetails.*Only the user can remove linked copies/,
            /live site.*unchanged.*explicit confirmation/]
    ]) {
        const file = path.resolve(__dirname, '../../../main/webapp/WEB-INF/classes/text' + locale + '-webjet9.properties');
        const lines = fs.readFileSync(file, 'utf8').split('\n');
        const description = lines.find(line => line.startsWith(key))?.slice(key.length);
        assert.ok(description, file);
        assert.ok(lines.some(line => /^planned\.workCopyConflict=\S/.test(line)), file);
        assert.match(description, /editorFields\.requestPublish=true.*editorFields\.publishAfterStart=true.*publishStartDate.*editorFields\.publishAfterStart=false/, file);
        assert.match(description, /plannedPublishingEnabled=true.*publishAfterStart=true.*requestPublish=false.*HTTP 409/, file);
        // The tool preview only includes the first 160 characters.
        assert.match(description.slice(0, 160), /editorFields\.historyDisabled=true.*editorFields\.requestPublish=false.*HTTP 400/, file);
        assert.match(description, /editorFields\.attrs.*editorFields\.groupCopyDetails/, file);
        for (const rule of rules) assert.match(description, rule, file);
    }
});

test('updates retain local limits and undeclared settings but exclude usage counters and response-only fields', () => {
    const current = { ...metadata, id: 8, domainId: 1, model: 'local-model', active: false, tokenLimit: 100,
        useTokenLimits: true, notifEmail: 'admin@example.com', usedTokens: 72, notifLevel: 90, lastUpdate: 1,
        editorFields: { statusIcons: 'warning' }, userPromptLabel: 'old' };
    const row = catalogPayload('assistants', { ...metadata, active: true, userPromptLabel: '', instructions: 'new' }, current);
    assert.deepEqual(plain(row), { ...metadata, model: 'local-model', active: true, userPromptLabel: '', id: 8, domainId: 1,
        tokenLimit: 100, notifEmail: 'admin@example.com', useTokenLimits: true, instructions: 'new' });
});

test('new assistants submit unchecked booleans while retaining server defaults and explicit catalog settings', () => {
    const row = catalogPayload('assistants', { ...metadata, keepHtml: true, instructions: 'body' },
        { id: -1, active: true, useTemporal: null, useTokenLimits: false });
    assert.equal(row.active, true);
    assert.equal(row.keepHtml, true);
    assert.equal(row.useTemporal, false);
    assert.equal(row.useStreaming, false);
    assert.equal(row.userPromptEnabled, false);
    assert.equal(row.useTokenLimits, false);
});

for (const kind of ['skills', 'assistants']) {
    const isAssistant = kind === 'assistants';
    const local = { name: metadata.name, id: 42, instructions: 'Local instructions' };
    if (isAssistant) local.provider = metadata.provider;
    for (const [change, before, after] of [
        ['created', null, local],
        ['deleted', local, null],
        ['replaced', local, { ...local, id: 73 }],
        ['edited', local, { ...local, instructions: 'Revised local instructions' }]
    ]) {
        test(`${kind} import requires a reload if the local record was ${change} after preview`, async () => {
            let stored = before;
            const writes = [];
            const { AiCatalog } = load(async (url, options) => {
                if (url.startsWith('https:')) {
                    if (options.headers.Accept.includes('raw')) return response(isAssistant ? markdown() : 'Instructions');
                    return response([{ type: 'file', name: metadata.name + '.md' }]);
                }
                if (url.includes('/catalog-match?')) return response(stored ? [stored] : []);
                if (!options.method) return response(stored ?? {});
                const { action, data } = JSON.parse(options.body);
                writes.push(action);
                return response({ data: [{ ...data[stored?.id ?? -1], id: stored?.id ?? 99 }] });
            });
            const catalog = new AiCatalog(kind);
            const [entry] = await catalog.load();
            stored = after;
            await assert.rejects(() => catalog.save(entry), /recordChanged/);
            assert.deepEqual(writes, []);
            assert.match(entry.error, /recordChanged/);

            const [refreshed] = await catalog.load();
            const { saved } = await catalog.save(refreshed);
            assert.deepEqual(writes, [after ? 'edit' : 'create']);
            assert.equal(saved.id, after?.id ?? 99);
            assert.equal(saved.instructions, 'Instructions');
        });
    }

    test(`${kind} import detects instructions changed between the lookup and the final read`, async () => {
        let writes = 0;
        const { AiCatalog } = load(async (url, options) => {
            if (url.includes('/catalog-match?')) return response([local]);
            if (options.method === 'POST') writes++;
            return response({ ...local, instructions: 'Last-minute edit' });
        });
        const catalog = new AiCatalog(kind);
        const entry = { current: local, record: { ...metadata, instructions: 'From GitHub' } };
        await assert.rejects(() => catalog.save(entry), /recordChanged/);
        assert.equal(writes, 0);
    });

    test(`repeated ${kind} imports reload the current record and preserve its identity`, async () => {
        const record = isAssistant ? { ...metadata, model: 'new', instructions: '@skill(pagebuilder_1.0)' }
            : { name: 'Skill', instructions: 'body' };
        let stored = isAssistant ? { ...metadata, id: 9, name: 'Catalog AUTOTEST', tokenLimit: 123, model: 'old' } : null;
        const requests = [];
        const { AiCatalog } = load(async (url, options) => {
            requests.push(url.split('?')[0].split('/').at(-1));
            assert.equal(options.headers['X-CSRF-Token'], 'local-csrf');
            if (isAssistant && url.includes('/ai-skills/catalog-match?')) return response([{ name: 'PageBuilder_1.0' }]);
            if (url.includes('catalog-match?')) return response(stored ? [stored] : []);
            if (!options.method) {
                assert.ok(url.endsWith('/' + (stored?.id ?? -1)));
                return response(stored ?? { description: 'Server default' });
            }
            assert.ok(url.endsWith('/editor'));
            assert.equal(options.method, 'POST');
            const { action, data } = JSON.parse(options.body);
            assert.equal(action, stored ? 'edit' : 'create');
            stored = stored ? data[stored.id] : { ...data[-1], id: 9 };
            return response({ data: [stored] });
        });
        const catalog = new AiCatalog(kind);
        for (const action of [isAssistant ? 'edit' : 'create', 'edit']) {
            requests.length = 0;
            const reads = isAssistant ? ['catalog-match', 'catalog-match'] : ['catalog-match'];
            assert.equal((await catalog.save({ record, current: stored })).action, action);
            assert.deepEqual(requests, [...reads, action === 'create' ? '-1' : '9', 'editor']);
            assert.equal(stored.id, 9);
            assert.equal(stored.name, isAssistant ? 'Catalog AUTOTEST' : 'Skill');
            assert.equal(stored.instructions, record.instructions);
            if (isAssistant) {
                assert.equal(stored.model, 'new');
                assert.equal(stored.tokenLimit, 123);
            } else {
                assert.equal(stored.description, 'Server default');
                record.name = 'SKILL';
            }
        }
    });
}

test('GitHub requests use the configured branch, omit credentials, and ignore supplied download URLs', async () => {
    const calls = [];
    const { AiCatalog } = load(async (url, options) => {
        calls.push({ url, options });
        if (url.startsWith('https:')) {
            if (options.headers.Accept.includes('raw')) return url.includes('/Unavailable.md') ? response({}, 404) : response('Skill body');
            return response([{ type: 'file', name: 'Skill name.md', download_url: 'https://unrelated.invalid/file' },
                { type: 'file', name: 'Unavailable.md' }, { type: 'file', name: '.gitkeep' }, { type: 'dir', name: 'nested.md' }]);
        }
        return response([]);
    });
    const entries = await new AiCatalog('skills').load();
    assert.equal(entries.length, 2);
    assert.match(entries[1].error, /notPublished/);
    assert.equal(entries[0].record.instructions, 'Skill body');
    assert.equal(entries[0].record.name, 'Skill name');
    assert.equal(entries[0].current, null);
    for (const call of calls.filter(call => call.url.startsWith('https:'))) {
        const url = new URL(call.url);
        assert.equal(url.searchParams.get('ref'), 'release/stable');
        assert.ok(url.pathname.startsWith('/repos/example/catalog/contents/shared/skills'));
        assert.equal(call.options.credentials, 'omit');
        assert.equal(call.options.headers['X-CSRF-Token'], undefined);
        assert.equal(url.host, 'api.github.com');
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
