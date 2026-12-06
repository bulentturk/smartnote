package com.bulent.smartnote

import android.app.ActivityManager
import android.graphics.pdf.PdfRenderer
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 100+ sayfalık bir PDF'te sayfa yönetimi dışa aktarımının süresini ve belleğini ölçer
 * (ADR-0004 doğrulama adımı 4). Ölçüm üretim varsayılanlarıyla yapılır: `PdfPageWriter`
 * 1600 px render genişliği ve aranabilir metin katmanı açık.
 *
 * Eşik iddiası yoktur; süre cihaza ve önbelleğe göre değişir. Sonuçlar `PdfScale` etiketiyle
 * logcat'e ve `cacheDir/olcum-120-sayfa.txt` dosyasına yazılır. Doğruluk ayrıca sınanır:
 * çıktı 120 sayfa olmalı ve ilk/son sayfanın metin katmanı okunabilmeli.
 */
@RunWith(AndroidJUnit4::class)
class PdfPageScaleTest {

    @Before
    fun initPdfBox() {
        PdfTextLayer.init(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @Test
    fun yuzYirmiSayfaDisaAktarimOlculur() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sourceFile = File(context.cacheDir, "olcum-kaynak-120.pdf").apply { delete() }
        val outputFile = File(context.cacheDir, "olcum-cikti-120.pdf").apply { delete() }

        val buildStart = SystemClock.elapsedRealtime()
        createPdf(sourceFile, PAGE_COUNT)
        val buildMs = SystemClock.elapsedRealtime() - buildStart

        val sourceBytes = sourceFile.length()
        val openStart = SystemClock.elapsedRealtime()
        val source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        val openMs = SystemClock.elapsedRealtime() - openStart

        val report = try {
            assertEquals("Kaynak $PAGE_COUNT sayfa olmalı", PAGE_COUNT, source.pageCount)
            // Kimlik planı + döndürme/kırpma: sayfa sayısı 120 kalır, dönüşümlerin maliyeti ölçülür.
            var scaled = PdfPagePlan.of(source.pageCount)
            repeat(10) { index -> scaled = scaled.rotate(index, clockwise = true) }
            scaled = scaled.crop(10, PdfCrop(left = 0.1f, top = 0.1f, right = 0.9f, bottom = 0.9f))

            System.gc()
            Thread.sleep(300)
            val baseline = memorySnapshot()

            val sampler = MemorySampler().apply { start() }
            val exportStart = SystemClock.elapsedRealtime()
            outputFile.outputStream().use { output ->
                PdfPageWriter(listOf(source), context).write(
                    output = output,
                    plan = scaled,
                    annotations = emptyMap(),
                )
            }
            val exportMs = SystemClock.elapsedRealtime() - exportStart
            sampler.stopSampling()

            val runtime = Runtime.getRuntime()
            val memoryClassMb = context.getSystemService(ActivityManager::class.java).memoryClass
            val outputBytes = outputFile.length()
            val summary = buildString {
                appendLine("ADR-0004 sayfa yönetimi ölçümü (SM-X920)")
                appendLine("sayfa: $PAGE_COUNT")
                appendLine("kaynak: ${sourceBytes / 1024} KB, üretim ${buildMs} ms")
                appendLine("açılış (sayfa boyutları dahil): ${openMs} ms")
                appendLine(
                    "dışa aktarma: ${exportMs} ms, sayfa başına " +
                        "${String.format(Locale.ROOT, "%.0f", exportMs.toDouble() / PAGE_COUNT)} ms",
                )
                appendLine("çıktı: ${outputBytes / 1024} KB")
                appendLine(
                    "PSS: taban ${baseline.pssKb / 1024} MB, tepe ${sampler.peakPssKb / 1024} MB, " +
                        "fark ${(sampler.peakPssKb - baseline.pssKb) / 1024} MB",
                )
                appendLine(
                    "Java yığını: taban ${baseline.javaKb / 1024} MB, tepe " +
                        "${sampler.peakJavaKb / 1024} MB, sınır ${runtime.maxMemory() / 1024 / 1024} MB " +
                        "(memoryClass $memoryClassMb MB)",
                )
                appendLine(
                    "native heap: taban ${baseline.nativeKb / 1024} MB, tepe " +
                        "${sampler.peakNativeKb / 1024} MB",
                )
            }
            Log.i(TAG, summary.trimEnd())
            File(context.cacheDir, "olcum-120-sayfa.txt").writeText(summary)
            summary
        } finally {
            source.close()
        }

        assertTrue("Ölçüm özeti üretilmeli", report.isNotBlank())
        verifyOutput(outputFile)
        System.gc()

        sourceFile.delete()
    }

    private fun verifyOutput(file: File) {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(descriptor)
        try {
            assertEquals("Çıktı $PAGE_COUNT sayfa olmalı", PAGE_COUNT, renderer.pageCount)
        } finally {
            renderer.close()
            descriptor.close()
        }
        val bytes = file.readBytes()
        PDDocument.load(bytes).use { document ->
            val first = PDFTextStripper().apply {
                startPage = 1
                endPage = 1
            }.getText(document).trim()
            val last = PDFTextStripper().apply {
                startPage = PAGE_COUNT
                endPage = PAGE_COUNT
            }.getText(document).trim()
            assertTrue("İlk sayfanın metin katmanı okunmalı: '$first'", first.contains("Sayfa 001"))
            assertTrue(
                "Son sayfanın metin katmanı okunmalı: '$last'",
                last.contains("Sayfa ${PAGE_COUNT.toString().padStart(3, '0')}"),
            )
        }
    }

    private fun memorySnapshot(): Snapshot {
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        val runtime = Runtime.getRuntime()
        return Snapshot(
            pssKb = info.totalPss,
            javaKb = ((runtime.totalMemory() - runtime.freeMemory()) / 1024).toInt(),
            nativeKb = (Debug.getNativeHeapAllocatedSize() / 1024).toInt(),
        )
    }

    private data class Snapshot(val pssKb: Int, val javaKb: Int, val nativeKb: Int)

    /** Dışa aktarma sırasında PSS, Java yığını ve native heap tepe değerlerini örnekler. */
    private class MemorySampler : Thread("PdfScaleSampler") {

        @Volatile
        private var running = true

        @Volatile
        var peakPssKb: Int = 0
            private set

        @Volatile
        var peakJavaKb: Int = 0
            private set

        @Volatile
        var peakNativeKb: Int = 0
            private set

        override fun run() {
            val info = Debug.MemoryInfo()
            val runtime = Runtime.getRuntime()
            while (running) {
                Debug.getMemoryInfo(info)
                peakPssKb = maxOf(peakPssKb, info.totalPss)
                peakJavaKb = maxOf(
                    peakJavaKb,
                    ((runtime.totalMemory() - runtime.freeMemory()) / 1024).toInt(),
                )
                peakNativeKb = maxOf(peakNativeKb, (Debug.getNativeHeapAllocatedSize() / 1024).toInt())
                try {
                    sleep(SAMPLE_INTERVAL_MS)
                } catch (interrupted: InterruptedException) {
                    break
                }
            }
        }

        fun stopSampling() {
            running = false
            interrupt()
            join(1_000)
        }
    }

    /** A4 sayfalar: mavi başlık şeridi, sayfa numarası ve gövde metni (ürün benzeri içerik). */
    private fun createPdf(file: File, pageCount: Int) {
        val document = PDDocument()
        try {
            for (index in 0 until pageCount) {
                val page = PDPage(PDRectangle.A4)
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.setNonStrokingColor(0.13f, 0.29f, 0.55f)
                    stream.addRect(40f, 780f, 515f, 28f)
                    stream.fill()
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA_BOLD, 16f)
                    stream.newLineAtOffset(52f, 750f)
                    stream.showText("Sayfa ${(index + 1).toString().padStart(3, '0')}")
                    stream.newLineAtOffset(0f, -28f)
                    stream.setFont(PDType1Font.HELVETICA, 11f)
                    repeat(14) { line ->
                        stream.showText("Olcum satiri ${line + 1}: sayfa yonetimi performans denemesi.")
                        stream.newLineAtOffset(0f, -16f)
                    }
                    stream.endText()
                }
            }
            document.save(file)
        } finally {
            document.close()
        }
    }

    private companion object {
        const val TAG = "PdfScale"
        const val PAGE_COUNT = 120
        const val SAMPLE_INTERVAL_MS = 20L
    }
}
