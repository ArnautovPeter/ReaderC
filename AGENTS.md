# Project instructions

## Purpose and product scope

Build a maintainable Android app for reading local Chinese EPUBs. Optimize for comfortable reading and changes that are easy to understand, verify, and extend.

Initial scope:
- Import DRM-free, reflowable EPUBs from the device.
- Manage a local library with covers, metadata, sorting, reading status, and collections.
- Read with page/scroll navigation, contents, search, and restored reading position.
- Save bookmarks, highlights, and notes against original publication text.
- Select a sentence, adjust the selection, and send the text to an installed translator.
- Support typography, themes, and reading controls.

Build the everyday EPUB reader before Chinese-learning extensions. Quick-tap Chinese word/character selection and optional pinyin are later features, not prerequisites for the basic reader. Preserve adjustable long-press selection. EPUB-only remains the format scope unless the user explicitly expands it.

Read-aloud, name recognition, and underlining are deferred. Dictionaries, web imports, cloud sync, accounts, translation APIs, subscriptions, and other features are outside the initial scope unless explicitly requested.

Translator integration means handing selected text to an installed Android app. The receiving app controls its presentation; do not promise that every translator opens as a popup. Verify behavior on a device.

## Core engineering rule

Each task must deliver one coherent, reviewable behavior with a small change surface. A normal feature must not require edits scattered throughout the project.

Small file counts are a diagnostic, not permission to create enormous files, hide unrelated work, skip tests, or make abstractions that serve no purpose. If a small feature needs widespread changes, investigate the task boundaries and dependency structure before proceeding.

Prefer a simple modular application over a framework built for hypothetical future features.

## Task and change budgets

Before editing, state:
1. The behavior or problem being addressed.
2. Observable acceptance criteria, including relevant failure behavior.
3. The owning feature or boundary and expected files to change.
4. How the result will be verified.

For straightforward work, a short commentary update is sufficient; do not create a planning document for every change.

Use these default budgets:
- Aim for 1–8 hand-maintained files per task, including tests and documentation.
- At 9–15 files, check whether the task should be split. Explain why each affected area belongs to the same change if it remains together.
- Before exceeding 15 files, pause implementation and revise the scope or design. Prefer independently useful, verifiable steps. Continue when a coherent smaller step is identified; routine replanning does not require user approval.
- A task must not change 30 or more hand-maintained files. Split it or discuss an unavoidable exception with the user before proceeding.

Count added, edited, deleted, and renamed files. Report generated artifacts, dependency lockfiles, and mechanical changes separately; do not use that distinction to conceal architectural spread. Initial scaffolding can produce many generated files, but keep handwritten setup minimal and review the generated footprint.

If a genuine atomic migration cannot fit the budget, explain why a staged migration is unsafe or impractical and propose a concrete exception. Do not silently relax the rule. Do not split work into cosmetic commits or issues merely to disguise one sprawling change.

When unexpected work is discovered, stop expanding the task. Fix an immediate blocker within scope or record a separate follow-up. Preserve the user's original objective.

## Architecture and dependencies

Proposed stack: Kotlin, Jetpack Compose, an existing EPUB engine such as Readium, Room for structured local data, and DataStore for preferences. Validate EPUB engine selection and pinyin integration with a working prototype before treating them as settled architecture.

Keep source-text selection, publication-relative locations, and reversible display transformations behind the reader boundary so future pinyin does not require changes throughout the library, search, progress, or annotations. Do not block basic reader development on a pinyin prototype.

Start with one app module and clear packages. Introduce Gradle modules only when they enforce a useful boundary or solve a demonstrated build or ownership problem. Do not create one module per screen.

Organize code by responsibility and feature. Illustrative ownership boundaries:
- Library: import workflow, book listing, and book management.
- Reader: reading session, chapter presentation, navigation, selection, and progress.
- Translation integration: installed-app discovery and text handoff.
- Pinyin: reading generation and display annotation preparation.
- Persistence: database, preferences, and file-storage implementations.

Adjust names to the actual codebase; do not generate empty packages to match this list.

