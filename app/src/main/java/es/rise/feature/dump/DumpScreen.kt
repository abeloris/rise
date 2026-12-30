package es.rise.feature.dump

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import es.rise.R
import es.rise.core.data.DumpShot
import es.rise.core.data.DumpSpec
import es.rise.core.data.DumpsRepository
import es.rise.core.data.PlanExports
import es.rise.core.data.PlansRepository
import es.rise.core.data.UserMessages
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.ConnectedChoice
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.ScreenHeader
import es.rise.core.designsystem.component.SectionTitle
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.ink
import es.rise.core.designsystem.theme.paper
import es.rise.core.model.Dates
import es.rise.core.model.Dump
import es.rise.core.model.DumpFormat
import es.rise.core.model.DumpLayout
import es.rise.core.model.DumpPeriod
import es.rise.core.model.DumpPhoto
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.dumpPhotos
import es.rise.core.model.memoryDay
import es.rise.core.ui.shareImages
import es.rise.navigation.riseViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

data class DumpUiState(
    val draft: Dump? = null,
    val isNew: Boolean = true,
    /** Los recuerdos del periodo, del más viejo al más nuevo. */
    val memories: List<PlanWithProgress> = emptyList(),
    val preview: List<android.graphics.Bitmap> = emptyList(),
    val busy: Boolean = false,
)

/** Colores de papel y tinta del corcho (vienen del tema, por eso los pasa la pantalla). */
data class DumpColors(val paper: Int, val ink: Int)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class DumpViewModel(
    dumpId: String?,
    private val plans: PlansRepository,
    private val dumps: DumpsRepository,
    private val exports: PlanExports,
    private val messages: UserMessages,
    private val file: (String) -> File,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val draft = MutableStateFlow<Dump?>(null)
    private val isNew = MutableStateFlow(dumpId == null)
    private val colors = MutableStateFlow<DumpColors?>(null)
    private val busy = MutableStateFlow(false)

    private val corcho = plans.plans
        .mapLatest { all -> all.filter { it.plan.status == PlanStatus.CONSEGUIDO && it.memoryDay != null }.sortedBy { it.plan.achievedAt } }

    private val inPeriod = combine(corcho, draft) { all, d -> if (d == null) emptyList() else all.filter { it.memoryDay!! in d.period } }

    private val preview = combine(draft, inPeriod, colors) { d, memories, c -> Triple(d, memories, c) }
        .debounce(120)
        .mapLatest { (d, memories, c) -> if (d == null || c == null) emptyList() else runCatching { exports.dumpPreview(spec(d, memories, c)) }.getOrDefault(emptyList()) }

    val uiState: StateFlow<DumpUiState> = combine(draft, isNew, inPeriod, preview, busy) { d, new, memories, pages, working ->
        DumpUiState(d, new, memories, pages, working)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DumpUiState())

    init {
        viewModelScope.launch {
            val saved = dumpId?.let { id -> dumps.dumps.first().firstOrNull { it.id == id } }
            if (saved != null) {
                draft.value = saved
            } else {
                isNew.value = true
                // El último mes con recuerdos (si no hay, este).
                val last = corcho.first().lastOrNull { !it.memoryDay!!.isAfter(today()) }?.memoryDay ?: today()
                choose(DumpPeriod.monthOf(last), Dump(year = last.year, month = last.monthValue))
            }
        }
    }

    fun setColors(value: DumpColors) { colors.value = value }

    /** Otro periodo: en uno nuevo, se marcan las portadas de todos sus recuerdos. */
    fun setPeriod(period: DumpPeriod) = viewModelScope.launch {
        val current = draft.value ?: return@launch
        choose(period, current)
    }

    private suspend fun choose(period: DumpPeriod, base: Dump) {
        val memories = corcho.first().filter { it.memoryDay!! in period }
        draft.value = base.copy(
            year = period.year,
            month = period.month,
            photos = memories.mapNotNull { m -> m.dumpPhotos.firstOrNull()?.let { DumpPhoto(m.plan.id, it) } },
        )
    }

    fun setFormat(format: DumpFormat) = draft.update { it?.copy(format = format) }

    fun setClean(clean: Boolean) = draft.update { it?.copy(clean = clean) }

    /** Pone o quita una foto; siempre en orden: por días y, dentro de cada recuerdo, como están. */
    fun toggle(planId: String, name: String) {
        val memories = uiState.value.memories
        draft.update { d ->
            d ?: return@update null
            val photo = DumpPhoto(planId, name)
            val chosen = if (photo in d.photos) d.photos - photo else d.photos + photo
            val order = memories.flatMap { m -> m.dumpPhotos.map { DumpPhoto(m.plan.id, it) } }
            d.copy(photos = chosen.sortedBy { order.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } })
        }
    }

    fun share(onReady: (List<File>) -> Unit) = run { spec -> onReady(exports.dumpForSharing(spec)) }

    fun saveToGallery(onSaved: (Int) -> Unit) = run { spec -> onSaved(exports.saveDumpToGallery(spec)) }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        draft.value?.let { dumps.delete(it.id) }
        onDone()
    }

    /** Compartir o guardar también deja el dump clavado en el corcho (o lo actualiza). */
    private fun run(action: suspend (DumpSpec) -> Unit) = viewModelScope.launch {
        val d = draft.value ?: return@launch
        val c = colors.value ?: return@launch
        if (d.photos.isEmpty()) return@launch messages.show(R.string.dump_nothing_chosen)
        busy.value = true
        try {
            dumps.save(d)
            isNew.value = false
            action(spec(d, uiState.value.memories, c))
        } catch (e: Exception) {
            messages.show(R.string.message_file_failed)
        } finally {
            busy.value = false
        }
    }

    private fun spec(d: Dump, memories: List<PlanWithProgress>, c: DumpColors): DumpSpec {
        val titles = memories.associate { it.plan.id to it.plan.title }
        val shots = d.photos.filter { it.planId in titles }
            .map { DumpShot(file(it.name), titles.getValue(it.planId)) }
            .filter { it.file.isFile }
            .let { if (d.format == DumpFormat.PUBLICACION) it.take(DumpLayout.MAX_CAROUSEL) else it }
        return DumpSpec(shots, d.format, d.clean, d.period.title(), c.paper, c.ink)
    }
}

