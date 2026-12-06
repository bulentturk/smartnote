package com.bulent.smartnote

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.pdf.PdfAnnotationStroke
import com.bulent.smartnote.pdf.PdfCrop
import com.bulent.smartnote.pdf.PdfDocumentSource
import com.bulent.smartnote.pdf.PdfPagePlan
import com.bulent.smartnote.pdf.PdfPageWriter
import com.bulent.smartnote.pdf.PdfTextLayer
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Parçalı yazmanın (docs/PDF-BELLEK-PLAN.md Adım 1) çıktıyı değiştirmediğini doğrular: aynı plan
 * tek parça, 1 sayfalık ve 2 sayfalık parçalarla yazılır; sayfa sayısı, boyutlar, metin katmanı ve
 * sayfa pikselleri birbirine eşit olmalıdır.
 */
@RunWith(AndroidJUnit4::class)
class PdfPageWriterChunkTest {

    @Before
    fun initPdfBox() {
        PdfTextLayer.init(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @Test
    fun parcaliYazmaTekParcaylaAyniCiktiyiVerir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceFile = File(context.cacheDir, "parca-kaynak.pdf").apply { delete() }
        val singleFile = File(context.cacheDir, "parca-tek.pdf").apply { delete() }
        val onePageFile = File(context.cacheDir, "parca-bir.pdf").apply { delete() }
        val twoPageFile = File(context.cacheDir, "parca-iki.pdf").apply { delete() }
        createTextPdf(sourceFile, listOf("Sayfa 1", "Sayfa 2", "Sayfa 3"))

        val source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        val plan = PdfPagePlan.of(3)
            .rotate(2, clockwise = true)
            .crop(1, PdfCrop(left = 0.1f, top = 0.1f, right = 0.9f, bottom = 0.9f))
        val annotations = mapOf(
            0 to listOf(
                PdfAnnotationStroke(
                    points = listOf(
                        StrokePoint(x = 60f, y = 200f, t = 0),
                        StrokePoint(x = 240f, y = 200f, t = 20),
                    ),
                    colorArgb = Color.BLACK,
                    widthPoints = 12f,
                ),
            ),
        )
        try {
            export(source, plan, annotations, singleFile, chunkPages = 3)
            export(source, plan, annotations, onePageFile, chunkPages = 1)
            export(source, plan, annotations, twoPageFile, chunkPages = 2)
        } finally {
            source.close()
        }

        verifySameOutput(singleFile, onePageFile)
        verifySameOutput(singleFile, twoPageFile)

        listOf(sourceFile, singleFile, onePageFile, twoPageFile).forEach { it.delete() }
    }

    private fun export(
        source: PdfDocumentSource,
        plan: PdfPagePlan,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        file: File,
        chunkPages: Int,
    ) {
        file.outputStream().use { output ->
            PdfPageWriter(listOf(source), InstrumentationRegistry.getInstrumentation().targetContext)
                .write(
                    output = output,
                    plan = plan,
                    annotations = annotations,
                    renderWidthPx = 300,
                    chunkPages = chunkPages,
                )
        }
    }

    private fun verifySameOutput(reference: File, candidate: File) {
        val referenceTexts = readTexts(reference)
        val candidateTexts = readTexts(candidate)
        assertEquals("Parçalı çıktı 3 sayfa olmalı", 3, candidateTexts.size)
        assertEquals("Metin katmanı değişmemeli", referenceTexts, candidateTexts)
        assertTrue("Metin katmanı boş olmamalı", candidateTexts.any { it.contains("Sayfa") })

        withRenderer(reference) { referenceRenderer ->
            withRenderer(candidate) { candidateRenderer ->
                assertEquals(3, candidateRenderer.pageCount)
                for (index in 0 until 3) {
                    assertEquals(
                        "Sayfa $index boyutu değişmemeli",
                        sizeOf(referenceRenderer, index),
                        sizeOf(candidateRenderer, index),
                    )
                    assertArrayEquals(
                        "Sayfa $index pikselleri değişmemeli",
                        renderPage(referenceRenderer, index),
                        renderPage(candidateRenderer, index),
                    )
                }
            }
        }
    }

    private fun readTexts(file: File): List<String> = PdfTextLayer.extractPageTexts(file.readBytes(), 3)

    private fun sizeOf(renderer: PdfRenderer, index: Int): List<Int> =
        renderer.openPage(index).use { listOf(it.width, it.height) }

    /** Sayfayı 1:1 punto ölçeğinde çizip ARGB piksellerini döndürür. */
    private fun renderPage(renderer: PdfRenderer, index: Int): IntArray {
        val page = renderer.openPage(index)
        try {
            val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            bitmap.recycle()
            return pixels
        } finally {
            page.close()
        }
    }

    private inline fun <T> withRenderer(file: File, block: (PdfRenderer) -> T): T {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(descriptor)
        try {
            return block(renderer)
        } finally {
            renderer.close()
            descriptor.close()
        }
    }

    /** 300×400 puntoluk metinli sayfalar üretir; son sayfanın sol üstüne kırmızı kare çizer. */
    private fun createTextPdf(file: File, lines: List<String>) {
        val document = PDDocument()
        try {
            lines.forEachIndexed { index, line ->
                val page = PDPage(PDRectangle(300f, 400f))
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    if (index == lines.lastIndex) {
                        stream.setNonStrokingColor(1f, 0f, 0f)
                        stream.addRect(0f, 340f, 60f, 60f)
                        stream.fill()
                    }
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(60f, 330f)
                    stream.showText(line)
                    stream.endText()
                }
            }
            document.save(file)
        } finally {
            document.close()
        }
    }
}
