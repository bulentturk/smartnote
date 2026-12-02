package com.bulent.smartnote.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bulent.smartnote.R
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar

/**
 * Arama: FTS indeksinde arar ve sonuçları gösterir. Sonuca dokununca ilgili sayfa açılır ve eşleşen
 * bölge düzenleyicide çerçeveyle vurgulanır. Arama tamamen cihazda çalışır; ağ gerekmez.
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onOpenResult: (NotebookId, PageId, Bounds?) -> Unit,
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
                title = stringResource(R.string.search_title),
                onBack = onBack,
                backContentDescription = stringResource(R.string.action_back),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(FIELD_TAG),
                    singleLine = true,
                    label = { Text(stringResource(R.string.search_hint)) },
                )
                TextButton(
                    onClick = { viewModel.search() },
                    enabled = state.query.isNotBlank() && !state.loading,
                ) {
                    Text(stringResource(R.string.action_search))
                }
            }

            when {
                state.loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                state.searched && state.results.isEmpty() -> Text(
                    text = stringResource(R.string.search_empty),
                    modifier = Modifier
                        .padding(vertical = 16.dp)
                        .testTag(EMPTY_TAG),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(state.results) { result ->
                        SearchResultCard(
                            result = result,
                            onClick = {
                                onOpenResult(
                                    result.notebookId,
                                    result.hit.pageId,
                                    result.hit.region,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    result: SearchResultUi,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag(RESULT_TAG)
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = result.notebookTitle.ifBlank {
                    stringResource(R.string.search_unknown_notebook)
                } + " · " + stringResource(R.string.search_page_label, result.pageNumber),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = highlightedSnippet(result.hit.snippet, result.hit.highlights),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun highlightedSnippet(text: String, highlights: List<IntRange>): AnnotatedString {
    val accent = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        append(text)
        highlights.forEach { range ->
            val start = range.first.coerceAtLeast(0)
            val end = (range.last + 1).coerceAtMost(length)
            if (start < end) {
                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Bold, color = accent),
                    start = start,
                    end = end,
                )
            }
        }
    }
}

const val TAG = "screen-search"
const val FIELD_TAG = "field-search"
const val EMPTY_TAG = "search-empty"
const val RESULT_TAG = "search-result"
