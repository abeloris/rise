package es.rise.core.model

import java.time.LocalDate
import java.time.ZoneId

/**
 * Qué fotos de un plan van a la galería y con qué fecha, para que la galería (Google Fotos o la
 * que sea) las ponga en su día: las del recuerdo con el día en que se consiguió y las de los
 * avances con el día de cada avance. Las de prepararlo (capturas, ideas) no van.
 */
object GalleryDates {
    data class Entry(val name: String, val takenAt: Long)

    fun entries(item: PlanWithProgress, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): List<Entry> {
        val progress = item.progress
            .filter { it.mediaType == MediaType.FOTO && it.media != null }
            .associate { entry ->
                // La hora en que se apuntó, si fue ese mismo día; si no, a mediodía.
                val created = Dates.dateOf(entry.createdAt, zone)
                val millis = if (created == LocalDate.ofEpochDay(entry.epochDay)) {
                    entry.createdAt
                } else {
                    LocalDate.ofEpochDay(entry.epochDay).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                }
                entry.media!! to millis
            }
        val base = item.plan.achievedAt ?: now
        val memories = (item.pinned + listOfNotNull(item.plan.photo) + item.memories.map { it.value })
            .distinct()
            .filter { it !in progress }
        // Un segundo entre foto y foto: así la galería las deja en el mismo orden.
        val fromMemories = memories.mapIndexed { index, name -> Entry(name, base + index * 1_000L) }
        val fromProgress = progress.entries
            .filter { (name, _) -> name in item.pinned || item.plan.status == PlanStatus.CONSEGUIDO }
            .map { (name, millis) -> Entry(name, millis) }
        return (fromMemories + fromProgress).sortedBy { it.takenAt }
    }
}
