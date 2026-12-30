package es.rise.feature.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import es.rise.core.data.DumpsRepository
import es.rise.core.data.PlansRepository
import es.rise.core.model.Dates
import es.rise.core.model.Dump
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.memoryDay
import es.rise.core.ui.tint
import es.rise.navigation.riseViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.io.File

/** Un dump visto como historia: sus fotos, una tras otra, con de qué recuerdo es cada una. */
class DumpStoryViewModel(dumpId: String, plans: PlansRepository, dumps: DumpsRepository) : ViewModel() {
    /** null mientras carga; el dump (o nada, si ya no existe) y los recuerdos. */
    val state: StateFlow<Pair<Dump?, Map<String, PlanWithProgress>>?> = combine(dumps.dumps, plans.plans) { list, all ->
        list.firstOrNull { it.id == dumpId } to all.associateBy { it.plan.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun DumpStoryRoute(
    dumpId: String,
    mediaDir: File,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    viewModel: DumpStoryViewModel = riseViewModel { DumpStoryViewModel(dumpId, it.plans, it.dumps) },
) {
    val current by viewModel.state.collectAsStateWithLifecycle()
    val (dump, plans) = current ?: return Box(Modifier.fillMaxSize().background(Color.Black))
    if (dump == null) {
        LaunchedEffect(Unit) { onClose() }
        return Box(Modifier.fillMaxSize().background(Color.Black))
    }
    val slides = dump.photos.mapNotNull { photo ->
        val item = plans[photo.planId] ?: return@mapNotNull null
        StorySlide(
            key = "${photo.planId}/${photo.name}",
            image = File(mediaDir, photo.name),
            title = item.plan.title,
            text = item.memoryDay?.let { Dates.short(it) }.orEmpty(),
            background = item.plan.category.tint,
            durationMs = 3_500,
        )
    }
    if (slides.isEmpty()) {
        LaunchedEffect(Unit) { onEdit() }
        return Box(Modifier.fillMaxSize().background(Color.Black))
    }
    StoryViewer(slides, onFinish = onClose, onClose = onClose, onMore = onEdit)
}
