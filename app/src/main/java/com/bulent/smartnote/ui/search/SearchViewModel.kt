package com.bulent.smartnote.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.document.NotebookRepository
import com.bulent.smartnote.document.PageRepository
import com.bulent.smartnote.search.SearchEngine
import com.bulent.smartnote.search.SearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Arama sonucunun arayüzde gösterilecek hali (defter adı ve sayfa numarasıyla). */
data class SearchResultUi(
    val hit: SearchHit,
    val notebookId: NotebookId,
    val notebookTitle: String,
    val pageNumber: Int,
)

data class SearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    val searched: Boolean = false,
    val results: List<SearchResultUi> = emptyList(),
)

/**
 * Arama durumu. Sorgu FTS indeksinde çalışır; sonuçların defteri ve sayfa numarası veritabanından
 * çözülür. Tüm veritabanı işleri `Dispatchers.IO` üzerindedir.
 */
class SearchViewModel(
    private val engine: SearchEngine,
    private val pages: PageRepository,
    private val notebooks: NotebookRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun search() {
        if (_state.value.loading) return
        val raw = _state.value.query
        _state.update { it.copy(loading = true, searched = true) }

        viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                engine.search(raw).mapNotNull { hit ->
                    val page = pages.find(hit.pageId) ?: return@mapNotNull null
                    SearchResultUi(
                        hit = hit,
                        notebookId = page.notebookId,
                        notebookTitle = notebooks.find(page.notebookId)?.title.orEmpty(),
                        pageNumber = page.position + 1,
                    )
                }
            }
            _state.update { it.copy(loading = false, results = results) }
        }
    }
}
