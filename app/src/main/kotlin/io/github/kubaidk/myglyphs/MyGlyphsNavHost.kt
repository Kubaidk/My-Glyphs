package io.github.kubaidk.myglyphs

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.kubaidk.myglyphs.debug.SdkTestScreen
import io.github.kubaidk.myglyphs.editor.EditorScreen
import io.github.kubaidk.myglyphs.editor.EditorViewModel
import io.github.kubaidk.myglyphs.library.LibraryScreen
import io.github.kubaidk.myglyphs.video.VideoScreen
import io.github.kubaidk.myglyphs.video.VideoViewModel

private object Routes {
    const val LIBRARY = "library"
    const val SDK_TEST = "sdk-test"
    const val EDITOR = "editor?${EditorViewModel.ARG_ID}={${EditorViewModel.ARG_ID}}"

    const val VIDEO = "video/{${VideoViewModel.ARG_URI}}"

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
            )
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
        ) {
            EditorScreen(onClose = { navController.popBackStack() })
        }
        composable(Routes.SDK_TEST) { SdkTestScreen() }
    }
}
