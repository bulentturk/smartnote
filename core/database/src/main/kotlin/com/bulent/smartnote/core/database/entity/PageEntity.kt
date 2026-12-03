package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.PageId

/** `page` tablosu; defter içinde (notebook_id, position) indeksi. */
@Entity(
    tableName = "page",
    indices = [Index(value = ["notebook_id", "position"])],
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebook_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PageEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: PageId,
    @ColumnInfo(name = "notebook_id") val notebookId: NotebookId,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "template_id") val templateId: String,
    @ColumnInfo(name = "width_px") val widthPx: Int,
    @ColumnInfo(name = "height_px") val heightPx: Int,
    @ColumnInfo(name = "camera_json") val cameraJson: String? = null,
    @ColumnInfo(name = "version") val version: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** Hızlı not / paylaşılan metin gibi klavye içeriği; v4'te eklendi. */
    @ColumnInfo(name = "typed_text") val typedText: String? = null,
    /** İçe aktarılan PDF/görsel sayfasının uygulama içi dosya yolu; v5'te eklendi. */
    @ColumnInfo(name = "background_ref") val backgroundRef: String? = null,
    /** Plan şablonunun tarih çapası; plana geçiş anında tablet saatinden alınır; v6'da eklendi. */
    @ColumnInfo(name = "planner_date") val plannerDate: Long? = null,
)
