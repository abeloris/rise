package es.rise.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import es.rise.core.data.MediaFiles
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.ink
import es.rise.core.designsystem.theme.paper
import es.rise.core.model.PinStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import es.rise.core.designsystem.theme.Surface2
import java.io.File
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import coil3.request.ImageRequest
import es.rise.R

@Composable
fun rememberMediaFile(name: String): File {
    val context = LocalContext.current
    return remember(name) { File(File(context.filesDir, MediaFiles.DIR), name) }
}

/** Una foto o un vídeo guardado en la app (de un vídeo se ve un fotograma). */
@Composable
fun MediaImage(
    name: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    hidden: Boolean = false,
) {
    if (hidden) {
        HiddenImage(name, modifier)
        return
    }
    AsyncImage(
        model = rememberMediaFile(name),
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier.background(Surface2),
    )
}

/**
 * Una foto tapada: se carga diminuta y se estira (se ve borrosa en cualquier Android) y, desde
 * Android 12, se difumina más. Encima, un ojo tachado para que se entienda que está tapada.
 */
@Composable
private fun HiddenImage(name: String, modifier: Modifier) {
    val context = LocalContext.current
    val file = rememberMediaFile(name)
    val request = remember(file) { ImageRequest.Builder(context).data(file).size(24).build() }
    Box(modifier.background(Surface2), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().blur(12.dp),
        )
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.18f)))
        Icon(
            Icons.Rounded.VisibilityOff,
            contentDescription = stringResource(R.string.piece_hidden_photo),
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Giro de la polaroid, siempre el mismo para el mismo plan (entre -4° y 4°). */
fun tiltOf(id: String): Float = ((id.hashCode() % 9 + 9) % 9 - 4).toFloat()

/**
 * Polaroid: papel con margen ancho abajo. [photo] dibuja la foto; sin foto, [placeholder] con
 * [caption] (el título) encima. [footer] es lo que se escribe abajo (por defecto, el título si
 * hay foto). El diseño, el papel, el giro y con qué se sujeta salen de [LocalPolaroidStyle]:
 * por defecto, plana (esquinas redondeadas, sin sombras ni brillos), como Material You.
 */
@Composable
fun Polaroid(
    caption: String,
    modifier: Modifier = Modifier,
    tilt: Float = 0f,
    pin: Boolean = false,
    photo: (@Composable (Modifier) -> Unit)?,
    placeholder: Brush = SolidColor(Color(0xFF2A2520)),
    footer: String? = null,
) {
    val style = LocalPolaroidStyle.current
    val ink = style.paper.ink
    val inner = innerShape()
    PaperPiece(modifier, tilt, pin) {
        run {
            val photoModifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(inner)
            if (photo != null) {
                photo(photoModifier)
            } else {
                Box(photoModifier.background(placeholder), contentAlignment = Alignment.Center) {
                    Text(
                        caption,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            Text(
                footer ?: if (photo != null) caption else "",
                color = ink,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(start = 2.dp, top = 8.dp, bottom = 4.dp).height(20.dp),
            )
        }
    }
}

/** Las esquinas de lo que va dentro del papel (la foto), a juego con el diseño elegido. */
@Composable
@ReadOnlyComposable
fun innerShape(): Shape = RoundedCornerShape(10.dp)

/**
 * El papel de todo lo que se pega en el corcho (polaroids, pegatinas, cifras, notas): el mismo
 * color, las mismas esquinas, el mismo giro y la misma sujeción, para que todo case junto.
 * [shape] cambia el contorno (el ticket de la cifra); [padding] es el margen del papel.
 */
@Composable
fun PaperPiece(
    modifier: Modifier = Modifier,
    tilt: Float = 0f,
    pin: Boolean = false,
    shape: Shape? = null,
    padding: PaddingValues = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = LocalPolaroidStyle.current
    val outer = shape ?: RoundedCornerShape(16.dp)
    Box(
        modifier.graphicsLayer { rotationZ = if (style.tilted) tilt else 0f },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .padding(top = 6.dp)
                .background(style.paper.paper, outer)
                .padding(padding),
            content = content,
        )
        if (pin) Fastener(style.pin)
    }
}

/** Lo que sujeta la polaroid: chincheta (del color de acento), cinta o clip. */
@Composable
private fun Fastener(style: PinStyle) {
    when (style) {
        PinStyle.CHINCHETA -> FlatPin()
        PinStyle.CINTA -> Box(
            Modifier
                .graphicsLayer { rotationZ = -4f }
                .size(width = 58.dp, height = 18.dp)
                .background(Accent.copy(alpha = 0.55f), RoundedCornerShape(4.dp)),
        )
        PinStyle.CLIP -> Clip()
        PinStyle.NINGUNA -> Unit
    }
}

/** Chincheta plana: una forma de Material Expressive en el color de acento, sin sombra ni brillo. */
@Composable
private fun FlatPin() {
    Box(Modifier.size(16.dp).background(Accent, MaterialShapes.Cookie6Sided.toShape()))
}

/** Clip de papelería: dos óvalos, uno dentro del otro. */
@Composable
private fun Clip() {
    val metal = TextMuted
    Canvas(Modifier.size(width = 12.dp, height = 30.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx())
        drawRoundRect(metal, size = size, cornerRadius = CornerRadius(size.width / 2), style = stroke)
        val inset = 3.dp.toPx()
        drawRoundRect(
            metal,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height * 0.7f),
            cornerRadius = CornerRadius((size.width - inset * 2) / 2),
            style = stroke,
        )
    }
}
