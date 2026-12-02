package com.bulent.smartnote.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F4E79),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E4F5),
    onPrimaryContainer = Color(0xFF0A2540),
    secondary = Color(0xFF4A6572),
    background = Color(0xFFFDFBF7),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFFFDF9),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFEDE7DC),
    onSurfaceVariant = Color(0xFF55524C),
    outline = Color(0xFF8C877E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC5F0),
    onPrimary = Color(0xFF0A2540),
    secondary = Color(0xFFB6C9D4),
    background = Color(0xFF14161A),
    onBackground = Color(0xFFE3E2E0),
    surface = Color(0xFF1A1D21),
    onSurface = Color(0xFFE3E2E0),
    surfaceVariant = Color(0xFF2A2E33),
    onSurfaceVariant = Color(0xFFC6C7C9),
    outline = Color(0xFF8F9093),
)

/** Saf siyah zemin: OLED panellerde güç tasarrufu. */
private val AmoledColors = darkColorScheme(
    primary = Color(0xFF8FD0FF),
    onPrimary = Color(0xFF00243D),
    secondary = Color(0xFFB6C9D4),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF121212),
    onSurfaceVariant = Color(0xFFC2C2C2),
    outline = Color(0xFF6E6E6E),
)

/** Sıcak kâğıt tonu: uzun yazma oturumlarında düşük parlaklık. */
private val PaperColors = lightColorScheme(
    primary = Color(0xFF7A5C2E),
    onPrimary = Color(0xFFFFFBF2),
    primaryContainer = Color(0xFFEDE0C4),
    onPrimaryContainer = Color(0xFF2E2A22),
    secondary = Color(0xFF6B6146),
    background = Color(0xFFF5EFE1),
    onBackground = Color(0xFF2E2A22),
    surface = Color(0xFFFAF5E9),
    onSurface = Color(0xFF2E2A22),
    surfaceVariant = Color(0xFFE7DECB),
    onSurfaceVariant = Color(0xFF5A5245),
    outline = Color(0xFF93876F),
)

fun ThemeMode.colorScheme(): androidx.compose.material3.ColorScheme = when (this) {
    ThemeMode.LIGHT -> LightColors
    ThemeMode.DARK -> DarkColors
    ThemeMode.AMOLED -> AmoledColors
    ThemeMode.PAPER -> PaperColors
}

@Composable
fun SmartnoteTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = themeMode.colorScheme(),
        typography = SmartnoteTypography,
        content = content,
    )
}
