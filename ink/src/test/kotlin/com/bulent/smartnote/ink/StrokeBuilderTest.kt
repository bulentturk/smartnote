package com.bulent.smartnote.ink

import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.Tool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeBuilderTest {

    private val pageId = PageId.of("page-1")
    private val layerId = LayerId.of("layer-1")
    private val preset = BrushPreset.ballpoint()

    private fun builder() = StrokeBuilder(pageId = pageId, layerId = layerId, preset = preset, z = 3)

    @Test
    fun noktalarSirasinaGoreSaklanirVeBasincOlceklenir() {
        val builder = builder()

        builder.add(InkSample(10f, 20f, pressure = 0f, tiltX = 0f, tiltY = 0f, uptimeMillis = 1_000L))
        builder.add(InkSample(30f, 40f, pressure = 0.5f, tiltX = 0f, tiltY = 0f, uptimeMillis = 1_050L))
        builder.add(InkSample(50f, 60f, pressure = 1f, tiltX = 0f, tiltY = 0f, uptimeMillis = 1_100L))
        val stroke = builder.build()!!

        assertEquals(3, stroke.pointCount)
        assertEquals(listOf(10f, 30f, 50f), stroke.points.map { it.x })
        assertEquals(0, stroke.points[0].pressure)
        assertEquals(StrokePoint.MAX_PRESSURE / 2f, stroke.points[1].pressure.toFloat(), 40f)
        assertEquals(StrokePoint.MAX_PRESSURE, stroke.points[2].pressure)
        // Zaman ilk örneğe göre göreli ve ms cinsinden.
        assertEquals(listOf(0, 50, 100), stroke.points.map { it.t })
        assertEquals(3, stroke.z)
        assertEquals(Tool.BALLPOINT, stroke.tool)
        assertEquals(preset.widthPx, stroke.widthPx, 0.001f)
    }

    @Test
    fun egimKodekAraliginaKirpilir() {
        val builder = builder()

        builder.add(InkSample(0f, 0f, 1f, tiltX = -2f, tiltY = 2f, uptimeMillis = 0L))
        val point = builder.build()!!.points.single()

        // Eğim simetrik ölçeklenir: -1..1 → -127..127 (Int8'in -128 ucu kullanılmaz).
        assertEquals(-StrokePoint.MAX_TILT, point.tiltX)
        assertEquals(StrokePoint.MAX_TILT, point.tiltY)
    }

    @Test
    fun uzunCizimdeZamanUstSiniriAsilmaz() {
        val builder = builder()

        builder.add(InkSample(0f, 0f, 1f, 0f, 0f, uptimeMillis = 0L))
        builder.add(InkSample(1f, 1f, 1f, 0f, 0f, uptimeMillis = 100_000L))
        val point = builder.build()!!.points.last()

        assertEquals(StrokePoint.MAX_TIME_MS, point.t)
    }

    @Test
    fun noktaYoksaStrokeUretilmez() {
        assertNull(builder().build())
    }

    @Test
    fun tekDokunusTekNoktaliStrokeUretir() {
        val builder = builder()
        builder.add(InkSample(5f, 5f, 1f, 0f, 0f, uptimeMillis = 7L))

        val stroke = builder.build()

        assertNotNull(stroke)
        assertEquals(1, stroke!!.pointCount)
        assertEquals(5f, stroke.bounds!!.left, 0.001f)
        assertTrue(stroke.encodedPoints().isNotEmpty())
    }

    @Test
    fun snapshotCanliCizimIcinKopyaDoner() {
        val builder = builder()
        builder.add(InkSample(1f, 1f, 1f, 0f, 0f, 0L))

        val snapshot = builder.snapshot()
        builder.add(InkSample(2f, 2f, 1f, 0f, 0f, 10L))

        assertEquals(1, snapshot.size)
        assertEquals(2, builder.pointCount)
    }
}
