package es.rise.feature.wrap

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.rise.R
import es.rise.core.data.Decision
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.Cream
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.designsystem.theme.WrapPalette
import es.rise.core.model.Category
import es.rise.core.model.WrapContent
import es.rise.core.model.WrapParser
import es.rise.core.model.WrapProposal
import es.rise.core.ui.confirmHaptic
import es.rise.core.ui.label
import es.rise.core.ui.whenText
import es.rise.feature.story.ColorSlide
import es.rise.feature.story.Entrance
import es.rise.feature.story.Pop
import es.rise.feature.story.StorySlide
import es.rise.feature.story.StoryViewer
import es.rise.feature.story.stripes
import es.rise.navigation.riseViewModel

private const val ASSETS = "wrap"

fun WrapContent.toSlides(): List<StorySlide> = diapositivas.mapIndexed { i, s ->
    StorySlide(
        key = "wrap-$i",
        image = s.foto?.let { "file:///android_asset/$ASSETS/$it" },
        video = s.video?.let { "asset:///$ASSETS/$it".toUri() },
        title = s.texto,
        text = s.detalle,
        background = WrapParser.parseColor(s.color)?.let { Color(it) },
        durationMs = ((s.segundos ?: 5.0) * 1000).toLong().coerceIn(1_500, 30_000),
    )
}

/** Sin color en el JSON, cada diapositiva toma el siguiente de la paleta. */
private fun slideColor(index: Int, slide: StorySlide): Color = slide.background ?: WrapPalette[index % WrapPalette.size]

private fun Category.wrapColor(): Color = when (this) {
    Category.AVENTURAS -> WrapPalette[1]
    Category.YO -> WrapPalette[2]
    Category.PROYECTOS -> WrapPalette[3]
}

@Composable
fun WrapRoute(onDone: () -> Unit, viewModel: WrapViewModel = riseViewModel { WrapViewModel(it.wrap, it.userData) }) {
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
    WrapScreen(state, viewModel::storyFinished, viewModel::decide, leave)
}

@Composable
fun WrapScreen(
    state: WrapUiState,
    onStoryFinished: () -> Unit,
    onDecide: (Decision) -> Unit,
    onLeave: () -> Unit,
) {
    when (state) {
        WrapUiState.Loading -> Box(Modifier.fillMaxSize().background(Black))
        WrapUiState.Empty, WrapUiState.Done -> {
            LaunchedEffect(Unit) { onLeave() }
            Box(Modifier.fillMaxSize().background(Black))
        }
        is WrapUiState.Story -> {
            val slides = remember(state.content) { state.content.toSlides() }
            val hint = stringResource(R.string.wrap_tap_hint)
            StoryViewer(
                slides = slides,
                onFinish = onStoryFinished,
                onClose = onStoryFinished,
                slideContent = { i, slide, alpha ->
                    ColorSlide(slide, slideColor(i, slide), alpha, hint = hint.takeIf { i == 0 })
                },
            )
        }
        is WrapUiState.Proposals -> Proposals(state, onDecide, onLeave)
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
                if (proposal == null) AllSet() else ProposalCard(proposal, tilt = if (i % 2 == 0) -2.5f else 2f)
            }
        }

        Text(
            state.last?.let { stringResource(it.message) }.orEmpty(),
            style = MaterialTheme.typography.titleSmall,
            color = TextMuted,
            modifier = Modifier.padding(bottom = 12.dp).heightIn(min = 22.dp),
        )
        if (state.current != null) {
            AccentButton(stringResource(R.string.action_me_apunto), { onDecide(Decision.ME_APUNTO) }, Modifier.fillMaxWidth(), enabled = !state.busy)
            Spacer(Modifier.height(10.dp))
            TonalButton(stringResource(R.string.tab_algun_dia), { onDecide(Decision.ALGUN_DIA) }, Modifier.fillMaxWidth(), enabled = !state.busy)
            TextButton(onClick = { onDecide(Decision.QUITAR) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.action_remove), color = TextMuted)
            }
        } else {
            AccentButton(stringResource(R.string.action_start), onDone, Modifier.fillMaxWidth())
            Spacer(Modifier.height(62.dp))
        }
    }
}

/** La propuesta como una tarjeta de color ladeada, con letra crema: el texto siempre se lee. */
@Composable
private fun ProposalCard(proposal: WrapProposal, tilt: Float) {
    val category = proposal.category()
    val color by animateColorAsState(category.wrapColor(), label = "card")
    val shape = RoundedCornerShape(32.dp)
    Pop(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().rotate(tilt).shadow(16.dp, shape).clip(shape).stripes(color)
                .padding(horizontal = 28.dp, vertical = 32.dp),
        ) {
            Text(stringResource(category.label).uppercase(), style = MaterialTheme.typography.labelSmall, color = Cream.copy(alpha = 0.8f))
            Spacer(Modifier.height(14.dp))
            Entrance(0) { Text(proposal.titulo, style = MaterialTheme.typography.headlineLarge, color = Cream) }
            if (proposal.motivo.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Entrance(1) { Text(proposal.motivo, style = MaterialTheme.typography.bodyLarge, color = Cream.copy(alpha = 0.85f)) }
            }
            val (kind, day) = proposal.whenKindAndDay()
            val meta = listOfNotNull(proposal.conQuien.trim().takeIf { it.isNotEmpty() }, whenText(kind, day))
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Entrance(2) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        meta.forEach {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelLarge,
                                color = Cream,
                                modifier = Modifier.background(Color.Black.copy(alpha = 0.22f), CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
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
        Pop { Box(Modifier.size(96.dp).background(WrapPalette[0], CircleShape)) }
        Spacer(Modifier.height(28.dp))
        Entrance(1) { Text(stringResource(R.string.wrap_done_title), style = MaterialTheme.typography.headlineLarge, color = TextPrimary) }
        Spacer(Modifier.height(10.dp))
        Entrance(2) { Text(stringResource(R.string.wrap_done_text), style = MaterialTheme.typography.bodyLarge, color = TextMuted) }
    }
}

private val DecisionResult.message: Int
    get() = when (this) {
        DecisionResult.EN_MARCHA -> R.string.tab_en_marcha
        DecisionResult.LLENO -> R.string.message_full_saved
        DecisionResult.ALGUN_DIA -> R.string.wrap_result_someday
        DecisionResult.QUITADO -> R.string.wrap_result_removed
    }
