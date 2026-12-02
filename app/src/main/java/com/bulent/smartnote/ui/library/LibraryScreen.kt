package com.bulent.smartnote.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.document.NotebookSummary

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
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showNewNotebookDialog by rememberSaveable { mutableStateOf(false) }

    // Çöp kutusundan dönüşte liste kendiliğinden güncellensin.
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(TAG),
        topBar = {
            SmartnoteTopBar(
                title = stringResource(R.string.library_title),
                actions = {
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
            FloatingActionButton(onClick = { showNewNotebookDialog = true }) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.action_new_notebook),
                )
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

            state.notebooks.isEmpty() -> Box(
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
                items(state.notebooks, key = { it.notebook.id.value }) { summary ->
                    NotebookItem(
                        summary = summary,
                        onOpen = { onOpenNotebook(summary.notebook.id) },
                        onMoveToTrash = { viewModel.onMoveToTrash(summary.notebook.id) },
                    )
                }
            }
        }
    }

    if (showNewNotebookDialog) {
        NewNotebookDialog(
            onDismiss = { showNewNotebookDialog = false },
            onConfirm = { title ->
                showNewNotebookDialog = false
                viewModel.onCreateNotebook(title)
            },
        )
    }
}

@Composable
private fun NotebookItem(
    summary: NotebookSummary,
    onOpen: () -> Unit,
    onMoveToTrash: () -> Unit,
) {
    Column {
        NotebookCard(
            title = summary.notebook.title,
            subtitle = pluralStringResource(
                R.plurals.notebook_page_count,
                summary.pageCount,
                summary.pageCount,
            ),
            onClick = onOpen,
        )
        TextButton(
            onClick = onMoveToTrash,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(stringResource(R.string.action_move_to_trash))
        }
    }
}

@Composable
private fun NewNotebookDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_new_notebook_title)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                label = { Text(stringResource(R.string.field_notebook_title)) },
                modifier = Modifier.testTag(FIELD_TITLE_TAG),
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

const val TAG = "screen-library"
const val FIELD_TITLE_TAG = "field-notebook-title"
const val PDF_ACTION_TAG = "action-pdf"
const val QUICK_NOTE_ACTION_TAG = "action-quick-note"
