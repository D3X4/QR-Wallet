package io.github.d3x4.qrwallet.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.d3x4.qrwallet.data.AppThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E5E73),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8F1FA),
    onPrimaryContainer = Color(0xFF06303B),
    secondary = Color(0xFF3E6370),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD4E7EE),
    onSecondaryContainer = Color(0xFF0F2D37),
    tertiary = Color(0xFF4F5D8C),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF3F7F9),
    onBackground = Color(0xFF131C20),
    surface = Color(0xFFF3F7F9),
    onSurface = Color(0xFF131C20),
    surfaceVariant = Color(0xFFDDE6EA),
    onSurfaceVariant = Color(0xFF435158),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFDFE),
    surfaceContainer = Color(0xFFEDF3F6),
    surfaceContainerHigh = Color(0xFFE5EDF1),
    surfaceContainerHighest = Color(0xFFDDE7EC),
    outline = Color(0xFF6F7F87),
    outlineVariant = Color(0xFFC3D0D6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF67E8F9),
    onPrimary = Color(0xFF003642),
    primaryContainer = Color(0xFF0B495A),
    onPrimaryContainer = Color(0xFFC8F3FB),
    secondary = Color(0xFFA8CBD8),
    onSecondary = Color(0xFF113441),
    secondaryContainer = Color(0xFF234551),
    onSecondaryContainer = Color(0xFFD5E6EC),
    tertiary = Color(0xFFB9C6F8),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0B1215),
    onBackground = Color(0xFFDFE8EC),
    surface = Color(0xFF0B1215),
    onSurface = Color(0xFFDFE8EC),
    surfaceVariant = Color(0xFF334148),
    onSurfaceVariant = Color(0xFFB4C3CA),
    surfaceContainerLowest = Color(0xFF070C0E),
    surfaceContainerLow = Color(0xFF121B1F),
    surfaceContainer = Color(0xFF162126),
    surfaceContainerHigh = Color(0xFF1D2A30),
    surfaceContainerHighest = Color(0xFF25343B),
    outline = Color(0xFF7D8E97),
    outlineVariant = Color(0xFF2D3C43)
)

/** High-contrast amber brand accent (>10:1 in both light and dark modes) for dynamic UPI CTAs. */
val AmberAccent = Color(0xFFFFC107)
val AmberOnAccent = Color(0xFF1F1400)

/** Pitch-black brand badge background matching the minimalist black-and-white launcher icon. */
val BrandTealDeep = Color(0xFF000000)

@Composable
fun QrWalletTheme(
    mode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
