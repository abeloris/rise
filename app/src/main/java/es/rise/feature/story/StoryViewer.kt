package es.rise.feature.story

import android.net.Uri
import android.os.SystemClock
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import es.rise.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class StorySlide(
    val key: String,
    /** Lo que entiende Coil: un File o una URI en texto ("file:///android_asset/…"). */
    val image: Any? = null,
    val video: Uri? = null,
    val title: String = "",
    val text: String = "",
    val background: Color? = null,
    val durationMs: Long = 5_000,
    /** Más fotos del mismo recuerdo (la primera, [image]): en el Wrap pasan como polaroids. */
    val photos: List<Any> = emptyList(),
    /** La del final del Wrap: [photos] son las portadas de todos los recuerdos. */
    val collection: Boolean = false,
)

/** Entre un toque y el siguiente, para que un doble toque sin querer no se salte una. */
private const val TAP_GAP_MS = 350L

/**
 * Historia a pantalla completa: tocar a la derecha avanza, a la izquierda retrocede,
 * mantener pausa (y esconde los textos para ver bien la foto). La franja de arriba es
 * de los botones y no cuenta como toque.
 *
 * [slideContent] dibuja cada diapositiva (índice, diapositiva, opacidad de los textos).
 */
@OptIn(UnstableApi::class)
@Composable
fun StoryViewer(
    slides: List<StorySlide>,
    onFinish: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    startIndex: Int = 0,
    onMore: (() -> Unit)? = null,
    background: Color = Color.Black,
    slideContent: @Composable (index: Int, slide: StorySlide, textAlpha: Float) -> Unit = { _, slide, alpha ->
        PhotoSlide(slide, alpha)
    },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onFinishNow by rememberUpdatedState(onFinish)
    val onCloseNow by rememberUpdatedState(onClose)
    // Un toque durante la animación de salida no debe cerrar dos veces.
    var ended by remember { mutableStateOf(false) }
    fun finish() {
        if (!ended) {
            ended = true
            onFinishNow()
        }
    }
    fun close() {
        if (!ended) {
            ended = true
            onCloseNow()
        }
    }
    var index by rememberSaveable { mutableIntStateOf(startIndex) }
    var paused by remember { mutableStateOf(false) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val progress = remember { Animatable(0f) }
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    KeepScreenOn()

    if (slides.isEmpty()) {
        LaunchedEffect(Unit) { finish() }
        return
    }
    if (index !in slides.indices) index = index.coerceIn(0, slides.lastIndex)
    val slide = slides[index]

    fun next() {
        if (index < slides.lastIndex) index++ else finish()
    }

    fun previous() {
        if (index > 0) {
            index--
        } else {
            scope.launch {
                progress.snapTo(0f)
                if (slide.video != null) player.seekTo(0)
            }
        }
    }

    LaunchedEffect(index, slide.key) {
        progress.snapTo(0f)
        val video = slide.video
        if (video != null) {
            var done = false
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) done = true
                }

                override fun onPlayerError(error: PlaybackException) {
                    done = true
                }
            }
            player.addListener(listener)
            player.setMediaItem(MediaItem.fromUri(video))
            player.prepare()
            player.playWhenReady = !paused
            try {
                while (!done) {
                    val duration = player.duration
                    if (duration > 0) progress.snapTo((player.currentPosition.toFloat() / duration).coerceIn(0f, 1f))
                    delay(40)
                }
            } finally {
                player.removeListener(listener)
            }
            next()
        } else {
            player.stop()
            player.clearMediaItems()
            snapshotFlow { paused }.collectLatest { isPaused ->
                if (!isPaused) {
                    val remaining = ((1f - progress.value) * slide.durationMs).toInt().coerceAtLeast(1)
                    progress.animateTo(1f, tween(remaining, easing = LinearEasing))
                    next()
                }
            }
        }
    }
    LaunchedEffect(paused) { player.playWhenReady = !paused }

    // La siguiente foto se va cargando para que no haya esperas al tocar.
    LaunchedEffect(index) {
        slides.getOrNull(index + 1)?.image?.let { model ->
            SingletonImageLoader.get(context).enqueue(ImageRequest.Builder(context).data(model).build())
        }
    }

    val chromeAlpha by animateFloatAsState(if (paused) 0f else 1f, tween(180), label = "chrome")

    Box(
        modifier
            .fillMaxSize()
            .background(background)
            .pointerInput(slides.size) {
                detectTapGestures(
                    onPress = {
                        paused = true
                        tryAwaitRelease()
                        paused = false
                    },
                    onTap = { offset ->
                        val now = SystemClock.uptimeMillis()
                        if (offset.y > size.height * 0.12f && now - lastTap > TAP_GAP_MS) {
                            lastTap = now
                            if (offset.x < size.width * 0.3f) previous() else next()
                        }
                    },
                )
            },
    ) {
        // Un solo reproductor debajo; las demás diapositivas lo tapan.
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    this.player = player
                }
            },
            update = { it.visibility = if (slide.video != null) View.VISIBLE else View.INVISIBLE },
            modifier = Modifier.fillMaxSize(),
        )

        Crossfade(targetState = index, animationSpec = tween(260), label = "slide") { i ->
            slides.getOrNull(i)?.let { slideContent(i, it, chromeAlpha) }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .graphicsLayer { alpha = chromeAlpha },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                slides.indices.forEach { i ->
                    // Se lee el progreso al dibujar: la barra avanza sin recomponer la pantalla.
                    Box(
                        Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .drawBehind {
                                drawRect(Color.White.copy(alpha = 0.3f))
                                val fraction = when {
                                    i < index -> 1f
                                    i == index -> progress.value
                                    else -> 0f
                                }
                                drawRect(Color.White, size = size.copy(width = size.width * fraction))
                            },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (onMore != null) {
                    IconButton(onClick = onMore) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.action_see_plan), tint = Color.White)
                    }
                }
                IconButton(onClick = ::close) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
                }
            }
        }
    }
}


/** Que la pantalla no se apague mientras se ve una historia. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
