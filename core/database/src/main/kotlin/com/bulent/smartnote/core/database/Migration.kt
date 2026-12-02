package com.bulent.smartnote.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Şema v1 → v2.
 *
 * v1: `notebook`, `page`, `layer`, `stroke`.
 * v2: `notebook.archived_at` sütunu + `recognition_result`, `search_doc` ve `search_fts` (FTS4).
 *
 * Göç yalnızca şemayı değiştirir; mevcut satırlar korunur.
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `notebook` ADD COLUMN `archived_at` INTEGER")

        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `recognition_result` (" +
                "`id` TEXT NOT NULL, " +
                "`page_id` TEXT NOT NULL, " +
                "`stroke_ids` TEXT NOT NULL, " +
                "`text` TEXT NOT NULL, " +
                "`language_tag` TEXT NOT NULL, " +
                "`confidence` REAL, " +
                "`is_user_edited` INTEGER NOT NULL, " +
                "`bbox` BLOB, " +
                "`recognizer_ver` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL, " +
                "`updated_at` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`page_id`) REFERENCES `page`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_recognition_result_page_id` " +
                "ON `recognition_result` (`page_id`)",
        )

        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `search_doc` (" +
                "`id` TEXT NOT NULL, " +
                "`page_id` TEXT NOT NULL, " +
                "`source` TEXT NOT NULL, " +
                "`block_id` TEXT, " +
                "`bbox` BLOB, " +
                "`fts_rowid` INTEGER, " +
                "PRIMARY KEY(`id`))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_search_doc_page_id` ON `search_doc` (`page_id`)",
        )

        database.execSQL(
            "CREATE VIRTUAL TABLE IF NOT EXISTS `search_fts` USING FTS4(`body` TEXT NOT NULL, tokenize=unicode61)",
        )
    }
}
