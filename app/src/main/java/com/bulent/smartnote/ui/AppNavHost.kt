package com.bulent.smartnote.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.bulent.smartnote.core.ui.locale.AppLanguage
import com.bulent.smartnote.core.ui.theme.ThemeMode
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.data.DocumentContainer
import com.bulent.smartnote.ui.library.LibraryScreen
import com.bulent.smartnote.ui.library.LibraryViewModel
import com.bulent.smartnote.ui.settings.SettingsScreen
import com.bulent.smartnote.ui.trash.TrashScreen
import com.bulent.smartnote.ui.trash.TrashViewModel

/** Uygulamanın rota adları. */
object Routes {
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val TRASH = "trash"
}

@Composable
fun AppNavHost(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    val context = LocalContext.current
    val documents = remember(context) { DocumentContainer(DatabaseProvider.get(context)) }

    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
    ) {
        composable(Routes.LIBRARY) {
            val viewModel: LibraryViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        LibraryViewModel(
                            notebooks = documents.notebooks,
                            createNotebook = documents.createNotebook,
                            trash = documents.trash,
                        )
                    }
                },
            )
            LibraryScreen(
                viewModel = viewModel,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenTrash = { navController.navigate(Routes.TRASH) },
            )
        }

        composable(Routes.TRASH) {
            val viewModel: TrashViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { TrashViewModel(trash = documents.trash) }
                },
            )
            TrashScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                language = language,
                onLanguageChange = onLanguageChange,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
