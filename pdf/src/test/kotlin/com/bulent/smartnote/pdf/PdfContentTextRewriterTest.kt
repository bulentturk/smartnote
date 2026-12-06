package com.bulent.smartnote.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ücretsiz yol denemesinin (ADR-0004) çekirdek davranışları. PDF G/Ç'si yok; doğrudan içerik akışı
 * metni üzerinde çalışır. Sınırlar da test edilir: parçalanmış `TJ` metni ve sözlük içindeki
 * dizeler değişmez.
 */
class PdfContentTextRewriterTest {

    @Test
    fun tjOperatorundekiMetinDegisir() {
        val result = PdfContentTextRewriter.replace(
            "BT /F1 12 Tf 72 720 Td (Merhaba Dunya) Tj ET",
            target = "Dunya",
            replacement = "SMARTNOTE",
        )

        assertEquals(1, result.replacements)
        assertTrue(result.content.contains("(Merhaba SMARTNOTE) Tj"))
    }

    @Test
    fun tjDizisindekiTekDizedeMetinDegisir() {
        val result = PdfContentTextRewriter.replace(
            "BT [(Mer) (haba) -20 (Dunya)] TJ ET",
            target = "Dunya",
            replacement = "Not",
        )

        assertEquals(1, result.replacements)
        assertTrue(result.content.contains("(Not)] TJ"))
    }

    @Test
    fun dizideParcalanmisMetinDegismez() {
        // Bilinen sınır: metin dize sınırlarını aşacak biçimde bölünmüşse eşleşmez.
        val content = "[(Do) (nya)] TJ"
        val result = PdfContentTextRewriter.replace(content, "Dunya", "X")

        assertEquals(0, result.replacements)
        assertEquals(content, result.content)
    }

    @Test
    fun eslesmeYoksaIcerikAynenKalir() {
        val content = "BT (Merhaba) Tj ET"
        val result = PdfContentTextRewriter.replace(content, "Yok", "Var")

        assertEquals(0, result.replacements)
        assertEquals(content, result.content)
    }

    @Test
    fun parantezVeTersBoluKacislanir() {
        val result = PdfContentTextRewriter.replace(
            "BT (Dunya) Tj ET",
            target = "Dunya",
            replacement = """B(C)\D""",
        )

        assertEquals(1, result.replacements)
        assertTrue(result.content.contains("""(B\(C\)\\D) Tj"""))
        // Kaçışlanan içerik yeniden okunduğunda aynı metni vermeli.
        val again = PdfContentTextRewriter.replace(result.content, "B(C)", "X")
        assertEquals(1, again.replacements)
    }

    @Test
    fun onaltiliDizedekiMetinDegisir() {
        val result = PdfContentTextRewriter.replace(
            "BT <4D657268616261> Tj ET",
            target = "Merhaba",
            replacement = "Selam",
        )

        assertEquals(1, result.replacements)
        assertTrue(result.content.contains("(Selam) Tj"))
    }

    @Test
    fun birdenCokGecisSayilir() {
        val result = PdfContentTextRewriter.replace(
            "BT (Dunya) Tj 0 -20 Td (Dunya) Tj ET",
            target = "Dunya",
            replacement = "Evren",
        )

        assertEquals(2, result.replacements)
    }

    @Test
    fun tjDisindakiDizeDegismez() {
        val content = "BT /Span << /ActualText (Dunya) >> BDC (Baska) Tj EMC ET"
        val result = PdfContentTextRewriter.replace(content, "Dunya", "X")

        assertEquals(0, result.replacements)
        assertEquals(content, result.content)
    }
}
