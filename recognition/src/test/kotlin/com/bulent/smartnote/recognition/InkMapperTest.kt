package com.bulent.smartnote.recognition

import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.Tool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InkMapperTest {

    private val pageId = PageId.of("page-1")
    private val layerId = LayerId.of("layer-1")

    private fun stroke(z: Int, vararg points: StrokePoint): Stroke = Stroke(
        id = StrokeId.of("stroke-$z"),
        pageId = pageId,
        layerId = layerId,
        tool = Tool.BALLPOINT,
        colorArgb = 0xFF000000.toInt(),
        widthPx = 2.5f,
        points = points.toList(),
        z = z,
    )

    @Test
    fun cizimlerZSirasiylaEslenir() {
        val ink = InkMapper.toInk(
            listOf(
                stroke(z = 1, StrokePoint(x = 50f, y = 50f, t = 5)),
                stroke(z = 0, StrokePoint(x = 10f, y = 10f, t = 0)),
            ),
        )

        assertEquals(2, ink.strokes.size)
        assertEquals(10f, ink.strokes[0].points.single().x, 0.001f)
        assertEquals(50f, ink.strokes[1].points.single().x, 0.001f)
    }

    @Test
    fun noktaVeGoreliZamanDegerleriKorunur() {
        val ink = InkMapper.toInk(
            listOf(
                stroke(
                    z = 0,
                    StrokePoint(x = 1.5f, y = 2.5f, t = 0),
                    StrokePoint(x = 30.25f, y = 40.75f, t = 120),
                ),
            ),
        )

        val points = ink.strokes.single().points
        assertEquals(2, points.size)
        assertEquals(1.5f, points[0].x, 0.001f)
        assertEquals(2.5f, points[0].y, 0.001f)
        assertEquals(0L, points[0].timeMs)
        assertEquals(120L, points[1].timeMs)
    }

    @Test
    fun zamanDamgalariCizimlerArasindaMonotonArtar() {
        val ink = InkMapper.toInk(
            listOf(
                stroke(
                    z = 0,
                    StrokePoint(x = 0f, y = 0f, t = 0),
                    StrokePoint(x = 1f, y = 1f, t = 25),
                ),
                stroke(
                    z = 1,
                    StrokePoint(x = 2f, y = 2f, t = 0),
                    StrokePoint(x = 3f, y = 3f, t = 15),
                ),
            ),
        )

        val times = ink.strokes.flatMap { stroke -> stroke.points.map { it.timeMs } }
        assertEquals(
            listOf(0L, 25L, 25L + InkMapper.STROKE_GAP_MS, 40L + InkMapper.STROKE_GAP_MS),
            times,
        )
        assertTrue(
            "Zaman damgaları çizimler arasında geriye sıçramamalı: $times",
            times.zipWithNext().all { (first, second) -> first < second },
        )
    }

    @Test
    fun varsayilanSifirZamanlarCizimlerArasindaDaArtar() {
        val ink = InkMapper.toInk(
            listOf(
                stroke(z = 0, StrokePoint(x = 0f, y = 0f)),
                stroke(z = 1, StrokePoint(x = 1f, y = 1f)),
                stroke(z = 2, StrokePoint(x = 2f, y = 2f)),
            ),
        )

        assertEquals(
            listOf(0L, InkMapper.STROKE_GAP_MS, InkMapper.STROKE_GAP_MS * 2),
            ink.strokes.map { it.points.single().timeMs },
        )
    }

    @Test
    fun bosCizimlerAtlanir() {
        val ink = InkMapper.toInk(
            listOf(
                stroke(z = 0),
                stroke(z = 1, StrokePoint(x = 4f, y = 5f, t = 1)),
            ),
        )

        assertEquals(1, ink.strokes.size)
        assertEquals(4f, ink.strokes.single().points.single().x, 0.001f)
    }

    @Test
    fun sinirKutusuTumNoktalariKapsar() {
        val ink = InkMapper.toInk(
            listOf(
                stroke(z = 0, StrokePoint(x = 10f, y = 20f, t = 0)),
                stroke(z = 1, StrokePoint(x = 100f, y = 60f, t = 1)),
            ),
        )

        assertEquals(90f, ink.width, 0.001f)
        assertEquals(40f, ink.height, 0.001f)
    }

    @Test
    fun bosListeBosMurekkepUretir() {
        val ink = InkMapper.toInk(emptyList())

        assertTrue(ink.isEmpty)
        assertEquals(0, ink.strokes.size)
        assertEquals(0f, ink.width, 0.001f)
        assertEquals(0f, ink.height, 0.001f)
    }

    @Test
    fun modelKodlariMlKitDilListesiIleAynidir() {
        assertEquals("tr-TR", HandwritingLanguage.TURKISH.bcp47)
        assertEquals("en-US", HandwritingLanguage.ENGLISH.bcp47)
        assertEquals(HandwritingLanguage.TURKISH, HandwritingLanguage.fromBcp47("tr-TR"))
        assertEquals(HandwritingLanguage.ENGLISH, HandwritingLanguage.fromBcp47("en-US"))
        assertEquals(null, HandwritingLanguage.fromBcp47("de-DE"))
    }
}
