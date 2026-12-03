package com.bulent.smartnote.ui.editor

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bulent.smartnote.R
import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.ink.InkSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sayfa düzenleyici: mürekkep yüzeyi, geri al ve el yazısını metne dönüştürme. Kalemle yazılan
 * çizimler vektörel stroke olarak kaydedilir; tanıma cihazda yapılır ve sonuç sayfayla birlikte
 * saklanır. Arama sonucundan gelindiyse eşleşen bölge mürekkebin üzerine çerçeveyle çizilir.
 * Araç seçimi (kurşun/fosforlu), silgi, seçim ve yakınlaştırma sonraki adımlardadır; bu yüzden
 * arayüzde karşılığı olmayan düğme yoktur.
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
                        onClick = { viewModel.recognize() },
                        enabled = state.strokes.isNotEmpty() && !state.recognizing,
                        modifier = Modifier.testTag(RECOGNIZE_TAG),
                    ) {
                        Text(
                            stringResource(
                                if (state.recognizing) {
                                    R.string.editor_recognizing
                                } else {
                                    R.string.action_recognize
                                },
                            ),
                        )
                    }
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
                if (state.backgroundRef == null) {
                    PageTemplateBackground(
                        templateId = state.templateId,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                val background by produceState<ImageBitmap?>(null, state.backgroundRef) {
                    value = state.backgroundRef?.let { path ->
                        withContext(Dispatchers.IO) {
                            BitmapFactory.decodeFile(path)?.asImageBitmap()
                        }
                    }
                }
                background?.let { image ->
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(BACKGROUND_TAG),
                    )
                }
                InkSurface(
                    preset = BrushPreset.ballpoint(),
                    pageId = pageId,
                    layerId = layerId,
                    strokes = state.strokes,
                    nextZ = state.nextZ,
                    onStrokeFinished = viewModel::onStrokeFinished,
                    backgroundColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(INK_SURFACE_TAG),
                )
                state.typedText?.takeIf { it.isNotBlank() }?.let { text ->
                    Card(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                            .testTag(TYPED_TEXT_TAG),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = stringResource(R.string.editor_typed_text_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = text,
                                modifier = Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                state.highlight?.let { region ->
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(HIGHLIGHT_TAG),
                    ) {
                        drawRect(
                            color = Color(0x66FFC107),
                            topLeft = Offset(region.left, region.top),
                            size = Size(
                                width = region.width.coerceAtLeast(1f),
                                height = region.height.coerceAtLeast(1f),
                            ),
                            style = Stroke(width = 3f),
                        )
                    }
                }
                if (state.strokes.isEmpty() && state.typedText.isNullOrBlank()) {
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
                state.recognitionError?.let { error ->
                    Text(
                        text = stringResource(error.messageResource()),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                            .testTag(RECOGNITION_ERROR_TAG),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                state.recognizedText?.takeIf { it.isNotBlank() }?.let { text ->
                    Card(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                            .testTag(RECOGNIZED_TEXT_TAG),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = stringResource(R.string.editor_recognized_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = text,
                                modifier = Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun RecognitionError.messageResource(): Int = when (this) {
    RecognitionError.NO_INK -> R.string.recognition_no_ink
    RecognitionError.MODEL_MISSING -> R.string.recognition_model_missing
    RecognitionError.FAILED -> R.string.recognition_failed
}

const val TAG = "screen-editor"
const val INK_SURFACE_TAG = "ink-surface"
const val HIGHLIGHT_TAG = "search-highlight"
const val UNDO_TAG = "action-undo"
const val RECOGNIZE_TAG = "action-recognize"
const val RECOGNIZED_TEXT_TAG = "recognized-text"
const val RECOGNITION_ERROR_TAG = "recognition-error"
const val TYPED_TEXT_TAG = "typed-text"
const val BACKGROUND_TAG = "page-background"
