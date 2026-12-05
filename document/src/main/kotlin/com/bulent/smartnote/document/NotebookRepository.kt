package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.NotebookDao
import com.bulent.smartnote.core.database.dao.PageDao
import com.bulent.smartnote.core.model.FolderId
import com.bulent.smartnote.core.model.Notebook
import com.bulent.smartnote.core.model.NotebookId

/** Kütüphanede gösterilecek defter özeti (sayfa sayısı dahil). */
data class NotebookSummary(
    val notebook: Notebook,
    val pageCount: Int,
)

/**
 * Defter deposu. Metotlar bloklayıcıdır; çağıran katman `Dispatchers.IO` üzerinde
 * çalıştırmalıdır (bkz. docs/ARCHITECTURE.md §5).
 */
class NotebookRepository(
    private val notebookDao: NotebookDao,
    private val pageDao: PageDao,
) {

    /**
     * Kütüphanede görünen defterler (çöp ve arşiv hariç): favoriler önce, her grubun içinde
     * en son güncellenen önce. Sıralama burada tutulur; böylece yenileme ve içe aktarma
     * yolları aynı kuralı kullanır.
     */
    fun listVisible(): List<NotebookSummary> =
        notebookDao.listVisible().map { entity ->
            NotebookSummary(
                notebook = entity.toModel(),
                pageCount = pageDao.countByNotebook(entity.id),
            )
        }.sortedByDescending { it.notebook.isFavorite }

    /** Geri dönüşüm kutusundaki defterler. */
    fun listTrash(): List<NotebookSummary> =
        notebookDao.listTrash().map { entity ->
            NotebookSummary(
                notebook = entity.toModel(),
                pageCount = pageDao.countByNotebook(entity.id),
            )
        }

    fun find(id: NotebookId): Notebook? = notebookDao.findById(id)?.toModel()

    fun save(notebook: Notebook) = notebookDao.insert(notebook.toEntity())

    fun moveToTrash(id: NotebookId, now: Long = System.currentTimeMillis()) =
        notebookDao.moveToTrash(id, now)

    fun restore(id: NotebookId, now: Long = System.currentTimeMillis()) =
        notebookDao.restoreFromTrash(id, now)

    fun setFavorite(id: NotebookId, favorite: Boolean) =
        notebookDao.setFavorite(id, favorite)

    /** Defteri klasöre taşır; [folderId] `null` ise kütüphane köküne döner. */
    fun moveToFolder(id: NotebookId, folderId: FolderId?, now: Long = System.currentTimeMillis()) =
        notebookDao.setFolder(id, folderId, now)

    /** Klasör silinirken içindeki tüm defterleri köke taşır. */
    fun moveFolderContentsToRoot(folderId: FolderId, now: Long = System.currentTimeMillis()) =
        notebookDao.clearFolder(folderId, now)

    /** Kalıcı silme; sayfa/katman/mürekkep satırları yabancı anahtar CASCADE ile silinir. */
    fun deletePermanently(id: NotebookId) = notebookDao.deleteById(id)
}
