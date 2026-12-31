package es.rise.feature.plan

import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.foundation.layout.width
import es.rise.core.model.GalleryDates
import es.rise.core.ui.tint
import es.rise.core.ui.whenText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.rise.R
import es.rise.feature.plan.MAX_MEMORY_PHOTOS
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.PhotoLibrary
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.designsystem.component.InfoRow
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.ScreenHeader
import es.rise.core.designsystem.component.SectionTitle
import es.rise.core.designsystem.component.ShapeBadge
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.component.rememberMediaFile
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Dates
import es.rise.core.model.MediaType
import es.rise.core.model.Plan
import es.rise.core.model.PlanKind
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.steps
import es.rise.core.model.PlanResource
import es.rise.core.model.Progress
import es.rise.core.model.ResourceKind
import es.rise.core.ui.AddResourceButtons
import es.rise.core.ui.LinkDialog
import es.rise.core.ui.LinkRow
import es.rise.core.ui.PhotoThumb
import es.rise.core.ui.PhotoViewer
import es.rise.core.ui.openLink
import es.rise.core.ui.rememberAddToCalendar
import es.rise.core.ui.brush
import es.rise.core.ui.confirmHaptic
import es.rise.core.ui.label
import es.rise.core.ui.shareImages
import es.rise.core.ui.rememberPhotoPicker
import es.rise.core.data.ExportStyle
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.ink
import es.rise.core.designsystem.theme.paper
import es.rise.core.model.DateStyle
import es.rise.core.ui.whenText
import es.rise.core.ui.withText
import es.rise.navigation.riseViewModel
import java.time.LocalDate

class PlanDetailActions(
    val back: () -> Unit,
    /** Un plan nuevo con la categoría y la gente de este (en el menú de los ya hechos, sin insistir). */
    val like: () -> Unit = {},
    val edit: () -> Unit,
    /** null: la historia desde el principio; si no, desde ese avance. */
    val story: (progressId: String?) -> Unit,
    val start: (Plan) -> Unit,
    val park: (Plan) -> Unit,
    val achieve: (Plan) -> Unit,
    val unachieve: (Plan) -> Unit,
    val addMemories: (List<Uri>) -> Unit,
    /** La foto de la polaroid (null: la primera del recuerdo). */
    val setCover: (String?) -> Unit,
    val saveNote: (String) -> Unit,
    val delete: (Plan) -> Unit,
    val addProgress: (epochDay: Long, note: String, Uri?) -> Unit,
    val deleteProgress: (Progress) -> Unit,
    val addPhotos: (List<Uri>) -> Unit,
    val addLink: (url: String, label: String) -> Unit,
    val deleteResource: (PlanResource) -> Unit,
    val savePin: (Plan) -> Unit = {},
    /** Tarjeta de invitación: [meta] va en la imagen y [text] en el mensaje. */
    /** Invitar o compartir: las fotos elegidas, con la fecha impresa si no es null. */
    val share: (photos: List<String>, date: String?, polaroid: Boolean, style: ExportStyle) -> Unit = { _, _, _, _ -> },
    val saveToGallery: (polaroids: Boolean, style: ExportStyle) -> Unit = { _, _ -> },
)

@Composable
fun PlanDetailRoute(
    planId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onStory: (progressId: String?) -> Unit,
    /** "Apuntar otro parecido": un plan nuevo con su categoría y su gente. */
    onLike: () -> Unit = {},
    viewModel: PlanDetailViewModel = riseViewModel { PlanDetailViewModel(planId, it.plans, it.messages, it.exports) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.shares.collect { shareImages(context, it.files) } }
    PlanDetailScreen(
        state,
        PlanDetailActions(
            back = onBack,
            like = onLike,
            edit = onEdit,
            story = onStory,
            start = { viewModel.start(it) },
            park = { viewModel.park(it) },
            achieve = { viewModel.achieve(it) },
            unachieve = { viewModel.unachieve(it) },
            addMemories = { viewModel.addMemories(it) },
            setCover = { viewModel.setCover(it) },
            saveNote = { viewModel.saveNote(it) },
            delete = { viewModel.delete(it) },
            addProgress = { day, note, uri -> viewModel.addProgress(day, note, uri) },
            deleteProgress = { viewModel.deleteProgress(it) },
            addPhotos = { viewModel.addPhotos(it) },
            addLink = { url, label -> viewModel.addLink(url, label) },
            deleteResource = { viewModel.deleteResource(it) },
            savePin = { viewModel.savePin(it) },
            share = { photos, date, polaroid, style -> viewModel.share(photos, date, polaroid, style) },
            saveToGallery = { polaroids, style -> viewModel.saveToGallery(polaroids, style) },
        ),
    )
}

