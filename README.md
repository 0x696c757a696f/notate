# Notate

Handwritten notes for **Onyx Boox** e-ink tablets: notebooks, PDF annotation, interactive HTML and EPUB pages you can
write on, and handouts with formulas and quizzes.

This repository is a fork of [alexdremov/notate](https://github.com/alexdremov/notate). The app was rewritten in `next/`
and replaced the original in place (same application id, so it installs over it and moves the old notes into the new
format on first start). The original app's code is in the git history.

## What it does

- Low-latency pen through the Onyx driver, with a touch fallback on other devices
- Notebooks with paper templates, a whiteboard page, tabs and split view
- PDF annotation and export (PDF, PNG)
- EPUB 3 and offline HTML with handwriting over the page, in a sandbox without network access by default
- Pens, highlighter, cover tape, shapes (draw and hold), three erasers, lasso, text boxes, images, links
- Ruler and protractor, zoom window, scribble to erase, insert space
- Backup and restore, `.notate` packages

## Build

```bash
./gradlew -p next/core test            # pure JVM core, runs anywhere
./gradlew :next:app:assembleDebug      # needs the Android SDK; arm64-v8a only
```

`AGENTS.md` has the rules for changes (performance, power, memory, accessibility, security). CI builds a debug APK for
every pull request; pushing a `v*` tag publishes a signed release.

## Layout

- `next/core/*`: model, geometry, ink, input, document logic, storage. No Android imports; every module has unit tests.
- `next/android/*`: editor, web, PDF, library, platform (Onyx), app.
- `docs/legacy/`: notes on the original app.

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

---

## 🙏 Acknowledgments

- [Onyx Boox SDK](https://github.com/onyx-intl/OnyxAndroidDemo) for E-Ink pen input APIs
- [Notable](https://github.com/Ethran/notable) for inspiration
- [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) for SDK restrictions workaround
