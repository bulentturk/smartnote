package com.bulent.smartnote.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Sayfaları beyaz zeminli raster olarak yeni bir PDF'e yazar ve el yazısı açıklamalarını **vektörel**
 * çizgiler olarak üzerine ekler. Açıklama noktaları sayfa puntosunda olduğu için PDF tuvaline
 * doğrudan çizilir; böylece yakınlaştırmada keskin kalır.
 *
 * Raster sayfalar tek başına aranamaz; bu yüzden kaynak PDF'in metni sayfa sayfa çıkarılıp her
 * sayfaya **görünmez metin katmanı** olarak yazılır. Metin çıkarma başarısız olursa (şifreli ya da
 * bozuk PDF) dışa aktarma yine tamamlanır, yalnızca aranabilir katman eklenmez.
 *
 * [context] yalnızca PDFBox kaynaklarını (glyph listesi) başlatmak için kullanılır; başlatma
 * burada yapıldığı için çağıranların ayrıca hazırlık yapması gerekmez.
 */
class PdfExporter(
    private val source: PdfDocumentSource,
    private val context: Context,
) {

    fun export(
        output: OutputStream,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int = PdfDocumentSource.DEFAULT_RENDER_WIDTH,
    ) {
        val raster = ByteArrayOutputStream()
        writeRasterPdf(raster, annotations, renderWidthPx)
        val sourceBytes = source.bytes
        val searchable = if (sourceBytes == null) {
            raster.toByteArray()
        } else {
            runCatching {
                PdfTextLayer.init(context)
                val texts = PdfTextLayer.extractPageTexts(sourceBytes, source.pageCount)
                PdfTextLayer.addTextLayer(raster.toByteArray(), texts)
            }.getOrElse { error ->
                android.util.Log.w("PdfExporter", "Aranabilir metin katmanı eklenemedi", error)
                raster.toByteArray()
            }
        }
        output.write(searchable)
    }

    private fun writeRasterPdf(
        output: OutputStream,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int,
    ) {
        val document = PdfDocument()
        try {
            for (index in 0 until source.pageCount) {
                val pageSize = source.pageSize(index)
                val bitmap = source.render(index, renderWidthPx)
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(
                        pageSize.widthPoints,
                        pageSize.heightPoints,
                        index + 1,
                    ).create()
                    val page = document.startPage(pageInfo)
                    try {
                        val canvas = page.canvas
                        canvas.drawBitmap(
                            bitmap,
                            null,
                            RectF(
                                0f,
                                0f,
                                pageSize.widthPoints.toFloat(),
                                pageSize.heightPoints.toFloat(),
                            ),
                            Paint(Paint.FILTER_BITMAP_FLAG),
                        )
                        annotations[index].orEmpty().forEach { stroke ->
                            drawAnnotation(canvas, stroke)
                        }
                    } finally {
                        document.finishPage(page)
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun drawAnnotation(canvas: Canvas, stroke: PdfAnnotationStroke) {
        if (stroke.points.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb
            alpha = (stroke.opacity.coerceIn(0f, 1f) * 255f).toInt()
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = stroke.widthPoints
        }
        val points = stroke.points
        if (points.size == 1) {
            canvas.drawCircle(points[0].x, points[0].y, stroke.widthPoints / 2f, paint)
            return
        }
        for (i in 1 until points.size) {
            canvas.drawLine(points[i - 1].x, points[i - 1].y, points[i].x, points[i].y, paint)
        }
    }
}
