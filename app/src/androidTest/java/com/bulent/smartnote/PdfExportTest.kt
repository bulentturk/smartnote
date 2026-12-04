package com.bulent.smartnote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.pdf.PdfAnnotationStroke
import com.bulent.smartnote.pdf.PdfDocumentSource
import com.bulent.smartnote.pdf.PdfExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class PdfExportTest {

    @Test
    fun ikiSayfaliPdfAciklamaylaDisaAktarilir() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = File(context.cacheDir, "pdf-source-${System.nanoTime()}.pdf")
        val exportedFile = File(context.cacheDir, "pdf-export-${System.nanoTime()}.pdf")
        createTwoPagePdf(sourceFile)

        try {
            val descriptor = ParcelFileDescriptor.open(
                sourceFile,
                ParcelFileDescriptor.MODE_READ_ONLY,
            )
            PdfDocumentSource.open(descriptor).use { source ->
                assertEquals(2, source.pageCount)
                val page = source.pageSize(0)
                assertEquals(300, page.widthPoints)
                assertEquals(400, page.heightPoints)

                val annotation = PdfAnnotationStroke(
                    points = listOf(
                        StrokePoint(x = 60f, y = 200f, t = 0),
                        StrokePoint(x = 240f, y = 200f, t = 20),
                    ),
                    colorArgb = Color.BLACK,
                    widthPoints = 12f,
                )
                FileOutputStream(exportedFile).use { output ->
                    PdfExporter(source, context).export(output, mapOf(0 to listOf(annotation)))
                }
            }

            verifyExportedPdf(exportedFile)
        } finally {
            sourceFile.delete()
            exportedFile.delete()
        }
    }

    private fun createTwoPagePdf(file: File) {
        val document = PdfDocument()
        try {
            repeat(2) { index ->
                val pageInfo = PdfDocument.PageInfo.Builder(300, 400, index + 1).create()
                val page = document.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                document.finishPage(page)
            }
            FileOutputStream(file).use { output -> document.writeTo(output) }
        } finally {
            document.close()
        }
    }

    private fun verifyExportedPdf(file: File) {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(descriptor)
        try {
            assertEquals(2, renderer.pageCount)
            val page = renderer.openPage(0)
            try {
                assertEquals(300, page.width)
                assertEquals(400, page.height)
                val bitmap = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    // Açıklama y=200 punto; 2x çizimde y=400 px, x=300 px çizginin ortası.
                    val pixel = bitmap.getPixel(300, 400)
                    assertTrue(
                        "Açıklama dışa aktarılan PDF'te görünmeli: #${Integer.toHexString(pixel)}",
                        Color.red(pixel) < 128,
                    )
                } finally {
                    bitmap.recycle()
                }
            } finally {
                page.close()
            }
        } finally {
            renderer.close()
            descriptor.close()
        }
    }
}
