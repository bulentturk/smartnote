package com.bulent.smartnote.document

import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.Page
import com.bulent.smartnote.core.model.PageTemplate

/** Defterin sonuna sayfa ekler. */
class CreatePageUseCase(private val pages: PageRepository) {

    operator fun invoke(
        notebookId: NotebookId,
        template: PageTemplate = PageTemplate.Blank,
        now: Long = System.currentTimeMillis(),
    ): Page = pages.createPage(notebookId = notebookId, template = template, now = now)
}
