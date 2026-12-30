package es.rise.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import es.rise.core.data.CanvasKit
import es.rise.core.designsystem.component.tiltOf
import es.rise.core.model.CaptionStyle
import es.rise.core.model.CorchoBackground
import es.rise.core.model.PinStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Una pieza del widget: con foto, una polaroid; sin foto, una nota (como en el corcho). */
internal class WidgetPiece(val id: String, val title: String, val photo: Bitmap?, val date: String?, val note: String)

/** Cómo es el corcho según Ajustes, ya en colores (ARGB). */
internal class WidgetLook(
    val background: CorchoBackground,
    val base: Int,
    val dots: Int,
    val paper: Int,
    val ink: Int,
    val accent: Int,
    val metal: Int,
    val text: Int,
    val pin: PinStyle,
    val caption: CaptionStyle,
    val tilted: Boolean,
    val font: Typeface,
)

/**
 * El widget del corcho dibujado como una imagen, con las mismas medidas que las piezas del corcho
 * (`PaperPiece`: 168 dp de ancho, esquinas 16/10 dp, chincheta de 16 dp…), escaladas al hueco.
 * Glance no sabe girar ni recortar, así que es la única forma de que se parezca de verdad.
 */
internal object CorchoWidgetImage {
    private const val PIECE_DP = 168f

