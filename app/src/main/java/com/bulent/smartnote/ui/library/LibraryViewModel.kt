package com.bulent.smartnote.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.core.model.Folder
import com.bulent.smartnote.core.model.FolderId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.document.CreateNotebookUseCase
import com.bulent.smartnote.document.DeleteFolderUseCase
import com.bulent.smartnote.document.FolderRepository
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
    val folders: List<Folder> = emptyList(),
    val currentFolderId: FolderId? = null,
    val importing: Boolean = false,
    val message: LibraryMessage? = null,
) {
    /** Geçerli klasörün alt klasörleri. */
    val visibleFolders: List<Folder>
        get() = folders.filter { it.parentId == currentFolderId }

    val currentFolder: Folder?
        get() = folders.firstOrNull { it.id == currentFolderId }
}

/**
 * Kütüphane durumu. DAO'lar bloklayıcı olduğu için tüm veritabanı işleri
 * `Dispatchers.IO` üzerinde yapılır (ARCHITECTURE §5).
 *
 * Klasör gezinmesi tek bir [LibraryUiState.currentFolderId] ile tutulur; liste yalnızca
 * o klasörün defterlerini ve alt klasörlerini gösterir.
 */
class LibraryViewModel(
    private val notebooks: NotebookRepository,
    private val folders: FolderRepository,
    private val deleteFolder: DeleteFolderUseCase,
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
        val folderId = _state.value.currentFolderId
        viewModelScope.launch {
            val (items, folderItems) = withContext(Dispatchers.IO) {
                notebooks.listVisible().filter { it.notebook.folderId == folderId } to folders.list()
            }
            _state.update { it.copy(loading = false, notebooks = items, folders = folderItems) }
        }
    }

    fun onCreateNotebook(
        title: String,
        template: PageTemplate = PageTemplate.Blank,
    ) {
        val folderId = _state.value.currentFolderId
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val summary = createNotebook(title = title, template = template)
                // Yeni defter, içinde bulunulan klasöre eklenir.
                if (folderId != null) notebooks.moveToFolder(summary.notebook.id, folderId)
            }
            refresh()
        }
    }

    fun onCreateFolder(title: String) {
        val parentId = _state.value.currentFolderId
        viewModelScope.launch {
            withContext(Dispatchers.IO) { folders.create(title = title, parentId = parentId) }
            refresh()
        }
    }

    fun onRenameFolder(id: FolderId, title: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { folders.rename(id, title) }
            refresh()
        }
    }

    fun onDeleteFolder(id: FolderId) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteFolder(id) }
            refresh()
        }
    }

    fun onOpenFolder(id: FolderId) {
        _state.update { it.copy(currentFolderId = id) }
        refresh()
    }

    fun onNavigateUp() {
        val parentId = _state.value.currentFolder?.parentId
        _state.update { it.copy(currentFolderId = parentId) }
        refresh()
    }

    fun onMoveToFolder(id: NotebookId, folderId: FolderId?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { notebooks.moveToFolder(id, folderId) }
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
        val folderId = _state.value.currentFolderId
        viewModelScope.launch {
            _state.update { it.copy(importing = true, message = null) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val imported = importer.import(uri)
                    // İçe aktarılan defter, içinde bulunulan klasöre eklenir.
                    if (folderId != null) notebooks.moveToFolder(imported.notebookId, folderId)
                }
            }
            val items = withContext(Dispatchers.IO) {
                notebooks.listVisible().filter { it.notebook.folderId == folderId }
            }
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
