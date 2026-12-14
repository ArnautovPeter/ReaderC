const { test } = require('node:test');
const assert = require('node:assert/strict');
const { parseHTML } = require('linkedom');
const { pinyin } = require('../app/src/main/assets/reader/vendor/pinyin-pro-3.29.5.js');
const { createPinyinRenderer, CHUNK } = require('../app/src/main/assets/reader/pinyin.js');
const convert = text => pinyin(text, { type: 'all', traditional: true });

function fixture(html) {
    const { document } = parseHTML(`<html><head></head><body>${html}</body></html>`);
    return document;
}

test('offline readings retain tones/context and original simplified/traditional text', async () => {
    const doc = fixture('<p>重庆银行。<em>漢語學習</em>，A 𠮷！</p>');
    const source = doc.body.textContent;
    const renderer = createPinyinRenderer(doc, convert);
    await renderer.setEnabled(true);
    assert.equal(doc.body.textContent, source);
    assert.equal(doc.querySelector('rt').getAttribute('data-reader-reading'), 'chóng');
    assert.ok([...doc.querySelectorAll('rt')].some(rt => rt.getAttribute('data-reader-reading') === 'háng'));
    assert.ok([...doc.querySelectorAll('rt')].some(rt => rt.getAttribute('data-reader-reading') === 'hàn'));
    assert.ok([...doc.querySelectorAll('rt')].every(rt => rt.textContent === ''));
    assert.equal(doc.querySelector('em').textContent, '漢語學習');
    const count = doc.querySelectorAll('ruby').length;
    await renderer.setEnabled(true);
    assert.equal(doc.querySelectorAll('ruby').length, count);
    await renderer.setEnabled(false);
    assert.equal(doc.body.textContent, source);
    assert.equal(doc.querySelectorAll('[data-reader-pinyin-root]').length, 0);
    assert.equal(doc.querySelector('em').textContent, '漢語學習');
});

test('publisher ruby/code remain unchanged and original text mapping survives annotation', async () => {
    const doc = fixture('<p>你好<ruby id="native">中<rt>zhong</rt></ruby>。</p><code>代码</code><pre>格式</pre>');
    const native = doc.querySelector('#native').outerHTML;
    await createPinyinRenderer(doc, convert).setEnabled(true);
    assert.equal(doc.querySelector('#native').outerHTML, native);
    assert.equal(doc.querySelector('code').innerHTML, '代码');
    assert.equal(doc.querySelector('pre').innerHTML, '格式');
    const clone = doc.querySelector('p').cloneNode(true);
    clone.querySelectorAll('rt,rp').forEach(node => node.remove());
    assert.equal(clone.textContent, '你好中。');
});

test('long paragraphs yield in bounded Unicode-safe chunks and toggle cancellation restores text', async () => {
    const text = '你好𠮷'.repeat(300);
    const doc = fixture(`<p>${text}</p>`);
    let yields = 0, maximum = 0;
    const renderer = createPinyinRenderer(doc, value => { maximum = Math.max(maximum, Array.from(value).length); return convert(value); }, async () => { yields++; });
    await renderer.setEnabled(true);
    assert.ok(yields > 1);
    assert.ok(maximum <= CHUNK);
    assert.equal(doc.body.textContent, text);
    await renderer.setEnabled(false);
    const pending = renderer.setEnabled(true);
    await renderer.setEnabled(false);
    await pending;
    assert.equal(doc.querySelectorAll('[data-reader-pinyin-root]').length, 0);
    assert.equal(doc.body.textContent, text);
});

test('bad library alignment leaves the source readable and rolls annotation back', async () => {
    const doc = fixture('<p>你好</p>');
    const renderer = createPinyinRenderer(doc, () => [{ origin: 'wrong' }]);
    await assert.rejects(renderer.setEnabled(true), /mapping mismatch/);
    assert.equal(doc.body.textContent, '你好');
    assert.equal(doc.querySelectorAll('[data-reader-pinyin-root]').length, 0);
});

test('disabled browser setup does not load the dictionary or annotate the document', async () => {
    const fs = require('node:fs');
    const vm = require('node:vm');
    const path = require('node:path');
    const doc = fixture('<p>你好</p>');
    const window = { readerPinyinConfig: { enabled: () => false, ready() {}, failed() { throw new Error('unexpected failure'); } } };
    vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../app/src/main/assets/reader/pinyin.js'), 'utf8'), { document: doc, window, setTimeout });
    await window.readerPinyin.apply();
    assert.equal(doc.querySelectorAll('script').length, 0);
    assert.equal(doc.querySelectorAll('ruby').length, 0);
    assert.equal(doc.body.textContent, '你好');
});
