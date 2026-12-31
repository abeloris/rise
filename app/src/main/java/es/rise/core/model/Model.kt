package es.rise.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

enum class Category { AVENTURAS, YO, PROYECTOS }

/**
 * Yo y Proyectos van pasando con el tiempo (pasos, avances, sin fecha que lo pida); una aventura se
 * planea y se hace del tirón: lo que importa es el cuándo.
 */
val Category.overTime: Boolean get() = this != Category.AVENTURAS

enum class PlanKind { PUNTUAL, PROGRESO }

enum class PlanStatus { ALGUN_DIA, EN_MARCHA, CONSEGUIDO }

enum class WhenKind { SIN_FECHA, ESTE_FINDE, ESTE_MES, ESTE_VERANO, DIA }

enum class MediaType { FOTO, VIDEO }

/** FOTO y ENLACE ayudan a prepararlo; RECUERDO son las fotos de cuando se hizo (el corcho). */
enum class ResourceKind { FOTO, ENLACE, RECUERDO }

/** Cómo se colocan en el corcho las fotos de un plan cuando se ponen varias. */
enum class PinLayout { SOLA, ABANICO, MONTON, TIRA, COLLAGE }

/**
 * Qué se pega en el corcho por un plan: polaroids, una pegatina con el icono y el enlace (un
 * proyecto), un antes y después, una cifra con su línea o una nota. Sin elegir, la da la categoría.
 */
enum class PinPiece { POLAROID, PEGATINA, ANTES_DESPUES, CIFRA, NOTA }

/** Cuántas fotos de un plan caben en el corcho a la vez. */
const val MAX_PINNED = 4

/** Los textos vacíos son "sin rellenar". Las fotos son nombres de fichero dentro de `media/`. */
@Serializable
data class Plan(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: Category,
    val kind: PlanKind = PlanKind.PUNTUAL,
    val status: PlanStatus = PlanStatus.ALGUN_DIA,
    val reason: String = "",
    val withWhom: String = "",
    val whenKind: WhenKind = WhenKind.SIN_FECHA,
    val whenEpochDay: Long? = null,
    val reminder: String = "",
    /** Los pasos que quedan, uno por línea; el primero es el siguiente. Mejor leerlos con [steps]. */
    val nextStep: String = "",
    val obstacle: String = "",
    val photo: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val startedAt: Long? = null,
    val achievedAt: Long? = null,
    /** Id de la propuesta del Wrap de la que salió, si salió de una. */
    val sourceId: String? = null,
    /** "Lo mejor fue…": una línea para saborear el recuerdo al conseguirlo. */
    val memoryNote: String = "",
    /** Fotos elegidas para el corcho, en orden (la primera va delante). Vacío: solo la portada. */
    val pinned: List<String> = emptyList(),
    val pinLayout: PinLayout = PinLayout.SOLA,
    /** La pieza elegida para el corcho; null: la de su categoría ([PlanWithProgress.piece]). */
    val piece: PinPiece? = null,
    /** El icono de la pegatina (una foto del plan); null: el icono de la categoría. */
    val pinIcon: String? = null,
    /** El enlace de la pegatina; null: el primero de los del plan. */
    val pinLink: String? = null,
    /** La cifra: de dónde a dónde ("5" → "21") y en qué ("km"). Se escribe tal cual. */
    val figureFrom: String = "",
    val figureTo: String = "",
    val figureUnit: String = "",
    /** Tapar las fotos en el corcho (se ven al abrir el plan o su historia). */
    val blurPhotos: Boolean = false,
    /**
     * Dónde está en el tablero del corcho (en dp, desde arriba a la izquierda); null: lo coloca Rise
     * en un hueco. [boardZ]: cuándo se movió por última vez (lo último movido queda encima).
     */
    val boardX: Float? = null,
    val boardY: Float? = null,
    val boardZ: Long = 0,
    /** La página del recuerdo (fotos y textos colocados a mano), en JSON ([MemoryPages]); null: la coloca Rise. */
    val page: String? = null,
)

