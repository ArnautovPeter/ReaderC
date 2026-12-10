# Initial development backlog

Status: published to GitHub on 2026-12-10 as active issues #2–#14; T02–T14 correspond to those issue numbers. Issue #1 was closed and removed from the milestone because personal environment setup is outside the project backlog. Implementation remains planned.
Repository: `ArnautovPeter/ReaderC`.

GitHub milestones: [M1 — Prove the core reading interaction](https://github.com/ArnautovPeter/ReaderC/milestone/1) and [M2 — Read personal EPUBs comfortably](https://github.com/ArnautovPeter/ReaderC/milestone/2). [View tasks](https://github.com/ArnautovPeter/ReaderC/issues).

The initial publication script is `python3 scripts/publish_backlog.py`. It reuses exact matching titles and stops on conflicting milestone assignments; existing issues are not overwritten or reopened. After publication, maintain task status and discussions on GitHub. This document records the initial plan.

These are issue-ready tasks, not claims of implemented functionality. Use the IDs below for dependencies until GitHub issue numbers exist. Start with M1; do not begin the product work in M2 before the technical gate passes. Tasks are sequential unless their dependencies allow otherwise.

Every task follows root `AGENTS.md`. File budgets include handwritten code, tests, and documentation; generated artifacts are counted separately. Reassess scope before exceeding the budget. Do not close tasks with outstanding required device verification.

## M1 — Prove the core reading interaction

Exit criteria: an installable prototype reads a bundled Chinese EPUB, toggles pinyin, selects original Chinese sentences, launches an installed translator, and returns to a meaningful reading location. A device verification record and an architecture decision establish whether the chosen EPUB engine is suitable.

### T02 — Establish a pinned, reproducible Android build

- **Owner:** build infrastructure.
- **Depends on:** none.
- **Footprint:** target 6–8 handwritten files; Gradle wrapper artifacts separately. Reassess if scaffolding exceeds this.
- **Scope:** one app module, compatible pinned Kotlin/Android/Compose tool versions, Gradle wrapper, minimal manifest and resources, and ignore rules. Record the required JDK and SDK. Verify current tool compatibility rather than selecting versions from memory.
- **Acceptance:** a clean checkout can run the documented wrapper build with installed prerequisites; a debug APK is produced. Local SDK paths, caches, signing credentials, and private content are ignored. Wrapper provenance/checksum configuration is verified. No feature modules or speculative dependency injection framework.
- **Verification:** run the debug assembly and inspect the resulting APK/build output. Document exact commands and prerequisites in a minimal README.
- **Out of scope:** reader integration, navigation framework, app branding, and release signing.

### T03 — Launch a minimal Compose app on Android

- **Owner:** app shell.
- **Depends on:** T02.
- **Footprint:** 2–5 files.
- **Scope:** a minimal activity, theme, and prototype entry screen. Establish lifecycle-aware state only where needed.
- **Acceptance:** debug APK installs and launches on the intended device or emulator; rotation and relaunch do not crash. No database or EPUB logic in the screen.
- **Verification:** assemble, install, launch, and record the target Android version.
- **Out of scope:** library UI, reading preferences, and speculative navigation destinations.

### T04 — Add automated build and validation checks

- **Owner:** build infrastructure.
- **Depends on:** T03.
- **Footprint:** 1–3 files.
- **Scope:** GitHub Actions workflow for the documented debug build, Android lint, and unit tests when present. Use minimal token permissions and pinned dependencies/actions according to the chosen policy.
- **Acceptance:** a pull request or authorized branch push triggers checks using the documented JDK/SDK. CI does not depend on local SDK paths or secrets and does not deploy anything. Failures are visible as failed checks.
- **Verification:** inspect workflow configuration and obtain one successful remote run when authorized access is available. State pending remote verification explicitly if it cannot run.
- **Out of scope:** publishing, release automation, emulator farms, and coverage thresholds.

### T05 — Render a bundled Chinese EPUB through an engine adapter

- **Owner:** reader and EPUB adapter.
- **Depends on:** T03.
- **Footprint:** 4–8 files including a small original or permissively licensed fixture and its provenance.
- **Scope:** integrate a candidate engine, starting with Readium; open a bundled reflowable EPUB containing multiple chapters, Chinese dialogue, mixed Latin text, and an image. Keep engine-specific operations behind the reader boundary. Disable publication-provided scripting and unnecessary external loading while retaining controlled app functionality.
- **Acceptance:** chapter order, text, formatting, and the image render offline; chapters can be navigated; the adapter exposes selection and stable reading-location capabilities needed by later tasks. Unsupported input fails visibly rather than crashing. No broad storage permissions.
- **Verification:** compile and read the fixture on Android. Check chapter transitions and basic selection. Record engine version/license and any integration limitation.
- **Out of scope:** device import, persistent library, full EPUB conformance, and PDF support.

### T06 — Hand selected text to an installed translator

- **Owner:** translation integration; one reader wiring point.
- **Depends on:** T05.
- **Footprint:** 3–6 files.
- **Scope:** launch compatible installed apps through documented Android text-processing intents; offer a share fallback where needed. Handle package visibility and remember no provider until the user chooses one.
- **Acceptance:** a selected Chinese passage reaches the translator exactly once and without markup. The user can choose a compatible app. Missing handlers, cancelled selection, and a removed app do not crash. Returning leaves the book open at the same passage. No translation API key, clipboard monitoring, private activity name, or overlay permission.
- **Verification:** automated intent payload/error-path checks; real-device test with Google Translate. Test Yandex if available and record actual popup/full-screen behavior per installed version. Required baseline is one working installed translator; untested providers must not be advertised as verified.
- **Out of scope:** retrieving translation results into an app-owned popup, automatic translation caching, and sentence boundary detection.

### T07 — Prove pinyin, selection, and location compatibility

- **Owner:** pinyin with a narrow reader integration.
- **Depends on:** T05, T06.
- **Footprint:** 4–8 handwritten files; bundled third-party library assets and notices reported separately.
- **Scope:** evaluate a bundled offline pinyin implementation, initially pinyin-pro if compatible. Annotate only displayed/nearby content using reversible ruby markup or the engine's suitable extension mechanism. Keep publication source unchanged and support turning annotations off.
- **Acceptance:** pinyin toggles without duplicate annotations; original punctuation, images, and mixed text survive. Selected text sent to the translator contains only original content. A stable location can be captured, annotations toggled, and the same passage restored. A representative long chapter remains usable. No broad engine fork is introduced silently.
- **Verification:** deterministic original-text mapping checks; device tests for selection across ruby/line boundaries, toggling, rotation, and translator return. Record measured behavior and limitations. If the engine cannot support this cleanly, produce a bounded alternative evaluation and revise the plan before M2.
- **Out of scope:** perfect pronunciation, name recognition, complete-book eager processing, and production settings UI.

### T08 — Decide the reader architecture from prototype evidence

- **Owner:** architecture documentation and milestone acceptance.
- **Depends on:** T04, T07.
- **Footprint:** 1–2 documentation files; implementation fixes become separate issues.
- **Scope:** record the chosen engine, annotation mechanism, selection mapping, stable-location representation, dependency boundaries, and verified translator behavior. Identify which prototype code is retained and any cleanup required before product work.
- **Acceptance:** M1 exit criteria have recorded evidence. Unsupported capabilities and outstanding verification are explicit. The decision includes alternatives and consequences. Update M2 tasks if prototype evidence invalidates assumptions; do not mark the gate passed with a core interaction still unverified.
- **Verification:** run the full bundled-book flow on the target phone and review the decision against actual code and test results.
- **Out of scope:** a documentation-only claim that the prototype works, a full rewrite, and premature module extraction.

## M2 — Read personal EPUBs comfortably

Exit criteria: import a local book, reopen it from the library, read with optional pinyin, translate a sentence, adjust appearance, and return to the same passage after restarting. Original EPUBs remain intact and reading works in airplane mode.

### T09 — Persist a minimal book catalog

- **Owner:** persistence, consumed through a small library contract.
- **Depends on:** T08.
- **Footprint:** 4–8 files.
- **Scope:** add Room with the minimum book metadata and app-private file reference needed by import. Define authoritative storage ownership without importing EPUB-engine objects into the schema.
- **Acceptance:** catalog entries survive restart; unavailable book files have an explicit state; no destructive migration fallback. Book text and blobs are not stored in the metadata table.
- **Verification:** focused database round-trip/integrity tests and build checks. Export the initial schema for future migration checks.
- **Out of scope:** covers, collections, search, progress, and UI redesign.

### T10 — Import and reopen local EPUBs

- **Owner:** library/import; one reader entry point.
- **Depends on:** T09.
- **Footprint:** 5–8 files; reassess before implementation if import/UI integration needs a split.
- **Scope:** system picker, validated app-private copy, catalog insertion, and a minimal library list that opens imported books through the established adapter.
- **Acceptance:** a selected DRM-free reflowable EPUB survives loss of access to the original source and appears after restart. Cancellation creates no entry. Invalid/unsupported books, failed copies, and insufficient storage leave no successful-looking entry or permanent partial copy. Define duplicate import behavior. Import processing does not block the UI.
- **Verification:** test cancellation and failure cleanup; manually import and reopen several legal sample books. Verify files remain private and no broad storage permission is requested.
- **Out of scope:** recursive folder scanning, internet imports, bulk import, covers, and library organization.

### T11 — Select complete Chinese sentences for translation

- **Owner:** reader selection; existing translation contract remains unchanged where possible.
- **Depends on:** T10.
- **Footprint:** 3–6 files.
- **Scope:** expand a selected passage to a sentence through an explicit user action and retain adjustable handles. Choose the gesture based on prototype behavior rather than assume native long-press can always be replaced cleanly.
- **Acceptance:** Chinese sentence punctuation, dialogue quotes, paragraph boundaries, Latin text, and supplementary Unicode characters are handled without corrupting text. Users can adjust a wrong boundary. With pinyin on, translation receives original Chinese only.
- **Verification:** table-driven boundary tests and on-device selection/translation across paragraphs and ruby annotations.
- **Out of scope:** linguistic parsing, automatic full-chapter translation, and name detection.

### T12 — Restore stable reading progress

- **Owner:** reader session and progress persistence.
- **Depends on:** T10.
- **Footprint:** 4–7 files including any required schema migration.
- **Scope:** save engine-supported locations at sensible intervals/lifecycle events; restore per-book position. Use the location design validated in M1.
- **Acceptance:** reopening after backgrounding, process recreation, or a normal restart returns to the same passage. Pinyin, font changes, rotation, and translator return preserve meaningful location. Stale/invalid locations fall back safely without losing book access. Saving does not require a clean exit.
- **Verification:** location serialization/fallback tests, migration tests if schema changes, and device restart/process recreation scenarios.
- **Out of scope:** cross-device synchronization, bookmarks, and reading statistics.

### T13 — Add persistent reading appearance controls

- **Owner:** reader preferences and pinyin controls.
- **Depends on:** T11, T12.
- **Footprint:** 4–8 files.
- **Scope:** DataStore-backed font size, spacing, theme, and pinyin toggle. Promote the proven prototype integration without broad refactoring. Add dependency notices if the production packaging differs from the prototype.
- **Acceptance:** settings persist and apply consistently without losing position or duplicating annotations. Controls remain usable at large text sizes and with system insets. Turning pinyin off restores ordinary text display. No network download is required for pinyin.
- **Verification:** relevant preference-state checks and device matrix for theme, typography, pinyin, selection, rotation, and progress restoration.
- **Out of scope:** custom font management, advanced typography, onboarding, and name highlighting.

### T14 — Verify the personal-reading release candidate

- **Owner:** release acceptance and documentation.
- **Depends on:** T13 and all preceding M2 acceptance criteria.
- **Footprint:** 1–3 documentation/checklist files. Bugs become separate focused tasks.
- **Scope:** repeatable real-book acceptance pass; document known limitations, installation, and data-storage behavior.
- **Acceptance:** import → read → toggle pinyin → select sentence → translate → return → restart → resume succeeds on the target phone. Reading works in airplane mode. Test simplified/traditional text, long chapters, images, and invalid inputs. Record device/provider versions and unresolved defects; do not call the release verified while a core flow fails.
- **Verification:** documented device results plus a successful automated build/lint/test run. Check final changes against task-size and architectural-boundary rules.
- **Out of scope:** Play Store publication, release signing changes, new features, and broad cleanup.
