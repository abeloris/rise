package es.rise.feature.story

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.model.Plan
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import es.rise.R
import es.rise.core.data.MediaFiles
import es.rise.core.data.PlansRepository
import es.rise.core.model.Dates
import es.rise.core.model.MediaType
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.ui.label
import es.rise.core.ui.tint
import es.rise.core.ui.withText
import es.rise.navigation.riseViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import es.rise.core.model.MemoryPage
import es.rise.core.model.MemoryPages
import es.rise.core.model.StickerLevels
import es.rise.core.data.StickerSource
import es.rise.BuildConfig
import kotlinx.coroutines.flow.stateIn
import java.io.File
import java.time.LocalDate

sealed interface PlanStoryUiState {
    data object Loading : PlanStoryUiState

    data object NotFound : PlanStoryUiState

    data class Success(val item: PlanWithProgress, val page: MemoryPage, val stickers: List<StickerChoice> = emptyList()) : PlanStoryUiState
}

/** Una pegatina que se puede poner: el dibujo del nivel al que se ha llegado. [aspect]: alto / ancho. */
data class StickerChoice(val file: String, val name: String, val aspect: Float, val level: Int = 1)

@OptIn(ExperimentalCoroutinesApi::class)
class PlanStoryViewModel(
    private val planId: String,
    private val plans: PlansRepository,
    private val media: MediaFiles? = null,
    private val stickerSource: StickerSource? = null,
) : ViewModel() {
    // Lo que tarda (medir fotos nuevas, dibujar las pegatinas) va aparte: la página sale en seguida.
    private val stickerChoices = MutableStateFlow<List<StickerChoice>>(emptyList())
    private val stickerAspects = MutableStateFlow<Map<String, Float>>(emptyMap())

    private val item = plans.plans.map { all -> all.firstOrNull { it.plan.id == planId } }

    private val page = item.mapLatest { item -> item?.let { it to pageOf(it) } }

    val uiState: StateFlow<PlanStoryUiState> = combine(page, stickerChoices, stickerAspects) { current, choices, sizes ->
        val (item, page) = current ?: return@combine PlanStoryUiState.NotFound
        // Las pegatinas ya puestas, con la proporción de su dibujo recortado (cuando se sabe).
        val fixed = if (sizes.isEmpty()) page else page.copy(
            items = page.items.map { it.sticker?.let { file -> sizes[file] }?.let { a -> it.copy(aspect = a) } ?: it },
        )
        PlanStoryUiState.Success(item, fixed, choices)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanStoryUiState.Loading)

    init {
        viewModelScope.launch {
            val all = plans.plans.first()
            val choices = stickersFor(all)
            stickerChoices.value = choices
            val images = stickerSource as? es.rise.core.data.StickerImages ?: return@launch
            val placed = MemoryPages.parse(all.firstOrNull { it.plan.id == planId }?.plan?.page)?.items.orEmpty().mapNotNull { it.sticker }
            stickerAspects.value = choices.associate { it.file to it.aspect } +
                (placed.distinct() - choices.map { it.file }.toSet()).mapNotNull { f -> images.contentAspect(f)?.let { f to it } }
        }
    }

    /** Solo se miden las fotos que no están ya colocadas (las colocadas guardan su proporción), a la vez. */
    private suspend fun pageOf(item: PlanWithProgress): MemoryPage {
        val saved = MemoryPages.parse(item.plan.page)
        val placed = saved?.items.orEmpty().mapNotNull { it.photo }.toSet()
        val names = memoryPhotos(item)
        val measured = coroutineScope {
            names.filter { it !in placed }.map { name -> async { name to (media?.aspect(name) ?: 1.25f) } }.awaitAll().toMap()
        }
        val photos = names.map { it to (measured[it] ?: 1.25f) }
        return MemoryPages.resolve(saved, photos, item.plan.memoryNote)
    }

    /**
     * Los personajes desbloqueados, cada uno en su nivel (los planes hechos de su categoría; los
     * recuerdos regalados cuentan). En la de pruebas, todos, aunque no se hayan desbloqueado.
     */
    private suspend fun stickersFor(all: List<PlanWithProgress>): List<StickerChoice> {
        val source = stickerSource ?: return emptyList()
        val done = all.filter { it.plan.status == PlanStatus.CONSEGUIDO }.groupingBy { it.plan.category }.eachCount()
        // Cada personaje en todos los niveles ya conseguidos (con todo, las 12).
        return source.characters().flatMap { c ->
            val level = StickerLevels.level(done[c.category()] ?: 0).let { if (it == 0 && BuildConfig.PRUEBAS) 1 else it }
            (1..level).mapNotNull { l ->
                val file = c.file(l) ?: return@mapNotNull null
                val aspect = (source as? es.rise.core.data.StickerImages)?.contentAspect(file) ?: (1f / (source.aspect(file) ?: 0.8f))
                StickerChoice(file, c.nombre, aspect, l)
            }.distinctBy { it.file }
        }
    }

    private fun current(): Plan? = (uiState.value as? PlanStoryUiState.Success)?.item?.plan

    fun savePage(page: MemoryPage) {
        viewModelScope.launch { plans.setPage(planId, MemoryPages.write(page)) }
    }

    fun resetPage() {
        viewModelScope.launch { plans.setPage(planId, null) }
    }

    fun addPhotos(uris: List<Uri>) {
        viewModelScope.launch { plans.addMemories(planId, uris) }
    }

    fun saveNote(note: String) {
        val plan = current() ?: return
        viewModelScope.launch { plans.save(plan.copy(memoryNote = note)) }
    }
}

