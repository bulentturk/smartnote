package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bulent.smartnote.core.database.entity.FolderEntity
import com.bulent.smartnote.core.model.FolderId

@Dao
interface FolderDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(folder: FolderEntity)

    /** Tüm klasörler; iç içe yapı `parent_id` ile çözülür. Sıra başlığa göredir. */
    @Query("SELECT * FROM `folder` ORDER BY `title` COLLATE NOCASE ASC")
    fun listAll(): List<FolderEntity>

    @Query("SELECT * FROM `folder` WHERE `id` = :id")
    fun findById(id: FolderId): FolderEntity?

    @Query("DELETE FROM `folder` WHERE `id` = :id")
    fun deleteById(id: FolderId)

    /** Yalnızca test temizliği için: tüm klasörleri siler. */
    @Query("DELETE FROM `folder`")
    fun deleteAll()
}
