package es.rise.core.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import es.rise.core.model.Dates
import es.rise.core.model.PhotoDate
import es.rise.core.model.PhotoDateSource
import es.rise.core.model.PhotoDates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Cuándo se hizo una foto, por orden: lo que guarda la foto (EXIF), lo que apunta la galería,
 * la fecha del nombre y, al final, la del archivo. La del nombre va antes que la del archivo
 * porque la del archivo suele cambiar al copiarla o al recibirla, y el nombre no.
 */
class PhotoDateReader(context: Context) {
    private val resolver = context.applicationContext.contentResolver

    suspend fun read(uri: Uri): PhotoDate? = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val name = query(uri, OpenableColumns.DISPLAY_NAME)?.let { it as? String }
        fromExif(uri, today)?.let { return@withContext PhotoDate(it, PhotoDateSource.CAMARA, name) }
        millis(uri, MediaStore.MediaColumns.DATE_TAKEN, 1)?.let { return@withContext PhotoDate(it, PhotoDateSource.GALERIA, name) }
        PhotoDates.fromFileName(name, today)?.let { return@withContext PhotoDate(it, PhotoDateSource.NOMBRE, name) }
        // DATE_MODIFIED va en segundos.
        millis(uri, MediaStore.MediaColumns.DATE_MODIFIED, 1000)?.let { return@withContext PhotoDate(it, PhotoDateSource.ARCHIVO, name) }
        null
    }

    private fun fromExif(uri: Uri, today: LocalDate): LocalDate? = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val exif = ExifInterface(input)
            listOf(ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED, ExifInterface.TAG_DATETIME)
                .firstNotNullOfOrNull { PhotoDates.fromExif(exif.getAttribute(it), today) }
        }
    }.getOrNull()

    private fun millis(uri: Uri, column: String, factor: Long): LocalDate? {
        val value = (query(uri, column) as? Long)?.takeIf { it > 0 } ?: return null
        return Dates.dateOf(value * factor).takeIf { PhotoDates.plausible(it) }
    }

    /** Una columna de la foto; null si el que la da (el selector de fotos, una app…) no la tiene. */
    private fun query(uri: Uri, column: String): Any? = runCatching {
        resolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(column).takeIf { it >= 0 } ?: return@use null
            when {
                cursor.isNull(index) -> null
                column == OpenableColumns.DISPLAY_NAME -> cursor.getString(index)
                else -> cursor.getLong(index)
            }
        }
    }.getOrNull()
}
