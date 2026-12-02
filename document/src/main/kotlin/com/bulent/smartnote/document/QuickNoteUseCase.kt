package com.bulent.smartnote.document

import com.bulent.smartnote.core.model.Notebook
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageId

/**
 * Hızlı not / paylaşılan metni sayfaya dönüştürür. Başlık verilmişse yeni bir defter açılır;
 * başlıksız notlar sınıflandırılmamış kabul edilir ve tek bir **Inbox** defterinde toplanır.
 * Metin sayfada klavye içeriği (`typed_text`) olarak saklanır; [indexTypedText] ile arama
 * indeksine yazılır. Böylece not uygulama yeniden açılınca düzenleyicide görünür ve aramada bulunur.
 */
class QuickNoteUseCase(
    private val notebooks: NotebookRepository,
    private val pages: PageRepository,
    private val indexTypedText: (PageId, String) -> Unit = { _, _ -> },
) {

    operator fun invoke(
        text: String,
        title: String? = null,
        now: Long = System.currentTimeMillis(),
    ): NotebookSummary {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "Hızlı not metni boş olamaz" }

        val requestedTitle = title?.trim()?.takeIf { it.isNotEmpty() }
        val target = if (requestedTitle == null) {
            inbox(now)
        } else {
            newNotebook(requestedTitle, now)
        }

        val page = pages.createPage(
            notebookId = target.id,
            typedText = clean,
            now = now,
        )
        indexTypedText(page.id, clean)
        return NotebookSummary(
            notebook = target,
            pageCount = pages.countByNotebook(target.id),
        )
    }

    private fun inbox(now: Long): Notebook {
        val existing = notebooks.listVisible()
            .firstOrNull { it.notebook.title == INBOX_TITLE }
            ?.notebook
        if (existing != null) {
            val updated = existing.copy(updatedAt = now)
            notebooks.save(updated)
            return updated
        }
        return newNotebook(INBOX_TITLE, now)
    }

    private fun newNotebook(title: String, now: Long): Notebook {
        val notebook = Notebook(
            id = NotebookId.random(),
            title = title,
            createdAt = now,
            updatedAt = now,
        )
        notebooks.save(notebook)
        return notebook
    }

    private companion object {
        const val INBOX_TITLE = "Inbox"
    }
}
