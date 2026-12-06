package com.bulent.smartnote

import android.net.Uri
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.core.database.SmartnoteDatabase
import com.bulent.smartnote.document.PdfAnnotationRepository
import com.bulent.smartnote.pdf.PdfExportPhase
import com.bulent.smartnote.pdf.PdfTextLayer
import com.bulent.smartnote.ui.pdf.PdfMessage
import com.bulent.smartnote.ui.pdf.PdfViewModel
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `PdfViewModel` dışa aktarma akışını gerçek dosyalarla doğrular (docs/PDF-BELLEK-PLAN.md Adım 4):
 * ilerleme durumu yayınlanır, biten aktarım `EXPORTED` verir, iptal `EXPORT_CANCELLED` verir ve
 * iptal edilen hedef boş kalır.
 */
@RunWith(AndroidJUnit4::class)
class PdfExportViewModelTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: SmartnoteDatabase
    private lateinit var viewModel: PdfViewModel

    @Before
    fun prepare() {
        PdfTextLayer.init(context)
        database = SmartnoteDatabase.inMemory(context)
        viewModel = PdfViewModel(context, PdfAnnotationRepository(database.pdfAnnotationDao()))
    }

    @Test
    fun aktarimIlerlemeYayinlarVeBasariliBiter() {
        val sourceFile = writePdf("vm-kaynak.pdf", SMALL_PAGE_COUNT)
        val targetFile = File(context.cacheDir, "vm-cikti.pdf").apply { delete() }
        try {
            open(sourceFile)
            val phases = mutableSetOf<PdfExportPhase>()
            var maxDone = 0

            viewModel.export(Uri.fromFile(targetFile))
            await {
                viewModel.state.value.let { state ->
                    state.exportPhase?.let(phases::add)
                    maxDone = maxOf(maxDone, state.exportDone)
                    !state.exporting && state.message != null
                }
            }

            assertEquals(PdfMessage.EXPORTED, viewModel.state.value.message)
            assertTrue("İlerleme aşaması yayınlanmalı: $phases", phases.contains(PdfExportPhase.RENDER))
            assertTrue("Birleştirme aşaması yayınlanmalı: $phases", phases.contains(PdfExportPhase.MERGE))
            assertEquals(
                "İlerleme toplam sayfaya ulaşmalı: $maxDone",
                SMALL_PAGE_COUNT,
                maxDone,
            )
            assertTrue("Çıktı yazılmış olmalı", targetFile.length() > 0)
            assertEquals(0, viewModel.state.value.exportDone)
            assertEquals(0, viewModel.state.value.exportTotal)
        } finally {
            database.close()
            sourceFile.delete()
            targetFile.delete()
        }
    }

    @Test
    fun iptalMesajiDonerVeHedefBosKalir() {
        val sourceFile = writePdf("vm-iptal-kaynak.pdf", LARGE_PAGE_COUNT)
        val targetFile = File(context.cacheDir, "vm-iptal.pdf").apply { delete() }
        try {
            open(sourceFile)
            viewModel.export(Uri.fromFile(targetFile))
            await { viewModel.state.value.exporting && viewModel.state.value.exportDone >= 1 }

            viewModel.cancelExport()
            await { !viewModel.state.value.exporting }

            assertEquals(PdfMessage.EXPORT_CANCELLED, viewModel.state.value.message)
            assertTrue("İptal edilen hedef boş olmalı: ${targetFile.length()}", targetFile.length() == 0L)
        } finally {
            database.close()
            sourceFile.delete()
            targetFile.delete()
        }
    }

    private fun open(file: File) {
        viewModel.open(Uri.fromFile(file))
        await { viewModel.state.value.opened || viewModel.state.value.message != null }
        assertTrue("PDF açılmalı: ${viewModel.state.value.message}", viewModel.state.value.opened)
    }

    private fun await(timeoutMs: Long = TIMEOUT_MS, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return
            Thread.sleep(POLL_MS)
        }
        fail("Zaman aşımı: ${viewModel.state.value}")
    }

    private fun writePdf(name: String, pageCount: Int): File {
        val file = File(context.cacheDir, name).apply { delete() }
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
        return file
    }

    private companion object {
        const val SMALL_PAGE_COUNT = 40
        const val LARGE_PAGE_COUNT = 60
        const val TIMEOUT_MS = 30_000L
        const val POLL_MS = 20L
    }
}
