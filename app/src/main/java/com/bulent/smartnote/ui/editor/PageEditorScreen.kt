package com.bulent.smartnote.ui.editor

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bulent.smartnote.R
import com.bulent.smartnote.core.model.BrushKind
import com.bulent.smartnote.core.model.BrushWidth
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.core.model.preset
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.ink.CanvasTransform
import com.bulent.smartnote.ink.InkSurface
import com.bulent.smartnote.ui.common.TemplatePicker
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sayfa düzenleyici: mürekkep yüzeyi, geri al ve el yazısını metne dönüştürme. Kalemle yazılan
 * çizimler vektörel stroke olarak kaydedilir; tanıma cihazda yapılır ve sonuç sayfayla birlikte
 * saklanır. Arama sonucundan gelindiyse eşleşen bölge mürekkebin üzerine çerçeveyle çizilir.
 *
 * Üst soldaki araç seçici kalem, silgi, kement ve kaydırma arasında geçiş yapar; silgi yoluna
 * yaklaşan çizimler silinir, kementle seçilen çizimler sürüklenerek taşınır veya üst sağdaki
 * düğmeyle silinir, kaydırma aracı görünümü taşır. Kalem seçiliyken fırça türü (kalem,
 * kurşun kalem, fosforlu, dolma kalem) ve ince/orta/kalın uç ayrı düğmelerle seçilir; seçim
 * sonraki çizimlere uygulanır. Alt ortadaki düğmeler yakınlaştırmayı
 * yönetir; iki parmakla da yakınlaştırılıp kaydırılabilir. Sayfa katmanı `graphicsLayer` ile
 * ölçeklenir; işaretçi konumları Compose tarafından sayfa koordinatına geri çevrildiği için
 * silgi ve kement hesapları ölçekten etkilenmez.
 */
