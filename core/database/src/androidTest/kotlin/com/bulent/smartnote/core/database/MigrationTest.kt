package com.bulent.smartnote.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
}
