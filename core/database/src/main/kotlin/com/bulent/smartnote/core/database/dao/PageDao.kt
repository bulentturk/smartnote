package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.bulent.smartnote.core.database.entity.PageEntity
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageId

@Dao
interface PageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(page: PageEntity)

    @Update
    fun update(page: PageEntity)

    @Query("SELECT * FROM `page` WHERE `notebook_id` = :notebookId ORDER BY `position` ASC")
    fun listByNotebook(notebookId: NotebookId): List<PageEntity>

    @Query("SELECT * FROM `page` WHERE `id` = :id")
    fun findById(id: PageId): PageEntity?

    @Query("SELECT COALESCE(MAX(`position`), -1) + 1 FROM `page` WHERE `notebook_id` = :notebookId")
    fun nextPosition(notebookId: NotebookId): Int

    @Query("SELECT COUNT(*) FROM `page` WHERE `notebook_id` = :notebookId")
    fun countByNotebook(notebookId: NotebookId): Int

    @Query("UPDATE `page` SET `position` = :position, `updated_at` = :timestamp WHERE `id` = :id")
    fun updatePosition(id: PageId, position: Int, timestamp: Long)

    @Query(
        "UPDATE `page` SET `template_id` = :templateId, `width_px` = :widthPx, " +
            "`height_px` = :heightPx, `planner_date` = :plannerDate, " +
            "`updated_at` = :timestamp WHERE `id` = :id",
    )
    fun updateTemplate(
        id: PageId,
        templateId: String,
        widthPx: Int,
        heightPx: Int,
        plannerDate: Long?,
        timestamp: Long,
    ): Int

    @Query("DELETE FROM `page` WHERE `id` = :id")
    fun deleteById(id: PageId)
}
