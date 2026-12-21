const maxCalls = 12;
const maxResultBytes = 32 * 1024;
// Keep response limits in sync with AiToolProtocol.fitsCall on the server.
const maxEditorBytes = 512 * 1024;
const maxCatalogBytes = 1024 * 1024;
const toolResultLimits = new Map([
    ['webpages_get_one', maxEditorBytes],
    ['webpages_edit', maxEditorBytes],
    ['groups_get_all', maxEditorBytes],
    ['groups_handle_editor', maxEditorBytes],
    ['page_builder_library_prepare', maxEditorBytes],
    ['page_builder_library_describe', maxEditorBytes],
    ['ai_tools_preview', maxCatalogBytes],
    ['ai_tools_details', maxCatalogBytes],
    ['ai_tools_load_skill', maxCatalogBytes],
    ['ai_skill_preview', maxCatalogBytes],
    ['ai_skill_get_by_name', maxCatalogBytes]
]);
const toolName = /^[A-Za-z0-9_-]{1,64}$/;

function canonicalArguments(value) {
    if (Array.isArray(value)) return value.map(canonicalArguments);
    if (value && typeof value === 'object') {
        return Object.fromEntries(Object.keys(value).sort().map(key => [key, canonicalArguments(value[key])]));
    }
    return value;
}

function isEditorBatch(body) {
    return ['create', 'edit', 'remove'].includes(body?.action) && body.data != null &&
        typeof body.data === 'object' && !Array.isArray(body.data) && Object.keys(body.data).length > 1;
}

function isRecovery(call) {
    const action = call.arguments.action;
    return (call.name === 'webpages_action' && action === 'recoverDoc') ||
        (call.name === 'groups_action' && action === 'recoverGroup');
}

// A legacy warning or an incomplete batch cannot confirm which records changed.
function completeRecovery(ids, result) {
    if (!Array.isArray(ids) || !ids.length || !Array.isArray(result?.recoveredIds) || !Array.isArray(result.failedIds)) return false;
    const remaining = new Set(ids);
    const matched = id => Number.isSafeInteger(id) && id > 0 && remaining.delete(id);
    return result.recoveredIds.every(matched) && result.failedIds.every(matched) && remaining.size === 0;
}

function emptyToolResult(response, responseType) {
    if (response.ok && responseType === 'empty') return null;
    if (response.ok && responseType === 'text') return '';
    throw new Error('Endpoint returned an empty response body.');
}

async function readToolResult(response, name, responseType) {
    if (response.status === 204 || response.status === 205) return null;
    if (!response.body) return emptyToolResult(response, responseType);
    const limit = toolResultLimits.get(name) ?? maxResultBytes;
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let size = 0;
    let text = '';
    while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        size += value.length;
        if (size > limit) {
            await reader.cancel();
            throw new Error('Endpoint response exceeded ' + (limit / 1024) + ' KiB.');
        }
        text += decoder.decode(value, { stream: true });
    }
    text += decoder.decode();
    if (!text) return emptyToolResult(response, responseType);
    const type = response.headers.get('Content-Type')?.split(';')[0].trim().toLowerCase() || '';
    if (type === 'application/json' || type.endsWith('+json')) return JSON.parse(text);
    if (type.startsWith('text/') && type !== 'text/html') return text;
    throw new Error('Unsupported endpoint response type.');
}

