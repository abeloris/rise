package es.rise.core.data

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import es.rise.core.model.StickerLevels
import es.rise.core.model.StickerSvg
import es.rise.core.model.SvgDoc
import es.rise.core.model.SvgFilter
import es.rise.core.model.SvgGeometry
import es.rise.core.model.SvgGroup
import es.rise.core.model.SvgNode
import es.rise.core.model.SvgShape
import es.rise.core.model.WrapCharacter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** Los personajes del regalo y la proporción de cada dibujo (ancho / alto). */
interface StickerSource {
    suspend fun characters(): List<WrapCharacter>

    suspend fun aspect(file: String): Float?

    /** Deja el dibujo hecho a [widthPx] (para que luego salga sin esperar). */
    suspend fun prepare(file: String, widthPx: Int) {}
}

/** Lo ancho que se dibuja una insignia del Wrap: igual al prepararla que al enseñarla. */
fun badgeRenderWidth(): Int = (android.content.res.Resources.getSystem().displayMetrics.widthPixels * 0.72f).toInt()

/**
 * Los personajes y sus dibujos. Los SVG se leen una vez y se dibujan a mapa de bits al tamaño en que
 * se enseñan (por tramos, para reutilizarlos); se guardan en memoria. Todo fuera del hilo principal.
 */
class StickerImages(private val wrap: WrapRepository) : StickerSource {
    private val lock = Mutex()
    private var characters: List<WrapCharacter>? = null
    private val docs = HashMap<String, SvgDoc?>()
    private val bitmaps = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    override suspend fun characters(): List<WrapCharacter> = lock.withLock {
        characters ?: withContext(Dispatchers.IO) {
            runCatching { wrap.readText(PERSONAJES)?.let(StickerLevels::parse) }.getOrNull().orEmpty()
        }.also { characters = it }
    }

    /** Para cuando llega un regalo nuevo. */
    suspend fun forget() = lock.withLock {
        characters = null
        docs.clear()
        contents.clear()
        bitmaps.evictAll()
    }

    override suspend fun aspect(file: String): Float? = lock.withLock { docLocked(file)?.aspect }

    override suspend fun prepare(file: String, widthPx: Int) {
        bitmap(file, widthPx)
    }

    private suspend fun docLocked(file: String): SvgDoc? {
        if (file in docs) return docs[file]
        val doc = withContext(Dispatchers.Default) { runCatching { wrap.readText(file)?.let(StickerSvg::parse) }.getOrNull() }
        docs[file] = doc
        return doc
    }

    /** El dibujo a unos [widthPx] de ancho (algo más, por tramos). */
    suspend fun bitmap(file: String, widthPx: Int): Bitmap? = lock.withLock {
        val doc = docLocked(file) ?: return@withLock null
        val width = (ceil(max(widthPx, 1) / STEP.toFloat()).toInt() * STEP).coerceAtMost((doc.width * MAX_SCALE).roundToInt())
        val key = "$file@$width"
        bitmaps.get(key) ?: withContext(Dispatchers.Default) { runCatching { StickerRenderer.render(doc, width) }.getOrNull() }
            ?.also { bitmaps.put(key, it) }
    }

    // Dónde está el dibujo dentro de su marco (los cuatro niveles comparten marco, con aire de sobra).
    private val contents = HashMap<String, RectF?>()

    /** Lo que ocupa el dibujo dentro del SVG, en fracciones (0…1); null si no se puede dibujar. */
    private suspend fun contentLocked(file: String): RectF? {
        if (file in contents) return contents[file]
        val doc = docLocked(file)
        val box = doc?.let {
            withContext(Dispatchers.Default) {
                runCatching {
                    val probe = StickerRenderer.render(it, 320)
                    opaqueBounds(probe)?.let { r -> RectF(r.left / probe.width.toFloat(), r.top / probe.height.toFloat(), r.right / probe.width.toFloat(), r.bottom / probe.height.toFloat()) }
                        .also { probe.recycle() }
                }.getOrNull()
            }
        }
        contents[file] = box
        return box
    }

    /** Alto / ancho de lo dibujado (sin el aire del marco). */
    suspend fun contentAspect(file: String): Float? = lock.withLock {
        val doc = docLocked(file) ?: return@withLock null
        val box = contentLocked(file) ?: return@withLock doc.height / doc.width
        (box.height() * doc.height) / (box.width() * doc.width)
    }

