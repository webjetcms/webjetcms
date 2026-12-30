const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const test = require('node:test');

// Use the real CodeceptJS recorder and event order with a browser-free helper.
function run(t, scenarios, { stepSeconds = 2, scenarioSeconds = 4, extraArgs = [], cleanup = '' } = {}) {
    const directory = fs.mkdtempSync(path.join(os.tmpdir(), 'autotest-watchdog-'));
    t.after(() => fs.rmSync(directory, { recursive: true, force: true }));
    fs.writeFileSync(path.join(directory, 'codecept.conf.js'), `
        const { stepTimeout, e2eWatchdog, retryFailedStep } = require(${JSON.stringify(require.resolve('../codecept.conf'))}).config.plugins;
        exports.config = {
            tests: './scenario.js', output: './output',
            helpers: { Example: { require: './helper.js' } },
            plugins: {
                retryFailedStep,
                stepTimeout: { ...stepTimeout, timeout: ${stepSeconds} },
                e2eWatchdog: { ...e2eWatchdog, require: ${JSON.stringify(require.resolve('./e2e-watchdog'))},
                    slowStepSeconds: 0.05, scenarioSeconds: ${scenarioSeconds} }
            }
        };
    `);
    fs.writeFileSync(path.join(directory, 'helper.js'), `
        const { Helper } = require(${JSON.stringify(require.resolve('codeceptjs'))});
        module.exports = class extends Helper {
            slow() { return new Promise(resolve => setTimeout(resolve, 250)); }
            stuck() { console.log('Starting stuck action'); return new Promise(() => {}); }
            fast() {}
            _after() { ${cleanup} }
        };
    `);
    fs.writeFileSync(path.join(directory, 'scenario.js'), "Feature('example');\n" + scenarios);
    const result = spawnSync(process.execPath, [require.resolve('codeceptjs/bin/codecept.js'), 'run',
        '-c', path.join(directory, 'codecept.conf.js'), ...extraArgs], {
        env: { ...process.env, TZ: 'Europe/Bratislava', CODECEPT_SHOW: 'false', CODECEPT_VIDEO: 'false', CODECEPT_SCREENSHOTS: 'false' },
        encoding: 'utf8', timeout: 15000, killSignal: 'SIGKILL'
    });
    assert.ifError(result.error);
    const output = result.stdout + result.stderr;
    const diagnostics = output.split('\n').filter(line => line.includes('[E2E]')).join('\n');
    return { ...result, output, diagnostics };
}

test('Logs the running step and source before the queued step, without arguments or data values', t => {
    const result = run(t, `
        Before(({ I }) => I.slow('private-argument'));
        Data([{ key: 'private-input' }]).Scenario('first', ({ I }) => {
            I.slow('private-argument');
            I.fast();
        });
        Scenario('second', ({ I }) => I.fast());
    `);
    assert.equal(result.status, 0, result.output);
    // Both the runner and the watchdog thread must use the runner's local offset.
    for (const line of result.diagnostics.split('\n')) {
        assert.match(line, /\[E2E\] \d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3} \+0[12]:00 /);
    }
    assert.match(result.diagnostics, /START example: first .*scenario.js/);
    assert.match(result.diagnostics, /SLOW .*Before .*I\.slow .*scenario\.js:3:/);
    assert.match(result.diagnostics, /SLOW .*Scenario .*I\.slow .*scenario\.js:5:/);
    assert.match(result.diagnostics, /FINISHED \d+ms .*I\.slow/);
    assert.match(result.diagnostics, /START example: second/);
    assert.doesNotMatch(result.diagnostics, /private-|I\.fast|TIMEOUT/);
});

test('A step timeout fails just that scenario without retrying a pending action', t => {
    const result = run(t, `
        Scenario('stuck', ({ I }) => I.stuck());
        Scenario('next', ({ I }) => I.fast());
    `, { stepSeconds: 0.25 });
    assert.equal(result.status, 1, result.output);
    assert.match(result.output, /interrupted on step timeout/);
    assert.equal(result.stdout.match(/Starting stuck action/g)?.length, 1, result.output);
    assert.match(result.diagnostics, /SLOW .*I\.stuck/);
    assert.match(result.diagnostics, /FAILED .*I\.stuck/);
    assert.match(result.diagnostics, /START example: next/);
});

test('The hard deadline identifies the active step even when more steps are queued', t => {
    const result = run(t, `
        Scenario('deadline', ({ I }) => {
            I.fast();
            I.stuck();
            I.fast();
        });
    `, { scenarioSeconds: 0.3 });
    assert.equal(result.status, 124, result.output);
    assert.match(result.diagnostics, /TIMEOUT .*example: deadline .*Scenario .*#2 I\.stuck .*scenario\.js:5:/);
});

test('The deadline includes a pending Before hook without actor steps', t => {
    const result = run(t, `
        Before(async () => new Promise(() => {}));
        Scenario('never starts', () => {});
    `, { scenarioSeconds: 0.3 });
    assert.equal(result.status, 124, result.output);
    assert.match(result.diagnostics, /TIMEOUT .*example: never starts .*Before/);
});

test('A hung helper cleanup reports the last completed step', t => {
    const result = run(t, "Scenario('teardown', ({ I }) => I.fast());", {
        scenarioSeconds: 0.3, cleanup: 'return new Promise(() => {});'
    });
    assert.equal(result.status, 124, result.output);
    assert.match(result.diagnostics, /TIMEOUT .*teardown .*Cleanup .*last step .*I\.fast/);
});

test('A blocked event loop cannot prevent the watchdog from stopping its runner', t => {
    const result = run(t, `
        Scenario('blocked', () => Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0));
    `, { scenarioSeconds: 0.3 });
    assert.equal(result.signal, 'SIGKILL', result.output);
    assert.match(result.diagnostics, /TIMEOUT .*example: blocked .*Scenario/);
});

test('Interactive pause mode and --no-timeouts do not start a watchdog', t => {
    for (const extraArgs of [['-p', 'pauseOnFail'], ['--no-timeouts']]) {
        const result = run(t, "Scenario('debug', ({ I }) => I.slow());", { extraArgs, scenarioSeconds: 0.1 });
        assert.equal(result.status, 0, result.output);
        assert.equal(result.diagnostics, '');
    }
});
