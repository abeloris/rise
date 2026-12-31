package es.rise.feature.wrap

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Path
import es.rise.core.model.StickerLevels
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import es.rise.core.ui.StickerImage
import es.rise.core.ui.fitSize
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.rise.BuildConfig
import es.rise.R
import es.rise.core.data.Decision
import es.rise.core.data.MediaFiles
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.Category
import es.rise.core.model.WrapContent
import es.rise.core.model.WrapParser
import es.rise.core.model.WrapProposal
import es.rise.core.ui.confirmHaptic
import es.rise.core.ui.label
import androidx.compose.ui.res.pluralStringResource
import es.rise.core.ui.whenText
import es.rise.feature.story.ColorSlide
import es.rise.feature.story.Entrance
import es.rise.feature.story.Pop
import es.rise.feature.story.StorySlide
import es.rise.navigation.riseViewModel

/**
 * [base]: dónde están los ficheros, acabado en «/» (el regalo descargado o `assets/wrap`).
 * Cada recuerdo trae todas sus fotos (las de la diapositiva o, en los regalos de antes, las del
 * recuerdo con ese título o esa portada) y, tras el último, va [closing]: que eran sus recuerdos.
 */
fun WrapContent.toSlides(base: String, closing: Pair<String, String>? = null): List<StorySlide> {
    fun url(name: String) = base + Uri.encode(name)
    var lastMemory = -1
    val slides = diapositivas.mapIndexed { i, s ->
        val memory = recuerdos.firstOrNull { m ->
            val cover = m.fotos.firstOrNull()
            (cover != null && (cover == s.foto || cover == s.video)) || (s.texto.isNotBlank() && m.titulo.trim() == s.texto.trim())
        }
        if (memory != null) lastMemory = i
        val extra = s.fotos.ifEmpty { memory?.fotos.orEmpty() }.filter { !MediaFiles.isVideo(it) && it != s.foto }.distinct().take(MAX_DRIFT)
        StorySlide(
            key = "wrap-$i",
            image = s.foto?.let(::url),
            video = s.video?.let { url(it).toUri() },
            title = s.texto,
            text = s.detalle,
            background = WrapParser.parseColor(s.color)?.let { Color(it) },
            durationMs = ((s.segundos ?: 5.0) * 1000).toLong().coerceIn(1_500, 30_000),
            photos = if (s.video == null && extra.isNotEmpty()) listOfNotNull(s.foto?.let(::url)) + extra.map(::url) else emptyList(),
        )
    }
    if (closing == null || recuerdos.isEmpty()) return slides
    val covers = recuerdos.mapNotNull { m -> m.fotos.firstOrNull { !MediaFiles.isVideo(it) }?.let(::url) }
    val end = StorySlide(key = "wrap-coleccion", title = closing.first, text = closing.second, photos = covers, collection = true)
    val at = if (lastMemory >= 0) lastMemory + 1 else slides.size
    return slides.take(at) + end + slides.drop(at)
}

private const val MAX_DRIFT = 8

@Composable
fun WrapRoute(onDone: () -> Unit, viewModel: WrapViewModel = riseViewModel { WrapViewModel(it.wrap, it.userData, it.plans, it.stickers) }) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // "Saltar", "Atrás" y el final pueden llegar casi a la vez: se sale una sola vez.
    var left by remember { mutableStateOf(false) }
    val leave = {
        if (!left) {
            left = true
            onDone()
        }
    }
    BackHandler(onBack = leave)
    WrapScreen(
        state,
        viewModel::storyFinished,
        viewModel::decide,
        viewModel::proposalsFinished,
        leave,
        onToggleBoard = viewModel::toggleBoard,
        onTryLevel = viewModel::tryNextLevel.takeIf { BuildConfig.PRUEBAS },
        onNextCharacter = viewModel::nextCharacter,
    )
}

@Composable
fun WrapScreen(
    state: WrapUiState,
    onStoryFinished: () -> Unit,
    onDecide: (Decision) -> Unit,
    onProposalsDone: () -> Unit,
    onLeave: () -> Unit,
    onToggleBoard: (Category) -> Unit = {},
    onTryLevel: ((Category) -> Unit)? = null,
    onNextCharacter: () -> Unit = onLeave,
) {
    when (state) {
        WrapUiState.Loading -> Box(Modifier.fillMaxSize().background(Black))
        WrapUiState.Empty, WrapUiState.Done -> {
            LaunchedEffect(Unit) { onLeave() }
            Box(Modifier.fillMaxSize().background(Black))
        }
        is WrapUiState.Story -> {
            val closing = stringResource(R.string.wrap_collection_title) to stringResource(R.string.wrap_collection_text)
            val slides = remember(state.content, state.mediaBase) { state.content.toSlides(state.mediaBase, closing) }
            val hint = stringResource(R.string.wrap_tap_hint)
            VerticalStory(slides, hint, onStoryFinished)
        }
        is WrapUiState.Proposals -> Proposals(state, onDecide, onProposalsDone)
        is WrapUiState.Characters -> Characters(state, onToggleBoard, onTryLevel, onNextCharacter)
    }
}

