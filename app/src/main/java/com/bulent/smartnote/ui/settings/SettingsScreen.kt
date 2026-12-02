package com.bulent.smartnote.ui.settings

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val models by recognitionModels.state.collectAsStateWithLifecycle()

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
        }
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

const val TAG = "screen-settings"
const val RECOGNITION_MODELS_TAG = "settings-recognition-models"
const val RECOGNITION_MODEL_MESSAGE_TAG = "settings-recognition-message"
const val MODEL_ROW_TAG_PREFIX = "model-row-"
