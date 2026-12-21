const test = require('node:test');
const assert = require('node:assert/strict');
const readAdminSource = require('./admin-source');
const vm = require('node:vm');

const sources = readAdminSource(
    'src/js/ai/ai-token-usage.js', 'src/js/ai/chat-history-api.js', 'src/js/ai/ai-stream.js',
    'src/js/ai/ai-tool-transport.js', 'src/js/ai/ai-rest-transport.js', 'src/js/ai/ai-response-parser.js',
    'npm_packages/webjetdatatables/ai/ai-execution-result.js', 'npm_packages/webjetdatatables/ai/ai-rest-executor.js',
    'src/js/ai/ai-chat-transport.js'
);

function loadTransport(fetch, notifications = []) {
    const context = vm.createContext({
        TextDecoder, AbortController, URLSearchParams, FormData, setTimeout, clearTimeout,
        fetch: (url, options) => url.startsWith('/admin/rest/ai/assistant/runtime/?assistantId=')
            ? Promise.resolve(Response.json({})) : fetch(url, options), console: { log() {}, warn() {} },
        window: { csrfToken: 'test-csrf', csrfError: 'Token expired', alert: text => notifications.push(text) },
        WJ: {
            translate: key => key,
            keepSessionShowLogoffMessage: () => notifications.push('Session expired'),
            keepSessionShowTokenMessage: text => notifications.push(text)
        }
    });
    return vm.runInContext(sources + '\n({ AiRestExecutor, AiChatTransport, requestAiText, runToolSteps, createdEntityLinks, chatAnswerHtml });', context);
}

const toolCall = (name, args = {}) => ({ toolCall: { name, arguments: args, write: name === 'save' } });
const done = { response: 'Done' };

const usage = (inputTokens, outputTokens) => ({ totalTokens: inputTokens + outputTokens, tokenBreakdown: { inputTokens, outputTokens } });

for (const persistentChat of [false, true]) {
    for (const withPlan of [false, true]) {
        test(`tool rounds preserve usage, progress and completed calls (saved=${persistentChat}, plan=${withPlan})`, async () => {
            const names = ['find', 'details', 'save'];
            const markers = ['1|Find page|Save', '1', '2'];
            const plans = [['in_progress', 'pending'], ['in_progress', 'pending'], ['completed', 'in_progress'], ['completed', 'completed']]
                .map(([find, save]) => ({ steps: [{ title: 'Find page', status: find }, { title: 'Save', status: save }] }));
            const tokens = persistentChat ? [[8, 2], [9, 3], [10, 3], [12, 4]] : [[8, 2], [1, 1], [1, 0], [2, 1]];
            const calls = [], messages = [], snapshots = [], activity = [], writes = [];
            const { AiChatTransport } = loadTransport((url, options) => {
                const body = JSON.parse(options.body);
                if (url.includes('/tools/')) {
                    assert.deepEqual(snapshots.at(-1), withPlan ? plans[calls.length] : undefined, 'Show progress before dispatch.');
                    calls.push([url, body]);
                    assert.equal(options.headers['X-WebJET-AI-Chat'], persistentChat ? 'thread/answer' : 'unsaved');
                    return Response.json({ data: [{ id: 42 }] });
                }
                messages.push(options.body);
                if (persistentChat && messages.length === 2) throw new TypeError('Connection lost');
                const round = body.toolResults.length;
                assert.deepEqual(body.toolResults.map(result => result.name), names.slice(0, round));
                body.toolResults.forEach((result, index) => assert.equal(result.progress, withPlan ? markers[index] : undefined));
                const decision = round === names.length ? done : toolCall(names[round], round === 2 ? { id: 42 } : {});
                if (withPlan && decision.toolCall) decision.toolCall.progress = markers[round];
                const context = persistentChat ? { threadId: 'thread', messageId: 'answer', revision: round + 1 } : { conversationId: 'turn' };
                return Response.json({ ...decision, ...context, ...usage(...tokens[round]), plan: withPlan ? plans[round] : undefined });
            });
            const answer = await new AiChatTransport().execute({ assistantId: 7, toolsEnabled: true },
                { persistentChat, requestId: 'request', userPrompt: 'Update the page' }, {
                    onPlan: plan => snapshots.push(plan), onToolActivity: name => activity.push(name), onWrite: status => writes.push(status)
                });
            assert.equal(answer.success, true, answer.errorText);
            assert.equal(answer.response, done.response);
            assert.equal(answer.totalTokens, 16);
            assert.deepEqual([answer.tokenBreakdown.inputTokens, answer.tokenBreakdown.outputTokens], [12, 4]);
            assert.deepEqual(calls, names.map(name => ['/admin/rest/ai/tools/' + name + '/call', name === 'save' ? { id: 42 } : {}]));
            assert.deepEqual(snapshots, withPlan ? plans : []);
            assert.deepEqual(activity, ['find', null, 'details', null, 'save', null]);
            assert.equal(writes.at(-1), 'save — HTTP 200 (ID 42)');
            assert.equal(messages.length, persistentChat ? 5 : 4);
            if (persistentChat) assert.equal(messages[2], messages[1], 'A lost response must replay the same model request.');
        });
    }
}

