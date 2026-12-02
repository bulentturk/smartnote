package com.bulent.smartnote.document

import com.bulent.smartnote.core.database.dao.RecognitionDao
import com.bulent.smartnote.core.database.entity.RecognitionResultEntity
import com.bulent.smartnote.core.model.PageId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecognitionRepositoryTest {

    private val pageId = PageId.of("page-1")
    private val dao = FakeRecognitionDao()
    private val repository = RecognitionRepository(dao)

    @Test
    fun kayitDilVeGuvenleBirlikteSaklanir() {
        repository.save(
            pageId = pageId,
            text = "merhaba dünya",
            languageTag = "tr-TR",
            strokeIds = listOf("s1", "s2"),
            confidence = 0.9,
            recognizerVersion = "fake-recognizer-1",
            now = 100L,
        )

        val loaded = repository.latest(pageId)!!
        assertEquals("merhaba dünya", loaded.text)
        assertEquals("tr-TR", loaded.languageTag)
        assertEquals(0.9, loaded.confidence!!, 0.001)
        assertEquals("fake-recognizer-1", loaded.recognizerVersion)
        assertEquals("s1,s2", dao.rows.single().strokeIds)
    }

    @Test
    fun enSonKayitCreatedAtIleSecilir() {
        repository.save(pageId, "ilk", "tr-TR", recognizerVersion = "v1", now = 10L)
        repository.save(pageId, "son", "tr-TR", recognizerVersion = "v1", now = 20L)

        assertEquals("son", repository.latest(pageId)!!.text)
        assertEquals(listOf("ilk", "son"), repository.listByPage(pageId).map { it.text })
    }

    @Test
    fun sayfaSonuclariSilininceEnSonKayitKalmaz() {
        repository.save(pageId, "eski", "tr-TR", recognizerVersion = "v1", now = 10L)

        repository.deleteByPage(pageId)

        assertNull(repository.latest(pageId))
        assertEquals(0, repository.listByPage(pageId).size)
    }

    @Test
    fun baskaSayfaninKaydiKarismaz() {
        repository.save(pageId, "bu sayfa", "tr-TR", recognizerVersion = "v1", now = 10L)
        repository.save(
            PageId.of("page-2"),
            "başka sayfa",
            "en-US",
            recognizerVersion = "v1",
            now = 20L,
        )

        assertEquals("bu sayfa", repository.latest(pageId)!!.text)
        assertNull(repository.latest(PageId.of("page-3")))
    }
}

private class FakeRecognitionDao : RecognitionDao {
    val rows = mutableListOf<RecognitionResultEntity>()

    override fun insert(result: RecognitionResultEntity) {
        rows.removeAll { it.id == result.id }
        rows += result
    }

    override fun listByPage(pageId: PageId): List<RecognitionResultEntity> =
        rows.filter { it.pageId == pageId }.sortedBy { it.createdAt }

    override fun deleteByPage(pageId: PageId) {
        rows.removeAll { it.pageId == pageId }
    }
}
