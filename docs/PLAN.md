# Development plan

Each phase ends with something I can run on the phone. Don't start the next phase until I confirm.

## Phase 0 – Project skeleton
- Gradle setup with version catalog, modules from CLAUDE.md, Hilt, Compose, build flavors
  `nothing` / `fake`.
- `.gitignore` (incl. `glyph-nothing/libs/*.aar`), `glyph-nothing/libs/README.md`, MIT LICENSE,
  README stub with "unofficial" disclaimer.
- GitHub Actions workflow: build `fakeDebug` + run unit tests (no SDK needed).
- **Done when:** `fakeDebug` builds and runs in the emulator; CI config is valid.

## Phase 1 – SDK spike (most important, de-risks everything)
- Implement `:glyph-nothing` renderer: init/register/unInit lifecycle, `setAppMatrixFrame`.
- Debug screen: show a static test pattern, play a test animation at selectable FPS
  (e.g. 5/10/20/30), button to stop.
- Test both rendering paths and record results (does it work, correct orientation/brightness,
  FPS, CPU cost) in `docs/SDK_NOTES.md`:
  a) raw `int[]` via `setAppMatrixFrame(int[])` (array size, pixel order, value meaning),
  b) `Bitmap` -> `GlyphMatrixObject` -> `GlyphMatrixFrame.render()` -> `setAppMatrixFrame`.
  **Prefer the Bitmap path if it works.**
- Measure and write findings to `docs/SDK_NOTES.md`: real max FPS, what happens with the
  screen off / app in background, interaction with toys and Nothing's own notification glyphs,
  exact circular LED mask of the 13×13 grid.
- **Done when:** test animation plays on my 4a Pro and SDK_NOTES.md is filled in.
  If findings break assumptions in the plan, stop and discuss.

## Phase 2 – Data model & library
- `:core:model` + `:core:data`: Animation, Frame, Room storage, serialization (+ unit tests).
- Library screen: list, preview (animated 13×13 Compose canvas with circular mask),
  play on matrix, rename, delete, import/export file (share-able JSON).
- A few built-in sample animations.

## Phase 3 – Pixel editor
- Draw/erase with brightness levels, frame timeline (add/duplicate/delete/reorder),
  per-frame duration, onion skin, live preview on the matrix while editing, undo/redo.

## Phase 4 – Video → animation
- `:core:video`: pick video (Photo Picker), trim range, target FPS, position/zoom of the
  circular crop, contrast / gamma / threshold / dithering options.
- Live preview while tweaking, processing off the main thread with progress + cancel.
- Unit tests for the image pipeline (downscale, tone mapping, dithering) on synthetic input.
- Also support GIF input if it's cheap to add.

## Phase 5 – Notification rules
- `NotificationListenerService` + onboarding for the notification access permission.
- Rules: app (package) → animation; optional filters (channel, keyword in title/text),
  priority, repeat count, quiet hours. Rule matching as pure, unit-tested logic.
- Decide (based on Phase 1 notes) whether playback needs a foreground service.

## Phase 6 – Widgets & quick access
- Glance widget: one or more animation buttons, tap = play on matrix.
- Quick Settings tile (play favourite / stop).
- Optional: app shortcuts.

## Phase 7 – Polish & release
- Settings (global brightness, default FPS, enable/disable rules), battery considerations.
- README with GIFs from the real phone, setup guide (downloading the SDK), architecture
  diagram, screenshots.
- Release: source code and build instructions only, no APK (the SDK licence forbids
  redistribution). v1.0 only once the app does what I want from it.

## Ideas for later
Not scheduled; discuss before starting.

- **Scrolling text** on the matrix, also as a notification animation (e.g. the sender's name).
- **Several notifications waiting:** take turns instead of the newest replacing the others.
- **Charging animation** with the battery level.
- **Timer:** a shrinking ring with an animation at the end.
- **Clock as a Glyph Toy** for the always-on display. Try first how AOD toys work on the 4a Pro.
- **Music visualizer.** Needs access to audio or the microphone; may be too fast for the matrix.
- **WebP import** next to GIF.
- **Backup** of all animations and rules in one file.
- **Search GIFs online** (e.g. GIPHY). Postponed: needs internet access, the user's own API key
  and a check whether the terms allow converting and saving the GIFs.
- **Tell a shared reel from a normal DM (Instagram).** Android only says that a notification is
  a message and whether it is from a group, not what the message contains. The notification text
  is the only clue, so a keyword rule (`reel`) works today, but it also matches a message that
  just mentions a reel. A separate kind "Reels and shared posts" could match Instagram's whole
  phrase instead. First needed: the exact text of a real notification, in Czech and English.
  It cannot work if Instagram hides message content in its notifications.
