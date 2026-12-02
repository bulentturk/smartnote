package com.bulent.smartnote.search

import com.bulent.smartnote.core.database.dao.SearchDao
import com.bulent.smartnote.core.database.entity.SearchDocEntity
import com.bulent.smartnote.core.database.entity.SearchFtsEntity
import com.bulent.smartnote.core.model.PageId

class FakeSearchDao : SearchDao {

    val ftsRows = mutableListOf<SearchFtsEntity>()
    val docs = mutableListOf<SearchDocEntity>()

    var lastQuery: String? = null
        private set

    private var nextRowId = 1L

    override fun insertFts(entity: SearchFtsEntity): Long {
        val stored = entity.copy(rowId = nextRowId++)
        ftsRows += stored
        return stored.rowId
    }

    override fun insertDoc(doc: SearchDocEntity) {
        docs += doc
    }

    override fun matchFts(query: String): List<SearchFtsEntity> {
        lastQuery = query
        return ftsRows.toList()
    }

    override fun docsByPage(pageId: PageId): List<SearchDocEntity> =
        docs.filter { it.pageId == pageId }

    override fun docByFtsRowId(ftsRowId: Long): SearchDocEntity? =
        docs.firstOrNull { it.ftsRowId == ftsRowId }

    override fun deleteDocById(id: String) {
        docs.removeAll { it.id == id }
    }

    override fun deleteDocByFtsRowId(ftsRowId: Long) {
        docs.removeAll { it.ftsRowId == ftsRowId }
    }

    override fun deleteFtsRow(rowId: Long) {
        ftsRows.removeAll { it.rowId == rowId }
    }

    override fun deleteDocsByPage(pageId: PageId) {
        docs.removeAll { it.pageId == pageId }
    }
}
