/* Reader-owned input handling. Publication scripts remain disabled. */
(() => {
    "use strict";
    const segmenter = typeof Intl.Segmenter === "function"
        ? new Intl.Segmenter(undefined, { granularity: "grapheme" }) : null;

    function characterRange(text, offset) {
        if (offset < 0 || offset >= text.length) return null;
        if (segmenter) {
            const item = segmenter.segment(text).containing(offset);
            return { start: item.index, end: item.index + item.segment.length };
        }
        // Older WebViews: at least keep surrogate pairs together.
        let start = offset;
        if (start > 0 && /[\uDC00-\uDFFF]/u.test(text[start]) && /[\uD800-\uDBFF]/u.test(text[start - 1])) start--;
        return { start, end: start + (text.codePointAt(start) > 0xFFFF ? 2 : 1) };
    }

    const sentenceSegmenter = typeof Intl.Segmenter === "function"
        ? new Intl.Segmenter("zh", { granularity: "sentence" }) : null;

    function sentenceRange(text, offset) {
        if (offset < 0 || offset >= text.length) return null;
        if (sentenceSegmenter) {
            const item = sentenceSegmenter.segment(text).containing(offset);
            return { start: item.index, end: item.index + item.segment.length };
        }
        let start = offset, end = offset;
        const terminator = /[。！？!?\n]/u;
        while (start > 0 && !terminator.test(text[start - 1])) start--;
        while (end < text.length && !terminator.test(text[end])) end++;
        if (end < text.length) end++;
        while (end < text.length && /[”’」』）]/u.test(text[end])) end++;
        return { start, end };
    }

    if (typeof module !== "undefined") module.exports = { characterRange, sentenceRange };
    if (typeof document === "undefined") return;

    function hitCharacter(x, y, target) {
        if (target.closest?.("a, button, input, textarea, select, rt, rp")) return null;
        const caret = document.caretRangeFromPoint?.(x, y);
        if (!caret || caret.startContainer.nodeType !== Node.TEXT_NODE) return null;
        const node = caret.startContainer;
        if (node.parentElement.closest("rt, rp, script, style")) return null;
        // A caret can lie after a glyph. Test both neighboring glyphs against their actual bounds.
        for (const offset of [caret.startOffset, caret.startOffset - 1]) {
            const bounds = characterRange(node.data, offset);
            if (!bounds || !node.data.slice(bounds.start, bounds.end).trim()) continue;
            const range = document.createRange();
            range.setStart(node, bounds.start);
            range.setEnd(node, bounds.end);
            if (Array.from(range.getClientRects()).some(r => x >= r.left && x <= r.right && y >= r.top && y <= r.bottom)) return range;
        }
        return null;
    }

    function expandSentence(range) {
        const anchor = range.startContainer;
        const block = anchor.parentElement.closest("p, li, h1, h2, h3, h4, h5, h6, blockquote, div") || anchor.parentElement;
        const walker = document.createTreeWalker(block, NodeFilter.SHOW_TEXT);
        const nodes = [];
        let text = "", offset = null, node;
        while ((node = walker.nextNode())) {
            if (node.parentElement.closest("rt, rp, script, style")) continue;
            if (node === anchor) offset = text.length + range.startOffset;
            nodes.push({ node, start: text.length, end: text.length + node.data.length });
            text += node.data;
            if (text.length > 32768) return range;
        }
        if (offset === null) return range;
        const bounds = sentenceRange(text, offset);
        if (!bounds) return range;
        const first = nodes.find(item => item.end > bounds.start);
        const last = nodes.find(item => item.end >= bounds.end);
        if (!first || !last) return range;
        const sentence = document.createRange();
        sentence.setStart(first.node, bounds.start - first.start);
        sentence.setEnd(last.node, bounds.end - last.start);
        return sentence;
    }

    function showActions(range, tappedRect) {
        const fragment = range.cloneContents();
        fragment.querySelectorAll("rt, rp, script, style").forEach(node => node.remove());
        const text = fragment.textContent.trim();
        if (!text || text.length > 8192) return;
        window.readerSelection?.show(JSON.stringify({
            text,
            x: Math.max(0, Math.min(1, (tappedRect.left + tappedRect.right) / 2 / window.innerWidth)),
            y: Math.max(0, Math.min(1, tappedRect.top / window.innerHeight)),
        }));
    }

    let lastTap = null;
    let press = null;
    let nativeSelection = false;
    function showNativeActions() {
        const selection = window.getSelection();
        if (!selection || selection.isCollapsed || !selection.rangeCount) {
            nativeSelection = false;
            window.readerSelection?.dismiss();
            return;
        }
        const range = selection.getRangeAt(0);
        showActions(range, range.getBoundingClientRect());
    }
    document.addEventListener("selectionchange", () => {
        if (press && performance.now() - press.time >= 300) nativeSelection = true;
        if (nativeSelection) showNativeActions();
    });
    window.addEventListener("touchstart", event => {
        window.readerSelection?.dismiss();
        nativeSelection = nativeSelection && !window.getSelection()?.isCollapsed;
        const touch = event.touches.length === 1 ? event.touches[0] : null;
        press = touch ? { x: touch.clientX, y: touch.clientY, time: event.timeStamp, id: touch.identifier, moved: false } : null;
    }, { capture: true, passive: true });
    window.addEventListener("touchmove", event => {
        if (!press) return;
        const touch = Array.from(event.touches).find(t => t.identifier === press.id);
        if (!touch || Math.hypot(touch.clientX - press.x, touch.clientY - press.y) > 8) press.moved = true;
    }, { capture: true, passive: true });
    window.addEventListener("touchcancel", () => { press = null; }, { capture: true, passive: true });
    window.addEventListener("touchend", event => {
        const start = press;
        press = null;
        if (start && event.timeStamp - start.time >= 300) {
            nativeSelection = true;
            showNativeActions();
            return;
        }
        if (!start || start.moved) return;
        const touch = Array.from(event.changedTouches).find(t => t.identifier === start.id);
        if (!touch || Math.hypot(touch.clientX - start.x, touch.clientY - start.y) > 8) return;
        let range = hitCharacter(touch.clientX, touch.clientY, event.target);
        if (!range) { lastTap = null; return; }
        const tappedRect = range.getBoundingClientRect();
        const doubleTap = lastTap && event.timeStamp - lastTap.time < 350 &&
            Math.hypot(touch.clientX - lastTap.x, touch.clientY - lastTap.y) < 28;
        lastTap = doubleTap ? null : { time: event.timeStamp, x: touch.clientX, y: touch.clientY };
        if (doubleTap) range = expandSentence(range);
        const selection = window.getSelection();
        if (!selection) return;
        selection.removeAllRanges();
        selection.addRange(range);
        showActions(range, tappedRect);
        // Consume only successful text taps, before Readium's page-turn handler.
        event.preventDefault();
        event.stopImmediatePropagation();
    }, { capture: true, passive: false });
})();
