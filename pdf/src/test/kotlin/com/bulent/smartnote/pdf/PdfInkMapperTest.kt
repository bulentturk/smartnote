package com.bulent.smartnote.pdf

import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Test

class PdfInkMapperTest {

    private val page = PdfPageSize(widthPoints = 600, heightPoints = 800)
    private val pageId = PageId.of("page-1")
    private val layerId = LayerId.of("layer-1")

    private fun displayStroke(widthPx: Float = 5f) = Stroke(
        id = StrokeId.of("stroke-1"),
        pageId = pageId,
        layerId = layerId,
        tool = BrushPreset.ballpoint().tool,
        colorArgb = 0xFF112233.toInt(),
        widthPx = widthPx,
        points = listOf(
            StrokePoint(x = 30f, y = 40f, pressure = 500, t = 0),
            StrokePoint(x = 150f, y = 200f, pressure = 900, t = 25),
        ),
        z = 0,
    )

    @Test
    fun pikselNoktalariSayfaPuntosunaOlceklenir() {
        val annotation = PdfInkMapper.toPageStroke(
            stroke = displayStroke(widthPx = 5f),
            page = page,
            canvasWidthPx = 300f,
            canvasHeightPx = 400f,
            density = 2f,
        )

        assertEquals(60f, annotation.points[0].x, 0.001f)
        assertEquals(80f, annotation.points[0].y, 0.001f)
        assertEquals(300f, annotation.points[1].x, 0.001f)
        assertEquals(400f, annotation.points[1].y, 0.001f)
        // 5 dp * 2 yoğunluk = 10 px; px başına 2 punto -> 20 punto.
        assertEquals(20f, annotation.widthPoints, 0.001f)
        assertEquals(0xFF112233.toInt(), annotation.colorArgb)
    }

    @Test
    fun sayfaPuntosuTekrarEkranBirimineDoner() {
        val annotation = PdfAnnotationStroke(
            points = listOf(
                StrokePoint(x = 60f, y = 80f, t = 0),
                StrokePoint(x = 300f, y = 400f, t = 10),
            ),
            colorArgb = 0xFF445566.toInt(),
            widthPoints = 20f,
        )

        val stroke = PdfInkMapper.toDisplayStroke(
            annotation = annotation,
            page = page,
            canvasWidthPx = 300f,
            canvasHeightPx = 400f,
            pageId = pageId,
            layerId = layerId,
            z = 3,
            density = 2f,
        )

        assertEquals(30f, stroke.points[0].x, 0.001f)
        assertEquals(40f, stroke.points[0].y, 0.001f)
        assertEquals(5f, stroke.widthPx, 0.001f)
        assertEquals(3, stroke.z)
        assertEquals(pageId, stroke.pageId)
    }

    @Test
    fun gidisDonusNoktalariKorur() {
        val original = displayStroke(widthPx = 3.5f)
        val annotation = PdfInkMapper.toPageStroke(original, page, 750f, 1000f, density = 1.5f)
        val restored = PdfInkMapper.toDisplayStroke(
            annotation,
            page,
            750f,
            1000f,
            pageId,
            layerId,
            z = 0,
            density = 1.5f,
        )

        assertEquals(original.points[0].x, restored.points[0].x, 0.001f)
        assertEquals(original.points[1].y, restored.points[1].y, 0.001f)
        assertEquals(original.widthPx, restored.widthPx, 0.001f)
        assertEquals(original.opacity, restored.opacity, 0.001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun sifirKalınlıkReddedilir() {
        PdfAnnotationStroke(points = emptyList(), colorArgb = 0, widthPoints = 0f)
    }
}
