package io.github.kubaidk.myglyphs.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import java.time.Duration
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/** Single source of truth for SDK levels and the JVM target of every module. */
internal object ProjectConfig {
    const val COMPILE_SDK = 36
    const val COMPILE_SDK_MINOR = 1
    const val TARGET_SDK = 36
    const val MIN_SDK = 34
    val JAVA_VERSION: JavaVersion = JavaVersion.VERSION_17
    val JVM_TARGET: JvmTarget = JvmTarget.JVM_17
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Settings shared by the app and all Android library modules. */
internal fun Project.configureAndroidCommon(extension: CommonExtension) {
    extension.apply {
        compileSdk {
            version = release(ProjectConfig.COMPILE_SDK) {
                minorApiLevel = ProjectConfig.COMPILE_SDK_MINOR
            }
        }
        defaultConfig.minSdk = ProjectConfig.MIN_SDK
        compileOptions.sourceCompatibility = ProjectConfig.JAVA_VERSION
        compileOptions.targetCompatibility = ProjectConfig.JAVA_VERSION
    }
    configureKotlinJvmTarget()
    configureTestTimeout()
}

/** A hanging test (e.g. an endless animation loop) fails after this instead of blocking CI. */
internal fun Project.configureTestTimeout() {
    tasks.withType<Test>().configureEach {
        timeout.set(Duration.ofMinutes(5))
    }
}

internal fun Project.configureKotlinJvmTarget() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions.jvmTarget.set(ProjectConfig.JVM_TARGET)
    }
}
