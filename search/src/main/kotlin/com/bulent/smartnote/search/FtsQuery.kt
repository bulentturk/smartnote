package com.bulent.smartnote.search

/**
 * FTS4 `MATCH` sorgusu. Her terim tırnak içinde ve önek (`*`) olarak verilir; böylece yazarken
 * yarım kalan kelime de bulunur (`fiz` → `fizik`). Terimler [TurkishNormalizer] tarafından
 * harf/rakamla sınırlandığı için FTS işleçleri (`"`, `*`, `-`, `OR`, `NEAR`) sorguya girmez;
 * yine de tırnak kaçırılır.
 */
object FtsQuery {

    fun build(terms: List<String>): String? {
        val safe = terms
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (safe.isEmpty()) return null
        return safe.joinToString(separator = " ") { term ->
            "\"${term.replace("\"", "\"\"")}\"*"
        }
    }
}