test('any tool can link created records without adding navigation to the next model request', async () => {
    const folder = { id: 42, href: '/admin/v9/webpages/web-pages-list/?groupid=42' };
    const custom = { id: 'item-17', href: '/apps/example/admin/items/?id=item-17' };
    const responses = [[folder], [custom]];
    const { runToolSteps, createdEntityLinks } = loadTransport(() => {
        const links = responses.shift();
        return Response.json(links[0] === folder ? { groupId: folder.id } : { id: custom.id }, {
            status: 201, headers: { 'X-WebJET-AI-Created-Entities': JSON.stringify(links) }
        });
    });
    const updates = [];
    await assert.rejects(runToolSteps(7, observations => {
        for (const result of observations) {
            assert.equal(result.createdEntities, undefined);
            assert.deepEqual(Object.keys(result.result), [result.name === 'groups_add' ? 'groupId' : 'id']);
        }
        if (observations.length === 2) throw new Error('Final answer interrupted');
        return { toolCall: { name: observations.length ? 'custom_publish' : 'groups_add', write: true, arguments: {} } };
    }, undefined, (status, mayHaveSaved, outcomes) => {
        assert.ok(mayHaveSaved);
        updates.push(JSON.parse(JSON.stringify(outcomes.map(createdEntityLinks))));
    }), /Final answer interrupted/);
    assert.deepEqual(updates, [[[]], [[folder]], [[folder], []], [[folder], [custom]]]);
});

test('missing or malformed navigation leaves the write outcome intact and failed writes never produce links', async () => {
    const link = { id: 42, href: '/apps/example/admin/?id=42' };
    const header = JSON.stringify([link]);
    for (const [status, body, value] of [
        [201, { id: 42, href: link.href, createdEntities: [link] }, null],
        [201, { id: 42 }, '{'],
        [201, { id: 42 }, '{}'],
        [500, { id: 42 }, header],
        [200, { id: 42, result: false }, header],
        [200, { fieldErrors: [{ name: 'title' }] }, header]
    ]) {
        const { runToolSteps, createdEntityLinks } = loadTransport(() =>
            Response.json(body, { status, headers: value ? { 'X-WebJET-AI-Created-Entities': value } : {} }));
        let last;
        await runToolSteps(7, results => results.length ? { ...done } : { toolCall: { name: 'custom_add', write: true, arguments: {} } },
            undefined, (summary, mayHaveSaved, outcomes) => { last = outcomes[0]; });
        assert.equal(last.status, status);
        assert.equal(createdEntityLinks(last).length, 0);
        if (status === 201) assert.equal(last.uncertain || last.rejected, false);
    }
});

test('live and saved results admit only local links with an entity identifier', () => {
    const { createdEntityLinks } = loadTransport();
    const href = '/apps/example/admin/?id=42';
    const valid = { id: 42, href };
    const invalid = [null, { href }, { id: -1, href }, { id: '', href },
        ...['//other.test', 'https://other.test', 'javascript:void(0)', '/\\other.test', '/\t/other.test'].map(href => ({ id: 42, href }))];
    const outcome = { status: 201, createdEntities: [...invalid, valid] };
    assert.deepEqual(Array.from(createdEntityLinks(outcome)), [valid]);
    assert.equal(createdEntityLinks({ ...outcome, uncertain: true }).length, 0);
    assert.equal(createdEntityLinks({ ...outcome, rejected: true }).length, 0);
});