/** Este plan con lo del corcho de [draft] (lo demás, como está: puede haber cambiado mientras). */
fun Plan.withPinFrom(draft: Plan): Plan = copy(
    pinned = draft.pinned.distinct().take(MAX_PINNED),
    pinLayout = draft.pinLayout,
    piece = draft.piece,
    pinIcon = draft.pinIcon,
    pinLink = draft.pinLink,
    figureFrom = draft.figureFrom,
    figureTo = draft.figureTo,
    figureUnit = draft.figureUnit,
    blurPhotos = draft.blurPhotos,
    memoryNote = draft.memoryNote,
)

/** La cifra del plan, si tiene las dos puntas. */
val Plan.figure: Figure? get() =
    if (figureFrom.isNotBlank() && figureTo.isNotBlank()) Figure(figureFrom.trim(), figureTo.trim(), figureUnit.trim()) else null

data class Figure(val from: String, val to: String, val unit: String) {
    /** Si sube (true), baja (false) o no se sabe (null: no son números). Vale "1.000", "5,5" o "5:30". */
    val rising: Boolean? get() {
        val a = number(from) ?: return null
        val b = number(to) ?: return null
        return if (a == b) null else b > a
    }

    companion object {
        fun number(text: String): Double? {
            val t = text.trim().replace(" ", "")
            if (':' in t) {
                return t.split(':').fold(0.0) { acc, part -> acc * 60 + (part.toDoubleOrNull() ?: return null) }
            }
            // "1.000" y "1.000,5" a la española; "5.5" si solo hay un punto con decimales.
            val normal = when {
                ',' in t -> t.replace(".", "").replace(',', '.')
                Regex("""\d{1,3}(\.\d{3})+""").matches(t) -> t.replace(".", "")
                else -> t
            }
            return normal.toDoubleOrNull()
        }
    }
}

/** Los pasos que quedan, en orden. Se guardan en [Plan.nextStep], uno por línea (así no cambian la base de datos, la copia ni el Wrap). */
val Plan.steps: List<String> get() = Steps.split(nextStep)

/** El siguiente paso, o "" si no hay. */
val Plan.firstStep: String get() = steps.firstOrNull().orEmpty()

object Steps {
    fun split(text: String): List<String> = text.lines().map(String::trim).filter(String::isNotEmpty)

    /** Limpia el texto: un paso por línea, sin líneas vacías ni espacios de más. */
    fun clean(text: String): String = split(text).joinToString("\n")

    /** Cambia el primer paso (o lo pone, si no hay) sin tocar los demás; vacío lo quita. */
    fun withFirst(text: String, first: String): String = clean((listOf(first) + split(text).drop(1)).joinToString("\n"))

    /** Quita el primer paso (el que se acaba de hacer). */
    fun dropFirst(text: String): String = split(text).drop(1).joinToString("\n")
}

