package com.bulent.smartnote.core.model

/** Eksen hizalı sınırlayıcı kutu (sayfa koordinatlarında, piksel). */
data class Bounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    companion object {
        /** Nokta yoksa `null`; tek nokta ise sıfır boyutlu kutu döner. */
        fun of(points: List<StrokePoint>): Bounds? {
            if (points.isEmpty()) return null
            var left = points[0].x
            var top = points[0].y
            var right = left
            var bottom = top
            for (i in 1 until points.size) {
                val point = points[i]
                if (point.x < left) left = point.x
                if (point.x > right) right = point.x
                if (point.y < top) top = point.y
                if (point.y > bottom) bottom = point.y
            }
            return Bounds(left, top, right, bottom)
        }
    }
}

/**
 * Tek bir kalem izi (bkz. docs/DATA-MODEL.md `stroke` tablosu). Noktalar vektörel
 * olarak saklanır; raster görüntü üretilmez.
 *
 * [z] aynı katman içindeki çizim sırasıdır; [points] yazma sırasındadır.
 */
data class Stroke(
    val id: StrokeId,
    val pageId: PageId,
    val layerId: LayerId,
    val tool: Tool,
    val colorArgb: Int,
    val widthPx: Float,
    val points: List<StrokePoint>,
    val z: Int,
    val opacity: Float = 1f,
    val pressureCurve: String? = null,
) {
    init {
        require(widthPx > 0f) { "Kalınlık pozitif olmalı: $widthPx" }
        require(opacity in 0f..1f) { "Saydamlık 0..1 aralığında olmalı: $opacity" }
    }

    val pointCount: Int get() = points.size

    val bounds: Bounds? get() = Bounds.of(points)

    /** Noktaları kodek biçiminde döndürür; veritabanına yazılan blob budur. */
    fun encodedPoints(): ByteArray = StrokePointCodec.encode(points)
}
