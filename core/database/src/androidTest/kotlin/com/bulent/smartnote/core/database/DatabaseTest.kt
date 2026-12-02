package com.bulent.smartnote.core.database

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.core.database.entity.LayerEntity
import com.bulent.smartnote.core.database.entity.NotebookEntity
import com.bulent.smartnote.core.database.entity.PageEntity
import com.bulent.smartnote.core.database.entity.PdfAnnotationEntity
import com.bulent.smartnote.core.database.entity.SearchDocEntity
import com.bulent.smartnote.core.database.entity.SearchFtsEntity
import com.bulent.smartnote.core.database.entity.StrokeEntity
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.NotebookKind
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.Tool
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Bellek içi Room testleri: defter/sayfa/katman/stroke CRUD'u ve FTS4 yaz/oku/sil.
 * Enstrümantasyon testidir; cihaz veya emülatör gerektirir.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseTest {

    private lateinit var db: SmartnoteDatabase

    private val notebookId = NotebookId.of("nb-1")
    private val pageId = PageId.of("page-1")
    private val layerId = LayerId.of("layer-1")

    @Before
    fun setUp() {
        db = SmartnoteDatabase.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun notebook(title: String = "Fizik", updatedAt: Long = 10L) = NotebookEntity(
        id = notebookId,
        title = title,
        kind = NotebookKind.PAGED,
        createdAt = 1L,
        updatedAt = updatedAt,
    )

    private fun page(position: Int = 0) = PageEntity(
        id = pageId,
        notebookId = notebookId,
        position = position,
        templateId = "blank-a4",
        widthPx = 1323,
        heightPx = 1870,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun layer() = LayerEntity(id = layerId, pageId = pageId, z = 0)

    private fun strokes(count: Int = 1): List<StrokeEntity> = (0 until count).map { index ->
        val points = List(20) { i ->
            StrokePoint(
                x = i * 1.5f,
                y = i * -0.5f,
                pressure = 1000 * i,
                tiltX = -10,
                tiltY = 12,
                t = i * 8,
            )
        }
        StrokeEntity(
            id = StrokeId.of("stroke-$index"),
            pageId = pageId,
            layerId = layerId,
            tool = Tool.BALLPOINT,
            colorArgb = 0xFF1B1B1B.toInt(),
            width = 2.5f,
            points = points,
            pointCount = points.size,
            bbox = Bounds.of(points),
            z = index,
            createdAt = 1L,
        )
    }

    @Test
    fun defterKaydedilipGeriOkunur() {
        db.notebookDao().insert(notebook())

        val stored = db.notebookDao().findById(notebookId)

        assertNotNull(stored)
        assertEquals("Fizik", stored!!.title)
        assertEquals(NotebookKind.PAGED, stored.kind)
        assertNull(stored.archivedAt)
        assertEquals(1, db.notebookDao().listVisible().size)
    }

    @Test
    fun defterTuruVeritabaninaKucukHarfAnahtarlaYazilir() {
        db.notebookDao().insert(notebook())

        val cursor = db.openHelper.writableDatabase.query(
            "SELECT `kind` FROM `notebook` WHERE `id` = ?",
            arrayOf(notebookId.value),
        )
        cursor.moveToFirst()
        val storedKind = cursor.getString(0)
        cursor.close()

        assertEquals("paged", storedKind)
    }

    @Test
    fun defterGeriDonusumKutusunaTasinir() {
        db.notebookDao().insert(notebook())

        db.notebookDao().moveToTrash(notebookId, timestamp = 99L)

        assertTrue(db.notebookDao().listVisible().isEmpty())
        assertEquals(1, db.notebookDao().listTrash().size)
        assertEquals(99L, db.notebookDao().findById(notebookId)!!.deletedAt)
    }

    @Test
    fun sayfalarSirasinaGoreListelenir() {
        db.notebookDao().insert(notebook())
        db.pageDao().insert(page(position = 2))
        db.pageDao().insert(
            page(position = 1).copy(id = PageId.of("page-2")),
        )

        val pages = db.pageDao().listByNotebook(notebookId)

        assertEquals(listOf(1, 2), pages.map { it.position })
        assertEquals(3, db.pageDao().nextPosition(notebookId))
    }

    @Test
    fun strokeNoktalariKayipsizSaklanir() {
        db.notebookDao().insert(notebook())
        db.pageDao().insert(page())
        db.layerDao().insert(layer())
        val original = strokes().single()

        db.strokeDao().insert(original)
        val stored = db.strokeDao().findById(original.id)!!

        assertEquals(original.pointCount, stored.pointCount)
        assertEquals(original.points, stored.points)
        assertEquals(original.bbox, stored.bbox)
        assertEquals(Tool.BALLPOINT, stored.tool)
        assertEquals(1, db.strokeDao().countByPage(pageId))
    }

    @Test
    fun strokeSilininceSayilmaz() {
        db.notebookDao().insert(notebook())
        db.pageDao().insert(page())
        db.layerDao().insert(layer())
        val stroke = strokes().single()
        db.strokeDao().insert(stroke)

        db.strokeDao().softDelete(stroke.id, timestamp = 5L)

        assertEquals(0, db.strokeDao().countByPage(pageId))
        assertTrue(db.strokeDao().listByPage(pageId).isEmpty())
    }

    @Test
    fun ftsIleTurkceKelimeBulunur() {
        val rowId = db.searchDao().insertFts(SearchFtsEntity(body = "Mühendislik notları ve çizimler"))
        db.searchDao().insertDoc(
            SearchDocEntity(
                id = "doc-1",
                pageId = pageId,
                source = "ink",
                ftsRowId = rowId,
            ),
        )

        val hits = db.searchDao().matchFts("mühendislik")

        assertEquals(1, hits.size)
        assertEquals(rowId, hits.single().rowId)
        assertEquals(1, db.searchDao().docsByPage(pageId).size)
    }

    @Test
    fun ikiAramaKaydiAyriSatirOlurVeBirbiriniEzmez() {
        val firstRow = db.searchDao().insertFts(SearchFtsEntity(body = "mühendislik notu"))
        val secondRow = db.searchDao().insertFts(SearchFtsEntity(body = "hidrolik şema"))
        db.searchDao().insertDoc(
            SearchDocEntity(id = "doc-1", pageId = pageId, source = "ink", ftsRowId = firstRow),
        )
        db.searchDao().insertDoc(
            SearchDocEntity(id = "doc-2", pageId = pageId, source = "ink", ftsRowId = secondRow),
        )

        assertNotEquals("Her FTS satırı kendi rowid'sini almalı", firstRow, secondRow)
        assertEquals(1, db.searchDao().matchFts("mühendislik").size)
        assertEquals(1, db.searchDao().matchFts("hidrolik").size)
        assertEquals(2, db.searchDao().docsByPage(pageId).size)
    }

    @Test
    fun ayniKelimeyiIcerenIkiKayitBirlikteBulunur() {
        val first = db.searchDao().insertFts(SearchFtsEntity(body = "mühendislik hidrolik"))
        val second = db.searchDao().insertFts(SearchFtsEntity(body = "mühendislik elektrik"))

        val hits = db.searchDao().matchFts("mühendislik")

        assertEquals(setOf(first, second), hits.map { it.rowId }.toSet())
    }

    @Test
    fun ftsSatiriSilininceSonucDuser() {
        val rowId = db.searchDao().insertFts(SearchFtsEntity(body = "hidrolik pompa debisi"))
        db.searchDao().insertDoc(
            SearchDocEntity(id = "doc-1", pageId = pageId, source = "ink", ftsRowId = rowId),
        )

        db.searchDao().deleteDocByFtsRowId(rowId)
        db.searchDao().deleteFtsRow(rowId)

        assertTrue(db.searchDao().matchFts("hidrolik").isEmpty())
        assertTrue(db.searchDao().docsByPage(pageId).isEmpty())
    }

    @Test
    fun ayniKokSozcukTamKelimedeBulunmaz() {
        db.searchDao().insertFts(SearchFtsEntity(body = "toplantı notu"))

        assertTrue(db.searchDao().matchFts("toplantılar").isEmpty())
        assertEquals(1, db.searchDao().matchFts("toplantı").size)
    }

    @Test
    fun pdfAciklamalariBelgeyeGoreSaklanirVeSilinir() {
        val points = listOf(
            StrokePoint(x = 12.5f, y = 34.5f, pressure = 700, t = 0),
            StrokePoint(x = 56.5f, y = 78.5f, pressure = 900, t = 20),
        )
        db.pdfAnnotationDao().insert(
            PdfAnnotationEntity(
                documentKey = "sha-abc",
                pageIndex = 0,
                z = 0,
                colorArgb = 0xFF000000.toInt(),
                widthPoints = 3f,
                opacity = 1f,
                points = points,
                updatedAt = 1L,
            ),
        )
        db.pdfAnnotationDao().insert(
            PdfAnnotationEntity(
                documentKey = "sha-abc",
                pageIndex = 0,
                z = 1,
                colorArgb = 0xFFFF0000.toInt(),
                widthPoints = 5f,
                opacity = 0.8f,
                points = points,
                updatedAt = 2L,
            ),
        )
        db.pdfAnnotationDao().insert(
            PdfAnnotationEntity(
                documentKey = "sha-def",
                pageIndex = 0,
                z = 0,
                colorArgb = 0xFF00FF00.toInt(),
                widthPoints = 2f,
                opacity = 1f,
                points = points,
                updatedAt = 3L,
            ),
        )

        val stored = db.pdfAnnotationDao().listByDocument("sha-abc")

        assertEquals(2, stored.size)
        assertEquals(listOf(0, 1), stored.map { it.z })
        assertEquals(points, stored[0].points)
        assertEquals(3f, stored[0].widthPoints, 0.001f)
        assertEquals(1, db.pdfAnnotationDao().listByDocument("sha-def").size)

        db.pdfAnnotationDao().deleteOne("sha-abc", pageIndex = 0, z = 1)
        assertEquals(listOf(0), db.pdfAnnotationDao().listByDocument("sha-abc").map { it.z })

        db.pdfAnnotationDao().deleteByDocument("sha-abc")
        assertTrue(db.pdfAnnotationDao().listByDocument("sha-abc").isEmpty())
        assertEquals(1, db.pdfAnnotationDao().listByDocument("sha-def").size)
    }
}
