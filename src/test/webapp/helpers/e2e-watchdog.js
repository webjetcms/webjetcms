const path = require('node:path');
const { Worker, isMainThread } = require('node:worker_threads');
const { event, recorder, store } = require('codeceptjs');
const e2eLogPrefix = require('./e2e-log-prefix');

/** Report the executing step, including steps in hooks, without printing arguments or data rows. */
module.exports = function ({ slowStepSeconds, scenarioSeconds }) {
    const events = event.dispatcher;
    events.once(event.all.before, () => {
        if (store.dryRun) return;

        const watchdog = new Worker(require.resolve('./e2e-watchdog-worker'), {
            workerData: { slowStepSeconds, scenarioSeconds }
        });
        watchdog.once('message', () => {
            // CodeceptJS run-workers only counts a worker error as a failure, not its exit code.
            if (!isMainThread) throw new Error('E2E scenario timed out');
            process.exit(124);
        });

        let subject, phase, stepNumber, lastStep;
        function progress(action, options = {}) {
            watchdog.postMessage({ action, time: Date.now(), ...options });
        }

        function start(name, stage) {
            subject = name;
            phase = stage;
            stepNumber = 0;
            lastStep = '';
            progress(`${subject} | ${phase}`, { resetDeadline: true });
        }

        function setPhase(stage) {
            phase = stage;
            progress(`${subject} | ${phase}${lastStep}`);
        }

        start('CodeceptJS', 'Setup');
        events.on(event.suite.before, suite => start(suite.title, 'BeforeSuite'));
        events.on(event.test.before, test => {
            // Data(...) appends serialized inputs to the title. Identify the case by its position instead.
            const title = test.opts?.data ? test.fullTitle().split(' | ')[0] : test.fullTitle();
            const file = path.relative(global.codecept_dir, test.file);
            start(`${title} (${file} #${test.parent.tests.indexOf(test) + 1})`, 'Before');
            console.log(`${e2eLogPrefix()} START ${subject}`);
        });
        events.on(event.test.started, () => setPhase('Scenario'));
        events.on(event.test.failed, () => setPhase('Failure'));
        events.on(event.test.finished, () => setPhase('After'));
        events.on(event.test.after, () => setPhase('Cleanup'));
        events.on(event.suite.after, suite => start(suite.title, 'AfterSuite'));

        // step.before fires while queuing actions, potentially long before they run.
        events.on(event.step.started, step => {
            const location = `#${++stepNumber} I.${step.name} ${step.line()}`;
            lastStep = ` | last step ${location}`;
            progress(`${subject} | ${phase} | ${location}`);
        });
        events.on(event.step.finished, step => {
            progress(`${subject} | ${phase}${lastStep}`, { failed: step.status === 'failed' });
        });
        events.once(event.all.after, () => {
            // Playwright closes the browser in _finishTest, queued just before global.after.
            start('CodeceptJS', 'Teardown');
            const stop = () => watchdog.terminate();
            Promise.resolve(recorder.promise()).then(stop, stop);
        });
    });
};
