package es.rise.feature.story

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import es.rise.core.designsystem.component.Polaroid
import es.rise.core.designsystem.theme.Cream
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Diapositiva de foto a sangre (la historia de un plan). */
@Composable
fun PhotoSlide(slide: StorySlide, textAlpha: Float) {
    val hasMedia = slide.image != null || slide.video != null
    if (!hasMedia) {
        ColorSlide(slide, slide.background ?: Color(0xFF241A14), textAlpha)
        return
    }
    Box(Modifier.fillMaxSize()) {
        if (slide.image != null) {
            AsyncImage(model = slide.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        // Velos arriba y abajo para que se lean la barra y el texto sobre cualquier foto.
        Box(Modifier.fillMaxWidth().height(140.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent))))
        if (slide.title.isNotBlank() || slide.text.isNotBlank()) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = textAlpha }
                    .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))),
            )
        }
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 40.dp).graphicsLayer { alpha = textAlpha },
            verticalArrangement = Arrangement.Bottom,
        ) {
            Entrance(0) {
                if (slide.title.isNotBlank()) Text(slide.title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
            if (slide.text.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Entrance(1) { Text(slide.text, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f)) }
            }
        }
    }
}

/**
 * Diapositiva de color, como un rewind: fondo intenso con rayas suaves, letra crema enorme
 * y, si hay foto, una polaroid ladeada que entra con un rebote. Los vídeos van a sangre.
 */
@Composable
fun ColorSlide(slide: StorySlide, color: Color, textAlpha: Float, hint: String? = null) {
    if (slide.video != null) {
        PhotoSlide(slide, textAlpha)
        return
    }
    Box(Modifier.fillMaxSize().stripes(color)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 32.dp, vertical = 72.dp)
                .graphicsLayer { alpha = textAlpha },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (slide.image != null) {
                Pop(Modifier.fillMaxWidth(0.72f).widthIn(max = 320.dp)) {
                    Polaroid(
                        caption = "",
                        tilt = if (slide.key.hashCode() % 2 == 0) -4f else 3.5f,
                        photo = { m -> AsyncImage(model = slide.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = m) },
                    )
                }
                Spacer(Modifier.height(36.dp))
            }
            if (slide.title.isNotBlank()) {
                Entrance(1) {
                    Text(
                        slide.title,
                        style = if (slide.image != null) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium,
                        color = Cream,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (slide.text.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Entrance(2) {
                    Text(slide.text, style = MaterialTheme.typography.titleMedium, color = Cream.copy(alpha = 0.82f), textAlign = TextAlign.Center)
                }
            }
        }
        if (hint != null) TapHint(hint, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp))
    }
}

/** Fondo de color con rayas diagonales anchas, apenas marcadas. */
fun Modifier.stripes(color: Color): Modifier = drawBehind {
    drawRect(color)
    val stripe = lerp(color, Color.White, 0.07f)
    val step = 56.dp.toPx()
    val width = 22.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawLine(stripe, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = width)
        x += step
    }
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f))))
}

/** Sube y aparece, con un pequeño retraso según [order]. */
@Composable
fun Entrance(order: Int, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(120L + order * 140L)
        progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow))
    }
    Box(Modifier.graphicsLayer { alpha = progress.value.coerceIn(0f, 1f); translationY = (1f - progress.value) * 48.dp.toPx() }) { content() }
}

/** Aparece creciendo con rebote y un giro que se asienta. */
@Composable
fun Pop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scale = remember { Animatable(0.7f) }
    val alpha = remember { Animatable(0f) }
    val turn = remember { Animatable(-10f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(180)) }
        launch { turn.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
        scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
    }
    Box(
        modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            this.alpha = alpha.value
            rotationZ = turn.value
        },
    ) { content() }
}

/** "Toca para seguir": aparece al rato, late un poco y se va sola. */
@Composable
fun TapHint(text: String, modifier: Modifier = Modifier) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(2_400)
        repeat(3) {
            alpha.animateTo(0.9f, tween(700))
            alpha.animateTo(0.45f, tween(700))
        }
        alpha.animateTo(0f, tween(500))
    }
    Text(text, style = MaterialTheme.typography.labelLarge, color = Cream, modifier = modifier.graphicsLayer { this.alpha = alpha.value })
}

/**
 * Una foto de un recuerdo, entera (sin recortar): encima de la misma foto muy desenfocada y
 * oscura, para que no queden bandas negras. Un pie pequeño abajo, y nada más.
 */
@Composable
fun MemorySlide(slide: StorySlide, textAlpha: Float) {
    if (slide.video != null) return PhotoSlide(slide, textAlpha)
    if (slide.image == null) return ColorSlide(slide, slide.background ?: Color(0xFF241A14), textAlpha)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            AsyncImage(
                model = slide.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(48.dp).graphicsLayer { alpha = 0.5f },
            )
        }
        AsyncImage(
            model = slide.image,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 56.dp, bottom = 72.dp),
        )
        if (slide.title.isNotBlank() || slide.text.isNotBlank()) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(200.dp).graphicsLayer { alpha = textAlpha }
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)))),
            )
            Column(
                Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp)
                    .graphicsLayer { alpha = textAlpha },
            ) {
                if (slide.title.isNotBlank()) Text(slide.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 2)
                if (slide.text.isNotBlank()) {
                    Text(slide.text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f), maxLines = 3)
                }
            }
        }
    }
}
