package com.bulent.smartnote.ink

import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.Tool
import org.junit.Assert.assertEquals
import org.junit.Test

class HighlighterRenderTest {

    private fun stroke(id: String, tool: Tool, z: Int): Stroke = Stroke(
        id = StrokeId.of(id),
        pageId = PageId.of("page"),
        layerId = LayerId.of("layer"),
        tool = tool,
        colorArgb = BrushPreset.ballpoint().colorArgb,
        widthPx = 2f,
        points = listOf(StrokePoint(x = 0f, y = 0f), StrokePoint(x = 10f, y = 0f)),
        z = z,
    )

    @Test
    fun fosforluKaleminKalinligiBasinctanBagimsizdir() {
        val base = 20f

        assertEquals(base, segmentWidthPx(base, pressure = 0.1f, pressureSensitive = false), 0.001f)
        assertEquals(base, segmentWidthPx(base, pressure = 1f, pressureSensitive = false), 0.001f)
        assertEquals(base, segmentWidthPx(base, pressure = 0f, pressureSensitive = false), 0.001f)
    }

    @Test
    fun digerKalemlerBasincaGoreIncelir() {
        val base = 20f

        assertEquals(20f * 0.45f, segmentWidthPx(base, pressure = 0f, pressureSensitive = true), 0.001f)
        assertEquals(20f * (0.45f + 0.55f * 0.4f), segmentWidthPx(base, 0.4f, true), 0.001f)
        assertEquals(base, segmentWidthPx(base, pressure = 1f, pressureSensitive = true), 0.001f)
    }

    @Test
    fun fosforluCizimlerMurekkebinAltindaCizilir() {
        val pen = stroke("pen-1", Tool.BALLPOINT, z = 0)
        val highlighter = stroke("highlight-1", Tool.HIGHLIGHTER, z = 1)
        val later = stroke("pen-2", Tool.PENCIL, z = 2)

        val ordered = inkDrawOrder(listOf(pen, highlighter, later))

        assertEquals(listOf("highlight-1", "pen-1", "pen-2"), ordered.map { it.id.value })
    }

    @Test
    fun fosforluCizimlerKendiAralarindakiSirayiKorur() {
        val first = stroke("highlight-1", Tool.HIGHLIGHTER, z = 0)
        val pen = stroke("pen-1", Tool.BALLPOINT, z = 1)
        val second = stroke("highlight-2", Tool.HIGHLIGHTER, z = 2)

        val ordered = inkDrawOrder(listOf(first, pen, second))

        assertEquals(listOf("highlight-1", "highlight-2", "pen-1"), ordered.map { it.id.value })
    }
}
