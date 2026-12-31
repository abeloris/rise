package es.rise

import android.content.Intent
import android.os.Bundle
import androidx.core.content.IntentCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import es.rise.core.data.UserDataRepository
import es.rise.core.designsystem.theme.RiseTheme
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.feature.edit.PlanEditRoute
import es.rise.feature.home.HomeRoute
import es.rise.feature.home.HomeTab
import es.rise.feature.plan.PlanDetailRoute
import es.rise.feature.story.PlanStoryRoute
import es.rise.feature.wrap.WrapRoute
import es.rise.navigation.EditKey
import es.rise.navigation.HomeKey
import es.rise.navigation.Navigator
import es.rise.navigation.PlanKey
import es.rise.navigation.StoryKey
import es.rise.navigation.DumpKey
import es.rise.navigation.ShareKey
import es.rise.navigation.GiftKey
import es.rise.feature.gift.GiftRoute
import es.rise.feature.share.ShareRoute
import es.rise.navigation.DumpStoryKey
import es.rise.feature.dump.DumpRoute
import es.rise.feature.story.DumpStoryRoute
import es.rise.core.data.MediaFiles
import java.io.File
import es.rise.navigation.WrapKey
import es.rise.navigation.SettingsKey
import es.rise.feature.settings.SettingsRoute
import es.rise.core.designsystem.theme.IsDarkTheme
import es.rise.core.model.Settings
import androidx.activity.compose.LocalActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface MainUiState {
    data object Loading : MainUiState

    data class Ready(val wrapSeen: Boolean, val settings: Settings) : MainUiState
}

class MainViewModel(userData: UserDataRepository) : ViewModel() {
    // El Wrap solo importa al arrancar (si hay que enseñarlo la primera vez); los ajustes,
    // siempre: se espera a tenerlos para no pintar un tema y cambiar a otro.
    val uiState: StateFlow<MainUiState> = combine(userData.wrapSeen, userData.settings) { seen, settings ->
        MainUiState.Ready(seen, settings)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)
}

class MainActivity : ComponentActivity() {
    companion object {
        /** Extra para abrir una pestaña al arrancar (el widget abre el corcho). */
        const val EXTRA_OPEN = "es.rise.OPEN"
        const val OPEN_CORCHO = "corcho"

        /** Extra con el id de un plan para abrirlo al arrancar (el widget de un plan). */
        const val EXTRA_PLAN = "es.rise.PLAN"
    }

    private val viewModel: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel((application as RiseApp).container.userData) } }
    }

    // El enlace del regalo cuando Rise ya estaba abierta (p. ej. se tocó «Abrir» al instalarla).
    private val arrivingGift = kotlinx.coroutines.flow.MutableStateFlow<GiftKey?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        giftOf(intent)?.let { arrivingGift.value = it }
    }

    private fun giftOf(intent: android.content.Intent?): GiftKey? =
        intent?.data?.takeIf { it.scheme == "rise" && it.host == "regalo" }
            ?.let { GiftKey(it.getQueryParameter("u").orEmpty(), it.getQueryParameter("k").orEmpty()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val openCorcho = savedInstanceState == null && intent?.getStringExtra(EXTRA_OPEN) == OPEN_CORCHO
        val openPlan = intent?.getStringExtra(EXTRA_PLAN).takeIf { savedInstanceState == null }
        val shared = if (savedInstanceState == null) sharedUris(intent) else emptyList()
        val gift = giftOf(intent).takeIf { savedInstanceState == null }
        val wrap = (application as RiseApp).container.wrap
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val giftTexts by wrap.texts.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(Unit) { wrap.content() }
            val ready = state as? MainUiState.Ready ?: return@setContent
            RiseTheme(ready.settings) { androidx.compose.runtime.CompositionLocalProvider(es.rise.core.ui.LocalGiftTexts provides giftTexts) {
                // Fondo y color de texto para toda la app: sin esto, lo que no está dentro de
                // un Scaffold pinta el texto negro sobre el fondo oscuro.
                Surface(
                    Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    // Se decide una vez: marcar el Wrap como visto no debe rehacer la navegación.
                    val start = remember { ready.wrapSeen }
                    RiseNavHost(
                        showWrap = !start && !openCorcho && openPlan == null && shared.isEmpty() && gift == null,
                        shared = shared,
                        gift = gift,
                        startTab = if (openCorcho) HomeTab.CORCHO else HomeTab.EN_MARCHA,
                        openPlan = openPlan,
                        arrivingGift = arrivingGift,
                    )
                }
            } }
        }
    }
}

// Cortas (unos 150 ms): la pantalla nueva aparece casi al momento, con un desliz pequeño.
private val enterScreen = fadeIn(tween(120, easing = LinearOutSlowInEasing)) +
    slideInVertically(tween(150, easing = LinearOutSlowInEasing)) { it / 24 }
private val exitScreen = fadeOut(tween(100)) + slideOutVertically(tween(130)) { it / 24 }

