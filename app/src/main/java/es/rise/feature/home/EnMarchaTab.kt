package es.rise.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.model.MAX_EN_MARCHA
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import es.rise.core.ui.whenText
import es.rise.core.ui.withText
import es.rise.core.designsystem.component.SmallTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import es.rise.core.model.Dates
import es.rise.core.ui.PlanPolaroid
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.EmptyState
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.Overline
import es.rise.core.designsystem.component.RoundIconButton
import es.rise.core.designsystem.component.ShapeBadge
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Plan
import es.rise.core.model.PlanKind
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.firstStep
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.theme.Accent
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import es.rise.core.ui.surfaceTint
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import es.rise.core.designsystem.component.Field
import es.rise.core.designsystem.component.RiseSheet
import es.rise.core.designsystem.component.SheetFieldColor
import es.rise.core.designsystem.component.SheetTitle
import es.rise.core.ui.icon
import es.rise.core.ui.label
import es.rise.core.ui.metaText

@Composable
fun EnMarchaTab(
    plans: List<PlanWithProgress>,
    ideas: List<Plan>,
    header: @Composable () -> Unit,
    onOpen: (String) -> Unit,
    onAchieve: (Plan) -> Unit,
    onProgress: (Plan) -> Unit,
    onNewPlan: () -> Unit = {},
    onSetStep: (Plan) -> Unit = {},
    onCompleteStep: (Plan) -> Unit = {},
    onStart: (Plan) -> Unit = {},
) {
    if (plans.isEmpty() && ideas.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            header()
            // Vacío: una frase y un solo botón que lleva a hacer algo (no a leer).
            EmptyState(
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.empty_en_marcha_title),
                text = stringResource(R.string.empty_en_marcha_new),
                modifier = Modifier.weight(1f),
                action = { AccentButton(stringResource(R.string.action_new_plan), onNewPlan) },
            )
        }
        return
    }
    // Todos los planes en un sitio: arriba lo que se está haciendo (como mucho 3, para no
    // dispersarse) y debajo las ideas para algún día, cada una a un toque de empezar.
    LazyColumn(contentPadding = PaddingValues(bottom = 112.dp)) {
        item(key = "header") { header() }
        item(key = "now-title") {
            SectionHeading(stringResource(R.string.tab_en_marcha), stringResource(R.string.section_now_hint, MAX_EN_MARCHA))
        }
        if (plans.isEmpty()) {
            item(key = "now-empty") {
                Text(
                    stringResource(R.string.section_now_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        }
        items(plans, key = { it.plan.id }) { item ->
            ActiveCard(
                item = item,
                onOpen = { onOpen(item.plan.id) },
                onAchieve = { onAchieve(item.plan) },
                onProgress = { onProgress(item.plan) },
                onSetStep = { onSetStep(item.plan) },
                onCompleteStep = { onCompleteStep(item.plan) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).animateItem(),
            )
        }
        if (ideas.isNotEmpty()) {
            item(key = "later-title") {
                SectionHeading(stringResource(R.string.tab_algun_dia), stringResource(R.string.section_later_hint), Modifier.padding(top = 12.dp))
            }
            itemsIndexed(ideas, key = { _, plan -> plan.id }) { index, plan ->
                IdeaRow(
                    plan = plan,
                    index = index,
                    count = ideas.size,
                    onOpen = { onOpen(plan.id) },
                    onStart = { onStart(plan) },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = GroupGap).animateItem(),
                )
            }
        }
    }
}

/** El título de una parte de la lista, con una línea que explica qué va ahí. */
@Composable
private fun SectionHeading(title: String, hint: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Bold),
            color = TextPrimary,
        )
        Text(hint, style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * Una idea de Algún día, solo cuando no hay nada en marcha (en lugar del vacío): una sugerencia
 * cada vez, como mucho, para que la app no insista por todas partes. Discreta (sin foto
 * grande ni colores) y con un solo botón: el empujón justo para pasar de idea a plan.
 */
@Composable
private fun SuggestionCard(item: PlanWithProgress, onOpen: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    val plan = item.plan
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(Surface1).clickable(onClick = onOpen)
            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShapeBadge(plan.category.icon, size = 40.dp, container = plan.category.surfaceTint())
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Overline(stringResource(R.string.suggestion_title))
            Spacer(Modifier.height(2.dp))
            Text(plan.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        SmallTonalButton(stringResource(R.string.action_start), onStart)
    }
}

/**
 * Un plan en marcha: la foto (si hay), el título y, lo más importante, el siguiente paso, con un
 * círculo para marcarlo. Sin foto no hay bloque de color: solo el icono de la categoría junto al título.
 * Mientras queden pasos, "Conseguido" va en gris: así no se confunde con marcar el paso.
 */
@Composable
private fun ActiveCard(
    item: PlanWithProgress,
    onOpen: () -> Unit,
    onAchieve: () -> Unit,
    onProgress: () -> Unit,
    onSetStep: () -> Unit,
    onCompleteStep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = item.plan
    val photos = item.media.mapNotNull { it.media }
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Surface1)
            .clickable(onClick = onOpen)
            .padding(top = if (photos.isNotEmpty() || item.cover != null) 12.dp else 0.dp),
    ) {
        when {
            // Varios avances con foto: una tira como la de Momentum, de la más nueva a la más antigua.
            photos.size >= 2 -> LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(200.dp),
            ) {
                items(photos.take(8)) { name ->
                    MediaImage(name, Modifier.fillMaxHeight().aspectRatio(0.8f).clip(MaterialTheme.shapes.large))
                }
            }
            item.cover != null -> MediaImage(
                item.cover,
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().aspectRatio(16f / 10f).clip(MaterialTheme.shapes.large),
            )
        }
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 16.dp)) {
            // Arriba: de qué va y para cuándo (el «cuándo» es lo que hace que un plan pase de verdad).
            Row(verticalAlignment = Alignment.CenterVertically) {
                Overline(listOfNotNull(stringResource(plan.category.label), withText(plan)).joinToString("  ·  "), Modifier.weight(1f))
                whenText(plan.whenKind, plan.whenEpochDay)?.let { whenLabel ->
                    Text(
                        whenLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Accent,
                        modifier = Modifier.clip(CircleShape).background(Surface2).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(plan.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            // El porqué, para acordarse de para qué se hace.
            if (plan.reason.isNotBlank()) {
                Text(plan.reason.trim(), style = MaterialTheme.typography.bodyMedium, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
            if (plan.reminder.isNotBlank()) {
                Text(plan.reminder, style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(16.dp))
            Overline(stringResource(R.string.step_next_label), Modifier.padding(start = 4.dp, bottom = 6.dp))
            val step = plan.firstStep
            NextStep(step, started = item.progress.isNotEmpty(), onSetStep, onCompleteStep)
            // Qué hacer si se tuerce (el «plan» de WOOP), si se apuntó.
            if (plan.obstacle.isNotBlank()) {
                Text(
                    stringResource(R.string.obstacle_line, plan.obstacle.trim()),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                // Cualquier plan puede ir guardando avances (fotos, notas): son el material del recuerdo.
                TonalButton(stringResource(R.string.action_add_progress), onProgress, Modifier.weight(1f), container = Surface3)
                if (step.isBlank()) {
                    AccentButton(stringResource(R.string.action_achieved), onAchieve, Modifier.weight(1f), icon = Icons.Rounded.Check)
                } else {
                    TonalButton(stringResource(R.string.action_achieved), onAchieve, Modifier.weight(1f), container = Surface3)
                }
            }
        }
    }
}

/**
 * El siguiente paso: lo más pequeño que se puede hacer ya. El círculo lo marca (se ve el ✓ un
 * momento y sube el siguiente); tocar el texto abre la lista de pasos. Sin pasos, una invitación
 * a apuntar uno. Solo se ve uno: la lista entera está a un toque.
 */
@Composable
private fun NextStep(step: String, started: Boolean, onSet: () -> Unit, onDone: () -> Unit) {
    if (step.isBlank()) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Surface2).clickable(onClick = onSet)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(if (started) R.string.step_add_next else R.string.step_add),
                style = MaterialTheme.typography.bodyLarge,
                color = TextMuted,
            )
        }
        return
    }
    // Se marca al tocar y, tras un instante para ver el ✓, se da por hecho.
    var checked by remember(step) { mutableStateOf(false) }
    LaunchedEffect(checked) {
        if (checked) {
            delay(350)
            onDone()
        }
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Surface2).clickable(onClick = onSet)
            .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { checked = true }, enabled = !checked) {
            Icon(
                if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = stringResource(R.string.action_achieved),
                tint = if (checked) Accent else TextMuted,
            )
        }
        Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(vertical = 10.dp), maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** Los pasos del plan: uno por línea, el de arriba es el siguiente. Un solo campo, nada más. */
@Composable
fun StepSheet(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    RiseSheet(onDismiss) {
        SheetTitle(stringResource(R.string.field_steps), stringResource(R.string.step_subtitle))
        Spacer(Modifier.height(20.dp))
        Field(
            label = "",
            value = text,
            onChange = { text = it },
            placeholder = stringResource(R.string.hint_steps),
            singleLine = false,
            minLines = 4,
            container = SheetFieldColor,
        )
        Spacer(Modifier.height(20.dp))
        AccentButton(stringResource(R.string.action_save), { onSave(text); onDismiss() }, Modifier.fillMaxWidth())
    }
}

/**
 * "¿Te acuerdas?": un recuerdo del corcho. Volver a lo vivido mejora el ánimo y recuerda
 * que esas cosas se hacen; por eso está junto a lo que está en marcha.
 */
@Composable
private fun MemoryCard(item: PlanWithProgress, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val plan = item.plan
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(Surface1).clickable(onClick = onOpen)
            .padding(start = 18.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlanPolaroid(plan, item.cover, Modifier.width(84.dp), tilt = -4f, pin = false)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Overline(stringResource(R.string.memory_title))
            Spacer(Modifier.height(4.dp))
            Text(plan.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val detail = plan.memoryNote.ifBlank { plan.achievedAt?.let { Dates.short(Dates.dateOf(it)) }.orEmpty() }
            if (detail.isNotBlank()) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
