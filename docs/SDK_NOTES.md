# Glyph Matrix SDK notes (Phase 1)

Measured facts about the Nothing Glyph Matrix SDK on **Phone (4a) Pro**. Everything here was
found through the SDK's public API and by looking at the LEDs (the SDK licence forbids
reverse engineering). "TBD" = not measured yet.

Tool: the `nothingDebug` build of the app opens the **Glyph Matrix SDK test** screen
(patterns, FPS, render modes, timing stats, *Run diagnostics*). Logcat tag:
`NothingGlyphRenderer`.

## Test device

| | |
|---|---|
| Model | A069P (`FroggerPro`) |
| OS | Android 16 (API 36), build `B4.1-260907-1153` (2026-09-07) |
| System ≥ 20250801 (needed by `setAppMatrixFrame`) | yes |
| SDK | `glyph-matrix-sdk-2.0.aar`, package `com.nothing.ketchum`, `minSdk` 33 |

## API facts (from public class signatures)

- `GlyphMatrixManager.register(String)` returns `boolean`: we treat `false` as an error.
- Not in the README but public: `turnOff()`, `setGlyphMatrixTimeout(boolean)`,
  `GlyphMatrixFrame.Builder.addTop/Mid/Low(int[])`, `GlyphMatrixObject.Builder.setReverse()`,
  text/marquee helpers, `GlyphMatrixUtils` (bitmap → matrix conversion, grayscale...).
- The official example project declares `<meta-data android:name="NothingKey"
  android:value="test"/>`; the README does not mention it. We declare it too
  (`glyph-nothing/src/main/AndroidManifest.xml`). Is it required? TBD.

## Behaviour off-device (emulator)

- `Common.getDeviceMatrixLength()` returns **0** and `Common.is25111p()` is `false`;
  `Glyph.DEVICE_25111p_MATRIX_LENGTH` is 13. So the runtime length cannot be the only source
  of the matrix size; we keep `MATRIX_SIZE = 13` for the (4a) Pro.
- `init()` never calls back (no Glyph service): the renderer times out after 5 s and shows
  "Glyph service did not connect"; the next play tries again. No crash.

## Checklist

### 1. Connection
- [ ] Does `init` → `onServiceConnected` → `register(DEVICE_25111p)` succeed? (Diagnostics:
      "Connection: Ready")
- [ ] Without `NothingKey`: does it still work?

### 2. Frame format (raw `int[]` via `setAppMatrixFrame`)
Use patterns *Orientation*, *Gradient*, *Row scan* with render mode **int[] 0–255**.
- [x] Is anything shown at all with a 169-element array? **Yes** (2026-12-09, Phase 2 library
      samples Heartbeat / Pulse / Spinner played with the default raw 0–255 mode: shapes are
      shown correctly, heart upright with the tip at the bottom → row-major, y down, not
      mirrored. Orientation pattern itself still to be checked.)
- [ ] Orientation: is the "L" upright and not mirrored? (Expected: vertical bar on the left,
      foot at the bottom going right, single dot top right.)
- [ ] Row scan: does it go top → bottom, one full row at a time?
- [ ] Gradient: dark left → bright right? Is 255 full brightness, or does **int[] ×16**
      (0–4080) look brighter (12-bit range)?

### 3. Bitmap path (`Bitmap → GlyphMatrixObject → GlyphMatrixFrame.render()`)
Diagnostics prints what `render()` returns for single white pixels.
- [ ] `render()` array size for a 13×13 bitmap: TBD
- [ ] Index and value for pixel (1,0) and (0,1) → pixel order and value scale: TBD
- [ ] Same patterns with render mode **Bitmap → Object**: identical to raw? TBD
- [ ] Decision: which path do we use? (Plan: prefer Bitmap if it works.)

### 4. LED mask
- [ ] *All on*: photo of the matrix. Which cells of the 13×13 grid have an LED? Count: TBD
      (believed 137). Write the mask as 13 rows of `#`/`.`.

### 5. Frame rate
*Orbiting dot*, each FPS setting, raw path. Read the stats line (achieved fps, SDK call time).
| Requested | Achieved fps | SDK call avg / max ms | Looks smooth? |
|---|---|---|---|
| 5 | TBD | TBD | TBD |
| 10 | TBD | TBD | TBD |
| 20 | TBD | TBD | TBD |
| 30 | TBD | TBD | TBD |
| max | TBD | TBD | TBD |

### 6. Background / screen off
Measured 2026-12-11 with the Quick Settings tile (Phase 6), app not in the foreground, no
foreground service:
- [x] App in the background (Home), started from the tile: plays.
- [x] Started from the tile on the lock screen and with the screen off: the matrix lights up,
      several times in a row (observed by eye; the log kept only one `play` line).
- [ ] Notification rule firing with the screen off (listener service, Phase 5): TBD
- [ ] How long a looping animation keeps playing with the screen off / whether the process gets
      killed: TBD
- [ ] Does the matrix switch itself off after some time (timeout)? Does
      `setGlyphMatrixTimeout(false)` change that? TBD

### 7. Interaction with the system
- [x] Glyphs turned off in the phone's settings (2026-12-24): `register()` and
      `setAppMatrixFrame()` succeed without an error, but nothing lights up. The undocumented
      global setting `led_effect_enable` was 0 then and 1 once the matrix worked again; the app
      reads it to warn the user. Which switch clears it (main switch, bedtime schedule, battery
      saver) was not tested separately.
- [x] The phone's own volume indicator uses the global setting
      `led_effect_volume_indicator_enable` (1 = on). It holds the matrix for 3 s after each change,
      but frames sent with `setAppMatrixFrame` cover it.
- [ ] Glyph Button press while playing: toy carousel takes over? Does our animation come back
      afterwards?
- [ ] Incoming notification while playing (Nothing's own notification glyphs): who wins?
- [ ] After *Stop* (`closeAppMatrix()`), is the matrix really off / back to the toy?

## Decisions for later phases
TBD after the measurements (frame format converter, render path, max FPS for the video
converter, whether playback needs a foreground service).
