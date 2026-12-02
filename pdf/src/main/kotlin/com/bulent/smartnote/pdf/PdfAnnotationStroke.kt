package com.bulent.smartnote.pdf

import com.bulent.smartnote.core.model.StrokePoint

/**
 * PDF sayfası üzerine yazılan vektörel açıklama çizimi. Noktalar **sayfa puntosu** cinsindendir;
 * ekran pikselleri [com.bulent.smartnote.pdf.PdfInkMapper] ile dönüştürülür. Böylece yakınlaştırma
 * veya dışa aktarma çözünürlüğü değişse de açıklama doğru yerde kalır.
 */
data class PdfAnnotationStroke(
    val points: List<StrokePoint>,
    val colorArgb: Int,
    val widthPoints: Float,
    val opacity: Float = 1f,
) {
    init {
        require(widthPoints > 0f) { "Açıklama kalınlığı pozitif olmalı: $widthPoints" }
        require(opacity in 0f..1f) { "Açıklama saydamlığı 0..1 aralığında olmalı: $opacity" }
    }
}
