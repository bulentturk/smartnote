package com.bulent.smartnote.pdf

/** Dışa aktarmanın hangi aşamasında olduğunu bildirir. */
enum class PdfExportPhase {

    /** Sayfalar kaynak PDF'ten çiziliyor. */
    RENDER,

    /** Parçalara görünmez (aranabilir) metin katmanı ekleniyor. */
    TEXT,

    /** Parçalar tek PDF'te birleştiriliyor. */
    MERGE,
}

/**
 * Dışa aktarma ilerlemesi: [completedPages] / [totalPages] plan sayfası tamamlandı.
 * [PdfExportPhase.TEXT] ve [PdfExportPhase.MERGE] aşamalarında değer aşama sonunda toplama ulaşır.
 */
data class PdfExportProgress(
    val phase: PdfExportPhase,
    val completedPages: Int,
    val totalPages: Int,
)

/** Kullanıcı dışa aktarmayı iptal etti; yarım çıktı yazılmadı. */
class PdfExportCancelled : Exception("Dışa aktarma iptal edildi")
