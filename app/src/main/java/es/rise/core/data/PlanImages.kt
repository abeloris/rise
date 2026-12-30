package es.rise.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import es.rise.R
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Imágenes hechas a partir de un plan, para sacarlas de la app: la polaroid (para la galería o
 * para compartir un recuerdo) y la tarjeta de invitación (para mandar por WhatsApp o cualquier
 * otra app). Se dibujan con el Canvas de Android, sin Compose, para poder hacerlas en segundo plano.
 */
class PlanImages(private val context: Context) {
    private val font: Typeface = CanvasKit.font(context)

    /** La foto tal y como se ve (girada según su EXIF), reducida a unos [maxSide] píxeles. */
    fun loadPhoto(file: File, maxSide: Int = 2048): Bitmap? = CanvasKit.loadPhoto(file, maxSide)

    /** Polaroid: foto cuadrada sobre el papel elegido, con el pie escrito abajo. */
    fun polaroid(photo: Bitmap?, caption: String, placeholder: Int = 0xFF1D2C38.toInt(), paper: Int = PAPER, ink: Int = INK): Bitmap {
        val width = 1200
        val margin = 60
        val photoSide = width - margin * 2
        val bottom = 230
        val bitmap = Bitmap.createBitmap(width, margin + photoSide + bottom, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(paper)
        val target = Rect(margin, margin, margin + photoSide, margin + photoSide)
        if (photo != null) {
            CanvasKit.drawCropped(canvas, photo, RectF(target))
        } else {
            canvas.drawRect(target, Paint().apply { color = placeholder })
            CanvasKit.drawText(canvas, caption, target.left + 60f, target.centerY() - 80f, target.width() - 120, 84f, 0xF2FFFFFF.toInt(), font, weight = 800, maxLines = 3, center = true)
        }
        if (photo != null) {
            CanvasKit.drawText(canvas, caption, margin.toFloat() + 10, (margin + photoSide + 70).toFloat(), photoSide - 20, 58f, ink, font, italic = true, maxLines = 1)
        }
        return bitmap
    }

    /**
     * Tarjeta para un plan sin fotos: el título en grande sobre el color de la categoría y, si se
     * quiere, la fecha. Formato 4:5, el que mejor se ve en los chats. Sin mensajes: eso lo escribe
     * cada uno en su app.
     */
    fun card(title: String, date: String?, tint: Int): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val background = Paint().apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), tint, 0xFF141210.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), background)
        // Rayas suaves, como en el Wrap.
        val stripe = Paint().apply { color = 0x0FFFFFFF }
        var x = -height.toFloat()
        while (x < width) {
            canvas.save()
            canvas.rotate(-30f, width / 2f, height / 2f)
            canvas.drawRect(x, -height.toFloat(), x + 60f, height * 2f, stripe)
            canvas.restore()
            x += 160f
        }
        CanvasKit.drawText(canvas, title, 90f, 420f, width - 180, 110f, CREAM, font, weight = 800, maxLines = 4, center = true)
        if (!date.isNullOrBlank()) CanvasKit.drawText(canvas, date, 90f, height - 240f, width - 180, 52f, 0xD9FFF4E4.toInt(), font, maxLines = 1, center = true)
        return bitmap
    }

    /**
     * La foto con la fecha impresa en una esquina. [camera]: naranja y con brillo, como las
     * cámaras de carrete; si no, en una píldora oscura discreta.
     */
    fun stamp(photo: Bitmap, date: String, camera: Boolean): Bitmap {
        val bitmap = photo.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bitmap)
        val side = min(bitmap.width, bitmap.height)
        val size = side * 0.045f
        val margin = side * 0.04f
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = if (camera) Typeface.MONOSPACE else Typeface.create(font, Typeface.BOLD)
        }
        val textWidth = paint.measureText(date)
        if (camera) {
            paint.color = 0xFFFF9A3C.toInt()
            paint.setShadowLayer(size * 0.35f, 0f, 0f, 0xCCFF5A00.toInt())
            canvas.drawText(date, bitmap.width - margin - textWidth, bitmap.height - margin, paint)
        } else {
            val padX = size * 0.7f
            val padY = size * 0.45f
            val rect = RectF(margin, bitmap.height - margin - size - padY * 2, margin + textWidth + padX * 2, bitmap.height - margin)
            canvas.drawRoundRect(rect, rect.height() / 2, rect.height() / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() })
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawText(date, rect.left + padX, rect.bottom - padY - paint.descent() * 0.6f, paint)
        }
        return bitmap
    }

    private companion object {
        const val PAPER = 0xFFF1EDE6.toInt()
        const val INK = 0xFF2A2622.toInt()
        const val CREAM = 0xFFFFF4E4.toInt()
    }
}
