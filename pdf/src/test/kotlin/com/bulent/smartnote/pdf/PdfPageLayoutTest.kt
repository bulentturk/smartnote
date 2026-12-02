package com.bulent.smartnote.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPageLayoutTest {

    private val page = PdfPageSize(widthPoints = 300, heightPoints = 400)

    @Test
    fun yukseklikSinirliOldugundaGenislikOranlaKuculur() {
        val size = PdfPageLayout.fit(page, maxWidthPx = 1000f, maxHeightPx = 800f)

        assertEquals(600f, size.widthPx, 0.01f)
        assertEquals(800f, size.heightPx, 0.01f)
    }

    @Test
    fun genislikSinirliOldugundaYukseklikOranlaKuculur() {
        val size = PdfPageLayout.fit(page, maxWidthPx = 300f, maxHeightPx = 800f)

        assertEquals(300f, size.widthPx, 0.01f)
        assertEquals(400f, size.heightPx, 0.01f)
    }

    @Test
    fun kareKutudaSayfaOraniKorunur() {
        val size = PdfPageLayout.fit(page, maxWidthPx = 300f, maxHeightPx = 300f)

        assertEquals(225f, size.widthPx, 0.01f)
        assertEquals(300f, size.heightPx, 0.01f)
        assertEquals(page.aspectRatio, size.widthPx / size.heightPx, 0.001f)
    }
}
