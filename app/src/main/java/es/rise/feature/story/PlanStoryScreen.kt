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
import kotlinx.coroutines.flow.stateIn
import java.io.File
import java.time.LocalDate

sealed interface PlanStoryUiState {
    data object Loading : PlanStoryUiState

    data object NotFound : PlanStoryUiState

    data class Success(val item: PlanWithProgress) : PlanStoryUiState
}

class PlanStoryViewModel(planId: String, plans: PlansRepository) : ViewModel() {
    val uiState: StateFlow<PlanStoryUiState> = plans.plans
        .map { all -> all.firstOrNull { it.plan.id == planId }?.let(PlanStoryUiState::Success) ?: PlanStoryUiState.NotFound }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanStoryUiState.Loading)
}

@Composable
fun PlanStoryRoute(
    planId: String,
    startAt: String?,
    onClose: () -> Unit,
    onOpenPlan: () -> Unit,
    viewModel: PlanStoryViewModel = riseViewModel { PlanStoryViewModel(planId, it.plans) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    when (val current = state) {
        PlanStoryUiState.Loading -> Box(Modifier.fillMaxSize().background(Color.Black))
        PlanStoryUiState.NotFound -> {
            LaunchedEffect(Unit) { onClose() }
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
        is PlanStoryUiState.Success -> {
            val slides = planSlides(current.item)
            val start = startAt?.let { id -> slides.indexOfFirst { it.key == id } }?.takeIf { it >= 0 } ?: 0
            StoryViewer(
                slides, onFinish = onClose, onClose = onClose, startIndex = start, onMore = onOpenPlan,
                slideContent = { _, slide, alpha -> MemorySlide(slide, alpha) },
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

