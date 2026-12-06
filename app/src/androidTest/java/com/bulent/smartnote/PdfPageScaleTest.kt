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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sayfa yönetimi dışa aktarımının süresini ve belleğini ölçer (ADR-0004 doğrulama adımı 4 ve
 * docs/PDF-BELLEK-PLAN.md Adım 0). Ölçüm üretim varsayılanlarıyla yapılır: `PdfPageWriter`
 * 1600 px render genişliği ve aranabilir metin katmanı açık.
 *
 * Parametreler instrumentation argümanıyla verilir:
 * `-e pageCount 120 -e renderWidthPx 1600 -e chunkPages 8 -e runs 3`
 * (varsayılanlar 120 / üretim genişliği / `PdfPageWriter.DEFAULT_CHUNK_PAGES` / 3).
 * Her koşu ayrı ölçülür; rapor koşuları ve medyanı içerir. Eşik iddiası yoktur; süre cihaza ve
 * önbelleğe göre değişir. Sonuçlar `PdfScale` etiketiyle logcat'e ve
 * `cacheDir/olcum-<sayfa>-sayfa.txt` dosyasına yazılır. Doğruluk ayrıca sınanır: çıktı istenen
 * sayfa sayısında olmalı ve ilk/son sayfanın metin katmanı okunabilmeli.
 */
@RunWith(AndroidJUnit4::class)
class PdfPageScaleTest {

    @Before
    fun initPdfBox() {
        PdfTextLayer.init(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @Test
    fun sayfalarDisaAktarimOlculur() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pageCount = argInt(ARG_PAGE_COUNT, DEFAULT_PAGE_COUNT)
        val renderWidthPx = argInt(ARG_RENDER_WIDTH, PdfDocumentSource.DEFAULT_RENDER_WIDTH)
        val chunkPages = argInt(ARG_CHUNK_PAGES, PdfPageWriter.DEFAULT_CHUNK_PAGES)
        val runs = argInt(ARG_RUNS, DEFAULT_RUNS)

        val sourceFile = File(context.cacheDir, "olcum-kaynak-$pageCount.pdf").apply { delete() }
        val outputFile = File(context.cacheDir, "olcum-cikti-$pageCount.pdf").apply { delete() }

        val buildStart = SystemClock.elapsedRealtime()
        createPdf(sourceFile, pageCount)
        val buildMs = SystemClock.elapsedRealtime() - buildStart
        val sourceBytes = sourceFile.length()

        val openStart = SystemClock.elapsedRealtime()
        val source = PdfDocumentSource.open(
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY),
        )
        val openMs = SystemClock.elapsedRealtime() - openStart

        val measurements = try {
            assertEquals("Kaynak $pageCount sayfa olmalı", pageCount, source.pageCount)
            // Kimlik planı + döndürme/kırpma: sayfa sayısı korunur, dönüşümlerin maliyeti ölçülür.
            var scaled = PdfPagePlan.of(source.pageCount)
            repeat(10) { index -> scaled = scaled.rotate(index, clockwise = true) }
            scaled = scaled.crop(10, PdfCrop(left = 0.1f, top = 0.1f, right = 0.9f, bottom = 0.9f))

            (1..runs).map { run ->
                measureExport(
                    context = context,
                    source = source,
                    plan = scaled,
                    outputFile = outputFile,
                    pageCount = pageCount,
                    renderWidthPx = renderWidthPx,
                    chunkPages = chunkPages,
                    run = run,
                )
            }
        } finally {
            source.close()
        }

        val report = summary(
            pageCount = pageCount,
            renderWidthPx = renderWidthPx,
            chunkPages = chunkPages,
            sourceBytes = sourceBytes,
            buildMs = buildMs,
            openMs = openMs,
            measurements = measurements,
        )
        Log.i(TAG, report.trimEnd())
        File(context.cacheDir, reportFileName(pageCount, chunkPages)).writeText(report)

        assertTrue("Ölçüm özeti üretilmeli", report.isNotBlank())
        assertEquals("Bütün koşular tamamlanmalı", runs, measurements.size)
        verifyOutput(outputFile, pageCount)
        System.gc()

        sourceFile.delete()
    }

    /** Tek bir dışa aktarmayı süre ve bellek örnekleyicisiyle ölçer. */
    private fun measureExport(
        context: android.content.Context,
        source: PdfDocumentSource,
        plan: PdfPagePlan,
        outputFile: File,
        pageCount: Int,
        renderWidthPx: Int,
        chunkPages: Int,
        run: Int,
    ): Measurement {
        System.gc()
        Thread.sleep(PAUSE_MS)
        val baseline = memorySnapshot()

        val sampler = MemorySampler().apply { start() }
        val exportStart = SystemClock.elapsedRealtime()
        try {
            outputFile.outputStream().use { output ->
                PdfPageWriter(listOf(source), context).write(
                    output = output,
                    plan = plan,
                    annotations = emptyMap(),
                    renderWidthPx = renderWidthPx,
                    chunkPages = chunkPages,
                )
            }
        } finally {
            sampler.stopSampling()
        }
        val exportMs = SystemClock.elapsedRealtime() - exportStart

        val runtime = Runtime.getRuntime()
        return Measurement(
            run = run,
            exportMs = exportMs,
            outputBytes = outputFile.length(),
            basePssKb = baseline.pssKb,
            peakPssKb = sampler.peakPssKb,
            peakJavaKb = sampler.peakJavaKb,
            peakNativeKb = sampler.peakNativeKb,
            javaLimitMb = (runtime.maxMemory() / 1024 / 1024).toInt(),
            memoryClassMb = context.getSystemService(ActivityManager::class.java).memoryClass,
            pageCount = pageCount,
        )
    }

