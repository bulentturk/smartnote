package com.bulent.smartnote.ui.settings

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bulent.smartnote.R
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.core.ui.locale.AppLanguage
import com.bulent.smartnote.core.ui.theme.ThemeMode
import com.bulent.smartnote.recognition.HandwritingLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ayarlar: tema modu, arayüz dili ve el yazısı tanıma modelleri. Tema/dil seçimleri anında
 * uygulanır ve `AppSettings` ile kalıcı tutulur. Modeller yalnızca kullanıcı "İndir"e basınca
 * indirilir; tanıma cihazda çalışır.
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    recognitionModels: RecognitionModelsViewModel,
    backup: BackupViewModel,
    onRestoreComplete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // SAF başlatıcıları için ActivityResultRegistryOwner bazı test/önizleme ortamlarında
    // NavHost içinde sağlanmıyor; PdfScreen'deki gibi etkinlikten bulup yayıyoruz.
    val owner = LocalActivityResultRegistryOwner.current
        ?: LocalView.current.context.findComponentActivity()
        ?: LocalContext.current.findComponentActivity()
    if (owner != null) {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
            SettingsScreenContent(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                language = language,
                onLanguageChange = onLanguageChange,
                recognitionModels = recognitionModels,
                backup = backup,
                onRestoreComplete = onRestoreComplete,
                onBack = onBack,
                modifier = modifier,
            )
        }
    } else {
        SettingsScreenContent(
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            language = language,
            onLanguageChange = onLanguageChange,
            recognitionModels = recognitionModels,
            backup = backup,
            onRestoreComplete = onRestoreComplete,
            onBack = onBack,
            modifier = modifier,
        )
    }
}

