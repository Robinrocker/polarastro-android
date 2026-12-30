package local.polarastro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Canvas 使用的语义色。 */
data class AstroPalette(
    val line: Color,
    val lineDim: Color,
    val accent: Color,
    val text: Color,
    val moonLit: Color,
    val moonDark: Color,
    val isNight: Boolean
)

private val NightPalette = AstroPalette(
    line = Color(0xFFB71C1C),
    lineDim = Color(0xFF5A0D0D),
    accent = Color(0xFFFF2A2A),
    text = Color(0xFFD32F2F),
    moonLit = Color(0xFFB3261E),
    moonDark = Color(0xFF1F0303),
    isNight = true
)

private val DeepPalette = AstroPalette(
    line = Color(0xFF4FC3D9),
    lineDim = Color(0xFF29506B),
    accent = Color(0xFFFFD166),
    text = Color(0xFFD7E6F2),
    moonLit = Color(0xFFF4EBCB),
    moonDark = Color(0xFF1B263B),
    isNight = false
)

val LocalAstroPalette = staticCompositionLocalOf { DeepPalette }

// 红光模式须覆盖全部色槽，否则默认的紫/白色会从组件里漏出来。
private fun scheme(
    primary: Color,
    onPrimary: Color,
    container: Color,
    text: Color,
    textDim: Color,
    background: Color,
    surface: Color,
    outline: Color
) = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = container,
    onPrimaryContainer = text,
    inversePrimary = primary,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = container,
    onSecondaryContainer = text,
    tertiary = primary,
    onTertiary = onPrimary,
    tertiaryContainer = container,
    onTertiaryContainer = text,
    background = background,
    onBackground = text,
    surface = surface,
    onSurface = text,
    surfaceVariant = surface,
    onSurfaceVariant = textDim,
    surfaceTint = primary,
    inverseSurface = container,
    inverseOnSurface = text,
    error = primary,
    onError = onPrimary,
    errorContainer = container,
    onErrorContainer = text,
    outline = outline,
    outlineVariant = outline,
    scrim = Color.Black,
    surfaceBright = surface,
    surfaceDim = background,
    surfaceContainer = surface,
    surfaceContainerHigh = surface,
    surfaceContainerHighest = surface,
    surfaceContainerLow = surface,
    surfaceContainerLowest = background
)

private val NightScheme = scheme(
    primary = Color(0xFFD32F2F),
    onPrimary = Color.Black,
    container = Color(0xFF3A0707),
    text = Color(0xFFD32F2F),
    textDim = Color(0xFF9A2020),
    background = Color.Black,
    surface = Color(0xFF0D0000),
    outline = Color(0xFF5A0D0D)
)

private val DeepScheme = scheme(
    primary = Color(0xFF5BD0E6),
    onPrimary = Color(0xFF04202A),
    container = Color(0xFF1C3D5A),
    text = Color(0xFFE3EEF7),
    textDim = Color(0xFF93AAC0),
    background = Color(0xFF070D1A),
    surface = Color(0xFF101A2E),
    outline = Color(0xFF29506B)
)

@Composable
fun PolarAstroTheme(nightRed: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAstroPalette provides if (nightRed) NightPalette else DeepPalette) {
        MaterialTheme(colorScheme = if (nightRed) NightScheme else DeepScheme, content = content)
    }
}
