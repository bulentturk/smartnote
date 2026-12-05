package com.bulent.smartnote.document

import com.bulent.smartnote.core.model.FolderId

/**
 * Klasörü siler. İçindeki defterler **silinmez**, kütüphane köküne taşınır; alt klasörler
 * silinen klasörün üst klasörüne bağlanır, böylece klasör ağacı ve içerikleri korunur.
 */
class DeleteFolderUseCase(
    private val folders: FolderRepository,
    private val notebooks: NotebookRepository,
) {

    operator fun invoke(id: FolderId, now: Long = System.currentTimeMillis()) {
        val folder = folders.find(id) ?: return
        folders.reparentChildren(id, folder.parentId, now)
        notebooks.moveFolderContentsToRoot(id, now)
        folders.delete(id)
    }
}
