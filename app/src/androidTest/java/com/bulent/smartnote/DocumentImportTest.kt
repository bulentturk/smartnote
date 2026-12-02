package com.bulent.smartnote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.data.DocumentContainer
import com.bulent.smartnote.ui.import.DocumentImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/** PDF/görsel içe aktarmanın sayfa zeminine ve kalıcı dosyaya dönüşmesi. */
@RunWith(AndroidJUnit4::class)
class DocumentImportTest {

    private lateinit var context: Context
    private lateinit var documents: DocumentContainer
    private lateinit var importer: DocumentImporter
    private lateinit var importDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        importDir = File(context.filesDir, "imports")
        importDir.deleteRecursively()
        val db = DatabaseProvider.get(context)
        runBlocking { withContext(Dispatchers.IO) { db.clearAllTables() } }
        documents = DocumentContainer(db)
        importer = DocumentImporter(context, documents.notebooks, documents.pages)
    }

    @After
    fun tearDown() {
        importDir.deleteRecursively()
    }

    @Test
    fun pdfSayfalariZeminOlarakIceAktarilir() {
        val pdf = File(context.cacheDir, "import-test.pdf")
        val document = PdfDocument()
        try {
            repeat(2) { index ->
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(300, 400, index + 1).create(),
                )
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawText(
                    "Sayfa ${index + 1}",
                    30f,
                    60f,
                    Paint().apply { color = Color.BLACK; textSize = 24f },
                )
                document.finishPage(page)
            }
            FileOutputStream(pdf).use(document::writeTo)
        } finally {
            document.close()
        }

        val result = importer.import(Uri.fromFile(pdf))

        assertEquals("import-test", result.title)
        assertEquals(2, result.pageCount)
        val pages = documents.pages.listByNotebook(result.notebookId)
        assertEquals(2, pages.size)
        pages.forEach { page ->
            assertNotNull(page.backgroundRef)
            assertTrue("PDF zemini dosyada olmalı", File(requireNotNull(page.backgroundRef)).isFile)
            assertTrue(page.widthPx > 0 && page.heightPx > 0)
        }
        pdf.delete()
    }

    @Test
    fun gorselTekSayfaOlarakIceAktarilir() {
        val image = File(context.cacheDir, "test-image.png")
        val bitmap = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.rgb(240, 240, 240))
        FileOutputStream(image).use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        bitmap.recycle()

        val result = importer.import(Uri.fromFile(image))

        assertEquals("test-image", result.title)
        assertEquals(1, result.pageCount)
        val page = documents.pages.listByNotebook(result.notebookId).single()
        assertEquals(200, page.widthPx)
        assertEquals(300, page.heightPx)
        assertTrue(File(requireNotNull(page.backgroundRef)).isFile)
        image.delete()
    }
}
