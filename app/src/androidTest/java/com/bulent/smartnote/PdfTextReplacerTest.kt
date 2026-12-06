package com.bulent.smartnote

import android.content.Context
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.pdf.PdfTextReplacer
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Ücretsiz yol denemesi (ADR-0004) uçtan uca ölçümleri. Bunlar özellik testi değil, **ölçüm**
 * testleridir: sonuçlar ADR'ye tablo olarak yazılır. Arayüzden çağrılan bir yol yoktur.
 *
 * - Basit tek baytlık PDF: değişimin gerçekten kaydedildiğini doğrular.
 * - Gömülü Type0 fontlu Türkçe PDF: glif/alt küme sınırını gösterir.
 * - Cihazdaki gerçek PDF'ler: sayfa, metin, font ve değişim ölçümlerini loglar.
 */
@RunWith(AndroidJUnit4::class)
class PdfTextReplacerTest {

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun uretilenPdfteMetinDegistirilirVeGeriOkunur() {
        PDFBoxResourceLoader.init(context)
        val source = createPdf("Merhaba Dunya")
        val started = System.nanoTime()

        val result = PdfTextReplacer.replace(source, target = "Dunya", replacement = "SMARTNOTE")

        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        Log.i(
            TAG,
            "basitPdf kaynak=${source.size} cikti=${result.pdf.size} degisim=${result.replacements} " +
                "sureMs=$elapsedMs",
        )
        assertEquals(1, result.replacements)
        assertEquals(0, result.skippedPages)
        val text = extractText(result.pdf)
        assertTrue("Değiştirme metni bulunamadı: $text", text.contains("SMARTNOTE"))
        assertFalse("Eski metin hâlâ duruyor: $text", text.contains("Dunya"))
    }

    @Test
    fun eslesmeyenMetindeBelgeDegismez() {
        PDFBoxResourceLoader.init(context)
        val source = createPdf("Merhaba Dunya")

        val result = PdfTextReplacer.replace(source, target = "Yok", replacement = "Var")

        assertEquals(0, result.replacements)
        assertTrue(source.contentEquals(result.pdf))
        assertTrue(extractText(result.pdf).contains("Dunya"))
    }

    /**
     * Türkçe metin + gömülü (alt küme) TrueType font. Gerçek PDF üreticilerinin (Word, Chrome,
     * LibreOffice) tipik çıktısı: metin Type0/Identity-H olarak glyph kimlikleriyle yazılır, baytlar
     * Unicode değildir. Bu yüzden dize eşleşmesi beklenmez; ölçüm bunu kaydeder.
     */
    @Test
    fun gomuluFontluTurkcePdfteMetinDegisimiOlmaz() {
        PDFBoxResourceLoader.init(context)
        val fontFile = File("/system/fonts/Roboto-Regular.ttf")
        assumeTrue("Gömülü font için sistem TTF bulunamadı", fontFile.isFile)
        val turkce = "Toplantı notu: şğüiöç İstanbul"
        val source = createTurkishPdf(turkce)
        val started = System.nanoTime()

        val result = PdfTextReplacer.replace(source, target = "notu", replacement = "KAYIT")

        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        val fonts = fontSummary(source)
        val text = extractText(result.pdf)
        Log.i(
            TAG,
            "gomuluFontTurkce kaynak=${source.size} cikti=${result.pdf.size} " +
                "degisim=${result.replacements} sureMs=$elapsedMs fontlar=$fonts " +
                "metinOkunuyor=${text.contains("notu")} glif=${glyphCheck(source, "KAYIT")} " +
                "satir=${lineCount(text)} karakter=${text.length}",
        )
        // Belge geçerli ve Türkçe metin okunabiliyor.
        assertTrue("Türkçe metin geri okunamadı: $text", text.contains("Toplant"))
        // Gömülü fontta dize eşleşmesi yok: değişiklik sayılmaz, belge baytları değişmez.
        assertEquals(0, result.replacements)
        assertTrue(source.contentEquals(result.pdf))
        assertTrue("Font gömülü görünmüyor: $fonts", fonts.contains("embedded=true"))
    }

    /**
     * Cihazdaki gerçek PDF'ler üzerinde ölçüm. Dosyalar `files/` altına `adb push` ile konur;
     * yoksa test atlanır (başarısız sayılmaz).
     */
    @Test
    fun gercekPdfDosyalarindaOlcum() {
        PDFBoxResourceLoader.init(context)
        val files = externalPdfs()
        assumeTrue("Ölçüm için cihaza PDF konmadı", files.isNotEmpty())

        files.forEach { file ->
            val bytes = file.readBytes()
            val text = runCatching { extractText(bytes) }.getOrDefault("")
            val fonts = runCatching { fontSummary(bytes) }.getOrDefault("okunamadi")
            val word = turkishWord(text)
            if (word == null) {
                Log.i(TAG, "gercek dosya=${file.name} boyut=${bytes.size} metin=${text.length} sozcuk=yok")
                return@forEach
            }
            val started = System.nanoTime()
            val result = runCatching {
                PdfTextReplacer.replace(bytes, target = word, replacement = "SMARTNOTE")
            }
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            val outcome = result.getOrNull()
            val afterText = outcome?.let { runCatching { extractText(it.pdf) }.getOrDefault("") }
            val oldTextRemains = afterText?.contains(word) ?: true
            val glyphs = outcome?.let { runCatching { glyphCheck(it.pdf, "SMARTNOTE") }.getOrDefault("okunamadi") }
            Log.i(
                TAG,
                "gercek dosya=${file.name} boyut=${bytes.size} metin=${text.length} " +
                    "turkceSozcuk=$word fontlar=$fonts degisim=${outcome?.replacements ?: "hata"} " +
                    "atlanan=${outcome?.skippedPages ?: "-"} cikti=${outcome?.pdf?.size ?: "-"} " +
                    "eskiMetinKaldi=$oldTextRemains yeniMetinOkunuyor=${afterText?.contains("SMARTNOTE")} " +
                    "satirOnce=${lineCount(text)} " +
                    "satirSonra=${afterText?.let { lineCount(it) }} karakterSonra=${afterText?.length} " +
                    "glif=$glyphs sureMs=$elapsedMs hata=${result.exceptionOrNull()?.message}",
            )
        }
    }

