package com.bulent.smartnote

import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.ui.capture.QuickNoteActivity
import com.bulent.smartnote.ui.capture.SAVE_TAG
import com.bulent.smartnote.ui.capture.TEXT_FIELD_TAG
import com.bulent.smartnote.ui.capture.TITLE_FIELD_TAG
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Hızlı not ekranının gerçek veritabanına yazma ve arama indeksine ekleme akışı. */
@RunWith(AndroidJUnit4::class)
class QuickNoteActivityTest {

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

    @get:Rule
    val composeRule = createAndroidComposeRule<QuickNoteActivity>()

    @Before
    fun wakeTabletAndWaitForEditor() {
        wakeDeviceAndUnlock()
        composeRule.waitForTag(TITLE_FIELD_TAG)
    }

    @Test
    fun hizliNotKaydedilirVeAramadaBulunur() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = DatabaseProvider.get(context)

        composeRule.onNodeWithTag(TITLE_FIELD_TAG).performTextInput("Toplantı")
        composeRule.onNodeWithTag(TEXT_FIELD_TAG).performTextInput("Satır bir\nSatır iki")
        composeRule.onNodeWithTag(SAVE_TAG).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { composeRule.activity.isFinishing }

        val result = runBlocking {
            withContext(Dispatchers.IO) {
                val notebook = db.notebookDao().listVisible().firstOrNull { it.title == "Toplantı" }
                    ?: error("Hızlı not defteri yazılmadı")
                val page = db.pageDao().listByNotebook(notebook.id).single()
                val docs = db.searchDao().docsByPage(page.id)
                Triple(page.typedText, docs.size, db.searchDao().matchFts("\"satır\"*").size)
            }
        }

        assertEquals("Satır bir\nSatır iki", result.first)
        assertEquals(1, result.second)
        assertTrue("Hızlı not FTS indeksinde bulunmalı", result.third >= 1)
    }
}
