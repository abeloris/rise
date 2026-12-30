package es.rise.core.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hiking
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import es.rise.core.designsystem.theme.IsDarkTheme
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.model.CaptionStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import es.rise.R
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.Polaroid
import es.rise.core.designsystem.component.tiltOf
import es.rise.core.model.Category
import es.rise.core.model.Dates
import es.rise.core.model.Plan
import es.rise.core.model.PlanKind
import es.rise.core.model.WhenKind
import java.time.LocalDate

@get:StringRes
val Category.label: Int
    get() = when (this) {
        Category.AVENTURAS -> R.string.category_aventuras
        Category.YO -> R.string.category_yo
        Category.PROYECTOS -> R.string.category_proyectos
    }

val Category.icon: ImageVector
    get() = when (this) {
        Category.AVENTURAS -> Icons.Rounded.Hiking
        Category.YO -> Icons.Rounded.SelfImprovement
        Category.PROYECTOS -> Icons.Rounded.Lightbulb
    }

/**
 * Tinte oscuro de cada categoría, para los fondos sin foto (no compite con el acento). Es el
 * de las polaroids, las historias y los widgets, que son oscuros también con el tema claro.
 */
val Category.tint: Color
    get() = when (this) {
        Category.AVENTURAS -> Color(0xFF1D2C38)
        Category.YO -> Color(0xFF35222C)
        Category.PROYECTOS -> Color(0xFF2B2E1E)
    }

private val Category.lightTint: Color
    get() = when (this) {
        Category.AVENTURAS -> Color(0xFFD5E2EC)
        Category.YO -> Color(0xFFEFD9E3)
        Category.PROYECTOS -> Color(0xFFE3E6CF)
    }

/** Fondo de la categoría con texto del tema encima: oscuro o claro según el tema. */
@Composable
@ReadOnlyComposable
fun Category.surfaceTint(): Color = if (IsDarkTheme) tint else lightTint

@Composable
@ReadOnlyComposable
fun Category.brush(): Brush = SolidColor(surfaceTint())

/** Siempre oscuro: para las polaroids sin foto (con el título en blanco). Plano, sin degradado. */
fun Category.darkBrush(): Brush = SolidColor(tint)

@get:StringRes
val PlanKind.label: Int
    get() = when (this) {
        PlanKind.PUNTUAL -> R.string.kind_puntual
        PlanKind.PROGRESO -> R.string.kind_progreso
    }

@get:StringRes
val WhenKind.label: Int
    get() = when (this) {
        WhenKind.SIN_FECHA -> R.string.when_sin_fecha
        WhenKind.ESTE_FINDE -> R.string.when_este_finde
        WhenKind.ESTE_MES -> R.string.when_este_mes
        WhenKind.ESTE_VERANO -> R.string.when_este_verano
        WhenKind.DIA -> R.string.when_dia
    }

/** "Este finde", "Mañana", "Sábado 14 de marzo"… o null si no hay fecha. */
@Composable
fun whenText(kind: WhenKind, epochDay: Long?): String? = when (kind) {
    WhenKind.SIN_FECHA -> null
    WhenKind.DIA -> epochDay?.let { dayText(LocalDate.ofEpochDay(it)) }
    else -> stringResource(kind.label)
}

@Composable
fun dayText(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.today)
        today.plusDays(1) -> stringResource(R.string.tomorrow)
        else -> Dates.day(date)
    }
}

/** "Con Marta", sin repetir el "con" si ya lo han escrito. */
@Composable
fun withText(plan: Plan): String? {
    val who = plan.withWhom.trim().takeIf { it.isNotEmpty() } ?: return null
    val prefix = stringResource(R.string.with_prefix)
    return if (who.lowercase().startsWith(prefix.lowercase() + " ")) {
        who.replaceFirstChar(Char::uppercase)
    } else {
        stringResource(R.string.with_someone, who)
    }
}

@Composable
fun metaText(plan: Plan): List<String> = listOfNotNull(withText(plan), whenText(plan.whenKind, plan.whenEpochDay))

/** La polaroid de un plan: su foto o, sin foto, el título sobre el color de la categoría. */
@Composable
fun PlanPolaroid(
    plan: Plan,
    cover: String?,
    modifier: Modifier = Modifier,
    tilt: Float = tiltOf(plan.id),
    pin: Boolean = true,
    hidden: Boolean = false,
) {
    Polaroid(
        caption = plan.title,
        modifier = modifier,
        tilt = tilt,
        pin = pin,
        photo = cover?.let { name -> { photoModifier -> MediaImage(name, photoModifier, hidden = hidden) } },
        placeholder = plan.category.darkBrush(),
        footer = polaroidFooter(plan, hasPhoto = cover != null),
    )
}

/** Lo que va escrito abajo en la polaroid, según Ajustes: el título, la fecha, las dos o nada. */
@Composable
fun polaroidFooter(plan: Plan, hasPhoto: Boolean = true): String {
    val style = LocalPolaroidStyle.current
    val date = plan.achievedAt?.let { Dates.format(Dates.dateOf(it), style.dateStyle) }
    return when (style.caption) {
        // Sin foto, el título ya está en grande dentro de la polaroid.
        CaptionStyle.TITULO -> if (hasPhoto) plan.title else ""
        CaptionStyle.TITULO_FECHA -> if (hasPhoto) listOfNotNull(plan.title, date).joinToString("  ·  ") else date.orEmpty()
        CaptionStyle.FECHA -> date.orEmpty()
        CaptionStyle.NADA -> ""
    }
}