    /** El dibujo recortado a lo que ocupa, a unos [widthPx] de ancho. */
    suspend fun trimmedBitmap(file: String, widthPx: Int): Bitmap? {
        val box = lock.withLock { contentLocked(file) } ?: return bitmap(file, widthPx)
        val full = bitmap(file, (widthPx / box.width().coerceAtLeast(0.05f)).roundToInt()) ?: return null
        val key = "$file@trim@${full.width}"
        lock.withLock { bitmaps.get(key) }?.let { return it }
        val l = (box.left * full.width).toInt().coerceIn(0, full.width - 1)
        val t = (box.top * full.height).toInt().coerceIn(0, full.height - 1)
        val w = (box.width() * full.width).roundToInt().coerceIn(1, full.width - l)
        val h = (box.height() * full.height).roundToInt().coerceIn(1, full.height - t)
        return Bitmap.createBitmap(full, l, t, w, h).also { lock.withLock { bitmaps.put(key, it) } }
    }

    /** El rectángulo con algo dibujado (alfa > 8); null si está vacío. */
    private fun opaqueBounds(bitmap: Bitmap): android.graphics.Rect? {
        val w = bitmap.width
        val h = bitmap.height
        val row = IntArray(w)
        var top = -1; var bottom = -1; var left = w; var right = -1
        for (y in 0 until h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            var any = false
            for (x in 0 until w) {
                if ((row[x] ushr 24) > 8) {
                    any = true
                    if (x < left) left = x
                    if (x > right) right = x
                }
            }
            if (any) {
                if (top < 0) top = y
                bottom = y
            }
        }
        if (top < 0) return null
        return android.graphics.Rect(left, top, right + 1, bottom + 1)
    }

    companion object {
        const val PERSONAJES = "personajes.json"
        private const val STEP = 160
        private const val MAX_SCALE = 2.5f
    }
}

/** Dibuja un [SvgDoc] con el Canvas de Android (por software: así valen los desenfoques). */
object StickerRenderer {
    fun render(doc: SvgDoc, widthPx: Int): Bitmap {
        val scale = widthPx / doc.width
        val heightPx = max(1, (doc.height * scale).roundToInt())
        val content = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(content)
        canvas.scale(scale, scale)
        canvas.translate(-doc.x, -doc.y)
        val drawer = Drawer(doc)
        // El borde de pegatina va en el grupo de fuera: se dibuja dentro y luego se le pone el borde.
        val outline = doc.nodes.singleOrNull()?.let { it as? SvgGroup }?.filter?.let { doc.filters[it] } as? SvgFilter.Outline
        doc.nodes.forEach { drawer.node(canvas, it, roundCaps = false, roundJoins = false) }
        if (outline == null) return content
        return withOutline(content, outline, scale).also { content.recycle() }
    }