@Composable
fun PlanDetailScreen(state: PlanDetailUiState, actions: PlanDetailActions, modifier: Modifier = Modifier) {
    when (state) {
        PlanDetailUiState.Loading -> Box(modifier.fillMaxSize().background(Black)) {
            ContainedLoadingIndicator(Modifier.align(Alignment.Center))
        }
        PlanDetailUiState.NotFound -> {
            LaunchedEffect(Unit) { actions.back() }
            Box(modifier.fillMaxSize().background(Black))
        }
        is PlanDetailUiState.Success -> PlanDetail(state.item, state.enMarcha, actions, modifier)
    }
}

@Composable
private fun PlanDetail(item: PlanWithProgress, enMarcha: List<Plan>, actions: PlanDetailActions, modifier: Modifier) {
    val plan = item.plan
    val context = LocalContext.current
    val view = LocalView.current
    var starting by rememberSaveable { mutableStateOf(false) }
    var achieved by rememberSaveable { mutableStateOf(false) }
    var addingProgress by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var deletingProgress by remember { mutableStateOf<Progress?>(null) }
    var deletingResource by remember { mutableStateOf<PlanResource?>(null) }
    var pinning by rememberSaveable { mutableStateOf(false) }
    var toGallery by rememberSaveable { mutableStateOf(false) }
    val room = MAX_MEMORY_PHOTOS - item.memories.size
    val photoPicker = rememberPhotoPicker(room.coerceAtLeast(1)) { uris ->
        if (uris.isNotEmpty() && room > 0) actions.addMemories(uris.take(room))
    }
    val fullText = stringResource(R.string.memories_full, MAX_MEMORY_PHOTOS)
    val pickPhoto = { if (room > 0) photoPicker.launch() else android.widget.Toast.makeText(context, fullText, android.widget.Toast.LENGTH_SHORT).show() }
    val polaroidStyle = LocalPolaroidStyle.current
    val exportStyle = ExportStyle(
        tint = plan.category.tint.toArgb(),
        paper = polaroidStyle.paper.paper.toArgb(),
        ink = polaroidStyle.paper.ink.toArgb(),
        camera = polaroidStyle.dateStyle == DateStyle.CAMARA,
    )
    var sharing by rememberSaveable { mutableStateOf(false) }
    val addToCalendarAction = rememberAddToCalendar()

    val subtitle = buildList {
        add(stringResource(plan.category.label))
        plan.achievedAt?.takeIf { plan.status == PlanStatus.CONSEGUIDO }?.let {
            add(stringResource(R.string.achieved_on, Dates.day(Dates.dateOf(it))))
        }
    }.joinToString("  ·  ")

    LazyColumn(
        modifier.fillMaxSize().background(Black),
        contentPadding = PaddingValues(bottom = 40.dp),
    ) {
        item(key = "header") {
            ScreenHeader(
                title = plan.title,
                subtitle = subtitle,
                big = false,
                navigation = { RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), actions.back) },
                actions = {
                    RoundIconButton(Icons.Rounded.Edit, stringResource(R.string.action_edit), actions.edit)
                    DetailMenu(
                        plan = plan,
                        actions = actions,
                        onGallery = { toGallery = true }.takeIf { GalleryDates.entries(item).isNotEmpty() },
                        onDelete = { confirmDelete = true },
                    )
                },
            )
        }
        item(key = "hero") {
            Box(Modifier.padding(horizontal = 16.dp)) {
                when {
                    item.cover != null -> MediaImage(
                        item.cover,
                        Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(MaterialTheme.shapes.extraLarge)
                            .clickable(enabled = plan.status == PlanStatus.CONSEGUIDO) { actions.story(null) },
                    )
                    plan.status == PlanStatus.CONSEGUIDO -> Column(
                        Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.extraLarge)
                            .background(plan.category.brush()).clickable(onClick = pickPhoto),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ShapeBadge(Icons.Rounded.AddPhotoAlternate, shape = MaterialShapes.Sunny.toShape(), container = TextPrimary.copy(alpha = 0.12f))
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.action_add_photo), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        item(key = "actions") {
            Actions(
                plan = plan,
                canShare = plan.status == PlanStatus.CONSEGUIDO,
                onStart = { starting = true },
                onAchieve = {
                    view.confirmHaptic()
                    actions.achieve(plan)
                    achieved = true
                },
                onProgress = { addingProgress = true },
                onStory = { actions.story(null) },
                onCalendar = { addToCalendarAction(plan) },
                onShare = { sharing = true },
                onInvite = { sharing = true },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
            )
        }
        item(key = "info") { Info(plan, Modifier.padding(horizontal = 16.dp)) }
        if (plan.status == PlanStatus.CONSEGUIDO) {
            item(key = "memories") {
                Memories(
                    item = item,
                    onAdd = pickPhoto,
                    onPin = { pinning = true },
                    onCover = actions.setCover,
                    onDelete = { deletingResource = it },
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
        if (plan.status != PlanStatus.CONSEGUIDO || item.planning.isNotEmpty()) item(key = "resources") {
            Resources(
                resources = item.planning,
                onAddPhotos = actions.addPhotos,
                onAddLink = actions.addLink,
                onDelete = { deletingResource = it },
                modifier = Modifier.padding(top = 24.dp),
            )
        }
        if (plan.status == PlanStatus.EN_MARCHA || item.progress.isNotEmpty()) {
            item(key = "progress-title") {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.progress_section), Modifier.weight(1f), icon = Icons.Rounded.Timeline)
                    if (plan.status != PlanStatus.CONSEGUIDO) {
                        RoundIconButton(Icons.Rounded.Add, stringResource(R.string.action_add_progress), { addingProgress = true })
                    }
                }
            }
            if (item.media.isNotEmpty()) {
                item(key = "progress-strip") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 12.dp),
                    ) {
                        items(item.media, key = { it.id }) { entry ->
                            ProgressPill(entry, { actions.story(entry.id) }, { deletingProgress = entry })
                        }
                    }
                }
            }
            val notes = item.progress.filter { it.note.isNotBlank() }.asReversed()
            itemsIndexed(notes, key = { _, it -> "note-${it.id}" }) { index, entry ->
                ProgressNote(
                    entry,
                    index,
                    notes.size,
                    { actions.story(entry.id) },
                    { deletingProgress = entry },
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = GroupGap).animateItem(),
                )
            }
            if (item.progress.isEmpty()) {
                item(key = "progress-empty") {
                    Text(
                        stringResource(R.string.progress_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.navigationBarsPadding()) }
    }

    if (starting) {
        StartSheet(plan, enMarcha, actions.park, actions.start) { starting = false }
    }
    if (achieved) AchievedSheet(item, actions.addMemories, actions.saveNote, onUndo = { actions.unachieve(item.plan) }) { achieved = false }
    if (addingProgress) ProgressSheet(actions.addProgress) { addingProgress = false }
    if (pinning) PinSheet(item, actions.savePin, onAddPhotos = pickPhoto) { pinning = false }
    if (toGallery) GalleryDialog(plan, onSave = { polaroids -> actions.saveToGallery(polaroids, exportStyle) }) { toGallery = false }
    if (sharing) {
        ShareSheet(
            item = item,
            date = shareDate(plan, polaroidStyle.dateStyle),
            onShare = { photos, date, polaroid -> actions.share(photos, date, polaroid, exportStyle) },
            onDismiss = { sharing = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_plan_title, plan.title)) },
            text = { Text(stringResource(R.string.delete_plan_text)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; actions.delete(plan) }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    deletingResource?.let { resource ->
        AlertDialog(
            onDismissRequest = { deletingResource = null },
            title = {
                Text(stringResource(if (resource.kind == ResourceKind.ENLACE) R.string.delete_link_title else R.string.delete_photo_title))
            },
            confirmButton = {
                TextButton(onClick = { deletingResource = null; actions.deleteResource(resource) }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deletingResource = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    deletingProgress?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingProgress = null },
            title = { Text(stringResource(R.string.delete_progress_title)) },
            confirmButton = {
                TextButton(onClick = { deletingProgress = null; actions.deleteProgress(entry) }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deletingProgress = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun DetailMenu(
    plan: Plan,
    actions: PlanDetailActions,
    onGallery: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        RoundIconButton(Icons.Rounded.MoreVert, stringResource(R.string.action_more), { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            when (plan.status) {
                PlanStatus.EN_MARCHA -> DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_park)) },
                    onClick = { open = false; actions.park(plan) },
                )
                PlanStatus.CONSEGUIDO -> {
                    // Añadir fotos y colocarlas en el corcho tienen su botón en "Fotos del recuerdo".
                    if (onGallery != null) DropdownMenuItem(text = { Text(stringResource(R.string.menu_save_gallery)) }, onClick = { open = false; onGallery() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.menu_like)) }, onClick = { open = false; actions.like() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.menu_unachieve)) }, onClick = { open = false; actions.unachieve(plan) })
                }
                PlanStatus.ALGUN_DIA -> Unit
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.action_delete)) }, onClick = { open = false; onDelete() })
        }
    }
}

