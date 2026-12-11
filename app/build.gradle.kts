plugins {
    alias(libs.plugins.myglyphs.android.application)
    alias(libs.plugins.myglyphs.android.compose)
    alias(libs.plugins.myglyphs.hilt)
}

android {
    namespace = "io.github.kubaidk.myglyphs"

    defaultConfig {
        applicationId = "io.github.kubaidk.myglyphs"
        versionCode = 1
        versionName = "0.1.0"
    }

    // Which GlyphRenderer the app uses: `fake` draws on screen only (emulator, CI),
    // `nothing` drives the real Glyph Matrix and needs the SDK in glyph-nothing/libs/.
    flavorDimensions += "renderer"
    productFlavors {
        create("fake") {
            dimension = "renderer"
            applicationIdSuffix = ".fake" // installable next to the real app
            versionNameSuffix = "-fake"
        }
        create("nothing") {
            dimension = "renderer"
            // Android Studio's default variant (Run installs the phone version); CI and
            // command-line tasks name the fake variant explicitly.
            isDefault = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

val glyphSdk = rootProject.file("glyph-nothing/libs/glyph-matrix-sdk-2.0.aar")

dependencies {
    implementation(project(":glyph-api"))
    implementation(project(":core:data"))
    implementation(project(":core:video"))
    "fakeImplementation"(project(":glyph-fake"))
    "nothingImplementation"(project(":glyph-nothing"))
    // :glyph-nothing only compiles against the SDK; the app packages it into the APK.
    // Only when present, a missing file breaks Android Studio sync.
    if (glyphSdk.exists()) "nothingRuntimeOnly"(files(glyphSdk))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    testImplementation(project(":glyph-fake")) // for unit tests of every flavor
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
