package io.github.kubaidk.myglyphs

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import io.github.kubaidk.myglyphs.create.CreateScreen
import io.github.kubaidk.myglyphs.debug.SdkTestScreen
import io.github.kubaidk.myglyphs.editor.EditorScreen
import io.github.kubaidk.myglyphs.editor.EditorViewModel
import io.github.kubaidk.myglyphs.gallery.GalleryScreen
import io.github.kubaidk.myglyphs.library.LibraryScreen
import io.github.kubaidk.myglyphs.quick.DeepLinks
import io.github.kubaidk.myglyphs.rules.RuleEditScreen
import io.github.kubaidk.myglyphs.rules.RuleEditViewModel
import io.github.kubaidk.myglyphs.rules.RulesScreen
import io.github.kubaidk.myglyphs.settings.SettingsScreen
import io.github.kubaidk.myglyphs.share.SharedContent
import io.github.kubaidk.myglyphs.text.TextScreen
import io.github.kubaidk.myglyphs.tools.ToolsScreen
import io.github.kubaidk.myglyphs.video.VideoScreen
import io.github.kubaidk.myglyphs.video.VideoViewModel

private object Routes {
    const val LIBRARY = "library"
    const val CREATE = "create"
    const val RULES = "rules"
    const val TOOLS = "tools"
    const val SETTINGS = "settings"
    const val SDK_TEST = "sdk-test"
    const val GALLERY = "gallery"
    const val TEXT = "text"
    const val EDITOR = "editor?${EditorViewModel.ARG_ID}={${EditorViewModel.ARG_ID}}"
    const val VIDEO = "video/{${VideoViewModel.ARG_URI}}"
    const val RULE_EDIT = "rule?${RuleEditViewModel.ARG_ID}={${RuleEditViewModel.ARG_ID}}"

    fun ruleEdit(id: String?) = if (id == null) "rule" else "rule?${RuleEditViewModel.ARG_ID}=$id"

    fun video(uri: String) = "video/${Uri.encode(uri)}"

    /** [id] = null opens the editor with a new, empty animation. */
    fun editor(id: String?) = if (id == null) "editor" else "editor?${EditorViewModel.ARG_ID}=$id"
}

/** The five destinations of the bottom bar; everything else opens on top of them. */
private enum class TopLevel(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
    LIBRARY(Routes.LIBRARY, R.string.nav_library, R.drawable.ic_nav_library),
    CREATE(Routes.CREATE, R.string.nav_create, R.drawable.ic_nav_create),
    RULES(Routes.RULES, R.string.nav_rules, R.drawable.ic_nav_rules),
    TOOLS(Routes.TOOLS, R.string.nav_tools, R.drawable.ic_timer),
    SETTINGS(Routes.SETTINGS, R.string.nav_settings, R.drawable.ic_nav_settings),
}

@Composable
fun MyGlyphsNavHost(shared: SharedContent? = null) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // Kept until handled, so coming back to the library does not import the file again.
    var importUri by rememberSaveable { mutableStateOf((shared as? SharedContent.AnimationFile)?.uri) }
    val showBottomBar = TopLevel.entries.any { it.route == destination?.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                BottomBar(
                    isSelected = { tab -> destination?.hierarchy?.any { it.route == tab.route } == true },
                    onSelect = { tab -> navController.navigateToTab(tab) },
                )
            }
        },
    ) { padding ->
        // Screens have their own Scaffold; consuming the insets here stops them from adding
        // the navigation-bar padding a second time above the bottom bar.
        NavHost(
            navController = navController,
            startDestination = Routes.LIBRARY,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Routes.LIBRARY) {
                LibraryScreen(
                    onOpenEditor = { id -> navController.navigate(Routes.editor(id)) },
                    importUri = importUri,
                    onImportStarted = { importUri = null },
                )
            }
            composable(Routes.CREATE) {
                CreateScreen(
                    onOpenGallery = { navController.navigate(Routes.GALLERY) },
                    onDraw = { navController.navigate(Routes.editor(null)) },
                    onWriteText = { navController.navigate(Routes.TEXT) },
                    onMediaPicked = { uri -> navController.navigate(Routes.video(uri)) },
                )
            }
            composable(Routes.RULES, deepLinks = listOf(navDeepLink { uriPattern = DeepLinks.RULES })) {
                RulesScreen(onOpenRule = { id -> navController.navigate(Routes.ruleEdit(id)) })
            }
            composable(Routes.TOOLS) {
                ToolsScreen(onOpenEditor = { id -> navController.navigate(Routes.editor(id)) })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(onOpenSdkTest = { navController.navigate(Routes.SDK_TEST) })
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
            composable(Routes.GALLERY) {
                GalleryScreen(onClose = { navController.popBackStack() })
            }
            composable(Routes.TEXT) {
                TextScreen(onClose = { navController.popBackStack() })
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
        // Here and not above the Scaffold: the graph must be set before navigating.
        LaunchedEffect(shared) {
            if (shared is SharedContent.Media) navController.navigate(Routes.video(shared.uri))
        }
    }
}

@Composable
private fun BottomBar(isSelected: (TopLevel) -> Boolean, onSelect: (TopLevel) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        TopLevel.entries.forEach { tab ->
            NavigationBarItem(
                selected = isSelected(tab),
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(stringResource(tab.label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

/** Standard tab switching: one copy of each tab on the back stack, tab state kept. */
private fun NavHostController.navigateToTab(tab: TopLevel) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
