package app.airplay.coreui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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

private val Colors = darkColorScheme(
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

private val Type = Typography().run {
    copy(
        headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** The design is dark only; a light theme is planned with the other screens. */
@Composable
fun AirplayTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
