package com.bulent.smartnote.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushSelectionTest {

    @Test
    fun herFircaKendiAraciniVeTabanGenisliginiTasir() {
        val ballpoint = BrushKind.BALLPOINT.preset(BrushWidth.MEDIUM)
        val pencil = BrushKind.PENCIL.preset(BrushWidth.MEDIUM)
        val highlighter = BrushKind.HIGHLIGHTER.preset(BrushWidth.MEDIUM)
        val fountain = BrushKind.FOUNTAIN.preset(BrushWidth.MEDIUM)

        assertEquals(Tool.BALLPOINT, ballpoint.tool)
        assertEquals(Tool.PENCIL, pencil.tool)
        assertEquals(Tool.HIGHLIGHTER, highlighter.tool)
        assertEquals(Tool.FOUNTAIN, fountain.tool)
        assertEquals(2.5f, ballpoint.widthPx, 0.001f)
        assertEquals(1.5f, pencil.widthPx, 0.001f)
        assertEquals(18f, highlighter.widthPx, 0.001f)
        assertEquals(3f, fountain.widthPx, 0.001f)
    }

    @Test
    fun kalinlikAdimiGenisligiCarpanlaOlcekler() {
        val thin = BrushKind.PENCIL.preset(BrushWidth.THIN)
        val thick = BrushKind.PENCIL.preset(BrushWidth.THICK)

        assertEquals(1.5f * 0.7f, thin.widthPx, 0.001f)
        assertEquals(1.5f * 1.6f, thick.widthPx, 0.001f)
        assertEquals(Tool.PENCIL, thick.tool)
    }

    @Test
    fun fosforluSaydamDolmaKalemBasincaDuyarli() {
        val highlighter = BrushKind.HIGHLIGHTER.preset(BrushWidth.MEDIUM)
        val fountain = BrushKind.FOUNTAIN.preset(BrushWidth.MEDIUM)

        assertTrue(highlighter.opacity < 1f)
        assertNull(highlighter.pressureCurve)
        assertEquals(1f, fountain.opacity, 0.001f)
        assertEquals("fountain", fountain.pressureCurve)
    }

    @Test(expected = IllegalArgumentException::class)
    fun sifirCarpanReddedilir() {
        BrushPreset.ballpoint().scaled(0f)
    }
}
