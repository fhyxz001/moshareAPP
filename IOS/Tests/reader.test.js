const {test} = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const source = require('node:fs').readFileSync(require.resolve('../MoeShare/Reader.js'), 'utf8');

function fixture() {
  const events = {}, reports = [], jumps = [];
  const addEventListener = (name, fn) => { events[name] = fn; };
  const floor = (pid, text, top, bottom) => ({
    id: 'readfloor_' + pid,
    querySelector: () => ({textContent: text}),
    getBoundingClientRect: () => ({top, bottom}),
    scrollIntoView: () => jumps.push(pid),
  });
  const items = [floor('101', '21楼', -300, 70), floor('102', '22楼', 90, 900)];
  const context = {
    addEventListener, setTimeout, clearTimeout, scrollY: 350, innerHeight: 500,
    document: {addEventListener, documentElement: {scrollHeight: 1200}, querySelectorAll: () => items},
    webkit: {messageHandlers: {reading: {postMessage: obj => reports.push(obj)}}},
    scrollTo: () => jumps.push('top'),
  };
  vm.runInNewContext(source, context);
  return {events, reports, jumps, items, context, reader: context.reader};
}

test('opening a thread does not overwrite old progress; leaving flushes a pending scroll', () => {
  const {events, reports} = fixture();
  events.pagehide();
  assert.equal(reports.length, 0);
  events.scroll(); events.pagehide();
  assert.equal(reports[0].pid, '101');
  assert.equal(reports[0].label, '21楼');
});
test('bottom reports the final reply, not the first visible one', () => {
  const {context, reader, reports} = fixture();
  context.scrollY = 700;
  reader.recordStart();
  assert.equal(reports[0].pid, '102');
});
test('prefer PID, fall back to matching label and finally page top', () => {
  const {reader, jumps} = fixture();
  assert.equal(reader.resume('102', '21楼'), true);
  assert.equal(reader.resume('999', '21楼'), false);
  assert.equal(reader.resume('999', '99楼'), false);
  assert.deepEqual(jumps, ['102', '101', 'top']);
});
test('ignore opening post and pages without floors', () => {
  const {items, reader, reports} = fixture();
  items[0].id = 'readfloor_tpc';
  reader.recordStart(); items.length = 0; reader.recordStart();
  assert.equal(reader.count(), 0);
  assert.equal(reports.length, 0);
});
