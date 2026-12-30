package es.rise.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.Polaroid
import es.rise.core.designsystem.component.tiltOf
import es.rise.core.model.MAX_PINNED
import es.rise.core.model.PinLayout
import es.rise.core.model.Plan
import es.rise.core.model.PlanWithProgress
import kotlin.math.abs

@get:StringRes
val PinLayout.label: Int
    get() = when (this) {
        PinLayout.SOLA -> R.string.pin_layout_sola
        PinLayout.ABANICO -> R.string.pin_layout_abanico
        PinLayout.MONTON -> R.string.pin_layout_monton
        PinLayout.TIRA -> R.string.pin_layout_tira
        PinLayout.COLLAGE -> R.string.pin_layout_collage
    }

/** Ocupa todo el ancho del corcho (la tira pone las polaroids en fila). */
val PinLayout.isWide: Boolean get() = this == PinLayout.TIRA

@Composable
fun PinnedPolaroids(item: PlanWithProgress, modifier: Modifier = Modifier) =
    PinnedPolaroids(item.plan, item.pinned, item.layout, modifier, hidden = item.plan.blurPhotos)

/**
 * Las fotos de un plan en el corcho: una polaroid suelta o varias colocadas según [layout].
 * La primera foto va siempre delante (es la portada).
 */
@Composable
fun PinnedPolaroids(
    plan: Plan,
    photos: List<String>,
    layout: PinLayout,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
) {
    val shown = photos.distinct().take(MAX_PINNED)
    when (if (shown.size < 2) PinLayout.SOLA else layout) {
        PinLayout.SOLA -> PlanPolaroid(plan, shown.firstOrNull(), modifier, hidden = hidden)
        PinLayout.COLLAGE -> Polaroid(
            caption = plan.title,
            modifier = modifier,
            tilt = tiltOf(plan.id),
            pin = true,
            footer = polaroidFooter(plan),
            photo = { photoModifier -> Collage(shown, photoModifier, hidden) },
        )
        PinLayout.TIRA -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val footer = polaroidFooter(plan)
            shown.forEachIndexed { index, name ->
                Polaroid(
                    caption = plan.title,
                    footer = if (index == 0) footer else "",
                    modifier = Modifier.weight(1f),
                    tilt = if (index % 2 == 0) -2.5f else 2.5f,
                    pin = true,
                    photo = { photoModifier -> MediaImage(name, photoModifier, hidden = hidden) },
                )
            }
        }
        PinLayout.ABANICO, PinLayout.MONTON -> Scattered(plan, shown, layout == PinLayout.ABANICO, modifier, hidden)
    }
}

/**
 * Abanico (abiertas de lado) o montón (una encima de otra, un poco torcidas). Los desplazamientos
 * van en graphicsLayer, en proporción a la propia polaroid: sin medir el hueco (más rápido en listas).
 */
@Composable
private fun Scattered(plan: Plan, photos: List<String>, fan: Boolean, modifier: Modifier, hidden: Boolean) {
    // Sitio de cada foto en el abanico, de -1 (izquierda) a 1 (derecha). La primera, en medio.
    val slots = when (photos.size) {
        2 -> listOf(0.4f, -0.4f)
        3 -> listOf(0f, -1f, 1f)
        else -> listOf(0.3f, -1f, 1f, -0.35f)
    }
    val stack = listOf(Triple(0f, 0f, tiltOf(plan.id)), Triple(0.05f, 0.03f, -7f), Triple(-0.06f, 0.05f, 6f), Triple(0.07f, 0.02f, -3f))
    val footer = polaroidFooter(plan)
    Box(modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.TopCenter) {
        // Se pintan de atrás adelante: la primera, la última.
        for (index in photos.indices.reversed()) {
            val name = photos[index]
            val (dx, dy, tilt) = if (fan) {
                val slot = slots[index]
                Triple(0.3f * slot, 0.04f * abs(slot), slot * 9f)
            } else {
                stack[index]
            }
            Polaroid(
                caption = plan.title,
                footer = if (index == 0) footer else "",
                modifier = Modifier
                    .fillMaxWidth(if (fan) 0.64f else 0.84f)
                    .graphicsLayer {
                        translationX = size.width * dx
                        translationY = size.height * dy
                    },
                tilt = tilt,
                pin = index == 0,
                photo = { photoModifier -> MediaImage(name, photoModifier, hidden = hidden) },
            )
        }
    }
}

/** Varias fotos dentro de una sola polaroid, con el papel entre ellas. */
@Composable
private fun Collage(photos: List<String>, modifier: Modifier, hidden: Boolean) {
    val gap = Arrangement.spacedBy(3.dp)
    Box(modifier) {
        when (photos.size) {
            2 -> Row(Modifier.fillMaxSize(), horizontalArrangement = gap) {
                photos.forEach { MediaImage(it, Modifier.weight(1f).fillMaxHeight(), hidden = hidden) }
            }
            3 -> Row(Modifier.fillMaxSize(), horizontalArrangement = gap) {
                MediaImage(photos[0], Modifier.weight(1f).fillMaxHeight(), hidden = hidden)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = gap) {
                    MediaImage(photos[1], Modifier.weight(1f).fillMaxWidth(), hidden = hidden)
                    MediaImage(photos[2], Modifier.weight(1f).fillMaxWidth(), hidden = hidden)
                }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = gap) {
                photos.chunked(2).forEach { row ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = gap) {
                        row.forEach { MediaImage(it, Modifier.weight(1f).fillMaxHeight(), hidden = hidden) }
                    }
                }
            }
        }
    }
}
