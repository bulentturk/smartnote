package com.bulent.smartnote.ui.library

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bulent.smartnote.R
import com.bulent.smartnote.core.ui.component.EmptyState
import com.bulent.smartnote.core.ui.component.NotebookCard
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.core.model.Folder
import com.bulent.smartnote.core.model.FolderId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.document.NotebookSummary
import com.bulent.smartnote.ui.common.TemplatePicker

/**
 * Kütüphane: gerçek veritabanından defter listesi. Yeni defter oluşturma, çöpe taşıma ve
 * defteri açma (sayfa düzenleyici) çalışır.
 */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenNotebook: (NotebookId) -> Unit,
    onOpenPdf: () -> Unit,
    onOpenQuickNote: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val owner = LocalActivityResultRegistryOwner.current
        ?: LocalView.current.context.findComponentActivity()
        ?: LocalContext.current.findComponentActivity()
    if (owner != null) {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
            LibraryScreenContent(
                viewModel = viewModel,
                onOpenNotebook = onOpenNotebook,
                onOpenPdf = onOpenPdf,
                onOpenQuickNote = onOpenQuickNote,
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings,
                onOpenTrash = onOpenTrash,
                modifier = modifier,
            )
        }
    } else {
        LibraryScreenContent(
            viewModel = viewModel,
            onOpenNotebook = onOpenNotebook,
            onOpenPdf = onOpenPdf,
            onOpenQuickNote = onOpenQuickNote,
            onOpenSearch = onOpenSearch,
            onOpenSettings = onOpenSettings,
            onOpenTrash = onOpenTrash,
            modifier = modifier,
        )
    }
}