test('a second write stops on a duplicate call, invalid arguments or a partially applied first write', async t => {
    for (const [status, body, args, message, retryable] of [
        [200, { id: 42 }, {}, /limit/, false],
        [400, { error: 'Invalid' }, {}, /limit/, true],
        [200, { id: 42 }, [], /invalidStep/, false],
        [200, { result: false, data: [{ id: 42 }] }, { id: 43 }, /unverified/, false],
        [400, { id: 42 }, { id: 43 }, /unverified/, false]
    ]) {
        const fetch = t.mock.fn(() => Response.json(body, { status }));
        const steps = [toolCall('save'), toolCall('save', args)];
        steps.forEach((step, index) => { step.toolCall.progress = String(index + 1); });
        await assert.rejects(loadTransport(fetch).runToolSteps(7, () => steps.shift()), { message, retryable });
        assert.equal(fetch.mock.callCount(), 1);
    }
});

test('a failed Editor batch blocks a corrected retry unless rejected before writing', async t => {
    const batch = title => toolCall('save', { body: { action: 'create', data: { 1: { title: 'First' }, 2: { title } } } });
    for (const response of [Response.json({ error: 'Invalid second row' }, { status: 400 }),
        new Response(null, { status: 400 }), Response.json({ result: false }), Response.json({ fieldErrors: [{ name: 'title' }] })]) {
        const fetch = t.mock.fn(() => response);
        const steps = [batch(''), batch('Second'), { ...done }];
        await assert.rejects(loadTransport(fetch).runToolSteps(7, () => steps.shift()), { message: /uncertain/, retryable: false });
        assert.equal(fetch.mock.callCount(), 1);
    }

    const invalid = new Response('Missing title', { status: 400, headers: { 'X-WebJET-AI-Tool-Response': 'invalid-arguments' } });
    const responses = [invalid, Response.json({ data: [{ id: 1 }, { id: 2 }] })];
    const steps = [batch(''), batch('Second'), { ...done }];
    await loadTransport(() => responses.shift()).runToolSteps(7, () => steps.shift());
    assert.equal(responses.length, 0);
});

test('a failed multi-page action blocks further writes unless rejected before processing any ID', async t => {
    const action = ids => ({ toolCall: { name: 'webpages_action', write: true,
        arguments: { action: 'addPerexGroup', 'ids[]': ids, customData: 30 } } });
    for (const response of [Response.json({ error: 'Second page unavailable' }, { status: 404 }),
        Response.json({ error: 'Invalid group' }, { status: 400 }), Response.json({ fieldErrors: [{ name: 'title' }] })]) {
        const fetch = t.mock.fn(() => response);
        const steps = [action([101, 102]), action([101]), { ...done }];
        await assert.rejects(loadTransport(fetch).runToolSteps(7, () => steps.shift()), { message: /uncertain/, retryable: false });
        assert.equal(fetch.mock.callCount(), 1);
    }

    for (const ids of [[101], [101, 102]]) {
        const headers = ids.length > 1 ? { 'X-WebJET-AI-Tool-Response': 'invalid-arguments' } : {};
        const responses = [Response.json({ error: 'Invalid input' }, { status: 400, headers }), Response.json({ result: true })];
        const steps = [action(ids), action([103, 104]), { ...done }];
        const result = await loadTransport(() => responses.shift()).runToolSteps(7, () => steps.shift());
        assert.equal(result.toolUncertain, false);
        assert.equal(responses.length, 0);
    }
});

