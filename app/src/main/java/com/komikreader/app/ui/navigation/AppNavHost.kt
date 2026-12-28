package com.komikreader.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.komikreader.app.data.repository.LocalComicRepository
import com.komikreader.app.ui.library.LibraryScreen
import com.komikreader.app.ui.library.LibraryViewModel
import com.komikreader.app.ui.reader.ReaderScreen
import com.komikreader.app.ui.reader.ReaderViewModel

private object Routes {
    const val LIBRARY = "library"
    const val READER = "reader/{comicId}"
    fun reader(comicId: String) = "reader/$comicId"
}

@Composable
fun AppNavHost(
    repository: LocalComicRepository,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY
    ) {
        composable(Routes.LIBRARY) {
            val vm: LibraryViewModel = viewModel(
                factory = LibraryViewModel.Factory(repository)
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

        composable(
            route = Routes.READER,
            arguments = listOf(navArgument("comicId") { type = NavType.StringType })
        ) { backStackEntry ->
            val comicId = backStackEntry.arguments?.getString("comicId") ?: return@composable
            val vm: ReaderViewModel = viewModel(
                factory = ReaderViewModel.Factory(comicId, repository)
            )
            ReaderScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