Dependency rules:
- UI displays state and forwards user actions. Keep database access, EPUB parsing, text processing, and intent construction out of composables.
- Feature logic must not depend on another feature's screens or internal implementation.
- Integrate features through small explicit contracts at their natural boundaries.
- Keep EPUB-engine types inside the reader adapter where practical. Do not leak them across storage and unrelated features by default.
- Keep Android-specific translator behavior behind an integration boundary.
- Share code only when it has real shared meaning. Avoid generic `utils`, `helpers`, or `managers` that collect unrelated behavior.
- Introduce interfaces for replaceable external integrations or meaningful dependency boundaries, not for every class.
- Keep the composition point small: wire dependencies there without placing feature logic in it.
- Do not add a global event bus, plugin framework, generic base-screen hierarchy, or service locator to anticipate unknown requirements.

A typical new feature should change its own package, its tests, and at most a small number of explicit wiring points. Repeated changes across unrelated packages are evidence to revisit the boundary.

## Extending the app

Before adding a feature:
1. Find its owner and the existing extension point.
2. Decide whether it is part of an existing responsibility or deserves a new boundary.
3. Identify state ownership, storage needs, failure behavior, and lifecycle effects.
4. Prefer the smallest explicit integration over changes to every existing screen or model.

When extracting a boundary, do the smallest necessary extraction first and verify existing behavior. Keep broader cleanup separate from the feature. Do not refactor the whole system because a local design needs adjustment.

Record significant decisions in concise architecture decision records under `docs/decisions/`. Explain the problem, chosen approach, alternatives that mattered, and consequences. Create records for lasting decisions such as the EPUB engine or reading-location format, not routine implementation details.

## Reading and text invariants

- Preserve original imported EPUB content. Pinyin is a reversible display transformation, not a destructive rewrite.
- Use stable publication locations supported by the reading engine. Screen coordinates and raw scroll percentages are not sufficient as the sole saved location.
- Adding or hiding pinyin, changing fonts, and changing orientation must preserve a meaningful reading position.
- Map selections back to original Chinese text. Do not send ruby pronunciation text, markup, or duplicate characters to translators.
- Process chapters or bounded chunks lazily. Do not eagerly annotate an entire large book or block the main thread.
- Keep Chinese punctuation, dialogue, mixed Latin text, and supplementary Unicode characters in mind. Do not assume one UTF-16 code unit equals one character.
- Treat sentence detection as fallible and allow users to adjust selections.
- Pronunciation may be ambiguous. Do not claim perfect context-sensitive pinyin or name handling.
- Keep imported books readable without a network connection. Any translator's online or offline capability belongs to that translator.

## Android behavior and data

- Use lifecycle-aware state and Kotlin coroutines with explicit ownership. Avoid unbounded background work and global coroutine scopes.
- Keep file I/O, parsing, database work, and expensive text processing off the main thread.
- Use the system document picker for imports. Prefer app-private copies for dependable library access; handle cancelled selection, missing files, invalid EPUBs, insufficient storage, and interrupted imports.
- Treat EPUBs as untrusted input. Avoid archive path traversal, uncontrolled extraction, and execution of publication scripts. Keep any WebView bridge narrow and unavailable to arbitrary external content.
- Save progress at sensible lifecycle points; do not rely solely on a clean app exit.
- Use explicit database migrations. Never solve a migration problem by silently deleting a user's library or progress.
- Store preferences in one authoritative location and avoid competing copies of state.
- Discover supported translator activities through Android APIs, accounting for package visibility where required. Prefer documented intents; do not rely on private endpoints or hardcoded internal activity names.
- Handle missing translators, unavailable handlers, cancelled handoffs, and return-to-reader behavior gracefully.
- Do not request broad storage or overlay permissions when the task can be completed without them.
- Do not log book text, selected sentences, private file paths, or other user content by default.

## Coding standards

- Follow existing conventions and use descriptive names.
- Prefer small cohesive functions and files. Split by responsibility rather than arbitrary line counts.
- Make state transitions, nullability, and failure cases explicit.
- Handle errors at the layer that can act on them. Avoid broad exception swallowing and success-shaped fallback values.
- Comment on non-obvious constraints and reasoning; do not narrate obvious code.
- Do not add speculative configuration options or abstractions.
- Do not mix behavior changes with unrelated formatting, renaming, dependency upgrades, or cleanup.
- Check actual library documentation and the installed version. Do not invent APIs or copy examples without confirming compatibility.
- Pin dependency versions; avoid dynamic versions. Add dependencies only for a concrete need and check their license and maintenance suitability.

