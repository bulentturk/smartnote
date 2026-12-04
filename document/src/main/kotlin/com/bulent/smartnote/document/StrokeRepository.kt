package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.StrokeDao
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId

/**
 * Sayfa mürekkebi deposu. Stroke'lar vektörel nokta listesi olarak (`points` BLOB, kodek v1)
 * saklanır; raster görüntü üretilmez.
 */
class StrokeRepository(private val strokeDao: StrokeDao) {

    fun listByPage(pageId: PageId): List<Stroke> =
        strokeDao.listByPage(pageId).map { it.toModel() }

    fun countByPage(pageId: PageId): Int = strokeDao.countByPage(pageId)

    /** Yeni çizim için sıradaki `z` değeri (aynı sayfadaki en büyük `z` + 1). */
    fun nextZ(pageId: PageId): Int =
        (strokeDao.listByPage(pageId).maxOfOrNull { it.z } ?: -1) + 1

    fun save(stroke: Stroke) = strokeDao.insert(stroke.toEntity())

    /**
     * Son çizimi geri alır. Kayıt silinmez, `deleted_at` doldurulur; böylece ileride
     * yedek/geri alma geçmişi bozulmadan okunabilir.
     */
    fun undoLast(pageId: PageId, now: Long = System.currentTimeMillis()): Boolean {
        val last = strokeDao.listByPage(pageId).maxByOrNull { it.z } ?: return false
        strokeDao.softDelete(last.id, now)
        return true
    }

    /**
     * Arayüzde görünen belirli bir çizimi geri alır. Zaten silinmişse `false` döner; böylece
     * gecikmiş bir tıklama başka bir çizimi yanlışlıkla kaldırmaz.
     */
    fun undo(strokeId: StrokeId, now: Long = System.currentTimeMillis()): Boolean {
        val stroke = strokeDao.findById(strokeId) ?: return false
        if (stroke.deletedAt != null) return false
        strokeDao.softDelete(strokeId, now)
        return true
    }

    /**
     * Silgiyle silinen çizimleri tek işlemde işaretler. Zaten silinmiş çizimler etkilenmez;
     * dönen değer gerçekten silinen çizim sayısıdır.
     */
    fun delete(strokeIds: Collection<StrokeId>, now: Long = System.currentTimeMillis()): Int =
        if (strokeIds.isEmpty()) 0 else strokeDao.softDeleteAll(strokeIds.toList(), now)

    /** Silgiyle yapılan silmeyi geri alır; dönen değer geri getirilen çizim sayısıdır. */
    fun restore(strokeIds: Collection<StrokeId>): Int =
        if (strokeIds.isEmpty()) 0 else strokeDao.restoreAll(strokeIds.toList())

    /**
     * Taşınan çizimlerin noktalarını yazar; sınır kutusu ve nokta sayısı noktalardan türetilir.
     * Dönen değer güncellenen çizim sayısıdır.
     */
    fun updatePoints(strokes: List<Stroke>): Int {
        var updated = 0
        strokes.forEach { stroke ->
            updated += strokeDao.updateGeometry(
                id = stroke.id,
                points = stroke.points,
                pointCount = stroke.pointCount,
                bbox = stroke.bounds,
            )
        }
        return updated
    }
}
