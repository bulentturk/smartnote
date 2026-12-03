package com.bulent.smartnote.backup

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.core.database.SmartnoteDatabase
import com.bulent.smartnote.core.database.entity.LayerEntity
import com.bulent.smartnote.core.database.entity.NotebookEntity
import com.bulent.smartnote.core.database.entity.PageEntity
import com.bulent.smartnote.core.database.entity.PdfAnnotationEntity
import com.bulent.smartnote.core.database.entity.RecognitionResultEntity
import com.bulent.smartnote.core.database.entity.SearchDocEntity
import com.bulent.smartnote.core.database.entity.SearchFtsEntity
import com.bulent.smartnote.core.database.entity.StrokeEntity
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.NotebookId
import com.bulent.smartnote.core.model.NotebookKind
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.Tool
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * `.smartnote` paketinin gerçek cihazdaki uçtan uca testi: yedekle → veriyi sil → geri yükle →
 * defter, mürekkep, tanıma, FTS ve PDF açıklaması aynı mı? Ayrıca bozuk/eksik paketin mevcut
 * veriyi değiştirmediğini doğrular.
 */
@RunWith(AndroidJUnit4::class)
class SmartnoteBackupTest {

    private lateinit var context: Context
    private lateinit var db: SmartnoteDatabase
    private lateinit var backup: SmartnoteBackup
    private lateinit var databaseName: String
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        databaseName = "backup-test-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)
        db = SmartnoteDatabase.build(context, databaseName)
        tempDir = File(context.cacheDir, "backup-test-${UUID.randomUUID()}")
        backup = SmartnoteBackup(
            database = db,
            tempDirectory = tempDir,
            filesRoot = File(tempDir, "files"),
        )
        seed()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(databaseName)
        tempDir.deleteRecursively()
    }

    @Test
    fun yedekleSilGeriYukleVeriAyniKalir() {
        val packageBytes = ByteArrayOutputStream().also { output ->
            backup.writeTo(output)
        }.toByteArray()

        val manifest = readManifest(packageBytes)
        assertEquals(BackupManifest.FORMAT, manifest.format)
        assertEquals(BackupManifest.PACKAGE_VERSION, manifest.packageVersion)
        assertEquals(SmartnoteDatabase.VERSION, manifest.schemaVersion)
        assertEquals(1, manifest.notebookCount)
        assertEquals(1, manifest.pageCount)
        assertEquals(1, manifest.strokeCount)
        assertEquals(1, manifest.pdfAnnotationCount)
        assertEquals(64, manifest.databaseSha256.length)

        val entries = zipEntries(packageBytes)
        assertEquals(
            listOf(BackupManifest.MANIFEST_ENTRY, BackupManifest.DATABASE_ENTRY).sorted(),
            entries.sorted(),
        )

        db.clearAllTables()
        assertEquals(0, db.notebookDao().listVisible().size)
        assertEquals(0, db.strokeDao().listByPage(PAGE_ID).size)

        val restored = backup.restoreFrom(ByteArrayInputStream(packageBytes))
        assertEquals(manifest.notebookCount, restored.notebookCount)
        assertEquals("Fizik", db.notebookDao().findById(NOTEBOOK_ID)?.title)

        val strokes = db.strokeDao().listByPage(PAGE_ID)
        assertEquals(1, strokes.size)
        assertEquals(2, strokes.single().points.size)
        assertEquals(listOf(10f, 30f), strokes.single().points.map { it.x })
        assertEquals(Tool.BALLPOINT, strokes.single().tool)

        assertEquals("fizik", db.recognitionDao().listByPage(PAGE_ID).single().text)
        val fts = db.searchDao().matchFts("\"fizik\"*")
        assertEquals(1, fts.size)
        assertEquals("fizik", fts.single().body)
        assertEquals(1, db.searchDao().docsByPage(PAGE_ID).size)
        assertEquals(1, db.pdfAnnotationDao().listByDocument("pdf-sha").size)
    }

    @Test
    fun zeminDosyasiYedekleGeriYukleKorunur() {
        val background = File(tempDir, "page.png").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        }
        db.pageDao().insert(
            db.pageDao().findById(PAGE_ID)!!.copy(backgroundRef = background.absolutePath),
        )

        val packageBytes = ByteArrayOutputStream().also { backup.writeTo(it) }.toByteArray()
        val manifest = readManifest(packageBytes)
        assertEquals(1, manifest.files.size)

        db.clearAllTables()
        background.delete()

        backup.restoreFrom(ByteArrayInputStream(packageBytes))
        val restoredRef = db.pageDao().findById(PAGE_ID)?.backgroundRef
        assertNotNull(restoredRef)
        val restoredFile = File(requireNotNull(restoredRef))
        assertTrue("Zemin dosyası geri yüklenmeli", restoredFile.isFile)
        assertEquals(listOf<Byte>(1, 2, 3, 4, 5), restoredFile.readBytes().toList())
    }

    @Test
    fun planTarihiYedekleGeriYukleKorunur() {
        val page = requireNotNull(db.pageDao().findById(PAGE_ID))
        val planTemplateId = "daily-planner-a4"
        // Plan tarihi sayfa oluşturulduktan bir gün sonrası; paketle aynen dönmeli.
        val planDate = page.createdAt + 86_400_000L
        db.pageDao().update(
            page.copy(
                templateId = planTemplateId,
                plannerDate = planDate,
            ),
        )

        val packageBytes = ByteArrayOutputStream().also { backup.writeTo(it) }.toByteArray()
        db.clearAllTables()
        assertEquals(0, db.pageDao().listByNotebook(NOTEBOOK_ID).size)

        backup.restoreFrom(ByteArrayInputStream(packageBytes))

        val restored = db.pageDao().findById(PAGE_ID)!!
        assertEquals(planTemplateId, restored.templateId)
        assertEquals(planDate, restored.plannerDate)
    }

    @Test
    fun geriYuklemeMevcutFazlaVeriyiKaldirir() {
        val packageBytes = ByteArrayOutputStream().also { backup.writeTo(it) }.toByteArray()
        db.notebookDao().insert(
            NotebookEntity(
                id = NotebookId.of("extra"),
                title = "Sonradan eklendi",
                kind = NotebookKind.PAGED,
                createdAt = 99L,
                updatedAt = 99L,
            ),
        )
        assertEquals(2, db.notebookDao().listVisible().size)

        backup.restoreFrom(ByteArrayInputStream(packageBytes))

        assertEquals(1, db.notebookDao().listVisible().size)
        assertEquals("Fizik", db.notebookDao().listVisible().single().title)
    }

    @Test
    fun bozukPaketMevcutVeriyiDegistirmez() {
        val packageBytes = ByteArrayOutputStream().also { backup.writeTo(it) }.toByteArray()
        val truncated = packageBytes.copyOf(packageBytes.size / 2)

        try {
            backup.restoreFrom(ByteArrayInputStream(truncated))
            fail("Bozuk paket kabul edilmemeliydi")
        } catch (_: BackupException) {
            // beklenen
        }

        assertNotNull(db.notebookDao().findById(NOTEBOOK_ID))
        assertEquals(1, db.strokeDao().listByPage(PAGE_ID).size)
        assertEquals(1, db.pdfAnnotationDao().listByDocument("pdf-sha").size)
    }

    @Test
    fun manifestSizPaketReddedilir() {
        val emptyZip = ByteArrayOutputStream().also { output ->
            java.util.zip.ZipOutputStream(output).use { it.finish() }
        }.toByteArray()
        try {
            backup.restoreFrom(ByteArrayInputStream(emptyZip))
            fail("Manifestsiz paket kabul edilmemeliydi")
        } catch (error: BackupException) {
            assertTrue(error.message.orEmpty().contains("manifest"))
        }
        assertNotNull(db.notebookDao().findById(NOTEBOOK_ID))
    }

    private fun seed() {
        db.notebookDao().insert(
            NotebookEntity(
                id = NOTEBOOK_ID,
                title = "Fizik",
                kind = NotebookKind.PAGED,
                createdAt = 1L,
                updatedAt = 2L,
            ),
        )
        db.pageDao().insert(
            PageEntity(
                id = PAGE_ID,
                notebookId = NOTEBOOK_ID,
                position = 0,
                templateId = "blank",
                widthPx = 1200,
                heightPx = 1600,
                createdAt = 1L,
                updatedAt = 2L,
            ),
        )
        db.layerDao().insert(
            LayerEntity(id = LAYER_ID, pageId = PAGE_ID, z = 0),
        )
        db.strokeDao().insert(
            StrokeEntity(
                id = STROKE_ID,
                pageId = PAGE_ID,
                layerId = LAYER_ID,
                tool = Tool.BALLPOINT,
                colorArgb = 0xff112233.toInt(),
                width = 2.5f,
                points = listOf(
                    StrokePoint(x = 10f, y = 20f, pressure = 20_000),
                    StrokePoint(x = 30f, y = 40f, pressure = 16_000),
                ),
                pointCount = 2,
                bbox = Bounds(10f, 20f, 30f, 40f),
                z = 0,
                createdAt = 3L,
            ),
        )
        db.recognitionDao().insert(
            RecognitionResultEntity(
                id = "reco-1",
                pageId = PAGE_ID,
                strokeIds = STROKE_ID.value,
                text = "fizik",
                languageTag = "tr",
                recognizerVer = "test",
                createdAt = 4L,
                updatedAt = 4L,
            ),
        )
        val ftsRowId = db.searchDao().insertFts(SearchFtsEntity(body = "fizik"))
        db.searchDao().insertDoc(
            SearchDocEntity(
                id = "doc-1",
                pageId = PAGE_ID,
                source = "ink",
                ftsRowId = ftsRowId,
            ),
        )
        db.pdfAnnotationDao().insert(
            PdfAnnotationEntity(
                documentKey = "pdf-sha",
                pageIndex = 0,
                z = 0,
                colorArgb = 0xff000000.toInt(),
                widthPoints = 1f,
                opacity = 1f,
                points = listOf(StrokePoint(x = 1f, y = 2f, pressure = 40_000)),
                updatedAt = 5L,
            ),
        )
    }

    private fun readManifest(bytes: ByteArray): BackupManifest {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == BackupManifest.MANIFEST_ENTRY) {
                    return BackupManifest.fromJson(zip.readBytes().toString(Charsets.UTF_8))
                }
                entry = zip.nextEntry
            }
        }
        fail("Manifest bulunamadı")
        error("erişilemez")
    }

    private fun zipEntries(bytes: ByteArray): List<String> = buildList {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                add(entry.name)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }

    private companion object {
        val NOTEBOOK_ID = NotebookId.of("nb-1")
        val PAGE_ID = PageId.of("page-1")
        val LAYER_ID = LayerId.of("layer-1")
        val STROKE_ID = StrokeId.of("stroke-1")
    }
}
