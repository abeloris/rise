package es.rise.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import coil3.compose.AsyncImage
import es.rise.R
import kotlinx.coroutines.launch

/** Una foto a pantalla completa, con zoom. */
@Composable
fun PhotoViewer(model: Any, onDismiss: () -> Unit) = PhotoViewer(listOf(model), 0, onDismiss)

/**
 * Las fotos a pantalla completa: se pasa de una a otra deslizando; con dos dedos (o doble toque)
 * se acerca, y acercada se mueve con un dedo. Un toque sin zoom la cierra.
 */
@Composable
fun PhotoViewer(models: List<Any>, start: Int, onDismiss: () -> Unit) {
    if (models.isEmpty()) return
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(initialPage = start.coerceIn(0, models.lastIndex)) { models.size }
        var zoomed by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val context = androidx.compose.ui.platform.LocalContext.current
            HorizontalPager(pager, userScrollEnabled = !zoomed, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                // Los vídeos, con sus controles; suena el de la página que se ve.
                val video = remember(models[page]) { videoUriOf(context, models[page]) }
                if (video != null) {
                    VideoPlayer(video, active = pager.currentPage == page, modifier = Modifier.fillMaxSize())
                    return@HorizontalPager
                }
                ZoomableImage(
                    models[page],
                    active = pager.currentPage == page,
                    onZoomed = { if (pager.currentPage == page) zoomed = it },
                    onTap = onDismiss,
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
                Icon(Icons.Rounded.Close, stringResource(R.string.action_close), tint = Color.White)
            }
            if (models.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${models.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ZoomableImage(model: Any, active: Boolean, onZoomed: (Boolean) -> Unit, onTap: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    var sharp by remember { mutableStateOf(false) }
    // Al pasar a otra, la que se deja vuelve a su tamaño.
    LaunchedEffect(active) {
        if (!active) {
            scale = 1f
            offset = Offset.Zero
        }
    }
    fun clamp(o: Offset, s: Float): Offset {
        if (!o.isSpecified || !o.x.isFinite() || !o.y.isFinite()) return Offset.Zero
        val maxX = ((s - 1f) * size.width / 2f).coerceAtLeast(0f)
        val maxY = ((s - 1f) * size.height / 2f).coerceAtLeast(0f)
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }
    fun zoomTo(target: Float, at: Offset) {
        val from = scale
        val fromOffset = offset
        val center = Offset(size.width / 2f, size.height / 2f)
        scope.launch {
            animate(0f, 1f, animationSpec = tween(220)) { t, _ ->
                val s = from + (target - from) * t
                val f = s / from
                scale = s
                offset = clamp(fromOffset * f + (at - center) * (1 - f), s)
            }
            onZoomed(scale > 1.01f)
        }
    }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                size = this.size
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        val centroid = event.calculateCentroid(useCurrent = false)
                        // Al levantar un dedo el centro puede no existir (NaN): eso dejaba la foto en negro.
                        if ((fingers > 1 || scale > 1.01f) && centroid.isSpecified) {
                            val zoom = event.calculateZoom().takeIf { it.isFinite() && it > 0f } ?: 1f
                            val pan = event.calculatePan().takeIf { it.isSpecified && it.x.isFinite() && it.y.isFinite() } ?: Offset.Zero
                            val next = (scale * zoom).coerceIn(1f, 5f)
                            val f = next / scale
                            val center = Offset(this.size.width / 2f, this.size.height / 2f)
                            offset = clamp(offset * f + (centroid - center) * (1 - f) + pan, next)
                            scale = next
                            onZoomed(scale > 1.01f)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (scale < 1.01f) {
                        scale = 1f
                        offset = Offset.Zero
                        onZoomed(false)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { at -> zoomTo(if (scale > 1.01f) 1f else 2.5f, at) },
                    onTap = { if (scale <= 1.01f) onTap() },
                )
            },
    ) {
        val layer = Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }
        AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Fit, modifier = layer)
        // La de arriba va al tamaño de la pantalla: al acercarla se estiraría. Acercada, se carga
        // entera (Coil la limita a 4096 px) encima de la otra, que queda mientras llega.
        if (active && scale > 1.2f) sharp = true
        if (!active) sharp = false
        if (sharp) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val full = remember(model) {
                coil3.request.ImageRequest.Builder(context).data(model).size(coil3.size.Size.ORIGINAL)
                    .precision(coil3.size.Precision.EXACT).build()
            }
            AsyncImage(
                model = full,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                modifier = layer,
            )
        }
    }
}
