package com.bulent.smartnote.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parçalı yazmanın (docs/PDF-BELLEK-PLAN.md Adım 1) sayfa aralıklarını sınırlar. */
class ExportChunkPlannerTest {

    @Test
    fun sayfalarParcalaraTekSeferdeDagitilir() {
        val ranges = chunkRanges(pageCount = 120, chunkPages = 8)

        assertEquals("120 sayfa 8'lik 15 parça etmeli", 15, ranges.size)
        assertEquals(0 until 8, ranges.first())
        assertEquals(112 until 120, ranges.last())
        assertEquals(
            "Parçalar sayfaları tam bir kez kapsamalı",
            (0 until 120).toList(),
            ranges.flatMap { it.toList() },
        )
    }

    @Test
    fun sonParcaKisaOlabilir() {
        val ranges = chunkRanges(pageCount = 9, chunkPages = 8)

        assertEquals(listOf(0 until 8, 8 until 9), ranges)
        assertTrue("Son parça 1 sayfa olmalı", ranges.last().count() == 1)
    }

    @Test
    fun parcaBoyuSayfaSayisindanBuyukseTekParca() {
        assertEquals(listOf(0 until 3), chunkRanges(pageCount = 3, chunkPages = 8))
        assertEquals(listOf(0 until 1), chunkRanges(pageCount = 1, chunkPages = 8))
    }

    @Test
    fun parcaBoyuBirIseHerSayfaAyriParca() {
        val ranges = chunkRanges(pageCount = 3, chunkPages = 1)

        assertEquals(listOf(0 until 1, 1 until 2, 2 until 3), ranges)
    }

    @Test
    fun gecersizGirdiReddedilir() {
        assertThrows(IllegalArgumentException::class.java) { chunkRanges(pageCount = 0, chunkPages = 8) }
        assertThrows(IllegalArgumentException::class.java) { chunkRanges(pageCount = 3, chunkPages = 0) }
        assertThrows(IllegalArgumentException::class.java) { chunkRanges(pageCount = 3, chunkPages = -2) }
    }
}
