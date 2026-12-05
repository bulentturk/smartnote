package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.LayerDao
import com.bulent.smartnote.core.database.dao.NotebookDao
import com.bulent.smartnote.core.database.dao.PageDao
import com.bulent.smartnote.core.database.entity.LayerEntity
import com.bulent.smartnote.core.database.entity.NotebookEntity
import com.bulent.smartnote.core.database.entity.PageEntity
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.FolderId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.PageTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Depo ve use case testleri: gerçek Room yerine bellekte tutan fake DAO'lar kullanılır,
 * böylece kurallar (çöp, sıralama, varsayılan sayfa/katman) hızlı JVM testleriyle doğrulanır.
 */
class DocumentRepositoryTest {

    private val notebookDao = FakeNotebookDao()
    private val pageDao = FakePageDao()
    private val layerDao = FakeLayerDao()
    private val folderDao = FakeFolderDao()

    private val notebooks = NotebookRepository(notebookDao, pageDao)
    private val folders = FolderRepository(folderDao)
    private val pages = PageRepository(pageDao, layerDao)

    private fun createNotebook(
        title: String = "Fizik",
        template: PageTemplate = PageTemplate.Blank,
        now: Long = 100L,
    ) = CreateNotebookUseCase(notebooks, pages)(title = title, template = template, now = now)

    @Test
    fun defterOlusturuluncaIlkSayfaVeKatmanEklenir() {
        val summary = createNotebook(title = "  Fizik Notları  ")

        assertEquals("Fizik Notları", summary.notebook.title)
        assertEquals(1, summary.pageCount)

        val storedPages = pages.listByNotebook(summary.notebook.id)
        assertEquals(1, storedPages.size)
        assertEquals(0, storedPages.single().position)
        assertEquals(PageTemplate.Blank.id, storedPages.single().templateId)
        assertEquals(1, layerDao.rows.size)
    }

    @Test
    fun defterSecilenSablonlaOlusturulur() {
        val summary = createNotebook(title = "Cornell", template = PageTemplate.Cornell)

        val page = pages.listByNotebook(summary.notebook.id).single()
        assertEquals(PageTemplate.Cornell.id, page.templateId)
        assertEquals(PageTemplate.Cornell.widthPx, page.widthPx)
        assertEquals(PageTemplate.Cornell.heightPx, page.heightPx)
    }

    @Test
    fun planSablonuOlusturmaAniniTarihCapasiOlarakSaklar() {
        val summary = createNotebook(template = PageTemplate.DailyPlanner, now = 100L)

        val page = pages.listByNotebook(summary.notebook.id).single()

        assertEquals(PageTemplate.DailyPlanner.id, page.templateId)
        assertEquals(100L, page.plannerDate)
    }

    @Test
    fun planaGecinceTarihDegisimAnindaGuncellenir() {
        val summary = createNotebook(now = 100L)
        val page = pages.listByNotebook(summary.notebook.id).single()

        val daily = pages.updateTemplate(page.id, PageTemplate.DailyPlanner, now = 250L)
        assertEquals(250L, daily?.plannerDate)
        assertEquals(250L, pages.find(page.id)!!.plannerDate)

        val weekly = pages.updateTemplate(page.id, PageTemplate.WeeklyPlanner, now = 300L)
        assertEquals(300L, weekly?.plannerDate)
        assertEquals(300L, pages.find(page.id)!!.plannerDate)

        pages.updateTemplate(page.id, PageTemplate.Grid, now = 350L)
        assertNull(pages.find(page.id)!!.plannerDate)
    }

    @Test
    fun sayfaSablonuSonradanDegistirilebilir() {
        val summary = createNotebook()
        val page = pages.listByNotebook(summary.notebook.id).single()

        val updated = pages.updateTemplate(
            id = page.id,
            template = PageTemplate.Grid,
            now = 150L,
        )

        assertEquals(PageTemplate.Grid.id, updated?.templateId)
        assertEquals(PageTemplate.Grid.id, pages.find(page.id)!!.templateId)
        assertEquals(PageTemplate.Grid.widthPx, pages.find(page.id)!!.widthPx)
        assertEquals(150L, pages.find(page.id)!!.updatedAt)
        assertNull(pages.find(page.id)!!.plannerDate)
    }

