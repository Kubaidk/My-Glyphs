plugins {
    alias(libs.plugins.myglyphs.jvm.library)
}

dependencies {
    api(project(":glyph-api"))

    testImplementation(libs.kotlinx.coroutines.test)
}
