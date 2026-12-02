package com.bulent.smartnote.recognition

import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.Stroke

/**
 * Kalıcı vektörel stroke'ları tanıma girdisine çevirir. Çizimler `z` sırasına dizilir; ML Kit
 * doğal yazma sırası beklediği için bu sıra korunur. Boş çizimler atlanır.
 */
object InkMapper {

    /**
     * Çizimler arasında bırakılan zaman boşluğu (ms). Her stroke'un `t` değeri kendi içinde
     * göreli olduğu için doğrudan kullanılırsa zaman çizimler arasında geriye sıçrar; ML Kit ise
     * tüm mürekkep boyunca artan zaman bekler.
     */
    const val STROKE_GAP_MS: Long = 200L

    fun toInk(strokes: List<Stroke>): RecognitionInk {
        val ordered = strokes.sortedBy { it.z }
        val mapped = mutableListOf<RecognitionStroke>()
        var elapsed = 0L
        for (stroke in ordered) {
            if (stroke.points.isEmpty()) continue
            val points = stroke.points.map { point ->
                RecognitionPoint(x = point.x, y = point.y, timeMs = elapsed + point.t)
            }
            mapped += RecognitionStroke(points)
            elapsed = points.last().timeMs + STROKE_GAP_MS
        }
        val bounds = Bounds.of(ordered.flatMap { it.points })
        return RecognitionInk(
            strokes = mapped,
            width = bounds?.width ?: 0f,
            height = bounds?.height ?: 0f,
        )
    }
}
