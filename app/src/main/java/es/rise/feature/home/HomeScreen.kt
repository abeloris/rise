package es.rise.feature.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.rememberLazyListState
import es.rise.core.ui.LocalTourTargets
import es.rise.core.ui.TourOverlay
import es.rise.core.ui.TourStep
import es.rise.core.ui.TourTargets
import es.rise.core.ui.tourTarget
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.rise.BuildConfig
import es.rise.R
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.ScreenHeader
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.OnAccent
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.Plan
import es.rise.core.model.PlanWithProgress
import es.rise.core.ui.confirmHaptic
import es.rise.feature.plan.AchievedSheet
import es.rise.feature.plan.ProgressSheet
import es.rise.navigation.riseViewModel
import java.time.LocalDate

enum class HomeTab(@param:StringRes val title: Int, val icon: ImageVector) {
    EN_MARCHA(R.string.tab_planes, Icons.Rounded.Bolt),
    ALGUN_DIA(R.string.tab_algun_dia, Icons.Rounded.AutoAwesome),
    CORCHO(R.string.tab_corcho, Icons.Rounded.PushPin),
}

/** Lo que se puede hacer desde el inicio. */
class HomeActions(
    val openPlan: (String) -> Unit,
    /** [done]: un plan ya hecho, directo al corcho. */
    val newPlan: (done: Boolean) -> Unit,
    val openStory: (String) -> Unit,
    val openSettings: () -> Unit,
    /** Deja piezas del corcho donde se han soltado (id → x, y); [raised] queda encima. */
    val placeOnBoard: (positions: Map<String, Pair<Float, Float>>, raised: String?) -> Unit = { _, _ -> },
    val clearBoard: () -> Unit = {},
    val removeSticker: (es.rise.core.model.Category) -> Unit = {},
    val setBoard: (Boolean) -> Unit = {},
    /** Ver un dump (como historia) y abrirlo para cambiarlo o sacarlo (null: uno nuevo). */
    val openDump: (String) -> Unit = {},
    val editDump: (String?) -> Unit = {},
    val start: (Plan) -> Unit,
    val park: (Plan) -> Unit,
    val achieve: (Plan) -> Unit,
    val addMemories: (planId: String, List<Uri>) -> Unit,
    val saveNote: (Plan, String) -> Unit,
    val addProgress: (planId: String, epochDay: Long, note: String, Uri?) -> Unit,
    /** Apunta los pasos de un plan, uno por línea (vacío: los quita). */
    val setSteps: (Plan, String) -> Unit = { _, _ -> },
    /** Deshace "Conseguido" (por si se pulsó sin querer). */
    val unachieve: (Plan) -> Unit = {},
    /** El paso está hecho: queda como avance y se pide el siguiente. */
    val completeStep: (Plan) -> Unit = {},
    /** Ya se ha visto la explicación del principio. */
    val introDone: () -> Unit = {},
)

