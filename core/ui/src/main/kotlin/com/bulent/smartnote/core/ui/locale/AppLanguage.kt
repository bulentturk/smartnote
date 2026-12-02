package com.bulent.smartnote.core.ui.locale

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Uygulama dili. Faz 1'de TR ve EN; dil seçimi arayüz metinlerini anında değiştirir.
 */
enum class AppLanguage(val tag: String) {
    TURKISH("tr"),
    ENGLISH("en"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }
    }
}

/**
 * Seçilen dili altındaki Composable'lara uygular.
 *
 * Etkinliği yeniden oluşturmadan, yerelleştirilmiş bir `Context` ve `Configuration` sağlar;
 * `stringResource` bu sayede seçilen dildeki kaynakları okur. Seçim kalıcı olduğunda yeni
 * oturumda da aynı dil kullanılır (bkz. `AppSettings`).
 */
@Composable
fun ProvideAppLanguage(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = remember(language, context) {
        Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language.tag))
        }
    }
    val localizedContext = remember(language, context) {
        context.createConfigurationContext(configuration)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides configuration,
        content = content,
    )
}
