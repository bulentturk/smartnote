package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bulent.smartnote.core.database.entity.RecognitionResultEntity
import com.bulent.smartnote.core.model.PageId

@Dao
interface RecognitionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(result: RecognitionResultEntity)

    @Query(
        "SELECT * FROM `recognition_result` WHERE `page_id` = :pageId ORDER BY `created_at` ASC",
    )
    fun listByPage(pageId: PageId): List<RecognitionResultEntity>

    @Query("DELETE FROM `recognition_result` WHERE `page_id` = :pageId")
    fun deleteByPage(pageId: PageId)
}
