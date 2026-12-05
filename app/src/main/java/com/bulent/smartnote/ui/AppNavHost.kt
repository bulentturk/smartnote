package com.bulent.smartnote.ui

import android.content.Intent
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
import com.bulent.smartnote.backup.SmartnoteBackup
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.ui.locale.AppLanguage
import com.bulent.smartnote.core.ui.theme.ThemeMode
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.data.DocumentContainer
import com.bulent.smartnote.data.DownloadsSafetyBackupWriter
import com.bulent.smartnote.data.RecognitionProvider
import com.bulent.smartnote.recognition.HandwritingLanguage
import com.bulent.smartnote.ui.capture.QuickNoteActivity
import com.bulent.smartnote.ui.editor.EditorViewModel
import com.bulent.smartnote.ui.import.DocumentImporter
import com.bulent.smartnote.ui.editor.PageEditorScreen
import com.bulent.smartnote.ui.library.LibraryScreen
import com.bulent.smartnote.ui.library.LibraryViewModel
import com.bulent.smartnote.ui.pdf.PdfScreen
import com.bulent.smartnote.ui.pdf.PdfViewModel
import com.bulent.smartnote.ui.search.SearchScreen
import com.bulent.smartnote.ui.search.SearchViewModel
import com.bulent.smartnote.ui.settings.BackupViewModel
import com.bulent.smartnote.ui.settings.RecognitionModelsViewModel
import com.bulent.smartnote.ui.settings.SettingsScreen
import com.bulent.smartnote.ui.trash.TrashScreen
import com.bulent.smartnote.ui.trash.TrashViewModel
import java.io.File

/** Uygulamanın rota adları. */
object Routes {
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val PDF = "pdf"
    const val SETTINGS = "settings"
    const val TRASH = "trash"
    const val NOTEBOOK_ID_ARG = "notebookId"
    const val PAGE_ID_ARG = "pageId"
    const val BBOX_ARG = "bbox"
    const val EDITOR = "editor/{$NOTEBOOK_ID_ARG}?$PAGE_ID_ARG={$PAGE_ID_ARG}&$BBOX_ARG={$BBOX_ARG}"

    fun editor(
        notebookId: NotebookId,
        pageId: PageId? = null,
        highlight: Bounds? = null,
    ): String {
        val params = buildList {
            pageId?.let { add("$PAGE_ID_ARG=${it.value}") }
            highlight?.let {
                add("$BBOX_ARG=${it.left},${it.top},${it.right},${it.bottom}")
            }
        }
        val base = "editor/${notebookId.value}"
        return if (params.isEmpty()) base else "$base?${params.joinToString("&")}"
    }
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
                            folders = documents.folders,
                            deleteFolder = documents.deleteFolder,
                            createNotebook = documents.createNotebook,
                            trash = documents.trash,
                            importer = DocumentImporter(
                                context = context.applicationContext,
                                notebooks = documents.notebooks,
                                pages = documents.pages,
                            ),
                        )
                    }
                },
            )
            LibraryScreen(
                viewModel = viewModel,
                onOpenNotebook = { notebookId -> navController.navigate(Routes.editor(notebookId)) },
                onOpenPdf = { navController.navigate(Routes.PDF) },
                onOpenQuickNote = {
                    context.startActivity(Intent(context, QuickNoteActivity::class.java))
                },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenTrash = { navController.navigate(Routes.TRASH) },
            )
        }

        composable(Routes.PDF) {
            val viewModel: PdfViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        PdfViewModel(
                            appContext = context.applicationContext,
                            annotationStore = documents.pdfAnnotations,
                        )
                    }
                },
            )
            PdfScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SEARCH) {
            val viewModel: SearchViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        SearchViewModel(
                            engine = documents.searchEngine,
                            pages = documents.pages,
                            notebooks = documents.notebooks,
                        )
                    }
                },
            )
            SearchScreen(
                viewModel = viewModel,
                onOpenResult = { notebookId, pageId, highlight ->
                    navController.navigate(Routes.editor(notebookId, pageId, highlight))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(
                navArgument(Routes.NOTEBOOK_ID_ARG) { type = NavType.StringType },
                navArgument(Routes.PAGE_ID_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.BBOX_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            val notebookId = NotebookId.of(
                requireNotNull(entry.arguments?.getString(Routes.NOTEBOOK_ID_ARG)) {
                    "Düzenleyici rotası defter kimliği olmadan açıldı"
                },
            )
            val initialPageId = entry.arguments
                ?.getString(Routes.PAGE_ID_ARG)
                ?.takeIf { it.isNotBlank() }
                ?.let(PageId::of)
            val highlight = entry.arguments
                ?.getString(Routes.BBOX_ARG)
                ?.toBounds()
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
                            search = documents.searchIndexer,
                            initialPageId = initialPageId,
                            initialHighlight = highlight,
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
            val backup = remember(context) {
                SmartnoteBackup(
                    database = DatabaseProvider.get(context),
                    tempDirectory = File(context.cacheDir, "smartnote-backup"),
                    filesRoot = context.filesDir,
                )
            }
            val safetyBackup = remember(context) {
                DownloadsSafetyBackupWriter(context.applicationContext)
            }
            val backupViewModel: BackupViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        BackupViewModel(
                            backup = backup,
                            contentResolver = context.contentResolver,
                            safetyBackup = safetyBackup,
                        )
                    }
                },
            )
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
                backup = backupViewModel,
                onRestoreComplete = {
                    navController.popBackStack(Routes.LIBRARY, inclusive = false)
                },
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun AppLanguage.toHandwritingLanguage(): HandwritingLanguage = when (this) {
    AppLanguage.TURKISH -> HandwritingLanguage.TURKISH
    AppLanguage.ENGLISH -> HandwritingLanguage.ENGLISH
}

private fun String.toBounds(): Bounds? {
    val values = split(",").mapNotNull { it.trim().toFloatOrNull() }
    if (values.size != 4) return null
    return Bounds(left = values[0], top = values[1], right = values[2], bottom = values[3])
}
