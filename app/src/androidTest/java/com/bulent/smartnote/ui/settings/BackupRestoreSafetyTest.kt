package com.bulent.smartnote.ui.settings

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bulent.smartnote.backup.SmartnoteBackup
import com.bulent.smartnote.core.database.SmartnoteDatabase
import com.bulent.smartnote.data.DownloadsSafetyBackupWriter
import com.bulent.smartnote.data.SafetyBackupWriter
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Gerçek İndirilenler yazıcısıyla geri yükleme öncesi güvenlik yedeğini doğrular. */
@RunWith(AndroidJUnit4::class)
class BackupRestoreSafetyTest {

    private lateinit var context: Context
    private lateinit var databaseName: String
    private lateinit var database: SmartnoteDatabase
    private lateinit var tempDirectory: File
    private val createdSafetyBackups = mutableListOf<Uri>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseName = "restore-safety-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)
        database = SmartnoteDatabase.build(context, databaseName)
        tempDirectory = File(context.cacheDir, "restore-safety-${UUID.randomUUID()}")
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(databaseName)
        tempDirectory.deleteRecursively()
        createdSafetyBackups.forEach { uri ->
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
    }

    @Test
    fun geriYuklemedenOnceGuvenlikYedegiIndirilenlereYazilir() = runBlocking {
        val backup = SmartnoteBackup(
            database = database,
            tempDirectory = tempDirectory,
            filesRoot = File(context.filesDir, "restore-safety-files"),
        )
        val restoreFile = File(tempDirectory, "restore-source.smartnote").apply {
            parentFile?.mkdirs()
            outputStream().use { backup.writeTo(it) }
        }
        val viewModel = BackupViewModel(
            backup = backup,
            contentResolver = context.contentResolver,
            safetyBackup = DownloadsSafetyBackupWriter(context.applicationContext),
        )

        viewModel.restore(Uri.fromFile(restoreFile))
        val state = withTimeout(15_000) {
            viewModel.state.first { !it.busy && it.message != null }
        }

        assertEquals(BackupMessage.RESTORED, state.message)
        assertNotNull(state.restoredAt)
        val safetyName = requireNotNull(state.safetyBackupName) {
            "Geri yükleme güvenlik yedeğinin adını bildirmedi"
        }
        assertTrue(
            "Beklenen güvenlik yedeği adı, bulunan: $safetyName",
            safetyName.matches(
                Regex("""smartnote-geri-yukleme-oncesi-\d{8}-\d{6}-\d{3}\.smartnote"""),
            ),
        )

        val resolver = context.contentResolver
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE)
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
            arrayOf(safetyName),
            null,
        )?.use { cursor ->
            assertTrue("Güvenlik yedeği İndirilenler'de bulunamadı", cursor.moveToFirst())
            val uri = ContentUris.withAppendedId(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)),
            )
            createdSafetyBackups += uri
            assertTrue(
                "Güvenlik yedeği boş olmamalı",
                cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)) > 0,
            )
        } ?: error("İndirilenler sorgulanamadı")
    }

    @Test
    fun guvenlikYedegiYazilamazsaGeriYuklemeDurdurulur() = runBlocking {
        val backup = SmartnoteBackup(
            database = database,
            tempDirectory = tempDirectory,
            filesRoot = File(context.filesDir, "restore-safety-files"),
        )
        val restoreFile = File(tempDirectory, "restore-source.smartnote").apply {
            parentFile?.mkdirs()
            outputStream().use { backup.writeTo(it) }
        }
        val viewModel = BackupViewModel(
            backup = backup,
            contentResolver = context.contentResolver,
            safetyBackup = SafetyBackupWriter { throw IOException("Güvenlik yedeği yazılamadı") },
        )

        viewModel.restore(Uri.fromFile(restoreFile))
        val state = withTimeout(15_000) {
            viewModel.state.first { !it.busy && it.message != null }
        }

        assertEquals(BackupMessage.FAILED, state.message)
        assertEquals("Güvenlik yedeği yazılamadı", state.detail)
        assertNull(state.restoredAt)
        assertNull(state.safetyBackupName)
    }
}
