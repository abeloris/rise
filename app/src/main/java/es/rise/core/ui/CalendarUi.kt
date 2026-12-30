package es.rise.core.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import es.rise.R
import es.rise.core.data.PhoneCalendar
import es.rise.core.designsystem.theme.LocalSettings
import es.rise.core.model.Dates
import es.rise.core.model.Plan
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Ir a la app de calendario y volver con el día que se haya puesto allí: [insert] abre el
 * formulario de evento ya escrito, con el día propuesto; si allí se cambia el día, se trae.
 * Para traérselo hace falta ver el calendario; sin permiso, se pregunta qué día ha sido
 * (onManual). Si se vuelve sin guardar nada, no cambia nada.
 */
class CalendarRoundTrip(val insert: (Plan, LocalDate?) -> Unit)

/** Lo que se está haciendo: el plan, qué se abre y el último evento que había antes. */
private class Trip(val plan: Plan, val intent: Intent, val fallback: Intent?, val afterId: Long? = null)

@Composable
fun rememberCalendarRoundTrip(onDay: (LocalDate) -> Unit, onManual: () -> Unit): CalendarRoundTrip {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnDay by rememberUpdatedState(onDay)
    val currentOnManual by rememberUpdatedState(onManual)

    var pending by remember { mutableStateOf<Trip?>(null) }

    val calendar = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val trip = pending ?: return@rememberLauncherForActivityResult
        pending = null
        val afterId = trip.afterId
        if (afterId == null) {
            currentOnManual()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val event = PhoneCalendar.newEvent(context, afterId, trip.plan.title) ?: return@launch
            PhoneCalendar.nameIfUntitled(context, event, trip.plan)
            currentOnDay(event.day)
        }
    }

    fun open(trip: Trip) {
        scope.launch {
            val ready = Trip(trip.plan, trip.intent, trip.fallback, PhoneCalendar.lastEventId(context))
            pending = ready
            try {
                calendar.launch(ready.intent)
            } catch (_: ActivityNotFoundException) {
                // Una app de calendario que no se deja abrir en un día: el formulario, como antes.
                val fallback = ready.fallback
                if (fallback != null) {
                    pending = Trip(ready.plan, fallback, null, ready.afterId)
                    try {
                        calendar.launch(fallback)
                        return@launch
                    } catch (_: ActivityNotFoundException) {
                    }
                }
                pending = null
                Toast.makeText(context, R.string.no_calendar_app, Toast.LENGTH_SHORT).show()
                currentOnManual()
            }
        }
    }

    var waiting by remember { mutableStateOf<Trip?>(null) }
    // Se pide una vez; si se dice que no, se sigue igual (y luego se pregunta el día).
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        waiting?.let(::open)
        waiting = null
    }

    fun start(trip: Trip) {
        if (PhoneCalendar.canRead(context) && PhoneCalendar.canWrite(context)) {
            open(trip)
        } else {
            waiting = trip
            permission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
        }
    }

    return remember(context) {
        CalendarRoundTrip(
            insert = { plan, day -> start(Trip(plan, PhoneCalendar.insertIntent(context, plan, day), null)) },
        )
    }
}

/**
 * "Añadir al calendario": si en Ajustes hay un calendario elegido, Rise lo apunta ahí él mismo
 * (de día entero) sin salir de la app; si no, o sin permiso, abre la app de calendario.
 * [onSaved] se llama cuando lo ha apuntado Rise (al abrir la app de calendario no se sabe).
 */
@Composable
fun rememberAddToCalendar(onSaved: () -> Unit = {}): (Plan) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val calendarId = LocalSettings.current.calendarId
    val currentOnSaved by rememberUpdatedState(onSaved)
    var pending by remember { mutableStateOf<Plan?>(null) }

    fun add(plan: Plan) {
        val day = Dates.calendarDay(plan.whenKind, plan.whenEpochDay)
        if (calendarId == null || day == null || !PhoneCalendar.canWrite(context)) {
            addToCalendar(context, plan)
            return
        }
        scope.launch {
            val saved = PhoneCalendar.insertAllDay(context, calendarId, plan, day)
            if (saved) {
                Toast.makeText(context, R.string.message_calendar_saved, Toast.LENGTH_SHORT).show()
                currentOnSaved()
            } else {
                addToCalendar(context, plan)
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        pending?.let(::add)
        pending = null
    }

    return { plan ->
        if (calendarId != null && !PhoneCalendar.canWrite(context)) {
            pending = plan
            permission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
        } else {
            add(plan)
        }
    }
}