@Composable
fun PlanStoryRoute(
    planId: String,
    startAt: String?,
    onClose: () -> Unit,
    onOpenPlan: () -> Unit,
    viewModel: PlanStoryViewModel = riseViewModel { PlanStoryViewModel(planId, it.plans, it.media, it.stickers) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    when (val current = state) {
        PlanStoryUiState.Loading -> Box(Modifier.fillMaxSize().background(Color.Black))
        PlanStoryUiState.NotFound -> {
            LaunchedEffect(Unit) { onClose() }
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
        is PlanStoryUiState.Success -> {
            MemoryWall(
                current.item,
                current.page,
                current.stickers,
                PageActions(viewModel::savePage, viewModel::resetPage, viewModel::addPhotos, viewModel::saveNote),
                onClose = onClose,
                onMore = onOpenPlan,
            )
        }
    }
}

/**
 * La historia de un plan: sus fotos, en orden (las de los avances y luego las del recuerdo),
 * enteras y con un pie pequeño. La primera lleva el título y el día; cada avance, su nota; la
 * última, "lo mejor fue". Sin fotos, una sola diapositiva con el título.
 */
@Composable
fun planSlides(item: PlanWithProgress): List<StorySlide> {
    val plan = item.plan
    val mediaDir = File(LocalContext.current.filesDir, MediaFiles.DIR)
    val tint = plan.category.tint
    val day = plan.achievedAt?.let { Dates.short(Dates.dateOf(it)) }
    val slides = mutableListOf<StorySlide>()
    item.progress.filter { it.media != null }.forEach { p ->
        val file = File(mediaDir, p.media!!)
        slides += StorySlide(
            key = p.id,
            image = file.takeIf { p.mediaType == MediaType.FOTO },
            video = file.takeIf { p.mediaType == MediaType.VIDEO }?.let(Uri::fromFile),
            title = "",
            text = listOf(Dates.short(LocalDate.ofEpochDay(p.epochDay)), p.note).filter { it.isNotBlank() }.joinToString("  ·  "),
            background = tint,
            durationMs = 4_000,
        )
    }
    if (plan.status == PlanStatus.CONSEGUIDO) {
        val photos = (item.memories.map { it.value } + listOfNotNull(plan.photo, item.cover)).distinct()
        photos.forEach { name ->
            slides += StorySlide(key = name, image = File(mediaDir, name), background = tint, durationMs = 4_000)
        }
    }
    if (slides.isEmpty()) {
        return listOf(
            StorySlide(
                key = "intro",
                title = plan.title,
                text = listOfNotNull(day, withText(plan), plan.memoryNote.ifBlank { null }).joinToString("  ·  "),
                background = tint,
                durationMs = 5_000,
            ),
        )
    }
    // El título y el día en la primera; "lo mejor fue" en la última.
    slides[0] = slides[0].copy(
        title = plan.title,
        text = listOfNotNull(day ?: slides[0].text.ifBlank { null }, withText(plan)).joinToString("  ·  "),
    )
    if (plan.memoryNote.isNotBlank()) {
        val last = slides.lastIndex
        slides[last] = slides[last].copy(text = listOf(slides[last].text, plan.memoryNote).filter { it.isNotBlank() }.joinToString("\n"))
    }
    return slides
}

