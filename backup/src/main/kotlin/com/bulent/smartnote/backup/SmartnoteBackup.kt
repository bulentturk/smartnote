package com.bulent.smartnote.backup

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.sqlite.db.SupportSQLiteDatabase
import com.bulent.smartnote.core.database.SmartnoteDatabase
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * `.smartnote` paketini yazar ve geri yükler.
 *
 * Paket bir ZIP'tir: `manifest.json` + `database/smartnote.sqlite`. Veritabanı, açık Room
 * bağlantısından `VACUUM INTO` ile tutarlı bir anlık görüntü olarak alınır; böylece WAL'deki
 * son çizimler de pakete girer. Geri yükleme, paketteki veritabanını geçici bir SQLite
 * bağlantısıyla doğrular, ardından canlı veritabanına **tek işlemde** kopyalar. Doğrulama veya
 * kopyalama düşerse mevcut veri korunur.
 *
 * Metotlar bloklayıcıdır; çağıran katman `Dispatchers.IO` kullanmalıdır.
 */
class SmartnoteBackup(
    private val database: SmartnoteDatabase,
    private val tempDirectory: File,
    /** İçe aktarılan zeminlerin geri yükleneceği uygulama dosya kökü; null ise dosyalı yedek reddedilir. */
    private val filesRoot: File? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** Geçerli veritabanının anlık görüntüsünü [output] akışına `.smartnote` olarak yazar. */
    fun writeTo(output: OutputStream): BackupManifest {
        val workDir = createWorkDir("write")
        try {
            val snapshot = File(workDir, "smartnote.sqlite")
            createSnapshot(snapshot)
            val metadata = readSnapshotMetadata(snapshot)
            val files = collectBackgroundFiles()
            val manifest = BackupManifest(
                schemaVersion = metadata.schemaVersion,
                createdAt = clock(),
                databaseSha256 = sha256(snapshot),
                databaseBytes = snapshot.length(),
                notebookCount = metadata.notebookCount,
                pageCount = metadata.pageCount,
                strokeCount = metadata.strokeCount,
                pdfAnnotationCount = metadata.pdfAnnotationCount,
                files = files,
            )

            val zip = ZipOutputStream(BufferedOutputStream(output))
            zip.putNextEntry(ZipEntry(BackupManifest.MANIFEST_ENTRY))
            zip.write(manifest.toJson().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(manifest.databaseEntry))
            snapshot.inputStream().use { input -> input.copyTo(zip) }
            zip.closeEntry()

            files.forEach { info ->
                zip.putNextEntry(ZipEntry(info.entryName))
                File(info.originalPath).inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
            zip.finish()
            zip.flush()
            return manifest
        } finally {
            workDir.deleteRecursively()
        }
    }

    /** [input] akışındaki `.smartnote` paketini doğrular ve mevcut veritabanının yerine yükler. */
    fun restoreFrom(input: InputStream): BackupManifest {
        val workDir = createWorkDir("restore")
        try {
            val extracted = extract(input, workDir)
            val manifest = extracted.manifest
            validateManifest(manifest)
            validateSnapshotFile(extracted.databaseFile, manifest)
            validateFiles(manifest, extracted.files)
            val refUpdates = restoreFiles(manifest, extracted.files)
            replaceDatabase(extracted.databaseFile, manifest, refUpdates)
            return manifest
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException("Yedek paketi okunamadı: ${error.message}", error)
        } finally {
            workDir.deleteRecursively()
        }
    }

    private fun createSnapshot(snapshot: File) {
        snapshot.delete()
        val db = database.openHelper.writableDatabase
        try {
            // Yol kullanıcı girdisi değildir; yine de SQL metnine gömülürken tek tırnak kaçırılır.
            db.execSQL("VACUUM INTO ${snapshot.absolutePath.sqlLiteral()}")
        } catch (error: SQLiteException) {
            // VACUUM INTO SQLite 3.27+ ister. Android 8/9'da WAL'ı boşaltıp ana dosyayı kopyalarız;
            // bu eski sürümlerde yedek anında başka bir yazma olmaması gerekir (bkz. README sınırlar).
            db.query("PRAGMA wal_checkpoint(FULL)").close()
            val source = File(db.path ?: throw BackupException("Veritabanı yolu okunamadı", error))
            source.copyTo(snapshot, overwrite = true)
        }
    }

    private fun collectBackgroundFiles(): List<BackupFile> {
        val paths = mutableListOf<String>()
        database.openHelper.readableDatabase.query(
            "SELECT DISTINCT `background_ref` FROM `page` WHERE `background_ref` IS NOT NULL",
        ).use { cursor ->
            while (cursor.moveToNext()) paths += cursor.getString(0)
        }
        return paths.map { path ->
            val file = File(path)
            if (!file.isFile) {
                throw BackupException("Sayfa zemini bulunamadı; yedek eksik kalmasın diye durduruldu: $path")
            }
            BackupFile(
                originalPath = path,
                entryName = "files/${UUID.randomUUID()}-${file.name}",
                sha256 = sha256(file),
                bytes = file.length(),
            )
        }
    }

    private fun validateFiles(manifest: BackupManifest, extracted: Map<String, File>) {
        val expected = manifest.files.map { it.entryName }.toSet()
        if (extracted.keys != expected) {
            throw BackupException("Yedek dosya listesi ile paket içeriği uyuşmuyor")
        }
        if (manifest.files.isNotEmpty() && filesRoot == null) {
            throw BackupException("Bu yedeği geri yüklemek için uygulama dosya klasörü gerekli")
        }
        manifest.files.forEach { info ->
            val file = extracted[info.entryName]
                ?: throw BackupException("Yedek dosyası eksik: ${info.entryName}")
            if (file.length() != info.bytes || !sha256(file).equals(info.sha256, ignoreCase = true)) {
                throw BackupException("Yedek dosyası bozulmuş: ${info.entryName}")
            }
        }
    }

    private fun restoreFiles(
        manifest: BackupManifest,
        extracted: Map<String, File>,
    ): Map<String, String> {
        if (manifest.files.isEmpty()) return emptyMap()
        val root = requireNotNull(filesRoot)
        val imports = File(root, "imports")
        if (!imports.exists() && !imports.mkdirs()) {
            throw BackupException("İçe aktarma klasörü oluşturulamadı: $imports")
        }
        return manifest.files.associate { info ->
            val source = extracted[info.entryName]
                ?: throw BackupException("Yedek dosyası eksik: ${info.entryName}")
            val target = File(imports, info.entryName.substringAfterLast('/'))
            source.copyTo(target, overwrite = true)
            info.originalPath to target.absolutePath
        }
    }

    private fun readSnapshotMetadata(snapshot: File): SnapshotMetadata {
        val sqlite = openReadOnly(snapshot)
        try {
            val schemaVersion = sqlite.version
            return SnapshotMetadata(
                schemaVersion = schemaVersion,
                notebookCount = sqlite.count("notebook"),
                pageCount = sqlite.count("page"),
                strokeCount = sqlite.count("stroke"),
                pdfAnnotationCount = sqlite.count("pdf_annotation"),
            )
        } finally {
            sqlite.close()
        }
    }

    private fun validateManifest(manifest: BackupManifest) {
        if (manifest.schemaVersion != SmartnoteDatabase.VERSION) {
            throw BackupException(
                "Bu yedek şema v${manifest.schemaVersion} ile oluşturulmuş; " +
                    "uygulama v${SmartnoteDatabase.VERSION} bekliyor. Daha yeni bir uygulama sürümü gerekir.",
            )
        }
        if (manifest.databaseBytes <= 0 || manifest.databaseBytes > MAX_DATABASE_BYTES) {
            throw BackupException("Yedek veritabanı boyutu geçersiz: ${manifest.databaseBytes}")
        }
        if (manifest.databaseSha256.length != 64) {
            throw BackupException("Yedek veritabanı özeti eksik")
        }
    }

    private fun validateSnapshotFile(snapshot: File, manifest: BackupManifest) {
        if (snapshot.length() != manifest.databaseBytes) {
            throw BackupException(
                "Yedek veritabanı boyutu tutmuyor (beklenen ${manifest.databaseBytes}, " +
                    "bulunan ${snapshot.length()})",
            )
        }
        val digest = sha256(snapshot)
        if (!digest.equals(manifest.databaseSha256, ignoreCase = true)) {
            throw BackupException("Yedek veritabanı özeti tutmuyor; paket bozulmuş olabilir")
        }

        // FTS4'ün integrity_check'i ters indeksi yeniden doğrulamak için yazma yapabilir;
        // geçici anlık görüntü bu yüzden okuma-yazma modunda açılır. Asıl veritabanına dokunulmaz.
        val sqlite = openForValidation(snapshot)
        try {
            if (sqlite.version != SmartnoteDatabase.VERSION) {
                throw BackupException(
                    "Yedek şema v${sqlite.version} içeriyor; uygulama v${SmartnoteDatabase.VERSION} bekliyor",
                )
            }
            val integrity = sqlite.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            if (integrity != "ok") {
                throw BackupException("Yedek veritabanı bütünlük denetimini geçemedi: $integrity")
            }
            REQUIRED_TABLES.forEach { table ->
                if (!sqlite.hasTable(table)) {
                    throw BackupException("Yedek veritabanında `$table` tablosu yok")
                }
            }
            val actual = SnapshotMetadata(
                schemaVersion = sqlite.version,
                notebookCount = sqlite.count("notebook"),
                pageCount = sqlite.count("page"),
                strokeCount = sqlite.count("stroke"),
                pdfAnnotationCount = sqlite.count("pdf_annotation"),
            )
            if (actual != SnapshotMetadata(
                    schemaVersion = manifest.schemaVersion,
                    notebookCount = manifest.notebookCount,
                    pageCount = manifest.pageCount,
                    strokeCount = manifest.strokeCount,
                    pdfAnnotationCount = manifest.pdfAnnotationCount,
                )
            ) {
                throw BackupException("Yedek manifestindeki sayımlar veritabanıyla uyuşmuyor")
            }
        } finally {
            sqlite.close()
        }
    }

    private fun replaceDatabase(
        snapshot: File,
        manifest: BackupManifest,
        backgroundRefUpdates: Map<String, String>,
    ) {
        val db = database.openHelper.writableDatabase
        val attached = "backup_${UUID.randomUUID().toString().replace("-", "")}"
        db.execSQL("ATTACH DATABASE ${snapshot.absolutePath.sqlLiteral()} AS $attached")
        try {
            db.beginTransaction()
            try {
                DELETE_ORDER.forEach { table -> db.execSQL("DELETE FROM `$table`") }
                INSERT_ORDER.forEach { table ->
                    db.execSQL("INSERT INTO `$table` SELECT * FROM `$attached`.`$table`")
                }
                // FTS sanal tablosunda rowid açıkça korunur; search_doc.fts_rowid buna bağlıdır.
                db.execSQL(
                    "INSERT INTO `search_fts`(`rowid`, `body`) " +
                        "SELECT `rowid`, `body` FROM `$attached`.`search_fts`",
                )
                backgroundRefUpdates.forEach { (oldPath, newPath) ->
                    db.execSQL(
                        "UPDATE `page` SET `background_ref` = ? WHERE `background_ref` = ?",
                        arrayOf(newPath, oldPath),
                    )
                }

                val counts = SnapshotMetadata(
                    schemaVersion = SmartnoteDatabase.VERSION,
                    notebookCount = db.count("notebook"),
                    pageCount = db.count("page"),
                    strokeCount = db.count("stroke"),
                    pdfAnnotationCount = db.count("pdf_annotation"),
                )
                if (counts.notebookCount != manifest.notebookCount ||
                    counts.pageCount != manifest.pageCount ||
                    counts.strokeCount != manifest.strokeCount ||
                    counts.pdfAnnotationCount != manifest.pdfAnnotationCount
                ) {
                    throw BackupException("Geri yükleme sonrası sayımlar manifestle uyuşmuyor")
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException("Yedek geri yüklenemedi: ${error.message}", error)
        } finally {
            runCatching { db.execSQL("DETACH DATABASE $attached") }
        }
    }

    private fun extract(input: InputStream, workDir: File): ExtractedPackage {
        var manifestText: String? = null
        var databaseFile: File? = null
        val files = linkedMapOf<String, File>()
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                when (entry.name) {
                    BackupManifest.MANIFEST_ENTRY -> {
                        if (manifestText != null) throw BackupException("Pakette birden fazla manifest var")
                        manifestText = readLimited(zip, MAX_MANIFEST_BYTES, "manifest").toString(Charsets.UTF_8)
                    }

                    BackupManifest.DATABASE_ENTRY -> {
                        if (databaseFile != null) throw BackupException("Pakette birden fazla veritabanı var")
                        databaseFile = File(workDir, "restore.sqlite")
                        copyLimited(zip, databaseFile, MAX_DATABASE_BYTES, "veritabanı")
                    }

                    else -> if (entry.name.startsWith("files/")) {
                        val baseName = entry.name.removePrefix("files/")
                        if (baseName.isBlank() || baseName.contains('/') || baseName.contains('\\')) {
                            throw BackupException("Geçersiz yedek dosya adı: ${entry.name}")
                        }
                        if (files.containsKey(entry.name)) {
                            throw BackupException("Pakette tekrarlanan dosya: ${entry.name}")
                        }
                        val target = File(workDir, "file-${UUID.randomUUID()}")
                        copyLimited(zip, target, MAX_FILE_BYTES, "dosya")
                        files[entry.name] = target
                    } else {
                        throw BackupException("Pakette beklenmeyen girdi: ${entry.name}")
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val manifest = BackupManifest.fromJson(
            manifestText ?: throw BackupException("Pakette manifest.json yok"),
        )
        val database = databaseFile ?: throw BackupException("Pakette veritabanı yok")
        return ExtractedPackage(manifest = manifest, databaseFile = database, files = files)
    }

    private fun openReadOnly(file: File): SQLiteDatabase =
        try {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        } catch (error: Exception) {
            throw BackupException("Yedek veritabanı açılamadı: ${error.message}", error)
        }

    private fun openForValidation(file: File): SQLiteDatabase =
        try {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        } catch (error: Exception) {
            throw BackupException("Yedek veritabanı doğrulanamadı: ${error.message}", error)
        }

    private fun createWorkDir(prefix: String): File {
        if (!tempDirectory.exists() && !tempDirectory.mkdirs()) {
            throw BackupException("Geçici yedek klasörü oluşturulamadı: $tempDirectory")
        }
        return File(tempDirectory, "$prefix-${UUID.randomUUID()}").also {
            if (!it.mkdirs()) throw BackupException("Geçici yedek klasörü oluşturulamadı: $it")
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun readLimited(input: InputStream, limit: Long, label: String): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw BackupException("Yedek $label çok büyük")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun copyLimited(input: InputStream, target: File, limit: Long, label: String) {
        var total = 0L
        target.outputStream().use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) throw BackupException("Yedek $label çok büyük")
                output.write(buffer, 0, read)
            }
        }
        if (total <= 0) throw BackupException("Yedek $label boş")
    }
}

private data class SnapshotMetadata(
    val schemaVersion: Int,
    val notebookCount: Int,
    val pageCount: Int,
    val strokeCount: Int,
    val pdfAnnotationCount: Int,
)

private data class ExtractedPackage(
    val manifest: BackupManifest,
    val databaseFile: File,
    val files: Map<String, File>,
)

private fun SupportSQLiteDatabase.count(table: String): Int =
    query("SELECT COUNT(*) FROM `$table`").use { cursor ->
        if (cursor.moveToFirst()) cursor.getInt(0) else 0
    }

private fun SQLiteDatabase.count(table: String): Int =
    rawQuery("SELECT COUNT(*) FROM `$table`", null).use { cursor ->
        if (cursor.moveToFirst()) cursor.getInt(0) else 0
    }

private fun SQLiteDatabase.hasTable(table: String): Boolean =
    rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table))
        .use { cursor -> cursor.moveToFirst() }

private fun String.sqlLiteral(): String = "'" + replace("'", "''") + "'"

private const val MAX_MANIFEST_BYTES = 1L * 1024 * 1024
private const val MAX_DATABASE_BYTES = 512L * 1024 * 1024
private const val MAX_FILE_BYTES = 128L * 1024 * 1024

private val DELETE_ORDER = listOf(
    "stroke",
    "layer",
    "recognition_result",
    "page",
    "notebook",
    "search_doc",
    "search_fts",
    "pdf_annotation",
)

private val INSERT_ORDER = listOf(
    "notebook",
    "page",
    "layer",
    "stroke",
    "recognition_result",
    "search_doc",
    "pdf_annotation",
)

private val REQUIRED_TABLES = listOf(
    "notebook",
    "page",
    "layer",
    "stroke",
    "recognition_result",
    "search_doc",
    "search_fts",
    "pdf_annotation",
)
