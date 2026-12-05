package com.bulent.smartnote.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.bulent.smartnote.core.database.dao.FolderDao
import com.bulent.smartnote.core.database.dao.LayerDao
import com.bulent.smartnote.core.database.dao.NotebookDao
import com.bulent.smartnote.core.database.dao.PageDao
import com.bulent.smartnote.core.database.dao.PdfAnnotationDao
import com.bulent.smartnote.core.database.dao.RecognitionDao
import com.bulent.smartnote.core.database.dao.SearchDao
import com.bulent.smartnote.core.database.dao.StrokeDao
import com.bulent.smartnote.core.database.entity.FolderEntity
import com.bulent.smartnote.core.database.entity.LayerEntity
import com.bulent.smartnote.core.database.entity.NotebookEntity
import com.bulent.smartnote.core.database.entity.PageEntity
import com.bulent.smartnote.core.database.entity.PdfAnnotationEntity
import com.bulent.smartnote.core.database.entity.RecognitionResultEntity
import com.bulent.smartnote.core.database.entity.SearchDocEntity
import com.bulent.smartnote.core.database.entity.SearchFtsEntity
import com.bulent.smartnote.core.database.entity.StrokeEntity

/**
 * SMARTNOTE yerel veritabanı. Şema sürümü [VERSION], göçler [MIGRATIONS] içinde.
 *
 * DAO'lar bloklayıcıdır: çağıran katman (depo / use case) bunları `Dispatchers.IO` üzerinde
 * çalıştırmalıdır (bkz. docs/ARCHITECTURE.md §5).
 */
@Database(
    entities = [
        NotebookEntity::class,
        FolderEntity::class,
        PageEntity::class,
        LayerEntity::class,
        StrokeEntity::class,
        RecognitionResultEntity::class,
        PdfAnnotationEntity::class,
        SearchDocEntity::class,
        SearchFtsEntity::class,
    ],
    version = SmartnoteDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SmartnoteDatabase : RoomDatabase() {

    abstract fun notebookDao(): NotebookDao
    abstract fun folderDao(): FolderDao
    abstract fun pageDao(): PageDao
    abstract fun layerDao(): LayerDao
    abstract fun strokeDao(): StrokeDao
    abstract fun recognitionDao(): RecognitionDao
    abstract fun searchDao(): SearchDao
    abstract fun pdfAnnotationDao(): PdfAnnotationDao

    companion object {
        const val VERSION: Int = 7
        const val FILE_NAME: String = "smartnote.db"

        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_6_7,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
        )

        fun build(context: Context, name: String = FILE_NAME): SmartnoteDatabase =
            Room.databaseBuilder(context, SmartnoteDatabase::class.java, name)
                .addMigrations(*MIGRATIONS)
                .build()

        /** Testler için bellek içi veritabanı (diske yazmaz). */
        fun inMemory(context: Context): SmartnoteDatabase =
            Room.inMemoryDatabaseBuilder(context, SmartnoteDatabase::class.java)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
