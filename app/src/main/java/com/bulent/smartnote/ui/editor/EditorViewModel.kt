package com.bulent.smartnote.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.Page
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.document.NotebookRepository
import com.bulent.smartnote.document.PageRepository
import com.bulent.smartnote.document.RecognitionRepository
import com.bulent.smartnote.document.StrokeRepository
import com.bulent.smartnote.recognition.HandwritingLanguage
import com.bulent.smartnote.recognition.InkMapper
import com.bulent.smartnote.recognition.InkRecognizer
import com.bulent.smartnote.recognition.RecognitionOutcome
import com.bulent.smartnote.recognition.RecognitionQueue
import com.bulent.smartnote.recognition.RecognitionRequest
import com.bulent.smartnote.search.SearchIndexer
import com.bulent.smartnote.search.SearchSource
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Tanıma akışında arayüzün göstereceği hata türleri. */
enum class RecognitionError {
    NO_INK,
    MODEL_MISSING,
    FAILED,
}

/** Düzenleyicideki etkin araç: kalem çizer, silgi çizimleri siler. */
enum class EditorTool {
    PEN,
    ERASER,
}

data class EditorUiState(
    val loading: Boolean = true,
    val notebookTitle: String = "",
    val pageId: PageId? = null,
    val layerId: LayerId? = null,
    val templateId: String = PageTemplate.Blank.id,
    /** Plan şablonu tarih/gün etiketleri bu oluşturma anından türetilir. */
    val createdAt: Long = 0L,
    /** Plan tarihi; plana geçiş anında tabletten alınır ve kalıcı saklanır. */
    val plannerDate: Long? = null,
    val typedText: String? = null,
    val backgroundRef: String? = null,
    val strokes: List<Stroke> = emptyList(),
    val nextZ: Int = 0,
    val tool: EditorTool = EditorTool.PEN,
    /** Geri alınacak bir işlem var mı: son çizim veya silgiyle silinen çizimler. */
    val canUndo: Boolean = false,
    val recognizing: Boolean = false,
    val addingPage: Boolean = false,
    val changingTemplate: Boolean = false,
    /** Sayfada saklanan en son tanıma sonucu (uygulama yeniden açılınca da görünür). */
    val recognizedText: String? = null,
    val recognitionError: RecognitionError? = null,
    /** Arama sonucundan gelindiyse sayfada vurgulanacak bölge. */
    val highlight: Bounds? = null,
)

/**
 * Sayfa düzenleyici durumu. Arama sonucundan gelindiyse [initialPageId] açılır, yoksa defterin
 * ilk sayfası (hiç yoksa yeni sayfa) açılır. Tanınan metin kaydedildikten sonra FTS indeksine
 * yazılır ve eski tanıma belgesi değiştirilir. Tüm veritabanı işleri `Dispatchers.IO` üzerindedir;
 * tanıma tek kuyrukta ([RecognitionQueue]) çalışır.
 */
