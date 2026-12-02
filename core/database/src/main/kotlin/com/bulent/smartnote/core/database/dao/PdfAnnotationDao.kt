package com.bulent.smartnote.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.bulent.smartnote.core.database.entity.PdfAnnotationEntity

@Dao
interface PdfAnnotationDao {

    @Query(
        "SELECT * FROM `pdf_annotation` WHERE `document_key` = :documentKey " +
            "ORDER BY `page_index` ASC, `z` ASC, `id` ASC",
    )
    fun listByDocument(documentKey: String): List<PdfAnnotationEntity>

    @Insert
    fun insert(annotation: PdfAnnotationEntity): Long

    @Query(
        "DELETE FROM `pdf_annotation` WHERE `document_key` = :documentKey " +
            "AND `page_index` = :pageIndex AND `z` = :z",
    )
    fun deleteOne(documentKey: String, pageIndex: Int, z: Int)

    @Query("DELETE FROM `pdf_annotation` WHERE `document_key` = :documentKey")
    fun deleteByDocument(documentKey: String)

    @Query("DELETE FROM `pdf_annotation`")
    fun deleteAll()
}
