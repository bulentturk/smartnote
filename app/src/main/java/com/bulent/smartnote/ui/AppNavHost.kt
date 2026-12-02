package com.bulent.smartnote.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.ui.locale.AppLanguage
import com.bulent.smartnote.core.ui.theme.ThemeMode
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.data.DocumentContainer
import com.bulent.smartnote.data.RecognitionProvider
import com.bulent.smartnote.recognition.HandwritingLanguage
import com.bulent.smartnote.ui.editor.EditorViewModel
import com.bulent.smartnote.ui.editor.PageEditorScreen
import com.bulent.smartnote.ui.library.LibraryScreen
import com.bulent.smartnote.ui.library.LibraryViewModel
import com.bulent.smartnote.ui.settings.RecognitionModelsViewModel
import com.bulent.smartnote.ui.settings.SettingsScreen
import com.bulent.smartnote.ui.trash.TrashScreen
import com.bulent.smartnote.ui.trash.TrashViewModel

/** Uygulamanın rota adları. */
object Routes {
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val TRASH = "trash"
    const val NOTEBOOK_ID_ARG = "notebookId"
    const val EDITOR = "editor/{$NOTEBOOK_ID_ARG}"

    fun editor(notebookId: NotebookId): String = "editor/${notebookId.value}"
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
                onOpenNotebook = { notebookId -> navController.navigate(Routes.editor(notebookId)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenTrash = { navController.navigate(Routes.TRASH) },
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument(Routes.NOTEBOOK_ID_ARG) { type = NavType.StringType }),
        ) { entry ->
            val notebookId = NotebookId.of(
                requireNotNull(entry.arguments?.getString(Routes.NOTEBOOK_ID_ARG)) {
                    "Düzenleyici rotası defter kimliği olmadan açıldı"
                },
            )
            val viewModel: EditorViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        EditorViewModel(
                            notebookId = notebookId,
                            notebooks = documents.notebooks,
                            pages = documents.pages,
                            inkRepository = documents.strokes,
                            recognitions = documents.recognitions,
                            recognizer = RecognitionProvider.recognizer(context),
                            language = language.toHandwritingLanguage(),
                        )
                    }
                },
            )
            PageEditorScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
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
            val modelsViewModel: RecognitionModelsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        RecognitionModelsViewModel(
                            store = RecognitionProvider.modelStore(context),
                            settings = AppSettings(context),
                        )
                    }
                },
            )
            SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                language = language,
                onLanguageChange = onLanguageChange,
                recognitionModels = modelsViewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun AppLanguage.toHandwritingLanguage(): HandwritingLanguage = when (this) {
    AppLanguage.TURKISH -> HandwritingLanguage.TURKISH
    AppLanguage.ENGLISH -> HandwritingLanguage.ENGLISH
}
