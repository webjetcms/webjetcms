const { writeSync } = require('node:fs');
const { parentPort, workerData } = require('node:worker_threads');
const e2eLogPrefix = require('./e2e-log-prefix');

// Keep timers and stderr independent of the test thread, even when it blocks synchronously.
let current, warning, deadline;
function log(message) {
    const elapsed = Date.now() - current.time;
    writeSync(2, `${e2eLogPrefix()} ${message} ${elapsed}ms | ${current.action}\n`);
}

parentPort.on('message', activity => {
    clearTimeout(warning);
    if (current?.slow) log(activity.failed ? 'FAILED' : 'FINISHED');
    current = activity;
    warning = setTimeout(() => {
        current.slow = true;
        log('SLOW');
    }, workerData.slowStepSeconds * 1000);

    if (activity.resetDeadline) {
        clearTimeout(deadline);
        deadline = setTimeout(() => {
            log(`TIMEOUT (limit ${workerData.scenarioSeconds}s), current activity`);
            parentPort.postMessage('timeout');
            // If the event loop cannot even process the timeout, stop this runner only.
            setTimeout(() => process.kill(process.pid, 'SIGKILL'), 5000);
        }, workerData.scenarioSeconds * 1000);
    }
});
