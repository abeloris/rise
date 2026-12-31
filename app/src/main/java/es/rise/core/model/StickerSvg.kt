package es.rise.core.model

/**
 * Lo justo de SVG para los stickers (los deja así `regalo/fuente/stickers.mjs`): grupos con
 * transformación, recorte y filtro; trazos con M L C Q Z absolutos, elipses y círculos; relleno y
 * línea con opacidad; y dos filtros: desenfoque y el borde blanco de pegatina. Android no sabe
 * dibujar filtros de SVG, por eso se leen aquí y los dibuja `StickerRenderer`.
 */
class SvgDoc(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val nodes: List<SvgNode>,
    val clips: Map<String, List<SvgShape>>,
    val filters: Map<String, SvgFilter>,
) {
    val aspect: Float get() = width / height
}

sealed interface SvgFilter {
    data class Blur(val sigma: Float) : SvgFilter

    /** El borde: el dibujo desenfocado, cortado con un umbral (alfa × slope + intercept) y pintado de [color]. */
    data class Outline(val sigma: Float, val slope: Float, val intercept: Float, val color: Int) : SvgFilter
}

sealed interface SvgNode

class SvgGroup(
    val transform: FloatArray?,
    val clip: String?,
    val filter: String?,
    val roundCaps: Boolean?,
    val roundJoins: Boolean?,
    val children: List<SvgNode>,
) : SvgNode

/** [fill] y [stroke] en ARGB (con la opacidad dentro); null = no se pinta. */
class SvgShape(
    val geometry: SvgGeometry,
    val fill: Int?,
    val stroke: Int?,
    val strokeWidth: Float,
    val transform: FloatArray?,
    val filter: String?,
) : SvgNode

sealed interface SvgGeometry {
    data class Ellipse(val cx: Float, val cy: Float, val rx: Float, val ry: Float) : SvgGeometry

    /** [commands]: 'M' 'L' 'C' 'Q' 'Z'; [coords], seguidas (2, 2, 6, 4 y 0 por orden). */
    class Path(val commands: CharArray, val coords: FloatArray) : SvgGeometry
}

object StickerSvg {
    private class Element(val name: String, val attrs: Map<String, String>, val children: MutableList<Element> = mutableListOf())

