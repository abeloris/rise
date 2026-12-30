package es.rise.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import es.rise.core.model.CaptionStyle
import es.rise.core.model.CorchoBackground
import es.rise.core.model.DateStyle
import es.rise.core.model.PaperColor
import es.rise.core.model.PinStyle
import es.rise.core.model.Settings

/** Cómo son las polaroids y el corcho: se elige en Ajustes y vale para toda la app. */
@Immutable
data class PolaroidStyle(
    val paper: PaperColor = PaperColor.CREMA,
    val pin: PinStyle = PinStyle.CHINCHETA,
    val caption: CaptionStyle = CaptionStyle.TITULO,
    val tilted: Boolean = true,
    val dateStyle: DateStyle = DateStyle.CORTA,
    val background: CorchoBackground = CorchoBackground.PUNTOS,
)

fun Settings.polaroidStyle() = PolaroidStyle(paper, pin, caption, tilted, dateStyle, background)

val LocalPolaroidStyle = staticCompositionLocalOf { PolaroidStyle() }

/** El papel: con TEMA, el color de las tarjetas del tema (sale del móvil con Material You). */
val PaperColor.paper: Color
    @Composable @ReadOnlyComposable
    get() = paperFor(LocalRiseColors.current)

val PaperColor.ink: Color
    @Composable @ReadOnlyComposable
    get() = inkFor(LocalRiseColors.current)

/** Lo mismo fuera de Compose (el widget del corcho): con los colores del tema que toque. */
fun PaperColor.paperFor(colors: RiseColors): Color = when (this) {
    PaperColor.TEMA -> colors.surface3
    PaperColor.CREMA -> Paper
    PaperColor.BLANCO -> Color(0xFFFBFAF8)
    PaperColor.KRAFT -> Color(0xFFC8A57A)
    PaperColor.NEGRO -> Color(0xFF1F1D1B)
}

fun PaperColor.inkFor(colors: RiseColors): Color = when (this) {
    PaperColor.TEMA -> colors.textPrimary
    PaperColor.CREMA, PaperColor.BLANCO -> Ink
    PaperColor.KRAFT -> Color(0xFF3A2918)
    PaperColor.NEGRO -> Color(0xFFEDE7DF)
}
