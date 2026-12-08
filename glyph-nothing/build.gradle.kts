plugins {
    alias(libs.plugins.myglyphs.android.library)
}

android {
    namespace = "io.github.kubaidk.myglyphs.glyph.nothing"
}

// The SDK may not be redistributed, so it is not in git (see libs/README.md).
// compileOnly: AGP refuses a direct local .aar dependency in a library module; the app adds
// the same file as runtimeOnly for the `nothing` flavor.
val glyphSdk = file("libs/glyph-matrix-sdk-2.0.aar")

dependencies {
    api(project(":glyph-api"))
    // Only when present: a missing file breaks Android Studio sync ("Null extracted folder").
    if (glyphSdk.exists()) compileOnly(files(glyphSdk))
}

// Fail early with a helpful message instead of "unresolved reference" errors.
// Runs only when this module is built, i.e. for the `nothing` flavor of the app.
tasks.named("preBuild") {
    val sdk = glyphSdk
    doFirst {
        if (!sdk.exists()) {
            throw GradleException(
                "Nothing Glyph Matrix SDK not found at $sdk. " +
                    "Download it as described in glyph-nothing/libs/README.md, " +
                    "or build the `fake` flavor instead (e.g. assembleFakeDebug).",
            )
        }
    }
}
