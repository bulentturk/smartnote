package com.bulent.smartnote.ink

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PalmFilterTest {

    private val filter = PalmFilter(suppressionMillis = 1_000L)

    @Test
    fun kalemHerZamanKabulEdilir() {
        assertTrue(filter.shouldAccept(PointerTool.STYLUS, atMillis = 0L))
    }

    @Test
    fun kalemAsagidaykenParmakYokSayilir() {
        filter.onStylusDown(atMillis = 100L)

        assertFalse(filter.shouldAccept(PointerTool.FINGER, atMillis = 120L))
        // Kalem hareketi susturma penceresini tazeler; avuç içi hâlâ reddedilir.
        filter.onStylusMove(atMillis = 900L)
        assertFalse(filter.shouldAccept(PointerTool.FINGER, atMillis = 950L))
    }

    @Test
    fun kalemKalktiktanSonraPencereIcindeParmakYokSayilir() {
        filter.onStylusDown(atMillis = 100L)
        filter.onStylusUp(atMillis = 500L)

        assertFalse(filter.shouldAccept(PointerTool.FINGER, atMillis = 900L))
    }

    @Test
    fun pencereGectiktenSonraParmakIleCizimKabulEdilir() {
        filter.onStylusDown(atMillis = 100L)
        filter.onStylusUp(atMillis = 500L)

        assertTrue(filter.shouldAccept(PointerTool.FINGER, atMillis = 1_600L))
    }

    @Test
    fun kalemHicKullanilmadiysaParmakCizebilir() {
        assertTrue(filter.shouldAccept(PointerTool.FINGER, atMillis = 10L))
    }

    @Test
    fun bilinmeyenAracYokSayilir() {
        assertFalse(filter.shouldAccept(PointerTool.UNKNOWN, atMillis = 10L))
    }

    @Test
    fun parmakCizimiKapatilabilir() {
        val strict = PalmFilter(allowFingerDrawing = false)

        assertFalse(strict.shouldAccept(PointerTool.FINGER, atMillis = 10L))
    }

    @Test
    fun resetSonrasiParmakYenidenKabulEdilir() {
        filter.onStylusDown(atMillis = 100L)
        filter.reset()

        assertTrue(filter.shouldAccept(PointerTool.FINGER, atMillis = 200L))
    }
}
