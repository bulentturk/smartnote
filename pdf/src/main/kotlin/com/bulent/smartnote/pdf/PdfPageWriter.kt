package com.bulent.smartnote.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * [PdfPagePlan]'ı raster bir PDF'e yazar: her plan girdisi için kaynak sayfa (ya da boş sayfa)
 * çizilir, döndürme/kırpma uygulanır ve açıklamalar vektörel olarak eklenir. Kaynak belgelere
 * dokunulmaz; çıktı ayrı bir akışa yazılır.
 *
 * Bellek, sayfa sayısından bağımsız tutulur: sayfalar [chunkPages] kadarlık parçalar hâlinde ayrı
 * `PdfDocument`'lara çizilip geçici dosyalara yazılır, parçalara metin katmanı eklenir ve parçalar
 * `PDFMergerUtility` ile sırayla birleştirilir. Tek bir `PdfDocument` yalnızca plan parça boyundan
 * küçükse kullanılır; böylece küçük dışa aktarmalar fazladan geçici dosya ve birleştirme maliyeti
 * ödemez.
 *
 * [onProgress] her sayfa ve aşama geçişinde çağrılır; [isCancelled] `true` dönerse en geç bir
 * sayfa/aşama sınırında [PdfExportCancelled] fırlatılır ve çıktı akışına hiçbir şey yazılmaz.
 *
 * [sources] sırası planın belge indeksleriyle aynı olmalıdır: 0 açık PDF, sonrakiler birleştirilen
 * PDF'ler. Açıklamalar yalnızca açık PDF'in (belge 0) sayfalarına, kaynak sayfa indeksiyle çizilir.
 *
 * Raster sayfalar tek başına aranamaz; kaynak metni görünmez metin katmanı olarak yeniden eklenir.
 * Metin çıkarma başarısız olursa (şifreli/bozuk PDF ya da boyut sınırı) dışa aktarma yine tamamlanır.
 */