/** Calls the registered mapping once with the same session and CSRF token as the admin UI. */
async function callEndpoint(assistantId, call, signal) {
    const observation = { name: call.name, arguments: call.arguments, status: 0, result: null, uncertain: false };
    let entitiesHeader;
    let invalidArguments = false;
    if (typeof call.progress === 'string') observation.progress = call.progress;
    const delivery = new AbortController();
    const abort = () => delivery.abort();
    if (signal?.aborted) throw signal.reason;
    signal?.addEventListener('abort', abort, { once: true });
    const timer = setTimeout(abort, 60000);
    try {
        const response = await fetch('/admin/rest/ai/tools/' + call.name + '/call', {
            method: 'POST', signal: delivery.signal, credentials: 'same-origin', redirect: 'error', cache: 'no-store',
            headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': window.csrfToken, 'X-WebJET-AI-Assistant': String(assistantId),
                'X-WebJET-AI-Chat': call.chat ?? 'unsaved' },
            body: JSON.stringify(call.arguments)
        });
        observation.status = response.status;
        const responseType = response.headers.get('X-WebJET-AI-Tool-Response');
        // Another delivery or Stop owns this saved write. Its result must not be replaced by this rejection.
        if (response.status === 404 && responseType === 'write-claim-rejected') return null;
        // The server marks argument errors only when validation failed before any write.
        invalidArguments = response.status === 400 && responseType === 'invalid-arguments';
        observation.result = await readToolResult(response, call.name, responseType);
        entitiesHeader = response.headers.get('X-WebJET-AI-Created-Entities');
        if (invalidArguments && typeof observation.result === 'string') {
            observation.result = { error: observation.result };
        }
        const body = observation.result;
        const fieldErrors = Array.isArray(body?.fieldErrors) && body.fieldErrors.length > 0;
        const errorNotice = Array.isArray(body?.notify) && body.notify.some(note => note?.type === 'error');
        const missingBody = body == null && responseType !== 'empty' && ![204, 205].includes(response.status);
        const mayHaveSaved = !fieldErrors && (Boolean(body?.error) || errorNotice || missingBody);
        observation.uncertain = call.write !== false && (response.status >= 500 || (response.ok && mayHaveSaved));
    } catch (error) {
        observation.result = { error: error.message || String(error) };
        observation.uncertain = call.write !== false && (observation.status === 0 || observation.status < 400 || observation.status >= 500);
    } finally {
        clearTimeout(timer);
        signal?.removeEventListener('abort', abort);
    }
    // Editor batches and actions process rows individually. Even a 4xx can omit IDs already saved.
    const ids = call.arguments['ids[]'];
    if (call.write !== false && isRecovery(call) && !rejected(observation, call)) {
        const { name, status, result } = observation;
        if (completeRecovery(ids, result)) {
            const outcome = { name, status, uncertain: false, ids: result.recoveredIds, failedIds: result.failedIds,
                rejected: result.failedIds.length > 0 };
            return { observation, outcome };
        }
        observation.uncertain = true;
    }
    const isBatch = isEditorBatch(call.arguments.body) || (Array.isArray(ids) && ids.length > 1);
    if (call.write !== false && !invalidArguments && isBatch && rejected(observation, call)) {
        observation.uncertain = true;
    }
    return { observation, outcome: call.write !== false ? writeOutcome(observation, call, entitiesHeader) : null };
}

function rejected(observation, call) {
    const { status, result } = observation;
    return status < 200 || status >= 300 || Boolean(result?.error) || Boolean(result?.fieldErrors?.length) ||
        (call.rowReorder && result === false) || result?.result === false ||
        (Array.isArray(result?.notify) && result.notify.some(note => note?.type === 'error'));
}

export function formatWriteOutcome({ name, status, uncertain, rejected, ids = [], failedIds }) {
    const prefix = name ? name + ' — ' : '';
    const records = ids.length ? ' (ID ' + ids.join(', ') + ')' : '';
    if (uncertain) return prefix + WJ.translate('components.ai.tools.uncertain.js') + records;
    if (Array.isArray(failedIds)) {
        const parts = [];
        if (ids.length) parts.push(WJ.translate('editor.recover.restoredIds.js', ids.join(', ')));
        if (failedIds.length) parts.push(WJ.translate('editor.recover.failedIds.js', failedIds.join(', ')));
        return prefix + parts.join(' · ');
    }
    return prefix + 'HTTP ' + status + records +
        (rejected ? ' · ' + WJ.translate('components.ai.tools.unverified.js') : '');
}

function validCall(call) {
    return typeof call.name === 'string' && toolName.test(call.name) && call.arguments != null &&
        typeof call.arguments === 'object' && !Array.isArray(call.arguments);
}

/** Selects confirmed, site-relative navigation supplied by the tool endpoint or saved chat service. */
export function createdEntityLinks(outcome) {
    if (outcome.uncertain || outcome.rejected || !(outcome.status >= 200 && outcome.status < 300)
            || !Array.isArray(outcome.createdEntities)) return [];
    return outcome.createdEntities.filter(entity => {
        const id = entity?.id;
        const href = entity?.href;
        return ((Number.isSafeInteger(id) && id > 0) || (typeof id === 'string' && id.trim().length > 0))
            && typeof href === 'string' && href.startsWith('/') && !href.startsWith('//')
            && !/[\\\x00-\x1f\x7f]/.test(href);
    });
}

