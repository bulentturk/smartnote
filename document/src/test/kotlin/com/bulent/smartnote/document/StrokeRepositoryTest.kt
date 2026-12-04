package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.StrokeDao
import com.bulent.smartnote.core.database.entity.StrokeEntity
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeRepositoryTest {

    private val pageId = PageId.of("page-1")
    private val layerId = LayerId.of("layer-1")
    private val dao = FakeStrokeDao()
    private val repository = StrokeRepository(dao)

    private fun stroke(z: Int, id: String = "stroke-$z"): Stroke = Stroke(
        id = StrokeId.of(id),
        pageId = pageId,
        layerId = layerId,
        tool = BrushPreset.ballpoint().tool,
        colorArgb = BrushPreset.ballpoint().colorArgb,
        widthPx = 2.5f,
        points = listOf(
            StrokePoint(x = 1f, y = 2f, pressure = 1000),
            StrokePoint(x = 30f, y = 40f, pressure = 2000, t = 10),
        ),
        z = z,
    )

    @Test
    fun kaydedilenStrokeAyniNoktalarlaGeriOkunur() {
        val original = stroke(z = 0)

        repository.save(original)
        val loaded = repository.listByPage(pageId).single()

        assertEquals(original.id, loaded.id)
        assertEquals(original.points, loaded.points)
        assertEquals(original.widthPx, loaded.widthPx, 0.001f)
        assertEquals(original.tool, loaded.tool)
        assertEquals(1, repository.countByPage(pageId))
    }

    @Test
    fun nextZSayfadakiEnguncelZiyiIzler() {
        assertEquals(0, repository.nextZ(pageId))

        repository.save(stroke(z = 0))
        repository.save(stroke(z = 1))

        assertEquals(2, repository.nextZ(pageId))
    }

    @Test
    fun geriAlSonCizimiKaldirirVeSayfayiBosaltir() {
        repository.save(stroke(z = 0))
        repository.save(stroke(z = 1))

        assertTrue(repository.undoLast(pageId))
        assertEquals(1, repository.countByPage(pageId))
        assertEquals(0, repository.listByPage(pageId).single().z)

        assertTrue(repository.undoLast(pageId))
        assertEquals(0, repository.countByPage(pageId))

        assertFalse(repository.undoLast(pageId))
    }

    @Test
    fun geriAlBelirliCizimiKaldirirVeIkinciKezYapmaz() {
        repository.save(stroke(z = 0))
        repository.save(stroke(z = 1))

        assertTrue(repository.undo(StrokeId.of("stroke-1")))
        assertEquals(listOf(0), repository.listByPage(pageId).map { it.z })
        assertFalse(repository.undo(StrokeId.of("stroke-1")))
        assertEquals(1, repository.countByPage(pageId))
    }

    @Test
    fun silgiSecilenCizimleriToplucaVeTekIslemdeSilinir() {
        repository.save(stroke(z = 1))
        repository.save(stroke(z = 2))
        repository.save(stroke(z = 3))

        val deleted = repository.delete(
            listOf(StrokeId.of("stroke-1"), StrokeId.of("stroke-3"), StrokeId.of("yok")),
        )

        assertEquals(2, deleted)
        assertEquals(listOf(2), repository.listByPage(pageId).map { it.z })
    }

    @Test
    fun silinenCizimlerGeriGetirilebilir() {
        repository.save(stroke(z = 1))
        repository.save(stroke(z = 2))
        val ids = listOf(StrokeId.of("stroke-1"), StrokeId.of("stroke-2"))
        repository.delete(ids)
        assertEquals(0, repository.countByPage(pageId))

        assertEquals(2, repository.restore(ids))
        assertEquals(listOf(1, 2), repository.listByPage(pageId).map { it.z })
    }

    @Test
    fun tasinanCiziminNoktalariVeSinirKutusuGuncellenir() {
        repository.save(stroke(z = 1))
        val original = repository.listByPage(pageId).single()
        val moved = original.copy(
            points = original.points.map { it.copy(x = it.x + 50f, y = it.y + 25f) },
        )

        assertEquals(1, repository.updatePoints(listOf(moved)))

        val stored = repository.listByPage(pageId).single()
        assertEquals(moved.points, stored.points)
        assertEquals(moved.bounds, dao.rows.getValue(moved.id).bbox)
    }

    @Test
    fun silinmisCiziminNoktalariGuncellenmez() {
        repository.save(stroke(z = 1))
        val original = repository.listByPage(pageId).single()
        repository.delete(listOf(original.id))

        assertEquals(0, repository.updatePoints(listOf(original)))
    }

    @Test
    fun geriAlinanCizimSilinmezIsaretlenir() {
        repository.save(stroke(z = 0))

        repository.undoLast(pageId)

        assertTrue(dao.rows.values.single().deletedAt != null)
    }
}

private class FakeStrokeDao : StrokeDao {
    val rows = linkedMapOf<StrokeId, StrokeEntity>()

    override fun insert(stroke: StrokeEntity) {
        rows[stroke.id] = stroke
    }

    override fun insertAll(strokes: List<StrokeEntity>) {
        strokes.forEach { rows[it.id] = it }
    }

    override fun listByPage(pageId: PageId): List<StrokeEntity> = rows.values
        .filter { it.pageId == pageId && it.deletedAt == null }
        .sortedWith(compareBy({ it.layerId.value }, { it.z }))

    override fun findById(id: StrokeId): StrokeEntity? = rows[id]

    override fun countByPage(pageId: PageId): Int =
        rows.values.count { it.pageId == pageId && it.deletedAt == null }

    override fun softDelete(id: StrokeId, timestamp: Long) {
        rows[id]?.let { rows[id] = it.copy(deletedAt = timestamp) }
    }

    override fun softDeleteAll(ids: List<StrokeId>, timestamp: Long): Int {
        var affected = 0
        ids.forEach { id ->
            val row = rows[id]
            if (row != null && row.deletedAt == null) {
                rows[id] = row.copy(deletedAt = timestamp)
                affected++
            }
        }
        return affected
    }

    override fun updateGeometry(
        id: StrokeId,
        points: List<StrokePoint>,
        pointCount: Int,
        bbox: Bounds?,
    ): Int {
        val row = rows[id] ?: return 0
        if (row.deletedAt != null) return 0
        rows[id] = row.copy(points = points, pointCount = pointCount, bbox = bbox)
        return 1
    }

    override fun restoreAll(ids: List<StrokeId>): Int {
        var affected = 0
        ids.forEach { id ->
            val row = rows[id]
            if (row != null && row.deletedAt != null) {
                rows[id] = row.copy(deletedAt = null)
                affected++
            }
        }
        return affected
    }
}
