plugins {
    alias(libs.plugins.myglyphs.android.library)
}

// Video -> frames pipeline (decode, circle crop, downscale, tone mapping, dither): Phase 4.
android {
    namespace = "io.github.kubaidk.myglyphs.core.video"
}

dependencies {
    api(project(":core:model"))
}
