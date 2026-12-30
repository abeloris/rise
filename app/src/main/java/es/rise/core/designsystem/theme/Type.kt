package es.rise.core.designsystem.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import es.rise.R
import es.rise.core.model.AppFont

// Fuentes variables (OFL, licencias en assets/licences): de cada una, los pesos que usa la app.
private fun variable(@FontRes res: Int) = FontFamily(
    listOf(400, 500, 600, 700).map { weight ->
        Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
    },
)

fun AppFont.family(): FontFamily = when (this) {
    AppFont.ROBOTO_FLEX -> variable(R.font.roboto_flex)
    AppFont.SISTEMA -> FontFamily.Default
}

private val base = Typography()

/**
 * La escala de Material 3 con la fuente elegida: títulos en seminegrita (con un poco de énfasis,
 * como en Material 3 Expressive) y el resto con los pesos normales. Nada de anchos ni grosores
 * extremos: se lee cómodo.
 */
fun riseTypography(font: AppFont): Typography {
    val family = font.family()
    val strong = FontWeight.SemiBold
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family, fontWeight = strong, letterSpacing = (-0.5).sp),
        displayMedium = base.displayMedium.copy(fontFamily = family, fontWeight = strong, letterSpacing = (-0.4).sp),
        displaySmall = base.displaySmall.copy(fontFamily = family, fontWeight = strong, letterSpacing = (-0.3).sp),
        headlineLarge = base.headlineLarge.copy(fontFamily = family, fontWeight = strong, letterSpacing = (-0.3).sp),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, fontWeight = strong),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, fontWeight = strong),
        titleLarge = base.titleLarge.copy(fontFamily = family, fontWeight = strong),
        titleMedium = base.titleMedium.copy(fontFamily = family, fontWeight = strong),
        titleSmall = base.titleSmall.copy(fontFamily = family, fontWeight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family, fontWeight = strong),
        labelMedium = base.labelMedium.copy(fontFamily = family, fontWeight = strong),
        labelSmall = base.labelSmall.copy(fontFamily = family, fontWeight = strong, letterSpacing = 0.8.sp),
    )
}
