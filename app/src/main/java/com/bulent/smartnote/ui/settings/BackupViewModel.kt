package com.bulent.smartnote.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bulent.smartnote.backup.BackupException
import com.bulent.smartnote.backup.SmartnoteBackup
import com.bulent.smartnote.data.SafetyBackupWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class BackupMessage {
    CREATED,
    RESTORED,
    FAILED,
}

data class BackupUiState(
    val busy: Boolean = false,
    val message: BackupMessage? = null,
    val detail: String? = null,
    /** Başarılı geri yüklemeden sonra kütüphaneye dönmek için kullanılan tek seferlik işaret. */
    val restoredAt: Long? = null,
    /** Geri yükleme öncesi oluşturulan güvenlik yedeğinin dosya adı. */
    val safetyBackupName: String? = null,
)

/**
 * `.smartnote` yedeğini SAF URI'sine yazar veya URI'den geri yükler. Tüm paket ve veritabanı
 * işleri `Dispatchers.IO` üzerinde çalışır; arayüz yalnızca sonucu gösterir.
 */
class BackupViewModel(
    private val backup: SmartnoteBackup,
    private val contentResolver: ContentResolver,
    private val safetyBackup: SafetyBackupWriter? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    fun createBackup(uri: Uri) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null, detail = null) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val output = contentResolver.openOutputStream(uri, "w")
                        ?: throw IOException("Seçilen konum yazmaya açılamadı")
                    output.use { backup.writeTo(it) }
                }
            }
            _state.update { state ->
                result.fold(
                    onSuccess = { state.copy(busy = false, message = BackupMessage.CREATED) },
                    onFailure = { error ->
                        state.copy(busy = false, message = BackupMessage.FAILED, detail = error.userMessage())
                    },
                )
            }
        }
    }

    fun restore(uri: Uri) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null, detail = null) }
            var safetyBackupName: String? = null
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    safetyBackupName = safetyBackup?.write(backup)
                    val input = contentResolver.openInputStream(uri)
                        ?: throw IOException("Seçilen yedek okunamadı")
                    input.use { backup.restoreFrom(it) }
                }
            }
            _state.update { state ->
                result.fold(
                    onSuccess = {
                        state.copy(
                            busy = false,
                            message = BackupMessage.RESTORED,
                            restoredAt = System.currentTimeMillis(),
                            safetyBackupName = safetyBackupName,
                        )
                    },
                    onFailure = { error ->
                        state.copy(busy = false, message = BackupMessage.FAILED, detail = error.userMessage())
                    },
                )
            }
        }
    }

    fun consumeRestored() {
        _state.update { it.copy(restoredAt = null) }
    }
}

private fun Throwable.userMessage(): String = when (this) {
    is BackupException -> message ?: "Yedek işlemi başarısız"
    else -> message ?: "Yedek işlemi başarısız"
}
