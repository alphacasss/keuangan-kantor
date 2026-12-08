package id.zoldy.kantorkeuangan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal900 = Color(0xFF115E59)
val Teal700 = Color(0xFF0F766E)
val Teal500 = Color(0xFF14B8A6)
val Teal100 = Color(0xFFCCFBF1)
val Ink = Color(0xFF0F172A)
val Muted = Color(0xFF64748B)

val LightColors = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = Teal100,
    onPrimaryContainer = Teal900,
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    background = Color(0xFFF6F8F7),
    surface = Color.White,
    surfaceVariant = Color(0xFFE7ECE9),
    onSurfaceVariant = Muted,
    error = Color(0xFFB91C1C),
    onError = Color.White
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF134E4A),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    background = Color(0xFF0B1220),
    surface = Color(0xFF111C24),
    surfaceVariant = Color(0xFF1E2A33),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun KantorKeuanganTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
