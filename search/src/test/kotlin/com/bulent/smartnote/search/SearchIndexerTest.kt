package com.bulent.smartnote.search

import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.PageId
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchIndexerTest {

    private val pageId = PageId.of("page-1")
    private val dao = FakeSearchDao()
    private val indexer = SearchIndexer(dao)

    @Test
    fun metinNormallestirilerekIndekslenir() {
        val region = Bounds(left = 10f, top = 20f, right = 110f, bottom = 60f)

        indexer.index(
            SearchDocument(
                pageId = pageId,
                text = "  Mühendislik\tNotu ",
                region = region,
            ),
        )

        assertEquals("mühendislik notu", dao.ftsRows.single().body)
        assertEquals("ink", dao.docs.single().source)
        assertEquals(region, SearchRegionCodec.decode(dao.docs.single().bbox))
    }

    @Test
    fun bosMetinIndekslenmez() {
        indexer.index(SearchDocument(pageId = pageId, text = "   "))

        assertEquals(0, dao.ftsRows.size)
        assertEquals(0, dao.docs.size)
    }

    @Test
    fun kaynakYenileninceEskiBelgeSilinirDigerKaynakKalir() {
        indexer.index(SearchDocument(pageId = pageId, text = "eski tanıma", source = SearchSource.INK))
        indexer.index(SearchDocument(pageId = pageId, text = "klavye metni", source = SearchSource.TYPED))

        indexer.replaceSource(
            pageId = pageId,
            source = SearchSource.INK,
            text = "yeni tanıma",
        )

        assertEquals(
            listOf("klavye metni", "yeni tanıma"),
            dao.ftsRows.map { it.body },
        )
        assertEquals(2, dao.docs.size)
    }

    @Test
    fun sayfaKaldirilincaBelgelerVeFtsSatirlariSilinir() {
        indexer.index(SearchDocument(pageId = pageId, text = "fizik"))
        indexer.index(SearchDocument(pageId = PageId.of("page-2"), text = "kimya"))

        indexer.removePage(pageId)

        assertEquals(listOf("kimya"), dao.ftsRows.map { it.body })
        assertEquals(1, dao.docs.size)
        assertEquals(PageId.of("page-2"), dao.docs.single().pageId)
    }
}
