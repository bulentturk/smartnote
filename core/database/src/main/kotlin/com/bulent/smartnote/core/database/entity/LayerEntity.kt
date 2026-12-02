package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId

/** `layer` tablosu. */
@Entity(
    tableName = "layer",
    foreignKeys = [
        ForeignKey(
            entity = PageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class LayerEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: LayerId,
    @ColumnInfo(name = "page_id") val pageId: PageId,
    @ColumnInfo(name = "z") val z: Int,
    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,
    @ColumnInfo(name = "opacity") val opacity: Float = 1f,
)
