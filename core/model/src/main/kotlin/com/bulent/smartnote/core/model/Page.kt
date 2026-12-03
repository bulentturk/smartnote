package com.bulent.smartnote.core.model

/**
 * Defter içindeki sayfa. [position] defter içindeki sıradır (0'dan başlar),
 * [version] çakışma sezgisi ve geri alma için artırılır.
 */
data class Page(
    val id: PageId,
    val notebookId: NotebookId,
    val position: Int,
    val templateId: String,
    val widthPx: Int,
    val heightPx: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val cameraJson: String? = null,
    val version: Int = 0,
    /** Klavye ile yazılan/hızlı notla gelen metin; mürekkep katmanından bağımsızdır. */
    val typedText: String? = null,
    /** İçe aktarılan PDF/görsel sayfasının uygulama içi dosya yolu. */
    val backgroundRef: String? = null,
    /** Günlük/haftalık planın tarih çapası; plana geçiş anında tabletten alınır (v6). */
    val plannerDate: Long? = null,
) {
    init {
        require(position >= 0) { "Sayfa sırası negatif olamaz: $position" }
        require(widthPx > 0 && heightPx > 0) { "Sayfa boyutu pozitif olmalı: ${widthPx}x$heightPx" }
    }
}
