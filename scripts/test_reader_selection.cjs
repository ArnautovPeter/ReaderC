const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../app/src/main/assets/reader/selection.js'), 'utf8');
const { characterRange, sentenceRange } = require('../app/src/main/assets/reader/selection.js');

test('character ranges preserve Chinese, supplementary characters, combining marks, and emoji sequences', () => {
    assert.deepEqual(characterRange('你好', 1), { start: 1, end: 2 });
    assert.deepEqual(characterRange('𠮷好', 0), { start: 0, end: 2 });
    assert.deepEqual(characterRange('𠮷好', 1), { start: 0, end: 2 });
    assert.deepEqual(characterRange('e\u0301好', 1), { start: 0, end: 2 });
    const family = '👨‍👩‍👧‍👦';
    assert.deepEqual(characterRange(family, 3), { start: 0, end: family.length });
    assert.equal(characterRange('你好', 2), null);
});

function reader(texts = ["你好𠮷"], caretIndex = 0, caretOffset = 1) {
    const listeners = {};
    let selected = null;
    const parent = { closest: () => null };
    const nodes = texts.map(data => ({ nodeType: 3, data, parentElement: parent }));
    const node = nodes[caretIndex];
    const shown = [];
    const target = { closest: () => null };
    const document = {
        addEventListener(name, callback) { listeners[name] = callback; },
        caretRangeFromPoint: () => ({ startContainer: node, startOffset: caretOffset }),
        createTreeWalker: () => { let i = 0; return { nextNode: () => nodes[i++] || null }; },
        createRange: () => ({
            setStart(n, start) { this.start = start; this.startOffset = start; this.startContainer = n; },
            setEnd(n, end) { this.end = end; this.endContainer = n; },
            cloneContents() {
                const startIndex = nodes.indexOf(this.startContainer), endIndex = nodes.indexOf(this.endContainer);
                const text = nodes.slice(startIndex, endIndex + 1).map((n, i, all) => n.data.slice(i === 0 ? this.start : 0, i === all.length - 1 ? this.end : n.data.length)).join('');
                return { textContent: text, querySelectorAll: () => [] };
            },
            getBoundingClientRect: () => ({ left: 10, right: 30, top: 10, bottom: 30 }),
            getClientRects: () => [{ left: 10, right: 30, top: 10, bottom: 30 }],
        }),
    };
    const window = {
        innerWidth: 400, innerHeight: 800,
        readerSelection: { show(payload) { shown.push(JSON.parse(payload)); }, dismiss() {} },
        addEventListener(name, callback) { listeners[name] = callback; },
        getSelection: () => ({ isCollapsed: !selected, rangeCount: selected ? 1 : 0, getRangeAt: () => selected, removeAllRanges() { selected = null; }, addRange(range) { selected = range; } }),
    };
    vm.runInNewContext(source, { window, document, Node: { TEXT_NODE: 3 }, NodeFilter: { SHOW_TEXT: 4 }, performance: { now: () => 600 }, Intl });
    function event(timeStamp, x = 20, y = 20) {
        const touch = { identifier: 1, clientX: x, clientY: y };
        return { timeStamp, target, touches: [touch], changedTouches: [touch], prevented: false, stopped: false,
            preventDefault() { this.prevented = true; }, stopImmediatePropagation() { this.stopped = true; } };
    }
    return { listeners, event, selected: () => selected, shown, target, nativeRange() { const range = document.createRange(); range.setStart(node, 0); range.setEnd(node, node.data.length); selected = range; } };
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
    assert.equal(r.shown[0].text, '好');
    assert.ok(r.shown[0].x >= 0 && r.shown[0].x <= 1);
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

test('sentence boundaries include Chinese closing quotes and separate mixed-language sentences', () => {
    const text = '他说：“你好！”然后走了。Next sentence!';
    const first = sentenceRange(text, text.indexOf('好'));
    assert.equal(text.slice(first.start, first.end), '他说：“你好！”');
    const next = sentenceRange(text, text.indexOf('然'));
    assert.equal(text.slice(next.start, next.end), '然后走了。');
});

test('two fast taps select a sentence across inline text nodes and open actions for that sentence', () => {
    const r = reader(['他说：“你', '好！”然后走了。'], 1, 0);
    r.listeners.touchstart(r.event(0));
    r.listeners.touchend(r.event(100));
    assert.equal(r.shown[0].text, '好');
    r.listeners.touchstart(r.event(180));
    r.listeners.touchend(r.event(250));
    assert.equal(r.shown[1].text, '他说：“你好！”');
});

test('native drag selection opens the app actions without consuming the long-hold gesture', () => {
    const r = reader();
    r.listeners.touchstart(r.event(0));
    r.nativeRange();
    r.listeners.selectionchange();
    assert.equal(r.shown.at(-1).text, '你好𠮷');
    const end = r.event(700);
    r.listeners.touchend(end);
    assert.equal(end.prevented, false);
    assert.equal(r.shown.at(-1).text, '你好𠮷');
});
