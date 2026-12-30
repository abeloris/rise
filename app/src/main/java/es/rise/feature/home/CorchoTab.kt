package es.rise.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import es.rise.R
import es.rise.core.designsystem.component.EmptyState
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.IsDarkTheme
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.OnAccent
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.CorchoBackground
import es.rise.core.model.PlanWithProgress
import es.rise.core.ui.CorchoPiece
import es.rise.core.ui.DumpPiece
import es.rise.core.model.Dump
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import es.rise.core.ui.isWide
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * El corcho: un tablero más grande que la pantalla. Se mueve con un dedo, se acerca y aleja con
 * dos (o con doble toque). Tocar una pieza abre su historia; mantenerla pulsada, el plan. Con
 * "Mover" se arrastran las piezas y se quedan donde se dejan.
 */
@Composable
fun CorchoTab(
    plans: List<PlanWithProgress>,
    dumps: List<Dump>,
    onOpenDump: (String) -> Unit,
    onEditDump: (String) -> Unit,
    onNewDump: () -> Unit,
    header: @Composable (extra: @Composable () -> Unit) -> Unit,
    onOpenStory: (String) -> Unit,
    onOpenPlan: (String) -> Unit,
    onPlace: (positions: Map<String, Pair<Float, Float>>, raised: String?) -> Unit,
    onClearBoard: () -> Unit,
) {
    val dark = IsDarkTheme
    val style = LocalPolaroidStyle.current
    val cork = Modifier.corkBackground(style.background, dark, Black, TextFaint.copy(alpha = 0.35f))
    if (plans.isEmpty() && dumps.isEmpty()) {
        Column(Modifier.fillMaxSize().then(cork)) {
            header {}
            EmptyState(
                icon = Icons.Rounded.PushPin,
                title = stringResource(R.string.empty_corcho_title),
                text = stringResource(R.string.empty_corcho_text),
                modifier = Modifier.weight(1f),
            )
        }
        return
    }
    var moving by rememberSaveable { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }
    // Lo que se ha soltado y aún no ha vuelto de la base de datos (así nada salta mientras).
    val local = remember { mutableStateMapOf<String, BoardInput>() }
    var headerHeight by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().then(cork)) {
        CorkBoard(
            plans = plans,
            dumps = dumps,
            onOpenDump = onOpenDump,
            onEditDump = onEditDump,
            local = local,
            moving = moving,
            topInset = headerHeight,
            background = cork,
            onOpenStory = onOpenStory,
            onOpenPlan = onOpenPlan,
            onPlace = onPlace,
        )
        Column(Modifier.fillMaxWidth().onSizeChanged { headerHeight = it.height }) {
            header {
                if (!moving && plans.isNotEmpty()) {
                    RoundIconButton(Icons.Rounded.AutoAwesomeMosaic, stringResource(R.string.dump_new), onNewDump)
                    Spacer(Modifier.width(8.dp))
                }
                RoundIconButton(
                    if (moving) Icons.Rounded.Check else Icons.Rounded.OpenWith,
                    stringResource(if (moving) R.string.action_done else R.string.board_move),
                    { moving = !moving },
                    container = if (moving) Accent else es.rise.core.designsystem.theme.Surface2,
                    content = if (moving) OnAccent else es.rise.core.designsystem.theme.TextPrimary,
                )
                Spacer(Modifier.width(8.dp))
            }
            AnimatedVisibility(moving, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth()
                        .clip(MaterialTheme.shapes.extraLarge).background(Surface1)
                        .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.board_move_hint), style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.weight(1f))
                    TextButton(onClick = { askReset = true }) { Text(stringResource(R.string.board_reset)) }
                }
            }
        }
    }
    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text(stringResource(R.string.board_reset_title)) },
            confirmButton = {
                TextButton(onClick = {
                    askReset = false
                    local.clear()
                    onClearBoard()
                }) { Text(stringResource(R.string.board_reset_confirm)) }
            },
            dismissButton = { TextButton(onClick = { askReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * El tablero, pensado para ir fluido con muchos recuerdos: moverse y hacer zoom solo cambian una
 * capa (no se vuelve a componer nada) y solo se componen las piezas que se ven o están cerca.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CorkBoard(
    plans: List<PlanWithProgress>,
    dumps: List<Dump>,
    onOpenDump: (String) -> Unit,
    onEditDump: (String) -> Unit,
    local: MutableMap<String, BoardInput>,
    moving: Boolean,
    topInset: Int,
    background: Modifier,
    onOpenStory: (String) -> Unit,
    onOpenPlan: (String) -> Unit,
    onPlace: (positions: Map<String, Pair<Float, Float>>, raised: String?) -> Unit,
) {
    val density = LocalDensity.current.density
    // Recuerdos y dumps juntos, de lo más nuevo a lo más viejo (un dump, al final de su periodo).
    val inputs = buildList {
        plans.forEach { item ->
            add((item.plan.achievedAt ?: 0L) to (local[item.plan.id]?.copy(wide = item.isWide)
                ?: BoardInput(item.plan.id, item.isWide, item.plan.boardX, item.plan.boardY, item.plan.boardZ)))
        }
        dumps.forEach { dump ->
            val end = dump.period.last.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
            add(end to (local[dump.id] ?: BoardInput(dump.id, false, dump.boardX, dump.boardY, dump.boardZ)))
        }
    }.sortedByDescending { it.first }.map { it.second }
    // Lo que vuelve de la base de datos ya coincide: se olvida lo local.
    androidx.compose.runtime.LaunchedEffect(plans, dumps) {
        plans.forEach { item ->
            val mine = local[item.plan.id]
            if (mine != null && mine.x == item.plan.boardX && mine.y == item.plan.boardY) local.remove(item.plan.id)
        }
        dumps.forEach { dump ->
            val mine = local[dump.id]
            if (mine != null && mine.x == dump.boardX && mine.y == dump.boardY) local.remove(dump.id)
        }
    }
    val spots = remember(inputs) { Board.arrange(inputs) }
    val spotsNow by rememberUpdatedState(spots)
    val byId = remember(plans) { plans.associateBy { it.plan.id } }
    val dumpsById = remember(dumps) { dumps.associateBy { it.id } }
    val scope = rememberCoroutineScope()

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()
        val boardW = Board.WIDTH * density
        val minScale = viewW / boardW
        val maxScale = 3f
        // Al entrar, como antes: unas dos columnas a lo ancho.
        val startScale = (viewW / ((2 * Board.CELL_W + 2 * Board.MARGIN) * density)).coerceIn(minScale, maxScale)
        // El tablero siempre llena la pantalla, aunque haya pocas piezas.
        val boardH = max(Board.height(spots) * density, (viewH - topInset) / minScale)

        // Zoom y posición: se leen solo al dibujar (y para saber qué se ve), nunca al componer.
        var scale by rememberSaveable { mutableFloatStateOf(startScale) }
        var ox by rememberSaveable { mutableFloatStateOf(0f) }
        var oy by rememberSaveable { mutableFloatStateOf(0f) }
        var touched by rememberSaveable { mutableStateOf(false) }

        fun clamp() {
            scale = scale.coerceIn(minScale, maxScale)
            val bw = boardW * scale
            val bh = boardH * scale
            ox = if (bw <= viewW) (viewW - bw) / 2 else ox.coerceIn(viewW - bw, 0f)
            oy = if (bh <= viewH - topInset) topInset.toFloat() else oy.coerceIn(viewH - bh, topInset.toFloat())
        }

        fun transform(centroid: Offset, pan: Offset, zoom: Float) {
            val next = (scale * zoom).coerceIn(minScale, maxScale)
            val factor = next / scale
            ox = centroid.x - (centroid.x - ox) * factor + pan.x
            oy = centroid.y - (centroid.y - oy) * factor + pan.y
            scale = next
            touched = true
            clamp()
        }

        androidx.compose.runtime.LaunchedEffect(topInset, boardH, viewW, viewH) {
            if (!touched) oy = topInset.toFloat()
            clamp()
        }

        var fling by remember { mutableStateOf<Job?>(null) }
        // Las piezas que se ven (y un margen): cambia pocas veces aunque se mueva cada fotograma.
        val visible by remember(spots, viewW, viewH) {
            derivedStateOf {
                val unit = scale * density
                val margin = 160f
                val left = -ox / unit - margin
                val top = -oy / unit - margin
                val right = left + viewW / unit + 2 * margin
                val bottom = top + viewH / unit + 2 * margin
                spots.filter { it.x < right && it.x + Board.width(it.wide) > left && it.y < bottom && it.y + Board.PIECE_H > top }
                    .mapTo(HashSet()) { it.id }
            }
        }
        var dragging by remember { mutableStateOf<String?>(null) }
        var drag by remember { mutableStateOf(Offset.Zero) }

        Box(
            Modifier.fillMaxSize()
                .pointerInput(viewW, viewH, boardH, topInset) {
                    val decay = splineBasedDecay<Float>(this)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fling?.cancel()
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var pastSlop = false
                        var zoomSum = 1f
                        var panSum = Offset.Zero
                        var fingers = 1
                        while (true) {
                            val event = awaitPointerEvent()
                            // Si una pieza se está arrastrando (modo Mover), el tablero se queda quieto.
                            if (event.changes.any { it.isConsumed }) break
                            fingers = max(fingers, event.changes.count { it.pressed })
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (!pastSlop) {
                                zoomSum *= zoom
                                panSum += pan
                                val zoomMotion = abs(1 - zoomSum) * event.calculateCentroidSize(useCurrent = false)
                                pastSlop = zoomMotion > viewConfiguration.touchSlop || panSum.getDistance() > viewConfiguration.touchSlop
                            }
                            if (pastSlop) {
                                if (zoom != 1f || pan != Offset.Zero) transform(event.calculateCentroid(useCurrent = false), pan, zoom)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                            event.changes.firstOrNull { it.id == down.id && it.pressed }?.let { tracker.addPosition(it.uptimeMillis, it.position) }
                            if (event.changes.none { it.pressed }) break
                        }
                        // Con un dedo, sigue un poco al soltar (como una lista).
                        if (pastSlop && fingers == 1) {
                            val v = tracker.calculateVelocity()
                            fling = scope.launch {
                                coroutineScope {
                                    launch {
                                        var last = 0f
                                        AnimationState(0f, v.x).animateDecay(decay) { ox += value - last; last = value; clamp() }
                                    }
                                    launch {
                                        var last = 0f
                                        AnimationState(0f, v.y).animateDecay(decay) { oy += value - last; last = value; clamp() }
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(viewW, viewH, boardH, topInset) {
                    // Doble toque: acercarse a ese punto, o volver a como estaba.
                    detectTapGestures(onDoubleTap = { point ->
                        fling?.cancel()
                        val from = scale
                        val to = if (scale < startScale * 1.5f) startScale * 2.2f else startScale
                        val fromX = ox
                        val fromY = oy
                        fling = scope.launch {
                            animate(0f, 1f, animationSpec = tween(220)) { t, _ ->
                                val s = from + (to - from) * t
                                ox = point.x - (point.x - fromX) * (s / from)
                                oy = point.y - (point.y - fromY) * (s / from)
                                scale = s
                                touched = true
                                clamp()
                            }
                        }
                    })
                },
        ) {
            Box(
                Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size((boardW / density).dp, (boardH / density).dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = scale
                        scaleY = scale
                        translationX = ox
                        translationY = oy
                    }
                    .then(background),
            ) {
                spots.forEach { spot ->
                    val item = byId[spot.id]
                    val dump = dumpsById[spot.id]
                    if (item == null && dump == null) return@forEach
                    if (spot.id !in visible && spot.id != dragging) return@forEach
                    androidx.compose.runtime.key(spot.id) {
                        val isDragging = dragging == spot.id
                        val gestures = if (moving) {
                            Modifier.pointerInput(spot.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        val now = spotsNow.firstOrNull { it.id == spot.id } ?: return@detectDragGestures
                                        drag = Offset(now.x, now.y)
                                        dragging = spot.id
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        drag += amount / density
                                    },
                                    onDragEnd = {
                                        val id = dragging ?: return@detectDragGestures
                                        val wide = spotsNow.firstOrNull { it.id == id }?.wide ?: false
                                        val x = Board.clampX(drag.x, wide)
                                        val y = max(0f, drag.y)
                                        // Al mover una, todas se quedan donde están: así nada se recoloca solo.
                                        val all = spotsNow.associate { it.id to (it.x to it.y) } + (id to (x to y))
                                        val z = System.currentTimeMillis()
                                        spotsNow.forEach { s ->
                                            val p = all.getValue(s.id)
                                            local[s.id] = BoardInput(s.id, s.wide, p.first, p.second, if (s.id == id) z else 0L)
                                        }
                                        dragging = null
                                        onPlace(all, id)
                                    },
                                    onDragCancel = { dragging = null },
                                )
                            }
                        } else {
                            Modifier.combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onLongClick = { if (dump != null) onEditDump(spot.id) else onOpenPlan(spot.id) },
                                onClick = { if (dump != null) onOpenDump(spot.id) else onOpenStory(spot.id) },
                            )
                        }
                        val pieceModifier = Modifier
                                .offset {
                                    val p = if (dragging == spot.id) drag else Offset(spot.x, spot.y)
                                    IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt())
                                }
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    val lift = if (isDragging) 1.05f else 1f
                                    scaleX = lift
                                    scaleY = lift
                                }
                                .width(Board.width(spot.wide).dp)
                                .then(gestures)
                        if (item != null) {
                            CorchoPiece(item, pieceModifier)
                        } else if (dump != null) {
                            val photos = remember(dump, byId) { dump.photos.filter { it.planId in byId }.map { it.name } }
                            DumpPiece(dump, photos, pieceModifier)
                        }
                    }
                }
            }
        }
    }
}

/**
 * El fondo del corcho, según Ajustes: un grano suave con los colores del tema (sin imitar el
 * corcho), corcho de verdad, papel de puntos o liso.
 */
fun Modifier.corkBackground(background: CorchoBackground, dark: Boolean, base: Color, dots: Color): Modifier = drawWithCache {
    val random = Random(7)
    val count = (size.width * size.height / 900f).toInt().coerceIn(500, 6000)
    fun points(n: Int) = List(n) { Offset(random.nextFloat() * size.width, random.nextFloat() * size.height) }
    val center = Offset(size.width / 2, size.height * 0.35f)
    val radius = maxOf(size.width, size.height)
    when (background) {
        CorchoBackground.TEMA -> {
            val light = points(count)
            val specks = points(count)
            val brush = Brush.radialGradient(
                if (dark) listOf(Color(0xFF1A1511), Color(0xFF0B0A09)) else listOf(Color(0xFFF1E8DC), Color(0xFFE6DACA)),
                center = center,
                radius = radius,
            )
            onDrawBehind {
                drawRect(brush)
                drawPoints(light, PointMode.Points, if (dark) Color(0xFFC8A27A).copy(alpha = 0.06f) else Color.White.copy(alpha = 0.5f), strokeWidth = 2.2f)
                drawPoints(specks, PointMode.Points, if (dark) Color.Black.copy(alpha = 0.35f) else Color(0xFF8A6A48).copy(alpha = 0.12f), strokeWidth = 2.6f)
            }
        }
        CorchoBackground.CORCHO -> {
            // Corcho de verdad: marrón con mucho grano claro y oscuro (más apagado en el tema oscuro).
            val light = points(count * 2)
            val specks = points(count * 2)
            val brush = Brush.radialGradient(
                if (dark) listOf(Color(0xFF6E5237), Color(0xFF4A3624)) else listOf(Color(0xFFCDA676), Color(0xFFB48B5C)),
                center = center,
                radius = radius,
            )
            onDrawBehind {
                drawRect(brush)
                drawPoints(light, PointMode.Points, Color(0xFFF0D2A6).copy(alpha = if (dark) 0.18f else 0.35f), strokeWidth = 3f)
                drawPoints(specks, PointMode.Points, Color(0xFF3A2614).copy(alpha = if (dark) 0.45f else 0.3f), strokeWidth = 3.2f)
            }
        }
        CorchoBackground.PUNTOS -> {
            val step = 22.dp.toPx()
            val area = size
            val grid = buildList {
                var y = step / 2
                while (y < area.height) {
                    var x = step / 2
                    while (x < area.width) {
                        add(Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            onDrawBehind {
                drawRect(base)
                drawPoints(grid, PointMode.Points, dots, strokeWidth = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        CorchoBackground.LISO -> onDrawBehind { drawRect(base) }
    }
}
