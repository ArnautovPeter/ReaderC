const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../app/src/main/assets/reader/selection.js'), 'utf8');
const { characterRange } = require('../app/src/main/assets/reader/selection.js');

test('character ranges preserve Chinese, supplementary characters, combining marks, and emoji sequences', () => {
    assert.deepEqual(characterRange('你好', 1), { start: 1, end: 2 });
    assert.deepEqual(characterRange('𠮷好', 0), { start: 0, end: 2 });
    assert.deepEqual(characterRange('𠮷好', 1), { start: 0, end: 2 });
    assert.deepEqual(characterRange('e\u0301好', 1), { start: 0, end: 2 });
    const family = '👨‍👩‍👧‍👦';
    assert.deepEqual(characterRange(family, 3), { start: 0, end: family.length });
    assert.equal(characterRange('你好', 2), null);
});

function reader() {
    const listeners = {};
    let selected = null;
    const node = { nodeType: 3, data: '你好𠮷', parentElement: { closest: () => null } };
    const target = { closest: () => null };
    const document = {
        caretRangeFromPoint: () => ({ startContainer: node, startOffset: 1 }),
        createRange: () => ({
            setStart(n, start) { this.start = start; },
            setEnd(n, end) { this.end = end; },
            getClientRects: () => [{ left: 10, right: 30, top: 10, bottom: 30 }],
        }),
    };
    const window = {
        addEventListener(name, callback) { listeners[name] = callback; },
        getSelection: () => ({ removeAllRanges() { selected = null; }, addRange(range) { selected = range; } }),
    };
    vm.runInNewContext(source, { window, document, Node: { TEXT_NODE: 3 }, Intl });
    function event(timeStamp, x = 20, y = 20) {
        const touch = { identifier: 1, clientX: x, clientY: y };
        return { timeStamp, target, touches: [touch], changedTouches: [touch], prevented: false, stopped: false,
            preventDefault() { this.prevented = true; }, stopImmediatePropagation() { this.stopped = true; } };
    }
    return { listeners, event, selected: () => selected, target };
}

test('a fast text tap selects one original character and consumes the page-turn click', () => {
    const r = reader();
    r.listeners.touchstart(r.event(0));
    const end = r.event(100);
    r.listeners.touchend(end);
    assert.equal(r.selected().start, 1);
    assert.equal(r.selected().end, 2);
    assert.equal(end.prevented, true);
    assert.equal(end.stopped, true);
});

test('long press, swipes, blank space, links, cancellation and multitouch stay with the native reader', () => {
    for (const kind of ['long', 'swipe', 'blank', 'link', 'cancel', 'multi']) {
        const r = reader();
        const start = r.event(0);
        if (kind === 'multi') start.touches.push({ identifier: 2 });
        if (kind === 'link') r.target.closest = () => ({});
        r.listeners.touchstart(start);
        if (kind === 'cancel') r.listeners.touchcancel();
        if (kind === 'swipe') r.listeners.touchmove(r.event(50, 100));
        const end = r.event(kind === 'long' ? 600 : 100, kind === 'blank' ? 200 : 20);
        r.listeners.touchend(end);
        assert.equal(r.selected(), null, kind);
        assert.equal(end.prevented, false, kind);
    }
});
