package com.bulent.smartnote.data

import android.content.Context
import com.bulent.smartnote.core.ui.locale.AppLanguage
import com.bulent.smartnote.core.ui.theme.ThemeMode

/**
 * Tema ve dil seçimini cihazda tutar.
 *
 * Faz 1'de `SharedPreferences` yeterli: iki küçük değer var. Tercihler büyüdüğünde
 * `:core:datastore` modülüne taşınacak (bkz. docs/ARCHITECTURE.md).
 */
class AppSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun themeMode(): ThemeMode =
        prefs.getString(KEY_THEME_MODE, null)
            ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
            ?: ThemeMode.LIGHT

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun language(): AppLanguage =
        AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null)) ?: AppLanguage.TURKISH

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.tag).apply()
    }

    /** El yazısı modeli indirmeleri varsayılan olarak yalnızca Wi-Fi ile yapılır. */
    fun recognitionWifiOnly(): Boolean = prefs.getBoolean(KEY_RECOGNITION_WIFI_ONLY, true)

    fun setRecognitionWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RECOGNITION_WIFI_ONLY, enabled).apply()
    }

    companion object {
        const val PREFS_NAME = "smartnote_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_LANGUAGE = "language"
        const val KEY_RECOGNITION_WIFI_ONLY = "recognition_wifi_only"
    }
}
