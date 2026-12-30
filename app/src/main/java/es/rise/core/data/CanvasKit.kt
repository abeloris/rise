package es.rise.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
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

/** Lo común para dibujar con el Canvas de Android (imágenes para compartir, dumps y el widget). */
object CanvasKit {
    fun font(context: Context): Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.roboto_flex) }.getOrNull() ?: Typeface.DEFAULT

    /** La foto tal y como se ve (girada según su EXIF), reducida a unos [maxSide] píxeles. */
    fun loadPhoto(file: File, maxSide: Int = 2048): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val rotation = runCatching { ExifInterface(file).rotationDegrees }.getOrDefault(0)
        if (rotation == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    /** La foto recortada del centro para llenar [target]; sin foto, [empty]. */
    fun drawCropped(canvas: Canvas, photo: Bitmap?, target: RectF, empty: Int = 0xFF2A2522.toInt()) {
        if (photo == null) {
            canvas.drawRect(target, Paint().apply { color = empty })
            return
        }
        val ratio = target.width() / target.height()
        val (sw, sh) = if (photo.width / photo.height.toFloat() > ratio) (photo.height * ratio).toInt() to photo.height
        else photo.width to (photo.width / ratio).toInt()
        val source = Rect((photo.width - sw) / 2, (photo.height - sh) / 2, (photo.width + sw) / 2, (photo.height + sh) / 2)
        canvas.drawBitmap(photo, source, target, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    /** Texto en un ancho dado, con puntos suspensivos si no cabe. [weight]: 400 normal, 700 negrita. */
    fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Int,
        size: Float,
        color: Int,
        font: Typeface,
        weight: Int = 400,
        italic: Boolean = false,
        center: Boolean = false,
        maxLines: Int = 2,
    ) {
        if (text.isBlank() || width <= 0) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(font, weight, italic)
            else Typeface.create(font, if (weight >= 600 && italic) Typeface.BOLD_ITALIC else if (weight >= 600) Typeface.BOLD else if (italic) Typeface.ITALIC else Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
