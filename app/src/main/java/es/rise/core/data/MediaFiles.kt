package es.rise.core.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import es.rise.core.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Las fotos y vídeos elegidos se copian aquí, así no dependen de la galería. */
class MediaFiles(private val context: Context) {
    val dir: File get() = File(context.filesDir, DIR).apply { mkdirs() }

    fun file(name: String): File = File(dir, name)

    /** Alto / ancho de una foto tal como se ve (girada según el EXIF); null si no se puede leer. */
    suspend fun aspect(name: String): Float? = withContext(Dispatchers.IO) {
        knownAspects()[name]?.let { return@withContext it }
        readAspect(name)?.also { value ->
            aspects?.put(name, value)
            // Se apunta para la próxima vez (las fotos no cambian: el nombre es único).
            synchronized(this@MediaFiles) { runCatching { File(context.filesDir, ASPECTS).appendText("$name\t$value\n") } }
        }
    }

    // Lo ya medido, en memoria y en `files/aspects.txt` (una línea por foto: nombre, tabulador, proporción).
    @Volatile private var aspects: java.util.concurrent.ConcurrentHashMap<String, Float>? = null

    private fun knownAspects(): java.util.concurrent.ConcurrentHashMap<String, Float> = aspects ?: synchronized(this) {
        aspects ?: java.util.concurrent.ConcurrentHashMap<String, Float>().also { map ->
            runCatching {
                File(context.filesDir, ASPECTS).takeIf { it.isFile }?.forEachLine { line ->
                    val tab = line.indexOf('\t')
                    if (tab > 0) line.substring(tab + 1).toFloatOrNull()?.let { map[line.substring(0, tab)] = it }
                }
            }
            aspects = map
        }
    }

    private fun readAspect(name: String): Float? {
        val f = file(name)
        if (!f.isFile) return null
        if (isVideo(name)) return videoAspect(f)
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(f.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val turned = runCatching { androidx.exifinterface.media.ExifInterface(f).rotationDegrees % 180 != 0 }.getOrDefault(false)
        val (w, h) = if (turned) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
        return h.toFloat() / w
    }

    suspend fun copyIn(uri: Uri): Pair<String, MediaType>? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        val type = if (mime.startsWith("video/")) MediaType.VIDEO else MediaType.FOTO
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?: if (type == MediaType.VIDEO) "mp4" else "jpg"
        val name = "${UUID.randomUUID()}.$ext"
        val target = file(name)
        runCatching {
            resolver.openInputStream(uri)!!.use { input -> target.outputStream().use { input.copyTo(it) } }
            name to type
        }.onFailure { target.delete() }.getOrNull()
    }

    /** Copia un fichero que viene en un flujo (por ejemplo, de los assets del Wrap). */
    suspend fun copyIn(input: java.io.InputStream, extension: String): String? = withContext(Dispatchers.IO) {
        val name = "${UUID.randomUUID()}.${extension.lowercase().ifBlank { "jpg" }}"
        val target = file(name)
        runCatching {
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
            name
        }.onFailure { target.delete() }.getOrNull()
    }

    suspend fun delete(name: String?) {
        if (name == null || !isSafeName(name)) return
        withContext(Dispatchers.IO) { file(name).delete() }
    }

    companion object {
        const val DIR = "media"

        private val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mov", "webm", "3gp", "mkv")

        /** Los vídeos se reconocen por la extensión (se guarda al copiarlos). */
        fun isVideo(name: String?): Boolean = name != null && name.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS

        /** Alto / ancho de un vídeo tal como se ve (con su giro). */
        fun videoAspect(file: File): Float? = runCatching {
            val r = android.media.MediaMetadataRetriever()
            try {
                r.setDataSource(file.path)
                val w = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull() ?: return null
                val h = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull() ?: return null
                val turn = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (w <= 0 || h <= 0) null else if (turn % 180 != 0) w / h else h / w
            } finally {
                r.release()
            }
        }.getOrNull()
        private const val ASPECTS = "aspects.txt"

        /** Un nombre de fichero sin rutas: lo único que se acepta al recuperar una copia. */
        fun isSafeName(name: String): Boolean =
            name.isNotBlank() && name.length < 200 && !name.contains('/') && !name.contains('\\') &&
                name != "." && name != ".."
    }
}
