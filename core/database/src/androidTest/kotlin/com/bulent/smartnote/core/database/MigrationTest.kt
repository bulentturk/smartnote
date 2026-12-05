package com.bulent.smartnote.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.StrokePointCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * v1 → v2 göç testi.
 *
 * `MigrationTestHelper` kullanır: veritabanı önce **şema dosyasından** (`schemas/…/1.json`) v1
 * olarak oluşturulur, ardından `MIGRATION_1_2` çalıştırılır ve Room göç sonucu şemayı
 * `2.json` ile karşılaştırır. Şema uyuşmazsa test düşer; böylece göçün elle yazılmış SQL'i
 * Room'un beklediği şemayla doğrulanır.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migration-1-2.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SmartnoteDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun v1denV2yeGocVeriyiKorurVeRoomSemaDogrulamasiGecer() {
        helper.createDatabase(dbName, 1).use { v1 ->
            v1.execSQL(
                "INSERT INTO `notebook` (`id`, `title`, `kind`, `is_encrypted`, `is_favorite`, " +
                    "`created_at`, `updated_at`) VALUES ('nb-eski', 'Eski defter', 'paged', 0, 0, 1, 1)",
            )
        }

        // Şema doğrulaması burada: Room, göç sonrası şemayı 2.json ile karşılaştırır.
        val migrated = helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2)

        migrated.query(
            "SELECT `title`, `archived_at` FROM `notebook` WHERE `id` = 'nb-eski'",
        ).use { cursor ->
            assertTrue("v1 satırı göç sonrası korunmalı", cursor.moveToFirst())
            assertEquals("Eski defter", cursor.getString(0))
            assertTrue("archived_at boş olmalı", cursor.isNull(1))
        }

        migrated.query(
            "SELECT `name` FROM `sqlite_master` WHERE `type` = 'table' " +
                "AND `name` IN ('search_fts','search_doc','recognition_result')",
        ).use { cursor ->
            val names = buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
            assertEquals(
                setOf("search_fts", "search_doc", "recognition_result"),
                names.toSet(),
            )
        }
    }

    @Test
    fun v6danV7yeGocKlasorTablosunuEklerVeVeriyiKorur() {
        val name = "migration-6-7.db"
        helper.createDatabase(name, 6).use { v6 ->
            v6.execSQL(
                "INSERT INTO `notebook` (`id`, `title`, `kind`, `is_encrypted`, `is_favorite`, " +
                    "`created_at`, `updated_at`) VALUES ('nb-eski', 'Eski defter', 'paged', 0, 0, 1, 1)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 7, true, MIGRATION_6_7)

        migrated.query(
            "SELECT `title` FROM `notebook` WHERE `id` = 'nb-eski'",
        ).use { cursor ->
            assertTrue("v6 defteri göç sonrası korunmalı", cursor.moveToFirst())
            assertEquals("Eski defter", cursor.getString(0))
        }

        migrated.execSQL(
            "INSERT INTO `folder` (`id`, `title`, `parent_id`, `created_at`, `updated_at`) " +
                "VALUES ('f-alt', 'Alt', 'f-ust', 20, 20)",
        )
        migrated.execSQL(
            "INSERT INTO `folder` (`id`, `title`, `parent_id`, `created_at`, `updated_at`) " +
                "VALUES ('f-ust', 'Üst', NULL, 10, 10)",
        )
        migrated.query(
            "SELECT `title`, `parent_id` FROM `folder` ORDER BY `created_at`",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Üst", cursor.getString(0))
            assertTrue("Kök klasörün parent_id boş olmalı", cursor.isNull(1))
            assertTrue(cursor.moveToNext())
            assertEquals("Alt", cursor.getString(0))
            assertEquals("f-ust", cursor.getString(1))
        }
    }

    @Test
    fun v5denV6yeGocPlanTarihiniKorurVePlanSutununuEkler() {
        val name = "migration-5-6.db"
        helper.createDatabase(name, 5).use { v5 ->
            v5.execSQL(
                "INSERT INTO `notebook` (`id`, `title`, `kind`, `is_encrypted`, `is_favorite`, " +
                    "`created_at`, `updated_at`) VALUES ('nb-eski', 'Eski defter', 'paged', 0, 0, 1, 1)",
            )
            v5.execSQL(
                "INSERT INTO `page` (`id`, `notebook_id`, `position`, `template_id`, `width_px`, " +
                    "`height_px`, `version`, `created_at`, `updated_at`) " +
                    "VALUES ('p-plan', 'nb-eski', 0, 'daily-planner-a4', 1323, 1870, 1, 111, 111)",
            )
            v5.execSQL(
                "INSERT INTO `page` (`id`, `notebook_id`, `position`, `template_id`, `width_px`, " +
                    "`height_px`, `version`, `created_at`, `updated_at`) " +
                    "VALUES ('p-bos', 'nb-eski', 1, 'blank-a4', 1323, 1870, 1, 222, 222)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 6, true, MIGRATION_5_6)

        migrated.query(
            "SELECT `planner_date` FROM `page` WHERE `id` = 'p-plan'",
        ).use { cursor ->
            assertTrue("Plan sayfası göç sonrası korunmalı", cursor.moveToFirst())
            assertEquals(111L, cursor.getLong(0))
        }
        migrated.query(
            "SELECT `planner_date` FROM `page` WHERE `id` = 'p-bos'",
        ).use { cursor ->
            assertTrue("Boş sayfa göç sonrası korunmalı", cursor.moveToFirst())
            assertTrue("Boş sayfanın plan tarihi boş olmalı", cursor.isNull(0))
        }
    }

    @Test
    fun v4denV5eGocSayfayiKorurVeZeminSutununuEkler() {
        val name = "migration-4-5.db"
        helper.createDatabase(name, 4).use { v4 ->
            v4.execSQL(
                "INSERT INTO `notebook` (`id`, `title`, `kind`, `is_encrypted`, `is_favorite`, " +
                    "`created_at`, `updated_at`) VALUES ('nb-eski', 'Eski defter', 'paged', 0, 0, 1, 1)",
            )
            v4.execSQL(
                "INSERT INTO `page` (`id`, `notebook_id`, `position`, `template_id`, `width_px`, " +
                    "`height_px`, `version`, `created_at`, `updated_at`, `typed_text`) " +
                    "VALUES ('p-eski', 'nb-eski', 0, 'blank-a4', 1323, 1870, 1, 1, 1, 'not')",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 5, true, MIGRATION_4_5)

        migrated.query(
            "SELECT `typed_text`, `background_ref` FROM `page` WHERE `id` = 'p-eski'",
        ).use { cursor ->
            assertTrue("v4 sayfası göç sonrası korunmalı", cursor.moveToFirst())
            assertEquals("not", cursor.getString(0))
            assertTrue("background_ref eski sayfada boş olmalı", cursor.isNull(1))
        }

        migrated.execSQL(
            "UPDATE `page` SET `background_ref` = '/files/imports/p.png' WHERE `id` = 'p-eski'",
        )
        migrated.query(
            "SELECT `background_ref` FROM `page` WHERE `id` = 'p-eski'",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("/files/imports/p.png", cursor.getString(0))
        }
    }

    @Test
    fun v3denV4eGocSayfayiKorurVeYaziliMetinSutununuEkler() {
        val name = "migration-3-4.db"
        helper.createDatabase(name, 3).use { v3 ->
            v3.execSQL(
                "INSERT INTO `notebook` (`id`, `title`, `kind`, `is_encrypted`, `is_favorite`, " +
                    "`created_at`, `updated_at`) VALUES ('nb-eski', 'Eski defter', 'paged', 0, 0, 1, 1)",
            )
            v3.execSQL(
                "INSERT INTO `page` (`id`, `notebook_id`, `position`, `template_id`, `width_px`, " +
                    "`height_px`, `version`, `created_at`, `updated_at`) " +
                    "VALUES ('p-eski', 'nb-eski', 0, 'blank-a4', 1323, 1870, 1, 1, 1)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 4, true, MIGRATION_3_4)

        migrated.query(
            "SELECT `id`, `typed_text` FROM `page` WHERE `id` = 'p-eski'",
        ).use { cursor ->
            assertTrue("v3 sayfası göç sonrası korunmalı", cursor.moveToFirst())
            assertEquals("p-eski", cursor.getString(0))
            assertTrue("typed_text eski sayfada boş olmalı", cursor.isNull(1))
        }

        migrated.execSQL("UPDATE `page` SET `typed_text` = 'hızlı not' WHERE `id` = 'p-eski'")
        migrated.query(
            "SELECT `typed_text` FROM `page` WHERE `id` = 'p-eski'",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("hızlı not", cursor.getString(0))
        }
    }

    @Test
    fun v2denV3eGocEskiVeriyiKorurVePdfAciklamasiTablosunuEkler() {
        val name = "migration-2-3.db"
        helper.createDatabase(name, 2).use { v2 ->
            v2.execSQL(
                "INSERT INTO `notebook` (`id`, `title`, `kind`, `is_encrypted`, `is_favorite`, " +
                    "`created_at`, `updated_at`) VALUES ('nb-eski', 'Eski defter', 'paged', 0, 0, 1, 1)",
            )
            v2.execSQL(
                "INSERT INTO `page` (`id`, `notebook_id`, `position`, `template_id`, `width_px`, " +
                    "`height_px`, `version`, `created_at`, `updated_at`) " +
                    "VALUES ('p-eski', 'nb-eski', 0, 'blank-a4', 1323, 1870, 1, 1, 1)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 3, true, MIGRATION_2_3)

        migrated.query(
            "SELECT `title` FROM `notebook` WHERE `id` = 'nb-eski'",
        ).use { cursor ->
            assertTrue("v2 defteri göç sonrası korunmalı", cursor.moveToFirst())
            assertEquals("Eski defter", cursor.getString(0))
        }
        migrated.query(
            "SELECT `position` FROM `page` WHERE `id` = 'p-eski'",
        ).use { cursor ->
            assertTrue("v2 sayfası göç sonrası korunmalı", cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }

        migrated.query(
            "SELECT `name` FROM `sqlite_master` WHERE `type` = 'table' AND `name` = 'pdf_annotation'",
        ).use { cursor ->
            assertTrue("pdf_annotation tablosu eklenmeli", cursor.moveToFirst())
        }
        migrated.query(
            "SELECT `name` FROM `sqlite_master` WHERE `type` = 'index' " +
                "AND `name` = 'index_pdf_annotation_document_key_page_index_z'",
        ).use { cursor ->
            assertTrue("pdf_annotation indeksi eklenmeli", cursor.moveToFirst())
        }

        val points = listOf(StrokePoint(x = 10.5f, y = 20.5f, pressure = 700, t = 5))
        migrated.execSQL(
            "INSERT INTO `pdf_annotation` (`document_key`, `page_index`, `z`, `color_argb`, " +
                "`width_points`, `opacity`, `points`, `updated_at`) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf("sha-abc", 0, 0, 0xFF000000.toInt(), 3.0, 1.0, StrokePointCodec.encode(points), 7L),
        )

        migrated.query(
            "SELECT `document_key`, `page_index`, `z`, `width_points`, `opacity`, `points` " +
                "FROM `pdf_annotation`",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("sha-abc", cursor.getString(0))
            assertEquals(0, cursor.getInt(1))
            assertEquals(3.0f, cursor.getFloat(3), 0.001f)
            assertEquals(1.0f, cursor.getFloat(4), 0.001f)
            assertEquals(points, StrokePointCodec.decode(cursor.getBlob(5)))
        }
    }
}
