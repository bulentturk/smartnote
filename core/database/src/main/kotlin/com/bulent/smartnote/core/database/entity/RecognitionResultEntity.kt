package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.PageId

/** `recognition_result` tablosu (v2). */
@Entity(
    tableName = "recognition_result",
    indices = [Index(value = ["page_id"])],
    foreignKeys = [
        ForeignKey(
            entity = PageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RecognitionResultEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "page_id") val pageId: PageId,
    @ColumnInfo(name = "stroke_ids") val strokeIds: String,
    @ColumnInfo(name = "text") val text: String,
    @ColumnInfo(name = "language_tag") val languageTag: String,
    @ColumnInfo(name = "confidence") val confidence: Double? = null,
    @ColumnInfo(name = "is_user_edited") val isUserEdited: Boolean = false,
    @ColumnInfo(name = "bbox") val bbox: ByteArray? = null,
    @ColumnInfo(name = "recognizer_ver") val recognizerVer: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
