package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.PdfAnnotationDao
import com.bulent.smartnote.core.database.entity.PdfAnnotationEntity
import com.bulent.smartnote.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfAnnotationRepositoryTest {

    private val dao = FakePdfAnnotationDao()
    private val repository = PdfAnnotationRepository(dao, now = { 42L })

    private fun record(
        documentKey: String = "sha-abc",
        pageIndex: Int = 0,
        z: Int = 0,
        widthPoints: Float = 3.5f,
    ) = PdfAnnotationRecord(
        documentKey = documentKey,
        pageIndex = pageIndex,
        z = z,
        colorArgb = 0xFF102030.toInt(),
        widthPoints = widthPoints,
        opacity = 0.9f,
        points = listOf(
            StrokePoint(x = 10f, y = 20f, pressure = 800, t = 5),
            StrokePoint(x = 30f, y = 40f, pressure = 900, t = 15),
        ),
    )

    @Test
    fun aciklamaNoktalariVeStiliyleSaklanir() {
        repository.add(record())

        val loaded = repository.forDocument("sha-abc").single()

        assertEquals(0, loaded.pageIndex)
        assertEquals(0, loaded.z)
        assertEquals(3.5f, loaded.widthPoints, 0.001f)
        assertEquals(0.9f, loaded.opacity, 0.001f)
        assertEquals(0xFF102030.toInt(), loaded.colorArgb)
        assertEquals(2, loaded.points.size)
        assertEquals(10f, loaded.points[0].x, 0.001f)
        assertEquals(900, loaded.points[1].pressure)
        assertEquals(42L, dao.rows.single().updatedAt)
    }

    @Test
    fun sayfalarVeCizimSirasiKorunur() {
        repository.add(record(pageIndex = 1, z = 1))
        repository.add(record(pageIndex = 0, z = 1))
        repository.add(record(pageIndex = 0, z = 0))

        val loaded = repository.forDocument("sha-abc")

        assertEquals(listOf(0, 0, 1), loaded.map { it.pageIndex })
        assertEquals(listOf(0, 1, 1), loaded.map { it.z })
    }

    @Test
    fun aciklamaSilininceListedenDuser() {
        repository.add(record(pageIndex = 0, z = 0))
        repository.add(record(pageIndex = 0, z = 1))

        repository.remove("sha-abc", pageIndex = 0, z = 1)

        assertEquals(listOf(0), repository.forDocument("sha-abc").map { it.z })
    }

    @Test
    fun baskaBelgeninAciklamasiKarismaz() {
        repository.add(record(documentKey = "sha-abc"))
        repository.add(record(documentKey = "sha-def"))

        assertEquals(1, repository.forDocument("sha-abc").size)
        assertEquals(1, repository.forDocument("sha-def").size)

        repository.clear("sha-abc")

        assertTrue(repository.forDocument("sha-abc").isEmpty())
        assertEquals(1, repository.forDocument("sha-def").size)
    }
}

private class FakePdfAnnotationDao : PdfAnnotationDao {
    val rows = mutableListOf<PdfAnnotationEntity>()
    private var nextId = 1L

    override fun listByDocument(documentKey: String): List<PdfAnnotationEntity> =
        rows.filter { it.documentKey == documentKey }
            .sortedWith(compareBy({ it.pageIndex }, { it.z }, { it.id }))

    override fun insert(annotation: PdfAnnotationEntity): Long {
        val id = nextId++
        rows += annotation.copy(id = id)
        return id
    }

    override fun deleteOne(documentKey: String, pageIndex: Int, z: Int) {
        rows.removeAll {
            it.documentKey == documentKey && it.pageIndex == pageIndex && it.z == z
        }
    }

    override fun deleteByDocument(documentKey: String) {
        rows.removeAll { it.documentKey == documentKey }
    }

    override fun deleteAll() {
        rows.clear()
    }
}