@Composable
private fun LibraryScreenContent(
    viewModel: LibraryViewModel,
    onOpenNotebook: (NotebookId) -> Unit,
    onOpenPdf: () -> Unit,
    onOpenQuickNote: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = state.message?.let {
        stringResource(
            when (it) {
                LibraryMessage.IMPORTED -> R.string.import_done
                LibraryMessage.IMPORT_FAILED -> R.string.import_failed
            },
        )
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::onImport) }

    LaunchedEffect(state.message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.clearMessage()
        }
    }
    var showNewNotebookDialog by rememberSaveable { mutableStateOf(false) }
    var showNewFolderDialog by rememberSaveable { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<NotebookSummary?>(null) }
    var renameTarget by remember { mutableStateOf<Folder?>(null) }
    var deleteTarget by remember { mutableStateOf<Folder?>(null) }

    // Çöp kutusundan dönüşte liste kendiliğinden güncellensin.
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(TAG),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            SmartnoteTopBar(
                title = stringResource(R.string.library_title),
                actions = {
                    TextButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/pdf", "image/*"))
                        },
                        enabled = !state.importing,
                        modifier = Modifier.testTag(IMPORT_ACTION_TAG),
                    ) {
                        Text(stringResource(R.string.action_import))
                    }
                    TextButton(
                        onClick = onOpenPdf,
                        modifier = Modifier.testTag(PDF_ACTION_TAG),
                    ) {
                        Text(stringResource(R.string.pdf_title))
                    }
                    IconButton(
                        onClick = onOpenQuickNote,
                        modifier = Modifier.testTag(QUICK_NOTE_ACTION_TAG),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.quick_note_title),
                        )
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.search_title),
                        )
                    }
                    IconButton(onClick = onOpenTrash) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.trash_title),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmallFloatingActionButton(
                    onClick = { showNewFolderDialog = true },
                    modifier = Modifier.testTag(NEW_FOLDER_TAG),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Create,
                        contentDescription = stringResource(R.string.action_new_folder),
                    )
                }
                FloatingActionButton(onClick = { showNewNotebookDialog = true }) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_new_notebook),
                    )
                }
            }
        },
    ) { innerPadding ->
        when {
            state.loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            state.notebooks.isEmpty() &&
                state.visibleFolders.isEmpty() &&
                state.currentFolderId == null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                EmptyState(
                    title = stringResource(R.string.library_empty_title),
                    message = stringResource(R.string.library_empty),
                )
            }

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 240.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.currentFolderId != null) {
                    item(key = "folder-breadcrumb") {
                        FolderBreadcrumb(
                            title = state.currentFolder?.title.orEmpty(),
                            onBack = viewModel::onNavigateUp,
                        )
                    }
                }
                items(state.visibleFolders, key = { "folder-" + it.id.value }) { folder ->
                    FolderItem(
                        folder = folder,
                        onOpen = { viewModel.onOpenFolder(folder.id) },
                        onRename = { renameTarget = folder },
                        onDelete = { deleteTarget = folder },
                    )
                }
                if (state.notebooks.isEmpty() && state.currentFolderId != null) {
                    item(key = "folder-empty") {
                        Text(
                            text = stringResource(R.string.library_folder_empty),
                            modifier = Modifier.padding(8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(state.notebooks, key = { it.notebook.id.value }) { summary ->
                    NotebookItem(
                        summary = summary,
                        onOpen = { onOpenNotebook(summary.notebook.id) },
                        onMoveToTrash = { viewModel.onMoveToTrash(summary.notebook.id) },
                        onToggleFavorite = { favorite ->
                            viewModel.onToggleFavorite(summary.notebook.id, favorite)
                        },
                        onMoveToFolder = { moveTarget = summary },
                    )
                }
            }
        }
    }

    if (showNewNotebookDialog) {
        NewNotebookDialog(
            onDismiss = { showNewNotebookDialog = false },
            onConfirm = { title, template ->
                showNewNotebookDialog = false
                viewModel.onCreateNotebook(title, template)
            },
        )
    }

    if (showNewFolderDialog) {
        NewFolderDialog(
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { title ->
                showNewFolderDialog = false
                viewModel.onCreateFolder(title)
            },
        )
    }

    moveTarget?.let { target ->
        MoveToFolderDialog(
            notebookTitle = target.notebook.title,
            folders = state.folders,
            onDismiss = { moveTarget = null },
            onMove = { folderId ->
                moveTarget = null
                viewModel.onMoveToFolder(target.notebook.id, folderId)
            },
        )
    }

    renameTarget?.let { target ->
        RenameFolderDialog(
            initialTitle = target.title,
            onDismiss = { renameTarget = null },
            onConfirm = { title ->
                renameTarget = null
                viewModel.onRenameFolder(target.id, title)
            },
        )
    }

    deleteTarget?.let { target ->
        DeleteFolderDialog(
            folderTitle = target.title,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                viewModel.onDeleteFolder(target.id)
            },
        )
    }
}

@Composable
private fun NotebookItem(
    summary: NotebookSummary,
    onOpen: () -> Unit,
    onMoveToTrash: () -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onMoveToFolder: () -> Unit,
) {
    Column(modifier = Modifier.testTag(NOTEBOOK_TAG_PREFIX + summary.notebook.id.value)) {
        NotebookCard(
            title = summary.notebook.title,
            subtitle = pluralStringResource(
                R.plurals.notebook_page_count,
                summary.pageCount,
                summary.pageCount,
            ),
            onClick = onOpen,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onToggleFavorite(!summary.notebook.isFavorite) },
                modifier = Modifier.testTag(FAVORITE_TAG_PREFIX + summary.notebook.id.value),
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = stringResource(
                        if (summary.notebook.isFavorite) {
                            R.string.action_remove_favorite
                        } else {
                            R.string.action_add_favorite
                        },
                    ),
                    tint = if (summary.notebook.isFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onMoveToFolder,
                    modifier = Modifier.testTag(
                        MOVE_TO_FOLDER_TAG_PREFIX + summary.notebook.id.value,
                    ),
                ) {
                    Text(stringResource(R.string.action_move_to_folder))
                }
                TextButton(onClick = onMoveToTrash) {
                    Text(stringResource(R.string.action_move_to_trash))
                }
            }
        }
    }
}

@Composable
private fun FolderItem(
    folder: Folder,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.testTag(FOLDER_TAG_PREFIX + folder.id.value)) {
        NotebookCard(
            title = folder.title,
            subtitle = stringResource(R.string.folder_subtitle),
            onClick = onOpen,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onRename,
                modifier = Modifier.testTag(RENAME_FOLDER_TAG_PREFIX + folder.id.value),
            ) {
                Text(stringResource(R.string.action_rename_folder))
            }
            TextButton(
                onClick = onDelete,
                modifier = Modifier.testTag(DELETE_FOLDER_TAG_PREFIX + folder.id.value),
            ) {
                Text(stringResource(R.string.action_delete_folder))
            }
        }
    }
}

@Composable
private fun RenameFolderDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_rename_folder_title)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                label = { Text(stringResource(R.string.field_folder_title)) },
                modifier = Modifier.testTag(FIELD_FOLDER_TITLE_TAG),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag(RENAME_FOLDER_CONFIRM_TAG),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DeleteFolderDialog(
    folderTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_folder_title)) },
        text = {
            Column {
                Text(text = folderTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.dialog_delete_folder_message),
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag(DELETE_FOLDER_CONFIRM_TAG),
            ) {
                Text(stringResource(R.string.action_delete_folder))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** Klasör içindeki listelerin üstünde geri dönüş satırı. */
@Composable
private fun FolderBreadcrumb(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.testTag(FOLDER_BACK_TAG),
        ) {
            Text(stringResource(R.string.action_back))
        }
        Text(
            text = title,
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun NewFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_new_folder_title)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                label = { Text(stringResource(R.string.field_folder_title)) },
                modifier = Modifier.testTag(FIELD_FOLDER_TITLE_TAG),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** Defteri taşımak için tüm klasörleri ve kökü listeler. */
@Composable
private fun MoveToFolderDialog(
    notebookTitle: String,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onMove: (FolderId?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_move_to_folder_title)) },
        text = {
            Column {
                Text(
                    text = notebookTitle,
                    style = MaterialTheme.typography.titleMedium,
                )
                Column(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    MoveTargetRow(
                        label = stringResource(R.string.folder_root),
                        tag = MOVE_TARGET_ROOT_TAG,
                        onClick = { onMove(null) },
                    )
                    folders.forEach { folder ->
                        MoveTargetRow(
                            label = folder.title,
                            tag = MOVE_TARGET_TAG_PREFIX + folder.id.value,
                            onClick = { onMove(folder.id) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun MoveTargetRow(label: String, tag: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
    ) {
        Text(label)
    }
}

@Composable
private fun NewNotebookDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, PageTemplate) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var templateId by rememberSaveable { mutableStateOf(PageTemplate.Blank.id) }
    val selectedTemplate = PageTemplate.fromId(templateId) ?: PageTemplate.Blank

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_new_notebook_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.field_notebook_title)) },
                    modifier = Modifier.testTag(FIELD_TITLE_TAG),
                )
                Text(
                    text = stringResource(R.string.field_page_template),
                    modifier = Modifier.padding(top = 16.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
                TemplatePicker(
                    selected = selectedTemplate,
                    onSelect = { templateId = it.id },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, selectedTemplate) },
                enabled = title.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

const val TAG = "screen-library"
const val FIELD_TITLE_TAG = "field-notebook-title"
const val PDF_ACTION_TAG = "action-pdf"
const val QUICK_NOTE_ACTION_TAG = "action-quick-note"
const val IMPORT_ACTION_TAG = "action-import"
const val FAVORITE_TAG_PREFIX = "favorite-"
const val NOTEBOOK_TAG_PREFIX = "notebook-"
const val NEW_FOLDER_TAG = "action-new-folder"
const val FIELD_FOLDER_TITLE_TAG = "field-folder-title"
const val FOLDER_TAG_PREFIX = "folder-card-"
const val FOLDER_BACK_TAG = "action-folder-back"
const val MOVE_TO_FOLDER_TAG_PREFIX = "move-to-folder-"
const val MOVE_TARGET_TAG_PREFIX = "move-target-"
const val MOVE_TARGET_ROOT_TAG = "move-target-root"
const val RENAME_FOLDER_TAG_PREFIX = "rename-folder-"
const val DELETE_FOLDER_TAG_PREFIX = "delete-folder-"
const val RENAME_FOLDER_CONFIRM_TAG = "confirm-rename-folder"
const val DELETE_FOLDER_CONFIRM_TAG = "confirm-delete-folder"

private fun Context.findComponentActivity(): ComponentActivity? {
    var current: Context? = this
    while (current != null) {
        if (current is ComponentActivity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}
