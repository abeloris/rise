package es.rise.feature.edit

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.rise.R
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.ConnectedChoice
import es.rise.core.designsystem.component.Field
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.designsystem.component.Pill
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.component.rememberMediaFile
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Category
import es.rise.core.model.Plan
import es.rise.core.model.Steps
import es.rise.core.model.PlanKind
import es.rise.core.model.PlanStatus
import es.rise.core.model.Dates
import es.rise.BuildConfig
import androidx.compose.material3.IconButton
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.StarOutline
import es.rise.core.designsystem.theme.OnAccent
import es.rise.core.designsystem.theme.Accent
import androidx.compose.foundation.shape.CircleShape
import es.rise.core.ui.PeopleField
import es.rise.core.model.overTime
import es.rise.core.model.WhenKind
import es.rise.core.ui.AddResourceButtons
import es.rise.core.ui.DayPickerDialog
import es.rise.core.ui.LinkDialog
import es.rise.core.ui.LinkRow
import es.rise.core.ui.PhotoThumb
import es.rise.core.ui.PhotoViewer
import es.rise.core.ui.WhenPicker
import es.rise.core.ui.confirmHaptic
import es.rise.core.ui.dayText
import es.rise.core.ui.label
import es.rise.core.ui.openLink
import es.rise.feature.plan.MAX_MEMORY_PICK
import es.rise.feature.plan.MAX_MEMORY_PHOTOS
import es.rise.navigation.riseViewModel
import java.time.LocalDate
import es.rise.core.ui.rememberPhotoPicker
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.ui.graphics.vector.ImageVector
import es.rise.core.model.PhotoDate
import es.rise.core.data.PhotoDateReader
import es.rise.core.model.PhotoDateSource
import es.rise.core.designsystem.component.Polaroid
import es.rise.core.designsystem.theme.LocalPolaroidStyle
import es.rise.core.designsystem.theme.IsDarkTheme
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.ui.darkBrush
import es.rise.feature.home.corkBackground
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile

@Composable
private fun rememberPhotoDateReader(): PhotoDateReader {
    val context = LocalContext.current
    return remember(context) { PhotoDateReader(context) }
}

class ResourceActions(
    val addPhotos: (List<Uri>) -> Unit,
    /** Pone esa foto del recuerdo la primera: la portada. */
    val makeCover: (key: String) -> Unit = {},
    val addMemories: (List<Uri>) -> Unit,
    val addLink: (url: String, label: String) -> Unit,
    val remove: (key: String) -> Unit,
)

/** Lo que se puede hacer al guardar. [another]: dejar el editor limpio para crear otro. */
class SaveActions(
    val save: (Plan, another: Boolean) -> Unit,
    val saveAndStart: (Plan) -> Unit,
    val saveDone: (Plan, epochDay: Long, another: Boolean) -> Unit,
    val setDone: (Boolean) -> Unit,
    val close: () -> Unit,
)

