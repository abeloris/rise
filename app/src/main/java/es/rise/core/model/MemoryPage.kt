package es.rise.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

/** Qué es cada cosa pegada en la página de un recuerdo. */
@Serializable
enum class PageItemKind {
    FOTO,
    TEXTO,

    /** «Cómo fue» del recuerdo: se ve siempre el que tiene el plan (cambiarlo aquí lo cambia allí). */
    COMO_FUE,

    /** Una pegatina de Turroné, el Picozapato o el Patán ([PageItem.sticker]: su SVG). */
    PEGATINA,
}

/** Cómo se ve un texto: una nota de papel, un rótulo grande o una etiqueta de color. */
@Serializable
enum class TextLook { NOTA, ROTULO, ETIQUETA }

/**
 * Algo pegado en la página. Las medidas van en unidades de página: el ancho de la página es
 * [MemoryPages.WIDTH], así se ve igual en cualquier móvil. [x] e [y] son el centro.
 */
@Serializable
data class PageItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: PageItemKind,
    /** La foto (nombre de fichero de `media/`). */
    val photo: String? = null,
    /** El dibujo de la pegatina (un SVG de los personajes, junto al Wrap). */
    val sticker: String? = null,
    val text: String = "",
    val look: TextLook = TextLook.NOTA,
    val x: Float,
    val y: Float,
    val w: Float,
    /** Alto / ancho de la foto (así no se recorta). */
    val aspect: Float = 1f,
    val rotation: Float = 0f,
    val z: Int = 0,
)

/**
 * La página de un recuerdo: como una hoja de corcho solo suya, con sus fotos y textos donde se
 * quieran. [hidden]: fotos del recuerdo que se han quitado de la página (siguen en el recuerdo).
 */
@Serializable
data class MemoryPage(
    val items: List<PageItem> = emptyList(),
    val background: CorchoBackground? = null,
    val hidden: List<String> = emptyList(),
) {
    /** Alto de la página, en unidades, con [heights] (alto medido de cada cosa) si se sabe. */
    fun height(heights: Map<String, Float> = emptyMap()): Float {
        val bottom = items.maxOfOrNull { it.y + (heights[it.id] ?: it.estimatedHeight) / 2 } ?: 0f
        return max(bottom + 80f, MemoryPages.MIN_HEIGHT)
    }
}

/** Alto aproximado, en unidades, mientras no se ha medido (el papel de la foto suma un poco). */
val PageItem.estimatedHeight: Float
    get() = when (kind) {
        PageItemKind.FOTO -> w * aspect + 60f
        PageItemKind.PEGATINA -> w * aspect
        PageItemKind.TEXTO, PageItemKind.COMO_FUE -> when (look) {
            TextLook.ROTULO -> 120f
            TextLook.ETIQUETA -> 80f
            TextLook.NOTA -> w * 0.55f
        }
    }

object MemoryPages {
    const val WIDTH = 1000f
    const val MIN_HEIGHT = 900f
    const val MIN_W = 160f
    const val MAX_W = 1000f

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun parse(text: String?): MemoryPage? =
        text?.takeIf { it.isNotBlank() }?.let { runCatching { json.decodeFromString(MemoryPage.serializer(), it) }.getOrNull() }

    fun write(page: MemoryPage): String = json.encodeToString(MemoryPage.serializer(), page)

    /**
     * La página que se ve. Sin guardar, la coloca Rise ([auto]). Guardada, como se dejó: sin las
     * fotos que ya no están en el recuerdo y con las nuevas añadidas debajo.
     * [photos]: las fotos del recuerdo, en orden, con su alto / ancho.
     */
    fun resolve(saved: MemoryPage?, photos: List<Pair<String, Float>>, note: String): MemoryPage {
        if (saved == null) return auto(photos, note)
        val names = photos.map { it.first }.toSet()
        val kept = saved.items.filter { it.kind != PageItemKind.FOTO || it.photo in names }
        val placed = kept.mapNotNull { it.photo }.toSet()
        val missing = photos.filter { it.first !in placed && it.first !in saved.hidden }
        val withNote = if (note.isNotBlank() && kept.none { it.kind == PageItemKind.COMO_FUE } && PageItemKind.COMO_FUE.name !in saved.hidden) {
            kept + noteItem(saved.copy(items = kept).height(), kept.size)
        } else {
            kept
        }
        if (missing.isEmpty()) return saved.copy(items = withNote)
        val top = saved.copy(items = withNote).height() - 40f
        val more = scatter(missing, top, startZ = (withNote.maxOfOrNull { it.z } ?: 0) + 1)
        return saved.copy(items = withNote + more)
    }

    /** Cómo la coloca Rise: la primera foto grande arriba, «Cómo fue» montado encima y las demás en dos columnas. */
    fun auto(photos: List<Pair<String, Float>>, note: String): MemoryPage {
        val items = mutableListOf<PageItem>()
        var top = 40f
        val first = photos.firstOrNull()
        if (first != null) {
            val w = if (photos.size == 1) 780f else 660f
            val h = w * first.second + 60f
            items += PageItem(kind = PageItemKind.FOTO, photo = first.first, x = if (photos.size == 1) 500f else 430f, y = top + h / 2, w = w, aspect = first.second, rotation = -2f, z = 0)
            // Lo siguiente pisa un poco el borde de la foto, como en un corcho de verdad.
            top += h - OVERLAP
        }
        if (note.isNotBlank()) {
            items += noteItem(top, items.size)
            top += 560f * 0.55f - OVERLAP / 2
        }
        items += scatter(photos.drop(1), top, startZ = items.size)
        return MemoryPage(items = items)
    }

    private fun noteItem(top: Float, z: Int): PageItem {
        val w = 560f
        return PageItem(kind = PageItemKind.COMO_FUE, look = TextLook.NOTA, x = 560f, y = top + w * 0.55f / 2, w = w, rotation = 2f, z = z)
    }

    /** Lo que una pieza pisa a la de encima (sobre todo el margen de papel). */
    private const val OVERLAP = 50f

    /**
     * Las fotos en dos columnas, cada una en la que va más corta (la derecha empieza un poco más
     * abajo), pisándose un poco y algo torcidas: sin huecos aunque haya fotos altas y apaisadas.
     */
    private fun scatter(photos: List<Pair<String, Float>>, startTop: Float, startZ: Int): List<PageItem> {
        val out = mutableListOf<PageItem>()
        val bottoms = floatArrayOf(startTop, startTop + 80f)
        photos.forEachIndexed { index, (name, aspect) ->
            val col = if (bottoms[0] <= bottoms[1]) 0 else 1
            val w = 450f
            val h = w * aspect + 60f
            val itemTop = bottoms[col]
            out += PageItem(
                kind = PageItemKind.FOTO,
                photo = name,
                x = if (col == 0) 270f else 730f,
                y = itemTop + h / 2,
                w = w,
                aspect = aspect,
                rotation = tiltFor(name, index),
                z = startZ + out.size,
            )
            bottoms[col] = itemTop + h - OVERLAP
        }
        return out
    }

    /** Siempre el mismo giro para la misma foto, entre -5° y 5° (nunca recta del todo). */
    private fun tiltFor(name: String, salt: Int): Float {
        val v = abs((name.hashCode() + salt * 31) % 9) - 4
        return (if (v == 0) 2 else v).toFloat() * 1.2f
    }
}
