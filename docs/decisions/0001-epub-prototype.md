# EPUB prototype: Readium 3.2.0

Status: provisional. Rendering and selection must be established for the basic reader. Pinyin
compatibility is a later M3 validation; it does not block local library/import work.

Use Readium's experimental Compose reflowable navigator, isolated in the `reader`
package. It is the earliest published Compose navigator; Readium 3.4.0 requires
newer dependencies and would expand this feature into a toolchain migration.
The legacy fragment navigator would require additional fragment lifecycle wiring.

The reader session owns the parsed publication and closes it when the activity's
ViewModel is cleared. Parsing/copying runs off the main thread. Reflowable
rendition state survives activity configuration changes through the ViewModel.
Readium's controller exposes current selection (text quote and resource) and
publication-relative locations. Long-term persistence and pinyin reflow accuracy
remain subject to T07/T08; no screen coordinates are used as saved locations.

The adapter denies HTTP fetches. The app does not request INTERNET permission.
Display HTML is transformed lazily: publication scripts, embedded frames, event
handlers, and unsafe script URLs are removed; CSP allows the specific Readium
injected-script path, local content, engine styles/fonts, and no fetch connections.
The virtual hostnames `readium_assets` and `readium_package` cannot appear as CSP
host sources because Chromium rejects underscores. Engine asset rules therefore
use a wildcard host with a constrained path; no Internet permission and the
denying HTTP client prevent actual network access. Readium's
default hyperlink listener ignores external links. The original EPUB is unchanged.
This is a bounded prototype policy, not a claim of general hostile-EPUB support.
HTML chapters above 2 MiB fail to load; arbitrary user-file imports are deferred.

The bundled `reading-sample.epub` is entirely original CC0 fixture material,
generated reproducibly by `scripts/create_sample_epub.py` using standard-library
code. It includes three ordered chapters, simplified/traditional dialogue,
English, emphasis, a supplementary character, a generated PNG, and harmless
scripts whose sentinel text must never appear. No private or downloaded book is
committed. Generate it again with `python3 scripts/create_sample_epub.py`.

Readium is BSD-3-Clause; its notice is bundled in
`app/src/main/assets/notices/readium.txt`. Jsoup is MIT-licensed; its notice is
bundled beside it. Sources: [Readium 3.2.0](https://github.com/readium/kotlin-toolkit/tree/3.2.0)
and [Jsoup](https://jsoup.org/).

Device evidence and known limitations are recorded on issue #5. This decision
must be revisited if the experimental API cannot support translator handoff,
reversible pinyin, or stable locations without extensive patches.
