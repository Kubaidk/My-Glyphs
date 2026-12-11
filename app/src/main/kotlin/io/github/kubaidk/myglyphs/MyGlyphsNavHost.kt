package io.github.kubaidk.myglyphs

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import io.github.kubaidk.myglyphs.debug.SdkTestScreen
import io.github.kubaidk.myglyphs.editor.EditorScreen
import io.github.kubaidk.myglyphs.editor.EditorViewModel
import io.github.kubaidk.myglyphs.library.LibraryScreen
import io.github.kubaidk.myglyphs.quick.DeepLinks
import io.github.kubaidk.myglyphs.rules.RuleEditScreen
import io.github.kubaidk.myglyphs.rules.RuleEditViewModel
import io.github.kubaidk.myglyphs.rules.RulesScreen
import io.github.kubaidk.myglyphs.settings.SettingsScreen
import io.github.kubaidk.myglyphs.video.VideoScreen
import io.github.kubaidk.myglyphs.video.VideoViewModel

private object Routes {
    const val LIBRARY = "library"
    const val SDK_TEST = "sdk-test"
    const val EDITOR = "editor?${EditorViewModel.ARG_ID}={${EditorViewModel.ARG_ID}}"

    const val VIDEO = "video/{${VideoViewModel.ARG_URI}}"
    const val RULES = "rules"
    const val SETTINGS = "settings"
    const val RULE_EDIT = "rule?${RuleEditViewModel.ARG_ID}={${RuleEditViewModel.ARG_ID}}"

    fun ruleEdit(id: String?) = if (id == null) "rule" else "rule?${RuleEditViewModel.ARG_ID}=$id"

    fun video(uri: String) = "video/${Uri.encode(uri)}"

    /** [id] = null opens the editor with a new, empty animation. */
    fun editor(id: String?) = if (id == null) "editor" else "editor?${EditorViewModel.ARG_ID}=$id"
}

@Composable
fun MyGlyphsNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                onOpenSdkTest = { navController.navigate(Routes.SDK_TEST) },
                onOpenEditor = { id -> navController.navigate(Routes.editor(id)) },
                onOpenVideo = { uri -> navController.navigate(Routes.video(uri)) },
                onOpenRules = { navController.navigate(Routes.RULES) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) { SettingsScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.RULES, deepLinks = listOf(navDeepLink { uriPattern = DeepLinks.RULES })) {
            RulesScreen(
                onBack = { navController.popBackStack() },
                onOpenRule = { id -> navController.navigate(Routes.ruleEdit(id)) },
            )
        }
        composable(
            Routes.RULE_EDIT,
            arguments = listOf(
                navArgument(RuleEditViewModel.ARG_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            RuleEditScreen(onClose = { navController.popBackStack() })
        }
        composable(Routes.VIDEO) {
            VideoScreen(onClose = { navController.popBackStack() })
        }
        composable(
            Routes.EDITOR,
            arguments = listOf(
                navArgument(EditorViewModel.ARG_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
            deepLinks = listOf(navDeepLink { uriPattern = DeepLinks.NEW_ANIMATION }),
        ) {
            EditorScreen(onClose = { navController.popBackStack() })
        }
        composable(Routes.SDK_TEST) { SdkTestScreen() }
    }
}
