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
}
