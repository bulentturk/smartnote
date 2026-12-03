package com.bulent.smartnote.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.bulent.smartnote.backup.SmartnoteBackup
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Geri yükleme öncesi mevcut veriyi yazar; dönen ad kullanıcıya gösterilir. */
fun interface SafetyBackupWriter {
    fun write(backup: SmartnoteBackup): String
}

/**
 * Güvenlik yedeğini kullanıcı tarafından görülebilen İndirilenler klasörüne yazar.
 * Android 10+ MediaStore kullanır; daha eski sürümlerde uygulamaya ait Downloads klasörüne düşer.
 */
class DownloadsSafetyBackupWriter(
    private val context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) : SafetyBackupWriter {

    override fun write(backup: SmartnoteBackup): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(Date(clock()))
        val name = "smartnote-geri-yukleme-oncesi-$stamp.smartnote"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeToDownloads(backup, name)
        } else {
            writeToAppDownloads(backup, name)
        }
        return name
    }

    private fun writeToDownloads(backup: SmartnoteBackup, name: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/x-smartnote")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Güvenlik yedeği için İndirilenler açılamadı")
        try {
            resolver.openOutputStream(uri)?.use { backup.writeTo(it) }
                ?: throw IOException("Güvenlik yedeği yazılamadı")
            val updated = resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null,
            )
            if (updated == 0) throw IOException("Güvenlik yedeği tamamlanamadı")
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun writeToAppDownloads(backup: SmartnoteBackup, name: String) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("Güvenlik yedeği klasörü oluşturulamadı")
        }
        File(dir, name).outputStream().use { backup.writeTo(it) }
    }
}
