<p align="center"><img src="icon.svg" width="96" alt=""></p>
<h1 align="center">Penvulo</h1>
<p align="center"><b>Handwritten notes for Onyx Boox e-ink tablets</b><br>
Notebooks · PDF annotation · EPUB and HTML you can write on · Handouts with formulas and quizzes</p>
<p align="center"><b>English</b> · <a href="README.zh-CN.md">简体中文</a> · <a href="docs/wiki/Home.md">Wiki</a> · <a href="https://github.com/0x696c757a696f/notate/releases/latest">Download</a></p>

<p align="center"><img src="docs/skins.png" width="92%" alt="The six skins of Penvulo: Paper, Graphite, Sepia, Blueprint, Forest and Contrast"></p>

## Why Penvulo

- **The pen feels like a pen.** Strokes are drawn by the Onyx e-ink driver while you write, then replaced by the stored stroke without a flash.
- **It stays fast on a full page.** A new stroke is painted over what is already on screen; nothing is redrawn that did not change.
- **It is careful with the battery.** No polling while you write, web pages freeze when you are not using them, and the screen refreshes only where it has to.
- **Your notes stay yours.** Everything is stored on the device. Web documents run in a sandbox with no network access unless you allow it. No account, no analytics.

## What you can do

| | |
|---|---|
| **Write** | Ballpoint, fountain, fineliner, pencil, dashed and dotted pens, highlighter (free or straight), eight thickness presets |
| **Erase** | Stroke, partial and lasso erasers, scribble to erase, erase highlighter only, clear page |
| **Shape** | Draw and hold to snap, or pick a shape; fill, ruler and protractor, grid snapping |
| **Study** | Cover tape to hide answers and tap to reveal, handouts from Markdown with formulas and self-checking quizzes |
| **Read** | PDF annotation with outline, EPUB 3 and offline HTML with handwriting on top, find in page |
| **Organise** | Folders, tags, tabs, split view, page grid, templates, insert space |
| **Keep** | Backup and restore, `.notate` packages, export to PDF and PNG |
| **Look** | Six skins, two toolbar sizes, choose which tools the toolbar shows |

## Install

1. Open the [latest release](https://github.com/0x696c757a696f/notate/releases/latest) on the tablet and download the `.apk`.
2. Open the file and allow the install. Penvulo is a separate app (`app.penvulo`): it installs beside Notate and never touches that app's data.
3. Coming from Notate or the Notate Next test app? See [Getting started](docs/wiki/Getting-started.md) for how to bring your notes.

Requirements: Android 8.0 or later, a 64-bit ARM device. Low-latency ink needs an Onyx Boox tablet; on other devices the pen works through the normal touch path.

## Build

```bash
./gradlew -p next/core test            # pure JVM core, runs anywhere
./gradlew :next:app:assembleDebug      # needs the Android SDK; arm64-v8a only
```

| Path | What is in it |
|---|---|
| `next/core/*` | Model, geometry, ink, input, document logic, storage. No Android imports; every module has unit tests. |
| `next/android/*` | Editor, web, PDF, library, platform (Onyx), app. |
| `docs/wiki/` | User guide and developer notes. |
| `AGENTS.md` | Rules for changes: performance, power, memory, accessibility, security. |

Penvulo began as a fork of [alexdremov/notate](https://github.com/alexdremov/notate) and was then rewritten in `next/`; the original code is in the git history. Kotlin packages and the `.notate` file extension keep the old name so existing files still open.

## License

MIT, see [LICENSE](LICENSE). Formula typesetting in handouts uses JLaTeXMath (GPL v2 with a linking exception).

## Thanks

- [alexdremov/notate](https://github.com/alexdremov/notate), the app this one grew out of
- [Onyx Boox SDK](https://github.com/onyx-intl/OnyxAndroidDemo) for the e-ink pen APIs
- [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)
- [xnotes-android](https://github.com/shardulvs/xnotes-android) for the ideas behind scribble-to-erase, insert space and cover tape
