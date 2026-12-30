package es.rise.core.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.data.AgendaItem
import es.rise.core.data.PhoneCalendar
import es.rise.core.designsystem.component.AccentButton
import es.rise.core.designsystem.component.RiseSheet
import es.rise.core.designsystem.component.SheetTitle
import es.rise.core.designsystem.component.TonalButton
import es.rise.core.designsystem.component.grouped
import es.rise.core.designsystem.theme.Black
import es.rise.core.designsystem.component.GroupGap
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.Dates
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.YearMonth
import java.time.temporal.WeekFields
import androidx.compose.foundation.border
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextAlign
import java.time.format.TextStyle
import java.util.Locale

/**
 * "¿Qué día te viene bien?": el mes con lo justo (el número del día y un punto si ya tienes algo)
 * y, debajo, lo que tienes el día elegido. Lo lee del calendario del móvil sin cambiar nada;
 * apuntarlo lo hace la app de calendario (o Rise, en el calendario elegido en Ajustes).
 *
 * [onPick]: el día y si apuntarlo en el calendario. [onOpenCalendar]: mirar en la app de calendario.
 */
@Composable
fun AgendaSheet(
    initial: LocalDate?,
    onPick: (day: LocalDate, addToCalendar: Boolean) -> Unit,
    onOpenCalendar: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var selected by remember { mutableStateOf(initial?.takeIf { !it.isBefore(today) } ?: today) }
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    var canRead by remember { mutableStateOf(PhoneCalendar.canRead(context)) }
    var agenda by remember { mutableStateOf<Map<LocalDate, List<AgendaItem>>>(emptyMap()) }
    LaunchedEffect(canRead, month) {
        if (canRead) agenda = PhoneCalendar.agenda(context, month.atDay(1), month.atEndOfMonth())
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        canRead = PhoneCalendar.canRead(context)
    }

    RiseSheet(onDismiss) {
        SheetTitle(
            stringResource(R.string.agenda_title),
            if (canRead) null else stringResource(R.string.agenda_subtitle_no_permission),
        )
        MonthGrid(month, selected, today, agenda, onSelect = { selected = it }, onMonth = { month = it })
        Spacer(Modifier.height(20.dp))
        Text(dayText(selected), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        when {
            !canRead -> TextButton(
                onClick = { permission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) },
                contentPadding = PaddingValues(0.dp),
            ) { Text(stringResource(R.string.agenda_allow)) }
            agenda[selected].isNullOrEmpty() -> Text(
                stringResource(R.string.agenda_free),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
            )
            else -> {
                val items = agenda.getValue(selected)
                Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                    items.take(4).forEachIndexed { index, item -> AgendaRow(item, index, minOf(items.size, 4)) }
                }
                if (items.size > 4) {
                    Text(
                        pluralStringResource(R.plurals.agenda_more, items.size - 4, items.size - 4),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        AccentButton(
            stringResource(R.string.agenda_pick_and_add),
            { onPick(selected, true); onDismiss() },
            Modifier.fillMaxWidth(),
            icon = Icons.Rounded.EventAvailable,
        )
        Spacer(Modifier.height(8.dp))
        TonalButton(stringResource(R.string.agenda_pick_only), { onPick(selected, false); onDismiss() }, Modifier.fillMaxWidth())
        TextButton(onClick = onOpenCalendar, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)) {
            Text(stringResource(R.string.agenda_open_calendar), color = TextMuted)
        }
    }
}

/**
 * El mes: las iniciales de los días (empezando en lunes), los números y un punto en los días
 * en que ya tienes algo. Hoy, con un aro; el elegido, relleno. Los días pasados, apagados.
 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    agenda: Map<LocalDate, List<AgendaItem>>,
    onSelect: (LocalDate) -> Unit,
    onMonth: (YearMonth) -> Unit,
) {
    val locale = Locale.getDefault()
    val first = WeekFields.of(locale).firstDayOfWeek
    val canGoBack = month.isAfter(YearMonth.from(today))
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.month(month, locale), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 4.dp))
            IconButton(onClick = { onMonth(month.minusMonths(1)) }, enabled = canGoBack) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.dump_previous))
            }
            IconButton(onClick = { onMonth(month.plusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.dump_next))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
            (0 until 7).forEach { i ->
                Text(
                    first.plus(i.toLong()).getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val offset = Math.floorMod(month.atDay(1).dayOfWeek.value - first.value, 7)
        val cells = offset + month.lengthOfMonth()
        (0 until (cells + 6) / 7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { col ->
                    val dayOfMonth = week * 7 + col - offset + 1
                    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                        if (dayOfMonth in 1..month.lengthOfMonth()) {
                            val day = month.atDay(dayOfMonth)
                            DayCell(day, day == selected, day == today, day.isBefore(today), agenda[day].orEmpty().size) { onSelect(day) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, selected: Boolean, isToday: Boolean, past: Boolean, count: Int, onClick: () -> Unit) {
    val locale = Locale.getDefault()
    val description = buildString {
        append(Dates.day(day, locale))
        if (count > 0) append(", ").append(pluralStringResource(R.plurals.agenda_count, count, count))
    }
    val content = when {
        selected -> Black
        past -> TextMuted.copy(alpha = 0.45f)
        else -> TextPrimary
    }
    Column(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(if (selected) Modifier.background(TextPrimary) else Modifier)
            .then(if (isToday && !selected) Modifier.border(1.dp, TextMuted, CircleShape) else Modifier)
            .semantics {
                this.selected = selected
                contentDescription = description
            }
            .clickable(enabled = !past, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.bodyLarge, color = content)
        Box(
            Modifier.padding(top = 1.dp).size(4.dp)
                .background(if (count > 0 && !past) content.copy(alpha = 0.7f) else Color.Transparent, CircleShape),
        )
    }
}

/** Lo que ya tienes: la hora (o "Todo el día") y el título, con el color de su calendario. */
@Composable
private fun AgendaRow(item: AgendaItem, index: Int, count: Int) {
    val time = item.start?.format(DateTimeFormatter.ofPattern("H:mm")) ?: stringResource(R.string.agenda_all_day)
    Row(
        Modifier.fillMaxWidth().grouped(index, count, Surface2).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(Color(item.color).copy(alpha = 1f), CircleShape))
        Text(time, style = MaterialTheme.typography.labelLarge, color = TextMuted, modifier = Modifier.padding(start = 12.dp).width(72.dp))
        Text(
            item.title.ifBlank { stringResource(R.string.agenda_untitled) },
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