@Composable
fun HomeRoute(
    initialTab: HomeTab = HomeTab.EN_MARCHA,
    onOpenPlan: (String) -> Unit,
    onNewPlan: (done: Boolean) -> Unit,
    onOpenStory: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDump: (String) -> Unit = {},
    onEditDump: (String?) -> Unit = {},
    viewModel: HomeViewModel = riseViewModel { HomeViewModel(it.plans, it.messages, settings = it.userData.settings, dumps = it.dumps.dumps, userData = it.userData, stickers = it.stickers) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state,
        initialTab = initialTab,
        actions = HomeActions(
            openPlan = onOpenPlan,
            newPlan = onNewPlan,
            openStory = onOpenStory,
            openSettings = onOpenSettings,
            placeOnBoard = { positions, raised -> viewModel.placeOnBoard(positions, raised) },
            clearBoard = { viewModel.clearBoard() },
            removeSticker = { viewModel.removeSticker(it) },
            setBoard = { viewModel.setBoard(it) },
            introDone = { viewModel.introDone() },
            openDump = onOpenDump,
            editDump = onEditDump,
            start = { viewModel.start(it) },
            park = { viewModel.park(it) },
            achieve = { viewModel.achieve(it) },
            addMemories = { id, uris -> viewModel.addMemories(id, uris) },
            saveNote = { plan, note -> viewModel.saveNote(plan, note) },
            addProgress = { id, day, note, uri -> viewModel.addProgress(id, day, note, uri) },
            setSteps = { plan, text -> viewModel.setSteps(plan, text) },
            unachieve = { viewModel.unachieve(it) },
            completeStep = { viewModel.completeStep(it) },
        ),
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    initialTab: HomeTab = HomeTab.EN_MARCHA,
) {
    var tab by rememberSaveable { mutableStateOf(if (initialTab == HomeTab.ALGUN_DIA) HomeTab.EN_MARCHA else initialTab) }
    // Al entrar, la pestaña que tiene algo (una sola vez: luego, la que se toque).
    var tabDecided by rememberSaveable { mutableStateOf(initialTab != HomeTab.EN_MARCHA) }
    if (!tabDecided && state is HomeUiState.Success) {
        LaunchedEffect(Unit) {
            tab = state.startTab()
            tabDecided = true
        }
    }
    val view = LocalView.current
    var achievedId by rememberSaveable { mutableStateOf<String?>(null) }
    var progressId by rememberSaveable { mutableStateOf<String?>(null) }
    var stepId by rememberSaveable { mutableStateOf<String?>(null) }
    val tourTargets = remember { TourTargets() }
    val listState = rememberLazyListState()

    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
    Box(modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Black,
        bottomBar = { HomeNavigationBar(tab) { tab = it; tabDecided = true } },
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            // En el corcho, el mismo botón guarda algo que ya se ha hecho.
            val done = tab == HomeTab.CORCHO
            MediumFloatingActionButton(
                onClick = { actions.newPlan(done) },
                containerColor = Accent,
                contentColor = OnAccent,
                modifier = Modifier.offset(y = 12.dp).tourTarget("fab"),
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = stringResource(if (done) R.string.action_new_done else R.string.action_new_plan),
                    modifier = Modifier.size(30.dp),
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            if (state !is HomeUiState.Success) {
                ContainedLoadingIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(110)) togetherWith fadeOut(tween(60)) },
                label = "tab",
            ) { current ->
                // Solo el título: la pestaña ya dice dónde estás. Un único botón arriba (el corcho añade "Mover").
                val headerWith: @Composable (extra: @Composable () -> Unit) -> Unit = { extra ->
                    ScreenHeader(
                        title = stringResource(current.title),
                        actions = {
                            extra()
                            RoundIconButton(Icons.Rounded.Settings, stringResource(R.string.settings_title), actions.openSettings, Modifier.tourTarget("settings-$current"))
                        },
                    )
                }
                val header: @Composable () -> Unit = { headerWith {} }
                when (current) {
                    HomeTab.EN_MARCHA, HomeTab.ALGUN_DIA -> EnMarchaTab(
                        plans = state.enMarcha,
                        ideas = state.algunDia.map { it.plan },
                        header = header,
                        listState = listState,
                        onOpen = actions.openPlan,
                        onAchieve = { plan ->
                            view.confirmHaptic()
                            actions.achieve(plan)
                            achievedId = plan.id
                        },
                        onProgress = { progressId = it.id },
                        onNewPlan = { actions.newPlan(false) },
                        onSetStep = { stepId = it.id },
                        onCompleteStep = { plan ->
                            view.confirmHaptic()
                            actions.completeStep(plan)
                        },
                        // Empezar no pide nada: el plan sube a En marcha y ya. Lo demás, si se quiere, después.
                        onStart = { plan ->
                            view.confirmHaptic()
                            actions.start(plan)
                        },
                    )
                    HomeTab.CORCHO -> CorchoTab(
                        plans = state.corcho,
                        dumps = state.dumps,
                        stickers = state.stickers,
                        board = false,
                        onBoardChange = actions.setBoard,
                        onRemoveSticker = actions.removeSticker,
                        onOpenDump = actions.openDump,
                        onEditDump = actions.editDump,
                        onNewDump = { actions.editDump(null) },
                        header = headerWith,
                        onPlace = actions.placeOnBoard,
                        onClearBoard = actions.clearBoard,
                        onOpenStory = actions.openStory,
                        onOpenPlan = actions.openPlan,
                    )
                }
            }
        }
    }

    // La primera vez (y desde Ajustes → «Cómo va Rise»), qué es Rise y cómo va, sobre la app de verdad.
    if (state is HomeUiState.Success && state.intro) {
        val steps = remember(state.enMarcha.isEmpty(), state.algunDia.isEmpty(), state.corcho.isEmpty()) {
            tourSteps(
                state,
                showTab = { tab = it; tabDecided = true },
                scrollTo = { listState.scrollToItem(it) },
            )
        }
        TourOverlay(
            steps,
            tourTargets,
            onDone = {
                tab = HomeTab.EN_MARCHA
                actions.introDone()
            },
        )
    }
    }
    }

    if (state is HomeUiState.Success) {
        val all = state.enMarcha + state.algunDia + state.corcho
        fun find(id: String?): PlanWithProgress? = id?.let { all.firstOrNull { p -> p.plan.id == it } }
        find(achievedId)?.let { item ->
            AchievedSheet(
                item,
                { actions.addMemories(item.plan.id, it) },
                { actions.saveNote(item.plan, it) },
                onUndo = { actions.unachieve(item.plan) },
            ) { achievedId = null }
        }
        find(stepId)?.let { item ->
            StepSheet(item.plan.nextStep, { actions.setSteps(item.plan, it) }) { stepId = null }
        }
        find(progressId)?.let { item ->
            ProgressSheet({ day, note, uri -> actions.addProgress(item.plan.id, day, note, uri) }, { progressId = null })
        }
    }
}

