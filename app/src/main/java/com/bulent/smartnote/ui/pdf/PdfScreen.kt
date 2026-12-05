package com.bulent.smartnote.ui.pdf

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.bulent.smartnote.pdf.PdfInkMapper
import com.bulent.smartnote.pdf.PdfPageLayout
import com.bulent.smartnote.pdf.PdfPageSize

/**
 * PDF ekranı: SAF ile PDF açar, sayfayı PdfRenderer ile çizer, üzerine S Pen/fare ile vektörel
 * açıklama yazdırır ve bütün sayfaları açıklamalarla birlikte yeni bir PDF olarak dışa aktarır.
 * Açıklamalar oturum boyunca bellekte tutulur; kalıcı PDF proje kaydı sonraki adımdadır.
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
    // Dışa aktarma hedefi seçilirken hangi sayfaların yazılacağı: [ALL_PAGES] bütün sayfalar,
    // aksi halde yalnızca o sayfa indeksi. `rememberSaveable` sayesinde SAF seçici açıkken ekran
    // dönerse seçim korunur ve yanlışlıkla tüm PDF aktarılmaz.
    var exportPage by rememberSaveable { mutableIntStateOf(ALL_PAGES) }
    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::open) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(PDF_MIME_TYPE),
    ) { uri ->
        uri?.let { target ->
            viewModel.export(
                uri = target,
                pages = exportPage.takeIf { page -> page >= 0 }?.let { page -> listOf(page) },
            )
        }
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
                            onClick = {
                                exportPage = state.pageIndex
                                exportLauncher.launch(pageExportFileName(state.pageIndex))
                            },
                            enabled = !state.exporting,
                            modifier = Modifier.testTag(EXPORT_PAGE_TAG),
                        ) {
                            Text(stringResource(R.string.pdf_export_page))
                        }
                        TextButton(
                            onClick = {
                                exportPage = ALL_PAGES
                                exportLauncher.launch(EXPORT_FILE_NAME)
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

private fun PdfMessage.textResource(): Int = when (this) {
    PdfMessage.OPEN_FAILED -> R.string.pdf_open_failed
    PdfMessage.EXPORT_FAILED -> R.string.pdf_export_failed
    PdfMessage.EXPORTED -> R.string.pdf_exported
    PdfMessage.SAVE_FAILED -> R.string.pdf_save_failed
}

private fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

private const val PDF_MIME_TYPE = "application/pdf"

/** Dışa aktarmada "tüm sayfalar" seçimini temsil eden, kaydedilebilir sayfa indeksi. */
private const val ALL_PAGES = -1
private const val EXPORT_FILE_NAME = "smartnote-annotated.pdf"

private fun pageExportFileName(pageIndex: Int): String =
    "smartnote-page-${pageIndex + 1}.pdf"

const val TAG = "screen-pdf"
const val OPEN_TAG = "action-pdf-open"
const val EXPORT_TAG = "action-pdf-export"
const val EXPORT_PAGE_TAG = "action-pdf-export-page"
const val CANVAS_TAG = "pdf-canvas"
const val MESSAGE_TAG = "pdf-message"
