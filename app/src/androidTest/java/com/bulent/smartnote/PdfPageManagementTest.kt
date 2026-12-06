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
import com.bulent.smartnote.pdf.PdfPlanPage
import com.bulent.smartnote.pdf.PdfTextLayer
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sayfa yönetimini cihazda uçtan uca doğrular: üç sayfalı kaynak ve iki sayfalı ek PDF'ten
 * silme, taşıma, döndürme, kırpma, boş sayfa ve birleştirme içeren bir plan yazılır; çıktı
 * PDFBox (sayfa boyutu/metin katmanı) ve PdfRenderer (görsel) ile geri okunur.
 *
 * Çıktı `cacheDir/sayfa-yonetimi-dogrulama.pdf` olarak da bırakılır ki harici okuyucuda
 * açılabilsin.
 */
@RunWith(AndroidJUnit4::class)
class PdfPageManagementTest {

    @Before
    fun initPdfBox() {
        PdfTextLayer.init(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @Test
    fun sayfaYonetimiUctanUcaDogruYazilir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceFile = File(context.cacheDir, "sayfa-kaynak.pdf").apply { delete() }
        val mergeFile = File(context.cacheDir, "sayfa-ek.pdf").apply { delete() }
        val outputFile = File(context.cacheDir, "sayfa-yonetimi-dogrulama.pdf").apply { delete() }
        // Üçüncü sayfanın görsel sol-üstüne kırmızı işaret; döndürme bunu sağ-üste taşımalı.
        createTextPdf(sourceFile, listOf("Sayfa 1", "Sayfa 2", "Sayfa 3"), marker = true)
        createTextPdf(mergeFile, listOf("Ek 1", "Ek 2"), marker = false, width = 200f, height = 300f)

        val source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        val merge = PdfDocumentSource.open(
            ParcelFileDescriptor.open(mergeFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        try {
            // [1,2,3] → sil(2) → [1,3] → taşı → [3,1] → döndür(3) → kırp(1) → boş → birleştir.
            val plan = PdfPagePlan.of(3)
                .delete(1)
                .move(0, 1)
                .rotate(0, clockwise = true)
                .crop(1, PdfCrop(left = 0.1f, top = 0.1f, right = 0.6f, bottom = 0.9f))
                .insertBlank(afterIndex = 1, widthPoints = 300, heightPoints = 400)
                .appendDocument(2)

            assertEquals(5, plan.pageCount)
            assertEquals(PdfPlanPage.Source(0, 2), plan.entryAt(0).page)
            assertEquals(90, plan.entryAt(0).rotation)
            assertEquals(PdfPlanPage.Source(0, 0), plan.entryAt(1).page)
            assertEquals(PdfPlanPage.Blank(300, 400), plan.entryAt(2).page)
            assertEquals(PdfPlanPage.Source(1, 0), plan.entryAt(3).page)
            assertEquals(PdfPlanPage.Source(1, 1), plan.entryAt(4).page)

            val annotation = PdfAnnotationStroke(
                points = listOf(
                    StrokePoint(x = 60f, y = 200f, t = 0),
                    StrokePoint(x = 240f, y = 200f, t = 20),
                ),
                colorArgb = Color.BLACK,
                widthPoints = 12f,
            )
            outputFile.outputStream().use { output ->
                PdfPageWriter(listOf(source, merge), context).write(
                    output = output,
                    plan = plan,
                    annotations = mapOf(0 to listOf(annotation)),
                    renderWidthPx = 300,
                )
            }
        } finally {
            source.close()
            merge.close()
        }

        val bytes = outputFile.readBytes()
        assertTrue("Dışa aktarılan PDF boş olmamalı", bytes.isNotEmpty())
        verifyPageGeometry(outputFile)
        verifyRotationMarker(outputFile)
        verifyCroppedAnnotation(outputFile)
        verifyBlankPage(outputFile)
        verifyTextLayer(bytes)

        sourceFile.delete()
        mergeFile.delete()
    }

    private fun verifyPageGeometry(file: File) = withRenderer(file) { renderer ->
        assertEquals("Silinen sayfa ve eklemeler sonrası 5 sayfa bekleniyor", 5, renderer.pageCount)
        assertEquals("90° döndürülen sayfa 400x300 olmalı", listOf(400, 300), sizeOf(renderer, 0))
        assertEquals("Boş sayfa 300x400 olmalı", listOf(300, 400), sizeOf(renderer, 2))
        assertEquals("Kırpılan sayfa 150x320 olmalı", listOf(150, 320), sizeOf(renderer, 1))
        assertEquals("Birleştirilen ilk sayfa 200x300 olmalı", listOf(200, 300), sizeOf(renderer, 3))
        assertEquals("Birleştirilen ikinci sayfa 200x300 olmalı", listOf(200, 300), sizeOf(renderer, 4))
    }

    /** Kaynak üçüncü sayfanın görsel sol-üstündeki kırmızı işaret, 90° dönüşte sağ-üste gitmeli. */
    private fun verifyRotationMarker(file: File) = withRenderer(file) { renderer ->
        val bitmap = renderPage(renderer, 0, scale = 1f)
        try {
            val leftTop = bitmap.getPixel(20, 20)
            val rightTop = bitmap.getPixel(bitmap.width - 20, 20)
            val bottomLeft = bitmap.getPixel(20, bitmap.height - 20)
            assertTrue(
                "Döndürülen sayfanın sağ-üstünde kırmızı işaret olmalı: #${Integer.toHexString(rightTop)}",
                isRed(rightTop),
            )
            assertTrue(
                "Sol-üst boş kalmalı: #${Integer.toHexString(leftTop)}",
                isWhite(leftTop),
            )
            assertTrue(
                "Sol-alt boş kalmalı: #${Integer.toHexString(bottomLeft)}",
                isWhite(bottomLeft),
            )
        } finally {
            bitmap.recycle()
        }
    }

    /** Kırpılmış sayfada açıklama, kırpma penceresine taşınmış olarak görünmeli. */
    private fun verifyCroppedAnnotation(file: File) = withRenderer(file) { renderer ->
        assertEquals(150, renderer.openPage(1).use { it.width })
        val bitmap = renderPage(renderer, 1, scale = 2f)
        try {
            // Kırpma sol 0,1 (30 punto) / üst 0,1 (40 punto); açıklama kaynakta y=200 → 160 punto.
            val annotationBand = 320
            val dark = (0 until bitmap.width).count { x -> !isWhite(bitmap.getPixel(x, annotationBand)) }
            assertTrue(
                "Kırpılmış sayfada açıklama y=160 punto hizasında görünmeli; koyu piksel: $dark",
                dark >= 20,
            )
            // Metin (kaynakta y=330) ile açıklama (y=200) arasındaki bant boş olmalı.
            val empty = (0 until bitmap.width).count { x -> !isWhite(bitmap.getPixel(x, 220)) }
            assertEquals("Açıklama yanlış hizaya çizilmiş olabilir", 0, empty)
        } finally {
            bitmap.recycle()
        }
    }

    private fun verifyBlankPage(file: File) = withRenderer(file) { renderer ->
        val bitmap = renderPage(renderer, 2, scale = 1f)
        try {
            var nonWhite = 0
            for (x in 0 until bitmap.width) {
                for (y in 0 until bitmap.height) {
                    if (!isWhite(bitmap.getPixel(x, y))) nonWhite++
                }
            }
            assertEquals("Boş sayfa tamamen beyaz olmalı; beyaz olmayan piksel: $nonWhite", 0, nonWhite)
        } finally {
            bitmap.recycle()
        }
    }

    private fun verifyTextLayer(bytes: ByteArray) {
        val texts = PdfTextLayer.extractPageTexts(bytes, 5)
        assertEquals("Metin katmanı 5 sayfa döndürmeli", 5, texts.size)
        assertTrue("Döndürülen sayfa metni: ${texts[0]}", texts[0].contains("Sayfa 3"))
        assertTrue("Kırpılan sayfa metni: ${texts[1]}", texts[1].contains("Sayfa 1"))
        assertTrue("Boş sayfa metni boş olmalı: '${texts[2]}'", texts[2].isBlank())
        assertTrue("Birleştirilen ilk sayfa metni: ${texts[3]}", texts[3].contains("Ek 1"))
        assertTrue("Birleştirilen ikinci sayfa metni: ${texts[4]}", texts[4].contains("Ek 2"))

        val all = PdfTextLayer.extractAllText(bytes)
        assertFalse("Silinen sayfanın metni katmanda olmamalı: $all", all.contains("Sayfa 2"))
    }

    private fun isRed(pixel: Int): Boolean =
        Color.red(pixel) > 150 && Color.green(pixel) < 110 && Color.blue(pixel) < 110

    private fun isWhite(pixel: Int): Boolean =
        Color.red(pixel) > 200 && Color.green(pixel) > 200 && Color.blue(pixel) > 200

    private fun sizeOf(renderer: PdfRenderer, index: Int): List<Int> =
        renderer.openPage(index).use { listOf(it.width, it.height) }

    private fun renderPage(renderer: PdfRenderer, index: Int, scale: Float): Bitmap {
        val page = renderer.openPage(index)
        try {
            val bitmap = Bitmap.createBitmap(
                (page.width * scale).roundToInt(),
                (page.height * scale).roundToInt(),
                Bitmap.Config.ARGB_8888,
            )
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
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

    /** Metinli sayfalar üretir; [marker] açıksa son sayfanın görsel sol-üstüne kırmızı kare çizer. */
    private fun createTextPdf(
        file: File,
        lines: List<String>,
        marker: Boolean,
        width: Float = 300f,
        height: Float = 400f,
    ) {
        val document = PDDocument()
        try {
            lines.forEachIndexed { index, line ->
                val page = PDPage(PDRectangle(width, height))
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    if (marker && index == lines.lastIndex) {
                        stream.setNonStrokingColor(1f, 0f, 0f)
                        stream.addRect(0f, height - 60f, 60f, 60f)
                        stream.fill()
                    }
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(60f, height - 70f)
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