@Composable
fun DumpRoute(
    dumpId: String?,
    onBack: () -> Unit,
    viewModel: DumpViewModel = riseViewModel { DumpViewModel(dumpId, it.plans, it.dumps, it.exports, it.messages, it.media::file) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val style = LocalPolaroidStyle.current
    val paper = style.paper.paper.toArgb()
    val ink = style.paper.ink.toArgb()
    LaunchedEffect(paper, ink) { viewModel.setColors(DumpColors(paper, ink)) }
    val context = LocalContext.current
    val resources = context.resources
    DumpScreen(
        state = state,
        onBack = onBack,
        onPeriod = viewModel::setPeriod,
        onFormat = viewModel::setFormat,
        onClean = viewModel::setClean,
        onToggle = viewModel::toggle,
        onShare = { viewModel.share { files -> if (files.isNotEmpty()) shareImages(context, files) } },
        onSave = {
            viewModel.saveToGallery { n ->
                android.widget.Toast.makeText(context, resources.getQuantityString(R.plurals.dump_saved, n, n), android.widget.Toast.LENGTH_SHORT).show()
            }
        },
        onDelete = { viewModel.delete(onBack) },
    )
}

@Composable
fun DumpScreen(
    state: DumpUiState,
    onBack: () -> Unit,
    onPeriod: (DumpPeriod) -> Unit,
    onFormat: (DumpFormat) -> Unit,
    onClean: (Boolean) -> Unit,
    onToggle: (planId: String, name: String) -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val draft = state.draft
    Column(Modifier.fillMaxSize().background(Black)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ScreenHeader(
                title = stringResource(R.string.dump_title),
                navigation = { RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack) },
            )
            if (draft == null) return@Column
            val period = draft.period
            // Mes o año, y cuál.
            ConnectedChoice(
                listOf(true, false), period.month != null,
                { stringResource(if (it) R.string.dump_month else R.string.dump_year) },
                { month ->
                    if (month != (period.month != null)) {
                        onPeriod(if (month) DumpPeriod(period.year, if (period.year == LocalDate.now().year) LocalDate.now().monthValue else 12) else DumpPeriod(period.year))
                    }
                },
                Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onPeriod(period.previous()) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.dump_previous))
                }
                Text(period.title(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                val canNext = !period.next().first.isAfter(LocalDate.now())
                IconButton(onClick = { onPeriod(period.next()) }, enabled = canNext) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.dump_next))
                }
            }

            if (state.memories.isEmpty()) {
                Text(
                    stringResource(R.string.dump_empty),
                    color = TextMuted,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(24.dp),
                )
                return@Column
            }

            // La vista previa: lo que va a salir, tal cual.
            val ratio = draft.format.width / draft.format.height.toFloat()
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().height(if (draft.format == DumpFormat.HISTORIA) 340.dp else 260.dp),
            ) {
                items(state.preview.size) { i ->
                    Image(
                        state.preview[i].asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().aspectRatio(ratio, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
            if (state.preview.isNotEmpty()) {
                Text(
                    pluralStringResource(R.plurals.dump_pages, state.preview.size, state.preview.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.padding(start = 20.dp, top = 8.dp),
                )
            }
            if (draft.format == DumpFormat.PUBLICACION && draft.photos.size > DumpLayout.MAX_CAROUSEL) {
                Text(stringResource(R.string.dump_too_many), style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.padding(start = 20.dp, top = 4.dp))
            }

            Spacer(Modifier.height(24.dp))
            SectionTitle(stringResource(R.string.dump_format), Modifier.padding(start = 24.dp, bottom = 8.dp))
            ConnectedChoice(
                DumpFormat.entries, draft.format,
                { stringResource(if (it == DumpFormat.HISTORIA) R.string.dump_story else R.string.dump_post) },
                onFormat,
                Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.dump_style), Modifier.padding(start = 24.dp, bottom = 8.dp))
            ConnectedChoice(
                listOf(true, false), draft.clean,
                { stringResource(if (it) R.string.dump_clean else R.string.dump_corcho) },
                onClean,
                Modifier.padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(24.dp))
            SectionTitle(stringResource(R.string.dump_photos), Modifier.padding(start = 24.dp, bottom = 8.dp))
            state.memories.forEach { memory ->
                val photos = memory.dumpPhotos
                if (photos.isEmpty()) return@forEach
                Text(
                    listOfNotNull(memory.plan.title, memory.memoryDay?.let { Dates.short(it) }).joinToString("  ·  "),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp),
                )
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(photos, key = { it }) { name ->
                        val chosen = DumpPhoto(memory.plan.id, name) in draft.photos
                        Box(
                            Modifier.size(84.dp).clip(RoundedCornerShape(12.dp))
                                .then(if (chosen) Modifier.border(3.dp, Accent, RoundedCornerShape(12.dp)) else Modifier)
                                .clickable { onToggle(memory.plan.id, name) },
                        ) {
                            MediaImage(name, Modifier.fillMaxSize().alpha(if (chosen) 1f else 0.4f))
                            if (chosen) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(Accent),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.Check, null, tint = Black, modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
            }
            if (!state.isNew) {
                TextButton(onClick = onDelete, modifier = Modifier.padding(start = 12.dp, top = 20.dp)) {
                    Text(stringResource(R.string.dump_delete), color = TextMuted)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        if (draft != null && state.memories.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TonalButton(stringResource(R.string.menu_save_gallery), onSave, Modifier.weight(1f), icon = Icons.Rounded.Download)
                AccentButton(stringResource(R.string.action_share), onShare, Modifier.weight(1f), icon = Icons.Rounded.Share, enabled = !state.busy && draft.photos.isNotEmpty())
            }
        }
    }
}
