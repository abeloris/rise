package es.rise.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary

/**
 * Cabecera grande: una fila con los botones redondos y, debajo, el título muy grueso
 * con su subtítulo.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    big: Boolean = true,
) {
    // Los títulos cortos (las pestañas, Ajustes) van en la misma fila que los botones: sin una
    // fila casi vacía encima. Los largos (el título de un plan) van debajo, con sitio.
    if (big) {
        Row(
            modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigation?.invoke()
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = if (navigation == null) 8.dp else 12.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        return
    }
    Column(modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigation?.invoke()
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = if (big) 20.dp else 8.dp, bottom = 20.dp)) {
            Text(
                title,
                style = if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.titleSmall, color = TextMuted)
            }
        }
    }
}

/** Separación entre las filas de una lista agrupada. */
val GroupGap: Dp = 4.dp

/** Esquinas grandes fuera del grupo y pequeñas entre filas, como en Grit. */
fun groupedShape(index: Int, count: Int, outer: Dp = 24.dp, inner: Dp = 6.dp): Shape = when {
    count <= 1 -> RoundedCornerShape(outer)
    index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
    index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
    else -> RoundedCornerShape(inner)
}

@Composable
fun Modifier.grouped(index: Int, count: Int, color: Color = Surface1): Modifier =
    clip(groupedShape(index, count)).background(color)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            ShapeBadge(icon, size = 36.dp)
            Spacer(Modifier.size(12.dp))
        }
        Text(text, style = MaterialTheme.typography.titleLarge)
    }
}

/** Etiqueta pequeña en mayúsculas. */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = TextMuted) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, modifier = modifier)
}

/** Un icono dentro de una de las formas de Material ("galleta", "flor"…). */
@Composable
fun ShapeBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    shape: Shape = MaterialShapes.Cookie9Sided.toShape(),
    container: Color = Surface3,
    content: Color = TextPrimary,
) {
    Box(modifier.size(size).clip(shape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShapeBadge(icon, size = 88.dp, shape = MaterialShapes.SoftBurst.toShape())
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = TextMuted, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
        Spacer(Modifier.height(64.dp))
    }
}

/** Fila de lista agrupada: icono, etiqueta y valor. */
@Composable
fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().grouped(index, count).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShapeBadge(icon, size = 40.dp, shape = MaterialShapes.Cookie6Sided.toShape(), container = Surface3)
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
