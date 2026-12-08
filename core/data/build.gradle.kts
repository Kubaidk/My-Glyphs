plugins {
    alias(libs.plugins.myglyphs.android.library)
}

// Room database, repositories and animation (de)serialization: Phase 2.
android {
    namespace = "io.github.kubaidk.myglyphs.core.data"
}

dependencies {
    api(project(":core:model"))
}
