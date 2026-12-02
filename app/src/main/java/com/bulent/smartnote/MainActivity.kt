package com.bulent.smartnote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bulent.smartnote.core.ui.locale.ProvideAppLanguage
import com.bulent.smartnote.core.ui.theme.SmartnoteTheme
import com.bulent.smartnote.data.AppSettings
import com.bulent.smartnote.ui.AppNavHost

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = AppSettings(applicationContext)

        setContent {
            var themeMode by rememberSaveable { mutableStateOf(settings.themeMode()) }
            var language by rememberSaveable { mutableStateOf(settings.language()) }
            val appSettings = remember { settings }

            ProvideAppLanguage(language = language) {
                SmartnoteTheme(themeMode = themeMode) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        AppNavHost(
                            themeMode = themeMode,
                            onThemeModeChange = { selected ->
                                themeMode = selected
                                appSettings.setThemeMode(selected)
                            },
                            language = language,
                            onLanguageChange = { selected ->
                                language = selected
                                appSettings.setLanguage(selected)
                            },
                        )
                    }
                }
            }
        }
    }
}
