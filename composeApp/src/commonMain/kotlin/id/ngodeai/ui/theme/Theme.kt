package id.ngodeai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// palet dari colors.xml lama
val Background = Color(0xFF0E1116)
val Surface = Color(0xFF161B22)
val Surface2 = Color(0xFF1C2333)
val Border = Color(0xFF30363D)
val TextPrimary = Color(0xFFE6EDF3)
val TextMuted = Color(0xFF8B949E)
val Accent = Color(0xFF2EA043)
val Accent2 = Color(0xFF3FB950)
val Danger = Color(0xFFF85149)

private val DarkScheme = darkColorScheme(
    primary = Accent,
    secondary = Accent2,
    background = Background,
    surface = Surface,
    surfaceVariant = Surface2,
    outline = Border,
    onPrimary = Color(0xFF041B09),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted,
    error = Danger,
)

private val LightScheme = lightColorScheme(primary = Accent, secondary = Accent2)

@Composable
fun NgodeAiTheme(content: @Composable () -> Unit) {
    // app gelap-first (coding); ikuti sistem bila light
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        content = content,
    )
}
