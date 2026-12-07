package app.matumizi.ui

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
import androidx.compose.ui.text.TextStyle

/** Fixed colours for the "in your words" card on Insights; they look the same in light and dark. */
object Brand {
    val Forest = Color(0xFF12382A)
    val Cream = Color(0xFFF6F1E4)
    val SoftCream = Color(0xFFBFCDC3)
    val Lime = Color(0xFFD6E58A)
}

/** Digits of equal width, so amounts line up in a column. Merge it into a text style used for money. */
val TabularFigures = TextStyle(fontFeatureSettings = "tnum")

// Every surface colour is set on purpose. Left alone, Material fills the ones we skip (the bottom bar,
// dialogs) with its default lavender tones, which do not belong with a green palette.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6B3E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3EBDA),
    onPrimaryContainer = Color(0xFF062315),
    secondary = Color(0xFF4E6354),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCEADF),
    onSecondaryContainer = Color(0xFF0B1F13),
    tertiary = Color(0xFF9A4A12),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFBE3D2),
    onTertiaryContainer = Color(0xFF3A1A05),
    background = Color(0xFFF4F7F3),
    onBackground = Color(0xFF0E1A14),
    surface = Color(0xFFF4F7F3),
    onSurface = Color(0xFF0E1A14),
    surfaceVariant = Color(0xFFDCE5DC),
    onSurfaceVariant = Color(0xFF3F4A43),
    surfaceTint = Color(0xFF0B6B3E),
    outline = Color(0xFF6B766E),
    outlineVariant = Color(0xFFC4CEC6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FBF8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDF2EE),
    surfaceContainerHighest = Color(0xFFE5ECE7),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7ADB93),
    onPrimary = Color(0xFF00391B),
    primaryContainer = Color(0xFF00522A),
    onPrimaryContainer = Color(0xFFB4F1C4),
    secondary = Color(0xFFB5CCBA),
    onSecondary = Color(0xFF213527),
    secondaryContainer = Color(0xFF384B3D),
    onSecondaryContainer = Color(0xFFD0E8D5),
    tertiary = Color(0xFFF0B27D),
    onTertiary = Color(0xFF3A1A05),
    tertiaryContainer = Color(0xFF5A2D0A),
    onTertiaryContainer = Color(0xFFFFDCC2),
    background = Color(0xFF101510),
    onBackground = Color(0xFFE0E4DD),
    surface = Color(0xFF101510),
    onSurface = Color(0xFFE0E4DD),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFC0C9C0),
    surfaceTint = Color(0xFF7ADB93),
    outline = Color(0xFF8A938B),
    outlineVariant = Color(0xFF404943),
    surfaceContainerLowest = Color(0xFF0B100C),
    surfaceContainerLow = Color(0xFF151B17),
    surfaceContainer = Color(0xFF1A211C),
    surfaceContainerHigh = Color(0xFF232B25),
    surfaceContainerHighest = Color(0xFF2D362F),
    error = Color(0xFFFFB4AB)
)

/**
 * Matumizi's own green palette by default. With [dynamic] on (Settings > Look) and Android 12 or newer,
 * the phone's wallpaper colours are used instead.
 */
@Composable
fun MatumiziTheme(dynamic: Boolean = false, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
