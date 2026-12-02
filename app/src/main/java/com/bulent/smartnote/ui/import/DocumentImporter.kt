package com.bulent.smartnote.ui.import

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.bulent.smartnote.core.model.Notebook
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.document.NotebookRepository
import com.bulent.smartnote.document.PageRepository
import com.bulent.smartnote.pdf.PdfDocumentSource
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportResult(
    val notebookId: NotebookId,
    val title: String,
    val pageCount: Int,
)

/**
 * Samsung Notes'tan PDF/görsel olarak dışa aktarılan belgeyi içe aktarır. Her sayfa, uygulama
 * dosyalarında bir PNG zemin olarak saklanır ve `page.background_ref` ile sayfaya bağlanır;
 * mürekkep bu zeminin üzerine vektörel olarak yazılır. PDF'ler `PdfRenderer` ile rasterlenir;
 * gömülü metin çıkarılmaz (aranabilir PDF katmanı Faz 2'de).
 *
 * Metotlar bloklayıcıdır; çağıran `Dispatchers.IO` kullanmalıdır.
 */
class DocumentImporter(
    private val context: Context,
    private val notebooks: NotebookRepository,
    private val pages: PageRepository,
    private val importDirectory: File = File(context.filesDir, "imports"),
) {

    fun import(uri: Uri): ImportResult {
        val name = displayName(uri) ?: uri.lastPathSegment.orEmpty()
        val mime = context.contentResolver.getType(uri)
        return when {
            mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true) ->
                importPdf(uri, name)

            mime?.startsWith("image/") == true ||
                name.endsWith(".png", true) ||
                name.endsWith(".jpg", true) ||
                name.endsWith(".jpeg", true) ->
                importImage(uri, name)

            else -> throw IllegalArgumentException("Desteklenmeyen dosya türü: ${mime ?: name}")
        }
    }

    private fun importPdf(uri: Uri, name: String): ImportResult {
        ensureDirectory()
        val title = titleOf(name, "İçe aktarılan PDF")
        val notebook = createNotebook(title)
        val source = try {
            PdfDocumentSource.open(context, uri)
        } catch (error: Exception) {
            notebooks.deletePermanently(notebook.id)
            throw error
        }
        try {
            repeat(source.pageCount) { index ->
                val bitmap = source.render(index)
                try {
                    val file = File(importDirectory, "${notebook.id.value}-$index.png")
                    FileOutputStream(file).use { output ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                            "PDF sayfası yazılamadı: $index"
                        }
                    }
                    pages.createPage(
                        notebookId = notebook.id,
                        widthPx = bitmap.width,
                        heightPx = bitmap.height,
                        backgroundRef = file.absolutePath,
                    )
                } finally {
                    bitmap.recycle()
                }
            }
            return ImportResult(notebook.id, title, source.pageCount)
        } catch (error: Exception) {
            notebooks.deletePermanently(notebook.id)
            importDirectory.listFiles()
                ?.filter { it.name.startsWith("${notebook.id.value}-") }
                ?.forEach { it.delete() }
            throw error
        } finally {
            source.close()
        }
    }

    private fun importImage(uri: Uri, name: String): ImportResult {
        ensureDirectory()
        val extension = name.substringAfterLast('.', "png")
            .lowercase()
            .takeIf { it in setOf("png", "jpg", "jpeg", "webp") }
            ?: "png"
        val file = File(importDirectory, "${UUID.randomUUID()}.$extension")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Görsel okunamadı: $uri")

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, options)
            require(options.outWidth > 0 && options.outHeight > 0) {
                "Görsel çözülemedi: $name"
            }

            val title = titleOf(name, "İçe aktarılan görsel")
            val notebook = createNotebook(title)
            pages.createPage(
                notebookId = notebook.id,
                widthPx = options.outWidth,
                heightPx = options.outHeight,
                backgroundRef = file.absolutePath,
            )
            return ImportResult(notebook.id, title, 1)
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }

    private fun createNotebook(title: String): Notebook {
        val now = System.currentTimeMillis()
        val notebook = Notebook(
            id = NotebookId.random(),
            title = title,
            createdAt = now,
            updatedAt = now,
        )
        notebooks.save(notebook)
        return notebook
    }

    private fun ensureDirectory() {
        if (!importDirectory.exists() && !importDirectory.mkdirs()) {
            error("İçe aktarma klasörü oluşturulamadı: $importDirectory")
        }
    }

    private fun titleOf(name: String, fallback: String): String =
        name.substringBeforeLast('.')
            .trim()
            .take(80)
            .ifBlank { fallback }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
