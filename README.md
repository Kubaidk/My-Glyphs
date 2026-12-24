# My Glyphs

[![CI](https://github.com/Kubaidk/My-Glyphs/actions/workflows/ci.yml/badge.svg)](https://github.com/Kubaidk/My-Glyphs/actions/workflows/ci.yml)

An unofficial Android app for the **Glyph Matrix on Nothing Phone (4a) Pro**: create your own
animations (pixel editor, video and GIF converter), map them to notifications and play
them from a home-screen widget or a Quick Settings tile.

> [!IMPORTANT]
> **This is an unofficial hobby project. It is not affiliated with, endorsed by or sponsored
> by Nothing.** "Nothing" and "Glyph" are trademarks of their respective owners and are used
> here only to describe compatibility. The project is **non-commercial**.

| Heartbeat | Pulse | Spinner |
|:---:|:---:|:---:|
| ![Heartbeat](docs/media/heartbeat.gif) | ![Pulse](docs/media/pulse.gif) | ![Spinner](docs/media/spinner.gif) |

<sub>The sample animations as the app sends them to the matrix: rendered from the animation
data with [`tools/render_gifs.py`](tools/render_gifs.py), not filmed from the phone.</sub>

## Features

- **Library** of animations with live previews, rename, delete, import/export as
  `.myglyphs.json` files. Three sample animations to start with.
- **Ready-made glyphs**: 15 built-in animations (envelope, typing bubble, ringing phone, bell,
  heart, …) to try on the matrix and add to the library.
- **Scrolling text**: type a message and it moves across the matrix, including accented letters.
- **Battery level** on the matrix when you connect a charger (off by default).
- **Timer** from 5 seconds to an hour: a ring that empties, then flashes and sounds.
- **Music**: bars or a pulse that move with the music while the phone lies face down, only for
  the music apps you choose. Android requires the microphone permission and notification access
  for this; nothing is recorded or stored.
- **Volume indicator** in four looks, or made from any animation in the library.
- **Clock** as an always-on Glyph Toy, chosen in the phone's Glyph settings.
- **Pixel editor** for the 13×13 matrix: four brightness levels and an eraser, lines by
  dragging, frame timeline (add, duplicate, delete, reorder), per-frame duration, onion skin,
  undo/redo and a live preview on the matrix while you draw.
- **Video → animation**: pick a video, trim up to 30 s, choose 5–30 fps, then position and zoom
  the circular crop and tune brightness, contrast, gamma and the tone mode (grayscale,
  threshold, ordered dithering, error diffusion) with a live result preview.
  By default the converter finds the subject, fits it into the circle and turns the background
  off, because a lit background makes everything unreadable on 13×13.
- **GIF → animation**: the same tools for GIFs, keeping the original timing of the frames.
- **Share to My Glyphs**: send a GIF, a video or an exported animation from any app with its
  Share button, or share your own animations the same way. The app itself needs no internet
  access.
- **Notification rules**: "when app X posts a notification, play animation Y", separately for
  direct messages, group messages, incoming calls and everything else, optionally only from one
  person. Each rule plays its animation once, several times, until you look at the phone, or as a reminder every few minutes. Animations of several waiting notifications take turns. Calls loop until you answer, decline, or pick up a face-down phone and look at it.
  Advanced: keyword, notification channel, priority and quiet hours. Notification content is
  only used for matching; it is never stored or logged. Which kind a notification is depends
  on how the app labels it; the list of latest reactions shows that and why a rule did or did
  not play.
- **Quick access**: a home-screen widget with your favourite animations, a Quick Settings tile
  that plays/stops your first favourite, and launcher shortcuts.
- **Settings**: global matrix brightness, default video frame rate, a master switch for the
  notification rules, battery optimisation status.

## Status

| Part                                   | Emulator (`fake`) | On the phone |
|----------------------------------------|:-----------------:|:------------:|
| Playing animations on the Glyph Matrix | ✓                 | ✓            |
| Library, import/export                 | ✓                 | ✓            |
| Ready-made glyphs                      | unit tests only   | not yet      |
| Scrolling text                         | unit tests only   | not yet      |
| Battery level when charging            | unit tests only   | not yet      |
| Timer                                  | unit tests only   | ✓            |
| Music visualizer                       | unit tests only   | ✓            |
| Volume indicator                       | unit tests only   | ✓            |
| Clock (Glyph Toy)                      | not available     | ✓            |
| Pixel editor                           | ✓                 | ✓            |
| Video → animation                      | ✓                 | ✓            |
| GIF → animation                        | unit tests only   | ✓            |
| Sharing into the app                   | unit tests only   | ✓            |
| Sharing animations from the library    | unit tests only   | not yet      |
| Notification rules per app             | ✓                 | ✓ (also with the screen off) |
| Rules for messages, calls and senders  | unit tests only   | not yet      |
| Quick Settings tile                    | ✓                 | ✓ (also in the background and with the screen off) |
| Widget                                 | ✓                 | ✓            |
| Launcher shortcuts                     | ✓                 | not yet      |
| Global brightness                      | unit tests only   | ✓            |

Playing from the background works: tile and notification rules start animations with the app
closed and with the screen off. Hardware findings are collected in [`docs/SDK_NOTES.md`](docs/SDK_NOTES.md), the
roadmap is in [`docs/PLAN.md`](docs/PLAN.md).

No release APK is published yet. The phone version contains Nothing's SDK, which may not be
redistributed (see below), so for now you build it yourself.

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

## Setting it up on the phone

1. Put the SDK into `glyph-nothing/libs/` (see above) and install the `nothingDebug` variant,
   e.g. with **Run** in Android Studio or
   `.\gradlew installNothingDebug` with the phone connected over USB or wireless debugging.
2. Open the app and play a sample animation from the library to check that the matrix lights
   up.
3. For notification rules: open the **Notifications** tab → **Open settings** and allow
   notification access. If the switch is greyed out (apps installed outside a store), go to
   **App info → ⋮ → Allow restricted settings** first.
4. For reliable rules, widget and tile, consider turning battery optimisation off for the app
   (**Settings** tab → **Open battery settings**).
5. Add the widget from the home screen's widget list and the tile from the Quick Settings
   edit screen. Both use the animations you mark as favourites in the library.

## Architecture

```mermaid
flowchart TD
    app[":app<br/>Compose UI, ViewModels, notification listener,<br/>widget, tile, Hilt wiring"]
    data[":core:data<br/>Room (animations, rules), DataStore<br/>(favourites, settings), file format"]
    video[":core:video<br/>video frames → 13×13 animation"]
    model[":core:model<br/>pure Kotlin: Animation, Frame, rules"]
    api[":glyph-api<br/>GlyphRenderer + shared playback loop"]
    fake[":glyph-fake<br/>no hardware"]
    nothing[":glyph-nothing<br/>Nothing SDK"]

    app --> data
    app --> video
    app --> api
    data --> model
    video --> model
    api --> model
    fake --> api
    nothing --> api
    app -. "fake flavor" .-> fake
    app -. "nothing flavor" .-> nothing
```

The app only knows the `GlyphRenderer` interface. Which implementation it gets is decided by
the build flavor in dependency injection, so everything except `:glyph-nothing` builds and is
tested without the SDK (that is what CI does). The app keeps its own animation format
(13×13 brightness values 0–255 per frame, with durations and a loop flag); converting it to
what the hardware expects is the renderer's job.

| Module           | Purpose                                                              |
|------------------|----------------------------------------------------------------------|
| `:app`           | Compose UI, navigation, notification listener, widget, tile, flavors |
| `:core:model`    | Pure Kotlin data classes (animation, frame, notification rule)       |
| `:core:data`     | Room database, DataStore, animation file format                      |
| `:core:video`    | Video → animation pipeline (crop, downscale, tone mapping, dithering)|
| `:glyph-api`     | `GlyphRenderer` interface and shared playback logic                  |
| `:glyph-fake`    | Renderer without hardware, for the emulator, tests and CI            |
| `:glyph-nothing` | Renderer on top of the Nothing SDK (the only module that uses it)    |
| `build-logic`    | Gradle convention plugins shared by all modules                      |
| `tools/`         | Helper scripts, e.g. rendering animations to GIFs for this README    |

Tech: Kotlin, Jetpack Compose (Material 3), MVVM with StateFlow, Hilt, Room, DataStore,
Coroutines/Flow, kotlinx.serialization, Glance, JUnit + Turbine.

## Licence

The code in this repository is released under the [MIT License](LICENSE).
The Nothing Glyph Matrix SDK is not covered by it; it is subject to Nothing's own licence.
