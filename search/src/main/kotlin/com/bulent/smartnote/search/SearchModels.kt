package com.bulent.smartnote.search

import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.PageId

/** Aranabilir içerik kaynağı; veritabanında [storageKey] ile saklanır. */
enum class SearchSource(val storageKey: String) {
    INK("ink"),
    TYPED("typed"),
    PDF("pdf"),
    TAG("tag"),
    NOTE("note"),
    ;

    companion object {
        fun fromStorageKey(key: String): SearchSource? = entries.firstOrNull { it.storageKey == key }
    }
}

/** İndekslenecek metin parçası. [region] sayfadaki vurgulanacak bölgedir (piksel). */
data class SearchDocument(
    val pageId: PageId,
    val text: String,
    val source: SearchSource = SearchSource.INK,
    val blockId: String? = null,
    val region: Bounds? = null,
)

/**
 * Arama sonucu: sayfa, eşleşen metin parçası ve vurgu aralıkları. [region] null ise sonuç
 * sayfayı açar ama bölge vurgusu çizilmez.
 */
data class SearchHit(
    val pageId: PageId,
    val snippet: String,
    val highlights: List<IntRange>,
    val source: SearchSource,
    val region: Bounds?,
)
