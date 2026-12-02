package com.bulent.smartnote.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.Closeable

/**
 * Açık bir PDF belgesi. `PdfRenderer` tek iş parçacığında kullanılmalıdır; bütün erişimler
 * [lock] ile sıraya alınır (düzenleyici, dışa aktarma ve sayfa geçişi aynı anda isteyebilir).
 *
 * [open] çağrısı dosya tanıtıcısının sahipliğini alır; [close] hem renderer'ı hem tanıtıcıyı kapatır.
 */
class PdfDocumentSource private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) : Closeable {

    private val lock = Any()
    private val pageSizes: List<PdfPageSize>

    val pageCount: Int = renderer.pageCount

    init {
        require(pageCount > 0) { "PDF hiç sayfa içermiyor" }
        pageSizes = (0 until pageCount).map { index ->
            val page = renderer.openPage(index)
            try {
                PdfPageSize(widthPoints = page.width, heightPoints = page.height)
            } finally {
                page.close()
            }
        }
    }

    fun pageSize(index: Int): PdfPageSize {
        require(index in pageSizes.indices) { "Sayfa aralık dışında: $index" }
        return pageSizes[index]
    }

    /**
     * Sayfayı [targetWidthPx] genişliğinde beyaz zeminli bir bitmap'e çizer. Yükseklik en-boy
     * oranından hesaplanır. Çağıran taraf bitmap'i geri dönüştürmekle yükümlüdür.
     */
    fun render(index: Int, targetWidthPx: Int = DEFAULT_RENDER_WIDTH): Bitmap {
        require(index in 0 until pageCount) { "Sayfa aralık dışında: $index" }
        require(targetWidthPx > 0) { "Hedef genişlik pozitif olmalı" }
        synchronized(lock) {
            val page = renderer.openPage(index)
            try {
                val height = (targetWidthPx * page.height.toFloat() / page.width.toFloat())
                    .toInt()
                    .coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(targetWidthPx, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return bitmap
            } finally {
                page.close()
            }
        }
    }

    override fun close() {
        synchronized(lock) {
            renderer.close()
            descriptor.close()
        }
    }

    companion object {
        const val DEFAULT_RENDER_WIDTH: Int = 1600

        fun open(context: Context, uri: Uri): PdfDocumentSource {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("PDF açılamadı: $uri")
            return open(descriptor)
        }

        fun open(descriptor: ParcelFileDescriptor): PdfDocumentSource {
            val renderer = try {
                PdfRenderer(descriptor)
            } catch (error: Exception) {
                descriptor.close()
                throw error
            }
            return try {
                PdfDocumentSource(descriptor, renderer)
            } catch (error: Exception) {
                renderer.close()
                descriptor.close()
                throw error
            }
        }
    }
}
