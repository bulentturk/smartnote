package com.bulent.smartnote.recognition

import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.Stroke

/**
 * Kalıcı vektörel stroke'ları tanıma girdisine çevirir. Çizimler `z` sırasına dizilir; ML Kit
 * doğal yazma sırası beklediği için bu sıra korunur. Boş çizimler atlanır.
 */
object InkMapper {

    fun toInk(strokes: List<Stroke>): RecognitionInk {
        val ordered = strokes.sortedBy { it.z }
        val mapped = ordered
            .map { stroke ->
                RecognitionStroke(
                    stroke.points.map { point ->
                        RecognitionPoint(x = point.x, y = point.y, timeMs = point.t.toLong())
                    },
                )
            }
            .filter { it.points.isNotEmpty() }
        val bounds = Bounds.of(ordered.flatMap { it.points })
        return RecognitionInk(
            strokes = mapped,
            width = bounds?.width ?: 0f,
            height = bounds?.height ?: 0f,
        )
    }
}