@Composable
fun PlanEditRoute(
    planId: String?,
    startDone: Boolean,
    onDone: () -> Unit,
    likeId: String? = null,
    shared: List<String> = emptyList(),
    viewModel: PlanEditViewModel = rememberPhotoDateReader().let { reader ->
        riseViewModel {
            PlanEditViewModel(
                planId, it.plans, it.messages, it.appScope, startDone, reader::read, likeId, shared.map(android.net.Uri::parse),
                savedUri = { name -> android.net.Uri.fromFile(it.media.file(name)) },
            )
        }
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PlanEditScreen(
        state = state,
        saveActions = SaveActions(
            save = { plan, another -> viewModel.save(plan, another); if (!another) onDone() },
            saveAndStart = { viewModel.saveAndStart(it); onDone() },
            saveDone = { plan, day, another -> viewModel.saveDone(plan, day, another); if (!another) onDone() },
            setDone = viewModel::setDone,
            close = onDone,
        ),
        resourceActions = ResourceActions(viewModel::addPhotos, viewModel::makeCover, viewModel::addMemories, viewModel::addLink, viewModel::remove),
    )
}

@Composable
fun PlanEditScreen(
    state: PlanEditUiState,
    saveActions: SaveActions,
    resourceActions: ResourceActions,
    modifier: Modifier = Modifier,
) {
    when (state) {
        PlanEditUiState.Loading -> Box(modifier.fillMaxSize().background(Black)) {
            ContainedLoadingIndicator(Modifier.align(Alignment.Center))
        }
        PlanEditUiState.NotFound -> {
            LaunchedEffect(Unit) { saveActions.close() }
            Box(modifier.fillMaxSize().background(Black))
        }
        // Un plan nuevo tras "Guardar y añadir otro" trae otro id: el formulario empieza limpio.
        is PlanEditUiState.Ready -> key(state.plan.id) { PlanForm(state, saveActions, resourceActions, modifier) }
    }
}

/** Animación corta de mostrar y esconder partes del formulario (nada de rebotes aquí). */

/** Para crear bastan el título y la categoría; lo demás está plegado. */
@Composable
private fun PlanForm(
    state: PlanEditUiState.Ready,
    actions: SaveActions,
    resourceActions: ResourceActions,
    modifier: Modifier,
) {
    val base = state.plan
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    var title by rememberSaveable { mutableStateOf(base.title) }
    var category by rememberSaveable { mutableStateOf(base.category) }
    var kind by rememberSaveable { mutableStateOf(base.kind) }
    var reason by rememberSaveable { mutableStateOf(base.reason) }
    var withWhom by rememberSaveable { mutableStateOf(base.withWhom) }
    var whenKind by rememberSaveable { mutableStateOf(base.whenKind) }
    var whenDay by rememberSaveable { mutableStateOf(base.whenEpochDay) }
    var reminder by rememberSaveable { mutableStateOf(base.reminder) }
    var nextStep by rememberSaveable { mutableStateOf(base.nextStep) }
    var obstacle by rememberSaveable { mutableStateOf(base.obstacle) }
    var memoryNote by rememberSaveable { mutableStateOf(base.memoryNote) }
    val savedDay = base.achievedAt?.takeIf { !state.isNew }?.let { Dates.dateOf(it).toEpochDay() }
    var doneDay by rememberSaveable { mutableLongStateOf(savedDay ?: LocalDate.now().toEpochDay()) }
    // Si el día lo ha elegido uno a mano, las fotos ya no lo cambian.
    var doneDayTouched by rememberSaveable { mutableStateOf(savedDay != null) }
    // Los detalles que se ven: los que ya tienen algo y los que se han ido añadiendo con sus botones.
    var shown by rememberSaveable {
        mutableStateOf(
            buildList {
                if (base.whenKind != WhenKind.SIN_FECHA) add(Detail.CUANDO.name)
                if (base.withWhom.isNotBlank()) add(Detail.CON_QUIEN.name)
                if (base.nextStep.isNotBlank()) add(Detail.PASOS.name)
                if (base.reminder.isNotBlank()) add(Detail.AVISO.name)
                if (state.planning.isNotEmpty()) add(Detail.FOTOS.name)
            },
        )
    }
    val done = state.done
    // Si llegan fotos (compartidas), su campo se abre solo.
    LaunchedEffect(state.planning.isNotEmpty()) {
        if (state.planning.isNotEmpty() && Detail.FOTOS.name !in shown) shown = shown + Detail.FOTOS.name
    }
    val focus = remember { FocusRequester() }
    // En "Ya lo he hecho" se empieza por la foto: sin teclado que la tape.
    if (state.isNew && !done) LaunchedEffect(Unit) { focus.requestFocus() }
    val photoDay = state.photoDate?.date?.toEpochDay()
    LaunchedEffect(photoDay) {
        if (!doneDayTouched) doneDay = photoDay ?: LocalDate.now().toEpochDay()
    }
    val memoryRoom = MAX_MEMORY_PHOTOS - state.memories.size
    val memoryPicker = rememberPhotoPicker(memoryRoom.coerceAtLeast(1), video = true) { uris ->
        if (uris.isNotEmpty() && memoryRoom > 0) resourceActions.addMemories(uris.take(memoryRoom))
    }
    val pickMemories = memoryPicker.launch

    fun edited() = base.copy(
        title = title.trim(),
        category = category,
        kind = kind,
        reason = reason.trim(),
        withWhom = withWhom.trim(),
        whenKind = if (done) WhenKind.SIN_FECHA else whenKind,
        whenEpochDay = if (!done && whenKind == WhenKind.DIA) whenDay else null,
        reminder = reminder.trim(),
        nextStep = Steps.clean(nextStep),
        obstacle = obstacle.trim(),
        memoryNote = memoryNote.trim(),
    )
    val canSave = title.isNotBlank()
    val saveDone = { another: Boolean ->
        if (canSave) {
            view.confirmHaptic()
            actions.saveDone(edited(), doneDay, another)
        }
    }

    Column(modifier.fillMaxSize().background(Black).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Rounded.Close, stringResource(R.string.action_close), actions.close)
            Text(
                stringResource(
                    when {
                        !state.isNew && base.status == PlanStatus.CONSEGUIDO -> R.string.edit_memory_title
                        !state.isNew -> R.string.edit_title
                        done -> R.string.action_new_done
                        else -> R.string.action_new_plan
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
                color = TextMuted,
                modifier = Modifier.weight(1f).padding(start = 16.dp),
            )
            if (!state.isNew) {
                TextButton(
                    onClick = {
                        // Un recuerdo: si se ha cambiado el día, se cambia cuándo fue.
                        val plan = edited()
                        val changed = done && savedDay != null && savedDay != doneDay
                        val achievedAt = LocalDate.ofEpochDay(doneDay).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                        actions.save(if (changed) plan.copy(achievedAt = achievedAt) else plan, false)
                    },
                    enabled = canSave,
                ) { Text(stringResource(R.string.action_save)) }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (state.isNew) {
                // Dos caminos distintos desde el principio: un plan por hacer o un recuerdo.
                ConnectedChoice(
                    listOf(false, true),
                    done,
                    { stringResource(if (it) R.string.mode_done else R.string.mode_want) },
                    actions.setDone,
                    Modifier.padding(top = 4.dp, bottom = 16.dp),
                )
            }
            if (done) {
                DonePreview(title, category, state.memories, pickMemories)
                Spacer(Modifier.height(12.dp))
                if (state.memories.isEmpty()) {
                    Text(
                        stringResource(R.string.done_start_with_photo_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    MemoryPhotos(state.memories, resourceActions, pickMemories)
                }
                Spacer(Modifier.height(8.dp))
            }
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        stringResource(if (done) R.string.hint_title_done else R.string.hint_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextFaint,
                    )
                },
                textStyle = MaterialTheme.typography.headlineMedium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Spacer(Modifier.height(16.dp))
            ConnectedChoice(Category.entries, category, { stringResource(it.label) }, { category = it })
            Spacer(Modifier.height(24.dp))
            if (done) {
                // Un recuerdo: fotos, cuándo, con quién y lo mejor. Sin plegar: es lo que importa.
                Column(verticalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                    DoneDay(
                        day = doneDay,
                        photoDate = state.photoDate,
                        reading = state.readingDates,
                        hasPhotos = state.memories.isNotEmpty(),
                        touched = doneDayTouched,
                        photoDays = state.photoDays,
                        onDay = { doneDay = it; doneDayTouched = true },
                        onUsePhoto = { day -> doneDay = day; doneDayTouched = false },
                    )
                    PeopleField(withWhom, { withWhom = it }, state.knownPeople)
                    Field(
                        stringResource(R.string.field_memory_note),
                        memoryNote,
                        { memoryNote = it },
                        placeholder = stringResource(R.string.hint_memory_note),
                        singleLine = false,
                        minLines = 4,
                    )
                }
            } else {
                // Solo lo que se ha querido añadir, en el orden de siempre; debajo, botones para el resto.
                Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Detail.entries.filter { it.name in shown }.forEach { detail ->
                        Box(Modifier.animateContentSize(tween(140))) {
                            when (detail) {
                                Detail.CUANDO -> WhenPicker(whenKind, whenDay, { k, d -> whenKind = k; whenDay = d }, plan = { edited() })
                                Detail.CON_QUIEN -> PeopleField(withWhom, { withWhom = it }, state.knownPeople)
                                Detail.PASOS -> Field(stringResource(R.string.field_steps), nextStep, { nextStep = it }, placeholder = stringResource(R.string.hint_steps), singleLine = false)
                                Detail.AVISO -> Field(stringResource(R.string.field_reminder), reminder, { reminder = it }, placeholder = stringResource(R.string.hint_reminder))
                                Detail.FOTOS -> ResourcesEditor(state.planning, resourceActions)
                            }
                        }
                    }
                    // Lo que más pega primero: en una aventura, cuándo y con quién; en Yo y Proyectos, los
                    // pasos (el cuándo queda al final: no hace falta ponerle fecha).
                    val order = if (category.overTime) listOf(Detail.PASOS, Detail.FOTOS, Detail.CON_QUIEN, Detail.CUANDO) else Detail.entries
                    val missing = order.filter { it.name !in shown && it.offered }
                    if (missing.isNotEmpty()) {
                        Column {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                missing.forEach { detail ->
                                    AddDetailChip(stringResource(detail.label), detail.icon) { shown = shown + detail.name }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state.isNew) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (done) {
                    AccentButton(
                        stringResource(R.string.action_save_corcho),
                        { saveDone(false) },
                        Modifier.fillMaxWidth(),
                        enabled = canSave,
                        icon = Icons.Rounded.PushPin,
                    )
                } else {
                    if (state.canStart) {
                        AccentButton(
                            stringResource(R.string.action_start_now),
                            {
                                if (canSave) {
                                    view.confirmHaptic()
                                    actions.saveAndStart(edited())
                                }
                            },
                            Modifier.fillMaxWidth(),
                            enabled = canSave,
                        )
                    }
                    TonalButton(stringResource(R.string.action_save_someday), { if (canSave) actions.save(edited(), false) }, Modifier.fillMaxWidth(), enabled = canSave)
                }
                // Para apuntar varios seguidos (solo en la de pruebas: Rise es para lo especial, no para listas).
                if (BuildConfig.PRUEBAS) TextButton(
                    onClick = { if (done) saveDone(true) else if (canSave) actions.save(edited(), true) },
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.action_save_another), color = if (canSave) TextMuted else TextFaint) }
            }
        } else {
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/**
 * Lo que se puede añadir a un plan, en el orden en que se ve (WOOP: cuándo, con quién y los
 * pasos para hacerlo; por qué, y qué te puede frenar). El aviso corto ya no se ofrece (los pasos
 * hacen lo mismo): solo sale si un plan lo tenía.
 */
private enum class Detail(@param:StringRes val label: Int, val icon: ImageVector, val offered: Boolean = true) {
    CUANDO(R.string.field_when, Icons.Rounded.Event),
    CON_QUIEN(R.string.field_with, Icons.Rounded.Group),
    PASOS(R.string.field_steps, Icons.Rounded.Flag),
    FOTOS(R.string.detail_photos, Icons.Rounded.AddPhotoAlternate),
    AVISO(R.string.field_reminder, Icons.AutoMirrored.Rounded.Notes, offered = false),
}

/** "+ Cuándo": añade ese detalle al plan (aparece su campo encima). */
@Composable
private fun AddDetailChip(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.clip(MaterialTheme.shapes.extraLarge).background(Surface2).clickable(onClick = onClick)
            .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Cuándo fue. Si las fotos lo dicen, sale ese día y debajo de dónde lo he sacado (la cámara,
 * la galería, el nombre o el archivo), dicho de forma que se entienda; si se cambia a mano, se
 * puede volver al de la foto.
 */
@Composable
private fun DoneDay(
    day: Long,
    photoDate: PhotoDate?,
    reading: Boolean,
    hasPhotos: Boolean,
    touched: Boolean,
    photoDays: List<LocalDate>,
    onDay: (Long) -> Unit,
    onUsePhoto: (Long) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    Column {
        Text(
            stringResource(R.string.done_when),
            style = MaterialTheme.typography.labelLarge,
            color = TextMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Pill(dayText(LocalDate.ofEpochDay(day)), true, { picking = true })
        // Fotos de varios días: se elige cuál es el del recuerdo.
        if (photoDays.size > 1) {
            Text(
                stringResource(R.string.done_photo_days),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                photoDays.forEach { d ->
                    val epoch = d.toEpochDay()
                    Pill(dayText(d), epoch == day, { onDay(epoch) })
                }
            }
        }
        val fromPhoto = photoDate != null && !touched && photoDays.size <= 1
        val (icon, text) = when {
            reading -> Icons.Rounded.HourglassEmpty to stringResource(R.string.done_date_reading)
            fromPhoto -> when (photoDate!!.source) {
                PhotoDateSource.CAMARA -> Icons.Rounded.PhotoCamera to stringResource(R.string.done_date_camara)
                PhotoDateSource.GALERIA -> Icons.Rounded.PhotoLibrary to stringResource(R.string.done_date_camara)
                PhotoDateSource.NOMBRE -> Icons.Rounded.Badge to stringResource(R.string.done_date_nombre, photoDate.fileName.orEmpty())
                PhotoDateSource.ARCHIVO -> Icons.AutoMirrored.Rounded.InsertDriveFile to stringResource(R.string.done_date_archivo)
            }
            hasPhotos && photoDate == null -> Icons.Rounded.EditCalendar to stringResource(R.string.done_date_none)
            else -> null to null
        }
        if (text != null && icon != null) {
            Row(Modifier.padding(start = 4.dp, top = 10.dp), verticalAlignment = Alignment.Top) {
                Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (photoDate != null && touched && photoDays.size <= 1 && photoDate.date.toEpochDay() != day) {
            TextButton(onClick = { onUsePhoto(photoDate.date.toEpochDay()) }) {
                Text(stringResource(R.string.done_date_use_photo, dayText(photoDate.date)))
            }
        }
    }
    // No se puede haber hecho en el futuro.
    if (picking) DayPickerDialog(LocalDate.ofEpochDay(day), { onDay(minOf(it, LocalDate.now()).toEpochDay()) }, { picking = false })
}

/**
 * Cómo quedará en el corcho, mientras se escribe: la polaroid con la primera foto y el título.
 * Sin fotos, tocarla abre el selector: lo primero es la foto.
 */
@Composable
private fun DonePreview(title: String, category: Category, photos: List<DraftResource>, onAdd: () -> Unit) {
    val style = LocalPolaroidStyle.current
    val first = photos.firstOrNull()?.photoModel()
    val addLabel = stringResource(R.string.done_start_with_photo)
    Box(
        Modifier.fillMaxWidth().height(280.dp).clip(MaterialTheme.shapes.extraLarge)
            .corkBackground(style.background, IsDarkTheme, Surface1, TextFaint.copy(alpha = 0.35f))
            .clickable(onClickLabel = addLabel, onClick = onAdd),
        contentAlignment = Alignment.Center,
    ) {
        Polaroid(
            caption = title.ifBlank { addLabel },
            modifier = Modifier.width(180.dp),
            tilt = -3f,
            pin = true,
            photo = first?.let { model ->
                { photoModifier ->
                    AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, modifier = photoModifier)
                }
            },
            placeholder = category.darkBrush(),
            footer = title.trim(),
        )
        if (first == null) {
            Icon(
                Icons.Rounded.AddPhotoAlternate,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.Center).padding(top = 96.dp).size(26.dp),
            )
        }
    }
}

/** Las fotos del recuerdo: la primera va en la polaroid. */
@Composable
private fun MemoryPhotos(photos: List<DraftResource>, actions: ResourceActions, pick: () -> Unit) {
    var viewing by remember { mutableStateOf<Any?>(null) }
    Column {
        Text(
            stringResource(R.string.memories_title),
            style = MaterialTheme.typography.labelLarge,
            color = TextMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(photos, key = { _, it -> it.key }) { index, item ->
                val model = item.photoModel()
                Box(Modifier.animateItem()) {
                    PhotoThumb(model, onClick = { viewing = model }, onRemove = { actions.remove(item.key) })
                    // La portada lo dice; las demás llevan una estrella para pasar a ser la portada.
                    if (index == 0) {
                        Text(
                            stringResource(R.string.memory_is_cover),
                            style = MaterialTheme.typography.labelSmall,
                            color = OnAccent,
                            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(CircleShape).background(Accent).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    } else {
                        IconButton(
                            onClick = { actions.makeCover(item.key) },
                            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).size(28.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape),
                        ) {
                            Icon(Icons.Rounded.StarOutline, contentDescription = stringResource(R.string.memory_use_as_cover), tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (photos.size < MAX_MEMORY_PHOTOS) item(key = "add") {
                Column(
                    Modifier.size(96.dp).clip(MaterialTheme.shapes.large).background(Surface2).clickable(onClick = pick),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = TextMuted)
                    Text(stringResource(R.string.resource_add_photo), style = MaterialTheme.typography.labelMedium, color = TextMuted)
                }
            }
        }
        if (photos.isNotEmpty()) {
            Text(
                stringResource(R.string.memories_first_is_cover, MAX_MEMORY_PHOTOS),
                style = MaterialTheme.typography.bodySmall,
                color = TextFaint,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            )
        }
    }
    viewing?.let { PhotoViewer(it) { viewing = null } }
}

/** Fotos (capturas, ideas) y enlaces para prepararlo: se ven aquí y se guardan con el plan. */
@Composable
private fun ResourcesEditor(resources: List<DraftResource>, actions: ResourceActions) {
    var addingLink by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Any?>(null) }
    val context = LocalContext.current
    val picker = rememberPhotoPicker(MAX_MEMORY_PICK) { uris ->
        if (uris.isNotEmpty()) actions.addPhotos(uris)
    }
    val photos = resources.filterNot { it is DraftResource.NewLink || (it is DraftResource.Saved && it.resource.kind == es.rise.core.model.ResourceKind.ENLACE) }
    val links = resources - photos.toSet()

    Column {
        Text(
            stringResource(R.string.resources_title),
            style = MaterialTheme.typography.labelLarge,
            color = TextMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        if (photos.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                items(photos, key = { it.key }) { item ->
                    val model = item.photoModel()
                    PhotoThumb(model, onClick = { viewing = model }, onRemove = { actions.remove(item.key) }, modifier = Modifier.animateItem())
                }
            }
        }
        links.forEachIndexed { index, item ->
            val (url, label) = when (item) {
                is DraftResource.NewLink -> item.url to item.label
                is DraftResource.Saved -> item.resource.value to item.resource.label
                is DraftResource.NewPhoto -> return@forEachIndexed
            }
            LinkRow(
                url, label, index, links.size,
                onClick = { openLink(context, url) },
                onRemove = { actions.remove(item.key) },
                modifier = Modifier.padding(bottom = GroupGap),
            )
        }
        if (links.isNotEmpty()) Spacer(Modifier.height(6.dp))
        AddResourceButtons(
            onPhoto = picker.launch,
            onLink = { addingLink = true },
        )
    }
    if (addingLink) LinkDialog(actions.addLink) { addingLink = false }
    viewing?.let { PhotoViewer(it) { viewing = null } }
}

@Composable
private fun DraftResource.photoModel(): Any = when (this) {
    is DraftResource.NewPhoto -> uri
    is DraftResource.Saved -> rememberMediaFile(resource.value)
    is DraftResource.NewLink -> url
}
