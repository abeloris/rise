package es.rise.core.model

import java.time.LocalDate
import java.time.ZoneId

/**
 * De dónde ha salido la fecha de una foto, de más fiable a menos:
 * - CAMARA: la que guarda la propia foto (EXIF `DateTimeOriginal`): el momento en que se hizo.
 * - GALERIA: la que tiene apuntada la galería del móvil (`DATE_TAKEN`).
 * - NOMBRE: escrita en el nombre del archivo (IMG_20240812_…, Screenshot_2024-08-12…).
 * - ARCHIVO: la del archivo (última modificación): a veces es el día en que te la pasaron.
 */
enum class PhotoDateSource { CAMARA, GALERIA, NOMBRE, ARCHIVO }

data class PhotoDate(val date: LocalDate, val source: PhotoDateSource, val fileName: String? = null)

object PhotoDates {
    private val exif = Regex("""^\s*(\d{4})[:\-](\d{2})[:\-](\d{2})""")

    // Año, mes y día seguidos o con - _ . entre medias, sin más cifras pegadas a los lados.
    private val inName = Regex("""(?<!\d)((?:19|20)\d{2})([-_.]?)(0[1-9]|1[0-2])\2(0[1-9]|[12]\d|3[01])(?!\d)""")

    // Milisegundos desde 1970 (13 cifras, de 2001 en adelante), como nombran algunas apps sus fotos.
    private val millisInName = Regex("""(?<!\d)(1\d{12})(?!\d)""")

    /** "2024:08:12 14:30:22" (EXIF) → 2024-08-12. Los ceros ("0000:00:00") no valen. */
    fun fromExif(value: String?, today: LocalDate = LocalDate.now()): LocalDate? {
        val match = exif.find(value ?: return null) ?: return null
        val (y, m, d) = match.destructured
        return date(y.toInt(), m.toInt(), d.toInt())?.takeIf { plausible(it, today) }
    }

    /** La fecha escrita en el nombre de la foto, si hay una que tenga sentido. */
    fun fromFileName(name: String?, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
        val base = name?.substringBeforeLast('.') ?: return null
        inName.findAll(base).forEach { match ->
            val (y, _, m, d) = match.destructured
            date(y.toInt(), m.toInt(), d.toInt())?.takeIf { plausible(it, today) }?.let { return it }
        }
        millisInName.find(base)?.let { match ->
            val day = Dates.dateOf(match.value.toLong(), zone)
            if (plausible(day, today)) return day
        }
        return null
    }

    /**
     * Cualquier día desde 1900 que no sea futuro (hay planes de toda la vida, y fotos escaneadas),
     * salvo los que ponen las cámaras y los móviles sin la hora puesta: 1 de enero de 1970 o 1980.
     */
    fun plausible(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean =
        date.year >= 1900 && !date.isAfter(today) && date !in clockResets

    private val clockResets = setOf(LocalDate.of(1970, 1, 1), LocalDate.of(1980, 1, 1))

    /**
     * La fecha para varias fotos: de las de la fuente más fiable que haya, la más antigua (el
     * día en que empezó, si fueron varios).
     */
    fun best(dates: List<PhotoDate>): PhotoDate? {
        val source = dates.minOfOrNull { it.source } ?: return null
        return dates.filter { it.source == source }.minBy { it.date }
    }

    private fun date(y: Int, m: Int, d: Int): LocalDate? = runCatching { LocalDate.of(y, m, d) }.getOrNull()
}
