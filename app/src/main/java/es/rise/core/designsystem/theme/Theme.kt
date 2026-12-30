package es.rise.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import es.rise.core.model.AccentChoice
import es.rise.core.model.Settings
import es.rise.core.model.ThemeMode

/** Si el móvil puede dar sus colores (Material You). */
val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

// "primary" es neutro a propósito (el color del texto): así Material no reparte el acento por todas partes.
private fun riseScheme(c: RiseColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.textPrimary,
        onPrimary = c.background,
        primaryContainer = c.surface3,
        onPrimaryContainer = c.textPrimary,
        secondary = c.textMuted,
        onSecondary = c.background,
        secondaryContainer = c.surface3,
        onSecondaryContainer = c.textPrimary,
        tertiary = c.accent,
        onTertiary = c.onAccent,
        tertiaryContainer = c.accent,
        onTertiaryContainer = c.onAccent,
        background = c.background,
        onBackground = c.textPrimary,
        surface = c.background,
        onSurface = c.textPrimary,
        surfaceVariant = c.surface2,
        onSurfaceVariant = c.textMuted,
        surfaceContainerLowest = c.background,
        surfaceContainerLow = c.surface1,
        surfaceContainer = c.surface1,
        surfaceContainerHigh = c.surface2,
        surfaceContainerHighest = c.surface3,
        surfaceBright = c.surface3,
        surfaceDim = c.background,
        outline = if (c.isDark) Color(0xFF4A443E) else Color(0xFFBDB3A8),
        outlineVariant = c.surface3,
        inverseSurface = c.textPrimary,
        inverseOnSurface = c.background,
        error = if (c.isDark) Color(0xFFFF8A80) else Color(0xFFB3261E),
        scrim = Color.Black,
    )
}

/** Material You: el acento es el color principal del móvil y los fondos, sus grises tintados. */
private fun dynamicColors(d: ColorScheme, dark: Boolean) = RiseColors(
    accent = d.primary,
    onAccent = d.onPrimary,
    background = d.surface,
    surface1 = d.surfaceContainerLow,
    surface2 = d.surfaceContainer,
    surface3 = d.surfaceContainerHigh,
    surface4 = d.surfaceContainerHighest,
    textPrimary = d.onSurface,
    textMuted = d.onSurfaceVariant,
    textFaint = d.outline,
    isDark = dark,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Los colores de Rise para unos ajustes: oscuro o claro, y el acento del móvil o uno de la paleta. */
fun riseColors(context: android.content.Context, dark: Boolean, accent: AccentChoice): Pair<RiseColors, ColorScheme> {
    if (accent == AccentChoice.MOVIL && supportsDynamicColor) {
        val dynamic = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return dynamicColors(dynamic, dark) to dynamic.copy(
            // Igual que en la paleta propia: el color del móvil solo para el acento.
            primary = dynamic.onSurface,
            onPrimary = dynamic.surface,
            tertiary = dynamic.primary,
            onTertiary = dynamic.onPrimary,
        )
    }
    val pair = AccentPalette[accent] ?: AccentPalette.getValue(AccentChoice.NARANJA)
    val base = if (dark) WarmColors else LightColors
    val colors = if (dark) {
        base.copy(accent = pair.dark, onAccent = pair.onDark)
    } else {
        base.copy(accent = pair.light, onAccent = pair.onLight)
    }
    return colors to riseScheme(colors)
}

@Composable
fun Settings.isDark(): Boolean = when (theme) {
    ThemeMode.OSCURO -> true
    ThemeMode.CLARO -> false
    ThemeMode.SISTEMA -> isSystemInDarkTheme()
}

/** Los ajustes, para lo que no es apariencia (el calendario): se leen donde hagan falta. */
val LocalSettings = androidx.compose.runtime.staticCompositionLocalOf { Settings() }

@Composable
fun RiseTheme(settings: Settings = Settings(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = settings.isDark()
    val (colors, scheme) = remember(dark, settings.accent, context) { riseColors(context, dark, settings.accent) }
    val typography = remember(settings.font) { riseTypography(settings.font) }
    CompositionLocalProvider(
        LocalRiseColors provides colors,
        LocalPolaroidStyle provides settings.polaroidStyle(),
        LocalSettings provides settings,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes,
            // Movimiento estándar (sin rebotes) en la interfaz; los momentos especiales
            // (Conseguido, el Wrap) llevan sus propios muelles.
            motionScheme = MotionScheme.standard(),
            content = content,
        )
    }
}
