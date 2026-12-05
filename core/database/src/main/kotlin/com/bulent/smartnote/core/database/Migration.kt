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
/**
 * Şema v2 → v3.
 *
 * v3: `pdf_annotation` tablosu — PDF içerik parmak izi, sayfa indeksi ve z sırasıyla vektörel
 * açıklamalar. Açıklama noktaları `StrokePointCodec` BLOB'udur; mevcut tablolar değişmez.
 */
/**
 * Şema v6 → v7.
 *
 * v7: `folder` tablosu — iç içe klasörler `parent_id` ile kurulur. Defterlerin
 * `folder_id` sütunu v1'den beri var; bu göç yalnızca sütunun işaret ettiği tabloyu ekler.
 */
val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `folder` (" +
                "`id` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`parent_id` TEXT, " +
                "`created_at` INTEGER NOT NULL, " +
                "`updated_at` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
    }
}

val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `page` ADD COLUMN `planner_date` INTEGER")
        // Eski plan sayfaları etiketlerini oluşturma anından türetiyordu; göçte bu an korunur.
        database.execSQL(
            "UPDATE `page` SET `planner_date` = `created_at` " +
                "WHERE `template_id` IN ('daily-planner-a4', 'weekly-planner-a4')",
        )
    }
}

val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `page` ADD COLUMN `background_ref` TEXT")
    }
}

val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE `page` ADD COLUMN `typed_text` TEXT")
    }
}

val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `pdf_annotation` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`document_key` TEXT NOT NULL, " +
                "`page_index` INTEGER NOT NULL, " +
                "`z` INTEGER NOT NULL, " +
                "`color_argb` INTEGER NOT NULL, " +
                "`width_points` REAL NOT NULL, " +
                "`opacity` REAL NOT NULL, " +
                "`points` BLOB NOT NULL, " +
                "`updated_at` INTEGER NOT NULL)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_pdf_annotation_document_key_page_index_z` " +
                "ON `pdf_annotation` (`document_key`, `page_index`, `z`)",
        )
    }
}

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
