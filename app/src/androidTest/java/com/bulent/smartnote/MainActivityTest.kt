package com.bulent.smartnote

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.ui.library.TAG as LIBRARY_TAG
import com.bulent.smartnote.ui.settings.TAG as SETTINGS_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/**
 * Açılış, gezinme, tema ve dil davranışını gerçek etkinlik üzerinde doğrular.
 *
 * Her testten önce kayıtlı ayarlar silinir; böylece testler birbirinin dil/tema seçimini
 * devralmaz.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private val clearSettings = object : TestRule {
        override fun apply(base: Statement, description: Description): Statement =
            object : Statement() {
                override fun evaluate() {
                    ApplicationProvider.getApplicationContext<Context>()
                        .getSharedPreferences(AppSettings.PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .commit()
                    base.evaluate()
                }
            }
    }

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(clearSettings).around(composeRule)

    private fun settingsPrefs() = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(AppSettings.PREFS_NAME, Context.MODE_PRIVATE)

    @Test
    fun acilistaKutuphaneEkraniGosterilir() {
        composeRule.onNodeWithTag(LIBRARY_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Henüz defter yok.").assertIsDisplayed()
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
        composeRule.onNodeWithText("No notebooks yet.").assertIsDisplayed()
    }

    @Test
    fun varsayilanAyarYoksaKutuphaneTurkceAcilir() {
        assertNull(settingsPrefs().getString(AppSettings.KEY_LANGUAGE, null))
        composeRule.onNodeWithText("Kütüphane boş").assertIsDisplayed()
    }
}