@Composable
private fun Actions(
    plan: Plan,
    canShare: Boolean,
    onStart: () -> Unit,
    onAchieve: () -> Unit,
    onProgress: () -> Unit,
    onStory: () -> Unit,
    onCalendar: () -> Unit,
    onShare: () -> Unit,
    onInvite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (plan.status) {
            PlanStatus.ALGUN_DIA -> AccentButton(stringResource(R.string.action_start), onStart, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow)
            PlanStatus.EN_MARCHA -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentButton(stringResource(R.string.action_achieved), onAchieve, Modifier.weight(1f), icon = Icons.Rounded.Check)
                TonalButton(stringResource(R.string.action_progress), onProgress, icon = Icons.Rounded.Add)
            }
            PlanStatus.CONSEGUIDO -> AccentButton(stringResource(R.string.action_see_story), onStory, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayCircle)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Solo con un día concreto: "este mes" o "sin fecha" no se pueden apuntar.
            if (plan.status != PlanStatus.CONSEGUIDO && Dates.calendarDay(plan.whenKind, plan.whenEpochDay) != null) {
                TonalButton(stringResource(R.string.action_calendar), onCalendar, Modifier.weight(1f), icon = Icons.Rounded.CalendarMonth)
            }
            if (canShare) {
                TonalButton(stringResource(R.string.action_share), onShare, Modifier.weight(1f), icon = Icons.Rounded.IosShare)
            } else {
                TonalButton(stringResource(R.string.action_invite), onInvite, Modifier.weight(1f), icon = Icons.Rounded.GroupAdd)
            }
        }
    }
}

