package com.bulent.smartnote.ui.pdf

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bulent.smartnote.R
import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.ink.InkSurface
import com.bulent.smartnote.pdf.PdfCrop
import com.bulent.smartnote.pdf.PdfExportPhase
import com.bulent.smartnote.pdf.PdfInkMapper
import com.bulent.smartnote.pdf.PdfPageLayout
import com.bulent.smartnote.pdf.PdfPlanEntry
import com.bulent.smartnote.pdf.PdfPlanPage
import kotlin.math.roundToInt

/**
 * PDF ekranı: SAF ile PDF açar, sayfayı PdfRenderer ile çizer, üzerine S Pen/fare ile vektörel
 * açıklama yazdırır ve sayfaları açıklamalarla birlikte yeni bir PDF olarak dışa aktarır.
 * Açıklamalar oturum boyunca bellekte tutulur; kalıcı PDF proje kaydı sonraki adımdadır.
 *
 * Sayfa yönetimi (ekle, sil, sırala, döndür, kırp, birleştir, aralık) yalnızca **dışa aktarılan**
 * PDF'e uygulanır; görüntüleyici açık belgenin kaynak sayfalarını göstermeye devam eder.
 */
@Composable
fun PdfScreen(
    viewModel: PdfViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Bazı test/önizleme ortamlarında sağlanmayan ActivityResultRegistryOwner'ı burada garanti
    // ediyoruz; SAF başlatıcıları aksi halde "No ActivityResultRegistryOwner" ile düşer.
    val activity = LocalActivityResultRegistryOwner.current
        ?: LocalView.current.context.findComponentActivity()
        ?: LocalContext.current.findComponentActivity()
    if (activity != null) {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides activity) {
            PdfScreenContent(viewModel = viewModel, onBack = onBack, modifier = modifier)
        }
    } else {
        PdfScreenContent(viewModel = viewModel, onBack = onBack, modifier = modifier)
    }
}

