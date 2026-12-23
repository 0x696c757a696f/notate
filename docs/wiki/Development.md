# Development

Read [`AGENTS.md`](../../AGENTS.md) first: it holds the rules every change follows (performance, power, memory, network, disk, input, UI, accessibility, security).

## Layout

| Path | Contents |
|---|---|
| `next/core/model`, `geometry`, `ink` | Items, strokes, shapes, outlines, shape recognition |
| `next/core/input` | Touch pipeline: palm rejection, gesture classifier, dispatcher |
| `next/core/doc` | Editor, tools, selection, layout, settings |
| `next/core/store` | SQLite document store, codecs, packages |
| `next/core/legacy` | Reader for the original app's files |
| `next/android/platform` | Onyx driver port, device probes |
| `next/android/render` | Tiles, ink renderer, caches |
| `next/android/editor`, `web`, `pdf` | Panes and their chrome |
| `next/android/library`, `app` | Bookshelf, settings, activities |

`next/core` has no Android imports and is tested on the JVM. `next/ci/guards.sh` enforces the module boundaries.

## Build and test

```bash
./gradlew -p next/core test                    # all core tests
next/ci/guards.sh                              # architecture guards
./gradlew :next:app:assembleDebug              # debug APK (Android SDK needed)
./gradlew :next:render:testDebugUnitTest       # Robolectric tests of one Android module
```

Benchmarks print timings and never assert on them: `HotPathBenchmark` (core, per pen sample and per stroke), `StoreBenchmark`, `TilePatchTest` (real rasterizer, in the render module).

## How a stroke reaches the screen

1. The Onyx driver inks the stroke on the panel while the pen moves.
2. `PenSession` filters and simplifies the samples and commits one `Stroke` through `DocumentEditor.apply`.
3. The editor emits a `ContentChange`. When the stroke is on top of everything it overlaps, the change carries it as `appended`.
4. `TileScheduler` patches the tiles under the stroke: it copies the old tile and draws only the new stroke. Any other change redraws the tile.
5. `SaveQueue` writes the edit to SQLite in the background.

## Releases

Pushing a tag `vX.Y.Z` builds the signed APK and publishes a GitHub release. The body is `docs/releases/vX.Y.Z.md` (English and Chinese) followed by the install note in `docs/releases/_install.md`. A tag with a `-` in it is a pre-release. The `build-apk` label on a pull request builds a release APK for testing.

## Skins

A skin is an entry of `Skin` in `next/core/doc`. A unit test checks the contrast of every skin; add a skin there and the settings screen, `Ink` (views) and `Skins` (Compose) pick it up.
