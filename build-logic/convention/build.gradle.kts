plugins {
    `kotlin-dsl`
}

group = "io.github.kubaidk.myglyphs.buildlogic"

dependencies {
    // compileOnly: the plugins themselves are put on the classpath by the root build script,
    // here we only need their APIs to compile against.
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = libs.plugins.myglyphs.android.application.get().pluginId
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = libs.plugins.myglyphs.android.library.get().pluginId
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = libs.plugins.myglyphs.android.compose.get().pluginId
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("jvmLibrary") {
            id = libs.plugins.myglyphs.jvm.library.get().pluginId
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("hilt") {
            id = libs.plugins.myglyphs.hilt.get().pluginId
            implementationClass = "HiltConventionPlugin"
        }
    }
}
