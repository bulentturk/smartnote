package com.bulent.smartnote.document

import com.bulent.smartnote.core.model.Notebook
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageTemplate

/**
 * Yeni defter oluşturur: defter kaydı + varsayılan şablonla ilk sayfa (ve onun katmanı).
 * Boş başlık kabul edilmez.
 */
class CreateNotebookUseCase(
    private val notebooks: NotebookRepository,
    private val pages: PageRepository,
) {

    operator fun invoke(
        title: String,
        now: Long = System.currentTimeMillis(),
    ): NotebookSummary {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Defter başlığı boş olamaz" }

        val notebook = Notebook(
            id = NotebookId.random(),
            title = cleanTitle,
            createdAt = now,
            updatedAt = now,
        )
        notebooks.save(notebook)
        pages.createPage(notebookId = notebook.id, template = PageTemplate.Blank, now = now)

        return NotebookSummary(notebook = notebook, pageCount = 1)
    }
}
