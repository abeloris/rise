package es.rise.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import es.rise.R
import es.rise.core.model.DumpFormat
import es.rise.core.model.DumpLayout
import java.io.File
import kotlin.math.min

/** Una foto del dump con su pie (solo se escribe si no es "solo las fotos"). */
data class DumpShot(val file: File, val caption: String)

/**
 * Lo que hay que dibujar. [clean]: solo las fotos, a sangre y con una raya fina entre ellas, sin
 * títulos ni marcos (que no se note de qué app sale). Si no, polaroids con el papel del corcho
 * sobre un fondo oscuro de puntos y el periodo arriba.
 */
data class DumpSpec(
    val shots: List<DumpShot>,
    val format: DumpFormat,
    val clean: Boolean,
    val title: String,
    val paper: Int,
    val ink: Int,
)

/** Las imágenes de un dump, con el Canvas de Android (en segundo plano, sin Compose). */
class DumpImages(context: Context, private val images: PlanImages = PlanImages(context)) {
    private val font: Typeface = CanvasKit.font(context)

    /**
     * Dibuja cada imagen y se la pasa a [onPage] (que debe guardarla o usarla y soltarla: a tamaño
     * real cada una pesa varios MB). [scale] < 1 para la vista previa.
     */
    fun render(spec: DumpSpec, scale: Float = 1f, onPage: (index: Int, page: Bitmap) -> Unit) {
        val counts = DumpLayout.split(spec.shots.size, DumpLayout.perPage(spec.format, spec.clean))
        val photoSide = if (scale < 1f) 480 else 1600
        var start = 0
        counts.forEachIndexed { index, count ->
            val shots = spec.shots.subList(start, start + count)
            start += count
            val w = (spec.format.width * scale).toInt()
            val h = (spec.format.height * scale).toInt()
            val page = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(page)
            canvas.scale(scale, scale)
            val photos = shots.map { images.loadPhoto(it.file, photoSide) }
            if (spec.clean) clean(canvas, spec.format, photos) else corcho(canvas, spec, shots, photos, first = index == 0)
            photos.forEach { it?.recycle() }
            onPage(index, page)
        }
    }

    /** Solo las fotos: llenan la imagen, separadas por una raya fina. */
    private fun clean(canvas: Canvas, format: DumpFormat, photos: List<Bitmap?>) {
        val w = format.width.toFloat()
        val h = format.height.toFloat()
        canvas.drawColor(BLACK)
        val gap = 6f
        val rows = DumpLayout.rows(photos.size)
        val rowH = (h - gap * (rows.size - 1)) / rows.size
        var i = 0
        rows.forEachIndexed { r, cols ->
            val cellW = (w - gap * (cols - 1)) / cols
            repeat(cols) { c ->
                val left = c * (cellW + gap)
                val top = r * (rowH + gap)
                CanvasKit.drawCropped(canvas, photos[i++], RectF(left, top, left + cellW, top + rowH))
            }
        }
    }

    /** Como el corcho: polaroids un poco torcidas sobre fondo oscuro de puntos, y el periodo arriba. */
    private fun corcho(canvas: Canvas, spec: DumpSpec, shots: List<DumpShot>, photos: List<Bitmap?>, first: Boolean) {
        val w = spec.format.width.toFloat()
        val h = spec.format.height.toFloat()
        canvas.drawColor(BOARD)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
        var y = 30f
        while (y < h) {
            var x = 30f
            while (x < w) {
                canvas.drawCircle(x, y, 2.6f, dot)
                x += 60f
            }
            y += 60f
        }
        val story = spec.format == DumpFormat.HISTORIA
        // En las historias, Instagram tapa arriba y abajo: el título y las fotos van más adentro.
        val top = if (story) 250f else 70f
        if (story || first) {
            CanvasKit.drawText(canvas, spec.title, 80f, top, (w - 160).toInt(), if (story) 92f else 56f, CREAM, font, weight = 700, center = true)
        }
        val areaTop = top + if (story) 170f else 110f
        val areaBottom = h - if (story) 330f else 70f
        val count = photos.size
        val tilts = floatArrayOf(-3f, 2.5f, 2f, -2.5f)
        when {
            count == 1 -> {
                val width = min(w * 0.76f, (areaBottom - areaTop) / 1.18f)
                polaroid(canvas, photos[0], shots[0].caption, w / 2, (areaTop + areaBottom) / 2, width, -2f, spec)
            }
            count == 2 -> {
                val cellH = (areaBottom - areaTop) / 2
                val width = min(w * 0.58f, cellH / 1.2f)
                polaroid(canvas, photos[0], shots[0].caption, w * 0.42f, areaTop + cellH / 2, width, -3f, spec)
                polaroid(canvas, photos[1], shots[1].caption, w * 0.58f, areaTop + cellH * 1.5f, width, 2.5f, spec)
            }
            else -> {
                val rows = (count + 1) / 2
                val cellH = (areaBottom - areaTop) / rows
                val width = min(w * 0.42f, cellH / 1.2f)
                photos.forEachIndexed { i, photo ->
                    val row = i / 2
                    val alone = i == count - 1 && count % 2 == 1
                    val cx = if (alone) w / 2 else if (i % 2 == 0) w * 0.28f else w * 0.72f
                    polaroid(canvas, photo, shots[i].caption, cx, areaTop + cellH * (row + 0.5f), width, tilts[i % tilts.size], spec)
                }
            }
        }
    }

    private fun polaroid(canvas: Canvas, photo: Bitmap?, caption: String, cx: Float, cy: Float, width: Float, tilt: Float, spec: DumpSpec) {
        val margin = width * 0.06f
        val side = width - margin * 2
        val height = margin + side + width * 0.17f
        canvas.save()
        canvas.rotate(tilt, cx, cy)
        val left = cx - width / 2
        val top = cy - height / 2
        val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.paper }
        canvas.drawRoundRect(RectF(left, top, left + width, top + height), width * 0.03f, width * 0.03f, paper)
        CanvasKit.drawCropped(canvas, photo, RectF(left + margin, top + margin, left + margin + side, top + margin + side))
        CanvasKit.drawText(canvas, caption, left + margin, top + margin + side + width * 0.04f, side.toInt(), width * 0.065f, spec.ink, font, weight = 500, maxLines = 1)
        canvas.restore()
    }

    private companion object {
        const val BLACK = 0xFF0B0B0B.toInt()
        const val BOARD = 0xFF16120F.toInt()
        const val CREAM = 0xFFFFF4E4.toInt()
    }
}
