package com.bulent.smartnote.core.database

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * v1 → v2 göç testi.
 *
 * v1 şeması kod tabanında artık bulunmadığı için (v1 tarihsel başlangıç şemasıdır) test
 * veritabanı elle, v1 sütunlarıyla oluşturulur; ardından Room v2 ile açılıp `MIGRATION_1_2`
 * çalıştırılır ve eski satırların korunduğu, yeni tabloların oluştuğu doğrulanır.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migration-1-2.db"

    @Test
    fun v1denV2yeGocVeriyiKorurVeAramaTablolariniEkler() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(dbName)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()

        val v1 = SQLiteDatabase.openOrCreateDatabase(file, null)
        v1.execSQL(
            "CREATE TABLE IF NOT EXISTS `notebook` (" +
                "`id` TEXT NOT NULL, `title` TEXT NOT NULL, `cover_ref` TEXT, `folder_id` TEXT, " +
                "`kind` TEXT NOT NULL, `is_encrypted` INTEGER NOT NULL, " +
                "`is_favorite` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
                "`updated_at` INTEGER NOT NULL, `deleted_at` INTEGER, PRIMARY KEY(`id`))",
        )
        v1.execSQL(
            "CREATE TABLE IF NOT EXISTS `page` (" +
                "`id` TEXT NOT NULL, `notebook_id` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                "`template_id` TEXT NOT NULL, `width_px` INTEGER NOT NULL, " +
                "`height_px` INTEGER NOT NULL, `camera_json` TEXT, " +
                "`version` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
                "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`notebook_id`) REFERENCES `notebook`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        v1.execSQL(
            "CREATE TABLE IF NOT EXISTS `layer` (" +
                "`id` TEXT NOT NULL, `page_id` TEXT NOT NULL, `z` INTEGER NOT NULL, " +
                "`is_locked` INTEGER NOT NULL, `opacity` REAL NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`page_id`) REFERENCES `page`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        v1.execSQL(
            "CREATE TABLE IF NOT EXISTS `stroke` (" +
                "`id` TEXT NOT NULL, `page_id` TEXT NOT NULL, `layer_id` TEXT NOT NULL, " +
                "`tool` TEXT NOT NULL, `color_argb` INTEGER NOT NULL, `width` REAL NOT NULL, " +
                "`opacity` REAL NOT NULL, `pressure_curve` TEXT, `points` BLOB NOT NULL, " +
                "`point_count` INTEGER NOT NULL, `bbox` BLOB, `z` INTEGER NOT NULL, " +
                "`deleted_at` INTEGER, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`page_id`) REFERENCES `page`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`layer_id`) REFERENCES `layer`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        v1.execSQL("CREATE INDEX IF NOT EXISTS `index_page_notebook_id_position` ON `page` (`notebook_id`, `position`)")
        v1.execSQL("CREATE INDEX IF NOT EXISTS `index_stroke_page_id_layer_id_z` ON `stroke` (`page_id`, `layer_id`, `z`)")
        v1.execSQL(
            "INSERT INTO `notebook` (`id`, `title`, `kind`, `is_encrypted`, `is_favorite`, " +
                "`created_at`, `updated_at`) VALUES ('nb-eski', 'Eski defter', 'paged', 0, 0, 1, 1)",
        )
        v1.version = 1
        v1.close()

        val db = SmartnoteDatabase.build(context, dbName)
        try {
            val migrated = db.notebookDao().findById(com.bulent.smartnote.core.model.NotebookId.of("nb-eski"))

            assertNotNull("v1 satırı göç sonrası kaybolmamalı", migrated)
            assertEquals("Eski defter", migrated!!.title)
            assertNull(migrated.archivedAt)

            val cursor = db.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type IN ('table','view') AND name IN " +
                    "('search_fts','search_doc','recognition_result','search_fts_content')",
            )
            val names = buildList {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
            cursor.close()

            assertEquals(
                "v2 tabloları eksik: $names",
                true,
                names.containsAll(listOf("search_fts", "search_doc", "recognition_result")),
            )
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }
}