@Composable
private fun Proposals(state: WrapUiState.Proposals, onDecide: (Decision) -> Unit, onDone: () -> Unit) {
    val view = LocalView.current
    LaunchedEffect(state.last, state.index) { if (state.last == DecisionResult.EN_MARCHA) view.confirmHaptic() }

    Column(Modifier.fillMaxSize().background(Black).systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.wrap_proposals_title), style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
            if (state.current != null) TextButton(onClick = onDone) { Text(stringResource(R.string.action_skip), color = TextMuted) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            state.proposals.indices.forEach { i ->
                Box(Modifier.height(6.dp).width(if (i == state.index) 20.dp else 6.dp).background(if (i <= state.index) TextPrimary else Surface3, CircleShape))
            }
        }

        AnimatedContent(
            targetState = state.index,
            transitionSpec = {
                (slideInHorizontally(tween(320)) { it / 2 } + fadeIn(tween(260)) + scaleIn(initialScale = 0.92f)) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 2 } + fadeOut(tween(200)))
            },
            label = "proposal",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { i ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val proposal = state.proposals.getOrNull(i)
                if (proposal == null) AllSet() else ProposalCard(proposal)
            }
        }

        Text(
            state.last?.let { stringResource(it.message) }.orEmpty(),
            style = MaterialTheme.typography.titleSmall,
            color = TextMuted,
            modifier = Modifier.padding(bottom = 12.dp).heightIn(min = 22.dp),
        )
        if (state.current != null) {
            // A Algún día y ya: la fecha y el empezar, luego, cuando tenga sentido.
            AccentButton(stringResource(R.string.wrap_to_someday), { onDecide(Decision.ALGUN_DIA) }, Modifier.fillMaxWidth(), enabled = !state.busy)
            TextButton(onClick = { onDecide(Decision.QUITAR) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.wrap_reject), color = TextMuted)
            }
        } else {
            AccentButton(stringResource(R.string.action_continue), onDone, Modifier.fillMaxWidth())
            Spacer(Modifier.height(52.dp))
        }
    }
}

