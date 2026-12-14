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

    if (typeof module !== "undefined") module.exports = { characterRange };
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

    let press = null;
    window.addEventListener("touchstart", event => {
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
        if (!start || start.moved || event.timeStamp - start.time >= 300) return;
        const touch = Array.from(event.changedTouches).find(t => t.identifier === start.id);
        if (!touch || Math.hypot(touch.clientX - start.x, touch.clientY - start.y) > 8) return;
        const range = hitCharacter(touch.clientX, touch.clientY, event.target);
        if (!range) return;
        const selection = window.getSelection();
        if (!selection) return;
        selection.removeAllRanges();
        selection.addRange(range);
        // Consume only successful text taps, before Readium's page-turn handler.
        event.preventDefault();
        event.stopImmediatePropagation();
    }, { capture: true, passive: false });
})();
