package com.bulent.smartnote.document

import com.bulent.smartnote.core.model.NotebookId

/**
 * Geri dönüşüm kutusu işlemleri. Defter çöpe taşındığında yalnızca `deleted_at` dolar;
 * sayfalar ve mürekkep korunur, geri yüklemede eksiksiz döner.
 */
class TrashUseCase(private val notebooks: NotebookRepository) {

    fun moveToTrash(id: NotebookId, now: Long = System.currentTimeMillis()) =
        notebooks.moveToTrash(id, now)

    fun restore(id: NotebookId, now: Long = System.currentTimeMillis()) =
        notebooks.restore(id, now)

    fun listTrash(): List<NotebookSummary> = notebooks.listTrash()

    fun deletePermanently(id: NotebookId) = notebooks.deletePermanently(id)
}
