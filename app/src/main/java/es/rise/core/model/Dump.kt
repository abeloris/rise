package es.rise.core.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

/** Historia (9:16, un mosaico por imagen) o publicación (4:5, una foto por imagen: un carrusel). */
enum class DumpFormat(val width: Int, val height: Int) {
    HISTORIA(1080, 1920),
    PUBLICACION(1080, 1350),
}

/** Una foto del dump: de qué recuerdo es y cuál (el nombre del fichero en la app). */
@Serializable
data class DumpPhoto(val planId: String, val name: String)

/**
 * Un dump: las fotos elegidas de los recuerdos de un mes (o de un año entero, sin [month]). Se
 * guarda qué fotos son, no la imagen: así se puede volver a abrir, cambiar y sacar otra vez. Va
 * clavado en el corcho como una pieza más ([boardX]…, igual que los planes).
 */
@Serializable
data class Dump(
    val id: String = UUID.randomUUID().toString(),
    val year: Int,
    /** 1–12; null: el año entero. */
    val month: Int? = null,
    val photos: List<DumpPhoto> = emptyList(),
    val format: DumpFormat = DumpFormat.HISTORIA,
    /** Solo las fotos, sin títulos ni bordes (que no se note de dónde sale). */
    val clean: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val boardX: Float? = null,
    val boardY: Float? = null,
    val boardZ: Long = 0,
) {
    val period: DumpPeriod get() = DumpPeriod(year, month)
}

/** Un mes o un año. */
data class DumpPeriod(val year: Int, val month: Int? = null) {
    val first: LocalDate get() = if (month == null) LocalDate.of(year, 1, 1) else LocalDate.of(year, month, 1)
    val last: LocalDate get() = if (month == null) LocalDate.of(year, 12, 31) else YearMonth.of(year, month).atEndOfMonth()

    operator fun contains(date: LocalDate) = !date.isBefore(first) && !date.isAfter(last)

    fun previous() = if (month == null) DumpPeriod(year - 1) else YearMonth.of(year, month).minusMonths(1).let { DumpPeriod(it.year, it.monthValue) }
    fun next() = if (month == null) DumpPeriod(year + 1) else YearMonth.of(year, month).plusMonths(1).let { DumpPeriod(it.year, it.monthValue) }

    /** "Mayo 2026" o "2026". */
    fun title(locale: Locale = Locale.forLanguageTag("es-ES")): String =
        if (month == null) "$year" else "${java.time.Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }} $year"

    companion object {
        fun monthOf(date: LocalDate) = DumpPeriod(date.year, date.monthValue)
    }
}

object DumpLayout {
    /** Fotos por imagen: en una historia caben hasta 6; en una publicación, una (un carrusel). */
    fun perPage(format: DumpFormat, clean: Boolean) = when (format) {
        DumpFormat.HISTORIA -> if (clean) 6 else 4
        DumpFormat.PUBLICACION -> 1
    }

    /** Instagram deja hasta 20 imágenes en un carrusel. */
    const val MAX_CAROUSEL = 20

    /**
     * Reparte [count] fotos en imágenes de como mucho [perPage], todas con casi las mismas (mejor
     * 4 + 3 que 6 + 1: una foto sola en la última queda rara).
     */
    fun split(count: Int, perPage: Int): List<Int> {
        if (count <= 0) return emptyList()
        val pages = ceil(count / perPage.toDouble()).toInt()
        val base = count / pages
        val extra = count % pages
        return List(pages) { if (it < extra) base + 1 else base }
    }

    /** Las filas de un mosaico de [count] fotos (cuántas en cada fila), de arriba abajo. */
    fun rows(count: Int): List<Int> = when (count) {
        1 -> listOf(1)
        2 -> listOf(1, 1)
        3 -> listOf(1, 2)
        4 -> listOf(2, 2)
        5 -> listOf(2, 1, 2)
        else -> List(ceil(count / 2.0).toInt()) { row -> if (row * 2 + 1 < count) 2 else 1 }
    }
}

/**
 * Las fotos de un recuerdo que pueden ir en un dump, sin repetir: la portada primero, luego las
 * del recuerdo y las de los avances.
 */
val PlanWithProgress.dumpPhotos: List<String>
    get() = (
        listOfNotNull(cover) + memories.map { it.value } +
            progress.filter { it.mediaType == MediaType.FOTO }.mapNotNull { it.media }
        ).distinct()

/** El día del recuerdo (el del corcho). */
val PlanWithProgress.memoryDay: LocalDate? get() = plan.achievedAt?.let { Dates.dateOf(it) }
