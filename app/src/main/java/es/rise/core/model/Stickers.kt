package es.rise.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Los personajes del regalo (un chiste de casa): uno por categoría, con 4 niveles que se desbloquean
 * según los planes hechos de su categoría (los recuerdos regalados cuentan). Es la única excepción a
 * lo de no tener puntos ni contadores, y solo se ve en el Wrap (y, si se quiere, en el corcho).
 *
 * Llegan con el regalo en `personajes.json` (fuera de la repo, como las fotos): sin él no hay nada.
 */
@Serializable
data class WrapCharacter(
    val categoria: String,
    val nombre: String,
    /** Lo que representa, en una línea: "La naturaleza y el bien". */
    val representa: String = "",
    /** Un SVG por nivel, del 1 al 4 (ficheros sueltos, junto a `historia.json`). */
    val niveles: List<String> = emptyList(),
) {
    fun category(): Category = categoryOf(categoria)

    /** El fichero de un nivel (1…); el último que haya si se pide más. */
    fun file(level: Int): String? = niveles.getOrNull((level.coerceAtLeast(1) - 1).coerceAtMost(niveles.lastIndex))
}

object StickerLevels {
    /** Planes hechos para llegar a cada nivel. */
    val THRESHOLDS = listOf(1, 3, 6, 10)

    const val MAX = 4

    /** 0 = sin desbloquear. */
    fun level(done: Int): Int = THRESHOLDS.count { done >= it }

    /** Los que mandan: los de más planes hechos (todos si hay empate o ninguno tiene). */
    fun leaders(done: Map<Category, Int>): Set<Category> {
        val max = done.values.maxOrNull() ?: 0
        return if (max == 0) done.keys else done.filterValues { it == max }.keys
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Uno por categoría, en el orden de las categorías; los que no traen ningún nivel no cuentan. */
    fun parse(text: String): List<WrapCharacter> =
        json.decodeFromString(ListSerializer(WrapCharacter.serializer()), text)
            .filter { it.nombre.isNotBlank() && it.niveles.isNotEmpty() }
            .distinctBy { it.category() }
            .sortedBy { it.category().ordinal }
}

/** Un personaje colgado en el corcho; sin posición, Rise lo pone en su sitio de siempre. */
data class BoardSticker(val category: Category, val x: Float? = null, val y: Float? = null, val z: Long = 0) {
    val boardId: String get() = BOARD_PREFIX + category.name

    fun encode(): String = listOf(category.name, x?.toString().orEmpty(), y?.toString().orEmpty(), z.toString()).joinToString("|")

    companion object {
        const val BOARD_PREFIX = "sticker:"

        fun decode(value: String): BoardSticker? {
            val parts = value.split('|')
            val category = Category.entries.firstOrNull { it.name == parts.getOrNull(0) } ?: return null
            return BoardSticker(category, parts.getOrNull(1)?.toFloatOrNull(), parts.getOrNull(2)?.toFloatOrNull(), parts.getOrNull(3)?.toLongOrNull() ?: 0)
        }

        fun categoryOfBoardId(id: String): Category? =
            id.takeIf { it.startsWith(BOARD_PREFIX) }?.removePrefix(BOARD_PREFIX)?.let { name -> Category.entries.firstOrNull { it.name == name } }
    }
}
