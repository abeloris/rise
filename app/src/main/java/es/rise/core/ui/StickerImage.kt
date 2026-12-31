package es.rise.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import es.rise.RiseApp

/**
 * Un personaje dibujado a su tamaño (el SVG pasa a imagen fuera del hilo principal y se guarda).
 * Con [silhouette], solo la forma en ese color: así se ve uno sin desbloquear.
 */
@Composable
fun StickerImage(
    file: String,
    modifier: Modifier = Modifier,
    silhouette: Color? = null,
    trim: Boolean = false,
    /** Dibujarlo a este ancho y no al del hueco (el de [es.rise.core.data.badgeRenderWidth], ya preparado). */
    renderWidthPx: Int? = null,
    onReady: () -> Unit = {},
) {
    val images = (LocalContext.current.applicationContext as? RiseApp)?.container?.stickers
    BoxWithConstraints(modifier) {
        val width = renderWidthPx ?: constraints.maxWidth
        val bitmap: ImageBitmap? by produceState<ImageBitmap?>(null, file, width, images, trim) {
            value = (if (trim) images?.trimmedBitmap(file, width) else images?.bitmap(file, width))?.asImageBitmap()
            if (value != null) onReady()
        }
        bitmap?.let {
            Image(
                it,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                colorFilter = silhouette?.let { color -> ColorFilter.tint(color) },
            )
        } ?: Box(Modifier.fillMaxSize())
    }
}

/** El mayor tamaño con proporción [aspect] (ancho / alto) que cabe en [maxWidth] × [maxHeight]. */
fun fitSize(aspect: Float, maxWidth: Dp, maxHeight: Dp): DpSize =
    if (maxWidth / aspect <= maxHeight) DpSize(maxWidth, maxWidth / aspect) else DpSize(maxHeight * aspect, maxHeight)
