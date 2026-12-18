package app.airplay.coreui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Amber = Color(0xFFF0A860)
private val Ink = Color(0xFF0E0F11)
private val Charcoal = Color(0xFF191B1E)
private val Paper = Color(0xFFF0EEEA)

/** Backgrounds of swipe actions, dark enough for white icons and text. */
val AddColor = Color(0xFF2F6F8F)
val DeleteColor = Color(0xFFB3382C)

private val DarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF2B1800),
    primaryContainer = Color(0xFF3B2A17),
    onPrimaryContainer = Color(0xFFFFDDB8),
    secondary = Amber,
    secondaryContainer = Color(0xFF33291E),
    onSecondaryContainer = Color(0xFFFFDDB8),
    background = Ink,
    onBackground = Paper,
    surface = Ink,
    onSurface = Paper,
    surfaceVariant = Color(0xFF2A2D31),
    onSurfaceVariant = Color(0xFFABADB2),
    surfaceContainer = Charcoal,
    surfaceContainerHigh = Color(0xFF222529),
    surfaceContainerHighest = Color(0xFF2A2D31),
    outline = Color(0xFF5A5E64),
    outlineVariant = Color(0xFF2E3135),
    error = Color(0xFFFF9A8C),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8F5200),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3C2),
    onPrimaryContainer = Color(0xFF4A2A00),
    secondary = Color(0xFF8F5200),
    secondaryContainer = Color(0xFFFFE3C2),
    onSecondaryContainer = Color(0xFF4A2A00),
    background = Color(0xFFF7F5F1),
    onBackground = Color(0xFF1C1B19),
    surface = Color(0xFFF7F5F1),
    onSurface = Color(0xFF1C1B19),
    surfaceVariant = Color(0xFFE9E5DE),
    onSurfaceVariant = Color(0xFF5C5A55),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE9E5DE),
    outline = Color(0xFF85827B),
    outlineVariant = Color(0xFFDAD6CE),
    error = Color(0xFFA8281C),
)

private val Type = Typography().run {
    copy(
        headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** Background of the window behind the app's content. */
fun windowColor(dark: Boolean): Int = (if (dark) DarkColors else LightColors).background.toArgb()

@Composable
fun AirplayTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = Type, content = content)
