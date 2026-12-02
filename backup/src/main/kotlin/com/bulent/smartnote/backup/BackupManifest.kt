package com.bulent.smartnote.backup

import org.json.JSONException
import org.json.JSONObject

/**
 * `.smartnote` paketinin manifesti. Paket sürümü ile veritabanı şema sürümü ayrı tutulur:
 * paket biçimi değişmeden şema yükselebilir, ancak geri yükleme yalnızca uygulamanın
 * anlayabildiği şema sürümünü kabul eder.
 */
data class BackupManifest(
    val format: String = FORMAT,
    val packageVersion: Int = PACKAGE_VERSION,
    val schemaVersion: Int,
    val createdAt: Long,
    val databaseEntry: String = DATABASE_ENTRY,
    val databaseSha256: String,
    val databaseBytes: Long,
    val notebookCount: Int,
    val pageCount: Int,
    val strokeCount: Int,
    val pdfAnnotationCount: Int,
) {

    fun toJson(): String = JSONObject().apply {
        put(KEY_FORMAT, format)
        put(KEY_PACKAGE_VERSION, packageVersion)
        put(KEY_SCHEMA_VERSION, schemaVersion)
        put(KEY_CREATED_AT, createdAt)
        put(KEY_DATABASE_ENTRY, databaseEntry)
        put(KEY_DATABASE_SHA256, databaseSha256)
        put(KEY_DATABASE_BYTES, databaseBytes)
        put(KEY_NOTEBOOK_COUNT, notebookCount)
        put(KEY_PAGE_COUNT, pageCount)
        put(KEY_STROKE_COUNT, strokeCount)
        put(KEY_PDF_ANNOTATION_COUNT, pdfAnnotationCount)
        // Gelecekteki dosya ekleri için ayrılmış alan; v1 paketleri dosya taşımaz.
        put(KEY_FILES, org.json.JSONArray())
    }.toString(2)

    companion object {
        const val FORMAT = "smartnote-backup"
        const val PACKAGE_VERSION = 1
        const val MANIFEST_ENTRY = "manifest.json"
        const val DATABASE_ENTRY = "database/smartnote.sqlite"

        private const val KEY_FORMAT = "format"
        private const val KEY_PACKAGE_VERSION = "packageVersion"
        private const val KEY_SCHEMA_VERSION = "schemaVersion"
        private const val KEY_CREATED_AT = "createdAt"
        private const val KEY_DATABASE_ENTRY = "databaseEntry"
        private const val KEY_DATABASE_SHA256 = "databaseSha256"
        private const val KEY_DATABASE_BYTES = "databaseBytes"
        private const val KEY_NOTEBOOK_COUNT = "notebookCount"
        private const val KEY_PAGE_COUNT = "pageCount"
        private const val KEY_STROKE_COUNT = "strokeCount"
        private const val KEY_PDF_ANNOTATION_COUNT = "pdfAnnotationCount"
        private const val KEY_FILES = "files"

        fun fromJson(text: String): BackupManifest {
            val json = try {
                JSONObject(text)
            } catch (error: JSONException) {
                throw BackupException("Yedek manifesti geçerli JSON değil", error)
            }
            val format = json.optString(KEY_FORMAT)
            if (format != FORMAT) {
                throw BackupException("Bu dosya bir SMARTNOTE yedeği değil (format=$format)")
            }
            val packageVersion = json.optInt(KEY_PACKAGE_VERSION, -1)
            if (packageVersion !in 1..PACKAGE_VERSION) {
                throw BackupException(
                    "Desteklenmeyen yedek sürümü: $packageVersion (uygulama $PACKAGE_VERSION destekliyor)",
                )
            }
            val databaseEntry = json.optString(KEY_DATABASE_ENTRY)
            if (databaseEntry != DATABASE_ENTRY) {
                throw BackupException("Yedek veritabanı girdisi beklenmiyor: $databaseEntry")
            }
            return BackupManifest(
                format = format,
                packageVersion = packageVersion,
                schemaVersion = json.optInt(KEY_SCHEMA_VERSION, -1),
                createdAt = json.optLong(KEY_CREATED_AT, 0L),
                databaseEntry = databaseEntry,
                databaseSha256 = json.optString(KEY_DATABASE_SHA256),
                databaseBytes = json.optLong(KEY_DATABASE_BYTES, -1L),
                notebookCount = json.optInt(KEY_NOTEBOOK_COUNT, -1),
                pageCount = json.optInt(KEY_PAGE_COUNT, -1),
                strokeCount = json.optInt(KEY_STROKE_COUNT, -1),
                pdfAnnotationCount = json.optInt(KEY_PDF_ANNOTATION_COUNT, -1),
            )
        }
    }
}

/** Yedek paketi okunamadığında veya doğrulanamadığında fırlatılır; mesaj kullanıcıya gösterilebilir. */
class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)
