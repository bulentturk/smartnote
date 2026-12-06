package com.bulent.smartnote.pdf

import android.content.Context
import java.io.OutputStream

/**
 * Açık bir PDF'in seçilen sayfalarını açıklamalarla birlikte yeni bir raster PDF'e yazar.
 * Sayfa seçimi [PdfPagePlan] üzerinden yapılır; yazma işi [PdfPageWriter] içindedir.
 *
 * [pages] verilirse yalnızca o kaynak sayfalar (verilen sırayla) yazılır; `null` bütün sayfaları
 * aktarır. Sayfa düzenleme (silme, sıralama, döndürme, kırpma) gerektiğinde doğrudan
 * [PdfPageWriter] kullanılmalıdır.
 */
class PdfExporter(
    private val source: PdfDocumentSource,
    private val context: Context,
) {

    fun export(
        output: OutputStream,
        annotations: Map<Int, List<PdfAnnotationStroke>>,
        renderWidthPx: Int = PdfDocumentSource.DEFAULT_RENDER_WIDTH,
        pages: List<Int>? = null,
    ) {
        val selected = selectedPages(pages)
        PdfPageWriter(sources = listOf(source), context = context).write(
            output = output,
            plan = PdfPagePlan.of(source.pageCount).selecting(selected),
            annotations = annotations,
            renderWidthPx = renderWidthPx,
        )
    }

    /** `null` bütün sayfalar; aksi halde doğrulanmış, tekrarsız kaynak sayfa indeksleri. */
    private fun selectedPages(pages: List<Int>?): List<Int> {
        if (pages == null) return (0 until source.pageCount).toList()
        val selected = pages.distinct()
        require(selected.isNotEmpty()) { "Dışa aktarılacak sayfa seçilmedi" }
        selected.forEach { index ->
            require(index in 0 until source.pageCount) { "Sayfa aralık dışında: $index" }
        }
        return selected
    }
}
