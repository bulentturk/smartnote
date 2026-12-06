package com.bulent.smartnote

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.pdf.PdfDocumentSource
import com.bulent.smartnote.pdf.PdfExportCancelled
import com.bulent.smartnote.pdf.PdfExportPhase
import com.bulent.smartnote.pdf.PdfExportProgress
import com.bulent.smartnote.pdf.PdfPagePlan
import com.bulent.smartnote.pdf.PdfPageWriter
import com.bulent.smartnote.pdf.PdfTextLayer
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Dışa aktarmanın ilerleme ve iptal davranışını doğrular (docs/PDF-BELLEK-PLAN.md Adım 4):
 * ilerleme tekdüze artar, aşamalar sırayla bildirilir; iptal edilen aktarım çıktıya hiçbir şey
 * yazmaz ve geçici parça bırakmaz.
 */
@RunWith(AndroidJUnit4::class)
class PdfExportProgressTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var sourceFile: File
    private lateinit var source: PdfDocumentSource

    @Before
    fun prepare() {
        PdfTextLayer.init(context)
        clearTempFiles()
        sourceFile = File(context.cacheDir, "ilerleme-kaynak.pdf").apply { delete() }
        createTextPdf(sourceFile, PAGE_COUNT)
        source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
    }

    @Test
    fun ilerlemeArtanSayfaVeAsamalariBildirir() {
        val outputFile = File(context.cacheDir, "ilerleme-cikti.pdf").apply { delete() }
        val progress = mutableListOf<PdfExportProgress>()
        try {
            outputFile.outputStream().use { output ->
                PdfPageWriter(listOf(source), context).write(
                    output = output,
                    plan = PdfPagePlan.of(PAGE_COUNT),
                    annotations = emptyMap(),
                    renderWidthPx = 300,
                    chunkPages = CHUNK_PAGES,
                    onProgress = progress::add,
                )
            }
        } finally {
            source.close()
        }

        val render = progress.filter { it.phase == PdfExportPhase.RENDER }
        assertEquals("İlk bildirim 0 sayfa olmalı", 0, render.first().completedPages)
        assertEquals(
            "Sayfa ilerlemesi 1..$PAGE_COUNT sırasıyla artmalı",
            (1..PAGE_COUNT).toList(),
            render.drop(1).map { it.completedPages },
        )
        assertTrue("Metin katmanı aşaması bildirilmeli", progress.any { it.phase == PdfExportPhase.TEXT })
        assertEquals("Son aşama birleştirme olmalı", PdfExportPhase.MERGE, progress.last().phase)
        assertEquals(PAGE_COUNT, progress.last().completedPages)
        assertEquals(PAGE_COUNT, progress.last().totalPages)

        val texts = PdfTextLayer.extractPageTexts(outputFile.readBytes(), PAGE_COUNT)
        assertEquals("Çıktı $PAGE_COUNT sayfa olmalı", PAGE_COUNT, texts.size)
        assertTrue("İlk sayfa metni okunmalı: ${texts.first()}", texts.first().contains("Sayfa 001"))
        assertTrue("Son sayfa metni okunmalı: ${texts.last()}", texts.last().contains("Sayfa 030"))

        sourceFile.delete()
        outputFile.delete()
    }

    @Test
    fun iptalEdilenAktarimCiktiYazmazVeGeciciDosyaBirakmaz() {
        val outputFile = File(context.cacheDir, "ilerleme-iptal.pdf").apply { delete() }
        var completedPages = 0
        try {
            val error = assertThrows(PdfExportCancelled::class.java) {
                outputFile.outputStream().use { output ->
                    PdfPageWriter(listOf(source), context).write(
                        output = output,
                        plan = PdfPagePlan.of(PAGE_COUNT),
                        annotations = emptyMap(),
                        renderWidthPx = 300,
                        chunkPages = CHUNK_PAGES,
                        onProgress = { progress ->
                            if (progress.phase == PdfExportPhase.RENDER) {
                                completedPages = maxOf(completedPages, progress.completedPages)
                            }
                        },
                        isCancelled = { completedPages >= 2 },
                    )
                }
            }
            assertTrue("İptal istisnası beklenirdi", error is PdfExportCancelled)
        } finally {
            source.close()
        }

        assertTrue("En az iki sayfa çizilmiş olmalı: $completedPages", completedPages >= 2)
        assertTrue("İptal sonrası çıktı boş olmalı: ${outputFile.length()} bayt", outputFile.length() == 0L)
        assertEquals("Geçici parça dosyası kalmamalı", emptyList<String>(), tempFileNames())

        sourceFile.delete()
        outputFile.delete()
    }

    private fun clearTempFiles() {
        context.cacheDir.listFiles()
            ?.filter { it.name.startsWith(TEMP_CHUNK_PREFIX) || it.name.startsWith(TEMP_MERGED_PREFIX) }
            ?.forEach { it.delete() }
    }

    private fun tempFileNames(): List<String> = context.cacheDir.listFiles()
        ?.filter { it.name.startsWith(TEMP_CHUNK_PREFIX) || it.name.startsWith(TEMP_MERGED_PREFIX) }
        ?.map { it.name }
        ?.sorted()
        .orEmpty()

    private fun createTextPdf(file: File, pageCount: Int) {
        val document = PDDocument()
        try {
            for (index in 0 until pageCount) {
                val page = PDPage(PDRectangle(300f, 400f))
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(60f, 330f)
                    stream.showText("Sayfa ${(index + 1).toString().padStart(3, '0')}")
                    stream.endText()
                }
            }
            document.save(file)
        } finally {
            document.close()
        }
    }

    private companion object {
        const val PAGE_COUNT = 30
        const val CHUNK_PAGES = 4
        const val TEMP_CHUNK_PREFIX = "pdf-parca-"
        const val TEMP_MERGED_PREFIX = "pdf-birlesik-"
    }
}
