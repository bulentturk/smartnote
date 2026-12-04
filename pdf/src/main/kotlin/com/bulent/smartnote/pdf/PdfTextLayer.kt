package com.bulent.smartnote.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * PDF metniyle çalışan yardımcılar.
 *
 * - [extractPageTexts] kaynak PDF'in sayfa sayfa düz metnini çıkarır (taranmış sayfalarda boş).
 * - [addTextLayer] her sayfaya metni **görünmez** (render modu `NEITHER`) yazar; böylece dışa
 *   aktarılan raster PDF başka okuyucularda aranabilir ve kopyalanabilir kalır.
 * - [extractAllText] doğrulama için belgedeki tüm metni okur.
 *
 * Yazı tipi olarak sistemde bulunan Unicode destekli bir TTF (Roboto/Noto) kullanılır; bulunamazsa
 * WinAnsi destekli Helvetica'ya düşülür ve Türkçe karakterler `?` ile değiştirilir.
 */
object PdfTextLayer {

    private const val FONT_SIZE = 8f
    private const val MARGIN = 24f
    private const val LINE_GAP = 1.4f

    /**
     * PDFBox-Android yazı tipi/glyph kaynaklarını kullanmadan önce bir kez başlatılmalıdır.
     * Uygulama dışa aktarma yolunda ve testlerde bu çağrı yapılır; birden çok kez çağrılması zararsızdır.
     */
    fun init(context: Context) {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    private val fontCandidates = listOf(
        "/system/fonts/Roboto-Regular.ttf",
        "/system/fonts/NotoSans-Regular.ttf",
        "/system/fonts/DroidSans.ttf",
    )

    fun extractPageTexts(pdf: ByteArray, pageCount: Int = -1): List<String> =
        load(pdf).use { document ->
            val total = if (pageCount > 0) {
                minOf(pageCount, document.numberOfPages)
            } else {
                document.numberOfPages
            }
            (1..total).map { pageNumber ->
                runCatching {
                    PDFTextStripper().apply {
                        startPage = pageNumber
                        endPage = pageNumber
                    }.getText(document).trim()
                }.getOrDefault("")
            }
        }

    fun extractAllText(pdf: ByteArray): String = load(pdf).use { document ->
        PDFTextStripper().getText(document)
    }

    fun addTextLayer(pdf: ByteArray, pageTexts: List<String>): ByteArray {
        if (pageTexts.none { it.isNotBlank() }) return pdf
        return load(pdf).use { document ->
            val writer = openWriter(document)
            pageTexts.forEachIndexed { index, text ->
                if (index >= document.numberOfPages || text.isBlank()) return@forEachIndexed
                runCatching {
                    writeInvisibleText(document, document.getPage(index), writer, text)
                }
            }
            ByteArrayOutputStream().also { document.save(it) }.toByteArray()
        }
    }

    private fun load(pdf: ByteArray): PDDocument = PDDocument.load(ByteArrayInputStream(pdf))

    private fun openWriter(document: PDDocument): TextWriter {
        fontCandidates.forEach { path ->
            val file = File(path)
            if (!file.isFile) return@forEach
            val loaded = runCatching { PDType0Font.load(document, file) }.getOrNull()
            if (loaded != null) return TextWriter(loaded) { it }
        }
        return TextWriter(PDType1Font.HELVETICA) { text -> winAnsiSafe(text) }
    }

    private fun writeInvisibleText(
        document: PDDocument,
        page: PDPage,
        writer: TextWriter,
        text: String,
    ) {
        val box = page.mediaBox
        val lines = wrap(writer, text, box.width - 2 * MARGIN)
        if (lines.isEmpty()) return
        PDPageContentStream(
            document,
            page,
            PDPageContentStream.AppendMode.APPEND,
            true,
            true,
        ).use { stream ->
            stream.beginText()
            stream.setFont(writer.font, FONT_SIZE)
            stream.setRenderingMode(RenderingMode.NEITHER)
            var y = box.height - MARGIN - FONT_SIZE
            var first = true
            for (line in lines) {
                if (y < MARGIN) break
                if (first) {
                    stream.newLineAtOffset(MARGIN, y)
                    first = false
                } else {
                    stream.newLineAtOffset(0f, -FONT_SIZE * LINE_GAP)
                }
                stream.showText(line)
                y -= FONT_SIZE * LINE_GAP
            }
            stream.endText()
        }
    }

    private fun wrap(writer: TextWriter, text: String, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        text.lineSequence().forEach { paragraph ->
            paragraph.split(' ', '\t').filter { it.isNotEmpty() }.forEach { word ->
                val candidate = if (current.isEmpty()) word else "${current} $word"
                val width = runCatching {
                    writer.font.getStringWidth(writer.escape(candidate)) / 1000f * FONT_SIZE
                }.getOrElse { Float.MAX_VALUE }
                if (width <= maxWidth) {
                    current.clear().append(candidate)
                } else {
                    if (current.isNotEmpty()) lines += current.toString()
                    current.clear().append(word)
                }
            }
            if (current.isNotEmpty()) {
                lines += current.toString()
                current.clear()
            }
        }
        return lines
    }

    /** WinAnsi dışı karakterleri `?` ile değiştirir (standart yazı tipi yedeği). */
    private fun winAnsiSafe(text: String): String = buildString(text.length) {
        text.forEach { char ->
            val code = char.code
            val supported = code in 32..126 || code in 160..255
            append(if (supported) char else '?')
        }
    }

    private data class TextWriter(val font: PDFont, val escape: (String) -> String)
}
