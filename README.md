<h1 align="center">Notate</h1>
<p align="center"><b>Handwritten notes for Onyx Boox e-ink tablets</b><br>
Notebooks · PDF annotation · EPUB and HTML you can write on · Handouts with formulas and quizzes</p>
<p align="center"><b>English</b> · <a href="README.zh-CN.md">简体中文</a> · <a href="docs/wiki/Home.md">Wiki</a> · <a href="https://github.com/0x696c757a696f/notate/releases/latest">Download</a></p>

<p align="center"><img src="docs/skins.png" width="92%" alt="The six skins of Notate: Paper, Graphite, Sepia, Blueprint, Forest and Contrast"></p>

## Why Notate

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
2. Open the file and allow the install. It replaces an older Notate in place and moves its notes over the first time it starts.
3. If you used the separate **Notate Next** test app, make a backup there first (Settings, Backup) and restore it in Notate. That app keeps its own data.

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

This repository is a fork of [alexdremov/notate](https://github.com/alexdremov/notate). The app was rewritten in `next/` and replaced the original in place; the original code is in the git history.

## License

MIT, see [LICENSE](LICENSE). Formula typesetting in handouts uses JLaTeXMath (GPL v2 with a linking exception).

## Thanks

- [alexdremov/notate](https://github.com/alexdremov/notate), the app this one grew out of
- [Onyx Boox SDK](https://github.com/onyx-intl/OnyxAndroidDemo) for the e-ink pen APIs
- [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)
- [xnotes-android](https://github.com/shardulvs/xnotes-android) for the ideas behind scribble-to-erase, insert space and cover tape
