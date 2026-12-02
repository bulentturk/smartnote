package com.bulent.smartnote.ink

import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import kotlin.math.roundToInt

/**
 * Tek bir çizimin örneklerini `:core:model` [StrokePoint] listesine çevirir.
 *
 * - Basınç `0..1` → `0..65535` (kodek `UInt16`).
 * - Eğim `-1..1` → `-128..127` (kodek `Int8`).
 * - Zaman, ilk örneğe göre milisaniye; kodek alanı `UInt16` olduğu için kırpılır.
 *
 * Toplayıcı saftır (Android/Compose bağımlılığı yok), bu yüzden JVM testleriyle doğrulanır.
 */
class StrokeBuilder(
    private val pageId: PageId,
    private val layerId: LayerId,
    private val preset: BrushPreset,
    private val z: Int,
) {
    private val points = mutableListOf<StrokePoint>()
    private var firstTimestamp: Long? = null

    val pointCount: Int get() = points.size

    /** Noktayı ekler; kodek aralıklarına kırpılmış değerlerle saklanır. */
    fun add(sample: InkSample): StrokePoint {
        val start = firstTimestamp ?: sample.uptimeMillis.also { firstTimestamp = it }
        val point = StrokePoint(
            x = sample.x,
            y = sample.y,
            pressure = (sample.pressure.coerceIn(0f, 1f) * StrokePoint.MAX_PRESSURE).roundToInt(),
            tiltX = (sample.tiltX.coerceIn(-1f, 1f) * StrokePoint.MAX_TILT).roundToInt(),
            tiltY = (sample.tiltY.coerceIn(-1f, 1f) * StrokePoint.MAX_TILT).roundToInt(),
            t = (sample.uptimeMillis - start).coerceIn(0L, StrokePoint.MAX_TIME_MS.toLong()).toInt(),
        )
        points.add(point)
        return point
    }

    /** O ana kadarki noktaların kopyası (ıslak mürekkep çizimi için). */
    fun snapshot(): List<StrokePoint> = points.toList()

    /** Nokta yoksa `null`; tek nokta tekli dokunuş (nokta) olarak geçerlidir. */
    fun build(id: StrokeId = StrokeId.random()): Stroke? {
        if (points.isEmpty()) return null
        return Stroke(
            id = id,
            pageId = pageId,
            layerId = layerId,
            tool = preset.tool,
            colorArgb = preset.colorArgb,
            widthPx = preset.widthPx,
            points = points.toList(),
            z = z,
            opacity = preset.opacity,
            pressureCurve = preset.pressureCurve,
        )
    }
}
