import com.android.build.api.dsl.ApplicationExtension
import io.github.kubaidk.myglyphs.buildlogic.ProjectConfig
import io.github.kubaidk.myglyphs.buildlogic.configureAndroidCommon
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        extensions.configure<ApplicationExtension> {
            configureAndroidCommon(this)
            defaultConfig.targetSdk = ProjectConfig.TARGET_SDK
        }
    }
}
