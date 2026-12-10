plugins {
    alias(libs.plugins.myglyphs.android.library)
}

// Video -> frames pipeline: decoding (Android) plus crop, downscale, tone mapping and
// dithering as plain Kotlin that is unit-tested on the JVM.
android {
    namespace = "io.github.kubaidk.myglyphs.core.video"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
}
