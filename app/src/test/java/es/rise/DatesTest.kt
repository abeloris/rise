package es.rise

import es.rise.core.model.DateStyle
import es.rise.core.model.Dates
import es.rise.core.model.WhenKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DatesTest {
    private val wednesday = LocalDate.of(2027, 3, 10)

    @Test
    fun weekendIsNextSaturday() {
        assertEquals(LocalDate.of(2027, 3, 13), Dates.calendarDay(WhenKind.ESTE_FINDE, null, wednesday))
    }

    @Test
    fun weekendOnSundayIsToday() {
        val sunday = LocalDate.of(2027, 3, 14)
        assertEquals(sunday, Dates.calendarDay(WhenKind.ESTE_FINDE, null, sunday))
    }

    @Test
    fun vagueWhensHaveNoCalendarDay() {
        assertNull(Dates.calendarDay(WhenKind.ESTE_MES, null, wednesday))
        assertNull(Dates.calendarDay(WhenKind.ESTE_VERANO, null, wednesday))
        assertNull(Dates.calendarDay(WhenKind.SIN_FECHA, null, wednesday))
    }

    @Test
    fun texts() {
        val es = Locale.forLanguageTag("es-ES")
        assertEquals("Sábado 13 de marzo", Dates.day(LocalDate.of(2027, 3, 13), es, LocalDate.of(2027, 1, 1)))
        assertEquals("Sábado 21 de junio de 2008", Dates.day(LocalDate.of(2008, 6, 21), es, LocalDate.of(2027, 1, 1)))
        assertEquals("3 de mayo", Dates.short(LocalDate.of(2027, 5, 3), wednesday, es))
        assertEquals("3 de mayo de 2025", Dates.short(LocalDate.of(2025, 5, 3), wednesday, es))
    }

    @Test
    fun formatsEachDateStyle() {
        val date = LocalDate.of(2026, 3, 14)
        val today = LocalDate.of(2026, 12, 29)
        val es = Locale.forLanguageTag("es-ES")
        assertEquals("14 de marzo", Dates.format(date, DateStyle.CORTA, today, es))
        assertEquals("14 03 '26", Dates.format(date, DateStyle.CAMARA, today, es))
    }
}