class EditorViewModel(
    private val notebookId: NotebookId,
    private val notebooks: NotebookRepository,
    private val pages: PageRepository,
    private val inkRepository: StrokeRepository,
    private val recognitions: RecognitionRepository,
    private val recognizer: InkRecognizer,
    private val language: HandwritingLanguage,
    private val search: SearchIndexer,
    private val initialPageId: PageId? = null,
    private val initialHighlight: Bounds? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val queue = RecognitionQueue(recognizer = recognizer, scope = viewModelScope)

    private var pageId: PageId? = null
    private var layerId: LayerId? = null

    /** Çizim kaydı ile geri almanın sırasını korur; geri alma başka bir çizimi kaldıramaz. */
    private val writeLock = Mutex()

    /** Silgiyle en son silinen çizimler; geri al bunları geri getirir. */
    private var lastErased: Set<StrokeId>? = null

    init {
        viewModelScope.launch {
            queue.results.collect { result -> handleRecognition(result) }
        }
        openPage()
    }

    private fun openPage() {
        viewModelScope.launch {
            val opened = withContext(Dispatchers.IO) {
                val requested = initialPageId
                    ?.let { id -> pages.find(id)?.takeIf { it.notebookId == notebookId } }
                val page = requested
                    ?: pages.listByNotebook(notebookId).firstOrNull()
                    ?: pages.createPage(notebookId)
                loadPage(page)
            }
            showPage(opened, initialHighlight)
        }
    }

    /**
     * Mevcut defterin sonuna seçilen şablonla sayfa ekler ve o sayfaya geçer. Sayfa oluşturma
     * başarısızsa mevcut sayfa korunur; arayüzde hata iddiası üretilmez.
     */
    fun addPage(template: PageTemplate) {
        if (_state.value.addingPage) return
        _state.update { it.copy(addingPage = true) }
        viewModelScope.launch {
            val opened = runCatching {
                withContext(Dispatchers.IO) {
                    val page = pages.createPage(notebookId = notebookId, template = template)
                    loadPage(page)
                }
            }.getOrNull()
            if (opened != null) {
                showPage(opened, highlight = null)
            } else {
                _state.update { it.copy(addingPage = false) }
            }
        }
    }

    /**
     * Mevcut sayfanın yerleşik şablonunu değiştirir. İçe aktarılmış zemin varsa şablon değişimi
     * veri kaybına yol açacağından reddedilir; mürekkep ve tanıma sonucu korunur.
     */
    fun changeTemplate(template: PageTemplate) {
        val id = pageId ?: return
        val current = _state.value
        if (current.backgroundRef != null || id != current.pageId) return
        if (current.changingTemplate || current.templateId == template.id) return
        _state.update { it.copy(changingTemplate = true) }
        viewModelScope.launch {
            val opened = runCatching {
                withContext(Dispatchers.IO) {
                    pages.updateTemplate(id = id, template = template)?.let { page ->
                        loadPage(page)
                    }
                }
            }.getOrNull()
            if (opened != null) {
                showPage(opened, highlight = null)
            } else {
                _state.update { it.copy(changingTemplate = false) }
            }
        }
    }

    private suspend fun loadPage(page: Page): OpenedPage {
        val layer = pages.defaultLayer(page.id)
        return OpenedPage(
            title = notebooks.find(notebookId)?.title.orEmpty(),
            pageId = page.id,
            layerId = layer.id,
            templateId = page.templateId,
            createdAt = page.createdAt,
            plannerDate = page.plannerDate,
            typedText = page.typedText,
            backgroundRef = page.backgroundRef,
            strokes = inkRepository.listByPage(page.id),
            nextZ = inkRepository.nextZ(page.id),
            recognizedText = recognitions.latest(page.id)?.text,
        )
    }

    private fun showPage(opened: OpenedPage, highlight: Bounds?) {
        pageId = opened.pageId
        layerId = opened.layerId
        _state.value = EditorUiState(
            loading = false,
            notebookTitle = opened.title,
            pageId = opened.pageId,
            layerId = opened.layerId,
            templateId = opened.templateId,
            createdAt = opened.createdAt,
            plannerDate = opened.plannerDate,
            typedText = opened.typedText,
            backgroundRef = opened.backgroundRef,
            strokes = opened.strokes,
            nextZ = opened.nextZ,
            tool = _state.value.tool,
            canUndo = opened.strokes.isNotEmpty(),
            recognizedText = opened.recognizedText,
            highlight = highlight,
        )
        lastErased = null
    }

    /** Aracı değiştirir; seçim oturum boyunca sayfa değişse de korunur. */
    fun selectTool(tool: EditorTool) {
        _state.update { it.copy(tool = tool) }
    }

    /** Kalem kalkınca üretilen vektörel çizim kalıcı olarak yazılır. */
    fun onStrokeFinished(stroke: Stroke) {
        lastErased = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                writeLock.withLock { inkRepository.save(stroke) }
            }
            publish()
        }
    }

    /**
     * Silginin dokunduğu çizimleri kaldırır. Çizimler görünümde hemen düşülür, veritabanına
     * yazılır ve sayfanın tanıma sonucu geçersiz olduğu için arama indeksinden de temizlenir.
     */
    fun eraseStrokes(strokeIds: Set<StrokeId>) {
        val id = pageId ?: return
        if (strokeIds.isEmpty()) return
        val snapshot = _state.value
        val remaining = snapshot.strokes.filterNot { it.id in strokeIds }
        if (remaining.size == snapshot.strokes.size) return
        lastErased = strokeIds
        _state.update {
            it.copy(
                strokes = remaining,
                nextZ = (remaining.maxOfOrNull { stroke -> stroke.z } ?: -1) + 1,
                canUndo = true,
                recognizedText = null,
                recognitionError = null,
            )
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                writeLock.withLock {
                    val deleted = inkRepository.delete(strokeIds)
                    if (deleted > 0) {
                        recognitions.deleteByPage(id)
                        search.replaceSource(id, SearchSource.INK, text = "")
                    }
                }
            }
            publish()
        }
    }

    /**
     * Son çizimi kaldırır. Mürekkep değiştiği için sayfanın tanıma sonucu geçersiz olur: kayıt ve
     * arama belgesi silinir, arayüzdeki tanınan metin kaldırılır.
     */
    fun undo() {
        val id = pageId ?: return
        val snapshot = _state.value
        val erased = lastErased
        if (erased != null) {
            // Son işlem silgiyse geri al onu geri getirir; çizimler yeniden yüklenir.
            lastErased = null
            _state.update { it.copy(canUndo = it.strokes.isNotEmpty(), recognitionError = null) }
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    writeLock.withLock { inkRepository.restore(erased) }
                }
                publish()
            }
            return
        }
        val last = snapshot.strokes.lastOrNull() ?: return
        val remaining = snapshot.strokes.dropLast(1)
        // Arayüz beklemeden güncellenir; veritabanı işi bitince publish() gerçek durumu doğrular.
        _state.update {
            it.copy(
                strokes = remaining,
                nextZ = (remaining.maxOfOrNull { stroke -> stroke.z } ?: -1) + 1,
                canUndo = remaining.isNotEmpty(),
                recognizedText = null,
                recognitionError = null,
            )
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                writeLock.withLock {
                    val undone = inkRepository.undo(last.id)
                    if (undone) {
                        recognitions.deleteByPage(id)
                        search.replaceSource(id, SearchSource.INK, text = "")
                    }
                }
            }
            publish()
        }
    }

    /**
     * Sayfadaki tüm çizimleri seçili dil modeliyle tanır. Model indirilmemişse ağa çıkılmaz;
     * sonuç [RecognitionError.MODEL_MISSING] olarak arayüze döner.
     */
    fun recognize() {
        val id = pageId ?: return
        if (_state.value.recognizing) return
        val strokes = _state.value.strokes
        if (strokes.isEmpty()) {
            _state.update { it.copy(recognitionError = RecognitionError.NO_INK) }
            return
        }

        _state.update { it.copy(recognizing = true, recognitionError = null) }
        val submitted = queue.submit(
            RecognitionQueue.Task(
                id = UUID.randomUUID().toString(),
                request = RecognitionRequest(
                    pageId = id,
                    language = language,
                    ink = InkMapper.toInk(strokes),
                ),
            ),
        )
        if (!submitted) {
            _state.update {
                it.copy(recognizing = false, recognitionError = RecognitionError.FAILED)
            }
        }
    }

    private suspend fun handleRecognition(result: RecognitionQueue.Result) {
        val currentPage = pageId ?: return
        if (result.task.request.pageId != currentPage) return

        when (val outcome = result.outcome) {
            is RecognitionOutcome.Recognized -> {
                val saved = withContext(Dispatchers.IO) {
                    val record = recognitions.save(
                        pageId = currentPage,
                        text = outcome.text,
                        languageTag = result.task.request.language.bcp47,
                        confidence = outcome.candidates.firstOrNull()?.score?.toDouble(),
                        recognizerVersion = recognizer.version,
                    )
                    // Tanınan metin aramaya girer; vurgu bölgesi mürekkebin sınır kutusudur.
                    val strokes = inkRepository.listByPage(currentPage)
                    search.replaceSource(
                        pageId = currentPage,
                        source = SearchSource.INK,
                        text = outcome.text,
                        region = Bounds.of(strokes.flatMap { it.points }),
                    )
                    record
                }
                _state.update {
                    it.copy(
                        recognizing = false,
                        recognizedText = saved.text,
                        recognitionError = null,
                    )
                }
            }
            RecognitionOutcome.NoInk -> fail(RecognitionError.NO_INK)
            is RecognitionOutcome.ModelMissing -> fail(RecognitionError.MODEL_MISSING)
            is RecognitionOutcome.Failed -> fail(RecognitionError.FAILED)
        }
    }

    private fun fail(error: RecognitionError) {
        _state.update { it.copy(recognizing = false, recognitionError = error) }
    }

    private suspend fun publish() {
        val id = pageId ?: return
        val (loaded, nextZ) = withContext(Dispatchers.IO) {
            inkRepository.listByPage(id) to inkRepository.nextZ(id)
        }
        _state.update {
            it.copy(
                strokes = loaded,
                nextZ = nextZ,
                canUndo = loaded.isNotEmpty() || lastErased != null,
            )
        }
    }

    override fun onCleared() {
        queue.close()
        super.onCleared()
    }

    private data class OpenedPage(
        val title: String,
        val pageId: PageId,
        val layerId: LayerId,
        val templateId: String,
        val createdAt: Long,
        val plannerDate: Long?,
        val typedText: String?,
        val backgroundRef: String?,
        val strokes: List<Stroke>,
        val nextZ: Int,
        val recognizedText: String?,
    )
}