class PdfPageWriter(
    private val sources: List<PdfDocumentSource>,
    private val context: Context,
) {

    fun write(
        output: OutputStream,
        plan: PdfPagePlan,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int = PdfDocumentSource.DEFAULT_RENDER_WIDTH,
        chunkPages: Int = DEFAULT_CHUNK_PAGES,
        onProgress: (PdfExportProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ) {
        require(renderWidthPx > 0) { "Hedef genişlik pozitif olmalı" }
        require(plan.pageCount > 0) { "Dışa aktarılacak sayfa yok" }
        require(plan.documentCount <= sources.size) { "Plan için kaynak belge eksik" }
        require(chunkPages > 0) { "Parça sayfası pozitif olmalı" }

        checkCancelled(isCancelled)
        val texts = searchableTexts(plan)
        onProgress(PdfExportProgress(PdfExportPhase.RENDER, 0, plan.pageCount))

        if (chunkPages >= plan.pageCount) {
            writeSingleDocument(output, plan, annotations, renderWidthPx, texts, onProgress, isCancelled)
        } else {
            writeChunked(
                output = output,
                plan = plan,
                annotations = annotations,
                renderWidthPx = renderWidthPx,
                chunkPages = chunkPages,
                texts = texts,
                onProgress = onProgress,
                isCancelled = isCancelled,
            )
        }
    }

    /** Küçük planlar için doğrudan akışa yazan yol; geçici dosya oluşturmaz. */
    private fun writeSingleDocument(
        output: OutputStream,
        plan: PdfPagePlan,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int,
        texts: List<String>?,
        onProgress: (PdfExportProgress) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        val raster = ByteArrayOutputStream()
        writeRasterPdf(
            output = raster,
            plan = plan,
            annotations = annotations,
            renderWidthPx = renderWidthPx,
            fromIndex = 0,
            toIndex = plan.pageCount,
            onProgress = onProgress,
            isCancelled = isCancelled,
        )
        if (texts != null) {
            checkCancelled(isCancelled)
            onProgress(PdfExportProgress(PdfExportPhase.TEXT, plan.pageCount, plan.pageCount))
        }
        writeWithTextLayer(raster.toByteArray(), texts, output)
    }

    /**
     * Sayfaları parça parça geçici dosyalara yazar, metin katmanını parça başına ekler, sonra
     * birleştirir. Birleşik PDF hiçbir zaman byte dizisine alınmaz.
     */
    private fun writeChunked(
        output: OutputStream,
        plan: PdfPagePlan,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int,
        chunkPages: Int,
        texts: List<String>?,
        onProgress: (PdfExportProgress) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        val tempDir = context.cacheDir
        ensureTempSpace(tempDir, plan.pageCount)
        val ranges = chunkRanges(plan.pageCount, chunkPages)

        val chunks = mutableListOf<File>()
        try {
            ranges.forEach { range ->
                checkCancelled(isCancelled)
                val chunk = File.createTempFile("pdf-parca-", ".pdf", tempDir)
                chunks += chunk
                chunk.outputStream().use { chunkOutput ->
                    writeRasterPdf(
                        output = chunkOutput,
                        plan = plan,
                        annotations = annotations,
                        renderWidthPx = renderWidthPx,
                        fromIndex = range.first,
                        toIndex = range.last + 1,
                        onProgress = onProgress,
                        isCancelled = isCancelled,
                    )
                }
            }

            if (texts != null) onProgress(PdfExportProgress(PdfExportPhase.TEXT, 0, plan.pageCount))
            ranges.forEachIndexed { index, range ->
                checkCancelled(isCancelled)
                addTextLayerToChunk(chunks[index], texts?.subList(range.first, range.last + 1))
                onProgress(PdfExportProgress(PdfExportPhase.TEXT, range.last + 1, plan.pageCount))
            }

            checkCancelled(isCancelled)
            onProgress(PdfExportProgress(PdfExportPhase.MERGE, plan.pageCount, plan.pageCount))
            val merged = File.createTempFile("pdf-birlesik-", ".pdf", tempDir)
            try {
                mergeChunks(chunks, merged, tempDir)
                merged.inputStream().use { input -> input.copyTo(output) }
            } finally {
                merged.delete()
            }
        } finally {
            chunks.forEach { chunk -> chunk.delete() }
        }
    }

    /** Parça PDF'ine kendi sayfalarının görünmez metnini yazar; başarısızsa parça katmansız kalır. */
    private fun addTextLayerToChunk(chunk: File, texts: List<String>?) {
        if (texts == null || texts.none { it.isNotBlank() }) return
        runCatching {
            chunk.writeBytes(PdfTextLayer.addTextLayer(chunk.readBytes(), texts))
        }.onFailure { error ->
            android.util.Log.w("PdfPageWriter", "Parça metin katmanı eklenemedi", error)
        }
    }

    /** Parça PDF'lerini sırayla [destination] dosyasına birleştirir; sayfa sırası korunur. */
    private fun mergeChunks(chunks: List<File>, destination: File, tempDir: File) {
        val merger = PDFMergerUtility()
        chunks.forEach { chunk -> merger.addSource(chunk) }
        merger.destinationFileName = destination.absolutePath
        val memory = MemoryUsageSetting.setupMixed(MERGE_MAIN_MEMORY_BYTES).apply {
            setTempDir(tempDir)
        }
        merger.mergeDocuments(memory)
    }

    /** Parçalı yazma için geçici alanın yeteceğini kaba bir tahminle kontrol eder. */
    private fun ensureTempSpace(dir: File, pageCount: Int) {
        val estimated = pageCount * ESTIMATED_PAGE_BYTES + TEMP_HEADROOM_BYTES
        val available = dir.usableSpace
        if (available in 1 until estimated) {
            throw IOException(
                "Geçici alan yetersiz: ${available / 1024} KB, tahmini ${estimated / 1024} KB",
            )
        }
    }

    /** [fromIndex, toIndex) aralığını tek bir `PdfDocument`'a çizip [output] akışına yazar. */
    private fun writeRasterPdf(
        output: OutputStream,
        plan: PdfPagePlan,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int,
        fromIndex: Int,
        toIndex: Int,
        onProgress: (PdfExportProgress) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        val document = PdfDocument()
        try {
            for (index in fromIndex until toIndex) {
                checkCancelled(isCancelled)
                val entry = plan.entryAt(index)
                val pageNumber = index - fromIndex + 1
                when (val page = entry.page) {
                    is PdfPlanPage.Source -> writeSourcePage(
                        document = document,
                        entry = entry,
                        page = page,
                        pageNumber = pageNumber,
                        annotations = annotations,
                        renderWidthPx = renderWidthPx,
                    )

                    is PdfPlanPage.Blank -> {
                        val info = PdfDocument.PageInfo.Builder(
                            page.widthPoints,
                            page.heightPoints,
                            pageNumber,
                        ).create()
                        val rendered = document.startPage(info)
                        try {
                            rendered.canvas.drawColor(Color.WHITE)
                        } finally {
                            document.finishPage(rendered)
                        }
                    }
                }
                onProgress(PdfExportProgress(PdfExportPhase.RENDER, index + 1, plan.pageCount))
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun writeSourcePage(
        document: PdfDocument,
        entry: PdfPlanEntry,
        page: PdfPlanPage.Source,
        pageNumber: Int,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int,
    ) {
        val source = sources[page.document]
        val pageSize = source.pageSize(page.pageIndex)
        val width = pageSize.widthPoints.toFloat()
        val height = pageSize.heightPoints.toFloat()
        val matrix = rotationMatrix(entry.rotation, pageSize)
        // Kırpma alanı kaynak (döndürülmemiş) sayfa puntosundadır; döndürme uygulanınca görünen
        // yerleşimi elde etmek için köşeleri döndürüp sınırlayıcı dikdörtgeni alıyoruz.
        val crop = RectF(
            entry.crop.left * width,
            entry.crop.top * height,
            entry.crop.right * width,
            entry.crop.bottom * height,
        )
        val mapped = RectF(crop).also(matrix::mapRect)
        val outputWidth = mapped.width().roundToInt().coerceAtLeast(1)
        val outputHeight = mapped.height().roundToInt().coerceAtLeast(1)

        // Kırpılan görünür alan [renderWidthPx] genişliğinde olacak şekilde kaynak çözünürlüğü
        // seçilir; tam sayfa render edilip kırpılan kısmı kullanılır.
        val scale = renderWidthPx / mapped.width().coerceAtLeast(1f)
        val bitmapWidth = (width * scale).roundToInt().coerceIn(MIN_RENDER_WIDTH, MAX_RENDER_WIDTH)

        val bitmap = source.render(page.pageIndex, bitmapWidth)
        try {
            val info = PdfDocument.PageInfo.Builder(outputWidth, outputHeight, pageNumber).create()
            val rendered = document.startPage(info)
            try {
                val canvas = rendered.canvas
                canvas.drawColor(Color.WHITE)
                canvas.save()
                canvas.concat(matrix)
                canvas.translate(-mapped.left, -mapped.top)
                canvas.drawBitmap(bitmap, null, RectF(0f, 0f, width, height), FILTER_PAINT)
                if (page.document == 0) {
                    annotations[page.pageIndex].orEmpty().forEach { stroke ->
                        PdfInkPainter.draw(canvas, stroke)
                    }
                }
                canvas.restore()
            } finally {
                document.finishPage(rendered)
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** Aranabilir metin katmanını raster PDF'e ekleyip [output] akışına yazar. */
    private fun writeWithTextLayer(
        raster: ByteArray,
        texts: List<String>?,
        output: OutputStream,
    ) {
        if (texts == null) {
            output.write(raster)
            return
        }
        val searchable = runCatching {
            PdfTextLayer.addTextLayer(raster, texts)
        }.getOrElse { error ->
            android.util.Log.w("PdfPageWriter", "Aranabilir metin katmanı eklenemedi", error)
            raster
        }
        output.write(searchable)
    }

    /** Plan sırasına göre aranabilir metin; hiçbir belgeden metin alınamazsa `null`. */
    private fun searchableTexts(plan: PdfPagePlan): List<String>? {
        val initialized = runCatching { PdfTextLayer.init(context) }.isSuccess
        if (!initialized) return null
        val perDocument = HashMap<Int, List<String>>()
        for (document in 0 until plan.documentCount) {
            val pageCount = plan.documentPageCounts[document]
            if (pageCount == 0) continue
            val source = sources.getOrNull(document) ?: continue
            val bytes = source.readBytes() ?: continue
            val texts = runCatching {
                PdfTextLayer.extractPageTexts(bytes, pageCount)
            }.getOrNull() ?: continue
            perDocument[document] = texts
        }
        if (perDocument.isEmpty()) return null
        val texts = plan.entries.map { entry ->
            when (val page = entry.page) {
                is PdfPlanPage.Source -> perDocument[page.document]?.getOrNull(page.pageIndex).orEmpty()
                is PdfPlanPage.Blank -> ""
            }
        }
        return if (texts.none { it.isNotBlank() }) null else texts
    }

    /** Döndürülmemiş sayfa puntosunu görünen (döndürülmüş) yöne taşıyan matris. */
    private fun rotationMatrix(rotation: Int, pageSize: PdfPageSize): Matrix {
        val width = pageSize.widthPoints.toFloat()
        val height = pageSize.heightPoints.toFloat()
        return Matrix().apply {
            when (rotation) {
                0 -> Unit
                90 -> {
                    setRotate(90f)
                    postTranslate(height, 0f)
                }

                180 -> {
                    setRotate(180f)
                    postTranslate(width, height)
                }

                270 -> {
                    setRotate(270f)
                    postTranslate(0f, width)
                }

                else -> error("Döndürme 90°'nin katı olmalı: $rotation")
            }
        }
    }

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) throw PdfExportCancelled()
    }

    companion object {
        /** Bir `PdfDocument`'a çizilen en çok sayfa; bellek tavanını belirler. */
        const val DEFAULT_CHUNK_PAGES = 8

        /** Birleştirmede ana bellekte tutulacak üst sınır; aşan akışlar geçici dosyaya taşar. */
        private const val MERGE_MAIN_MEMORY_BYTES = 64L * 1024 * 1024

        /** Geçici alan tahmininde sayfa başına ayrılan pay (bayt). */
        private const val ESTIMATED_PAGE_BYTES = 160L * 1024

        /** Geçici alan tahminine eklenen güvenlik payı (bayt). */
        private const val TEMP_HEADROOM_BYTES = 2L * 1024 * 1024

        /** Kırpma/ölçek için en küçük kaynak render genişliği (piksel). */
        private const val MIN_RENDER_WIDTH = 64

        /** Bellek taşmasını önlemek için kaynak render genişliği üst sınırı (piksel). */
        private const val MAX_RENDER_WIDTH = 2400

        val FILTER_PAINT = Paint(Paint.FILTER_BITMAP_FLAG)
    }
}

/**
 * [pageCount] sayfayı [chunkPages] kadarlık, artan ve sayfaları tam bir kez kapsayan aralıklara
 * böler. Son parça kısa olabilir.
 */
internal fun chunkRanges(pageCount: Int, chunkPages: Int): List<IntRange> {
    require(pageCount > 0) { "Parçalanacak sayfa yok: $pageCount" }
    require(chunkPages > 0) { "Parça sayfası pozitif olmalı: $chunkPages" }
    return (0 until pageCount step chunkPages).map { start ->
        start until minOf(start + chunkPages, pageCount)
    }
}
