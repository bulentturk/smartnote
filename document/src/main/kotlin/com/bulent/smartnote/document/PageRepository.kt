package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.LayerDao
import com.bulent.smartnote.core.database.dao.PageDao
import com.bulent.smartnote.core.model.Layer
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.Page
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.PageTemplate

/**
 * Sayfa deposu. Yeni sayfa açıldığında üzerine yazılabilir varsayılan katman da oluşturulur;
 * böylece S5'teki mürekkep katmanı her zaman bir hedef bulur.
 */
class PageRepository(
    private val pageDao: PageDao,
    private val layerDao: LayerDao,
) {

    fun listByNotebook(notebookId: NotebookId): List<Page> =
        pageDao.listByNotebook(notebookId).map { it.toModel() }

    fun find(id: PageId): Page? = pageDao.findById(id)?.toModel()

    fun countByNotebook(notebookId: NotebookId): Int = pageDao.countByNotebook(notebookId)

    fun createPage(
        notebookId: NotebookId,
        template: PageTemplate = PageTemplate.Blank,
        now: Long = System.currentTimeMillis(),
    ): Page {
        val page = Page(
            id = PageId.random(),
            notebookId = notebookId,
            position = pageDao.nextPosition(notebookId),
            templateId = template.id,
            widthPx = template.widthPx,
            heightPx = template.heightPx,
            createdAt = now,
            updatedAt = now,
        )
        pageDao.insert(page.toEntity())
        layerDao.insert(
            Layer(
                id = LayerId.random(),
                pageId = page.id,
                z = 0,
            ).toEntity(),
        )
        return page
    }

    /**
     * Sayfa sırasını verilen kimlik listesine göre yazar. Liste defterin **tüm** sayfalarını
     * içermelidir; eksik/fazla kimlik kabul edilmez.
     */
    fun reorder(
        notebookId: NotebookId,
        orderedPageIds: List<PageId>,
        now: Long = System.currentTimeMillis(),
    ) {
        val existing = pageDao.listByNotebook(notebookId).map { it.id }.toSet()
        require(orderedPageIds.size == orderedPageIds.toSet().size) { "Sayfa kimlikleri tekrarlı" }
        require(orderedPageIds.toSet() == existing) {
            "Sıralama defterin tüm sayfalarını içermeli (beklenen ${existing.size}, gelen ${orderedPageIds.size})"
        }
        orderedPageIds.forEachIndexed { index, pageId ->
            pageDao.updatePosition(pageId, index, now)
        }
    }

    fun deletePage(id: PageId) = pageDao.deleteById(id)
}
