package com.bulent.smartnote.core.model

/**
 * Bir sayfa için saklanan el yazısı tanıma sonucu. Metin, tanıma modelinin dilini ve sürümünü
 * taşır; böylece model değiştiğinde eski sonuç ayırt edilebilir. Kullanıcı düzeltmesi alanı
 * veritabanında hazırdır, düzenleme arayüzü sonraki adımdadır.
 */
data class RecognitionRecord(
    val id: String,
    val pageId: PageId,
    val text: String,
    val languageTag: String,
    val confidence: Double?,
    val recognizerVersion: String,
    val createdAt: Long,
)
