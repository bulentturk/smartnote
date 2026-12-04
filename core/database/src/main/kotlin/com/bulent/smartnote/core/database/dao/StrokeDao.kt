package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bulent.smartnote.core.database.entity.StrokeEntity
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint

@Dao
interface StrokeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(stroke: StrokeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(strokes: List<StrokeEntity>)

    @Query(
        "SELECT * FROM `stroke` WHERE `page_id` = :pageId AND `deleted_at` IS NULL " +
            "ORDER BY `layer_id` ASC, `z` ASC",
    )
    fun listByPage(pageId: PageId): List<StrokeEntity>

    @Query("SELECT * FROM `stroke` WHERE `id` = :id")
    fun findById(id: StrokeId): StrokeEntity?

    @Query("SELECT COUNT(*) FROM `stroke` WHERE `page_id` = :pageId AND `deleted_at` IS NULL")
    fun countByPage(pageId: PageId): Int

    @Query("UPDATE `stroke` SET `deleted_at` = :timestamp WHERE `id` = :id")
    fun softDelete(id: StrokeId, timestamp: Long)

    /** Silgiyle silinen çizimleri tek işlemde işaretler; etkilenen satır sayısını döner. */
    @Query(
        "UPDATE `stroke` SET `deleted_at` = :timestamp " +
            "WHERE `id` IN (:ids) AND `deleted_at` IS NULL",
    )
    fun softDeleteAll(ids: List<StrokeId>, timestamp: Long): Int

    /** Silgiyle yapılan silmeyi geri alır (geri al düğmesi). */
    @Query("UPDATE `stroke` SET `deleted_at` = NULL WHERE `id` IN (:ids)")
    fun restoreAll(ids: List<StrokeId>): Int

    /** Taşınan çizimin noktalarını ve bundan türeyen alanları günceller. */
    @Query(
        "UPDATE `stroke` SET `points` = :points, `point_count` = :pointCount, `bbox` = :bbox " +
            "WHERE `id` = :id AND `deleted_at` IS NULL",
    )
    fun updateGeometry(
        id: StrokeId,
        points: List<StrokePoint>,
        pointCount: Int,
        bbox: Bounds?,
    ): Int
}
