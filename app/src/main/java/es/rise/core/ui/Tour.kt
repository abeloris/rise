package es.rise.core.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Un paso de una explicación sobre la app de verdad: se oscurece todo menos [target] (una pieza
 * marcada con [tourTarget]) y al lado sale el texto. [prepare] deja la pantalla lista antes
 * (cambiar de pestaña, bajar hasta la pieza…). Sin [target], o si no está, el texto va en medio.
 */
class TourStep(
    val target: String?,
    @param:StringRes val title: Int,
    @param:StringRes val text: Int,
    val prepare: suspend () -> Unit = {},
)

/** Dónde está cada pieza marcada, en coordenadas de la ventana. */
@Stable
class TourTargets {
    internal val rects = mutableStateMapOf<String, Rect>()
}

val LocalTourTargets = staticCompositionLocalOf<TourTargets?> { null }

/** Marca una pieza para que una explicación la pueda señalar. Sin explicación, no hace nada. */
fun Modifier.tourTarget(key: String): Modifier = composed {
    val targets = LocalTourTargets.current ?: return@composed this
    DisposableEffect(targets, key) { onDispose { targets.rects.remove(key) } }
    onGloballyPositioned { coordinates ->
        val rect = coordinates.boundsInRoot()
        if (targets.rects[key] != rect) targets.rects[key] = rect
    }
}

/**
 * La explicación por encima de la pantalla: tapa los toques (que no se vaya a otro sitio a
 * medias), y «Atrás» o «Saltar» la cierran.
 */
@Composable
fun TourOverlay(steps: List<TourStep>, targets: TourTargets, onDone: () -> Unit, modifier: Modifier = Modifier) {
    if (steps.isEmpty()) return
    var index by remember { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Lo que se ve del paso: cambia cuando la pantalla ya está lista, a la vez que el agujero.
    var shown by remember { mutableIntStateOf(-1) }
    var hasHole by remember { mutableStateOf(false) }
    // Hacia dónde va el agujero: el texto se coloca según él.
    var aim by remember { mutableStateOf(Rect.Zero) }
    val hole = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    val holeAlpha = remember { Animatable(0f) }
    val dim = remember { Animatable(0f) }
    val density = LocalDensity.current
    val pad = with(density) { 8.dp.toPx() }
    BackHandler(onBack = onDone)

    fun found(key: String?): Rect? = key?.let { targets.rects[it] }?.takeIf { it.width > 2f && it.height > 2f }

    LaunchedEffect(index) {
        launch { dim.animateTo(1f, tween(220)) }
        val step = steps[index]
        step.prepare()
        val rect = step.target?.let { key ->
            withTimeoutOrNull(1_500) { snapshotFlow { found(key) }.filterNotNull().first() }?.let {
                // Que acabe de colocarse (una pestaña que entra, una lista que baja).
                delay(160)
                found(key) ?: it
            }
        }
        val target = rect?.inflate(pad)?.translate(-origin)
        hasHole = target != null
        if (target != null) aim = target
        shown = index
        if (target != null) {
            val first = holeAlpha.value == 0f
            val move = launch { if (first) hole.snapTo(target) else hole.animateTo(target, spring(dampingRatio = 0.85f, stiffness = 380f)) }
            holeAlpha.animateTo(1f, tween(200))
            move.join()
            // Si la pieza se mueve (una lista que aún se asienta), el agujero va con ella.
            snapshotFlow { found(step.target) }.filterNotNull().collect {
                val moved = it.inflate(pad).translate(-origin)
                aim = moved
                hole.snapTo(moved)
            }
        } else {
            holeAlpha.animateTo(0f, tween(160))
        }
    }

    BoxWithConstraints(
        modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        val corner = with(density) { 22.dp.toPx() }
        val ring = with(density) { 2.dp.toPx() }
        val accent = Accent
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.76f * dim.value))
            val r = hole.value
            if (holeAlpha.value > 0f) {
                drawRoundRect(Color.Black, r.topLeft, r.size, CornerRadius(corner), blendMode = BlendMode.Clear, alpha = holeAlpha.value)
                drawRoundRect(accent, r.topLeft, r.size, CornerRadius(corner), style = Stroke(ring), alpha = holeAlpha.value)
            }
        }
        if (shown < 0) return@BoxWithConstraints
        val heightPx = with(density) { maxHeight.toPx() }
        val r = aim
        // El texto donde haya sitio: debajo de la pieza si está arriba, encima si está abajo.
        val placement = when {
            !hasHole || r.height > heightPx * 0.55f -> Placement.Center
            r.center.y < heightPx / 2 -> Placement.Below
            else -> Placement.Above
        }
        val gap = 14.dp
        val bubbleModifier = when (placement) {
            Placement.Center -> Modifier.align(Alignment.Center).systemBarsPadding()
            Placement.Below -> Modifier.align(Alignment.TopCenter).padding(top = with(density) { r.bottom.toDp() } + gap)
            Placement.Above -> Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { (heightPx - r.top).toDp() } + gap)
        }
        AnimatedContent(
            targetState = shown,
            transitionSpec = { (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 8 }) togetherWith fadeOut(tween(90)) },
            label = "tour",
            modifier = bubbleModifier.padding(horizontal = 16.dp),
        ) { i ->
            Bubble(
                step = steps[i],
                index = i,
                count = steps.size,
                onNext = { if (i < steps.lastIndex) index = i + 1 else onDone() },
                onSkip = onDone,
            )
        }
    }
}

private enum class Placement { Center, Below, Above }

@Composable
private fun Bubble(step: TourStep, index: Int, count: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    Column(
        Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Surface1)
            .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 14.dp),
    ) {
        Text(giftString(step.title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(giftString(step.text), style = MaterialTheme.typography.bodyLarge, color = TextMuted)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (count > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(count) { n ->
                        Box(Modifier.size(width = if (n == index) 16.dp else 6.dp, height = 6.dp).clip(CircleShape).background(if (n == index) Accent else Surface3))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (count > 1 && index < count - 1) {
                TextButton(onClick = onSkip) { Text(stringResource(R.string.action_skip), color = TextMuted) }
            }
            AccentButton(if (index < count - 1) stringResource(R.string.action_next) else giftString(R.string.tour_done), onNext)
        }
    }
}
