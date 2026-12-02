package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.FolderId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.NotebookKind

/** `notebook` tablosu (bkz. docs/DATA-MODEL.md §2). v2'de `archived_at` eklendi. */
@Entity(tableName = "notebook")
data class NotebookEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: NotebookId,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "cover_ref") val coverRef: String? = null,
    @ColumnInfo(name = "folder_id") val folderId: FolderId? = null,
    @ColumnInfo(name = "kind") val kind: NotebookKind = NotebookKind.PAGED,
    @ColumnInfo(name = "is_encrypted") val isEncrypted: Boolean = false,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
)
