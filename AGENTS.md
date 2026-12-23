# AGENTS.md

Rules for any agent (or person) changing this repository. Read this before the first edit and follow it.

## What this is

Penvulo (formerly Notate; application id `app.penvulo`, Kotlin packages still `app.notate`) is a handwriting note app for Onyx Boox e-ink tablets (reference device: Boox Note X): notebooks, PDF annotation,
interactive HTML/EPUB pages, handouts with formulas and quizzes.

- `next/` is the app (it was built beside the original Notate as "Notate Next"; the directory kept its name).
  - `next/core/*` is pure JVM Kotlin (model, geometry, ink, input, doc, render logic). No Android imports. Everything here must have unit tests.
  - `next/android/*` is the Android layer (editor, web, pdf, library, platform, app). Views, no Compose in the editor.
- The original app (`app/`) was removed at the cutover. Its notes are read by `next/core/legacy` and moved over on first
  start (`LegacyLocalMigrator`); keep that path working.

## Before you change anything

1. Read the code that the change touches, completely. Do not guess from names.
2. Never ask the user to test on the device to find a cause. Find it by reading code and by tests. One discriminating
   question at most, and only when the code cannot decide.
3. For UI and tool behaviour, look up how GoodNotes, Notability or Apple Notes do it today and cite it. Do not invent a
   pattern when a mature one exists.
4. Say plainly what was verified (which test, which run) and what was not (the device).

## Build and test

- Core: `./gradlew -p next/core test` (one module: `./gradlew -p next/core :input:test`). Runs anywhere.
- Android modules compile only where the Android SDK is available (GitHub Actions workflow `CI`).
- Architecture guards: `next/ci/guards.sh`.
- Every behaviour change in `next/core` comes with a test that fails without it. Never skip or disable a test to get green.
- Maven Central may answer 429; the Google mirror is first in `settings.gradle.kts`. Retry, do not remove repositories.

## Performance

- Nothing per frame or per pen point may be worse than O(log n) in the number of pages or items. Use the spatial index,
  binary search over page offsets, id maps. No linear scans of all pages or all items on scroll, pan, zoom or pen move.
- No allocation per pen point in the ink path. No work on the main thread that can take more than a frame: decode,
  PDF rasterising, file and database access go to background dispatchers.
- Bounded caches only (tile caches have byte or count limits). Cancel work for content that scrolled away.
- E-ink: every screen change costs a refresh. Do not redraw what did not change, no animations, no periodic timers while
  idle. A hidden or idle pane must do no work (web pages are frozen).
- Never toggle the Onyx pen driver or refresh the panel while a stroke is in progress.

## Power: CPU, GPU, battery

Battery life is a product requirement, not a nice-to-have. The device is an e-ink tablet that should last days.

- Idle means zero: with nothing changing on screen there are no timers, no polling, no animation frames, no periodic
  redraws, no wake locks. Use events and one-shot delayed callbacks that are removed when no longer needed.
- Draw only what changed: invalidate the dirty rectangle, not the view. Render page content into cached tiles once and
  reuse them when panning; never re-rasterise a tile whose content and zoom level did not change.
- Coalesce: several changes in one frame cause one redraw and one panel refresh. Debounce work that follows scrolling,
  zooming and typing (render after the gesture settles).
- CPU: heavy work off the main thread, on a bounded pool (never more threads than cores), cancelled as soon as its
  result is no longer needed. No busy waiting, no `sleep` loops. Prefer O(1) and O(log n) structures, and reuse buffers,
  paints and paths instead of allocating in draw and input paths (garbage collection costs power too).
- GPU: no continuously rendering surfaces. No hardware layers, blurs, shadows or alpha animations in the editor. A
  `SurfaceView` or GL surface renders on demand only. Bitmaps are sized to what is shown, not to the source.
- Web pages are the most expensive content: freeze JavaScript timers, animations and `requestAnimationFrame` when the
  pane is hidden, when the window is stopped, while the pen writes and after a period without touch. Never keep a
  hidden WebView running.
- I/O: batch and debounce saves; no writes while nothing changed. No network unless the user asked for it.
- A feature that needs a recurring wake-up, a foreground service or a wake lock needs the owner's agreement first.
- When a change can affect power, say in the PR what runs when the app is idle after it.

## Memory

- Every cache has a hard limit in bytes or entries and an eviction rule (tiles, backgrounds, images, geometry, text
  layouts). A cache without a limit is a leak.
