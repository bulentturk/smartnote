package com.bulent.smartnote.search

/** Sonuç kartında gösterilecek parça ve vurgulanacak aralıklar (parça içinde). */
data class SearchSnippet(
    val text: String,
    val highlights: List<IntRange>,
)

/**
 * Eşleşmenin çevresinden kısa bir parça çıkarır ve terimlerin aralıklarını döndürür. Gövde
 * [TurkishNormalizer] ile küçültülmüş olduğu için karşılaştırma doğrudan yapılır; eşleşme
 * parçanın başında değilse başına `…` eklenir ve aralıklar buna göre kaydırılır.
 */
object SearchHighlighter {

    private const val RADIUS = 40
    private const val ELLIPSIS = "…"

    fun snippet(body: String, terms: List<String>, radius: Int = RADIUS): SearchSnippet {
        if (body.isEmpty() || terms.isEmpty()) {
            return SearchSnippet(text = body.take(radius * 2), highlights = emptyList())
        }
        val matches = terms
            .flatMap { term -> if (term.isEmpty()) emptyList() else allMatches(body, term) }
            .distinctBy { it.start to it.length }
            .sortedBy { it.start }
        val first = matches.firstOrNull()
            ?: return SearchSnippet(text = body.take(radius * 2), highlights = emptyList())

        val start = (first.start - radius).coerceAtLeast(0)
        val longestEnd = matches
            .filter { it.start >= start && it.start + it.length <= start + radius * 3 }
            .maxOfOrNull { it.start + it.length }
            ?: (first.start + first.length)
        val end = (longestEnd + radius).coerceAtMost(body.length)

        val prefix = if (start > 0) ELLIPSIS else ""
        val suffix = if (end < body.length) ELLIPSIS else ""
        val text = prefix + body.substring(start, end) + suffix
        val offset = prefix.length

        val highlights = matches
            .filter { it.start >= start && it.start + it.length <= end }
            .map { match ->
                val highlightStart = match.start - start + offset
                highlightStart until (highlightStart + match.length)
            }

        return SearchSnippet(text = text, highlights = highlights)
    }

    private data class Match(val start: Int, val length: Int)

    private fun allMatches(body: String, term: String): List<Match> {
        val result = mutableListOf<Match>()
        var index = body.indexOf(term)
        while (index >= 0) {
            result += Match(start = index, length = term.length)
            index = body.indexOf(term, startIndex = index + term.length.coerceAtLeast(1))
        }
        return result
    }
}