function folderBatch(secondDocId) {
    const folder = (name, docId) => ({
        groupName: name, navbarName: name, editorFields: {
            parentGroupDetails: { groupId: 0, groupName: 'Root', navbarName: 'Root' },
            defaultDocDetails: { docId, title: 'Home', navbar: 'Home' }, useDefaultLogonPage: true
        }
    });
    const body = { action: 'edit', data: { 10: folder('News', 1), 20: folder('Sports', secondDocId) } };
    return { toolCall: { name: 'groups_handle_editor', write: true, arguments: { body } } };
}

test('a corrected folder batch can run only after a confirmed rejection before saving', async () => {
    const error = 'data.20.editorFields.defaultDocDetails.docId is required.';
    for (const type of ['invalid-arguments', 'json']) {
        const responses = [
            Response.json({ error }, { status: 400, headers: { 'X-WebJET-AI-Tool-Response': type } }),
            Response.json({ data: [{ groupId: 10 }, { groupId: 20 }] })
        ];
        const steps = [folderBatch(), folderBatch(2), { ...done }];
        const { runToolSteps } = loadTransport(() => responses.shift());
        let first;
        const result = runToolSteps(7, observations => {
            if (observations.length === 1) assert.equal(observations[0].result.error, error);
            return steps.shift();
        }, undefined, (status, mayHaveSaved, outcomes) => {
            if (outcomes.length === 1 && outcomes[0].status === 400) first = outcomes[0];
        });
        if (type === 'invalid-arguments') {
            assert.equal((await result).toolUncertain, false);
            assert.equal(responses.length, 0);
        } else {
            await assert.rejects(result, { message: /uncertain/, retryable: false });
            assert.equal(responses.length, 1);
        }
        assert.equal(first.rejected, true);
        assert.equal(first.uncertain, type !== 'invalid-arguments');
    }
});

test('a successful deletion request passes approval notices to the next model step', async () => {
    for (const name of ['webpages_delete', 'groups_delete']) {
        const notice = { type: 'info', title: 'Approval', text: 'Deletion request sent for approval' };
        const { runToolSteps } = loadTransport(() => Response.json({ result: true, notify: [notice] }));
        const answer = await runToolSteps(7, observations => {
            if (!observations.length) return { toolCall: { name, write: true, arguments: { id: 42, body: {} } } };
            const body = observations[0].result;
            assert.equal(body.result, true);
            assert.equal(body.notify[0].type, 'info');
            assert.equal(body.notify[0].text, notice.text);
            return { ...done };
        });
        assert.equal(answer.toolProblem, false);
        assert.equal(answer.toolUncertain, false);
    }
});

test('direct folder writes report groupId while page writes report their own ID', async () => {
    for (const [name, status, body] of [
        ['groups_add', 201, { groupId: 42 }],
        ['groups_edit', 200, { groupId: 42 }],
        ['webpages_add', 201, { id: 42, groupId: 9 }]
    ]) {
        const { runToolSteps } = loadTransport(() => Response.json(body, { status }));
        const steps = [{ toolCall: { name, write: true, arguments: {} } }, { ...done }];
        const result = await runToolSteps(7, () => steps.shift());
        assert.equal(result.toolStatus, name + ' — HTTP ' + status + ' (ID 42)');
    }
});

test('a successful folder batch over 32 KiB keeps both IDs and allows the next write', async () => {
    const data = [10, 20].map(groupId => ({ groupId, htmlHead: 'ž'.repeat(9 * 1024) }));
    const responses = [Response.json({ data }), Response.json({ id: 42 })];
    const { runToolSteps } = loadTransport(() => responses.shift());
    const result = await runToolSteps(7, observations => {
        if (!observations.length) return folderBatch(2);
        if (observations.length === 1) {
            assert.equal(observations[0].uncertain, false);
            assert.equal(observations[0].result.data[1].groupId, 20);
            return toolCall('save', { groupId: observations[0].result.data[1].groupId });
        }
        return { ...done };
    });
    assert.equal(result.toolProblem, false);
    assert.equal(result.toolStatus, 'groups_handle_editor — HTTP 200 (ID 10, 20)\nsave — HTTP 200 (ID 42)');
    assert.equal(responses.length, 0);
});