@Composable
fun PageEditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddPageDialog by rememberSaveable { mutableStateOf(false) }
    var showChangeTemplateDialog by rememberSaveable { mutableStateOf(false) }
    var transform by remember { mutableStateOf(CanvasTransform()) }
    // Ön ayar her yeniden çizimde yeniden üretilirse InkSurface'in jest işleyicisi baştan kurulur.
    val brushPreset = remember(state.brush, state.brushWidth) {
        state.brush.preset(state.brushWidth)
    }

    // Sayfa değişince görünüm yeniden tam sayfaya döner.
    LaunchedEffect(state.pageId) { transform = CanvasTransform() }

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
                        onClick = { showAddPageDialog = true },
                        enabled = !state.addingPage && !state.changingTemplate,
                        modifier = Modifier.testTag(ADD_PAGE_TAG),
                    ) {
                        Text(stringResource(R.string.action_add_page))
                    }
                    TextButton(
                        onClick = { showChangeTemplateDialog = true },
                        enabled = !state.changingTemplate && !state.addingPage,
                        modifier = Modifier.testTag(TEMPLATE_ACTION_TAG),
                    ) {
                        Text(stringResource(R.string.action_change_template))
                    }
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
                        enabled = state.canUndo,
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
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val viewportWidth = constraints.maxWidth.toFloat()
                    val viewportHeight = constraints.maxHeight.toFloat()

                    fun zoomBy(factor: Float) {
                        transform = transform.zoomed(
                            factor = factor,
                            focalX = viewportWidth / 2f,
                            focalY = viewportHeight / 2f,
                            width = viewportWidth,
                            height = viewportHeight,
                        )
                    }

                    // Sayfa katmanı: zemin, mürekkep ve vurgu aynı ölçekte dönüştürülür.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = transform.scale,
                                scaleY = transform.scale,
                                translationX = transform.offsetX,
                                translationY = transform.offsetY,
                                transformOrigin = TransformOrigin(0f, 0f),
                            ),
                    ) {
                        if (state.backgroundRef == null) {
                            PageTemplateBackground(
                                templateId = state.templateId,
                                createdAt = state.createdAt,
                                plannerDate = state.plannerDate,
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
                            preset = brushPreset,
                            pageId = pageId,
                            layerId = layerId,
                            strokes = state.strokes,
                            nextZ = state.nextZ,
                            onStrokeFinished = viewModel::onStrokeFinished,
                            backgroundColor = Color.Transparent,
                            erasing = state.tool == EditorTool.ERASER,
                            onStrokesErased = viewModel::eraseStrokes,
                            lassoMode = state.tool == EditorTool.LASSO,
                            selectedStrokeIds = state.selectedStrokeIds,
                            onLassoFinished = viewModel::lassoSelect,
                            onSelectionMoved = viewModel::moveSelection,
                            panMode = state.tool == EditorTool.HAND,
                            onPan = { dx, dy ->
                                transform = transform.panned(
                                    dx = dx,
                                    dy = dy,
                                    width = viewportWidth,
                                    height = viewportHeight,
                                )
                            },
                            onTransform = { zoom, panX, panY, focalX, focalY ->
                                transform = transform.pinched(
                                    zoom = zoom,
                                    panX = panX,
                                    panY = panY,
                                    focalX = focalX,
                                    focalY = focalY,
                                    width = viewportWidth,
                                    height = viewportHeight,
                                )
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(INK_SURFACE_TAG),
                        )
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
                    }

                    // Arayüz katmanı ölçeklenmez; düğmeler her zaman aynı boyutta kalır.
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                    ) {
                        Card {
                            Row {
                                ToolButton(
                                    label = stringResource(R.string.action_pen),
                                    selected = state.tool == EditorTool.PEN,
                                    onClick = { viewModel.selectTool(EditorTool.PEN) },
                                    tag = PEN_TOOL_TAG,
                                )
                                ToolButton(
                                    label = stringResource(R.string.action_eraser),
                                    selected = state.tool == EditorTool.ERASER,
                                    onClick = { viewModel.selectTool(EditorTool.ERASER) },
                                    tag = ERASER_TOOL_TAG,
                                )
                                ToolButton(
                                    label = stringResource(R.string.action_select),
                                    selected = state.tool == EditorTool.LASSO,
                                    onClick = { viewModel.selectTool(EditorTool.LASSO) },
                                    tag = LASSO_TOOL_TAG,
                                )
                                ToolButton(
                                    label = stringResource(R.string.action_pan),
                                    selected = state.tool == EditorTool.HAND,
                                    onClick = { viewModel.selectTool(EditorTool.HAND) },
                                    tag = HAND_TOOL_TAG,
                                )
                            }
                        }
                        // Fırça ve uç yalnız kalemle çizerken anlamlıdır.
                        if (state.tool == EditorTool.PEN) {
                            Card(
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .testTag(BRUSH_CARD_TAG),
                            ) {
                                Column {
                                    Row {
                                        BrushKind.entries.forEach { kind ->
                                            ToolButton(
                                                label = kind.label(),
                                                selected = state.brush == kind,
                                                onClick = { viewModel.selectBrush(kind) },
                                                tag = "$BRUSH_TAG_PREFIX${kind.name.lowercase()}",
                                            )
                                        }
                                    }
                                    Row {
                                        BrushWidth.entries.forEach { width ->
                                            ToolButton(
                                                label = width.label(),
                                                selected = state.brushWidth == width,
                                                onClick = { viewModel.selectBrushWidth(width) },
                                                tag = "$WIDTH_TAG_PREFIX${width.name.lowercase()}",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (state.selectedStrokeIds.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.selection_count,
                                        state.selectedStrokeIds.size,
                                        state.selectedStrokeIds.size,
                                    ),
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .testTag(SELECTION_COUNT_TAG),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                TextButton(
                                    onClick = { viewModel.deleteSelection() },
                                    modifier = Modifier.testTag(DELETE_SELECTION_TAG),
                                ) {
                                    Text(stringResource(R.string.action_delete_selection))
                                }
                                TextButton(
                                    onClick = { viewModel.clearSelection() },
                                    modifier = Modifier.testTag(CLEAR_SELECTION_TAG),
                                ) {
                                    Text(stringResource(R.string.action_clear_selection))
                                }
                            }
                        }
                    }
                    Card(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { zoomBy(1f / CanvasTransform.STEP) },
                                enabled = transform.scale > CanvasTransform.MIN_SCALE,
                                modifier = Modifier.testTag(ZOOM_OUT_TAG),
                            ) {
                                Text(stringResource(R.string.action_zoom_out))
                            }
                            Text(
                                text = "${(transform.scale * 100).roundToInt()}%",
                                modifier = Modifier.testTag(ZOOM_LEVEL_TAG),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            TextButton(
                                onClick = { zoomBy(CanvasTransform.STEP) },
                                enabled = transform.scale < CanvasTransform.MAX_SCALE,
                                modifier = Modifier.testTag(ZOOM_IN_TAG),
                            ) {
                                Text(stringResource(R.string.action_zoom_in))
                            }
                            TextButton(
                                onClick = { transform = CanvasTransform() },
                                enabled = transform.isZoomed,
                                modifier = Modifier.testTag(ZOOM_RESET_TAG),
                            ) {
                                Text(stringResource(R.string.action_zoom_reset))
                            }
                        }
                    }
                    state.typedText?.takeIf { it.isNotBlank() }?.let { text ->
                        Card(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(16.dp)
                                .testTag(TYPED_TEXT_TAG),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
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
                    if (state.strokes.isEmpty() && state.typedText.isNullOrBlank()) {
                        Text(
                            text = stringResource(
                                when (state.tool) {
                                    EditorTool.ERASER -> R.string.editor_hint_eraser
                                    EditorTool.LASSO -> R.string.editor_hint_lasso
                                    EditorTool.HAND -> R.string.editor_hint_pan
                                    EditorTool.PEN -> R.string.editor_hint
                                },
                            ),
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
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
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

    if (showAddPageDialog) {
        AddPageDialog(
            onDismiss = { showAddPageDialog = false },
            onConfirm = { template ->
                showAddPageDialog = false
                viewModel.addPage(template)
            },
        )
    }

    if (showChangeTemplateDialog) {
        ChangeTemplateDialog(
            current = PageTemplate.fromId(state.templateId) ?: PageTemplate.Blank,
            imported = state.backgroundRef != null,
            onDismiss = { showChangeTemplateDialog = false },
            onConfirm = { template ->
                showChangeTemplateDialog = false
                viewModel.changeTemplate(template)
            },
        )
    }
}

@Composable
private fun BrushKind.label(): String = stringResource(
    when (this) {
        BrushKind.BALLPOINT -> R.string.brush_ballpoint
        BrushKind.PENCIL -> R.string.brush_pencil
        BrushKind.HIGHLIGHTER -> R.string.brush_highlighter
        BrushKind.FOUNTAIN -> R.string.brush_fountain
    },
)

@Composable
private fun BrushWidth.label(): String = stringResource(
    when (this) {
        BrushWidth.THIN -> R.string.width_thin
        BrushWidth.MEDIUM -> R.string.width_medium
        BrushWidth.THICK -> R.string.width_thick
    },
)

@Composable
private fun ToolButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                Color.Transparent
            },
        ),
        modifier = Modifier.testTag(tag),
    ) {
        Text(label)
    }
}

@Composable
private fun AddPageDialog(
    onDismiss: () -> Unit,
    onConfirm: (PageTemplate) -> Unit,
) {
    var templateId by rememberSaveable { mutableStateOf(PageTemplate.Blank.id) }
    val selected = PageTemplate.fromId(templateId) ?: PageTemplate.Blank

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_add_page_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.field_page_template),
                    style = MaterialTheme.typography.labelLarge,
                )
                TemplatePicker(
                    selected = selected,
                    onSelect = { templateId = it.id },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected) },
                modifier = Modifier.testTag(ADD_PAGE_CONFIRM_TAG),
            ) {
                Text(stringResource(R.string.action_add_page))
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
private fun ChangeTemplateDialog(
    current: PageTemplate,
    imported: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (PageTemplate) -> Unit,
) {
    var templateId by rememberSaveable(current.id) { mutableStateOf(current.id) }
    val selected = PageTemplate.fromId(templateId) ?: current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_change_template_title)) },
        text = {
            Column {
                if (imported) {
                    Text(stringResource(R.string.template_imported_locked))
                } else {
                    Text(
                        text = stringResource(R.string.field_page_template),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    TemplatePicker(
                        selected = selected,
                        onSelect = { templateId = it.id },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            if (!imported) {
                TextButton(
                    onClick = { onConfirm(selected) },
                    modifier = Modifier.testTag(TEMPLATE_CHANGE_CONFIRM_TAG),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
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
const val PEN_TOOL_TAG = "tool-pen"
const val ERASER_TOOL_TAG = "tool-eraser"
const val LASSO_TOOL_TAG = "tool-lasso"
const val HAND_TOOL_TAG = "tool-hand"
const val SELECTION_COUNT_TAG = "selection-count"
const val DELETE_SELECTION_TAG = "selection-delete"
const val CLEAR_SELECTION_TAG = "selection-clear"
const val BRUSH_CARD_TAG = "brush-card"
const val BRUSH_TAG_PREFIX = "brush-"
const val WIDTH_TAG_PREFIX = "width-"
const val ZOOM_IN_TAG = "action-zoom-in"
const val ZOOM_OUT_TAG = "action-zoom-out"
const val ZOOM_RESET_TAG = "action-zoom-reset"
const val ZOOM_LEVEL_TAG = "zoom-level"
const val ADD_PAGE_TAG = "action-add-page"
const val ADD_PAGE_CONFIRM_TAG = "action-add-page-confirm"
const val TEMPLATE_ACTION_TAG = "action-change-template"
const val TEMPLATE_CHANGE_CONFIRM_TAG = "action-change-template-confirm"
const val RECOGNIZE_TAG = "action-recognize"
const val RECOGNIZED_TEXT_TAG = "recognized-text"
const val RECOGNITION_ERROR_TAG = "recognition-error"
const val TYPED_TEXT_TAG = "typed-text"
const val BACKGROUND_TAG = "page-background"
