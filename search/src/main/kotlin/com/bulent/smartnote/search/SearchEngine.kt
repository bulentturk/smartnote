package com.bulent.smartnote.search

import com.bulent.smartnote.core.database.dao.SearchDao

/**
 * Aramayı çalıştırır: ham sorgu [TurkishNormalizer] ve [FtsQuery] ile güvenli bir FTS4 önek
 * sorgusuna çevrilir, eşleşen satırlar sayfa/kaynak/bölge sonucuna dönüştürülür. Belgesi olmayan
 * FTS satırı atlanır (boşta kalmış indeks satırı sonuç üretmez).
 */
class SearchEngine(private val searchDao: SearchDao) {

    fun search(rawQuery: String, limit: Int = DEFAULT_LIMIT): List<SearchHit> {
        val terms = TurkishNormalizer.terms(rawQuery)
        if (terms.isEmpty()) return emptyList()
        val query = FtsQuery.build(terms) ?: return emptyList()

        return searchDao.matchFts(query)
            .take(limit)
            .mapNotNull { row ->
                val document = searchDao.docByFtsRowId(row.rowId) ?: return@mapNotNull null
                val snippet = SearchHighlighter.snippet(row.body, terms)
                SearchHit(
                    pageId = document.pageId,
                    snippet = snippet.text,
                    highlights = snippet.highlights,
                    source = SearchSource.fromStorageKey(document.source) ?: SearchSource.INK,
                    region = SearchRegionCodec.decode(document.bbox),
                )
            }
    }

    companion object {
        const val DEFAULT_LIMIT: Int = 50
    }
}
