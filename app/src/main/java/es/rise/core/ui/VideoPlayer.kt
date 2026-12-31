package es.rise.core.ui

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import es.rise.core.data.MediaFiles
import java.io.File

/** El vídeo de algo que se enseña (un archivo, una dirección o un `content://`), o null si es una foto. */
fun videoUriOf(context: Context, model: Any?): Uri? = when (model) {
    is File -> if (MediaFiles.isVideo(model.name)) Uri.fromFile(model) else null
    is Uri -> model.takeIf {
        MediaFiles.isVideo(it.lastPathSegment) ||
            (it.scheme == "content" && runCatching { context.contentResolver.getType(it) }.getOrNull()?.startsWith("video/") == true)
    }
    is String -> Uri.parse(model).takeIf { MediaFiles.isVideo(it.lastPathSegment) }
    else -> null
}

/**
 * Un vídeo con sus controles (play, pausa, avanzar). Suena; se pone en marcha cuando [active] y se para
 * al dejarlo o al salir de la app. Se repite al acabar si [loop].
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(uri: Uri, active: Boolean, modifier: Modifier = Modifier, loop: Boolean = false, controls: Boolean = true) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player, active) {
        if (!active) {
            player.pause()
            player.seekTo(0)
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            player.play()
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, player) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) player.pause() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = controls
                controllerShowTimeoutMs = 2_000
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                this.player = player
            }
        },
        update = { it.player = player },
        modifier = modifier,
    )
}

/** El ▶ que se pone encima de la miniatura de un vídeo. */
@Composable
fun PlayBadge(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(modifier.size(size).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}
