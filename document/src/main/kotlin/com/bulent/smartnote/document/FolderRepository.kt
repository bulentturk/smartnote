package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.FolderDao
import com.bulent.smartnote.core.model.Folder
import com.bulent.smartnote.core.model.FolderId

/**
 * Klasör deposu. Metotlar bloklayıcıdır; çağıran katman `Dispatchers.IO` üzerinde
 * çalıştırmalıdır (bkz. docs/ARCHITECTURE.md §5). Klasörler başlığa göre sıralı döner,
 * iç içe yapı [Folder.parentId] ile kurulur.
 */
class FolderRepository(
    private val folderDao: FolderDao,
) {

    fun list(): List<Folder> = folderDao.listAll().map { it.toModel() }

    fun find(id: FolderId): Folder? = folderDao.findById(id)?.toModel()

    fun create(
        title: String,
        parentId: FolderId? = null,
        now: Long = System.currentTimeMillis(),
    ): Folder {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Klasör başlığı boş olamaz" }

        val folder = Folder(
            id = FolderId.random(),
            title = cleanTitle,
            createdAt = now,
            updatedAt = now,
            parentId = parentId,
        )
        folderDao.insert(folder.toEntity())
        return folder
    }

    /** Klasör adını değiştirir; başlık kırpılır, boş başlık reddedilir. */
    fun rename(
        id: FolderId,
        title: String,
        now: Long = System.currentTimeMillis(),
    ): Folder? {
        val existing = folderDao.findById(id) ?: return null
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Klasör başlığı boş olamaz" }

        val renamed = existing.copy(title = cleanTitle, updatedAt = now)
        folderDao.insert(renamed)
        return renamed.toModel()
    }

    /**
     * [id] klasörünün alt klasörlerini [newParentId] altına bağlar. Klasör silinirken
     * kullanılır: alt klasörler ve içerikleri korunur, ağaç kopmaz.
     */
    fun reparentChildren(
        id: FolderId,
        newParentId: FolderId?,
        now: Long = System.currentTimeMillis(),
    ) {
        folderDao.listAll()
            .filter { it.parentId == id }
            .forEach { child ->
                folderDao.insert(child.copy(parentId = newParentId, updatedAt = now))
            }
    }

    fun delete(id: FolderId) = folderDao.deleteById(id)
}
