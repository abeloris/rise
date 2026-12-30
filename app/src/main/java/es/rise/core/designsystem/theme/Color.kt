package es.rise.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import es.rise.core.model.AccentChoice

/**
 * Colores de la interfaz. Con Material You (Android 12+) salen del fondo de pantalla del
 * móvil; si no, la paleta cálida de Rise (casi negros con un punto cálido o, en claro, papel)
 * con el acento elegido en los ajustes. El acento es el único color: solo para lo importante.
 */
@Immutable
data class RiseColors(
    val accent: Color,
    val onAccent: Color,
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val surface4: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val textFaint: Color,
    val isDark: Boolean = true,
)

val WarmColors = RiseColors(
    accent = Color(0xFFFF8A3D),
    onAccent = Color(0xFF1E0B00),
    background = Color(0xFF0B0A09),
    surface1 = Color(0xFF171513),
    surface2 = Color(0xFF211E1B),
    surface3 = Color(0xFF2E2A26),
    surface4 = Color(0xFF3B3631),
    textPrimary = Color(0xFFF5F1EC),
    textMuted = Color(0xFFA8A19A),
    textFaint = Color(0xFF6E6862),
)

val LightColors = RiseColors(
    accent = Color(0xFFC4550A),
    onAccent = Color.White,
    background = Color(0xFFF4F0EB),
    surface1 = Color(0xFFFFFCF8),
    surface2 = Color(0xFFEBE5DE),
    surface3 = Color(0xFFE0D8CF),
    surface4 = Color(0xFFD2C8BE),
    textPrimary = Color(0xFF1C1916),
    textMuted = Color(0xFF5F5851),
    textFaint = Color(0xFF8F877F),
    isDark = false,
)

/** Un acento de la paleta: claro sobre oscuro y más hondo sobre claro, para que se lea bien. */
data class AccentPair(val dark: Color, val onDark: Color, val light: Color, val onLight: Color = Color.White)

val AccentPalette: Map<AccentChoice, AccentPair> = mapOf(
    AccentChoice.NARANJA to AccentPair(Color(0xFFFF8A3D), Color(0xFF1E0B00), Color(0xFFC4550A)),
    AccentChoice.CORAL to AccentPair(Color(0xFFFF7B6E), Color(0xFF2A0703), Color(0xFFC03A2D)),
    AccentChoice.AMARILLO to AccentPair(Color(0xFFF5C04A), Color(0xFF261A00), Color(0xFF8C6200)),
    AccentChoice.VERDE to AccentPair(Color(0xFF72D08F), Color(0xFF00210E), Color(0xFF1E7A3E)),
    AccentChoice.AZUL to AccentPair(Color(0xFF74A9FF), Color(0xFF001A40), Color(0xFF2556C4)),
    AccentChoice.LILA to AccentPair(Color(0xFFB9A0FF), Color(0xFF1C0B45), Color(0xFF6A45C9)),
    AccentChoice.ROSA to AccentPair(Color(0xFFFF8DC7), Color(0xFF3A0722), Color(0xFFB4306E)),
)

val LocalRiseColors = staticCompositionLocalOf { WarmColors }

// Atajos para leer los colores del tema actual.
val Accent: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.accent
val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.onAccent
val Black: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.background
val Surface1: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.surface1
val Surface2: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.surface2
val Surface3: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.surface3
val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.textPrimary
val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.textMuted
val TextFaint: Color @Composable @ReadOnlyComposable get() = LocalRiseColors.current.textFaint
val IsDarkTheme: Boolean @Composable @ReadOnlyComposable get() = LocalRiseColors.current.isDark

/** Papel de las polaroids. */
val Paper = Color(0xFFF1EDE6)
val Ink = Color(0xFF2A2622)

/** Fondos de las diapositivas del Wrap (colores intensos con texto crema, como un rewind). */
val Cream = Color(0xFFFFF4E4)
val WrapPalette = listOf(
    Color(0xFFD9560B), // mandarina
    Color(0xFF1F4FD1), // azul
    Color(0xFF920000), // cereza
    Color(0xFF2E7D3E), // pistacho
    Color(0xFF6B3FC4), // lavanda
    Color(0xFF6B3A1F), // cacao
)
