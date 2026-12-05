package com.bulent.smartnote.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import java.io.ByteArrayOutputStream
import java.io.Closeable

/**
 * Açık bir PDF belgesi. `PdfRenderer` tek iş parçacığında kullanılmalıdır; bütün erişimler
 * [lock] ile sıraya alınır (düzenleyici, dışa aktarma ve sayfa geçişi aynı anda isteyebilir).
 *
 * Ham baytlar açılışta okunmaz; aranabilir metin katmanı için yalnızca dışa aktarma anında
 * [readBytes] ile istenir. Böylece açılışta bayt kopyası tutulmaz; büyük PDF'lerde açılış süresi ve
 * bellek kazancı henüz ölçülmedi. Yalnızca
 * tanıtıcının küçük bir kopyası (fd) tutulur; okuma `pread` ile yapıldığı için renderer'ın
 * dosya konumundan etkilenmez.
 *
 * [open] çağrısı dosya tanıtıcısının sahipliğini alır; [close] hem renderer'ı hem tanıtıcıları
 * kapatır.
 */
class PdfDocumentSource private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val bytesHandle: ParcelFileDescriptor?,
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

    /**
     * Belgenin ham baytlarını aranabilir metin katmanı için **dışa aktarma anında** okur.
     * Tanıtıcı kopyası alınamadıysa ya da belge [MAX_SEARCHABLE_BYTES] üzerindeyse `null` döner;
     * bu durumda dışa aktarma katmansız raster olarak tamamlanır.
     */
    fun readBytes(): ByteArray? {
        val handle = bytesHandle ?: return null
        synchronized(lock) {
            return runCatching { readUpTo(handle) }.getOrNull()
        }
    }

    override fun close() {
        synchronized(lock) {
            renderer.close()
            descriptor.close()
            bytesHandle?.closeQuietly()
        }
    }

    companion object {
        const val DEFAULT_RENDER_WIDTH: Int = 1600

        /** Aranabilir metin katmanı için okunacak en büyük PDF boyutu (yalnızca dışa aktarmada). */
        const val MAX_SEARCHABLE_BYTES: Int = 32 * 1024 * 1024

        fun open(context: Context, uri: Uri): PdfDocumentSource {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("PDF açılamadı: $uri")
            return open(descriptor)
        }

        fun open(descriptor: ParcelFileDescriptor): PdfDocumentSource {
            // Tanıtıcı kopyası renderer devralmadan önce alınmalı; sonrasında `dup()`
            // güvenilir değil (EBADF). Kopya yalnızca fd tutar, bellek tüketmez.
            val bytesHandle = runCatching { descriptor.dup() }.getOrNull()
            val renderer = try {
                PdfRenderer(descriptor)
            } catch (error: Exception) {
                bytesHandle?.closeQuietly()
                descriptor.close()
                throw error
            }
            return try {
                PdfDocumentSource(descriptor, bytesHandle, renderer)
            } catch (error: Exception) {
                renderer.close()
                bytesHandle?.closeQuietly()
                descriptor.close()
                throw error
            }
        }

        /**
         * `dup()` aynı dosya konumunu paylaşır ve `PdfRenderer` onu ilerletir; bu yüzden okuma
         * `Os.pread` ile açık konumdan yapılır, renderer'ın konumu değişmez.
         */
        private fun readUpTo(handle: ParcelFileDescriptor): ByteArray? {
            val copy = handle.dup()
            try {
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                var offset = 0L
                while (true) {
                    val read = Os.pread(copy.fileDescriptor, chunk, 0, chunk.size, offset)
                    if (read <= 0) break
                    buffer.write(chunk, 0, read)
                    offset += read
                    if (buffer.size() > MAX_SEARCHABLE_BYTES) return null
                }
                return if (buffer.size() == 0) null else buffer.toByteArray()
            } finally {
                copy.closeQuietly()
            }
        }

        private fun ParcelFileDescriptor.closeQuietly() {
            runCatching { close() }
        }
    }
}