/** La propuesta como una tarjeta de la app: plana, en el color de las tarjetas. */
@Composable
private fun ProposalCard(proposal: WrapProposal) {
    val category = proposal.category()
    val shape = RoundedCornerShape(28.dp)
    Pop(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Surface1).padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Text(stringResource(category.label), style = MaterialTheme.typography.labelLarge, color = TextMuted)
            Spacer(Modifier.height(12.dp))
            Entrance(0) { Text(proposal.titulo, style = MaterialTheme.typography.headlineMedium, color = TextPrimary) }
            val (kind, day) = proposal.whenKindAndDay()
            val meta = listOfNotNull(es.rise.core.model.People.joined(es.rise.core.model.People.parse(proposal.conQuien)), whenText(kind, day))
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Entrance(2) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        meta.forEach {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                modifier = Modifier.background(Surface2, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllSet() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Pop { Box(Modifier.size(96.dp).background(Accent, CircleShape)) }
        Spacer(Modifier.height(28.dp))
        Entrance(1) { Text(stringResource(R.string.wrap_done_title), style = MaterialTheme.typography.headlineLarge, color = TextPrimary) }
        Spacer(Modifier.height(10.dp))
        Entrance(2) { Text(stringResource(R.string.wrap_done_text), style = MaterialTheme.typography.bodyLarge, color = TextMuted) }
    }
}

private val DecisionResult.message: Int
    get() = when (this) {
        DecisionResult.EN_MARCHA -> R.string.tab_en_marcha
        DecisionResult.ALGUN_DIA -> R.string.wrap_result_someday
        DecisionResult.QUITADO -> R.string.wrap_result_removed
    }

/**
 * Las insignias conseguidas, una por página (como las de Ente): entra con un rebote y dos
 * destellos; si ha subido de nivel desde la última vez, se ve la de antes y gira como una moneda
 * hasta la nueva. Debajo, una placa con el nombre, el nivel y lo que representa.
 */
@Composable
private fun Characters(
    state: WrapUiState.Characters,
    onToggleBoard: (Category) -> Unit,
    onTryLevel: ((Category) -> Unit)?,
    onNext: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Black).systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (state.list.size > 1) {
                state.list.indices.forEach { i ->
                    Box(Modifier.height(6.dp).width(if (i == state.index) 20.dp else 6.dp).background(if (i <= state.index) TextPrimary else Surface3, CircleShape))
                }
            }
        }
        AnimatedContent(
            targetState = state.index,
            transitionSpec = {
                (slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(240))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(180)))
            },
            label = "badge",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { i ->
            val item = state.list[i.coerceIn(0, state.list.lastIndex)]
            // Con el nivel que toque ahora (en la de pruebas se cambia sin cambiar de página).
            val now = state.list.firstOrNull { it.category == item.category } ?: item
            BadgePage(now, onTryLevel)
        }
        val item = state.current
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            TonalButton(
                stringResource(if (item.onBoard) R.string.sticker_off_board else R.string.sticker_to_board),
                { onToggleBoard(item.category) },
                Modifier.weight(1f),
            )
            AccentButton(
                stringResource(if (state.index < state.list.lastIndex) R.string.action_next else R.string.action_start),
                onNext,
                Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BadgePage(item: CharacterUi, onTryLevel: ((Category) -> Unit)?) {
    val view = LocalView.current
    val upgrade = item.from in 1 until item.level
    // Lo que se ve: el nivel de antes y, si ha subido, el nuevo tras girar.
    var showing by remember(item.category) { mutableIntStateOf(if (upgrade) item.from else item.level) }
    val enter = remember(item.category) { Animatable(0f) }
    val turn = remember(item.category) { Animatable(0f) }
    val halo = remember(item.category) { Animatable(0f) }
    val breath = remember(item.category) { Animatable(1f) }
    // El dibujo suele estar ya hecho; si no, el halo late hasta que lo está y entonces entra.
    var ready by remember(item.category) { mutableStateOf(false) }
    LaunchedEffect(item.category) {
        delay(150)
        halo.animateTo(1f, tween(600))
        while (!ready) {
            breath.animateTo(1.06f, tween(520))
            breath.animateTo(1f, tween(520))
        }
    }
    LaunchedEffect(item.category, ready) {
        if (!ready) return@LaunchedEffect
        delay(200)
        enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 240f))
    }
    LaunchedEffect(item.category, item.level, item.from, ready) {
        if (!ready) return@LaunchedEffect
        if (item.from == 0 || item.from == item.level) {
            if (showing != item.level) showing = item.level
            if (item.from == 0) {
                delay(350)
                view.confirmHaptic()
            }
            return@LaunchedEffect
        }
        showing = item.from
        delay(1_100)
        turn.animateTo(90f, tween(170))
        showing = item.level
        view.confirmHaptic()
        turn.snapTo(-90f)
        turn.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 300f))
    }
    val heading = when {
        item.from == 0 -> R.string.badge_new
        upgrade -> R.string.badge_level_up
        else -> null
    }
    val badgeWidth = remember { es.rise.core.data.badgeRenderWidth() }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = 20.dp).heightIn(min = 28.dp), contentAlignment = Alignment.Center) {
            if (heading != null) Entrance(0) { Text(stringResource(heading), style = MaterialTheme.typography.titleMedium, color = TextMuted) }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val haloSize = minOf(maxWidth, maxHeight) * 0.86f
            val size = fitSize(item.aspect, maxWidth * 0.78f, maxHeight * 0.9f)
            val accent = Accent
            // El halo: un círculo plano que crece detrás.
            Box(
                Modifier.size(haloSize).graphicsLayer { alpha = halo.value; scaleX = (0.7f + 0.3f * halo.value) * breath.value; scaleY = scaleX }
                    .background(Surface1, CircleShape),
            )
            Sparkle(accent, 26.dp, delayMs = 900, Modifier.align(Alignment.Center).offset(x = haloSize * 0.36f, y = -haloSize * 0.4f))
            Sparkle(accent, 18.dp, delayMs = 1_050, Modifier.align(Alignment.Center).offset(x = -haloSize * 0.42f, y = haloSize * 0.3f))
            Box(
                Modifier.size(size)
                    .graphicsLayer {
                        val e = enter.value
                        alpha = e.coerceIn(0f, 1f)
                        val s = 0.55f + 0.45f * e
                        scaleX = s
                        scaleY = s
                        rotationZ = -7f * (1f - e)
                        rotationY = turn.value
                        cameraDistance = 12f * density
                    }
                    .then(
                        if (onTryLevel != null) {
                            Modifier.combinedClickable(interactionSource = null, indication = null, onClick = {}, onLongClick = { onTryLevel(item.category) })
                        } else {
                            Modifier
                        },
                    ),
            ) {
                // Los dos dibujos a la vez (el que no toca, invisible): así el nuevo ya está listo al girar.
                listOf(item.from, item.level).filter { it > 0 }.distinct().forEach { level ->
                    val file = item.character.file(level) ?: return@forEach
                    StickerImage(
                        file,
                        Modifier.fillMaxSize().graphicsLayer { alpha = if (level == showing) 1f else 0f },
                        renderWidthPx = badgeWidth,
                        onReady = { if (level == item.level || level == item.from) ready = true },
                    )
                }
            }
        }
        Plaque(item, showing, ready)
        Spacer(Modifier.height(20.dp))
    }
}

