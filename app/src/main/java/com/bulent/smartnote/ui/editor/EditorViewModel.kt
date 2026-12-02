package com.bulent.smartnote.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.document.NotebookRepository
import com.bulent.smartnote.document.PageRepository
import com.bulent.smartnote.document.StrokeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val loading: Boolean = true,
    val notebookTitle: String = "",
    val pageId: PageId? = null,
    val layerId: LayerId? = null,
    val strokes: List<Stroke> = emptyList(),
    val nextZ: Int = 0,
)

/**
 * Sayfa düzenleyici durumu. Defterin ilk sayfasını açar (yoksa oluşturur), ilk katmanı
 * hazırlar ve sayfanın vektörel mürekkebini yükler. Tüm veritabanı işleri
 * `Dispatchers.IO` üzerindedir.
 */
class EditorViewModel(
    private val notebookId: NotebookId,
    private val notebooks: NotebookRepository,
    private val pages: PageRepository,
    private val inkRepository: StrokeRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private var pageId: PageId? = null
    private var layerId: LayerId? = null

    init {
        openPage()
    }

    private fun openPage() {
        viewModelScope.launch {
            val opened = withContext(Dispatchers.IO) {
                val notebook = notebooks.find(notebookId)
                val page = pages.listByNotebook(notebookId).firstOrNull()
                    ?: pages.createPage(notebookId)
                val layer = pages.defaultLayer(page.id)
                OpenedPage(
                    title = notebook?.title.orEmpty(),
                    pageId = page.id,
                    layerId = layer.id,
                    strokes = inkRepository.listByPage(page.id),
                    nextZ = inkRepository.nextZ(page.id),
                )
            }
            pageId = opened.pageId
            layerId = opened.layerId
            _state.value = EditorUiState(
                loading = false,
                notebookTitle = opened.title,
                pageId = opened.pageId,
                layerId = opened.layerId,
                strokes = opened.strokes,
                nextZ = opened.nextZ,
            )
        }
    }

    /** Kalem kalkınca üretilen vektörel çizim kalıcı olarak yazılır. */
    fun onStrokeFinished(stroke: Stroke) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { inkRepository.save(stroke) }
            publish()
        }
    }

    fun undo() {
        val id = pageId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { inkRepository.undoLast(id) }
            publish()
        }
    }

    private suspend fun publish() {
        val id = pageId ?: return
        val (loaded, nextZ) = withContext(Dispatchers.IO) {
            inkRepository.listByPage(id) to inkRepository.nextZ(id)
        }
        _state.update { it.copy(strokes = loaded, nextZ = nextZ) }
    }

    private data class OpenedPage(
        val title: String,
        val pageId: PageId,
        val layerId: LayerId,
        val strokes: List<Stroke>,
        val nextZ: Int,
    )
}
