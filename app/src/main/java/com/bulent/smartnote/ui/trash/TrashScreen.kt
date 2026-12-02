package com.bulent.smartnote.ui.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bulent.smartnote.R
import com.bulent.smartnote.core.ui.component.EmptyState
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.document.NotebookSummary

/**
 * Geri dönüşüm kutusu: çöpteki defterleri listeler, geri yükler veya kalıcı siler.
 * Kalıcı silme onay istemeden yapılmaz; bu ekranda yalnızca geri yükleme sunulur (kalıcı
 * silme use case'i hazır, arayüzü Faz 1 kapsamı dışında).
 */
@Composable
fun TrashScreen(
    viewModel: TrashViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(TAG),
        topBar = {
            SmartnoteTopBar(
                title = stringResource(R.string.trash_title),
                onBack = onBack,
                backContentDescription = stringResource(R.string.action_back),
            )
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
                    title = stringResource(R.string.trash_empty_title),
                    message = stringResource(R.string.trash_empty),
                )
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.notebooks, key = { it.notebook.id.value }) { summary ->
                    TrashRow(
                        summary = summary,
                        onRestore = { viewModel.onRestore(summary.notebook.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrashRow(
    summary: NotebookSummary,
    onRestore: () -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(text = summary.notebook.title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = pluralStringResource(
                R.plurals.notebook_page_count,
                summary.pageCount,
                summary.pageCount,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRestore, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.action_restore))
        }
    }
}

const val TAG = "screen-trash"