/** La placa de debajo: llega un poco después, como si se dejara caer encima. */
@Composable
private fun Plaque(item: CharacterUi, level: Int, ready: Boolean) {
    val drop = remember(item.category) { Animatable(0f) }
    LaunchedEffect(item.category, ready) {
        if (!ready) return@LaunchedEffect
        delay(800)
        drop.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 420f))
    }
    Column(
        Modifier.widthIn(max = 340.dp).fillMaxWidth()
            .graphicsLayer {
                val e = drop.value
                alpha = (e * 2f).coerceIn(0f, 1f)
                val s = 1.25f - 0.25f * e
                scaleX = s
                scaleY = s
                rotationZ = 3f * (1f - e)
            }
            .clip(RoundedCornerShape(24.dp)).background(Surface1).padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(item.character.nombre, style = MaterialTheme.typography.titleLarge, color = TextPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            (1..StickerLevels.MAX).forEach { n ->
                Box(Modifier.size(8.dp).background(if (n <= level) Accent else Surface3, CircleShape))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            listOf(item.character.representa, stringResource(item.category.label)).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            textAlign = TextAlign.Center,
        )
        // Por qué tiene este nivel y qué falta para el siguiente.
        val done = pluralStringResource(
            when (item.category) {
                Category.AVENTURAS -> R.plurals.badge_done_aventuras
                Category.YO -> R.plurals.badge_done_yo
                Category.PROYECTOS -> R.plurals.badge_done_proyectos
            },
            item.done,
            item.done,
        )
        val next = StickerLevels.THRESHOLDS.getOrNull(item.level)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.badge_why, done, item.character.nombre, item.level) + " " +
                (next?.let { stringResource(R.string.badge_next, it, item.level + 1) } ?: stringResource(R.string.badge_max)),
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

/** Un destello de cuatro puntas que aparece girando y luego late despacio. */
@Composable
private fun Sparkle(color: Color, size: androidx.compose.ui.unit.Dp, delayMs: Long, modifier: Modifier) {
    val appear = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        appear.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 330f))
        while (true) {
            pulse.animateTo(0.75f, tween(900))
            pulse.animateTo(1f, tween(900))
        }
    }
    Canvas(
        modifier.size(size).graphicsLayer {
            val s = appear.value * pulse.value
            scaleX = s
            scaleY = s
            rotationZ = -150f * (1f - appear.value)
            alpha = appear.value.coerceIn(0f, 1f)
        },
    ) {
        val w = this.size.width
        val c = w / 2
        val k = w * 0.12f
        val star = Path().apply {
            moveTo(c, 0f)
            quadraticTo(c + k, c - k, w, c)
            quadraticTo(c + k, c + k, c, w)
            quadraticTo(c - k, c + k, 0f, c)
            quadraticTo(c - k, c - k, c, 0f)
            close()
        }
        drawPath(star, color)
    }
}

/**
 * La historia del Wrap hacia abajo, a su ritmo (sin tiempos ni toques): se pasa deslizando hacia
 * arriba. «Saltar» arriba; en la última, «Seguir».
 */
@Composable
private fun VerticalStory(slides: List<StorySlide>, hint: String, onFinish: () -> Unit) {
    val pager = androidx.compose.foundation.pager.rememberPagerState { slides.size }
    Box(Modifier.fillMaxSize().background(Black)) {
        androidx.compose.foundation.pager.VerticalPager(pager, Modifier.fillMaxSize()) { i ->
            val video = slides[i].video
            if (slides[i].collection) {
                CollectionSlide(slides[i])
            } else if (slides[i].photos.size > 1) {
                MemoryPolaroidsSlide(slides[i], hint = hint.takeIf { i == 0 && slides.size > 1 })
            } else if (video != null) {
                // Un vídeo a pantalla completa, con sonido: suena el de la diapositiva que se ve.
                Box(Modifier.fillMaxSize()) {
                    es.rise.core.ui.VideoPlayer(video, active = pager.settledPage == i, modifier = Modifier.fillMaxSize(), loop = true, controls = false)
                    ColorSlide(slides[i], slides[i].background, 1f)
                }
            } else {
                ColorSlide(slides[i], slides[i].background, 1f, hint = hint.takeIf { i == 0 && slides.size > 1 })
            }
        }
        TextButton(
            onClick = onFinish,
            modifier = Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(8.dp),
        ) { Text(stringResource(R.string.action_skip), color = TextMuted) }
        if (pager.currentPage == slides.lastIndex) {
            AccentButton(
                stringResource(R.string.action_continue),
                onFinish,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().systemBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            )
        }
    }
}