    // --- yardımcılar ---

    private fun externalPdfs(): List<File> =
        context.getExternalFilesDir(null)
            ?.listFiles { candidate -> candidate.isFile && candidate.name.endsWith(".pdf", true) }
            ?.sortedBy { it.name }
            .orEmpty()

    private fun createPdf(text: String): ByteArray {
        val document = PDDocument()
        try {
            val page = PDPage(PDRectangle.A4)
            document.addPage(page)
            PDPageContentStream(document, page).use { stream ->
                stream.beginText()
                stream.setFont(PDType1Font.HELVETICA, 12f)
                stream.newLineAtOffset(72f, 700f)
                stream.showText(text)
                stream.endText()
            }
            return ByteArrayOutputStream().also { document.save(it) }.toByteArray()
        } finally {
            document.close()
        }
    }

    /** Türkçe karakterleri destekleyen sistem TTF'i gömerek Type0/Identity-H metinli PDF üretir. */
    private fun createTurkishPdf(text: String): ByteArray {
        val document = PDDocument()
        try {
            val font = PDType0Font.load(document, File("/system/fonts/Roboto-Regular.ttf"))
            val page = PDPage(PDRectangle.A4)
            document.addPage(page)
            PDPageContentStream(document, page).use { stream ->
                stream.beginText()
                stream.setFont(font, 14f)
                stream.newLineAtOffset(72f, 700f)
                stream.showText(text)
                stream.endText()
            }
            return ByteArrayOutputStream().also { document.save(it) }.toByteArray()
        } finally {
            document.close()
        }
    }

    private fun extractText(pdf: ByteArray): String =
        PDDocument.load(ByteArrayInputStream(pdf)).use { PDFTextStripper().getText(it).trim() }

    private fun lineCount(text: String): Int =
        if (text.isEmpty()) 0 else text.count { it == '\n' } + 1

    /** Sayfadaki fontların verilen metni kodlayıp kodlayamadığını ölçer (glif var mı?). */
    private fun glyphCheck(pdf: ByteArray, text: String): String {
        val results = LinkedHashSet<String>()
        PDDocument.load(ByteArrayInputStream(pdf)).use { document ->
            val resources = document.getPage(0).resources ?: return "kaynak-yok"
            runCatching {
                resources.fontNames.forEach { name ->
                    runCatching {
                        val font = resources.getFont(name)
                        val encoded = font.encode(text)
                        results += "${font.name}:ok(${encoded?.size})"
                    }.onFailure { results += "$name:encode-yok" }
                }
            }
        }
        return results.joinToString("|").ifEmpty { "font-yok" }
    }

    private fun fontSummary(pdf: ByteArray): String {
        val summary = LinkedHashSet<String>()
        PDDocument.load(ByteArrayInputStream(pdf)).use { document ->
            for (index in 0 until minOf(document.numberOfPages, 3)) {
                val resources = document.getPage(index).resources ?: continue
                runCatching {
                    resources.fontNames.forEach { name ->
                        runCatching {
                            val font = resources.getFont(name)
                            val descriptor = font.fontDescriptor
                            val descendant = (font as? PDType0Font)?.descendantFont
                            val embeddedFromDescendant = descendant?.fontDescriptor?.let {
                                it.fontFile != null || it.fontFile2 != null || it.fontFile3 != null
                            } ?: false
                            val embedded = embeddedFromDescendant || descriptor?.let {
                                it.fontFile != null || it.fontFile2 != null || it.fontFile3 != null
                            } ?: false
                            summary += "${font.name}:${font.subType}:embedded=$embedded"
                        }
                    }
                }
            }
        }
        return summary.joinToString("|").ifEmpty { "font-yok" }
    }

    /** Türkçeye özgü karakter içeren ilk sözcük; yoksa 4+ harfli ilk sözcük. */
    private fun turkishWord(text: String): String? {
        val withTurkish = Regex("[A-Za-zÇĞİÖŞÜçğıöşü]*[çğıöşüÇĞİÖŞÜ][A-Za-zÇĞİÖŞÜçğıöşü]*")
        withTurkish.find(text)?.value?.takeIf { it.length >= 3 }?.let { return it }
        return Regex("[A-Za-z]{4,}").find(text)?.value
    }

    private companion object {
        const val TAG = "PdfTextReplacerTest"
    }
}
