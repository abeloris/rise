package es.rise.core.data

import es.rise.core.model.WrapParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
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
        val data = try {
            download(url, onProgress)
        } catch (e: IOException) {
            throw NoConnection()
        }
        val zip = GiftPackage.decrypt(data, key)
        val temp = File(filesDir, "$DIR.nuevo").apply { deleteRecursively() }
        try {
            GiftPackage.unpack(zip, temp)
            WrapParser.parse(File(temp, "historia.json").readText()) ?: throw GiftPackage.Damaged()
            giftDir.deleteRecursively()
            if (!temp.renameTo(giftDir)) throw GiftPackage.Damaged()
        } finally {
            temp.deleteRecursively()
        }
    }

    private fun download(url: String, onProgress: (Float) -> Unit): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            if (total > GiftPackage.MAX_BYTES) throw GiftPackage.Damaged()
            val out = ByteArrayOutputStream(if (total in 1..Int.MAX_VALUE.toLong()) total.toInt() else 1 shl 20)
            connection.inputStream.use { input ->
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
            }
            return out.toByteArray()
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val DIR = "regalo"
    }
}
