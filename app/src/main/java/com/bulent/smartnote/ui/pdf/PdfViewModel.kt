package com.bulent.smartnote.ui.pdf

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.document.PdfAnnotationRecord
import com.bulent.smartnote.document.PdfAnnotationRepository
import com.bulent.smartnote.pdf.PdfAnnotationStroke
import com.bulent.smartnote.pdf.PdfCrop
import com.bulent.smartnote.pdf.PdfDocumentSource
import com.bulent.smartnote.pdf.PdfExportCancelled
import com.bulent.smartnote.pdf.PdfExportPhase
import com.bulent.smartnote.pdf.PdfExportProgress
import com.bulent.smartnote.pdf.PdfFingerprint
import com.bulent.smartnote.pdf.PdfPagePlan
import com.bulent.smartnote.pdf.PdfPageSize
import com.bulent.smartnote.pdf.PdfPageWriter
import com.bulent.smartnote.pdf.PdfPlanPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * PDF görüntüleyici durumu. Açıklamalar sayfa puntosunda tutulur ve oturum boyunca bellekte kalır.
 *
 * [plan] çıktı PDF'inin sayfa düzenidir; görüntüleyici her zaman **açık** PDF'in kaynak sayfalarını
 * gösterir, düzenlemeler (silme, sıralama, döndürme, kırpma, boş sayfa, birleştirme) dışa aktarmada
 * uygulanır. [bitmap], [pageIndex] ve [strokes] bu yüzden kaynak sayfa indeksini kullanır.
 */
data class PdfUiState(
    val title: String = "",
    val documentKey: String? = null,
    val opened: Boolean = false,
    val pageIndex: Int = 0,
    val pageCount: Int = 0,
    val pageSize: PdfPageSize? = null,
    val bitmap: Bitmap? = null,
    val strokes: List<PdfAnnotationStroke> = emptyList(),
    val annotations: Map<Int, List<PdfAnnotationStroke>> = emptyMap(),
    val plan: PdfPagePlan = PdfPagePlan.empty(),
    val cropPreview: Bitmap? = null,
    val loading: Boolean = false,
    val exporting: Boolean = false,
    val exportPhase: PdfExportPhase? = null,
    val exportDone: Int = 0,
    val exportTotal: Int = 0,
    val message: PdfMessage? = null,
)

enum class PdfMessage {
    OPEN_FAILED,
    MERGE_FAILED,
    EXPORT_FAILED,
    EXPORTED,
    EXPORT_CANCELLED,
    SAVE_FAILED,
    RANGE_INVALID,
    PAGE_REMOVED,
}

/** Dışa aktarılacak sayfa seçimi; [PdfPagePlan]'a karşı çözülür. */
sealed interface PdfExportSelection {

    /** Planın bütün sayfaları. */
    data object Plan : PdfExportSelection

    /** Açık PDF'in [sourcePageIndex] kaynak sayfası (planda nerede durursa o konumda). */
    data class Page(val sourcePageIndex: Int) : PdfExportSelection

    /** Plan sırasına göre `"1-3,5"` biçiminde aralık. */
    data class Range(val spec: String) : PdfExportSelection
}