    fun render(pieces: List<WidgetPiece>, look: WidgetLook, widthPx: Int, heightPx: Int, density: Float, empty: String): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val dp = density
        // Las esquinas del widget (Glance solo las redondea desde Android 12).
        canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w, h), 24 * dp, 24 * dp, Path.Direction.CW) })
        board(canvas, look, w, h, dp)
        if (pieces.isEmpty()) {
            text(canvas, empty, 20 * dp, h / 2 - 10 * dp, (w - 40 * dp).toInt(), 14 * dp, look.text, look.font, center = true)
            return bitmap
        }
        val margin = 12 * dp
        val gap = 10 * dp
        val shown = pieces.take(3)
        // En fila o en dos filas: lo que deje las piezas más grandes (en un widget cuadrado, dos filas).
        fun pieceWidth(cols: Int): Float {
            val rows = (shown.size + cols - 1) / cols
            val byWidth = (w - margin * 2 - gap * (cols - 1)) / cols
            val byHeight = ((h - margin * 2 - gap * (rows - 1)) / rows - 6 * dp) / 1.24f
            return min(byWidth, byHeight)
        }
        val cols = (1..shown.size).maxBy { pieceWidth(it) }
        val rows = (shown.size + cols - 1) / cols
        val pw = pieceWidth(cols)
        val rowH = (h - margin * 2) / rows
        shown.chunked(cols).forEachIndexed { r, row ->
            val total = pw * row.size + gap * (row.size - 1)
            var x = (w - total) / 2
            row.forEach { piece ->
                drawPiece(canvas, piece, look, x, margin + rowH * (r + 0.5f), pw, if (look.tilted) tiltOf(piece.id) else 0f)
                x += pw + gap
            }
        }
        return bitmap
    }

    /** El fondo, como `corkBackground` (siempre en oscuro: los widgets van oscuros). */
    private fun board(canvas: Canvas, look: WidgetLook, w: Float, h: Float, dp: Float) {
        val random = Random(7)
        val count = (w * h / 900f).toInt().coerceIn(500, 6000)
        fun points(n: Int, color: Int, alpha: Float, stroke: Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.alpha = (alpha * 255).toInt(); strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
            val pts = FloatArray(n * 2) { if (it % 2 == 0) random.nextFloat() * w else random.nextFloat() * h }
            canvas.drawPoints(pts, paint)
        }
        fun gradient(from: Int, to: Int) {
            canvas.drawRect(0f, 0f, w, h, Paint().apply { shader = RadialGradient(w / 2, h * 0.35f, maxOf(w, h), from, to, Shader.TileMode.CLAMP) })
        }
        when (look.background) {
            CorchoBackground.TEMA -> {
                gradient(0xFF1A1511.toInt(), 0xFF0B0A09.toInt())
                points(count, 0xFFC8A27A.toInt(), 0.06f, 2.2f)
                points(count, 0xFF000000.toInt(), 0.35f, 2.6f)
            }
            CorchoBackground.CORCHO -> {
                gradient(0xFF6E5237.toInt(), 0xFF4A3624.toInt())
                points(count * 2, 0xFFF0D2A6.toInt(), 0.18f, 3f)
                points(count * 2, 0xFF3A2614.toInt(), 0.45f, 3.2f)
            }
            CorchoBackground.PUNTOS -> {
                canvas.drawColor(look.base)
                val step = 22 * dp
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.dots; strokeWidth = 2 * dp; strokeCap = Paint.Cap.ROUND }
                var y = step / 2
                while (y < h) {
                    var x = step / 2
                    while (x < w) { canvas.drawPoint(x, y, paint); x += step }
                    y += step
                }
            }
            CorchoBackground.LISO -> canvas.drawColor(look.base)
        }
    }

    private fun drawPiece(canvas: Canvas, piece: WidgetPiece, look: WidgetLook, left: Float, cy: Float, width: Float, tilt: Float) {
        val u = width / PIECE_DP
        val pad = 8 * u
        val footer = footerText(piece, look)
        val footerH = if (footer.isNotEmpty()) 30 * u else 6 * u
        val contentH = if (piece.photo != null) width - pad * 2 else width * 0.9f
        val height = pad + contentH + footerH
        val top = cy - height / 2 + 3 * u
        canvas.save()
        canvas.rotate(tilt, left + width / 2, cy)
        val paper = RectF(left, top, left + width, top + height)
        canvas.drawRoundRect(paper, 16 * u, 16 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.paper })
        val inner = RectF(left + pad, top + pad, left + width - pad, top + pad + contentH)
        if (piece.photo != null) {
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(inner, 10 * u, 10 * u, Path.Direction.CW) })
            CanvasKit.drawCropped(canvas, piece.photo, inner)
            canvas.restore()
        } else {
            // Nota: unas comillas del color de acento y el texto («lo mejor fue», el porqué o el título).
            text(canvas, "“", inner.left, inner.top - 6 * u, inner.width().toInt(), 34 * u, look.accent, look.font, bold = true, maxLines = 1)
            text(canvas, piece.note, inner.left, inner.top + 28 * u, inner.width().toInt(), if (piece.note.length <= 60) 19 * u else 16 * u, look.ink, look.font, bold = true, maxLines = 5)
        }
        if (footer.isNotEmpty()) {
            text(canvas, footer, inner.left + 2 * u, inner.bottom + 8 * u, (inner.width() - 4 * u).toInt(), 13 * u, look.ink, look.font, bold = true, maxLines = 1)
        }
        fastener(canvas, look, left + width / 2, top, u)
        canvas.restore()
    }

    /** El pie, como `PieceFooter`: título, fecha o las dos cosas, según Ajustes. */
    private fun footerText(piece: WidgetPiece, look: WidgetLook): String {
        val showTitle = piece.photo != null || piece.note != piece.title
        val title = piece.title.takeIf { showTitle && look.caption != CaptionStyle.FECHA && look.caption != CaptionStyle.NADA }
        val date = piece.date.takeIf { look.caption == CaptionStyle.TITULO_FECHA || look.caption == CaptionStyle.FECHA }
        return listOfNotNull(title, date).joinToString("  ·  ")
    }

    /** Chincheta (la forma Cookie de 6 lados, del acento), cinta o clip, arriba en el centro. */
    private fun fastener(canvas: Canvas, look: WidgetLook, cx: Float, top: Float, u: Float) {
        when (look.pin) {
            PinStyle.CHINCHETA -> {
                val r = 8 * u
                val path = Path()
                val steps = 72
                for (i in 0..steps) {
                    val a = 2 * PI * i / steps
                    val rr = r * (0.9f + 0.1f * cos(6 * a).toFloat())
                    val px = cx + rr * cos(a).toFloat()
                    val py = top + rr * sin(a).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.accent })
            }
            PinStyle.CINTA -> {
                canvas.save()
                canvas.rotate(-4f, cx, top)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.accent; alpha = (0.55f * 255).toInt() }
                canvas.drawRoundRect(RectF(cx - 29 * u, top - 9 * u, cx + 29 * u, top + 9 * u), 4 * u, 4 * u, paint)
                canvas.restore()
            }
            PinStyle.CLIP -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = look.metal; style = Paint.Style.STROKE; strokeWidth = 1.8f * u }
                val outer = RectF(cx - 6 * u, top - 12 * u, cx + 6 * u, top + 18 * u)
                canvas.drawRoundRect(outer, 6 * u, 6 * u, paint)
                val inner = RectF(outer.left + 3 * u, outer.top + 3 * u, outer.right - 3 * u, outer.top + 3 * u + outer.height() * 0.7f)
                canvas.drawRoundRect(inner, inner.width() / 2, inner.width() / 2, paint)
            }
            PinStyle.NINGUNA -> Unit
        }
    }

    private fun text(
        canvas: Canvas, value: String, x: Float, y: Float, width: Int, size: Float, color: Int, font: Typeface,
        center: Boolean = false, bold: Boolean = false, maxLines: Int = 2,
    ) = CanvasKit.drawText(canvas, value, x, y, width, size, color, font, weight = if (bold) 600 else 400, center = center, maxLines = maxLines)
}
