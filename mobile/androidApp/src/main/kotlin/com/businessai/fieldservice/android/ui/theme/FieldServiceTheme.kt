package com.businessai.fieldservice.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Field Ops Steel — aligned with web design tokens. */
val FieldGreen = Color(0xFF0B6E4F)
val FieldGreenContainer = Color(0xFFE5F6EF)
val SafetyOrange = Color(0xFFE85D04)
val CharcoalNavy = Color(0xFF1A2332)
val CoolPaper = Color(0xFFF2F5F7)
val Steel = Color(0xFF3D5A6C)
val Danger = Color(0xFFC62828)
val WarnAmber = Color(0xFFB86E00)

private val LightColors =
    lightColorScheme(
        primary = FieldGreen,
        onPrimary = Color.White,
        primaryContainer = FieldGreenContainer,
        onPrimaryContainer = Color(0xFF063A2A),
        secondary = SafetyOrange,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE8D6),
        onSecondaryContainer = Color(0xFF5A2A00),
        tertiary = Steel,
        onTertiary = Color.White,
        background = CoolPaper,
        onBackground = CharcoalNavy,
        surface = Color.White,
        onSurface = CharcoalNavy,
        surfaceVariant = Color(0xFFE7EEF2),
        onSurfaceVariant = Steel,
        error = Danger,
        onError = Color.White,
        errorContainer = Color(0xFFFDECEA),
        onErrorContainer = Color(0xFF5F1010),
        outline = Color(0xFFC5D0D8),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF2ECC9A),
        onPrimary = Color(0xFF003826),
        primaryContainer = Color(0xFF0B6E4F),
        onPrimaryContainer = Color(0xFFE5F6EF),
        secondary = Color(0xFFFFB274),
        onSecondary = Color(0xFF4A2200),
        background = Color(0xFF121A22),
        onBackground = Color(0xFFE8EEF2),
        surface = Color(0xFF1A2430),
        onSurface = Color(0xFFE8EEF2),
        surfaceVariant = Color(0xFF243444),
        onSurfaceVariant = Color(0xFFB7C5D0),
        error = Color(0xFFFFB4AB),
        outline = Color(0xFF3A5163),
    )

@Composable
fun FieldServiceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
