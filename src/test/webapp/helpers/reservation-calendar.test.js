const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { JSDOM } = require('jsdom');

const root = path.resolve(__dirname, '../../../main/webapp');

function loadBookingTemplate(t, file) {
    const template = fs.readFileSync(path.join(root, 'apps/reservation/mvc', file), 'utf8');
    const dom = new JSDOM(template, { runScripts: 'outside-only' });
    t.after(() => dom.window.close());
    const { window } = dom;
    const { document } = window;
    window.$ = require('jquery')(window);
    const script = document.querySelector('script[th\\:inline]').textContent;
    return { window, document, script, context: dom.getInternalVMContext() };
}

test('A late price response cannot overwrite the current hourly price or restore a cleared price', async t => {
    const { window, document, script, context } = loadBookingTemplate(t, 'time-book.html');
    document.querySelector('#reservationDate').value = '2051-04-10';
    document.querySelector('.timeBookGrid tbody').innerHTML =
        '<tr><td class="tableCell free" id="2560_13"></td><td class="tableCell free" id="2560_14"></td></tr>';
    vm.runInContext(script, context);

    // Let each click send its request, then deliver the responses in reverse order.
    function toggleHour(hour) {
        return new Promise(resolve => {
            window.$.ajax = resolve;
            window.selectCell('2560_' + hour);
        });
    }

    const price = document.querySelector('#price');
    const first = await toggleHour(13);
    const second = await toggleHour(14);
    assert.equal(new URL(first.url, 'http://localhost').searchParams.get('time-range'), '13-14');
    assert.equal(new URL(second.url, 'http://localhost').searchParams.get('time-range'), '13-15');
    second.success(200);
    assert.equal(price.value, '200');
    first.success(100);
    assert.equal(document.querySelector('#timeRange').value, '13:00 - 15:00');
    assert.equal(price.value, '200');

    const shorter = await toggleHour(14);
    assert.equal(price.value, '');
    window.selectCell('2560_13');
    shorter.success(100);
    assert.equal(document.querySelector('#timeRange').value, '');
    assert.equal(price.value, '');
});

test('A late reservation response cannot replace the selected month or its occupancy', t => {
    const { window, document, script, context } = loadBookingTemplate(t, 'day-book.html');
    window.matchMedia = () => ({ matches: false, addEventListener() {} });
    document.querySelector('[data-th-field="*{price}"]').id = 'price';
    const requests = [];
    window.$.ajax = options => requests.push(options);
    vm.runInContext(fs.readFileSync(path.join(root, 'components/_common/vannila-calendar-pro/index.js'), 'utf8'), context);
    const year = new Date().getFullYear() + 5;
    const calendarScript = script
        .replace('/*[[${localization}]]*/ ""', '"sk"')
        .replace('/*[[${currentYear}]]*/ 0', String(year))
        .replace('/*[[${currentMonth}]]*/ 0', '10');
    vm.runInContext(calendarScript, context);
    vm.runInContext('currentMonth = 0; loadSupportData();', context);
    assert.equal(requests.length, 2);

    function deliver(request, month, capacity) {
        request.success(JSON.stringify({
            currentYear: year, currentMonth: month, reservationCountMap: {}, disabledDays: [],
            maxReservationCount: capacity, reservationPriceMap: {}, checkOutOnlyDays: []
        }));
    }
    deliver(requests[1], 0, 2);
    deliver(requests[0], 10, 5);
    assert.equal(document.querySelector('#actualDate').value, `${year}-01`);
    assert.equal(document.querySelector(`[data-vc-date="${year}-01-01"] .dayBookCalendarMeta`)?.textContent, '0/2');
});
