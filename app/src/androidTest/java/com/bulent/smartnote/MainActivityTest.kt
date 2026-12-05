package com.bulent.smartnote

import android.content.Context
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.data.RecognitionProvider
import com.bulent.smartnote.recognition.FakeRecognizer
import com.bulent.smartnote.ui.common.TEMPLATE_CHIP_TAG_PREFIX
import com.bulent.smartnote.core.model.Tool
import com.bulent.smartnote.ui.editor.ADD_PAGE_CONFIRM_TAG
import com.bulent.smartnote.ui.editor.ADD_PAGE_TAG
import com.bulent.smartnote.ui.editor.BRUSH_TAG_PREFIX
import com.bulent.smartnote.ui.editor.CLEAR_SELECTION_TAG
import com.bulent.smartnote.ui.editor.DELETE_SELECTION_TAG
import com.bulent.smartnote.ui.editor.ERASER_TOOL_TAG
import com.bulent.smartnote.ui.editor.HAND_TOOL_TAG
import com.bulent.smartnote.ui.editor.LASSO_TOOL_TAG
import com.bulent.smartnote.ui.editor.PEN_TOOL_TAG
import com.bulent.smartnote.ui.editor.SELECTION_COUNT_TAG
import com.bulent.smartnote.ui.editor.ZOOM_IN_TAG
import com.bulent.smartnote.ui.editor.ZOOM_LEVEL_TAG
import com.bulent.smartnote.ui.editor.ZOOM_RESET_TAG
import com.bulent.smartnote.ui.editor.HIGHLIGHT_TAG
import com.bulent.smartnote.ui.editor.INK_SURFACE_TAG
import com.bulent.smartnote.ui.editor.RECOGNIZED_TEXT_TAG
import com.bulent.smartnote.ui.editor.RECOGNIZE_TAG
import com.bulent.smartnote.ui.editor.TEMPLATE_ACTION_TAG
import com.bulent.smartnote.ui.editor.TEMPLATE_CHANGE_CONFIRM_TAG
import com.bulent.smartnote.ui.editor.TEMPLATE_TAG_PREFIX
import com.bulent.smartnote.ui.editor.UNDO_TAG
import com.bulent.smartnote.ui.editor.WIDTH_TAG_PREFIX
import com.bulent.smartnote.ui.library.FAVORITE_TAG_PREFIX
import com.bulent.smartnote.ui.library.DELETE_FOLDER_CONFIRM_TAG
import com.bulent.smartnote.ui.library.DELETE_FOLDER_TAG_PREFIX
import com.bulent.smartnote.ui.library.FIELD_FOLDER_TITLE_TAG
import com.bulent.smartnote.ui.library.FIELD_TITLE_TAG
import com.bulent.smartnote.ui.library.FOLDER_BACK_TAG
import com.bulent.smartnote.ui.library.FOLDER_TAG_PREFIX
import com.bulent.smartnote.ui.library.MOVE_TARGET_TAG_PREFIX
import com.bulent.smartnote.ui.library.MOVE_TO_FOLDER_TAG_PREFIX
import com.bulent.smartnote.ui.library.NEW_FOLDER_TAG
import com.bulent.smartnote.ui.library.NOTEBOOK_TAG_PREFIX
import com.bulent.smartnote.ui.library.RENAME_FOLDER_CONFIRM_TAG
import com.bulent.smartnote.ui.library.RENAME_FOLDER_TAG_PREFIX
import com.bulent.smartnote.ui.library.PDF_ACTION_TAG
import com.bulent.smartnote.ui.library.TAG as LIBRARY_TAG
import com.bulent.smartnote.ui.pdf.TAG as PDF_TAG
import com.bulent.smartnote.ui.search.FIELD_TAG as SEARCH_FIELD_TAG
import com.bulent.smartnote.ui.search.RESULT_TAG as SEARCH_RESULT_TAG
import com.bulent.smartnote.ui.search.TAG as SEARCH_SCREEN_TAG
import com.bulent.smartnote.ui.settings.BACKUP_CREATE_TAG
import com.bulent.smartnote.ui.settings.BACKUP_RESTORE_TAG
import com.bulent.smartnote.ui.settings.RECOGNITION_MODELS_TAG
import com.bulent.smartnote.ui.settings.TAG as SETTINGS_TAG
import com.bulent.smartnote.ui.trash.TAG as TRASH_TAG
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/**
 * Açılış, kütüphane veri akışı (oluşturma, çöpe taşıma, geri yükleme), gezinme, tema ve dil
 * davranışını gerçek etkinlik + gerçek veritabanı üzerinde doğrular.
 *
 * Her testten önce ayarlar ve veritabanı temizlenir; testler birbirinin verisini devralmaz.
 */
private const val MAX_DRAW_ATTEMPTS = 4