@Composable
private fun SettingsScreenContent(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    recognitionModels: RecognitionModelsViewModel,
    backup: BackupViewModel,
    onRestoreComplete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val models by recognitionModels.state.collectAsStateWithLifecycle()
    val backupState by backup.state.collectAsStateWithLifecycle()
    var pendingRestoreUri by rememberSaveable { mutableStateOf<String?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        // Tanınmayan özel MIME, dosya seçicinin .smartnote adına .zip eklemesini önler.
        contract = ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
    ) { uri -> uri?.let(backup::createBackup) }
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { pendingRestoreUri = it.toString() } }

    LaunchedEffect(backupState.restoredAt) {
        if (backupState.restoredAt != null) {
            backupState.safetyBackupName?.let { name ->
                Toast.makeText(
                    context,
                    context.getString(R.string.settings_backup_safety_created, name),
                    Toast.LENGTH_LONG,
                ).show()
            }
            backup.consumeRestored()
            onRestoreComplete()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(TAG),
        topBar = {
            SmartnoteTopBar(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
                backContentDescription = stringResource(R.string.action_back),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_theme_title))
            Column(modifier = Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    SelectionRow(
                        label = stringResource(mode.labelResource()),
                        selected = mode == themeMode,
                        onClick = { onThemeModeChange(mode) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            SectionTitle(stringResource(R.string.settings_language_title))
            Column(modifier = Modifier.selectableGroup()) {
                AppLanguage.entries.forEach { option ->
                    SelectionRow(
                        label = stringResource(option.labelResource()),
                        selected = option == language,
                        onClick = { onLanguageChange(option) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            SectionTitle(stringResource(R.string.settings_recognition_title))
            Text(
                text = stringResource(R.string.settings_recognition_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.testTag(RECOGNITION_MODELS_TAG)) {
                HandwritingLanguage.entries.forEach { option ->
                    ModelRow(
                        language = option,
                        downloaded = models.downloaded[option] == true,
                        busy = option in models.busy,
                        onDownload = { recognitionModels.download(option) },
                        onDelete = { recognitionModels.delete(option) },
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_wifi_only),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = models.wifiOnly,
                    onCheckedChange = recognitionModels::setWifiOnly,
                )
            }
            models.message?.let { message ->
                Text(
                    text = stringResource(message.messageResource()),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .testTag(RECOGNITION_MODEL_MESSAGE_TAG),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            SectionTitle(stringResource(R.string.settings_backup_title))
            Text(
                text = stringResource(R.string.settings_backup_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .testTag(BACKUP_SECTION_TAG),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(Date())
                        createBackupLauncher.launch(backupFileName(stamp))
                    },
                    enabled = !backupState.busy,
                    modifier = Modifier.testTag(BACKUP_CREATE_TAG),
                ) {
                    Text(stringResource(R.string.settings_backup_create))
                }
                OutlinedButton(
                    onClick = {
                        openBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                    enabled = !backupState.busy,
                    modifier = Modifier.testTag(BACKUP_RESTORE_TAG),
                ) {
                    Text(stringResource(R.string.settings_backup_restore))
                }
                if (backupState.busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }
            backupState.message?.let { message ->
                Text(
                    text = stringResource(
                        when (message) {
                            BackupMessage.CREATED -> R.string.settings_backup_created
                            BackupMessage.RESTORED -> R.string.settings_backup_restored
                            BackupMessage.FAILED -> R.string.settings_backup_failed
                        },
                    ),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .testTag(BACKUP_MESSAGE_TAG),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message == BackupMessage.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            backupState.detail?.let { detail ->
                Text(
                    text = detail,
                    modifier = Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text(stringResource(R.string.settings_backup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.settings_backup_restore_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        backup.restore(Uri.parse(uri))
                    },
                ) {
                    Text(stringResource(R.string.settings_backup_restore_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ModelRow(
    language: HandwritingLanguage,
    downloaded: Boolean,
    busy: Boolean,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(MODEL_ROW_TAG_PREFIX + language.name.lowercase())
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(language.labelResource()),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(
                    if (downloaded) {
                        R.string.model_status_downloaded
                    } else {
                        R.string.model_status_not_downloaded
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            busy -> CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
            )
            downloaded -> TextButton(onClick = onDelete) {
                Text(stringResource(R.string.model_action_delete))
            }
            else -> TextButton(onClick = onDownload) {
                Text(stringResource(R.string.model_action_download))
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(vertical = 12.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SelectionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            modifier = Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

private fun ThemeMode.labelResource(): Int = when (this) {
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
    ThemeMode.AMOLED -> R.string.theme_amoled
    ThemeMode.PAPER -> R.string.theme_paper
}

private fun AppLanguage.labelResource(): Int = when (this) {
    AppLanguage.TURKISH -> R.string.language_turkish
    AppLanguage.ENGLISH -> R.string.language_english
}

private fun HandwritingLanguage.labelResource(): Int = when (this) {
    HandwritingLanguage.TURKISH -> R.string.model_turkish
    HandwritingLanguage.ENGLISH -> R.string.model_english
}

private fun ModelMessage.messageResource(): Int = when (this) {
    ModelMessage.WIFI_REQUIRED -> R.string.model_wifi_required
    ModelMessage.DOWNLOAD_FAILED -> R.string.model_download_failed
}

private fun Context.findComponentActivity(): ComponentActivity? {
    var current: Context? = this
    while (current != null) {
        if (current is ComponentActivity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}

const val TAG = "screen-settings"
const val BACKUP_MIME_TYPE = "application/x-smartnote"

fun backupFileName(stamp: String): String = "smartnote-$stamp.smartnote"

const val RECOGNITION_MODELS_TAG = "settings-recognition-models"
const val RECOGNITION_MODEL_MESSAGE_TAG = "settings-recognition-message"
const val MODEL_ROW_TAG_PREFIX = "model-row-"
const val BACKUP_SECTION_TAG = "settings-backup"
const val BACKUP_CREATE_TAG = "settings-backup-create"
const val BACKUP_RESTORE_TAG = "settings-backup-restore"
const val BACKUP_MESSAGE_TAG = "settings-backup-message"
