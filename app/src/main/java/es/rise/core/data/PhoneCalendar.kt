package es.rise.core.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import androidx.core.content.ContextCompat
import es.rise.R
import es.rise.core.model.Plan
import es.rise.core.model.firstStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

/** Algo que ya tienes apuntado un día: para ver si te viene bien, no para gestionarlo. */
data class AgendaItem(val title: String, val allDay: Boolean, val start: java.time.LocalTime?, val color: Int)

/** El evento que se acaba de crear en la app de calendario. */
data class NewEvent(val id: Long, val title: String, val day: LocalDate)

/** Un calendario del móvil en el que se puede escribir. */
data class PhoneCalendarInfo(val id: Long, val name: String, val account: String, val color: Int)

/**
 * El calendario del móvil, sin depender de él: Rise abre la app de calendario con el plan ya
 * escrito y, al volver, mira qué día se ha puesto. El evento es del calendario; Rise no lo
 * sigue ni lo cambia después.
 */
object PhoneCalendar {
    fun canRead(context: Context) = granted(context, Manifest.permission.READ_CALENDAR)

    fun canWrite(context: Context) = granted(context, Manifest.permission.WRITE_CALENDAR)

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** La app de calendario con el evento a medias: título, descripción y, si lo hay, el día. */
    fun insertIntent(context: Context, plan: Plan, day: LocalDate?): Intent {
        val intent = Intent(Intent.ACTION_INSERT, Events.CONTENT_URI).putExtra(Events.TITLE, plan.title)
        description(context, plan)?.let { intent.putExtra(Events.DESCRIPTION, it) }
        // Un plan de día entero no bloquea la agenda: sale como "disponible".
        intent.putExtra(Events.AVAILABILITY, Events.AVAILABILITY_FREE)
        if (day != null) {
            // Día entero en UTC, como espera el proveedor de calendario.
            val start = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
            intent.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + DAY_MS)
        }
        return intent
    }

    /** La app de calendario del móvil (la que tenga puesta), tal cual, para mirar. */
    fun appIntent(): Intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Lo que ayuda ese día: con quién, el primer paso, el aviso y por qué. */
    fun description(context: Context, plan: Plan): String? = listOfNotNull(
        plan.withWhom.takeIf { it.isNotBlank() }?.let { context.getString(R.string.calendar_with, it) },
        plan.firstStep.takeIf { it.isNotBlank() }?.let { context.getString(R.string.calendar_next_step, it) },
        plan.reminder.takeIf { it.isNotBlank() },
        plan.reason.takeIf { it.isNotBlank() }?.let { context.getString(R.string.calendar_reason, it) },
    ).joinToString("\n").ifEmpty { null }

    /** El último evento que hay ahora: lo que se cree después tendrá un número mayor. */
    suspend fun lastEventId(context: Context): Long? = withContext(Dispatchers.IO) {
        if (!canRead(context)) return@withContext null
        runCatching {
            // Sin MAX(): el proveedor de calendario solo acepta sus columnas.
            context.contentResolver.query(Events.CONTENT_URI, arrayOf(Events._ID), null, null, "${Events._ID} DESC")?.use {
                if (it.moveToFirst()) it.getLong(0) else 0L
            }
        }.getOrNull() ?: 0L
    }

    /**
     * El día del evento que se acaba de crear en la app de calendario (después de [afterId]):
     * el que se llame como el plan o, si se le cambió el nombre, el último. null: no se guardó.
     * Se mira unas veces seguidas, por si la app de calendario aún lo está guardando.
     */
    suspend fun newEvent(context: Context, afterId: Long, title: String): NewEvent? = withContext(Dispatchers.IO) {
        if (!canRead(context)) return@withContext null
        repeat(4) { attempt ->
            if (attempt > 0) delay(400L * attempt)
            val found = runCatching { newEvents(context, afterId) }.getOrDefault(emptyList())
            val event = found.firstOrNull { it.title.trim().equals(title.trim(), ignoreCase = true) } ?: found.firstOrNull()
            if (event != null) return@withContext event
        }
        null
    }

    /**
     * Si el evento se guardó sin título (se le borró en el formulario), le pone el
     * del plan y su descripción. Si ya tiene uno, no se toca: es del calendario.
     */
    suspend fun nameIfUntitled(context: Context, event: NewEvent, plan: Plan): Boolean = withContext(Dispatchers.IO) {
        if (event.title.isNotBlank() || !canWrite(context)) return@withContext false
        val values = ContentValues().apply {
            put(Events.TITLE, plan.title)
            description(context, plan)?.let { put(Events.DESCRIPTION, it) }
        }
        val uri = android.content.ContentUris.withAppendedId(Events.CONTENT_URI, event.id)
        runCatching { context.contentResolver.update(uri, values, null, null) > 0 }.getOrDefault(false)
    }

    private fun newEvents(context: Context, afterId: Long): List<NewEvent> {
        val projection = arrayOf(Events._ID, Events.TITLE, Events.DTSTART, Events.ALL_DAY)
        return context.contentResolver.query(
            Events.CONTENT_URI,
            projection,
            "${Events._ID} > ? AND ${Events.DELETED} = 0",
            arrayOf(afterId.toString()),
            "${Events._ID} DESC",
        )?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val start = cursor.getLong(2)
                    // Los de día entero van en UTC; los de hora, en la zona del móvil.
                    val zone = if (cursor.getInt(3) == 1) ZoneOffset.UTC else ZoneId.systemDefault()
                    add(NewEvent(cursor.getLong(0), cursor.getString(1).orEmpty(), Instant.ofEpochMilli(start).atZone(zone).toLocalDate()))
                }
            }
        }.orEmpty()
    }

    /**
     * Lo que hay apuntado de [from] a [to] (incluidos), día a día, en los calendarios visibles.
     * Los eventos que repiten salen cada vez; los de varios días, en cada uno.
     */
    suspend fun agenda(context: Context, from: LocalDate, to: LocalDate): Map<LocalDate, List<AgendaItem>> = withContext(Dispatchers.IO) {
        if (!canRead(context)) return@withContext emptyMap()
        val zone = ZoneId.systemDefault()
        // Un día de margen por cada lado: los de día entero van en UTC.
        val begin = from.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = to.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(begin.toString()).appendPath(end.toString()).build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
        )
        val result = sortedMapOf<LocalDate, MutableList<AgendaItem>>()
        runCatching {
            context.contentResolver.query(uri, projection, "${CalendarContract.Instances.VISIBLE} = 1", null, CalendarContract.Instances.BEGIN)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val allDay = cursor.getInt(3) == 1
                    val eventZone = if (allDay) ZoneOffset.UTC else zone
                    val start = Instant.ofEpochMilli(cursor.getLong(1)).atZone(eventZone)
                    // El final no cuenta (un evento de día entero acaba a las 0:00 del siguiente).
                    val last = Instant.ofEpochMilli(maxOf(cursor.getLong(2) - 1, cursor.getLong(1))).atZone(eventZone).toLocalDate()
                    val item = AgendaItem(cursor.getString(0).orEmpty(), allDay, if (allDay) null else start.toLocalTime(), cursor.getInt(4))
                    var day = start.toLocalDate()
                    var guard = 0
                    while (!day.isAfter(last) && guard++ < 62) {
                        if (!day.isBefore(from) && !day.isAfter(to)) {
                            result.getOrPut(day) { mutableListOf() }.add(item.copy(start = if (day == start.toLocalDate()) item.start else null))
                        }
                        day = day.plusDays(1)
                    }
                }
            }
        }
        result
    }

    /** Los calendarios en los que se puede escribir (los ocultos no). */
    suspend fun calendars(context: Context): List<PhoneCalendarInfo> = withContext(Dispatchers.IO) {
        if (!canRead(context)) return@withContext emptyList()
        runCatching {
            context.contentResolver.query(
                Calendars.CONTENT_URI,
                arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.CALENDAR_COLOR),
                "${Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${Calendars.VISIBLE} = 1",
                arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
                "${Calendars.IS_PRIMARY} DESC, ${Calendars.CALENDAR_DISPLAY_NAME}",
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(PhoneCalendarInfo(cursor.getLong(0), cursor.getString(1).orEmpty(), cursor.getString(2).orEmpty(), cursor.getInt(3)))
                    }
                }
            }
        }.getOrNull().orEmpty()
    }

    /** Apunta el plan, de día entero y "disponible", en [calendarId]. Devuelve si ha ido bien. */
    suspend fun insertAllDay(context: Context, calendarId: Long, plan: Plan, day: LocalDate): Boolean = withContext(Dispatchers.IO) {
        if (!canWrite(context)) return@withContext false
        val start = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val values = ContentValues().apply {
            put(Events.CALENDAR_ID, calendarId)
            put(Events.TITLE, plan.title)
            description(context, plan)?.let { put(Events.DESCRIPTION, it) }
            put(Events.DTSTART, start)
            put(Events.DTEND, start + DAY_MS)
            put(Events.ALL_DAY, 1)
            put(Events.EVENT_TIMEZONE, TimeZone.getTimeZone("UTC").id)
            put(Events.AVAILABILITY, Events.AVAILABILITY_FREE)
        }
        runCatching { context.contentResolver.insert(Events.CONTENT_URI, values) != null }.getOrDefault(false)
    }

    private const val DAY_MS = 24 * 60 * 60 * 1000L
}
