package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.PageId

/** `search_doc` tablosu: FTS satırı ile sayfa/bölge eşleşmesi (v2). */
@Entity(
    tableName = "search_doc",
    indices = [Index(value = ["page_id"])],
)
data class SearchDocEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "page_id") val pageId: PageId,
    @ColumnInfo(name = "source") val source: String,
    @ColumnInfo(name = "block_id") val blockId: String? = null,
    @ColumnInfo(name = "bbox") val bbox: ByteArray? = null,
    @ColumnInfo(name = "fts_rowid") val ftsRowId: Long? = null,
)
