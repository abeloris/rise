package es.rise.core.data

import es.rise.core.model.WrapParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lo único para lo que Rise usa internet: bajar el regalo de la página (una vez, al abrir el
 * enlace del QR), descifrarlo y dejarlo en `files/regalo/`, de donde lo lee el Wrap.
 */
class GiftDownloader(private val filesDir: File) {
    val giftDir: File get() = File(filesDir, DIR)

    class NoConnection : Exception()

    /** [onProgress]: de 0 a 1 (o -1 si no se sabe cuánto ocupa). */
    suspend fun install(url: String, key: ByteArray, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        require(url.startsWith("https://"))
        // Todo pasa por archivos: un regalo con vídeos no cabe en memoria de una vez.
        val sealed = File(filesDir, "$DIR.bin")
        val zip = File(filesDir, "$DIR.zip")
        val temp = File(filesDir, "$DIR.nuevo").apply { deleteRecursively() }
        try {
            try {
                download(url, onProgress, sealed)
            } catch (e: IOException) {
                throw NoConnection()
            }
            GiftPackage.decrypt(sealed, key, zip)
            sealed.delete()
            GiftPackage.unpack(zip, temp)
            zip.delete()
            WrapParser.parse(File(temp, "historia.json").readText()) ?: throw GiftPackage.Damaged()
            giftDir.deleteRecursively()
            if (!temp.renameTo(giftDir)) throw GiftPackage.Damaged()
        } finally {
            temp.deleteRecursively()
            sealed.delete()
            zip.delete()
        }
    }

    private fun download(url: String, onProgress: (Float) -> Unit, target: File) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            if (total > GiftPackage.MAX_BYTES) throw GiftPackage.Damaged()
            target.outputStream().buffered(1 shl 16).use { out -> connection.inputStream.use { input ->
                val buffer = ByteArray(64 * 1024)
                var read = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    read += n
                    if (read > GiftPackage.MAX_BYTES) throw GiftPackage.Damaged()
                    onProgress(if (total > 0) read / total.toFloat() else -1f)
                }
            } }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val DIR = "regalo"
    }
}
