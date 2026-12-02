package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.Tool

/** `stroke` tablosu; `points` sütunu kodek ile kodlanmış BLOB'dir. */
@Entity(
    tableName = "stroke",
    indices = [Index(value = ["page_id", "layer_id", "z"])],
    foreignKeys = [
        ForeignKey(
            entity = PageEntity::class,
            parentColumns = ["id"],
            childColumns = ["page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = LayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["layer_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class StrokeEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: StrokeId,
    @ColumnInfo(name = "page_id") val pageId: PageId,
    @ColumnInfo(name = "layer_id") val layerId: LayerId,
    @ColumnInfo(name = "tool") val tool: Tool,
    @ColumnInfo(name = "color_argb") val colorArgb: Int,
    @ColumnInfo(name = "width") val width: Float,
    @ColumnInfo(name = "opacity") val opacity: Float = 1f,
    @ColumnInfo(name = "pressure_curve") val pressureCurve: String? = null,
    @ColumnInfo(name = "points") val points: List<StrokePoint>,
    @ColumnInfo(name = "point_count") val pointCount: Int,
    @ColumnInfo(name = "bbox") val bbox: Bounds? = null,
    @ColumnInfo(name = "z") val z: Int,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
