package de.example.wifidiagnose.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** Terminal-/Trading-Look: reines Schwarz, Neongrün, dünne dunkelgrüne Linien. */
private val TerminalColors = darkColorScheme(
    primary = Color(0xFF00FF66),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF003314),
    onPrimaryContainer = Color(0xFF7DFFAE),
    secondary = Color(0xFF00C853),
    onSecondary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFD6FFE4),
    surface = Color(0xFF050A06),
    onSurface = Color(0xFFD6FFE4),
    surfaceVariant = Color(0xFF0B140D),
    onSurfaceVariant = Color(0xFF7FA68C),
    outline = Color(0xFF1F4A2B),
    outlineVariant = Color(0xFF12301B),
    error = Color(0xFFFF3B3B),
    onError = Color(0xFF000000)
)

/** Semantische Statusfarben (Erfolg / Warnung / Fehler / Info). */
@Immutable
class StatusColors(
    val ok: Color,
    val warn: Color,
    val error: Color,
    val info: Color
)

private val TerminalStatus = StatusColors(
    ok = Color(0xFF00FF66),
    warn = Color(0xFFFFC400),
    error = Color(0xFFFF3B3B),
    info = Color(0xFF35D0FF)
)

private val LocalStatusColors = staticCompositionLocalOf { TerminalStatus }

object WifiTheme {
    val status: StatusColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStatusColors.current
}

private fun Typography.withFont(font: FontFamily): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = font),
    displayMedium = displayMedium.copy(fontFamily = font),
    displaySmall = displaySmall.copy(fontFamily = font),
    headlineLarge = headlineLarge.copy(fontFamily = font),
    headlineMedium = headlineMedium.copy(fontFamily = font),
    headlineSmall = headlineSmall.copy(fontFamily = font),
    titleLarge = titleLarge.copy(fontFamily = font),
    titleMedium = titleMedium.copy(fontFamily = font),
    titleSmall = titleSmall.copy(fontFamily = font),
    bodyLarge = bodyLarge.copy(fontFamily = font),
    bodyMedium = bodyMedium.copy(fontFamily = font),
    bodySmall = bodySmall.copy(fontFamily = font),
    labelLarge = labelLarge.copy(fontFamily = font),
    labelMedium = labelMedium.copy(fontFamily = font),
    labelSmall = labelSmall.copy(fontFamily = font)
)

private val TerminalShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

@Composable
fun WifiDiagnoseTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides TerminalStatus) {
        MaterialTheme(
            colorScheme = TerminalColors,
            typography = Typography().withFont(FontFamily.Monospace),
            shapes = TerminalShapes,
            content = content
        )
    }
}
