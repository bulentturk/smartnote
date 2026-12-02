package com.bulent.smartnote.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.recognition.HandwritingLanguage
import com.bulent.smartnote.recognition.ModelDownloadResult
import com.bulent.smartnote.recognition.RecognitionModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Model işlemlerinden sonra arayüzün gösterdiği kısa mesaj. */
enum class ModelMessage {
    WIFI_REQUIRED,
    DOWNLOAD_FAILED,
}

data class RecognitionModelsUiState(
    val downloaded: Map<HandwritingLanguage, Boolean> = emptyMap(),
    val busy: Set<HandwritingLanguage> = emptySet(),
    val wifiOnly: Boolean = true,
    val message: ModelMessage? = null,
)

/**
 * Ayarlar > El yazısı tanıma bölümünün durumu. Modeller yalnızca kullanıcı isterse indirilir;
 * varsayılan koşul Wi-Fi'dir. Tanıma cihazda çalışır, not içeriği hiçbir sunucuya gitmez.
 */
class RecognitionModelsViewModel(
    private val store: RecognitionModelStore,
    private val settings: AppSettings,
) : ViewModel() {

    private val _state = MutableStateFlow(
        RecognitionModelsUiState(wifiOnly = settings.recognitionWifiOnly()),
    )
    val state: StateFlow<RecognitionModelsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { reloadStatuses() }
    }

    fun download(language: HandwritingLanguage) {
        viewModelScope.launch {
            _state.update { it.copy(busy = it.busy + language, message = null) }
            val result = withContext(Dispatchers.IO) {
                store.download(language, wifiOnly = _state.value.wifiOnly)
            }
            _state.update {
                it.copy(
                    busy = it.busy - language,
                    message = when (result) {
                        ModelDownloadResult.WifiRequired -> ModelMessage.WIFI_REQUIRED
                        is ModelDownloadResult.Failed -> ModelMessage.DOWNLOAD_FAILED
                        else -> null
                    },
                )
            }
            reloadStatuses()
        }
    }

    fun delete(language: HandwritingLanguage) {
        viewModelScope.launch {
            _state.update { it.copy(busy = it.busy + language, message = null) }
            val result = withContext(Dispatchers.IO) { store.delete(language) }
            _state.update {
                it.copy(
                    busy = it.busy - language,
                    message = if (result is ModelDownloadResult.Failed) {
                        ModelMessage.DOWNLOAD_FAILED
                    } else {
                        null
                    },
                )
            }
            reloadStatuses()
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        settings.setRecognitionWifiOnly(enabled)
        _state.update { it.copy(wifiOnly = enabled, message = null) }
    }

    private suspend fun reloadStatuses() {
        val downloaded = withContext(Dispatchers.IO) {
            HandwritingLanguage.entries.associateWith { store.isDownloaded(it) }
        }
        _state.update { it.copy(downloaded = downloaded) }
    }
}