test('generation errors and cancellation stop before dispatch', async () => {
    const { runToolSteps } = loadTransport(() => assert.fail('Unexpected dispatch'));
    const stop = new AbortController();
    const error = new Error('Session lost');
    await assert.rejects(runToolSteps(7, () => { throw error; }), error);
    await assert.rejects(runToolSteps(7, () => { stop.abort(error); return toolCall('save'); }, stop.signal), error);
});

test('a rejected saved-write claim leaves the outcome to the delivery that claimed it', async t => {
    const { runToolSteps } = loadTransport(() => new Response(null, {
        status: 404, headers: { 'X-WebJET-AI-Tool-Response': 'write-claim-rejected' }
    }));
    const next = t.mock.fn(() => toolCall('save'));
    await assert.rejects(runToolSteps(7, next), { message: /uncertain/, retryable: false });
    assert.equal(next.mock.callCount(), 1);
});

// Return the exact observation that the next model turn receives.
function runSingleTool(name, response, write) {
    const { runToolSteps } = loadTransport(() => response);
    return runToolSteps(7, ([observation]) => observation ? { observation } : { toolCall: { name, arguments: {}, write } });
}

test('tool calls distinguish declared empty results from unreadable JSON', async () => {
    for (const [type, body, expected] of [['empty', null, null], ['empty', '', null], ['text', null, ''], ['text', '', ''],
        ['json', null, /empty/i], ['json', '', /empty/i], ['json', 'bad JSON', /.+/]]) {
        const response = new Response(body, { headers: { 'Content-Type': 'application/json', 'X-WebJET-AI-Tool-Response': type } });
        const write = type !== 'json';
        const { observation, toolStatus } = await runSingleTool(write ? 'save' : 'find', response, write);
        assert.equal(observation.status, 200);
        assert.equal(observation.uncertain, false);
        if (type === 'json') assert.match(observation.result.error, expected);
        else assert.equal(observation.result, expected);
        if (write) assert.equal(toolStatus, 'save — HTTP 200');
    }
});

test('a title edit passes large HTML and the approval outcome to the next model step', async () => {
    const page = { id: 42, title: 'Old', data: '<p>' + 'ž'.repeat(200_000) + '</p>', editorFields: { groupDetails: { groupId: 7 } } };
    const notice = { type: 'info', text: 'Sent to Alex for approval', buttons: [] };
    const { runToolSteps } = loadTransport((url, options) => {
        if (url.endsWith('/webpages_get_one/call')) return Response.json(page);
        assert.ok(url.endsWith('/webpages_edit/call'));
        const { body } = JSON.parse(options.body);
        assert.deepEqual(body, { ...page, title: 'New' });
        return Response.json({ ...body, publicationStatus: 'AWAITING_APPROVAL', historyAwaitingApprove: true,
            editorFields: { ...body.editorFields, notify: [notice] } });
    });
    const answer = await runToolSteps(7, observations => {
        if (observations.length === 0) return toolCall('webpages_get_one', { id: page.id });
        const { result } = observations.at(-1);
        assert.ok(result.data === page.data, 'The tool must return the complete HTML.');
        if (observations.length === 1) {
            return { toolCall: { name: 'webpages_edit', arguments: { id: page.id, body: { ...result, title: 'New' } }, write: true } };
        }
        assert.equal(result.title, 'New');
        assert.equal(result.publicationStatus, 'AWAITING_APPROVAL');
        assert.equal(result.historyAwaitingApprove, true);
        assert.equal(result.editorFields.notify[0].text, notice.text);
        return { ...done };
    });
    assert.equal(answer.toolProblem, false);
});

for (const [name, limitKiB] of [
    ['webpages_get_one', 512], ['webpages_edit', 512], ['groups_handle_editor', 512],
    ['groups_get_all', 512], ['page_builder_library_prepare', 512], ['page_builder_library_describe', 512],
    ['webpages_get_all', 32], ['webpages_find_by_columns', 32], ['groups_get_one', 32],
    ['ai_tools_preview', 1024], ['ai_tools_details', 1024], ['ai_tools_load_skill', 1024],
    ['ai_skill_preview', 1024], ['ai_skill_get_by_name', 1024]
]) {
    test(name + ' accepts responses up to ' + limitKiB + ' KiB in UTF-8', async () => {
        const limit = limitKiB * 1024;
        const data = 'ž' + 'x'.repeat(limit - Buffer.byteLength(JSON.stringify({ data: 'ž' })));
        for (const extra of ['', 'x']) {
            const write = name === 'webpages_edit' || name === 'groups_handle_editor';
            const { observation } = await runSingleTool(name, Response.json({ data: data + extra }), write);
            if (extra) assert.equal(observation.result.error, 'Endpoint response exceeded ' + limitKiB + ' KiB.');
            else assert.ok(observation.result.data === data);
            assert.equal(observation.uncertain, write && extra.length > 0);
        }
    });
}