function writeOutcome(observation, call, entitiesHeader) {
    const { name, status, uncertain, result } = observation;
    const idField = ['groups_add', 'groups_edit', 'groups_handle_editor'].includes(name) ? 'groupId' : 'id';
    const ids = (Array.isArray(result?.data) ? result.data : [result]).map(row => row?.[idField]).filter(id => Number.isSafeInteger(id) && id > 0);
    const outcome = { name, status, uncertain, ids, rejected: rejected(observation, call) };
    if (entitiesHeader && !uncertain && !outcome.rejected) {
        try {
            outcome.createdEntities = JSON.parse(entitiesHeader);
        } catch {
            // Optional navigation must not change the result of a completed write.
        }
    }
    return outcome;
}

/** Alternates one model request with one HTTP request until the model returns its final answer. */
export async function runToolSteps(assistantId, next, signal, onWrite = () => {}, onToolActivity, onPlan) {
    const results = [];
    const writes = new Map();
    const writeStatus = () => Array.from(writes.values(), formatWriteOutcome).join('\n');
    const mayHaveSaved = () => [...writes.values()].some(outcome => outcome.uncertain || !outcome.rejected || outcome.ids.length > 0);
    const reportWrites = () => onWrite(writeStatus(), mayHaveSaved(), [...writes.values()]);
    let previous;
    try {
        for (;;) {
            signal?.throwIfAborted();
            const answer = await next(results);
            if (answer.plan && !signal?.aborted) onPlan?.(answer.plan);
            if (!answer.toolCall || answer.error) {
                if (writes.size) {
                    const outcomes = [...writes.values()];
                    answer.toolStatus = writeStatus();
                    answer.toolUncertain = outcomes.some(outcome => outcome.uncertain);
                    answer.toolProblem = answer.toolUncertain || outcomes.some(outcome => outcome.rejected);
                }
                return answer;
            }
            const call = answer.toolCall;
            signal?.throwIfAborted();
            if (!validCall(call)) {
                throw new Error(WJ.translate('components.ai.tools.invalidStep.js'));
            }
            const key = call.name + JSON.stringify(canonicalArguments(call.arguments));
            if (results.length >= maxCalls || key === previous || writes.has(key)) throw new Error(WJ.translate('components.ai.tools.limit.js'));
            const write = call.write !== false;
            if (write) {
                const blocked = [...writes.values()].find(outcome => outcome.uncertain || (outcome.rejected && outcome.ids.length > 0));
                if (blocked) throw new Error(WJ.translate(blocked.uncertain ? 'components.ai.tools.uncertain.js' : 'components.ai.tools.unverified.js'));
                writes.set(key, { name: call.name, uncertain: true });
                reportWrites();
            }
            onToolActivity?.(call.name);
            const delivery = await callEndpoint(assistantId, call, signal);
            if (delivery === null) {
                onToolActivity?.(null, false);
                throw new Error(WJ.translate('components.ai.tools.uncertain.js'));
            }
            const { observation, outcome } = delivery;
            const succeeded = Boolean(call.progress) && !observation.uncertain && !(outcome?.rejected ?? rejected(observation, call));
            onToolActivity?.(null, true, succeeded);
            previous = key;
            results.push(observation);
            if (write) {
                writes.set(key, outcome);
                reportWrites();
            }
        }
    } catch (error) {
        if (!writes.size) throw error;
        throw Object.assign(new Error(error.message || String(error)), { toolStatus: writeStatus(), retryable: !mayHaveSaved() });
    }
}

/** Distinguishes an ordinary answer from a write whose outcome could not be verified. */
export function writePresetStatus(result) {
    if (result.toolProblem) return 'components.ai.tools.unverified.js';
    if (!result.toolStatus) return 'components.ai_assistants.tools.no_action_executed.js';
    return null;
}

/** Show the model's reply together with the actual endpoint evidence in an action preset. */
export function toolReply(result) {
    let text = result.response || '';
    if (result.toolStatus) {
        // The backend can return the same translated warning when it rejects another uncertain write.
        if (result.toolUncertain) text = text.replaceAll(WJ.translate('components.ai.tools.uncertain.js'), '').trim();
        return [text, result.toolStatus].filter(Boolean).join('\n\n');
    }
    return text;
}