- Hold in memory only the pages in or near view. Page content, bitmaps and PDF pages of pages that scrolled away are
  released; a long document must not cost more memory than a short one.
- Bitmaps: decode at the size shown (`inSampleSize`, region decoding for large images), reuse and recycle, never keep
  a full-resolution source next to its scaled copy.
- Streams, not whole files: imports, exports, backups and large HTML are read and written in chunks.
- Release on `onTrimMemory` and when a pane is hidden or closed: drop caches, cancel jobs, unregister listeners. No
  static references to views, activities or panes.
- No per-point or per-frame allocation; primitive arrays instead of boxed collections for stroke data.

## Network

- The app works fully offline. Nothing may depend on a connection to open, edit, save or export a document.
- No request unless the user started it (sync, import from a URL, a link they tapped). No analytics, no update checks,
  no remote fonts or scripts.
- Web documents load from local storage; requests to other origins are blocked unless the user allowed them for that
  document.
- When there is a transfer: HTTPS only, timeouts, bounded retries with backoff, resumable and cancellable, on unmetered
  networks unless the user chose otherwise, never on the main thread, and never while the device should be idle.
- Certificates are validated. No credentials, tokens or document content in URLs or logs.

## Disk

- Saving is crash-safe: write to a temporary file or a transaction and switch atomically. A power cut at any moment
  leaves either the old or the new state, never a broken document.
- Write only what changed (per-page or per-item deltas in the document database), batched and debounced. No rewriting
  of a whole document for one stroke, and no writes while nothing changed. Flash wear and battery both count.
- All file and database access happens off the main thread.
- Keep storage bounded: temporary files are removed, thumbnails and render caches live in the cache directory with a
  size limit, deleted pages and imported sources do not leave orphans.
- Before a large write (import, export, backup) check free space and fail with a clear message instead of half a file.
- Schema and file format changes are versioned and migrate old data; never drop user data to migrate.
- User documents stay in app storage or a location the user picked. Paths from imported archives are validated
  (no traversal outside the target directory).

## Input

- The pen writes, fingers move the page. A wrongly rejected finger drag is worse than a wrongly accepted one when no
  pen is around.
- Gesture and palm logic lives in `next/core/input` and is decided per gesture. Thresholds are named constants with a
  comment that says why.

## UI and UX

- App UI text is English only. Toolbar buttons are icons, not text labels.
- Black and white first: states must be readable without colour or grey levels (selected = inverted tile, not a tint).
- Icons: one outline set, 24 px grid, 1.7 px round stroke, in `next/android/editor/src/main/res/drawable`.
- Touch targets at least 48 dp. Options of the active tool live on the second toolbar row; a second tap on a selected
  slot edits it.
- Destructive actions are undoable or ask first.

## Accessibility

- Every interactive view has a `contentDescription`; a long press shows the same text as a tooltip.
- A disabled control stays focusable and explains why it is unavailable.
- Text in `sp`, contrast black on white, no information carried by colour alone.
- Sliders also offer step buttons; no gesture is the only way to reach a function.

## Security and privacy

- Web content is untrusted: the WebView sandbox stays (no file access from pages, no universal access, JavaScript
  bridge methods validate their input and expose no file paths or document data beyond the page's own).
- Scripts injected into pages give the page no new power: nothing they expose may read or change anything outside the
  page itself, they hold no secrets, and they accept messages only from the parent frame. (A WebView has no isolated
  world, so the page can see injected globals; design for that.)
- Imported files (PDF, HTML, ZIP, Markdown, images) are untrusted: guard against path traversal, size and
  decompression bombs, and malformed input; never execute or load code from them.
- No network access unless the user asked for it. No analytics. Never log document content or personal data.
- No secrets in the repository. Do not weaken signing, R8 or permission settings.

## Code

- Kotlin. Comments say why, not what. Match the style of the file you are in.
- UI, ink and toolbar code stays Kotlin. Rust only for compute-heavy modules without UI, called per object, not per point.
- Persisted state (`ToolState`, document model, settings) only gains fields with defaults; old data must still load.
- Do not add a dependency without stating its licence and size.

## Git and pull requests

- Work on the branch you were given. Never push to `main`. Merging needs the owner's explicit word.
- One commit per logical change. The message says what was wrong and what changed, in plain English.
- The PR description lists what was verified and what was not.
