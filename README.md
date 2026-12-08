# My Glyphs

[![CI](https://github.com/Kubaidk/My-Glyphs/actions/workflows/ci.yml/badge.svg)](https://github.com/Kubaidk/My-Glyphs/actions/workflows/ci.yml)

An unofficial Android app for the **Glyph Matrix on Nothing Phone (4a) Pro**: create your own
animations (pixel editor, video-to-animation converter), map them to notifications and play
them from home-screen widgets or a Quick Settings tile.

> [!IMPORTANT]
> **This is an unofficial hobby project. It is not affiliated with, endorsed by or sponsored
> by Nothing.** "Nothing" and "Glyph" are trademarks of their respective owners and are used
> here only to describe compatibility.

## Status

Early development: **Phase 0 (project skeleton)** is done. The app shows a demo screen with a
13×13 matrix preview and a test animation; it does not drive the real Glyph Matrix yet.
See the [development plan](docs/PLAN.md) for the roadmap.

## The Nothing SDK is not included

Talking to the Glyph Matrix needs Nothing's
[Glyph Matrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit).
Its licence does not allow redistributing the SDK, so it is **not** part of this repository.
The licence also **prohibits commercial use** without Nothing's written permission; this
project is non-commercial.

To build the version that runs on the phone, download the SDK yourself as described in
[`glyph-nothing/libs/README.md`](glyph-nothing/libs/README.md). Everything else builds
without it.

## Building

Requirements:

- Android Studio with support for Android Gradle Plugin 9.1
- Android SDK Platform API 36.1
- JDK 17 or newer (Android Studio's bundled JDK works)

The app has two build flavors:

| Flavor    | Renderer                                       | Needs the SDK |
|-----------|------------------------------------------------|---------------|
| `fake`    | Draws the matrix on screen only (emulator, CI) | no            |
| `nothing` | Drives the real Glyph Matrix                   | yes           |

```
# Build and test without the SDK
.\gradlew assembleFakeDebug testFakeDebugUnitTest

# Build the phone version (SDK in glyph-nothing/libs/)
.\gradlew assembleNothingDebug
```

(On macOS/Linux use `./gradlew`.) In Android Studio, pick the variant in
**Build → Select Build Variant**.

## Project structure

| Module           | Purpose                                                              |
|------------------|----------------------------------------------------------------------|
| `:app`           | Compose UI, navigation, Hilt wiring, flavors                         |
| `:core:model`    | Pure Kotlin data classes (animation, frame)                          |
| `:core:data`     | Storage and serialization *(planned)*                                |
| `:core:video`    | Video → animation pipeline *(planned)*                               |
| `:glyph-api`     | `GlyphRenderer` interface and shared playback logic                  |
| `:glyph-fake`    | Renderer without hardware, for the emulator, tests and CI            |
| `:glyph-nothing` | Renderer on top of the Nothing SDK (the only module that uses it)    |
| `build-logic`    | Gradle convention plugins shared by all modules                      |

## Licence

The code in this repository is released under the [MIT License](LICENSE).
The Nothing Glyph Matrix SDK is not covered by it; it is subject to Nothing's own licence.
