package com.bulent.smartnote.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.document.CreateNotebookUseCase
import com.bulent.smartnote.document.NotebookRepository
import com.bulent.smartnote.document.NotebookSummary
import com.bulent.smartnote.document.TrashUseCase
import com.bulent.smartnote.ui.import.DocumentImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LibraryMessage { IMPORTED, IMPORT_FAILED }

data class LibraryUiState(
    val loading: Boolean = true,
    val notebooks: List<NotebookSummary> = emptyList(),
    val importing: Boolean = false,
    val message: LibraryMessage? = null,
)

/**
 * Kütüphane durumu. DAO'lar bloklayıcı olduğu için tüm veritabanı işleri
 * `Dispatchers.IO` üzerinde yapılır (ARCHITECTURE §5).
 */
class LibraryViewModel(
    private val notebooks: NotebookRepository,
    private val createNotebook: CreateNotebookUseCase,
    private val trash: TrashUseCase,
    private val importer: DocumentImporter,
) : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { notebooks.listVisible() }
            _state.update { it.copy(loading = false, notebooks = items) }
        }
    }

    fun onCreateNotebook(
        title: String,
        template: PageTemplate = PageTemplate.Blank,
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                createNotebook(title = title, template = template)
            }
            refresh()
        }
    }

    fun onMoveToTrash(id: NotebookId) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { trash.moveToTrash(id) }
            refresh()
        }
    }

    fun onToggleFavorite(id: NotebookId, favorite: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { notebooks.setFavorite(id, favorite) }
            refresh()
        }
    }

    fun onImport(uri: Uri) {
        if (_state.value.importing) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true, message = null) }
            val result = runCatching {
                withContext(Dispatchers.IO) { importer.import(uri) }
            }
            val items = withContext(Dispatchers.IO) { notebooks.listVisible() }
            _state.update {
                it.copy(
                    loading = false,
                    notebooks = items,
                    importing = false,
                    message = if (result.isSuccess) {
                        LibraryMessage.IMPORTED
                    } else {
                        LibraryMessage.IMPORT_FAILED
                    },
                )
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }
}