function delta(text) {
    return JSON.stringify({ type: 'delta', text }) + '\n';
}

function result(payload) {
    return JSON.stringify({ type: 'result', result: payload }) + '\n';
}

for (const [persistentChat, streaming] of [[true, true], [true, false], [false, false], [false, true]]) {
    test(`chat uploads preserve context, CSRF and multipart data (saved=${persistentChat}, streaming=${streaming})`, async () => {
        let request;
        const file = new File(['Private attachment'], 'notes.txt', { type: 'text/plain' });
        const payload = { response: 'Answer', totalTokens: 7, tokenBreakdown: { inputTokens: 4, outputTokens: 3 }, conversationId: 'next-turn' };
        const accept = streaming ? 'application/x-ndjson' : 'application/json';
        const input = persistentChat ? { requestId: 'request', inputValue: '<p>Existing page</p>', inputIsSelectedTextInEditor: true,
            context: { entityType: '/admin/rest/web-pages', entityId: '42', fieldName: 'data' } } : {
            inputValue: '<p>Existing page</p>', inputIsSelectedTextInEditor: true, inputValueType: 'text', outputValueType: 'text', conversationId: 'previous-turn'
        };
        const { AiChatTransport } = loadTransport(async (url, options) => {
            request = { url, ...options };
            return new Response(streaming ? delta('Answer') + result(payload) : JSON.stringify(payload),
                { headers: { 'Content-Type': accept } });
        });
        const response = await new AiChatTransport().execute({ assistantId: 7, useStreaming: streaming }, {
            ...input, persistentChat, userPrompt: 'Read this file', files: [file]
        });
        assert.equal(response.success, true);
        assert.equal(response.response, 'Answer');
        assert.equal(response.conversationId, 'next-turn');
        assert.equal(response.tokenBreakdown.inputTokens, 4);
        assert.equal(response.tokenBreakdown.outputTokens, 3);
        assert.equal(request.url, persistentChat ? '/admin/rest/ai/chat/messages'
            : `/admin/rest/ai/assistant/${streaming ? 'response-stream' : 'response'}/`);
        assert.equal(request.headers['X-CSRF-Token'], 'test-csrf');
        assert.equal(request.headers.Accept, accept);
        assert.equal(request.headers['Content-Type'], undefined, 'The browser must supply the multipart boundary.');
        const { timestamp, persistentChat: ignored, ...message } = JSON.parse(request.body.get('message'));
        assert.deepEqual(message, { ...input, assistantId: 7, userPrompt: 'Read this file' });
        if (!persistentChat) assert.ok(Number.isInteger(timestamp));
        assert.equal(await request.body.get('files').text(), 'Private attachment');
        assert.equal(request.body.get('files').name, 'notes.txt');
    });
}

/** Exercises the real executor, substituting only the HTTP response and editor. */
async function execute(chunks, streaming = true) {
    const updates = [];
    let request;
    const response = new Response(new ReadableStream({
        pull(controller) {
            if (chunks.length > 0) controller.enqueue(chunks.shift());
            else controller.close();
        }
    }), { headers: { 'Content-Type': streaming ? 'application/x-ndjson' : 'application/json' } });
    const { AiRestExecutor } = loadTransport(async (url, options) => { request = { url, ...options }; return response; });
    const executor = new AiRestExecutor(null, null);
    const execution = await executor.execute({ assistantId: 7, useStreaming: streaming, to: 'data' }, {},
        (text, final) => updates.push({ text, final }));
    assert.equal(executor.curentAssistantId, null);
    assert.equal(executor.curentTimestamp, null);
    return { execution, updates, request };
}

