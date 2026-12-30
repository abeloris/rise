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

        /** Un nombre de fichero sin rutas: lo único que se acepta al recuperar una copia. */
        fun isSafeName(name: String): Boolean =
            name.isNotBlank() && name.length < 200 && !name.contains('/') && !name.contains('\\') &&
                name != "." && name != ".."
    }
}