@Composable
private fun RiseNavHost(
    showWrap: Boolean,
    startTab: HomeTab,
    openPlan: String?,
    shared: List<String> = emptyList(),
    gift: GiftKey? = null,
    arrivingGift: kotlinx.coroutines.flow.MutableStateFlow<GiftKey?>? = null,
) {
    // El Wrap va encima del inicio: al salir de él, se vuelve al inicio.
    val backStack = rememberNavBackStack(
        *when {
            gift != null -> arrayOf(HomeKey, gift)
            shared.isNotEmpty() -> arrayOf(HomeKey, ShareKey(shared))
            openPlan != null -> arrayOf(HomeKey, PlanKey(openPlan))
            showWrap -> arrayOf(HomeKey, WrapKey)
            else -> arrayOf(HomeKey)
        },
    )
    val navigator = remember(backStack) { Navigator(backStack) }
    // Un regalo que llega con Rise abierta: se quita lo de encima (p. ej. un Wrap vacío) y se baja.
    LaunchedEffect(arrivingGift) {
        arrivingGift?.collect { key ->
            if (key == null) return@collect
            while (backStack.size > 1) backStack.removeLastOrNull()
            backStack.add(key)
            arrivingGift.value = null
        }
    }
    // Barras del sistema: iconos claros sobre lo oscuro (tema oscuro, historias y Wrap) y oscuros en claro.
    val activity = LocalActivity.current as? ComponentActivity
    val darkBars = IsDarkTheme || backStack.lastOrNull() is StoryKey || backStack.lastOrNull() == WrapKey
    LaunchedEffect(activity, darkBars) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (darkBars) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val messages = (LocalContext.current.applicationContext as RiseApp).container.messages
    LaunchedEffect(messages, resources) {
        messages.messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }

    Box(Modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            onBack = { navigator.current?.let(navigator::back) },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            // Transiciones cortas y sin rebote: la pantalla nueva sube un poco y aparece.
            transitionSpec = { enterScreen togetherWith fadeOut(tween(60)) },
            popTransitionSpec = { fadeIn(tween(110)) togetherWith exitScreen },
            predictivePopTransitionSpec = { fadeIn(tween(110)) togetherWith exitScreen },
            entryProvider = entryProvider<NavKey> {
                entry<HomeKey> {
                    HomeRoute(
                        initialTab = startTab,
                        onOpenPlan = { navigator.navigate(PlanKey(it)) },
                        onNewPlan = { done -> navigator.navigate(EditKey(done = done)) },
                        onOpenStory = { navigator.navigate(StoryKey(it)) },
                        onOpenSettings = { navigator.navigate(SettingsKey) },
                        onOpenDump = { navigator.navigate(DumpStoryKey(it)) },
                        onEditDump = { navigator.navigate(DumpKey(it)) },
                    )
                }
                entry<DumpKey> { key -> DumpRoute(dumpId = key.id, onBack = { navigator.back(key) }) }
                entry<DumpStoryKey> { key ->
                    DumpStoryRoute(
                        dumpId = key.id,
                        mediaDir = File(LocalContext.current.filesDir, MediaFiles.DIR),
                        onClose = { navigator.back(key) },
                        onEdit = { navigator.replace(DumpKey(key.id)) },
                    )
                }
                entry<SettingsKey> { SettingsRoute(onBack = { navigator.back(SettingsKey) }, onReplayWrap = { navigator.navigate(WrapKey) }) }
                entry<WrapKey> { WrapRoute(onDone = navigator::leaveWrap) }
                entry<PlanKey> { key ->
                    PlanDetailRoute(
                        planId = key.id,
                        onBack = { navigator.back(key) },
                        onEdit = { navigator.navigate(EditKey(key.id)) },
                        onStory = { navigator.navigate(StoryKey(key.id, it)) },
                        onLike = { navigator.navigate(EditKey(like = key.id)) },
                    )
                }
                entry<EditKey> { key ->
                    PlanEditRoute(planId = key.id, startDone = key.done, likeId = key.like, shared = key.shared, onDone = { navigator.back(key) })
                }
                entry<GiftKey> { key ->
                    GiftRoute(url = key.url, key = key.key, onReady = { navigator.replace(WrapKey) }, onClose = { navigator.back(key) })
                }
                entry<ShareKey> { key ->
                    ShareRoute(
                        uris = key.uris,
                        onNew = { done -> navigator.replace(EditKey(done = done, shared = key.uris)) },
                        onAdded = { id -> navigator.replace(PlanKey(id)) },
                        onBack = { navigator.back(key) },
                    )
                }
                entry<StoryKey> { key ->
                    PlanStoryRoute(
                        planId = key.id,
                        startAt = key.startAt,
                        onClose = { navigator.back(key) },
                        // "⋯" lleva al plan: si se venía de él, se vuelve; si no, la historia se cambia por el plan.
                        onOpenPlan = {
                            if (backStack.getOrNull(backStack.lastIndex - 1) == PlanKey(key.id)) {
                                navigator.back(key)
                            } else {
                                navigator.replace(PlanKey(key.id))
                            }
                        },
                    )
                }
            },
        )
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp),
        ) { Snackbar(it, containerColor = Surface3, contentColor = TextPrimary) }
    }
}

/** Las fotos que llegan al compartir desde otra app (una o varias), como texto. */
private fun sharedUris(intent: Intent?): List<String> {
    intent ?: return emptyList()
    val uris = when (intent.action) {
        Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java))
        Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java).orEmpty()
        else -> emptyList()
    }
    return uris.map { it.toString() }
}
