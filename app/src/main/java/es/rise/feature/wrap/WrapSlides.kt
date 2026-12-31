package es.rise.feature.wrap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FloatExponentialDecaySpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import es.rise.core.designsystem.component.Polaroid
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.Cream
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.ui.PhotoViewer
import es.rise.feature.story.Entrance
import es.rise.feature.story.StorySlide
import es.rise.feature.story.TapHint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max

private val Tilts = floatArrayOf(-5f, 3.5f, -2f, 5f, -3.5f, 2f)

/**
 * Un recuerdo con varias fotos: una fila de polaroids que entra desde la derecha (la portada,
 * en el centro) y luego va pasando despacio de un lado a otro, sin acabarse. Se puede arrastrar
 * de lado (con inercia; al soltar, al rato sigue sola) y tocar una la abre en grande. Debajo, el texto.
 */
@Composable
fun MemoryPolaroidsSlide(slide: StorySlide, hint: String? = null) {
    val ink = if (slide.background == null) TextPrimary else Cream
    val muted = if (slide.background == null) TextMuted else Cream.copy(alpha = 0.82f)
    Box(Modifier.fillMaxSize().background(slide.background ?: Black)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(vertical = 72.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DriftingPolaroids(slide.photos)
            Spacer(Modifier.height(40.dp))
            Column(Modifier.padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (slide.title.isNotBlank()) {
                    Entrance(1) { Text(slide.title, style = MaterialTheme.typography.headlineLarge, color = ink, textAlign = TextAlign.Center) }
                }
                if (slide.text.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Entrance(2) { Text(slide.text, style = MaterialTheme.typography.titleMedium, color = muted, textAlign = TextAlign.Center) }
                }
            }
        }
        if (hint != null) TapHint(hint, color = muted, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp))
    }
}

/**
 * La cinta de polaroids. Se repiten las que hagan falta para llenar la pantalla y más; el
 * desplazamiento se lee solo al dibujar (no se recompone nada mientras pasan).
 */
@Composable
private fun DriftingPolaroids(photos: List<Any>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val itemW = maxWidth * 0.56f
        val gap = 20.dp
        val screen = with(density) { maxWidth.toPx() }
        val step = with(density) { (itemW + gap).toPx() }
        val itemPx = with(density) { itemW.toPx() }
        val reps = max(1, ceil((screen + 2 * step) / (photos.size * step)).toInt())
        val count = photos.size * reps
        val cycle = count * step
        // Al empezar, la portada queda en el centro.
        val start = -((screen - itemPx) / 2f + step)
        val shift = remember { mutableFloatStateOf(0f) }
        val enter = remember { Animatable(1f) }
        val speed = with(density) { 26.dp.toPx() }
        // Mientras se arrastra o sigue por inercia, no pasa sola; al soltar, espera un poco.
        val held = remember { mutableIntStateOf(0) }
        val resumeAt = remember { mutableLongStateOf(0L) }
        LaunchedEffect(Unit) {
            launch { enter.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 90f)) }
            var last = withFrameNanos { it }
            while (true) {
                withFrameNanos { t ->
                    if (held.intValue == 0 && t >= resumeAt.longValue) {
                        shift.floatValue += (t - last) / 1_000_000_000f * speed
                    }
                    last = t
                }
            }
        }
        var viewing by remember { mutableStateOf<Int?>(null) }
        val bob = with(density) { 14.dp.toPx() }
        val drag = rememberDraggableState { delta -> shift.floatValue -= delta }
        Box(
            Modifier.fillMaxWidth().height(itemW * 1.22f + 36.dp).draggable(
                drag,
                Orientation.Horizontal,
                onDragStarted = { held.intValue++ },
                onDragStopped = { velocity ->
                    try {
                        var prev = 0f
                        animateDecay(0f, velocity, FloatExponentialDecaySpec()) { value, _ ->
                            shift.floatValue -= value - prev
                            prev = value
                        }
                    } finally {
                        held.intValue--
                        resumeAt.longValue = withFrameNanos { it } + 1_500_000_000L
                    }
                },
            ),
        ) {
            repeat(count) { k ->
                val photo = photos[k % photos.size]
                Box(
                    Modifier.align(Alignment.CenterStart).width(itemW).graphicsLayer {
                        val raw = (k * step - (start + shift.floatValue)) % cycle
                        val x = (if (raw < 0) raw + cycle else raw) - step
                        // Las que entran escalonadas: cada una un poco más lejos.
                        translationX = x + enter.value * screen * (1f + 0.25f * (k % photos.size))
                        translationY = ((k % 3) - 1) * bob
                        rotationZ = Tilts[k % Tilts.size]
                    }.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        viewing = k % photos.size
                    },
                ) {
                    Polaroid(caption = "", photo = { m -> AsyncImage(model = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = m) })
                }
            }
        }
        viewing?.let { PhotoViewer(photos, it) { viewing = null } }
    }
}

