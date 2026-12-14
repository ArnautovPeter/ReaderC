# Offline pinyin display prototype

Use a pinned, locally bundled pinyin-pro 3.29.5 browser asset for a bounded reader prototype. Its package is MIT licensed; preserve the upstream license beside the generated bundle. `npm ci` and `npm run vendor:pinyin` reproduce it; CI compares the vendored bytes against the locked package. linkedom 0.18.12 is a test-only DOM dependency.

The reader adds ruby annotations only to loaded publication documents. Pronunciation is stored in an attribute on an empty rt node and painted with CSS generated content. DOM text remains original Chinese, protecting native text selection and Readium text quotes. Existing publisher ruby, code, and input regions are left unchanged. Turning off removes generated wrappers; source EPUBs and stored positions remain untouched.

Process at most 256 Unicode code points per conversion and yield between chunks. Do not annotate an entire book or call a network service. Pronunciation is context-sensitive where supported but fallible, especially across inline/chunk boundaries, in traditional phrases, names and uncommon characters. Unknown characters remain readable without invented readings. Name recognition and pronunciation correction are outside this prototype.

Alternative native character dictionaries would need a separate context/phrase layer and a bridge for every paragraph. Shipping pronunciation as actual rt text would contaminate selection and engine text anchors. The browser adapter keeps this display concern inside the reader.

Tests establish reversible DOM text, bounded work, cancellation, and representative readings. Ruby layout, pseudo-element rendering, source-only translator payloads, reflow position restoration, and large-chapter performance remain device acceptance gates. This choice stays provisional until those checks pass.

API reference: https://pinyin-pro.cn/en/use/pinyin.html
