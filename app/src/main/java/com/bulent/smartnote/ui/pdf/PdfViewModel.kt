package com.bulent.smartnote.ui.pdf

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.pdf.PdfAnnotationStroke
import com.bulent.smartnote.pdf.PdfDocumentSource
import com.bulent.smartnote.pdf.PdfExporter
import com.bulent.smartnote.pdf.PdfPageSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * PDF görüntüleyici durumu. Açıklamalar sayfa puntosunda tutulur ve oturum boyunca bellekte kalır;
 * dışa aktarma seçilen dosyaya bütün sayfaları açıklamalarla birlikte yazar.
 */
data class PdfUiState(
    val title: String = "",
    val opened: Boolean = false,
    val pageIndex: Int = 0,
    val pageCount: Int = 0,
    val pageSize: PdfPageSize? = null,
    val bitmap: Bitmap? = null,
    val strokes: List<PdfAnnotationStroke> = emptyList(),
    val annotations: Map<Int, List<PdfAnnotationStroke>> = emptyMap(),
    val loading: Boolean = false,
    val exporting: Boolean = false,
    val message: PdfMessage? = null,
)

enum class PdfMessage { OPEN_FAILED, EXPORT_FAILED, EXPORTED }

class PdfViewModel(private val appContext: Context) : ViewModel() {

    private val _state = MutableStateFlow(PdfUiState())
    val state: StateFlow<PdfUiState> = _state.asStateFlow()

    private var source: PdfDocumentSource? = null

    /** SAF ile seçilen PDF'i açar; ilk sayfayı çizer. Önceki belge varsa kapatılır. */
    fun open(uri: Uri) {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    source?.close()
                    source = null
                    val opened = PdfDocumentSource.open(appContext, uri)
                    source = opened
                    OpenedPdf(
                        title = displayName(uri) ?: uri.lastPathSegment.orEmpty(),
                        pageCount = opened.pageCount,
                        pageSize = opened.pageSize(0),
                        bitmap = opened.render(0),
                    )
                }
            }
            result.onSuccess { pdf ->
                _state.value = PdfUiState(
                    title = pdf.title,
                    opened = true,
                    pageCount = pdf.pageCount,
                    pageSize = pdf.pageSize,
                    bitmap = pdf.bitmap,
                )
            }.onFailure {
                source?.close()
                source = null
                _state.update {
                    it.copy(loading = false, opened = false, message = PdfMessage.OPEN_FAILED)
                }
            }
        }
    }

    fun previousPage() = goTo(_state.value.pageIndex - 1)

    fun nextPage() = goTo(_state.value.pageIndex + 1)

    private fun goTo(index: Int) {
        val current = source ?: return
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
        _state.update { state ->
            val updated = state.annotations +
                (state.pageIndex to (state.annotations[state.pageIndex].orEmpty() + stroke))
            state.copy(annotations = updated, strokes = updated[state.pageIndex].orEmpty())
        }
    }

    fun undoAnnotation() {
        _state.update { state ->
            val current = state.annotations[state.pageIndex].orEmpty()
            if (current.isEmpty()) return@update state
            val updated = state.annotations + (state.pageIndex to current.dropLast(1))
            state.copy(annotations = updated, strokes = updated[state.pageIndex].orEmpty())
        }
    }

    /** Bütün sayfaları ve açıklamaları seçilen hedefe PDF olarak yazar. */
    fun export(uri: Uri) {
        val current = source ?: return
        if (_state.value.exporting) return
        val annotations = _state.value.annotations
        viewModelScope.launch {
            _state.update { it.copy(exporting = true, message = null) }
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { output ->
                        PdfExporter(current).export(output, annotations)
                    } ?: error("Çıktı akışı açılamadı")
                }.isSuccess
            }
            _state.update {
                it.copy(
                    exporting = false,
                    message = if (success) PdfMessage.EXPORTED else PdfMessage.EXPORT_FAILED,
                )
            }
        }
    }

    override fun onCleared() {
        source?.close()
        source = null
    }

    private fun displayName(uri: Uri): String? = runCatching {
        appContext.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private data class OpenedPdf(
        val title: String,
        val pageCount: Int,
        val pageSize: PdfPageSize,
        val bitmap: Bitmap,
    )
}
