package es.rise.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.PaperPiece
import es.rise.core.designsystem.component.innerShape
import es.rise.core.designsystem.component.tiltOf
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.ink
import es.rise.core.model.CaptionStyle
import es.rise.core.model.Dates
import es.rise.core.model.Figure
import es.rise.core.model.figure
import es.rise.core.model.Links
import es.rise.core.model.PinPiece
import es.rise.core.model.Plan
import es.rise.core.model.PlanWithProgress
import kotlin.random.Random

@get:StringRes
val PinPiece.label: Int
    get() = when (this) {
        PinPiece.POLAROID -> R.string.piece_polaroid
        PinPiece.PEGATINA -> R.string.piece_pegatina
        PinPiece.ANTES_DESPUES -> R.string.piece_antes_despues
        PinPiece.CIFRA -> R.string.piece_cifra
        PinPiece.NOTA -> R.string.piece_nota
    }

/** Ocupa todo el ancho del corcho: la tira de polaroids y el antes y después. */
val PlanWithProgress.isWide: Boolean
    get() = when (piece) {
        PinPiece.POLAROID -> layout.isWide
        PinPiece.ANTES_DESPUES -> true
        else -> false
    }

/** Lo que se pega en el corcho por un plan, según su pieza. */
@Composable
fun CorchoPiece(item: PlanWithProgress, modifier: Modifier = Modifier) {
    when (item.piece) {
        PinPiece.POLAROID -> PinnedPolaroids(item, modifier)
        PinPiece.PEGATINA -> Sticker(item, modifier)
        PinPiece.ANTES_DESPUES -> BeforeAfter(item, modifier)
        PinPiece.CIFRA -> item.plan.figure?.let { FigureTicket(item.plan, it, modifier) } ?: Note(item, modifier)
        PinPiece.NOTA -> Note(item, modifier)
    }
}

/** La fecha de la pieza, si en Ajustes se pide la fecha en el pie. */
@Composable
private fun pieceDate(plan: Plan): String? {
    val style = LocalPolaroidStyle.current
    if (style.caption != CaptionStyle.TITULO_FECHA && style.caption != CaptionStyle.FECHA) return null
    return plan.achievedAt?.let { Dates.format(Dates.dateOf(it), style.dateStyle) }
}

/** El pie común: el título (si no está ya en grande) y la fecha, según Ajustes. */
@Composable
private fun PieceFooter(plan: Plan, showTitle: Boolean, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    val style = LocalPolaroidStyle.current
    val title = plan.title.takeIf { showTitle && style.caption != CaptionStyle.FECHA && style.caption != CaptionStyle.NADA }
    val text = listOfNotNull(title, pieceDate(plan)).joinToString("  ·  ")
    if (text.isEmpty()) return
    Text(
        text,
        color = style.paper.ink,
        style = MaterialTheme.typography.labelLarge,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 8.dp, bottom = 4.dp),
    )
}

/**
 * Pegatina: el icono del proyecto (una foto del plan, recortada como el icono de una app) o, si
 * no hay, el de la categoría; el título y una etiqueta con la web. Tocar la etiqueta la abre.
 */
@Composable
private fun Sticker(item: PlanWithProgress, modifier: Modifier) {
    val plan = item.plan
    val ink = LocalPolaroidStyle.current.paper.ink
    val context = LocalContext.current
    val iconShape = RoundedCornerShape(28)
    PaperPiece(modifier, tilt = tiltOf(plan.id), pin = true, padding = PaddingValues(12.dp)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp).aspectRatio(1f)) {
            val icon = item.stickerIcon
            if (icon != null) {
                MediaImage(icon, Modifier.fillMaxSize().clip(iconShape), hidden = plan.blurPhotos)
            } else {
                Box(Modifier.fillMaxSize().background(plan.category.tint, iconShape), contentAlignment = Alignment.Center) {
                    Icon(plan.category.icon, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.fillMaxSize(0.46f))
                }
            }
        }
        Text(
            plan.title,
            style = MaterialTheme.typography.titleSmall,
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        item.stickerLink?.let { url ->
            val open = stringResource(R.string.piece_open_link)
            Row(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.08f))
                    .clickable(onClickLabel = open) { openLink(context, url) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.Link, null, tint = Accent, modifier = Modifier.size(15.dp))
                Text(
                    Links.host(url),
                    style = MaterialTheme.typography.labelMedium,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        PieceFooter(plan, showTitle = false, align = TextAlign.Center)
    }
}

/** Antes y después: dos fotos juntas en el mismo papel, con una flecha. Pueden ir tapadas. */
@Composable
private fun BeforeAfter(item: PlanWithProgress, modifier: Modifier) {
    val plan = item.plan
    val (before, after) = item.beforeAfter
    PaperPiece(modifier, tilt = tiltOf(plan.id) / 2, pin = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Half(plan, before, R.string.piece_before)
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.padding(horizontal = 6.dp).size(20.dp),
            )
            Half(plan, after, R.string.piece_after)
        }
        PieceFooter(plan, showTitle = true)
    }
}

@Composable
private fun RowScope.Half(plan: Plan, photo: String?, @StringRes label: Int) {
    val ink = LocalPolaroidStyle.current.paper.ink
    Column(Modifier.weight(1f)) {
        val photoModifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(innerShape())
        if (photo != null) {
            MediaImage(photo, photoModifier, hidden = plan.blurPhotos)
        } else {
            Box(photoModifier.background(plan.category.darkBrush()), contentAlignment = Alignment.Center) {
                Icon(plan.category.icon, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
            }
        }
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = ink.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 2.dp, top = 6.dp),
        )
    }
}