    private val tag = Regex("""<(/?)([a-zA-Z][\w:-]*)((?:\s+[\w:-]+\s*=\s*"[^"]*")*)\s*(/?)>""")
    private val attr = Regex("""([\w:-]+)\s*=\s*"([^"]*)"""")

    fun parse(text: String): SvgDoc {
        val root = tree(text)
        require(root.name == "svg") { "No es un SVG" }
        val box = root.attrs["viewBox"]?.split(' ', ',')?.filter { it.isNotBlank() }?.map { it.toFloat() }
            ?: listOf(0f, 0f, root.attrs["width"]?.toFloatOrNull() ?: 100f, root.attrs["height"]?.toFloatOrNull() ?: 100f)
        val clips = HashMap<String, List<SvgShape>>()
        val filters = HashMap<String, SvgFilter>()
        fun collect(e: Element) {
            when (e.name) {
                "clipPath" -> e.attrs["id"]?.let { id -> clips[id] = e.children.mapNotNull { shape(it) } }
                "filter" -> e.attrs["id"]?.let { id -> filter(e)?.let { filters[id] = it } }
                else -> e.children.forEach(::collect)
            }
        }
        collect(root)
        return SvgDoc(box[0], box[1], box[2], box[3], root.children.mapNotNull { node(it) }, clips, filters)
    }

    private fun tree(text: String): Element {
        val top = Element("#", emptyMap())
        val stack = ArrayDeque<Element>().apply { add(top) }
        for (m in tag.findAll(text)) {
            val (close, name, attrs, selfClosing) = m.destructured
            if (close.isNotEmpty()) {
                if (stack.size > 1) stack.removeLast()
                continue
            }
            val e = Element(name, attr.findAll(attrs).associate { it.groupValues[1] to it.groupValues[2] })
            stack.last().children += e
            if (selfClosing.isEmpty()) stack.addLast(e)
        }
        return top.children.first()
    }

    private fun node(e: Element): SvgNode? = when (e.name) {
        "g" -> SvgGroup(
            transform = e.attrs["transform"]?.let(::transform),
            clip = ref(e.attrs["clip-path"]),
            filter = ref(e.attrs["filter"]),
            roundCaps = e.attrs["stroke-linecap"]?.let { it == "round" },
            roundJoins = e.attrs["stroke-linejoin"]?.let { it == "round" },
            children = e.children.mapNotNull { node(it) },
        )
        "path", "ellipse", "circle" -> shape(e)
        else -> null
    }

    private fun shape(e: Element): SvgShape? {
        val a = e.attrs
        fun f(name: String, default: Float = 0f) = a[name]?.toFloatOrNull() ?: default
        val geometry = when (e.name) {
            "path" -> path(a["d"] ?: return null)
            "ellipse" -> SvgGeometry.Ellipse(f("cx"), f("cy"), f("rx"), f("ry"))
            "circle" -> SvgGeometry.Ellipse(f("cx"), f("cy"), f("r"), f("r"))
            else -> return null
        }
        val strokeWidth = f("stroke-width", 1f)
        return SvgShape(
            geometry = geometry,
            fill = paint(a["fill"] ?: "#000", f("fill-opacity", 1f)),
            stroke = paint(a["stroke"] ?: "none", f("stroke-opacity", 1f)).takeIf { strokeWidth > 0f },
            strokeWidth = strokeWidth,
            transform = a["transform"]?.let(::transform),
            filter = ref(a["filter"]),
        )
    }

    private fun filter(e: Element): SvgFilter? {
        val all = buildList {
            fun walk(x: Element) {
                add(x)
                x.children.forEach(::walk)
            }
            e.children.forEach(::walk)
        }
        val blur = all.firstOrNull { it.name == "feGaussianBlur" }?.attrs?.get("stdDeviation")?.toFloatOrNull() ?: return null
        val flood = all.firstOrNull { it.name == "feFlood" } ?: return SvgFilter.Blur(blur)
        val alpha = all.firstOrNull { it.name == "feFuncA" }?.attrs
        return SvgFilter.Outline(
            sigma = blur,
            slope = alpha?.get("slope")?.toFloatOrNull() ?: 1f,
            intercept = alpha?.get("intercept")?.toFloatOrNull() ?: 0f,
            color = paint(flood.attrs["flood-color"] ?: "#fff", flood.attrs["flood-opacity"]?.toFloatOrNull() ?: 1f) ?: -1,
        )
    }

    private fun ref(value: String?): String? = value?.substringAfter("#", "")?.substringBefore(")")?.takeIf { it.isNotEmpty() }

    /** "#rgb" o "#rrggbb" con su opacidad; "none" (o lo que no se entienda) = null. */
    fun paint(value: String, opacity: Float): Int? {
        val hex = value.trim().takeIf { it.startsWith("#") }?.substring(1) ?: return null
        val rgb = when (hex.length) {
            3 -> hex.map { "$it$it" }.joinToString("")
            6 -> hex
            else -> return null
        }.toIntOrNull(16) ?: return null
        val alpha = (opacity.coerceIn(0f, 1f) * 255 + 0.5f).toInt()
        return (alpha shl 24) or rgb
    }

    /** Una lista de translate / scale / rotate / matrix, como [a b c d e f] de SVG. */
    fun transform(value: String): FloatArray {
        var m = floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
        Regex("""(\w+)\s*\(([^)]*)\)""").findAll(value).forEach { match ->
            val v = match.groupValues[2].split(' ', ',').filter { it.isNotBlank() }.map { it.toFloat() }
            val t = when (match.groupValues[1]) {
                "translate" -> floatArrayOf(1f, 0f, 0f, 1f, v[0], v.getOrElse(1) { 0f })
                "scale" -> floatArrayOf(v[0], 0f, 0f, v.getOrElse(1) { v[0] }, 0f, 0f)
                "rotate" -> {
                    val r = Math.toRadians(v[0].toDouble())
                    val c = kotlin.math.cos(r).toFloat()
                    val s = kotlin.math.sin(r).toFloat()
                    val rot = floatArrayOf(c, s, -s, c, 0f, 0f)
                    if (v.size == 3) {
                        multiply(multiply(floatArrayOf(1f, 0f, 0f, 1f, v[1], v[2]), rot), floatArrayOf(1f, 0f, 0f, 1f, -v[1], -v[2]))
                    } else {
                        rot
                    }
                }
                "matrix" -> v.toFloatArray()
                else -> null
            }
            if (t != null && t.size == 6) m = multiply(m, t)
        }
        return m
    }

    private fun multiply(a: FloatArray, b: FloatArray) = floatArrayOf(
        a[0] * b[0] + a[2] * b[1], a[1] * b[0] + a[3] * b[1],
        a[0] * b[2] + a[2] * b[3], a[1] * b[2] + a[3] * b[3],
        a[0] * b[4] + a[2] * b[5] + a[4], a[1] * b[4] + a[3] * b[5] + a[5],
    )

    /** Solo M L C Q Z absolutos (con números seguidos tras una orden, se repite la orden). */
    fun path(d: String): SvgGeometry.Path {
        val commands = StringBuilder()
        val coords = ArrayList<Float>(d.length / 4)
        var i = 0
        var current = 'M'
        val n = d.length
        while (i < n) {
            val ch = d[i]
            when {
                ch == ' ' || ch == ',' || ch == '\n' || ch == '\t' || ch == '\r' -> i++
                ch.isLetter() -> {
                    current = ch
                    i++
                    if (ch == 'Z' || ch == 'z') commands.append('Z')
                }
                else -> {
                    val take = when (current) {
                        'M', 'L' -> 2
                        'C' -> 6
                        'Q' -> 4
                        else -> throw IllegalArgumentException("Orden de trazo no admitida: $current")
                    }
                    commands.append(current)
                    repeat(take) {
                        while (i < n && (d[i] == ' ' || d[i] == ',')) i++
                        val start = i
                        if (i < n && (d[i] == '-' || d[i] == '+')) i++
                        var dot = false
                        while (i < n && (d[i].isDigit() || (d[i] == '.' && !dot))) {
                            if (d[i] == '.') dot = true
                            i++
                        }
                        if (i < n && (d[i] == 'e' || d[i] == 'E')) {
                            i++
                            if (i < n && (d[i] == '-' || d[i] == '+')) i++
                            while (i < n && d[i].isDigit()) i++
                        }
                        require(i > start) { "Número esperado en $start" }
                        coords += d.substring(start, i).toFloat()
                    }
                    // Tras M, los pares que siguen son L.
                    if (current == 'M') current = 'L'
                }
            }
        }
        return SvgGeometry.Path(commands.toString().toCharArray(), coords.toFloatArray())
    }
}
