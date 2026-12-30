package es.rise.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.component.Pill
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.model.WhenKind
import es.rise.core.model.Dates
import es.rise.core.model.DayPicker
import es.rise.core.model.Plan
import es.rise.core.designsystem.theme.LocalSettings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Cuándo: este finde, este mes, este verano, un día o sin fecha. Con [plan] (lo que hay escrito
 * ahora), "Elegir día" va según Ajustes: el mes con lo que ya tienes apuntado o el selector
 * de siempre. Con un día claro, debajo sale el atajo
 * para apuntarlo en el calendario, salvo que ya esté allí.
 */
@Composable
fun WhenPicker(
    kind: WhenKind,
    epochDay: Long?,
    onChange: (WhenKind, Long?) -> Unit,
    modifier: Modifier = Modifier,
    plan: (() -> Plan)? = null,
) {
    var picking by remember { mutableStateOf(false) }
    var askDay by remember { mutableStateOf(false) }
    var agenda by remember { mutableStateOf(false) }
    // El día que ya está en el calendario: no hace falta el atajo.
    var inCalendarDay by remember { mutableStateOf<Long?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val mode = if (plan == null) DayPicker.SELECTOR else LocalSettings.current.dayPicker
    val calendarId = LocalSettings.current.calendarId
    val roundTrip = rememberCalendarRoundTrip(
        onDay = { day ->
            inCalendarDay = day.toEpochDay()
            onChange(WhenKind.DIA, day.toEpochDay())
        },
        onManual = { askDay = true },
    )
    var savedDay by remember { mutableStateOf<Long?>(null) }
    val addToCalendar = rememberAddToCalendar(onSaved = { inCalendarDay = savedDay })

    Column(modifier) {
        Text(
            stringResource(R.string.field_when),
            style = MaterialTheme.typography.labelLarge,
            color = TextMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(WhenKind.ESTE_FINDE, WhenKind.ESTE_MES, WhenKind.ESTE_VERANO).forEach { option ->
                Pill(stringResource(option.label), kind == option, { onChange(if (kind == option) WhenKind.SIN_FECHA else option, null) })
            }
            val dayLabel = if (kind == WhenKind.DIA && epochDay != null) {
                dayText(LocalDate.ofEpochDay(epochDay))
            } else {
                stringResource(R.string.when_pick_day)
            }
            Pill(dayLabel, kind == WhenKind.DIA, {
                when (mode) {
                    DayPicker.AGENDA -> agenda = true
                    DayPicker.SELECTOR -> picking = true
                }
            })
            Pill(stringResource(WhenKind.SIN_FECHA.label), kind == WhenKind.SIN_FECHA, { onChange(WhenKind.SIN_FECHA, null) })
        }
        if (plan != null) {
            val inCalendar = kind == WhenKind.DIA && epochDay != null && epochDay == inCalendarDay
            when {
                inCalendar -> Row(
                    Modifier.padding(start = 4.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.when_in_calendar),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Dates.calendarDay(kind, epochDay) != null -> TextButton(onClick = {
                    savedDay = epochDay
                    addToCalendar(plan().copy(whenKind = kind, whenEpochDay = epochDay))
                }) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.action_add_to_calendar))
                }
            }
        }
    }
    if (agenda && plan != null) {
        AgendaSheet(
            initial = epochDay?.takeIf { kind == WhenKind.DIA }?.let(LocalDate::ofEpochDay),
            onPick = { day, add ->
                onChange(WhenKind.DIA, day.toEpochDay())
                if (add) {
                    val current = plan().copy(whenKind = WhenKind.DIA, whenEpochDay = day.toEpochDay())
                    if (calendarId != null) {
                        savedDay = day.toEpochDay()
                        addToCalendar(current)
                    } else {
                        // En la app de calendario se elige la hora y el calendario; si allí se cambia el día, se trae.
                        roundTrip.insert(current, day)
                    }
                }
            },
            onOpenCalendar = { openCalendarApp(context) },
            onDismiss = { agenda = false },
        )
    }
    if (picking) {
        DayPickerDialog(
            initial = epochDay?.let(LocalDate::ofEpochDay),
            onPick = { onChange(WhenKind.DIA, it.toEpochDay()) },
            onDismiss = { picking = false },
        )
    }
    // Sin permiso para ver el calendario: se pregunta qué día se ha puesto allí.
    if (askDay) {
        DayPickerDialog(
            initial = epochDay?.let(LocalDate::ofEpochDay),
            onPick = { onChange(WhenKind.DIA, it.toEpochDay()) },
            onDismiss = { askDay = false },
            title = stringResource(R.string.when_which_day),
        )
    }
}

@Composable
fun DayPickerDialog(initial: LocalDate?, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit, title: String? = null) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (initial ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(
            state = state,
            title = title?.let { { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) } },
            headline = null,
            showModeToggle = true,
        )
    }
}
