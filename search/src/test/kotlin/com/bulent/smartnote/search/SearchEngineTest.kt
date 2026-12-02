package com.bulent.smartnote.search

import com.bulent.smartnote.core.database.entity.SearchDocEntity
import com.bulent.smartnote.core.database.entity.SearchFtsEntity
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.PageId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {

    private val pageId = PageId.of("page-1")
    private val dao = FakeSearchDao()
    private val engine = SearchEngine(dao)

    @Test
    fun sorguNormallestirilipOnekSorgusuKurulurVeSonucEslenir() {
        val region = Bounds(1f, 2f, 30f, 40f)
        val rowId = dao.insertFts(SearchFtsEntity(body = "fizik notları"))
        dao.insertDoc(
            SearchDocEntity(
                id = "doc-1",
                pageId = pageId,
                source = "ink",
                bbox = SearchRegionCodec.encode(region),
                ftsRowId = rowId,
            ),
        )

        val hit = engine.search("  FİZİK ").single()

        assertEquals("\"fizik\"*", dao.lastQuery)
        assertEquals(pageId, hit.pageId)
        assertEquals(SearchSource.INK, hit.source)
        assertEquals(region, hit.region)
        assertEquals("fizik", hit.snippet.substring(hit.highlights.single()))
    }

    @Test
    fun belgesiOlmayanFtsSatiriSonucUretmez() {
        dao.insertFts(SearchFtsEntity(body = "fizik"))

        assertTrue(engine.search("fizik").isEmpty())
    }

    @Test
    fun sonucSayisiSinirlanir() {
        repeat(3) { index ->
            val rowId = dao.insertFts(SearchFtsEntity(body = "fizik $index"))
            dao.insertDoc(
                SearchDocEntity(
                    id = "doc-$index",
                    pageId = PageId.of("page-$index"),
                    source = "ink",
                    ftsRowId = rowId,
                ),
            )
        }

        assertEquals(2, engine.search("fizik", limit = 2).size)
    }

    @Test
    fun bosSorguFtsSorgusuKurmaz() {
        dao.insertFts(SearchFtsEntity(body = "fizik"))

        assertTrue(engine.search(" , ; ").isEmpty())
        assertNull(dao.lastQuery)
    }
}
