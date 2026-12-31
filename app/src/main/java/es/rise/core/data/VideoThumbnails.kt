package es.rise.core.data

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * La miniatura de un vídeo: un fotograma sacado una vez y guardado como JPEG en
 * `cache/miniaturas/`, que Coil carga como una foto más. (El `VideoFrameDecoder` de Coil dejaba
 * en gris los vídeos de algunos móviles.) Si no sale ningún fotograma, pasa al siguiente fetcher.
 */
class VideoThumbnails(private val dir: File) {
    private fun thumbOf(video: File): File? {
        val thumb = File(dir, video.name + ".jpg")
        if (thumb.isFile && thumb.length() > 0 && thumb.lastModified() >= video.lastModified()) return thumb
        val frame = frameOf(video) ?: return null
        return runCatching {
            dir.mkdirs()
            val temp = File(dir, thumb.name + ".tmp")
            temp.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            frame.recycle()
            if (!temp.renameTo(thumb)) error("no se pudo guardar")
            thumb
        }.getOrNull()
    }

    private fun frameOf(video: File): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(video.path)
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val scale = if (w > 0 && h > 0) minOf(1f, MAX_SIDE / maxOf(w, h).toFloat()) else 1f
            val tries = listOf(
                // Un poco dentro: el primer fotograma suele ser negro.
                { scaled(r, 500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, w, h, scale) },
                { scaled(r, 0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, w, h, scale) },
                { r.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) },
                { r.getFrameAtTime() },
                { r.getFrameAtIndex(0, MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.ARGB_8888 }) },
                { r.embeddedPicture?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) } },
            )
            tries.firstNotNullOfOrNull { attempt -> runCatching { attempt() }.getOrNull() }?.let { shrink(it) }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { r.release() }
        }
    }

    private fun scaled(r: MediaMetadataRetriever, us: Long, option: Int, w: Int, h: Int, scale: Float): Bitmap? {
        if (w <= 0 || h <= 0) return null
        val params = MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.ARGB_8888 }
        // Con giro, el fotograma sale ya girado: se pide con el lado largo acotado igual.
        return r.getScaledFrameAtTime(us, option, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), params)
    }

    private fun shrink(frame: Bitmap): Bitmap {
        val side = maxOf(frame.width, frame.height)
        if (side <= MAX_SIDE) return frame
        val s = MAX_SIDE / side.toFloat()
        return Bitmap.createScaledBitmap(frame, (frame.width * s).toInt().coerceAtLeast(1), (frame.height * s).toInt().coerceAtLeast(1), true)
            .also { if (it !== frame) frame.recycle() }
    }

    private inner class ThumbFetcher(private val video: File) : Fetcher {
        override suspend fun fetch(): FetchResult? {
            val thumb = thumbOf(video) ?: return null
            return SourceFetchResult(
                source = ImageSource(thumb.toOkioPath(), FileSystem.SYSTEM),
                mimeType = "image/jpeg",
                dataSource = DataSource.DISK,
            )
        }
    }

    /** Coil convierte los `File` en `file://…` antes de buscar quién los carga. */
    inner class UriFactory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != "file") return null
            val path = data.path ?: return null
            if (path.startsWith("/android_asset/") || !MediaFiles.isVideo(path)) return null
            return ThumbFetcher(File(path))
        }
    }

    inner class FileFactory : Fetcher.Factory<File> {
        override fun create(data: File, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (MediaFiles.isVideo(data.name)) ThumbFetcher(data) else null
    }

    private companion object {
        const val MAX_SIDE = 1280
    }
}
