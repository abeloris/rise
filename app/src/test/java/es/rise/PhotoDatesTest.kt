package es.rise

import es.rise.core.model.PhotoDate
import es.rise.core.model.PhotoDateSource
import es.rise.core.model.PhotoDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PhotoDatesTest {
    private val today = LocalDate.of(2026, 12, 30)

    private fun name(file: String) = PhotoDates.fromFileName(file, today, ZoneOffset.UTC)

    @Test
    fun exifDates() {
        assertEquals(LocalDate.of(2024, 8, 12), PhotoDates.fromExif("2024:08:12 14:30:22", today))
        assertNull(PhotoDates.fromExif("0000:00:00 00:00:00", today))
        // Cámaras sin la hora puesta.
        assertNull(PhotoDates.fromExif("1970:01:01 00:00:00", today))
        assertNull(PhotoDates.fromExif("2031:01:01 00:00:00", today))
        assertNull(PhotoDates.fromExif(null, today))
        // Fotos antiguas (escaneadas o de cámaras viejas) valen.
        assertEquals(LocalDate.of(1987, 7, 4), PhotoDates.fromExif("1987:07:04 10:00:00", today))
    }

    @Test
    fun datesInTheNamesThatPhonesAndAppsUse() {
        val day = LocalDate.of(2024, 8, 12)
        assertEquals(day, name("IMG_20240812_143022.jpg"))
        assertEquals(day, name("PXL_20240812_143022123.jpg"))
        assertEquals(day, name("IMG-20240812-WA0003.jpg"))
        assertEquals(day, name("Screenshot_2024-08-12-14-30-22-123_com.whatsapp.jpg"))
        assertEquals(day, name("2024-08-12 14.30.22.jpg"))
        assertEquals(day, name("signal-2024-08-12-143022.jpg"))
        assertEquals(LocalDate.of(2024, 8, 11), name("1723400000000.jpg"))
        assertEquals(LocalDate.of(2008, 6, 21), name("IMG_20080621_1.jpg"))
        assertEquals(LocalDate.of(1995, 3, 2), name("scan_1995-03-02.jpg"))
    }

    @Test
    fun namesWithoutADate() {
        assertNull(name("foto.jpg"))
        assertNull(name("DSC01234.jpg"))
        // Ni meses imposibles, ni fechas futuras, ni cifras sueltas dentro de un número largo.
        assertNull(name("IMG_20241312_1.jpg"))
        assertNull(name("IMG_20290812_1.jpg"))
        assertNull(name("9920240812999.jpg"))
        assertNull(name("2024-08_12.jpg"))
    }

    @Test
    fun severalPhotosUseTheMostReliableSourceAndTheOldestDay() {
        val best = PhotoDates.best(
            listOf(
                PhotoDate(LocalDate.of(2024, 8, 10), PhotoDateSource.NOMBRE),
                PhotoDate(LocalDate.of(2024, 8, 14), PhotoDateSource.CAMARA),
                PhotoDate(LocalDate.of(2024, 8, 12), PhotoDateSource.CAMARA),
            ),
        )
        assertEquals(PhotoDate(LocalDate.of(2024, 8, 12), PhotoDateSource.CAMARA), best)
        assertNull(PhotoDates.best(emptyList()))
    }
}