/**
 * La explicación del principio, paso a paso por lo que hay de verdad: las ideas (con sus fotos y
 * enlaces para prepararlas), En marcha, el +, los recuerdos (con sus fotos de recuerdo, que son
 * otras), su corcho, los dumps y los personajes. Lo que no tenga nada se salta.
 */
private fun tourSteps(state: HomeUiState.Success, showTab: (HomeTab) -> Unit, scrollTo: suspend (Int) -> Unit): List<TourStep> {
    val planes: suspend () -> Unit = { showTab(HomeTab.EN_MARCHA); scrollTo(0) }
    // En la lista: cabecera, «En marcha», sus planes (o la frase de vacío) y «Algún día».
    val ideasAt = 2 + maxOf(1, state.enMarcha.size)
    val ideas: suspend () -> Unit = { showTab(HomeTab.EN_MARCHA); scrollTo(ideasAt) }
    val recuerdos: suspend () -> Unit = { showTab(HomeTab.CORCHO) }
    return buildList {
        add(TourStep(null, R.string.tour_welcome_title, R.string.tour_welcome_text, planes))
        if (state.algunDia.isNotEmpty()) {
            add(TourStep("later", R.string.tour_ideas_title, R.string.tour_ideas_text, ideas))
            add(TourStep("idea-first", R.string.tour_idea_photos_title, R.string.tour_idea_photos_text, ideas))
            add(TourStep("idea-start", R.string.tour_start_title, R.string.tour_start_text, ideas))
        } else {
            add(TourStep("tab-${HomeTab.EN_MARCHA}", R.string.tour_ideas_title, R.string.tour_idea_photos_text, planes))
        }
        add(TourStep(if (state.enMarcha.isNotEmpty()) "now-first" else "now", R.string.tour_now_title, R.string.tour_now_text, planes))
        add(TourStep("fab", R.string.tour_new_title, R.string.tour_new_text, planes))
        add(TourStep("tab-${HomeTab.CORCHO}", R.string.tour_memories_title, R.string.tour_memories_text, recuerdos))
        val memory = if (state.corcho.isNotEmpty()) "memory-first" else null
        add(TourStep(memory, R.string.tour_memory_photos_title, R.string.tour_memory_photos_text, recuerdos))
        if (memory != null) add(TourStep(memory, R.string.tour_cork_title, R.string.tour_cork_text, recuerdos))
        add(TourStep("dumps", R.string.tour_dumps_title, R.string.tour_dumps_text, recuerdos))
        add(TourStep("settings-${HomeTab.CORCHO}", R.string.tour_badges_title, R.string.tour_badges_text, recuerdos))
    }
}

@Composable
private fun HomeNavigationBar(selected: HomeTab, onSelect: (HomeTab) -> Unit) {
    ShortNavigationBar(containerColor = Black) {
        listOf(HomeTab.EN_MARCHA, HomeTab.CORCHO).forEach { item ->
            ShortNavigationBarItem(
                selected = selected == item,
                onClick = { onSelect(item) },
                modifier = Modifier.tourTarget("tab-$item"),
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(stringResource(item.title)) },
                colors = ShortNavigationBarItemDefaults.colors(
                    selectedIconColor = TextPrimary,
                    selectedTextColorTopIconPosition = TextPrimary,
                    selectedIndicatorColor = Surface3,
                    unselectedIconColor = TextFaint,
                    unselectedTextColor = TextFaint,
                ),
            )
        }
    }
}
