package com.bulent.smartnote.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.document.NotebookSummary
import com.bulent.smartnote.document.TrashUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TrashUiState(
    val loading: Boolean = true,
    val notebooks: List<NotebookSummary> = emptyList(),
)

class TrashViewModel(private val trash: TrashUseCase) : ViewModel() {

    private val _state = MutableStateFlow(TrashUiState())
    val state: StateFlow<TrashUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { trash.listTrash() }
            _state.update { it.copy(loading = false, notebooks = items) }
        }
    }

    fun onRestore(id: NotebookId) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { trash.restore(id) }
            refresh()
        }
    }

    fun onDeletePermanently(id: NotebookId) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { trash.deletePermanently(id) }
            refresh()
        }
    }
}
