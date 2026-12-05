package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.FolderId

/** `folder` tablosu (şema v7): iç içe klasörler `parent_id` ile kurulur. */
@Entity(tableName = "folder")
data class FolderEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: FolderId,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "parent_id") val parentId: FolderId? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
