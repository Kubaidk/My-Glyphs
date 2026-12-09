package io.github.kubaidk.myglyphs

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.kubaidk.myglyphs.debug.SdkTestScreen
import io.github.kubaidk.myglyphs.library.LibraryScreen

private object Routes {
    const val LIBRARY = "library"
    const val SDK_TEST = "sdk-test"
}

@Composable
fun MyGlyphsNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) {
            LibraryScreen(onOpenSdkTest = { navController.navigate(Routes.SDK_TEST) })
        }
        composable(Routes.SDK_TEST) { SdkTestScreen() }
    }
}
