package com.bulent.smartnote

import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.pdf.PdfDocumentSource
import com.bulent.smartnote.pdf.PdfExporter
import com.bulent.smartnote.pdf.PdfTextLayer
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Dışa aktarılan PDF'in aranabilirliğini gerçek PDF motoruyla doğrular: kaynak metin, raster
 * sayfaların üzerine görünmez metin katmanı olarak yazılmalı ki başka okuyucularda aranabilsin.
 */
@RunWith(AndroidJUnit4::class)
class PdfSearchableExportTest {

    @Before
    fun initPdfBox() {
        PdfTextLayer.init(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @Test
    fun disaAktarilanPdfMetniAranabilirKalir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceFile = File(context.cacheDir, "kaynak-aranabilir.pdf")
        sourceFile.delete()
        createTextPdf(sourceFile, listOf("Kaynak metin 42", "Ikinci sayfa metni"))

        val source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        val output = ByteArrayOutputStream()
        try {
            assertEquals("Kaynak PDF iki sayfa olmalı", 2, source.pageCount)
            PdfExporter(source, context).export(
                output = output,
                annotations = emptyMap(),
                renderWidthPx = 200,
            )
        } finally {
            source.close()
        }

        val bytes = output.toByteArray()
        assertTrue("Dışa aktarılan PDF boş olmamalı", bytes.isNotEmpty())
        val text = PdfTextLayer.extractAllText(bytes)
        assertTrue(
            "Dışa aktarılan PDF'te kaynak metin aranabilir olmalı, bulunan: $text",
            text.contains("Kaynak metin 42"),
        )
        assertTrue(
            "İkinci sayfanın metni de katmanda olmalı, bulunan: $text",
            text.contains("Ikinci sayfa metni"),
        )
        sourceFile.delete()
    }

    @Test
    fun kaynakPdfMetniSayfaSayfaCikarilir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceFile = File(context.cacheDir, "kaynak-metin.pdf")
        sourceFile.delete()
        createTextPdf(sourceFile, listOf("Kaynak metin 42", "Ikinci sayfa metni"))

        val texts = PdfTextLayer.extractPageTexts(sourceFile.readBytes(), 2)

        assertEquals(listOf("Kaynak metin 42", "Ikinci sayfa metni"), texts)
        sourceFile.delete()
    }

    @Test
    fun metinsizPdfDisaAktarilabilir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceFile = File(context.cacheDir, "kaynak-metinsiz.pdf")
        sourceFile.delete()
        val document = PdfDocument()
        try {
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(200, 300, 1).create(),
            )
            page.canvas.drawColor(Color.WHITE)
            document.finishPage(page)
            sourceFile.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }

        val source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        val output = ByteArrayOutputStream()
        try {
            PdfExporter(source, context).export(output, annotations = emptyMap(), renderWidthPx = 200)
        } finally {
            source.close()
        }

        assertTrue("Metinsiz PDF de dışa aktarılmalı", output.toByteArray().isNotEmpty())
        assertEquals("", PdfTextLayer.extractAllText(output.toByteArray()).trim())
        sourceFile.delete()
    }

    @Test
    fun seciliSayfaTekBasinaDisaAktarilir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceFile = File(context.cacheDir, "kaynak-secili.pdf")
        sourceFile.delete()
        createTextPdf(sourceFile, listOf("Kaynak metin 42", "Ikinci sayfa metni"))

        val source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        val output = ByteArrayOutputStream()
        try {
            PdfExporter(source, context).export(
                output = output,
                annotations = emptyMap(),
                renderWidthPx = 200,
                pages = listOf(1),
            )
        } finally {
            source.close()
        }

        val bytes = output.toByteArray()
        assertTrue("Seçili sayfa dışa aktarılmalı", bytes.isNotEmpty())
        PDDocument.load(ByteArrayInputStream(bytes)).use { exported ->
            assertEquals("Yalnızca seçili sayfa yazılmalı", 1, exported.numberOfPages)
        }
        val text = PdfTextLayer.extractAllText(bytes)
        assertTrue(
            "Seçili ikinci sayfanın metni katmanda olmalı, bulunan: $text",
            text.contains("Ikinci sayfa metni"),
        )
        assertFalse(
            "Seçilmeyen ilk sayfanın metni katmanda olmamalı, bulunan: $text",
            text.contains("Kaynak metin 42"),
        )
        sourceFile.delete()
    }

    private fun createTextPdf(file: File, lines: List<String>) {
        val document = PDDocument()
        try {
            lines.forEach { line ->
                val page = PDPage(PDRectangle(300f, 400f))
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(40f, 330f)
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
