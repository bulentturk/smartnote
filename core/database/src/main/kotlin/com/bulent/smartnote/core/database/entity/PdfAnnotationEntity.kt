package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.bulent.smartnote.core.model.StrokePoint

/**
 * PDF sayfasına yazılan vektörel açıklama. Belge, içerik parmak iziyle (`document_key`) tanınır;
 * aynı PDF yeniden açıldığında açıklamalar bu satırlardan geri yüklenir. Noktalar
 * [com.bulent.smartnote.core.model.StrokePointCodec] ile BLOB olarak saklanır (punto cinsinden).
 */
@Entity(
    tableName = "pdf_annotation",
    indices = [Index(value = ["document_key", "page_index", "z"])],
)
data class PdfAnnotationEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "document_key") val documentKey: String,
    @ColumnInfo(name = "page_index") val pageIndex: Int,
    @ColumnInfo(name = "z") val z: Int,
    @ColumnInfo(name = "color_argb") val colorArgb: Int,
    @ColumnInfo(name = "width_points") val widthPoints: Float,
    @ColumnInfo(name = "opacity") val opacity: Float,
    @ColumnInfo(name = "points") val points: List<StrokePoint>,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
