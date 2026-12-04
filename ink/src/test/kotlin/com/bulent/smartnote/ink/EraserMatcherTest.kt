package com.bulent.smartnote.ink

import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EraserMatcherTest {

    private val pageId = PageId.of("page-1")
    private val layerId = LayerId.of("layer-1")

    private fun stroke(id: String, fromX: Float, y: Float, toX: Float): Stroke = Stroke(
        id = StrokeId.of(id),
        pageId = pageId,
        layerId = layerId,
        tool = BrushPreset.ballpoint().tool,
        colorArgb = BrushPreset.ballpoint().colorArgb,
        widthPx = 2.5f,
        points = listOf(
            StrokePoint(x = fromX, y = y),
            StrokePoint(x = toX, y = y),
        ),
        z = 0,
    )

    private fun path(fromY: Float, toY: Float, x: Float = 10f): List<StrokePoint> =
        listOf(StrokePoint(x = x, y = fromY), StrokePoint(x = x, y = toY))

    @Test
    fun silgiYoluCiziminUzerindenGecerseCizimSecilir() {
        val target = stroke(id = "hit", fromX = 0f, y = 10f, toX = 100f)

        val hits = EraserMatcher.hitStrokeIds(
            strokes = listOf(target),
            path = path(fromY = 0f, toY = 50f),
            radiusPx = 8f,
        )

        assertEquals(setOf(target.id), hits)
    }

    @Test
    fun uzaktakiCizimSecilmez() {
        val near = stroke(id = "near", fromX = 0f, y = 10f, toX = 100f)
        val far = stroke(id = "far", fromX = 0f, y = 200f, toX = 100f)

        val hits = EraserMatcher.hitStrokeIds(
            strokes = listOf(near, far),
            path = path(fromY = 0f, toY = 50f),
            radiusPx = 8f,
        )

        assertEquals(setOf(near.id), hits)
    }

    @Test
    fun yaricapSinirindaCizimSilinir() {
        // Yol x=10 doğrusu; çizimin en yakın noktası x=13, yani 3 px uzakta.
        val target = stroke(id = "edge", fromX = 13f, y = 10f, toX = 40f)

        val hits = EraserMatcher.hitStrokeIds(
            strokes = listOf(target),
            path = path(fromY = 0f, toY = 50f),
            radiusPx = 3f,
        )

        assertEquals(setOf(target.id), hits)
    }

    @Test
    fun yaricapDisindakiCizimKorunur() {
        val target = stroke(id = "outside", fromX = 20f, y = 10f, toX = 40f)

        val hits = EraserMatcher.hitStrokeIds(
            strokes = listOf(target),
            path = path(fromY = 0f, toY = 50f),
            radiusPx = 3f,
        )

        assertTrue(hits.isEmpty())
    }

    @Test
    fun tekDokunusCizimNoktasinaYeterinceYakinsaSilinir() {
        val target = stroke(id = "tap", fromX = 100f, y = 100f, toX = 140f)

        val hits = EraserMatcher.hitStrokeIds(
            strokes = listOf(target),
            path = listOf(StrokePoint(x = 101f, y = 99f)),
            radiusPx = 5f,
        )

        assertEquals(setOf(target.id), hits)
    }

    @Test
    fun bosYolVeyaGecersizYaricapHicbirSeySilmez() {
        val target = stroke(id = "any", fromX = 0f, y = 10f, toX = 100f)

        assertTrue(
            EraserMatcher.hitStrokeIds(listOf(target), emptyList(), radiusPx = 8f).isEmpty(),
        )
        assertTrue(
            EraserMatcher.hitStrokeIds(listOf(target), path(0f, 50f), radiusPx = 0f).isEmpty(),
        )
    }
}
