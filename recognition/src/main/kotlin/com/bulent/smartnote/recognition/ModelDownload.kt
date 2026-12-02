package com.bulent.smartnote.recognition

/** Model indirme işleminin sonucu; arayüz bunu yerelleştirilmiş mesaja çevirir. */
sealed interface ModelDownloadResult {

    data object Downloaded : ModelDownloadResult

    data object Deleted : ModelDownloadResult

    /** Wi-Fi zorunlu ama etkin bağlantı Wi-Fi değil. */
    data object WifiRequired : ModelDownloadResult

    data class Failed(val message: String) : ModelDownloadResult
}

/**
 * Dil modellerinin cihazdaki durumunu yönetir. Üretimde [MlKitModelStore], testlerde sahte
 * uygulamalar kullanılır.
 */
interface RecognitionModelStore {

    suspend fun isDownloaded(language: HandwritingLanguage): Boolean

    suspend fun download(language: HandwritingLanguage, wifiOnly: Boolean): ModelDownloadResult

    suspend fun delete(language: HandwritingLanguage): ModelDownloadResult
}
