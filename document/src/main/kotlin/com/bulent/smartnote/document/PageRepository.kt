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
        typedText: String? = null,
        widthPx: Int = template.widthPx,
        heightPx: Int = template.heightPx,
        backgroundRef: String? = null,
        now: Long = System.currentTimeMillis(),
    ): Page {
        val page = Page(
            id = PageId.random(),
            notebookId = notebookId,
            position = pageDao.nextPosition(notebookId),
            templateId = template.id,
            widthPx = widthPx,
            heightPx = heightPx,
            createdAt = now,
            updatedAt = now,
            typedText = typedText?.trim()?.takeIf { it.isNotEmpty() },
            backgroundRef = backgroundRef,
            plannerDate = if (template.isPlanner) now else null,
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

    /**
     * Yerleşik şablonu değiştirir. İçe aktarılmış zeminin boyutu ve görseli şablona bağlı
     * olmadığından bu sayfalarda değişiklik reddedilir; böylece içe aktarılan sayfa verisi kaybolmaz.
     */
    fun updateTemplate(
        id: PageId,
        template: PageTemplate,
        now: Long = System.currentTimeMillis(),
    ): Page? {
        val page = pageDao.findById(id)?.toModel() ?: return null
        require(page.backgroundRef == null) {
            "İçe aktarılmış zeminin şablonu değiştirilemez"
        }
        // Plan tarihi şablon değişim anında tabletten alınır; plan dışına çıkınca temizlenir.
        val plannerDate = if (template.isPlanner) now else null
        pageDao.updateTemplate(
            id = id,
            templateId = template.id,
            widthPx = template.widthPx,
            heightPx = template.heightPx,
            plannerDate = plannerDate,
            timestamp = now,
        )
        return page.copy(
            templateId = template.id,
            widthPx = template.widthPx,
            heightPx = template.heightPx,
            plannerDate = plannerDate,
            updatedAt = now,
        )
    }

    fun deletePage(id: PageId) = pageDao.deleteById(id)

    fun layersOf(pageId: PageId): List<Layer> = layerDao.listByPage(pageId).map { it.toModel() }

    /**
     * Sayfanın ilk katmanı; eski (katmansız) sayfalar için varsayılan katmanı oluşturur.
     * Mürekkep her zaman bir katmana yazılır (`stroke.layer_id` yabancı anahtarı).
     */
    fun defaultLayer(pageId: PageId): Layer {
        val existing = layerDao.listByPage(pageId).firstOrNull()
        if (existing != null) return existing.toModel()
        val layer = Layer(id = LayerId.random(), pageId = pageId, z = 0)
        layerDao.insert(layer.toEntity())
        return layer
    }
}
