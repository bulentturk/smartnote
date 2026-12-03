package com.bulent.smartnote.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bulent.smartnote.backup.SmartnoteBackup
import com.bulent.smartnote.core.database.SmartnoteDatabase
import com.bulent.smartnote.core.ui.locale.AppLanguage
import com.bulent.smartnote.core.ui.theme.ThemeMode
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.recognition.HandwritingLanguage
import com.bulent.smartnote.recognition.ModelDownloadResult
import com.bulent.smartnote.recognition.RecognitionModelStore
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Ayarlar > Yedekleme'deki gerçek "Yedek oluştur" düğmesini çalıştırır ve düğmenin
 * başlattığı SAF sözleşmesini yakalar. Dosya sağlayıcısı MIME türüne göre uzantı
 * ekleyebildiği için sözleşme `application/zip` olmamalı; aksi halde `.smartnote`
 * adı `.smartnote.zip` olur.
 */
@RunWith(AndroidJUnit4::class)
class BackupDocumentContractTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var databaseName: String
    private lateinit var database: SmartnoteDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseName = "settings-contract-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)
        database = SmartnoteDatabase.build(context, databaseName)
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun yedekButonuSmartnoteAdiVeMimeTuruylaCreateDocumentBaslatir() {
        val registry = CapturingRegistry(context)
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        val backup = BackupViewModel(
            backup = SmartnoteBackup(
                database = database,
                tempDirectory = File(context.cacheDir, "settings-contract-${UUID.randomUUID()}"),
                filesRoot = File(context.filesDir, "settings-contract-files"),
            ),
            contentResolver = context.contentResolver,
        )
        val models = RecognitionModelsViewModel(
            store = FakeModelStore(),
            settings = AppSettings(context),
        )

        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    SettingsScreen(
                        themeMode = ThemeMode.LIGHT,
                        onThemeModeChange = {},
                        language = AppLanguage.TURKISH,
                        onLanguageChange = {},
                        recognitionModels = models,
                        backup = backup,
                        onRestoreComplete = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag(BACKUP_CREATE_TAG)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        val intent = requireNotNull(registry.lastIntent) {
            "Yedek oluştur düğmesi CreateDocument başlatmadı"
        }
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
        assertEquals("application/x-smartnote", intent.type)
        val title = requireNotNull(intent.getStringExtra(Intent.EXTRA_TITLE)) {
            "CreateDocument önerilen dosya adını taşımıyor"
        }
        assertTrue(
            "Beklenen smartnote-YYYYMMDD-HHMM.smartnote adı, bulunan: $title",
            title.matches(Regex("""smartnote-\d{8}-\d{4}\.smartnote""")),
        )
        assertFalse("Dosya adı .zip ile bitmemeli", title.endsWith(".zip"))
    }

    private class CapturingRegistry(private val context: Context) : ActivityResultRegistry() {
        var lastIntent: Intent? = null

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            lastIntent = contract.createIntent(context, input)
        }
    }

    private class FakeModelStore : RecognitionModelStore {
        override suspend fun isDownloaded(language: HandwritingLanguage): Boolean = false

        override suspend fun download(
            language: HandwritingLanguage,
            wifiOnly: Boolean,
        ): ModelDownloadResult = ModelDownloadResult.Downloaded

        override suspend fun delete(language: HandwritingLanguage): ModelDownloadResult =
            ModelDownloadResult.Deleted
    }
}
