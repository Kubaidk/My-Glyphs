# Nothing Glyph Matrix SDK

This folder must contain **`glyph-matrix-sdk-2.0.aar`**. It is not part of this repository:
the SDK's licence (Glyph SDK End User License Agreement) does not allow redistributing it,
and `*.aar` files here are git-ignored.

## How to get it

1. Open the official kit: <https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit>
2. Download `glyph-matrix-sdk-2.0.aar` from the repository root.
3. Read its `LICENSE.md`. Among other things it **prohibits commercial use** without
   Nothing's written permission.
4. Copy the file into this folder: `glyph-nothing/libs/glyph-matrix-sdk-2.0.aar`.

## Building without the SDK

Only the `nothing` build flavor needs the SDK. Everything else, including CI, builds and tests
with the `fake` flavor, which renders the matrix on screen instead of on the phone:

```
.\gradlew assembleFakeDebug testFakeDebugUnitTest
```