@Serializable
data class Progress(
    val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val epochDay: Long,
    val note: String = "",
    val media: String? = null,
    val mediaType: MediaType? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Lo que se guarda para preparar un plan: una foto (una captura, una idea) o un enlace.
 * [value] es el nombre del fichero en `media/` o la URL; [label], el nombre del enlace.
 */
@Serializable
data class PlanResource(
    val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val kind: ResourceKind,
    val value: String,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** Un plan con sus avances (de más antiguo a más nuevo) y sus fotos y enlaces (por orden de llegada). */
data class PlanWithProgress(
    val plan: Plan,
    val progress: List<Progress>,
    val resources: List<PlanResource> = emptyList(),
) {
    /** Fotos del recuerdo (al conseguirlo), por orden de llegada. */
    val memories: List<PlanResource> = resources.filter { it.kind == ResourceKind.RECUERDO }

    /** Fotos y enlaces para prepararlo. */
    val planning: List<PlanResource> = resources.filter { it.kind != ResourceKind.RECUERDO }

    /** Todas las fotos del plan que se pueden poner en el corcho, sin repetir. */
    val photos: List<String> = (
        listOfNotNull(plan.photo) + memories.map { it.value } +
            progress.filter { it.mediaType == MediaType.FOTO }.mapNotNull { it.media }.asReversed() +
            planning.filter { it.kind == ResourceKind.FOTO }.map { it.value }
        ).distinct()

    private val pinnedPhotos: List<String> = plan.pinned.filter { it in photos }.distinct().take(MAX_PINNED)

    /**
     * La foto de la polaroid: la primera de las elegidas para el corcho; si no, la elegida;
     * si no, la primera del recuerdo; si no, la del último avance con foto.
     */
    val cover: String? = pinnedPhotos.firstOrNull() ?: plan.photo ?: memories.firstOrNull()?.value
        ?: progress.lastOrNull { it.mediaType == MediaType.FOTO }?.media

    /** Lo que se ve en el corcho: las fotos elegidas o, si no hay, la portada. */
    val pinned: List<String> = pinnedPhotos.ifEmpty { listOfNotNull(cover) }

    /** La disposición que se ve: con una sola foto, siempre una polaroid suelta. */
    val layout: PinLayout = if (pinned.size < 2) PinLayout.SOLA else plan.pinLayout

    /** La pieza del corcho que toca por la categoría, según lo que tenga el plan. */
    val defaultPiece: PinPiece = when (plan.category) {
        Category.AVENTURAS -> PinPiece.POLAROID
        Category.PROYECTOS -> PinPiece.PEGATINA
        Category.YO -> when {
            plan.figure != null -> PinPiece.CIFRA
            photos.size >= 2 -> PinPiece.ANTES_DESPUES
            cover != null -> PinPiece.POLAROID
            else -> PinPiece.NOTA
        }
    }

    /** La pieza elegida (o la de la categoría). Una cifra sin números sale como nota. */
    val chosenPiece: PinPiece = plan.piece ?: defaultPiece

    /** La pieza que se ve. */
    val piece: PinPiece = if (chosenPiece == PinPiece.CIFRA && plan.figure == null) PinPiece.NOTA else chosenPiece

    /** El icono de la pegatina: el elegido o, si no, ninguno (va el de la categoría). */
    val stickerIcon: String? = plan.pinIcon?.takeIf { it in photos }

    /** El enlace de la pegatina: el elegido o el primero del plan. */
    val stickerLink: String? = plan.pinLink?.takeIf { it.isNotBlank() }
        ?: resources.firstOrNull { it.kind == ResourceKind.ENLACE }?.value

    /**
     * Antes y después: las dos primeras elegidas; si no, la foto más antigua y la portada (o la
     * más nueva). Con una sola foto, esa es la de ahora.
     */
    val beforeAfter: Pair<String?, String?> = run {
        if (pinnedPhotos.size >= 2) return@run pinnedPhotos[0] to pinnedPhotos[1]
        val byAge = (
            progress.filter { it.mediaType == MediaType.FOTO }.mapNotNull { it.media } +
                planning.filter { it.kind == ResourceKind.FOTO }.sortedBy { it.createdAt }.map { it.value } +
                memories.map { it.value }
            ).distinct()
        val after = cover ?: byAge.lastOrNull()
        val before = (pinnedPhotos.firstOrNull()?.takeIf { it != after } ?: byAge.firstOrNull { it != after })
        before to after
    }

    /** Lo que dice la nota: «cómo fue» o, si no hay nada, el título. */
    val noteText: String = plan.memoryNote.trim().ifEmpty { plan.title }

    /** Fotos y vídeos de los avances, del más nuevo al más antiguo. */
    val media: List<Progress> = progress.filter { it.media != null }.asReversed()
}

/**
 * Sin límite de planes en marcha (2026-12-31, el usuario: cada uno sabe cuántos puede llevar a la vez).
 * Se queda la constante para no tocar la lógica de «si cabe».
 */
const val MAX_EN_MARCHA = Int.MAX_VALUE

/** Enlaces escritos a mano: se aceptan sin "https://" y solo se abren los http(s). */
object Links {
    fun normalize(input: String): String? {
        val text = input.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        val withScheme = if ("://" in text) text else "https://$text"
        val uri = runCatching { java.net.URI(withScheme) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
        val host = uri.host ?: return null
        if ('.' !in host && host != "localhost") return null
        return withScheme
    }

    /** "es.wikipedia.org/wiki/Surf" → "es.wikipedia.org", para enseñarlo corto. */
    fun host(url: String): String =
        runCatching { java.net.URI(url).host }.getOrNull()?.removePrefix("www.") ?: url
}
