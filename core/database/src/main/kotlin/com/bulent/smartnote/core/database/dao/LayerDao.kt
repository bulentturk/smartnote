package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bulent.smartnote.core.database.entity.LayerEntity
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId

@Dao
interface LayerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(layer: LayerEntity)

    @Query("SELECT * FROM `layer` WHERE `page_id` = :pageId ORDER BY `z` ASC")
    fun listByPage(pageId: PageId): List<LayerEntity>

    @Query("DELETE FROM `layer` WHERE `id` = :id")
    fun deleteById(id: LayerId)
}
