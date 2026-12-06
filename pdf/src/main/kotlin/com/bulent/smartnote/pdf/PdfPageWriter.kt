package com.bulent.smartnote.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * [PdfPagePlan]'ı raster bir PDF'e yazar: her plan girdisi için kaynak sayfa (ya da boş sayfa)
 * çizilir, döndürme/kırpma uygulanır ve açıklamalar vektörel olarak eklenir. Kaynak belgelere
 * dokunulmaz; çıktı ayrı bir akışa yazılır.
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
    ) {
        require(renderWidthPx > 0) { "Hedef genişlik pozitif olmalı" }
        require(plan.pageCount > 0) { "Dışa aktarılacak sayfa yok" }
        require(plan.documentCount <= sources.size) { "Plan için kaynak belge eksik" }

        val raster = ByteArrayOutputStream()
        writeRasterPdf(raster, plan, annotations, renderWidthPx)

        val texts = searchableTexts(plan)
        if (texts == null) {
            output.write(raster.toByteArray())
            return
        }
        val searchable = runCatching {
            PdfTextLayer.addTextLayer(raster.toByteArray(), texts)
        }.getOrElse { error ->
            android.util.Log.w("PdfPageWriter", "Aranabilir metin katmanı eklenemedi", error)
            raster.toByteArray()
        }
        output.write(searchable)
    }

    private fun writeRasterPdf(
        output: OutputStream,
        plan: PdfPagePlan,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int,
    ) {
        val document = PdfDocument()
        try {
            plan.entries.forEachIndexed { outputIndex, entry ->
                val pageNumber = outputIndex + 1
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

    private companion object {
        /** Kırpma/ölçek için en küçük kaynak render genişliği (piksel). */
        const val MIN_RENDER_WIDTH = 64

        /** Bellek taşmasını önlemek için kaynak render genişliği üst sınırı (piksel). */
        const val MAX_RENDER_WIDTH = 2400

        val FILTER_PAINT = Paint(Paint.FILTER_BITMAP_FLAG)
    }
}
