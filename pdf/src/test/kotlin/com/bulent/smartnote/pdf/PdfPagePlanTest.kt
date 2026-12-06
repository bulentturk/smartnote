package com.bulent.smartnote.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfPagePlanTest {

    private fun PdfPagePlan.sourceIndices(): List<Int> = entries.map { entry ->
        (entry.page as PdfPlanPage.Source).pageIndex
    }

    @Test
    fun varsayilanPlanBelgeninTumSayfalariniIcerir() {
        val plan = PdfPagePlan.of(3)

        assertEquals(3, plan.pageCount)
        assertEquals(1, plan.documentCount)
        assertEquals(listOf(0, 1, 2), plan.sourceIndices())
        assertEquals(2, plan.indexOfSource(0, 2))
        assertEquals(PdfPlanPage.Source(0, 1), plan.entryAt(1).page)
        assertTrue(plan.entryAt(0).rotation == 0)
        assertTrue(plan.entryAt(0).crop.isFull)
    }

    @Test
    fun sifirSayfaliBelgePlanOlmaz() {
        assertThrows(IllegalArgumentException::class.java) { PdfPagePlan.of(0) }
    }

    @Test
    fun bosPlanSayfaIcerirAmaSiniriAsamaz() {
        val plan = PdfPagePlan.empty()

        assertEquals(0, plan.pageCount)
        assertEquals(1, plan.documentCount)
        assertThrows(IllegalArgumentException::class.java) { plan.entryAt(0) }
    }

    @Test
    fun silinenSayfaPlandanCikar() {
        val plan = PdfPagePlan.of(3).delete(1)

        assertEquals(listOf(0, 2), plan.sourceIndices())
        assertNull(plan.indexOfSource(0, 1))
    }

    @Test
    fun sonSayfaSilinemez() {
        assertThrows(IllegalArgumentException::class.java) { PdfPagePlan.of(1).delete(0) }
        assertThrows(IllegalArgumentException::class.java) { PdfPagePlan.of(2).delete(5) }
    }

    @Test
    fun sayfaYeniKonumunaTasinir() {
        val plan = PdfPagePlan.of(4).move(from = 0, to = 3)

        assertEquals(listOf(1, 2, 3, 0), plan.sourceIndices())
    }

    @Test
    fun ayniKonumaTasimaPlaniDegistirmez() {
        val plan = PdfPagePlan.of(3)

        assertSame(plan, plan.move(from = 1, to = 1))
    }

    @Test
    fun gecersizTasimaReddedilir() {
        assertThrows(IllegalArgumentException::class.java) { PdfPagePlan.of(3).move(0, 3) }
        assertThrows(IllegalArgumentException::class.java) { PdfPagePlan.of(3).move(-1, 0) }
    }

    @Test
    fun dortKezeDonunceSayfaBaslangicYonuneDoner() {
        val start = PdfPagePlan.of(1)

        val plan = start
            .rotate(0, clockwise = true)
            .rotate(0, clockwise = true)
            .rotate(0, clockwise = true)
            .rotate(0, clockwise = true)

        assertEquals(0, plan.entryAt(0).rotation)
    }

    @Test
    fun saatYonununTersineDonmeNormalizeEdilir() {
        val plan = PdfPagePlan.of(1)
            .rotate(0, clockwise = false)
            .rotate(0, clockwise = true)
            .rotate(0, clockwise = true)

        assertEquals(90, plan.entryAt(0).rotation)
        assertEquals(180, PdfPagePlan.of(1).rotate(0, true).rotate(0, true).entryAt(0).rotation)
    }

    @Test
    fun donmeDoksanDereceninKatiOlmali() {
        assertEquals(270, PdfPagePlan.normalizeRotation(-90))
        assertEquals(90, PdfPagePlan.normalizeRotation(450))
        assertThrows(IllegalArgumentException::class.java) {
            PdfPagePlan.normalizeRotation(45)
        }
    }

    @Test
    fun kirpmaAlaniSaklanirVeTamSayfaKirpmayiKaldirir() {
        val crop = PdfCrop(left = 0.1f, top = 0.2f, right = 0.9f, bottom = 0.8f)

        val plan = PdfPagePlan.of(1).crop(0, crop)
        assertEquals(crop, plan.entryAt(0).crop)
        assertEquals(0.8f, plan.entryAt(0).crop.widthFraction, 0.0001f)
        assertEquals(0.6f, plan.entryAt(0).crop.heightFraction, 0.0001f)

        val reset = plan.crop(0, PdfCrop.FULL)
        assertTrue(reset.entryAt(0).crop.isFull)
    }

    @Test
    fun cokKucukKirpmaReddedilir() {
        val tiny = PdfCrop(left = 0f, top = 0f, right = PdfCrop.MIN_SIZE, bottom = 1f)

        assertTrue(!tiny.isValid)
        assertThrows(IllegalArgumentException::class.java) { PdfPagePlan.of(1).crop(0, tiny) }
        assertThrows(IllegalArgumentException::class.java) {
            PdfCrop(left = 0.5f, top = 0f, right = 0.4f, bottom = 1f)
        }
    }

    @Test
    fun bosaSayfaIstenenKonumdanSonraEklenir() {
        val plan = PdfPagePlan.of(2).insertBlank(afterIndex = 0, widthPoints = 595, heightPoints = 842)

        assertEquals(3, plan.pageCount)
        assertEquals(PdfPlanPage.Blank(595, 842), plan.entryAt(1).page)
        assertEquals(PdfPlanPage.Source(0, 0), plan.entryAt(0).page)
        assertEquals(PdfPlanPage.Source(0, 1), plan.entryAt(2).page)
        assertEquals(0, plan.entryAt(1).rotation)
    }

    @Test
    fun basaVeSonaBosSaytaEklenebilir() {
        val start = PdfPagePlan.of(2)
            .insertBlank(afterIndex = -1, widthPoints = 100, heightPoints = 100)
        assertEquals(PdfPlanPage.Blank(100, 100), start.entryAt(0).page)
        assertEquals(3, start.pageCount)

        val end = start.insertBlank(afterIndex = start.pageCount - 1, widthPoints = 200, heightPoints = 300)
        assertEquals(PdfPlanPage.Blank(200, 300), end.entryAt(end.pageCount - 1).page)
    }

    @Test
    fun gecersizBosSayfaKonumuReddedilir() {
        assertThrows(IllegalArgumentException::class.java) {
            PdfPagePlan.of(2).insertBlank(afterIndex = 2, widthPoints = 100, heightPoints = 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PdfPagePlan.of(2).insertBlank(afterIndex = -2, widthPoints = 100, heightPoints = 100)
        }
    }

    @Test
    fun birlesenBelgeSonunaEklenir() {
        val plan = PdfPagePlan.of(2).appendDocument(pageCount = 2)

        assertEquals(4, plan.pageCount)
        assertEquals(2, plan.documentCount)
        assertEquals(PdfPlanPage.Source(1, 0), plan.entryAt(2).page)
        assertEquals(PdfPlanPage.Source(1, 1), plan.entryAt(3).page)
        assertEquals(2, plan.indexOfSource(1, 0))
        assertEquals(listOf(0, 1, 0, 1), plan.entries.map { (it.page as PdfPlanPage.Source).pageIndex })
    }

    @Test
    fun sayfasizBelgeBirlestirilemez() {
        assertThrows(IllegalArgumentException::class.java) {
            PdfPagePlan.of(2).appendDocument(pageCount = 0)
        }
    }

    @Test
    fun secimCiktiSirasiniKorur() {
        val plan = PdfPagePlan.of(3).selecting(listOf(2, 0))

        assertEquals(listOf(2, 0), plan.sourceIndices())
        assertEquals(2, plan.pageCount)
    }

    @Test
    fun tekrarliVeyaBosSecimReddedilir() {
        assertThrows(IllegalArgumentException::class.java) {
            PdfPagePlan.of(3).selecting(listOf(1, 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            PdfPagePlan.of(3).selecting(emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            PdfPagePlan.of(3).selecting(listOf(3))
        }
    }

    @Test
    fun tekSayfaDisiaktarimPlandaTekSayfaBirakir() {
        val plan = PdfPagePlan.of(4).onlyPage(2)

        assertEquals(1, plan.pageCount)
        assertEquals(PdfPlanPage.Source(0, 2), plan.entryAt(0).page)
    }

    @Test
    fun aralikTekrarsizVeArtanSayfalariCozer() {
        val plan = PdfPagePlan.of(5).range("1-3,5;2")

        assertEquals(listOf(0, 1, 2, 4), plan.sourceIndices())
    }

    @Test
    fun gecersizAralikReddedilir() {
        val plan = PdfPagePlan.of(5)

        assertThrows(IllegalArgumentException::class.java) { plan.range("") }
        assertThrows(IllegalArgumentException::class.java) { plan.range("0") }
        assertThrows(IllegalArgumentException::class.java) { plan.range("6") }
        assertThrows(IllegalArgumentException::class.java) { plan.range("4-2") }
        assertThrows(IllegalArgumentException::class.java) { plan.range("1-2-3") }
        assertThrows(IllegalArgumentException::class.java) { plan.range("abc") }
    }

    @Test
    fun planSiniriDisindaErisimReddedilir() {
        val plan = PdfPagePlan.of(2)

        assertThrows(IllegalArgumentException::class.java) { plan.entryAt(2) }
        assertThrows(IllegalArgumentException::class.java) { plan.rotate(5, true) }
        assertThrows(IllegalArgumentException::class.java) { plan.onlyPage(-1) }
    }
}