    private fun summary(
        pageCount: Int,
        renderWidthPx: Int,
        chunkPages: Int,
        sourceBytes: Long,
        buildMs: Long,
        openMs: Long,
        measurements: List<Measurement>,
    ): String = buildString {
        appendLine("Adım 0 taban ölçümü (SM-X920)")
        appendLine(
            "sayfa: $pageCount, render genişliği: $renderWidthPx px, " +
                "parça: $chunkPages sayfa, koşu: ${measurements.size}",
        )
        appendLine("kaynak: ${sourceBytes / 1024} KB, üretim $buildMs ms")
        appendLine("açılış (sayfa boyutları dahil): $openMs ms")
        measurements.forEach { run ->
            appendLine(
                "koşu ${run.run}: dışa aktarma ${run.exportMs} ms " +
                    "(${run.msPerPage} ms/sayfa), çıktı ${run.outputBytes / 1024} KB, " +
                    "PSS ${run.basePssKb / 1024}→${run.peakPssKb / 1024} MB " +
                    "(fark ${run.pssDeltaKb / 1024} MB), Java tepe ${run.peakJavaKb / 1024}/" +
                    "${run.javaLimitMb} MB (memoryClass ${run.memoryClassMb} MB), " +
                    "native tepe ${run.peakNativeKb / 1024} MB",
            )
        }
        appendLine(
            "medyan: dışa aktarma ${median(measurements.map { it.exportMs })} ms " +
                "(${median(measurements.map { it.msPerPage.toLong() })} ms/sayfa), " +
                "PSS farkı ${median(measurements.map { it.pssDeltaKb.toLong() }) / 1024} MB, " +
                "native tepe ${median(measurements.map { it.peakNativeKb.toLong() }) / 1024} MB",
        )
    }

    private fun verifyOutput(file: File, pageCount: Int) {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(descriptor)
        try {
            assertEquals("Çıktı $pageCount sayfa olmalı", pageCount, renderer.pageCount)
        } finally {
            renderer.close()
            descriptor.close()
        }
        PDDocument.load(file).use { document ->
            val first = PDFTextStripper().apply {
                startPage = 1
                endPage = 1
            }.getText(document).trim()
            val last = PDFTextStripper().apply {
                startPage = pageCount
                endPage = pageCount
            }.getText(document).trim()
            assertTrue("İlk sayfanın metin katmanı okunmalı: '$first'", first.contains("Sayfa 001"))
            assertTrue(
                "Son sayfanın metin katmanı okunmalı: '$last'",
                last.contains("Sayfa ${pageCount.toString().padStart(3, '0')}"),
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

    private fun argInt(name: String, default: Int): Int =
        InstrumentationRegistry.getArguments()
            .getString(name)
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
            ?: default

    private fun median(values: List<Long>): Long = values.sorted()[values.size / 2]

    /** Varsayılan parça boyunda dosya adı planla uyumlu kalır; diğerlerinde parça eklenir. */
    private fun reportFileName(pageCount: Int, chunkPages: Int): String =
        if (chunkPages == PdfPageWriter.DEFAULT_CHUNK_PAGES) {
            "olcum-$pageCount-sayfa.txt"
        } else {
            "olcum-$pageCount-sayfa-parca-$chunkPages.txt"
        }

    private data class Measurement(
        val run: Int,
        val exportMs: Long,
        val outputBytes: Long,
        val basePssKb: Int,
        val peakPssKb: Int,
        val peakJavaKb: Int,
        val peakNativeKb: Int,
        val javaLimitMb: Int,
        val memoryClassMb: Int,
        val pageCount: Int,
    ) {
        val msPerPage: Long get() = (exportMs.toDouble() / pageCount).toLong()
        val pssDeltaKb: Int get() = peakPssKb - basePssKb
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
        const val DEFAULT_PAGE_COUNT = 120
        const val DEFAULT_RUNS = 3
        const val SAMPLE_INTERVAL_MS = 20L
        const val PAUSE_MS = 300L
        const val ARG_PAGE_COUNT = "pageCount"
        const val ARG_RENDER_WIDTH = "renderWidthPx"
        const val ARG_CHUNK_PAGES = "chunkPages"
        const val ARG_RUNS = "runs"
    }
}
