package es.rise.feature.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.MediaImage
import es.rise.core.designsystem.component.RiseSheet
import es.rise.core.designsystem.component.SheetTitle
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.OnAccent
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.Dates
import es.rise.core.model.DateStyle
import es.rise.core.model.Plan
import es.rise.core.model.PlanStatus
import es.rise.core.model.PlanWithProgress
import es.rise.core.model.WhenKind
import es.rise.core.ui.whenText
import java.time.LocalDate

/** Cuántas fotos se mandan de una vez, como mucho. */
private const val MAX_SHARE = 10

/**
 * La fecha que se puede poner en lo que se comparte: el día en que se consiguió o el día del plan
 * (con el formato de Ajustes); "Este finde", "Este mes"… si no hay día; null si no hay nada.
 */
@Composable
fun shareDate(plan: Plan, style: DateStyle): String? = when {
    plan.status == PlanStatus.CONSEGUIDO -> plan.achievedAt?.let { Dates.format(Dates.dateOf(it), style) }
    plan.whenKind == WhenKind.DIA -> plan.whenEpochDay?.let { Dates.format(LocalDate.ofEpochDay(it), style) }
    else -> whenText(plan.whenKind, plan.whenEpochDay)
}

/**
 * Invitar (un plan por hacer) o compartir (un recuerdo): se eligen las fotos y, si se quiere, la
 * fecha, que va impresa en la foto. No se manda texto: el mensaje se escribe en la app elegida.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareSheet(
    item: PlanWithProgress,
    date: String?,
    onShare: (photos: List<String>, date: String?, polaroid: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val done = item.plan.status == PlanStatus.CONSEGUIDO
    var selected by remember { mutableStateOf(listOfNotNull(item.cover).filter { it in item.photos }) }
    var withDate by remember { mutableStateOf(false) }
    var polaroid by remember { mutableStateOf(false) }

    RiseSheet(onDismiss) {
        SheetTitle(stringResource(if (done) R.string.action_share else R.string.action_invite))
        if (item.photos.isEmpty()) {
            Text(stringResource(R.string.share_no_photos), style = MaterialTheme.typography.bodyLarge, color = TextMuted)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item.photos.forEach { name ->
                    val isSelected = name in selected
                    val label = stringResource(R.string.share_selected)
                    Box(
                        Modifier.size(84.dp)
                            .clip(MaterialTheme.shapes.small)
                            .then(if (isSelected) Modifier.border(3.dp, Accent, MaterialTheme.shapes.small) else Modifier)
                            .semantics { if (isSelected) contentDescription = label }
                            .clickable {
                                selected = when {
                                    isSelected -> selected - name
                                    selected.size >= MAX_SHARE -> selected
                                    else -> selected + name
                                }
                            },
                    ) {
                        MediaImage(name, Modifier.size(84.dp))
                        if (isSelected) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(5.dp).size(22.dp).background(Accent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Check, contentDescription = null, tint = OnAccent, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        val options = buildList {
            if (date != null) add(Triple(stringResource(R.string.share_add_date), date, withDate) to { value: Boolean -> withDate = value })
            if (done) add(Triple(stringResource(R.string.share_as_polaroid), null, polaroid) to { value: Boolean -> polaroid = value })
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { index, (option, onChange) ->
                val (title, detail, checked) = option
                Row(
                    Modifier.fillMaxWidth().grouped(index, options.size, Surface2)
                        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    }
                    Switch(checked = checked, onCheckedChange = null)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        AccentButton(
            stringResource(R.string.share_choose_app),
            {
                onShare(selected, date?.takeIf { withDate }, polaroid)
                onDismiss()
            },
            Modifier.fillMaxWidth(),
            icon = Icons.Rounded.IosShare,
            enabled = item.photos.isEmpty() || selected.isNotEmpty(),
        )
    }
}
