import io.github.kubaidk.myglyphs.buildlogic.ProjectConfig
import io.github.kubaidk.myglyphs.buildlogic.configureKotlinJvmTarget
import io.github.kubaidk.myglyphs.buildlogic.configureTestTimeout
import io.github.kubaidk.myglyphs.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** Pure Kotlin/JVM module without Android dependencies (fast unit tests). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = ProjectConfig.JAVA_VERSION
            targetCompatibility = ProjectConfig.JAVA_VERSION
        }
        configureKotlinJvmTarget()
        configureTestTimeout()
        dependencies {
            "testImplementation"(libs.findLibrary("junit").get())
        }
    }
}
