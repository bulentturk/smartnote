package com.bulent.smartnote.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.PrimaryKey

/**
 * `search_fts` FTS4 tablosu (bkz. docs/DATA-MODEL.md §4).
 *
 * `unicode61` tokenizer'ı kullanılır; Türkçe küçük/büyük harf eşlemesi (I/ı, İ/i) S7'de
 * Türkçe normalizasyonu ile ele alınır.
 */
@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "search_fts")
data class SearchFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long = 0,
    @ColumnInfo(name = "body") val body: String,
)
