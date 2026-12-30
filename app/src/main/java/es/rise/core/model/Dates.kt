package es.rise.core.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Dates {
    /** "Sábado 14 de marzo" o, si no es de este año, "Sábado 14 de marzo de 2008". */
    fun day(date: LocalDate, locale: Locale = Locale.getDefault(), today: LocalDate = LocalDate.now()): String {
        val sameYear = date.year == today.year
        val pattern = when {
            locale.language != "es" -> if (sameYear) "EEEE d MMMM" else "EEEE d MMMM yyyy"
            sameYear -> "EEEE d 'de' MMMM"
            else -> "EEEE d 'de' MMMM 'de' yyyy"
        }
        return date.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.uppercase(locale) }
    }

    /** "3 de mayo" o, si no es de este año, "3 de mayo de 2025". */
    fun short(date: LocalDate, today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): String {
        val pattern = when {
            locale.language != "es" -> if (date.year == today.year) "d MMMM" else "d MMMM yyyy"
            date.year == today.year -> "d 'de' MMMM"
            else -> "d 'de' MMMM 'de' yyyy"
        }
        return date.format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    /** Una fecha con el estilo elegido en Ajustes. */
    fun format(date: LocalDate, style: DateStyle, today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): String =
        when (style) {
            DateStyle.CORTA -> short(date, today, locale)
            // Como la fecha que imprimían las cámaras de carrete.
            DateStyle.CAMARA -> date.format(DateTimeFormatter.ofPattern("dd MM ''yy", locale))
        }

    /** "Diciembre de 2026". */
    fun month(month: java.time.YearMonth, locale: Locale = Locale.getDefault()): String {
        val pattern = if (locale.language == "es") "LLLL 'de' yyyy" else "LLLL yyyy"
        return month.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.uppercase(locale) }
    }

    fun dateOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** El día que se propone al añadirlo al calendario; null si no hay uno claro (este mes, este verano…). */
    fun calendarDay(kind: WhenKind, epochDay: Long?, today: LocalDate = LocalDate.now()): LocalDate? = when (kind) {
        WhenKind.DIA -> epochDay?.let(LocalDate::ofEpochDay)
        WhenKind.ESTE_FINDE -> when (today.dayOfWeek) {
            DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> today
            else -> today.plusDays((DayOfWeek.SATURDAY.value - today.dayOfWeek.value).toLong())
        }
        else -> null
    }
}