@Composable
private fun Info(plan: Plan, modifier: Modifier = Modifier) {
    val rows = listOfNotNull(
        // Los pasos que quedan (en un conseguido ya no pintan nada).
        plan.steps.takeIf { it.isNotEmpty() && plan.status != PlanStatus.CONSEGUIDO }?.let {
            Triple(Icons.Rounded.Flag, if (it.size == 1) R.string.field_next_step else R.string.field_steps, it.joinToString("\n"))
        },
        whenText(plan.whenKind, plan.whenEpochDay)?.let { Triple(Icons.Rounded.Event, R.string.field_when, it) },
        plan.reminder.takeIf { it.isNotBlank() }?.let { Triple(Icons.AutoMirrored.Rounded.Notes, R.string.field_reminder, it) },
        plan.memoryNote.takeIf { it.isNotBlank() }?.let { Triple(Icons.Rounded.AutoAwesome, R.string.field_memory_note, it) },
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GroupGap)) {
        // Con quién: sus etiquetas, una personita por cada uno.
        es.rise.core.ui.PeopleChips(es.rise.core.model.People.parse(plan.withWhom), Modifier.padding(start = 4.dp, bottom = 10.dp))
        rows.forEachIndexed { index, (icon, label, value) ->
            InfoRow(icon, stringResource(label), value, index, rows.size)
        }
    }
}

/** Avance con foto o vídeo: una píldora alta con la fecha encima, como el calendario de Momentum. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProgressPill(entry: Progress, onOpen: () -> Unit, onDelete: () -> Unit) {
    val date = LocalDate.ofEpochDay(entry.epochDay)
    Box(
        Modifier.size(width = 96.dp, height = 150.dp).clip(RoundedCornerShape(48.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onDelete),
    ) {
        MediaImage(entry.media!!, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
        if (entry.mediaType == MediaType.VIDEO) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.align(Alignment.Center))
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Black)
            Text(
                date.month.getDisplayName(java.time.format.TextStyle.SHORT, LocalConfiguration.current.locales[0]).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProgressNote(entry: Progress, index: Int, count: Int, onOpen: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().grouped(index, count).combinedClickable(onClick = onOpen, onLongClick = onDelete)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Column {
            Text(Dates.short(LocalDate.ofEpochDay(entry.epochDay)), style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Text(entry.note, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Fotos y enlaces para preparar el plan: tocar abre, mantener pulsado borra. */
