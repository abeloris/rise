package es.rise.feature.plan

import es.rise.core.ui.rememberPhotoPicker
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import es.rise.R
import kotlinx.coroutines.launch
import es.rise.core.designsystem.component.MediaImage
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.Steps
import es.rise.core.model.firstStep
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.Field
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.designsystem.component.Pill
import es.rise.core.designsystem.component.RiseSheet
import es.rise.core.designsystem.component.SheetFieldColor
import es.rise.core.designsystem.component.SheetTitle
import es.rise.core.designsystem.component.SmallTonalButton
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.MAX_EN_MARCHA
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.ui.DayPickerDialog
import es.rise.core.ui.PlanPolaroid
import es.rise.core.ui.WhenPicker
import es.rise.core.ui.confirmHaptic
import es.rise.core.ui.dayText
import java.time.LocalDate

/** Empezar: unas preguntas rápidas, todas opcionales. Si ya hay tres en marcha, primero se hace sitio. */
@Composable
fun StartSheet(
    plan: Plan,
    enMarcha: List<Plan>,
    onPark: (Plan) -> Unit,
    onStart: (Plan) -> Unit,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val full = enMarcha.size >= MAX_EN_MARCHA && plan.status != PlanStatus.EN_MARCHA
    // Aquí solo se pregunta por el primero; los demás pasos (si hay) se quedan como estaban.
    var nextStep by rememberSaveable { mutableStateOf(plan.firstStep) }
    var withWhom by rememberSaveable { mutableStateOf(plan.withWhom) }
    var obstacle by rememberSaveable { mutableStateOf(plan.obstacle) }
    var whenKind by rememberSaveable { mutableStateOf(plan.whenKind) }
    var whenDay by rememberSaveable { mutableStateOf(plan.whenEpochDay) }

    fun go(updated: Plan) {
        view.confirmHaptic()
        onStart(updated)
        onDismiss()
    }

    RiseSheet(onDismiss) {
        if (full) {
            SheetTitle(stringResource(R.string.message_full), stringResource(R.string.start_full_text))
            enMarcha.forEachIndexed { index, other ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = GroupGap).grouped(index, enMarcha.size, Surface2)
                        .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        other.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    SmallTonalButton(stringResource(R.string.action_park), { onPark(other) })
                }
            }
            return@RiseSheet
        }
        SheetTitle(plan.title)
        Field(
            stringResource(R.string.field_first_step),
            nextStep,
            { nextStep = it },
            placeholder = stringResource(R.string.hint_next_step),
            container = SheetFieldColor,
        )
        Spacer(Modifier.height(20.dp))
        WhenPicker(
            whenKind, whenDay, { k, d -> whenKind = k; whenDay = d },
            plan = { plan.copy(nextStep = Steps.withFirst(plan.nextStep, nextStep), whenKind = whenKind, whenEpochDay = whenDay, withWhom = withWhom) },
        )
        Spacer(Modifier.height(20.dp))
        Field(
            stringResource(R.string.field_with),
            withWhom,
            { withWhom = it },
            placeholder = stringResource(R.string.hint_with),
            container = SheetFieldColor,
        )
        Spacer(Modifier.height(20.dp))
        Field(
            stringResource(R.string.field_obstacle),
            obstacle,
            { obstacle = it },
            placeholder = stringResource(R.string.hint_obstacle),
            container = SheetFieldColor,
        )
        Spacer(Modifier.height(28.dp))
        AccentButton(
            stringResource(R.string.action_start),
            {
                go(
                    plan.copy(
                        nextStep = Steps.withFirst(plan.nextStep, nextStep),
                        withWhom = withWhom.trim(),
                        obstacle = obstacle.trim(),
                        whenKind = whenKind,
                        whenEpochDay = whenDay,
                    ),
                )
            },
            Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { go(plan) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(stringResource(R.string.action_skip_and_start), color = TextMuted)
        }
    }
}

/**
 * Tras "Conseguido": la polaroid entra con un rebote, se pueden poner varias fotos y, si
 * apetece, una línea de "lo mejor fue…" (saborearlo ayuda a que el recuerdo quede).
 */
