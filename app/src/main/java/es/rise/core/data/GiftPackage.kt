package es.rise.core.data

import java.io.ByteArrayInputStream
import java.io.File
import java.util.Base64
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * El regalo que llega de la página: `regalo.bin` = "RISE1" + IV (12 bytes) + el .zip cifrado con
 * AES-256-GCM. La llave (32 bytes, base64url) solo va en el QR: sin ella, el archivo de la página
 * no sirve de nada. El .zip lleva `historia.json` (el Wrap) y sus fotos, sin carpetas.
 */
object GiftPackage {
    private val MAGIC = "RISE1".toByteArray()
    private const val IV = 12
    const val MAX_BYTES = 300L * 1024 * 1024
    private const val MAX_ENTRIES = 2_000

    class BadKey : Exception()
    class Damaged : Exception()

    fun parseKey(text: String?): ByteArray? =
        runCatching { Base64.getUrlDecoder().decode(text!!.trim().trimEnd('=')) }.getOrNull()?.takeIf { it.size == 32 }

    fun decrypt(data: ByteArray, key: ByteArray): ByteArray {
        if (data.size < MAGIC.size + IV + 16 || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw Damaged()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, data, MAGIC.size, IV))
        // Si la llave no es la de este archivo, GCM no lo da por bueno.
        return runCatching { cipher.doFinal(data, MAGIC.size + IV, data.size - MAGIC.size - IV) }.getOrElse { throw BadKey() }
    }

    private val MAGIC2 = "RISE2".toByteArray()

    /**
     * Descifra [input] en [output] sin cargarlo entero. "RISE2" + tamaño del trozo (4 bytes) + trozos
     * (IV + cifrado con su sello; cada uno atado a su número y a si es el último). Los "RISE1" (de antes,
     * de una pieza) también valen.
     */
    fun decrypt(input: File, key: ByteArray, output: File) {
        val head = ByteArray(5)
        java.io.DataInputStream(input.inputStream().buffered(1 shl 16)).use { data ->
            runCatching { data.readFully(head) }.getOrElse { throw Damaged() }
            when {
                head.contentEquals(MAGIC) -> output.writeBytes(decrypt(input.readBytes(), key))
                head.contentEquals(MAGIC2) -> output.outputStream().buffered(1 shl 16).use { out ->
                    val chunk = data.readInt()
                    if (chunk <= 0 || chunk > 64 * 1024 * 1024) throw Damaged()
                    val sealed = ByteArray(IV + chunk + 16)
                    var index = 0
                    var ended = false
                    while (!ended) {
                        val n = readUpTo(data, sealed)
                        if (n == 0) throw Damaged() // se acabó sin el último trozo: cortado
                        if (n < IV + 16) throw Damaged()
                        // El último es el que acaba el archivo (readUpTo solo se queda corto al final).
                        val last = peekEnd(data)
                        val ad = java.nio.ByteBuffer.allocate(5).putInt(index).put(if (last) 1 else 0).array()
                        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed, 0, IV))
                        cipher.updateAAD(ad)
                        val plain = runCatching { cipher.doFinal(sealed, IV, n - IV) }.getOrElse { throw if (index == 0) BadKey() else Damaged() }
                        out.write(plain)
                        index++
                        ended = last
                    }
                }
                else -> throw Damaged()
            }
        }
    }

    private fun readUpTo(input: java.io.InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val n = input.read(buffer, total, buffer.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun peekEnd(input: java.io.DataInputStream): Boolean {
        input.mark(1)
        val end = input.read() < 0
        input.reset()
        return end
    }

    /** Como [unpack], leyendo el .zip de un archivo (sin cargarlo entero). */
    fun unpack(zip: File, target: File) {
        target.mkdirs()
        var count = 0
        ZipInputStream(zip.inputStream().buffered(1 shl 16)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (++count > MAX_ENTRIES) throw Damaged()
                val name = entry.name
                if (entry.isDirectory || !MediaFiles.isSafeName(name)) continue
                File(target, name).outputStream().use { input.copyTo(it) }
            }
        }
        if (!File(target, "historia.json").isFile) throw Damaged()
    }

    /** Deja los ficheros del .zip en [target] (vacía). Solo nombres sueltos, sin rutas. */
    fun unpack(zip: ByteArray, target: File) {
        target.mkdirs()
        var count = 0
        ZipInputStream(ByteArrayInputStream(zip)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (++count > MAX_ENTRIES) throw Damaged()
                val name = entry.name
                if (entry.isDirectory || !MediaFiles.isSafeName(name)) continue
                File(target, name).outputStream().use { input.copyTo(it) }
            }
        }
        if (!File(target, "historia.json").isFile) throw Damaged()
    }
}