@Composable
private fun Resources(
    resources: List<PlanResource>,
    onAddPhotos: (List<Uri>) -> Unit,
    onAddLink: (String, String) -> Unit,
    onDelete: (PlanResource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var addingLink by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) }
    val picker = rememberPhotoPicker(10) { uris ->
        if (uris.isNotEmpty()) onAddPhotos(uris)
    }
    val photos = resources.filter { it.kind == ResourceKind.FOTO }
    val links = resources.filter { it.kind == ResourceKind.ENLACE }

    Column(modifier) {
        SectionTitle(stringResource(R.string.resources_title), Modifier.padding(start = 20.dp, bottom = 8.dp), icon = Icons.Rounded.Collections)
        if (photos.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                items(photos, key = { it.id }) { photo ->
                    PhotoThumb(
                        rememberMediaFile(photo.value),
                        onClick = { viewing = photo.value },
                        onLongClick = { onDelete(photo) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
        links.forEachIndexed { index, link ->
            LinkRow(
                link.value, link.label, index, links.size,
                onClick = { openLink(context, link.value) },
                onLongClick = { onDelete(link) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = GroupGap),
            )
        }
        if (resources.isEmpty()) {
            Text(
                stringResource(R.string.resources_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp),
            )
        }
        AddResourceButtons(
            onPhoto = picker.launch,
            onLink = { addingLink = true },
            modifier = Modifier.padding(start = 16.dp, top = 6.dp),
        )
    }
    if (addingLink) LinkDialog(onAddLink) { addingLink = false }
    viewing?.let { name -> PhotoViewer(rememberMediaFile(name)) { viewing = null } }
}

/**
 * Las fotos del recuerdo. La primera (o la elegida) va en la polaroid; mantener pulsada una
 * deja elegirla para la polaroid o borrarla.
 */
@Composable
private fun Memories(
    item: PlanWithProgress,
    onAdd: () -> Unit,
    onPin: () -> Unit,
    onCover: (String?) -> Unit,
    onDelete: (PlanResource) -> Unit,
    modifier: Modifier = Modifier,
) {
    var viewing by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf<PlanResource?>(null) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.memories_title), Modifier.weight(1f), icon = Icons.Rounded.PhotoLibrary)
            RoundIconButton(Icons.Rounded.AddPhotoAlternate, stringResource(R.string.action_add_photos), onAdd)
        }
        if (item.memories.isEmpty()) {
            Text(
                stringResource(R.string.memories_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        } else {
            // En rejilla de tres, grandes: se ven todas de un vistazo (tocar una la abre con zoom).
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item.memories.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { photo ->
                            Box(Modifier.weight(1f)) {
                                PhotoThumb(
                                    rememberMediaFile(photo.value),
                                    onClick = { viewing = photo.value },
                                    onLongClick = { options = photo },
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                )
                                if (photo.value == item.cover) {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = stringResource(R.string.memory_is_cover),
                                        tint = Color.White,
                                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(18.dp),
                                    )
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    viewing?.let { name ->
        val files = item.memories.map { rememberMediaFile(it.value) }
        PhotoViewer(files, item.memories.indexOfFirst { it.value == name }.coerceAtLeast(0)) { viewing = null }
    }
    options?.let { photo ->
        AlertDialog(
            onDismissRequest = { options = null },
            title = { Text(stringResource(R.string.memory_options)) },
            confirmButton = {
                TextButton(onClick = { options = null; onCover(photo.value) }) { Text(stringResource(R.string.memory_use_as_cover)) }
            },
            dismissButton = {
                TextButton(onClick = { options = null; onDelete(photo) }) { Text(stringResource(R.string.action_delete)) }
            },
        )
    }
}

/**
 * Guardar en la galería: las fotos tal cual o como polaroids, con la fecha del plan para que la
 * galería las ponga en su día. En Android 8 y 9 hace falta el permiso de escritura.
 */
@Composable
private fun GalleryDialog(plan: Plan, onSave: (polaroids: Boolean) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Boolean?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val polaroids = pending
        pending = null
        if (granted && polaroids != null) onSave(polaroids)
        if (!granted) Toast.makeText(context, R.string.message_gallery_permission, Toast.LENGTH_SHORT).show()
        onDismiss()
    }
    fun save(polaroids: Boolean) {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pending = polaroids
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            onSave(polaroids)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_save_gallery)) },
        confirmButton = { TextButton(onClick = { save(polaroids = false) }) { Text(stringResource(R.string.gallery_photos)) } },
        dismissButton = { TextButton(onClick = { save(polaroids = true) }) { Text(stringResource(R.string.gallery_polaroids)) } },
    )
}
