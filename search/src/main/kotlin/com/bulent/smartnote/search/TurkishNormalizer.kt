package com.bulent.smartnote.search

import java.util.Locale

/**
 * Türkçe normalizasyon. `unicode61` tokenizer Türkçe büyük/küçük harf eşlemesini tek başına
 * doğru yapmadığı için metin ve sorgu **indeksten önce** burada normalleştirilir:
 *
 * - `I` → `ı`, `İ` → `i` (Java'nın `Locale.ROOT` küçültmesi `I`'yı `i`, `İ`'yi `i` + birleşik
 *   nokta yapar; ikisi de Türkçe için yanlıştır).
 * - Diğer harfler (`Ş`, `Ğ`, `Ç`, `Ö`, `Ü`) `Locale.ROOT` ile doğru küçülür.
 *
 * İndeks gövdesi de sorgu da aynı biçimden geçtiği için eşleşir; indeks tarafında büyütme
 * yapılmaz (docs/DATA-MODEL.md §4).
 */
object TurkishNormalizer {

    const val MAX_TERMS: Int = 10

    private val WHITESPACE = Regex("\\s+")
    private val TOKEN = Regex("[\\p{L}\\p{N}]+")

    fun lowercase(text: String): String = text
        .replace('I', 'ı')
        .replace('İ', 'i')
        .lowercase(Locale.ROOT)
        .replace("\u0307", "")

    /** FTS gövdesi: küçük harf ve tek boşluklu, kırpılmış metin. */
    fun normalize(text: String): String =
        WHITESPACE.replace(lowercase(text), " ").trim()

    /**
     * Sorgu terimleri: harf/rakam dizileri, küçük harf, tekrarsız, en fazla [MAX_TERMS].
     * Noktalama ve FTS işleçleri böylece sorguya hiç girmez.
     */
    fun terms(text: String): List<String> =
        TOKEN.findAll(lowercase(text))
            .map { it.value }
            .distinct()
            .take(MAX_TERMS)
            .toList()
}