test('split streaming text preserves Unicode, editor formatting and token usage', async () => {
    const wire = delta('```html\n<body><p>Ahoj 🌍</p></body>\n```\nVysvetlenie úprav.')
        + result({ totalTokens: 42, error: null });
    const { execution, updates, request } = await execute([...Buffer.from(wire)].map(byte => Uint8Array.of(byte)));
    assert.equal(execution.success, true);
    assert.equal(execution.totalTokens, 42);
    assert.equal(execution.explanatoryText, 'Vysvetlenie úprav.');
    assert.deepEqual(updates.at(-1), { text: '<p>Ahoj 🌍</p>', final: true });
    assert.equal(request.headers.Accept, 'application/x-ndjson');
});

test('an incomplete stream keeps partial text but never finalizes the edit', async () => {
    const { execution, updates } = await execute([Buffer.from(delta('Partial text'))]);
    assert.equal(execution.success, false);
    assert.match(execution.errorText, /Incomplete AI response stream/);
    assert.deepEqual(updates, [{ text: 'Partial text', final: false }]);
});

test('rejected local generation preserves the editor value and never reports success', async () => {
    const payload = { response: null, error: 'The local model did not return usable text.',
        errorCategory: 'UNKNOWN', totalTokens: 0 };
    const { execution, updates } = await execute([Buffer.from(JSON.stringify(payload))], false);
    assert.equal(execution.success, false);
    assert.equal(execution.errorText, payload.error);
    assert.deepEqual(updates, [], 'An error response must not replace the editor content.');
});

test('shared requests keep raw chat text while ordinary JSON generation formats the editor', async () => {
    const text = '```html\n<body><p>Hello</p></body>\n```\nExplanation of changes.';
    const payload = { response: text, totalTokens: 42, conversationId: 'next-turn', error: null };
    const { execution, updates, request } = await execute([Buffer.from(JSON.stringify(payload))], false);
    assert.equal(execution.success, true);
    assert.equal(execution.explanatoryText, 'Explanation of changes.');
    assert.deepEqual(updates, [{ text: '<p>Hello</p>', final: true }]);
    assert.equal(request.url, '/admin/rest/ai/assistant/response/');
    assert.equal(request.headers.Accept, 'application/json');
    assert.equal(request.headers['X-CSRF-Token'], 'test-csrf');

    let sent;
    const { AiChatTransport } = loadTransport(async (url, options) => {
        sent = JSON.parse(options.body);
        return new Response(JSON.stringify(payload), { headers: { 'Content-Type': 'application/json' } });
    });
    const chat = await new AiChatTransport().execute({ assistantId: 7 }, { conversationId: 'previous-turn' });
    assert.equal(chat.success, true);
    assert.equal(chat.response, text);
    assert.equal(chat.conversationId, 'next-turn');
    assert.equal(sent.conversationId, 'previous-turn');
});

test('a positional insertion preserves Markdown examples inside the complete page', () => {
    const { chatAnswerHtml } = loadTransport();
    const page = '<section><h2>New</h2></section>\n<section><pre>```html\nExample\n```\n</pre></section>';
    assert.equal(chatAnswerHtml(['````html', page, '````', 'Use Replace content.'].join('\n')), page);
    assert.equal(chatAnswerHtml(page), page, 'The same raw fragment is used for preview');
});

test('streaming failures preserve structured errors and partial chat text', async () => {
    const payload = { error: 'Start a new conversation', totalTokens: 0,
        errorCategory: 'INVALID_CONTINUATION', providerStatusCode: 400, retryable: false };
    const { AiChatTransport } = loadTransport(async () => new Response(delta('Partial text') + result(payload),
        { headers: { 'Content-Type': 'application/x-ndjson' } }));
    const chat = await new AiChatTransport().execute({ assistantId: 7, useStreaming: true }, {});
    assert.equal(chat.success, false);
    assert.equal(chat.response, 'Partial text');
    assert.equal(chat.errorText, payload.error);
    assert.equal(chat.errorCategory, payload.errorCategory);
    assert.equal(chat.providerStatusCode, 400);
    assert.equal(chat.retryable, false);
});