@Composable
private fun PdfScreenContent(
    viewModel: PdfViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // SAF seçicisi açıkken ekran dönerse yanlışlıkla tüm PDF'in aktarılmaması için dışa aktarma
    // seçimi `rememberSaveable` ile korunur.
    var exportMode by rememberSaveable { mutableIntStateOf(EXPORT_MODE_PLAN) }
    var exportPage by rememberSaveable { mutableIntStateOf(0) }
    var exportRange by rememberSaveable { mutableStateOf("") }
    var pagesOpen by rememberSaveable { mutableStateOf(false) }
    var cropIndex by rememberSaveable { mutableIntStateOf(NO_PAGE) }
    var rangeOpen by rememberSaveable { mutableStateOf(false) }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::open) }
    val mergeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::merge) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(PDF_MIME_TYPE),
    ) { uri ->
        uri?.let { target ->
            val selection = when (exportMode) {
                EXPORT_MODE_PAGE -> PdfExportSelection.Page(exportPage)
                EXPORT_MODE_RANGE -> PdfExportSelection.Range(exportRange)
                else -> PdfExportSelection.Plan
            }
            viewModel.export(target, selection)
        }
    }

    fun startExport(mode: Int, page: Int = 0, range: String = "", fileName: String) {
        exportMode = mode
        exportPage = page
        exportRange = range
        exportLauncher.launch(fileName)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(TAG),
        topBar = {
            SmartnoteTopBar(
                title = state.title.ifBlank { stringResource(R.string.pdf_title) },
                onBack = onBack,
                backContentDescription = stringResource(R.string.action_back),
                actions = {
                    if (state.opened) {
                        TextButton(
                            onClick = { pagesOpen = true },
                            enabled = !state.exporting,
                            modifier = Modifier.testTag(PAGES_TAG),
                        ) {
                            Text(stringResource(R.string.pdf_pages))
                        }
                        TextButton(
                            onClick = {
                                startExport(
                                    mode = EXPORT_MODE_PAGE,
                                    page = state.pageIndex,
                                    fileName = pageExportFileName(state.pageIndex),
                                )
                            },
                            enabled = !state.exporting,
                            modifier = Modifier.testTag(EXPORT_PAGE_TAG),
                        ) {
                            Text(stringResource(R.string.pdf_export_page))
                        }
                        TextButton(
                            onClick = {
                                startExport(mode = EXPORT_MODE_PLAN, fileName = EXPORT_FILE_NAME)
                            },
                            enabled = !state.exporting,
                            modifier = Modifier.testTag(EXPORT_TAG),
                        ) {
                            Text(
                                stringResource(
                                    if (state.exporting) {
                                        R.string.pdf_exporting
                                    } else {
                                        R.string.pdf_export
                                    },
                                ),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                !state.opened -> Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pdf_open_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = { openLauncher.launch(arrayOf(PDF_MIME_TYPE)) },
                        modifier = Modifier.testTag(OPEN_TAG),
                    ) {
                        Text(stringResource(R.string.pdf_open))
                    }
                }

                else -> PdfPageContent(state = state, viewModel = viewModel)
            }

            if (state.exporting) {
                PdfExportProgressDialog(
                    phase = state.exportPhase,
                    done = state.exportDone,
                    total = state.exportTotal,
                    onCancel = viewModel::cancelExport,
                )
            }

            state.message?.let { message ->
                Text(
                    text = stringResource(message.textResource()),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .testTag(MESSAGE_TAG),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message == PdfMessage.EXPORTED) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }

            if (state.opened && pagesOpen) {
                PdfPageSheet(
                    state = state,
                    onDismiss = { pagesOpen = false },
                    onDelete = viewModel::deletePlanPage,
                    onMove = viewModel::movePlanPage,
                    onRotate = viewModel::rotatePlanPage,
                    onCrop = { index -> cropIndex = index },
                    onAddBlank = { viewModel.insertBlankPage(state.plan.pageCount - 1) },
                    onMerge = { mergeLauncher.launch(arrayOf(PDF_MIME_TYPE)) },
                    onRange = { rangeOpen = true },
                    onReset = viewModel::resetPlan,
                )
            }

            val cropEntry = state.plan.entries.getOrNull(cropIndex)
            if (cropEntry != null) {
                LaunchedEffect(cropIndex) { viewModel.loadCropPreview(cropIndex) }
                PdfCropDialog(
                    preview = state.cropPreview,
                    initial = cropEntry.crop,
                    onDismiss = {
                        cropIndex = NO_PAGE
                        viewModel.clearCropPreview()
                    },
                    onApply = { crop ->
                        viewModel.cropPlanPage(cropIndex, crop)
                        cropIndex = NO_PAGE
                        viewModel.clearCropPreview()
                    },
                )
            }

            if (rangeOpen) {
                PdfRangeDialog(
                    spec = exportRange,
                    onSpecChange = { exportRange = it },
                    onDismiss = { rangeOpen = false },
                    onExport = { spec ->
                        rangeOpen = false
                        startExport(
                            mode = EXPORT_MODE_RANGE,
                            range = spec,
                            fileName = rangeExportFileName(spec),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun PdfPageContent(
    state: PdfUiState,
    viewModel: PdfViewModel,
) {
    val pageSize = state.pageSize ?: return
    val bitmap = state.bitmap ?: return

    Column(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val canvas = PdfPageLayout.fit(
                page = pageSize,
                maxWidthPx = constraints.maxWidth.toFloat(),
                maxHeightPx = constraints.maxHeight.toFloat(),
            )
            val density = LocalDensity.current
            val pageId = remember(state.pageIndex) { PageId.of("pdf-page-${state.pageIndex}") }
            val layerId = remember { LayerId.of("pdf-annotations") }
            val displayStrokes = remember(
                state.strokes,
                pageSize,
                canvas,
                pageId,
                layerId,
                density,
            ) {
                state.strokes.mapIndexed { index, annotation ->
                    PdfInkMapper.toDisplayStroke(
                        annotation = annotation,
                        page = pageSize,
                        canvasWidthPx = canvas.widthPx,
                        canvasHeightPx = canvas.heightPx,
                        pageId = pageId,
                        layerId = layerId,
                        z = index,
                        density = density.density,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(
                        width = with(density) { canvas.widthPx.toDp() },
                        height = with(density) { canvas.heightPx.toDp() },
                    )
                    .testTag(CANVAS_TAG),
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(
                        R.string.pdf_page_description,
                        state.pageIndex + 1,
                    ),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                )
                InkSurface(
                    preset = BrushPreset.ballpoint(),
                    pageId = pageId,
                    layerId = layerId,
                    strokes = displayStrokes,
                    nextZ = displayStrokes.size,
                    onStrokeFinished = { stroke ->
                        viewModel.addAnnotation(
                            PdfInkMapper.toPageStroke(
                                stroke = stroke,
                                page = pageSize,
                                canvasWidthPx = canvas.widthPx,
                                canvasHeightPx = canvas.heightPx,
                                density = density.density,
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                    backgroundColor = Color.Transparent,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = viewModel::previousPage,
                enabled = state.pageIndex > 0 && !state.loading,
            ) {
                Text(stringResource(R.string.pdf_previous))
            }
            Text(
                text = stringResource(
                    R.string.pdf_page_counter,
                    state.pageIndex + 1,
                    state.pageCount,
                ),
                style = MaterialTheme.typography.labelLarge,
            )
            TextButton(
                onClick = viewModel::nextPage,
                enabled = state.pageIndex < state.pageCount - 1 && !state.loading,
            ) {
                Text(stringResource(R.string.pdf_next))
            }
            TextButton(
                onClick = viewModel::undoAnnotation,
                enabled = state.strokes.isNotEmpty(),
            ) {
                Text(stringResource(R.string.action_undo))
            }
        }
    }
}

/** Dışa aktarılacak sayfaların düzenlendiği panel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfPageSheet(
    state: PdfUiState,
    onDismiss: () -> Unit,
    onDelete: (Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onRotate: (index: Int, clockwise: Boolean) -> Unit,
    onCrop: (Int) -> Unit,
    onAddBlank: () -> Unit,
    onMerge: () -> Unit,
    onRange: () -> Unit,
    onReset: () -> Unit,
) {
    val plan = state.plan
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.pdf_pages_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.pdf_pages_hint),
                style = MaterialTheme.typography.bodySmall,
            )
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                plan.entries.forEachIndexed { index, entry ->
                    PlanRow(
                        index = index,
                        entry = entry,
                        canDelete = plan.pageCount > 1,
                        canMoveDown = index < plan.pageCount - 1,
                        canMoveUp = index > 0,
                        onDelete = { onDelete(index) },
                        onMoveDown = { onMove(index, index + 1) },
                        onMoveUp = { onMove(index, index - 1) },
                        onRotate = { clockwise -> onRotate(index, clockwise) },
                        onCrop = { onCrop(index) },
                    )
                    HorizontalDivider()
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onAddBlank) {
                    Text(stringResource(R.string.pdf_page_add_blank))
                }
                TextButton(
                    onClick = onMerge,
                    enabled = !state.loading && !state.exporting,
                ) {
                    Text(stringResource(R.string.pdf_merge))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = onRange,
                    enabled = !state.loading && !state.exporting,
                ) {
                    Text(stringResource(R.string.pdf_export_range))
                }
                TextButton(
                    onClick = onReset,
                    enabled = !state.loading && !state.exporting,
                ) {
                    Text(stringResource(R.string.pdf_plan_reset))
                }
            }
        }
    }
}

@Composable
private fun PlanRow(
    index: Int,
    entry: PdfPlanEntry,
    canDelete: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRotate: (clockwise: Boolean) -> Unit,
    onCrop: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.width(28.dp),
            )
            Text(
                text = when (val page = entry.page) {
                    is PdfPlanPage.Source ->
                        if (page.document == 0) {
                            stringResource(R.string.pdf_page_source, page.pageIndex + 1)
                        } else {
                            stringResource(R.string.pdf_page_merged, page.pageIndex + 1)
                        }

                    is PdfPlanPage.Blank -> stringResource(R.string.pdf_page_blank)
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (entry.rotation != 0) {
                Text(
                    text = stringResource(R.string.pdf_page_rotated, entry.rotation),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (!entry.crop.isFull) {
                Text(
                    text = stringResource(R.string.pdf_page_cropped),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val padding = PaddingValues(horizontal = 8.dp)
            TextButton(onClick = { onRotate(false) }, contentPadding = padding) {
                Text(stringResource(R.string.pdf_page_rotate_left))
            }
            TextButton(onClick = { onRotate(true) }, contentPadding = padding) {
                Text(stringResource(R.string.pdf_page_rotate_right))
            }
            TextButton(onClick = onMoveUp, enabled = canMoveUp, contentPadding = padding) {
                Text(stringResource(R.string.pdf_page_move_up))
            }
            TextButton(onClick = onMoveDown, enabled = canMoveDown, contentPadding = padding) {
                Text(stringResource(R.string.pdf_page_move_down))
            }
            TextButton(
                onClick = onCrop,
                enabled = entry.page is PdfPlanPage.Source,
                contentPadding = padding,
            ) {
                Text(stringResource(R.string.pdf_page_crop))
            }
            TextButton(onClick = onDelete, enabled = canDelete, contentPadding = padding) {
                Text(stringResource(R.string.pdf_page_delete))
            }
        }
    }
}

/** Kaynak sayfa önizlemesi üzerinde dört slider ile kırpma alanı seçtirir. */
@Composable
private fun PdfCropDialog(
    preview: android.graphics.Bitmap?,
    initial: PdfCrop,
    onDismiss: () -> Unit,
    onApply: (PdfCrop) -> Unit,
) {
    var left by remember(initial) { mutableFloatStateOf(initial.left) }
    var top by remember(initial) { mutableFloatStateOf(initial.top) }
    var right by remember(initial) { mutableFloatStateOf(initial.right) }
    var bottom by remember(initial) { mutableFloatStateOf(initial.bottom) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_crop_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (preview == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.72f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.pdf_crop_loading),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 72.dp),
                        )
                    }
                } else {
                    val ratio = preview.width.toFloat() / preview.height.toFloat()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio),
                    ) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds,
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val leftPx = size.width * left
                            val topPx = size.height * top
                            val rightPx = size.width * right
                            val bottomPx = size.height * bottom
                            val mask = Color.Black.copy(alpha = 0.55f)
                            drawRect(mask, Offset.Zero, Size(size.width, topPx))
                            drawRect(mask, Offset(0f, bottomPx), Size(size.width, size.height - bottomPx))
                            drawRect(mask, Offset(0f, topPx), Size(leftPx, bottomPx - topPx))
                            drawRect(
                                mask,
                                Offset(rightPx, topPx),
                                Size(size.width - rightPx, bottomPx - topPx),
                            )
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(leftPx, topPx),
                                size = Size(rightPx - leftPx, bottomPx - topPx),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }
                }
                CropSlider(
                    label = R.string.pdf_crop_left,
                    value = left,
                    range = 0f..(right - PdfCrop.MIN_SIZE - MIN_CROP_STEP)
                        .coerceAtLeast(MIN_CROP_STEP),
                    onChange = { left = it },
                )
                CropSlider(
                    label = R.string.pdf_crop_top,
                    value = top,
                    range = 0f..(bottom - PdfCrop.MIN_SIZE - MIN_CROP_STEP)
                        .coerceAtLeast(MIN_CROP_STEP),
                    onChange = { top = it },
                )
                CropSlider(
                    label = R.string.pdf_crop_right,
                    value = right,
                    range = (left + PdfCrop.MIN_SIZE + MIN_CROP_STEP).coerceAtMost(1f)..1f,
                    onChange = { right = it },
                )
                CropSlider(
                    label = R.string.pdf_crop_bottom,
                    value = bottom,
                    range = (top + PdfCrop.MIN_SIZE + MIN_CROP_STEP).coerceAtMost(1f)..1f,
                    onChange = { bottom = it },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(PdfCrop(left, top, right, bottom)) }) {
                Text(stringResource(R.string.pdf_crop_apply))
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        left = 0f
                        top = 0f
                        right = 1f
                        bottom = 1f
                    },
                ) {
                    Text(stringResource(R.string.pdf_crop_reset))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}

@Composable
private fun CropSlider(
    label: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(
            text = "${stringResource(label)} %${(value * 100).roundToInt()}",
            style = MaterialTheme.typography.labelMedium,
        )
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
        )
    }
}

/** Uzun dışa aktarmada sayfa sayacı, aşama metni ve iptal düğmesi; dışarı dokunmakla kapanmaz. */
@Composable
private fun PdfExportProgressDialog(
    phase: PdfExportPhase?,
    done: Int,
    total: Int,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.pdf_exporting_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (phase == PdfExportPhase.RENDER) {
                    LinearProgressIndicator(
                        progress = {
                            if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.pdf_export_progress, done, total))
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(
                            when (phase) {
                                PdfExportPhase.TEXT -> R.string.pdf_export_text_layer
                                PdfExportPhase.MERGE -> R.string.pdf_export_merging
                                else -> R.string.pdf_exporting
                            },
                        ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun PdfRangeDialog(
    spec: String,
    onSpecChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onExport: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_range_title)) },
        text = {
            OutlinedTextField(
                value = spec,
                onValueChange = onSpecChange,
                singleLine = true,
                label = { Text(stringResource(R.string.pdf_range_hint)) },
                modifier = Modifier.testTag(RANGE_INPUT_TAG),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onExport(spec.trim()) },
                enabled = spec.isNotBlank(),
            ) {
                Text(stringResource(R.string.pdf_export))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun PdfMessage.textResource(): Int = when (this) {
    PdfMessage.OPEN_FAILED -> R.string.pdf_open_failed
    PdfMessage.MERGE_FAILED -> R.string.pdf_merge_failed
    PdfMessage.EXPORT_FAILED -> R.string.pdf_export_failed
    PdfMessage.EXPORTED -> R.string.pdf_exported
    PdfMessage.EXPORT_CANCELLED -> R.string.pdf_export_cancelled
    PdfMessage.SAVE_FAILED -> R.string.pdf_save_failed
    PdfMessage.RANGE_INVALID -> R.string.pdf_range_invalid
    PdfMessage.PAGE_REMOVED -> R.string.pdf_page_removed
}

private fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

private const val PDF_MIME_TYPE = "application/pdf"

/** Dışa aktarma seçimi: plan (tümü), tek kaynak sayfa ya da aralık. */
private const val EXPORT_MODE_PLAN = 0
private const val EXPORT_MODE_PAGE = 1
private const val EXPORT_MODE_RANGE = 2

/** Geçerli kırpma diyalogu yok. */
private const val NO_PAGE = -1

/** Slider aralıklarının boş kalmaması ve kırpmanın MIN_SIZE'ı aşması için küçük pay. */
private const val MIN_CROP_STEP = 0.001f

private const val EXPORT_FILE_NAME = "smartnote-annotated.pdf"

private fun pageExportFileName(pageIndex: Int): String =
    "smartnote-page-${pageIndex + 1}.pdf"

private fun rangeExportFileName(spec: String): String =
    "smartnote-pages-${spec.replace(',', '_')}.pdf"

const val TAG = "screen-pdf"
const val OPEN_TAG = "action-pdf-open"
const val PAGES_TAG = "action-pdf-pages"
const val EXPORT_TAG = "action-pdf-export"
const val EXPORT_PAGE_TAG = "action-pdf-export-page"
const val CANVAS_TAG = "pdf-canvas"
const val MESSAGE_TAG = "pdf-message"
const val RANGE_INPUT_TAG = "pdf-range-input"
