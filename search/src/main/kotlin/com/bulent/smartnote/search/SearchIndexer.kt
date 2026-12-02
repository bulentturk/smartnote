package com.bulent.smartnote.search

import com.bulent.smartnote.core.database.dao.SearchDao
import com.bulent.smartnote.core.database.entity.SearchDocEntity
import com.bulent.smartnote.core.database.entity.SearchFtsEntity
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.PageId
import java.util.UUID

/**
 * FTS indeksine yazar. Gövde [TurkishNormalizer] ile normalleştirilir; boş metin indekslenmez.
 * Aynı sayfanın kaynak başına tek belgesi tutulur: tanınan metin güncellendiğinde eski belge ve
 * FTS satırı silinir, böylece eski tanıma sonuçları aramada kalmaz. Diğer kaynaklar (klavye,
 * PDF) korunur.
 */
class SearchIndexer(private val searchDao: SearchDao) {

    fun index(document: SearchDocument) {
        val body = TurkishNormalizer.normalize(document.text)
        if (body.isEmpty()) return

        val rowId = searchDao.insertFts(SearchFtsEntity(body = body))
        searchDao.insertDoc(
            SearchDocEntity(
                id = UUID.randomUUID().toString(),
                pageId = document.pageId,
                source = document.source.storageKey,
                blockId = document.blockId,
                bbox = SearchRegionCodec.encode(document.region),
                ftsRowId = rowId,
            ),
        )
    }

    /** Kaynağın eski belgesini siler ve yeni metni indeksler; metin boşsa yalnız siler. */
    fun replaceSource(
        pageId: PageId,
        source: SearchSource,
        text: String,
        blockId: String? = null,
        region: Bounds? = null,
    ) {
        removeDocs(pageId) { it.source == source.storageKey }
        index(
            SearchDocument(
                pageId = pageId,
                text = text,
                source = source,
                blockId = blockId,
                region = region,
            ),
        )
    }

    /** Sayfanın tüm arama belgelerini ve FTS satırlarını siler. */
    fun removePage(pageId: PageId) {
        removeDocs(pageId) { true }
    }

    /** Sayfanın belgelerini verilenleri seçerek siler. */
    fun replacePage(pageId: PageId, documents: List<SearchDocument>) {
        removePage(pageId)
        documents.forEach { index(it) }
    }

    private inline fun removeDocs(pageId: PageId, predicate: (SearchDocEntity) -> Boolean) {
        searchDao.docsByPage(pageId)
            .filter(predicate)
            .forEach { document ->
                searchDao.deleteDocById(document.id)
                document.ftsRowId?.let { rowId -> searchDao.deleteFtsRow(rowId) }
            }
    }
}
