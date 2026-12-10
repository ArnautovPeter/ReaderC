# Development backlog

Priority: build the everyday EPUB reader first; add Chinese-learning features afterward. EPUB remains the supported format. Other document formats, accounts, sync and web importing need separate scope decisions.

GitHub issues are authoritative; this file is a compact index. #2/#3 are complete; #4 has a passing, unmerged CI PR. #5 is implemented locally with code checks passing and user interaction testing underway.

## M1 — Read local EPUBs

- [#2: T02 — Establish a pinned, reproducible Android build](https://github.com/ArnautovPeter/ReaderC/issues/2) — closed
- [#3: T03 — Launch a minimal Compose app on Android](https://github.com/ArnautovPeter/ReaderC/issues/3) — closed
- [#4: T04 — Add automated build and validation checks](https://github.com/ArnautovPeter/ReaderC/issues/4) — closed
- [#5: T05 — Render a bundled Chinese EPUB through an engine adapter](https://github.com/ArnautovPeter/ReaderC/issues/5) — open
- [#8: T08 — Confirm the EPUB adapter boundary](https://github.com/ArnautovPeter/ReaderC/issues/8) — open
- [#9: T09 — Persist a minimal book catalog](https://github.com/ArnautovPeter/ReaderC/issues/9) — open
- [#10: T10 — Import and reopen local EPUBs](https://github.com/ArnautovPeter/ReaderC/issues/10) — open
- [#12: T12 — Restore stable reading progress](https://github.com/ArnautovPeter/ReaderC/issues/12) — open
- [#13: T13 — Add reading appearance settings](https://github.com/ArnautovPeter/ReaderC/issues/13) — open
- [#16: Reader navigation and page controls](https://github.com/ArnautovPeter/ReaderC/issues/16) — open

## M2 — Complete the everyday reader

- [#6: T06 — Translate selected text through installed apps](https://github.com/ArnautovPeter/ReaderC/issues/6) — open
- [#11: T11 — Select sentences for translation](https://github.com/ArnautovPeter/ReaderC/issues/11) — open
- [#14: T14 — Verify the everyday EPUB reader](https://github.com/ArnautovPeter/ReaderC/issues/14) — open
- [#17: Search within a book](https://github.com/ArnautovPeter/ReaderC/issues/17) — open
- [#18: Bookmarks and navigation history](https://github.com/ArnautovPeter/ReaderC/issues/18) — open
- [#19: Highlights and notes](https://github.com/ArnautovPeter/ReaderC/issues/19) — open
- [#20: Library organization and book details](https://github.com/ArnautovPeter/ReaderC/issues/20) — open

## M3 — Chinese learning extensions

- [#7: T07 — Add reversible pinyin as a reader extension](https://github.com/ArnautovPeter/ReaderC/issues/7) — open

## Extension boundaries

- Library owns book identity, imported files, collections and catalog state.
- Reader adapter owns rendering, navigation, source-text selection and location mapping; EPUB engine types stay there.
- Progress, search and annotations use book/resource/source-text anchors rather than page coordinates.
- Pinyin is a reversible display transformation. It must preserve mappings to source text used by selection, progress and annotations.
- Translation uses a small Android integration boundary. Read-aloud is deferred.
- Add a boundary when a real feature needs it; do not build a plugin framework or speculative modules.

Work in small usable slices. Test important logic/regressions, use CI for build checks, and let the user perform interactive phone checks.
