package com.komikreader.app.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.komikreader.app.AppContainer
import com.komikreader.app.ui.explore.ExploreDetailScreen
import com.komikreader.app.ui.explore.ExploreDetailViewModel
import com.komikreader.app.ui.explore.ExploreScreen
import com.komikreader.app.ui.explore.ExploreViewModel
import com.komikreader.app.ui.history.HistoryScreen
import com.komikreader.app.ui.history.HistoryViewModel
import com.komikreader.app.ui.library.LibraryScreen
import com.komikreader.app.ui.library.LibraryViewModel
import com.komikreader.app.ui.reader.ReaderScreen
import com.komikreader.app.ui.reader.ReaderViewModel
import com.komikreader.app.ui.server.ServerScreen
import com.komikreader.app.ui.server.ServerViewModel
import com.komikreader.app.ui.settings.SettingsScreen
import com.komikreader.app.ui.settings.SettingsViewModel

private object Routes {
    const val LIBRARY = "library"
    const val EXPLORE = "explore"
    const val HISTORY = "history"
    const val SERVER = "server"
    const val SETTINGS = "settings"
    const val READER = "reader/{comicId}"
    const val EXPLORE_DETAIL = "explore/detail/{source}/{comicId}"
    fun reader(comicId: String) = "reader/$comicId"
    fun exploreDetail(source: String, comicId: String) =
        "explore/detail/${Uri.encode(source)}/${Uri.encode(comicId)}"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab(Routes.LIBRARY, "Perpustakaan", Icons.Rounded.CollectionsBookmark),
    BottomNavTab(Routes.EXPLORE, "Jelajah", Icons.Rounded.Explore),
    BottomNavTab(Routes.HISTORY, "Riwayat", Icons.Rounded.History),
    BottomNavTab(Routes.SERVER, "Server", Icons.Rounded.Dns),
    BottomNavTab(Routes.SETTINGS, "Pengaturan", Icons.Rounded.Settings)
)

@Composable
fun AppNavHost(
    container: AppContainer,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        bottomTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (showBottomBar) outerPadding else PaddingValues())
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.LIBRARY
            ) {
                composable(Routes.LIBRARY) {
                    val vm: LibraryViewModel = viewModel(
                        factory = LibraryViewModel.Factory(container.repository)
                    )
                    LibraryScreen(
                        viewModel = vm,
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = onToggleDarkMode,
                        onOpenComic = { comicId ->
                            navController.navigate(Routes.reader(comicId))
                        }
                    )
                }

                composable(Routes.EXPLORE) {
                    val vm: ExploreViewModel = viewModel(
                        factory = ExploreViewModel.Factory(
                            apiSource = container.comicApiSource,
                            apiPreferences = container.apiPreferences
                        )
                    )
                    ExploreScreen(
                        viewModel = vm,
                        onOpenComic = { source, comicId ->
                            navController.navigate(Routes.exploreDetail(source, comicId))
                        }
                    )
                }

                composable(
                    route = Routes.EXPLORE_DETAIL,
                    arguments = listOf(
                        navArgument("source") { type = NavType.StringType },
                        navArgument("comicId") { type = NavType.StringType }
                    )
                ) { entry ->
                    val source = entry.arguments?.getString("source") ?: return@composable
                    val comicId = entry.arguments?.getString("comicId") ?: return@composable
                    val vm: ExploreDetailViewModel = viewModel(
                        factory = ExploreDetailViewModel.Factory(
                            source = source,
                            comicId = comicId,
                            apiSource = container.comicApiSource,
                            repository = container.repository
                        )
                    )
                    ExploreDetailScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                        onOpenComic = { savedComicId ->
                            navController.navigate(Routes.reader(savedComicId))
                        }
                    )
                }

                composable(Routes.HISTORY) {
                    val vm: HistoryViewModel = viewModel(
                        factory = HistoryViewModel.Factory(container.repository)
                    )
                    HistoryScreen(
                        viewModel = vm,
                        onOpenComic = { comicId ->
                            navController.navigate(Routes.reader(comicId))
                        }
                    )
                }

                composable(Routes.SERVER) {
                    val vm: ServerViewModel = viewModel(
                        factory = ServerViewModel.Factory(
                            serverPreferences = container.serverPreferences,
                            serverSource = container.personalServerSource,
                            downloader = container.offlineDownloader,
                            repository = container.repository
                        )
                    )
                    ServerScreen(
                        viewModel = vm,
                        onOpenComic = { comicId ->
                            navController.navigate(Routes.reader(comicId))
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    val vm: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.Factory(
                            repository = container.repository,
                            backupManager = container.backupManager
                        )
                    )
                    SettingsScreen(
                        viewModel = vm,
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = onToggleDarkMode
                    )
                }

                composable(
                    route = Routes.READER,
                    arguments = listOf(navArgument("comicId") { type = NavType.StringType })
                ) { entry ->
                    val comicId = entry.arguments?.getString("comicId") ?: return@composable
                    val vm: ReaderViewModel = viewModel(
                        factory = ReaderViewModel.Factory(comicId, container.repository)
                    )
                    ReaderScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
