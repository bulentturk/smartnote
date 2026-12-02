package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bulent.smartnote.core.database.entity.SearchDocEntity
import com.bulent.smartnote.core.database.entity.SearchFtsEntity
import com.bulent.smartnote.core.model.PageId

@Dao
interface SearchDao {

    /** FTS satırını yazar ve `rowid`'i döndürür. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertFts(entity: SearchFtsEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertDoc(doc: SearchDocEntity)

    /** `unicode61` tokenizer'ı ile kelime eşlemesi. */
    @Query(
        "SELECT `rowid`, `body` FROM `search_fts` WHERE `search_fts` MATCH :query ORDER BY `rowid` ASC",
    )
    fun matchFts(query: String): List<SearchFtsEntity>

    @Query("SELECT * FROM `search_doc` WHERE `page_id` = :pageId")
    fun docsByPage(pageId: PageId): List<SearchDocEntity>

    @Query("SELECT * FROM `search_doc` WHERE `fts_rowid` = :ftsRowId LIMIT 1")
    fun docByFtsRowId(ftsRowId: Long): SearchDocEntity?

    @Query("DELETE FROM `search_doc` WHERE `id` = :id")
    fun deleteDocById(id: String)

    @Query("DELETE FROM `search_doc` WHERE `fts_rowid` = :ftsRowId")
    fun deleteDocByFtsRowId(ftsRowId: Long)

    @Query("DELETE FROM `search_fts` WHERE `rowid` = :rowId")
    fun deleteFtsRow(rowId: Long)

    @Query("DELETE FROM `search_doc` WHERE `page_id` = :pageId")
    fun deleteDocsByPage(pageId: PageId)
}
