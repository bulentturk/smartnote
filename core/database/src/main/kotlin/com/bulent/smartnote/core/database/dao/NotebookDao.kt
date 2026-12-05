package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.bulent.smartnote.core.database.entity.NotebookEntity
import com.bulent.smartnote.core.model.FolderId
import com.bulent.smartnote.core.model.NotebookId

@Dao
interface NotebookDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(notebook: NotebookEntity)

    @Update
    fun update(notebook: NotebookEntity)

    @Query(
        "SELECT * FROM `notebook` WHERE `deleted_at` IS NULL AND `archived_at` IS NULL " +
            "ORDER BY `updated_at` DESC",
    )
    fun listVisible(): List<NotebookEntity>

    @Query("SELECT * FROM `notebook` WHERE `deleted_at` IS NOT NULL ORDER BY `deleted_at` DESC")
    fun listTrash(): List<NotebookEntity>

    @Query("SELECT * FROM `notebook` WHERE `id` = :id")
    fun findById(id: NotebookId): NotebookEntity?

    @Query(
        "UPDATE `notebook` SET `deleted_at` = :timestamp, `updated_at` = :timestamp " +
            "WHERE `id` = :id",
    )
    fun moveToTrash(id: NotebookId, timestamp: Long)

    @Query("UPDATE `notebook` SET `deleted_at` = NULL, `updated_at` = :timestamp WHERE `id` = :id")
    fun restoreFromTrash(id: NotebookId, timestamp: Long)

    @Query("UPDATE `notebook` SET `is_favorite` = :favorite WHERE `id` = :id")
    fun setFavorite(id: NotebookId, favorite: Boolean)

    @Query(
        "UPDATE `notebook` SET `folder_id` = :folderId, `updated_at` = :timestamp WHERE `id` = :id",
    )
    fun setFolder(id: NotebookId, folderId: FolderId?, timestamp: Long)

    /** Klasör silinirken içindeki defterleri köke taşır; defterler silinmez. */
    @Query(
        "UPDATE `notebook` SET `folder_id` = NULL, `updated_at` = :timestamp " +
            "WHERE `folder_id` = :folderId",
    )
    fun clearFolder(folderId: FolderId, timestamp: Long)

    @Query("DELETE FROM `notebook` WHERE `id` = :id")
    fun deleteById(id: NotebookId)

    /** Yalnızca test temizliği için: tüm defterleri (CASCADE ile sayfaları) siler. */
    @Query("DELETE FROM `notebook`")
    fun deleteAll()
}
