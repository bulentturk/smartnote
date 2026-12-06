package com.bulent.smartnote.pdf

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * **Deneysel.** Mevcut PDF metnini ticari SDK olmadan değiştirmenin sınırlarını ölçmek için yazıldı
 * (ADR-0004). Sayfa içerik akışını [PdfContentTextRewriter] ile yeniden yazar; satır akışı, font alt
 * kümesi ve sayfa düzeni yeniden hesaplanmaz.
 *
 * Arayüzden **çağrılmaz**: çıktı kalitesi gerçek dosyalarda doğrulanmadan bu yol ürün özelliği
 * sayılmaz. Tek baytlık kodlamalı, metni bölünmemiş (`Tj`) sayfalarda çalışır; `TJ` dizisinde
 * parçalanmış metin, gömülü alt küme fontlar ve Türkçe karakterler garanti edilmez.
 */
object PdfTextReplacer {

    /**
     * @property pdf değiştirilmiş (veya değişiklik yoksa aynı) PDF baytları.
     * @property replacements yapılan dize değişikliği sayısı.
     * @property skippedPages satır içi görüntü içerdiği için dokunulmayan sayfa sayısı.
     */
    data class Result(val pdf: ByteArray, val replacements: Int, val skippedPages: Int)

    private val INLINE_IMAGE = Regex("""(?<![A-Za-z])BI\s""")

    fun replace(pdf: ByteArray, target: String, replacement: String): Result {
        require(target.isNotEmpty()) { "Aranan metin boş olamaz" }
        require(replacement.all { it.code in 32..126 }) {
            "Deneme yolu yalnız ASCII değiştirme metnini destekler"
        }
        PDDocument.load(ByteArrayInputStream(pdf)).use { document ->
            var replacements = 0
            var skipped = 0
            for (index in 0 until document.numberOfPages) {
                val page = document.getPage(index)
                val bytes = readContent(page) ?: continue
                val content = String(bytes, Charsets.ISO_8859_1)
                if (INLINE_IMAGE.containsMatchIn(content)) {
                    skipped++
                    continue
                }
                val rewrite = PdfContentTextRewriter.replace(content, target, replacement)
                if (rewrite.replacements == 0) continue
                replacements += rewrite.replacements
                writeContent(document, page, rewrite.content.toByteArray(Charsets.ISO_8859_1))
            }
            if (replacements == 0) return Result(pdf, 0, skipped)
            val output = ByteArrayOutputStream().also { document.save(it) }.toByteArray()
            return Result(output, replacements, skipped)
        }
    }

    /** Sayfanın tüm içerik akışlarını tek bayt dizisinde birleştirir (PDFBox açarak çözer). */
    private fun readContent(page: PDPage): ByteArray? {
        val contents = page.cosObject.getDictionaryObject(COSName.CONTENTS) ?: return null
        val streams: List<COSStream> = when (contents) {
            is COSStream -> listOf(contents)
            is COSArray -> contents.toList().mapNotNull { it as? COSStream }
            else -> emptyList()
        }
        if (streams.isEmpty()) return null
        val output = ByteArrayOutputStream()
        for (stream in streams) {
            val bytes = runCatching {
                stream.createInputStream().use { it.readBytes() }
            }.getOrNull() ?: return null
            output.write(bytes)
            output.write('\n'.code)
        }
        return output.toByteArray()
    }

    private fun writeContent(document: PDDocument, page: PDPage, bytes: ByteArray) {
        val stream = PDStream(document)
        stream.createOutputStream().use { it.write(bytes) }
        page.cosObject.setItem(COSName.CONTENTS, stream)
    }
}