## Verification

Choose checks according to the risk and behavior changed. Do not add tests that merely repeat implementation details.

Prefer one relevant verification pass after edits settle; repeat checks when new changes or failures justify it. Keep documentation and task updates concise. The user handles interactive phone testing unless they request automation; code checks must not be described as verified device behavior.

Use automated tests for important deterministic behavior such as:
- Sentence boundaries and original-text selection mapping.
- Pinyin annotation handling, including punctuation and ambiguous readings where supported.
- Reading-location serialization and restoration logic.
- Persistence and schema migrations.
- Translation intent payloads and unavailable-handler behavior.

Use device or emulator checks for:
- EPUB rendering, pinyin layout, text selection, and typography.
- Translator presentation and return to the reader.
- Rotation, backgrounding, reopening, and process recreation when relevant.
- File picking and real import behavior.

Keep a small, legally usable EPUB fixture collection covering simplified and traditional Chinese, long chapters, images, and unusual formatting. Do not commit private or copyrighted books without permission.

For each task, run the relevant tests and compile the affected app configuration. Run applicable lint or static checks using the commands established in the repository. If no tooling exists yet, establish a minimal reproducible build before feature work.

Automated CI should build the app and run the established automated checks. Device-only verification must be reported separately. A successful build does not prove that translator popups or reading interactions work.

Never claim checks passed unless they actually ran. If tools or a device are unavailable, state exactly what remains unverified and provide the shortest useful verification procedure. Do not repeatedly rerun unrelated checks without a reason.

## GitHub workflow

Keep the workflow lightweight for a solo maintainer.

Keep personal development-environment problems out of GitHub issues and milestones. Editor configuration, machine-specific SDK setup, local authentication, and session permissions are handled locally. Repository-wide reproducible builds, documented prerequisites, and CI remain valid project tasks.

Use an issue for substantive features, bugs, and architectural changes. A useful issue contains:
- Problem and intended user-visible result.
- In-scope and out-of-scope behavior.
- Acceptance criteria and failure cases.
- Owning boundary, expected change footprint, and verification plan.

Group issues into milestones that produce a usable app. Avoid a large backlog of speculative features.

Work on a focused branch when Git is available. Do not overwrite unrelated user changes. Inspect the working tree before editing and the final diff before finishing.

Create commits and pull requests only when authorized by the user's workflow. Never merge, push, publish, or change remote project settings without authorization. Do not let absent GitHub access prevent local implementation or verification.

A pull request should explain the problem, resulting behavior, validation, and relevant limitations. Link its issue when available. A solo pull request is a review artifact, not independent approval.

Do not mark an issue complete merely because code exists. Acceptance criteria must be verified or the remaining verification must be explicitly acknowledged as pending.

## Agent working process

1. Read applicable instructions and inspect the relevant existing code before proposing changes.
2. Check the working tree and respect unrelated edits.
3. Describe the focused task, expected footprint, and verification.
4. Implement the smallest complete change using existing patterns where sound.
5. Reassess if the footprint grows or a boundary proves unsuitable.
6. Review the diff for unrelated changes, accidental coupling, generated noise, and missing failure handling.
7. Run appropriate checks and report actual results.

Proceed autonomously with routine reversible decisions within the requested scope. Ask for clarification when a material product decision cannot be inferred, or when an unavoidable exception to the change budget needs approval. Do not create repeated approval gates for normal coding work.

Do not delegate to sub-agents unless explicitly requested by the user.

Completion reports should briefly state:
- What changed and why.
- Which boundary owns the behavior and the number of hand-maintained files changed.
- What was verified and what remains unverified.
- Any important limitation or follow-up.

Keep documentation aligned with implemented behavior. Clearly distinguish proposals, prototypes, and verified capabilities. These instructions are safeguards for maintainable work, not a substitute for understanding and testing the code.
