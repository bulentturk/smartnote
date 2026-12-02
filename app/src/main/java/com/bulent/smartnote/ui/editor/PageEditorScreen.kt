package com.bulent.smartnote.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.ink.InkSurface

/**
 * Sayfa düzenleyici: mürekkep yüzeyi + geri al. Kalemle yazılan çizimler vektörel stroke
 * olarak kaydedilir. Araç seçimi (kurşun/fosforlu), silgi, seçim ve yakınlaştırma
 * sonraki adımlardadır; bu yüzden arayüzde karşılığı olmayan düğme yoktur.
 */
@Composable
fun PageEditorScreen(
    viewModel: EditorViewModel,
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
                title = state.notebookTitle.ifBlank { stringResource(R.string.editor_title) },
                onBack = onBack,
                backContentDescription = stringResource(R.string.action_back),
                actions = {
                    TextButton(
                        onClick = { viewModel.undo() },
                        enabled = state.strokes.isNotEmpty(),
                        modifier = Modifier.testTag(UNDO_TAG),
                    ) {
                        Text(stringResource(R.string.action_undo))
                    }
                },
            )
        },
    ) { innerPadding ->
        val pageId = state.pageId
        val layerId = state.layerId
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.loading || pageId == null || layerId == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                InkSurface(
                    preset = BrushPreset.ballpoint(),
                    pageId = pageId,
                    layerId = layerId,
                    strokes = state.strokes,
                    nextZ = state.nextZ,
                    onStrokeFinished = viewModel::onStrokeFinished,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(INK_SURFACE_TAG),
                )
                if (state.strokes.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_hint),
                        modifier = Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }
                Text(
                    text = pluralStringResource(
                        R.plurals.stroke_count,
                        state.strokes.size,
                        state.strokes.size,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

const val TAG = "screen-editor"
const val INK_SURFACE_TAG = "ink-surface"
const val UNDO_TAG = "action-undo"
