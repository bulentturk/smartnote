package com.bulent.smartnote.pdf

/** PDF sayfa boyutu (PostScript punto, 1/72 inç). */
data class PdfPageSize(
    val widthPoints: Int,
    val heightPoints: Int,
) {
    init {
        require(widthPoints > 0 && heightPoints > 0) {
            "PDF sayfa boyutu pozitif olmalı: ${widthPoints}x$heightPoints"
        }
    }

    val aspectRatio: Float get() = widthPoints.toFloat() / heightPoints.toFloat()
}

/** Ekranda çizilecek sayfa alanının piksel boyutu. */
data class PdfCanvasSize(val widthPx: Float, val heightPx: Float)

/** Sayfayı en-boy oranını koruyarak verilen kutuya sığdırır (harf kutusu oluşturmaz). */
object PdfPageLayout {

    fun fit(
        page: PdfPageSize,
        maxWidthPx: Float,
        maxHeightPx: Float,
    ): PdfCanvasSize {
        require(maxWidthPx > 0f && maxHeightPx > 0f) { "Kutu boyutu pozitif olmalı" }
        val scale = minOf(
            maxWidthPx / page.widthPoints,
            maxHeightPx / page.heightPoints,
        )
        return PdfCanvasSize(
            widthPx = page.widthPoints * scale,
            heightPx = page.heightPoints * scale,
        )
    }
}