    @Test
    fun iceAktarilmisZemininSablonuDegistirilemez() {
        val summary = createNotebook()
        val imported = pages.createPage(
            notebookId = summary.notebook.id,
            backgroundRef = "/tmp/imported.png",
        )

        var failed = false
        try {
            pages.updateTemplate(imported.id, PageTemplate.Cornell)
        } catch (expected: IllegalArgumentException) {
            failed = true
        }

        assertTrue("İçe aktarılmış zeminin şablonu korunmalıydı", failed)
        assertEquals(PageTemplate.Blank.id, pages.find(imported.id)!!.templateId)
        assertEquals("/tmp/imported.png", pages.find(imported.id)!!.backgroundRef)
    }

    @Test
    fun bosBaslikReddedilir() {
        var failed = false
        try {
            createNotebook(title = "   ")
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue("Boş başlık reddedilmeliydi", failed)
        assertTrue(notebookDao.rows.isEmpty())
    }

    @Test
    fun copDefteriKutuphaneListesindenCikarVeGeriYuklenebilir() {
        val summary = createNotebook()
        val id = summary.notebook.id
        val trash = TrashUseCase(notebooks)

        trash.moveToTrash(id, now = 200L)

        assertTrue(notebooks.listVisible().isEmpty())
        assertEquals(1, trash.listTrash().size)
        assertEquals(200L, notebooks.find(id)!!.deletedAt)

        trash.restore(id, now = 300L)

        assertEquals(1, notebooks.listVisible().size)
        assertTrue(trash.listTrash().isEmpty())
        assertNull(notebooks.find(id)!!.deletedAt)
        assertEquals(1, pageDao.rows.size)
    }

    @Test
    fun sayfaEkleninceSonPozisyonaGelir() {
        val summary = createNotebook()
        val createPage = CreatePageUseCase(pages)

        val second = createPage(summary.notebook.id)

        assertEquals(1, second.position)
        assertEquals(listOf(0, 1), pages.listByNotebook(summary.notebook.id).map { it.position })
        assertEquals(2, pages.countByNotebook(summary.notebook.id))
    }

    @Test
    fun sayfaSirasiDegistirilebilir() {
        val summary = createNotebook()
        val createPage = CreatePageUseCase(pages)
        val first = pages.listByNotebook(summary.notebook.id).single()
        val second = createPage(summary.notebook.id)
        val reorder = ReorderPagesUseCase(pages)

        reorder(summary.notebook.id, listOf(second.id, first.id))

        assertEquals(
            listOf(second.id, first.id),
            pages.listByNotebook(summary.notebook.id).map { it.id },
        )
    }

    @Test
    fun eksikSayfaListesiyleSiralamaReddedilir() {
        val summary = createNotebook()
        val first = pages.listByNotebook(summary.notebook.id).single()
        CreatePageUseCase(pages)(summary.notebook.id)
        val reorder = ReorderPagesUseCase(pages)

        var failed = false
        try {
            reorder(summary.notebook.id, listOf(first.id))
        } catch (expected: IllegalArgumentException) {
            failed = true
        }

        assertTrue("Eksik liste reddedilmeliydi", failed)
    }

    @Test
    fun hizliNotDefterSayfaVeIndeksOlusturur() {
        var indexed: Pair<PageId, String>? = null
        val quickNote = QuickNoteUseCase(notebooks, pages) { pageId, text ->
            indexed = pageId to text
        }

        val summary = quickNote(
            text = "  Birinci satır\nİkinci satır  ",
            title = "Toplantı",
            now = 500L,
        )

        assertEquals("Toplantı", summary.notebook.title)
        assertEquals(1, summary.pageCount)
        val page = pages.listByNotebook(summary.notebook.id).single()
        assertEquals("Birinci satır\nİkinci satır", page.typedText)
        assertEquals(page.id, indexed?.first)
        assertEquals("Birinci satır\nİkinci satır", indexed?.second)
    }

    @Test
    fun basliksizHizliNotlarAyniInboxDefterindeToplanir() {
        val quickNote = QuickNoteUseCase(notebooks, pages)

        val first = quickNote("ilk not", now = 600L)
        val second = quickNote("ikinci not", now = 700L)

        assertEquals("Inbox", first.notebook.title)
        assertEquals(first.notebook.id, second.notebook.id)
        assertEquals(2, second.pageCount)
        assertEquals(1, notebookDao.rows.size)
        assertEquals(
            listOf("ilk not", "ikinci not"),
            pages.listByNotebook(first.notebook.id).map { it.typedText },
        )
    }

    @Test
    fun bosHizliNotReddedilir() {
        var failed = false
        try {
            QuickNoteUseCase(notebooks, pages)("   ")
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue("Boş hızlı not reddedilmeliydi", failed)
        assertTrue(notebookDao.rows.isEmpty())
    }

    @Test
    fun favoriDurumuSaklanir() {
        val summary = createNotebook()
        val id = summary.notebook.id

        notebooks.setFavorite(id, true)
        assertTrue(notebooks.find(id)!!.isFavorite)

        notebooks.setFavorite(id, false)
        assertFalse(notebooks.find(id)!!.isFavorite)
    }

    @Test
    fun favorilerListeBasinaSiralanirVeKendiIciSiraKorunur() {
        val oldest = createNotebook(title = "Eski favori", now = 100L)
        val newer = createNotebook(title = "Yeni", now = 200L)
        val newestFavorite = createNotebook(title = "Yeni favori", now = 300L)

        notebooks.setFavorite(oldest.notebook.id, true)
        notebooks.setFavorite(newestFavorite.notebook.id, true)

        assertEquals(
            listOf("Yeni favori", "Eski favori", "Yeni"),
            notebooks.listVisible().map { it.notebook.title },
        )

        notebooks.setFavorite(newestFavorite.notebook.id, false)

        assertEquals(
            listOf("Eski favori", "Yeni favori", "Yeni"),
            notebooks.listVisible().map { it.notebook.title },
        )
    }

    @Test
    fun defterKlasoreTasinirVeKokeGeriDoner() {
        val summary = createNotebook()
        val folderId = FolderId.of("f-ders")

        notebooks.moveToFolder(summary.notebook.id, folderId, now = 400L)

        assertEquals(folderId, notebooks.find(summary.notebook.id)!!.folderId)
        assertEquals(400L, notebooks.find(summary.notebook.id)!!.updatedAt)

        notebooks.moveToFolder(summary.notebook.id, null, now = 500L)

        assertNull(notebooks.find(summary.notebook.id)!!.folderId)
        assertEquals(500L, notebooks.find(summary.notebook.id)!!.updatedAt)
    }

    @Test
    fun klasorSilininceDefterlerKokeTasinirVeAltKlasorUstKlasoreBaglanir() {
        val parent = folders.create(title = "Üst", now = 100L)
        val child = folders.create(title = "Alt", parentId = parent.id, now = 110L)
        val summary = createNotebook(now = 200L)
        notebooks.moveToFolder(summary.notebook.id, parent.id, now = 300L)

        DeleteFolderUseCase(folders, notebooks)(parent.id, now = 400L)

        assertNull("Silinen klasör kalmamalı", folders.find(parent.id))
        assertEquals("Alt klasör korunmalı", child.id, folders.find(child.id)!!.id)
        assertNull("Alt klasör üst klasöre bağlanmalı", folders.find(child.id)!!.parentId)
        assertNull("Defter köke taşınmalı", notebooks.find(summary.notebook.id)!!.folderId)
        assertEquals(400L, notebooks.find(summary.notebook.id)!!.updatedAt)
    }

    @Test
    fun kaliciSilmeDefteriKaldirir() {
        val summary = createNotebook()

        TrashUseCase(notebooks).deletePermanently(summary.notebook.id)

        assertNull(notebooks.find(summary.notebook.id))
        assertTrue(notebooks.listVisible().isEmpty())
    }
}

private class FakeNotebookDao : NotebookDao {
    val rows = linkedMapOf<NotebookId, NotebookEntity>()

    override fun insert(notebook: NotebookEntity) {
        rows[notebook.id] = notebook
    }

    override fun update(notebook: NotebookEntity) {
        rows[notebook.id] = notebook
    }

    override fun listVisible(): List<NotebookEntity> = rows.values
        .filter { it.deletedAt == null && it.archivedAt == null }
        .sortedByDescending { it.updatedAt }

    override fun listTrash(): List<NotebookEntity> = rows.values
        .filter { it.deletedAt != null }
        .sortedByDescending { it.deletedAt }

    override fun findById(id: NotebookId): NotebookEntity? = rows[id]

    override fun moveToTrash(id: NotebookId, timestamp: Long) {
        rows[id]?.let { rows[id] = it.copy(deletedAt = timestamp, updatedAt = timestamp) }
    }

    override fun restoreFromTrash(id: NotebookId, timestamp: Long) {
        rows[id]?.let { rows[id] = it.copy(deletedAt = null, updatedAt = timestamp) }
    }

    override fun setFavorite(id: NotebookId, favorite: Boolean) {
        rows[id]?.let { rows[id] = it.copy(isFavorite = favorite) }
    }

    override fun setFolder(id: NotebookId, folderId: FolderId?, timestamp: Long) {
        rows[id]?.let { rows[id] = it.copy(folderId = folderId, updatedAt = timestamp) }
    }

    override fun clearFolder(folderId: FolderId, timestamp: Long) {
        rows.values
            .filter { it.folderId == folderId }
            .forEach { rows[it.id] = it.copy(folderId = null, updatedAt = timestamp) }
    }

    override fun deleteById(id: NotebookId) {
        rows.remove(id)
    }

    override fun deleteAll() {
        rows.clear()
    }
}

private class FakePageDao : PageDao {
    val rows = linkedMapOf<PageId, PageEntity>()

    override fun insert(page: PageEntity) {
        rows[page.id] = page
    }

    override fun update(page: PageEntity) {
        rows[page.id] = page
    }

    override fun listByNotebook(notebookId: NotebookId): List<PageEntity> = rows.values
        .filter { it.notebookId == notebookId }
        .sortedBy { it.position }

    override fun findById(id: PageId): PageEntity? = rows[id]

    override fun nextPosition(notebookId: NotebookId): Int =
        rows.values.filter { it.notebookId == notebookId }.maxOfOrNull { it.position }?.plus(1) ?: 0

    override fun countByNotebook(notebookId: NotebookId): Int =
        rows.values.count { it.notebookId == notebookId }

    override fun updatePosition(id: PageId, position: Int, timestamp: Long) {
        rows[id]?.let { rows[id] = it.copy(position = position, updatedAt = timestamp) }
    }

    override fun updateTemplate(
        id: PageId,
        templateId: String,
        widthPx: Int,
        heightPx: Int,
        plannerDate: Long?,
        timestamp: Long,
    ): Int {
        val existing = rows[id] ?: return 0
        rows[id] = existing.copy(
            templateId = templateId,
            widthPx = widthPx,
            heightPx = heightPx,
            plannerDate = plannerDate,
            updatedAt = timestamp,
        )
        return 1
    }

    override fun deleteById(id: PageId) {
        rows.remove(id)
    }
}

private class FakeLayerDao : LayerDao {
    val rows = linkedMapOf<LayerId, LayerEntity>()

    override fun insert(layer: LayerEntity) {
        rows[layer.id] = layer
    }

    override fun listByPage(pageId: PageId): List<LayerEntity> =
        rows.values.filter { it.pageId == pageId }.sortedBy { it.z }

    override fun deleteById(id: LayerId) {
        rows.remove(id)
    }
}
