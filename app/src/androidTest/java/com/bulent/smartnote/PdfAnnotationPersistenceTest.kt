package com.bulent.smartnote

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bulent.smartnote.core.database.SmartnoteDatabase
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.document.PdfAnnotationRepository
import com.bulent.smartnote.pdf.PdfAnnotationStroke
import com.bulent.smartnote.ui.pdf.PdfViewModel
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfAnnotationPersistenceTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: SmartnoteDatabase
    private var pdfFile: File? = null

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        pdfFile?.delete()
    }

    @Test
    fun ayniPdfYenidenAcilincaAciklamalarGeriYuklenir() {
        database = SmartnoteDatabase.inMemory(context)
        val store = PdfAnnotationRepository(database.pdfAnnotationDao())
        val file = File(context.cacheDir, "pdf-persist-${System.nanoTime()}.pdf")
        pdfFile = file
        createPdf(file)
        val uri = Uri.fromFile(file)

        val first = PdfViewModel(context, store)
        first.open(uri)
        await { first.state.value.opened }
        val documentKey = requireNotNull(first.state.value.documentKey)
        assertTrue(documentKey.length == 64)

        val page = requireNotNull(first.state.value.pageSize)
        first.addAnnotation(
            PdfAnnotationStroke(
                points = listOf(
                    StrokePoint(x = page.widthPoints * 0.2f, y = page.heightPoints * 0.3f, t = 0),
                    StrokePoint(x = page.widthPoints * 0.8f, y = page.heightPoints * 0.7f, t = 12),
                ),
                colorArgb = Color.RED,
                widthPoints = 4f,
                opacity = 0.9f,
            ),
        )
        assertEquals(1, first.state.value.strokes.size)
        await { database.pdfAnnotationDao().listByDocument(documentKey).size == 1 }

        // Uygulama kapanıp yeniden açılmış gibi: yeni ViewModel, aynı PDF ve aynı depo.
        val second = PdfViewModel(context, store)
        second.open(uri)
        await { second.state.value.opened }
        await { second.state.value.strokes.size == 1 }

        val restored = second.state.value.strokes.single()
        assertEquals(2, restored.points.size)
        assertEquals(Color.RED, restored.colorArgb)
        assertEquals(4f, restored.widthPoints, 0.01f)
        assertEquals(0.9f, restored.opacity, 0.01f)
        assertEquals(page.widthPoints * 0.2f, restored.points[0].x, 0.01f)
        assertEquals(page.heightPoints * 0.7f, restored.points[1].y, 0.01f)
    }

    @Test
    fun geriAlinanAciklamaYenidenAcilincaGelmez() {
        database = SmartnoteDatabase.inMemory(context)
        val store = PdfAnnotationRepository(database.pdfAnnotationDao())
        val file = File(context.cacheDir, "pdf-undo-${System.nanoTime()}.pdf")
        pdfFile = file
        createPdf(file)
        val uri = Uri.fromFile(file)

        val first = PdfViewModel(context, store)
        first.open(uri)
        await { first.state.value.opened }
        val documentKey = requireNotNull(first.state.value.documentKey)
        first.addAnnotation(
            PdfAnnotationStroke(
                points = listOf(StrokePoint(x = 10f, y = 10f, t = 0)),
                colorArgb = Color.BLACK,
                widthPoints = 3f,
            ),
        )
        await { database.pdfAnnotationDao().listByDocument(documentKey).size == 1 }

        first.undoAnnotation()
        await { database.pdfAnnotationDao().listByDocument(documentKey).isEmpty() }

        val second = PdfViewModel(context, store)
        second.open(uri)
        await { second.state.value.opened }

        assertTrue(second.state.value.strokes.isEmpty())
    }

    private fun createPdf(file: File) {
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(300, 400, 1).create()
            val page = document.startPage(pageInfo)
            page.canvas.drawColor(Color.WHITE)
            document.finishPage(page)
            FileOutputStream(file).use { output -> document.writeTo(output) }
        } finally {
            document.close()
        }
    }

    private fun await(timeoutMs: Long = 5_000, predicate: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (!predicate()) {
            if (SystemClock.uptimeMillis() > deadline) {
                fail("Koşul $timeoutMs ms içinde sağlanmadı")
            }
            Thread.sleep(20)
        }
    }
}