@Composable
fun AchievedSheet(
    item: PlanWithProgress,
    onPhotos: (List<Uri>) -> Unit,
    onNote: (String) -> Unit,
    onUndo: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val plan = item.plan
    val picker = rememberPhotoPicker(MAX_MEMORY_PICK) { uris ->
        if (uris.isNotEmpty()) onPhotos(uris)
    }
    val pick = picker.launch
    var note by rememberSaveable { mutableStateOf(plan.memoryNote) }
    val close = {
        if (note.trim() != plan.memoryNote) onNote(note.trim())
        onDismiss()
    }
    val scale = remember { Animatable(0.7f) }
    val turn = remember { Animatable(-10f) }
    LaunchedEffect(Unit) {
        launch { turn.animateTo(-3f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)) }
        scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium))
    }

    RiseSheet(close) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PlanPolaroid(
                plan,
                item.cover,
                Modifier.width(200.dp).padding(top = 8.dp).graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    rotationZ = turn.value
                },
                tilt = 0f,
            )
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.achieved_title), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.achieved_text), style = MaterialTheme.typography.titleSmall, color = TextMuted)
            // Por si se pulsó sin querer (p. ej., pensando que era marcar el paso): vuelve como estaba.
            if (onUndo != null) {
                TextButton(onClick = { onUndo(); onDismiss() }) {
                    Text(stringResource(R.string.action_undo), color = TextMuted)
                }
            }
        }
        if (item.memories.size > 1) {
            Spacer(Modifier.height(20.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(item.memories, key = { it.id }) { photo ->
                    MediaImage(photo.value, Modifier.size(64.dp).clip(MaterialTheme.shapes.medium))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Field(
            stringResource(R.string.field_memory_note),
            note,
            { note = it },
            placeholder = stringResource(R.string.hint_memory_note),
            container = SheetFieldColor,
            singleLine = false,
            minLines = 3,
        )
        Spacer(Modifier.height(24.dp))
        if (item.memories.isEmpty()) {
            AccentButton(stringResource(R.string.action_add_photos), pick, Modifier.fillMaxWidth(), icon = Icons.Rounded.AddPhotoAlternate)
            TextButton(onClick = close, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.action_not_now), color = TextMuted)
            }
        } else {
            AccentButton(stringResource(R.string.action_done), close, Modifier.fillMaxWidth())
            TextButton(onClick = pick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.action_add_more_photos), color = TextMuted)
            }
        }
    }
}

/** Cuántas fotos se pueden elegir de una vez. */
const val MAX_MEMORY_PICK = 20

/** Un avance: fecha, nota y una foto o un vídeo. */
@Composable
fun ProgressSheet(onSave: (epochDay: Long, note: String, media: Uri?) -> Unit, onDismiss: () -> Unit) {
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var note by rememberSaveable { mutableStateOf("") }
    var media by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pickingDay by remember { mutableStateOf(false) }
    val picker = rememberPhotoPicker(1, video = true) { uris -> uris.firstOrNull()?.let { media = it } }

    RiseSheet(onDismiss) {
        SheetTitle(stringResource(R.string.progress_title))
        Row {
            Pill(dayText(LocalDate.ofEpochDay(day)), true, { pickingDay = true })
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { pickingDay = true }) {
                Icon(Icons.Rounded.Event, contentDescription = stringResource(R.string.when_pick_day), tint = TextMuted)
            }
        }
        Spacer(Modifier.height(20.dp))
        Field(
            stringResource(R.string.field_note),
            note,
            { note = it },
            placeholder = stringResource(R.string.hint_note),
            singleLine = false,
            container = SheetFieldColor,
        )
        Spacer(Modifier.height(20.dp))
        val current = media
        if (current == null) {
            TonalButton(
                stringResource(R.string.action_photo_or_video),
                picker.launch,
                Modifier.fillMaxWidth(),
                icon = Icons.Rounded.AddPhotoAlternate,
                container = Surface3,
            )
        } else {
            Box {
                AsyncImage(
                    model = current,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(220.dp).clip(MaterialTheme.shapes.large).background(Surface2),
                )
                IconButton(
                    onClick = { media = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(40.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                ) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove), tint = Color.White) }
            }
        }
        Spacer(Modifier.height(28.dp))
        AccentButton(
            stringResource(R.string.action_save),
            {
                if (note.isNotBlank() || media != null) onSave(day, note, media)
                onDismiss()
            },
            Modifier.fillMaxWidth(),
        )
    }
    if (pickingDay) {
        DayPickerDialog(LocalDate.ofEpochDay(day), { day = it.toEpochDay() }, { pickingDay = false })
    }
}
