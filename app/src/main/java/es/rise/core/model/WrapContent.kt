package es.rise.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

/**
 * El contenido del Wrap, leído de `assets/wrap/historia.json` (formato en el README).
 * Los nombres de los campos van en español para que se pueda editar a mano.
 */
@Serializable
data class WrapContent(
    val diapositivas: List<WrapSlide> = emptyList(),
    val planes: List<WrapProposal> = emptyList(),
    /** Planes ya hechos: entran en el corcho la primera vez que se abre el Wrap. */
    val recuerdos: List<WrapMemory> = emptyList(),
    /** Textos de la app cambiados en `regalo.html`, por su clave de `strings.xml` (ver `GiftTexts`). */
    val textos: Map<String, String> = emptyMap(),
)

@Serializable
data class WrapLink(val url: String, val nombre: String = "")

/** Un plan ya hecho. Las fotos son ficheros de `assets/wrap/`; la primera va en la polaroid. */
@Serializable
data class WrapMemory(
    val id: String,
    val titulo: String,
    val categoria: String = "aventuras",
    /** "2026-08-15". */
    val fecha: String? = null,
    @SerialName("con_quien") val conQuien: String = "",
    val motivo: String = "",
    @SerialName("lo_mejor") val loMejor: String = "",
    val fotos: List<String> = emptyList(),
    /** Su corchito, si se colocó a mano en `regalo.html` (las fotos, con los nombres de aquí). */
    val pagina: MemoryPage? = null,
) {
    fun toPlan(now: Long = System.currentTimeMillis()): Plan {
        val day = fecha?.let { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
        val achievedAt = day?.atTime(12, 0)?.atZone(java.time.ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: now
        return Plan(
            title = titulo.trim(),
            category = categoryOf(categoria),
            status = PlanStatus.CONSEGUIDO,
            reason = motivo.trim(),
            withWhom = conQuien.trim(),
            memoryNote = loMejor.trim(),
            createdAt = achievedAt,
            achievedAt = achievedAt,
            sourceId = id,
        )
    }
}

internal fun categoryOf(value: String): Category = when (value.trim().lowercase()) {
    "yo" -> Category.YO
    "proyectos", "proyecto" -> Category.PROYECTOS
    else -> Category.AVENTURAS
}

@Serializable
data class WrapSlide(
    val texto: String = "",
    val detalle: String = "",
    /** Nombre de un fichero de `assets/wrap/`. */
    val foto: String? = null,
    /** Las demás fotos del recuerdo (sin la de [foto]): pasan como polaroids. */
    val fotos: List<String> = emptyList(),
    val video: String? = null,
    /** Color de fondo, "#RRGGBB". Sin él, se van turnando los de la paleta del Wrap. */
    val color: String? = null,
    val segundos: Double? = null,
)

@Serializable
data class WrapProposal(
    val id: String,
    val titulo: String,
    val categoria: String = "aventuras",
    val tipo: String = "puntual",
    val motivo: String = "",
    @SerialName("con_quien") val conQuien: String = "",
    /** "este_finde", "este_mes", "este_verano", "sin_fecha" o una fecha "2027-03-14". */
    val cuando: String = "sin_fecha",
    @SerialName("siguiente_paso") val siguientePaso: String = "",
    /** Fotos para prepararlo (ficheros de `assets/wrap/`) y enlaces. */
    val fotos: List<String> = emptyList(),
    val enlaces: List<WrapLink> = emptyList(),
) {
    fun category(): Category = categoryOf(categoria)

    fun kind(): PlanKind = if (tipo.trim().lowercase().startsWith("progreso")) PlanKind.PROGRESO else PlanKind.PUNTUAL

    fun whenKindAndDay(): Pair<WhenKind, Long?> {
        val value = cuando.trim().lowercase()
        runCatching { LocalDate.parse(value) }.getOrNull()?.let { return WhenKind.DIA to it.toEpochDay() }
        return when (value) {
            "este_finde" -> WhenKind.ESTE_FINDE
            "este_mes" -> WhenKind.ESTE_MES
            "este_verano" -> WhenKind.ESTE_VERANO
            else -> WhenKind.SIN_FECHA
        } to null
    }

    fun toPlan(status: PlanStatus, now: Long = System.currentTimeMillis()): Plan {
        val (whenKind, day) = whenKindAndDay()
        return Plan(
            title = titulo.trim(),
            category = category(),
            kind = kind(),
            status = status,
            reason = motivo.trim(),
            withWhom = conQuien.trim(),
            whenKind = whenKind,
            whenEpochDay = day,
            nextStep = siguientePaso.trim(),
            createdAt = now,
            startedAt = if (status == PlanStatus.EN_MARCHA) now else null,
            sourceId = id,
        )
    }
}

object WrapParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val pretty = Json { prettyPrint = true; encodeDefaults = false; explicitNulls = false }

    fun write(content: WrapContent): String = pretty.encodeToString(WrapContent.serializer(), content)

    fun parse(text: String): WrapContent {
        val content = json.decodeFromString(WrapContent.serializer(), text)
        return content.copy(
            diapositivas = content.diapositivas.filter { it.texto.isNotBlank() || it.foto != null || it.video != null },
            planes = content.planes.filter { it.titulo.isNotBlank() }.distinctBy { it.id },
            recuerdos = content.recuerdos.filter { it.titulo.isNotBlank() }.distinctBy { it.id },
        )
    }

    /** "#RRGGBB" o "#AARRGGBB" a ARGB; null si no se entiende. */
    fun parseColor(value: String?): Long? {
        val hex = value?.trim()?.removePrefix("#") ?: return null
        val number = hex.toLongOrNull(16) ?: return null
        return when (hex.length) {
            6 -> 0xFF000000 or number
            8 -> number
            else -> null
        }
    }
}
