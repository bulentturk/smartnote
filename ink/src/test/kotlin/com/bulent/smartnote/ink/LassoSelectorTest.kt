package com.bulent.smartnote.ink

import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LassoSelectorTest {

    private val pageId = PageId.of("page-1")
    private val layerId = LayerId.of("layer-1")

    private fun stroke(id: String, fromX: Float, fromY: Float, toX: Float, toY: Float): Stroke =
        Stroke(
            id = StrokeId.of(id),
            pageId = pageId,
            layerId = layerId,
            tool = BrushPreset.ballpoint().tool,
            colorArgb = BrushPreset.ballpoint().colorArgb,
            widthPx = 2.5f,
            points = listOf(
                StrokePoint(x = fromX, y = fromY),
                StrokePoint(x = toX, y = toY),
            ),
            z = 0,
        )

    /** (0,0)-(100,100) karesi. */
    private val square = listOf(
        StrokePoint(x = 0f, y = 0f),
        StrokePoint(x = 100f, y = 0f),
        StrokePoint(x = 100f, y = 100f),
        StrokePoint(x = 0f, y = 100f),
    )

    @Test
    fun icerdekiCizimSecilir() {
        val inside = stroke("inside", fromX = 20f, fromY = 20f, toX = 80f, toY = 80f)

        val selected = LassoSelector.selectInPolygon(listOf(inside), square)

        assertEquals(setOf(inside.id), selected)
    }

    @Test
    fun disaridakiCizimSecilmez() {
        val outside = stroke("outside", fromX = 120f, fromY = 120f, toX = 160f, toY = 160f)

        assertTrue(LassoSelector.selectInPolygon(listOf(outside), square).isEmpty())
    }

    @Test
    fun kementiKesenUzunCizgiNoktalariDisardaOlsaDaSecilir() {
        // Noktalar karenin dışında ama çizgi karenin içinden geçiyor.
        val crossing = stroke("crossing", fromX = -50f, fromY = 50f, toX = 150f, toY = 50f)

        val selected = LassoSelector.selectInPolygon(listOf(crossing), square)

        assertEquals(setOf(crossing.id), selected)
    }

    @Test
    fun ucNoktadanAzKementSecimYapmaz() {
        val inside = stroke("inside", fromX = 20f, fromY = 20f, toX = 80f, toY = 80f)

        assertTrue(
            LassoSelector.selectInPolygon(
                listOf(inside),
                listOf(StrokePoint(x = 0f, y = 0f), StrokePoint(x = 100f, y = 100f)),
            ).isEmpty(),
        )
    }

    @Test
    fun noktaninPoligonIcindeOlmasiDogruBulunur() {
        assertTrue(LassoSelector.isPointInside(StrokePoint(x = 50f, y = 50f), square))
        assertFalse(LassoSelector.isPointInside(StrokePoint(x = 150f, y = 50f), square))
    }

    @Test
    fun tasimaYalnizcaSecilenCizimleriKaydirir() {
        val moved = stroke("moved", fromX = 10f, fromY = 10f, toX = 20f, toY = 20f)
        val fixed = stroke("fixed", fromX = 30f, fromY = 30f, toX = 40f, toY = 40f)

        val result = LassoSelector.translate(
            strokes = listOf(moved, fixed),
            strokeIds = setOf(moved.id),
            dx = 100f,
            dy = -50f,
        )

        val movedResult = result.single { it.id == moved.id }
        val fixedResult = result.single { it.id == fixed.id }
        assertEquals(listOf(110f, 120f), movedResult.points.map { it.x })
        assertEquals(listOf(-40f, -30f), movedResult.points.map { it.y })
        assertEquals(fixed.points, fixedResult.points)
    }

    @Test
    fun bosSecimVeyaSifirKaydirmaListeyiDegistirmez() {
        val sample = stroke("sample", fromX = 10f, fromY = 10f, toX = 20f, toY = 20f)
        val strokes = listOf(sample)

        assertEquals(strokes, LassoSelector.translate(strokes, emptySet(), 10f, 10f))
        assertEquals(strokes, LassoSelector.translate(strokes, setOf(sample.id), 0f, 0f))
    }
}
