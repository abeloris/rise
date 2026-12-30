package es.rise.core.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import es.rise.core.model.GalleryDates
import es.rise.core.model.PlanWithProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Colores (ARGB) para las imágenes que salen de la app: los de Ajustes y el de la categoría. */
data class ExportStyle(val tint: Int, val paper: Int, val ink: Int, val camera: Boolean = false)

/** Lo que sale de la app hacia otras: tarjetas para compartir y fotos para la galería. */
class PlanExports(
    private val context: Context,
    private val media: MediaFiles,
    private val images: PlanImages = PlanImages(context),
    private val dumpImages: DumpImages = DumpImages(context, images),
) {
    private val shareDir: File get() = File(context.cacheDir, "share").apply { mkdirs() }

    /**
     * Las imágenes para compartir (invitar o enseñar un recuerdo): las fotos elegidas, con la
     * fecha impresa si se quiere, o como polaroids. Sin fotos, una tarjeta con el título. Las
     * fotos que no hay que tocar se mandan tal cual, sin recomprimir.
     */
    suspend fun forSharing(
        item: PlanWithProgress,
        photos: List<String>,
        date: String?,
        polaroid: Boolean,
        style: ExportStyle,
    ): List<File> = withContext(Dispatchers.IO) {
        shareDir.listFiles()?.forEach { it.delete() }
        val caption = listOfNotNull(item.plan.title, date).joinToString("  ·  ")
        if (photos.isEmpty()) {
            val image = if (polaroid) {
                images.polaroid(null, item.plan.title, style.tint, style.paper, style.ink)
            } else {
                images.card(item.plan.title, date, style.tint)
            }
            return@withContext listOf(writeJpeg(image, File(shareDir, "rise.jpg")))
        }
        photos.mapIndexedNotNull { index, name ->
            val source = media.file(name)
            if (!MediaFiles.isSafeName(name) || !source.isFile) return@mapIndexedNotNull null
            if (!polaroid && date == null) return@mapIndexedNotNull source
            val photo = images.loadPhoto(source) ?: return@mapIndexedNotNull null
            val image = if (polaroid) {
                images.polaroid(photo, caption, style.tint, style.paper, style.ink)
            } else {
                images.stamp(photo, date!!, style.camera)
            }
            photo.recycle()
            writeJpeg(image, File(shareDir, "rise-${index + 1}.jpg"))
        }
    }

    /**
     * Guarda las fotos del plan en la galería (Imágenes/Rise), tal cual o como polaroids, con la
     * fecha del plan en el EXIF (DateTimeOriginal) y en MediaStore (DATE_TAKEN): así Google Fotos
     * y las demás galerías las colocan en su día y no en el de hoy. Devuelve cuántas ha guardado.
     */
    suspend fun saveToGallery(item: PlanWithProgress, polaroids: Boolean, style: ExportStyle): Int = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "gallery").apply { mkdirs() }.let { File(it, "foto.jpg") }
        var saved = 0
        GalleryDates.entries(item).forEachIndexed { index, entry ->
            val source = media.file(entry.name)
            if (!MediaFiles.isSafeName(entry.name) || !source.isFile) return@forEachIndexed
            val ok = runCatching {
                prepare(source, temp, polaroids, item.plan.title, style) && run {
                    writeDate(temp, entry.takenAt)
                    insert(temp, fileName(item.plan.title, entry.takenAt, index + 1), entry.takenAt)
                }
            }.getOrDefault(false)
            if (ok) saved++
        }
        temp.delete()
        saved
    }

    /** Las imágenes de un dump, listas para compartir (en la caché; se borran en la siguiente vez). */
    suspend fun dumpForSharing(spec: DumpSpec): List<File> = withContext(Dispatchers.IO) {
        shareDir.listFiles()?.forEach { it.delete() }
        val files = ArrayList<File>()
        dumpImages.render(spec) { index, page -> files += writeJpeg(page, File(shareDir, "dump-${index + 1}.jpg"), quality = 94) }
        files
    }

    /** Guarda el dump en la galería (Imágenes/Rise). Devuelve cuántas imágenes ha guardado. */
    suspend fun saveDumpToGallery(spec: DumpSpec): Int = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "gallery").apply { mkdirs() }.let { File(it, "dump.jpg") }
        var saved = 0
        val now = System.currentTimeMillis()
        val slug = slug(spec.title)
        dumpImages.render(spec) { index, page ->
            val ok = runCatching {
                writeJpeg(page, temp, quality = 94)
                insert(temp, "dump_${slug}_${index + 1}.jpg", now)
            }.getOrDefault(false)
            if (ok) saved++
        }
        temp.delete()
        saved
    }

    /** La vista previa: pequeñas, para enseñarlas en la pantalla. */
    suspend fun dumpPreview(spec: DumpSpec, scale: Float = 0.3f): List<Bitmap> = withContext(Dispatchers.Default) {
        val pages = ArrayList<Bitmap>()
        dumpImages.render(spec, scale) { _, page -> pages += page }
        pages
    }

    /** Deja en [target] un JPEG: el original si ya lo es (sin recomprimir) o uno nuevo. */
    private fun prepare(source: File, target: File, polaroid: Boolean, caption: String, style: ExportStyle): Boolean {
        if (polaroid) {
            val photo = images.loadPhoto(source) ?: return false
            val card = images.polaroid(photo, caption, style.tint, style.paper, style.ink)
            photo.recycle()
            writeJpeg(card, target)
            return true
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        if (bounds.outMimeType == "image/jpeg") {
            source.copyTo(target, overwrite = true)
            return true
        }
        val photo = images.loadPhoto(source, 4096) ?: return false
        writeJpeg(photo, target, quality = 95)
        return true
    }

    private fun writeJpeg(bitmap: Bitmap, target: File, quality: Int = 92): File {
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        bitmap.recycle()
        return target
    }

    private fun writeDate(file: File, millis: Long) {
        val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        val date = time.format(EXIF_DATE)
        val offset = time.format(EXIF_OFFSET)
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, date)
            setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, date)
            setAttribute(ExifInterface.TAG_DATETIME, date)
            setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, offset)
            setAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED, offset)
            setAttribute(ExifInterface.TAG_OFFSET_TIME, offset)
            saveAttributes()
        }
    }

    private fun insert(file: File, name: String, takenAt: Long): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, takenAt)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                // Android 8 y 9: con el permiso de escritura, la ruta se da a mano.
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), ALBUM).apply { mkdirs() }
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, File(dir, name).path)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
            true
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            false
        }
    }

    /** "Rise_20250701_aquel-viaje_1.jpg". */
    private fun fileName(title: String, takenAt: Long, number: Int): String {
        val day = Instant.ofEpochMilli(takenAt).atZone(ZoneId.systemDefault()).format(FILE_DATE)
        return "Rise_${day}_${slug(title)}_$number.jpg"
    }

    private fun slug(title: String) = java.text.Normalizer.normalize(title.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(40)
        .ifEmpty { "plan" }

    private companion object {
        const val ALBUM = "Rise"
        val EXIF_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.ROOT)
        val EXIF_OFFSET: DateTimeFormatter = DateTimeFormatter.ofPattern("xxx", Locale.ROOT)
        val FILE_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT)
    }
}
