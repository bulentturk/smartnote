package com.bulent.smartnote.ui.capture

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bulent.smartnote.R
import com.bulent.smartnote.core.ui.component.SmartnoteTopBar
import com.bulent.smartnote.core.ui.locale.ProvideAppLanguage
import com.bulent.smartnote.core.ui.theme.SmartnoteTheme
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.data.DatabaseProvider
import com.bulent.smartnote.data.DocumentContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hızlı not ve Android paylaşım menüsünden gelen metni tek sayfalık bir deftere kaydeder.
 * Metin `page.typed_text` alanına yazılır ve FTS indeksine `typed` kaynağı olarak girer; böylece
 * uygulama yeniden açılınca düzenleyicide görünür ve aramada bulunur.
 */
class QuickNoteActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = AppSettings(applicationContext)
        val documents = DocumentContainer(DatabaseProvider.get(applicationContext))
        val sharedText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        val sharedTitle = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()

        setContent {
            ProvideAppLanguage(settings.language()) {
                SmartnoteTheme(themeMode = settings.themeMode()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        QuickNoteScreen(
                            initialText = sharedText,
                            initialTitle = sharedTitle,
                            onSave = { text, title ->
                                documents.quickNote(text = text, title = title)
                            },
                            onSaved = {
                                setResult(RESULT_OK)
                                finish()
                            },
                            onCancel = { finish() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickNoteScreen(
    initialText: String,
    initialTitle: String?,
    onSave: (String, String?) -> Unit,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    var title by rememberSaveable { mutableStateOf(initialTitle.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun save() {
        if (text.isBlank() || saving) return
        saving = true
        failed = false
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    onSave(text, title.trim().takeIf { it.isNotEmpty() })
                }
            }
            saving = false
            if (result.isSuccess) onSaved() else failed = true
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TAG),
        topBar = {
            SmartnoteTopBar(
                title = stringResource(R.string.quick_note_title),
                onBack = onCancel,
                backContentDescription = stringResource(R.string.action_cancel),
                actions = {
                    TextButton(
                        onClick = ::save,
                        enabled = text.isNotBlank() && !saving,
                        modifier = Modifier.testTag(SAVE_TAG),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TITLE_FIELD_TAG),
                singleLine = true,
                label = { Text(stringResource(R.string.quick_note_title_field)) },
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 12.dp)
                    .testTag(TEXT_FIELD_TAG),
                label = { Text(stringResource(R.string.quick_note_hint)) },
            )
            if (failed) {
                Text(
                    text = stringResource(R.string.quick_note_failed),
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

const val TAG = "screen-quick-note"
const val TITLE_FIELD_TAG = "quick-note-title"
const val TEXT_FIELD_TAG = "quick-note-text"
const val SAVE_TAG = "quick-note-save"
