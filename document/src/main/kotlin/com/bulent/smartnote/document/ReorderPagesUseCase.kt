package com.bulent.smartnote.document

import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageId

/** Sayfa sırasını değiştirir; sıralama defterin tüm sayfalarını içermelidir. */
class ReorderPagesUseCase(private val pages: PageRepository) {

    operator fun invoke(
        notebookId: NotebookId,
        orderedPageIds: List<PageId>,
        now: Long = System.currentTimeMillis(),
    ) = pages.reorder(notebookId = notebookId, orderedPageIds = orderedPageIds, now = now)
}