private val TicketStub = 60.dp

/**
 * La cifra, como un ticket: arriba el título y "de → a"; abajo, tras el troquel, una línea que
 * sube o baja. La línea no es un registro: solo dibuja el camino de una punta a la otra.
 */
@Composable
private fun FigureTicket(plan: Plan, figure: Figure, modifier: Modifier) {
    val ink = LocalPolaroidStyle.current.paper.ink
    val description = stringResource(R.string.piece_figure_description, figure.from, figure.to, figure.unit).trim()
    PaperPiece(
        modifier,
        tilt = tiltOf(plan.id),
        pin = true,
        shape = TicketShape(corner = 16.dp, notch = 8.dp, fromBottom = TicketStub),
        padding = PaddingValues(0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp)) {
            Text(plan.title, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = ink.copy(alpha = 0.55f), fontSize = MaterialTheme.typography.titleMedium.fontSize)) {
                        append(figure.from)
                        append("  →  ")
                    }
                    append(figure.to)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = ink,
                modifier = Modifier.semantics { contentDescription = description },
            )
            if (figure.unit.isNotEmpty()) {
                Text(figure.unit, style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.7f))
            }
            pieceDate(plan)?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.6f), modifier = Modifier.padding(top = 6.dp))
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(TicketStub)
                .drawBehind {
                    // El troquel: una línea de puntos entre las dos muescas.
                    val inset = 14.dp.toPx()
                    drawLine(
                        ink.copy(alpha = 0.25f),
                        Offset(inset, 0f),
                        Offset(size.width - inset, 0f),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                    )
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Sparkline(figure.rising ?: true, seed = plan.id.hashCode(), ink = ink, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * Una línea de una punta a otra, con algún vaivén (siempre el mismo para el mismo plan): como
 * se avanza de verdad, no en línea recta. Empieza con un punto pequeño y acaba en uno de acento.
 */
@Composable
private fun Sparkline(rising: Boolean, seed: Int, ink: Color, modifier: Modifier) {
    val accent = Accent
    val levels = remember(rising, seed) {
        val random = Random(seed)
        val n = 7
        List(n) { i ->
            val t = i / (n - 1f)
            // Curva suave (empieza despacio) más un vaivén que se apaga en las puntas.
            val eased = t * t * (3 - 2 * t)
            val wobble = if (i == 0 || i == n - 1) 0f else (random.nextFloat() - 0.5f) * 0.32f
            (if (rising) eased else 1 - eased) + wobble
        }
    }
    Canvas(modifier) {
        val stroke = 2.5.dp.toPx()
        val pad = 5.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        val min = levels.min()
        val max = levels.max()
        val points = levels.mapIndexed { i, v ->
            Offset(pad + w * i / (levels.size - 1), pad + h * (1 - (v - min) / (max - min).coerceAtLeast(0.001f)))
        }
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                val a = points[i - 1]
                val b = points[i]
                val mid = (a.x + b.x) / 2
                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
            }
        }
        drawPath(path, accent, style = Stroke(stroke, cap = StrokeCap.Round))
        drawCircle(ink.copy(alpha = 0.35f), radius = 3.dp.toPx(), center = points.first())
        drawCircle(accent, radius = 5.dp.toPx(), center = points.last())
    }
}

/** Rectángulo redondeado con dos muescas a los lados, a [fromBottom] del borde de abajo. */
private class TicketShape(private val corner: Dp, private val notch: Dp, private val fromBottom: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }
        val n = with(density) { notch.toPx() }
        val y = size.height - with(density) { fromBottom.toPx() }
        val body = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }
        val cuts = Path().apply {
            addOval(Rect(Offset(0f, y), n))
            addOval(Rect(Offset(size.width, y), n))
        }
        return Outline.Generic(Path().apply { op(body, cuts, PathOperation.Difference) })
    }
}

/**
 * Nota: «lo mejor fue…» (o el porqué) en grande sobre el papel, con unas comillas de acento.
 * Sirve para cualquier plan, tenga fotos o no.
 */
@Composable
private fun Note(item: PlanWithProgress, modifier: Modifier) {
    val plan = item.plan
    val ink = LocalPolaroidStyle.current.paper.ink
    val text = item.noteText
    PaperPiece(modifier, tilt = tiltOf(plan.id), pin = true, padding = PaddingValues(14.dp)) {
        Icon(Icons.Rounded.FormatQuote, null, tint = Accent, modifier = Modifier.size(28.dp))
        Text(
            text,
            style = if (text.length <= 60) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            color = ink,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
        )
        Spacer(Modifier.width(1.dp))
        PieceFooter(plan, showTitle = text != plan.title)
    }
}

/**
 * Un dump clavado en el corcho: una hoja con las primeras fotos en cuadrícula y el periodo
 * debajo ("Mayo 2026"). [photos]: las que siguen existiendo.
 */
@Composable
fun DumpPiece(dump: es.rise.core.model.Dump, photos: List<String>, modifier: Modifier = Modifier) {
    val ink = LocalPolaroidStyle.current.paper.ink
    PaperPiece(modifier, tilt = if (Math.floorMod(dump.id.hashCode(), 2) == 0) -2f else 2f, pin = true) {
        val shown = photos.take(4)
        val cell = Modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            shown.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { MediaImage(it, cell.weight(1f)) }
                    if (row.size == 1 && shown.size > 1) Spacer(Modifier.weight(1f))
                }
            }
            if (shown.isEmpty()) Box(cell.fillMaxWidth().background(Color(0xFF2A2522)))
        }
        Text(
            dump.period.title(),
            color = ink,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp),
        )
    }
}