test('HTTP authentication failures preserve session and CSRF notifications', async () => {
    for (const [status, notice] of [[401, 'Session expired'], [403, 'Token expired']]) {
        const notifications = [];
        const { requestAiText } = loadTransport(async () => new Response('Access denied', { status }), notifications);
        await assert.rejects(requestAiText({}), new RegExp(`HTTP ${status}`));
        assert.deepEqual(notifications, [notice]);
    }
});

test('chat cancellation aborts the shared fetch and stops the same server task', async () => {
    const requests = [];
    const dispatched = Promise.withResolvers();
    const { AiChatTransport } = loadTransport((url, options) => {
        dispatched.resolve();
        requests.push({ url, ...options });
        if (options.method === 'GET') return Promise.resolve(new Response());
        return new Promise((resolve, reject) => options.signal.addEventListener('abort',
            () => reject(new Error('Aborted')), { once: true }));
    });
    const transport = new AiChatTransport();
    const lookup = transport.execute({ assistantId: 7 }, {});
    transport.cancel();
    assert.equal((await lookup).stopped, true);
    assert.deepEqual(requests, [], 'Cancelling runtime lookup has no server task to stop.');

    const pending = transport.execute({ assistantId: 7 }, {});
    await dispatched.promise;
    const data = JSON.parse(requests[0].body);
    transport.cancel();
    const chat = await pending;
    assert.equal(chat.stopped, true);
    assert.equal(chat.success, false);
    assert.equal(requests[0].signal.aborted, true);
    assert.equal(requests[1].url, `/admin/rest/ai/assistant/stop-assistant/?assistantId=7&timestamp=${data.timestamp}`);
    assert.equal(requests[1].headers['X-CSRF-Token'], 'test-csrf');
    assert.equal(transport.request, null);
});

for (const response of [
    { status: 504, statusText: 'Gateway Timeout' },
    { status: 403, statusText: '', responseJSON: { error: 'Image generation is not allowed' } },
    { status: 0, statusText: '' }
]) {
    test(`Image HTTP failure (${response.status}) returns an error and releases the active request`, async t => {
        const { JSDOM } = require('jsdom');
        const window = new JSDOM('').window;
        t.after(() => window.close());
        const $ = require('jquery')(window);
        $.ajax = () => {
            const request = $.Deferred();
            queueMicrotask(() => request.reject(response, 'error', response.statusText));
            return request.promise();
        };
        const context = vm.createContext({ $, WJ: { translate: key => key } });
        const Executor = vm.runInContext(sources + '\nAiRestExecutor;', context);
        const executor = new Executor(null, { aiUserInterface: {
            renderImageSelection() { assert.fail('A failed request must not show image selection'); }
        } });
        const execution = await executor.executeImageAction({ assistantId: 7 }, {}, null);
        assert.equal(execution.success, false);
        assert.equal(execution.errorText, response.responseJSON?.error || response.statusText || 'HTTP ' + response.status);
        assert.equal(executor.curentAssistantId, null);
        assert.equal(executor.curentTimestamp, null);
    });
}

test('A successful image response keeps the image picker and clears the active request', async () => {
    const selections = [];
    const context = vm.createContext({
        $: { ajax: async () => ({ tempFiles: ['/autotest.png'], generatedFileName: 'autotest.png', totalTokens: 12 }) },
        WJ: { translate: key => key }
    });
    const Executor = vm.runInContext(sources + '\nAiRestExecutor;', context);
    const executor = new Executor(null, { aiUserInterface: { renderImageSelection: (...args) => selections.push(args) } });
    const execution = await executor.executeImageAction({ assistantId: 7, to: 'image' }, {}, null);
    assert.equal(execution.errorText, null);
    assert.equal(execution.totalTokens, 12);
    assert.equal(execution.success, false, 'The image picker replaces the generic success dialog');
    assert.equal(selections.length, 1);
    assert.equal(executor.curentAssistantId, null);
    assert.equal(executor.curentTimestamp, null);
});