/**
 * La del final: las portadas de los recuerdos caen una a una sobre la mesa, un poco
 * desordenadas, como una colección. Debajo, que eran sus recuerdos.
 */
@Composable
fun CollectionSlide(slide: StorySlide) {
    Box(Modifier.fillMaxSize().background(slide.background ?: Black)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 72.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (slide.photos.isNotEmpty()) {
                Pile(slide.photos.take(MAX_PILE))
                Spacer(Modifier.height(36.dp))
            }
            Entrance(slide.photos.size.coerceAtMost(MAX_PILE) / 2 + 1) {
                Text(slide.title, style = MaterialTheme.typography.headlineLarge, color = TextPrimary, textAlign = TextAlign.Center)
            }
            if (slide.text.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Entrance(slide.photos.size.coerceAtMost(MAX_PILE) / 2 + 2) {
                    Text(slide.text, style = MaterialTheme.typography.titleMedium, color = TextMuted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private const val MAX_PILE = 12

@Composable
private fun Pile(photos: List<Any>) {
    val cols = when {
        photos.size <= 1 -> 1
        photos.size <= 4 -> 2
        photos.size <= 9 -> 3
        else -> 4
    }
    val rows = ceil(photos.size / cols.toFloat()).toInt()
    var viewing by remember { mutableStateOf<Int?>(null) }
    viewing?.let { PhotoViewer(photos, it) { viewing = null } }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val full = maxWidth
        val cell = full / cols
        val size = minOf(cell * 1.05f, full * 0.62f)
        // Se pisan un poco: más montón que cuadrícula.
        val rowH = size * 0.95f
        Box(Modifier.fillMaxWidth().height(rowH * (rows - 1) + size * 1.22f)) {
            photos.forEachIndexed { i, photo ->
                val row = i / cols
                val inRow = minOf(cols, photos.size - row * cols)
                val col = i % cols
                // La última fila, centrada.
                val left = (full - cell * inRow) / 2 + cell * col + (cell - size) / 2
                val jitter = (((i * 7919) % 11) - 5) * 3
                DroppedPolaroid(
                    photo = photo,
                    delayMs = 250L + i * 110L,
                    tilt = Tilts[(i * 5) % Tilts.size] * 1.3f,
                    modifier = Modifier.width(size).offset(x = left + jitter.dp, y = rowH * row + (jitter / 2).dp),
                    onClick = { viewing = i },
                )
            }
        }
    }
}

/** Cae desde un poco más arriba y más grande, y se asienta con un pequeño rebote. */
@Composable
private fun DroppedPolaroid(photo: Any, delayMs: Long, tilt: Float, modifier: Modifier, onClick: () -> Unit) {
    val drop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        drop.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f))
    }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        fade.animateTo(1f, tween(140))
    }
    Box(
        modifier.graphicsLayer {
            val d = drop.value
            alpha = fade.value
            val s = 1.5f - 0.5f * d
            scaleX = s
            scaleY = s
            rotationZ = tilt + 18f * (1f - d)
            translationY = -60.dp.toPx() * (1f - d)
            shadowElevation = 0f
        }.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        Polaroid(caption = "", photo = { m -> AsyncImage(model = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = m) })
    }
}
