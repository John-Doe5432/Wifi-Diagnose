package de.example.wifidiagnose.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AA8FF),
    onPrimary = Color(0xFF00255C),
    primaryContainer = Color(0xFF1E3A6E),
    onPrimaryContainer = Color(0xFFD8E5FF),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE6E8EE),
    surface = Color(0xFF161A22),
    onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF212733),
    onSurfaceVariant = Color(0xFFA9B0C0),
    outline = Color(0xFF3A4152)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F5FD0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF0A2A6B),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF14171F),
    surface = Color.White,
    onSurface = Color(0xFF14171F),
    surfaceVariant = Color(0xFFE8ECF4),
    onSurfaceVariant = Color(0xFF50586B),
    outline = Color(0xFFB9C0CF)
)

/** Semantische Statusfarben (Erfolg / Warnung / Fehler / Info). */
@Immutable
class StatusColors(
    val ok: Color,
    val warn: Color,
    val error: Color,
    val info: Color
)

private val DarkStatus = StatusColors(
    ok = Color(0xFF3DDC97),
    warn = Color(0xFFFFC04D),
    error = Color(0xFFFF6B6B),
    info = Color(0xFF7AA8FF)
)

private val LightStatus = StatusColors(
    ok = Color(0xFF127A4B),
    warn = Color(0xFF9A6200),
    error = Color(0xFFC62828),
    info = Color(0xFF2F5FD0)
)

private val LocalStatusColors = staticCompositionLocalOf { DarkStatus }

object WifiTheme {
    val status: StatusColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStatusColors.current
}

@Composable
fun WifiDiagnoseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            content = content
        )
    }
}