    private fun withOutline(content: Bitmap, outline: SvgFilter.Outline, scale: Float): Bitmap {
        val offset = IntArray(2)
        val blur = Paint().apply { maskFilter = BlurMaskFilter(radius(outline.sigma * scale), BlurMaskFilter.Blur.NORMAL) }
        val alpha = content.extractAlpha(blur, offset)
        val out = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val r = (outline.color shr 16 and 0xFF).toFloat()
        val g = (outline.color shr 8 and 0xFF).toFloat()
        val b = (outline.color and 0xFF).toFloat()
        val a = (outline.color ushr 24) / 255f
        // Como feComponentTransfer: alfa × slope + intercept, y el color del borde.
        val threshold = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            color = android.graphics.Color.WHITE
            colorFilter = ColorMatrixColorFilter(
                floatArrayOf(
                    0f, 0f, 0f, 0f, r,
                    0f, 0f, 0f, 0f, g,
                    0f, 0f, 0f, 0f, b,
                    0f, 0f, 0f, outline.slope * a, outline.intercept * 255f * a,
                ),
            )
        }
        canvas.drawBitmap(alpha, offset[0].toFloat(), offset[1].toFloat(), threshold)
        alpha.recycle()
        canvas.drawBitmap(content, 0f, 0f, null)
        return out
    }

    /** Android pide un radio; SVG da la desviación (sigma ≈ 0,57735 × radio + 0,5). */
    private fun radius(sigma: Float) = max(0.1f, (sigma - 0.5f) / 0.57735f)

    private class Drawer(val doc: SvgDoc) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val blurs = HashMap<String, BlurMaskFilter?>()
        private val clips = HashMap<String, Path>()
        private val values = FloatArray(9)
        private val oval = RectF()

        fun node(canvas: Canvas, node: SvgNode, roundCaps: Boolean, roundJoins: Boolean) {
            when (node) {
                is SvgGroup -> {
                    canvas.save()
                    node.transform?.let { concat(canvas, it) }
                    node.clip?.let { id -> clip(id)?.let(canvas::clipPath) }
                    val caps = node.roundCaps ?: roundCaps
                    val joins = node.roundJoins ?: roundJoins
                    node.children.forEach { node(canvas, it, caps, joins) }
                    canvas.restore()
                }
                is SvgShape -> shape(canvas, node, roundCaps, roundJoins)
            }
        }

        private fun shape(canvas: Canvas, shape: SvgShape, roundCaps: Boolean, roundJoins: Boolean) {
            if (shape.fill == null && shape.stroke == null) return
            if (shape.transform != null) {
                canvas.save()
                concat(canvas, shape.transform)
            }
            val blur = shape.filter?.let { id ->
                blurs.getOrPut(id) { (doc.filters[id] as? SvgFilter.Blur)?.let { BlurMaskFilter(radius(it.sigma), BlurMaskFilter.Blur.NORMAL) } }
            }
            val geometry = shape.geometry
            val path = (geometry as? SvgGeometry.Path)?.let(::toPath)
            shape.fill?.let { color ->
                fill.color = color
                fill.maskFilter = blur
                draw(canvas, geometry, path, fill)
            }
            shape.stroke?.let { color ->
                stroke.color = color
                stroke.strokeWidth = shape.strokeWidth
                stroke.strokeCap = if (roundCaps) Paint.Cap.ROUND else Paint.Cap.BUTT
                stroke.strokeJoin = if (roundJoins) Paint.Join.ROUND else Paint.Join.MITER
                stroke.maskFilter = blur
                draw(canvas, geometry, path, stroke)
            }
            if (shape.transform != null) canvas.restore()
        }

        private fun draw(canvas: Canvas, geometry: SvgGeometry, path: Path?, paint: Paint) {
            when (geometry) {
                is SvgGeometry.Ellipse -> {
                    oval.set(geometry.cx - geometry.rx, geometry.cy - geometry.ry, geometry.cx + geometry.rx, geometry.cy + geometry.ry)
                    canvas.drawOval(oval, paint)
                }
                is SvgGeometry.Path -> canvas.drawPath(path!!, paint)
            }
        }

        private fun clip(id: String): Path? = clips[id] ?: doc.clips[id]?.let { shapes ->
            Path().apply {
                shapes.forEach { s ->
                    val part = when (val g = s.geometry) {
                        is SvgGeometry.Path -> toPath(g)
                        is SvgGeometry.Ellipse -> Path().apply { addOval(g.cx - g.rx, g.cy - g.ry, g.cx + g.rx, g.cy + g.ry, Path.Direction.CW) }
                    }
                    s.transform?.let { part.transform(matrixOf(it)) }
                    addPath(part)
                }
            }.also { clips[id] = it }
        }

        private fun concat(canvas: Canvas, t: FloatArray) = canvas.concat(matrixOf(t))

        private fun matrixOf(t: FloatArray): Matrix {
            values[0] = t[0]; values[1] = t[2]; values[2] = t[4]
            values[3] = t[1]; values[4] = t[3]; values[5] = t[5]
            values[6] = 0f; values[7] = 0f; values[8] = 1f
            return Matrix().apply { setValues(values) }
        }

        private fun toPath(p: SvgGeometry.Path): Path {
            val path = Path()
            val c = p.coords
            var i = 0
            for (cmd in p.commands) {
                when (cmd) {
                    'M' -> { path.moveTo(c[i], c[i + 1]); i += 2 }
                    'L' -> { path.lineTo(c[i], c[i + 1]); i += 2 }
                    'C' -> { path.cubicTo(c[i], c[i + 1], c[i + 2], c[i + 3], c[i + 4], c[i + 5]); i += 6 }
                    'Q' -> { path.quadTo(c[i], c[i + 1], c[i + 2], c[i + 3]); i += 4 }
                    'Z' -> path.close()
                }
            }
            return path
        }
    }
}