@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun keepScreenOnForSuite() {
            keepScreenOnForTests(InstrumentationRegistry.getInstrumentation().targetContext)
        }

        @AfterClass
        @JvmStatic
        fun releaseScreenForSuite() {
            releaseScreenWakeLock()
        }
    }

    private val resetState = object : TestRule {
        override fun apply(base: Statement, description: Description): Statement =
            object : Statement() {
                override fun evaluate() {
                    val context = ApplicationProvider.getApplicationContext<Context>()
                    context.getSharedPreferences(AppSettings.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .commit()
                    runBlocking {
                        withContext(Dispatchers.IO) {
                            DatabaseProvider.get(context).notebookDao().deleteAll()
                            DatabaseProvider.get(context).folderDao().deleteAll()
                        }
                    }
                    // Tanıma akışı ağ ve model indirmesi gerektirmeden test edilir.
                    RecognitionProvider.recognizerOverride = FakeRecognizer()
                    base.evaluate()
                }
            }
    }

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(resetState).around(composeRule)

    @Before
    fun wakeTabletAndWaitForLibrary() {
        wakeDeviceAndUnlock()
        composeRule.waitForTag(LIBRARY_TAG)
    }

    @After
    fun clearRecognizerOverride() {
        RecognitionProvider.recognizerOverride = null
    }

    private fun settingsPrefs() = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(AppSettings.PREFS_NAME, Context.MODE_PRIVATE)

    private fun waitForText(text: String) {
        try {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes()
                    .isNotEmpty()
            }
        } catch (error: ComposeTimeoutException) {
            Log.e("SMARTNOTE_TEST", "Beklenen metin yok: $text\n${composeRule.onRoot().printToString()}")
            throw error
        }
    }

    private fun waitForTextGone(text: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun createNotebook(title: String) {
        composeRule.onNodeWithContentDescription("Yeni defter").performClick()
        composeRule.onNodeWithTag(FIELD_TITLE_TAG).performTextInput(title)
        composeRule.onNodeWithText("Oluştur").performClick()
        waitForText(title)
    }

    private fun openEditor(title: String) {
        composeRule.onNodeWithText(title).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(INK_SURFACE_TAG).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Pencere açılış animasyonu sürerken InputDispatcher düşük opaklıkta dokunuşları
     * düşürebiliyor. Bu yüzden çizgi sayısı görünene kadar sınırlı kez yeniden denenir; testin
     * doğrulaması (beklenen sayı) değişmez, yalnızca jestin cihaza ulaşması garanti edilir.
     */
    private fun drawStroke(expectedCount: Int) {
        repeat(MAX_DRAW_ATTEMPTS) {
            if (hasStrokeCount(expectedCount)) return
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(INK_SURFACE_TAG).performTouchInput {
                swipe(
                    start = centerLeft + Offset(40f, 0f),
                    end = centerRight - Offset(40f, 0f),
                    durationMillis = 120,
                )
            }
            if (awaitStrokeCount(expectedCount)) return
        }
        waitForText("$expectedCount çizgi")
    }

    /**
     * Silgi aracı seçiliyken dikey bir sürükleme yapar; yatay çizilen çizginin üzerinden geçer.
     * Çizgi sayısı beklenen değere inene kadar sınırlı kez yeniden denenir.
     */
    private fun eraseStroke(expectedCount: Int) {
        repeat(MAX_DRAW_ATTEMPTS) {
            if (hasStrokeCount(expectedCount)) return
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(INK_SURFACE_TAG).performTouchInput {
                // Sürükleme sayfanın tam yüksekliğine uzanmamalı: yakınlaştırılmış görünümde
                // düğüm ekrandan taştığı için sürüklemenin uçları görünür alanın dışına çıkıp
                // çizime denk gelmiyor. Çizgi sayfanın ortasında olduğundan merkezden geçen
                // kısa bir dikey sürükleme yeterli.
                swipe(
                    start = center + Offset(0f, -120f),
                    end = center + Offset(0f, 120f),
                    durationMillis = 160,
                )
            }
            if (awaitStrokeCount(expectedCount)) return
        }
        waitForText("$expectedCount çizgi")
    }

    /** Sayfa ortasındaki çizimleri içine alan bir kement (dörtgen) çizer. */
    private fun lassoAroundCenter() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(INK_SURFACE_TAG).performTouchInput {
            down(Offset(width * 0.15f, height * 0.35f))
            moveTo(Offset(width * 0.85f, height * 0.35f))
            moveTo(Offset(width * 0.85f, height * 0.65f))
            moveTo(Offset(width * 0.15f, height * 0.65f))
            moveTo(Offset(width * 0.15f, height * 0.35f))
            up()
        }
    }

    /** Defterin ilk sayfasındaki tüm çizim noktalarının ortalama y'si (taşımayı doğrular). */
    private fun averageStrokeY(context: Context, title: String): Float = runBlocking {
        withContext(Dispatchers.IO) {
            val db = DatabaseProvider.get(context)
            val notebook = db.notebookDao().listVisible().single { it.title == title }
            val page = db.pageDao().listByNotebook(notebook.id).first()
            db.strokeDao().listByPage(page.id)
                .flatMap { it.points }
                .map { it.y }
                .average()
                .toFloat()
        }
    }

    private fun hasStrokeCount(count: Int): Boolean =
        composeRule.onAllNodesWithText("$count çizgi", substring = true)
            .fetchSemanticsNodes().isNotEmpty()

    private fun awaitStrokeCount(count: Int): Boolean = try {
        composeRule.waitUntil(timeoutMillis = 2_000) { hasStrokeCount(count) }
        true
    } catch (_: ComposeTimeoutException) {
        false
    }

    @Test
    fun acilistaKutuphaneEkraniGosterilir() {
        composeRule.onNodeWithTag(LIBRARY_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Henüz defter yok", substring = true).assertIsDisplayed()
    }

    @Test
    fun ayarlarAcIlirVeGeriDonulur() {
        composeRule.onNodeWithContentDescription("Ayarlar").performClick()
        composeRule.onNodeWithTag(SETTINGS_TAG).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Geri").performClick()

        composeRule.onNodeWithTag(LIBRARY_TAG).assertIsDisplayed()
    }

    @Test
    fun temaSecimiUygulanirVeKaydedilir() {
        composeRule.onNodeWithContentDescription("Ayarlar").performClick()

        composeRule.onNodeWithText("AMOLED").performClick()

        composeRule.onNodeWithText("AMOLED").assertIsSelected()
        assertEquals(
            "Tema seçimi kalıcı olmalı",
            "AMOLED",
            settingsPrefs().getString(AppSettings.KEY_THEME_MODE, null),
        )
    }

    @Test
    fun dilDegisinceArayuzMetinleriIngilizceOlur() {
        composeRule.onNodeWithContentDescription("Ayarlar").performClick()

        composeRule.onNodeWithText("İngilizce").performClick()

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        assertEquals(
            "Dil seçimi kalıcı olmalı",
            "en",
            settingsPrefs().getString(AppSettings.KEY_LANGUAGE, null),
        )

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("No notebooks yet", substring = true).assertIsDisplayed()
    }

    @Test
    fun varsayilanAyarYoksaKutuphaneTurkceAcilir() {
        assertNull(settingsPrefs().getString(AppSettings.KEY_LANGUAGE, null))
        composeRule.onNodeWithText("Kütüphane boş").assertIsDisplayed()
    }

    @Test
    fun defterOlusturuluncaKutuphanedeGorunur() {
        createNotebook("Fizik Notları")

        composeRule.onNodeWithText("Fizik Notları").assertIsDisplayed()
        composeRule.onNodeWithText("1 sayfa").assertIsDisplayed()
        composeRule.onNodeWithText("Henüz defter yok", substring = true).assertDoesNotExist()
    }

    @Test
    fun secilenSablonIlkSayfayaUygulanir() {
        composeRule.onNodeWithContentDescription("Yeni defter").performClick()
        composeRule.onNodeWithTag("$TEMPLATE_CHIP_TAG_PREFIX-cornell")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(FIELD_TITLE_TAG).performTextInput("Cornell Notları")
        composeRule.onNodeWithText("Oluştur").performClick()
        waitForText("Cornell Notları")

        openEditor("Cornell Notları")

        composeRule.onNodeWithTag("$TEMPLATE_TAG_PREFIX-cornell").assertIsDisplayed()
    }

    @Test
    fun mevcutDeftereSablonlaSayfaEklenir() {
        createNotebook("Şablonlu defter")
        openEditor("Şablonlu defter")

        composeRule.onNodeWithTag(ADD_PAGE_TAG).performClick()
        composeRule.onNodeWithTag("$TEMPLATE_CHIP_TAG_PREFIX-grid")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(ADD_PAGE_CONFIRM_TAG).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("$TEMPLATE_TAG_PREFIX-grid")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("$TEMPLATE_TAG_PREFIX-grid").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Geri").performClick()
        waitForText("2 sayfa")
    }

    @Test
    fun mevcutSayfaninSablonuDegistirilirVeKalir() {
        createNotebook("Şablon değişimi")
        openEditor("Şablon değişimi")

        composeRule.onNodeWithTag(TEMPLATE_ACTION_TAG).performClick()
        composeRule.onNodeWithTag("$TEMPLATE_CHIP_TAG_PREFIX-cornell")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(TEMPLATE_CHANGE_CONFIRM_TAG).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("$TEMPLATE_TAG_PREFIX-cornell")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("$TEMPLATE_TAG_PREFIX-cornell").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Geri").performClick()
        waitForText("Şablon değişimi")
        openEditor("Şablon değişimi")

        composeRule.onNodeWithTag("$TEMPLATE_TAG_PREFIX-cornell").assertIsDisplayed()
    }

    @Test
    fun gunlukVeHaftalikPlanSablonlariCizilir() {
        composeRule.onNodeWithContentDescription("Yeni defter").performClick()
        composeRule.onNodeWithTag("$TEMPLATE_CHIP_TAG_PREFIX-daily-planner")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(FIELD_TITLE_TAG).performTextInput("Planlar")
        composeRule.onNodeWithText("Oluştur").performClick()
        waitForText("Planlar")

        openEditor("Planlar")
        composeRule.onNodeWithTag("$TEMPLATE_TAG_PREFIX-daily-planner").assertIsDisplayed()

        composeRule.onNodeWithTag(TEMPLATE_ACTION_TAG).performClick()
        composeRule.onNodeWithTag("$TEMPLATE_CHIP_TAG_PREFIX-weekly-planner")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(TEMPLATE_CHANGE_CONFIRM_TAG).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("$TEMPLATE_TAG_PREFIX-weekly-planner")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("$TEMPLATE_TAG_PREFIX-weekly-planner").assertIsDisplayed()
    }

    @Test
    fun planTarihiTabletSaatindenGelir() {
        composeRule.onNodeWithContentDescription("Yeni defter").performClick()
        composeRule.onNodeWithTag("$TEMPLATE_CHIP_TAG_PREFIX-daily-planner")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(FIELD_TITLE_TAG).performTextInput("Tarihli plan")
        composeRule.onNodeWithText("Oluştur").performClick()
        waitForText("Tarihli plan")
        openEditor("Tarihli plan")

        val today = LocalDate.now()
        composeRule.onNodeWithContentDescription("plan:$today", substring = true).assertExists()
    }

    @Test
    fun planaGecinceTarihEskiOlusturmaAnindanGelmez() {
        createNotebook("Eski sayfa")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = DatabaseProvider.get(context)
        val yesterday = LocalDate.now().minusDays(1)
        val yesterdayMillis = yesterday.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runBlocking {
            withContext(Dispatchers.IO) {
                val notebook = db.notebookDao().listVisible().single { it.title == "Eski sayfa" }
                val page = db.pageDao().listByNotebook(notebook.id).single()
                db.pageDao().update(page.copy(createdAt = yesterdayMillis))
            }
        }

        openEditor("Eski sayfa")
        composeRule.onNodeWithTag(TEMPLATE_ACTION_TAG).performClick()
        composeRule.onNodeWithTag("$TEMPLATE_CHIP_TAG_PREFIX-daily-planner")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(TEMPLATE_CHANGE_CONFIRM_TAG).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("$TEMPLATE_TAG_PREFIX-daily-planner")
                .fetchSemanticsNodes().isNotEmpty()
        }

        val today = LocalDate.now()
        composeRule.onNodeWithContentDescription("plan:$today", substring = true).assertExists()
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("plan:$yesterday", substring = true)
                .fetchSemanticsNodes().size,
        )
    }

    @Test
    fun bosBasliklaDefterOlusturulamaz() {
        composeRule.onNodeWithContentDescription("Yeni defter").performClick()

        composeRule.onNodeWithText("Oluştur").assertIsNotEnabled()
    }

    @Test
    fun cizimKaydedilirVeDefterYenidenAcilincaKalir() {
        createNotebook("Çizim")
        openEditor("Çizim")

        drawStroke(1)
        waitForText("1 çizgi")

        composeRule.onNodeWithContentDescription("Geri").performClick()
        waitForText("Çizim")
        openEditor("Çizim")

        waitForText("1 çizgi")
        composeRule.onNodeWithText("Kalemle yazmaya başla").assertDoesNotExist()
    }

    @Test
    fun geriAlSonCizimiKaldirir() {
        createNotebook("Geri al")
        openEditor("Geri al")
        drawStroke(1)
        waitForText("1 çizgi")
        drawStroke(2)
        waitForText("2 çizgi")

        composeRule.onNodeWithTag(UNDO_TAG).performClick()

        waitForText("1 çizgi")
    }

    @Test
    fun silgiCizimiSilerVeGeriAlGeriGetirir() {
        createNotebook("Silgi")
        openEditor("Silgi")
        drawStroke(1)
        waitForText("1 çizgi")

        composeRule.onNodeWithTag(ERASER_TOOL_TAG).performClick()
        eraseStroke(0)
        waitForText("0 çizgi")

        composeRule.onNodeWithTag(UNDO_TAG).performClick()
        waitForText("1 çizgi")

        composeRule.onNodeWithTag(PEN_TOOL_TAG).performClick()
        drawStroke(2)
        waitForText("2 çizgi")
    }

    @Test
    fun kementSecimiCizimleriTasirVeSilinenGeriAlinir() {
        createNotebook("Kement")
        openEditor("Kement")
        drawStroke(1)
        drawStroke(2)
        waitForText("2 çizgi")

        val context = ApplicationProvider.getApplicationContext<Context>()
        val before = averageStrokeY(context, "Kement")

        composeRule.onNodeWithTag(LASSO_TOOL_TAG).performClick()
        lassoAroundCenter()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(SELECTION_COUNT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        waitForText("2 seçili")

        // Seçim sınır kutusunun içinden başlayan sürükleme seçimi taşır.
        composeRule.onNodeWithTag(INK_SURFACE_TAG).performTouchInput {
            swipe(start = center, end = center + Offset(0f, 200f), durationMillis = 200)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            averageStrokeY(context, "Kement") > before + 150f
        }
        waitForText("2 çizgi")

        composeRule.onNodeWithTag(DELETE_SELECTION_TAG).performClick()
        waitForText("0 çizgi")

        composeRule.onNodeWithTag(UNDO_TAG).performClick()
        waitForText("2 çizgi")
    }

    @Test
    fun yakinlastirmaKaydirmaSilgiVeKementiBozmaz() {
        createNotebook("Yakınlaştır")
        openEditor("Yakınlaştır")
        drawStroke(1)
        waitForText("1 çizgi")

        composeRule.onNodeWithTag(ZOOM_IN_TAG).performClick()
        composeRule.onNodeWithTag(ZOOM_IN_TAG).performClick()
        composeRule.onNodeWithTag(ZOOM_LEVEL_TAG).assertExists()
        waitForText("225%")

        // Kement, ölçekli görünümde de doğru çizimi seçmeli.
        composeRule.onNodeWithTag(LASSO_TOOL_TAG).performClick()
        lassoAroundCenter()
        waitForText("1 seçili")
        composeRule.onNodeWithTag(CLEAR_SELECTION_TAG).performClick()

        // Silgi de ölçekli görünümde doğru çizimi silmeli.
        composeRule.onNodeWithTag(ERASER_TOOL_TAG).performClick()
        eraseStroke(0)
        waitForText("0 çizgi")

        composeRule.onNodeWithTag(UNDO_TAG).performClick()
        waitForText("1 çizgi")

        // Kaydırma aracı görünümü taşır, çizim üretmez.
        composeRule.onNodeWithTag(HAND_TOOL_TAG).performClick()
        composeRule.onNodeWithTag(INK_SURFACE_TAG).performTouchInput {
            swipe(start = center, end = center + Offset(300f, 300f), durationMillis = 200)
        }
        waitForText("1 çizgi")

        composeRule.onNodeWithTag(ZOOM_RESET_TAG).performClick()
        waitForText("100%")
    }

    /** İki parmakla sayfayı dışa doğru açarak yakınlaştırır. */
    private fun pinchOut() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(INK_SURFACE_TAG).performTouchInput {
            down(0, center - Offset(80f, 0f))
            down(1, center + Offset(80f, 0f))
            moveTo(0, center - Offset(240f, 0f))
            moveTo(1, center + Offset(240f, 0f))
            up(0)
            up(1)
        }
    }

    @Test
    fun ikiParmaklaYakinlastirilirVeCizimUretilmez() {
        createNotebook("Pinch")
        openEditor("Pinch")
        waitForText("0 çizgi")
        composeRule.onNodeWithTag(ZOOM_RESET_TAG).assertIsNotEnabled()

        pinchOut()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("100%").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag(ZOOM_RESET_TAG).assertIsEnabled()

        // İki parmaklı jest çizim üretmemeli.
        waitForText("0 çizgi")

        composeRule.onNodeWithTag(ZOOM_RESET_TAG).performClick()
        waitForText("100%")
    }

    /** Defterin ilk sayfasındaki çizimler, yazılma sırasında. */
    private fun strokesOf(context: Context, title: String) = runBlocking {
        withContext(Dispatchers.IO) {
            val db = DatabaseProvider.get(context)
            val notebook = db.notebookDao().listVisible().single { it.title == title }
            val page = db.pageDao().listByNotebook(notebook.id).first()
            db.strokeDao().listByPage(page.id)
        }
    }

    @Test
    fun fircaVeKalinlikSecimiCizimeYansir() {
        createNotebook("Fırça")
        openEditor("Fırça")

        composeRule.onNodeWithTag("${BRUSH_TAG_PREFIX}highlighter").performClick()
        composeRule.onNodeWithTag("${WIDTH_TAG_PREFIX}thick").performClick()
        drawStroke(1)

        val highlighter = strokesOf(
            ApplicationProvider.getApplicationContext(),
            "Fırça",
        ).single()
        assertEquals(Tool.HIGHLIGHTER, highlighter.tool)
        assertEquals(18f * 1.6f, highlighter.width, 0.01f)
        assertTrue("Fosforlu yarı saydam çizilmeli", highlighter.opacity < 1f)

        composeRule.onNodeWithTag("${BRUSH_TAG_PREFIX}pencil").performClick()
        composeRule.onNodeWithTag("${WIDTH_TAG_PREFIX}thin").performClick()
        drawStroke(2)

        val pencil = strokesOf(
            ApplicationProvider.getApplicationContext(),
            "Fırça",
        ).last()
        assertEquals(Tool.PENCIL, pencil.tool)
        assertEquals(1.5f * 0.7f, pencil.width, 0.01f)

        // Fırça seçimi kalem dışındaki araçlarda gizlenir.
        composeRule.onNodeWithTag(ERASER_TOOL_TAG).performClick()
        composeRule.onNodeWithTag("${BRUSH_TAG_PREFIX}pencil").assertDoesNotExist()
    }

    @Test
    fun fosforluMurekkebinAltindaVeSabitKalinliktaCizilir() {
        createNotebook("Fosforlu")
        openEditor("Fosforlu")

        // Önce koyu mürekkep çizgisi, sonra aynı hattın üzerine fosforlu kalem.
        drawStroke(1)
        composeRule.onNodeWithTag("${BRUSH_TAG_PREFIX}highlighter").performClick()
        composeRule.onNodeWithTag("${WIDTH_TAG_PREFIX}thick").performClick()
        drawStroke(2)
        waitForText("2 çizgi")

        val pixels = composeRule.onNodeWithTag(INK_SURFACE_TAG)
            .captureToImage()
            .toPixelMap()
        val centerX = pixels.width / 2
        val centerY = pixels.height / 2

        // Fosforlu mürekkebin altında çizildiği için kesişimde koyu çizgi korunur.
        val crossing = pixels[centerX, centerY]
        assertTrue(
            "Kesişim koyu kalmalı, sarıya bulanmamalı: $crossing",
            crossing.red < 0.35f && crossing.blue < 0.35f,
        )

        // Mürekkebin dışında kalan bantta fosforlu renk yarı saydam görünür.
        val band = pixels[centerX, centerY + 14]
        assertTrue(
            "Fosforlu bant görünmeli: $band",
            band.alpha > 0.15f && band.blue < band.red,
        )
    }

    @Test
    fun tanimaMetniUretirVeDefterYenidenAcilincaKalir() {
        createNotebook("Tanıma")
        openEditor("Tanıma")
        drawStroke(1)
        waitForText("1 çizgi")

        composeRule.onNodeWithTag(RECOGNIZE_TAG).performClick()
        waitForText(FakeRecognizer.DEFAULT_TEXT)
        composeRule.onNodeWithTag(RECOGNIZED_TEXT_TAG).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Geri").performClick()
        waitForText("Tanıma")
        openEditor("Tanıma")

        waitForText(FakeRecognizer.DEFAULT_TEXT)
        composeRule.onNodeWithTag(RECOGNIZED_TEXT_TAG).assertIsDisplayed()
    }

    @Test
    fun yaziYokkenTaniDugmesiPasiftir() {
        createNotebook("Boş tanıma")
        openEditor("Boş tanıma")

        composeRule.onNodeWithTag(RECOGNIZE_TAG).assertIsNotEnabled()
    }

    @Test
    fun tanimaMetniAranabilirVeSonucSayfayiVurgular() {
        createNotebook("Arama")
        openEditor("Arama")
        drawStroke(1)
        waitForText("1 çizgi")
        composeRule.onNodeWithTag(RECOGNIZE_TAG).performClick()
        waitForText(FakeRecognizer.DEFAULT_TEXT)

        composeRule.onNodeWithContentDescription("Geri").performClick()
        waitForText("Arama")

        composeRule.onNodeWithContentDescription("Arama").performClick()
        composeRule.onNodeWithTag(SEARCH_SCREEN_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("MERHABA")
        composeRule.onNodeWithText("Ara").performClick()

        waitForText(FakeRecognizer.DEFAULT_TEXT)
        composeRule.onNodeWithTag(SEARCH_RESULT_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(SEARCH_RESULT_TAG).performClick()

        waitForText("1 çizgi")
        composeRule.onNodeWithTag(HIGHLIGHT_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(RECOGNIZED_TEXT_TAG).assertIsDisplayed()
    }

    @Test
    fun geriAlTanimaSonucunuAramadanKaldirir() {
        createNotebook("Arama geri")
        openEditor("Arama geri")
        drawStroke(1)
        waitForText("1 çizgi")
        composeRule.onNodeWithTag(RECOGNIZE_TAG).performClick()
        waitForText(FakeRecognizer.DEFAULT_TEXT)

        composeRule.onNodeWithTag(UNDO_TAG).performClick()
        waitForTextGone(FakeRecognizer.DEFAULT_TEXT)
        waitForText("0 çizgi")

        composeRule.onNodeWithContentDescription("Geri").performClick()
        waitForText("Arama geri")
        composeRule.onNodeWithContentDescription("Arama").performClick()
        composeRule.onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("MERHABA")
        composeRule.onNodeWithText("Ara").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Sonuç bulunamadı")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun pdfEkraniPdfSeciminiSunar() {
        createNotebook("PDF test")
        composeRule.onNodeWithTag(PDF_ACTION_TAG).performClick()

        composeRule.onNodeWithTag(PDF_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("PDF seç").assertIsDisplayed()
    }

    @Test
    fun ayarlardaElYazisiModelleriListelenir() {
        composeRule.onNodeWithContentDescription("Ayarlar").performClick()

        composeRule.onNodeWithTag(SETTINGS_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(RECOGNITION_MODELS_TAG).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Türkçe el yazısı").assertIsDisplayed()
        composeRule.onNodeWithText("İngilizce el yazısı").assertIsDisplayed()
        composeRule.onNodeWithText("Yalnızca Wi-Fi ile indir").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(BACKUP_CREATE_TAG).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(BACKUP_RESTORE_TAG).assertIsDisplayed()
    }

    @Test
    fun defterFavoriyeAlinincaListeBasinaGecerVeDurumSaklanir() {
        createNotebook("Favori testi")
        createNotebook("Yeni defter")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ids = runBlocking {
            withContext(Dispatchers.IO) {
                DatabaseProvider.get(context).notebookDao().listVisible()
                    .associate { it.title to it.id }
            }
        }
        val favoriteId = ids.getValue("Favori testi")
        val newerId = ids.getValue("Yeni defter")
        val favoriteTag = FAVORITE_TAG_PREFIX + favoriteId.value
        val notebookTag = NOTEBOOK_TAG_PREFIX + favoriteId.value
        val newerTag = NOTEBOOK_TAG_PREFIX + newerId.value

        // İki defter aynı milisaniyede oluşturulsa bile "daha yeni" sırası belirgin olsun.
        runBlocking {
            withContext(Dispatchers.IO) {
                val dao = DatabaseProvider.get(context).notebookDao()
                dao.update(dao.findById(favoriteId)!!.copy(updatedAt = 1_000L))
                dao.update(dao.findById(newerId)!!.copy(updatedAt = 2_000L))
            }
        }

        composeRule.onNodeWithTag(favoriteTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription("Favorilerden çıkar")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) { isBefore(notebookTag, newerTag) }
        assertTrue(
            "Favori defter listenin başına geçmeli",
            isBefore(notebookTag, newerTag),
        )
        assertTrue(
            "Favori durumu veritabanına yazılmalı",
            runBlocking {
                withContext(Dispatchers.IO) {
                    DatabaseProvider.get(context).notebookDao().findById(favoriteId)!!.isFavorite
                }
            },
        )

        composeRule.onNodeWithTag(favoriteTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription("Favorilere ekle")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) { isBefore(newerTag, notebookTag) }
        assertTrue(
            "Favorilik kaldırılınca daha yeni defter öne geçmeli",
            isBefore(newerTag, notebookTag),
        )
        assertFalse(
            "Favori durumu kaldırılınca veritabanına yazılmalı",
            runBlocking {
                withContext(Dispatchers.IO) {
                    DatabaseProvider.get(context).notebookDao().findById(favoriteId)!!.isFavorite
                }
            },
        )
    }

    private fun isBefore(firstTag: String, secondTag: String): Boolean {
        val first = composeRule.onNodeWithTag(firstTag).fetchSemanticsNode().boundsInRoot
        val second = composeRule.onNodeWithTag(secondTag).fetchSemanticsNode().boundsInRoot
        return first.top < second.top || (first.top == second.top && first.left < second.left)
    }

    @Test
    fun klasorOlusturulurDefterTasinirVeKlasorGezinmesiCalisir() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        createNotebook("Ders Notu")

        composeRule.onNodeWithTag(NEW_FOLDER_TAG).performClick()
        composeRule.onNodeWithTag(FIELD_FOLDER_TITLE_TAG).performTextInput("Dersler")
        composeRule.onNodeWithText("Oluştur").performClick()
        waitForText("Dersler")

        val notebookId = notebookId(context, "Ders Notu")
        val folderId = folderId(context, "Dersler")

        // Defter kökten klasöre taşınır; kök listede artık görünmez.
        composeRule.onNodeWithTag(MOVE_TO_FOLDER_TAG_PREFIX + notebookId).performClick()
        composeRule.onNodeWithTag(MOVE_TARGET_TAG_PREFIX + folderId).performClick()
        waitForTextGone("Ders Notu")
        assertEquals(folderId, notebookFolderId(context, "Ders Notu"))

        // Klasör açılınca taşınan defter içinde görünür.
        composeRule.onNodeWithTag(FOLDER_TAG_PREFIX + folderId).performClick()
        waitForText("Ders Notu")

        // Klasör içinde oluşturulan klasör iç içe kalır.
        composeRule.onNodeWithTag(NEW_FOLDER_TAG).performClick()
        composeRule.onNodeWithTag(FIELD_FOLDER_TITLE_TAG).performTextInput("Alt klasör")
        composeRule.onNodeWithText("Oluştur").performClick()
        waitForText("Alt klasör")

        composeRule.onNodeWithTag(FOLDER_BACK_TAG).performClick()
        waitForTextGone("Ders Notu")
        // Kökte yalnızca üst klasör görünür; alt klasör içine gizlenir.
        waitForTextGone("Alt klasör")
        assertEquals(folderId, folderParentId(context, "Alt klasör"))

        composeRule.onNodeWithTag(FOLDER_TAG_PREFIX + folderId).performClick()
        waitForText("Ders Notu")
        waitForText("Alt klasör")
        assertEquals(folderId, folderParentId(context, "Alt klasör"))
    }

    @Test
    fun klasorYenidenAdlandirilirVeSilininceDefterlerKokeDoner() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        createNotebook("Fizik")

        composeRule.onNodeWithTag(NEW_FOLDER_TAG).performClick()
        composeRule.onNodeWithTag(FIELD_FOLDER_TITLE_TAG).performTextInput("Dersler")
        composeRule.onNodeWithText("Oluştur").performClick()
        waitForText("Dersler")

        val notebookId = notebookId(context, "Fizik")
        val folderId = folderId(context, "Dersler")
        composeRule.onNodeWithTag(MOVE_TO_FOLDER_TAG_PREFIX + notebookId).performClick()
        composeRule.onNodeWithTag(MOVE_TARGET_TAG_PREFIX + folderId).performClick()
        waitForTextGone("Fizik")

        // Yeniden adlandırma karta ve veritabanına yansır.
        composeRule.onNodeWithTag(RENAME_FOLDER_TAG_PREFIX + folderId).performClick()
        composeRule.onNodeWithTag(FIELD_FOLDER_TITLE_TAG).performTextReplacement("Derslerim")
        composeRule.onNodeWithTag(RENAME_FOLDER_CONFIRM_TAG).performClick()
        waitForText("Derslerim")
        assertEquals(listOf("Derslerim"), folderTitles(context))

        // Silme onaylanınca klasör gider, içindeki defter silinmeden köke döner.
        composeRule.onNodeWithTag(DELETE_FOLDER_TAG_PREFIX + folderId).performClick()
        composeRule.onNodeWithTag(DELETE_FOLDER_CONFIRM_TAG).performClick()
        waitForTextGone("Derslerim")
        waitForText("Fizik")
        assertNull("Defter köke taşınmalı", notebookFolderId(context, "Fizik"))
        assertTrue("Klasör silinmeli", folderTitles(context).isEmpty())
    }

    private fun folderTitles(context: Context): List<String> = runBlocking {
        withContext(Dispatchers.IO) {
            DatabaseProvider.get(context).folderDao().listAll().map { it.title }
        }
    }

    private fun notebookId(context: Context, title: String): String = runBlocking {
        withContext(Dispatchers.IO) {
            DatabaseProvider.get(context).notebookDao().listVisible()
                .single { it.title == title }.id.value
        }
    }

    private fun folderId(context: Context, title: String): String = runBlocking {
        withContext(Dispatchers.IO) {
            DatabaseProvider.get(context).folderDao().listAll()
                .single { it.title == title }.id.value
        }
    }

    private fun notebookFolderId(context: Context, title: String): String? = runBlocking {
        withContext(Dispatchers.IO) {
            DatabaseProvider.get(context).notebookDao().listVisible()
                .single { it.title == title }.folderId?.value
        }
    }

    private fun folderParentId(context: Context, title: String): String? = runBlocking {
        withContext(Dispatchers.IO) {
            DatabaseProvider.get(context).folderDao().listAll()
                .single { it.title == title }.parentId?.value
        }
    }

    @Test
    fun coptakiDefterGeriYuklenebilir() {
        createNotebook("Kimya")

        composeRule.onNodeWithText("Çöpe taşı").performClick()
        waitForTextGone("Kimya")

        composeRule.onNodeWithContentDescription("Geri dönüşüm kutusu").performClick()
        composeRule.onNodeWithTag(TRASH_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Kimya").assertIsDisplayed()

        composeRule.onNodeWithText("Geri yükle").performClick()
        waitForText("Çöp kutusu boş")

        composeRule.onNodeWithContentDescription("Geri").performClick()
        waitForText("Kimya")
        composeRule.onNodeWithTag(LIBRARY_TAG).assertIsDisplayed()
    }
}
