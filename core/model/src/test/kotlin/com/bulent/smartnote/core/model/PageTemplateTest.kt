package com.bulent.smartnote.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Yerleşik şablon kataloğunun benzersizliği ve kimlikle bulunması. */
class PageTemplateTest {

    @Test
    fun yerlesikSablonlarBenzersizKimlikVeTurTasir() {
        val templates = PageTemplate.builtIns

        assertEquals(9, templates.size)
        assertEquals(templates.size, templates.map { it.id }.toSet().size)
        assertEquals(templates.size, templates.map { it.kind }.toSet().size)
        assertTrue(templates.all { it.builtIn })
        assertTrue(templates.all { it.backgroundRef == null })
    }

    @Test
    fun sablonKimlikleBulunur() {
        assertEquals(PageTemplate.Grid, PageTemplate.fromId("grid-a4"))
        assertEquals(PageTemplate.Cornell, PageTemplate.fromId(PageTemplate.Cornell.id))
        assertEquals(PageTemplate.DailyPlanner, PageTemplate.fromId("daily-planner-a4"))
        assertEquals(PageTemplate.WeeklyPlanner, PageTemplate.fromId("weekly-planner-a4"))
        assertNull(PageTemplate.fromId("bilinmeyen-sablon"))
    }

    @Test
    fun tumSablonlarA4Olcusunde() {
        assertTrue(
            PageTemplate.builtIns.all {
                it.widthPx == PageTemplate.DEFAULT_WIDTH_PX &&
                    it.heightPx == PageTemplate.DEFAULT_HEIGHT_PX
            },
        )
    }
}