class PdfViewModel(
    private val appContext: Context,
    private val annotationStore: PdfAnnotationRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PdfUiState())
    val state: StateFlow<PdfUiState> = _state.asStateFlow()

    /** Açık PDF ve birleştirilen PDF'ler; sıra plandaki belge indeksleriyle aynıdır. */
    private val sources = mutableListOf<PdfDocumentSource>()
    private val writeLock = Mutex()

    /** Kooperatif iptal bayrağı: yazıcı sayfa/aşama sınırında kontrol eder. */
    private val exportCancelled = AtomicBoolean(false)

    private val openedSource: PdfDocumentSource? get() = sources.firstOrNull()

    /** SAF ile seçilen PDF'i açar; ilk sayfayı çizer. Önceki belgeler kapatılır. */
    fun open(uri: Uri) {
        val current = _state.value
        if (current.loading || current.exporting) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val documentKey = appContext.contentResolver.openInputStream(uri)
                        ?.use(PdfFingerprint::of)
                        ?: error("PDF içeriği okunamadı: $uri")
                    val opened = PdfDocumentSource.open(appContext, uri)
                    try {
                        OpenedPdf(
                            source = opened,
                            title = displayName(uri) ?: uri.lastPathSegment.orEmpty(),
                            documentKey = documentKey,
                            pageCount = opened.pageCount,
                            pageSize = opened.pageSize(0),
                            bitmap = opened.render(0),
                            records = annotationStore.forDocument(documentKey),
                        )
                    } catch (error: Exception) {
                        opened.close()
                        throw error
                    }
                }
            }
            result.onSuccess { pdf ->
                closeSources()
                sources += pdf.source
                val restored = pdf.records.toUiAnnotations()
                _state.value = PdfUiState(
                    title = pdf.title,
                    documentKey = pdf.documentKey,
                    opened = true,
                    pageCount = pdf.pageCount,
                    pageSize = pdf.pageSize,
                    bitmap = pdf.bitmap,
                    annotations = restored,
                    strokes = restored[0].orEmpty(),
                    plan = PdfPagePlan.of(pdf.pageCount),
                )
            }.onFailure {
                _state.update {
                    it.copy(loading = false, opened = false, message = PdfMessage.OPEN_FAILED)
                }
            }
        }
    }

    fun previousPage() = goTo(_state.value.pageIndex - 1)

    fun nextPage() = goTo(_state.value.pageIndex + 1)

    private fun goTo(index: Int) {
        val current = openedSource ?: return
        if (index !in 0 until current.pageCount || _state.value.loading) return
        _state.update {
            it.copy(
                pageIndex = index,
                pageSize = current.pageSize(index),
                strokes = it.annotations[index].orEmpty(),
                loading = true,
                message = null,
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { current.render(index) } }
            result.onSuccess { bitmap ->
                _state.update { it.copy(bitmap = bitmap, loading = false) }
            }.onFailure {
                _state.update { it.copy(loading = false, message = PdfMessage.OPEN_FAILED) }
            }
        }
    }

    fun addAnnotation(stroke: PdfAnnotationStroke) {
        val snapshot = _state.value
        val documentKey = snapshot.documentKey ?: return
        val pageIndex = snapshot.pageIndex
        val z = snapshot.strokes.size
        _state.update { state ->
            val updated = state.annotations +
                (state.pageIndex to (state.annotations[state.pageIndex].orEmpty() + stroke))
            state.copy(annotations = updated, strokes = updated[state.pageIndex].orEmpty())
        }
        persist {
            annotationStore.add(
                PdfAnnotationRecord(
                    documentKey = documentKey,
                    pageIndex = pageIndex,
                    z = z,
                    colorArgb = stroke.colorArgb,
                    widthPoints = stroke.widthPoints,
                    opacity = stroke.opacity,
                    points = stroke.points,
                ),
            )
        }
    }

    fun undoAnnotation() {
        val snapshot = _state.value
        val documentKey = snapshot.documentKey ?: return
        val pageIndex = snapshot.pageIndex
        val current = snapshot.annotations[pageIndex].orEmpty()
        if (current.isEmpty()) return
        val z = current.size - 1
        _state.update { state ->
            val updated = state.annotations + (pageIndex to current.dropLast(1))
            state.copy(annotations = updated, strokes = updated[pageIndex].orEmpty())
        }
        persist { annotationStore.remove(documentKey, pageIndex, z) }
    }

    /** Seçilen PDF'in bütün sayfalarını planın sonuna ekler (birleştirme). */
    fun merge(uri: Uri) {
        val snapshot = _state.value
        if (snapshot.loading || snapshot.exporting || !snapshot.opened) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching { PdfDocumentSource.open(appContext, uri) }
            }
            result.onSuccess { merged ->
                sources += merged
                _state.update {
                    it.copy(loading = false, plan = it.plan.appendDocument(merged.pageCount))
                }
            }.onFailure {
                _state.update { it.copy(loading = false, message = PdfMessage.MERGE_FAILED) }
            }
        }
    }

    /** Plan sayfasını siler. */
    fun deletePlanPage(index: Int) = updatePlan { it.delete(index) }

    /** Plan sayfasını [to] konumuna taşır. */
    fun movePlanPage(from: Int, to: Int) = updatePlan { it.move(from, to) }

    /** Plan sayfasını 90° döndürür. */
    fun rotatePlanPage(index: Int, clockwise: Boolean) = updatePlan { it.rotate(index, clockwise) }

    /** Plan sayfasının kırpma alanını ayarlar. */
    fun cropPlanPage(index: Int, crop: PdfCrop) = updatePlan { it.crop(index, crop) }

    /** [afterIndex] konumundan sonra geçerli sayfa boyutunda boş sayfa ekler. */
    fun insertBlankPage(afterIndex: Int) {
        val size = _state.value.pageSize ?: return
        updatePlan { it.insertBlank(afterIndex, size.widthPoints, size.heightPoints) }
    }

    /** Planı açık PDF'in özgün sayfa sırasına döndürür; birleştirilen belgeler çıkarılır. */
    fun resetPlan() {
        val pageCount = openedSource?.pageCount ?: return
        _state.update { it.copy(plan = PdfPagePlan.of(pageCount)) }
    }

    /** Kırpma diyalogu için plan sayfasının önizlemesini yükler. */
    fun loadCropPreview(index: Int) {
        val entry = _state.value.plan.entries.getOrNull(index) ?: return
        val page = entry.page as? PdfPlanPage.Source ?: return
        val document = sources.getOrNull(page.document) ?: return
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching { document.render(page.pageIndex, CROP_PREVIEW_WIDTH) }.getOrNull()
            }
            _state.update { it.copy(cropPreview = bitmap) }
        }
    }

    fun clearCropPreview() {
        _state.update { it.copy(cropPreview = null) }
    }

    /**
     * Sayfaları ve açıklamaları seçilen hedefe PDF olarak yazar. [selection] plana göre çözülür;
     * seçilen sayfa planda yoksa ya da aralık geçersizse dışa aktarma yapılmaz ve mesaj gösterilir.
     */
    fun export(uri: Uri, selection: PdfExportSelection = PdfExportSelection.Plan) {
        val snapshot = _state.value
        if (snapshot.exporting) return
        val plan = snapshot.plan
        if (plan.pageCount == 0) return
        val selected = when (selection) {
            PdfExportSelection.Plan -> plan
            is PdfExportSelection.Page ->
                plan.indexOfSource(0, selection.sourcePageIndex)?.let(plan::onlyPage)

            is PdfExportSelection.Range -> runCatching { plan.range(selection.spec) }.getOrNull()
        }
        if (selected == null) {
            val message = if (selection is PdfExportSelection.Range) {
                PdfMessage.RANGE_INVALID
            } else {
                PdfMessage.PAGE_REMOVED
            }
            _state.update { it.copy(message = message) }
            return
        }
        val annotations = snapshot.annotations
        val writerSources = sources.toList()
        exportCancelled.set(false)
        viewModelScope.launch {
            _state.update {
                it.copy(
                    exporting = true,
                    message = null,
                    exportPhase = PdfExportPhase.RENDER,
                    exportDone = 0,
                    exportTotal = selected.pageCount,
                )
            }
            val outcome = withContext(Dispatchers.IO) {
                try {
                    appContext.contentResolver.openOutputStream(uri)?.use { output ->
                        PdfPageWriter(sources = writerSources, context = appContext).write(
                            output = output,
                            plan = selected,
                            annotations = annotations,
                            onProgress = ::publishExportProgress,
                            isCancelled = { exportCancelled.get() },
                        )
                    } ?: error("Çıktı akışı açılamadı")
                    ExportOutcome.EXPORTED
                } catch (cancelled: PdfExportCancelled) {
                    ExportOutcome.CANCELLED
                } catch (error: Throwable) {
                    ExportOutcome.FAILED
                }
            }
            if (outcome == ExportOutcome.CANCELLED) {
                // SAF akışı kapatıldıktan sonra oluşan boş/yarım dosyayı silmeyi dene; bazı
                // sağlayıcılar silmeye izin vermez, bu durumda mesaj yine iptal olarak gösterilir.
                runCatching { appContext.contentResolver.delete(uri, null, null) }
            }
            _state.update {
                it.copy(
                    exporting = false,
                    exportPhase = null,
                    exportDone = 0,
                    exportTotal = 0,
                    message = when (outcome) {
                        ExportOutcome.EXPORTED -> PdfMessage.EXPORTED
                        ExportOutcome.CANCELLED -> PdfMessage.EXPORT_CANCELLED
                        ExportOutcome.FAILED -> PdfMessage.EXPORT_FAILED
                    },
                )
            }
        }
    }

    /** Kullanıcı "İptal"e bastığında çağrılır; yazıcı en geç bir sayfa sınırında durur. */
    fun cancelExport() {
        if (_state.value.exporting) exportCancelled.set(true)
    }

    private fun publishExportProgress(progress: PdfExportProgress) {
        _state.update { state ->
            if (!state.exporting) {
                state
            } else {
                state.copy(
                    exportPhase = progress.phase,
                    exportDone = progress.completedPages,
                    exportTotal = progress.totalPages,
                )
            }
        }
    }

    override fun onCleared() {
        closeSources()
    }

    private fun closeSources() {
        sources.forEach { source -> runCatching { source.close() } }
        sources.clear()
    }

    private inline fun updatePlan(transform: (PdfPagePlan) -> PdfPagePlan) {
        _state.update { state ->
            val next = runCatching { transform(state.plan) }.getOrNull() ?: state.plan
            state.copy(plan = next)
        }
    }

    /**
     * Diske yazma işini ViewModel temizlenirken bile bitirir; hızlı çizim/geri alma sırası
     * [writeLock] ile korunur. Hata sessizce yutulmaz, arayüze bildirilir.
     */
    private fun persist(block: () -> Unit) {
        viewModelScope.launch {
            val result = withContext(NonCancellable + Dispatchers.IO) {
                writeLock.withLock { runCatching(block) }
            }
            if (result.isFailure) {
                _state.update { it.copy(message = PdfMessage.SAVE_FAILED) }
            }
        }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        appContext.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private data class OpenedPdf(
        val source: PdfDocumentSource,
        val title: String,
        val documentKey: String,
        val pageCount: Int,
        val pageSize: PdfPageSize,
        val bitmap: Bitmap,
        val records: List<PdfAnnotationRecord>,
    )

    private companion object {
        /** Kırpma diyalogu önizlemesinin genişliği (piksel). */
        const val CROP_PREVIEW_WIDTH = 1200
    }

    private enum class ExportOutcome { EXPORTED, CANCELLED, FAILED }
}

private fun List<PdfAnnotationRecord>.toUiAnnotations(): Map<Int, List<PdfAnnotationStroke>> =
    groupBy { it.pageIndex }.mapValues { (_, records) ->
        records.sortedBy { it.z }.map { record ->
            PdfAnnotationStroke(
                points = record.points,
                colorArgb = record.colorArgb,
                widthPoints = record.widthPoints,
                opacity = record.opacity,
            )
        }
    }
