/* Offline display-only annotation. Pronunciation stays out of DOM text and selection payloads. */
(() => {
    "use strict";
    const CHUNK = 256;
    const EXCLUDED = 'ruby, rt, rp, script, style, textarea, input, pre, code, [contenteditable="true"], [data-reader-pinyin-root]';

    function createPinyinRenderer(document, transcribe, yieldWork = () => Promise.resolve()) {
        let enabled = false, generation = 0, pending = Promise.resolve();
        function restore() {
            document.querySelectorAll('[data-reader-pinyin-root]').forEach(root => root.replaceWith(document.createTextNode(root.textContent)));
        }
        async function annotate(token) {
            const nodes = [];
            const walker = document.createTreeWalker(document.body, 4);
            let node, scanned = 0;
            while ((node = walker.nextNode())) {
                if (!node.parentElement.closest(EXCLUDED) && /\p{Script=Han}/u.test(node.data)) nodes.push(node);
                if (++scanned % 128 === 0) { await yieldWork(); if (token !== generation) return; }
            }
            for (const source of nodes) {
                if (token !== generation || !source.isConnected) return;
                const root = document.createElement('span');
                root.setAttribute('data-reader-pinyin-root', '');
                const characters = Array.from(source.data);
                for (let i = 0; i < characters.length; i += CHUNK) {
                    if (token !== generation) return;
                    const text = characters.slice(i, i + CHUNK).join('');
                    const readings = transcribe(text);
                    if (readings.map(item => item.origin).join('') !== text) throw new Error('Pinyin source mapping mismatch');
                    for (const item of readings) {
                        if (!item.isZh || !item.pinyin) { root.appendChild(document.createTextNode(item.origin)); continue; }
                        const ruby = document.createElement('ruby');
                        ruby.appendChild(document.createTextNode(item.origin));
                        const rt = document.createElement('rt');
                        rt.setAttribute('aria-hidden', 'true');
                        rt.setAttribute('data-reader-reading', item.pinyin);
                        ruby.appendChild(rt);
                        root.appendChild(ruby);
                    }
                    await yieldWork();
                }
                if (token !== generation) return;
                source.replaceWith(root);
            }
        }
        return {
            setEnabled(value) {
                if (enabled === value) return pending;
                enabled = value;
                const token = ++generation;
                if (!value) { restore(); pending = Promise.resolve(); return pending; }
                pending = annotate(token).catch(error => {
                    if (token === generation) { enabled = false; restore(); }
                    throw error;
                });
                return pending;
            },
        };
    }
    if (typeof module !== 'undefined') module.exports = { createPinyinRenderer, CHUNK };
    if (typeof document === 'undefined') return;
    const style = document.createElement('style');
    style.textContent = '[data-reader-pinyin-root] ruby { ruby-position: over; ruby-align: center; }' +
        '[data-reader-pinyin-root] rt { font-size: 0.5em; user-select: none; -webkit-user-select: none; }' +
        '[data-reader-pinyin-root] rt::before { content: attr(data-reader-reading); }';
    document.head.appendChild(style);
    const yieldWork = () => new Promise(resolve => setTimeout(resolve, 0));
    const renderer = createPinyinRenderer(document, text => window.pinyinPro.pinyin(text, { type: 'all', traditional: true }), yieldWork);
    let libraryPromise = null;
    function loadDictionary() {
        if (window.pinyinPro) return Promise.resolve();
        if (!libraryPromise) libraryPromise = new Promise((resolve, reject) => {
            const script = document.createElement('script');
            script.src = 'https://readium_assets/reader/vendor/pinyin-pro-3.29.5.js';
            script.onload = resolve;
            script.onerror = () => { libraryPromise = null; script.remove(); reject(new Error('Pinyin dictionary unavailable')); };
            document.head.appendChild(script);
        });
        return libraryPromise;
    }
    window.readerPinyin = {
        async apply() {
            const enabled = window.readerPinyinConfig?.enabled() === true;
            try {
                if (enabled) await loadDictionary();
                // A toggle may change while the local asset is loading.
                if ((window.readerPinyinConfig?.enabled() === true) !== enabled) return window.readerPinyin.apply();
                await renderer.setEnabled(enabled);
                window.readerPinyinConfig?.ready(enabled);
            }
            catch (_) { window.readerPinyinConfig?.failed(); }
        },
    };
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => window.readerPinyin.apply(), { once: true });
    else window.readerPinyin.apply();
})();
